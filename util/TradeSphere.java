package com.mot.ts.util;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Vector;

import vastera.core.applock.AppLockManagerProxy;
import vastera.core.applock.ThreadLockOwner;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntitySQLDescriptor;
import vastera.core.smartelink.SLService;
import vastera.core.smartelink.SLTaskMonitorProxy;
import vastera.core.smartelink.SLThread;
import vastera.core.utils.BusinessKey;

import com.mot.ts.MotProperties;

/**
 * <pre>
 *  This class holds some useful methods that could be used for developing 
 *  TradeSphere specific java solutions.
 *  
 *  Log group: <Mot_utility, mot_util> Log level: 1
 *  
 * <b>Maintenance History:</b>
 *    By          Date        search on    Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006               Intial creation
 *    c18530      08/23/2012  GS20120823   add utility function to validate & clear locks
 * <pre>
 */

public class TradeSphere {

	private static AppLockManagerProxy m_LockProxy;

	private static SLTaskMonitorProxy m_TaskProxy;
	
	private static String m_ClassName = TradeSphere.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			m_TaskProxy = new SLTaskMonitorProxy(new SLService("SLTaskMonitor",
					null));
			m_LockProxy = new AppLockManagerProxy(new SLService(
					"AppLockService", null));
			m_Log = new LogUtil(MotProperties.TRADESPHERE_LOG_GRP, m_ClassName);
			
		} catch (Exception e) {
			m_Log.logError(e, 1);
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	/**
	 * Register the process with the Tradesphere Task Monitor.
	 * 
	 * @param processName
	 *            Name of the task that will be shown on the TradeSphere task
	 *            monitor. Thread id will be prepended to this name before
	 *            registering with the task monitor.
	 * @return taskId Unique id for the task and must be used to unregister the
	 *         task.
	 * @exception RuntimeException
	 *                thrown when there is a problem registering the process
	 */
	public static int registerTsProcess(String processName) {
		String methodName = "registerTsProcess()";
		StringBuffer taskName;
		m_Log.logEntry(methodName, 1);

		int taskId = 0;

		try {
			taskName = new StringBuffer(String.valueOf(SLThread.GetThreadId()));
			taskName.append(":");
			taskName.append(processName);

			taskId = m_TaskProxy.SLRegisterTask(SLThread.GetThreadId(),
					SLThread.GetOperationId(), taskName.toString());

		} catch (Exception e) {
			m_Log.logError(e, 1);
			e.printStackTrace();
			throw new RuntimeException(e);
		}

		m_Log.logExit(methodName, 1);
		return taskId;
	}

	/**
	 * Unregisters the process with the Tradesphere Task Monitor.
	 * 
	 * @param taskId
	 *            Unique task id received by calling registerTsProcess()
	 */
	public static void unregisterTsProcess(int taskId) {
		String methodName = "unregisterTsProcess()";
		m_Log.logEntry(methodName, 1);

		m_TaskProxy.SLUnregisterTask(taskId);

		m_Log.logExit(methodName, 1);
	}

	/**
	 * Method to derive a TradeSphere business key object.
	 * 
	 * @param tableName
	 *            Name of the database table.
	 * @param columnValues
	 *            HashMap containing the primary keys name and value.
	 * @return TradeSphere BusinessKey object.
	 */
	public static BusinessKey getBusinessKey(String tableName,
			HashMap columnValues) {
		String methodName = "getBusinessKey()";
		m_Log.logEntry(methodName, 1);
		BusinessKey busKey;

		busKey = new BusinessKey(columnValues.size() + 1);
		busKey.SetTableName(tableName);

		for (Iterator colIter = columnValues.keySet().iterator(); colIter
				.hasNext();) {
			String columName = (String) colIter.next();
			busKey.SetColumnValue(columName, (String) columnValues
					.get(columName));
		}

		m_Log.logExit(methodName, 1);
		return busKey;
	}

	/**
	 * Method to derive a TradeSphere business key text.
	 * 
	 * @param tableName
	 *            Name of the database table.
	 * @param columnValues
	 *            HashMap containing the primary keys name and value.
	 * @return TradeSphere BusinessKey text.
	 */
	public static String getBusinessKeyText(String tableName,
			HashMap columnValues) {
		String methodName = "getBusinessKeyText()";
		m_Log.logEntry(methodName, 1);
		BusinessKey busKey;

		busKey = getBusinessKey(tableName, columnValues);
		m_Log.logExit(methodName, 1);
		return busKey.GetText();
	}

	/**
	 * Method to derive a TradeSphere DBRecordKey object.
	 * 
	 * @param tableName
	 *            Name of the database table.
	 * @param columnValues
	 *            HashMap containing the primary keys name and value.
	 * @return TradeSphere DBRecordKey object.
	 */
	public static DBRecordKey getDBRecordKey(String tableName,
			HashMap columnValues) throws Exception {
		String methodName = "getDBRecordKey()";
		m_Log.logEntry(methodName, 1);
		String busKey;
		DBRecordKey dbrKey;

		busKey = getBusinessKeyText(tableName, columnValues);
		dbrKey = (DBRecordKey) DBRecord.LoadText(busKey, DBRecordKey.class);

		m_Log.logExit(methodName, 1);
		return dbrKey;
	}

	/**
	 * Returns a DBRecordKey using the BusinessKey object
	 * 
	 * @param busKey
	 *            TradeSphere BusinessKey object
	 * @return TradeSphere DBRecordKey object.
	 * @throws Exception
	 */
	public static DBRecordKey getDBRecordKeyFromBK(BusinessKey busKey)
			throws Exception {
		String methodName = "getDBRecordKeyFromBK()";
		m_Log.logEntry(methodName, 1);
		DBRecordKey dbrKey;

		dbrKey = (DBRecordKey) DBRecord.LoadText(busKey.GetText(),
				DBRecordKey.class);

		m_Log.logExit(methodName, 1);
		return dbrKey;
	}

	/**
	 * Returns a DBRecordKey using the BusinessKey text
	 * 
	 * @param busKey
	 *            TradeSphere BusinessKey text.
	 * @return TradeSphere DBRecordKey object.
	 * @throws Exception
	 */
	public static DBRecordKey getDBRecordKeyFromBKText(String busKey)
			throws Exception {
		String methodName = "getDBRecordKeyFromBKText()";
		m_Log.logEntry(methodName, 1);
		DBRecordKey dbrKey;

		dbrKey = (DBRecordKey) DBRecord.LoadText(busKey, DBRecordKey.class);

		m_Log.logExit(methodName, 1);
		return dbrKey;
	}

	/**
	 * Use this method to retrieve a DBRecord
	 * 
	 * @param tableName
	 *            Table name where the data resides.
	 * @param columnValues
	 *            HashMap containing the primary keys name and value.
	 * @param connection
	 *            EntityConnection object.
	 * @return Retrieved DBRecord object.
	 * @throws Exception
	 */
	public static DBRecord getDBRecord(String tableName, HashMap columnValues,
			EntityConnection connection) throws Exception {
		String methodName = "getDBRecord()";
		m_Log.logEntry(methodName, 1);
		DBRecordKey dbrKey;
		DBRecord dbr;

		dbrKey = getDBRecordKey(tableName, columnValues);
		dbr = DBRecord.Retrieve(dbrKey, connection);

		m_Log.logExit(methodName, 1);
		return dbr;
	}

	/**
	 * Use this method to retrieve a DBRecord using a BusinessKey object
	 * 
	 * @param busKey
	 *            BusinessKey object
	 * @param connection
	 *            EntityConnection object.
	 * @return Retrieved DBRecord object.
	 * @throws Exception
	 */
	public static DBRecord getDBRecordFromBK(BusinessKey busKey,
			EntityConnection connection) throws Exception {
		String methodName = "getDBRecordFromBK()";
		m_Log.logEntry(methodName, 1);
		DBRecord dbr;

		dbr = DBRecord.Retrieve(getDBRecordKeyFromBK(busKey), connection);

		m_Log.logExit(methodName, 1);
		return dbr;
	}

	/**
	 * Use this method to retrieve a DBRecord using a BusinessKey text
	 * 
	 * @param busKey
	 *            BusinessKey text
	 * @param connection
	 *            EntityConnection object.
	 * @return Retrieved DBRecord object.
	 * @throws Exception
	 */
	public static DBRecord getDBRecordFromBKText(String busKey,
			EntityConnection connection) throws Exception {
		String methodName = "getDBRecordFromBKText()";
		m_Log.logEntry(methodName, 1);
		DBRecord dbr;

		dbr = DBRecord.Retrieve(getDBRecordKeyFromBKText(busKey), connection);

		m_Log.logExit(methodName, 1);
		return dbr;
	}

	/**
	 * Gets an application lock using the business key text
	 * 
	 * @param busKey
	 *            TradeSphere business key text
	 * @return boolean indicating whether a lock was ontained (true) or
	 *         not(false)
	 */
	public static boolean requestRowLock(String busKey) {
		String methodName = "requestRowLock()";
		ThreadLockOwner aLockOwner;

		m_Log.logEntry(methodName, 1);

		try {
			aLockOwner = new ThreadLockOwner();

			if (m_LockProxy.IsRowLocked(busKey)) {

				m_Log.logDebug(
						"Lock already exists on: " + busKey,
						1);

				return false;
			} else {
				try {
					m_LockProxy.RequestRowLockWithOwnerInfo(busKey, aLockOwner);

					m_Log.logDebug(
							"Lock obtained on: " + busKey,
							1); 

				} catch (Exception e) {
					m_Log.logError(e, 1);
					e.printStackTrace();
					return false;
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			e.printStackTrace();
			return false;
		} finally {
			m_Log.logExit(methodName, 1);
		}

		return true;
	}

	/**
	 * Releases the application lock using the business key text.
	 * 
	 * @param busKey
	 *            TradeSphere business key text
	 * @return boolean indicating whether the lock was released (true) or
	 *         not(false)
	 */
	public static boolean releaseRowLock(String busKey) {
		String methodName = "releaseRowLock()";
		ThreadLockOwner aLockOwner;

		m_Log.logEntry(methodName, 1);

		try {
			aLockOwner = new ThreadLockOwner();

			m_LockProxy.ReleaseRowLockWithOwnerInfo(busKey, aLockOwner);

			m_Log.logDebug( "Lock released on: "
					+ busKey, 1);
		} catch (Exception e) {
			m_Log.logError(e, 1);
			e.printStackTrace();

			return false;
		} finally {
			m_Log.logExit(methodName, 1);
		}

		return true;
	}

	/**
	 * Use this method to run any select sqls
	 * 
	 * @param sql
	 *            Actual sql statement
	 * @param dbr
	 *            DBRecord with any binding values, pass null if there are no
	 *            input parameter
	 * @param oCon
	 *            EntityConnection object
	 * @return Vector with records of DBRecord object.
	 * @throws Exception
	 */
	public static Vector runSelectSql(String sql, DBRecord dbr,
			EntityConnection oCon) throws Exception {
		String methodName = "runSelectSql()";
		m_Log.logEntry(methodName, 1);

		EntitySQLDescriptor oSQLDesc = new EntitySQLDescriptor(sql);

		Vector results = new Vector();

		oSQLDesc = new EntitySQLDescriptor(sql);

		results = EntityManager.ExecuteQuerySelect(oSQLDesc, dbr, oCon);

		m_Log.logDebug( "Retrieved rows: " 	+ results.size(), 1);
				

		m_Log.logExit(methodName, 1);
		return results;
	}

	/**
	 * Use this method to run any insert sqls
	 * 
	 * @param dbr
	 *            Actual DBRecord to be inserted
	 * @param oCon
	 *            EntityConnection object
	 * @throws Exception
	 */
	public static void runInsertSql(DBRecord dbr, EntityConnection oCon)
			throws Exception {
		String methodName = "runInsertSql()";
		m_Log.logEntry(methodName, 1);

		EntitySQLDescriptor oSQLDesc = dbr.GetSqlDesc(
				DBRecord.DELTA_STATUS_INSERT, null);

		EntityManager.ExecuteQuery(oSQLDesc, dbr, oCon);

		m_Log.logExit(methodName, 1);

	}

	/**
	 * Use this method to run any update sqls
	 * 
	 * @param dbr
	 * @param oCon
	 * @throws Exception
	 */
	public static void runUpdateSql(DBRecord dbr, EntityConnection oCon)
			throws Exception {
		String methodName = "runUpdateSql()";
                int result = 0;
		m_Log.logEntry(methodName, 1);

		EntitySQLDescriptor oSQLDesc = dbr.GetSqlDesc(
				DBRecord.DELTA_STATUS_UPDATE, null);

                m_Log.logDebug("About to run an Update Statement", 1);

                m_Log.logDebug(oSQLDesc.GetSqlText(), 1);
                //m_Log.logDebug("user_varchar_1 is : " + dbr.GetColumnValue("user_varchar_1").toString(),1);

		result = EntityManager.ExecuteQuery(oSQLDesc, dbr, oCon);
                m_Log.logDebug("ExecuteQuery result is: " + result, 1);
		m_Log.logExit(methodName, 1);

	}

	/**
	 * Use this method to run any update or delete sqls
	 * 
	 * @param sql
	 * @param dbr
	 * @param oCon
	 * @return Number of rows updated or deleted
	 * @throws Exception
	 */
	public static int runUpdateDeleteSql(String sql, DBRecord dbr,
			EntityConnection oCon) throws Exception {
		String methodName = "runUpdateDeleteSql()";
		m_Log.logEntry(methodName, 1);

		EntitySQLDescriptor oSQLDesc = new EntitySQLDescriptor(sql);

		int result = 0;

		oSQLDesc = new EntitySQLDescriptor(sql);
                m_Log.logDebug("About to run an UpdateDelete Statement", 1);

                m_Log.logDebug(oSQLDesc.GetSqlText(), 1);
 
		result = EntityManager.ExecuteQuery(oSQLDesc, dbr, oCon);
                m_Log.logDebug("ExecuteQuery result is: " + result, 1);
		m_Log.logExit(methodName, 1);

		return result;
	}

	// **** GS20120823 -- Start
	
	// To call the method below create a scheduler entry with the following setting
	//
	// Title:				MOT: Validate Locks
	// Description:			Validate and clear any invalid locks, can be executed on demand or scheduled
	// Schedule Type:		TradeSphere Component Function
	// Function List:		-None-
	// Compenent:			ComplianceEngine
	// Target Function:		com.mot.ts.util.TradeSphere.validateLocks()
	//
	// User: 		TSADMIN
	// Role:		100:TS_ADMIN
	// Country:		UNITED STATES
	// Company:		-None-
	//
	// Is Active:								false
	// Run On Startup:							false
	// Asynchronous								false
	// Generate Notificaitons On Completion:	false
	// Generate Notificaitons On Failure:		false
	// Generate Events On Completion:			false
	// Generate Events On Failure:				false
	// Store Execution History On Completion:	true
	// Store Execution History On Failure:		true
	// Store Execution Results On Success:		true
	// Max History:								10
	
	public void validateLocks() {
		String methodName = "validateLocks()";
		m_Log.logEntry(methodName, 1);
		
		try {
			m_LockProxy.ValidateLocks();
			m_Log.logDebug("### Validate Locks Executed ###", 1);
		} catch (Exception e) {
			m_Log.logError(e, 1);
		} finally {
			m_Log.logExit(methodName, 1);
		}
	}

	// **** GS20120823 -- End

}
