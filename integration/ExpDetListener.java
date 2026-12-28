package com.mot.ts.integration;

import java.sql.Timestamp;
import java.util.Vector;
import java.util.HashMap;

import vastera.core.appnotif.MessageRequest;
import vastera.core.appnotif.NotificationCondition;
import vastera.core.appnotif.NotificationParameter;
import vastera.core.appnotif.Subscription;
import vastera.core.appnotif.SubscriptionFilter;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.invoker.SLMarshal_ToXML;
import vastera.core.utils.Configuration;
import vastera.core.utils.VasXMLUtils;
import vastera.sequencemgmt.SequenceManagerProxy;

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.TradeSphere;
import com.mot.ts.util.StopWatch;

/**
 * <pre>
 *  This class is responsible for writing the export det response to the staging table, ems_edi. 
 *  This class must be configured as a subscriptions filter class for the required export
 *  det notifcations (7103, 7104, 7105 and 7106). 
 *
 *  <b>Log group:</b> <Mot_unsolicited_exportdet_response, mot_edl> <b>Log level:</b> 1
 *  
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/25/2006   Initial creation
 *    C18530	  12/16/2010   changes for ex det unsolicite response changes
 *    khw743	  11/08/2011	Added logic to filter MANUAL shipments
 *    C18530	  06/04/2012   changes to populate ems_edi with ems_exptx.exptx_sub_type
 * <pre>
 * 
 */

public class ExpDetListener implements SubscriptionFilter {

	EntityConnection m_Conn;

