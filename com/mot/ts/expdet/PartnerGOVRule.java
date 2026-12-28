package com.mot.ts.expdet;

import java.util.Vector;

import java.util.Calendar;
import java.sql.Timestamp;
import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.utils.BusinessKey;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;
import vastera.exportcompliance.ECUtils;
import com.mot.ts.*;
import com.mot.ts.util.*;

/**
 * <pre>
 *  This rule will be configured to run on both order and shipment and will determine 
 *  if the Ultimate Consignee Partner on the transaction has been flagged as a 
 *  US Government Partner and will automatically assign the GOV License Exception 
 *  to the line items on the transaction 
 *  
 *  This rule must run AFTER the US Commerce License rule
 *  
 *  <b>Log group:</b> <Mot_partner_GOV_rule, mot_pgr> <b>Log level:</b> 1 
 *
 *  <b>Detailed design reference:</b> 3.3.6
 *
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/18/2006   Initial creation
 *    khw743	  10/28/2011	Modified to look at Ultimate Consignee at item level
 * <pre>
 * 
 */

public class PartnerGOVRule extends GenericRule {

	private static String m_ClassName = PartnerGOVRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.PTNRGOV_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public PartnerGOVRule() throws Exception {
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
		// method name.
		String methodName = "RuleInvoke()";
		// logging..
		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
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
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		DBRecordKey anExptxKey = null; // Header Record
		DBRecord aEmsExptxRec = null;
		Vector aRexRecList = null;
		DBRecord dbrRex = null;
		String strRuleName = null;
		DBRecord dbrItem;
		DBRecord dbrItemLD;
		DBRecord dbrUltCon;

		String strSysDec = null;
		boolean bAppliedGov = false;

		Vector vItemList = null; 

		String[] aMsgParams;

		int aSetId; // Hold the transaction type 4006-ORDERS, 4007-SHIPMENTS

		try {
			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.PTNRGOV_RULE_DESC);

			// obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName("ems_exptx").elementAt(0);
			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());

			m_Log.logDebug("Processing EXPTX Record :" + anExptxKey.toString(), 1);

			// Get records from ems_exptx_itm table..
			vItemList = aContainer.GetChildRecords(aContainer.GetKey(), "ems_exptx_itm");

			//Start iterating through the items and get the corresponding Ult Consignee
			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				//Get the license decision for US
				dbrItemLD = BusinessUtil.getItemCountryLicDecRecord(dbrItem, "US", aContainer, m_Log);

				dbrUltCon = BusinessUtil.getUltimateConsignee(dbrItem, aContainer, m_Log);

