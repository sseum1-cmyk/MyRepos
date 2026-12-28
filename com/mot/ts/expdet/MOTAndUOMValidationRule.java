package com.mot.ts.expdet;

import java.util.Vector;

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

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;

/**
 * <pre>
 *	Since MOT and UOM validations are part of the US Create Shipment rule this rule doesn't 
 *	actually run any validation. Since a custom notification is required for MOT and UOM 
 *	related failures this rule will only fail if the US create shipment rule fails 
 *	due to MOT or UOM related issues
 *	This rule must run after the US Create Shipment rule and will be configured to run only 
 *	for shipment transactions.
 *  
 *  <b>Log group:</b> <Mot_MOT_UOM_validation_rule, mot_muvr> <b>Log level:</b> 1 
 *
 *  <b>Detailed design reference:</b> 3.3.9
 *
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    C1546C      06/17/2006   Initial creation
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class MOTAndUOMValidationRule extends GenericRule {
	
	private static String m_ClassName = MOTAndUOMValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.MOTUOM_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}
	
	// Default constructor
	public MOTAndUOMValidationRule() throws Exception {
		super();
	}

	/**
	 * Invokes the Rule for a given transaction for Orders and Shipments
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

		// Variables....
		DBRecordKey anExptxKey = null;
		DBRecord anEmsExptxRexRec = null;
		DBRecord anEmsExptxRexmsgRec = null;
		DBRecord anEmsExptxRexRectmp = null;
		DBRecord aEmsExptxRec = null;
		Object anEmsExptxRexRuleNameObj = null;
		Object anEmsExptxRexRuleStatusObj = null;
		Object anEmsExptxRexmsgECNNObj = null;

		String aRuleName = null;
		String aRuleStatus = null;
		Vector aRexRecList = null;
		Vector aRexmsgRecList = null;
		int intSize = 0;

		try {
			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.MOTUOM_VAL_RULE_DESC);

			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName(
					"ems_exptx").elementAt(0);

			// This rule is used only for shipments...
			String strTransType = null;
			strTransType = (String) aEmsExptxRec.GetColumnValue("exptx_type");
			if (!strTransType.equals(MotProperties.SHIPMENT)) {
				// stop executing rule
				return;
			}

			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());
			// logging
			m_Log.logDebug(" current header (ems_exptx) Record :"
							+ anExptxKey.toString(),1);
			// get ems_exptx_rex records
			aRexRecList = aContainer.GetRecordsByTableName("ems_exptx_rex");

			// If not records found in ems_exptx_rex, this rule can not continue
			// because it is based on the results of US Commerce License Rule
			// records.
			if (aRexRecList != null) {
				intSize = aRexRecList.size();

				m_Log.logDebug(" Found "+ intSize + " items.",1);

				// loop through each product in ems_exptx_rex...
				for (int i = 0; i < aRexRecList.size(); i++) {
					// Retrieving the ems_exptx_rex records to check whether
					// the status of the US commerce license rule, if pass then
					// this rule pass too.
					anEmsExptxRexRec = (DBRecord) aRexRecList.elementAt(i);

					aRuleName = null;

					// Get the rule name and the Status rule from ems_exptx_rex
					// table
					anEmsExptxRexRuleNameObj = null;
					anEmsExptxRexRuleStatusObj = null;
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
						if (aRuleName.equals(MotProperties.RULE_US_CREATE_SHPMNT)
								&& aRuleStatus.equals(MotProperties.RULE_PASS)) {
							// stop executing rule...
							return;
						} else if (aRuleName.equals(MotProperties.RULE_US_CREATE_SHPMNT)
								&& aRuleStatus.equals(MotProperties.RULE_FAIL)) {
							// Hold the DBRecord ems_exptx_rex
							anEmsExptxRexRectmp = anEmsExptxRexRec;
							break;
						}
					}

				} // end For }

			}

			// Get child records from ems_exptx_rex_msg where
			// display_rule_name = 'US Create Shipment Rule'
			intSize = 0;
			if (anEmsExptxRexRectmp != null) {
				aRexmsgRecList = anEmsExptxRexRectmp
						.GetChildRecords("ems_exptx_rex_msg");
			}

			if (aRexmsgRecList != null) {
				intSize = aRexmsgRecList.size();
				m_Log.logDebug(".RuleInvoke(): Found "+ intSize + " items.",1);
				boolean FailRule = false;

				for (int i = 0; i < aRexmsgRecList.size(); i++) {
					// Retrieving the ems_exptx_rex_msg records to check whether
					// the MOTUOM_num or sub_MOTUOM_num are the fields to fix
					String strFieldToFix = null;
					anEmsExptxRexmsgRec = (DBRecord) aRexmsgRecList
							.elementAt(i);
					anEmsExptxRexmsgECNNObj = null;
					anEmsExptxRexmsgECNNObj = anEmsExptxRexmsgRec
							.GetColumnValue("fix_field");

					if (anEmsExptxRexmsgECNNObj != null) {
						strFieldToFix = (String) anEmsExptxRexmsgRec
								.GetColumnValue("fix_field");

						if (strFieldToFix.equals("mot_type")
								|| strFieldToFix.equals("uom")
								|| strFieldToFix.equals("uom_conv_id")
								|| strFieldToFix.equals("conv_factor")) {
							// Retrieving the rex_id value for this rule...
							Number strRexid = (Number) aRuleExecInfo.rexRecord
									.GetColumnValue("rex_id");
							// Calling the function to copy the "message" field
							// to this Rule
							copymessagestoMOT_AND_UOMRule(anEmsExptxRexmsgRec,
									strRexid, aContainer);
							FailRule = true;
						}
					}

				} // End For
				if (FailRule) {
					aRuleExecInfo.rexRecord.SetColumnValue("rule_status",
							MotProperties.RULE_FAIL);
				}
			}

		} catch (Exception e) {
			m_Log.logError(e,1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			// logging...
			m_Log.logPerform("Total time to MOT & UOM Validation rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	/**
	 * Method to copy the messages for the rule US Create Shipment Rule to this
	 * rule if the fix field id mot_type or uom_conv_id or conv_factor or uom...
	 */
	private void copymessagestoMOT_AND_UOMRule(
			DBRecord commerce_EmsExptxRexMsgRec, Number pRexid,
			EntityContainer pContainer) throws Exception {
		DBRecord MOTUOM_EmsExptxRexMsgRec = null;
		// Method name..
		String methodName = "CopymessagestoMOTUOMRule()";
		// logging..
		m_Log.logEntry(methodName, 1);

		if (commerce_EmsExptxRexMsgRec != null) {
			// Create new record in ems_exptx_rex_msg
			MOTUOM_EmsExptxRexMsgRec = new DBRecord("ems_exptx_rex_msg");
			MOTUOM_EmsExptxRexMsgRec = commerce_EmsExptxRexMsgRec
					.CopyRecord(true);
			MOTUOM_EmsExptxRexMsgRec.SetColumnValue("rex_id", pRexid);

			// Insert record in ems_exptx_rex_msg...
			pContainer.InsertRecord(MOTUOM_EmsExptxRexMsgRec);
			// logging...
			m_Log.logExit(methodName, 1);

		}
	}

} // End Class
