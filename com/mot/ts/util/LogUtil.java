package com.mot.ts.util;

import vastera.core.utils.SystemLogManager;
import vastera.core.utils.SystemLogData;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLThread;
import vastera.core.exception.VasteraException;

/**
 * <pre>
 *	This class contains the utility methods for logging.
 *	Use this when custom logging is required.
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006   Initial creation
 * <pre>
 */

public class LogUtil {

	private int m_LogGroup;

	private String m_ProcessName;

	private static SystemLogManager m_logMgr = SLGate.m_SGLogMgr;

	/**
	 */
	public LogUtil(String strLogGrpAbrv, String StrProcessName) {
		m_LogGroup = SLGate.m_SGLogMgr.FindGroupByAbbreviation(strLogGrpAbrv).index;
		m_ProcessName = StrProcessName;
	}

	/**
	 * This method logs the entry of a method to the log file.
	 * 
	 * @param methodName
	 *            method name to be written to log
	 */
	public void logEntry(String methodName, int logLevel) {

		if (SystemLogManager.IsLevelEnabled(m_LogGroup,
				SystemLogData.TYPE_ENTRY, logLevel)) {

			m_logMgr.PrintLine(m_LogGroup, SystemLogData.TYPE_ENTRY, logLevel,
					getEntryMessage(m_ProcessName, methodName));

		}
	}

	/**
	 * This method logs the exit of a method to the log file.
	 * 
	 * @param methodName
	 *            method name to be written to log
	 */
	public void logExit(String methodName, int logLevel) {

		if (SystemLogManager.IsLevelEnabled(m_LogGroup,
				SystemLogData.TYPE_EXIT, logLevel)) {

			m_logMgr.PrintLine(m_LogGroup, SystemLogData.TYPE_EXIT, logLevel,
					getExitMessage(m_ProcessName, methodName));

		}
	}

	/**
	 * This method logs the debug messages into the log file.
	 * 
	 * @param debugMessage
	 *            Debug message to be written
	 */
	public void logDebug(String debugMessage, int logLevel) {

		if (SystemLogManager.IsLevelEnabled(m_LogGroup,
				SystemLogData.TYPE_DEBUG, logLevel)) {

			m_logMgr.PrintLine(m_LogGroup, SystemLogData.TYPE_DEBUG, logLevel,
					getDebugMessage(m_ProcessName, debugMessage));

		}
	}

	/**
	 * This method logs the performance messages into the log file.
	 * 
	 * @param perfMessage
	 *            Performance message to be written
	 */
	public void logPerform(String perfMessage, StopWatch timer, int logLevel) {

		if (SystemLogManager.IsLevelEnabled(m_LogGroup,
				SystemLogData.TYPE_PERFORMANCE, logLevel)) {

			m_logMgr
					.PrintLine(m_LogGroup, SystemLogData.TYPE_PERFORMANCE,
							logLevel, getPerfMessage(m_ProcessName,
									perfMessage, timer));

		}
	}

	/**
	 * This method logs the error messages into the log file.
	 * 
	 * @param error
	 *            Exception object
	 */
	public void logError(Exception error, int logLevel) {

		if (SystemLogManager.IsLevelEnabled(m_LogGroup,
				SystemLogData.TYPE_ERROR, logLevel)) {

			m_logMgr.PrintLine(m_LogGroup, SystemLogData.TYPE_ERROR, logLevel,
					getErrMessage(m_ProcessName, error));

		}
	}

	private static String getEntryMessage(String process, String Method) {

		StringBuffer strOutput;

		// output user ID
		strOutput = new StringBuffer("[");
		try {
			strOutput.append(SLThread.GetSLSessionInfo().m_UserId);
		} catch (Exception e) {
			strOutput.append("unknown");
		}
		strOutput.append("]\t");

		// output method and message
		strOutput.append("[");
		strOutput.append(process);
		strOutput.append(".");
		strOutput.append(Method);
		strOutput.append("]\t");
		strOutput.append("Enter.");

		return strOutput.toString();

	}

	private static String getExitMessage(String process, String Method) {

		StringBuffer strOutput;

		// output user ID
		strOutput = new StringBuffer("[");
		try {
			strOutput.append(SLThread.GetSLSessionInfo().m_UserId);
		} catch (Exception e) {
			strOutput.append("unknown");
		}
		strOutput.append("]\t");

		// output method and message
		strOutput.append("[");
		strOutput.append(process);
		strOutput.append(".");
		strOutput.append(Method);
		strOutput.append("]\t");
		strOutput.append("Exit.");

		return strOutput.toString();

	}

	private static String getDebugMessage(String process, String mesg) {

		StringBuffer strOutput;

		// output user ID
		strOutput = new StringBuffer("[");
		try {
			strOutput.append(SLThread.GetSLSessionInfo().m_UserId);
		} catch (Exception e) {
			strOutput.append("unknown");
		}
		strOutput.append("]\t");

		// output method and message
		strOutput.append("[");
		strOutput.append(process);
		strOutput.append(":");
		strOutput.append(mesg);
		strOutput.append("]");

		return strOutput.toString();
	}

	private static String getPerfMessage(String process, String mesg,
			StopWatch timer) {

		StringBuffer strOutput;

		// output user ID
		strOutput = new StringBuffer("[");
		try {
			strOutput.append(SLThread.GetSLSessionInfo().m_UserId);
		} catch (Exception e) {
			strOutput.append("unknown");
		}
		strOutput.append("]\t");

		// output method and message
		strOutput.append("[");
		strOutput.append(process);
		strOutput.append(":");
		strOutput.append(mesg);
		strOutput.append(" in Milli Seconds[");
		strOutput.append(timer.getDuration());
		strOutput.append("] ]");

		return strOutput.toString();

	}

	private static String getErrMessage(String process, Exception err) {

		StringBuffer strOutput;

		// output user ID
		strOutput = new StringBuffer("[");
		try {
			strOutput.append(SLThread.GetSLSessionInfo().m_UserId);
		} catch (Exception e) {
			strOutput.append("unknown");
		}
		strOutput.append("]\t");

		// output method and message
		strOutput.append("[");
		strOutput.append(process);
		strOutput.append(":");
		strOutput.append(VasteraException.GetStackTraceString(err));
		strOutput.append("]");

		return strOutput.toString();

	}

}
