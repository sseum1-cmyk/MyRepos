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

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  This is a custom export determination rule that can be configured to run on both order and 
 *  shipment policies.
 *  This rule will verify that the country of origin exists on the transaction line items.
 *  
 *  <b>Log group:</b> <Mot_country_of_origin_validation_rule, mot_covr> <b>Log level:</b> 1   
 *  
 *  <b>Detailed design reference:</b> 3.3.5
 * 	  
 *  <b>Maintenance History:</b>
 *     By          Date      	Comments
 *     ----------------------------------------------------------------------
 *     c1546c      06/16/2006   Initial creation
 *     khw743	   10/19/2011   Added logic to skip validation based on itm_ref SKIP_COO
 *     bmwt63	   06/19/2012   RFC#60050 - Added logic to run rule based on partner country code
 *     bmwt63	   07/02/2012	QC 11238 - Skip item when INTANGIBLE_FLG is set to Y
 *  <pre>
 *  @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class CountryofOriginValidationRule extends GenericRule {

	
	private static String m_ClassName = CountryofOriginValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.CTRY_ORIGIN_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}
	
	// Default constructor
	public CountryofOriginValidationRule() throws Exception {
		super();
	}

	/**
	 * Invokes the rule for a given transaction for Orders and Shipments
	 * 
	 * @param parameters
	 *            the transaction to run
	 */
	public void RuleInvoke(ComplianceEngineInvocationParameters parameters)
			throws Exception {
		// method name...
		String methodName = "RuleInvoke()";
		// logging..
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

		String aUCCtryCode = null;
		Vector anItmRecList = null;
		int aSetId;
		int intSize = 0;
		String strRefNum;
		
		Vector aCtryCodelist = null;
			
		try {

			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.CTRY_ORIGIN_VAL_DESC);

			// obtain set_id to use for messages (order - 40006, shipment -
			// 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey()
					.GetColumnValue("exptx_type"));
			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName(
					"ems_exptx").elementAt(0);
			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());
			// logging
			m_Log.logDebug("current header (ems_exptx) Record :"	+ anExptxKey.toString(), 1);

			// Get records from ems_exptx_itm table..
			anItmRecList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			if (anItmRecList == null) {
				// Rule will fail with message 9000 if there are no line items

				aMsgParams = new String[3];
				aMsgParams[0] = (String) aEmsExptxRec
						.GetColumnValue("exptx_num");
				aMsgParams[1] = (String) aEmsExptxRec
						.GetColumnValue("exptx_type");
				aMsgParams[2] = (String) aEmsExptxRec.GetColumnValue("sub_org");

				aRuleExecInfo.CreateRexMessage(aSetId,
						MotProperties.MSG_ID_9000, aContainer.GetKey(),
						aMsgParams);
				// Do nothing, stop executing..
				return;
			}

			intSize = anItmRecList.size();
			// logging
			m_Log.logDebug("Found: " + intSize + " items.", 1);
			//RFC#60050 - Start
			boolean isDomestic = false; 
			//isDomesticOrderOrTransaction returns true if country count is 0 or 1 and false when country count more than 1
			isDomestic = BusinessUtil.isDomesticOrderOrTransaction(aEmsExptxRec, aContainer, m_Log);
			m_Log.logDebug("isDomesticOrderOrTransaction: "+isDomestic, 1);
			
			boolean isExporterCountryMY = false;
			isExporterCountryMY = BusinessUtil.checkExporterCtry("MY", aContainer, m_Log);
			m_Log.logDebug("Is Exporter Country MY:  "+isExporterCountryMY, 1);

			//Check excuteExport condition
			if (!isDomestic || (isDomestic && isExporterCountryMY)){
			//RFC#60050 - End
				// loop through each product in ems_exptx_itm and screen for
				// ctry_origin
				for (int i = 0; i < anItmRecList.size(); i++) {
					// reset this each time
					aUCCtryCode = null;
		
					anEmsExptxItmRec = (DBRecord) anItmRecList.elementAt(i);
					
					//Logic to skip the validation based on item ref SKIP_COO
					m_Log.logDebug("Processing item: " + anEmsExptxItmRec.GetKey().toString(), 10);
					//Check if SKIP_COO item ref is set to Y
					strRefNum = BusinessUtil.getItemRefNum("SKIP_COO", anEmsExptxItmRec, aContainer, m_Log);
					if (strRefNum != null && strRefNum.equalsIgnoreCase("Y")) {
						m_Log.logDebug("SKIP_COO set to Y for item, COO validation will be skipped: " + anEmsExptxItmRec.GetKey().toString(), 5);
						
						continue;
					}
					//Added for INTANGIBLE_FLG -- QC 11238
					boolean isIntangible = BusinessUtil.isIntangible(anEmsExptxItmRec, aContainer, m_Log);
					if(isIntangible){
						m_Log.logDebug("INTANGIBLE_FLG set to Y for item, COO validation will be skipped: " + anEmsExptxItmRec.GetKey().toString(), 5);
						continue;
					}
					//QC 11238 - End
					// get the country of Origin this item and validate
					aUCCtryCode = (String) anEmsExptxItmRec.GetColumnValueConvertNull("ctry_origin");
		
					if ((aUCCtryCode == null) || (aUCCtryCode.trim().equals(""))) {
						// For shipments, rule will fail with message 9004 if
						// the line item's country of origin
						// (ems_exptx_itm.ctry_origin) is null
						// For orders, rule will give a warning with message
						// 9004 if the line item's country of origin
						// (ems_exptx_itm.ctry_origin) is null
						this.handleMsg9004(anEmsExptxItmRec, aSetId,
								aRuleExecInfo);
					} else {
						//TSE-009 - DR524-OM-844
						//developer: predrags
						//rule need to fail if value of(ems_exptx_itm.ctry_origin)
						//is i.e. "ZZ" and "XX" used within PTO Model/Kits
						
						// Creating the query...
						String strCtryCodeQuery = "Select ctry_code"
							+ " from ems_ctry"
							+ " where ctry_code = :ctry_code and"
							+ " sub_org = :sub_org";
						// Passing parameters...
						DBRecord aemsctryRec = new DBRecord("ems_ctry");
						aemsctryRec.SetColumnValue("ctry_code", aUCCtryCode);
						aemsctryRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
						// Executing the query...
						m_Log.logDebug(" executing query to retrieve data from ems_ctry :", 1);
						
						aCtryCodelist = TradeSphere.runSelectSql(strCtryCodeQuery, aemsctryRec, aConnection);
						
						if (aCtryCodelist.size() != 1) {
							this.handleMsg9004(anEmsExptxItmRec, aSetId,
								aRuleExecInfo);
						}
					}
				} // End For..
			//RFC#60050 - Start
			} // End for checking execute Export
			//RFC#60050 - End
		} catch (Exception e) {

			m_Log.logError(e, 1);

			aResultSet.AddUnexpectedException(e);
		} finally {
			// Set the rule status based on whether any individual records
			// failed a validation
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			// logging...
			m_Log.logPerform("Total time to run the Country of Origin rule", timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}

	/**
	 * Method to create rex message for each line item that has not ctry_origin value for Orders and Shipments
	 * 
	 * @throws Exception
	 *             if any problem occurs when writing rex messages (message id
	 *             9004)
	 */
	private void handleMsg9004(DBRecord pEmsExptxItmRec, int pSetId,
			RuleExecutionInfo pRuleExecInfo) throws Exception {
		String[] aMsgParams;
		DBRecordKey anEmsExptxItmKey;
		// method name...
		String methodName = "handleMsg9004()";
		// Get the item key
		if (pEmsExptxItmRec != null) {
			// get item key
			anEmsExptxItmKey = pEmsExptxItmRec.GetKey();

			m_Log.logEntry(methodName, 1);
			// Place holder, Item Number and Prod_id..
			aMsgParams = new String[2];
			aMsgParams[0] = (String) pEmsExptxItmRec
					.GetColumnValueConvertNull("item_num");
			aMsgParams[1] = (String) pEmsExptxItmRec
			.GetColumnValueConvertNull("prod_id");

			// Create rex message for each line item..
			pRuleExecInfo.CreateRexMessage(pSetId, MotProperties.MSG_ID_9004,
					anEmsExptxItmKey, aMsgParams);
			// logging
			m_Log.logExit(methodName, 1);
		}
	}
	
}