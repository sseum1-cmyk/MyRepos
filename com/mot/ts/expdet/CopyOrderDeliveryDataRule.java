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
 *  This rule will copy the following from Order to Delivery and from Delivery to Shipment
 *  	- Item Notes
 *  	- Item License data
 *      - Item Pre Export Notification data
 *      - Partner Embargo data
 *      - Comments data
 *  
 *  <b>Log group:</b> <Mot_copy_order_data_rule, mot_cpy> <b>Log level:</b> 1-100
 *
 *	to debug add logging to the "Extension Engine" service for the mot_cpy log group level 1 to 100
 *  writes to the ExtensionEngine_yyyymmddtttttt.log log file
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    khw743      10/20/2011   Initial creation
 *    c18530      09/27/2012   Correct License Copy bug - if the user runs export determination after the transaction has been interfaced
 *								the copied licenses and/or license exceptions are deleted (because the ems_exptx_itm_ld_lic.lic_applied_by
 *								field is set to EXPORT_DTERMINATION) and the license and/or license exceptions are not re-copied (because
 *								the ems_exptx_itm_ld.user_lic_reqd_ind is non-null). The fix is to set the lic_applied_by filed to the value
 *								'COPY_RULE_<user_name>' this will prevent the license and/or license exception from getting deleted. Also
 *								changed the created_by and last_modified_by on copied ems_exptx_itm_ld records.
 *								*** search on "gs 09/27/2012" ***
 * <pre>
 * 
 */

public class CopyOrderDeliveryDataRule extends GenericRule {

	private static String m_ClassName = CopyOrderDeliveryDataRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.COPY_ORDER_DELIVERY_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public CopyOrderDeliveryDataRule() throws Exception {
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

		DBRecord dbrExptx = null;
		DBRecord dbrItem;
		DBRecord dbrPtnr=null;;
		DBRecord dbrMatchingItem;
		DBRecord dbrMatchingPtnr;
		String strExptxSubType;
		boolean bDelivery = false;
		boolean commentsCopied = false;
		
		Vector vItemList;
		Vector vPtnrList;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", "Copy Order Delivery Data Rule");

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxSubType = (String) dbrExptx.GetColumnValue("exptx_sub_type");

			m_Log.logDebug("Processing Copy Order Delivery Data Rule for Transaction :" + dbrExptx.GetKey().toString(),1);

			if (strExptxSubType.equals("ORDER")) {
				m_Log.logDebug("Copy Order Delivery Data Rule not applicable for Record :" + dbrExptx.GetKey().toString(),1);
				return;
			}
			else if (strExptxSubType.equals("DELIVERY")) {
				bDelivery = true;
				m_Log.logDebug("This is a delivery :" + dbrExptx.GetKey().toString(), 2);
			}
			else if (strExptxSubType.equals("SHIPMENT")) {
				m_Log.logDebug("This is a shipment :" + dbrExptx.GetKey().toString(), 2);
			}

			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");
			vPtnrList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");
			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);
			m_Log.logDebug("Total # of Partners: " + vPtnrList.size(), 5);

			//Start iterating through the items and try to find the matching Order or Delivery item
			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				if (bDelivery) {
					dbrMatchingItem = BusinessUtil.getMatchingOrderItemForThisDeliveryItem(dbrItem, aConnection, m_Log);
				}
				else { //Has to be a shipment
					dbrMatchingItem = BusinessUtil.getMatchingDeliveryOrOrderItemForThisShipmentItem(dbrItem, aConnection, m_Log);
				}
				if (dbrMatchingItem == null) {
					m_Log.logDebug("Matching Order/delivery item not found for delivery/shipment item: " + dbrItem.GetKey().toString(), 20);
					continue;
				}

