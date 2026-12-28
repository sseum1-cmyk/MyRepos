package com.mot.ts.util;

import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;

/**
 * <pre>
 * 	Helper class used by various custom rules and contains common methods.
 *  
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    predrags	  05/23/2013   Initial version
 * <pre>
 */


public class BusinessUtilOrdChg {

	private static String strMotExptxPtnrSql = "select * from mot_exptx_ptnr where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
	
	private static String strMotExptxPtnrLnkSql = "select * from mot_exptx_ptnr_lnk where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org ";
	
	public static DBRecord getItemPartnerTemp(String p_strPtnrType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, EntityConnection p_Connection, LogUtil p_Log) throws Exception {
		String methodName = "getItemPartnerTemp()";
		p_Log.logEntry(methodName, 5);

		String strPtnrType;
		String strPtnrLnkId;
		String strPtnrId = null;
		Vector<DBRecord> vPtnrLnkList;
		DBRecord dbrExptxPtnrLnk;
		DBRecord dbrExptxPtnr;

		p_Log.logDebug("Getting Item partner Temp [" + p_strPtnrType + "] for item: " + (String)p_dbrItem.GetColumnValue("item_num") , 5);

		
		vPtnrLnkList = TradeSphere.runSelectSql(strMotExptxPtnrLnkSql, p_dbrItem, p_Connection);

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
			dbrExptxPtnr = getTransactionPartnerTemp(p_strPtnrType, p_dbrItem, p_contEmsExptx, p_Connection, p_Log);
		}
		else {
			//Found the partner through partner link, just get the ptnr record from ems_exptx_ptnr using the ptnr_id
			p_Log.logDebug("Got ptnr lnk ptnr_id: " + strPtnrId, 5);
			dbrExptxPtnr = getTransactionPartnerUsingIdTemp(p_strPtnrType, strPtnrId, p_contEmsExptx, p_Log);
		}

		p_Log.logExit(methodName, 5);
		return dbrExptxPtnr;

	}


	private static DBRecord getTransactionPartnerTemp(String p_strPtnrType, DBRecord p_dbrItem, EntityContainer p_contEmsExptx, EntityConnection p_Connection, LogUtil p_Log) throws Exception {
		String methodName = "getTransactionPartnerTemp()";
		p_Log.logEntry(methodName, 5);

		String strPtnrType;
		Vector<DBRecord> vPtnrList;
		DBRecord dbrExptxPtnr;
		DBRecord dbrFoundPtnr = null;


		p_Log.logDebug("Getting transaction ptnr type in Order's temp table:  " + p_strPtnrType, 5);

		vPtnrList = TradeSphere.runSelectSql(strMotExptxPtnrSql, p_dbrItem, p_Connection);
		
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

	//this method is copy from BusinessUtils.java com.mot.ts.util.BusinessUtils method getTransactionPartnerUsingId() is private
	private static DBRecord getTransactionPartnerUsingIdTemp(String p_strPtnrType, String p_strPtnrId, EntityContainer p_contEmsExptx, LogUtil p_Log) throws Exception {
		String methodName = "getTransactionPartnerUsingIdTemp()";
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
}
