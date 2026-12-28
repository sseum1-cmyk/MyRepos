package com.mot.ts.process;

import java.sql.Timestamp;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.smartelink.SLClientConnection;
import vastera.core.smartelink.SLService;
import vastera.exportcompliance.integration.API;

import com.mot.ts.MotProperties;
import com.mot.ts.integration.TransactionAPI;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 ************************************************************************************
 *  <pre>
 *   Helper class used to Re-run Export Determination for Order/Shipments to release PRE_EXPORT_NOTIFICATION Hold
 * 
 *  
 *  Log group: Log Group Mot_reprocess_export_determination , mot_rped
 *  Log level: 1+
 *
 *  Runs under: TradeSphere Extension Engine server
 *  Log File: ExtensionEngine_<date_time_stamp>.log
 *   
 *   <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      02/14/2013   Initial creation
 *  </pre>
 ************************************************************************************
 */
public class ReprocessExportDetermination {
	private static LogUtil m_Log;
	private static String m_ClassName = ReprocessExportDetermination.class.getName();
	private static API aProxy; 
	protected static SLClientConnection m_tsConnection;
	
    static {

		try {
			m_Log = new LogUtil(MotProperties.REPROCESS_EXPORT_DETERMINATION_LOG_GRP, m_ClassName);
			m_tsConnection = new SLService("ComplianceEngine", null);
			aProxy = new API();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

    public ReprocessExportDetermination() throws Exception {
	   super();
	}
    
    public void ReprocessTransactions(){
		String methodName = "ReprocessExportDetermination()";
		m_Log.logEntry(methodName,1);
		
		StopWatch timer = new StopWatch();
		timer.start();
		EntityConnection aConnection = null;
		EntityContainer aContainer = null;

		try {	

			// Get Connection
			aConnection = EntityManager.GetDatabaseConnection();
			
			//Re-process transactions with PRE_EXPORT_NOTIFICATION Holds
			m_Log.logDebug("Looking for Order/Shipment items with PRE_EXPORT_NOTIFICATION Holds", 10);

			DBRecord dbrItm = null;
			StringBuffer strSql = new StringBuffer("SELECT ems_exptx.exptx_num, ems_exptx.exptx_type, ems_exptx.sub_org, ems_exptx.status FROM ");
						strSql.append("ems_exptx_itm_ref ems_exptx_itm_ref , ems_exptx ems_exptx WHERE ");
						strSql.append("ems_exptx_itm_ref.exptx_num = ems_exptx.exptx_num AND ");
						strSql.append("ems_exptx_itm_ref.exptx_type = ems_exptx.exptx_type AND ");
						strSql.append("ems_exptx_itm_ref.sub_org = ems_exptx.sub_org AND ");
						strSql.append("ems_exptx_itm_ref.reference_type = :reference_type AND ");
						strSql.append("ems_exptx_itm_ref.reference_date <= :reference_date AND ");
						strSql.append("ems_exptx.status = :status");
						
			m_Log.logDebug("Executing sql: " + strSql, 10);
			DBRecord dbrRecord = new DBRecord();
			dbrRecord.SetColumnValue("reference_type", MotProperties.PRE_EXPORT_NOTIFICATION);
			dbrRecord.SetColumnValue("reference_date", new Timestamp(System.currentTimeMillis()));
			dbrRecord.SetColumnValue("status", MotProperties.STATUS_HOLD);
			Vector vList = TradeSphere.runSelectSql(strSql.toString(), dbrRecord, aConnection);

			if (vList == null || vList.size() == 0) {
				m_Log.logDebug("Couldn't find an Order/Shipment item with : PRE_EXPORT_NOTIFICATION Holds" , 10);
			}
			else {
				for(int i=0;i<vList.size();i++){
					dbrItm = (DBRecord) vList.elementAt(i);
					
					if(dbrItm!=null){
						m_Log.logDebug("Found an Order/Shipment item: " + dbrItm.toString(), 10);
						
						/*//Change the Order/Shipment to Re-Submit the transaction.
						DBRecord updateExptxRecord = new DBRecord();
						updateExptxRecord.SetColumnValue("exptx_num", dbrItm.GetColumnValue("exptx_num"));
						updateExptxRecord.SetColumnValue("exptx_type", dbrItm.GetColumnValue("exptx_type"));
						updateExptxRecord.SetColumnValue("sub_org", dbrItm.GetColumnValue("sub_org"));
						updateExptxRecord.SetColumnValue("status", MotProperties.STATUS_RESUBMIT);
						
						StringBuffer updateExptxSQL = new StringBuffer("update ems_exptx set status = :status where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org");
						TradeSphere.runUpdateDeleteSql(updateExptxSQL.toString(), updateExptxRecord, aConnection);
						//Assumption is that the Order/Shipment processing queue is running all the time and would pickup shipments to reprocess.
						//Not a solution but just an alternative approach. Should reconsider if we can actually re-run export determination.
						*/

						//Actual solution implmeneted below which directly calls export determination re-run.
						DBRecordKey dbExptxKey = new DBRecordKey();
						dbExptxKey.SetTableName("ems_exptx");
						dbExptxKey.SetColumnValue("exptx_num", dbrItm.GetColumnValue("exptx_num"));
						dbExptxKey.SetColumnValue("exptx_type", dbrItm.GetColumnValue("exptx_type"));
						dbExptxKey.SetColumnValue("sub_org", dbrItm.GetColumnValue("sub_org"));
						
						m_Log.logDebug("ReProcessing Transaction - Invoking Export Determination: " + dbExptxKey.GetKey(), 10);
						aProxy.ExportDetermination(dbExptxKey.GetKey(), true, aConnection);
						m_Log.logDebug("ReProcessed Transaction - Completed Processing Export Determination: " + dbExptxKey.GetKey(), 10);
					}
				}
			}

		}catch(Exception e){
			e.printStackTrace();
		}
		

    }
	

}
