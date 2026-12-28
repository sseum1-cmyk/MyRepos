package com.mot.ts.util;

import java.util.Date;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;

/**
 * <pre>
 *  This utility class will be configured to run on both order and shipment policies
 *  and will be scheduled to run on hourly basis.
 *  The class will help re-run export determination for the Orders/Shipments which 
 *  have customer details on the transaction but the customer interface has not interfaced
 *  the details due to some delay.
 *
 *  <b>Log group:</b> <Mot_Resubmit_Orders_On_Hold, mot_rooh> <b>Log level:</b> 1
 *
 *  DEBUGGING INFO
 *  --------------
 *  To debug this class enable logging on for the "Extension Engine" server
 *	Add Log Group "Mot_Resubmit_Orders_On_Hold (mot_rooh)"
 *	Logging output is captured in the ExtensionEngine_<date_time_stamp>.log file
 *
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      06/25/2019   Initial creation
 *
 */
public class ResubmitOrdersOnHold {
	
	private static LogUtil m_log;
	private static String m_ClassName = ResubmitOrdersOnHold.class.getName();
	private static EntityConnection aConnection;
		
	static {

		try {
			m_log = new LogUtil("mot_rooh", m_ClassName);
			
		} catch (Exception e) {
			e.printStackTrace();
		}

	}
	
	public static  void reprocess(){		
		try {
			
			// Get Connection
			aConnection = EntityManager.GetDatabaseConnection();
			DBRecord dbrExptx = new DBRecord("ems_exptx");
			String GET_ORDERS_ON_HOLD_SQL = "select distinct e.exptx_num, e.exptx_type, e.sub_org, e.status from ems_exptx e, ems_exptx_rex_msg erm where erm.msg_id in (5000,153) and e.exptx_num = erm.exptx_num and e.status = 'HOLD' and e.last_modified_date > sysdate - 1";
			Vector vList = TradeSphere.runSelectSql(GET_ORDERS_ON_HOLD_SQL, dbrExptx, aConnection);
			
			if(vList!=null){
				for(int i=0;i<vList.size();i++){
					 
					
					boolean recordExists = false;
					
					DBRecord dbrElement = (DBRecord) vList.elementAt(i);
					DBRecordKey dbrElementKey = new DBRecordKey();
					dbrElementKey.SetTableName("ems_exptx");
					dbrElementKey.SetColumnValue("exptx_num", dbrElement.GetColumnValue("exptx_num"));
					dbrElementKey.SetColumnValue("exptx_type", dbrElement.GetColumnValue("exptx_type"));
					dbrElementKey.SetColumnValue("sub_org", dbrElement.GetColumnValue("sub_org"));
					
					m_log.logDebug("Order Number to Resubmit  "+dbrElement.GetColumnValue("exptx_num"), 10);
					m_log.logDebug("dbrElement.GetKey() :  "+dbrElementKey.GetKey(), 10);
					recordExists = DBRecord.RecordExists((DBRecordKey)dbrElementKey.GetKey(), aConnection);
					if(recordExists){
						dbrExptx = DBRecord.Retrieve((DBRecordKey)dbrElementKey.GetKey(), aConnection);
						
						dbrExptx.SetColumnValue("STATUS","RESUBMIT");
						dbrExptx.SetColumnValue("REPROCESS_STATUS","On Hold due to Missing Partner Details in ems_ptnr");
						dbrExptx.SetColumnValue("REPROCESS_NOTE","Resubmit transaction to check if partner details have later interfaced");
						dbrExptx.SetColumnValue("REPROCESS_DATE",new Date());
						TradeSphere.runUpdateSql(dbrExptx, aConnection);
					}
				}
			}
			// Free connection
			EntityManager.FreeConnection(aConnection);

		} catch (Exception e) {
    		e.printStackTrace();
	        m_log.logError(e, 1);
		}
	}
}
