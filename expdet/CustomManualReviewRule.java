package com.mot.ts.expdet;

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
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;

/**
 * <pre>
 *  This rule will put a HOLD on the transaction if a ctl_value Y is set for 
 *  the ctl_code ManualReview flag in ems_exptx_ptnr_exp table
 *  
 *  <b>Log group:</b> <Mot_Custom_Manual_Review_rule,  mot_cmrr> <b>Log level:</b> 1-100
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      09/25/2017   Initial creation
 * <pre>
 *
 */

public class CustomManualReviewRule extends GenericRule {

	private static String m_ClassName = CustomManualReviewRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.CUSTOM_MANUAL_REVIEW_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public CustomManualReviewRule() throws Exception {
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

		DBRecord dbrExptx = null;
		DBRecord dbrPartner;
		String strExptxType;
		Vector vPartnerList;

		try {
			//Create record in rex table; if TRUE delete previous rex record
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.CUSTOM_MANUAL_REVIEW_RULE_DESC);
			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");

			m_Log.logDebug("Processing Custom Manual Review Rule for Transaction :" + dbrExptx.GetKey().toString(),1);

			vPartnerList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");

			m_Log.logDebug("Total # of Partners: " + vPartnerList.size(), 5);

			for (int i=0; i<vPartnerList.size(); i++) {
				dbrPartner = (DBRecord) vPartnerList.elementAt(i);
				m_Log.logDebug("Processing Partner: " + dbrPartner.GetKey().toString(), 10);
				DBRecord dbrPtnrCtl = BusinessUtil.getTransactionPartnerExpCtl(dbrPartner, MotProperties.MANUAL_REVIEW_FLAG, aContainer, m_Log);
				if(dbrPtnrCtl!=null && ((String) dbrPtnrCtl.GetColumnValue("ctl_value")).equalsIgnoreCase("Y")){
					m_Log.logDebug("Exp Control value for ctl code  "+MotProperties.MANUAL_REVIEW_FLAG+" is :  " + ((String) dbrPtnrCtl.GetColumnValue("ctl_value")), 10);
					//Fail Rule and Insert Rex Message
					handleRexMsg(dbrPartner, strExptxType, aRuleExecInfo);
				}

			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Custom Manual Review rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	private void handleRexMsg(DBRecord p_dbrPartner, String p_strExptxType, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "handleRexMsg()";
		m_Log.logEntry(methodName, 1);

		String[] aMsgParams;
		m_Log.logDebug("Raising Rex Message 9029 for "+MotProperties.MANUAL_REVIEW_FLAG, 10);

		aMsgParams = new String[3];
		aMsgParams[0] = (String) p_dbrPartner.GetColumnValue("ptnr_id");
		aMsgParams[1] = (String) p_dbrPartner.GetColumnValue("ptnr_type");
		aMsgParams[2] = (String) p_dbrPartner.GetColumnValue("ctry_code");

		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID(p_strExptxType), 9029, p_dbrPartner.GetKey(), aMsgParams);

		m_Log.logExit(methodName, 1);

	}
}

