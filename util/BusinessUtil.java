package com.mot.ts.util;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Vector;

import com.mot.ts.MotProperties;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.exportcompliance.ECUtils;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.partneradmin.PartnerTypeDescriptor;

/**
 * <pre>
 * 	Helper class used by various custom rules and contains common methods.
 *  
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    khw743	  05/16/2011   RFC:59063 interco consol changes, added method getItemExporterID() 
 *    bmwt63	  07/02/2012   RFC:60050 Added method isDomesticOrderOrTransaction()
 *    bmwt63	  07/02/2012   QC 11238 INTANGIBLE_FLG, Added method isIntangible() 
 *	  dvq634      17/02/2022   Q2OE-1011 DE2 Domestic Order License    
 * <pre>
 */

public class BusinessUtil {

	public static String getExporterCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getExporterCtry()";
		p_Log.logEntry(methodName, 4);
		return getPartnerCtry(MotProperties.PARTNER_TYPE_PTNR_EXPORTER, p_dbrItem, p_contEmsExptx, p_Log);

	}
	
             public static String getSecondaryExporterCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getSecondaryExporterCtry()";
		p_Log.logEntry(methodName, 4);
                           return getPartnerCtry("PTNR_SECONDARY_EXPORTER", p_dbrItem, p_contEmsExptx, p_Log);
            }

	private static String getPartnerCtry(String p_ptnrType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log)throws Exception {
		String strCtry = null;
		DBRecord dbrPtnr = getItemPartner(p_ptnrType, p_dbrItem, p_contEmsExptx, p_Log);

		if (dbrPtnr != null) {
			if (dbrPtnr.GetColumnValue("ctry_code") == null) {
				p_Log.logDebug("Partner country is null", 1);
			}
			else {
				strCtry = (String) dbrPtnr.GetColumnValue("ctry_code");
				p_Log.logDebug("Partner country: " + strCtry, 1);
			}
		}
		return strCtry;
	}


             //Phase2-ICW
	public static String getICWCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getICWCtry()";
		p_Log.logEntry(methodName, 4);
		return getPartnerCtry(MotProperties.PARTNER_TYPE_PTNR_ICW, p_dbrItem, p_contEmsExptx, p_Log);
	}

	private static String getPartnerId(String p_ptnrType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log)throws Exception {
		String strPtnr = null;
		DBRecord dbrPtnr = getItemPartner(p_ptnrType, p_dbrItem, p_contEmsExptx, p_Log);

		if (dbrPtnr != null) {
			if (dbrPtnr.GetColumnValue("ptnr_id") == null) {
				p_Log.logDebug("Partner ID is null", 1);
			}
			else {
				strPtnr = (String) dbrPtnr.GetColumnValue("ptnr_id");
				p_Log.logDebug("Partner ID: " + strPtnr, 1);
			}
		}
		return strPtnr;
	}

	public static String getICWPtnr(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getICWCtry()";
		p_Log.logEntry(methodName, 4);
		return getPartnerId(MotProperties.PARTNER_TYPE_PTNR_ICW, p_dbrItem, p_contEmsExptx, p_Log);
	}

	public static String getSecondaryExporterPtnr(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getICWCtry()";
		p_Log.logEntry(methodName, 4);
		return getPartnerId(MotProperties.PARTNER_TYPE_PTNR_SECONDARY_EXPORTER, p_dbrItem, p_contEmsExptx, p_Log);
	}
	//End Phase2


	public static boolean checkExporterCtry(String p_exporterCountry, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "checkExporterCtry()";
		p_Log.logEntry(methodName, 4);

		boolean isExporterCtry = false;

		String strPtnrType;
		Vector vPtnrList;
		DBRecord dbrExptxPtnr;


		p_Log.logDebug("Getting transaction partners:  ", 5);

		vPtnrList = (Vector) p_contEmsExptx.GetRecordsByTableName("ems_exptx_ptnr");

		if (vPtnrList != null) {
			for (int i = 0;  i< vPtnrList.size(); i++) {
				dbrExptxPtnr = (DBRecord) vPtnrList.get(i);
				strPtnrType = (String) dbrExptxPtnr.GetColumnValue("ptnr_type");

				if (strPtnrType.equals(MotProperties.PARTNER_TYPE_PTNR_EXPORTER)) {
					String strPtnrExportCountry = (String) dbrExptxPtnr.GetColumnValueConvertNull("ctry_code"); 
					if(strPtnrExportCountry.equalsIgnoreCase(p_exporterCountry)){
						isExporterCtry = true;
						break;
					}
				}

			}

		}

		p_Log.logExit(methodName, 4);
		return isExporterCtry;

	}
	
	public static String getUltimateConsigneeCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getUltimateConsigneeCtry()";
		p_Log.logEntry(methodName, 4);

		String strCtry = null;

		//Get ultimate consignee partner type
		PartnerTypeDescriptor ultConsPtnrTypeDesc;
		ultConsPtnrTypeDesc = ECUtils.getUltimateConsignee();

		p_Log.logDebug("Ultimate Con partner type: " + ultConsPtnrTypeDesc.partnerType, 4);

		DBRecord dbrUltimate = getItemPartner(ultConsPtnrTypeDesc.partnerType, p_dbrItem, p_contEmsExptx, p_Log);

		if (dbrUltimate != null) {
			if (dbrUltimate.GetColumnValue("ctry_code") == null) {
				p_Log.logDebug("Ultimate country is null", 1);
			}
			else {
				strCtry = (String) dbrUltimate.GetColumnValue("ctry_code");
				p_Log.logDebug("Ultimate country: " + strCtry, 1);
			}
		}

		p_Log.logExit(methodName, 4);
		return strCtry;

	}

    public static boolean isEccnValid(DBRecord p_dbrItem, DBRecord p_dbrItmCtry, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "isEccnValid()";
		p_Log.logEntry(methodName, 1);

		String strECCN = null;
		String strSubECCN = null;	
		String strCtryCode = null;
		String subEccnReq = null;
		
		p_Log.logDebug("Getting ECCN from: " + p_dbrItmCtry.GetKey(), 10);

		if (p_dbrItmCtry.GetColumnValue("eccn_num") != null) {
			strECCN = (String) p_dbrItmCtry.GetColumnValueConvertNull("eccn_num");
		}
		
		if (p_dbrItmCtry.GetColumnValue("sub_eccn_num") != null) {
			strSubECCN = (String) p_dbrItmCtry.GetColumnValueConvertNull("sub_eccn_num");
		}
		
		if (p_dbrItmCtry.GetColumnValue("ctry_code") != null) {
			strCtryCode = (String) p_dbrItmCtry.GetColumnValueConvertNull("ctry_code");
		}
		
		p_Log.logDebug("Validating Eccn numm [" + strECCN + "] sub Eccn [" + strSubECCN + "] for item: " + p_dbrItmCtry.GetKey(), 5);

		String strValidateECCNSQL = "SELECT * FROM ems_ctry_eccn WHERE ctry_code = :ctry_code and eccn_num = :eccn_num";
		
		DBRecord dbrEccn = new DBRecord();
		dbrEccn.SetColumnValue("ctry_code", strCtryCode);
		dbrEccn.SetColumnValue("eccn_num", strECCN);
		
		Vector vEccnResult = TradeSphere.runSelectSql(strValidateECCNSQL, dbrEccn, p_eConnection);
		if(vEccnResult == null || vEccnResult.size() == 0){
			p_Log.logDebug("vEccnResult.size()" + vEccnResult.size(), 5);
			return false;
		}

		DBRecord dbrEccnResult = (DBRecord) vEccnResult.elementAt(0);
		subEccnReq = (String) dbrEccnResult.GetColumnValueConvertNull("sub_eccn_req_flg");

		if(subEccnReq!=null){
			p_Log.logDebug("subEccnReq" + subEccnReq, 5);
		}
		StringBuffer strSql = new StringBuffer("");
		
		if(strSubECCN==null || strSubECCN.equals("") || (subEccnReq==null || !(subEccnReq.equals("Y")))){
			strSql.append("SELECT COUNT(*) COUNT FROM ems_ctry_eccn WHERE ctry_code = :ctry_code and eccn_num = :eccn_num");
		}else if (strSubECCN!=null && strECCN!=null && subEccnReq!=null && subEccnReq.equals("Y")){
			strSql.append("SELECT COUNT(*) COUNT FROM ems_ctry_seccn WHERE ctry_code = :ctry_code and sub_eccn_num = :sub_eccn_num and eccn_num = :eccn_num");
		}else{
			return false;
		}
		
		p_Log.logDebug("Sql to Validate Eccn and Subeccn for item: " + strSql, 1);
		DBRecord dbr = new DBRecord();
		dbr.SetColumnValue("ctry_code", strCtryCode);
		dbr.SetColumnValue("eccn_num", strECCN);
		if(strSubECCN!=null && !(strSubECCN.equals(""))){
			dbr.SetColumnValue("sub_eccn_num", strSubECCN);
		}

		p_Log.logDebug("With Values: " + dbr.toString(), 1);
		
		Vector vResult = TradeSphere.runSelectSql(strSql.toString(), dbr, p_eConnection);

		DBRecord dbrResult = (DBRecord) vResult.elementAt(0);
		
		int iResult = ((Number)dbrResult.GetColumnValue("count")).intValue();
		
		p_Log.logDebug("Count returned from sql: " + iResult, 1);
		
		p_Log.logExit(methodName, 1);
		
		if (iResult == 0){
			return false;
		}
		
		return true;

	}

	public static String getUltimateConsigneePtnrId(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getUltimateConsigneePtnrId()";
		p_Log.logEntry(methodName, 4);

		String strPtnrId = null;

		//Get ultimate consignee partner type
		PartnerTypeDescriptor ultConsPtnrTypeDesc;
		ultConsPtnrTypeDesc = ECUtils.getUltimateConsignee();

		p_Log.logDebug("Ultimate Con partner type: " + ultConsPtnrTypeDesc.partnerType, 4);

		DBRecord dbrUltimate = getItemPartner(ultConsPtnrTypeDesc.partnerType, p_dbrItem, p_contEmsExptx, p_Log);

		if (dbrUltimate != null) {
			if (dbrUltimate.GetColumnValue("ptnr_id") == null) {
				p_Log.logDebug("Ultimate Partner Id is null", 1);
			}
			else {
				strPtnrId = (String) dbrUltimate.GetColumnValue("ptnr_id");
				p_Log.logDebug("Ultimate Partner Id: " + strPtnrId, 1);
			}
		}

		p_Log.logExit(methodName, 4);
		return strPtnrId;

	}
	
	public static DBRecord getUltimateConsignee(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getUltimateConsignee()";
		p_Log.logEntry(methodName, 4);

		//Get ultimate consignee partner type
		PartnerTypeDescriptor ultConsPtnrTypeDesc;
		ultConsPtnrTypeDesc = ECUtils.getUltimateConsignee();

		p_Log.logDebug("Ultimate Con partner type: " + ultConsPtnrTypeDesc.partnerType, 4);

		DBRecord dbrUltimate = getItemPartner(ultConsPtnrTypeDesc.partnerType, p_dbrItem, p_contEmsExptx, p_Log);

		p_Log.logExit(methodName, 4);
		return dbrUltimate;

	}

	public static DBRecord getItemPartner(String p_strPtnrType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getItemPartner()";
		p_Log.logEntry(methodName, 5);

		String strPtnrType;
		String strPtnrLnkId;
		String strPtnrId = null;
		Vector vPtnrLnkList;
		DBRecord dbrExptxPtnrLnk;
		DBRecord dbrExptxPtnr;

		p_Log.logDebug("Getting Item partner [" + p_strPtnrType + "] for item: " + p_dbrItem.GetKey().toString(), 5);

		vPtnrLnkList = (Vector) p_contEmsExptx.GetRecordsByTableName("ems_exptx_ptnr_lnk");

		if (vPtnrLnkList != null && vPtnrLnkList.size() > 0) {
			for (int i = 0;  i< vPtnrLnkList.size(); i++) {
				dbrExptxPtnrLnk = (DBRecord) vPtnrLnkList.get(i);
				strPtnrType = (String) dbrExptxPtnrLnk.GetColumnValue("ptnr_type");

				p_Log.logDebug("Got ptnr lnk record: " + dbrExptxPtnrLnk.toString(), 20);

				if (strPtnrType.equals(p_strPtnrType)) {
					if (dbrExptxPtnrLnk.GetColumnValue("ptnr_lnk_id") != null) { 
						strPtnrLnkId = (String) dbrExptxPtnrLnk.GetColumnValue("ptnr_lnk_id");
						p_Log.logDebug("Ptnr Type [" + strPtnrType + "] exists with Ptnr Link Id: " + strPtnrLnkId, 5);

						if (strPtnrLnkId.equals(p_dbrItem.GetColumnValue("item_num"))) {
							strPtnrId = (String) dbrExptxPtnrLnk.GetColumnValue("ptnr_id");
							p_Log.logDebug("Item [" + p_dbrItem.GetColumnValue("item_num") + "] Ptnr Type [" + strPtnrType + "] exists with Ptnr Id: " + strPtnrId, 5);

							break;
						}
					}

				}

			}
		}

		if (strPtnrId == null) {
			//Partner and Item are not linked, get the ptnr directly from ems_exptx_ptnr
			dbrExptxPtnr = getTransactionPartner(p_strPtnrType, p_contEmsExptx, p_Log);
		}
		else {
			//Found the partner through partner link, just get the ptnr record from ems_exptx_ptnr using the ptnr_id
			p_Log.logDebug("Got ptnr lnk ptnr_id: " + strPtnrId, 5);
			dbrExptxPtnr = getTransactionPartnerUsingId(p_strPtnrType, strPtnrId, p_contEmsExptx, p_Log);
		}

		p_Log.logExit(methodName, 5);
		return dbrExptxPtnr;

	}
    
    public static DBRecord getExporterPartner(String p_strPtnrType, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getExporterPartner()";
		p_Log.logEntry(methodName, 5);

		
		return getTransactionPartner(p_strPtnrType, p_contEmsExptx, p_Log);
	}

	private static DBRecord getTransactionPartner(String p_strPtnrType, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getTransactionPartner()";
		p_Log.logEntry(methodName, 5);

		String strPtnrType;
		Vector vPtnrList;
		DBRecord dbrExptxPtnr;
		DBRecord dbrFoundPtnr = null;


		p_Log.logDebug("Getting transaction ptnr type:  " + p_strPtnrType, 5);

		vPtnrList = (Vector) p_contEmsExptx.GetRecordsByTableName("ems_exptx_ptnr");

		if (vPtnrList != null) {
			for (int i = 0;  i< vPtnrList.size(); i++) {
				dbrExptxPtnr = (DBRecord) vPtnrList.get(i);
				strPtnrType = (String) dbrExptxPtnr.GetColumnValue("ptnr_type");

				if (strPtnrType.equals(p_strPtnrType)) {
					dbrFoundPtnr = dbrExptxPtnr;
					break;
				}

			}

		}
		p_Log.logExit(methodName, 5);
		return dbrFoundPtnr;
	}

	private static DBRecord getTransactionPartnerUsingId(String p_strPtnrType, String p_strPtnrId, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getTransactionPartnerUsingId()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrFoundPtnr = null;
		DBRecordKey dbrkTxnPtnr = new DBRecordKey("ems_exptx_ptnr");

		p_Log.logDebug("Getting transaction ptnr type [" + p_strPtnrType + "] and ptnr_id: " + p_strPtnrId, 5);

		dbrkTxnPtnr.SetColumnValue("exptx_type", p_contEmsExptx.GetKey().GetColumnValue("exptx_type"));
		dbrkTxnPtnr.SetColumnValue("exptx_num", p_contEmsExptx.GetKey().GetColumnValue("exptx_num"));
		dbrkTxnPtnr.SetColumnValue("sub_org", p_contEmsExptx.GetKey().GetColumnValue("sub_org"));
		dbrkTxnPtnr.SetColumnValue("ptnr_type", p_strPtnrType);
		dbrkTxnPtnr.SetColumnValue("ptnr_id", p_strPtnrId);

		dbrFoundPtnr = p_contEmsExptx.FindRecord(dbrkTxnPtnr);

		if (dbrFoundPtnr == null) p_Log.logDebug("Couldn't find transaction ptnr type [" + p_strPtnrType + "] and ptnr_id: " + p_strPtnrId, 5);
		else p_Log.logDebug("Found transaction ptnr: " + dbrFoundPtnr.GetKey().toString(), 10);

		p_Log.logExit(methodName, 5);
		return dbrFoundPtnr;

	}

	public static DBRecord getTransactionPartnerExpCtl(DBRecord p_dbrExptxPtnr, String p_strExpCtlCode, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getTransactionPartnerUsingId()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrFoundPtnr = null;
		DBRecordKey dbrkTxnPtnrExp = new DBRecordKey("ems_exptx_ptnr_exp");

		p_Log.logDebug("Getting export control [" + p_strExpCtlCode + "] for ptnr: " + p_dbrExptxPtnr.GetKey().toString(), 5);

		dbrkTxnPtnrExp.SetColumnValue("exptx_type", p_dbrExptxPtnr.GetColumnValue("exptx_type"));
		dbrkTxnPtnrExp.SetColumnValue("exptx_num", p_dbrExptxPtnr.GetColumnValue("exptx_num"));
		dbrkTxnPtnrExp.SetColumnValue("sub_org", p_dbrExptxPtnr.GetColumnValue("sub_org"));
		dbrkTxnPtnrExp.SetColumnValue("ptnr_type", p_dbrExptxPtnr.GetColumnValue("ptnr_type"));
		dbrkTxnPtnrExp.SetColumnValue("ptnr_id", p_dbrExptxPtnr.GetColumnValue("ptnr_id"));
		dbrkTxnPtnrExp.SetColumnValue("ctl_code", p_strExpCtlCode);

		p_Log.logDebug("Looking for record: " + dbrkTxnPtnrExp.toString(), 20);

		dbrFoundPtnr = p_contEmsExptx.FindRecord(dbrkTxnPtnrExp);

		if (dbrFoundPtnr == null) p_Log.logDebug("Couldn't find exp control [" + p_strExpCtlCode + "] for ptnr: " + p_dbrExptxPtnr.GetKey().toString(), 5);
		else {
			p_Log.logDebug("Found exp control [" + p_strExpCtlCode + "] for ptnr: " + p_dbrExptxPtnr.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 5);
		return dbrFoundPtnr;

	}

	public static DBRecord getItemCountryRecord(DBRecord p_dbrItem, String p_strCtryCode, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getItemCountryRecord()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrFoundItemCtry = null;
		DBRecordKey dbrkItmCtry = new DBRecordKey("ems_exptx_itm_ctry");

		p_Log.logDebug("Getting country record [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 5);

		dbrkItmCtry.SetColumnValue("exptx_type", p_dbrItem.GetColumnValue("exptx_type"));
		dbrkItmCtry.SetColumnValue("exptx_num", p_dbrItem.GetColumnValue("exptx_num"));
		dbrkItmCtry.SetColumnValue("sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbrkItmCtry.SetColumnValue("item_num", p_dbrItem.GetColumnValue("item_num"));
		dbrkItmCtry.SetColumnValue("ctry_code", p_strCtryCode);

		p_Log.logDebug("Looking for record: " + dbrkItmCtry.toString(), 20);

		dbrFoundItemCtry = p_contEmsExptx.FindRecord(dbrkItmCtry);

		if (dbrFoundItemCtry == null) p_Log.logDebug("Couldn't find item ctry [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 5);
		else {
			p_Log.logDebug("Found item ctry [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 5);
		return dbrFoundItemCtry;

	}

	public static DBRecord getItemCountryLicDecRecord(DBRecord p_dbrItem, String p_strCtryCode, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getItemCountryRecord()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrFoundItemLD = null;
		DBRecordKey dbrkItmLD = new DBRecordKey("ems_exptx_itm_ld");

		p_Log.logDebug("Getting ld record for ctry [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 5);

		dbrkItmLD.SetColumnValue("exptx_type", p_dbrItem.GetColumnValue("exptx_type"));
		dbrkItmLD.SetColumnValue("exptx_num", p_dbrItem.GetColumnValue("exptx_num"));
		dbrkItmLD.SetColumnValue("sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbrkItmLD.SetColumnValue("item_num", p_dbrItem.GetColumnValue("item_num"));
		dbrkItmLD.SetColumnValue("ctry_code", p_strCtryCode);
		dbrkItmLD.SetColumnValue("lic_category", "LICENSE");

		p_Log.logDebug("Looking for record: " + dbrkItmLD.toString(), 20);

		dbrFoundItemLD = p_contEmsExptx.FindRecord(dbrkItmLD);

		if (dbrFoundItemLD == null) p_Log.logDebug("Couldn't find item ld [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 5);
		else {
			p_Log.logDebug("Found item ld [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 5);
		return dbrFoundItemLD;

	}

	public static void createItemLDRecord(DBRecord p_dbrItem, String p_strCtryCode, String strLicDec, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "createItemLDRecord()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrItmLD = new DBRecord("ems_exptx_itm_ld");

		p_Log.logDebug("Creating ld record for ctry [" + p_strCtryCode + "] for item: " + p_dbrItem.GetKey().toString(), 5);

		dbrItmLD.SetColumnValue("exptx_num", p_dbrItem.GetColumnValue("exptx_num"));
		dbrItmLD.SetColumnValue("exptx_type", p_dbrItem.GetColumnValue("exptx_type"));
		dbrItmLD.SetColumnValue("sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbrItmLD.SetColumnValue("item_num", p_dbrItem.GetColumnValue("item_num"));
		dbrItmLD.SetColumnValue("ctry_code", p_strCtryCode);
		dbrItmLD.SetColumnValue("lic_category", "LICENSE");
		dbrItmLD.SetColumnValue("sys_lic_reqd_ind", strLicDec);
		dbrItmLD.SetColumnValue("final_lic_reqd_ind", strLicDec);
		dbrItmLD.SetColumnValue("created_by", "EXPORT_DETERMINATION");
		dbrItmLD.SetColumnValue("created_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));
		dbrItmLD.SetColumnValue("last_modified_by", "EXPORT_DETERMINATION");
		dbrItmLD.SetColumnValue("last_modified_date", new Timestamp(Calendar.getInstance().getTimeInMillis()));

		p_Log.logDebug("Inserting item LD record: " + dbrItmLD.toString(), 30);
		DBRecord dbrFoundItemLD = p_contEmsExptx.FindRecord(dbrItmLD.GetKey());
		if(dbrFoundItemLD ==null){
			p_contEmsExptx.InsertRecord(dbrItmLD);
		}
		p_Log.logExit(methodName, 5);

	}

	public static boolean childRecordExists(String p_strChildTableName, DBRecord p_dbrParent, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "childRecordExists()";
		p_Log.logEntry(methodName, 2);

		Vector vChildList;
		boolean bChildExists;

		p_Log.logDebug("Looking for records in [" + p_strChildTableName + "] for Parent: " + p_dbrParent.GetKey(), 5);

		vChildList = p_contEmsExptx.GetChildRecords(p_dbrParent.GetKey(), p_strChildTableName);

		if (vChildList != null && vChildList.size() > 0) {
			bChildExists = true;
			p_Log.logDebug("Child records in [" + p_strChildTableName + "] exists for Parent: " + p_dbrParent.GetKey(), 3);
		}
		else {
			bChildExists = false;
			p_Log.logDebug("Child records in [" + p_strChildTableName + "] doesn't exist for Parent: " + p_dbrParent.GetKey(), 3);
		}

		p_Log.logExit(methodName, 2);

		return bChildExists;

	}

	public static String getItemRefNum(String p_strRefType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getItemRefNum()";
		p_Log.logEntry(methodName, 2);

		DBRecord dbrItemRef;
		String strRefType = null;
		String strRefNum = null;

		p_Log.logDebug("Looking for item ref [" + p_strRefType + "] for Item: " + p_dbrItem.GetKey(), 5);

		dbrItemRef = getItemRef(p_strRefType, p_dbrItem, p_contEmsExptx, p_Log);

		if (dbrItemRef != null) {
			if (dbrItemRef.GetColumnValue("reference_num") != null) { 
				strRefNum = (String) dbrItemRef.GetColumnValue("reference_num");
				p_Log.logDebug("Item ref [" + strRefType + "] exists with Ref num value " + strRefNum, 5);
			}


		}
		p_Log.logExit(methodName, 2);

		return strRefNum;

	}

	public static DBRecord getItemRef(String p_strRefType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getItemRef()";
		p_Log.logEntry(methodName, 2);

		Vector vItemRefList;
		DBRecord dbrItemRef = null;
		DBRecord dbrItemRefFound = null;
		String strRefType = null;

		p_Log.logDebug("Looking for item ref [" + p_strRefType + "] for Item: " + p_dbrItem.GetKey(), 5);

		vItemRefList = p_contEmsExptx.GetChildRecords(p_dbrItem.GetKey(), "ems_exptx_itm_ref");

		if (vItemRefList != null) {
			for (int i = 0;  i< vItemRefList.size(); i++) {
				dbrItemRef = (DBRecord) vItemRefList.get(i);

				if (dbrItemRef.GetColumnValue("reference_type") != null) {
					strRefType = (String) dbrItemRef.GetColumnValue("reference_type");

					if (strRefType.equals(p_strRefType)) {
						p_Log.logDebug("Item ref [" + strRefType + "] exists for item: " + p_dbrItem.GetKey(), 5);
						dbrItemRefFound = dbrItemRef;
						break;
					}
				}
			}

		}
		p_Log.logExit(methodName, 2);

		return dbrItemRefFound;

	}

	public static DBRecord getClientTypeValue(String p_strGroup, String p_strType, String p_strValue, EntityConnection p_eCon, LogUtil p_Log) throws Exception {
		String methodName = "getClientTypeValue()";
		p_Log.logEntry(methodName, 1);

		DBRecord dbrCltTypValue;

		DBRecordKey dbrkClientTypeKey = new DBRecordKey("ems_clienttype_value");
		dbrkClientTypeKey.SetColumnValue("client_type_group", p_strGroup);
		dbrkClientTypeKey.SetColumnValue("client_type", p_strType);
		dbrkClientTypeKey.SetColumnValue("client_type_value", p_strValue);
		dbrkClientTypeKey.SetColumnValue("sub_org", "100");

		p_Log.logDebug("Looking for client type value: " + dbrkClientTypeKey.GetKey().toString(), 1);

		dbrCltTypValue = DBRecord.Retrieve(dbrkClientTypeKey, p_eCon);

		p_Log.logExit(methodName, 1);
		return dbrCltTypValue;

	}

	public static boolean didRuleFail(String p_strRuleName, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "didRuleFail()";
		p_Log.logEntry(methodName, 2);

		Vector vRexList;
		DBRecord dbrRex;
		String strRuleName = null;
		String strRuleStatus = null;

		boolean bResult = false;

		p_Log.logDebug("Looking for rule:" + p_strRuleName, 5);

		vRexList = p_contEmsExptx.GetRecordsByTableName("ems_exptx_rex");

		if (vRexList != null) {
			for (int i = 0;  i< vRexList.size(); i++) {
				dbrRex = (DBRecord) vRexList.get(i);

				if (dbrRex.GetColumnValue("display_rule_name") != null) {
					strRuleName = (String) dbrRex.GetColumnValue("display_rule_name");

					if (strRuleName.equals(p_strRuleName)) {
						p_Log.logDebug("Rule exists: " + strRuleName, 15);
						if (dbrRex.GetColumnValue("rule_status") != null) {
							strRuleStatus = (String) dbrRex.GetColumnValue("rule_status");
							p_Log.logDebug("Rule [" + strRuleName + "] exists with a status: " + strRuleStatus, 5);
							if (strRuleStatus.equals("FAIL")) {
								bResult = true;
							}
						}
						break;
					}
				}
			}

		}
		p_Log.logExit(methodName, 2);

		return bResult;

	}

	public static boolean isNullZeroSpace(Object p_Object, LogUtil p_Log) {
		String methodName = "isNullZeroSpace()";
		p_Log.logEntry(methodName, 30);

		boolean bResult = false;

		if(p_Object == null) {
			p_Log.logDebug("Incoming value is null", 35);
			bResult = true;
		}
		else if (p_Object instanceof String){
			if (((String)p_Object).trim().length() == 0) {
				bResult = true; 
			}
		}
		else if (p_Object instanceof Double){
			if (((Double)p_Object).doubleValue() == 0) {
				p_Log.logDebug("Incoming value is zero", 35);
				bResult = true; 
			}
		}

		p_Log.logExit(methodName, 30);
		return bResult;

	}

	public static double getNextId(DBRecord dbrParent, String p_strChildTable, String p_strColumnName, EntityContainer p_eContainer, LogUtil p_Log) throws Exception {
		String methodName = "getNextId()";
		p_Log.logEntry(methodName, 30);

		double dNextId = 1;
		DBRecord dbrTable = null;
		Double doMaxId = new Double(0);

		try {
			Vector vDBRecords = p_eContainer.GetChildRecords(dbrParent.GetKey(), p_strChildTable);
			if (vDBRecords != null) {
				for (int i = 0; i < vDBRecords.size(); i++) {
					dbrTable = (DBRecord)vDBRecords.elementAt(i);
					Double doTmpId = (Double)dbrTable.GetColumnValue(p_strColumnName);
					if (doMaxId.doubleValue() < doTmpId.doubleValue()) {
						doMaxId = doTmpId;
					}
				}
				dNextId = doMaxId.doubleValue() + 1;
			}
		}
		catch (Exception e) {
			throw e;
		}

		return dNextId;    

	}

	public static DBRecord getMatchingOrderItemForThisDeliveryItem(DBRecord p_dbrItem, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingOrderItemForThisDeliveryItem()";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrOrderItm = null;

		p_Log.logDebug("Looking for an Order item for this delivery Item: " + p_dbrItem.toString(), 80);
		String user_varchar_9 = (String)p_dbrItem.GetColumnValue("user_varchar_9");
		StringBuffer strOrderSql = new StringBuffer("SELECT ems_exptx_itm.exptx_num, ems_exptx_itm.exptx_type, ems_exptx_itm.sub_org, ems_exptx_itm.item_num, ems_exptx_itm.prod_id, ems_exptx_itm.qty_ord ");
		strOrderSql.append("FROM ems_exptx, ems_exptx_itm ");
		strOrderSql.append("WHERE ems_exptx.exptx_num = ems_exptx_itm.exptx_num ");
		strOrderSql.append("AND ems_exptx.exptx_type = ems_exptx_itm.exptx_type ");
		strOrderSql.append("AND ems_exptx.sub_org = ems_exptx_itm.sub_org ");
		strOrderSql.append("AND ems_exptx.exptx_num = :delivery_user_varchar_10 ");
		strOrderSql.append("AND ems_exptx.sub_org = :delivery_sub_org ");
		strOrderSql.append("AND ems_exptx.exptx_type = 'EXPTX_ORDER' ");
		strOrderSql.append("AND ems_exptx.exptx_sub_type = 'ORDER' AND ");
		
		if(user_varchar_9!=null && user_varchar_9.contains(".")){
			strOrderSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'.')-1) = SUBSTR(:delivery_user_varchar_9,0,INSTR(:delivery_user_varchar_9,'.')-1)");
		}else if(user_varchar_9!=null && user_varchar_9.contains("_")){
			strOrderSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'_')-1) = SUBSTR(:delivery_user_varchar_9,0,INSTR(:delivery_user_varchar_9,'_')-1)");
		}else if(user_varchar_9!=null && user_varchar_9.contains("-")){
			strOrderSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'-')-1) = SUBSTR(:delivery_user_varchar_9,0,INSTR(:delivery_user_varchar_9,'-')-1)");
		}else{
			strOrderSql.append("ems_exptx_itm.user_varchar_9 = :delivery_user_varchar_9");
		}

		DBRecord dbrInput = new DBRecord();
		dbrInput.SetColumnValue("delivery_sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbrInput.SetColumnValue("delivery_user_varchar_10", p_dbrItem.GetColumnValue("user_varchar_10"));
		dbrInput.SetColumnValue("delivery_user_varchar_9", p_dbrItem.GetColumnValue("user_varchar_9"));
		
		p_Log.logDebug("Executing sql: " + strOrderSql, 1);
		p_Log.logDebug("With input: " + dbrInput.toString(), 1);

		Vector vOrderList = TradeSphere.runSelectSql(strOrderSql.toString(), dbrInput, p_eConnection);

		if (vOrderList == null || vOrderList.size() == 0) {
			p_Log.logDebug("Couldn't find an Order item for this delivery item: " + p_dbrItem.GetKey().toString(), 10);
		}
		else {
			dbrOrderItm = (DBRecord) vOrderList.elementAt(0);
			dbrOrderItm.SetTableName("ems_exptx_itm");
			p_Log.logDebug("Found an Order item: " + dbrOrderItm.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 4);
		return dbrOrderItm;

	}
	
	public static DBRecord getMatchingDeliveryOrOrderItemForThisShipmentItem(DBRecord p_dbrItem, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingDeliveryOrOrderItemForThisShipmentItem()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrMatchingItm = null;
		
		//For shipments, check item_UV11(delivery ref num). 
		//If it is not null then look for a matching delivery item. If it is null then look for a matching order item

		if (p_dbrItem.GetColumnValue("user_varchar_11") != null) {
			p_Log.logDebug("UV11 is not null, Will look for a matching Delivery item for shipment item: " + p_dbrItem.GetKey().toString(), 30);
			dbrMatchingItm = getMatchingDeliveryItemForThisShipmentItem(p_dbrItem, p_eConnection, p_Log);
		}
		else {
			p_Log.logDebug("UV11 is null, Will look for a matching Order item for shipment item: " + p_dbrItem.GetKey().toString(), 30);
			dbrMatchingItm = getMatchingOrderItemForThisShipmentItem(p_dbrItem, p_eConnection, p_Log);
		}

		p_Log.logExit(methodName, 5);
		return dbrMatchingItm;

	}
	
	public static DBRecord getMatchingDeliveryItemForThisShipmentItem(DBRecord p_dbrItem, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingDeliveryItemForThisShipmentItem()";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrDeliveryItm = null;

		p_Log.logDebug("Looking for a Delivery item for this shipment Item: " + p_dbrItem.toString(), 80);
		String user_varchar_9 = (String)p_dbrItem.GetColumnValue("user_varchar_9");
		StringBuffer strDeliverSql = new StringBuffer("SELECT ems_exptx_itm.exptx_num, ems_exptx_itm.exptx_type, ems_exptx_itm.sub_org, ems_exptx_itm.item_num, ems_exptx_itm.prod_id, ems_exptx_itm.qty_ord ");
					 strDeliverSql.append("FROM ems_exptx, ems_exptx_itm ");
					 strDeliverSql.append("WHERE ems_exptx.exptx_num = ems_exptx_itm.exptx_num ");
					 strDeliverSql.append("AND ems_exptx.exptx_type = ems_exptx_itm.exptx_type ");
					 strDeliverSql.append("AND ems_exptx.sub_org = ems_exptx_itm.sub_org ");
					 strDeliverSql.append("AND ems_exptx.exptx_num = :shipment_user_varchar_11 ");
					 strDeliverSql.append("AND ems_exptx.sub_org = :shipment_sub_org ");
					 strDeliverSql.append("AND ems_exptx.exptx_type = 'EXPTX_ORDER' ");
					 strDeliverSql.append("AND ems_exptx.exptx_sub_type = 'DELIVERY' ");
					 strDeliverSql.append("AND ems_exptx_itm.user_varchar_10 = :shipment_user_varchar_10 AND ");
				if(user_varchar_9!=null && user_varchar_9.contains(".")){
					 strDeliverSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'.')-1) = SUBSTR(:shipment_user_varchar_9,0,INSTR(:shipment_user_varchar_9,'.')-1)");
				}else if(user_varchar_9!=null && user_varchar_9.contains("_")){
					 strDeliverSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'_')-1) = SUBSTR(:shipment_user_varchar_9,0,INSTR(:shipment_user_varchar_9,'_')-1)");
				}else if(user_varchar_9!=null && user_varchar_9.contains("-")){
					 strDeliverSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'-')-1) = SUBSTR(:shipment_user_varchar_9,0,INSTR(:shipment_user_varchar_9,'-')-1)");
				}else{
					strDeliverSql.append("ems_exptx_itm.user_varchar_9 = :shipment_user_varchar_9");
				}

		DBRecord dbrInput = new DBRecord();
		dbrInput.SetColumnValue("shipment_sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbrInput.SetColumnValue("shipment_user_varchar_11", p_dbrItem.GetColumnValue("user_varchar_11"));
		dbrInput.SetColumnValue("shipment_user_varchar_10", p_dbrItem.GetColumnValue("user_varchar_10"));
		dbrInput.SetColumnValue("shipment_user_varchar_9", p_dbrItem.GetColumnValue("user_varchar_9"));

		p_Log.logDebug("Executing sql: " + strDeliverSql, 1);
		p_Log.logDebug("With input: " + dbrInput.toString(), 1);
		
		Vector vDeliveryList = TradeSphere.runSelectSql(strDeliverSql.toString(), dbrInput, p_eConnection);

		if (vDeliveryList == null || vDeliveryList.size() == 0) {
			p_Log.logDebug("Couldn't find a delivery item for this shipment item: " + p_dbrItem.GetKey().toString(), 10);
		}
		else {
			dbrDeliveryItm = (DBRecord) vDeliveryList.elementAt(0);
			dbrDeliveryItm.SetTableName("ems_exptx_itm");
			p_Log.logDebug("Found a delivery item: " + dbrDeliveryItm.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 4);
		return dbrDeliveryItm;

	}
	
	public static DBRecord getMatchingOrderItemForThisShipmentItem(DBRecord p_dbrItem, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingOrderItemForThisShipmentItem()";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrOrderItm = null;
		String user_varchar_9 = (String)p_dbrItem.GetColumnValue("user_varchar_9");
		p_Log.logDebug("Looking for an Order item for this shipment Item: " + p_dbrItem.toString(), 80);
		StringBuffer strOrderSql = new StringBuffer("SELECT ems_exptx_itm.exptx_num, ems_exptx_itm.exptx_type, ems_exptx_itm.sub_org, ems_exptx_itm.item_num, ems_exptx_itm.prod_id, ems_exptx_itm.qty_ord ");
					strOrderSql.append("FROM ems_exptx, ems_exptx_itm ");
					strOrderSql.append("WHERE ems_exptx.exptx_num = ems_exptx_itm.exptx_num ");
					strOrderSql.append("AND ems_exptx.exptx_type = ems_exptx_itm.exptx_type ");
					strOrderSql.append("AND ems_exptx.sub_org = ems_exptx_itm.sub_org ");
					strOrderSql.append("AND ems_exptx.exptx_num = :shipment_user_varchar_10 ");
					strOrderSql.append("AND ems_exptx.sub_org = :shipment_sub_org ");
					strOrderSql.append("AND ems_exptx.exptx_type = 'EXPTX_ORDER' ");
					strOrderSql.append("AND ems_exptx.exptx_sub_type = 'ORDER' AND ");
				if(user_varchar_9!=null && user_varchar_9.contains(".")){
					strOrderSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'.')-1) = SUBSTR(:shipment_user_varchar_9,0,INSTR(:shipment_user_varchar_9,'.')-1)");
				}else if(user_varchar_9!=null && user_varchar_9.contains("_")){
					strOrderSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'_')-1) = SUBSTR(:shipment_user_varchar_9,0,INSTR(:shipment_user_varchar_9,'_')-1)");
				}else if(user_varchar_9!=null && user_varchar_9.contains("-")){
					strOrderSql.append("SUBSTR(ems_exptx_itm.user_varchar_9,0,INSTR(ems_exptx_itm.user_varchar_9,'-')-1) = SUBSTR(:shipment_user_varchar_9,0,INSTR(:shipment_user_varchar_9,'-')-1)");
				}else{
					strOrderSql.append("ems_exptx_itm.user_varchar_9 = :shipment_user_varchar_9");
				}

		DBRecord dbrInput = new DBRecord();
		dbrInput.SetColumnValue("shipment_sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbrInput.SetColumnValue("shipment_user_varchar_10", p_dbrItem.GetColumnValue("user_varchar_10"));
		dbrInput.SetColumnValue("shipment_user_varchar_9", p_dbrItem.GetColumnValue("user_varchar_9"));

		p_Log.logDebug("Executing sql: " + strOrderSql, 1);
		p_Log.logDebug("With input: " + dbrInput.toString(), 1);
		
		Vector vOrderList = TradeSphere.runSelectSql(strOrderSql.toString(), dbrInput, p_eConnection);

		if (vOrderList == null || vOrderList.size() == 0) {
			p_Log.logDebug("Couldn't find an order item for this shipment item: " + p_dbrItem.GetKey().toString(), 10);
		}
		else {
			dbrOrderItm = (DBRecord) vOrderList.elementAt(0);
			dbrOrderItm.SetTableName("ems_exptx_itm");
			p_Log.logDebug("Found an order item: " + dbrOrderItm.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 4);
		return dbrOrderItm;

	}

	public static String getItemPartnerID(DBRecord p_dbrItem, String strPtnrType, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getItemPartnerID()";
		p_Log.logEntry(methodName, 4);

		p_Log.logDebug("Looking for[" + strPtnrType + "] for item: " + p_dbrItem.GetKey().toString(), 10);

		DBRecord dbrPtnr = null;
		String strPtnrId = null;
		//SG03 Modified query with prepare statement to avoid sql injection - Start
		String strSql = "SELECT NVL(item_ptnr.ptnr_id, hdr.ptnr_id) item_ptnr " +
				"FROM ems_exptx_ptnr hdr, ems_exptx_itm item  LEFT OUTER JOIN ems_exptx_ptnr_lnk item_ptnr ON " +
				"item.exptx_num = item_ptnr.exptx_num " +
				"AND item.exptx_type = item_ptnr.exptx_type " +
				"AND item.sub_org = item_ptnr.sub_org " +
				"AND item.item_num = item_ptnr.ptnr_lnk_id " +
				"AND item_ptnr.ptnr_type = :ptnr_type " +
				"WHERE hdr.exptx_num = item.exptx_num " +
				"AND hdr.exptx_type = item.exptx_type " +
				"AND hdr.sub_org = item.sub_org " +
				"AND hdr.exptx_num = :exptx_num " +
				"AND hdr.exptx_type = :exptx_type " +
				"AND hdr.sub_org = :sub_org " +
				"AND hdr.ptnr_type = :ptnr_type1 " +
				"AND item.item_num = :item_num ";
		
		DBRecord dbr = new DBRecord();
		dbr.SetColumnValue("ptnr_type", strPtnrType);
		dbr.SetColumnValue("exptx_num", p_dbrItem.GetColumnValue("exptx_num"));
		dbr.SetColumnValue("exptx_type", p_dbrItem.GetColumnValue("exptx_type"));
		dbr.SetColumnValue("sub_org", p_dbrItem.GetColumnValue("sub_org"));
		dbr.SetColumnValue("ptnr_type1", strPtnrType);
		dbr.SetColumnValue("item_num", p_dbrItem.GetColumnValue("item_num"));
		
		p_Log.logDebug("Executing sql: " + strSql, 1);
		Vector vResultList = TradeSphere.runSelectSql(strSql, dbr, p_eConnection);
		//SG03 End
		if (vResultList != null && vResultList.size() > 0) {
			p_Log.logDebug("Sql Result :  " + vResultList.size(), 1);
			dbrPtnr = (DBRecord) vResultList.elementAt(0);
			strPtnrId = (String) dbrPtnr.GetColumnValue("item_ptnr");
		}

		p_Log.logExit(methodName, 4);

		return strPtnrId;

	}

	public static String getItemUltimateConsigneeID(DBRecord p_dbrItem, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getItemUltimateConsigneeID()";
		p_Log.logEntry(methodName, 4);

		p_Log.logDebug("Looking for an Ultimate Consignee for item: " + p_dbrItem.GetKey().toString(), 10);

		String strPtnrId = null;

		//Get ultimate consignee partner type
		PartnerTypeDescriptor ultConsPtnrTypeDesc;
		ultConsPtnrTypeDesc = ECUtils.getUltimateConsignee();

		strPtnrId = getItemPartnerID(p_dbrItem, ultConsPtnrTypeDesc.partnerType, p_eConnection,  p_Log);

		p_Log.logExit(methodName, 4);

		return strPtnrId;

	}

	public static boolean areFieldsEqual(Object theValue1, Object theValue2) throws Exception {
		if (theValue1 == null) {
			if (theValue2 == null) {
				return true;
			}
			else {
				return false;
			}
		}
		else if (theValue2 == null) {
			return false;
		}
		else {
			return theValue1.equals(theValue2);
		}
	}
	
	public static boolean areFieldsLessThanOrEqual(Object theValue1, Object theValue2) throws Exception {
		if (theValue1 == null || theValue2 == null) {
			return false;
		}else {
			if(theValue1 instanceof String && theValue2 instanceof String){
				//Compare two string for Less than or equal to logic
				return (theValue1.toString().compareTo(theValue2.toString())<=0?true:false);
				
			}else if(theValue1 instanceof Number && theValue2 instanceof Number){
				//Compare two numbers for Less than or equal to logic
				return (new BigDecimal(((Number)theValue1).doubleValue()).compareTo(new BigDecimal(((Number)theValue2).doubleValue()))<=0?true:false);
			}
		}
		return false;
	}
	
	public static boolean areFieldsGreaterThanOrEqual(Object theValue1, Object theValue2) throws Exception {
		if (theValue1 == null || theValue2 == null) {
			return false;
		}else {
			if(theValue1 instanceof String && theValue2 instanceof String){
				//Compare two string for Greater than or Equal to logic
				return (theValue1.toString().compareTo(theValue2.toString())>=0?true:false);
				
			}else if(theValue1 instanceof Number && theValue2 instanceof Number){
				//Compare two numbers for Greater than or Equal to logic
				return (new BigDecimal(((Number)theValue1).doubleValue()).compareTo(new BigDecimal(((Number)theValue2).doubleValue()))>=0?true:false);
			}
		}
		return false;
	}
	
	public static boolean areFieldsLessThan(Object theValue1, Object theValue2) throws Exception {
		if (theValue1 == null || theValue2 == null) {
			return false;
		}else {
			if(theValue1 instanceof String && theValue2 instanceof String){
				//Compare two string for Less than logic
				return (theValue1.toString().compareTo(theValue2.toString())<0?true:false);
				
			}else if(theValue1 instanceof Number && theValue2 instanceof Number){
				//Compare two numbers for Less than logic
				return (new BigDecimal(((Number)theValue1).doubleValue()).compareTo(new BigDecimal(((Number)theValue2).doubleValue()))<0?true:false);
			}
		}
		return false;
	}
	
	public static boolean areFieldsGreaterThan(Object theValue1, Object theValue2) throws Exception {
		if (theValue1 == null || theValue2 == null) {
			return false;
		}else {
			if(theValue1 instanceof String && theValue2 instanceof String){
				//Compare two string for Greater than logic
				return (theValue1.toString().compareTo(theValue2.toString())>0?true:false);
				
			}else if(theValue1 instanceof Number && theValue2 instanceof Number){
				//Compare two numbers for Greater than logic
				return (new BigDecimal(((Number)theValue1).doubleValue()).compareTo(new BigDecimal(((Number)theValue2).doubleValue()))>0?true:false);
			}
		}
		return false;
	}
	
	public static String getProductCtryHTS(String p_strProd, String p_strCtryCode, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getProductCtryHTS";
		p_Log.logEntry(methodName, 4);

		p_Log.logDebug("Looking for[" + p_strCtryCode + "] HS for Product: " + p_strProd, 10);

		DBRecord dbrProdCtry = null;
		String strHTS = null;
		
		//SG04 Modified query with prepare statement to avoid sql injection - Start
		String strSql = "select hts_num from ems_prod_ctry where prod_id = :prod_id and sub_org = '100' and ctry_code = :ctry_code ";
		DBRecord dbr = new DBRecord();
		dbr.SetColumnValue("prod_id", p_strProd);
		dbr.SetColumnValue("ctry_code", p_strCtryCode);
		p_Log.logDebug("Executing sql: " + strSql, 1);
		Vector vResultList = TradeSphere.runSelectSql(strSql, dbr, p_eConnection);
		//SG04 End
		if(vResultList==null)
			p_Log.logDebug("Sql Result :  0 " , 1);
		if (vResultList != null && vResultList.size() > 0) {
			p_Log.logDebug("Sql Result :  "+vResultList.size() , 1);
			dbrProdCtry = (DBRecord) vResultList.elementAt(0);
			if (dbrProdCtry.GetColumnValue("hts_num") != null) strHTS = (String) dbrProdCtry.GetColumnValue("hts_num");
		}

		p_Log.logExit(methodName, 4);

		return strHTS;

	}
	
	public static boolean isManualTransaction(DBRecordKey p_dbrExptxKey, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "isManualTransaction";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrExptx = null;
		boolean bResult = false;
		String strSql = "select count(*) count from ems_exptx where exptx_type = :exptx_type and sub_org = :sub_org and exptx_num = :exptx_num and b2b_source_system in('MANUAL','BPM')";
		
		p_Log.logDebug("Executing sql: " + strSql, 1);
		Vector vResultList = TradeSphere.runSelectSql(strSql, p_dbrExptxKey, p_eConnection);

		dbrExptx = (DBRecord) vResultList.elementAt(0);
		if (((Number)dbrExptx.GetColumnValue("count")).intValue() > 0) {
			p_Log.logDebug("It is a manual transaction: " + p_dbrExptxKey.toString(), 10);
			bResult = true;
		}
		
		p_Log.logExit(methodName, 4);

		return bResult;

	}
	
	public static boolean controlledItem(DBRecord p_dbrItmCtry, String p_strExpCtry, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "controlledItem()";
		p_Log.logEntry(methodName, 1);

		//*************************************************************************************************************************************************
		//Execute this sql, if the count returned is > 0 then it is controlled
		/*
		 * 	SELECT COUNT(*) FROM EMS_CLIENTTYPE_VALUE WHERE client_type_group = 'MOT_ECCN_CTRL_CTRY' AND client_type = :<Export partner country code>
			AND 
			(
		    	(user_varchar_1 = 'Y' AND alt_value = :<eccn_num> ) 
		 	 OR ( 
		      	   (user_varchar_1 <> 'Y' OR user_varchar_1 IS NULL ) 
			       AND (
		                   (alt_value = :<eccn_num> AND description IS NULL AND :subeccn IS NULL ) 
				        OR (alt_value = :<eccn_num> AND description =:<sub_eccn_num>)
		               ) 
		        ) 
		  );
		*/
		//*************************************************************************************************************************************************
		String strECCN = "";
		String strSubECCN = "";	
		
		p_Log.logDebug("Getting ECCN from: " + p_dbrItmCtry.GetKey().toString(), 10);
		
		if (p_dbrItmCtry.GetColumnValue("eccn_num") != null) {
			strECCN = (String) p_dbrItmCtry.GetColumnValue("eccn_num");
		}
		
		if (p_dbrItmCtry.GetColumnValue("sub_eccn_num") != null) {
			strSubECCN = (String) p_dbrItmCtry.GetColumnValue("sub_eccn_num");
		}
		
		p_Log.logDebug("Eccn numm [" + strECCN + "] sub Eccn [" + strSubECCN + "] for item: " + p_dbrItmCtry.GetKey().toString(), 5);
		p_Log.logDebug("client_type : "+p_strExpCtry,1);
                
		//SG05 Modified query with prepare statement to avoid sql injection - Start
		
		String strSql = "SELECT COUNT(*) COUNT FROM EMS_CLIENTTYPE_VALUE WHERE client_type_group = 'MOT_ECCN_CTRL_CTRY' "+
						"AND client_type = :client_type AND ((user_varchar_1 = 'Y' AND alt_value = :alt_value) "+
						"OR ((user_varchar_1 <> 'Y' OR user_varchar_1 IS NULL ) AND ((alt_value = :alt_value1 "+ 
						" AND description IS NULL AND :strSubECCN IS NULL ) OR (alt_value = :alt_value2 AND "+
						"description = :description ))))";
		
		p_Log.logDebug("Sql to check for controlled item: " + strSql, 1);

		DBRecord dbr = new DBRecord();
		dbr.SetColumnValue("client_type", p_strExpCtry);
		dbr.SetColumnValue("alt_value", strECCN);
		dbr.SetColumnValue("alt_value1", strECCN);
		dbr.SetColumnValue("strSubECCN", strSubECCN);
		dbr.SetColumnValue("alt_value2", strECCN);
		dbr.SetColumnValue("description", strSubECCN);
		
		Vector vResult = TradeSphere.runSelectSql(strSql, dbr, p_eConnection);
		//SG05 End
		
		DBRecord dbrResult = (DBRecord) vResult.elementAt(0);
		
		int iResult = ((Number)dbrResult.GetColumnValue("count")).intValue();
		
		p_Log.logDebug("Count returned from sql: " + iResult, 1);
		
		p_Log.logExit(methodName, 1);
		
		if (iResult == 0) return false;
		
		return true;

	}
	
	public static Vector getMatchingLicense(String matchingMethod, DBRecord p_dbrExptx, DBRecord p_dbrItem, DBRecord p_dbrItemLD, EntityContainer p_aContainer, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingLicense";
		p_Log.logEntry(methodName, 4);

		String strProdId;
		String strUltCtry = null;
		String strUltPtnrId = null;
		String strExportCtry;
		String strLGACode;
		String strEccnNum;
		String strSubEccnNum;
		DBRecord dbrItmCtryExp;
		Vector vResultList = null;
		Timestamp dExportDate;
		
		p_Log.logDebug("Looking for a license for item: " + p_dbrItem.GetKey().toString(), 10);
		
		//Get Export ctry
		strExportCtry = (String) p_dbrItemLD.GetColumnValue("ctry_code");
		
		//Get Export Date
		dExportDate = (Timestamp) p_dbrExptx.GetColumnValue("export_date");
		if (dExportDate == null) {
			dExportDate = new Timestamp(System.currentTimeMillis());
		}
		
		//Get LGA Code
		dbrItmCtryExp = getItemCountryRecord(p_dbrItem, strExportCtry, p_aContainer, p_Log);
		if(dbrItmCtryExp==null){
			return null;
		}
		strLGACode = (String) dbrItmCtryExp.GetColumnValue("lga_code");
		
		//Check for Matching Method
		if("PRODUCT_ULT_CONSIGNEE_CTRY".equals(matchingMethod)){

			//Get the Ultimate country
			strUltCtry = getUltimateConsigneeCtry(p_dbrItem, p_aContainer, p_Log);
				
			//Get the product id
			strProdId = (String) p_dbrItem.GetColumnValue("prod_id");
			
			vResultList = getMatchingLicByProductUltConsigneeCtry(strExportCtry, dExportDate, strLGACode, strUltCtry, strProdId, p_eConnection, p_Log);
			
		}else if("ECCN_ULT_CONSIGNEE_PTNR_ID".equals(matchingMethod)){
			
			strUltPtnrId = getUltimateConsigneePtnrId(p_dbrItem, p_aContainer, p_Log);
			strEccnNum = (String) dbrItmCtryExp.GetColumnValueConvertNull("eccn_num");
			strSubEccnNum = (String) dbrItmCtryExp.GetColumnValueConvertNull("sub_eccn_num");
			
			vResultList = getMatchingLicByEccnConsigneePtnrId(strExportCtry, dExportDate, strLGACode, strEccnNum, strSubEccnNum, strUltPtnrId, p_eConnection, p_Log);
			
		}else if("DOMESTIC_ORDER".equals(matchingMethod)){
			
			p_Log.logDebug("Looking a license for DOMESTIC_ORDER: ", 10);
			DBRecord exporterPartner = getExporterPartner(MotProperties.PARTNER_TYPE_PTNR_EXPORTER, p_aContainer, p_Log);
			DBRecord ultConsigneePartner = getUltimateConsignee(p_dbrItem, p_aContainer, p_Log);
			String strExpPtnrId = (String) exporterPartner.GetColumnValue("ptnr_id");
			strUltPtnrId = (String) ultConsigneePartner.GetColumnValue("ptnr_id");
			//Get item Bill To, Ship To, Ultimate Counsignee country
			String strItmBillToCtry = getBillToCtry(p_dbrItem, p_aContainer, p_Log);
			String strItmShipToCtry = getShipToCtry(p_dbrItem, p_aContainer, p_Log);
			String strItmUltimateConsigneeCtry = getUltimateConsigneeCtry(p_dbrItem, p_aContainer, p_Log);
			
			strEccnNum = (String) dbrItmCtryExp.GetColumnValueConvertNull("eccn_num");
			strSubEccnNum = (String) dbrItmCtryExp.GetColumnValueConvertNull("sub_eccn_num");

			p_Log.logDebug("strItmBillToCtry: "+strItmBillToCtry, 10);
			p_Log.logDebug("strItmShipToCtry: "+strItmShipToCtry, 10);
			p_Log.logDebug("strItmUltimateConsigneeCtry: "+strItmUltimateConsigneeCtry, 10);
			p_Log.logDebug("Ult partner Id: "+strUltPtnrId, 10);
			p_Log.logDebug("Ult partner Consignee Id: "+MotProperties.PARTNER_TYPE_PTNR_ULT_CONSIGNEE, 10);
			
			if(strItmBillToCtry.equalsIgnoreCase(strItmShipToCtry) && strItmBillToCtry.equalsIgnoreCase(strItmUltimateConsigneeCtry) &&
					DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strItmBillToCtry)){
				p_Log.logDebug("Bill To, Ship To and Ultimate Consignee in Domestic Auto License Member States List ", 10);
				vResultList = getMatchingEULicense(strExportCtry, strUltPtnrId, MotProperties.PARTNER_TYPE_PTNR_ULT_CONSIGNEE ,strLGACode, strEccnNum, strSubEccnNum, dExportDate, p_eConnection, p_Log);
			}
		}else if("EU_REPAIR_ORDER".equals(matchingMethod)){
			
			p_Log.logDebug("Looking a license for EU_REPAIR_ORDER: ", 10);
			DBRecord exporterPartner = getExporterPartner(MotProperties.PARTNER_TYPE_PTNR_EXPORTER, p_aContainer, p_Log);
			DBRecord ultConsigneePartner = getUltimateConsignee(p_dbrItem, p_aContainer, p_Log);
			String strExpPtnrId = (String) exporterPartner.GetColumnValue("ptnr_id");
			strUltPtnrId = (String) ultConsigneePartner.GetColumnValue("ptnr_id");
			//Get item Bill To, Ship To, Ultimate Counsignee country
			String strItmBillToCtry = getBillToCtry(p_dbrItem, p_aContainer, p_Log);
			String strItmShipToCtry = getShipToCtry(p_dbrItem, p_aContainer, p_Log);
			String strItmUltimateConsigneeCtry = getUltimateConsigneeCtry(p_dbrItem, p_aContainer, p_Log);
			
			strEccnNum = (String) dbrItmCtryExp.GetColumnValueConvertNull("eccn_num");
			strSubEccnNum = (String) dbrItmCtryExp.GetColumnValueConvertNull("sub_eccn_num");

			p_Log.logDebug("strItmBillToCtry: "+strItmBillToCtry, 10);
			p_Log.logDebug("strItmShipToCtry: "+strItmShipToCtry, 10);
			p_Log.logDebug("strItmUltimateConsigneeCtry: "+strItmUltimateConsigneeCtry, 10);
			if(strItmBillToCtry.equalsIgnoreCase(strItmShipToCtry) && strItmBillToCtry.equalsIgnoreCase(strItmUltimateConsigneeCtry) &&
					DBCache.elementExistsInCache("MOT_EU001_STATES_LIST", strItmBillToCtry)){
				p_Log.logDebug("Bill To, Ship To and Ultimate Consignee in EU001 Member States List ", 10);
				vResultList = getMatchingEULicense(strExportCtry, strUltPtnrId, MotProperties.PARTNER_TYPE_PTNR_ULT_CONSIGNEE ,strLGACode, strEccnNum, strSubEccnNum, dExportDate, p_eConnection, p_Log);

				//Check all Countries are in the list of allowed EU States List
			}else if(DBCache.elementExistsInCache("MOT_EU_STATES_LIST", strItmBillToCtry) 
					&& DBCache.elementExistsInCache("MOT_EU_STATES_LIST", strItmShipToCtry) 
					&& DBCache.elementExistsInCache("MOT_EU_STATES_LIST", strItmUltimateConsigneeCtry)){
				p_Log.logDebug("Bill To, Ship To and Ultimate Consignee in EU Member States List ", 10);
				vResultList = getMatchingEULicense(strExportCtry, strExpPtnrId, MotProperties.PARTNER_TYPE_PTNR_EXPORTER, strLGACode, strEccnNum, strSubEccnNum, dExportDate, p_eConnection, p_Log);
			}
	
		}else{
			throw new Exception("Invalid Matching Method "+matchingMethod+" for Export Country"+strExportCtry);
		}

		p_Log.logExit(methodName, 4);

		return vResultList;

	}

	
	public static Vector<DBRecord> getMatchingLicByProductUltConsigneeCtry(String export_ctry, Timestamp export_date, String lga_code, String ultimate_ctry, String prod_id, EntityConnection p_eConnection, LogUtil p_Log) throws Exception{
		//Form the sql to retrieve license
		StringBuffer strBuffSql = new StringBuffer("SELECT tse_lic.lic_num, tse_lic.lic_type, tse_lic.lga_code, tse_lic.lic_category, tse_lic.lga_lic_num, tse_lic_pd_dtl.lic_pd_id ");
            strBuffSql.append("FROM tse_lic, tse_lic_psite, tse_lic_pd_dtl "); 
            strBuffSql.append("WHERE tse_lic.sub_org = tse_lic_psite.sub_org ");
            strBuffSql.append("AND tse_lic.lic_num = tse_lic_psite.lic_num ");
            strBuffSql.append("AND tse_lic.lga_code = tse_lic_psite.lga_code ");
            strBuffSql.append("AND tse_lic.ctry_code = tse_lic_psite.ctry_code ");
            strBuffSql.append("AND tse_lic.lic_type = tse_lic_psite.lic_type ");
            strBuffSql.append("AND tse_lic.sub_org = tse_lic_pd_dtl.sub_org ");
            strBuffSql.append("AND tse_lic.lic_num = tse_lic_pd_dtl.lic_num ");
            strBuffSql.append("AND tse_lic.lga_code = tse_lic_pd_dtl.lga_code ");
            strBuffSql.append("AND tse_lic.ctry_code = tse_lic_pd_dtl.ctry_code ");
            strBuffSql.append("AND tse_lic.lic_type = tse_lic_pd_dtl.lic_type ");
            strBuffSql.append("AND tse_lic_psite.ptnr_type = 'PTNR_ULT_CONSIGNEE' ");
            strBuffSql.append("AND tse_lic_psite.psite_ctry_code = :ultimate_ctry ");
            strBuffSql.append("AND tse_lic_pd_dtl.pd_id = :prod_id ");
            strBuffSql.append("AND tse_lic.ctry_code = :export_ctry ");
            strBuffSql.append("AND tse_lic.lga_code = :lga_code ");
            strBuffSql.append("AND tse_lic.status = 'OPEN' ");
            strBuffSql.append("AND tse_lic.effective_date <= :export_date ");
            strBuffSql.append("AND tse_lic.expire_date >= :export_date ");
				            		
			DBRecord dbrSqlInput = new DBRecord();
			dbrSqlInput.SetColumnValue("ultimate_ctry", ultimate_ctry);
			dbrSqlInput.SetColumnValue("prod_id", prod_id);
			dbrSqlInput.SetColumnValue("export_ctry", export_ctry);
			dbrSqlInput.SetColumnValue("lga_code", lga_code);
			dbrSqlInput.SetColumnValue("export_date", export_date);
			
			p_Log.logDebug("Executing sql: " + strBuffSql.toString(), 1);
			p_Log.logDebug("With Values: " + dbrSqlInput.toString(), 1);
			Vector<DBRecord> vResultList = TradeSphere.runSelectSql(strBuffSql.toString(), dbrSqlInput, p_eConnection);
		return vResultList;
	}
	
	public static Vector<DBRecord> getMatchingLicByEccnConsigneePtnrId(String export_ctry, Timestamp export_date, String lga_code, String eccn_num, String sub_eccn_num, String ultimate_ptnr_id, EntityConnection p_eConnection, LogUtil p_Log) throws Exception{
		//Form the sql to retrieve license
		StringBuffer strBuffSql = new StringBuffer("select l.lic_num, l.lic_type, l.lga_code, l.lic_category, l.lga_lic_num, le.lic_pd_id ");
			strBuffSql.append("from tse_lic l, tse_lic_pd le, tse_lic_psite lp ");
			strBuffSql.append("where le.sub_org = l.sub_org ");
			strBuffSql.append("and le.lic_num = l.lic_num ");
			strBuffSql.append("and le.lga_code = l.lga_code ");
			strBuffSql.append("and le.ctry_code = l.ctry_code ");
			strBuffSql.append("and le.lic_type = l.lic_type ");
			strBuffSql.append("and lp.sub_org = l.sub_org ");
			strBuffSql.append("and lp.lic_num = l.lic_num ");
			strBuffSql.append("and lp.lga_code = l.lga_code ");
			strBuffSql.append("and lp.ctry_code = l.ctry_code ");
			strBuffSql.append("and lp.lic_type = l.lic_type ");
			strBuffSql.append("and l.ctry_code = :export_ctry ");
			strBuffSql.append("and l.lga_code = :lga_code ");
			strBuffSql.append("and l.status = 'OPEN' ");
			strBuffSql.append("and l.effective_date <= :export_date ");
			strBuffSql.append("and l.expire_date >= :export_date ");
			strBuffSql.append("and lp.ptnr_type = 'PTNR_ULT_CONSIGNEE' ");
			strBuffSql.append("and lp.ptnr_id = :ult_con_ptnr_id ");
			strBuffSql.append("and le.eccn_num = :eccn_num ");
			strBuffSql.append("and DECODE(le.sub_eccn_num,'','null',le.sub_eccn_num) = DECODE(:sub_eccn_num,'','null',:sub_eccn_num)");
			

			            		
			DBRecord dbrSqlInput = new DBRecord();
			dbrSqlInput.SetColumnValue("ult_con_ptnr_id", ultimate_ptnr_id);
			dbrSqlInput.SetColumnValue("eccn_num", eccn_num);
			dbrSqlInput.SetColumnValue("sub_eccn_num", sub_eccn_num);
			dbrSqlInput.SetColumnValue("export_ctry", export_ctry);
			dbrSqlInput.SetColumnValue("lga_code", lga_code);
			dbrSqlInput.SetColumnValue("export_date", export_date);
			
			p_Log.logDebug("Executing sql: " + strBuffSql.toString(), 1);
			p_Log.logDebug("With Values: " + dbrSqlInput.toString(), 1);
			Vector<DBRecord> vResultList = TradeSphere.runSelectSql(strBuffSql.toString(), dbrSqlInput, p_eConnection);
		return vResultList;
	}
	
	public static void setRuleToPass(String p_strRuleName, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "setRuleToPass()";
		p_Log.logEntry(methodName, 2);

		Vector vRexList;
		DBRecord dbrRex;
		String strRuleName = null;
		p_Log.logDebug("Looking for rule:" + p_strRuleName, 5);

		vRexList = p_contEmsExptx.GetRecordsByTableName("ems_exptx_rex");

		if (vRexList != null) {
			for (int i = 0;  i< vRexList.size(); i++) {
				dbrRex = (DBRecord) vRexList.get(i);

				if (dbrRex.GetColumnValue("display_rule_name") != null) {
					strRuleName = (String) dbrRex.GetColumnValue("display_rule_name");

					if (strRuleName.equals(p_strRuleName)) {
						p_Log.logDebug("Rule exists: " + strRuleName, 15);
						dbrRex.SetColumnValue("rule_status", "PASS");
						break;
					}
				}
			}

		}
		p_Log.logExit(methodName, 2);
	}
	
	public static boolean rexMessageExists(int p_MessageId, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "rexMessageExists()";
		p_Log.logEntry(methodName, 2);
		
		Vector vRexMsgList;
		DBRecord dbrRexMsg;
		int iMsgId = 0;
		
		boolean bResult = false;
		
		p_Log.logDebug("Looking for message id:" + p_MessageId, 5);

		vRexMsgList = p_contEmsExptx.GetRecordsByTableName("ems_exptx_rex_msg");

		if (vRexMsgList != null) {
			for (int i = 0;  i< vRexMsgList.size(); i++) {
				dbrRexMsg = (DBRecord) vRexMsgList.get(i);
				
				if (dbrRexMsg.GetColumnValue("msg_id") != null) iMsgId = ((Number) dbrRexMsg.GetColumnValue("msg_id")).intValue();
				if (iMsgId == p_MessageId) {
					p_Log.logDebug("Found message id:" + p_MessageId, 5);
					bResult = true;
					break;
				}
				
			}
		}
		
		p_Log.logExit(methodName, 2);
		return bResult;
	}

	public static String getItemExporterID(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getItemExporterID()";
		p_Log.logEntry(methodName, 4);

		String strPtnrID = null;

		DBRecord dbrExporter = getItemPartner("PTNR_EXPORTER", p_dbrItem, p_contEmsExptx, p_Log);

		if (dbrExporter != null) {
			strPtnrID = (String) dbrExporter.GetColumnValue("ptnr_id");
			p_Log.logDebug("Exporter partner id: " + strPtnrID, 1);
		}

		p_Log.logExit(methodName, 4);
		return strPtnrID;

	}
	
	//RFC#60050 - Start
	/*
	 * This method would return not domestic transaction or order if ptnrCtrycodes are more than 1
	 */
	public static boolean isDomesticOrderOrTransaction(DBRecord aEmsExptxRec, EntityContainer p_contEmsExptx, LogUtil m_Log) throws Exception {
		String methodName = "isDomesticOrderOrTransaction()";
		m_Log.logEntry(methodName, 5);

		List<String> strValidPtnrTypes = Arrays.asList("PTNR_EXPORTER","PTNR_SHIP_TO","PTNR_BILL_TO","PTNR_ULT_CONSIGNEE","PTNR_INTER_CONSIGNEE");
		Vector vPtnrList;
		DBRecord dbrExptxPtnr;
		DBRecord dbrFoundPtnr = null;
		Set<String> ptnrCtryCodes = new HashSet<String>();
		String strTransExptxNum =  (String) aEmsExptxRec.GetColumnValue("exptx_num");
		String strTransExptxType =  (String) aEmsExptxRec.GetColumnValue("exptx_type");
		String strTransSubOrg =  (String) aEmsExptxRec.GetColumnValue("sub_org");
		m_Log.logDebug("strTransExptxNum: " + strTransExptxNum, 1);
		m_Log.logDebug("strTransExptxType: " + strTransExptxType, 1);
		m_Log.logDebug("strTransSubOrg: " + strTransSubOrg, 1);
		//Read the records from ems_exptx_ptnr
		vPtnrList = (Vector) p_contEmsExptx.GetRecordsByTableName("ems_exptx_ptnr");
		
		if (vPtnrList != null) {
			//Iterate over each record in ems_exptx_ptnr 
			for (int i = 0;  i< vPtnrList.size(); i++) {
				dbrExptxPtnr = (DBRecord) vPtnrList.get(i);
				String strPtnrExptxNum = (String) dbrExptxPtnr.GetColumnValue("exptx_num");
				String strPtnrExptxType = (String) dbrExptxPtnr.GetColumnValue("exptx_type");
				String strPtnrSubOrg = (String) dbrExptxPtnr.GetColumnValue("sub_org");
				String strPtnrPtnrType = (String) dbrExptxPtnr.GetColumnValue("ptnr_type");
				String strPtnrCtryCode = (String) dbrExptxPtnr.GetColumnValue("ctry_code");
				m_Log.logDebug("strPtnrExptxNum: " + strPtnrExptxNum, 1);
				m_Log.logDebug("strPtnrExptxType: " + strPtnrExptxType, 1);
				m_Log.logDebug("strPtnrSubOrg: " + strPtnrSubOrg, 1);
				m_Log.logDebug("strPtnrPtnrType: " + strPtnrPtnrType, 1);
				m_Log.logDebug("strPtnrCtryCode: " + strPtnrCtryCode, 1);
				//Check if the transaction matches the ems_exptx_ptnr record
				if (strValidPtnrTypes.contains(strPtnrPtnrType) && strPtnrExptxNum.equals(strTransExptxNum)
						&& strPtnrExptxType.equals(strTransExptxType) && strPtnrSubOrg.equals(strTransSubOrg)) {
					//Check if ctry code has been added to hash set if not add it to hash set
					if(!ptnrCtryCodes.contains(strPtnrCtryCode)){
						ptnrCtryCodes.add(strPtnrCtryCode);
					}
					
				}

			}

		}
		//return not domestic transaction or order if ptnrCtrycodes are more than 1
		if(ptnrCtryCodes!=null && ptnrCtryCodes.size()>1){
			return false;
		}
		m_Log.logExit(methodName, 5);
		return true;
	}
	//RFC#60050 - End
        
    //Added for INTANGIBLE_FLG -- QC 11238
	/*
	 * This method would return true if INTANGIBLE_FLG is set to Y in ems_exptx_itm_ref table
	 */
	public static boolean isIntangible(DBRecord aEmsExptxItmRec, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "isIntangible()";
		p_Log.logEntry(methodName, 5);

		Vector vItmRefList;
		DBRecord dbrExptxItmRef;
		
		//Read the records from ems_exptx_itm_ref
		vItmRefList = (Vector) p_contEmsExptx.GetChildRecords(aEmsExptxItmRec.GetKey(),"ems_exptx_itm_ref");
		
		if (vItmRefList != null) {
			//Iterate over each record in ems_exptx_itm_ref 
			for (int i = 0;  i< vItmRefList.size(); i++) {
				dbrExptxItmRef = (DBRecord) vItmRefList.get(i);
				//Check if INTANGIBLE_FLG reference type and value is set.
				String strItmRefType = (String) dbrExptxItmRef.GetColumnValueConvertNull("reference_type");
				String strItmRefValue = (String) dbrExptxItmRef.GetColumnValueConvertNull("reference_num");
				p_Log.logDebug("strItmRefType: " + strItmRefType, 1);
				p_Log.logDebug("strItmRefValue: " + strItmRefValue, 1);

				if(strItmRefType!=null && strItmRefType.equalsIgnoreCase(MotProperties.INTANGIBLE_FLG)
				&& strItmRefValue!=null && strItmRefValue.equalsIgnoreCase("Y")){
					return true;
				}
			}
		}
		
		p_Log.logExit(methodName, 5);
		return false;
	}
	//QC 11238 - End	
	
	public static boolean isECCNRollUpApplicable(DBRecord aEmsExptxItmRec, EntityConnection p_aConnection, LogUtil p_Log) throws Exception {
		String methodName = "isECCNRollUpApplicable()";
		p_Log.logEntry(methodName, 5);
		Vector vItemTypesList = null;
		DBRecord vItemType = null;

		String productType = getProdType(aEmsExptxItmRec, p_aConnection, p_Log);
		p_Log.logDebug(" isECCNRollUpApplicable - prod_type :"+productType, 10);
		if(productType == null || productType.equals("")){
			return false;
		}
		p_Log.logDebug(" isECCNRollUpApplicable - Elements exists in CACHE :"+DBCache.elementExistsInCache("MOT_ITEM_TYPE_CACHE", productType.toUpperCase()), 10);
		return DBCache.elementExistsInCache("MOT_ITEM_TYPE_CACHE", productType.toUpperCase());
	}
	
	public static String getProdType(DBRecord aEmsExptxItmRec, EntityConnection p_aConnection, LogUtil p_Log)throws Exception {
		String methodName = "getProdType()";
		String sql = "Select prod_type from ems_prod where prod_id = :prod_id and sub_org = :sub_org";
		p_Log.logEntry(methodName, 1);
		DBRecord aemsprodRec = new DBRecord("ems_prod");
		aemsprodRec.SetColumnValue("prod_id", aEmsExptxItmRec.GetColumnValue("prod_id"));
		aemsprodRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		p_Log.logDebug(" executing query to retrieve prod_type :"+aemsprodRec, 1);
		Vector aProductReclist = TradeSphere.runSelectSql(sql, aemsprodRec, p_aConnection);
		if (aProductReclist == null || aProductReclist.isEmpty()) {
			p_Log.logDebug("record doesnt exist in ems_prod ", 1);
			p_Log.logExit(methodName, 1);
			return null;
		} else {
			DBRecord SourceRec = (DBRecord) aProductReclist.elementAt(0);
			p_Log.logDebug("record exists in ems_prod", 1);
			p_Log.logExit(methodName, 1);
			return (String)SourceRec.GetColumnValueConvertNull("prod_type");
		}
	}
	
	public static HashMap<Integer, List<String>> getECCNPriorityList(EntityConnection p_aConnection, LogUtil p_Log)throws Exception {
		String methodName = "getECCNPriorityList()";
		p_Log.logEntry(methodName, 5);

		Vector vItemTypesList = null;
		DBRecord vItemType = null;
		HashMap<Integer, List<String>> priorityMap = new HashMap<Integer, List<String>>();
		String sql = "select client_type_value as priority, alt_value as eccn_value, description as replacement_value, user_varchar_1 as sub_eccn_value from ems_clienttype_value where client_type_group = :client_type_group and client_type = :client_type and sub_org = :sub_org";
		
		DBRecord dbrClientType = new DBRecord();
		dbrClientType.SetColumnValue("client_type_group", "MOT_ECCN_ROLLUP");
		dbrClientType.SetColumnValue("client_type", "PRIORITY_DATA");
		dbrClientType.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		
		vItemTypesList = TradeSphere.runSelectSql(sql, dbrClientType, p_aConnection);
		if (vItemTypesList!=null){
			for(int i=0;i<vItemTypesList.size();i++){
				vItemType = (DBRecord) vItemTypesList.get(i);
				String priority = (String) vItemType.GetColumnValue("priority");
				String eccnValue = (String) vItemType.GetColumnValue("eccn_value");
				String replacementValue = (String) vItemType.GetColumnValue("replacement_value");
				String subEccnValue = (String) vItemType.GetColumnValue("sub_eccn_value");
				
				List<String> values = new ArrayList<String>();
				
				values.add(eccnValue);
				values.add(replacementValue);
				values.add(subEccnValue);
				
				priorityMap.put(Integer.parseInt(priority), values);
			}
			return priorityMap;
		}
			
		p_Log.logExit(methodName, 5);
		return null;
	}
	
	public static Integer setModelEccnPriority(Integer modelECCNPriority, Integer optionECCNPriority){
		if(modelECCNPriority.intValue() > optionECCNPriority.intValue()|| modelECCNPriority.intValue() == 0){
			modelECCNPriority = optionECCNPriority;
		}
		return modelECCNPriority;
		
	}
	
	public static String setModelEccnValue(Integer modelECCNPriority, String modelECCNValue, Integer optionECCNPriority, String optionECCNValue){
		if(modelECCNPriority.intValue() > optionECCNPriority.intValue()|| modelECCNPriority.intValue() == 0){
			modelECCNValue = optionECCNValue;
		}
		return modelECCNValue;
		
	}
	
	public static String setModelReplacementValue(Integer modelECCNPriority, String modelReplacementValue, Integer optionECCNPriority, String optionReplacementValue){
		if(modelECCNPriority.intValue() > optionECCNPriority.intValue()|| modelECCNPriority.intValue() == 0){
			modelReplacementValue = optionReplacementValue;
		}
		return modelReplacementValue;
		
	}
	
	public static String getPartnerPrintCIFormat(DBRecord p_dbrItem, EntityConnection p_aConnection, LogUtil p_Log) throws Exception {
		String methodName = "getPartnerPrintCIFormat()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrUltPtnr = null;
		String sql = "select data_type, data_value from ems_ptnr_data where ptnr_id = :ptnr_id and ptnr_type = :ptnr_type and sub_org = :sub_org";
		
		DBRecord dbrkUltPtnr = new DBRecord();
		dbrkUltPtnr.SetColumnValue("ptnr_id", p_dbrItem.GetColumnValue("ptnr_id"));
		dbrkUltPtnr.SetColumnValue("ptnr_type", p_dbrItem.GetColumnValue("ptnr_type"));
		dbrkUltPtnr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		
		p_Log.logDebug("Looking for record: " + dbrkUltPtnr.toString(), 20);

		Vector vPtnrList = TradeSphere.runSelectSql(sql, dbrkUltPtnr, p_aConnection);
		
		if (vPtnrList != null) {
			//Iterate over each record in ems_exptx_ptnr 
				p_Log.logDebug("Searching PrintCIFormat from Records "+vPtnrList.size(), 5);
			for (int i = 0;  i< vPtnrList.size(); i++) {
				dbrUltPtnr = (DBRecord) vPtnrList.get(i);
				
				if (dbrUltPtnr.GetColumnValue("data_type").equals("PrintCIFormat")){
					p_Log.logDebug("found value PrintCIFormat for partner"+dbrkUltPtnr.toString() +"with Value  "+(String) dbrUltPtnr.GetColumnValueConvertNull("data_value"), 5);
					return (String) dbrUltPtnr.GetColumnValueConvertNull("data_value");
				}

			}

		}
		
		p_Log.logExit(methodName, 5);
		return null;		

	}
	
	public static boolean isIntangibleFromProductData(String p_strProductId, EntityConnection p_Conn, LogUtil p_Log) throws Exception {
		String methodName = "isIntangible()";
		p_Log.logEntry(methodName, 5);
	    String strSQL = "select data_value from ems_prod_data where prod_id = :prod_id and data_type = :data_type";
	    DBRecord aEmsProdRec = new DBRecord();
	    aEmsProdRec.SetColumnValue("prod_id", p_strProductId);
	    aEmsProdRec.SetColumnValue("data_type", MotProperties.INTANGIBLE_FLG);
	    p_Log.logDebug("Executing Sql: " + strSQL, 15);
	    p_Log.logDebug("With values: " + aEmsProdRec.toString(), 15);
	    //Read the records from ems_prod_data table
	    Vector vProdList = (Vector) TradeSphere.runSelectSql(strSQL, aEmsProdRec, p_Conn);
	    DBRecord dbrProd;
	        
	    if (vProdList != null && vProdList.size() > 0) {
	    	dbrProd = (DBRecord) vProdList.get(0);
	    	//Check if INTANGIBLE_FLG data_value is set.
	    	String strDataValue = (String) dbrProd.GetColumnValueConvertNull("data_value");
	    	p_Log.logDebug("strDataValue: " + strDataValue, 1);
	    	
	    	if(strDataValue!=null && strDataValue.equalsIgnoreCase("Y")){
	    		return true;
			}
		}else{
			p_Log.logDebug("vProdList Size: 0", 15);
		}
			
	    p_Log.logExit(methodName, 5);
	    return false;
	}
	
	public static void handleRexMsg(int p_iSetId, int p_iMsgId, DBRecord p_dbrItem, RuleExecutionInfo p_RuleExecInfo, EntityContainer p_Container, LogUtil p_Log) throws Exception {
		String methodName = "handleMsg()";
		p_Log.logEntry(methodName, 1);
		DBRecord dbrExporter = getItemPartner("PTNR_EXPORTER", p_dbrItem, p_Container, p_Log);
		String[] aMsgParams;

		aMsgParams = new String[2];
		aMsgParams[0] = (String) dbrExporter.GetColumnValue("ptnr_id");
		aMsgParams[1] = (String) dbrExporter.GetColumnValue("ptnr_type");

		p_RuleExecInfo.CreateRexMessage(p_iSetId, p_iMsgId, dbrExporter.GetKey(), aMsgParams);

		p_Log.logDebug("Creating Rex record for Partner: " + dbrExporter.GetKey().toString(), 15);

		p_Log.logExit(methodName, 1);

	}
	
	public static DBRecord getMatchingOrderPtnrForThisDeliveryPtnr(DBRecord p_dbrPtnr, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingOrderPtnrForThisDeliveryPtnr()";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrOrderPtnr = null;

		p_Log.logDebug("Looking for an Order Ptnr for this delivery Ptnr: " + p_dbrPtnr.toString(), 80);

		StringBuffer strOrderSql = new StringBuffer("SELECT ems_exptx_ptnr.exptx_num, ems_exptx_ptnr.exptx_type, ems_exptx_ptnr.sub_org, ems_exptx_ptnr.ptnr_id, ems_exptx_ptnr.ptnr_type"); 
		strOrderSql.append(" FROM ems_exptx ems_exptx, ems_exptx_ptnr ems_exptx_ptnr");
		strOrderSql.append(" WHERE ems_exptx.exptx_num = ems_exptx_ptnr.exptx_num"); 
		strOrderSql.append(" AND ems_exptx.exptx_type = ems_exptx_ptnr.exptx_type");
		strOrderSql.append(" AND ems_exptx.sub_org = ems_exptx_ptnr.sub_org");
		strOrderSql.append(" AND ems_exptx_ptnr.ptnr_type = :delivery_ptnr_type");
		strOrderSql.append(" AND ems_exptx_ptnr.ptnr_id = :delivery_ptnr_id");
		strOrderSql.append(" AND ems_exptx.exptx_type = 'EXPTX_ORDER'");
		strOrderSql.append(" AND ems_exptx.exptx_sub_type = 'ORDER'");
		strOrderSql.append(" AND ems_exptx.sales_ord_num = (select e.sales_ord_num from ems_exptx e where e.exptx_num = :delivery_exptx_num AND e.sub_org = :delivery_sub_org"); 
		strOrderSql.append(" AND e.exptx_type = 'EXPTX_ORDER' AND e.exptx_sub_type = 'DELIVERY')");
		
		DBRecord dbrInput = new DBRecord();
		dbrInput.SetColumnValue("delivery_exptx_num", p_dbrPtnr.GetColumnValue("exptx_num"));
		dbrInput.SetColumnValue("delivery_sub_org", p_dbrPtnr.GetColumnValue("sub_org"));
		dbrInput.SetColumnValue("delivery_ptnr_type", p_dbrPtnr.GetColumnValue("ptnr_type"));
		dbrInput.SetColumnValue("delivery_ptnr_id", p_dbrPtnr.GetColumnValue("ptnr_id"));
		
		p_Log.logDebug("Executing sql: " + strOrderSql, 1);
		p_Log.logDebug("With input: " + dbrInput.toString(), 1);

		Vector vOrderList = TradeSphere.runSelectSql(strOrderSql.toString(), dbrInput, p_eConnection);
		

		if (vOrderList == null || vOrderList.size() == 0) {
			p_Log.logDebug("Couldn't find an Order Partner for this delivery Partner: " + p_dbrPtnr.GetKey().toString(), 10);
		}
		else {
			dbrOrderPtnr = (DBRecord) vOrderList.elementAt(0);
			dbrOrderPtnr.SetTableName("ems_exptx_ptnr");
			p_Log.logDebug("Found an Order Ptnr: " + dbrOrderPtnr.GetKey().toString(), 10);
		}

		
		
		p_Log.logExit(methodName, 4);
		return dbrOrderPtnr;

	}
	
	public static DBRecord getMatchingDeliveryOrOrderPtnrForThisShipmentPtnr(DBRecord p_dbrPtnr, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingDeliveryOrOrderPtnrForThisShipmentPtnr()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrMatchingPtnr = null;
		
		//try matching delivery for this shipment
		dbrMatchingPtnr = getMatchingDeliveryPtnrForThisShipmentPtnr(p_dbrPtnr, p_eConnection, p_Log);
		//if no delivery found try matching order for this shipment
		if(dbrMatchingPtnr==null) {
			p_Log.logDebug("Matching Partner is null from Delivery, Will look for a matching Order Partner for shipment Partner: " + p_dbrPtnr.GetKey().toString(), 30);
			dbrMatchingPtnr = getMatchingOrderPtnrForThisShipmentPtnr(p_dbrPtnr, p_eConnection, p_Log);
		}

		p_Log.logExit(methodName, 5);
		return dbrMatchingPtnr;

	}
	
	public static DBRecord getMatchingDeliveryPtnrForThisShipmentPtnr(DBRecord p_dbrPtnr, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingDeliveryPtnrForThisShipmentPtnr()";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrDeliveryPtnr = null;

		p_Log.logDebug("Looking for a Delivery Ptnr for this shipment Ptnr: " + p_dbrPtnr.toString(), 80);
		
		StringBuffer strDeliverSql = new StringBuffer("SELECT ems_exptx_ptnr.exptx_num, ems_exptx_ptnr.exptx_type, ems_exptx_ptnr.sub_org, ems_exptx_ptnr.ptnr_id, ems_exptx_ptnr.ptnr_type");
		 strDeliverSql.append(" FROM ems_exptx, ems_exptx_ptnr");
		 strDeliverSql.append(" WHERE ems_exptx.exptx_num = ems_exptx_ptnr.exptx_num");
		 strDeliverSql.append(" AND ems_exptx.exptx_type = ems_exptx_ptnr.exptx_type");
		 strDeliverSql.append(" AND ems_exptx.sub_org = ems_exptx_ptnr.sub_org");
		 strDeliverSql.append(" AND ems_exptx.exptx_num = :shipment_exptx_num");
		 strDeliverSql.append(" AND ems_exptx_ptnr.ptnr_type = :shipment_ptnr_type");
		 strDeliverSql.append(" AND ems_exptx_ptnr.ptnr_id = :shipment_ptnr_id");
		 strDeliverSql.append(" AND ems_exptx.exptx_type = 'EXPTX_ORDER'");
		 strDeliverSql.append(" AND ems_exptx.exptx_sub_type = 'DELIVERY'");
		 strDeliverSql.append(" AND ems_exptx.sales_ord_num = (select e.sales_ord_num from ems_exptx e where e.exptx_num = :shipment_exptx_num AND e.sub_org = :shipment_sub_org");
		 strDeliverSql.append(" AND e.exptx_type = 'EXPTX_SHIPMENT' AND e.exptx_sub_type = 'SHIPMENT')");
		 


		DBRecord dbrInput = new DBRecord();
		dbrInput.SetColumnValue("shipment_exptx_num", p_dbrPtnr.GetColumnValue("exptx_num"));
		dbrInput.SetColumnValue("shipment_sub_org", p_dbrPtnr.GetColumnValue("sub_org"));
		dbrInput.SetColumnValue("shipment_ptnr_type", p_dbrPtnr.GetColumnValue("ptnr_type"));
		dbrInput.SetColumnValue("shipment_ptnr_id", p_dbrPtnr.GetColumnValue("ptnr_id"));
		
		p_Log.logDebug("Executing sql: " + strDeliverSql, 1);
		p_Log.logDebug("With input: " + dbrInput.toString(), 1);
		
		Vector vDeliveryList = TradeSphere.runSelectSql(strDeliverSql.toString(), dbrInput, p_eConnection);

		if (vDeliveryList == null || vDeliveryList.size() == 0) {
			p_Log.logDebug("Couldn't find a delivery Partner for this shipment Partner: " + p_dbrPtnr.GetKey().toString(), 10);
		}else {
			dbrDeliveryPtnr = (DBRecord) vDeliveryList.elementAt(0);
			dbrDeliveryPtnr.SetTableName("ems_exptx_ptnr");
			p_Log.logDebug("Found a delivery Partner: " + dbrDeliveryPtnr.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 4);
		return dbrDeliveryPtnr;

	}
	
	public static DBRecord getMatchingOrderPtnrForThisShipmentPtnr(DBRecord p_dbrPtnr, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "getMatchingOrderPtnrForThisShipmentPtnr()";
		p_Log.logEntry(methodName, 4);

		DBRecord dbrOrderPtnr = null;
		
		p_Log.logDebug("Looking for an Order Ptnr for this shipment Ptnr: " + p_dbrPtnr.toString(), 80);

		StringBuffer strShipmentSql = new StringBuffer("SELECT ems_exptx_ptnr.exptx_num, ems_exptx_ptnr.exptx_type, ems_exptx_ptnr.sub_org, ems_exptx_ptnr.ptnr_id, ems_exptx_ptnr.ptnr_type"); 
		strShipmentSql.append(" FROM ems_exptx, ems_exptx_ptnr");
		strShipmentSql.append(" WHERE ems_exptx.exptx_num = ems_exptx_ptnr.exptx_num"); 
		strShipmentSql.append(" AND ems_exptx.exptx_type = ems_exptx_ptnr.exptx_type");
		strShipmentSql.append(" AND ems_exptx.sub_org = ems_exptx_ptnr.sub_org");
		strShipmentSql.append(" AND ems_exptx_ptnr.ptnr_type = :delivery_ptnr_type");
		strShipmentSql.append(" AND ems_exptx_ptnr.ptnr_id = :delivery_ptnr_id");
		strShipmentSql.append(" AND ems_exptx.exptx_type = 'EXPTX_ORDER'");
		strShipmentSql.append(" AND ems_exptx.exptx_sub_type = 'ORDER'");
		strShipmentSql.append(" AND ems_exptx.sales_ord_num = (select e.sales_ord_num from ems_exptx e where e.exptx_num = :delivery_exptx_num AND e.sub_org = :delivery_sub_org"); 
		strShipmentSql.append(" AND e.exptx_type = 'EXPTX_SHIPMENT' AND e.exptx_sub_type = 'SHIPMENT')");
		
		DBRecord dbrInput = new DBRecord();
		dbrInput.SetColumnValue("delivery_exptx_num", p_dbrPtnr.GetColumnValue("exptx_num"));
		dbrInput.SetColumnValue("delivery_sub_org", p_dbrPtnr.GetColumnValue("sub_org"));
		dbrInput.SetColumnValue("delivery_ptnr_type", p_dbrPtnr.GetColumnValue("ptnr_type"));
		dbrInput.SetColumnValue("delivery_ptnr_id", p_dbrPtnr.GetColumnValue("ptnr_id"));

		
		

		p_Log.logDebug("Executing sql: " + strShipmentSql, 1);
		p_Log.logDebug("With input: " + dbrInput.toString(), 1);
		
		Vector vOrderList = TradeSphere.runSelectSql(strShipmentSql.toString(), dbrInput, p_eConnection);

		if (vOrderList == null || vOrderList.size() == 0) {
			p_Log.logDebug("Couldn't find an order Partner for this shipment Partner: " + p_dbrPtnr.GetKey().toString(), 10);
		}
		else {
			dbrOrderPtnr = (DBRecord) vOrderList.elementAt(0);
			dbrOrderPtnr.SetTableName("ems_exptx_ptnr");
			p_Log.logDebug("Found an order Partner: " + dbrOrderPtnr.GetKey().toString(), 10);
		}

		p_Log.logExit(methodName, 4);
		return dbrOrderPtnr;

	}

	public static boolean getApplyHoldPreExportNotification(DBRecord aEmsExptxItmRec, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getPreExportNotificationStatus()";
		p_Log.logEntry(methodName, 5);

		DBRecord dbrExptxItmRef = getItemRef(MotProperties.PRE_EXPORT_NOTIFICATION, aEmsExptxItmRec.GetKey(), p_contEmsExptx, p_Log);
		if(dbrExptxItmRef != null){
			String strItmRefType = (String) dbrExptxItmRef.GetColumnValueConvertNull("reference_type");
			String strItmRefValue = (String) dbrExptxItmRef.GetColumnValueConvertNull("reference_num");
			Timestamp strItmRefDate = (Timestamp) dbrExptxItmRef.GetColumnValueConvertNull("reference_date");
	
			p_Log.logDebug("strItmRefType: " + strItmRefType, 1);
			p_Log.logDebug("strItmRefValue: " + strItmRefValue, 1);
			p_Log.logDebug("strItmRefDate: " + strItmRefDate, 1);
			p_Log.logDebug("Date Comparision Resulted :   "+strItmRefDate.compareTo(new Timestamp(System.currentTimeMillis())), 10);

			// Apply Hold if Reference Type Pre Export notification is available without a date or after current date 
			if((strItmRefType!=null && strItmRefType.equalsIgnoreCase(MotProperties.PRE_EXPORT_NOTIFICATION) && strItmRefDate==null) 
			|| (strItmRefType!=null && strItmRefType.equalsIgnoreCase(MotProperties.PRE_EXPORT_NOTIFICATION)
			&& strItmRefDate!=null && (strItmRefDate.compareTo(new Timestamp(System.currentTimeMillis())) > 0))){
				return true;
			}
		}
		p_Log.logExit(methodName, 5);
		return false;
	}

	public static boolean isProdCtryEccnAvailable(DBRecord p_dbrItm, DBRecord p_dbrItmCtry, EntityConnection p_eConnection, LogUtil p_Log) throws Exception {
		String methodName = "isProdCtryEccnAvailable()";
		p_Log.logEntry(methodName, 1);

		String strECCN = null;
		String strSubECCN = null;	
		String strCtryCode = null;
		String strProdId = null;
		int iResult = 0;
		
		p_Log.logDebug("Getting ECCN from: " + p_dbrItmCtry.GetKey(), 10);

		if (p_dbrItm.GetColumnValue("prod_id") != null) {
			strProdId = (String) p_dbrItm.GetColumnValueConvertNull("prod_id");
		}
		
		if (p_dbrItmCtry.GetColumnValue("eccn_num") != null) {
			strECCN = (String) p_dbrItmCtry.GetColumnValueConvertNull("eccn_num");
		}
		
		if (p_dbrItmCtry.GetColumnValue("sub_eccn_num") != null) {
			strSubECCN = (String) p_dbrItmCtry.GetColumnValueConvertNull("sub_eccn_num");
		}
		
		if (p_dbrItmCtry.GetColumnValue("ctry_code") != null) {
			strCtryCode = (String) p_dbrItmCtry.GetColumnValueConvertNull("ctry_code");
		}
		
		p_Log.logDebug("Validating Eccn numm [" + strECCN + "] sub Eccn [" + strSubECCN + "] for item: " + p_dbrItmCtry.GetKey(), 5);
		
		StringBuffer strSql = new StringBuffer("");
		
		if((strSubECCN==null || strSubECCN.equals("")) && (strECCN == null || strECCN.equals(""))){
			strSql.append("SELECT COUNT(*) COUNT FROM ems_prod_ctry WHERE ctry_code = :ctry_code and prod_id = :prod_id");
		}else if(strSubECCN==null || strSubECCN.equals("")){
			strSql.append("SELECT COUNT(*) COUNT FROM ems_prod_ctry WHERE ctry_code = :ctry_code and prod_id = :prod_id and eccn_num = :eccn_num");
		}else if (strSubECCN!=null && strECCN!=null){
			strSql.append("SELECT COUNT(*) COUNT FROM ems_prod_ctry WHERE ctry_code = :ctry_code and prod_id = :prod_id and sub_eccn_num = :sub_eccn_num and eccn_num = :eccn_num");
		}else{
			return false;
		}
		
		p_Log.logDebug("Sql to Validate Eccn and Subeccn for item: " + strSql, 1);

		DBRecord dbr = new DBRecord();
		dbr.SetColumnValue("ctry_code", strCtryCode);
		dbr.SetColumnValue("prod_id", strProdId);
		if(strECCN!=null && !(strECCN.equals(""))){
			dbr.SetColumnValue("eccn_num", strECCN);
		}
		if(strSubECCN!=null && !(strSubECCN.equals(""))){
			dbr.SetColumnValue("sub_eccn_num", strSubECCN);
		}
		
		p_Log.logDebug("With Values: " + dbr, 1);

		Vector vResult = TradeSphere.runSelectSql(strSql.toString(), dbr, p_eConnection);

		if(vResult!=null && vResult.size() > 0){
			DBRecord dbrResult = (DBRecord) vResult.elementAt(0);
			iResult = ((Number)dbrResult.GetColumnValue("count")).intValue();
		}
		p_Log.logDebug("Count returned from sql: " + iResult, 1);
		
		p_Log.logExit(methodName, 1);
		
		if (iResult == 0){
			return false;
		}
		
		return true;
	}
	
	public static String getBillToCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getBillToCtry()";
		p_Log.logEntry(methodName, 4);

		return getPartnerCtry(MotProperties.PARTNER_TYPE_PTNR_BILL_TO, p_dbrItem, p_contEmsExptx, p_Log);
	}
	
	public static String getShipToCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getShipToCtry()";
		p_Log.logEntry(methodName, 4);

		return getPartnerCtry(MotProperties.PARTNER_TYPE_PTNR_SHIP_TO, p_dbrItem, p_contEmsExptx, p_Log);
	}
	
	public static String getSellingOUCtry(DBRecord p_dbrItem, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getSellingOUCtry()";
		p_Log.logEntry(methodName, 4);

		return getPartnerCtry(MotProperties.PARTNER_TYPE_PTNR_SELLING_OU, p_dbrItem, p_contEmsExptx, p_Log);
	}
	
	public static Vector<DBRecord> getMatchingEULicense(String export_ctry, String match_ptnr_id, String match_ptnr_type, String lga_code, String eccn_num, 
			String sub_eccn_num, Timestamp export_date, EntityConnection p_eConnection, LogUtil p_Log) throws Exception{

			//Form the sql to retrieve license
			StringBuffer strBuffSql = new StringBuffer("select l.lic_num, l.lic_type, l.lga_code, l.lic_category, l.lga_lic_num, le.lic_pd_id ");
			strBuffSql.append("from tse_lic l, tse_lic_pd le, tse_lic_psite lp ");
			strBuffSql.append("where le.sub_org = l.sub_org ");
			strBuffSql.append("and le.lic_num = l.lic_num ");
			strBuffSql.append("and le.lga_code = l.lga_code ");
			strBuffSql.append("and le.ctry_code = l.ctry_code ");
			strBuffSql.append("and le.lic_type = l.lic_type ");
			strBuffSql.append("and lp.sub_org = l.sub_org ");
			strBuffSql.append("and lp.lic_num = l.lic_num ");
			strBuffSql.append("and lp.lga_code = l.lga_code ");
			strBuffSql.append("and lp.ctry_code = l.ctry_code ");
			strBuffSql.append("and lp.lic_type = l.lic_type ");
			strBuffSql.append("and l.ctry_code = :export_ctry ");
			strBuffSql.append("and l.lga_code = :lga_code ");
			strBuffSql.append("and l.status = 'OPEN' ");
			strBuffSql.append("and l.effective_date <= :export_date ");
			strBuffSql.append("and l.expire_date >= :export_date ");
			strBuffSql.append("and lp.ptnr_type = :match_ptnr_type ");
			strBuffSql.append("and lp.ptnr_id = :match_ptnr_id ");
			strBuffSql.append("and le.eccn_num = :eccn_num ");
			strBuffSql.append("and DECODE(le.sub_eccn_num,'','null',le.sub_eccn_num) = DECODE(:sub_eccn_num,'','null',:sub_eccn_num)");
			
			DBRecord dbrSqlInput = new DBRecord();
			dbrSqlInput.SetColumnValue("match_ptnr_type", match_ptnr_type);
			dbrSqlInput.SetColumnValue("match_ptnr_id", match_ptnr_id);
			dbrSqlInput.SetColumnValue("eccn_num", eccn_num);
			dbrSqlInput.SetColumnValue("sub_eccn_num", sub_eccn_num);
			dbrSqlInput.SetColumnValue("export_ctry", export_ctry);
			dbrSqlInput.SetColumnValue("lga_code", lga_code);
			dbrSqlInput.SetColumnValue("export_date", export_date);
			
			p_Log.logDebug("Executing sql: " + strBuffSql.toString(), 1);
			p_Log.logDebug("With Values: " + dbrSqlInput.toString(), 1);
			Vector<DBRecord> vResultList = TradeSphere.runSelectSql(strBuffSql.toString(), dbrSqlInput, p_eConnection);
		
		return vResultList;
		
	}

	public static String getValidHTSValue(String p_strItmExpCtry, java.util.Date exportDate, EntityConnection p_eConnection, LogUtil p_Log ) throws Exception {
		
		String strHtsNum = null;
		String methodName = "getValidHTSValue";
		p_Log.logEntry(methodName, 4);

		p_Log.logDebug("Looking for HTS with [" + p_strItmExpCtry + "] CtryCode and Export Date : " + exportDate, 10);

		DBRecord dbrCtryHts = null;
		
		if(exportDate != null){
			
		String htsSearchSqlDesc  = "select hts_num from ems_ctry_hts where ctry_code = :ctry_code and sub_org = '100' and effective_beg_date <= :target_date and effective_end_date >= :target_date and ((imp_only_flg is null) or (imp_only_flg <> 'Y')) and ((deactivate_flg is null) or (deactivate_flg <> 'Y')) order by update_date desc";

		DBRecord dbr = new DBRecord();
		
		dbr.SetColumnValue("ctry_code", p_strItmExpCtry);
		dbr.SetColumnValue("target_date", exportDate);
	
		Vector vResultList = TradeSphere.runSelectSql(htsSearchSqlDesc, dbr, p_eConnection);
		
			p_Log.logDebug("Sql Query Result :  0 " , 1);
		if (vResultList != null && vResultList.size() > 0) {
			p_Log.logDebug("Sql Result :  "+vResultList.size() , 1);
			dbrCtryHts = (DBRecord) vResultList.elementAt(0);
			strHtsNum = (String) dbrCtryHts.GetColumnValue("hts_num");
		}
		
		}
		
		if(strHtsNum==null || strHtsNum.equalsIgnoreCase("")){
			
	    String htsSearchNoDateSqlDesc = "select hts_num from ems_ctry_hts where ctry_code = :ctry_code and sub_org = '100' and ((imp_only_flg is null) or (imp_only_flg <> 'Y')) and ((deactivate_flg is null) or (deactivate_flg <> 'Y')) order by update_date desc";
        
         DBRecord dbr = new DBRecord();
		
		dbr.SetColumnValue("ctry_code", p_strItmExpCtry);
		
	
		Vector vResultList = TradeSphere.runSelectSql(htsSearchNoDateSqlDesc, dbr, p_eConnection);
			p_Log.logDebug("Sql Query Result :  0 " , 1);
		if (vResultList != null && vResultList.size() > 0) {
			p_Log.logDebug("Sql Result :  "+vResultList.size() , 1);
			dbrCtryHts = (DBRecord) vResultList.elementAt(0);
			strHtsNum = (String) dbrCtryHts.GetColumnValue("hts_num");
		}
		
		}
		p_Log.logDebug("Fetched HTS [" + strHtsNum + "] with CtryCode ["+p_strItmExpCtry+"]and Export Date [ " + exportDate+"]", 10);
		return strHtsNum;
	}

            	//Phase2-ICW
	/**
	 * Gets child records from a container for a given parent record and child table name
	 */
	public static Vector getChildRecords(String p_strChildTableName, DBRecord p_dbrParent, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getChildRecords()";
		p_Log.logEntry(methodName, 5);

		Vector vChildList = null;

		p_Log.logDebug("Looking for records in [" + p_strChildTableName + "] for Parent: " + p_dbrParent.GetKey(), 5);

		vChildList = p_contEmsExptx.GetChildRecords(p_dbrParent.GetKey(), p_strChildTableName);

		if (vChildList != null && vChildList.size() > 0) {
			p_Log.logDebug("Found " + vChildList.size() + " child records in [" + p_strChildTableName + "] for Parent: " + p_dbrParent.GetKey(), 3);
		} else {
			p_Log.logDebug("No child records found in [" + p_strChildTableName + "] for Parent: " + p_dbrParent.GetKey(), 3);
			vChildList = new Vector();
		}

		p_Log.logExit(methodName, 5);
		return vChildList;
	}

	/**
	 * Copies a license line record from ems_exptx_itm_ld_lic table to mot_exptx_itm_ld_lic table
	 */
	public static void copyLicLineToMot(DBRecord p_ldLicRecord, EntityContainer p_aContainer, LogUtil p_Log) throws Exception {
		String methodName = "copyLicLineToMot()";
		p_Log.logEntry(methodName, 5);

		if (p_ldLicRecord == null) {
			p_Log.logDebug("Source license record is null, skipping copy operation", 5);
			p_Log.logExit(methodName, 5);
			return;
		}

		p_Log.logDebug("Copying license line from ems_exptx_itm_ld_lic to mot_exptx_itm_ld_lic for record: " + p_ldLicRecord.GetKey().toString(), 5);

		// Create a new record for mot_exptx_itm_ld_lic table
		DBRecord dbrMotLicLine = new DBRecord("mot_exptx_itm_ld_lic");

		// Copy all relevant column values from the source record
		// Primary key fields
		dbrMotLicLine.SetColumnValue("exptx_num", p_ldLicRecord.GetColumnValue("exptx_num"));
		dbrMotLicLine.SetColumnValue("exptx_type", p_ldLicRecord.GetColumnValue("exptx_type"));
		dbrMotLicLine.SetColumnValue("sub_org", p_ldLicRecord.GetColumnValue("sub_org"));
		dbrMotLicLine.SetColumnValue("item_num", p_ldLicRecord.GetColumnValue("item_num"));
		dbrMotLicLine.SetColumnValue("ctry_code", p_ldLicRecord.GetColumnValue("ctry_code"));
		

		// License information fields
		dbrMotLicLine.SetColumnValue("lic_applied", p_ldLicRecord.GetColumnValue("lic_applied"));
		dbrMotLicLine.SetColumnValue("lic_type", p_ldLicRecord.GetColumnValue("lic_type"));
		dbrMotLicLine.SetColumnValue("lga_code", p_ldLicRecord.GetColumnValue("lga_code"));
		dbrMotLicLine.SetColumnValue("lic_applied_date", p_ldLicRecord.GetColumnValue("lic_applied_date"));
		dbrMotLicLine.SetColumnValue("lic_applied_by", p_ldLicRecord.GetColumnValue("lic_applied_by"));
		dbrMotLicLine.SetColumnValue("lic_category", p_ldLicRecord.GetColumnValue("lic_category"));
		dbrMotLicLine.SetColumnValue("lic_pd_id", p_ldLicRecord.GetColumnValue("lic_pd_id"));

	             p_Log.logDebug("Inserting license line record into mot_exptx_itm_ld_lic: " + dbrMotLicLine.toString(), 30);

                          /*
                          // Use a container that is defined for mot_exptx_itm_ld_lic table
	             EntityContainer motLicContainer = EntityContainer.getContainerForTable("mot_exptx_itm_ld_lic");

		// Check if record already exists to avoid duplicates
		DBRecord dbrFoundMotLicLine = motLicContainer.FindRecord(dbrMotLicLine.GetKey());
		if (dbrFoundMotLicLine == null) {
			p_aContainer.InsertRecord(dbrMotLicLine);
			p_Log.logDebug("Successfully copied license line to mot_exptx_itm_ld_lic table", 5);
		} else {
			p_Log.logDebug("License line record already exists in mot_exptx_itm_ld_lic table, skipping insert", 5);
		}
                            */
		p_Log.logExit(methodName, 5);
	}

	/**
	 * Checks if the order is at ICW location by examining the ems_exptx_ptnr_lnk table
	 * for PTNR_ICW location tag
	 */
	public static boolean isOrderAtICWLocation(DBRecord p_dbrItem, EntityContainer p_aContainer, LogUtil p_Log) throws Exception {
		String methodName = "isOrderAtICWLocation()";
		p_Log.logEntry(methodName, 5);

		boolean isAtICW = false;
		Vector vPtnrLnkList = null;

		if (p_dbrItem == null) {
			p_Log.logDebug("Item record is null, returning false", 5);
			p_Log.logExit(methodName, 5);
			return false;
		}

		p_Log.logDebug("Checking if order is at ICW location for item: " + p_dbrItem.GetKey().toString(), 5);

		try {
			// Get all partner link records
			vPtnrLnkList = p_aContainer.GetRecordsByTableName("ems_exptx_ptnr_lnk");

			if (vPtnrLnkList != null && vPtnrLnkList.size() > 0) {
				p_Log.logDebug("Found " + vPtnrLnkList.size() + " partner link records", 10);

				for (int i = 0; i < vPtnrLnkList.size(); i++) {
					DBRecord dbrPtnrLnk = (DBRecord) vPtnrLnkList.get(i);
					String strPtnrLnkId = (String) dbrPtnrLnk.GetColumnValue("ptnr_lnk_id");
					String strItemNum = (String) p_dbrItem.GetColumnValue("item_num");

					// Check if this partner link record is for the current item
					if (strPtnrLnkId != null && strPtnrLnkId.equals(strItemNum)) {
						String strLocation = (String) dbrPtnrLnk.GetColumnValue("user_varchar_5");
						
						p_Log.logDebug("Found partner link for item " + strItemNum + " with user_varchar_5 value: " + strLocation, 10);

						// Check if the partner type indicates ICW location
						if (MotProperties.PARTNER_TYPE_PTNR_ICW.equals(strLocation)) {
							p_Log.logDebug("Order is at ICW location - found PTNR_ICW partner type for item: " + strItemNum, 5);
							isAtICW = true;
							break;
						}
					}
				}
			} else {
				p_Log.logDebug("No partner link records found", 5);
			}

		} catch (Exception e) {
			p_Log.logDebug("Error checking ICW location: " + e.getMessage(), 1);
			throw e;
		}

		p_Log.logDebug("Order at ICW location result: " + isAtICW, 5);
		p_Log.logExit(methodName, 5);
		return isAtICW;
	}
	//End Phase2
}
