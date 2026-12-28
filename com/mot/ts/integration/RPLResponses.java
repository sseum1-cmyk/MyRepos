package com.mot.ts.integration;

import java.util.Date;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.invoker.SLMarshal_ToXML;
import vastera.core.utils.VasXMLUtils;
import vastera.sequencemgmt.SequenceManagerProxy;

import com.mot.ts.MotProperties;
import com.mot.ts.exception.ConfigException;
import com.mot.ts.exception.CouldNotGetLockException;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  This is to address the scenarios where the partner screening was done in TradeSphere 
 *  without being initiated by an external system via the B2B API call or a partner hold 
 *  was released in TradeSphere.  A job (MOT:RPL Unsolicited Responses) will be created in scheduler to 
 *  run this program.
 *  
 *  Below are the scenarios when a response must be sent back to the source system in an asynchronous mode:
 *  	1. When RPL updates from the government are loaded in TradeSphere screening is invoked 
 *  	   automatically and a potential match is found
 *  	2. TradeSphere users can manually trigger screening from the Partner UIs
 *  	3. TradeSphere users can release a partner hold by overiding the RPS engine decision 
 *  	   to 'Not a restricted party'
 *  	4. TradeSphere users can confirm that the partner 'Is a restricted party'
 *  
 *  <b>Log group:</b> <Mot_unsolicited_rpl_response, mot_rplr> <b>Log level:</b> 1
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/01/2006   	Initial creation
 *    khw743	  11/08/2011	Added logic to filter manually created partners
 * <pre>
 * 
 */

public class RPLResponses {

	EntityConnection m_aConnection;

	int m_taskID;

	Date m_systemDate;

	Date m_nextSelectDate;

	String m_nextSelectDateStr;

