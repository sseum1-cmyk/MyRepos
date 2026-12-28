package com.mot.ts.expdet;

import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.exportcompliance.ECUtils;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;
import vastera.partneradmin.PartnerTypeDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;

/**
 * <pre>
 * 	Rule used to validate that the non-option transaction line items has a unit value other than zero in 
 * 	the transfer price, customs price or unit price field
 *  This rule will be run on both Orders and Shipments.
 *  This rule will never fail for orders (except if there are no items) and will only 
 *  give a warning on the export determination results window.
 *  
 *  <b>Log group:</b> <Mot_unit_value_validation_rulle, mot_uvvr> <b>Log level</b>: 1 
 *
 *  <b>Detailed design reference:</b> 3.3.4
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/15/2006   Initial creation
 *    khw743      10/19/2011   Added logic to skip validation based on item ref SKIP_UVV
 *    khw743	  05/16/2011   RFC:59063 interco consol changes,
 *    							1. Always check for non zero val_unit_pric and val_nchg_unit_pric
 *    							2. For eligible interco consol items, also check for non zero val_tfer_unit_pric
 *    bmwt63	  07/02/2012	QC 11238 - Skip item when INTANGIBLE_FLG is set to Y
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class UnitValueValidationRule extends GenericRule {

	private static String m_ClassName = UnitValueValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.UNIT_VALUE_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public UnitValueValidationRule() throws Exception {
		super();
	}

	/**
	 * Invokes the rule for a given transaction for Orders and Shipments
	 * 
	 * @param parameters
	 *            the transaction to run
	 * @see vastera.complianceengine.ComplianceEngineRuleInterface#RuleInvoke(vastera.complianceengine.ComplianceEngineInvocationParameters)
	 */
	public void RuleInvoke(ComplianceEngineInvocationParameters parameters)
	throws Exception {
		// method name...
		String methodName = "RuleInvoke()";
		// Logging..
		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		EntityConnection aConnection = null;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		StandardizedExecutionInfo aStdExecInfo = null;

		String[] aMsgParams;

		// Get a reference to the following objects
		// - policy execution results object
		// - result set object for this rule
		// - target transaction container
		// - reserved database connection
		// - standard execution info object

		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),
		RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aConnection = aParams.GetConnection();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		DBRecordKey anExptxKey = null;
		DBRecord anEmsExptxItmRec = null;
		DBRecord aEmsExptxRec = null;
		String aUOption = null;
		Vector anItmRecList = null;
		int aSetId;
		int intSize = 0;

		String strRefNum;
		String strPrintCIFormat = null;
		boolean bIntercoConsol = false;
		boolean bIsHideItem = false;
		boolean defaultRollup = false;
		boolean bIsRollupItem = false;
		
		try {

			// create record in rex table; if TRUE delete previous rex record for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.UNIT_VALUE_VAL_RULE_DESC);

			// obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName("ems_exptx").elementAt(0);

			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());

			m_Log.logDebug("Running UVV rule for EXPTX Record :" + anExptxKey.toString(), 1);

			// loop through each ems_exptx_itm and validate unit, customs and transfer prices
			anItmRecList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			if (anItmRecList == null || anItmRecList.size() == 0) {
				// Rule will fail with message 9000 if there are no line items

				aMsgParams = new String[3];
				aMsgParams[0] = (String) aEmsExptxRec.GetColumnValue("exptx_num");
				aMsgParams[1] = (String) aEmsExptxRec.GetColumnValue("exptx_type");
				aMsgParams[2] = (String) aEmsExptxRec.GetColumnValue("sub_org");

				// create rex message
				aRuleExecInfo.CreateRexMessage(aSetId,
						MotProperties.MSG_ID_9000, aContainer.GetKey(),
						aMsgParams);
				// Stop executing rule
				return;
			}
			
			//Get the intercompany consolidation flag 
			if (aEmsExptxRec.GetColumnValue("user_varchar_15") != null && ((String) aEmsExptxRec.GetColumnValue("user_varchar_15")).equalsIgnoreCase("Y")) {
				bIntercoConsol = true;
			}
			m_Log.logDebug("Intercompany Consol: " + bIntercoConsol, 5);
			
			// Get PrintCIFlag information by looping through the partners information
			Vector<DBRecord> aPtnrRecList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");
			
			// Loop through the partner information..
			if (aPtnrRecList != null && aPtnrRecList.size() > 0) {
				for (int i = 0; i < aPtnrRecList.size(); i++) {
					DBRecord aPartnerRec = null;
					// Get partner record
					aPartnerRec = (DBRecord) aPtnrRecList.elementAt(i);

					String strPtnrType = (String)aPartnerRec.GetColumnValue("ptnr_type");

					//Get ultimate consignee partner type
					PartnerTypeDescriptor ultConsPtnrTypeDesc;
					ultConsPtnrTypeDesc = ECUtils.getUltimateConsignee();
					
					//Get PrintCIFormat value if PTNR_ULT_CONSIGNEE 
					if(!bIntercoConsol && ultConsPtnrTypeDesc.partnerType.equals(strPtnrType)){
						strPrintCIFormat = BusinessUtil.getPartnerPrintCIFormat(aPartnerRec, aConnection, m_Log);
					}
					//Override PrintCIFormat value if intercoConsol && PTNR_DST_CNTR_SHIP_TO partner type
					if(bIntercoConsol && MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO.equals(strPtnrType)){
						m_Log.logDebug("Overriding strPrintCIFormat for IntercoConsol:  "+strPrintCIFormat, 10);
						strPrintCIFormat = BusinessUtil.getPartnerPrintCIFormat(aPartnerRec, aConnection, m_Log);
					}
				}
			}
			
			//Check if strPrintCIFormat is Hide Option
			if(strPrintCIFormat!=null && strPrintCIFormat.equalsIgnoreCase(MotProperties.HIDE_OPTION_PRINT_CI_FORMAT)){
				m_Log.logDebug("strPrintCIFormat : HideOption ", 10);
				bIsHideItem = true;
			}
			
			//Check if strPrintCIFormat is NOT Hide/No-Rollup Option then default rollup scenario
			//Required for a scenario where a typo is inputted for strPrintCIFormat 
			if(strPrintCIFormat!=null && !(strPrintCIFormat.equalsIgnoreCase(MotProperties.HIDE_OPTION_PRINT_CI_FORMAT) ||
					strPrintCIFormat.equalsIgnoreCase(MotProperties.NO_ROLLUP_PRINT_CI_FORMAT))){
				m_Log.logDebug("strPrintCIFormat : DefaultRollup "+strPrintCIFormat, 10);
				defaultRollup = true;
			}
			
			//Check if strPrintCIFormat is null/empty/invalid input/ Rollup selected
			if(strPrintCIFormat==null || strPrintCIFormat.equals("") || defaultRollup || 
				strPrintCIFormat.equalsIgnoreCase(MotProperties.ROLLUP_PRINT_CI_FORMAT)){
				m_Log.logDebug("strPrintCIFormat : Rollup ", 10);
					bIsRollupItem = true;
			}
			
			
			intSize = anItmRecList.size();

			m_Log.logDebug("RuleInvoke(): Found ["+ intSize + "] items.",1);
			// Loop through all line items in the transacction...
			for (int i = 0; i < anItmRecList.size(); i++) {
				anEmsExptxItmRec = (DBRecord) anItmRecList.elementAt(i);

				//Logic to skip the validation based on item ref SKIP_UVV
				m_Log.logDebug("Processing item: " + anEmsExptxItmRec.GetKey().toString(), 10);
				//Check if SKIP_UVV item ref is set to Y
				strRefNum = BusinessUtil.getItemRefNum("SKIP_UVV", anEmsExptxItmRec, aContainer, m_Log);
				if (strRefNum != null && strRefNum.equalsIgnoreCase("Y")) {
					m_Log.logDebug("SKIP_UVV set to Y for item, UVV validation will be skipped: " + anEmsExptxItmRec.GetKey().toString(), 5);

					continue;
				}
				
				//Added for INTANGIBLE_FLG -- QC 11238
				boolean isIntangible = BusinessUtil.isIntangible(anEmsExptxItmRec, aContainer, m_Log);
				if(isIntangible){
					m_Log.logDebug("INTANGIBLE_FLG set to Y for item, UVV validation will be skipped: " + anEmsExptxItmRec.GetKey().toString(), 5);
					continue;
				}
				//QC 11238 - End
				
				//Check for options (to support Pre Trilogy orders), skip the validation for options
				aUOption = null; // reset this each time
				if (anEmsExptxItmRec.GetColumnValue("user_varchar_1") == null) {
					aUOption = "";
				} else {
					aUOption = ((String) anEmsExptxItmRec.GetColumnValue("user_varchar_1")).trim();
					if (aUOption.equals("Y")) {
						continue;
					}
				}
				
				double UNITPRICE = 0;
				double CUSTPRICE = 0;
				double TRANSPRICE = 0;

				if(BusinessUtil.isECCNRollUpApplicable(anEmsExptxItmRec, aConnection, m_Log) && (bIsRollupItem || bIsHideItem)){
					m_Log.logDebug("Setting Rollup Prices as Item is ATO/PTO Model and PrintCIFormat is Rollup" ,10);
						//Get Unit price
						if (anEmsExptxItmRec.GetColumnValue("erp_number_1") != null) {
							UNITPRICE = ((Number) anEmsExptxItmRec.GetColumnValue("erp_number_1")).doubleValue();
						}
						// Get Transfer price
						if (anEmsExptxItmRec.GetColumnValue("erp_number_2") != null) {
							TRANSPRICE = ((Number) anEmsExptxItmRec.GetColumnValue("erp_number_2")).doubleValue();
						}
						// Get Customs price
						if (anEmsExptxItmRec.GetColumnValue("erp_number_3") != null) {
							CUSTPRICE = ((Number) anEmsExptxItmRec.GetColumnValue("erp_number_3")).doubleValue();
						}
	
				}else{
				
					//Get Unit price
					if (anEmsExptxItmRec.GetColumnValue("val_unit_pric") != null) {
						UNITPRICE = ((Number) anEmsExptxItmRec.GetColumnValue("val_unit_pric")).doubleValue();
					}
					// Get Customs price
					if (anEmsExptxItmRec.GetColumnValue("val_nchg_unit_pric") != null) {
						CUSTPRICE = ((Number) anEmsExptxItmRec.GetColumnValue("val_nchg_unit_pric")).doubleValue();
					}
					// Get Transfer price
					if (anEmsExptxItmRec.GetColumnValue("val_tfer_unit_pric") != null) {
						TRANSPRICE = ((Number) anEmsExptxItmRec.GetColumnValue("val_tfer_unit_pric")).doubleValue();
					}
	
				}
				
				// Fail rule and generate msg 9002 if the item doesn't have a unit price or customs price
				if (UNITPRICE == 0 && CUSTPRICE == 0) {
					if(BusinessUtil.isECCNRollUpApplicable(anEmsExptxItmRec, aConnection, m_Log) && (bIsRollupItem || bIsHideItem)){
						this.handleMsg(9018, anEmsExptxItmRec, aSetId, aRuleExecInfo);
						m_Log.logDebug("Item doesn't have a unit or customs rollup price: " + anEmsExptxItmRec.GetKey().toString(),1);
					}else{
						this.handleMsg(9002, anEmsExptxItmRec, aSetId, aRuleExecInfo);
						m_Log.logDebug("Item doesn't have a unit or customs price: " + anEmsExptxItmRec.GetKey().toString(),1);
					}
				}

				//For interco consol also check the transfer price, if the partner exporter is configured for it
				String strItemExporter;
				if (bIntercoConsol) {
					//Get exporter
					strItemExporter = BusinessUtil.getItemExporterID(anEmsExptxItmRec, aContainer, m_Log);
					//Check if this exporter is configured for interco consol
					if (DBCache.elementExistsInCache("MOT_INTERCON_EXP", strItemExporter)) {
						m_Log.logDebug("Exporter [" + strItemExporter + "] is configured for interco consol",1);
						//Check transfer price
						if (TRANSPRICE == 0) {
							if(BusinessUtil.isECCNRollUpApplicable(anEmsExptxItmRec, aConnection, m_Log) && (bIsRollupItem || bIsHideItem)){
								this.handleMsg(9019, anEmsExptxItmRec, aSetId, aRuleExecInfo);
								m_Log.logDebug("Item doesn't have a transfer rollup price: " + anEmsExptxItmRec.GetKey().toString(),1);
							}else{
								this.handleMsg(9015, anEmsExptxItmRec, aSetId, aRuleExecInfo);
								m_Log.logDebug("Item doesn't have a transfer price: " + anEmsExptxItmRec.GetKey().toString(),1);
							}
						}
					}
					else {
						m_Log.logDebug("Exporter [" + strItemExporter + "] is NOT configured for interco consol",1);
					}
				}
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			// Set the rule status based on whether any individual records failed a validation
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Unit Value Validation rule", timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}

	
	/**
	 * Method to create rex messages for line items that failed validation
	 */
	private void handleMsg(int pMesgId, DBRecord pEmsExptxItmRec, int pSetId, RuleExecutionInfo pRuleExecInfo) throws Exception {
		String methodName = "handleMsg()";
		m_Log.logEntry(methodName, 1);
		
		String[] aMsgParams;
		// Populate placeholders
		aMsgParams = new String[2];
		aMsgParams[0] = (String) pEmsExptxItmRec.GetColumnValueConvertNull("item_num");
		aMsgParams[1] = (String) pEmsExptxItmRec.GetColumnValueConvertNull("prod_id");
		
		pRuleExecInfo.CreateRexMessage(pSetId, pMesgId, pEmsExptxItmRec.GetKey(), aMsgParams);
		
		m_Log.logExit(methodName, 1);
	}
	
} // End class..

