package com.mot.ts.expdet;

import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.smartelink.SLThread;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.BusinessUtilOrdChg;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;
import com.mot.ts.util.DBCache;

/**
 * <pre>	
 *  This rule will copy the following from the Order Temp tables to the Change Order
 *  	- Item License data
 *      - Embargo data
 *      - Pre Export Notification data
 *      - Comments data
 *  
 *  <b>Log group:</b> <Mot_copy_order_data_rule, mot_chorcpy> <b>Log level:</b> 1-100
 *
 *	to debug add logging to the "Extension Engine" service for the mot_susrlic log group level 1 to 100
 *  writes to the ExtensionEngine_yyyymmddtttttt.log log file
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    predrags    05/16/2013   Initial creation
 * <pre>
 * 
 */

public class ChangeOrderCopyRule extends GenericRule {

	private static String m_ClassName = ChangeOrderCopyRule.class.getName();

	private static LogUtil m_Log;
	
	private static String strMotExptxSql = "select * from mot_exptx" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
		
	private static String strMotExptxUpdateSql = "update mot_exptx set save_usr_lic_dec_flg = :save_usr_lic_dec_flg" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
		
	private static String strMotExptxItemLdSql = "select * from mot_exptx_itm_ld" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and item_num = :item_num";

	private static String strMotExptxItmLdLicSql = "select a.* from mot_exptx_itm_ld_lic a, tse_lic b" +
			" where a.exptx_num = :exptx_num and a.exptx_type = :exptx_type and a.sub_org = :sub_org" +
			" and a.ctry_code = :ctry_code and a.item_num = :item_num and a.lic_category = :lic_category" +
			" and a.ctry_code = b.ctry_code and a.lic_applied = b.lic_num and a.lic_type = b.lic_type and a.lga_code = b.lga_code" +
			" and a.lic_category = b.lic_category and b.sub_org = :lic_sub_org and b.expire_date > sysdate";
	
	private static String strMotExptxItmLdLicExcSql = "select * from mot_exptx_itm_ld_lic" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org" +
			" and ctry_code = :ctry_code and item_num = :item_num and lic_category = :lic_category";
	
	private static String strDelMotExptxItmOneSql = "delete from mot_exptx_itm" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and item_num = :item_num";
	
	private static String strDelMotExptxItmLdOneSql = "delete from mot_exptx_itm_ld" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and item_num = :item_num";
	
	private static String strDelMotExptxItmLdLicOneSql = "delete from mot_exptx_itm_ld_lic" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and item_num = :item_num";
	
	private static String strDelMotExptxPtnrLnkOneSql = "delete from mot_exptx_ptnr_lnk" +
			" where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and ptnr_lnk_id = :item_num";

	private static String strMotPtnrExpSql = "select * from mot_exptx_ptnr_exp where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and ptnr_id = :ptnr_id and ptnr_type = :ptnr_type";
	
	private static String strMotExptxItemRefSql = "select * from mot_exptx_itm_ref where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and item_num = :item_num";

	private static String strMotExptxCommentSql = "select * from mot_exptx_cmnt where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.CHANGE_ORDER_COPY_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public ChangeOrderCopyRule() throws Exception {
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
		DBRecord dbrMotExptx = null;
		DBRecord dbrMotExptxItemRef = null;
		
		String strExptxSubType;
		
		Vector vMotExptx;
		Vector vAuthUserList;


		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", "Change Order Copy Rule");

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxSubType = (String) dbrExptx.GetColumnValue("exptx_sub_type");

			m_Log.logDebug("Processing Change Order Copy Rule for Transaction :  " + dbrExptx.GetKey().toString(),1);

