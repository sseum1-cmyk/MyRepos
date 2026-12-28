package com.mot.ts.expdet;
import java.util.Arrays;
import java.util.Date;
import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.exportcompliance.ECUtils;
import vastera.exportcompliance.license.*;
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

public class CheckICWCountryRule extends GenericRule {
    //Write the code which will check for the ICW Country and the Ultimate Consignee Country
    //If they are same, then do nothing
    //If they are different, then throw a warning message to the user
    //The message will be like "The Ultimate Consignee Country is different from the ICW Country.

    private static String m_ClassName = CheckICWCountryRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.CHECK_ICW_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public CheckICWCountryRule() throws Exception {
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
        String strExptxType;
        DBRecord dbrItem;
        String strItmICWCtry;
        String strItmUltCneeCtry;
        Vector vItemList;

        try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);
			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.CHECK_ICW_RULE_DESC);

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");

            // obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			m_Log.logDebug("Processing ICW-Ult Consignee Check rule for Record :" + dbrExptx.GetKey().toString(),1);

			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);
            for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				//Get item ICW country
				strItmICWCtry = BusinessUtil.getICWCtry(dbrItem, aContainer, m_Log);
				m_Log.logDebug("ICW country: " + strItmICWCtry, 10);

                //Get item Ultimate Consignee country
                strItmUltCneeCtry = BusinessUtil.getUltimateConsigneeCtry(dbrItem, aContainer, m_Log);
                m_Log.logDebug("Ultimate Consignee country: " + strItmUltCneeCtry, 10);

                //Compare the two countries
                if (strItmICWCtry != null && strItmUltCneeCtry != null &&
                    !strItmICWCtry.equals("") && !strItmUltCneeCtry.equals("") &&
                    !strItmICWCtry.equalsIgnoreCase(strItmUltCneeCtry)) {
                    m_Log.logDebug("ICW country and Ultimate Consignee country are different.", 10);
                    //Countries are different, so throw a warning message
                    handleRexMsg(aContainer, dbrItem, 9999, strItmICWCtry, strItmUltCneeCtry, aRuleExecInfo);
                } else {
                    m_Log.logDebug("ICW country and Ultimate Consignee country are the same, so no action required.", 10);
                }
            }

        } catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run ICW-Ult Consignee Check rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
        
    }


	private void handleRexMsg(EntityContainer p_aContainer, DBRecord p_dbrItm, int p_rexMessageId, String p_strItmICWCtry, String p_strUltConsigneeCtry, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "handleRexMsg()";
		m_Log.logEntry(methodName, 1);

		String[] aMsgParams = new String[3];
		m_Log.logDebug("Item Number: " + (String) p_dbrItm.GetColumnValue("item_num"), 10);
		m_Log.logDebug("Item Number: " + (String) p_dbrItm.GetKey().GetColumnValue("item_num"), 10);
	
		aMsgParams[0] = (String) p_dbrItm.GetKey().GetColumnValue("item_num");
		aMsgParams[1] = p_strItmICWCtry;
		aMsgParams[2] = p_strUltConsigneeCtry;

		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID((String) p_aContainer.GetKey().GetColumnValue("exptx_type")), p_rexMessageId, p_dbrItm.GetKey(), aMsgParams);

		
		m_Log.logDebug("Creating "+p_rexMessageId+" for item: " + p_dbrItm.GetKey().toString(), 15);

		m_Log.logExit(methodName, 1);

	}

}
