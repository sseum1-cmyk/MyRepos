package com.mot.ts.expdet;

import java.util.*;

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


/**
 ************************************************************************************
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1456c      06/23/2006   Initial creation
 *    rkrishn1    12/29/2008   Added to repository (the code was developed offsite)
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">
 * Detailed design document</a>
 ************************************************************************************
 */

public class PostCreateShipmentRule extends GenericRule {

	private static String m_ClassName = PostCreateShipmentRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.POST_CS_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public PostCreateShipmentRule() throws Exception {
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
					MotProperties.POST_CS_RULE_DESC);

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
								"Entering logic to switch model's ECCN, change options ECCN, change options price, adjust models price back",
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

					// Update model and options with their original ECCN
					updateModelOptionsECCN(aContainer, optList, exptx_num,
							exptx_type, sub_org, mainItmNum);

					// Update model and options with their original decision
					//updateModelOptionsLicenseDecision(aContainer, optList,exptx_num, exptx_type, sub_org, mainItmNum);

					// Default options price back to null and adjust
					// models price using erp_number1 or erp_number_2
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
			m_Log.logPerform("Total time to run the Post create shipment rule",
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

	
	private void updateModelOptionsECCN(EntityContainer aContainer,
			ArrayList optList, String exptx_num, String exptx_type,
			String sub_org, Object mainItmNum)
			throws Exception {

		String methodName = "updateModelOptionsECCN()";
		// logging..
		m_Log.logEntry(methodName, 1);

		// Update models ECCN
		updateECCN(aContainer, exptx_num, exptx_type, sub_org, mainItmNum);

		// Update options ECCN
		int i = 0;
		while (i < optList.size()) {
			updateECCN(aContainer, exptx_num, exptx_type, sub_org, optList.get(i));
			i++;
		}

		m_Log.logExit(methodName, 1);
	}

	private void updateECCN(EntityContainer aContainer, String exptx_num,
			String exptx_type, String sub_org, Object ItmNum) throws Exception {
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

		m_Log.logDebug("Updating ECCN of: " + oPtionItmKey.toString(), 1);

		Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey,
				"ems_exptx_itm_ctry");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			DBRecord eccnRec = (DBRecord) itmCtryList.elementAt(0);

			eccnRec.SetColumnValue("user_varchar_2", eccnRec.GetColumnValue("eccn_num"));
			eccnRec.SetColumnValue("eccn_num", eccnRec.GetColumnValue("user_varchar_1"));
			eccnRec.SetColumnValue("user_varchar_1", eccnRec.GetColumnValue("user_varchar_2"));
			eccnRec.SetColumnValue("user_varchar_2", null);

		}

		m_Log.logExit(methodName, 1);
	}

	private void updateModelOptionsLicenseDecision(EntityContainer aContainer,
			ArrayList optList, String exptx_num, String exptx_type,
			String sub_org, Object mainItmNum)
			throws Exception {

		String methodName = "updateModelOptionsLicenseDecision()";
		// logging..
		m_Log.logEntry(methodName, 1);

		// Update models license decision
		updateLicenseDecision(aContainer, exptx_num, exptx_type, sub_org,
				mainItmNum);

		// Update options license decision
		int i = 0;
		while (i < optList.size()) {
			updateLicenseDecision(aContainer, exptx_num, exptx_type, sub_org,
					optList.get(i));
			i++;
		}

		m_Log.logExit(methodName, 1);
	}

	private void updateLicenseDecision(EntityContainer aContainer,
			String exptx_num, String exptx_type, String sub_org, Object ItmNum) throws Exception {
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

		m_Log.logDebug("Updating license dec of: " + oPtionItmKey.toString(), 1);
		
		Vector itmCtryList = aContainer.GetChildRecords(oPtionItmKey,
				"ems_exptx_itm_ld");

		if (itmCtryList != null && itmCtryList.size() > 0) {
			// There should be only one record for ctry_code US
			DBRecord eccnRec = (DBRecord) itmCtryList.elementAt(0);

			eccnRec.SetColumnValue("user_varchar_2", eccnRec.GetColumnValue("final_lic_reqd_ind"));
			eccnRec.SetColumnValue("final_lic_reqd_ind", eccnRec.GetColumnValue("user_varchar_1"));
			eccnRec.SetColumnValue("user_varchar_1", eccnRec.GetColumnValue("user_varchar_2"));
			eccnRec.SetColumnValue("user_varchar_2", null);

		}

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

		Number itmExtPric = (Number) modelRec.GetColumnValue("erp_number_1");
		Number itmCustomsPric = (Number) modelRec
				.GetColumnValue("erp_number_2");

		double dExtPrice = 0;
		double dCustomPrice = 0;

		if (itmExtPric != null)
			dExtPrice = itmExtPric.doubleValue();
		if (itmCustomsPric != null)
			dCustomPrice = itmCustomsPric.doubleValue();

		if (dExtPrice > 0) {
			m_Log.logDebug("Setting conv_ext_pric of item: "+oItmKey.toString() + " TO: " + dExtPrice, 1);
			modelRec.SetColumnValue("conv_ext_pric", modelRec.GetColumnValue("erp_number_1"));
			modelRec.SetColumnValue("erp_number_1", null);
			
		} else if (dCustomPrice > 0) {
			m_Log.logDebug("Setting val_nchg_ext_pric of item: "+oItmKey.toString() + " TO: " + dCustomPrice, 1);
			modelRec.SetColumnValue("val_nchg_ext_pric", modelRec.GetColumnValue("erp_number_2"));
			modelRec.SetColumnValue("erp_number_2", null);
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
			m_Log.logDebug("Option item key: " + oPtionItmKey.toString(), 1);
			DBRecord dbrOptionItm = aContainer.FindRecord(oPtionItmKey);
			m_Log.logDebug("Setting conv_ext_pric to 0 for option: "+oPtionItmKey.toString(), 1);
			dbrOptionItm.SetColumnValue("conv_ext_pric", new Double(0));
			i++;
		}

		m_Log.logExit(methodName, 1);
	}
}