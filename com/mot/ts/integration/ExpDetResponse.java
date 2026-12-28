
package com.mot.ts.integration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Vector;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.Date;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.utils.BusinessKey;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  Log group: mot_edr
 *  Log level: 1+
 *
 *  Runs under: TradeSphere Admin Service
 *  Log File: AdminServer_<date_time_stamp>.log
 *  
 *   This class holds the method for customizing the TradeSphere export determination response.
 *   TradeSphere's HOLD response will be customized based on the configurations setup in the
 *   client type table. And status will be identified for each item.
 *   
 *   If the incoming status is OPEN then no need to customize so all the items will be set to OPEN status.
 *   
 *   If incoming status is HOLD and configurations doesn't exist for the policy then the incoming status will be sent 
 *   as the response and no item level status will be sent. 
 *      
 *   &lt;b&gt;Detailed design reference:&lt;/b&gt; 3.3.11
 *      
 *  &lt;/b&gt;Maintenance History:&lt;/b&gt;;
 *     By          Date       Comments
 *     ----------------------------------------------------------------------
 *     c1406c      06/05/2006  Intial creation
 *     rkrishn1    01/02/2009  Added logic for capturing forwarder's info
 *                             from ems_exptx_ptnr table where ptnr_type = 'PTNR_FORWARDER'
 *     rkrishn1    02/03/2009  Added logic to populate header and line level hold code and
 *                             hold code descriptions.
 *     rkrishn1    02/16/2009  Added logic to load transaction and line level hold code
 *                             and descriptions.
 *     rkrishn1    03/05/2009  Removed the logic that put all lines on hold when the
 *                             transaction status = hold.
 *     rkrishn1    03/10/2009  Added logic to send delivery id for both shipments and 
 *                             order deliveries.
 * 		bmwt63 SG08 Adding Catch block to avoid Detection of Error Condition Without Action
 * <pre>
 *  @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 * </pre>
 */

public class ExpDetResponse {


  private static HashMap<String,HashMap<String, String>> m_ConfigMap;


  private static ArrayList<String> m_PolicyList;

  private static String m_ClassName = ExpDetResponse.class.getName();

  private static LogUtil m_Log;

  static {

    try {
      m_Log = new LogUtil(MotProperties.EXPDET_RESPONSE_LOG_GRP, m_ClassName);
      loadConfigurationData();
    } catch (Exception e) {
      e.printStackTrace();
    }

  }


