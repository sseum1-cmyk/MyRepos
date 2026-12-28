package com.mot.ts.expdet;

import java.util.HashMap;
import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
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
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.StringUtil;

/**
 * <pre>	
 *  This rule will perform a check of the Ultimate consignee's country to see if is in 
 *  a custom list of embargoed countries.
 *  
 *  <b>Log group:</b> <Mot_embargo_validation_rule, mot_embvr> <b>Log level:</b> 1-100
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    khw743      10/13/2011   Initial creation
 * <pre>
 * 
 */

public class CustomCountryEmbargoValidationRule extends GenericRule {

	private static String m_ClassName = CustomCountryEmbargoValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.EMBARGO_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public CustomCountryEmbargoValidationRule() throws Exception {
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
		String methodName = "RuleInvoke()";

		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		EntityConnection aConnection;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		StandardizedExecutionInfo aStdExecInfo = null;

		// Get a reference to the following objects
		// - policy execution results object
		// - result set object for this rule
		// - target transaction container
		// - reserved database connection
		// - standard execution info object

		// Variables....
		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),
		RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aConnection = aParams.GetConnection();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);
        int aSetId = 0;

		DBRecord dbrExptx = null;
		DBRecord dbrItem;
		DBRecord dbrExptxPtnr;
		DBRecord dbrExptxPtnrCtl;

		String strItmExpCtry;
        String strItmSecExpCtry;
		String strItmPtnrCtry;
		String strExptxType;

		Vector vItemList;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.EMABARGO_VAL_RULE_DESC);

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");
            // obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));



			m_Log.logDebug("Processing Custom country embargo validation for Record :" + dbrExptx.GetKey().toString(),1);

			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);

			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				//Get item exporter country
				strItmExpCtry = BusinessUtil.getExporterCtry(dbrItem, aContainer, m_Log);
                strItmSecExpCtry = BusinessUtil.getSecondaryExporterCtry(dbrItem, aContainer, m_Log);

				m_Log.logDebug("Exporter country: " + strItmExpCtry, 10);
				m_Log.logDebug("Secondary Exporter country: " + strItmSecExpCtry, 10);

                if(strItmExpCtry == null){
                	BusinessUtil.handleRexMsg(aSetId, 9025, dbrItem, aRuleExecInfo, aContainer, m_Log);
                	continue;
		        }

				// Begin checking for Secondary Exporter Country Validation
				if (strItmSecExpCtry != null) {
					// Check custom embargo validation is enabled for this exporter
					if (DBCache.elementExistsInCache("MOT_CUSTOM_EMBARGO_ENABLED", strItmSecExpCtry)) {
						m_Log.logDebug("Custom Embargo validation is enabled for Secondary Exporter country: " + strItmSecExpCtry, 2);

						// Get all partners and iterate over each
						Vector vPtnrList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");
						for (int j = 0; j < vPtnrList.size(); j++) {
							DBRecord dbrExptxPtnrRec = (DBRecord) vPtnrList.elementAt(j);
							String strPtnrType = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ptnr_type");
							String strPtnrId = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ptnr_id");
							strItmPtnrCtry = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ctry_code");
							String stryCtryEmbargo = "EMBARGO";
							if (strItmSecExpCtry != null && !(strItmSecExpCtry.equals(MotProperties.CTRY_CODE_US))) {
								stryCtryEmbargo = strItmSecExpCtry + "_" + stryCtryEmbargo;
							}
							// If embargo partner type matches the partner type on transaction
							if (DBCache.elementExistsInCache("MOT_EMBARGOED_PARTNER_TYPES_CACHE", strPtnrType)) {
								dbrExptxPtnr = BusinessUtil.getItemPartner(strPtnrType, dbrItem, aContainer, m_Log);
								// Get the partner export control
								dbrExptxPtnrCtl = BusinessUtil.getTransactionPartnerExpCtl(dbrExptxPtnr,
										stryCtryEmbargo, aContainer, m_Log);

								if (dbrExptxPtnrCtl == null) {
									m_Log.logDebug("EMBARGO control is not set on this partner: "
											+ dbrExptxPtnr.GetKey().toString(), 2);
									// Go forward with the validation
								} else {
									if (dbrExptxPtnrCtl.GetColumnValue("ctl_value") != null
											&& ((String) dbrExptxPtnrCtl.GetColumnValue("ctl_value")).equals("N")) {
										m_Log.logDebug("EMBARGO control is set to N for " + strPtnrType
												+ ", so skipping validation for this: "
												+ dbrExptxPtnr.GetKey().toString(), 2);
										continue;
									}
								}
								String strPtnrLnkId = (String) dbrExptxPtnr.GetColumnValue("ptnr_id");
								if (strItmPtnrCtry != null) {

									// Check if Partner ctry is embargoed for Exporter ctry
									if (DBCache.elementExistsInCache("MOT_CUSTOM_EMBARGO_LIST",
									strItmSecExpCtry + ":" + strItmPtnrCtry)) {
										// Check if its the same partner id for the partner type (Scenario where
										// ptnr_type has more than 1 record)
										if (strPtnrId.equals(strPtnrLnkId)) {
											// Embargoed
											m_Log.logDebug("Partner " + strPtnrType + " ctry [" + strItmPtnrCtry
													+ "] IS Embargoed for Secondary Export ctry: " + strItmSecExpCtry, 1);
											handleMsg9010(dbrItem, strExptxType, strItmSecExpCtry,
													StringUtil.toProperCase((String) DBCache.getCacheElementByColumn(
															"MOT_EMBARGOED_PARTNER_TYPES_CACHE", "description",
															strPtnrType)),
													dbrExptxPtnr, strItmPtnrCtry, aRuleExecInfo);
										}
									} else {
										// Not embargoed
										m_Log.logDebug("Partner " + strPtnrType + " ctry [" + strItmPtnrCtry
												+ "] is NOT Embargoed for Secondary Export ctry: " + strItmSecExpCtry, 10);
									}
								}
							}
						} // end of partners loop
					} else {
						m_Log.logDebug("Custom Embargo validation is NOT enabled for Secondary Exporter country: " + strItmSecExpCtry, 2);

						// For orders continue with the next item, for shipments just end the rule since
						// there will be only one exporter
						if (strExptxType.equals("EXPTX_ORDER")) {
							continue;
						} else {
							break;
						}
					}
				}//End Seondary Exporter Country Validation

                
				//Check custom embargo validation is enabled for this exporter  
				if (DBCache.elementExistsInCache("MOT_CUSTOM_EMBARGO_ENABLED", strItmExpCtry)) {
					m_Log.logDebug("Custom Embargo validation is enabled for country: " + strItmExpCtry, 2);
					
					//Get all partners and iterate over each
					Vector vPtnrList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");
					for(int j=0;j<vPtnrList.size();j++){
						DBRecord dbrExptxPtnrRec = (DBRecord) vPtnrList.elementAt(j);
						String strPtnrType = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ptnr_type");
						String strPtnrId = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ptnr_id");
						strItmPtnrCtry = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ctry_code");
						String stryCtryEmbargo = "EMBARGO";
						if(strItmExpCtry!=null && !(strItmExpCtry.equals(MotProperties.CTRY_CODE_US))){
							stryCtryEmbargo = strItmExpCtry + "_" + stryCtryEmbargo;
						}
						//If embargo partner type matches the partner type on transaction
						if(DBCache.elementExistsInCache("MOT_EMBARGOED_PARTNER_TYPES_CACHE", strPtnrType)){
							dbrExptxPtnr = BusinessUtil.getItemPartner(strPtnrType, dbrItem, aContainer, m_Log);
							//Get the partner export control
							dbrExptxPtnrCtl = BusinessUtil.getTransactionPartnerExpCtl(dbrExptxPtnr, stryCtryEmbargo, aContainer, m_Log);
		
							if (dbrExptxPtnrCtl == null) {
								m_Log.logDebug("EMBARGO control is not set on this partner: " + dbrExptxPtnr.GetKey().toString(), 2);
								//Go forward with the validation
							}
							else {
								if (dbrExptxPtnrCtl.GetColumnValue("ctl_value") != null && ((String)dbrExptxPtnrCtl.GetColumnValue("ctl_value")).equals("N")) {
									m_Log.logDebug("EMBARGO control is set to N for "+strPtnrType+", so skipping validation for this: " + dbrExptxPtnr.GetKey().toString(), 2);
									continue;
								}
							}
							String strPtnrLnkId = (String) dbrExptxPtnr.GetColumnValue("ptnr_id");
							if (strItmPtnrCtry!= null) {
		
								//Check if Partner ctry is embargoed for Exporter ctry
								if (DBCache.elementExistsInCache("MOT_CUSTOM_EMBARGO_LIST", strItmExpCtry + ":" + strItmPtnrCtry)) {
									//Check if its the same partner id for the partner type (Scenario where ptnr_type has more than 1 record)
									if(strPtnrId.equals(strPtnrLnkId)){
										//Embargoed
										m_Log.logDebug("Partner "+strPtnrType +" ctry [" + strItmPtnrCtry + "] IS Embargoed for Export ctry: " + strItmExpCtry, 1);
										handleMsg9010(dbrItem, strExptxType, strItmExpCtry, StringUtil.toProperCase((String) DBCache.getCacheElementByColumn("MOT_EMBARGOED_PARTNER_TYPES_CACHE", "description", strPtnrType)), dbrExptxPtnr, strItmPtnrCtry, aRuleExecInfo);
									}
								}
								else {
									//Not embargoed
									m_Log.logDebug("Partner "+strPtnrType +" ctry [" + strItmPtnrCtry + "] is NOT Embargoed for Export ctry: " + strItmExpCtry, 10);
								}
							}
						}
					}//end of partners loop
				}else {
					m_Log.logDebug("Custom Embargo validation is NOT enabled for country: " + strItmExpCtry, 2);

					//For orders continue with the next item, for shipments just end the rule since there will be only one exporter
					if (strExptxType.equals("EXPTX_ORDER")) {
						continue;
					}
					else {
						break;
					}
				}
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Custom Embargo Validation rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	private void handleMsg9010(DBRecord p_dbrItm, String p_strExptxType, String p_strExpCtry, String p_strPtnrType, DBRecord p_dbrExptxPtnr, String p_strPtnrCtry, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "handleMsg9010()";
		m_Log.logEntry(methodName, 1);

		String[] aMsgParams;

		aMsgParams = new String[6];
		aMsgParams[0] = (String) p_dbrItm.GetColumnValue("item_num");
		aMsgParams[1] = (String) p_dbrItm.GetColumnValue("prod_id");
		aMsgParams[2] = p_strExpCtry;
		aMsgParams[3] = p_strPtnrType;
		aMsgParams[4] = p_strPtnrCtry;
		aMsgParams[5] = (String) p_dbrExptxPtnr.GetColumnValue("ptnr_id");

		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID(p_strExptxType), 9010, p_dbrExptxPtnr.GetKey(), aMsgParams);

		m_Log.logExit(methodName, 1);

	}


} 

