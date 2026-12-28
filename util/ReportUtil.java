package com.mot.ts.util;

import java.util.Locale;
import java.util.Vector;
import java.util.List;
import java.util.ArrayList;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;

import com.mot.ts.MotProperties;
import java.util.Collections;

public class ReportUtil {
	
	private static LogUtil m_Log;
	private static String m_ClassName = ReportUtil.class.getName();
	
	static {

		try {
			m_Log = new LogUtil("mot_rutil", m_ClassName);
			
		} catch (Exception e) {
			e.printStackTrace();
		}

	}
        //Added for Interco consolidation indicator SG013 - Start
        //Moved the method from CI document as would be required by CI, CCI, SLI
        public static boolean getIntercoConsolIndicator(String p_strExptxNum, String p_strExptxType, String p_strSubOrg,EntityConnection p_Conn) {
		String sbIntercoConsolSQL = "select user_varchar_15 from ems_exptx where exptx_num = :exptx_num and" +
				" exptx_type = :exptx_type and sub_org = :sub_org ";
		try {
			DBRecord dbRecord = new DBRecord();
			DBRecord dbResult = null;
		
			dbRecord.SetColumnValue("exptx_num", p_strExptxNum);
			dbRecord.SetColumnValue("exptx_type", p_strExptxType);
			dbRecord.SetColumnValue("sub_org", p_strSubOrg);
			
			Vector vResultList = TradeSphere.runSelectSql(sbIntercoConsolSQL, dbRecord, p_Conn);
			
			if (vResultList != null && vResultList.size() > 0) {
				dbResult = (DBRecord) vResultList.elementAt(0);
				if (dbResult.GetColumnValue("user_varchar_15") != null && 
					((String) dbResult.GetColumnValue("user_varchar_15")).equalsIgnoreCase("Y")) {
					m_Log.logDebug("Interco Consolidation Indicator is set to Y for Transaction "+p_strExptxNum, 10);
					return true;
				}
			}
		} catch (Exception e) {
			return false;
		}
		return false;
	}
        //Added for Interco consolidation indicator SG013 - End

	
	// SIR#0017 - Changes for printing ECCNHTS & HTSDESC values based on partner types - Start
	public static boolean printECCNHTS(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, 
		EntityConnection p_Conn) throws Exception {
		
		String methodName = "printECCNHTS()";
		m_Log.logEntry(methodName, 1);

		boolean bUltConsigneeResult = false;
		boolean bExporterResult = false;
		DBRecord dbUltConsigneeResult = null;
		DBRecord dbExporterResult = null;
		String bUltConsigneeValue = "";
		String bExporterValue = "";
		boolean intercoConsolIndicator = getIntercoConsolIndicator(p_strExptxNum, p_strExptxType, p_strSubOrg, p_Conn);
		m_Log.logDebug("Checking PrintHtsEccn for transaction: " + p_strExptxNum+" with Ultimate/Distribution Center", 10);
		//1. Get the Ultimate consignee/Distribution Center partner id from ems_exptx_ptnr based on intercoConsolIndicator
		//2. Get the correspodning ems_ptnr_data record where data_type = 'PrintHtsEccn'
		//3. Get the Exporter partner id from ems_exptx_ptnr
		//4. Get the correspodning ems_ptnr_data record where data_type = 'PrintHtsEccn'
		//3. Check for below logic and then return true or false accordingly
		/* 
		 * 				Decision Table
		 * 				--------------
		 * Exporter		Ult-consignee/				Return value
		 * 				Distribution Center		
		 * ------------------------------------------------------
		 * 	null				null					n
		 * 	null				n						n
		 * 	n					null					n
		 * 	y					null					y
		 * 	null				y						y
		 * 	n					n						n
		 * 	y					n						n
		 * 	n					y						y
		 * 	y					y						y
		 */
		
		String strUltConsigneeSql = "SELECT data_value PrintHtsEccn " +
						"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
						"WHERE a.ptnr_type = b.ptnr_type " +
						"AND a.ptnr_id = b.ptnr_id " +
						"AND b.exptx_num = :exptx_num " +
						"AND b.exptx_type = :exptx_type " +
						"AND b.sub_org = :exptx_sub_org " +
						"AND b.ptnr_type = :ptnr_type " +
						"AND a.data_type = :data_type " +
						"AND a.sub_org = :ptnr_sub_org";

		
		try {
			DBRecord dbUltConsigneeRecord = new DBRecord();
			dbUltConsigneeRecord.SetColumnValue("exptx_num", p_strExptxNum);
			dbUltConsigneeRecord.SetColumnValue("exptx_type", p_strExptxType);
			dbUltConsigneeRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
			
			if(intercoConsolIndicator){
				dbUltConsigneeRecord.SetColumnValue("ptnr_type", MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO);	
			}else{
				dbUltConsigneeRecord.SetColumnValue("ptnr_type", "PTNR_ULT_CONSIGNEE");	
			}
			
			dbUltConsigneeRecord.SetColumnValue("data_type", "PrintHtsEccn");
					
			if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
				dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
			}
			else {
				dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
			}

			m_Log.logDebug("Executing Sql: " + strUltConsigneeSql, 15);
			m_Log.logDebug("With values: " + dbUltConsigneeRecord.toString(), 15);
			Vector vResultList = TradeSphere.runSelectSql(strUltConsigneeSql, dbUltConsigneeRecord, p_Conn);
			
			if (vResultList != null && vResultList.size() > 0) {
				dbUltConsigneeResult = (DBRecord) vResultList.elementAt(0);
				bUltConsigneeValue = (String) dbUltConsigneeResult.GetColumnValue("PrintHtsEccn");
				if (bUltConsigneeValue != null && bUltConsigneeValue.equalsIgnoreCase("Y")) {
					m_Log.logDebug("PrintHtsEccn is set to Y for Partner Type: Ultimate consignee/Distribution Center", 10);
					bUltConsigneeResult = true;
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		m_Log.logDebug("Checking PrintHtsEccn for transaction: " + p_strExptxNum+" with Exporter", 10);
		String strSqlExporter = "SELECT data_value PrintHtsEccn " +
				"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
				"WHERE a.ptnr_type = b.ptnr_type " +
				"AND a.ptnr_id = b.ptnr_id " +
				"AND b.exptx_num = :exptx_num " +
				"AND b.exptx_type = :exptx_type " +
				"AND b.sub_org = :exptx_sub_org " +
				"AND b.ptnr_type = :ptnr_type " +
				"AND a.data_type = :data_type " +
				"AND a.sub_org = :ptnr_sub_org";


		try {
			DBRecord dbExporterRecord = new DBRecord();
			dbExporterRecord.SetColumnValue("exptx_num", p_strExptxNum);
			dbExporterRecord.SetColumnValue("exptx_type", p_strExptxType);
			dbExporterRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
			dbExporterRecord.SetColumnValue("ptnr_type", "PTNR_EXPORTER");
			dbExporterRecord.SetColumnValue("data_type", "PrintHtsEccn");
					
			if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
				dbExporterRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
			}
			else {
				dbExporterRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
			}
		
			m_Log.logDebug("Executing Sql: " + strSqlExporter, 15);
			m_Log.logDebug("With values: " + dbExporterRecord.toString(), 15);
			Vector vExpResultList = TradeSphere.runSelectSql(strSqlExporter, dbExporterRecord, p_Conn);
			
			
			if (vExpResultList!= null && vExpResultList.size() > 0) {
				dbExporterResult = (DBRecord) vExpResultList.elementAt(0);
				bExporterValue = (String) dbExporterResult.GetColumnValue("PrintHtsEccn");
				if (bExporterValue != null && bExporterValue.equalsIgnoreCase("Y")) {
					m_Log.logDebug("PrintHtsEccn is set to Y for Parnter Type: Exporter", 10);
					bExporterResult = true;
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		//Return value depending on the result obtained.
		if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) 
				&& (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
            return false;
		}else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && !bUltConsigneeResult){
            return false;
        }else if(!bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
        	return false;
        }else if(bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
        	return true;
        }else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && bUltConsigneeResult){
        	return true;
        }else if(!bExporterResult && !bUltConsigneeResult){
        	return false;
        }else if(bExporterResult && !bUltConsigneeResult){
        	return false;
        }else if(!bExporterResult && bUltConsigneeResult){
        	return true;
        }else if(bExporterResult && bUltConsigneeResult){
        	return true;
        }
		
		m_Log.logExit(methodName, 1);
		return false;


	}
	
	public static boolean printHTSDESC(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, 
		EntityConnection p_Conn) throws Exception {
		
		String methodName = "printHTSDESC()";
		m_Log.logEntry(methodName, 1);
		
		boolean bUltConsigneeResult = false;
		boolean bExporterResult = false;
		DBRecord dbUltConsigneeResult = null;
		DBRecord dbExporterResult = null;
		String bUltConsigneeValue = "";
		String bExporterValue = "";
		boolean intercoConsolIndicator = getIntercoConsolIndicator(p_strExptxNum, p_strExptxType, p_strSubOrg, p_Conn);
		m_Log.logDebug("Checking PrintHtsDesc for transaction: " + p_strExptxNum +" with Ultimate/Distribution Center", 10);
		//1. Get the Ultimate consignee/Distribution Center partner id from ems_exptx_ptnr based on intercoConsolIndicator
		//2. Get the correspodning ems_ptnr_data record where data_type = 'PrintHtsDesc'
		//3. Get the Exporter partner id from ems_exptx_ptnr
		//4. Get the correspodning ems_ptnr_data record where data_type = 'PrintHtsDesc'
		//3. Check for below logic and then return true or false accordingly
		/* 
		 * 				Decision Table
		 * 				--------------
		 * Exporter		Ult-consignee/				Return value
		 * 				Distribution Center		
		 * ------------------------------------------------------
		 * 	null				null					n
		 * 	null				n						n
		 * 	n					null					n
		 * 	y					null					y
		 * 	null				y						y
		 * 	n					n						n
		 * 	y					n						n
		 * 	n					y						y
		 * 	y					y						y
		 */
		
		
		String strUltConsigneeSql = "SELECT data_value PrintHtsDesc " +
						"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
						"WHERE a.ptnr_type = b.ptnr_type " +
						"AND a.ptnr_id = b.ptnr_id " +
						"AND b.exptx_num = :exptx_num " +
						"AND b.exptx_type = :exptx_type " +
						"AND b.sub_org = :exptx_sub_org " +
						"AND b.ptnr_type = :ptnr_type " +
						"AND a.data_type = :data_type " +
						"AND a.sub_org = :ptnr_sub_org";

		
		try {
			DBRecord dbUltConsigneeRecord = new DBRecord();
			dbUltConsigneeRecord.SetColumnValue("exptx_num", p_strExptxNum);
			dbUltConsigneeRecord.SetColumnValue("exptx_type", p_strExptxType);
			dbUltConsigneeRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
			if(intercoConsolIndicator){
				dbUltConsigneeRecord.SetColumnValue("ptnr_type", MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO);	
			}else{
				dbUltConsigneeRecord.SetColumnValue("ptnr_type", "PTNR_ULT_CONSIGNEE");	
			}
			dbUltConsigneeRecord.SetColumnValue("data_type", "PrintHtsDesc");
			if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
				dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
			}else {
				dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
			}

			m_Log.logDebug("Executing Sql: " + strUltConsigneeSql, 15);
			m_Log.logDebug("With values: " + dbUltConsigneeRecord.toString(), 15);
			Vector vResultList = TradeSphere.runSelectSql(strUltConsigneeSql, dbUltConsigneeRecord, p_Conn);
			
			
			if (vResultList != null && vResultList.size() > 0) {
				dbUltConsigneeResult = (DBRecord) vResultList.elementAt(0);
				bUltConsigneeValue = (String) dbUltConsigneeResult.GetColumnValue("PrintHtsDesc");
				if (bUltConsigneeValue != null && bUltConsigneeValue.equalsIgnoreCase("Y")) {
					m_Log.logDebug("PrintHtsDesc is set to Y for Partner Type: Ultimate/Distribution Center", 10);
					bUltConsigneeResult = true;
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		m_Log.logDebug("Checking PrintHtsDesc for transaction: " + p_strExptxNum +" with Exporter", 10);
		String strSqlExporter = "SELECT data_value PrintHtsDesc " +
						"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
						"WHERE a.ptnr_type = b.ptnr_type " +
						"AND a.ptnr_id = b.ptnr_id " +
						"AND b.exptx_num = :exptx_num " +
						"AND b.exptx_type = :exptx_type " +
						"AND b.sub_org = :exptx_sub_org " +
						"AND b.ptnr_type = :ptnr_type " +
						"AND a.data_type = :data_type " +
						"AND a.sub_org = :ptnr_sub_org";

		
		try {
			DBRecord dbExporterRecord = new DBRecord();
			dbExporterRecord.SetColumnValue("exptx_num", p_strExptxNum);
			dbExporterRecord.SetColumnValue("exptx_type", p_strExptxType);
			dbExporterRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
			dbExporterRecord.SetColumnValue("ptnr_type", "PTNR_EXPORTER");
			dbExporterRecord.SetColumnValue("data_type", "PrintHtsDesc");
					
			if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
				dbExporterRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
			}
			else {
				dbExporterRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
			}

			m_Log.logDebug("Executing Sql: " + strSqlExporter, 15);
			m_Log.logDebug("With values: " + dbExporterRecord.toString(), 15);
			Vector vExpResultList = TradeSphere.runSelectSql(strSqlExporter, dbExporterRecord, p_Conn);
			
			
			if (vExpResultList!= null && vExpResultList.size() > 0) {
				dbExporterResult = (DBRecord) vExpResultList.elementAt(0);
				bExporterValue = (String) dbExporterResult.GetColumnValue("PrintHtsDesc");
				if (bExporterValue != null && bExporterValue.equalsIgnoreCase("Y")) {
					m_Log.logDebug("PrintHtsDesc is set to Y for Parnter Type: Exporter", 10);
					bExporterResult = true;
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		//Return value depending on the result obtained.
		if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) 
				&& (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
            return false;
		}else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && !bUltConsigneeResult){
            return false;
        }else if(!bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
        	return false;
        }else if(bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
        	return true;
        }else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && bUltConsigneeResult){
        	return true;
        }else if(!bExporterResult && !bUltConsigneeResult){
        	return false;
        }else if(bExporterResult && !bUltConsigneeResult){
        	return false;
        }else if(!bExporterResult && bUltConsigneeResult){
        	return true;
        }else if(bExporterResult && bUltConsigneeResult){
        	return true;
        }


		m_Log.logExit(methodName, 1);
		return false;

	}
	//SIR#0017 - End
	public static String getNote(String p_strNoteType, String p_strNoteCode, EntityConnection p_Conn) throws Exception {
		String methodName = "getNote()";
		m_Log.logEntry(methodName, 1);

		String strNoteText = "";
		
		m_Log.logDebug("Getting note for note type [" + p_strNoteType + "] and note code [" + p_strNoteCode + "]", 10);
		// SG01 Modified query to avoid sql injection - Start
		
		String strSql = "SELECT note FROM ems_note WHERE note_type = :note_type AND note_code = :note_code";
		DBRecord dbRecord = new DBRecord();
		dbRecord.SetColumnValue("note_type", p_strNoteType);
		dbRecord.SetColumnValue("note_code", p_strNoteCode);
		
		try {
			m_Log.logDebug("Executing Sql: " + strSql, 15);
                         			
			Vector vResultList = TradeSphere.runSelectSql(strSql, dbRecord, p_Conn);


		// SG01 - End
			DBRecord dbrResult;
			if (vResultList != null && vResultList.size() > 0) {
				dbrResult = (DBRecord) vResultList.elementAt(0);
				
				if (dbrResult.GetColumnValue("note") != null) {
					strNoteText = (String) dbrResult.GetColumnValue("note");
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		m_Log.logDebug("Returning value for Note Text: " + strNoteText, 10);
		
		m_Log.logExit(methodName, 1);
		return strNoteText;

	}
	
	public static String getItemLicense(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strItemNum, String p_strCtryCode, EntityConnection p_Conn) throws Exception {
		String methodName = "getItemLicense()";
		m_Log.logEntry(methodName, 1);

		String strLicense = "";
		
		m_Log.logDebug("Getting License for item [" + p_strItemNum + "] and ctry code [" + p_strCtryCode + "]", 10);
		
		String strSql = "SELECT NVL(lic_applied, 'NLR') license " +
				"FROM ems_exptx_itm_ld a LEFT OUTER JOIN ems_exptx_itm_ld_lic b ON " +
				"a.exptx_num = b.exptx_num AND a.exptx_type = b.exptx_type AND a.sub_org = b.sub_org " +
				"AND a.item_num = b.item_num AND a.ctry_code = b.ctry_code " +
				"WHERE a.exptx_num = :exptx_num AND a.exptx_type = :exptx_type " +
				"AND a.sub_org = :sub_org AND a.item_num = :item_num " +
				"AND a.ctry_code = :ctry_code";

		
		try {
			DBRecord dbr = new DBRecord();
			dbr.SetColumnValue("exptx_num", p_strExptxNum);
			dbr.SetColumnValue("exptx_type", p_strExptxType);
			dbr.SetColumnValue("sub_org", p_strSubOrg);
			dbr.SetColumnValue("item_num", p_strItemNum);
			dbr.SetColumnValue("ctry_code", p_strCtryCode);
			
			m_Log.logDebug("Executing Sql: " + strSql, 15);
			m_Log.logDebug("With values: " + dbr.toString(), 15);
			Vector vResultList = TradeSphere.runSelectSql(strSql, dbr, p_Conn);
			
			DBRecord dbrResult;
			if (vResultList != null && vResultList.size() > 0) {
				dbrResult = (DBRecord) vResultList.elementAt(0);
				
				if (dbrResult.GetColumnValue("license") != null) {
					strLicense = (String) dbrResult.GetColumnValue("license");
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		m_Log.logDebug("Returning value for license: " + strLicense, 10);
		
		m_Log.logExit(methodName, 1);
		return strLicense;

	}
	// SG02 Commented code to avoid sql injection - Start
	/*public static String getUSMOTDesc(String p_strMOTType, EntityConnection p_Conn) throws Exception {
		String methodName = "getNote()";
		m_Log.logEntry(methodName, 1);

		String strMOTDesc = "";
		
		m_Log.logDebug("Getting US MOT Desc for MOT [" + p_strMOTType + "]", 10);
		
		//String strSql = "SELECT alt_value FROM emss_ctrytype_dtl WHERE ctry_code = 'US' AND TYPE = 'VC_MOT_TYPE' AND value = '" + p_strMOTType + "'";
		String strSql = "SELECT alt_value FROM emss_ctrytype_dtl WHERE ctry_code = 'US' AND TYPE = 'VC_MOT_TYPE' AND value = :value";
		
		DBRecord dbRecord = new DBRecord();
		dbRecord.SetColumnValue("value", p_strMOTType);

		try {
			m_Log.logDebug("Executing Sql: " + strSql, 15);
			
			Vector vResultList = TradeSphere.runSelectSql(strSql, dbRecord, p_Conn);
			
			DBRecord dbrResult;
			if (vResultList != null && vResultList.size() > 0) {
				dbrResult = (DBRecord) vResultList.elementAt(0);
				
				if (dbrResult.GetColumnValue("alt_value") != null) {
					strMOTDesc = (String) dbrResult.GetColumnValue("alt_value");
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		m_Log.logDebug("Returning value for MOT Desc: " + strMOTDesc, 10);
		
		m_Log.logExit(methodName, 1);
		return strMOTDesc;

	}*/
	// SG02 End
	public static boolean displaySolutionsLogo(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection p_Conn) throws Exception {
		String methodName = "displaySolutionsLogo()";
		m_Log.logEntry(methodName, 1);

		boolean bResult = false;
		
		m_Log.logDebug("Checking Logo req for transaction: " + p_strExptxNum, 10);
		
		String strSql = "SELECT name_1 FROM ems_exptx_ptnr WHERE exptx_num = :exptx_num AND exptx_type = :exptx_type AND sub_org = :sub_org AND ptnr_type = 'PTNR_EXPORTER' AND upper(name_1) like '%MOTOROLA SOLUTION%'";

		
		try {
			DBRecord dbr = new DBRecord();
			dbr.SetColumnValue("exptx_num", p_strExptxNum);
			dbr.SetColumnValue("exptx_type", p_strExptxType);
			dbr.SetColumnValue("sub_org", p_strSubOrg);
			
			m_Log.logDebug("Executing Sql: " + strSql, 15);
			m_Log.logDebug("With values: " + dbr.toString(), 15);
			Vector vResultList = TradeSphere.runSelectSql(strSql, dbr, p_Conn);
			
			DBRecord dbrResult;
			if (vResultList != null && vResultList.size() > 0) {
				dbrResult = (DBRecord) vResultList.elementAt(0);
				
				if (dbrResult.GetColumnValue("name_1") != null) {
					bResult = true;
				}
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		
		m_Log.logDebug("Returning value for display logo: " + bResult, 10);
		
		m_Log.logExit(methodName, 1);
		return bResult;

	}

	//Modified for RFC60919 - Refering to ems_prod_data table instead of ems_exptx_itm_ref
	//Added for INTANGIBLE_FLG -- QC 11238
	/*
	 * This method would return true if INTANGIBLE_FLG is set to Y in ems_exptx_itm_ref table
	 * Modified the table being referred to as ems_prod_data - RFC 60919
	 */
	public static boolean isIntangible(String p_strProductId, EntityConnection p_Conn) throws Exception {
		String methodName = "isIntangible()";
		m_Log.logEntry(methodName, 5);
	    String strSQL = "select data_value from ems_prod_data where prod_id = :prod_id and data_type = :data_type";
	    DBRecord aEmsProdRec = new DBRecord();
	    aEmsProdRec.SetColumnValue("prod_id", p_strProductId);
	    aEmsProdRec.SetColumnValue("data_type", "INTANGIBLE_FLG");
	    m_Log.logDebug("Executing Sql: " + strSQL, 15);
	    m_Log.logDebug("With values: " + aEmsProdRec.toString(), 15);
	    //Read the records from ems_prod_data table
	    Vector vProdList = (Vector) TradeSphere.runSelectSql(strSQL, aEmsProdRec, p_Conn);
	    DBRecord dbrProd;
	        
	    if (vProdList != null && vProdList.size() > 0) {
	    	dbrProd = (DBRecord) vProdList.get(0);
	    	//Check if INTANGIBLE_FLG data_value is set.
	    	String strDataValue = (String) dbrProd.GetColumnValueConvertNull("data_value");
	    	m_Log.logDebug("strDataValue: " + strDataValue, 1);
	    	
	    	if(strDataValue!=null && strDataValue.equalsIgnoreCase("Y")){
	    		return true;
			}
		}else{
			m_Log.logDebug("vProdList Size: 0", 15);
		}
			
	    m_Log.logExit(methodName, 5);
	    return false;
	}
	//QC 11238 - End
	//RFC60919 - End

	//Added for RFC 60907 - Customer Facing Documents Standardization - Locale
	/*
	 * This method would return Locale based on the country from user_varchar_7 in the ems_exptx table.
	 */
	public static Locale getCountryLocale(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection p_Conn)throws Exception {
		String countryCode = "";
		DBRecord dbrCountryRec = new DBRecord();
		String strSql = "select user_varchar_7 from ems_exptx where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
		dbrCountryRec.SetColumnValue("exptx_num", p_strExptxNum);
		dbrCountryRec.SetColumnValue("exptx_type", p_strExptxType);
		dbrCountryRec.SetColumnValue("sub_org", p_strSubOrg);
		
		Vector vCountryList = (Vector) TradeSphere.runSelectSql(strSql, dbrCountryRec, p_Conn);

		DBRecord vCountryRec;
		if (vCountryList != null && vCountryList.size() > 0) {
			vCountryRec = (DBRecord) vCountryList.get(0);
			countryCode = (String) vCountryRec.GetColumnValueConvertNull("user_varchar_7");
			m_Log.logDebug("Country Code: " + countryCode, 1);
			if(countryCode!=null && countryCode.equalsIgnoreCase("de-DE")){
				return Locale.GERMAN;
		    }
		}else{
			m_Log.logDebug("vCountryList Size: 0", 15);
		}
	return Locale.US;
    }
    // RFC 60907 - End
	
	//method that checks if alternate HTS is required
	public static boolean isAlternateHTSrequired(String p_strPtnrId,String p_strptnr_type, String p_strSubOrg, EntityConnection p_Conn) throws Exception
	{
		String strHTSreqSQL = "select data_value from ems_ptnr_data where data_type = 'PrintImportDesc' and ptnr_id = :ptnr_id and ptnr_type = :ptnr_type and sub_org = :sub_org";
		String strDataVal = "";
		boolean HTSreq = false;

		DBRecord dbRecord = new DBRecord();
		DBRecord dbResult = null;
		
		dbRecord.SetColumnValue("ptnr_id", p_strPtnrId);
		dbRecord.SetColumnValue("ptnr_type",p_strptnr_type);
		dbRecord.SetColumnValue("sub_org", p_strSubOrg);
			
		Vector vResultList = TradeSphere.runSelectSql(strHTSreqSQL, dbRecord, p_Conn);
			
		if (vResultList != null && vResultList.size() > 0) 
		{
			dbResult = (DBRecord) vResultList.elementAt(0);
			if (dbResult.GetColumnValue("data_value") != null) 
			{					
				strDataVal = (String) dbResult.GetColumnValue("data_value");
			}				
		}
		
		if (strDataVal!=null && strDataVal.equalsIgnoreCase("Y"))
		{
			HTSreq = true;
		}		
		
		return HTSreq;
	}

	//get all the countries for this client type(BAT_CELL_COO_CTRY/FCC_ID_CTRY), and client group 'MOT_CI_DOC_SWITCHES'
	public static List getCtryList(String p_strClientType, EntityConnection p_Conn) throws Exception
	{
		String ctryListSQL = "select client_type_value from ems_clienttype_value where client_type = :client_type and client_type_group = 'MOT_CI_DOC_SWITCHES'";
		List<String> CtryList = new ArrayList<String>();
	
		DBRecord dbRecord = new DBRecord();
		DBRecord dbResult = null;
	
		dbRecord.SetColumnValue("client_type", p_strClientType);
		
		Vector vResultList = TradeSphere.runSelectSql(ctryListSQL, dbRecord, p_Conn);
		
		if (vResultList != null && vResultList.size() > 0) 
		{
			for(int i=0;i<vResultList.size();i++){
				
				dbResult = (DBRecord) vResultList.elementAt(i);
			
				//we don't want to add any null values to country list
				if(dbResult.GetColumnValue("client_type_value")!=null){
					CtryList.add((String)dbResult.GetColumnValue("client_type_value"));
				}	
			}
		}
		
		return CtryList;
	}

	//retrieve custom friendly HTS description
	public static String getAlternateHTSDesc(String p_strProdId, String p_strSubOrg, String p_strCtryCode, EntityConnection p_Conn)throws Exception
	{
		String alternateHTSSQL = "select imp_desc from ems_prod_ctry where prod_id = :prod_id and sub_org = :sub_org and ctry_code = :ctry_code";
		String alternateHTS = "";
		
		DBRecord dbRecord = new DBRecord();
		DBRecord dbResult = null;
		
		dbRecord.SetColumnValue("prod_id", p_strProdId);
		dbRecord.SetColumnValue("sub_org", p_strSubOrg);
		dbRecord.SetColumnValue("ctry_code", p_strCtryCode);
		
		Vector vResultList = TradeSphere.runSelectSql(alternateHTSSQL, dbRecord, p_Conn);
		
		if (vResultList != null && vResultList.size() > 0) 
		{
			dbResult = (DBRecord) vResultList.elementAt(0);
			if (dbResult.GetColumnValue("imp_desc") != null) 
			{					
				alternateHTS = (String) dbResult.GetColumnValue("imp_desc");
			}			
		}
		return alternateHTS;
	}

	//retrieve KCC_ID, FCC_ID, or BatteryCellCOO
	public static String getAdditionalVal(String p_strExptxNum, String p_strItemNum, String p_strReferenceType, String p_strSubOrg, EntityConnection p_Conn) throws Exception
	{
		String additionalValSQL = "select reference_num from ems_exptx_itm_ref where exptx_num = :exptx_num and exptx_type = 'EXPTX_SHIPMENT' and item_num = :item_num and reference_type = :reference_type and sub_org = :sub_org";
		String additionalVal = "";
				
		DBRecord dbRecord = new DBRecord();
		DBRecord dbResult = null;
	
		dbRecord.SetColumnValue("exptx_num", p_strExptxNum);
		dbRecord.SetColumnValue("item_num", p_strItemNum);
		dbRecord.SetColumnValue("reference_type", p_strReferenceType);
		dbRecord.SetColumnValue("sub_org", p_strSubOrg);
		
		Vector vResultList = TradeSphere.runSelectSql(additionalValSQL, dbRecord, p_Conn);
		
		if (vResultList != null && vResultList.size() > 0) 
		{
			dbResult = (DBRecord) vResultList.elementAt(0);
			if (dbResult.GetColumnValue("reference_num") != null) 
			{					
				additionalVal = (String) dbResult.GetColumnValue("reference_num");
			}			
		}
		
		return additionalVal;
	}
	
	public static boolean isECCNRollUpApplicable(DBRecord aEmsExptxItmRec, EntityConnection p_aConnection) throws Exception {
		String methodName = "isECCNRollUpApplicable()";
		m_Log.logEntry(methodName, 5);
		Vector vItemTypesList = null;
		DBRecord vItemType = null;

		String productType = getProdType(aEmsExptxItmRec, p_aConnection);
		m_Log.logDebug(" isECCNRollUpApplicable - prod_type :"+productType, 10);
		if(productType == null || productType.equals("")){
			return false;
		}
		m_Log.logDebug(" isECCNRollUpApplicable - Elements exists in CACHE :"+DBCache.elementExistsInCache("MOT_ITEM_TYPE_CACHE", productType.toUpperCase()), 10);
		return DBCache.elementExistsInCache("MOT_ITEM_TYPE_CACHE", productType.toUpperCase());
	}
	
	public static String getProdType(DBRecord aEmsExptxItmRec, EntityConnection p_aConnection)throws Exception {
		String methodName = "getProdType()";
		String sql = "Select prod_type from ems_prod where prod_id = :prod_id and sub_org = :sub_org";
		m_Log.logEntry(methodName, 1);
		DBRecord aemsprodRec = new DBRecord("ems_prod");
		aemsprodRec.SetColumnValue("prod_id", aEmsExptxItmRec.GetColumnValue("prod_id"));
		aemsprodRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		m_Log.logDebug(" executing query to retrieve prod_type :", 1);
		Vector aProductReclist = TradeSphere.runSelectSql(sql, aemsprodRec, p_aConnection);
		if (aProductReclist == null || aProductReclist.isEmpty()) {
			m_Log.logDebug("record doesnt exist in ems_prod ", 1);
			m_Log.logExit(methodName, 1);
			return null;
		} else {
			DBRecord SourceRec = (DBRecord) aProductReclist.elementAt(0);
			m_Log.logDebug("record exists in ems_prod", 1);
			m_Log.logExit(methodName, 1);
			return (String)SourceRec.GetColumnValueConvertNull("prod_type");
		}
	}
	
	public static boolean printHTS(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, 
			EntityConnection p_Conn) throws Exception {
			
			String methodName = "printHTS()";
			m_Log.logEntry(methodName, 1);

			boolean bUltConsigneeResult = false;
			boolean bExporterResult = false;
			DBRecord dbUltConsigneeResult = null;
			DBRecord dbExporterResult = null;
			String bUltConsigneeValue = "";
			String bExporterValue = "";
			boolean intercoConsolIndicator = getIntercoConsolIndicator(p_strExptxNum, p_strExptxType, p_strSubOrg, p_Conn);
			m_Log.logDebug("Checking PrintHts for transaction: " + p_strExptxNum+" with Ultimate/Distribution Center", 10);
			//1. Get the Ultimate consignee/Distribution Center partner id from ems_exptx_ptnr based on intercoConsolIndicator
			//2. Get the corresponding ems_ptnr_data record where data_type = 'PrintHTS'
			//3. Get the Exporter partner id from ems_exptx_ptnr
			//4. Get the corresponding ems_ptnr_data record where data_type = 'PrintHTS'
			//3. Check for below logic and then return true or false accordingly
			/* 
			 * 				Decision Table
			 * 				--------------
			 * Exporter		Ult-consignee/				Return value
			 * 				Distribution Center		
			 * ------------------------------------------------------
			 * 	null				null					n
			 * 	null				n						n
			 * 	n					null					n
			 * 	y					null					y
			 * 	null				y						y
			 * 	n					n						n
			 * 	y					n						n
			 * 	n					y						y
			 * 	y					y						y
			 */
			
			String strUltConsigneeSql = "SELECT data_value PrintHTS " +
							"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
							"WHERE a.ptnr_type = b.ptnr_type " +
							"AND a.ptnr_id = b.ptnr_id " +
							"AND b.exptx_num = :exptx_num " +
							"AND b.exptx_type = :exptx_type " +
							"AND b.sub_org = :exptx_sub_org " +
							"AND b.ptnr_type = :ptnr_type " +
							"AND upper(a.data_type) = upper(:data_type) " +
							"AND a.sub_org = :ptnr_sub_org";

			
			try {
				DBRecord dbUltConsigneeRecord = new DBRecord();
				dbUltConsigneeRecord.SetColumnValue("exptx_num", p_strExptxNum);
				dbUltConsigneeRecord.SetColumnValue("exptx_type", p_strExptxType);
				dbUltConsigneeRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
				
				if(intercoConsolIndicator){
					dbUltConsigneeRecord.SetColumnValue("ptnr_type", MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO);	
				}else{
					dbUltConsigneeRecord.SetColumnValue("ptnr_type", "PTNR_ULT_CONSIGNEE");	
				}
				
				dbUltConsigneeRecord.SetColumnValue("data_type", "PrintHTS");
						
				if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
					dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
				}
				else {
					dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
				}

				m_Log.logDebug("Executing Sql: " + strUltConsigneeSql, 15);
				m_Log.logDebug("With values: " + dbUltConsigneeRecord.toString(), 15);
				Vector vResultList = TradeSphere.runSelectSql(strUltConsigneeSql, dbUltConsigneeRecord, p_Conn);
				
				if (vResultList != null && vResultList.size() > 0) {
					dbUltConsigneeResult = (DBRecord) vResultList.elementAt(0);
					bUltConsigneeValue = (String) dbUltConsigneeResult.GetColumnValue("PrintHTS");
					if (bUltConsigneeValue != null && bUltConsigneeValue.equalsIgnoreCase("Y")) {
						m_Log.logDebug("PrintHTS is set to Y for Partner Type: Ultimate consignee/Distribution Center", 10);
						bUltConsigneeResult = true;
					}
				}
			} catch (Exception e) {
				m_Log.logError(e, 1);
				throw e;
			}
			m_Log.logDebug("Checking PrintHTS for transaction: " + p_strExptxNum+" with Exporter", 10);
			String strSqlExporter = "SELECT data_value PrintHTS " +
					"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
					"WHERE a.ptnr_type = b.ptnr_type " +
					"AND a.ptnr_id = b.ptnr_id " +
					"AND b.exptx_num = :exptx_num " +
					"AND b.exptx_type = :exptx_type " +
					"AND b.sub_org = :exptx_sub_org " +
					"AND b.ptnr_type = :ptnr_type " +
					"AND upper(a.data_type) = upper(:data_type) " +
					"AND a.sub_org = :ptnr_sub_org";


			try {
				DBRecord dbExporterRecord = new DBRecord();
				dbExporterRecord.SetColumnValue("exptx_num", p_strExptxNum);
				dbExporterRecord.SetColumnValue("exptx_type", p_strExptxType);
				dbExporterRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
				dbExporterRecord.SetColumnValue("ptnr_type", "PTNR_EXPORTER");
				dbExporterRecord.SetColumnValue("data_type", "PrintHTS");
						
				if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
					dbExporterRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
				}
				else {
					dbExporterRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
				}
			
				m_Log.logDebug("Executing Sql: " + strSqlExporter, 15);
				m_Log.logDebug("With values: " + dbExporterRecord.toString(), 15);
				Vector vExpResultList = TradeSphere.runSelectSql(strSqlExporter, dbExporterRecord, p_Conn);
				
				
				if (vExpResultList!= null && vExpResultList.size() > 0) {
					dbExporterResult = (DBRecord) vExpResultList.elementAt(0);
					bExporterValue = (String) dbExporterResult.GetColumnValue("PrintHTS");
					if (bExporterValue != null && bExporterValue.equalsIgnoreCase("Y")) {
						m_Log.logDebug("PrintHTS is set to Y for Parnter Type: Exporter", 10);
						bExporterResult = true;
					}
				}
			} catch (Exception e) {
				m_Log.logError(e, 1);
				throw e;
			}
			//Return value depending on the result obtained.
			if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) 
					&& (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
	            return false;
			}else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && !bUltConsigneeResult){
	            return false;
	        }else if(!bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
	        	return false;
	        }else if(bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
	        	return true;
	        }else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && bUltConsigneeResult){
	        	return true;
	        }else if(!bExporterResult && !bUltConsigneeResult){
	        	return false;
	        }else if(bExporterResult && !bUltConsigneeResult){
	        	return false;
	        }else if(!bExporterResult && bUltConsigneeResult){
	        	return true;
	        }else if(bExporterResult && bUltConsigneeResult){
	        	return true;
	        }
			
			m_Log.logExit(methodName, 1);
			return false;


	}
	
	public static boolean printECCN(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, 
			EntityConnection p_Conn) throws Exception {
			
			String methodName = "printECCN()";
			m_Log.logEntry(methodName, 1);

			boolean bUltConsigneeResult = false;
			boolean bExporterResult = false;
			DBRecord dbUltConsigneeResult = null;
			DBRecord dbExporterResult = null;
			String bUltConsigneeValue = "";
			String bExporterValue = "";
			boolean intercoConsolIndicator = getIntercoConsolIndicator(p_strExptxNum, p_strExptxType, p_strSubOrg, p_Conn);
			m_Log.logDebug("Checking PrintECCN for transaction: " + p_strExptxNum+" with Ultimate/Distribution Center", 10);
			//1. Get the Ultimate consignee/Distribution Center partner id from ems_exptx_ptnr based on intercoConsolIndicator
			//2. Get the corresponding ems_ptnr_data record where data_type = 'PrintECCN'
			//3. Get the Exporter partner id from ems_exptx_ptnr
			//4. Get the corresponding ems_ptnr_data record where data_type = 'PrintECCN'
			//3. Check for below logic and then return true or false accordingly
			/* 
			 * 				Decision Table
			 * 				--------------
			 * Exporter		Ult-consignee/				Return value
			 * 				Distribution Center		
			 * ------------------------------------------------------
			 * 	null				null					n
			 * 	null				n						n
			 * 	n					null					n
			 * 	y					null					y
			 * 	null				y						y
			 * 	n					n						n
			 * 	y					n						n
			 * 	n					y						y
			 * 	y					y						y
			 */
			
			String strUltConsigneeSql = "SELECT data_value PrintECCN " +
							"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
							"WHERE a.ptnr_type = b.ptnr_type " +
							"AND a.ptnr_id = b.ptnr_id " +
							"AND b.exptx_num = :exptx_num " +
							"AND b.exptx_type = :exptx_type " +
							"AND b.sub_org = :exptx_sub_org " +
							"AND b.ptnr_type = :ptnr_type " +
							"AND upper(a.data_type) = upper(:data_type) " +
							"AND a.sub_org = :ptnr_sub_org";

			
			try {
				DBRecord dbUltConsigneeRecord = new DBRecord();
				dbUltConsigneeRecord.SetColumnValue("exptx_num", p_strExptxNum);
				dbUltConsigneeRecord.SetColumnValue("exptx_type", p_strExptxType);
				dbUltConsigneeRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
				
				if(intercoConsolIndicator){
					dbUltConsigneeRecord.SetColumnValue("ptnr_type", MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO);	
				}else{
					dbUltConsigneeRecord.SetColumnValue("ptnr_type", "PTNR_ULT_CONSIGNEE");	
				}
				
				dbUltConsigneeRecord.SetColumnValue("data_type", "PrintECCN");
						
				if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
					dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
				}
				else {
					dbUltConsigneeRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
				}

				m_Log.logDebug("Executing Sql: " + strUltConsigneeSql, 15);
				m_Log.logDebug("With values: " + dbUltConsigneeRecord.toString(), 15);
				Vector vResultList = TradeSphere.runSelectSql(strUltConsigneeSql, dbUltConsigneeRecord, p_Conn);
				
				if (vResultList != null && vResultList.size() > 0) {
					dbUltConsigneeResult = (DBRecord) vResultList.elementAt(0);
					bUltConsigneeValue = (String) dbUltConsigneeResult.GetColumnValue("PrintECCN");
					if (bUltConsigneeValue != null && bUltConsigneeValue.equalsIgnoreCase("Y")) {
						m_Log.logDebug("PrintECCN is set to Y for Partner Type: Ultimate consignee/Distribution Center", 10);
						bUltConsigneeResult = true;
					}
				}
			} catch (Exception e) {
				m_Log.logError(e, 1);
				throw e;
			}
			m_Log.logDebug("Checking PrintECCN for transaction: " + p_strExptxNum+" with Exporter", 10);
			String strSqlExporter = "SELECT data_value PrintECCN " +
					"FROM ems_ptnr_data a, ems_exptx_ptnr b " +
					"WHERE a.ptnr_type = b.ptnr_type " +
					"AND a.ptnr_id = b.ptnr_id " +
					"AND b.exptx_num = :exptx_num " +
					"AND b.exptx_type = :exptx_type " +
					"AND b.sub_org = :exptx_sub_org " +
					"AND b.ptnr_type = :ptnr_type " +
					"AND upper(a.data_type) = upper(:data_type) " +
					"AND a.sub_org = :ptnr_sub_org";


			try {
				DBRecord dbExporterRecord = new DBRecord();
				dbExporterRecord.SetColumnValue("exptx_num", p_strExptxNum);
				dbExporterRecord.SetColumnValue("exptx_type", p_strExptxType);
				dbExporterRecord.SetColumnValue("exptx_sub_org", p_strSubOrg);
				dbExporterRecord.SetColumnValue("ptnr_type", "PTNR_EXPORTER");
				dbExporterRecord.SetColumnValue("data_type", "PrintECCN");
						
				if (EntityManager.IsSubOrgEnabled(null, "ems_ptnr")) {
					dbExporterRecord.SetColumnValue("ptnr_sub_org", p_strSubOrg);
				}
				else {
					dbExporterRecord.SetColumnValue("ptnr_sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
				}
			
				m_Log.logDebug("Executing Sql: " + strSqlExporter, 15);
				m_Log.logDebug("With values: " + dbExporterRecord.toString(), 15);
				Vector vExpResultList = TradeSphere.runSelectSql(strSqlExporter, dbExporterRecord, p_Conn);
				
				
				if (vExpResultList!= null && vExpResultList.size() > 0) {
					dbExporterResult = (DBRecord) vExpResultList.elementAt(0);
					bExporterValue = (String) dbExporterResult.GetColumnValue("PrintECCN");
					if (bExporterValue != null && bExporterValue.equalsIgnoreCase("Y")) {
						m_Log.logDebug("PrintECCN is set to Y for Parnter Type: Exporter", 10);
						bExporterResult = true;
					}
				}
			} catch (Exception e) {
				m_Log.logError(e, 1);
				throw e;
			}
			//Return value depending on the result obtained.
			if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) 
					&& (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
	            return false;
			}else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && !bUltConsigneeResult){
	            return false;
	        }else if(!bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
	        	return false;
	        }else if(bExporterResult && (dbUltConsigneeResult == null || bUltConsigneeValue == null || bUltConsigneeValue.equals(""))){
	        	return true;
	        }else if((dbExporterResult == null || bExporterValue == null || bExporterValue.equals("")) && bUltConsigneeResult){
	        	return true;
	        }else if(!bExporterResult && !bUltConsigneeResult){
	        	return false;
	        }else if(bExporterResult && !bUltConsigneeResult){
	        	return false;
	        }else if(!bExporterResult && bUltConsigneeResult){
	        	return true;
	        }else if(bExporterResult && bUltConsigneeResult){
	        	return true;
	        }
			
			m_Log.logExit(methodName, 1);
			return false;


	}

	public static String getSubType(DBRecord aEmsExptx, EntityConnection p_aConnection) throws Exception{
		String sql = "Select exptx_sub_type from ems_exptx where exptx_num = :exptx_num and sub_org = :sub_org and exptx_type = :exptx_type";
		DBRecord aEmxExptxRec = new DBRecord("ems_exptx");
		String subType = "";
		aEmxExptxRec.SetColumnValue("exptx_num", aEmsExptx.GetColumnValue("exptx_num"));
		aEmxExptxRec.SetColumnValue("sub_org", aEmsExptx.GetColumnValue("sub_org"));
		aEmxExptxRec.SetColumnValue("exptx_type", aEmsExptx.GetColumnValue("exptx_type"));
		Vector aSubType = TradeSphere.runSelectSql(sql, aEmxExptxRec, p_aConnection);
		DBRecord dbResult = (DBRecord) aSubType.elementAt(0);
		if (dbResult.GetColumnValue("exptx_sub_type") != null) 
		{					
			subType = (String) dbResult.GetColumnValue("exptx_sub_type");
		}	
		return subType;		
	}
	
	public static String getTrxNum(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strItemNum, EntityConnection p_aConnection) throws Exception{
		String sql = "Select item_num, user_varchar_12 from ems_exptx_itm where exptx_num = :exptx_num and sub_org = :sub_org and exptx_type = :exptx_type and item_num = :item_num";
		String trxNum = "";
		DBRecord aEmsExptxItmRec = new DBRecord("ems_exptx_itm");
		aEmsExptxItmRec.SetColumnValue("exptx_num", p_strExptxNum);
		aEmsExptxItmRec.SetColumnValue("exptx_type", p_strExptxType);
		aEmsExptxItmRec.SetColumnValue("sub_org", p_strSubOrg);
		aEmsExptxItmRec.SetColumnValue("item_num", p_strItemNum);
		
		Vector aSubType = TradeSphere.runSelectSql(sql, aEmsExptxItmRec, p_aConnection);
		DBRecord dbResult = (DBRecord) aSubType.elementAt(0);
		if (dbResult.GetColumnValue("user_varchar_12") != null) 
		{					
			trxNum = (String) dbResult.GetColumnValue("user_varchar_12");
		}	
		return trxNum;		
	}
	
	public static boolean isBatteryIndForOptionsN2(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection p_aConnection) throws Exception{
		boolean bResult = false;
		String sql = "select count(*) as N2_COUNT from ems_exptx_itm_sub eis, ems_prod_data pd, ems_prod p "+ 
					 "where eis.exptx_num = :exptx_num "+ 
					 "and eis.exptx_type = :exptx_type "+
					 "and eis.sub_org = :sub_org "+
					 "and eis.prod_id = pd.prod_id "+
					 "and data_type = 'BatteryInd' and data_value in ('N1', 'N2', 'N3') and pd.sub_org = '100' "+
					 "and eis.prod_id = p.prod_id and p.sub_org = '100'  "+
					 "and item_num in ( select distinct eis.item_num  "+
					 "from ems_exptx_itm_sub eis, ems_exptx_itm ei, ems_prod p "+
					 "where eis.item_num = ei.item_num "+
					 "and eis.exptx_num = :exptx_num  "+
					 "and eis.exptx_type = :exptx_type  "+
					 "and eis.sub_org = :sub_org  "+
					 "and eis.exptx_num = ei.exptx_num "+
					 "and eis.exptx_type = ei.exptx_type "+
					 "and eis.sub_org = ei.sub_org "+
					 "and ei.prod_id = p.prod_id "+
					 "and UPPER(p.prod_type) in ( "+
					 "select client_type_value from ems_clienttype_value where  "+
					 "client_type_group = 'MOT_ECCN_ROLLUP' and client_type = 'ITEM_TYPES'))";
		
		DBRecord dbHdrRecord = new DBRecord();
		dbHdrRecord.SetColumnValue("exptx_num", p_strExptxNum);
		dbHdrRecord.SetColumnValue("exptx_type", p_strExptxType);
		dbHdrRecord.SetColumnValue("sub_org", p_strSubOrg);

		
		Vector aCountArray = TradeSphere.runSelectSql(sql, dbHdrRecord, p_aConnection);
		DBRecord dbResult = (DBRecord) aCountArray.elementAt(0);
		
		if (((Number)dbResult.GetColumnValue("N2_COUNT")).intValue() > 0) {
			m_Log.logDebug("N2_COUNT for BATTERY IND FOR OPTIONS IS : " + ((Number)dbResult.GetColumnValue("N2_COUNT")).intValue(), 10);
			bResult = true;
		}	
		m_Log.logDebug("Result for BATTERY IND FOR OPTIONS IS : " + bResult, 10);
		return bResult;		
	}
        

    public static Vector getCompleteNoteText(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection p_aConnection) throws Exception {
		String methodName = "getCompleteNoteText()";
		m_Log.logEntry(methodName, 1);

		Vector<String> noteTextList = new Vector<String>();
		String strNoteCode = "";
		String strNoteType="BATTERY_STATEMENT";
		boolean isBatteryIndForOptionsN2 = false;
		
		String strSql = "select distinct reference_num from ems_exptx_itm_ref where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and reference_type = 'BatteryInd' order by reference_num asc";
		DBRecord dbRecord = new DBRecord();
		
		dbRecord.SetColumnValue("exptx_num", p_strExptxNum);
		dbRecord.SetColumnValue("exptx_type", p_strExptxType);
		dbRecord.SetColumnValue("sub_org", p_strSubOrg);
		
		try {
			m_Log.logDebug("Executing Sql: " + strSql, 15);
                         			
			Vector vResultList = TradeSphere.runSelectSql(strSql, dbRecord, p_aConnection);

			DBRecord dbrResult;
			if (vResultList != null && vResultList.size() > 0) {
				
				for(int i=0;i<vResultList.size();i++){
					dbrResult = (DBRecord) vResultList.elementAt(i);
					
					if (dbrResult.GetColumnValue("reference_num") != null) {
						strNoteCode = (String) dbrResult.GetColumnValue("reference_num");
						String noteText = getNote(strNoteType, strNoteCode, p_aConnection);
						noteTextList.add(noteText);
					}
				}
				
				isBatteryIndForOptionsN2 = isBatteryIndForOptionsN2(p_strExptxNum, p_strExptxType, p_strSubOrg, p_aConnection);
				
				if(isBatteryIndForOptionsN2){
					strNoteCode = "N2";
					String noteText = getNote(strNoteType, strNoteCode, p_aConnection);
					if(!noteTextList.contains(noteText)){
						noteTextList.add(noteText);	
					}
					
				}
				
			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		}
		Collections.sort(noteTextList);
		
		m_Log.logExit(methodName, 1);
		return noteTextList;

	}
        
        public static boolean isPartnerIntermediateConsignee(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection p_aConnection) throws Exception{
        
    	return isPartnerAvailable(p_strExptxNum, p_strExptxType, p_strSubOrg, MotProperties.PARTNER_TYPE_PTNR_INTER_CONSIGNEE, p_aConnection);            
	}
	
	public static boolean isPartnerSellerOUAvailable(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection p_aConnection) throws Exception{
	    String p_strPtnrType =  MotProperties.PARTNER_TYPE_PTNR_SELLING_OU;
	        
	    if(getIntercoConsolIndicator(p_strExptxNum, p_strExptxType, p_strSubOrg, p_aConnection)){
	    	p_strPtnrType =  MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SELLING_OU;
	    }
	        
	    return isPartnerAvailable(p_strExptxNum, p_strExptxType, p_strSubOrg, p_strPtnrType, p_aConnection);            
	}
	
	private static boolean isPartnerAvailable(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strPtnrType, EntityConnection p_aConnection) throws Exception{
		boolean bResult = false;
		String sql = "select count(*) as PTNR_COUNT from ems_exptx_ptnr where exptx_num = :exptx_num " +
				"and exptx_type = :exptx_type and sub_org = :sub_org and ptnr_type = :ptnr_type";
	        
		DBRecord dbPtnrRecord = new DBRecord();
		dbPtnrRecord.SetColumnValue("exptx_num", p_strExptxNum);
		dbPtnrRecord.SetColumnValue("exptx_type", p_strExptxType);
		dbPtnrRecord.SetColumnValue("sub_org", p_strSubOrg);
		dbPtnrRecord.SetColumnValue("ptnr_type",p_strPtnrType);
	
		
		Vector aCountArray = TradeSphere.runSelectSql(sql, dbPtnrRecord, p_aConnection);
		DBRecord dbResult = (DBRecord) aCountArray.elementAt(0);
	        
		if (((Number)dbResult.GetColumnValue("PTNR_COUNT")).intValue() > 0) {
			m_Log.logDebug("PTNR_COUNT is available ", 10);
			bResult = true;
			
		}      
		m_Log.logDebug("PTNR_COUNT is not available", 10);
		return bResult;            
	}

    public static String getDataValue(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strDataType, EntityConnection p_Conn)throws Exception{

    	String strRollup = null;
    	
    	boolean intercoConsolIndicator = getIntercoConsolIndicator(p_strExptxNum, p_strExptxType, p_strSubOrg, p_Conn);
    	
    	String sql = "select data_value from ems_ptnr_data where data_type = :data_type and " +
    				"ptnr_id = (select ptnr_id from ems_exptx_ptnr where exptx_num = :exptx_num and exptx_type = :exptx_type " +
    				"and sub_org = :sub_org and ptnr_type = :ptnr_type) and ptnr_type = :ptnr_type and sub_org = '100'";
    		
    	DBRecord dbPtnrRecord = new DBRecord();
    	dbPtnrRecord.SetColumnValue("exptx_num", p_strExptxNum);
    	dbPtnrRecord.SetColumnValue("exptx_type", p_strExptxType);
    	dbPtnrRecord.SetColumnValue("sub_org", p_strSubOrg);
    	dbPtnrRecord.SetColumnValue("data_type", p_strDataType);
    	if(intercoConsolIndicator){
    		dbPtnrRecord.SetColumnValue("ptnr_type",MotProperties.PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO);
    	}else{
    		dbPtnrRecord.SetColumnValue("ptnr_type","PTNR_ULT_CONSIGNEE");	
    	}
    		
    	Vector vResultList = TradeSphere.runSelectSql(sql, dbPtnrRecord, p_Conn);

    	if (vResultList != null && vResultList.size() > 0){
    		DBRecord result = (DBRecord) vResultList.elementAt(0);
    		strRollup = (String) result.GetColumnValueConvertNull("data_value");
    		m_Log.logDebug("strRollup:  "+strRollup, 10);
    	}
    	
    	if (strRollup == null || strRollup.trim().equals("")){
    		strRollup = MotProperties.ROLLUP_PRINT_CI_FORMAT;
    	}
    	return strRollup;
    }
    

    public static double getSubitemCount(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strItemNum, EntityConnection p_Conn)throws Exception{

    	double subItemCount = 0;
    	
    	String sql = "select count(*) subitem_count from ems_exptx_itm_sub where exptx_num = :exptx_num  and exptx_type = :exptx_type and sub_org = :sub_org and item_num = :item_num";

    	DBRecord dbItmRecord = new DBRecord("ems_exptx_itm_sub");
    	dbItmRecord.SetColumnValue("exptx_num", p_strExptxNum);
    	dbItmRecord.SetColumnValue("exptx_type", p_strExptxType);
    	dbItmRecord.SetColumnValue("sub_org", p_strSubOrg);
    	dbItmRecord.SetColumnValue("item_num", p_strItemNum);
    	
    	Vector vResultList = TradeSphere.runSelectSql(sql, dbItmRecord, p_Conn);

    	if (vResultList != null && vResultList.size() > 0){
    		DBRecord result = (DBRecord) vResultList.elementAt(0);
    		subItemCount =  result.GetColumnValueDouble("subitem_count");
    	}
    	m_Log.logDebug("subItemCount:  "+subItemCount, 10);
    	return subItemCount;
    }

    public static boolean isEccnControlled(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, String p_strCtryCode, EntityConnection p_Conn)throws Exception{
    	
    	boolean isControlledEccn = false;

    	String sql = "select eccn_num from ems_exptx_itm_ctry where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org and ctry_code = :ctry_code";

		DBRecord dbItmRecord = new DBRecord("ems_exptx_itm_ctry");
    	dbItmRecord.SetColumnValue("exptx_num", p_strExptxNum);
    	dbItmRecord.SetColumnValue("exptx_type", p_strExptxType);
    	dbItmRecord.SetColumnValue("sub_org", p_strSubOrg);
    	dbItmRecord.SetColumnValue("ctry_code", p_strCtryCode);
    		
    	Vector vResultList = TradeSphere.runSelectSql(sql, dbItmRecord, p_Conn);

    	if (vResultList != null && vResultList.size() > 0){
    		for(int i=0;i<vResultList.size();i++){
    			DBRecord result = (DBRecord) vResultList.elementAt(i);
    			String Eccn_Num = (String) result.GetColumnValueConvertNull("eccn_num");
    			if(DBCache.elementExistsInCache("MOT_CUSTOM_CTRY_LGA", p_strCtryCode + Eccn_Num)){
    				isControlledEccn = true;
    				break;
    			}
    		}
    	}
    	m_Log.logDebug("isControlledEccn:  "+isControlledEccn, 10);
    	return isControlledEccn;
    }

    public static boolean isConsolidatedShipment(String p_strExptxNum, String p_strExptxType, String p_strSubOrg,EntityConnection p_Conn)throws Exception{
    	
    	boolean isConsolidatedShipment = false;
    	String sbConsolidatedSQL = "select user_varchar_11 from ems_exptx where exptx_num = :exptx_num and" +
				" exptx_type = :exptx_type and sub_org = :sub_org ";
		
	
		DBRecord dbRecord = new DBRecord();
		DBRecord dbResult = null;
	
		dbRecord.SetColumnValue("exptx_num", p_strExptxNum);
		dbRecord.SetColumnValue("exptx_type", p_strExptxType);
		dbRecord.SetColumnValue("sub_org", p_strSubOrg);
		
		Vector vResultList = TradeSphere.runSelectSql(sbConsolidatedSQL, dbRecord, p_Conn);
		
		if (vResultList != null && vResultList.size() > 0){
			dbResult = (DBRecord) vResultList.elementAt(0);
			if (dbResult.GetColumnValue("user_varchar_11")!= null &&  
					((String) dbResult.GetColumnValue("user_varchar_11")).equals("CONSOLIDATED")){
				m_Log.logDebug("is Consolidated Shipment: "+isConsolidatedShipment, 10);
				isConsolidatedShipment = true;
			}
		}
		return isConsolidatedShipment;
	}
	
	public static String getPartnerSellerOUNotes(String p_StrSellerPtnrId, String p_strShipToCtry, String p_StrNoteType,EntityConnection p_Conn)throws Exception{
    	String p_strNoteCode = null;
    	m_Log.logDebug("Getting Partner Seller OU Notes, Selling Partner ID:[" + p_StrSellerPtnrId + "], Ship To Country:[" + p_strShipToCtry + "], Note Type:["  +p_StrNoteType + "]", 10);
    	if (DBCache.elementExistsInCache("MOT_SELLER_OU_CACHE", p_StrSellerPtnrId  + ":" + p_strShipToCtry)) {
    		
    		p_strNoteCode = (String) DBCache.getCacheElementByColumn("MOT_SELLER_OU_CACHE", "note_code", p_StrSellerPtnrId  + ":" + p_strShipToCtry);
    		
    		m_Log.logDebug("Note code [" + p_strNoteCode + "] ", 10);
    		
    		return getNote(p_StrNoteType, p_strNoteCode, p_Conn);
    	}
    	return null;
    }
	
}
