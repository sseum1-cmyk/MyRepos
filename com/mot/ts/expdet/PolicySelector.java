package com.mot.ts.expdet;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.exportcompliance.CustomPolicySelectionLogicInterface;
import vastera.genericcompliance.GenericDeterminationParameters;

import com.mot.ts.MotProperties;
import com.mot.ts.exception.PolicySelectorException;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.StringUtil;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  This class holds the logic to determine which export determination policy to
 *  run. Policy selection is based on the below attributes on a transaction. 
 *  
 *  For an Order/Delivery: 
 *  	1. ems_exptx.sub_org
 *  	2. ems_exptx.exptx_sub_type (ORDER/DELIVERY)
 *  	3. ems_exptx.user_varchar_4 (LONG/SHORT) -- Modified logic to look for b2b_source_system instead
 *  
 *  For Shipments:
 *  	1. ems_exptx.sub_org 
 *  	2. ems_exptx.exptx_sub_type (SHIPMENT)
 *  	3. ems_exptx.user_varchar_4 (LONG/SHORT) -- Modified logic to look for b2b_source_system instead
 *  	4. ems_exptx_ptnr.ctry_code where ptnr_type = 'PTNR_EXPORTER'
 *  
 *  <b>Log group:</b> <Mot_policy_selector, mot_ps> <b>Log level:</b> 1 
 *
 *  <b>Detailed design reference:</b> 3.3.1
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006   Initial creation
 *	  bmwt63 SG07 Adding Catch block to avoid Detection of Error Condition Without Action
 *	  khw743	  Changes to support intercompany consolidation
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class PolicySelector implements CustomPolicySelectionLogicInterface {

	private static HashMap m_PolicyMap;

	private static Map m_SubOrgPolicyMap = Collections
			.synchronizedMap(new HashMap());
	private static String m_ClassName = PolicySelector.class.getName();

	private static LogUtil m_Log;


	static {

		try {
			m_Log = new LogUtil(MotProperties.POLICY_SELECTOR_LOG_GRP, m_ClassName);
			loadConfigurationData();
		} catch (Exception e) {
			e.printStackTrace();
		}

	}

	/**
	 * This method determines which Export Det Policy to use, based on the
	 * sub_org and the country code of the Exporter partner.
	 * 
	 * @param theParams
	 *            input parameters containing transaction
	 */
	public String GetTargetPolicyName(GenericDeterminationParameters theParams)
			throws Exception {

		String methodName = "GetTargetPolicyName()";
		EntityContainer aExptxContainer;
		EntityConnection aConn;
		DBRecord ems_exptx;
		String exptx_type;
		StopWatch timer = new StopWatch();

		m_Log.logEntry(methodName, 1);
		timer.start();

		if (m_PolicyMap == null || m_PolicyMap.size() == 0)
			throw new PolicySelectorException(
					"Policy configuration is not set up in the type table");

		aExptxContainer = theParams.GetTransactionContainer();
		aConn = theParams.GetConnection();

		Vector exptx_list = aExptxContainer.GetRecordsByTableName("ems_exptx");

		m_Log.logDebug(
				"Total ems_exptx records: " + exptx_list.size(),
				1);
				

		ems_exptx = (DBRecord) exptx_list.elementAt(0);

		exptx_type = (String) ems_exptx.GetColumnValue("exptx_type");

		m_Log.logDebug(
				"Selecting Policy for transaction: "
						+ ems_exptx.GetKey().toString(),
				1);
				

		String policy = null;
		if (exptx_type.equals(MotProperties.ORDER)) {
			policy = findOrderPolicy(ems_exptx);
                        m_Log.logDebug(
				"Policy from findOrderPolicy(): " + policy,
				1);
		} else {
			policy = findShipmentPolicy(aExptxContainer, ems_exptx, aConn);
		}

		if (policy == null) {
			m_Log.logDebug(
					"Policy is not set up in the type table ",
					1);
					
			throw new PolicySelectorException(
					"Matching policy could not be found for transaction: "
							+ ems_exptx.GetKey().toString());
		}

		timer.stop();
		m_Log.logDebug( "Selected policy: "
				+ policy, 1);
				
		m_Log.logPerform("Total time to select policy: " + policy, timer, 1);

		m_Log.logExit(methodName, 1);

		return policy;
	}

	private static void loadConfigurationData() throws Exception {
		String methodName = "loadConfigurationData()";
		String sql = "select nvl(alt_value, 'XX') alt_value, "
				+ "nvl(user_varchar_1, 'XX') user_varchar_1, "
				+ "nvl(user_varchar_2, 'XX') user_varchar_2, "
				+ "nvl(user_varchar_3, 'XX') user_varchar_3, "
				+ "client_type_value " + "from ems_clienttype_value "
				+ "where sub_org = :sub_org "
				+ "and client_type_group = :client_type_group "
				+ "and client_type = :client_type";

		Vector result = new Vector();
		EntityConnection oCon = null;

		m_Log.logEntry(methodName, 1);

		try {
			oCon = EntityManager.GetDatabaseConnection();
			DBRecord dbr = new DBRecord("ems_clienttype_value");
			dbr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
			dbr.SetColumnValue("client_type_group",
					MotProperties.POLICY_SELECTOR_CLNT_TYPE_GRP);
			dbr.SetColumnValue("client_type",
					MotProperties.POLICY_SELECTOR_CLNT_TYPE);

			result = TradeSphere.runSelectSql(sql, dbr, oCon);

			m_Log.logDebug(
					"Total entries in type table: " + result.size(),
					1);
					

			if (result == null || result.size() == 0)
				throw new PolicySelectorException(
						MotProperties.POLICY_SELECTOR_CONFIG_EXCEPTION);

			m_PolicyMap = new HashMap();

			for (int i = 0; i < result.size(); i++) {
				DBRecord db = (DBRecord) result.elementAt(i);
				String key = (String) db.GetColumnValue("alt_value"); // sub_org
				key = key + (String) db.GetColumnValue("user_varchar_1"); // exptx_sub_type
				key = key + (String) db.GetColumnValue("user_varchar_3"); // Exporter
				// country
				key = key + (String) db.GetColumnValue("user_varchar_2"); // cycle

				m_PolicyMap.put(key, (String) db
						.GetColumnValue("client_type_value"));
			}
		//SG07 - Start
		} catch (Exception e) {
			e.printStackTrace();
	    	throw new Exception(e.getMessage());
		}
		// SG07 - End
		finally {
			EntityManager.FreeConnection(oCon);
		}

		m_Log.logExit(methodName, 1);

	}

	private String findOrderPolicy(DBRecord ems_exptx) throws Exception {
		String methodName = "findOrderPolicy()";
		String policy = null;

		m_Log.logEntry(methodName, 1);

		String sub_org = (String) ems_exptx.GetColumnValue("sub_org");
		String sub_type = (String) ems_exptx.GetColumnValue("exptx_sub_type");
		String cycle = (String) ems_exptx.GetColumnValue("b2b_source_system");

		StringBuffer sb = new StringBuffer(sub_org);
		sb.append(sub_type);
		sb.append("XX");
		sb.append(cycle);

		String subOrgSubTypeCycle = sb.toString();

		m_Log.logDebug(
				"Policy search string: " + subOrgSubTypeCycle,
				1);
				

		if (m_SubOrgPolicyMap.containsKey(subOrgSubTypeCycle)) {

			m_Log.logDebug(
					"Found policy in the internal cache",
					1);
					

			policy = (String) m_SubOrgPolicyMap.get(subOrgSubTypeCycle);
                        m_Log.logDebug(
					"policy is: " + policy,
					1);
		} else {

			m_Log.logDebug(
					"Did not find policy in the internal cache",
					1);
					

			String subOrgSubType = StringUtil.replaceStr(subOrgSubTypeCycle,
					cycle, "XX");
			String subTypeCycle = StringUtil.replaceStr(subOrgSubTypeCycle,
					sub_org, "XX");
			String subType = StringUtil
					.replaceStr(subOrgSubType, sub_org, "XX");

			policy = (String) m_PolicyMap.get(subOrgSubTypeCycle);

			if (policy == null) { // Search1
				m_Log.logDebug(
						"In Search1 since did not find policy using search string: "
								+ subOrgSubTypeCycle,
						1);
						

				policy = (String) m_PolicyMap.get(subOrgSubType);
			}

			if (policy == null) { // Search2
				m_Log.logDebug(
						"In Search2 since did not find policy using search string: "
								+ subOrgSubType,
						1);
						

				policy = (String) m_PolicyMap.get(subTypeCycle);
			}

			if (policy == null) { // Search3
				m_Log.logDebug(
						"In Search3 since did not find policy using search string: "
								+ subTypeCycle,
						1);
						

				policy = (String) m_PolicyMap.get(subType);
			}

			if (policy == null) {
				m_Log.logDebug(
						"Did not find policy using search string: " + subType,
						1);
						
			}

			m_SubOrgPolicyMap.put(subOrgSubTypeCycle, policy);
		}

		m_Log.logExit(methodName, 1);

		return policy;

	}

	private String findShipmentPolicy(EntityContainer aExptxContainer,
			DBRecord ems_exptx, EntityConnection aConn) throws Exception {
		String methodName = "findShipmentPolicy()";
		String policy = null;

		m_Log.logEntry(methodName, 1);

		String sub_org = (String) ems_exptx.GetColumnValue("sub_org");
		String sub_type = (String) ems_exptx.GetColumnValue("exptx_sub_type");
		boolean bIntercoConsol = false;
		boolean bConsolidated = false;
		
		//Check for intercompany consolidation
		if (ems_exptx.GetColumnValue("user_varchar_15") != null && ((String) ems_exptx.GetColumnValue("user_varchar_15")).equalsIgnoreCase("Y")) {
			m_Log.logDebug("Intercompany Consolidation shipment", 5);
			bIntercoConsol = true;
		}
		
		//Check for manual consolidation
		if (ems_exptx.GetColumnValue("user_varchar_11") != null && ((String) ems_exptx.GetColumnValue("user_varchar_11")).equalsIgnoreCase("CONSOLIDATED")) {
			m_Log.logDebug("Manually consolidated shipment", 5);
			bConsolidated = true;
		}
		
		//For manually consolidated, intercompany consolidations treat sub_type as 'INTERCOCONSOL'
		if (bConsolidated && bIntercoConsol) {
			m_Log.logDebug("Manually consolidated shipment intercompany consolidation", 6);
			sub_type = "INTERCOCONSOL";
		}
		
		String cycle;
		if (ems_exptx.GetColumnValue("b2b_source_system") == null) {
			cycle = "XX";
		} else {
			cycle = (String) ems_exptx.GetColumnValue("b2b_source_system");
		}

		Vector ptnr = aExptxContainer.GetChildRecords(ems_exptx.GetKey(),
				"ems_exptx_ptnr");

		if (ptnr == null || ptnr.size() == 0) {
			m_Log.logDebug(
					"No Partner records found",
					1);
					
			throw new PolicySelectorException(
					"No Partners found on transaction: "
							+ ems_exptx.GetKey().toString());

		}

		String exporter_ctry = null;
		String exporter_id = null;
		String exporter_type = null;

		for (int i = 0; i < ptnr.size(); i++) {
			DBRecord db = (DBRecord) ptnr.elementAt(i);

			String ptnr_type = (String) db.GetColumnValue("ptnr_type");

			if (DBCache.elementExistsInCache(
					MotProperties.CACHE_EXPORTER_PARTNER, ptnr_type)) {
				exporter_ctry = (String) db.GetColumnValue("ctry_code");
				exporter_id = (String) db.GetColumnValue("ptnr_id");
				exporter_type = (String) db.GetColumnValue("ptnr_type");
			}
		}

		if (exporter_ctry == null) // Exporter country is null in transaction,
									// check in partner master
		{
			exporter_ctry = getExporterCountry(exporter_id, exporter_type, aConn);

			if (exporter_ctry == null) {
				m_Log.logDebug("Exporter country is null or exporter partner is not on transaction",
								1);
								
				throw new PolicySelectorException(
						"Exporter country is null or exporter partner is not on transaction: "
								+ ems_exptx.GetKey().toString());
			}

		}

		StringBuffer sb = new StringBuffer(sub_org);
		sb.append(sub_type);
		sb.append(exporter_ctry);
		sb.append(cycle);

		String subOrgSubTypeCtryCycle = sb.toString();

		m_Log.logDebug(
				"Policy search string: " + subOrgSubTypeCtryCycle,
				1);
				

		if (m_SubOrgPolicyMap.containsKey(subOrgSubTypeCtryCycle)) {
			m_Log.logDebug(
					"Found policy in the internal cache",
					1);
					

			policy = (String) m_SubOrgPolicyMap.get(subOrgSubTypeCtryCycle);
		} else {
			m_Log.logDebug(
					"Did not find policy in the internal cache",
					1);
					

			String subOrgSubTypeCtry = StringUtil.replaceStr(
					subOrgSubTypeCtryCycle, cycle, "XX");
			String subOrgSubTypeCycle = StringUtil.replaceStr(
					subOrgSubTypeCtryCycle, exporter_ctry, "XX");
			String subOrgSubType = StringUtil.replaceStr(subOrgSubTypeCycle,
					cycle, "XX");
			String subTypeCtryCycle = StringUtil.replaceStr(
					subOrgSubTypeCtryCycle, sub_org, "XX");
			String subTypeCtry = StringUtil.replaceStr(subOrgSubTypeCtry,
					sub_org, "XX");
			String subTypeCycle = StringUtil.replaceStr(subOrgSubTypeCycle,
					sub_org, "XX");
			String subType = StringUtil
					.replaceStr(subOrgSubType, sub_org, "XX");

			policy = (String) m_PolicyMap.get(subOrgSubTypeCtryCycle);

			if (policy == null) { // Search1
				m_Log.logDebug(
						"In Search1 since did not find policy using search string: "
								+ subOrgSubTypeCtryCycle,
						1);
						

				policy = (String) m_PolicyMap.get(subOrgSubTypeCtry);
			}

			if (policy == null) { // Search2
				m_Log.logDebug(
						"In Search2 since did not find policy using search string: "
								+ subOrgSubTypeCtry,
						1);
						

				policy = (String) m_PolicyMap.get(subOrgSubTypeCycle);
			}

			if (policy == null) { // Search3
				m_Log.logDebug(
						"In Search3 since did not find policy using search string: "
								+ subOrgSubTypeCycle,
						1);
						

				policy = (String) m_PolicyMap.get(subOrgSubType);
			}

			if (policy == null) { // Search4
				m_Log.logDebug(
						"In Search4 since did not find policy using search string: "
								+ subOrgSubType,
						1);
						

				policy = (String) m_PolicyMap.get(subTypeCtryCycle);
			}

			if (policy == null) { // Search5
				m_Log.logDebug(
						"In Search5 since did not find policy using search string: "
								+ subTypeCtryCycle,
						1);
						

				policy = (String) m_PolicyMap.get(subTypeCtry);
			}

			if (policy == null) { // Search6
				m_Log.logDebug(
						"In Search6 since did not find policy using search string: "
								+ subTypeCtry,
						1);
						

				policy = (String) m_PolicyMap.get(subTypeCycle);
			}

			if (policy == null) { // Search7
				m_Log.logDebug(
						"In Search7 since did not find policy using search string: "
								+ subTypeCycle,
						1);
						

				policy = (String) m_PolicyMap.get(subType);
			}

			if (policy == null) {
				m_Log.logDebug(
						"Did not find policy using search string: " + subType,
						1);
						
			}

			m_SubOrgPolicyMap.put(subOrgSubTypeCtryCycle, policy);
		}

		m_Log.logExit(methodName, 1);

		return policy;

	}

	private String getExporterCountry(String ptnr_id, String ptnr_type, EntityConnection aConn)
			throws Exception {
		String methodName = "getExporterCountry()";
		String sql = "select ctry_code from ems_ptnr where ptnr_id = :ptnr_id and ptnr_type = :ptnr_type and sub_org = :sub_org";

		m_Log.logEntry(methodName, 1);

		DBRecord dbr = new DBRecord("ems_ptnr");
		dbr.SetColumnValue("ptnr_id", ptnr_id);
		dbr.SetColumnValue("ptnr_type", ptnr_type);
		dbr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);

		Vector list = TradeSphere.runSelectSql(sql, dbr, aConn);

		m_Log.logExit(methodName, 1);
		return list!=null && list.size() > 0 ?(String) ((DBRecord) list.elementAt(0))
				.GetColumnValue("ctry_code"):null;
	}
}