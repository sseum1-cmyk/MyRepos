package com.mot.ts.process;


import java.text.SimpleDateFormat;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntitySQLDescriptor;
import vastera.core.smartelink.SLThread;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;


/**
 ************************************************************************************
 *   - Motorola Solution for Mass License Assignment Windows*
 ************************************************************************************
 */
public class UpdateEccnItems
{
    private static LogUtil m_Log;

    private static String m_ClassName = UpdateEccnItems.class.getName();

    protected StopWatch m_StopWatch  = new StopWatch();

    static {
        try {
            // Create an instance of LogUtil class
            m_Log = new LogUtil(MotProperties.MASS_LIC_ASSIGNMENT_LOG_GRP,m_ClassName);
            //m_Log = new LogUtil("mot_mla",m_ClassName);
	} catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException(e);
	}
    }


    public static java.sql.Timestamp getCurrentTimestamp() {
        java.util.Date date = new java.util.Date();
        return new java.sql.Timestamp(date.getTime());
    }


    public void updateEccnItems(String p_SQL, String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strLicApplied, String p_strUserDecision, String p_strCtryCode, boolean p_bSingleUC, boolean p_bPreExpNotif, String p_ItmRefInputDate) throws Exception {

        String strMethodName = "updateEccnItems()";
	m_Log.logEntry(strMethodName, 1);

	EntityConnection           aDBConnection = null;
	StringBuffer               sbSQL;
	StringBuffer               sbSQLUpdate;
	StringBuffer               sbSQLSelect;
	Vector		           vResults;
	DBRecord                   dbrResults;
	int                        iRowsAffected;
	DBRecord                   dbrEmsExptxLdLicRec;
	DBRecordKey                dbrEmsExptxLdLicRecKey;
	int                        iStatus = 0;
	Vector                     vSQLSelectResults;
	DBRecord                   dbrSQLSelectResults;

	DBRecord					dbrEmsExptxRef;
	int						    iStatusRef = 0;
        try {
            m_StopWatch.start();

            aDBConnection = EntityManager.GetDatabaseConnection();

            String sUserId = SLThread.GetSLSessionInfo().m_UserId;


            sbSQL = new StringBuffer();

            m_Log.logDebug("p_bSingleUC: " + p_bSingleUC, 1);

            if(p_bSingleUC == false) {
                sbSQL.append("select b.ptnr_lnk_id, a.eccn_num, a.sub_eccn_num from ems_exptx_itm_ctry a , ems_exptx_ptnr_lnk b , ems_exptx_ptnr c , ems_exptx_itm_ld d , ems_exptx_itm e   where a.item_num = b.ptnr_lnk_id ");
                sbSQL.append("and a.exptx_num = b.exptx_num and a.exptx_type = b.exptx_type and a.sub_org = b.sub_org  and b.ptnr_id = c.ptnr_id and b.ptnr_type = c.ptnr_type ");
                sbSQL.append("and b.exptx_num = c.exptx_num and b.exptx_type = c.exptx_type and b.sub_org = c.sub_org and a.exptx_num = c.exptx_num and a.exptx_type = c.exptx_type ");
                sbSQL.append("and a.sub_org = c.sub_org and a.exptx_num = d.exptx_num and a.exptx_type = d.exptx_type and a.sub_org = d.sub_org and a.item_num = d.item_num ");
                sbSQL.append("and a.exptx_num = e.exptx_num and a.exptx_type = e.exptx_type and a.sub_org = e.sub_org and a.item_num = e.item_num and b.exptx_num = e.exptx_num ");
                sbSQL.append("and b.exptx_type = e.exptx_type and b.sub_org = e.sub_org and b.ptnr_lnk_id = e.item_num ");

            } else {
                sbSQL.append("select a.item_num, a.eccn_num, a.sub_eccn_num from ems_exptx_itm_ctry a , ems_exptx_ptnr c , ems_exptx_itm_ld d , ems_exptx_itm e ");
                sbSQL.append("where a.exptx_num = c.exptx_num and a.exptx_type = c.exptx_type and a.sub_org = c.sub_org and a.exptx_num = d.exptx_num ");
                sbSQL.append("and a.exptx_type = d.exptx_type and a.sub_org = d.sub_org and a.item_num = d.item_num and a.exptx_num = e.exptx_num and ");
                sbSQL.append("a.exptx_type = e.exptx_type and a.sub_org = e.sub_org and a.item_num = e.item_num ");
            }

            sbSQL.append(p_SQL);
            sbSQL.append("and a.exptx_num = '" + p_strExptxNum + "' ");
            sbSQL.append("and a.exptx_type = '" + p_strExptxType + "' ");
            sbSQL.append("and a.sub_org = '" + p_strSubOrg + "'");

            m_Log.logDebug("SQL select stmt: [" + sbSQL.toString() + "]",1);

            java.util.Date dtItmRefDate = null;
			
			if (p_bPreExpNotif) {
				m_Log.logDebug("Input Date: [" + p_ItmRefInputDate ,1);
				SimpleDateFormat dtformat = new SimpleDateFormat("MM/dd/yyyy");
				dtItmRefDate = dtformat.parse(p_ItmRefInputDate);
			} else {
				m_Log.logDebug("No need to parse date since this is a normal processing" ,1);
			}
			
            vResults = EntityManager.ExecuteQuerySelect(new EntitySQLDescriptor(sbSQL.toString()),null,aDBConnection);

            if (vResults != null && vResults.size() != 0){
                for (int i = 0; i < vResults.size(); i++) {
                    dbrResults = (DBRecord)vResults.elementAt(i);
	
                    if (dbrResults != null){
                        String strItemNum = "";
                        String strEccnNum = "";
                        String strSubEccnNum = "";


                        if(p_bSingleUC == false) {
                            strItemNum = (String)dbrResults.GetColumnValue("ptnr_lnk_id");
                        } else {
                            strItemNum = (String)dbrResults.GetColumnValue("item_num");
                        }



                        strEccnNum = (String)dbrResults.GetColumnValue("eccn_num");
                        strSubEccnNum = (String)dbrResults.GetColumnValue("sub_eccn_num");
					
                        m_Log.logDebug("strItemNum: " + strItemNum + " strEccnNum/strSubEccnNum: " + strEccnNum + "/" + strSubEccnNum, 1);

                        aDBConnection.BeginDependentTransaction();

                        sbSQLUpdate = new StringBuffer();
                        sbSQLUpdate.append("update ems_exptx_itm_ld set ");
                        sbSQLUpdate.append("user_lic_reqd_ind = '" + p_strUserDecision + "', ");
                        sbSQLUpdate.append("last_modified_date = sysdate, ");
                        sbSQLUpdate.append("last_modified_by = '" + sUserId + "' ");
                        sbSQLUpdate.append("where exptx_num = '" + p_strExptxNum + "' ");
                        sbSQLUpdate.append("and exptx_type = '" + p_strExptxType + "' ");
                        sbSQLUpdate.append("and sub_org = '" + p_strSubOrg + "' ");
                        sbSQLUpdate.append("and item_num = '" + strItemNum + "' ");
                        sbSQLUpdate.append("and ctry_code = '" + p_strCtryCode + "' ");
                        sbSQLUpdate.append("and lic_category = 'LICENSE'");
			
                        m_Log.logDebug("Update SQL = [" + sbSQLUpdate.toString() + "]",1);

                        // perform the update
                        iRowsAffected = EntityManager.ExecuteQuery(new EntitySQLDescriptor(sbSQLUpdate.toString()),null,aDBConnection);
                        m_Log.logDebug("Updated [" + Integer.toString(iRowsAffected) + "] ems_exptx_itm_ld",1);
                        aDBConnection.CommitDependentTransaction();

                        if(!p_strUserDecision.equals("NLR")){

                            String strLicType = "";
                            String strLicSysVarchar2 = "";
                            String strLicApplied = "";
                            Number nLicPdId = null;
                            String strLgaCode = "";
                            
                            if(p_strUserDecision.equals("LIC_REQ")){
                                // default to LIC for license type
                                strLicType = "LIC";
                                strLicSysVarchar2 = p_strLicApplied;
                                
                                sbSQLSelect = new StringBuffer();
                                sbSQLSelect.append("select a.lga_lic_num, a.lic_type, b.lic_pd_id, a.lga_code ");
                                sbSQLSelect.append("from tse_lic a, tse_lic_pd b ");
                                sbSQLSelect.append("where a.lic_num = b.lic_num ");
                                sbSQLSelect.append("and a.lga_code = b.lga_code ");
                                sbSQLSelect.append("and a.sub_org = b.sub_org ");
                                sbSQLSelect.append("and a.ctry_code = b.ctry_code ");
                                sbSQLSelect.append("and a.lic_type = b.lic_type ");
                                sbSQLSelect.append("and a.lic_num = '" + p_strLicApplied +"' ");
                                sbSQLSelect.append("and b.eccn_num = '" + strEccnNum +"' ");


                                if(strSubEccnNum == null || strSubEccnNum.equals("")){
                                    sbSQLSelect.append("and b.sub_eccn_num is null");
                                } else {
                                    sbSQLSelect.append("and b.sub_eccn_num = '" + strSubEccnNum +"'");
                                }
                                m_Log.logDebug("SQL select stmt = [" + sbSQLSelect.toString() + "]",1);

                                vSQLSelectResults = EntityManager.ExecuteQuerySelect(new EntitySQLDescriptor(sbSQLSelect.toString()),null,aDBConnection);

                                String strLgaLicNum = "";
                                
			
                                if (vSQLSelectResults != null && vSQLSelectResults.size() != 0){
                                    dbrSQLSelectResults = (DBRecord)vSQLSelectResults.elementAt(0);

                                    if (dbrSQLSelectResults != null){
                                        strLgaLicNum = (String)dbrSQLSelectResults.GetColumnValue("lga_lic_num");
                                        nLicPdId = (Number)dbrSQLSelectResults.GetColumnValue("lic_pd_id");;
                                        m_Log.logDebug("strLgaLicNum: " + strLgaLicNum + " and nLicPdId: " + nLicPdId, 1);
                                        strLicApplied = strLgaLicNum;
                                        // update the license type
                                        strLicType = (String)dbrSQLSelectResults.GetColumnValue("lic_type");
                                        m_Log.logDebug("strLicType: " + strLicType, 1);
                                        strLgaCode = (String)dbrSQLSelectResults.GetColumnValue("lga_code");
                                        m_Log.logDebug("strLgaCode: " + strLgaCode, 1);
                                    }
                                }
                            } else {
                                strLicType = "LIC_EXC_REQ"; 
                                strLicApplied = p_strLicApplied;
                                
                                //Syed Start
                                sbSQLSelect = new StringBuffer();
                                sbSQLSelect.append("select value, description, external_value, alt_value, alt_type ");
                                sbSQLSelect.append("from emss_ctrytype_dtl ");
                                sbSQLSelect.append("where emss_ctrytype_dtl.sub_org = '"+MotProperties.SUB_ORG_100+"' ");
                                sbSQLSelect.append("and ctry_code = '"+p_strCtryCode+"' ");
                                sbSQLSelect.append("and value = '" + p_strLicApplied +"' ");
                                sbSQLSelect.append("and type = 'VC_EXP_LIC_EXCEPTION'");

                                m_Log.logDebug("SQL select stmt = [" + sbSQLSelect.toString() + "]",1);

                                vSQLSelectResults = EntityManager.ExecuteQuerySelect(new EntitySQLDescriptor(sbSQLSelect.toString()),null,aDBConnection);
			
                                if (vSQLSelectResults != null && vSQLSelectResults.size() != 0){
                                    dbrSQLSelectResults = (DBRecord)vSQLSelectResults.elementAt(0);

                                    if (dbrSQLSelectResults != null){
                                        // update the license type
                                        strLicType = (String)dbrSQLSelectResults.GetColumnValue("alt_type");
                                        m_Log.logDebug("strLicType: " + strLicType, 1);
                                        strLgaCode = (String)dbrSQLSelectResults.GetColumnValue("alt_value");
                                        m_Log.logDebug("strLgaCode: " + strLgaCode, 1);
                                    }
                                }
                                //Syed End
                            }
                                           

                            aDBConnection.BeginDependentTransaction();

                            java.sql.Timestamp timestamp = getCurrentTimestamp();


                            // build the ems_exptx_itm_ld_lic record
                            dbrEmsExptxLdLicRec = new DBRecord();
                            dbrEmsExptxLdLicRec.SetTableName("ems_exptx_itm_ld_lic");
                            dbrEmsExptxLdLicRec.SetSchemaId(aDBConnection.GetSchemaId());

                            dbrEmsExptxLdLicRec.SetColumnValue("exptx_num", p_strExptxNum);
                            dbrEmsExptxLdLicRec.SetColumnValue("exptx_type", p_strExptxType);
                            dbrEmsExptxLdLicRec.SetColumnValue("sub_org", p_strSubOrg);
                            dbrEmsExptxLdLicRec.SetColumnValue("item_num", strItemNum);
                            //dbrEmsExptxLdLicRec.SetColumnValue("lga_code", "BIS");
                            dbrEmsExptxLdLicRec.SetColumnValue("lga_code", strLgaCode);
                            dbrEmsExptxLdLicRec.SetColumnValue("lic_applied", strLicApplied);
                            dbrEmsExptxLdLicRec.SetColumnValue("lic_type", strLicType);
                            dbrEmsExptxLdLicRec.SetColumnValue("lic_category", "LICENSE");
                            dbrEmsExptxLdLicRec.SetColumnValue("ctry_code",	p_strCtryCode);
                            dbrEmsExptxLdLicRec.SetColumnValue("sys_varchar_2", strLicSysVarchar2);
                            dbrEmsExptxLdLicRec.SetColumnValue("lic_applied_date", timestamp);
                            dbrEmsExptxLdLicRec.SetColumnValue("lic_applied_by", sUserId);
                            dbrEmsExptxLdLicRec.SetColumnValue("lic_pd_id", nLicPdId);
										
                            iStatus = EntityManager.ExecuteQuery(dbrEmsExptxLdLicRec.GetSqlDesc(DBRecord.DELTA_STATUS_UPDATE, aDBConnection.GetSchemaId()), dbrEmsExptxLdLicRec, aDBConnection);

                            // could not do the update - try an insert
                            if (iStatus == 0){
                                m_Log.logDebug("update of record failed - attempting to insert ems_exptx_ptnr_lnk record next",1);
                                iStatus = EntityManager.ExecuteQuery(dbrEmsExptxLdLicRec.GetSqlDesc(DBRecord.DELTA_STATUS_INSERT, aDBConnection.GetSchemaId()), dbrEmsExptxLdLicRec, aDBConnection);
                            }

                            m_Log.logDebug("final record update/insert status = " + iStatus,1);
                            aDBConnection.CommitDependentTransaction();
                        }

                        if (p_bPreExpNotif) {
                        	
                        	
                        	StringBuffer deleteSQL = new StringBuffer();
                        	
                        	deleteSQL.append("delete from ems_exptx_itm_ref where reference_type = '" + MotProperties.PRE_EXPORT_NOTIFICATION + "' " );
                        	deleteSQL.append("and item_num = '" + strItemNum + "' " );
                        	deleteSQL.append("and exptx_num = '" + p_strExptxNum + "' ");
                        	deleteSQL.append("and exptx_type = '" + p_strExptxType + "' ");
							deleteSQL.append("and sub_org = '" + p_strSubOrg + "'");
							
							int deleteResults = EntityManager.ExecuteQuery(new EntitySQLDescriptor(deleteSQL.toString()),null,aDBConnection);
									
							m_Log.logDebug("Delete Pre-Export Notification Records resulted "+deleteResults,1);
							
							Vector	vSQLMaxRefIdResults;
							DBRecord	dbrSQLMaxRefIdResults;
							StringBuffer	sbSqlMaxRefId;

							sbSqlMaxRefId = new StringBuffer();
							sbSqlMaxRefId.append("select max(itm_ref_id) as max_itm_ref_id from ems_exptx_itm_ref where item_num = '" + strItemNum + "' " );
							sbSqlMaxRefId.append("and exptx_num = '" + p_strExptxNum + "' ");
							sbSqlMaxRefId.append("and exptx_type = '" + p_strExptxType + "' ");
							sbSqlMaxRefId.append("and sub_org = '" + p_strSubOrg + "'");

							m_Log.logDebug("sbSqlMaxRefId select stmt: [" + sbSqlMaxRefId.toString() + "]",1);
							
							vSQLMaxRefIdResults = EntityManager.ExecuteQuerySelect(new EntitySQLDescriptor(sbSqlMaxRefId.toString()),null,aDBConnection);

							Number nMaxItmRefId = null;
							

							if (vSQLMaxRefIdResults != null && vSQLMaxRefIdResults.size() != 0){
								dbrSQLMaxRefIdResults = (DBRecord)vSQLMaxRefIdResults.elementAt(0);

								if (vSQLMaxRefIdResults != null){
									nMaxItmRefId = (Number)dbrSQLMaxRefIdResults.GetColumnValue("max_itm_ref_id");

									m_Log.logDebug("nMaxItmRefId: " + nMaxItmRefId, 1);
								}
							}
							
							Number nNewItmRefId = null;
							
							if (nMaxItmRefId == null) {
								nNewItmRefId = 1;
								m_Log.logDebug("Setting nNewItmRefId to 1", 1);
							} else {						
								nNewItmRefId = nMaxItmRefId.intValue() + 1;
								m_Log.logDebug("nNewItmRefId: " + nNewItmRefId, 1);
							}
							// insert pre-export notification reference
							aDBConnection.BeginDependentTransaction();
							// build the ems_exptx_itm_ref record
							dbrEmsExptxRef = new DBRecord();
							dbrEmsExptxRef.SetTableName("ems_exptx_itm_ref");
							dbrEmsExptxRef.SetSchemaId(aDBConnection.GetSchemaId());

							dbrEmsExptxRef.SetColumnValue("exptx_num", p_strExptxNum);
							dbrEmsExptxRef.SetColumnValue("exptx_type", p_strExptxType);
							dbrEmsExptxRef.SetColumnValue("sub_org", p_strSubOrg);
							dbrEmsExptxRef.SetColumnValue("item_num", strItemNum);
							dbrEmsExptxRef.SetColumnValue("itm_ref_id", nNewItmRefId);
							dbrEmsExptxRef.SetColumnValue("reference_type", MotProperties.PRE_EXPORT_NOTIFICATION);
							dbrEmsExptxRef.SetColumnValue("reference_date", dtItmRefDate);
										
							m_Log.logDebug("insert ems_exptx_ref record next...",1);
							iStatusRef = EntityManager.ExecuteQuery(dbrEmsExptxRef.GetSqlDesc(DBRecord.DELTA_STATUS_INSERT, aDBConnection.GetSchemaId()), dbrEmsExptxRef, aDBConnection);

							m_Log.logDebug("reference record insert status = " + iStatusRef,1);
							aDBConnection.CommitDependentTransaction();

                        }
                    }
                } // end for loop
            }   
        } catch (Exception e) {
            m_Log.logError(e, 1);
            EntityManager.FreeConnection(aDBConnection);
	}
	finally {
            // Free connection
            EntityManager.FreeConnection(aDBConnection);
            m_StopWatch.stop();
            m_Log.logExit(strMethodName, 1);
            m_Log.logPerform("Time to update ECCN Item listview data: ", m_StopWatch, 1);
	}
        m_Log.logExit(strMethodName, 1);
    }
}
