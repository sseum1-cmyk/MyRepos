package com.mot.ts.expdet;

import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>	
 *  This rule will copy the following from Order to Order temp table
 *		- Item License data
 *      - Embargo data
 *      - Pre Export Notification data
 *      - Comments data
 *  
 *  <b>Log group:</b> <Mot_copy_order_data_rule, mot_susrlic> <b>Log level:</b> 1-100
 *
 *	to debug add logging to the "Extension Engine" service for the mot_cpy log group level 1 to 100
 *  writes to the ExtensionEngine_yyyymmddtttttt.log log file
 *
 *  <b>Maintenance History:</b>
 *    By            Date      	 Comments
 *    ----------------------------------------------------------------------
 *    predrags      05/10/2013   Initial creation
 * <pre>
 * 
 */

public class SaveUserLicenseDecisionsRule extends GenericRule {

	private static String m_ClassName = SaveUserLicenseDecisionsRule.class.getName();

	private static LogUtil m_Log;
	
	private static String strFindMotExptx = "select * from mot_exptx where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strDelPtnrLnkSql = "delete from mot_exptx_ptnr_lnk where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strDelPtnrSql = "delete from mot_exptx_ptnr where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strDelMotExptxItmLdLicSql = "delete from mot_exptx_itm_ld_lic where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strDelMotExptxItmLdSql = "delete from mot_exptx_itm_ld where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strDelMotExptxItmSql = "delete from mot_exptx_itm where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strMotExptxUpdateSql = "update mot_exptx set save_usr_lic_dec_flg = NULL" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strExptxItmLdSql = "select * from ems_exptx_itm_ld" +
			" where item_num = :item_num and exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org" +
			" and (user_lic_reqd_ind IS NOT NULL)";
	
	private static String strExptxItmLdLicSql = "select * from ems_exptx_itm_ld_lic where" +
			" exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and" +
			" ctry_code = :ctry_code and item_num = :item_num  and lic_category = :lic_category";
	
	private static String strExptxItmPtnrSql = "select * from ems_exptx_ptnr" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";

	private static String strExptxItmPtnrLnkSql = "select * from ems_exptx_ptnr_lnk" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org" +
			" and ptnr_id = :ptnr_id and ptnr_type = :ptnr_type";

	private static String strDelMotExptxPtnrExpSql = "delete from mot_exptx_ptnr_exp" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strPtnrExpSql = "select * from ems_exptx_ptnr_exp where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strDelMotExptxItmRefSql = "delete from mot_exptx_itm_ref" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";

	private static String strItemRefSql = "select * from ems_exptx_itm_ref where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and reference_type = '"+MotProperties.PRE_EXPORT_NOTIFICATION+"'";
	
	private static String strDelMotExptxCommentSql = "delete from mot_exptx_cmnt" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";

