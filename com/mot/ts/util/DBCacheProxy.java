package com.mot.ts.util;


import vastera.core.entitymanagement.DBRecord;
import vastera.core.invoker.SLMarshalDeserializer;
import vastera.core.invoker.SLMarshalSerializer;
import vastera.core.smartelink.SLClientConnection;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLSessionInfo;
import vastera.core.utils.SystemLogData;

/**
 * <pre>
 *	Proxy class for accessing internal caches.
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006   Initial creation
 * <pre>
 */

public class DBCacheProxy
{
	protected SLClientConnection m_SLConnection;
	protected SLSessionInfo m_SessionInfo = null;

	public DBCacheProxy(SLClientConnection theSLConnection)
	{
		m_SLConnection = theSLConnection;
	}

	public DBCacheProxy(SLClientConnection theSLConnection, SLSessionInfo theSessionInfo)
	{
		m_SLConnection = theSLConnection;
		m_SessionInfo = theSessionInfo;
	}

	public boolean elementExistsInCache(String theParam0, String theParam1) throws Exception
	{
		long aTotalStartTime = 0, aStartTime = 0;
		boolean performanceLogging = SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_PERFORMANCE, 1);

		if ((performanceLogging) || (SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_DEBUG, 1)))
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"SmarteLink Request DBCacheProxy.elementExistsInCache.");

		if (performanceLogging)
			aTotalStartTime = aStartTime = System.currentTimeMillis();

		SLMarshalSerializer aSerializer = m_SLConnection.ConstructSerializer("com.mot.ts.util.DBCache.elementExistsInCache", 0, "", "ComplianceEngine");
		aSerializer.SerializeSLParam(theParam0, String.class);
		aSerializer.SerializeSLParam(theParam1, String.class);

		if (performanceLogging)
		{
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total Marshal Time: " + (System.currentTimeMillis() - aStartTime));
			aStartTime = System.currentTimeMillis();
		}

		boolean aRetValue = false;
		SLMarshalDeserializer aDeserializer = m_SLConnection.SendSLRequest(aSerializer, m_SessionInfo);

		aRetValue = ((Boolean)aDeserializer.DeserializeSLParam(boolean.class)).booleanValue();

		if (performanceLogging)
		{
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total DeMarshal Time: " + (System.currentTimeMillis() - aStartTime));

			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total DBCacheProxy.elementExistsInCache Time: " + (System.currentTimeMillis() - aTotalStartTime));
		}

		return aRetValue;
	}

	public Object getCacheElementByColumn(String theParam0, String theParam1, String theParam2) throws Exception
	{
		long aTotalStartTime = 0, aStartTime = 0;
		boolean performanceLogging = SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_PERFORMANCE, 1);

		if ((performanceLogging) || (SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_DEBUG, 1)))
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"SmarteLink Request DBCacheProxy.getCacheElementByColumn.");

		if (performanceLogging)
			aTotalStartTime = aStartTime = System.currentTimeMillis();

		SLMarshalSerializer aSerializer = m_SLConnection.ConstructSerializer("com.mot.ts.util.DBCache.getCacheElementByColumn", 0, "", "ComplianceEngine");
		aSerializer.SerializeSLParam(theParam0, String.class);
		aSerializer.SerializeSLParam(theParam1, String.class);
		aSerializer.SerializeSLParam(theParam2, String.class);

		if (performanceLogging)
		{
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total Marshal Time: " + (System.currentTimeMillis() - aStartTime));
			aStartTime = System.currentTimeMillis();
		}

		Object aRetValue = null;
		SLMarshalDeserializer aDeserializer = m_SLConnection.SendSLRequest(aSerializer, m_SessionInfo);

		aRetValue = (Object)aDeserializer.DeserializeSLParam(Object.class);

		if (performanceLogging)
		{
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total DeMarshal Time: " + (System.currentTimeMillis() - aStartTime));

			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total DBCacheProxy.getCacheElementByColumn Time: " + (System.currentTimeMillis() - aTotalStartTime));
		}

		return aRetValue;
	}

	public DBRecord getCacheElement(String theParam0, String theParam1) throws Exception
	{
		long aTotalStartTime = 0, aStartTime = 0;
		boolean performanceLogging = SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_PERFORMANCE, 1);

		if ((performanceLogging) || (SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_DEBUG, 1)))
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"SmarteLink Request DBCacheProxy.getCacheElement.");

		if (performanceLogging)
			aTotalStartTime = aStartTime = System.currentTimeMillis();

		SLMarshalSerializer aSerializer = m_SLConnection.ConstructSerializer("com.mot.ts.util.DBCache.getCacheElement", 0, "", "ComplianceEngine");
		aSerializer.SerializeSLParam(theParam0, String.class);
		aSerializer.SerializeSLParam(theParam1, String.class);

		if (performanceLogging)
		{
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total Marshal Time: " + (System.currentTimeMillis() - aStartTime));
			aStartTime = System.currentTimeMillis();
		}

		DBRecord aRetValue = null;
		SLMarshalDeserializer aDeserializer = m_SLConnection.SendSLRequest(aSerializer, m_SessionInfo);

		aRetValue = (DBRecord)aDeserializer.DeserializeSLParam(DBRecord.class);

		if (performanceLogging)
		{
			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total DeMarshal Time: " + (System.currentTimeMillis() - aStartTime));

			SLGate.m_SGLogMgr.PrintLine(
				SystemLogData.GROUP_SLMESSAGING,
				SystemLogData.TYPE_PERFORMANCE,
				1,
				"Total DBCacheProxy.getCacheElement Time: " + (System.currentTimeMillis() - aTotalStartTime));
		}

		return aRetValue;
	}

}