  public static TransactionResult getCustomResponse(DBRecordKey exptx_key,
      String incoming_status) throws Exception {

    String methodName = "getCustomResponse()";

    EntityConnection oCon = null;
    EntityContainer exptx_cont;

    String tablesToLoad[] = { "ems_exptx", "ems_exptx_itm", "ems_exptx_rex",
        "ems_exptx_rex_msg", "ems_exptx_ptnr", "ems_exptx_itm_ld", "ems_exptx_itm_ld_lic" };
    Vector<DBRecord> exptx_rex_list = new Vector<DBRecord>();
    ArrayList<DBRecord> failed_exptx_rex = new ArrayList<DBRecord>();
    ArrayList<String> item_list = new ArrayList<String>();
    ArrayList<String> item_open_list = new ArrayList<String>();

    HashMap<String, LineHold> itemsOnHoldMap = new HashMap<String, LineHold>();
    HashMap<String, List<LicenseDetails>> licenseDetailsMap = new HashMap<String, List<LicenseDetails>>();
    
    
    StopWatch timer = new StopWatch();
    String policy;
    TransactionResult tr;
    DBRecord HeaderRec;

    m_Log.logEntry(methodName, 1);

    timer.start();

    m_Log.logDebug(
        "Customizing response for: " + exptx_key.GetKey().toString(), 1);

    // Create the Transaction Result object that will be sent as the
    // response
    tr = new TransactionResult((String) exptx_key.GetColumnValue("exptx_type"),
        (String) exptx_key.GetColumnValue("exptx_num"), (String) exptx_key
            .GetColumnValue("sub_org"));

    // Set the transaction level status to OPEN to start with
    tr.setTransStatus(MotProperties.STATUS_OPEN);

    // Set the line hold exists to FALSE to begin with
    tr.setLineHoldExists(false);

    try {
      oCon = EntityManager.GetDatabaseConnection();


      exptx_cont = new EntityContainer(exptx_key.GetTableName(), oCon
          .GetConnectionPoolName(), oCon.GetSchemaId());
      exptx_cont.SetPrefferedConnection(oCon);
      exptx_cont.SetKey(exptx_key, false);
      exptx_cont.EnsureLoaded(tablesToLoad);

      // Get the ems_exptx record
      HeaderRec = exptx_cont.FindRecord(exptx_key);

      // Send delivery ID back
      String exptxType = (String)exptx_key.GetColumnValue("exptx_type");
      String exptxSubType = null;
    
       if (HeaderRec != null)
        exptxSubType = (String) HeaderRec.GetColumnValue("exptx_sub_type");




      if (exptxType != null)
      {
        if (exptxType.equals(MotProperties.SHIPMENT))
        {
        	/*String strAirBillNumber = (String) HeaderRec.GetColumnValue("airbill_num");
        	if (strAirBillNumber!=null && !(strAirBillNumber.trim().equals(""))){
        		tr.setTrackingDetails(populateTrackingDetails(exptx_cont, HeaderRec, exptx_key));
        		m_Log.logDebug("Setting Tracking Details for SHIPMENT transaction: "+tr.getTrackingDetails().toString(), 10);
        	}else{
        		m_Log.logDebug("No Tracking Details for SHIPMENT transaction as airbill_num got is NULL", 10);
        	}*/
        	
            tr.setDeliveryId((String) HeaderRec.GetColumnValue("user_varchar_5"));


            m_Log.logDebug("Setting delivery ID for SHIPMENT transaction: "
                + tr.getDeliveryId(), 1);
        } else if (exptxType.equals(MotProperties.ORDER) && 

                    (exptxSubType != null && exptxSubType.equals(MotProperties.DELIVERY)))
        {
            tr.setDeliveryId((String) HeaderRec.GetColumnValue("exptx_num"));

            m_Log.logDebug("Setting delivery ID for Order+Delivery transaction: "
                + tr.getDeliveryId(), 1);
        }
      }

      // Initially assign all the items to the open list and later as we
      // find hold items they will be removed from this list
      item_list = getItemList(exptx_cont, exptx_key);
      for (int i = 0; i < item_list.size(); i++) {
        item_open_list.add(item_list.get(i));
      }

      m_Log.logDebug("Total number of items: " + item_open_list.size(), 1);

      /*
       * Forwarders logic - Start
       */
     /* Vector<DBRecord> ems_exptx_ptnr_list = exptx_cont
          .GetRecordsByTableName("ems_exptx_ptnr");

      m_Log.logDebug("Getting forwarder's details: row count: " +
          ems_exptx_ptnr_list.size(), 1);

      for (int i = 0; i < ems_exptx_ptnr_list.size(); i++) {
        DBRecord dbr = (DBRecord) ems_exptx_ptnr_list.get(i);

        if (dbr.GetColumnValue("ptnr_type").equals("PTNR_FORWARDER")) {
          Object dummy;
          dummy = dbr.GetColumnValue("PTNR_ID");
          tr.setForwarderID(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("NAME_1");
          tr.setForwarderName(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("ADDRESS_1");
          tr.setForwarderAddr1(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("ADDRESS_2");
          tr.setForwarderAddr2(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("ADDRESS_3");
          tr.setForwarderAddr3(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("CITY");
          tr.setForwarderCity(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("STATE_CODE");
          tr.setForwarderState(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("POSTAL_CODE");
          tr.setForwarderZip(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("CTRY_CODE");
          tr.setForwarderCountryCode(dummy == null ? "" : dummy.toString());

          dummy = dbr.GetColumnValue("CTRY_NAME");
          tr.setForwarderCountryName(dummy == null ? "" : dummy.toString());

          break;
        }
      }*/

      /*
       * Forwarders logic - End
       */

      // If the incoming/TradeSphere status is OPEN then all the line
      // items will be added to the open line list
      if (incoming_status.equals(MotProperties.STATUS_OPEN)) {

        m_Log.logDebug("Incoming transaction status is OPEN", 1);

        tr.setLineOpenList(getLineOpenList(item_open_list, exptx_cont,
            exptx_key));

        return tr;
      }

      exptx_rex_list = exptx_cont.GetChildRecords(exptx_key, "ems_exptx_rex");

      m_Log.logDebug("Total number of rex records: " + exptx_rex_list.size(), 1);

      failed_exptx_rex = getFailedRex(exptx_rex_list);

      m_Log.logDebug("Total number of failed rex records: " +
          failed_exptx_rex.size(), 1);

      policy = getPolicy(exptx_rex_list);
      m_Log.logDebug("Policy executed on the transaction: " + policy, 1);

      // Check to see if configuration exists for the executed policy
     
     if (!m_PolicyList.contains(policy)) {

        // Configuration doesn't exist so need to customize the response
        m_Log.logDebug("No need to customize the response since " +
            "configuration doesn't exist for policy: " + policy, 1);

        // Set the transaction status to incoming status
        tr.setTransStatus(incoming_status);

        return tr;
      } 

      for (int i = 0; i < failed_exptx_rex.size(); i++) {

        DBRecord dbr = (DBRecord) failed_exptx_rex.get(i);

        String rule = (String) dbr.GetColumnValue("display_rule_name");
        String key = policy + rule;

        m_Log.logDebug("Processing rule: " + rule, 1);

        if (m_ConfigMap.containsKey(key)) {

          HashMap<String, String> m_ConfigValueMap = (HashMap<String, String>) m_ConfigMap.get(key);
          String holdCode = (String) m_ConfigValueMap.get("user_varchar_1");

          String status = (String) m_ConfigValueMap.get("status");

          m_Log.logDebug("Failed rule: " + rule + ":: configured status:: " +
              status + " Hold Code :: "+holdCode, 1);
          
          if (status.equals("NO_HOLD")) {
            continue;
          }

          if (status.equals("LINE_HOLD")) {
            tr.setLineHoldExists(true);

            ArrayList<String> al = getLineHoldInfo(dbr, exptx_cont);

            for (int j = 0; j < al.size(); j++) {
              String item_num = (String) al.get(j);

              m_Log.logDebug("HOLD Line item: " + item_num, 1);

              // Remove this item from the open item list
              item_open_list.remove(item_num);

              LineHold lineHold = (LineHold) itemsOnHoldMap.get(item_num);
              if (lineHold == null) {
                lineHold = new LineHold();
                lineHold.setLineId(item_num);
                itemsOnHoldMap.put(item_num, lineHold);
              }
              
              // We are not sending the hold description if the hold code is
              // blank for whatever reason.
              if (holdCode != null) {
                Hold hold = new Hold();
                hold.setCode(holdCode);
                hold.setDescription(rule);
                lineHold.getHoldsList().add(hold);

                m_Log.logDebug("Line #: " + item_num + ", Hold code: " +
                    hold.getCode() + ", description: " + rule, 1);



              } else
                m_Log.logDebug("Rule: [" + rule + "] has no hold code defined",
                    1);
            }

          } else {
            tr.setTransStatus(MotProperties.STATUS_HOLD);

            // Get hold code and description
            if (holdCode != null) {
              Hold hold = new Hold();
              hold.setCode(holdCode);
              hold.setDescription(rule);

              tr.getTransactionHolds().add(hold);
            }
          }
        } else {
          String msg = "No configuration found for the failed rule, "
              + "transaction status will be set to HOLD";
          m_Log.logDebug(msg, 1);

          tr.setTransStatus(MotProperties.STATUS_HOLD);
          // It was decided not to send the hold code and description
          // under this scenario.
          // The clients would see the transaction on hold with no reasons
/*
          Hold hold = new Hold();
          hold.setCode("UNKNOWN");
          hold.setDescription("No configuration found for rule: " + key);
          tr.getTransactionHolds().add(hold);
*/
        }
      }

      if (tr.m_TransStatus.equals(MotProperties.STATUS_HOLD) ||
          tr.m_TransStatus.equals(MotProperties.STATUS_OPEN)) {

        tr.setLineOpenList(getLineOpenList(item_open_list, exptx_cont,
            exptx_key));

        if (tr.lineHoldExists()) {

          tr.setLineHoldList(getLineHoldList(itemsOnHoldMap, exptx_cont,
              exptx_key));
        }
        
      }

      m_Log.logDebug("Total number of OPEN items: " + item_open_list.size(), 1);

      m_Log.logDebug("Total number of HOLD items: " + itemsOnHoldMap.size(), 1);
      // Convert the transaction hold array list data into holds array for the
      // serializer
      tr.setHeaderHolds(tr.getTransactionHolds());
      return tr;

    } finally {
      timer.stop();
      EntityManager.FreeConnection(oCon);


      m_Log.logPerform("Total time to customize the response for transaction " +
          exptx_key.toString(), timer, 1);

      m_Log.logExit(methodName, 1);
    }
  }