	private static String m_ClassName = ExpDetListener.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.EXP_DET_LISTENER_LOG_GRP, m_ClassName);
			m_Log.logDebug("static initialization",1);

		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}


	/**
	 * Must be present to implement the interface, however in this case is not
	 * needed.
	 * 
	 * @param configuration
	 *            System Configuration
	 */
	public void ConfigureSubscriptionFilter(Configuration configuration) {
		// Do Nothing

	}

	public boolean FilterMessageRequest(MessageRequest messageRequest,
			Subscription subscription) throws Exception {
		String exptx_num = null;
		String exptx_type = null;
		// C18530 06/04/2012 - change start
		String exptx_sub_type = null;
		// C18530 06/04/2012 - change end
		String sub_org = null;
		// C18530 12/16/2010 - change begin
		String txn_status = null;
		int exec_id = 0;		// #### had null, use the type Integer instead of int?
		// C18530 12/16/2010 - change end
		// logging
		String methodName = "FilterMessageRequest";
		StopWatch timer = new StopWatch();

		m_Log.logEntry(methodName, 1);

		m_Conn = EntityManager.GetDatabaseConnection();


		try {
			timer.start();
			// Check to see if notification was not created by the b2b call
			m_Log.logDebug(" Check to see if notification was not created by the b2b call: " + exptx_num,
					1);

			m_Log.logDebug( " Created by :"
					+ messageRequest.createdBy.toString(),
					1);


			boolean created_by_b2b = false;
			created_by_b2b = DBCache.elementExistsInCache(
					MotProperties.CACHE_MOT_SERVICE_ACCT,
					messageRequest.createdBy);

			m_Log.logDebug(
					" Created by B2B: " + String.valueOf(created_by_b2b),
					1);


			m_Log.logDebug(
					" Retrieving the Transaction keys :",
					1);

			// Retrieve the transaction keys
			NotificationParameter[] parameters = messageRequest.parameters;
			exptx_num = parameters[0].param_value;
			exptx_type = parameters[1].param_value;
			sub_org = parameters[2].param_value;
			// C18530 12/16/2010 - change begin
			txn_status = parameters[3].param_value;
			exec_id = Integer.parseInt(parameters[4].param_value.toString());
			// C18530 12/16/2010 - change end
			// C18530 06/04/2012 - change start
			exptx_sub_type = parameters[5].param_value;
			// C18530 06/04/2012 - change end

			m_Log.logDebug( " EXPTX_NUM :"
					+ exptx_num, 1);

			m_Log.logDebug(
					" EXPTX_TYPE :" + exptx_type,
					1);

			m_Log.logDebug( " SUB_ORG :"
					+ sub_org, 1);

			// C18530 12/16/2010 - change begin
			m_Log.logDebug( " TRANSACTION STATUS: " + txn_status + " ems_exptx_rex.execution_id: " + exec_id, 1);
			// C18530 12/16/2010 - change end

			DBRecordKey dbr_key = new DBRecordKey("ems_exptx");
			dbr_key.SetTableName("ems_exptx");
			dbr_key.SetColumnValue("exptx_num", exptx_num);
			dbr_key.SetColumnValue("exptx_type", exptx_type);
			dbr_key.SetColumnValue("sub_org", sub_org);
			
			if (!created_by_b2b && !BusinessUtil.isManualTransaction(dbr_key, m_Conn, m_Log)) {
				m_Log.logDebug("Get the Transaction status: " + dbr_key.toString(), 1);

				// C18530 12/16/2010 - change begin
				//String status = getTradeSphereStatus(messageRequest);
				String status = txn_status;
				// C18530 12/16/2010 - change end

				// Customize the response
				m_Log.logDebug(" Get the Custom Response RECORD KEY & STATUS :"
						+ dbr_key.toString() + "         " + status, 1);

				// new code added 2010/08/19 by Greg Skluzacek marked GS001 - start

				HashMap configMap = getClientTypeValueData();
				int maxRetries = Integer.parseInt(configMap.get("MAX_RETRIES").toString());
				int sleepTime = Integer.parseInt(configMap.get("SLEEP_TIME").toString());
				m_Log.logDebug("Max Retries: " + maxRetries + " Sleep Time beteewn retries (ms): " + sleepTime, 1);

				int retryCount;

				// C18530 12/16/2010 - change begin
				// String transStatus = getTransHdrStatus(dbr_key);
				// m_Log.logDebug("Pre Loop status is " + transStatus, 1);
				// for (retryCount = 0; retryCount < maxRetries && transStatus.equals("PENDING"); retryCount++) {
				// m_Log.logDebug("Status: " + transStatus + " watiting, before sleeping (ms): " + sleepTime, 1);
				// Thread.sleep(sleepTime);		
				// m_Log.logDebug("Waited after sleeping (ms): " + sleepTime, 1);
				// m_Log.logDebug("Waited for a non-PENDING status " + (retryCount + 1) + " times, status is still " + transStatus, 1);
				// transStatus = getTransHdrStatus(dbr_key);
				// }
				// if (retryCount == maxRetries && transStatus.equals("PENDING")) {
				// m_Log.logDebug("Warning! Status still " + transStatus + "! Waited max retries of: " + maxRetries + " each (ms): " + sleepTime + " and did not get non-PENDING status!!", 1);
				//
				// need to throw an exception here "unable to get non pending status after waiting X ms for Y times"
				//
				// } else {
				// m_Log.logDebug("Waited " + sleepTime + " ms, " + retryCount + " times before finding non-PENDING status of " + transStatus, 1);
				// }
				// GS001 - end

				int transExecId = getTransExecId(dbr_key);
				m_Log.logDebug("Pre Loop trans exec id is " + transExecId + ", wait until trans exec id is equall to or greater than: " + exec_id, 1);
				for (retryCount = 0; retryCount < maxRetries && transExecId < exec_id; retryCount++) {
					m_Log.logDebug("[before sleep (ms): " + sleepTime + "] trans exec id: " + transExecId + " watiting", 3);
					Thread.sleep(sleepTime);		
					m_Log.logDebug("[after sleep (ms): " + sleepTime + "]", 3);
					m_Log.logDebug("Waited " + (retryCount + 1) + " times, for a trans exec id equall to or greater than " + exec_id + ". trans exec id: " + transExecId, 2);
					transExecId = getTransExecId(dbr_key);
					m_Log.logDebug("end loop (new) trans exec id: " + transExecId, 1);
				}
				if (retryCount == maxRetries && transExecId < exec_id) {
					m_Log.logDebug("Warning! trans exec id: " + transExecId + "! Waited max retries of: " + maxRetries + " each (ms): " + sleepTime + " and did not get trans exec id equal to (or greater than) " + exec_id + "!!", 1);
					//
					// need to throw an exception here "unable to get non pending status after waiting X ms for Y times"
					//
				} else {
					m_Log.logDebug("trans exec id of: " + transExecId + " found. Waited " + sleepTime + " ms, " + retryCount + " times.", 1);
				}
				// C18530 12/16/2010 - change ends


				TransactionResult tr = ExpDetResponse.getCustomResponse(dbr_key, status);

				// Serialize the response
				m_Log.logDebug(
						" Serializing the response ",
						1);

				String strSerializedMsg = VasXMLUtils
				.GetElementContents(new SLMarshal_ToXML(tr,
						Object.class, "TransactionResult").AsXMLDoc()
						.getDocumentElement());

				// Insert into ems_edi table
				m_Log.logDebug(
						" Inserting record in ems_edi table ",
						1);
				
				// C18530 06/04/2012 - change start
				insertSerializedResponse(dbr_key, exptx_sub_type, strSerializedMsg, messageRequest);
				// C18530 06/04/2012 - change end

			}
		} catch (Exception e) {
			m_Log.logError(e, 1);

			e.printStackTrace();
		} finally {
			timer.stop();
			m_Log.logPerform("Time to write the response: ", timer, 1);
			m_Log.logExit(methodName, 1);
			EntityManager.FreeConnection(m_Conn);
		}

		return false;
	}

	// private String getTradeSphereStatus(MessageRequest messageRequest)
	// throws Exception {
	// int notif_id = messageRequest.messageId;
	// String methodName = "getTradeSphereStatus";

	// m_Log.logEntry(methodName, 1);
	// m_Log.logDebug( "Notification number "
	// + String.valueOf(notif_id),
	// 1);

	// switch (notif_id) {
	// case MotProperties.EXP_DET_ORDER_PASS: {
	// m_Log.logExit(methodName, 1);
	// return MotProperties.STATUS_OPEN;
	// }
	// case MotProperties.EXP_DET_ORDER_FAIL: {
	// m_Log.logExit(methodName, 1);
	// return MotProperties.STATUS_HOLD;
	// }
	// case MotProperties.EXP_DET_SHPMNT_PASS: {
	// m_Log.logExit(methodName, 1);
	// return MotProperties.STATUS_OPEN;
	// }
	// case MotProperties.EXP_DET_SHPMNT_FAIL: {
	// m_Log.logExit(methodName, 1);
	// return MotProperties.STATUS_HOLD;
	// }
	// default: {
	// return "";
	// }

	// }

	// }

	private Object getHeaderId(String p_EXPTX_NUM, String p_EXPTX_TYPE,
			String p_SUB_ORG) throws Exception {
		Vector aResultsList = null;
		String methodName = "getHeaderId()";

		// logging..
		m_Log.logEntry(methodName, 1);
		// Creating query...
		String strquery = "Select user_number_2 " + " from ems_exptx "
		+ " where exptx_num =:exptx_num and "
		+ " exptx_type =:exptx_type and " + " sub_org = :sub_org";

		DBRecord params = new DBRecord("ems_exptx");
		params.SetColumnValue("exptx_num", p_EXPTX_NUM);
		params.SetColumnValue("exptx_type", p_EXPTX_TYPE);
		params.SetColumnValue("sub_org", p_SUB_ORG);

		// Executing the query...
		aResultsList = TradeSphere.runSelectSql(strquery, params, m_Conn);

		if ((aResultsList == null) || (aResultsList.isEmpty() == true)) {
			return null;
		} else {
			DBRecord HeaderRecord = (DBRecord) aResultsList.elementAt(0);

			m_Log.logExit(methodName, 1);
			return HeaderRecord.GetColumnValue("user_number_2");

		}

	}

	// new code added 2010/08/19 by Greg Skluzacek marked GS001 - start

	// C18530 12/16/2010 - change begin
	// private String getTransHdrStatus(DBRecordKey dbr_key) throws Exception {
	// Vector aResultsList = null;
	// String methodName = "getTransHdrStatus()";

	// // logging..
	// m_Log.logEntry(methodName, 1);
	// // Creating query...
	// String strquery = "Select status " + " from ems_exptx "
	// + " where exptx_num =:exptx_num and "
	// + " exptx_type =:exptx_type and " + " sub_org = :sub_org";

	// String exptx_num = (String) dbr_key.GetColumnValue("exptx_num");
	// String exptx_type = (String) dbr_key.GetColumnValue("exptx_type");
	// String sub_org = (String) dbr_key.GetColumnValue("sub_org");

	// DBRecord params = new DBRecord("ems_exptx");
	// params.SetColumnValue("exptx_num", exptx_num);
	// params.SetColumnValue("exptx_type", exptx_type);
	// params.SetColumnValue("sub_org", sub_org);

	// // Executing the query...
	// aResultsList = TradeSphere.runSelectSql(strquery, params, m_Conn);

	// if ((aResultsList == null) || (aResultsList.isEmpty() == true)) {
	// m_Log.logExit(methodName, 1);
	// return null;
	// } else {
	// DBRecord HeaderRecord = (DBRecord) aResultsList.elementAt(0);

	// m_Log.logExit(methodName, 1);
	// return (String)HeaderRecord.GetColumnValue("status");

	// }

	// }

	private int getTransExecId(DBRecordKey dbr_key) throws Exception {
		Vector aResultsList = null;
		String methodName = "getTransExecId()";

		// logging..
		m_Log.logEntry(methodName, 1);
		// Creating query...
		String strquery = "Select max(execution_id) as max_exec_id from ems_exptx_rex "
			+ " where exptx_num =:exptx_num and exptx_type =:exptx_type and " 
			+ " sub_org = :sub_org";

		String exptx_num = (String) dbr_key.GetColumnValue("exptx_num");
		String exptx_type = (String) dbr_key.GetColumnValue("exptx_type");
		String sub_org = (String) dbr_key.GetColumnValue("sub_org");

		DBRecord params = new DBRecord("ems_exptx_rex");
		params.SetColumnValue("exptx_num", exptx_num);
		params.SetColumnValue("exptx_type", exptx_type);
		params.SetColumnValue("sub_org", sub_org);

		// Executing the query...
		aResultsList = TradeSphere.runSelectSql(strquery, params, m_Conn);

		if ((aResultsList == null) || (aResultsList.isEmpty() == true)) {
			m_Log.logExit(methodName, 1);
			return 0;		// #### cannot return null for an int need to return 0, should we use Integer type here instead of int?
		} else {
			DBRecord MaxValRecord = (DBRecord) aResultsList.elementAt(0);

			m_Log.logDebug("FOUND " + aResultsList.size() + " records", 1);
			m_Log.logDebug("DATA " + MaxValRecord.GetColumnValue("MAX_EXEC_ID"), 1);
			//int exec_id = Integer.parseInt(MaxValRecord.GetColumnValue("max_exec_id").toString());
			Number maxVal = (Number)MaxValRecord.GetColumnValueConvertNull("max_exec_id");
			int exec_id = maxVal!=null?maxVal.intValue():0;

			m_Log.logExit(methodName, 1);
			return exec_id;

		}

	}
	// C18530 12/16/2010 - change end

	private HashMap getClientTypeValueData() throws Exception {
		Vector aResultsList = null;
		String methodName = "ClientTypeValueData()";

		// logging..
		m_Log.logEntry(methodName, 1);
		// Creating query...
		String strquery = "Select client_type_value, " + "user_varchar_1 "
		+ "from ems_clienttype_value "
		+ "where client_type_group = 'EX_DET_DELAY' "
		+ "and client_type = 'UNSOLICITED_RESPONSE' "
		+ "and sub_org = '100'";


		// Executing the query...
		aResultsList = TradeSphere.runSelectSql(strquery, null, m_Conn);

		if ((aResultsList == null) || (aResultsList.isEmpty() == true)) {
			m_Log.logExit(methodName, 1);
			return null;
		} else {
			HashMap configMap = new HashMap();
			for (int j = 0; j < aResultsList.size(); j++) {
				DBRecord ClientTypeRec = (DBRecord) aResultsList.elementAt(j);
				String key = ClientTypeRec.GetColumnValue("client_type_value").toString();
				String value = ClientTypeRec.GetColumnValue("user_varchar_1").toString();
				configMap.put(key, value);        
			}


			m_Log.logExit(methodName, 1);
			return configMap;

		}

	}

	// GS001 - end
	
	// C18530 06/04/2012 - change start
	private void insertSerializedResponse(DBRecordKey dbr_key, String exptx_sub_type,
	// C18530 06/04/2012 - change end
			String strSerializedMsg, MessageRequest messageRequest)
	throws Exception {

		String methodName = "insertSerializedResponse";

		m_Log.logEntry(methodName, 1);
		m_Log.logDebug(
				" Get the next number for edi_id field ",
				1);


		// Get the next sequence number
		long lNextSeqNbr = SequenceManagerProxy
		.getNextValueByName(MotProperties.MOT_RESPONSE_SEQUENCE_NUMBER);

		String strNextNumber = String.valueOf(lNextSeqNbr);

		m_Log.logDebug( " Next edi_id: "
				+ strNextNumber, 1);


		String exptx_num = (String) dbr_key.GetColumnValue("exptx_num");
		String exptx_type = (String) dbr_key.GetColumnValue("exptx_type");
		String sub_org = (String) dbr_key.GetColumnValue("sub_org");

		DBRecord dbr = new DBRecord("ems_edi");
		dbr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		dbr.SetColumnValue("edi_id", strNextNumber);
		dbr.SetColumnValue("edi_type", exptx_type);
		dbr.SetColumnValue("edi_sub_type", exptx_num);
		dbr.SetColumnValue("sent_location", sub_org);
		dbr.SetColumnValue("edi_description", exptx_type.substring(exptx_type
				.indexOf("_") + 1));
		// C18530 06/04/2012 - change start
		dbr.SetColumnValue("user_varchar_1", exptx_sub_type);
		// C18530 06/04/2012 - change end
		m_Log.logDebug(
				" Getting conditions ", 1);

		NotificationCondition nc[] = messageRequest.conditions;
		String b2bsourcesystem = null;
		String erpinstanceid = null;

		for (int i = 0; i < nc.length; i++) {
			if (nc[i].cond_name.equalsIgnoreCase("b2b_source_system")) {
				b2bsourcesystem = nc[i].cond_value;
			}
			if (nc[i].cond_name.equalsIgnoreCase("erp_instance_id")) {
				erpinstanceid = nc[i].cond_value;
			}
		}

		dbr.SetColumnValue("user_number_1", getHeaderId(exptx_num, exptx_type,
				sub_org));

		dbr.SetColumnValue("sent_by", b2bsourcesystem);
		dbr.SetColumnValue("user_varchar_2", erpinstanceid);
		dbr.SetColumnValue("edi_status", MotProperties.STATUS_NEW);
		dbr.SetColumnValue("response_date", new Timestamp(System
				.currentTimeMillis()));
		dbr.SetColumnValue("response_message", strSerializedMsg);

		// Insert record in ems_edi table..
		m_Log.logDebug(
				" Ready to insert record in ems_edi table ",
				1);


		TradeSphere.runInsertSql(dbr, m_Conn);

		m_Log.logDebug(
				" Inserted record in ems_edi table ",
				1);

		m_Log.logExit(methodName, 1);

	}

}