	private static String strCommentSql = "select * from ems_exptx_cmnt where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.SAVE_USER_LICENSE_DECISIONS_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public SaveUserLicenseDecisionsRule() throws Exception {
		super();
	}

	/**
	 * Invokes the rule for a given transaction for Orders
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
		String strExptxSubType;
		
		DBRecord dbrMotExptx = null;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", "Save User License decisions Rule");

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxSubType = (String) dbrExptx.GetColumnValue("exptx_sub_type");

			m_Log.logDebug("Processing Save User License Decisions Rule for Transaction :" + dbrExptx.GetKey().toString(),1);

			if (strExptxSubType.equals("DELIVERY")) {
				m_Log.logDebug("Preserve And Restore Licensing Data Rule not applicable for Record :" + dbrExptx.GetKey().toString(),1);
				return;
			}
			else if (strExptxSubType.equals("SHIPMENT")) {
				m_Log.logDebug("PPreserve And Restore Licensing Data Rule not applicable for Record :" + dbrExptx.GetKey().toString(),1);
				return;
			}
			else if (strExptxSubType.equals("ORDER")) {
				m_Log.logDebug("This is a order :" + dbrExptx.GetKey().toString(),1);
			}

			DBRecordKey dbrMotExptxKey = new DBRecordKey("mot_exptx");
			dbrMotExptxKey.SetColumnValues(dbrExptx.GetKey(), true, true);
//			dbrMotExptxKey.SetTableName("mot_exptx");
			
//			dbrMotExptx = aContainer.FindRecord(dbrMotExptxKey);
			Vector vMotExptx = TradeSphere.runSelectSql(strFindMotExptx, dbrMotExptxKey, aConnection);

			//this check is safety measure for malfunctioning Change Order Copy Rule
			//or if manual drop of records in temp table has occurred 
			if (vMotExptx.size() > 0) {
				dbrMotExptx = (DBRecord)vMotExptx.elementAt(0);
				String strSaveUsrDec = (String)dbrMotExptx.GetColumnValue("save_usr_lic_dec_flg");
				
				//has Change Order Copy Rule instructed Save User License Decisions procedure 
				if (strSaveUsrDec != null && !strSaveUsrDec.trim().equals("")) {
					
					TradeSphere.runUpdateDeleteSql(strMotExptxUpdateSql, dbrMotExptx, aConnection);
					
					m_Log.logDebug("Order to save User License Decisions Data issued. Save data!", 1);
					
					SaveUserLicenseDecisions(dbrExptx, dbrMotExptx, aConnection, aContainer);
					SaveEmbargoDecisions(dbrExptx, dbrMotExptx, aConnection, aContainer);
					SavePreExportNotifications(dbrExptx, dbrMotExptx, aConnection, aContainer);
					SaveComments(dbrExptx, dbrMotExptx, aConnection, aContainer);
				
				} else {
					m_Log.logDebug("Order to save User License Decisions Data wasn't issued. Do Nothing.", 1);
				}
			}
			
		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Save User License Decisions Rule (new)", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}
			
	private void SaveUserLicenseDecisions(DBRecord p_dbrExptx, DBRecord dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer)  throws Exception  {			
		
		Vector vPtnrList;
		Vector vPtnrLnkList;
		DBRecord dbrNewPtnr = null;
		DBRecord dbrNewPtnrLnk = null;
		
		Vector vExptxItmList;
		Vector vExptxItemLdList;
		Vector vExptxItemLdLicList;
		
		DBRecord dbrExptxItem = null;
		
		DBRecord dbrMotExptxItem = null;
		DBRecord dbrMotExptxItemLd = null;
		DBRecord dbrMotExptxItemLdLic = null;
		

		//drop all partners data from partner temp tables
		
		m_Log.logDebug("Droping all partner data.", 5);
		TradeSphere.runUpdateDeleteSql(strDelPtnrLnkSql, p_dbrExptx.GetKey(), p_aConnection);
		TradeSphere.runUpdateDeleteSql(strDelPtnrSql, p_dbrExptx.GetKey(), p_aConnection);

		//save all transaction associated partners		
		vPtnrList = TradeSphere.runSelectSql(strExptxItmPtnrSql, p_dbrExptx, p_aConnection);
		
		for (int l=0; l<vPtnrList.size(); l++) {
			dbrNewPtnr = (DBRecord) vPtnrList.elementAt(l);

			dbrNewPtnr.SetTableName("mot_exptx_ptnr");

			TradeSphere.runInsertSql(dbrNewPtnr, p_aConnection);
			
			vPtnrLnkList = TradeSphere.runSelectSql(strExptxItmPtnrLnkSql, dbrNewPtnr, p_aConnection);
			
			
			for (int m=0; m<vPtnrLnkList.size(); m++) {
				dbrNewPtnrLnk = (DBRecord) vPtnrLnkList.elementAt(m);
				dbrNewPtnrLnk.SetTableName("mot_exptx_ptnr_lnk");

				TradeSphere.runInsertSql(dbrNewPtnrLnk, p_aConnection);
			}
		}
		
		//drop all saved data for current Transaction - snapshot save process
		TradeSphere.runUpdateDeleteSql(strDelMotExptxItmLdLicSql, p_dbrExptx.GetKey(), p_aConnection);
		TradeSphere.runUpdateDeleteSql(strDelMotExptxItmLdSql, p_dbrExptx.GetKey(), p_aConnection);
		TradeSphere.runUpdateDeleteSql(strDelMotExptxItmSql, p_dbrExptx.GetKey(), p_aConnection);
		
		//save license decisions
		vExptxItmList = p_aContainer.GetChildRecords(p_dbrExptx.GetKey(), "ems_exptx_itm");
		
		m_Log.logDebug("Total # of items in Order: " + vExptxItmList.size(), 5);

		for (int i=0; i<vExptxItmList.size(); i++) {
			
			dbrExptxItem = (DBRecord)vExptxItmList.elementAt(i);
			
			vExptxItemLdList = TradeSphere.runSelectSql(strExptxItmLdSql, dbrExptxItem, p_aConnection);
			
			m_Log.logDebug("Total # of found license decisions: " + vExptxItemLdList.size(), 5);
			/*Overriding the below logic as we would need item inspite of no license records to accomodate Pre Export Notification
			//check to see if there are reasons to create this Item in temp table, 
			//if User Decision doesn't exist for this Item we should not create this Item in temp table and we will skip this Item
			 * if(vExptxItemLdList.size()>0){ moved down after creation of item
			 */
			
				dbrMotExptxItem = new DBRecord("mot_exptx_itm");
				dbrMotExptxItem.SetColumnValues(dbrExptxItem.GetKey(), false, true);
				dbrMotExptxItem.SetColumnValue("prod_id", (String)dbrExptxItem.GetColumnValue("prod_id"));
				dbrMotExptxItem.SetColumnValue("qty_ord", (Double)dbrExptxItem.GetColumnValue("qty_ord"));
				dbrMotExptxItem.SetColumnValue("user_varchar_9", (String)dbrExptxItem.GetColumnValue("user_varchar_9"));
				m_Log.logDebug("Inserting new Item record in temp table.", 5);
				TradeSphere.runInsertSql(dbrMotExptxItem, p_aConnection);
				
				if(vExptxItemLdList.size()>0){
					
				//iterate trough found license decisions
				for (int j=0; j<vExptxItemLdList.size(); j++) {
	
					dbrMotExptxItemLd = (DBRecord)vExptxItemLdList.elementAt(j);
					dbrMotExptxItemLd.SetTableName("mot_exptx_itm_ld");
					
					m_Log.logDebug("Inserting new License Decidion in temp table.", 5);
					TradeSphere.runInsertSql(dbrMotExptxItemLd, p_aConnection);
					
					vExptxItemLdLicList = TradeSphere.runSelectSql(strExptxItmLdLicSql, dbrMotExptxItemLd, p_aConnection);
					
					m_Log.logDebug("Total # of licenses found for current decision: " + vExptxItemLdLicList.size(), 5);
					
					//save licenses if found for current license decision
					for (int k=0; k<vExptxItemLdLicList.size(); k++) {
						dbrMotExptxItemLdLic = (DBRecord)vExptxItemLdLicList.elementAt(k);
						dbrMotExptxItemLdLic.SetTableName("mot_exptx_itm_ld_lic");
						
						m_Log.logDebug("Inserting new License in temp table.", 5);
						TradeSphere.runInsertSql(dbrMotExptxItemLdLic, p_aConnection);
					}
				}
			}
		}
	}
	