  private static void loadConfigurationData() throws Exception {
    String methodName = "loadConfigurationData()";

    Vector<DBRecord> result = new Vector<DBRecord>();
    EntityConnection oCon = null;
    String sql = "select client_type_group, client_type_value, "
        + "alt_value, user_varchar_1 " + "from ems_clienttype_value "
        + "where sub_org = :sub_org " + "and client_type = :client_type";

    m_Log.logEntry(methodName, 1);

    try {
      oCon = EntityManager.GetDatabaseConnection();
      DBRecord dbr = new DBRecord("ems_clienttype_value");
      dbr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);

      dbr
          .SetColumnValue("client_type",
              MotProperties.EXPDET_RESPONSE_CLNT_TYPE);

      result = TradeSphere.runSelectSql(sql, dbr, oCon);

      m_Log.logDebug("Total entries in type table: " + result.size(), 1);

      m_ConfigMap = new HashMap<String,HashMap<String, String>>();
      m_PolicyList = new ArrayList<String>();

      String policy;
      String rule;
      HashMap<String, String> m_ConfigValueMap;

      for (int i = 0; i < result.size(); i++) {
        DBRecord db = (DBRecord) result.elementAt(i);
        policy = (String) db.GetColumnValue("client_type_group");
        rule = (String) db.GetColumnValue("client_type_value");

        m_ConfigValueMap = new HashMap<String, String>();
        m_ConfigValueMap.put("status", (String) db.GetColumnValue("alt_value"));


        m_ConfigValueMap.put("user_varchar_1", (String) db
            .GetColumnValue("user_varchar_1"));

        m_ConfigMap.put(policy + rule, m_ConfigValueMap);

        if (!m_PolicyList.contains(policy)) {
          m_PolicyList.add(policy);
        }
      }
     // SG08 - Start
    } catch (Exception e) {
    	e.printStackTrace();
    	throw new Exception(e.getMessage());
	}
    //SG08 - End
    finally {
      EntityManager.FreeConnection(oCon);
    }

