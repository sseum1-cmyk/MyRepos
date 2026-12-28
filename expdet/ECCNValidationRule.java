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
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>	
 *  Since ECCN validation is part of the US Commerce License this rule doesnt actually 
 *  run any validation. Since the custom export determination response to ERP calls for 
 *  differentiating a missing ECCN failure within a US Commerce License rule it is much 
 *  easier to identify here. So the custom export determination response routine can just 
 *  look at the status of this ECCN validation rule rather than trying to interpret 
 *  the US Commerce License rule.
 *  So this rule will only fail if the US commerce license rule fails due to a missing ECCN or sub ECCN
 * 
 *  This rule must run after the US Commerce License rule
 *  
 *  <b>Log group:</b> <Mot_ECCN_validation_rule, mot_ecnvr> <b>Log level:</b> 1
 *
 *  <b>Detailed design reference:</b> 3.3.8
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    C1546C      06/15/2006   Initial creation
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class ECCNValidationRule extends GenericRule {

	private static String m_ClassName = ECCNValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.ECCN_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	
	
	// Default constructor
	public ECCNValidationRule() throws Exception {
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

		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		StandardizedExecutionInfo aStdExecInfo = null;
		EntityConnection aConnection = null;
		DBRecord customRexmsgRec = new DBRecord("ems_exptx_rex_msg");;
		Number tempRexId = 0;
		boolean tempRecordAvailable = false;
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
		DBRecordKey anExptxKey = null;
		DBRecord anEmsExptxRexRec = null;
		DBRecord anEmsExptxRexmsgRec = null;
		DBRecord anEmsExptxRexRectmp = null;
		Object anEmsExptxRexRuleNameObj = null;
		Object anEmsExptxRexRuleStatusObj = null;
		Object anEmsExptxRexmsgECNNObj = null;

		String aRuleName = null;
		String aRuleStatus = null;
		Vector aRexRecList = null;
		Vector aRexmsgRecList = null;
		int intSize = 0;
		boolean isEccnValidated = false;
		
		try {
			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.ECCN_VAL_RULE_DESC);

			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());
			// Logging...
			m_Log.logDebug(" current header (ems_exptx) Record :"
							+ anExptxKey.toString(),1);
			// Get records from ems_exptx_rex table...
			aRexRecList = aContainer.GetRecordsByTableName("ems_exptx_rex");

			// If not records found in ems_exptx_rex, this rule can not continue
			// because it is based on the results of US Commerce License Rule
			// records.

			if (aRexRecList != null) {
				intSize = aRexRecList.size();

				m_Log.logDebug(" : Found "+ intSize + " items.",1);

				// loop through each product in ems_exptx_rex and screen for
				// ECCN
				for (int i = 0; i < aRexRecList.size(); i++) {
					// Retrieving the ems_exptx_rex records to check whether
					// the status of the US commerce license rule, if pass then
					// this rule pass too.
					anEmsExptxRexRec = (DBRecord) aRexRecList.elementAt(i);

					aRuleName = null;

					// Get the rule name and the Status rule from ems_exptx_rex
					// table
					anEmsExptxRexRuleNameObj = anEmsExptxRexRec
							.GetColumnValue("display_rule_name");
					anEmsExptxRexRuleStatusObj = anEmsExptxRexRec
							.GetColumnValue("rule_status");

					if ((anEmsExptxRexRuleNameObj != null)
							&& (anEmsExptxRexRuleStatusObj != null)) {
						
						// Retrieving the rule name and the status form
						// ems_exptx_rex
						aRuleName = (String) anEmsExptxRexRec
								.GetColumnValue("display_rule_name");
						aRuleStatus = (String) anEmsExptxRexRec
								.GetColumnValue("rule_status");
						// If the ("US Commerce License Rule" has a status ==
						// "PASS", then set "PASS" to this rule
						if (aRuleName.equals(MotProperties.RULE_US_COMM_LIC)
								&& aRuleStatus.equals(MotProperties.RULE_PASS)) {
							// Leave the rule an set the status to PASS..
							if(!isEccnValidated){
								boolean FailRule = validateItemsEccn(anExptxKey, aContainer, aRuleExecInfo);
								if (FailRule) {
									aRuleExecInfo.rexRecord.SetColumnValue("rule_status",
											MotProperties.RULE_FAIL);
								}
								isEccnValidated = true;
							}
							return;
						} else if (aRuleName.equals(MotProperties.RULE_US_COMM_LIC)
								&& aRuleStatus.equals(MotProperties.RULE_FAIL)) {
							// Hold the DBRecord ems_exptx_rex
							anEmsExptxRexRectmp = anEmsExptxRexRec;
							break;
						}
					}

				} // end For
			}

			// Get child records from ems_exptx_rex_msg
			intSize = 0;
			if (anEmsExptxRexRectmp != null) {
				aRexmsgRecList = anEmsExptxRexRectmp
						.GetChildRecords("ems_exptx_rex_msg");
			}

			if (aRexmsgRecList != null) {
				intSize = aRexmsgRecList.size();
				m_Log.logDebug("Found " + intSize + " items.", 1);

				boolean FailRule = false;

				for (int i = 0; i < aRexmsgRecList.size(); i++) {
					// Retrieving the ems_exptx_rex_msg records to check whether
					// the eccn_num or sub_eccn_num are the fields to fix
					String strECCN = null;
					anEmsExptxRexmsgRec = (DBRecord) aRexmsgRecList
							.elementAt(i);

					anEmsExptxRexmsgECNNObj = anEmsExptxRexmsgRec
							.GetColumnValue("fix_field");

					if (anEmsExptxRexmsgECNNObj != null) {
						strECCN = (String) anEmsExptxRexmsgRec
								.GetColumnValue("fix_field");
						if (strECCN.equals("lga_code") || strECCN.equals("eccn_num")
								|| strECCN.equals("sub_eccn_num")) {
							// Retrieving the rex_id value for this rule...
							Number strRexid = (Number) aRuleExecInfo.rexRecord
									.GetColumnValue("rex_id");
							
							m_Log.logDebug("Rex ID:  "+strRexid, 10);
							// Calling the function to copy the "message" field
							// to this Rule
							copymessagestoECCNRule(anEmsExptxRexmsgRec,
									strRexid, aContainer, aConnection);
							
							FailRule = true;

						}
					}

				} // End For
				if (FailRule) {
					aRuleExecInfo.rexRecord.SetColumnValue("rule_status",
							MotProperties.RULE_FAIL);
				}

			}
			
			if(!isEccnValidated){
				boolean FailRule = validateItemsEccn(anExptxKey, aContainer, aRuleExecInfo);
				if (FailRule) {
					aRuleExecInfo.rexRecord.SetColumnValue("rule_status",
							MotProperties.RULE_FAIL);
				}
				isEccnValidated = true;
			}
			
		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			// Logging...
			m_Log.logPerform("Total time to run ECCN Validation rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	/**
	 * Method to used to copy the messages for the rule US Commerce License Rule to this rule if the fix
	 * field id eccn_num or sub_eccn_num...
	 */
	private void copymessagestoECCNRule(DBRecord commerce_EmsExptxRexMsgRec,
			Number pRexid, EntityContainer pContainer, EntityConnection pConnection) throws Exception {
		DBRecord eccn_EmsExptxRexMsgRec = null;
		String strRexBusKey = "";
		String strRexItem = "";
		String strRexExptxNum = "";
		String strRexExptxType = "";
		String strRexSubOrg = "";
		int iMsgId=0;
		
		// Method name..
		String methodName = "CopymessagestoECCNRule()";
		// Logging...
		m_Log.logEntry(methodName, 1);

		if (commerce_EmsExptxRexMsgRec != null) {
			// Create new record in ems_exptx_rex_msg
			eccn_EmsExptxRexMsgRec = new DBRecord("ems_exptx_rex_msg");
			eccn_EmsExptxRexMsgRec = commerce_EmsExptxRexMsgRec
					.CopyRecord(true);
			eccn_EmsExptxRexMsgRec.SetColumnValue("rex_id", pRexid);
			
			if (eccn_EmsExptxRexMsgRec.GetColumnValue("msg_id") != null){
				iMsgId = ((Number) eccn_EmsExptxRexMsgRec.GetColumnValue("msg_id")).intValue();
			}
			
			if (eccn_EmsExptxRexMsgRec.GetColumnValue("business_key") != null && iMsgId==131) {
				strRexBusKey = (String) eccn_EmsExptxRexMsgRec.GetColumnValue("business_key");
				strRexExptxNum  = (String) DBRecord.LoadText(strRexBusKey, DBRecordKey.class).GetColumnValue("exptx_num");
				strRexExptxType = (String) DBRecord.LoadText(strRexBusKey, DBRecordKey.class).GetColumnValue("exptx_type");
				strRexSubOrg = (String) DBRecord.LoadText(strRexBusKey, DBRecordKey.class).GetColumnValue("sub_org");
				strRexItem = (String) DBRecord.LoadText(strRexBusKey, DBRecordKey.class).GetColumnValue("item_num");
				m_Log.logDebug("BusinessKey:  "+strRexBusKey.toString(),10);
				m_Log.logDebug("Message ID: "+iMsgId,10);
				
				String updatedMessage = UpdateRexMessage(strRexExptxNum, strRexExptxType, strRexSubOrg, strRexItem, pContainer, pConnection);
				if(updatedMessage!=null && !updatedMessage.equals("")){
					eccn_EmsExptxRexMsgRec.SetColumnValue("message", updatedMessage);
				}
			}

			m_Log.logDebug("Inserting Copy Record: "+eccn_EmsExptxRexMsgRec.GetKey(),10);
			// Insert record in ems_exptx_rex_msg...
			pContainer.InsertRecord(eccn_EmsExptxRexMsgRec);
			
			// Logging...
			m_Log.logExit(methodName, 1);
		}
	}

	public String UpdateRexMessage(String p_rexExptxNum, String p_rexExptxType, String p_rexSubOrg, String p_rexItem, EntityContainer pContainer, EntityConnection pConnection) throws Exception {
		Vector<DBRecord> aItmList = null;
		Vector<DBRecord> aItmCtryList = null;
		Vector<DBRecord> aPrdList = null; 
		Vector<DBRecord> aPrdCtryList = null;
		String message = "";
		String originalECCNValue = "";
		String optionalECCNValue = "";
		String productId = "";
		String ctryCode = "";
		String itemNum = "";
		
		aItmList = pContainer.GetRecordsByTableName("ems_exptx_itm");
		
		m_Log.logDebug("Item List Size :  "+aItmList.size(),10);
		if(aItmList!=null && aItmList.size()>0){
			for(int i=0;i<aItmList.size();i++){
				DBRecord itm = aItmList.elementAt(i);
				itemNum = (String)itm.GetColumnValueConvertNull("item_num");
				productId = (String)itm.GetColumnValueConvertNull("prod_id");
						
				m_Log.logDebug("Item Num :  "+itemNum,10);
					if(itemNum.equals(p_rexItem)){
						aItmCtryList = pContainer.GetChildRecords(itm.GetKey(), "ems_exptx_itm_ctry");
						m_Log.logDebug("Item Country List Size :  "+aItmCtryList.size(),10);
						
						if(aItmCtryList!=null && aItmCtryList.size()> 0){
							DBRecord itmCtry = aItmCtryList.elementAt(0);
							optionalECCNValue = (String) itmCtry.GetColumnValueConvertNull("eccn_num");
							ctryCode = (String) itmCtry.GetColumnValueConvertNull("ctry_code");
							
							m_Log.logDebug("Item Country eccnNum:  "+optionalECCNValue,10);
							m_Log.logDebug("Item Country CtryCode:  "+ctryCode,10);
							
							if(BusinessUtil.isECCNRollUpApplicable(itm, pConnection, m_Log)){
								m_Log.logDebug("Eccn Rollup Applicable is true...Getting product details  ",10);
								String prodSQL = "select eccn_num from ems_prod_ctry " +
												"where prod_id = :prod_id and ctry_code = :ctry_code and sub_org = :sub_org ";
								// Passing parameters...
								DBRecord eccnRec = new DBRecord("ems_prod_ctry");
								eccnRec.SetColumnValue("prod_id", productId);
								eccnRec.SetColumnValue("ctry_code", ctryCode);	
								eccnRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
								
								// Executing the query...
								m_Log.logDebug(" executing query: "+prodSQL, 1);
								m_Log.logDebug("With values: " + eccnRec.toString(), 15);
								Vector aEccnReclist = null;
								aEccnReclist = TradeSphere.runSelectSql(prodSQL, eccnRec, pConnection);
								m_Log.logDebug("ems_prod_ctry list Size:  "+aEccnReclist.size(),10);
								if (aEccnReclist != null && aEccnReclist.size() > 0) {
									// Read record and return htsDesc which would be updated in ems_exptx_itm table..
									DBRecord eccnRecord = (DBRecord) aEccnReclist.elementAt(0);
									originalECCNValue = (String) eccnRecord.GetColumnValueConvertNull("eccn_num");
									message = "An ATO/PTO Model classified with "+originalECCNValue+ 
											" has a controlled option which has created an invalid roll-up ECCN of ("+optionalECCNValue+")";
								}
							}
							
						}
					}
			}
		}
		return message;
	}
	
	public boolean validateItemsEccn(DBRecordKey pExptxKey, EntityContainer pContainer, RuleExecutionInfo p_RuleExecInfo) throws Exception{
		boolean isRuleFail = false;
		Vector<DBRecord> aItmList = null;
		Vector<DBRecord> aItmCtryList = null;
		DBRecord eccn_EmsExptxRexMsgRec = null;
		String[] aMsgParams;
        int aSetId = 0;
		
		aItmList = pContainer.GetRecordsByTableName("ems_exptx_itm");
        aSetId = ECUtils.GetSetID((String) pExptxKey.GetColumnValue("exptx_type"));
		m_Log.logDebug("Item List Size :  "+aItmList.size(),10);
		if(aItmList!=null && aItmList.size()>0){
			for(int i=0;i<aItmList.size();i++){
				DBRecord itm = aItmList.elementAt(i);
				
				String strExportCtry = null;
				
				
				//Get item exporter country
				strExportCtry = BusinessUtil.getExporterCtry(itm, pContainer, m_Log);
                                                        
				if(strExportCtry == null){
					//aRuleExecInfo
					BusinessUtil.handleRexMsg(aSetId, 9025, itm, p_RuleExecInfo,  pContainer, m_Log);
					continue;
				}
				
				//Get items ECCN and Sub-ECCN record
				String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", strExportCtry);
				
				if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
					// int aSetId = 0;
					boolean countryRecordFound = false;
					
					// aSetId = ECUtils.GetSetID((String) pExptxKey.GetColumnValue("exptx_type"));
							
					aItmCtryList = pContainer.GetChildRecords(itm.GetKey(), "ems_exptx_itm_ctry");
					m_Log.logDebug("Item Country List Size :  "+aItmCtryList.size(),10);
					
					if(aItmCtryList!=null && aItmCtryList.size()> 0){
						for(int j=0;j<aItmCtryList.size();j++){
							DBRecord itmCtry = aItmCtryList.elementAt(j);
							
							String ctryCode = (String) itmCtry.GetColumnValueConvertNull("ctry_code");
							m_Log.logDebug("Item Country CtryCode:  "+ctryCode,10);
							if(ctryCode!=null && ctryCode.equals(strExportCtry)){
								countryRecordFound = true;
								String eccn_num =  (String) itmCtry.GetColumnValueConvertNull("eccn_num");
								String lga_code =  (String) itmCtry.GetColumnValueConvertNull("lga_code");
								m_Log.logDebug("Eccn Number:  "+eccn_num,10);
								if(eccn_num == null || eccn_num.trim().equals("")){
									int rexMessageId = 9021;
									
									// Create new record in ems_exptx_rex_msg
									m_Log.logDebug("Eccn Number is Null or Empty: Creating a rex message and failing the rule.  ",10);
									aMsgParams = new String[5];
									aMsgParams[0] = (String) itm.GetColumnValue("item_num");
									aMsgParams[1] = (String) itm.GetColumnValue("prod_id");
									aMsgParams[2] = strExportCtry;
									aMsgParams[3] = (String) itmCtry.GetColumnValue("eccn_num");
									aMsgParams[4] = (String) itmCtry.GetColumnValue("sub_eccn_num");
									
									p_RuleExecInfo.CreateRexMessage(aSetId, rexMessageId, itm.GetKey(), aMsgParams);
									isRuleFail = true;
									
								}
								
								if(lga_code == null || lga_code.trim().equals("")){
									int rexMessageId = 9022;
									
									// Create new record in ems_exptx_rex_msg
									m_Log.logDebug("LGA Code is Null or Empty: Creating a rex message and failing the rule.  ",10);
									aMsgParams = new String[2];
									aMsgParams[0] = strExportCtry;
									aMsgParams[1] = (String) itm.GetColumnValue("item_num");
									
									p_RuleExecInfo.CreateRexMessage(aSetId, rexMessageId, itm.GetKey(), aMsgParams);
									isRuleFail = true;
									
								}
							}
						}
						
					}
					
					if(!countryRecordFound){
						int rexMessageId = 9020;
						
						// Create new record in ems_exptx_rex_msg
						m_Log.logDebug("Classification is Null or Empty: Creating a rex message and failing the rule.  ",10);
						aMsgParams = new String[3];
						aMsgParams[0] = (String) itm.GetColumnValue("item_num");
						aMsgParams[1] = (String) itm.GetColumnValue("prod_id");
						aMsgParams[2] = strExportCtry;
						
						p_RuleExecInfo.CreateRexMessage(aSetId, rexMessageId, itm.GetKey(), aMsgParams);
						isRuleFail = true;
					}
				}
			}
		}
		return isRuleFail;
	}
} // End Class