private void SaveEmbargoDecisions(DBRecord p_dbrExptx, DBRecord dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer)  throws Exception  {
		
		m_Log.logDebug("Droping all Embargo Decisions data.", 5);
		// Drop all saved data for current transaction - snapshot save process
		TradeSphere.runUpdateDeleteSql(strDelMotExptxPtnrExpSql, p_dbrExptx, p_aConnection);
		
		//save Embargo decisions
		DBRecord dbrMotExptxPtnrExp = new DBRecord("mot_exptx_ptnr_exp");

		Vector dbrEmsExptxPtnrExpList = TradeSphere.runSelectSql(strPtnrExpSql, p_dbrExptx, p_aConnection);
		
		if(dbrEmsExptxPtnrExpList!=null && dbrEmsExptxPtnrExpList.size() > 0){
			for(int k=0;k<dbrEmsExptxPtnrExpList.size();k++){
				DBRecord dbrEmsExptxPtnrExp = (DBRecord) dbrEmsExptxPtnrExpList.get(k);

				dbrMotExptxPtnrExp.SetColumnValue("CTL_CODE", dbrEmsExptxPtnrExp.GetColumnValue("CTL_CODE"));
				dbrMotExptxPtnrExp.SetColumnValue("CTL_VALUE", dbrEmsExptxPtnrExp.GetColumnValue("CTL_VALUE"));
				dbrMotExptxPtnrExp.SetColumnValue("DESCRIPTION", dbrEmsExptxPtnrExp.GetColumnValue("DESCRIPTION"));
				dbrMotExptxPtnrExp.SetColumnValue("CTL_GROUP", dbrEmsExptxPtnrExp.GetColumnValue("CTL_GROUP"));
				dbrMotExptxPtnrExp.SetColumnValue("PTNR_ID", dbrEmsExptxPtnrExp.GetColumnValue("PTNR_ID"));
				dbrMotExptxPtnrExp.SetColumnValue("PTNR_TYPE", dbrEmsExptxPtnrExp.GetColumnValue("PTNR_TYPE"));
				dbrMotExptxPtnrExp.SetColumnValue("APPROVE_DATE", dbrEmsExptxPtnrExp.GetColumnValue("APPROVE_DATE"));
				dbrMotExptxPtnrExp.SetColumnValue("EXPIRE_DATE", dbrEmsExptxPtnrExp.GetColumnValue("EXPIRE_DATE"));
				dbrMotExptxPtnrExp.SetColumnValue("EXPTX_NUM", dbrEmsExptxPtnrExp.GetColumnValue("EXPTX_NUM"));
				dbrMotExptxPtnrExp.SetColumnValue("EXPTX_TYPE", dbrEmsExptxPtnrExp.GetColumnValue("EXPTX_TYPE"));
				dbrMotExptxPtnrExp.SetColumnValue("SUB_ORG", dbrEmsExptxPtnrExp.GetColumnValue("SUB_ORG"));
				m_Log.logDebug("Inserting new Embargo Decision in temp table.", 5);
				TradeSphere.runInsertSql(dbrMotExptxPtnrExp, p_aConnection);
			}
		}
	}

	private void SavePreExportNotifications(DBRecord p_dbrExptx, DBRecord dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer)  throws Exception  {
		
		m_Log.logDebug("Droping all Pre Export Notification data.", 5);
		// Drop all saved data for current transaction - snapshot save process
		TradeSphere.runUpdateDeleteSql(strDelMotExptxItmRefSql, p_dbrExptx, p_aConnection);
		
		//save Pre Export Notification decisions
		DBRecord dbrMotExptxItemRef = new DBRecord("mot_exptx_itm_ref");

		Vector dbrEmsExptxItemRefList = TradeSphere.runSelectSql(strItemRefSql, p_dbrExptx, p_aConnection);
		
		if(dbrEmsExptxItemRefList!=null && dbrEmsExptxItemRefList.size() > 0){
			for(int k=0;k<dbrEmsExptxItemRefList.size();k++){
				DBRecord dbrEmsExptxItemRef = (DBRecord) dbrEmsExptxItemRefList.get(k);

				dbrMotExptxItemRef.SetColumnValue("ITM_REF_ID", dbrEmsExptxItemRef.GetColumnValue("ITM_REF_ID"));
				dbrMotExptxItemRef.SetColumnValue("REFERENCE_DATE", dbrEmsExptxItemRef.GetColumnValue("REFERENCE_DATE"));
				dbrMotExptxItemRef.SetColumnValue("REFERENCE_NUM", dbrEmsExptxItemRef.GetColumnValue("REFERENCE_NUM"));
				dbrMotExptxItemRef.SetColumnValue("REFERENCE_TYPE", dbrEmsExptxItemRef.GetColumnValue("REFERENCE_TYPE"));
				dbrMotExptxItemRef.SetColumnValue("ITEM_NUM", dbrEmsExptxItemRef.GetColumnValue("ITEM_NUM"));
				dbrMotExptxItemRef.SetColumnValue("EXPTX_NUM", dbrEmsExptxItemRef.GetColumnValue("EXPTX_NUM"));
				dbrMotExptxItemRef.SetColumnValue("EXPTX_TYPE", dbrEmsExptxItemRef.GetColumnValue("EXPTX_TYPE"));
				dbrMotExptxItemRef.SetColumnValue("SUB_ORG", dbrEmsExptxItemRef.GetColumnValue("SUB_ORG"));
				m_Log.logDebug("Inserting new Pre Export notifications in temp table.", 5);
				TradeSphere.runInsertSql(dbrMotExptxItemRef, p_aConnection);
					
			}
			
		}
		
		
	}
	
	private void SaveComments(DBRecord p_dbrExptx, DBRecord dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer)  throws Exception  {
		
		m_Log.logDebug("Droping all Comment data.", 5);
		// Drop all saved data for current transaction - snapshot save process
		TradeSphere.runUpdateDeleteSql(strDelMotExptxCommentSql, p_dbrExptx, p_aConnection);
		
		//save Pre Export Notification decisions
		DBRecord dbrMotExptxComment = new DBRecord("mot_exptx_cmnt");

		Vector dbrEmsExptxCommentList = TradeSphere.runSelectSql(strCommentSql, p_dbrExptx, p_aConnection);
										
		if(dbrEmsExptxCommentList!=null && dbrEmsExptxCommentList.size() > 0){
			for(int k=0;k<dbrEmsExptxCommentList.size();k++){
				DBRecord dbrEmsExptxComment = (DBRecord) dbrEmsExptxCommentList.get(k);
				dbrMotExptxComment.SetColumnValue("CMNT_ID", dbrEmsExptxComment.GetColumnValue("CMNT_ID"));
				dbrMotExptxComment.SetColumnValue("EXPTX_NUM", dbrEmsExptxComment.GetColumnValue("EXPTX_NUM"));
				dbrMotExptxComment.SetColumnValue("EXPTX_TYPE", dbrEmsExptxComment.GetColumnValue("EXPTX_TYPE"));
				dbrMotExptxComment.SetColumnValue("SUB_ORG", dbrEmsExptxComment.GetColumnValue("SUB_ORG"));
				dbrMotExptxComment.SetColumnValue("CMNT_TYPE", dbrEmsExptxComment.GetColumnValue("CMNT_TYPE"));
				dbrMotExptxComment.SetColumnValue("CMNT", dbrEmsExptxComment.GetColumnValue("CMNT"));
				
				m_Log.logDebug("Inserting new comments in temp table.", 5);
				TradeSphere.runInsertSql(dbrMotExptxComment, p_aConnection);
			}
			
		}
	}

} 