	private static String m_ClassName = RPLResponses.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of m_Log class
			m_Log = new LogUtil(MotProperties.RPL_RESPONSES_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Method called to start process...
	public void startPartnerResponseProcess() throws Exception {
		String methodName = "startPartnerResponseProcess()";
		DBRecordKey aClientTypeKey = null;
		DBRecord aClientTypeRec = null;
		boolean locked = false;
		Vector atcm_crpList = new Vector();

		m_Log.logEntry(methodName, 1);
		
		try {

			startup();

			aClientTypeRec = selectClientTypeValueData();

			aClientTypeKey = aClientTypeRec.GetKey();

			// Request for lock on the record, we want to update..
			locked = TradeSphere.requestRowLock(aClientTypeKey.toString());

			if (!locked) {
				// Could not get the lock, stop execution..
				throw new CouldNotGetLockException(aClientTypeKey.toString());
			}
			
			// If Configured date is null throw exception..
			if (aClientTypeRec.GetColumnValue("user_date_1") == null) {
				// If no client type value data throw exception..
				throw new ConfigException(
						"Configuration (user_date_1) doesn't exist for RPL response program: "
								+ aClientTypeKey.toString());
			} else {
				// Get the Time to perform the queries..
				m_nextSelectDateStr = (String) aClientTypeRec
						.GetColumnValue("user_date_1");
				m_nextSelectDate = (Date) aClientTypeRec
						.GetColumnValue("user_date_2");
			}

			// Get data from tcm_crps table
			atcm_crpList = selectTcmCrpsData();

			// Process tcm_crps records..
			m_Log.logDebug("Total rows returned: "
					+ atcm_crpList.size(), 1);
					

			for (int i = 0; i < atcm_crpList.size(); i++) {
				Object CreatedByObj = null;
				Object DecisionDateObj = null;
				Object MatchDecObj = null;
				Object b2bObj = null;
				String strCreatedBy = null;
				String strMatchDec = null;
				String strPntrID = null;
				String strPntrType = null;
				String strSubOrg = null;
				String strb2bsourcesystem = null;
				Date aDecDate = null;
				// Get record from tcm_crps table...
				DBRecord dbrTcmCrps = (DBRecord) atcm_crpList.elementAt(i);

				// Get the partner id and partner type from tcm_crps table
				// record..
				strPntrID = (String) dbrTcmCrps.GetColumnValue("ptnr_id");
				strPntrType = (String) dbrTcmCrps.GetColumnValue("ptnr_type");
				strSubOrg = (String) dbrTcmCrps.GetColumnValue("sub_org");

				// Get the data from ems_ptnr table
				// Get who created the record in tcm_crps table...
				CreatedByObj = dbrTcmCrps.GetColumnValue("created_by");
				// Get the decision...
				MatchDecObj = dbrTcmCrps.GetColumnValue("match_decision");

				if (CreatedByObj != null) {
					strCreatedBy = (String) dbrTcmCrps.GetColumnValue("created_by");
				} else {
					strCreatedBy = "";
				}
				if (MatchDecObj != null) {
					strMatchDec = (String) dbrTcmCrps.GetColumnValue("match_decision");
				} else {
					strMatchDec = "";
				}
				m_Log.logDebug(" Record to insert " + strPntrID
						+ " " + strPntrType,
						1);
						
				// Check to see if the partner was created in TradeSphere
				// manually
				// by checking for a non null value in
				// ems_ptnr.b2b_source_system
				b2bObj = null;
				b2bObj = dbrTcmCrps.GetColumnValue("b2b_source_system");
				String strErpInstanceId = (String) dbrTcmCrps.GetColumnValue("erp_instance_id");
				if (b2bObj != null) {
					strb2bsourcesystem = (String) dbrTcmCrps.GetColumnValue("b2b_source_system");
				}

				m_Log.logDebug(
						"Check to see if the screening was initiated by interface user (b2b call) ",
						1);
				
				if (DBCache.elementExistsInCache(MotProperties.CACHE_MOT_SERVICE_ACCT, strCreatedBy)) {
					DecisionDateObj = dbrTcmCrps.GetColumnValue("decision_date");
								
					if (DecisionDateObj != null) {
						aDecDate = (Date) dbrTcmCrps.GetColumnValue("decision_date");
						m_Log.logDebug("Comparing Dates ", 1);
								
						if (aDecDate.before(m_nextSelectDate)) {
							m_Log.logDebug(" Decision date is not older that Next selectTime ",	1);
											
							continue;
						}
					} else {
						continue;
					}

					if (!strMatchDec.equals("N") && !strMatchDec.equals("Y")) {
						m_Log.logDebug(" Match decision: " + strMatchDec, 1);
						continue;
					}
					m_Log.logDebug(" Match decision sent to be inserted into EMS_EDI table: " + strMatchDec, 1);
					// Write Response to staging table, InsertRecord in ems_edi table..
					m_Log.logDebug(" Record to insert " + strPntrID + " " + strPntrType, 1);
							
					insertRecordInEDItable(strPntrID, strPntrType, strSubOrg, strMatchDec, strb2bsourcesystem, strErpInstanceId);

				} else {
					// Write Response to staging ems_edi table, InsertRecord in ems_edi table..
					m_Log.logDebug(" Record to insert " + strPntrID + " " + strPntrType, 1);
							
					// Insert record in
					insertRecordInEDItable(strPntrID, strPntrType, strSubOrg, strMatchDec, strb2bsourcesystem, strErpInstanceId);
				}
			} // End For

			// If no more records...Update record from
			// ems_clienttype_value..
			m_Log.logDebug(" Record to update key..  "
					+ aClientTypeKey.toString(),
					1);
					
			aClientTypeRec.SetColumnValue("user_date_1", m_systemDate);
			aClientTypeRec.SetColumnValue("user_date_2", null);
			updateClientTypeValueRec(aClientTypeRec, aClientTypeKey);
			m_Log.logDebug(
					" Updated record in ems_clienttype_value table..  ",
					1);
					

		} catch (Exception e) {
			m_Log.logError(e, 1);
		} finally {
			// Release lock..
			if (locked) {
				m_Log.logDebug("Releasing lock on:"
						+ aClientTypeKey.toString(),
						1);
						
				TradeSphere.releaseRowLock(aClientTypeKey.toString());
			}

			// Unregister process
			TradeSphere.unregisterTsProcess(m_taskID);

			// Free connection
			EntityManager.FreeConnection(m_aConnection);
			
			m_Log.logExit(methodName, 1);
		}

	}

	private void startup() throws Exception {

		String methodName = "startup";
		// logging..

		m_Log.logEntry(methodName, 1);
		m_aConnection = EntityManager.GetDatabaseConnection();

		// call the registerTsProcess so it is registered in the task
		// monitor...
		m_taskID = TradeSphere.registerTsProcess(MotProperties.RPL_RESPONSES_TASK_NAME);

		// Store the current time
		m_systemDate = new Date(System.currentTimeMillis());

		m_Log.logExit(methodName, 1);
				

	}

	/**
	 * Method to used to select
	 * records from ems_clienttype_value table, where client_type_group =
	 * 'BATCH_PROCESSES' and client_type = 'PARTNER_PROCESSES' and
	 * client_type_value = 'SCREENING_UPDATES'
	 */
	private DBRecord selectClientTypeValueData() throws Exception {

		Vector aResultsList = null;
		String methodName = "selectClientTypeValueData()";

		m_Log.logEntry(methodName, 1);

		String strClientTypeQuery = "Select sub_org, client_type_group, "
				+ "client_type, client_type_value, " + "description, "
				+ "TO_CHAR(user_date_1, '" + MotProperties.MOT_DATE_FORMAT
				+ "') as user_date_1, " + "user_date_1 as user_date_2 "
				+ "from ems_clienttype_value "
				+ "where client_type_group = :client_type_group "
				+ "and client_type = :client_type "
				+ "and client_type_value = :client_type_value";

		m_Log.logDebug(
				" Query to retrieve data from ems_clienttype_value    "
						+ strClientTypeQuery,
				1);
				
		DBRecord ClientTypeRec = new DBRecord("ems_clienttype_value");
		ClientTypeRec.SetColumnValue("client_type_group", "BATCH_PROCESSES");
		ClientTypeRec.SetColumnValue("client_type", "PARTNER_PROCESSES");
		ClientTypeRec.SetColumnValue("client_type_value", "SCREENING_UPDATES");

		// Execute the query...
		aResultsList = TradeSphere.runSelectSql(strClientTypeQuery,
				ClientTypeRec, m_aConnection);
		// logging

		if (aResultsList == null || aResultsList.size() == 0) {
			m_Log.logDebug(
					"Config data not found, throwing exception",
					1);
					

			throw new ConfigException(
					"Configuration doesn't exist for RPL response program");

		} else {
			// returns the DBRecord

			DBRecord aResultRec = (DBRecord) aResultsList.elementAt(0);
			aResultRec.SetTableName("ems_clienttype_value");

			// logging
			m_Log.logDebug(" *** DATA FOUND *** ",
					1);
					
			m_Log.logExit(methodName, 1);
			return aResultRec;
		}

	}

	/**
	 * Method to used to select
	 * records from tcm_crps table, where tcm_crps.created_date >=
	 * ems_clienttype_value.user_date_1 or tcm_crps.decision_date >=
	 * ems_clienttype_value.user_date_1
	 */
	private Vector selectTcmCrpsData() throws Exception {
		// Select data from ems_ptnr and tcm_crps tables...
		Vector aResultsList = new Vector();
		// Method name
		String methodName = "selectTcmCrpsData()";

		// logging..
		m_Log.logEntry(methodName, 1);

		String strClientTypeQuery = null;
		// Creating query
		strClientTypeQuery = "select tcm_crps.created_by as created_by,"
				+ " tcm_crps.decision_date as decision_date, "
				+ " tcm_crps.match_decision as match_decision,"
				+ " tcm_crps.ptnr_id as ptnr_id, "
				+ " tcm_crps.ptnr_type as ptnr_type,"
				+ " ems_ptnr.status as status, "
				+ " ems_ptnr.b2b_source_system as b2b_source_system, "
				+ " ems_ptnr.sub_org as sub_org, "
				+ " ems_ptnr.user_varchar_5 as erp_instance_id "
				+ " from ems_ptnr inner join tcm_crps"
				+ " on (ems_ptnr.ptnr_id = tcm_crps.ptnr_id "
				+ " and ems_ptnr.ptnr_type = tcm_crps.ptnr_type "
				+ " and ems_ptnr.sub_org = tcm_crps.sub_org "
				+ " AND ems_ptnr.b2b_source_system IS NOT NULL "
				+ " AND ems_ptnr.b2b_source_system != 'MANUAL')"
				+ " where is_current_flg = 'Y' and ptnr_table_name = 'ems_ptnr'"
				+ " and tcm_crps.created_by != 'TSADMIN'"	//this is to exclude results created by RPL Pending queue
				+ " and (tcm_crps.created_date >= to_date('"
				+ m_nextSelectDateStr + "', '" + MotProperties.MOT_DATE_FORMAT
				+ "') " + " or tcm_crps.decision_date >= to_date('"
				+ m_nextSelectDateStr + "', '" + MotProperties.MOT_DATE_FORMAT
				+ "'))";
		m_Log.logDebug("Executing Sql: " + strClientTypeQuery, 1);
		aResultsList = TradeSphere.runSelectSql(strClientTypeQuery, null, m_aConnection);

		m_Log.logExit(methodName, 1);

		return aResultsList;

	}

	/**
	 * Method to used to update the
	 * column user_date_1 with the systime for the record in ems_clienttype
	 * value table
	 */
	private void updateClientTypeValueRec(DBRecord RecToUpdate,
			DBRecordKey p_ClientTypeKey) throws Exception {
		// method name...
		String methodName = "UpdateClientTypeValueRec()";
		// logging..
		m_Log.logEntry(methodName, 1);

		// Update Record...
		m_Log.logDebug("Executing query to update",
				1);
				
		TradeSphere.runUpdateSql(RecToUpdate, m_aConnection);
		m_Log.logDebug("Update executed successfully",
				1);
				

		m_Log.logExit(methodName, 1);
	}

	/**
	 * Method to used to insert
	 * records in ems_edi table... inserting in the column "response_message" an
	 * object of the type PartnerResponse...
	 */
	private void insertRecordInEDItable(String p_partnerid,
			String p_partnertype, String p_sub_org, String p_MatchDec,
			String p_b2bsourcesystem, String p_erpInstanceId) throws Exception {

		// method name
		String methodName = "InsertRecordonEDItable()";
		// logging..
		m_Log.logEntry(methodName, 1);
		String strEdiStatus = null;

		if (p_MatchDec.equals("Y")) {
			strEdiStatus = MotProperties.RPL_RESPONSES_FAIL;
		} else if (p_MatchDec.equals("N")) {
			strEdiStatus = MotProperties.RPL_RESPONSES_PASS;
		} else if (p_MatchDec.equals("C") || p_MatchDec.equals("D")) {
			strEdiStatus = MotProperties.RPL_RESPONSES_PENDING;
		}
		m_Log.logDebug("strEdiStatus : 	"+strEdiStatus,1);
		// Insert Record in ems_edi table...

		PartnerResponse PartnerObj = new PartnerResponse();
		PartnerObj.setPartnerIdValue(p_partnerid);
		PartnerObj.setPartnerTypeValue(p_partnertype);
		PartnerObj.setPartnerStatusValue(strEdiStatus);

		// Get the next sequence number
		long lNextSeqNbr = 0;
		lNextSeqNbr = SequenceManagerProxy
				.getNextValueByName(MotProperties.MOT_RESPONSE_SEQUENCE_NUMBER);

		String strNextNumber = String.valueOf(lNextSeqNbr);

		DBRecord dbr = new DBRecord("ems_edi");
		dbr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		dbr.SetColumnValue("edi_id", strNextNumber);
		dbr.SetColumnValue("edi_type", p_partnertype);
		dbr.SetColumnValue("edi_sub_type", p_partnerid);
		dbr.SetColumnValue("sent_location", p_sub_org);
		dbr.SetColumnValue("edi_description", "CUSTOMER");
		dbr.SetColumnValue("sent_by", p_b2bsourcesystem);
		dbr.SetColumnValue("user_varchar_2", p_erpInstanceId);
		dbr.SetColumnValue("edi_status", "NEW");
		dbr.SetColumnValue("response_date",
				new Date(System.currentTimeMillis()));

		// Actual response message. It will be a java object serialized into a
		// clob

		String strSerializedMsg = VasXMLUtils
				.GetElementContents(new SLMarshal_ToXML(PartnerObj,
						Object.class, "PartnerResponse").AsXMLDoc()
						.getDocumentElement());

		dbr.SetColumnValue("response_message", strSerializedMsg);
		// Insert record in ems_edi table..
		TradeSphere.runInsertSql(dbr, m_aConnection);
		// logging..
		m_Log.logExit(methodName, 1);

	}

} // End class..
