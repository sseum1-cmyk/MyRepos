package com.mot.ts.ldap;

import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.MotProperties;
import vastera.core.sessionmanagement.ExternalAuthenticationInterface;
import vastera.core.utils.Configuration;
import vastera.core.exception.*;
import netscape.ldap.*;
import netscape.ldap.factory.JSSESocketFactory;

/**
 * <pre>
 *  This class extends Vastera's  ExternalAuthenticationInterface and implements logic 
 *  to authenticate TradeSphere users against the LDAP oneIT directory
 *   
 *  <b>Log group:</b> <Mot_LDAP_Authentication, mot_ldap> <b>Log level:</b> 1
 *
 *  <b>Detailed design reference:</b> 3.2.1
 *   
 *  <b>Maintenance History:</b>
 *     By          Date      Comments
 *     ----------------------------------------------------------------------
 *     c1406c      06/05/06  Intial creation
 *     dvq634      09/29/21  Ldaps Change
 *  <pre>
 *  @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class LDAPAuthentication implements ExternalAuthenticationInterface {

	private static String m_ExternalServer;

	private static int m_ExternalPort;

	private static String m_ExtUserSrchBase;

	private static String m_ExtSerAcctSrchBase;

	private static String m_InternalServer;

	private static int m_InternalPort;

	private static String m_IntUserSrchBase;

	private static String m_IntSerAcctSrchBase;

	private static String m_LDAPUserFilter;

	private static String m_LDAPSerAcctFilter;

	private boolean m_ServiceAcct;

	private static String m_ClassName = LDAPAuthentication.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.EXT_AUTH_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	/**
	 * Called after class instantiation. Use the Configuration class to access
	 * configuration data from (TSEnv.cfg or MOT.cfg), or use the standard java
	 * properties
	 */
	public void Configure(Configuration theConfig) throws Exception {
		String methodName = "Configure()";
		m_Log.logEntry(methodName, 1);

		m_ExternalServer = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_EXTERNAL_LDAP_SERVER);
		m_ExternalPort = theConfig.GetIntegerProperty(
				MotProperties.EXT_AUTH_EXTERNAL_LDAP_SERVER_PORT).intValue();
		m_ExtUserSrchBase = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_EXTERNAL_LDAP_USER_SEARCHBASE);

		m_ExtSerAcctSrchBase = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_EXTERNAL_LDAP_SA_SEARCHBASE);

		m_InternalServer = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_INTERNAL_LDAP_SERVER);

		m_InternalPort = theConfig.GetIntegerProperty(
				MotProperties.EXT_AUTH_INTERNAL_LDAP_SERVER_PORT).intValue();

		m_IntUserSrchBase = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_INTERNAL_LDAP_USER_SEARCHBASE);

		m_IntSerAcctSrchBase = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_INTERNAL_LDAP_SA_SEARCHBASE);

		m_LDAPUserFilter = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_LDAP_USER_FILTER);

		m_LDAPSerAcctFilter = theConfig
				.GetStringProperty(MotProperties.EXT_AUTH_LDAP_SA_FILTER);

		m_Log.logExit(methodName, 1);
	}

	/**
	 * This method is called for each logon attempt to the system. Validate the
	 * user id and password against the external data source. i.e. Connect to an
	 * LDAP server and authenticate or execute lookup in external database.
	 * Throw an Authentication exception if the credentials are incorrect.
	 */
	public void AuthenticateUser(String theUserId, String thePassword) {
		String methodName = "AuthenticateUser()";
		StopWatch timer = new StopWatch();
		m_Log.logEntry(methodName, 1);

		timer.start();

		try {

			// Check to see if the password is not null
			if (thePassword == null || thePassword.trim().length() == 0) {
				throw new AuthenticationException(
						"Invalid password entered for user: " + theUserId);
			}

			// Check to see if the user is a service account
			if (DBCache.elementExistsInCache(
					MotProperties.CACHE_MOT_SERVICE_ACCT, theUserId)) {
				m_Log.logDebug("User:" + theUserId + " is a service account", 1);
				m_ServiceAcct = true;

			} else {
				m_Log.logDebug("User:" + theUserId
						+ " will be validated in LDAP as user", 1);
				m_ServiceAcct = false;
			}

			// Check internal LDAP
			boolean existsInInternal = checkInLDAP("INTERNAL", theUserId,
					thePassword);

			if (!existsInInternal)
				checkInLDAP("EXTERNAL", theUserId, thePassword);

		} catch (AuthenticationException e) {
			throw e;
		} finally {
			timer.stop();
			m_Log.logPerform("Total time to authenticate user: " + theUserId,
					timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}

	/**
	 * Connects to the LDAP server and authenticates
	 * 
	 * @param strIntOrExt
	 * @param theUserId
	 * @param thePassword
	 * @return
	 */
	private boolean checkInLDAP(String strIntOrExt, String theUserId,
			String thePassword) {
		String methodName = "checkInLDAP";
		String strServer;
		String strLDAPFilter;
		String strLDAPSrchBase;
		int iPort;
		boolean connectedToExternal;

		m_Log.logEntry(methodName, 1);

		if (strIntOrExt.equals("INTERNAL")) {
			m_Log.logDebug("Connecting to internal LDAP Directory", 1);

			connectedToExternal = false;
			strServer = m_InternalServer;
			iPort = m_InternalPort;

			if (m_ServiceAcct) {
				strLDAPFilter = m_LDAPSerAcctFilter;
				strLDAPSrchBase = m_IntSerAcctSrchBase;
			} else {
				strLDAPFilter = m_LDAPUserFilter;
				strLDAPSrchBase = m_IntUserSrchBase;
			}

		} else {
			m_Log.logDebug("Connecting to external LDAP Directory", 1);

			connectedToExternal = true;
			strServer = m_ExternalServer;
			iPort = m_ExternalPort;

			if (m_ServiceAcct) {
				strLDAPFilter = m_LDAPSerAcctFilter;
				strLDAPSrchBase = m_ExtSerAcctSrchBase;
			} else {
				strLDAPFilter = m_LDAPUserFilter;
				strLDAPSrchBase = m_ExtUserSrchBase;
			}

		}

		// Connection object that encapsulates most of the LDAP operations.
		//LDAPConnection ld = new LDAPConnection();
		m_Log.logDebug("Port no: "+iPort, 1);
        LDAPConnection ld = null;
        if(iPort == 389) {
            ld = new LDAPConnection();
        }
        if(iPort == 636) {
            JSSESocketFactory fact = new JSSESocketFactory(null);
		    ld = new LDAPConnection(fact);
        }


		try {
			// Connect to LDAP directory
			m_Log.logDebug(
					"Connecting to: " + strServer + " On port: " + iPort, 1);

			ld.connect(strServer, iPort);

			LDAPSearchResults ldResults; // Search Results
			LDAPEntry ldEntry; // Entry in search results

			String strFilter = strLDAPFilter + theUserId + ")";

			m_Log.logDebug("Search Base: " + strLDAPSrchBase + " Filter: "
					+ strFilter, 1);

			// Search...
			ldResults = ld.search(strLDAPSrchBase, LDAPConnection.SCOPE_SUB,
					strFilter, null, false);

			if (ldResults != null) {

				// Count results
				int intCount = ldResults.getCount();

				m_Log.logDebug("Results found: " + intCount, 1);

				if (intCount == 0) {
					if (connectedToExternal)
						throw new AuthenticationException(
								"Failed to find user: " + theUserId
										+ " in External LDAP directory ");
					else
						return false;
				} else {
					ldEntry = ldResults.next();

					String strDN;
					strDN = ldEntry.getDN();
					m_Log.logDebug("Authenticating user: " + theUserId, 1);

					ld.authenticate(strDN, thePassword);

					m_Log.logDebug("Successfull authencation for user: "
							+ theUserId, 1);

					return true;
				}
			} else {
				if (connectedToExternal)
					throw new AuthenticationException(
							"Cannot retrieve search results for User: "
									+ theUserId);
				else
					return false;
			}

		} catch (LDAPException e) {
			m_Log.logDebug("Exception when connecting to server :  "+strIntOrExt, 1);
			if (e.getLDAPResultCode() == LDAPException.NO_SUCH_OBJECT
					&& connectedToExternal) {
				throw new AuthenticationException("User: " + theUserId
						+ " doesn't exist in External LDAP directory ");
			} else if (e.getLDAPResultCode() == LDAPException.INVALID_CREDENTIALS) {
				throw new AuthenticationException(
						"Invalid password entered for user: " + theUserId);
			} else if (connectedToExternal) {
				throw new AuthenticationException(
						"Authentication failed with the following error code: "
								+ e.getLDAPResultCode() + " for user: "
								+ theUserId);
			}

			return false;

		} catch (Exception e) {
			e.printStackTrace();
			m_Log.logError(e, 1);
			throw new AuthenticationException(e.getMessage());
		} finally {
			m_Log.logExit(methodName, 1);
			if ((ld != null) && ld.isConnected()) {
				try {
					ld.disconnect();
				} catch (LDAPException e) {
					e.printStackTrace();
					m_Log.logError(e, 1);
					throw new AuthenticationException(e.getMessage());
				}
			}
		}

	}
}
