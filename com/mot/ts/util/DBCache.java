package com.mot.ts.util;

import java.util.StringTokenizer;
import java.util.Vector;

import vastera.common.dBCache.dBCache;
import vastera.common.dBCache.dBCacheInfo;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.smartelink.SLClientConnection;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLService;

import com.mot.ts.MotProperties;
import com.mot.ts.exception.CacheConfigException;

/**
 * <pre>
 *	Class for creating and accessing internal caches.
 *
 *	Log group: <Mot_dbcache_utility, mot_cache> Log level: 1
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006   Initial creation
 * <pre>
 */
public class DBCache {
	private static dBCache[] m_dBCacheArray; // array for storing each caches
	
	static SLClientConnection m_tsConnection;
	static DBCacheProxy m_proxy;
	private static String m_ClassName = DBCache.class.getName();
	private static LogUtil m_Log;
	
	static
	{
		 try {
			m_tsConnection = new SLService("ComplianceEngine", null);
			m_proxy = new DBCacheProxy(m_tsConnection);
			
			//Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.DB_CACHE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Loads all the caches mentioned in the config file (MOT.cfg).  
	 * Any changes to the configuration will require an application bounce.
	 * Property must be specified in the below format: 
	 * MOT_CACHE[] = MOT_EXCLUDE_LDAP_AUTH;ems_clienttype_value;select client_type_value from
	 * ems_clienttype_value where sub_org = '100' and client_type =
	 * 'MOT_EXCLUDE_LDAP_AUTH' and client_type_group = 'LOGIN';client_type_value
	 * 
	 * @throws Exception
	 */
	public static void loadAllCaches() throws Exception {
		String methodName = "loadAllCaches()";
		StopWatch timer = new StopWatch();
		StringBuffer debug;

		try {
			m_Log.logEntry(methodName, 1);

			timer.start();

			// retrieve config variable
			Vector cacheArrayVector = SLGate.m_Config.GetArrayProperty("MOT_CACHE");
			if (cacheArrayVector == null) {
				throw new CacheConfigException("MOT_CACHE configuration property is missing or null (check MOT.cfg)");
			}
			m_dBCacheArray = new dBCache[cacheArrayVector.size()];

                        m_Log.logDebug("cacheArrayVector.size(): " + cacheArrayVector.size(), 1);

			// loop through config array variable
			for (int i = 0; i < cacheArrayVector.size(); i++) {

				// parse different component of string variable
				Vector cacheVector = parseConfig((String) cacheArrayVector
						.elementAt(i));

				String strCacheName = (String) cacheVector.elementAt(0);
				String strCacheTable = (String) cacheVector.elementAt(1);
				String strCacheSQL = (String) cacheVector.elementAt(2);
				String strCacheLookup = (String) cacheVector.elementAt(3);

				debug = new StringBuffer("Loading cache:");
				debug.append(strCacheName);
				debug.append("|Table Name:");
				debug.append(strCacheTable);
				debug.append("|Lookup Col:");
				debug.append(strCacheLookup);
				debug.append("|SQL:");
				debug.append(strCacheSQL);

				m_Log.logDebug(debug.toString(), 1);

				// create new dbCacheInfo with data from config varaible
				dBCacheInfo theCacheInfo = new dBCacheInfo(strCacheName,
						strCacheTable, strCacheSQL, strCacheLookup);

				// create new cache
				m_dBCacheArray[i] = new dBCache(theCacheInfo,
						dBCache.REFRESH_BASED_ON_TABLE);

				cacheVector = null;
			}

			timer.stop();
			m_Log.logPerform("Total time for loading caches", timer, 1);
			m_Log.logExit(methodName, 1);

		} catch (Exception e) {
			e.printStackTrace();
			m_Log.logError(e, 1);
			throw e;
		}
	}

	/**
	 * Checks to see if the requested lookup value exists in the cache. If the cache name provided doesn't exist 
	 * then a runtime exception is thrown.
	 * 
	 * @param cacheName
	 * 		Name of the cache that holds the data
	 * @param lookupValue
	 * 		Value to be searched in cache
	 * @return
	 * 		true if the value is found in the cache or false if it isn't
	 */
	public static boolean elementExistsInCache(String cacheName,
			String lookupValue) {
		String methodName = "elementExistsInCache()";

		try {
			if (!SLGate.m_Config.GetStringProperty("SG_NAME").equals(MotProperties.EXT_ENGINE_SG_NAME)) {
				return m_proxy.elementExistsInCache(cacheName, lookupValue);
			}
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		
		m_Log.logEntry(methodName, 1);
		m_Log.logDebug("CacheName:" + cacheName + "|Lookup:" + lookupValue, 1);
		if (m_dBCacheArray == null) {
			String err = "DBCache caches not loaded (m_dBCacheArray is null); ensure loadAllCaches() succeeded";
			m_Log.logDebug(err, 1);
			throw new IllegalStateException(err);
		}
                m_Log.logDebug("1. m_dBCacheArray.length",1);
                m_Log.logDebug("1. m_dBCacheArray.length:" + m_dBCacheArray.length, 1);
                m_Log.logDebug("1a. m_dBCacheArray.length",1);
                
                // loop through each cache, searching for the right one
		for (int i = 0; i < m_dBCacheArray.length; i++) {
                        if (m_dBCacheArray[i].GetCacheName().equals(cacheName)) // cache
																	// found
			{
                                boolean b = m_dBCacheArray[i].ElementExistsInCache(lookupValue);

				if (b)
					m_Log.logDebug( "Element exists", 1);
				else
					m_Log.logDebug( " Element does not exist", 1);

				m_Log.logExit(methodName, 1);
				return b;

			}
		}
		String err = "Could not locate Cache:" + cacheName;
		m_Log.logDebug( err, 1);
		throw new RuntimeException(err);

	}

	/**
	 * Returns the requested column from the cache based on the matching lookup value. If the cache name provided doesn't exist 
	 * then a runtime exception is thrown.
	 * 
	 * @param cacheName
	 * 		Name of the caache that holds the information
	 * @param columnName
	 * 		Name of the column to be retrieved
	 * @param lookupValue
	 * 		Cache lookup value
	 * @return
	 * 		Returns the object value of the retrieved column
	 */
	public static Object getCacheElementByColumn(String cacheName,
			String columnName, String lookupValue) {
		String methodName = "getCacheElementByColumn()";
		
		try {
			if (!SLGate.m_Config.GetStringProperty("SG_NAME").equals(MotProperties.EXT_ENGINE_SG_NAME)) {
				return m_proxy.getCacheElementByColumn(cacheName, columnName, lookupValue);
			}
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		m_Log.logEntry(methodName, 1);
		m_Log.logDebug( "CacheName:" + cacheName + "|Lookup:" + lookupValue, 1);
		if (m_dBCacheArray == null) {
			String err = "DBCache caches not loaded (m_dBCacheArray is null); ensure loadAllCaches() succeeded";
			m_Log.logDebug(err, 1);
			throw new IllegalStateException(err);
		}
                m_Log.logDebug("2. m_dBCacheArray.length",1);
                m_Log.logDebug("2. m_dBCacheArray.length:" + m_dBCacheArray.length, 1);
                m_Log.logDebug("2a. m_dBCacheArray.length",1);

		// loop through each cache, searching for the right one
		for (int i = 0; i < m_dBCacheArray.length; i++) {
			if (m_dBCacheArray[i].GetCacheName().equals(cacheName)) // cache
																	// found
			{
				
				// retrieve value; will be null if lookup value is not found for
				// lookup column
				m_Log.logExit(methodName, 1);
				return m_dBCacheArray[i].GetCacheElementByColumn(lookupValue,
						columnName);

			}
		}
		String err = "Could not locate Cache:" + cacheName;
		m_Log.logDebug( err, 1);
		throw new RuntimeException(err);
	}

	/**
	 * Returns the requested record from the cache based on the matching lookup value. If the cache name provided doesn't exist 
	 * then a runtime exception is thrown.
	 * 
	 * @param cacheName
	 * 		Name of the caache that holds the information
	 * @param columnName
	 * 		Name of the column to be retrieved
	 * @param lookupValue
	 * 		Cache lookup value
	 * @return
	 * 		Returns the all the columns of the cache entry in DBRecord object
	 */
	public static DBRecord getCacheElement(String cacheName, String lookupValue) {
		String methodName = "getCacheElement()";
		
		try {
			if (!SLGate.m_Config.GetStringProperty("SG_NAME").equals(MotProperties.EXT_ENGINE_SG_NAME)) {
				return m_proxy.getCacheElement(cacheName, lookupValue);
			}
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		m_Log.logEntry(methodName, 1);
		m_Log.logDebug( "CacheName:" + cacheName + "|Lookup:" + lookupValue, 1);
		if (m_dBCacheArray == null) {
			String err = "DBCache caches not loaded (m_dBCacheArray is null); ensure loadAllCaches() succeeded";
			m_Log.logDebug(err, 1);
			throw new IllegalStateException(err);
		}
                m_Log.logDebug("3. m_dBCacheArray.length",1);
                m_Log.logDebug("3. m_dBCacheArray.length:" + m_dBCacheArray.length, 1);
                m_Log.logDebug("3a. m_dBCacheArray.length",1);

		// loop through each cache, searching for the right one
		for (int i = 0; i < m_dBCacheArray.length; i++) {
			if (m_dBCacheArray[i].GetCacheName().equals(cacheName)) // cache
																	// found
			{
				
				m_Log.logExit(methodName, 1);
				// retrieve value; will be null if lookup value is not found for
				// lookup column
				return m_dBCacheArray[i].GetCacheElement(lookupValue);

			}
		}
		String err = "Could not locate Cache:" + cacheName;
		m_Log.logDebug( err, 1);
		throw new RuntimeException(err);
	}

	public static Vector parseConfig(String p_ConfigDescription)
			throws CacheConfigException {
		Vector theConfigElements;
		StringTokenizer aTokenizer;
		String methodName = "parseConfig()";

		m_Log.logEntry(methodName, 1);

		if ((p_ConfigDescription == null)
				|| (p_ConfigDescription.length() == 0))
			throw new CacheConfigException();

		aTokenizer = new StringTokenizer(p_ConfigDescription, ";", false);
		theConfigElements = new Vector(aTokenizer.countTokens());
		while (aTokenizer.hasMoreTokens()) {
			String aToken = aTokenizer.nextToken();
			theConfigElements.addElement(aToken);
		}

		m_Log.logExit(methodName, 1);

		return theConfigElements;
	}

}
