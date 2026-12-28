package com.mot.ts.expdet;

/**
 ************************************************************************************
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1456c      06/23/2006   Initial creation
 *    rkrishn1    12/29/2008   Added to repository (the code was developed offsite)
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>

 ************************************************************************************
 */
import java.util.*;
import java.math.BigDecimal;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityContainer;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;

public class PreCreateShipmentRule extends GenericRule {

	private static String m_ClassName = PreCreateShipmentRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.PRE_CS_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public PreCreateShipmentRule() throws Exception {
		super();
	}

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

		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),
				RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		DBRecordKey anExptxKey = null;
		DBRecord aEmsExptxRec = null;

		HashMap itmOptionMap = new HashMap();
		Vector anItmRecList = null;
		int intSize = 0;
		String exptx_num;
		String exptx_type;
		String sub_org;
		
		try {

			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.PRE_CS_RULE_DESC);

			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName(
					"ems_exptx").elementAt(0);

			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());
			// get header key
			exptx_num = (String) aEmsExptxRec.GetColumnValue("exptx_num");
			exptx_type = (String) aEmsExptxRec.GetColumnValue("exptx_type");
			sub_org = (String) aEmsExptxRec.GetColumnValue("sub_org");

			// logging
			m_Log.logDebug("current header (ems_exptx) Record :"
					+ anExptxKey.toString(), 1);

			// Loop through record in ems_exptx_rex and check if unit value rule
			// or ECCN validation rule
			// or HTS Validation rule failed. If true exit this rule
			if (validatePriorRules(aContainer)) {
				m_Log.logDebug("Exiting due to prior rules failure", 1);
				return;
			}

			// Get records from ems_exptx_itm table..
			anItmRecList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			intSize = anItmRecList.size();

			// logging
			m_Log.logDebug("Found: " + intSize + " items.", 1);

			// Get a list of model and options in a hashmap (key will be model
			// item_num and value will be an arraylist of option item nums)
			for (int i = 0; i < anItmRecList.size(); i++) {
				DBRecord OptionLine = (DBRecord) anItmRecList.elementAt(i);
				Object OptionObj = OptionLine.GetColumnValue("user_varchar_1");
				String OptionRec = null;
				if (OptionObj != null) {
					OptionRec = (String) OptionLine
							.GetColumnValue("user_varchar_1");
				} else {
					OptionRec = "";
				}
				if (OptionRec.equals("Y")) {
					Object mainItemNum = OptionLine
							.GetColumnValue("user_varchar_2");
					ArrayList optionItemList;
					if (itmOptionMap.containsKey(mainItemNum))
						optionItemList = (ArrayList) itmOptionMap
								.get(mainItemNum);
					else
						optionItemList = new ArrayList();
					optionItemList.add(OptionLine.GetColumnValue("item_num"));
					itmOptionMap.put(mainItemNum, optionItemList);

				}
			} // End For..

			// Logic to overide model's ECCN, change options ECCN, defaut
			// options price, adjust models price
			if (itmOptionMap.size() > 0) {

				m_Log
						.logDebug(
								"Entering logic to overide model's ECCN, change options ECCN, defaut options price, adjust models price ",
								1);
				m_Log.logDebug("Total number of items with options: "
						+ itmOptionMap.size(), 1);
				for (Iterator iter = itmOptionMap.keySet().iterator(); iter
						.hasNext();) {
					Object mainItmNum = iter.next();
					ArrayList optList = (ArrayList) itmOptionMap
							.get(mainItmNum);

					m_Log.logDebug("Processing item: " + mainItmNum
							+ ", Total option: " + optList.size(), 1);

					String strFinalECCNItm = getFinalECCNItmNum(aContainer,
							optList, exptx_num, exptx_type, sub_org, mainItmNum);
					String strFinalECCN = strFinalECCNItm.substring(0,
							strFinalECCNItm.indexOf("|"));
					String strDecItm = strFinalECCNItm
							.substring(strFinalECCNItm.indexOf("|") + 1);

					m_Log.logDebug("Final ECCN: " + strFinalECCN
							+ " Deciding Item: " + strDecItm, 1);

					// Update model and options with this final ECCN
					updateModelOptionsECCN(aContainer, optList, exptx_num,
							exptx_type, sub_org, mainItmNum, strFinalECCN);

					// Get the deciding items license decision
					Object finalDecision = getLicenseDecision(aContainer,
							exptx_num, exptx_type, sub_org, strDecItm);
					m_Log.logDebug("Final license decision: " + finalDecision,
							1);

					//If the final decision is LIC_REQ or LIC_EXC_REQ then create the ld_lic record for all the items using the ld_lic 
					//record of the deciding item
					DBRecord ldLicRec = null;
									
					if (finalDecision.equals(MotProperties.LIC_TYP_LIC_EXC_REQ) || finalDecision.equals(MotProperties.LIC_DEC_LIC_REQ)) {
						ldLicRec = getAppliedLicenseRecord(aContainer, exptx_num, exptx_type, sub_org, strDecItm);
					}
						
					// Update model and options with this final decision
					updateModelOptionsLicenseDecision(aContainer, optList,
							exptx_num, exptx_type, sub_org, mainItmNum,
							finalDecision, ldLicRec);

					// Default options customs price to a dollar and adjust
					// models price for each dollar added
					adjustPrices(aContainer, optList, exptx_num, exptx_type,
							sub_org, mainItmNum);
				}
			}

		} catch (Exception e) {

			m_Log.logError(e, 1);

			aResultSet.AddUnexpectedException(e);
		} finally {
			// Set the rule status based on whether any individual records
			// failed a validation
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			// logging...
			m_Log.logPerform("Total time to run the Pre create shipment rule",
					timer, 1);
			m_Log.logExit(methodName, 1);
		}

	}

	private boolean validatePriorRules(EntityContainer aContainer)
			throws Exception {

		String methodName = "validatePriorRules()";
		// logging..
		m_Log.logEntry(methodName, 1);
		String aRuleName = null;
		String aRuleStatus = null;
		Object anEmsExptxRexRuleNameObj = null;
		Object anEmsExptxRexRuleStatusObj = null;
		boolean result = false;

		Vector aRexRecList = aContainer.GetRecordsByTableName("ems_exptx_rex");
		if (aRexRecList != null && aRexRecList.size() != 0) {

			for (int i = 0; i < aRexRecList.size(); i++) {

				DBRecord anEmsExptxRexRec = (DBRecord) aRexRecList.elementAt(i);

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

					m_Log.logDebug(" RULE NAME :"
							+ anEmsExptxRexRuleNameObj.toString()
							+ "  RULE STATUS :"
							+ anEmsExptxRexRuleStatusObj.toString(), 1);

					if (aRuleName.equals(MotProperties.ECCN_VAL_RULE_DESC)
							&& aRuleStatus.equals(MotProperties.RULE_FAIL)) {

						result = true;
					}
					if (aRuleName.equals(MotProperties.HTS_VAL_RULE_DESC)
							&& aRuleStatus.equals(MotProperties.RULE_FAIL)) {
						result = true;
					}
					if (aRuleName
							.equals(MotProperties.UNIT_VALUE_VAL_RULE_DESC)
							&& aRuleStatus.equals(MotProperties.RULE_FAIL)) {

						result = true;
					}

				}

			}
		}
		m_Log.logExit(methodName, 1);
		return result;
	}

	
	private String getFinalECCNItmNum(EntityContainer aContainer,
			ArrayList optList, String exptx_num, String exptx_type,
			String sub_org, Object mainItmNum) throws Exception {

		String methodName = "getFinalECCNItmNum()";
		// logging..
		m_Log.logEntry(methodName, 1);

		HashMap hm = new HashMap();
		hm.put("exptx_num", exptx_num);
		hm.put("exptx_type", exptx_type);
		hm.put("sub_org", sub_org);
		hm.put("item_num", (String) mainItmNum);

		DBRecordKey mainItmKey = TradeSphere
				.getDBRecordKey("ems_exptx_itm", hm);

		m_Log.logDebug("Main item key: " + mainItmKey.toString(), 1);
		// DBRecord dbrMainItm = aContainer.FindRecord(mainItmKey);

		String modelECCN = getModelECCN(aContainer, mainItmKey);
		m_Log.logDebug("Model's ECCN: " + modelECCN, 1);
		String finalEccn = "";
		String decItm = "";

		// If the Main(model) Line item is classified 5A002, the
		// Classification for the Main Line is 5A002,
		// regardless of what the ECCN?s associated with the Options
		// state.
		if (modelECCN.equals("5A002")) {
			finalEccn = "5A002";
			m_Log.logDebug("Model ECCN matched 5A002", 1);
			decItm = (String) mainItmNum;
		}
		// If the Main (model) Line item is classified 5D002, the
		// Classification for the Main Line is 5D002,
		// regardless of what the ECCN?s associated with the Options
		// state.
		else if (modelECCN.equals("5D002")) {
			finalEccn = "5D002";
			decItm = (String) mainItmNum;
			m_Log.logDebug("Model ECCN matched 5D002", 1);
		} else {
			// If the Main Line item is classified with any ECCN other than
			// 5A002 or 5D002,
			// and any of the options classified as 5A002 then the
			// Classification for the Main Line item is 5A002
			decItm = optionsWithECCN("5A002", aContainer, optList, exptx_num,
					exptx_type, sub_org);

			if (decItm != null) {
				finalEccn = "5A002";
				m_Log
						.logDebug(
								"Model ECCN did not match 5A002 or 5D002, but one of the options matched 5A002",
								1);
			} else {
				// If the Main Line item is classified with any ECCN other than
				// 5A002 or 5D002,
				// and any of the options is classified as 5D002 then the
				// Classification for the Main Line item is 5A002
				decItm = optionsWithECCN("5D002", aContainer, optList,
						exptx_num, exptx_type, sub_org);

				if (decItm != null) {
					finalEccn = "5A002";
					m_Log
							.logDebug(
									"Model ECCN did not match 5A002 or 5D002, but one of the options matched 5D002",
									1);
				} else {
					// If the Main Line item is classified with any ECCN other
					// than 5A002 or 5D002,
					// and any of the options is classified as 5A992 then the
					// Classification for the Main Line item is 5A992
					decItm = optionsWithECCN("5A992", aContainer, optList,
							exptx_num, exptx_type, sub_org);

					if (decItm != null) {
						finalEccn = "5A992";
						m_Log
								.logDebug(
										"Model ECCN did not match 5A002 or 5D002, but one of the options matched 5A992",
										1);
					} else {
						finalEccn = modelECCN;
						decItm = (String) mainItmNum;
						m_Log
								.logDebug(
										"Model ECCN did not match any of the criteria",
										1);
					}
				}
			}
		}

		m_Log.logExit(methodName, 1);

		return finalEccn + "|" + decItm;
	}

	private String getModelECCN(EntityContainer aContainer,
			DBRecordKey mainItmKey) throws Exception {

		String methodName = "getModelECCN()";
		// logging..
		m_Log.logEntry(methodName, 1);

		String strECCN = "";

		// Get model ECCN
		Vector itmCtryList = aContainer.GetChildRecords(mainItmKey,
				"ems_exptx_itm_ctry");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			Object oEccn = ((DBRecord) itmCtryList.elementAt(0))
					.GetColumnValue("eccn_num");

			if (oEccn != null)
				strECCN = oEccn.toString();
		}

		m_Log.logExit(methodName, 1);
		return strECCN;
	}

	
	private String optionsWithECCN(String strECCN, EntityContainer aContainer,
			ArrayList optList, String exptx_num, String exptx_type,
			String sub_org) throws Exception {

		String methodName = "optionsWithECCN()";
		// logging..
		m_Log.logEntry(methodName, 1);

		String decItm = null;

		int i = 0;
		while (i < optList.size()) {
			HashMap hmOption = new HashMap();
			hmOption.put("exptx_num", exptx_num);
			hmOption.put("exptx_type", exptx_type);
			hmOption.put("sub_org", sub_org);
			hmOption.put("item_num", (String) optList.get(i));
			DBRecordKey oPtionItmKey = TradeSphere.getDBRecordKey(
					"ems_exptx_itm", hmOption);

			m_Log.logDebug("Option item key: " + oPtionItmKey.toString(), 1);

			Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey,
					"ems_exptx_itm_ctry");

			if (itmCtryList != null && itmCtryList.size() > 0) {
				// There should be only one record for ctry_code US
				Object oEccn = ((DBRecord) itmCtryList.elementAt(0))
						.GetColumnValue("eccn_num");
				
				if (oEccn != null) m_Log.logDebug("Option ECCN: " + oEccn.toString(), 1);
				
				if (oEccn != null && oEccn.toString().equals(strECCN)) {
					decItm = (String) optList.get(i);
					i = 1000;
				}

			}

			i++;
		}

		m_Log.logExit(methodName, 1);
		return decItm;
	}

	private void updateModelOptionsECCN(EntityContainer aContainer,
			ArrayList optList, String exptx_num, String exptx_type,
			String sub_org, Object mainItmNum, String strFinalECCN)
			throws Exception {

		String methodName = "updateModelOptionsECCN()";
		// logging..
		m_Log.logEntry(methodName, 1);

		// Update models ECCN
		updateECCN(aContainer, exptx_num, exptx_type, sub_org, mainItmNum,
				strFinalECCN);

		// Update options ECCN
		int i = 0;
		while (i < optList.size()) {
			updateECCN(aContainer, exptx_num, exptx_type, sub_org, optList
					.get(i), strFinalECCN);
			i++;
		}

		m_Log.logExit(methodName, 1);
	}

	private void updateECCN(EntityContainer aContainer, String exptx_num,
			String exptx_type, String sub_org, Object ItmNum,
			String strFinalECCN) throws Exception {
		String methodName = "updateModelOptionsECCN()";
		// logging..
		m_Log.logEntry(methodName, 1);

		HashMap hmOption = new HashMap();
		hmOption.put("exptx_num", exptx_num);
		hmOption.put("exptx_type", exptx_type);
		hmOption.put("sub_org", sub_org);
		hmOption.put("item_num", (String) ItmNum);
		DBRecordKey oPtionItmKey = TradeSphere.getDBRecordKey("ems_exptx_itm",
				hmOption);

		m_Log.logDebug("Updating ECCN for Item: " + oPtionItmKey.toString(), 1);

		Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey,
				"ems_exptx_itm_ctry");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			DBRecord eccnRec = (DBRecord) itmCtryList.elementAt(0);

			eccnRec.SetColumnValue("user_varchar_1", eccnRec
					.GetColumnValue("eccn_num"));
			eccnRec.SetColumnValue("eccn_num", strFinalECCN);

		}

		m_Log.logExit(methodName, 1);
	}

	private Object getLicenseDecision(EntityContainer aContainer,
			String exptx_num, String exptx_type, String sub_org, Object ItmNum)
			throws Exception {
		String methodName = "getLicenseDecision()";
		// logging..
		m_Log.logEntry(methodName, 1);

		Object licDec = null;

		HashMap hmOption = new HashMap();
		hmOption.put("exptx_num", exptx_num);
		hmOption.put("exptx_type", exptx_type);
		hmOption.put("sub_org", sub_org);
		hmOption.put("item_num", (String) ItmNum);
		DBRecordKey oPtionItmKey = TradeSphere.getDBRecordKey("ems_exptx_itm",
				hmOption);

		Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey,
				"ems_exptx_itm_ld");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			DBRecord eccnRec = (DBRecord) itmCtryList.elementAt(0);

			licDec = eccnRec.GetColumnValue("final_lic_reqd_ind");
		}

		m_Log.logExit(methodName, 1);

		return licDec;
	}
	
	
	private DBRecord getAppliedLicenseRecord(EntityContainer aContainer, String exptx_num, String exptx_type,
			String sub_org, String strDecItm) throws Exception {
		String methodName = "getAppliedLicenseRecord()";
		DBRecord dbr = null;
		
		// logging..
		m_Log.logEntry(methodName, 1);
		
		//Get deciding item's applied license
		HashMap hmOption = new HashMap();
		hmOption.put("exptx_num", exptx_num);
		hmOption.put("exptx_type", exptx_type);
		hmOption.put("sub_org", sub_org);
		hmOption.put("item_num", strDecItm);
		hmOption.put("ctry_code", MotProperties.CTRY_CODE_US);
		hmOption.put("lic_category", MotProperties.LIC_CATEGORY);
		
		DBRecordKey oPtionItmKey = TradeSphere.getDBRecordKey("ems_exptx_itm_ld",	hmOption);
		
		Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey, "ems_exptx_itm_ld_lic");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			dbr = (DBRecord) itmCtryList.elementAt(0);

			m_Log.logDebug("License record found ", 1);
			
		}
		
		
		m_Log.logExit(methodName, 1);
		
		return dbr;
		
	}

	private void updateModelOptionsLicenseDecision(EntityContainer aContainer,
			ArrayList optList, String exptx_num, String exptx_type,
			String sub_org, Object mainItmNum, Object finalDec, DBRecord ldLicRec)
			throws Exception {

		String methodName = "updateModelOptionsLicenseDecision()";
		// logging..
		m_Log.logEntry(methodName, 1);

		// Update models license decision
		updateLicenseDecision(aContainer, exptx_num, exptx_type, sub_org,
				mainItmNum, finalDec, ldLicRec);

		// Update options license decision
		int i = 0;
		while (i < optList.size()) {
			updateLicenseDecision(aContainer, exptx_num, exptx_type, sub_org,
					optList.get(i), finalDec, ldLicRec);
			i++;
		}

		m_Log.logExit(methodName, 1);
	}

	private void updateLicenseDecision(EntityContainer aContainer,
			String exptx_num, String exptx_type, String sub_org, Object ItmNum,
			Object finalDec, DBRecord ldLicRec) throws Exception {
		String methodName = "updateLicenseDecision()";
		// logging..
		m_Log.logEntry(methodName, 1);

		HashMap hmOption = new HashMap();
		hmOption.put("exptx_num", exptx_num);
		hmOption.put("exptx_type", exptx_type);
		hmOption.put("sub_org", sub_org);
		hmOption.put("item_num", (String) ItmNum);
		DBRecordKey oPtionItmKey = TradeSphere.getDBRecordKey("ems_exptx_itm",
				hmOption);
		
		m_Log.logDebug("Updating license decision for Item: " + oPtionItmKey.toString(), 1);
		
		Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey,
				"ems_exptx_itm_ld");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			DBRecord ldRec = (DBRecord) itmCtryList.elementAt(0);

			ldRec.SetColumnValue("final_lic_reqd_ind", finalDec);
			
			if (ldLicRec != null)updateAppliedLicense(aContainer, ldRec, ldLicRec);
					
		}

		m_Log.logExit(methodName, 1);
	}
	
	private void updateAppliedLicense(EntityContainer aContainer, DBRecord ldRec, DBRecord ldLicRec) throws Exception {
		String methodName = "updateAppliedLicense()";
		// logging..
		m_Log.logEntry(methodName, 1);
		
		Vector ldLicList = aContainer.GetChildRecords(ldRec.GetKey(), "ems_exptx_itm_ld_lic");	
		
		if (ldLicList != null && ldLicList.size()> 0) {
			//Delete the existing license decision
			DBRecord curldLicRec = (DBRecord) ldLicList.elementAt(0);
			
			m_Log.logDebug("Deleting applied license: " + curldLicRec.toString(), 2);
			
			aContainer.DeleteRecordByKey(curldLicRec.GetKey());
		}
				
		//Create the new ld_lic by copying the ld_lic of the item with the overriding eccn
		DBRecord newldLic = ldLicRec.CopyRecord(true);
		
		//Change the item number on the new ld_lid
		newldLic.SetColumnValue("item_num", ldRec.GetColumnValue("item_num"));
		
		m_Log.logDebug("Inserting applied license: " + newldLic.toString(), 2);
		aContainer.InsertRecord(newldLic);
		
		m_Log.logExit(methodName, 1);
		
	}

	private void adjustPrices(EntityContainer aContainer, ArrayList optList,
			String exptx_num, String exptx_type, String sub_org,
			Object mainItmNum) throws Exception {
		String methodName = "adjustPrices()";
		// logging..
		m_Log.logEntry(methodName, 1);

		HashMap hm = new HashMap();
		hm.put("exptx_num", exptx_num);
		hm.put("exptx_type", exptx_type);
		hm.put("sub_org", sub_org);
		hm.put("item_num", (String) mainItmNum);
		DBRecordKey oItmKey = TradeSphere.getDBRecordKey("ems_exptx_itm", hm);

		DBRecord modelRec = aContainer.FindRecord(oItmKey);

		Number itmExtPric = (Number) modelRec.GetColumnValue("conv_ext_pric");
		Number itmCustomsPric = (Number) modelRec
				.GetColumnValue("val_nchg_ext_pric");

		double dExtPrice = 0;
		double dCustomPrice = 0;

		if (itmExtPric != null)
			dExtPrice = itmExtPric.doubleValue();
		if (itmCustomsPric != null)
			dCustomPrice = itmCustomsPric.doubleValue();
		
		//Derive the price to be subtracted from main item. For each option subtract 0.0001 from main item 
		BigDecimal bd = new BigDecimal(0.0001);
		bd.setScale(4, BigDecimal.ROUND_HALF_UP);
		bd.multiply(new BigDecimal(optList.size()));
		m_Log.logDebug("Amount to be subtracted from item: "+ mainItmNum.toString()+ " IS :" +  bd, 1);
		
		BigDecimal bd1;
		
		if (dExtPrice > 0) {
			//Storing the current value in erp_number_1 and will be reset in post create shipment rule
			modelRec.SetColumnValue("erp_number_1", modelRec.GetColumnValue("conv_ext_pric"));
			
			bd1 = new BigDecimal(dExtPrice);
			bd1.setScale(4, BigDecimal.ROUND_HALF_UP);
			bd1.subtract(bd);
			m_Log.logDebug("Updating conv_ext_price of item: "+ mainItmNum.toString()+ " TO :" +  bd1, 1);
			modelRec.SetColumnValue("conv_ext_pric", bd1);
			
		} else if (dCustomPrice > 0) {
			//Storing the current value in erp_number_2 and will be reset in post create shipment rule
			modelRec.SetColumnValue("erp_number_2", modelRec.GetColumnValue("val_nchg_ext_pric"));
			
			bd1 = new BigDecimal(dCustomPrice);
			bd1.setScale(4, BigDecimal.ROUND_HALF_UP);
			bd1.subtract(bd);
			m_Log.logDebug("Updating val_nchg_ext_pric of item: "+ mainItmNum.toString()+ " TO :" +  bd1, 1);
			modelRec.SetColumnValue("val_nchg_ext_pric", bd1);
		}

		int i = 0;
		while (i < optList.size()) {
			HashMap hmOption = new HashMap();
			hmOption.put("exptx_num", exptx_num);
			hmOption.put("exptx_type", exptx_type);
			hmOption.put("sub_org", sub_org);
			hmOption.put("item_num", (String) optList.get(i));
			DBRecordKey oPtionItmKey = TradeSphere.getDBRecordKey(
					"ems_exptx_itm", hmOption);
			m_Log.logDebug("Updating price to 0.0001 for option: " + oPtionItmKey.toString(), 1);
			DBRecord dbrOptionItm = aContainer.FindRecord(oPtionItmKey);
			dbrOptionItm.SetColumnValue("conv_ext_pric", new Double(0.0001));
			i++;
		}

		m_Log.logExit(methodName, 1);
	}
}