				//Matching item found, now compare the significant fields to decide whether copy should happen
				//Significant fields: Product id, quantity, ultimate consignee and exporter
				if (significantMatch(bDelivery, dbrMatchingItem, dbrItem, aConnection, aContainer)) {
					//Go forward with the copy
					//Copy License decision records, if a user decision doesn't exist already
					copyLicense(dbrMatchingItem, dbrItem, aConnection, aContainer);

					//Copy Item notes from order to delivery
					copyItemNotes(dbrMatchingItem, dbrItem, aConnection, aContainer);
					
					//Copy Item Pre export notification from order to delivery
					copyPreExportNotification(dbrMatchingItem, dbrItem, aConnection, aContainer);
				}
				else {
					m_Log.logDebug("Significant fields didn't match for item: " + dbrItem.GetKey().toString(), 3);
				}
			}
			
			//Start iterating through the Partners and try to find the matching Order or Delivery item
			for (int i=0; i<vPtnrList.size(); i++) {
				dbrPtnr = (DBRecord) vPtnrList.elementAt(i);
				m_Log.logDebug("Processing Partner: " + dbrPtnr.GetKey().toString(), 10);

				if (bDelivery) {
					dbrMatchingPtnr = BusinessUtil.getMatchingOrderPtnrForThisDeliveryPtnr(dbrPtnr, aConnection, m_Log);
				}
				else { //Has to be a shipment
					dbrMatchingPtnr = BusinessUtil.getMatchingDeliveryOrOrderPtnrForThisShipmentPtnr(dbrPtnr, aConnection, m_Log);
				}
				if (dbrMatchingPtnr == null) {
					m_Log.logDebug("Matching Order/delivery Ptnr not found for delivery/shipment Ptnr: " + dbrPtnr.GetKey().toString(), 20);
					continue;
				}

				//Matching ptnr found, now compare the significant fields to decide whether copy should happen
				//Significant fields: ptnr id, ptnr type
				if (significantMatchingPtnr(dbrMatchingPtnr, dbrPtnr)) {
					//Go forward with the copy
					//Copy Embargo records for delivery/shipment
					copyEmbargo(dbrMatchingPtnr, dbrPtnr, aConnection, aContainer);
					copyManualReview(dbrMatchingPtnr, dbrPtnr, aConnection, aContainer);
					if(!commentsCopied){
						//Copy Comments from order to delivery
						copyComments(dbrMatchingPtnr, dbrPtnr, aConnection, aContainer);
						commentsCopied = true;
					}

				}else {
					m_Log.logDebug("Significant fields didn't match for Partner: " + dbrPtnr.GetKey().toString(), 3);
				}
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Copy Order Delivery Data Rule (new)", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	private boolean significantMatch(boolean p_bDelivery, DBRecord p_dbrMatchItm, DBRecord p_dbrCurrentItm, EntityConnection p_eConnection, EntityContainer p_contEmsExptx) throws Exception {
		String methodName = "significantMatch()";
		m_Log.logEntry(methodName, 1);

		boolean bResult = false;

		//Get Matching item's exporter, ultimate con, product and qty
		String strMatchExportPtnrId = BusinessUtil.getItemPartnerID(p_dbrMatchItm, "PTNR_EXPORTER", p_eConnection,  m_Log);
		String strMatchUltimatePtnrId = BusinessUtil.getItemUltimateConsigneeID(p_dbrMatchItm, p_eConnection,  m_Log);
		String strMatchProductId = (String) p_dbrMatchItm.GetColumnValue("prod_id");
		Double doMatchQty = (Double) p_dbrMatchItm.GetColumnValue("qty_ord");

		//Get current item's exporter, ultimate con, product and qty
		String strItmExportPtnrId = (String) BusinessUtil.getItemPartner("PTNR_EXPORTER", p_dbrCurrentItm, p_contEmsExptx, m_Log).GetColumnValue("ptnr_id");
		String strItmUltimatePtnrId = (String) BusinessUtil.getUltimateConsignee(p_dbrCurrentItm, p_contEmsExptx, m_Log).GetColumnValue("ptnr_id");
		String strItmProductId = (String) p_dbrCurrentItm.GetColumnValue("prod_id");
		Double doItmQty;
		if (p_bDelivery) doItmQty = (Double) p_dbrCurrentItm.GetColumnValue("qty_ord");
		else doItmQty = (Double) p_dbrCurrentItm.GetColumnValue("qty_shipped");

		m_Log.logDebug("Export Partner IDs to match [strMatchExportPtnrId][strItmExportPtnrId] ==> [" + strMatchExportPtnrId + "] [" + strItmExportPtnrId + "]", 2);
		m_Log.logDebug("Ultimate Partner IDs to match [strMatchUltimatePtnrId][strItmUltimatePtnrId] ==> [" + strMatchUltimatePtnrId + "] [" + strItmUltimatePtnrId + "]", 2);
		m_Log.logDebug("Product IDs to match [strMatchProductId][strItmProductId] ==> [" + strMatchProductId + "] [" + strItmProductId + "]", 2);
		m_Log.logDebug("Qtys to match [doMatchQty][doItmQty] ==> [" + doMatchQty.doubleValue() + "] [" + doItmQty.doubleValue() + "]", 2);

		//Compare the values
		if (BusinessUtil.areFieldsEqual(strItmExportPtnrId, strMatchExportPtnrId) && 
				BusinessUtil.areFieldsEqual(strItmUltimatePtnrId, strMatchUltimatePtnrId) && 
				BusinessUtil.areFieldsEqual(strItmProductId, strMatchProductId) && 
				BusinessUtil.areFieldsLessThanOrEqual(doItmQty, doMatchQty)) {
			m_Log.logDebug("All significant fields match for item: " + p_dbrCurrentItm.GetKey().toString(), 5);

			bResult = true;
		}

		m_Log.logExit(methodName, 1);

		return bResult;
	}

	private void copyLicense(DBRecord p_dbrMatchItm, DBRecord p_dbrCurrentItm, EntityConnection p_eConnection, EntityContainer p_contEmsExptx) throws Exception {
		String methodName = "copyLicense()";
		m_Log.logEntry(methodName, 1);

		//Get ems_exptx_itm_ld records for the match item
		String strLDSql = "select * from ems_exptx_itm_ld where exptx_type = :exptx_type and exptx_num = :exptx_num and sub_org = :sub_org and item_num = :item_num";
		Vector vItmLdList = TradeSphere.runSelectSql(strLDSql, p_dbrMatchItm.GetKey(), p_eConnection);

		DBRecord dbrFromLd;
		DBRecord dbrToLd;
		DBRecord dbrTempLd = null;
		if (vItmLdList != null && vItmLdList.size() > 0) {

			for (int i=0; i< vItmLdList.size(); i++) {
				dbrFromLd = (DBRecord) vItmLdList.elementAt(i);
				dbrFromLd.SetTableName("ems_exptx_itm_ld");
				m_Log.logDebug("Got matchLD record: " + dbrFromLd.GetKey().toString(), 3);
				//Check if this LD already exists on the current item with a user decision
				dbrToLd = dbrFromLd.CopyRecord(true);
				dbrToLd.SetColumnValue("exptx_num", p_dbrCurrentItm.GetColumnValue("exptx_num"));
				dbrToLd.SetColumnValue("item_num", p_dbrCurrentItm.GetColumnValue("item_num"));
				dbrToLd.SetColumnValue("exptx_type", p_dbrCurrentItm.GetColumnValue("exptx_type"));
				// gs 09/27/2012 start
				dbrToLd.SetColumnValue("created_by", "COPY_RULE");
				// gs 09/27/2012 end
				dbrToLd.SetColumnValue("created_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				// gs 09/27/2012 start
				dbrToLd.SetColumnValue("last_modified_by", "COPY_RULE");
				// gs 09/27/2012 end
				dbrToLd.SetColumnValue("last_modified_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrTempLd = p_contEmsExptx.FindRecord(dbrToLd.GetKey());

				if (dbrTempLd != null) { //LD record already exists, so check the user decision
					if (dbrTempLd.GetColumnValue("user_lic_reqd_ind") != null) {
						m_Log.logDebug("LD Record exists with a user decision: " + dbrTempLd.GetKey().toString(), 3);
						continue;
					}
					else {
						m_Log.logDebug("LD Record exists but without a user decision, so will be deleted: " + dbrTempLd.GetKey().toString(), 3);
						p_contEmsExptx.DeleteRecordByKey(dbrTempLd.GetKey());
					}
				}
				//Create the LD record
				p_contEmsExptx.InsertRecord(dbrToLd);

				//Copy ld_lic records
				copyLdLic(p_dbrCurrentItm, dbrFromLd, p_eConnection, p_contEmsExptx);
			}
		}

		m_Log.logExit(methodName, 1);
	}

	private void copyLdLic(DBRecord p_dbrCurrentItm, DBRecord dbrMatchLD, EntityConnection p_eConnection, EntityContainer p_contEmsExptx) throws Exception {
		String methodName = "copyLdLic()";
		m_Log.logEntry(methodName, 1);

		//Get ems_exptx_itm_ld records for the match item
		String strLDLicSql = "select * from ems_exptx_itm_ld_lic where exptx_type = :exptx_type and exptx_num = :exptx_num and sub_org = :sub_org and item_num = :item_num and ctry_code = :ctry_code and lic_category = :lic_category";
		Vector vItmLdLicList = TradeSphere.runSelectSql(strLDLicSql, dbrMatchLD.GetKey(), p_eConnection);

		DBRecord dbrFromLdLic;
		DBRecord dbrToLdLic;
		if (vItmLdLicList != null && vItmLdLicList.size() > 0) {

			for (int i=0; i< vItmLdLicList.size(); i++) {
				dbrFromLdLic = (DBRecord) vItmLdLicList.elementAt(i);
				dbrFromLdLic.SetTableName("ems_exptx_itm_ld_lic");
				m_Log.logDebug("Got match LD Lic record: " + dbrFromLdLic.GetKey().toString(), 3);
				dbrToLdLic = dbrFromLdLic.CopyRecord(true);
				dbrToLdLic.SetColumnValue("exptx_num", p_dbrCurrentItm.GetColumnValue("exptx_num"));
				dbrToLdLic.SetColumnValue("item_num", p_dbrCurrentItm.GetColumnValue("item_num"));
				dbrToLdLic.SetColumnValue("exptx_type", p_dbrCurrentItm.GetColumnValue("exptx_type"));
				// gs 09/27/2012 start
				dbrToLdLic.SetColumnValue("lic_applied_by", "COPY_RULE_" + dbrFromLdLic.GetColumnValue("lic_applied_by"));
				// gs 09/27/2012 end
				dbrToLdLic.SetColumnValue("lic_applied_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));

				p_contEmsExptx.InsertRecord(dbrToLdLic);
			}
		}


		m_Log.logExit(methodName, 1);
	}

	private void copyItemNotes(DBRecord p_dbrMatchItm, DBRecord p_dbrCurrentItm, EntityConnection p_eConnection, EntityContainer p_contEmsExptx) throws Exception {
		String methodName = "CopyItemNotes()";
		m_Log.logEntry(methodName, 1);

		//Get ems_exptx_itm_note records for the match item
		String strItmNoteSql = "select * from ems_exptx_itm_note where exptx_type = :exptx_type and exptx_num = :exptx_num and sub_org = :sub_org and item_num = :item_num";
		Vector vItmNoteList = TradeSphere.runSelectSql(strItmNoteSql, p_dbrMatchItm.GetKey(), p_eConnection);

		DBRecord dbrFromNote;
		DBRecord dbrToNote;
		DBRecord dbrTempNote = null;
		if (vItmNoteList != null && vItmNoteList.size() > 0) {

			for (int i=0; i< vItmNoteList.size(); i++) {
				dbrFromNote = (DBRecord) vItmNoteList.elementAt(i);
				dbrFromNote.SetTableName("ems_exptx_itm_note");
				m_Log.logDebug("Got match item note record: " + dbrFromNote.GetKey().toString(), 3);
				//Check if this note already exists on the current item 
				dbrToNote = dbrFromNote.CopyRecord(true);
				dbrToNote.SetColumnValue("exptx_num", p_dbrCurrentItm.GetColumnValue("exptx_num"));
				dbrToNote.SetColumnValue("item_num", p_dbrCurrentItm.GetColumnValue("item_num"));
				dbrToNote.SetColumnValue("exptx_type", p_dbrCurrentItm.GetColumnValue("exptx_type"));

				dbrTempNote = p_contEmsExptx.FindRecord(dbrToNote.GetKey());

				if (dbrTempNote != null) { 
					m_Log.logDebug("Item note exists, so will be deleted: " + dbrTempNote.GetKey().toString(), 3);
					p_contEmsExptx.DeleteRecordByKey(dbrTempNote.GetKey());
				}
				//Create the item_note record
				p_contEmsExptx.InsertRecord(dbrToNote);
			}
		}
		m_Log.logExit(methodName, 1);

	}
	
	private boolean significantMatchingPtnr(DBRecord p_dbrMatchPtnr, DBRecord p_dbrCurrentPtnr) throws Exception {
		String methodName = "significantMatchingPtnr()";
		m_Log.logEntry(methodName, 1);

		boolean bResult = false;


		//Get matching and current partner details to match
		String strMatchPtnrId = (String) p_dbrMatchPtnr.GetColumnValue("ptnr_id");
		String strMatchPtnrType = (String) p_dbrMatchPtnr.GetColumnValue("ptnr_type");

		String strCurrentPtnrId = (String) p_dbrCurrentPtnr.GetColumnValue("ptnr_id");
		String strCurrentPtnrType = (String) p_dbrCurrentPtnr.GetColumnValue("ptnr_type");

		//Compare the values
		if (BusinessUtil.areFieldsEqual(strMatchPtnrId, strCurrentPtnrId) && 
				BusinessUtil.areFieldsEqual(strMatchPtnrType, strCurrentPtnrType)) {
			m_Log.logDebug("All significant fields match for Pntr: " + p_dbrCurrentPtnr.GetKey().toString(), 5);

			bResult = true;
		}

		m_Log.logExit(methodName, 1);

		return bResult;
	}
	
	private void copyEmbargo(DBRecord dbrMatchingPtnr, DBRecord dbrPtnr, EntityConnection aConnection, EntityContainer aContainer) throws Exception {
		
		String methodName = "copyEmbargo()";
		m_Log.logEntry(methodName, 1);

		//Get ems_exptx_ptnr_exp records for the matching partner
		m_Log.logDebug("Check Embargo records available for Ptnr:  " + dbrMatchingPtnr.toString().toString(), 3);
		String strEmbargoSql = "select * from ems_exptx_ptnr_exp where exptx_type = :exptx_type and exptx_num = :exptx_num and " +
				"sub_org = :sub_org and ptnr_id = :ptnr_id and ptnr_type = :ptnr_type and ctl_code like '%EMBARGO'";
		
		Vector vPtnrEmbargoList = TradeSphere.runSelectSql(strEmbargoSql, dbrMatchingPtnr, aConnection);

		DBRecord dbrFromEmbargo;
		DBRecord dbrToEmbargo;
		DBRecord dbrTempEmbargo = null;
		if (vPtnrEmbargoList != null && vPtnrEmbargoList.size() > 0) {

			for (int i=0; i< vPtnrEmbargoList.size(); i++) {
				dbrFromEmbargo = (DBRecord) vPtnrEmbargoList.elementAt(i);
				dbrFromEmbargo.SetTableName("ems_exptx_ptnr_exp");
				m_Log.logDebug("Got matching record: " + dbrFromEmbargo.GetKey().toString(), 3);
				//Check if this Embargo record already exists on the current partner
				dbrToEmbargo = dbrFromEmbargo.CopyRecord(true);
				dbrToEmbargo.SetColumnValue("exptx_num", dbrPtnr.GetColumnValue("exptx_num"));
				dbrToEmbargo.SetColumnValue("exptx_type", dbrPtnr.GetColumnValue("exptx_type"));
				dbrToEmbargo.SetColumnValue("created_by", "COPY_RULE");
				dbrToEmbargo.SetColumnValue("created_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrToEmbargo.SetColumnValue("last_modified_by", "COPY_RULE");
				dbrToEmbargo.SetColumnValue("last_modified_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrTempEmbargo = aContainer.FindRecord(dbrToEmbargo.GetKey());

				if (dbrTempEmbargo != null) {
				    m_Log.logDebug("Embargo Record already exists, so will be deleted: " + dbrTempEmbargo.GetKey().toString(), 3);
					aContainer.DeleteRecordByKey(dbrTempEmbargo.GetKey());
					
				}
				//Create the Embargo record
				aContainer.InsertRecord(dbrToEmbargo);


			}
		}

		m_Log.logExit(methodName, 1);
	}
	
private void copyManualReview(DBRecord dbrMatchingPtnr, DBRecord dbrPtnr, EntityConnection aConnection, EntityContainer aContainer) throws Exception {
		
		String methodName = "copyEmbargo()";
		m_Log.logEntry(methodName, 1);

		//Get ems_exptx_ptnr_exp records for the matching partner
		m_Log.logDebug("Check MANUAL REVIEW FLAG records available for Ptnr:  " + dbrMatchingPtnr.toString().toString(), 3);
		String strEmbargoSql = "select * from ems_exptx_ptnr_exp where exptx_type = :exptx_type and exptx_num = :exptx_num and " +
				"sub_org = :sub_org and ptnr_id = :ptnr_id and ptnr_type = :ptnr_type and ctl_code = '"+MotProperties.MANUAL_REVIEW_FLAG+"'";
		
		Vector vPtnrEmbargoList = TradeSphere.runSelectSql(strEmbargoSql, dbrMatchingPtnr, aConnection);

		DBRecord dbrFromEmbargo;
		DBRecord dbrToEmbargo;
		DBRecord dbrTempEmbargo = null;
		if (vPtnrEmbargoList != null && vPtnrEmbargoList.size() > 0) {

			for (int i=0; i< vPtnrEmbargoList.size(); i++) {
				dbrFromEmbargo = (DBRecord) vPtnrEmbargoList.elementAt(i);
				dbrFromEmbargo.SetTableName("ems_exptx_ptnr_exp");
				m_Log.logDebug("Got matching record: " + dbrFromEmbargo.GetKey().toString(), 3);
				//Check if this MANUAL_REVIEW_FLAG record already exists on the current partner
				dbrToEmbargo = dbrFromEmbargo.CopyRecord(true);
				dbrToEmbargo.SetColumnValue("exptx_num", dbrPtnr.GetColumnValue("exptx_num"));
				dbrToEmbargo.SetColumnValue("exptx_type", dbrPtnr.GetColumnValue("exptx_type"));
				dbrToEmbargo.SetColumnValue("created_by", "COPY_RULE");
				dbrToEmbargo.SetColumnValue("created_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrToEmbargo.SetColumnValue("last_modified_by", "COPY_RULE");
				dbrToEmbargo.SetColumnValue("last_modified_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrTempEmbargo = aContainer.FindRecord(dbrToEmbargo.GetKey());

				if (dbrTempEmbargo != null) {
				    m_Log.logDebug("MANUAL REVIEW FLAG Record already exists, so will be deleted: " + dbrTempEmbargo.GetKey().toString(), 3);
					aContainer.DeleteRecordByKey(dbrTempEmbargo.GetKey());
					
				}
				//Create the MANUAL_REVIEW_FLAG record
				aContainer.InsertRecord(dbrToEmbargo);


			}
		}

		m_Log.logExit(methodName, 1);
	}
	
	private void copyComments(DBRecord dbrMatchingPtnr, DBRecord dbrPtnr, EntityConnection aConnection, EntityContainer aContainer) throws Exception {
		
		String methodName = "copyEmbargo()";
		m_Log.logEntry(methodName, 1);

		//Get ems_exptx_ptnr_exp records for the matching partner
		m_Log.logDebug("Check Comment records available for Order/Delivery:  " + dbrMatchingPtnr.toString().toString(), 3);
		String strEmbargoSql = "select * from ems_exptx_cmnt where exptx_type = :exptx_type and exptx_num = :exptx_num and sub_org = :sub_org";		
		
		Vector vPtnrCommentsList = TradeSphere.runSelectSql(strEmbargoSql, dbrMatchingPtnr, aConnection);
		boolean isCommentCopied = false;
		DBRecord dbrFromComments;
		DBRecord dbrToComments;
		DBRecord dbrTempComments = null;
		if (vPtnrCommentsList != null && vPtnrCommentsList.size() > 0) {

			for (int i=0; i< vPtnrCommentsList.size(); i++) {
				dbrFromComments= (DBRecord) vPtnrCommentsList.elementAt(i);
				dbrFromComments.SetTableName("ems_exptx_cmnt");
				m_Log.logDebug("Got matching record: " + dbrFromComments.GetKey().toString(), 3);
				//Check if this comments record already exists on the current partner
				dbrToComments = dbrFromComments.CopyRecord(true);
				dbrToComments.SetColumnValue("exptx_num", dbrPtnr.GetColumnValue("exptx_num"));
				dbrToComments.SetColumnValue("exptx_type", dbrPtnr.GetColumnValue("exptx_type"));
				dbrToComments.SetColumnValue("created_by", "COPY_RULE");
				dbrToComments.SetColumnValue("cmnt", "COPIED FROM ORDER: "+dbrFromComments.GetColumnValue("cmnt")); 
				dbrToComments.SetColumnValue("created_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrToComments.SetColumnValue("last_modified_by", "COPY_RULE");
				dbrToComments.SetColumnValue("last_modified_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
				dbrTempComments = aContainer.FindRecord(dbrToComments.GetKey());

				if (dbrTempComments != null) {
				    m_Log.logDebug("Comments Record already exists, so will be deleted: " + dbrTempComments.GetKey().toString(), 3);
					aContainer.DeleteRecordByKey(dbrTempComments.GetKey());
				}
				//Create the comments record
				aContainer.InsertRecord(dbrToComments);
				isCommentCopied = true;

			}
		}

		m_Log.logExit(methodName, 1);
	}

	private void copyPreExportNotification(DBRecord p_dbrMatchItm, DBRecord p_dbrCurrentItm, EntityConnection p_eConnection, EntityContainer p_contEmsExptx) throws Exception {
	String methodName = "copyPreExportNotification()";
	m_Log.logEntry(methodName, 1);

	//Get ems_exptx_itm_ref records for the match item
	String strItmPreExportNotificationSql = "select * from ems_exptx_itm_ref where exptx_type = :exptx_type and exptx_num = :exptx_num and sub_org = :sub_org and item_num = :item_num " +
			"and reference_type = '"+MotProperties.PRE_EXPORT_NOTIFICATION+"'";
	Vector vItmPreExportNotificationList = TradeSphere.runSelectSql(strItmPreExportNotificationSql, p_dbrMatchItm.GetKey(), p_eConnection);

	DBRecord dbrFromPreExportNotification;
	DBRecord dbrToPreExportNotification;
	DBRecord dbrTempPreExportNotification = null;
	if (vItmPreExportNotificationList != null && vItmPreExportNotificationList.size() > 0) {

		for (int i=0; i< vItmPreExportNotificationList.size(); i++) {
			dbrFromPreExportNotification = (DBRecord) vItmPreExportNotificationList.elementAt(i);
			dbrFromPreExportNotification.SetTableName("ems_exptx_itm_ref");
			m_Log.logDebug("Got match item Pre Export Notificaiton record: " + dbrFromPreExportNotification.GetKey().toString(), 3);
			//Check if this PreExportNotification already exists on the current item 
			dbrToPreExportNotification = dbrFromPreExportNotification.CopyRecord(true);
			dbrToPreExportNotification.SetColumnValue("exptx_num", p_dbrCurrentItm.GetColumnValue("exptx_num"));
			dbrToPreExportNotification.SetColumnValue("item_num", p_dbrCurrentItm.GetColumnValue("item_num"));
			dbrToPreExportNotification.SetColumnValue("exptx_type", p_dbrCurrentItm.GetColumnValue("exptx_type"));

			dbrTempPreExportNotification = p_contEmsExptx.FindRecord(dbrToPreExportNotification.GetKey());

			if (dbrTempPreExportNotification != null) { 
				m_Log.logDebug("Item PreExportNotification exists, so will be deleted: " + dbrTempPreExportNotification.GetKey().toString(), 3);
				p_contEmsExptx.DeleteRecordByKey(dbrTempPreExportNotification.GetKey());
			}
			//Create the ems_exptx_itm_ref record
			p_contEmsExptx.InsertRecord(dbrToPreExportNotification);
		}
	}
	m_Log.logExit(methodName, 1);

}

} 