    m_Log.logExit(methodName, 1);
  }


  private static ArrayList<String> getItemList(EntityContainer exptx_cont,
      DBRecordKey exptx_key) throws Exception {
    String methodName = "getItemList()";
    m_Log.logEntry(methodName, 1);

    ArrayList<String> item_list = new ArrayList<String>();
    Vector<DBRecord> exptx_itm_list = exptx_cont.GetChildRecords(exptx_key,
        "ems_exptx_itm");

    for (int i = 0; i < exptx_itm_list.size(); i++) {
      item_list.add((String) ((DBRecord) exptx_itm_list.elementAt(i))
          .GetColumnValue("item_num"));
    }

    m_Log.logExit(methodName, 1);

    return item_list;
  }


  private static LineOpen[] getLineOpenList(ArrayList<String> item_list,
      EntityContainer exptx_cont, DBRecordKey exptx_key) throws Exception {
    String methodName = "getLineOpenList()";
    m_Log.logEntry(methodName, 1);
    List<LineOpen> lineOpenArrayList = new ArrayList<LineOpen>();
    
    for (int i = 0; i < item_list.size(); i++) {
      Object line_num = getLineNumber((String) item_list.get(i), exptx_cont,
          exptx_key);
      ArrayList<LicenseDetails> line_License = getLineLicenses((String) item_list.get(i), exptx_cont,
              exptx_key);
      
      if (line_num != null && !(line_num.equals(""))){
    	  LineOpen lineOpen = new LineOpen();
    	  lineOpen.setLineId((String) item_list.get(i));
    	  lineOpen.setLineNumber((String) line_num);
    	  lineOpen.setLicenseDetails(line_License);
    	  lineOpenArrayList.add(lineOpen);
    	  for(int temp=0;temp<line_License.size();temp++){
	    	  m_Log.logDebug("Line Open - License Country Code: " + line_License.get(temp).m_CtryCode, 10);
	    	  m_Log.logDebug("Line Open - License Decision: " + line_License.get(temp).m_LicenseDecision, 10);
	    	  m_Log.logDebug("Line Open - License Details: " + line_License.get(temp).m_LicenseDetails, 10);
          m_Log.logDebug("Line Open - License Expiry: " + line_License.get(temp).m_LicenseExpiryDate, 10);
          // //Q2OE-1765 - Pheonix
          // m_Log.logDebug("Line Open - License Value: " + line_License.get(temp).m_LicenseValue, 10);
          // //End Q2OE-1765 - Pheonix
    	  }
      }
    }
    
    LineOpen[] open_list = new LineOpen[lineOpenArrayList.size()];
    
    if(lineOpenArrayList!=null && lineOpenArrayList.size() > 0){
    	for(int j=0;j<lineOpenArrayList.size();j++){
    		open_list[j] = new LineOpen();
    		m_Log.logDebug("Line Id: " + lineOpenArrayList.get(j).m_LineId, 10);
   		 	m_Log.logDebug("Line Number: " + lineOpenArrayList.get(j).m_LineNumber, 10);
   		 
    		open_list[j].m_LineId = lineOpenArrayList.get(j).m_LineId;
    		open_list[j].m_LineNumber = lineOpenArrayList.get(j).m_LineNumber;
    		open_list[j].m_licenseDetails = lineOpenArrayList.get(j).m_licenseDetails;
        }
    }

    m_Log.logExit(methodName, 1);

    return open_list;
  }


  private static Object getLineNumber(String item_num,
      EntityContainer exptx_cont, DBRecordKey exptx_key) throws Exception {
    String methodName = "getLineNumber()";

    m_Log.logEntry(methodName, 1);

    DBRecordKey exptx_itm_key = new DBRecordKey("ems_exptx_itm");



    exptx_itm_key.SetColumnValue("exptx_num", exptx_key
        .GetColumnValue("exptx_num"));
    exptx_itm_key.SetColumnValue("exptx_type", exptx_key
        .GetColumnValue("exptx_type"));
    exptx_itm_key
        .SetColumnValue("sub_org", exptx_key.GetColumnValue("sub_org"));
    exptx_itm_key.SetColumnValue("item_num", item_num);

    DBRecord item_rec = exptx_cont.FindRecord(exptx_itm_key);

    m_Log.logExit(methodName, 1);

    return item_rec.GetColumnValue("user_varchar_3");
  }


  private static String getPolicy(Vector<DBRecord> exptx_rex_list) throws Exception {
    String methodName = "getPolicy()";

    DBRecord ems_exptx_rex = null;

    m_Log.logEntry(methodName, 1);

    ems_exptx_rex = (DBRecord) exptx_rex_list.elementAt(0);

    String policy = (String) ems_exptx_rex
        .GetColumnValue("display_policy_name");

    m_Log.logExit(methodName, 1);

    return policy;
  }


  private static ArrayList<DBRecord> getFailedRex(Vector<DBRecord> exptx_rex_list) throws Exception {
    String methodName = "getFailedRex()";

    DBRecord ems_exptx_rex = null;
    ArrayList<DBRecord> failedRex = new ArrayList<DBRecord>();

    m_Log.logEntry(methodName, 1);

    for (int i = 0; i < exptx_rex_list.size(); i++) {
      ems_exptx_rex = (DBRecord) exptx_rex_list.elementAt(i);
      m_Log.logDebug("REX ID: " + ((Number)(ems_exptx_rex.GetColumnValue("rex_id"))).longValue() + " EXEC ID: " + ems_exptx_rex.GetColumnValue("execution_id"), 1);



      if (ems_exptx_rex.GetColumnValue("rule_status").equals(
          MotProperties.RULE_FAIL) ||
          ems_exptx_rex.GetColumnValue("rule_status").equals(
              MotProperties.RULE_LIC_REQ)) {
        failedRex.add(ems_exptx_rex);
      }
    }

    m_Log.logExit(methodName, 1);

    return failedRex;
  }


  private static ArrayList<String> getLineHoldInfo(DBRecord failed_rex,
      EntityContainer exptx_cont) throws Exception {
    String methodName = "getLineHoldInfo()";

    ArrayList<String> al = new ArrayList<String>();

    m_Log.logEntry(methodName, 1);

    Vector<DBRecord> rex_msg = exptx_cont.GetChildRecords(failed_rex.GetKey(),
        "ems_exptx_rex_msg");

    for (int i = 0; i < rex_msg.size(); i++) {
      DBRecord dbr = (DBRecord) rex_msg.elementAt(i);
      BusinessKey bk = new BusinessKey(10);
      String val_Status = (String)dbr.GetColumnValueConvertNull("val_status");
      if (val_Status!=null && !val_Status.equals("") && (val_Status.equals(MotProperties.MSG_STATUS_ERROR) || val_Status.equals(MotProperties.MSG_STATUS_ERROR_LINK))) {
	      if (dbr.GetColumnValue("business_key") != null) {
	        bk.SetText((String) dbr.GetColumnValue("business_key"));
	        
	        String strBusinessKey = (String) dbr.GetColumnValue("business_key");
			DBRecordKey dbrKey = TradeSphere.getDBRecordKeyFromBKText(strBusinessKey);
			
			if (!dbrKey.GetTableName().startsWith("ems_exptx_ptnr", 0)) {
				if (bk.GetColumnValue("item_num") != null) {
					al.add((String) bk.GetColumnValue("item_num"));
				}
			}else if (dbrKey.GetTableName().startsWith("ems_exptx_ptnr", 0)) {
				String message =  (String) dbr.GetColumnValue("message");
				String itemNum = null;
				itemNum = message!=null && message.contains("Item Number (")?message.substring((message.indexOf("Item Number (")+13),message.indexOf(") , Product ID")):null;
				if(itemNum!=null){
					al.add(itemNum);
				}
			}
	      }
	    }
    }
    m_Log.logExit(methodName, 1);

    return al;
  }


  private static LineHold[] getLineHoldList(HashMap<String, LineHold> itemsOnHoldMap,
      EntityContainer exptx_cont, DBRecordKey exptx_key) throws Exception {
    String methodName = "getLineHoldList()";

    m_Log.logEntry(methodName, 1);

    Collection<LineHold> lineHoldCollection = itemsOnHoldMap.values();
    List<LineHold> lineHoldArrayList = new ArrayList<LineHold>();
    
    int i = 0;
    for (Iterator<LineHold> it = lineHoldCollection.iterator(); it.hasNext(); ++i) {
      LineHold lineHold = (LineHold) it.next();
      Object line_num = getLineNumber(lineHold.getLineId(), exptx_cont,
              exptx_key);
      ArrayList<LicenseDetails> lineDetails = getLineLicenses(lineHold.getLineId(), exptx_cont, exptx_key);
      
      if (line_num != null && !(line_num.equals(""))){
    	  lineHold.setLineNumber((String) line_num);
    	  lineHold.setHolds(lineHold.getHoldsList());
    	  lineHold.setLicenseDetails(lineDetails);
    	  lineHoldArrayList.add(lineHold);
    	  
    	  for(int temp=0;temp<lineDetails.size();temp++){
  	    	  m_Log.logDebug("Line Hold - License Country Code: " + lineDetails.get(temp).m_CtryCode, 10);
  	    	  m_Log.logDebug("Line Hold - License Decision: " + lineDetails.get(temp).m_LicenseDecision, 10);
  	    	  m_Log.logDebug("Line Hold - License Details: " + lineDetails.get(temp).m_LicenseDetails, 10);
            m_Log.logDebug("Line Hold - License Expiry: " + lineDetails.get(temp).m_LicenseExpiryDate, 10);
            // //Q2OE-1765 - Pheonix
            // m_Log.logDebug("Line Hold - License Value: " + lineDetails.get(temp).m_LicenseValue, 10);
            // //End Q2OE-1765 - Pheonix
      	  }
      }
        

      m_Log.logDebug("Line Id: " + lineHold.getLineId() + ", # of holds: " +
    		  lineHold.getHoldsList().size(), 1);
    }

    LineHold[] list = new LineHold[lineHoldArrayList.size()];
    if(lineHoldArrayList!=null && lineHoldArrayList.size() > 0){
    	for(int j=0;j<lineHoldArrayList.size();j++){
    		list[j] = new LineHold();
    		 m_Log.logDebug("Adding Hold Line Items: ", 10);
    		 m_Log.logDebug("Line Id: " + lineHoldArrayList.get(j).m_LineId, 10);
    		 m_Log.logDebug("Line Number: " + lineHoldArrayList.get(j).m_LineNumber, 10);
    		 m_Log.logDebug("Line Holds: " + lineHoldArrayList.get(j).holds, 10);
    		 m_Log.logDebug("Line Messages: " + lineHoldArrayList.get(j).m_Mesgs, 10);
    		  
    		list[j].m_LineId = lineHoldArrayList.get(j).m_LineId;
    		list[j].m_LineNumber = lineHoldArrayList.get(j).m_LineNumber;
    		list[j].holds = lineHoldArrayList.get(j).holds;
    		list[j].m_Mesgs = lineHoldArrayList.get(j).m_Mesgs;
    		list[j].m_licenseDetails = lineHoldArrayList.get(j).m_licenseDetails; 
    		
    	}
    }
    m_Log.logExit(methodName, 1);

    return list;
  }
  
  private static TrackingDetails populateTrackingDetails(EntityContainer exptx_cont, DBRecord HeaderRec, DBRecordKey exptx_key) throws Exception {
	    String methodName = "populateTrackingDetails()";
	    m_Log.logEntry(methodName, 1);
	    
	    Vector<DBRecord> vItmRefList;
		DBRecord dbrExptxItmRef;
		m_Log.logDebug("Air Bill Number Got is: "+(String) HeaderRec.GetColumnValueConvertNull("airbill_num"), 10);
	    TrackingDetails td = new TrackingDetails();
	    td.setTrackingNumber((String) HeaderRec.GetColumnValueConvertNull("airbill_num"));
	   // set shipments to an empty String Array
	    ArrayList<String> shipmentNumbersList = new ArrayList<String>();
	    if (HeaderRec.GetColumnValueConvertNull("user_varchar_11").equals("CONSOLIDATED")){
	    	m_Log.logDebug("Inside Consolidated Shipment ", 10);
	    	 vItmRefList = (Vector<DBRecord>) exptx_cont.GetChildRecords(exptx_key.GetKey(),"ems_exptx_ref");
	    	 m_Log.logDebug("Number of ems_exptx_ref records: "+vItmRefList.size(), 10);
			    for(int i=0;i<vItmRefList.size();i++){
			    	dbrExptxItmRef = vItmRefList.get(i);
			    	if(dbrExptxItmRef.GetColumnValueConvertNull("reference_type")!=null && 
			    		dbrExptxItmRef.GetColumnValueConvertNull("reference_type").equals("TS_CONSOLIDATION_SOURCE")){
			    		shipmentNumbersList.add((String) dbrExptxItmRef.GetColumnValueConvertNull("reference_num"));
			    	}
			    }
	    }else{
	    	shipmentNumbersList.add((String) HeaderRec.GetColumnValueConvertNull("exptx_num"));
	    }
	    String[] shipmentNumbers = new String[shipmentNumbersList.size()]; 
		for(int i=0;i<shipmentNumbersList.size();i++){
			shipmentNumbers[i] = shipmentNumbersList.get(i).toString();
		}
		td.setShipmentNumbers(shipmentNumbers);

	    m_Log.logDebug("Tracking Details ==>> "+td.toString(),5);
	    m_Log.logExit(methodName, 1);

	    return td;
	  }
  
  	private static ArrayList<LicenseDetails> getLineLicenses(String item_num,
  	      EntityContainer exptx_cont, DBRecordKey exptx_key) throws Exception {
  	    String methodName = "getLineLicense()";

  	    m_Log.logEntry(methodName, 1);

  	      DBRecordKey exptx_itm_key = new DBRecordKey("ems_exptx_itm");
  	  ArrayList<LicenseDetails> licenseDetailsList = new ArrayList<LicenseDetails>();


  	    exptx_itm_key.SetColumnValue("exptx_num", exptx_key
  	        .GetColumnValue("exptx_num"));
  	    exptx_itm_key.SetColumnValue("exptx_type", exptx_key
  	        .GetColumnValue("exptx_type"));
  	    exptx_itm_key
  	        .SetColumnValue("sub_org", exptx_key.GetColumnValue("sub_org"));
  	    exptx_itm_key.SetColumnValue("item_num", item_num);

  	  Vector<DBRecord> exptx_itm_ld_list = exptx_cont.GetChildRecords(exptx_itm_key, "ems_exptx_itm_ld");
  	  
  	    m_Log.logExit(methodName, 1);
  	    for(int i=0;i<exptx_itm_ld_list.size();i++){
  	    	
  	    	 DBRecordKey exptx_itm_ld_key = new DBRecordKey("ems_exptx_itm_ld");
  	  	  
  	     	exptx_itm_ld_key.SetColumnValue("exptx_num", exptx_key
  	    	        .GetColumnValue("exptx_num"));
  	     	exptx_itm_ld_key.SetColumnValue("exptx_type", exptx_key
  	    	        .GetColumnValue("exptx_type"));
  	     	exptx_itm_ld_key
  	    	        .SetColumnValue("sub_org", exptx_key.GetColumnValue("sub_org"));
  	     	exptx_itm_ld_key.SetColumnValue("item_num", item_num);
  	     	exptx_itm_ld_key.SetColumnValue("ctry_code", exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE"));
  	     	exptx_itm_ld_key.SetColumnValue("lic_category",exptx_itm_ld_list.get(i).GetColumnValue("LIC_CATEGORY"));
  	     	
  	     	m_Log.logDebug("exptx_itm_ld_key ---->>>>   "+exptx_itm_ld_key.GetKey().toString(), 10);
  	     	
  	     	Vector<DBRecord> exptx_itm_ld_lic_list = exptx_cont.GetChildRecords(exptx_itm_ld_key, "ems_exptx_itm_ld_lic");
  	     	
  	     	m_Log.logDebug("exptx_itm_ld_lic_list size  ---->>>>   "+exptx_itm_ld_lic_list.size(), 10);
  	     	
  	    	LicenseDetails licenseDetails = new LicenseDetails();
  	    	licenseDetails.setCtryCode((String) exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE"));
  	    	
  	    	//Check condition to override user decision if present. if not use system decision
  	    	String userLicenseDecision = (String) exptx_itm_ld_list.get(i).GetColumnValueConvertNull("USER_LIC_REQD_IND");
  	    	String systemLicenseDecision = (String) exptx_itm_ld_list.get(i).GetColumnValueConvertNull("SYS_LIC_REQD_IND");
  	    	String finalLicenseDecsion = "LIC_REQ";
  	    	//Set SystemLicenseDecision, if available
  	    	if(systemLicenseDecision!=null && !systemLicenseDecision.equals("")){
  	    		licenseDetails.setLicenseDecision(systemLicenseDecision);	
  	    	}
  	    	
  	    	//Override SystemLicenseDecision, if UserLicenseDecision available
  	    	if(userLicenseDecision!=null && !userLicenseDecision.equals("")){
  	    		licenseDetails.setLicenseDecision(userLicenseDecision);	
  	    	}
  	    	//If Both SystemLicenseDecision and UserLicenseDecision are not available, return response as LIC_REQ to R12
  	    	if((userLicenseDecision==null || userLicenseDecision.equals("")) && (systemLicenseDecision==null || systemLicenseDecision.equals(""))){
  	    		licenseDetails.setLicenseDecision(finalLicenseDecsion);	
  	    	}
  	    	
  	    	for(int j=0;j<exptx_itm_ld_lic_list.size();j++){
  	    		m_Log.logDebug("exptx_itm_ld_list "+ i +" - CTRY CODE ---->>>>   "+exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE"), 10);
  	    		m_Log.logDebug("exptx_itm_ld_lic_list "+ j +" - CTRY CODE ---->>>>   "+exptx_itm_ld_lic_list.get(j).GetColumnValue("CTRY_CODE"), 10);
  	    		m_Log.logDebug("exptx_itm_ld_list "+ i +" - ITEM NUM ---->>>>   "+exptx_itm_ld_list.get(i).GetColumnValue("ITEM_NUM"), 10);
  	    		m_Log.logDebug("exptx_itm_ld_lic_list "+ j +" - ITEM NUM ---->>>>   "+exptx_itm_ld_lic_list.get(j).GetColumnValue("ITEM_NUM"), 10);
  	    		m_Log.logDebug("exptx_itm_ld_lic_list "+ j +" - LIC APPLIED ---->>>>   "+exptx_itm_ld_lic_list.get(j).GetColumnValue("LIC_APPLIED"), 10);
  	    		
  	    		if(exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE").equals( exptx_itm_ld_lic_list.get(j).GetColumnValue("CTRY_CODE"))
  	    				&& exptx_itm_ld_list.get(i).GetColumnValue("ITEM_NUM").equals( exptx_itm_ld_lic_list.get(j).GetColumnValue("ITEM_NUM"))){
  	    		            // licenseDetails.setLicenseDetails((String) exptx_itm_ld_lic_list.get(j).GetColumnValue("LIC_APPLIED"));
                                                    String licApplied = (String) exptx_itm_ld_lic_list.get(j).GetColumnValue("LIC_APPLIED");
                                                    licenseDetails.setLicenseDetails(licApplied);
                                                    // Fetch expiration date from tse_lic table
                                                     EntityConnection oCon = null;
                try{
                oCon = EntityManager.GetDatabaseConnection();
                
                String aSQL = "SELECT expire_date FROM tse_lic WHERE lic_num = ? AND ctry_code = ? AND status = 'OPEN'";
                PreparedStatement aStmt = oCon.GetConnection().prepareStatement(aSQL);

                                                    aStmt.setString(1, licApplied);
                                                    aStmt.setString(2, (String) exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE"));
                                                    m_Log.logDebug("License Number: " + licApplied, 10);
                                                    m_Log.logDebug("Country Code: " + (String) exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE"), 10);
                                                    m_Log.logDebug("Executing SQL: " + aStmt.toString(), 10);

                                                    ResultSet rs = aStmt.executeQuery();
                                                    m_Log.logDebug("rs: " + rs.toString(), 10);
                                                    String expirationDate = null;
                                                    while(rs.next()){
                                                        m_Log.logDebug("rs result: " + rs.getString("expire_date"), 10);
                                                        String expireDate = rs.getString("expire_date");
                                                        // Convert the date string to the desired format
                                                        SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.S");
                                                        SimpleDateFormat outputFormat = new SimpleDateFormat("dd-MM-yyyy");
                                                        Date date = inputFormat.parse(expireDate);
                                                        String formattedDate = outputFormat.format(date);
                                                        m_Log.logDebug("Expiration Date for License " + licApplied + " is: " + formattedDate, 10);
                                                        licenseDetails.setLicenseExpiryDate(formattedDate);
                                                    }
                                                    rs.close();
                                                    aStmt.close();
               }
              finally{
                EntityManager.FreeConnection(oCon);
              }
                                                    
              // //Q2OE-1765 - Pheonix
              // //String valueSQL = "select tot_pd_val_amt from tse_lic_pd where lic_pd_id = (select lic_pd_id from ems_exptx_itm_ld_lic where exptx_num = ? ) and lic_num = ? ";
              // String valueSQL = "select tot_pd_val_amt from tse_lic_pd where lic_pd_id = (select lic_pd_id from ems_exptx_itm_ld_lic where exptx_num = ? and lic_num = ? and item_num = ? and ctry_code = ?) and lic_num = ? ";
              // PreparedStatement aStmtNew = oCon.GetConnection().prepareStatement(valueSQL);
              // aStmtNew.setString(1, (String) exptx_key.GetColumnValue("exptx_num"));
              // aStmtNew.setString(2, licApplied);
              // aStmtNew.setString(3, item_num);
              // aStmtNew.setString(4, (String) exptx_itm_ld_list.get(i).GetColumnValue("CTRY_CODE"));
              // aStmtNew.setString(5, licApplied);
              // m_Log.logDebug("SQL for License Value: " + aStmtNew.toString(), 10);
              // ResultSet rsNew = aStmtNew.executeQuery();
              // m_Log.logDebug("Result Set for License Value Query: " + rsNew.toString(), 10);
              // if (rsNew.next()) {
              //   String licenseValue = rsNew.getString("tot_pd_val_amt");
              //   m_Log.logDebug("License Value for License " + licApplied + " is: " + licenseValue, 10);
              //   licenseDetails.setLicenseValue(licenseValue);
              // }
              // rsNew.close();
              // aStmtNew.close();
              // //End Q2OE-1765 - Pheonix
                                                    
                                            }                           
  	    		}
  	    	
  	    	licenseDetailsList.add(licenseDetails);
  	    }
  	    return licenseDetailsList;
  	  }
}