				if (dbrUltCon == null 
						|| dbrUltCon.GetColumnValue("user_varchar_1") == null 
						|| !((String)dbrUltCon.GetColumnValue("user_varchar_1")).equalsIgnoreCase("Y")) {
					//Ultimate con doesn't exist or not a GOV entity
					m_Log.logDebug("Item is not linked to a GOV entity: " + dbrItem.GetKey().toString(), 5);

					//Check if GOV was previously applied and remove the user decison if previoulsy applied
					removePreviousGOV(dbrItem, dbrItemLD, aContainer);
				}
				else {
					//Item is linked to a GOV entity Ultimate con
					m_Log.logDebug("Item[ " + dbrItem.GetColumnValue("item_num") + "] is linked to a GOV Ult con: " + dbrUltCon.GetKey().toString(), 5);

					if (dbrItemLD.GetColumnValue("sys_lic_reqd_ind") != null) {
						strSysDec = (String) dbrItemLD.GetColumnValue("sys_lic_reqd_ind");
					}

					if (strSysDec != null) {
						if (strSysDec.equals("LIC_EXC_REQ") || strSysDec.equals("LIC_REQ")) {
							m_Log.logDebug("US System dec is [" +   strSysDec + "] for: " + dbrItem.GetKey().toString(), 5);

							//Apply GOV and continue
							takeCareOfGOV(dbrItem, dbrItemLD, aContainer);
							bAppliedGov = true;
							continue;
						}
					}
					//Process will only reach this point if
					//System decision is null, OR System decision is NLR
					//Check if GOV was previously applied and remove the decison if previoulsy applied					
					removePreviousGOV(dbrItem, dbrItemLD, aContainer);
				}	
			}

			//If GOV was applied to at least one item, then check and set US Comm Lic Rule to pass
			if (bAppliedGov) {
				if (!licReqRexMsgExists(aContainer)) {
					m_Log.logDebug("Setting US Comm Lic Rule to Pass", 1);
					aRexRecList = aContainer.GetRecordsByTableName("ems_exptx_rex");
					if (aRexRecList != null && aRexRecList.size() != 0) {
						// loop through each record in ems_exptx_rex..
						// to get the corresponding record for US Commerce License Rule

						for (int i = 0; i < aRexRecList.size(); i++) {
							dbrRex = (DBRecord) aRexRecList.elementAt(i);

							strRuleName = null;

							// Get the rule name rule from ems_exptx_rex 								
							if (dbrRex.GetColumnValue("display_rule_name") != null) {
								// Retrieving the rule name and the status
								strRuleName = (String) dbrRex.GetColumnValue("display_rule_name");

								if (strRuleName.equals(MotProperties.RULE_US_COMM_LIC)) {
									m_Log.logDebug( "Rule Name matches US Commerce Lic Rule: " + dbrRex.GetKey().toString(), 15);
									//Change the status to pass only if the current status is LICENSE_REQUIRED
									if (dbrRex.GetColumnValue("rule_status") != null && ((String)dbrRex.GetColumnValue("rule_status")).equals("LICENSE_REQUIRED"))
									dbrRex.SetColumnValue("rule_status", MotProperties.RULE_PASS);
									break;
								}

							}
						}
					}
				}
			}


		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			// logging..
			m_Log.logPerform("Total time to run the Partner Gov rule", timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}

	private void takeCareOfGOV(DBRecord p_dbrItem, DBRecord p_dbrItemLd, EntityContainer p_aContainer) throws Exception {
		String methodName = "updateItemLdRec";
		m_Log.logEntry(methodName, 1);

		m_Log.logDebug("Taking care of GOV for item: " + p_dbrItem.GetKey().toString(), 2);

		//1. Update item ems_exptx_itm_ld
		updateItemLdRec(p_dbrItemLd, p_aContainer);

		//2. Insert/update ems_exptx_itm_ld_lic
		insertUpdateItemLdLic(p_dbrItemLd, p_aContainer);

		//3. Mark ems_exptx_itm
		p_dbrItem.SetColumnValue("sys_varchar_1", "GOV"); //Marking the item that GOV was applied, will be uses in exp det rerun to undo GOV

		//4. Delete corresponding rex messages
		removeRexMsgRecord(p_aContainer, (String) p_dbrItem.GetColumnValue("item_num"));
	}

	private void removePreviousGOV(DBRecord p_dbrItem, DBRecord p_dbrItemLd, EntityContainer p_aContainer) throws Exception {
		String methodName = "removePreviousGOV";
		m_Log.logEntry(methodName, 1);

		if (p_dbrItem.GetColumnValue("sys_varchar_1") !=null 
				&& ((String) p_dbrItem.GetColumnValue("sys_varchar_1")).equals("GOV")) {

			m_Log.logDebug("Undoing previous GOV decision on item: " + p_dbrItem.GetKey().toString(), 10);

			if (p_dbrItemLd != null) {
				p_dbrItemLd.SetColumnValue("user_lic_reqd_ind", null);
			}

			p_dbrItem.SetColumnValue("sys_varchar_1", null);

		}

		m_Log.logExit(methodName, 1);

	}

	/**
	 * Method to update records in ems_exptx_itm_ld table where ctry_code = 'US'
	 * and lic_category = 'LICENSE'
	 * 
	 * @throws Exception
	 *             if any problem occurs when inserting record
	 */
	private void updateItemLdRec(DBRecord p_dbrItemLd, EntityContainer p_aContainer) throws Exception {
		String methodName = "updateItemLdRec";
		m_Log.logEntry(methodName, 1);

		if (p_dbrItemLd != null) {
			// Update columns...
			p_dbrItemLd.SetColumnValue("user_lic_reqd_ind", MotProperties.LIC_DEC_LIC_EXC_REQ);
			p_dbrItemLd.SetColumnValue("last_modified_by", MotProperties.MOT_EXP_DET);
			p_dbrItemLd.SetColumnValue("last_modified_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
		}

		m_Log.logExit(methodName, 1);

	}

	/**
	 * Method to insert records in ems_exptx_itm_ld_lic table where ctry_code =
	 * 'US' and lic_category = 'LICENSE' and lic_applied = 'GOV' and lic_type =
	 * 'LIC_EXC_REQ'
	 * 
	 * @throws Exception
	 *             if any problem occurs when inserting record
	 */
	private void insertUpdateItemLdLic(DBRecord p_dbrItmLd, EntityContainer p_aContainer) throws Exception {
		String methodName = "insertUpdateItemLdLic()";

		m_Log.logEntry(methodName, 1);

		DBRecord dbrItmLdLic = null;
		Vector ldLicList = p_aContainer.GetChildRecords(p_dbrItmLd.GetKey(), "ems_exptx_itm_ld_lic");

		if (ldLicList != null && ldLicList.size() > 0) {
			DBRecord ldLicRec = (DBRecord) ldLicList.elementAt(0);

			m_Log.logDebug("Updating record in ems_exptx_itm_ld_lic table: " + ldLicRec.GetKey().toString(), 1);

			ldLicRec.SetColumnValue("lic_applied", MotProperties.LIC_APPLIED_GOV);
		}
		else {
			m_Log.logDebug("No records to update in ems_exptx_itm_ld_lic table: Record will be inserted", 1);

			// Create new record in ems_exptx_itm_ld_lic
			dbrItmLdLic = new DBRecord("ems_exptx_itm_ld_lic");

			dbrItmLdLic.SetColumnValue("exptx_num", p_dbrItmLd.GetColumnValue("exptx_num"));
			dbrItmLdLic.SetColumnValue("exptx_type", p_dbrItmLd.GetColumnValue("exptx_type"));
			dbrItmLdLic.SetColumnValue("sub_org", p_dbrItmLd.GetColumnValue("sub_org"));
			dbrItmLdLic.SetColumnValue("item_num", p_dbrItmLd.GetColumnValue("item_num"));
			dbrItmLdLic.SetColumnValue("ctry_code", MotProperties.CTRY_CODE_US);
			dbrItmLdLic.SetColumnValue("lic_category", MotProperties.LIC_CATEGORY);
			dbrItmLdLic.SetColumnValue("lic_applied", MotProperties.LIC_APPLIED_GOV);
			dbrItmLdLic.SetColumnValue("lga_code", MotProperties.LGA_CODE_BIS);
			dbrItmLdLic.SetColumnValue("lic_type", MotProperties.LIC_TYP_LIC_EXC_REQ);
			dbrItmLdLic.SetColumnValue("lic_applied_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
			dbrItmLdLic.SetColumnValue("lic_applied_by",MotProperties.MOT_EXP_DET);

			p_aContainer.InsertRecord(dbrItmLdLic);
		}

		m_Log.logExit(methodName, 1);
	}

	/**
	 * Method used to delete the corresponding record in ems_expxt_rex_msg table when the
	 * PARTNER GOV Rule has been applied
	 * 
	 */
	private void removeRexMsgRecord(EntityContainer p_aContainer, String p_strItemNum) throws Exception {
		String methodName = "removeRexMsgRecord()";
		m_Log.logEntry(methodName, 1);

		Vector vRexmsgList;
		DBRecord dbrRexMsg;
		String strRexBusKey = null;
		String strRexItem = null;
		int iMsgId = 0;

		// Get records from ems_exptx_rex_msg
		vRexmsgList = p_aContainer.GetRecordsByTableName("ems_exptx_rex_msg");
		if (vRexmsgList != null && vRexmsgList.size() > 0) {
			for (int i = 0; i < vRexmsgList.size(); i++) {
				dbrRexMsg = (DBRecord) vRexmsgList.elementAt(i);

				if (dbrRexMsg.GetColumnValue("business_key") != null) {
					strRexBusKey = (String) dbrRexMsg.GetColumnValue("business_key");
					strRexItem = (String) DBRecord.LoadText(strRexBusKey, DBRecordKey.class).GetColumnValue("item_num");
				}
				if (dbrRexMsg.GetColumnValue("msg_id") != null) iMsgId = ((Number) dbrRexMsg.GetColumnValue("msg_id")).intValue();

				if (iMsgId == 143 && strRexItem != null && strRexItem.equals(p_strItemNum)) {
					m_Log.logDebug("Removing rex msg: " + dbrRexMsg.GetKey().toString(), 20);
					p_aContainer.DeleteRecordByKey(dbrRexMsg.GetKey());
					break;
				}
			}
		}
		m_Log.logExit(methodName, 1);
	}

	private boolean licReqRexMsgExists(EntityContainer p_aContainer) throws Exception {
		String methodName = "licReqRexMsgExists()";
		m_Log.logEntry(methodName, 1);

		Vector vRexmsgList;
		DBRecord dbrRexMsg;
		boolean blicReqRexMsgExists = false;
		int iMsgId = 0;

		// Get records from ems_exptx_rex_msg
		vRexmsgList = p_aContainer.GetRecordsByTableName("ems_exptx_rex_msg");
		if (vRexmsgList != null && vRexmsgList.size() > 0) {
			for (int i = 0; i < vRexmsgList.size(); i++) {
				dbrRexMsg = (DBRecord) vRexmsgList.elementAt(i);

				if (dbrRexMsg.GetColumnValue("msg_id") != null) iMsgId = ((Number) dbrRexMsg.GetColumnValue("msg_id")).intValue();

				if (iMsgId == 143) {
					blicReqRexMsgExists = true;
					break;
				}
			}
		}
		m_Log.logExit(methodName, 1);
		return blicReqRexMsgExists;
	}

} // End Class