			if (strExptxSubType.equals("DELIVERY")) {
				m_Log.logDebug("Change Order Copy Rule not applicable for Record :  " + dbrExptx.GetKey().toString(),1);
				return;
			}
			else if (strExptxSubType.equals("SHIPMENT")) {
				m_Log.logDebug("Change Order Copy Rule not applicable for Record :  " + dbrExptx.GetKey().toString(),1);
				return;
			}
			else if (strExptxSubType.equals("ORDER")) {
				m_Log.logDebug("This is a Order :  " + dbrExptx.GetKey().toString(),1);
			}

			//find out does record in Order temp table exists
			vMotExptx = TradeSphere.runSelectSql(strMotExptxSql, dbrExptx, aConnection);
			
			if (vMotExptx.size() > 0) {
				dbrMotExptx = (DBRecord)vMotExptx.elementAt(0);
				m_Log.logDebug("Header for Order :  " + dbrExptx.GetKey().toString() + "is found.",1);
			} else {
				m_Log.logDebug("Header for Order :  " + dbrExptx.GetKey().toString() + "is NOT found.",1);
			}

			//check for source of Export Determination start - R12 Interface or User via "gear"
			String theUserId = SLThread.GetSLSessionInfo().m_UserId;
			m_Log.logDebug("User : " + theUserId + "  is the logged in user.",1);
			

