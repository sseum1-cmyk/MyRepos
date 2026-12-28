package com.mot.ts.expdet;

import java.sql.Timestamp;
import java.util.Calendar;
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
import com.mot.ts.util.TradeSphere;

/**
 * <pre>	
 *  This rule will run on all transaction types (ORDERS and SHIPMENTS).  
 *  It will examine line items on the transaction looking for any References attached to it called PRE_EXPORT_NOTIFICATION 
 *  that have a date defined in the Reference Date field and which is greater than (>) the current system date.
 *  For each line that meets the above criteria the line will be placed on LINE_HOLD in TradeSphere comment of PRE_EXPORT.
 *  
 *  <b>Log group:</b> <Mot_pre_export_validation_rule, mot_pev> <b>Log level:</b> 1-100
 *
 *	to debug add logging to the "Extension Engine" service for the mot_pev log group level 1 to 100
 *  writes to the ExtensionEngine_yyyymmddtttttt.log log file
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      04/14/2016   Initial creation
 * <pre> 
 **/

public class PreExportValidationRule extends GenericRule{
	private static String m_ClassName = PreExportValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.PRE_EXPORT_VALIDATION_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public PreExportValidationRule() throws Exception {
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
		DBRecord dbrMatchingItem;
		String strExptxSubType;
		boolean bDelivery = false;

		Vector vItemList;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", "Pre Export Validation Rule");

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxSubType = (String) dbrExptx.GetColumnValue("exptx_sub_type");
			// obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			m_Log.logDebug("Processing Pre Export Validation Rule for Transaction :" + dbrExptx.GetKey().toString(),1);

			if (strExptxSubType.equals("ORDER")) {
				m_Log.logDebug("This is a Order :" + dbrExptx.GetKey().toString(),1);
			}
			else if (strExptxSubType.equals("DELIVERY")) {
				bDelivery = true;
				m_Log.logDebug("This is a delivery :" + dbrExptx.GetKey().toString(), 2);
			}
			else if (strExptxSubType.equals("SHIPMENT")) {
				m_Log.logDebug("This is a shipment :" + dbrExptx.GetKey().toString(), 2);
			}

			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);


			//Start iterating through the items and try to find the matching Order or Delivery item
			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				boolean isHoldApplicable = BusinessUtil.getApplyHoldPreExportNotification(dbrItem, aContainer, m_Log);
				
				m_Log.logDebug("Decision to put item on HOLD is :  "+isHoldApplicable, 10);
				
					if(isHoldApplicable){
						handleRexMsg(aSetId, 9026, dbrItem, aRuleExecInfo, aContainer, m_Log);
					}
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Pre Export Validation Rule ", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	public static void handleRexMsg(int p_iSetId, int p_iMsgId, DBRecord p_dbrItem, RuleExecutionInfo p_RuleExecInfo, EntityContainer p_Container, LogUtil p_Log) throws Exception {
		String methodName = "handleMsg()";
		p_Log.logEntry(methodName, 1);
			String[] aMsgParams;

		aMsgParams = new String[2];
		aMsgParams[0] = (String) p_dbrItem.GetColumnValue("item_num");
		aMsgParams[1] = (String) p_dbrItem.GetColumnValue("prod_id");
	
		p_RuleExecInfo.CreateRexMessage(p_iSetId, p_iMsgId, p_dbrItem.GetKey(), aMsgParams);

		p_Log.logDebug("Creating Rex record for Item: " + p_dbrItem.GetKey().toString(), 15);

		p_Log.logExit(methodName, 1);

	}
}