			if (DBCache.elementExistsInCache(
				MotProperties.CACHE_MOT_SERVICE_ACCT, theUserId)) {

				m_Log.logDebug("User:" + theUserId + " is a service account", 1);

                //R12 Interface process started Export Determination
				m_Log.logDebug("This is R12 system related User.",1);
		
				if (dbrMotExptx != null) {

					m_Log.logDebug("Header for this Order exists.",1);
					
					//Order temp table header exists
					//reset change_by_user_flg, Save User License Decisions shall not occur
					dbrMotExptx.SetColumnValue("save_usr_lic_dec_flg", null);
					
					copySavedUserLicenseDecisions(dbrExptx, dbrMotExptx, aConnection, aContainer);
					copySavedEmbargoDecisions(dbrExptx, dbrMotExptx, aConnection, aContainer);
					copySavedPreExportNotifications(dbrExptx, dbrMotExptx, aConnection, aContainer);
					copySavedComments(dbrExptx, dbrMotExptx, aConnection, aContainer);
					
				} else {
					
					m_Log.logDebug("Header for this Order does not exist. Creating Order temp table header.",1);
					
					//if record in Order temp table isn't found this Transaction is for a first time in this system
					//we need to create header for this Transaction in the Order Temp table
					//Orders originating from User on local system wont have headers in Order Temp table
					dbrMotExptx = new DBRecord("mot_exptx"); 
					dbrMotExptx.SetColumnValues(dbrExptx.GetKey("ems_exptx"), true, true);
					dbrMotExptx.SetColumnValue("save_usr_lic_dec_flg", null);
					TradeSphere.runInsertSql(dbrMotExptx, aConnection);
					
				}

			} else {
				
				m_Log.logDebug("User changed this Order.",1);
				
				//User started Export Determination via "gear"
				if (dbrMotExptx != null) {
					
					m_Log.logDebug("Issue request for Save User Licenses Decisions process.",1); 
					
					dbrMotExptx.SetColumnValue("save_usr_lic_dec_flg", "1");
					TradeSphere.runUpdateDeleteSql(strMotExptxUpdateSql, dbrMotExptx, aConnection);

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
	
	private void copySavedUserLicenseDecisions(DBRecord p_dbrExptx, DBRecord p_dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer) throws Exception {

		DBRecord dbrExptxItem = null;
		DBRecord dbrMotExptxItem = null;
		DBRecord dbrMotExptxItemLd = null;
		DBRecord dbrMotExptxItemLdLic = null;
		
		DBRecord dbrMotExptxItemLdSql = null;
		
		DBRecord dbrFndExptxItemLd = null;
		DBRecord dbrFndExptxItemLdLic = null;
		
		DBRecordKey dbrLicDataKey = null;
		
		Vector vExptxPtnrList;
		Vector vExptxItmList;
		
		Vector vMotExptxItemList;
		Vector vMotExptxItemLdList;
		Vector vMotExptxItmLdLicList;
		
		Double doExptxQty = new Double(0);
		Double doMotExptxQty = new Double(0);
		
		String strProdIDEms;
		String strProdIDMot;
		String strMotUserLicDec;
		
		boolean bApplyLic = false;

		vExptxItmList = p_dbrExptx.GetChildRecords("ems_exptx_itm");
		
		for (int i=0; i<vExptxItmList.size(); i++) {
			
			dbrExptxItem = (DBRecord)vExptxItmList.elementAt(i);
			String itmNum = (String) dbrExptxItem.GetColumnValue("item_num");
			String user_varchar_9 = (String)dbrExptxItem.GetColumnValue("user_varchar_9");
			
			dbrMotExptxItem = null;
			StringBuffer strMotExptxItemSql = new StringBuffer("select * from mot_exptx_itm where exptx_num = :exptx_num and ");
			strMotExptxItemSql.append("exptx_type = :exptx_type and sub_org = :sub_org and ");
			
			if(user_varchar_9!=null && user_varchar_9.contains(".")){
				strMotExptxItemSql.append("SUBSTR(user_varchar_9,0,INSTR(user_varchar_9,'.')-1) = SUBSTR(:user_varchar_9,0,INSTR(:user_varchar_9,'.')-1)");
			}else if(user_varchar_9!=null && user_varchar_9.contains("_")){
				strMotExptxItemSql.append("SUBSTR(user_varchar_9,0,INSTR(user_varchar_9,'_')-1) = SUBSTR(:user_varchar_9,0,INSTR(:user_varchar_9,'_')-1)");
			}else if(user_varchar_9!=null && user_varchar_9.contains("-")){
				strMotExptxItemSql.append("SUBSTR(user_varchar_9,0,INSTR(user_varchar_9,'-')-1) = SUBSTR(:user_varchar_9,0,INSTR(:user_varchar_9,'-')-1)");
			}else{
				strMotExptxItemSql.append("user_varchar_9 = :user_varchar_9");
			}
			
			//find matching Item element in temp table
			vMotExptxItemList = TradeSphere.runSelectSql(strMotExptxItemSql.toString(), dbrExptxItem, p_aConnection);
			if (vMotExptxItemList.size() > 0) {
				dbrMotExptxItem = (DBRecord)vMotExptxItemList.elementAt(0);
				m_Log.logDebug("Found Item in Order Temp table:" + (String)dbrMotExptxItem.GetColumnValue("item_num"),1);
			} else {
				m_Log.logDebug("There is no saved record for Item: [" + (String)dbrExptxItem.GetColumnValue("item_num")
						+ "] in Order Temp table:",1);
			}
			
			if (dbrMotExptxItem != null) {
				String strItemNum = (String)dbrMotExptxItem.GetColumnValue("item_num");
				
				m_Log.logDebug("Custom Table Item Num "+strItemNum,1);
				m_Log.logDebug("Item Num "+itmNum,1);
				
				strProdIDEms = (String)dbrExptxItem.GetColumnValue("prod_id");
				strProdIDMot = (String)dbrMotExptxItem.GetColumnValue("prod_id");;
				
				doExptxQty = (Double) dbrExptxItem.GetColumnValue("qty_ord");
				doMotExptxQty = (Double) dbrMotExptxItem.GetColumnValue("qty_ord");

				//check is Product ID equals and check is quantity on Item level equal or less
				if (strProdIDEms.equals(strProdIDMot) && doExptxQty.compareTo(doMotExptxQty) <= 0) {
					
					m_Log.logDebug("Products are matching, quatitys are valid",1);
					
					//check does partners on Transaction's Item and recorded Item in Order's temp table match 
					if (itemPartnersMatch(dbrExptxItem, dbrMotExptxItem, p_aConnection, p_aContainer, m_Log)) {
					
						dbrMotExptxItemLd = null;
						//if user decision on current Item is blank populate with decision 
						//in matching Item record in temp table
						
						//find matching Item record in temp table
						vMotExptxItemLdList = TradeSphere.runSelectSql(strMotExptxItemLdSql, dbrMotExptxItem, p_aConnection);
						
						m_Log.logDebug("Found [" + vMotExptxItemLdList.size() + "] matching license decisions for this Item",1);
						
						for (int j=0; j<vMotExptxItemLdList.size(); j++) {

							bApplyLic = false;
							
							//searching with whole key, we can have only one match 
							dbrMotExptxItemLd = (DBRecord)vMotExptxItemLdList.elementAt(j);
							
							if (dbrMotExptxItemLd != null) {
								
								strMotUserLicDec = (String)dbrMotExptxItemLd.GetColumnValue("user_lic_reqd_ind");
								m_Log.logDebug("Saved user decision is: [" + strMotUserLicDec + "]",1);
								
								dbrMotExptxItemLd.SetTableName("ems_exptx_itm_ld");
								dbrMotExptxItemLd.SetColumnValue("item_num", itmNum);
								
								m_Log.logDebug("Looking License For Key:  "+dbrMotExptxItemLd.GetKey(), 10);
								dbrFndExptxItemLd = null;
								dbrFndExptxItemLd = p_aContainer.FindRecord(dbrMotExptxItemLd.GetKey());
								
								if (dbrFndExptxItemLd != null) {
									m_Log.logDebug("Updating existing License decision",1);
									dbrFndExptxItemLd.SetColumnValue("user_lic_reqd_ind", strMotUserLicDec);
								} else {
									m_Log.logDebug("Inserting new License decision",1);
									p_aContainer.InsertRecord(dbrMotExptxItemLd);
								}
								
								//find existing / valid licenses in single matching License Decision and copy them to Transaction
	
								dbrMotExptxItemLdSql = new DBRecord(); 
								dbrMotExptxItemLdSql.SetColumnValues(dbrMotExptxItemLd.GetKey("ems_exptx_itm_ld"), true, true);
								dbrMotExptxItemLdSql.SetColumnValue("item_num",strItemNum);
								dbrMotExptxItemLdSql.SetColumnValue("lic_sub_org", MotProperties.SUB_ORG_100);
								
								
								if ((MotProperties.LIC_TYP_LIC_EXC_REQ).equals(strMotUserLicDec)) {
									
									// Need to add conditional logic to check for user decision and if user decision is LIC_EXC_REQ 
									// then execute different query to add license exceptions to vMotExptxItmLdLicList array
									m_Log.logDebug("Found 'LIC_EXC_REQ' License decision applied ",1);
									bApplyLic = true;
									vMotExptxItmLdLicList = TradeSphere.runSelectSql(strMotExptxItmLdLicExcSql, dbrMotExptxItemLdSql, p_aConnection);
								} else {
									//list of matching valid licenses for current Items License decisions  
									vMotExptxItmLdLicList = TradeSphere.runSelectSql(strMotExptxItmLdLicSql, dbrMotExptxItemLdSql, p_aConnection);
									if (vMotExptxItmLdLicList.size() > 0) {
										bApplyLic = true;
									}
								}

								if (bApplyLic) {
									m_Log.logDebug("Found: [" + vMotExptxItmLdLicList.size() + "] appied licanses",1);
									//add license and license exceptions to license decisions
									//copy all found licenses on matched license decision which are valid or applied on LIC_EXC_REQ
									for (int k=0; k<vMotExptxItmLdLicList.size(); k++) {
										dbrMotExptxItemLdLic = (DBRecord)vMotExptxItmLdLicList.elementAt(k);
										
										//structure of ExptxItmLdLic is same as MotExptxItmLdLic
										dbrMotExptxItemLdLic.SetTableName("ems_exptx_itm_ld_lic");
										dbrMotExptxItemLdLic.SetColumnValue("item_num", itmNum);
										dbrLicDataKey = dbrMotExptxItemLdLic.GetKey();
										dbrFndExptxItemLdLic = p_aContainer.FindRecord(dbrLicDataKey);
										
										if (dbrFndExptxItemLdLic == null) {
											m_Log.logDebug("Inserting new License data",1);
											p_aContainer.InsertRecord(dbrMotExptxItemLdLic);
										} else {
											m_Log.logDebug("Replacing existing License decision",1);
											p_aContainer.DeleteRecordByKey(dbrLicDataKey);
											p_aContainer.InsertRecord(dbrMotExptxItemLdLic);
										}
										
									}
								}
							}
						}

					}else {
						m_Log.logDebug("Exporter, Ultimate Consignee, bill-to or ship-to type partner changed. Invalidate saved data.",1);
						
						//partners ware changed, invalidate saved data for this Item
						TradeSphere.runUpdateDeleteSql(strDelMotExptxItmLdLicOneSql, dbrMotExptxItem, p_aConnection);
						TradeSphere.runUpdateDeleteSql(strDelMotExptxItmLdOneSql, dbrMotExptxItem, p_aConnection);
						TradeSphere.runUpdateDeleteSql(strDelMotExptxItmOneSql, dbrMotExptxItem, p_aConnection);
						
						//invalidate partner lnk data for Item that failed
						
						TradeSphere.runUpdateDeleteSql(strDelMotExptxPtnrLnkOneSql, dbrMotExptxItem, p_aConnection);
					}

				} else {
					m_Log.logDebug("Products ID or quantity validation match failed",1);
					
					//product Id is changed or quantity is greater then previous
					//invalidate saved data for this Item
					TradeSphere.runUpdateDeleteSql(strDelMotExptxItmLdLicOneSql, dbrMotExptxItem, p_aConnection);
					TradeSphere.runUpdateDeleteSql(strDelMotExptxItmLdOneSql, dbrMotExptxItem, p_aConnection);
					TradeSphere.runUpdateDeleteSql(strDelMotExptxItmOneSql, dbrMotExptxItem, p_aConnection);
				}
			}
		}
	
	}
	
	private boolean itemPartnersMatch(DBRecord p_dbrExptxItm, DBRecord p_dbrMotExptxItm, EntityConnection p_aConnection, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		boolean bPartnersMatch = true;
		String strExptxItmPtnrId;
		String strMotExptxItmPtnrId;
		String strPartnerType;
		
		DBRecord dbrExptxItmPtnr;
		DBRecord dbrMotExptxItmPtnr;

		String strUltConsignee = (String)BusinessUtil.getUltimateConsignee(p_dbrExptxItm, p_contEmsExptx, m_Log).GetColumnValue("ptnr_type");
		
		String[] elements = {MotProperties.PARTNER_TYPE_PTNR_EXPORTER, strUltConsignee,
				MotProperties.PARTNER_TYPE_PTNR_SHIP_TO, MotProperties.PARTNER_TYPE_PTNR_BILL_TO};
		
		for (int i = 0; i < elements.length; i++) {
		
			strPartnerType = elements[i];
			strExptxItmPtnrId = null;
			
			dbrMotExptxItmPtnr = BusinessUtilOrdChg.getItemPartnerTemp(strPartnerType, p_dbrMotExptxItm, p_contEmsExptx, p_aConnection, p_Log);
			
			if (dbrMotExptxItmPtnr != null) {
				strMotExptxItmPtnrId = (String)dbrMotExptxItmPtnr.GetColumnValue("ptnr_id");

				//if this partner type (type included in elements Union) from Orders temp table exist, try to match 
				if (strMotExptxItmPtnrId != null) {

					dbrExptxItmPtnr = BusinessUtil.getItemPartner(strPartnerType, p_dbrExptxItm, p_contEmsExptx, p_Log);
					
					if (dbrExptxItmPtnr != null) {
						strExptxItmPtnrId = (String)dbrExptxItmPtnr.GetColumnValue("ptnr_id");
						
						if (strMotExptxItmPtnrId.equals(strExptxItmPtnrId)) {
							m_Log.logDebug("Successfully matched partner type: [" + strPartnerType + "]", 1);
						} else {
							
							m_Log.logDebug("Partner type: [" + strPartnerType + "] does not match. Break!", 1);
							bPartnersMatch = false;
							break;
						}
					} else {
						m_Log.logDebug("Partner type: [" + strPartnerType + "] does not match. Break!", 1);
						bPartnersMatch = false;
						break;
					}
				}
			} else {
				m_Log.logDebug("Partner type: [" + strPartnerType + "] does not match. Break!", 1);
				bPartnersMatch = false;
				break;
			}
			
			
		}

		if (bPartnersMatch) {
			m_Log.logDebug("All partners saved in Orders temp tables matched!", 1);
		} else {
			m_Log.logDebug("Partners NOT matched", 1);
		}
		
		return bPartnersMatch;
	}
	
	private void copySavedEmbargoDecisions(DBRecord p_dbrExptx, DBRecord p_dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer) throws Exception {
		Vector vExptxPtnrList = p_dbrExptx.GetChildRecords("ems_exptx_ptnr");
		
		if(vExptxPtnrList!=null && vExptxPtnrList.size() > 0){
			for (int i=0; i<vExptxPtnrList.size(); i++) {
				DBRecord dbrExptxPtnr = (DBRecord)vExptxPtnrList.elementAt(i);
				
				DBRecord dbrMotExptxPtnrExp = null;
				//find matching Partner element in temp table
				Vector vMotExptxPtnrExpList = TradeSphere.runSelectSql(strMotPtnrExpSql, dbrExptxPtnr, p_aConnection);
				
				if (vMotExptxPtnrExpList.size() > 0) {
					for (int j=0; j<vMotExptxPtnrExpList.size(); j++) {
					dbrMotExptxPtnrExp = (DBRecord)vMotExptxPtnrExpList.elementAt(j);
						if (dbrMotExptxPtnrExp != null) {
						
							m_Log.logDebug("Inserting Record :   "+dbrMotExptxPtnrExp.toString(), 10);
							dbrMotExptxPtnrExp.SetTableName("ems_exptx_ptnr_exp");
									
							DBRecord dbrFndExptxPtnrExp = p_aContainer.FindRecord(dbrMotExptxPtnrExp.GetKey());
								
							if (dbrFndExptxPtnrExp == null) {
								m_Log.logDebug("Inserting new Embargo Data",1);
								p_aContainer.InsertRecord(dbrMotExptxPtnrExp);
							} else {
								m_Log.logDebug("Replacing existing Embargo Data",1);
								p_aContainer.DeleteRecordByKey(dbrMotExptxPtnrExp.GetKey());
								p_aContainer.InsertRecord(dbrMotExptxPtnrExp);
							}
								
						}
					}
			
					m_Log.logDebug("Found Ptnr in Order Temp table:" + (String)dbrExptxPtnr.GetColumnValue("ptnr_id")+" :: "+(String)dbrExptxPtnr.GetColumnValue("ptnr_type"),1);
				} else {
					m_Log.logDebug("There is no saved record for Ptnr: [" + (String)dbrExptxPtnr.GetColumnValue("ptnr_id")+" :: "+(String)dbrExptxPtnr.GetColumnValue("ptnr_type")
					+ "] in Order Temp table:",1);
				}
			}
		}
	}
	
	private void copySavedPreExportNotifications(DBRecord p_dbrExptx, DBRecord p_dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer) throws Exception {
		
		Vector vExptxItmList = p_dbrExptx.GetChildRecords("ems_exptx_itm");
		
		if(vExptxItmList!=null && vExptxItmList.size() > 0){
			for (int i=0; i<vExptxItmList.size(); i++) {
				DBRecord dbrExptxItem = (DBRecord)vExptxItmList.elementAt(i);
				DBRecord dbrMotExptxItem = null;
				m_Log.logDebug("Finding item "+dbrExptxItem.GetKey(), 10);
				//find matching Item element in temp table
				Vector vMotExptxItemRefList = TradeSphere.runSelectSql(strMotExptxItemRefSql, dbrExptxItem, p_aConnection);
				
				if (vMotExptxItemRefList.size() > 0) {
					for (int j=0; j<vMotExptxItemRefList.size(); j++) {
						dbrMotExptxItem = (DBRecord)vMotExptxItemRefList.elementAt(j);
						if (dbrMotExptxItem != null) {
						
							m_Log.logDebug("Inserting Record :   "+dbrMotExptxItem.toString(), 10);
							dbrMotExptxItem.SetTableName("ems_exptx_itm_ref");
									
							DBRecord dbrFndExptxItemRef = p_aContainer.FindRecord(dbrMotExptxItem.GetKey());
								
							if (dbrFndExptxItemRef == null) {
								m_Log.logDebug("Inserting new Reference Data",1);
								p_aContainer.InsertRecord(dbrMotExptxItem);
							} else {
								m_Log.logDebug("Replacing existing Reference Data",1);
								p_aContainer.DeleteRecordByKey(dbrMotExptxItem.GetKey());
								p_aContainer.InsertRecord(dbrMotExptxItem);
							}
								
						}
					}
			
					m_Log.logDebug("Found Item in Order Temp table:" + (String)dbrExptxItem.GetColumnValue("item_num")+" :: "+(String)dbrExptxItem.GetColumnValue("prod_id"),1);
				} else {
					m_Log.logDebug("There is no saved record for Item: [" + (String)dbrExptxItem.GetColumnValue("item_num")+" :: "+(String)dbrExptxItem.GetColumnValue("prod_id")
					+ "] in Order Temp table:",1);
				}
					
			}
		}
	}
	
	private void copySavedComments(DBRecord p_dbrExptx, DBRecord p_dbrMotExptx, EntityConnection p_aConnection, EntityContainer p_aContainer) throws Exception {
		
		DBRecord dbrMotExptxComment = null;
		//find matching comment element in temp table
		Vector vMotExptxCommentList = TradeSphere.runSelectSql(strMotExptxCommentSql, p_dbrExptx, p_aConnection);

		if (vMotExptxCommentList.size() > 0) {
			for(int i=0;i<vMotExptxCommentList.size();i++){
				dbrMotExptxComment = (DBRecord)vMotExptxCommentList.elementAt(i);
				m_Log.logDebug("Found Comment ID in Order Temp table:" + (String)dbrMotExptxComment.GetColumnValue("CMNT_ID"),1);
				if (dbrMotExptxComment != null) {
					
					m_Log.logDebug("Inserting Record :   "+dbrMotExptxComment.toString(), 10);
					dbrMotExptxComment.SetTableName("ems_exptx_cmnt");
					DBRecord dbrFndExptxComment = p_aContainer.FindRecord(dbrMotExptxComment.GetKey());
									
					if (dbrFndExptxComment == null) {
							m_Log.logDebug("Inserting new Comment Data",1);
							p_aContainer.InsertRecord(dbrMotExptxComment);
					} else {
							m_Log.logDebug("Replacing existing Reference Data",1);
							p_aContainer.DeleteRecordByKey(dbrMotExptxComment.GetKey());
							p_aContainer.InsertRecord(dbrMotExptxComment);
					}
				}
			}
		} else {
			m_Log.logDebug("There is no saved record for Comments for  Order ID: [" + (String)p_dbrExptx.GetColumnValue("exptx_num")
					+ "] in Order Temp table:",1);
		}
	}
	
} 

