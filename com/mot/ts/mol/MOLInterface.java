package com.mot.ts.mol;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.TradeSphere;

import java.io.FileOutputStream;
import java.io.PrintWriter;

import java.sql.Date;

import java.text.DateFormat;
import java.text.SimpleDateFormat;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntitySQLDescriptor;
import vastera.core.entitymanagement.EntitySQLInput;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLThread;

import vastera.report.generationengine.ReportInput;
import vastera.report.generator.SLReportGenerator;


/**
 * <pre>
 *  This class is used for the generation of Documents for the Motorola Online. 
 *  This will pull data  from ems_ptnr table and  ems_exptx_itm_ctry tables
 *  to records in ems_exptx_ptnr , ems_exptx_doc and ems_exptx tables...
 *  
 *  <b>Log group:</b> <Mot_MOL_interface, mot_mol> <b>Log level:</b> 1 
 *
 *  <b>Detailed design reference:</b> 3.3.12
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    mfvt47      06/25/2006   Initial creation
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */
public class MOLInterface {

  public MOLInterface() throws Exception { }
 
  public static final String INDEX_FILE_NAME = "CHSVAS";
  public static final String ROOT_WORK_DIRECTORY = "/datafiles/outbound/MOL";

  private static String m_ClassName = MOLInterface.class.getName();
  private static LogUtil m_Log;
  EntityConnection m_aConnection;
  int m_taskID;
  Date m_systemDate;
  String sCurrentTime = "";
  DateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy HH:mm:ss");

  String m_nextSelectDateStr;
  String $TS_ROOT;


  static {
    try {
      // Create an instance of m_Log class
      m_Log = new LogUtil(MotProperties.MOL_LOG_GRP, m_ClassName);
    } catch (Exception e) {
      e.printStackTrace();
      throw new RuntimeException(e);
    }
  }

  private void startup() throws Exception {
    String methodName = "startup";
    // logging..
    m_Log.logEntry(methodName,1);
    
    m_aConnection = EntityManager.GetDatabaseConnection();
    // call the registerTsProcess so it is registered in the task monitor...Change MotProperties
    m_taskID = TradeSphere.registerTsProcess(MotProperties.MOT_MOL_TASK_NAME);

    // Store the current time
    m_systemDate = new Date(Calendar.getInstance().getTimeInMillis());//System.currentTimeMillis());
    sCurrentTime = dateFormat.format(m_systemDate);
    
    $TS_ROOT = SLGate.m_Config.GetStringProperty("TSRoot");   
    
    m_Log.logExit(methodName,1);
  }

     /**
     * This method is the main part of the code which is called from the Scheduler 
     * for the processing of documents and generating the pdfs and txt files
     * This also handles the FTP part which transferes the file to the MOL server. 
     * @throws Exception
     */
  public void getGeneratedDocuments() throws Exception {
    String sDocId;
    String sSubOrg;
    String sExptxType;
    String sShipment;
    String sDelivery;
    String sFileName="";
    String sIndexInfo;
    String sStartTime = "";
    
    String strDateTime;
    String sIndexFileName;
    
    int NumOfPS = 0;
    
    Vector aManualRecList = null;
    Vector aTimesRecList = null;
    Vector aDocumentsRecList = null;
    Vector aResultsList = null;
    String SQLSelect = "";
    String report_name  ="";
    String abbrValue =""; 
    
    String methodName = "getGeneratedDocuments";
    m_Log.logEntry(methodName,1);
    
    try {
      startup(); 
      
      // Fetch the Server Settings for connection to the MOL Server
      Vector ftpRecordList = selectClientTypeValueData("MOL_FTP"); 
      HashMap ftpMap = new HashMap();
      for (int j = 0; j < ftpRecordList.size(); j++) {
        DBRecord ftpRecord = (DBRecord) ftpRecordList.elementAt(j);
        String clientTypeValue = ftpRecord.GetColumnValue("client_type_value").toString();
        String ftpValue = ftpRecord.GetColumnValue("user_varchar_1").toString();
        ftpMap.put(clientTypeValue, ftpValue);        
      }
          
     // Fetch the Document Types from the ems_clienttype_value table
     Vector vecDocumentTypes = selectClientTypeValueData("MOT_MOL_DOCUMENT_TYPES");
     for (int j = 0; j < vecDocumentTypes.size(); j++) {
        DBRecord ftpRecord = (DBRecord) vecDocumentTypes.elementAt(j);
        report_name = ftpRecord.GetColumnValue("client_type_value").toString(); 
        abbrValue = ftpRecord.GetColumnValue("user_varchar_1").toString(); 
        
        m_Log.logDebug(" Got the client type values ... ",1);
        
        // Initiate the List before processing make it a new instance
        aDocumentsRecList = null; 
        aManualRecList = null;
        aTimesRecList = null;
          try {
                // ******************************************************************************
                // Process any specific transaction numbers listed in mot_mol_doc_upload_tracking
                // ******************************************************************************
                DBRecord StatusUpdateRec = new DBRecord("mot_mol_doc_upload_tracking");
                String statusUpdateSQL = "Select exptx_num, exptx_type, sub_org , status , TO_CHAR(LAST_RUN_DATE, '" + MotProperties.MOT_DATE_FORMAT +
                                         "') as LAST_RUN_DATE from  mot_mol_doc_upload_tracking " +
                                         " where status is null" +
                                         " and LAST_RUN_DATE is null";
                m_Log.logDebug(" Query for Status of mot_mol_doc_upload_tracking ---> "+statusUpdateSQL,1);
                             
                aResultsList = TradeSphere.runSelectSql(statusUpdateSQL, StatusUpdateRec, m_aConnection);
                 
                m_Log.logDebug(" Number of transactions found in mot_mol_doc_upload_tracking to process:" + aResultsList.size(),1 );
    
                if (aResultsList == null || aResultsList.size() == 0) {
                    m_Log.logDebug(" No Records selected from mot_mol_doc_upload_tracking.. ",1);
                } else {
                     // Fetch the document records as per shipment
                     SQLSelect = "Select  hdr.exptx_num  sShipment," +
                                 " to_char(hdr.user_varchar_5)     sDelivery,  hdr.exptx_type        sExptxType, " +
                                 "  hdr.sub_org   sSubOrg, +  doc.doc_id    sDocId,"+
                                 " '"+abbrValue+"' || '~' || substr(to_char(hdr.user_varchar_5)||'-', 0, Instr( to_char(hdr.user_varchar_5)||'-', '-', 1)-1) || '~' "+
                                 " || 'BCS' || '~' || trim(ptnr.user_varchar_1) || '~' || "+
                                 " trim(substr(ptnr.name_1,instr(ptnr.name_1,' '))) || '~' || to_char(hdr.export_date,'DD-MON-YY') || '~' || " +
                                 " '"+abbrValue+"' ||to_char(hdr.user_varchar_5) || '.pdf'  sIndexInfo," +
                                 " '"+abbrValue+"' ||  to_char(hdr.user_varchar_5) sFileName" +
                                 " From ems_exptx_ptnr     ptnr," +
                                 " ems_exptx_doc doc, " +
                                 " ems_exptx               hdr, " +
                                 " mot_mol_doc_upload_tracking trk where trk.exptx_num =  hdr.exptx_num" +
                                 " and trk.exptx_type =  hdr.exptx_type "+
                                 " and trk.sub_org =  hdr.sub_org "+
                                 " and hdr.exptx_type = 'EXPTX_SHIPMENT' and hdr.sub_org = 'AMERICAS'" +
                                 " and hdr.exptx_num = doc.exptx_num and hdr.exptx_type = doc.exptx_type" +
                                 " and hdr.sub_org = doc.sub_org " +
                                 " and hdr.exptx_num = ptnr.exptx_num and hdr.exptx_type = ptnr.exptx_type" +
                                 " and hdr.sub_org = ptnr.sub_org and ptnr.ptnr_type = 'PTNR_ULT_CONSIGNEE'" +
                                 " Order by hdr.user_varchar_5 ";
                     m_Log.logDebug(" Query For documents as per Delivery -> "+SQLSelect,1);
                     DBRecord deliveryShipInfo = new DBRecord();
                              
                     // Executing the query...
                     aManualRecList = TradeSphere.runSelectSql(SQLSelect, deliveryShipInfo, m_aConnection);
                        
                     if ((aManualRecList == null) || aManualRecList.isEmpty() == true) {
                        m_Log.logDebug(" No transaction found from mot_mol_doc_upload_tracking", 1);
                     } else {
                         //do nothing
                     }
                 }
             } catch(Exception theException) {
                m_Log.logDebug("Exception in fetching specific transactions from mot_mol_doc_upload_tracking --> "+theException.getMessage(),1);
                System.err.println(theException);
                throw theException;
             } 
          
          
           // ******************************************************************************
           // Process any records since last Run Time in ems_clienttype_value
           // ******************************************************************************
    
             try {     
                  m_Log.logDebug(" Got start time and current time from ems_clienttype_value... ",1);      
                  sStartTime =  ftpMap.get("LAST_RUN_DATE").toString();
                        
                  m_Log.logDebug(" Start Time received is -> " + sStartTime + " and Current Time is ->" + sCurrentTime,1);
                        
                  SQLSelect = " SELECT hdr.exptx_num sShipment,"
                                    + " to_char(hdr.user_varchar_5) sDelivery,"
                                    + " hdr.exptx_type sExptxType,"
                                    + " hdr.sub_org sSubOrg, "
                                    + " doc.doc_id    sDocId,"                                
                                    + "'"+abbrValue+"' || '~' || substr(to_char(hdr.user_varchar_5)||'-', 0, Instr( to_char(hdr.user_varchar_5)||'-', '-', 1)-1) "
                                    + " || '~' || 'BCS' || '~' || trim(ptnr.user_varchar_1)"
                                    + " || '~' || trim(substr(ptnr.name_1,instr(ptnr.name_1,' ')))"
                                    + " || '~' || to_char(hdr.export_date,'DD-MON-YY')"
                                    + " || '~' || '"+abbrValue+"' ||to_char(hdr.user_varchar_5)"
                                    + " || '.pdf' sIndexInfo,"
                                    + " '"+abbrValue+"' ||  to_char(hdr.user_varchar_5) sFileName"
                                    + " FROM ems_exptx_ptnr ptnr, ems_exptx hdr"
                                    + " , ems_exptx_doc doc "
                                    + " WHERE hdr.last_modified_date  "
                                    + " between to_date(?,'MM/DD/YYYY HH24:MI:SS') AND to_date(?,'MM/DD/YYYY HH24:MI:SS')" 
                                    + " and hdr.exptx_num = doc.exptx_num and hdr.exptx_type = doc.exptx_type" 
                                    + " and hdr.sub_org = doc.sub_org " 
                                    + " AND hdr.exptx_type = 'EXPTX_SHIPMENT' "
                                    + " AND hdr.sub_org = 'AMERICAS'"
                                    + " AND hdr.exptx_num = ptnr.exptx_num and hdr.exptx_type = ptnr.exptx_type"
                                    + " AND hdr.sub_org = ptnr.sub_org and ptnr.ptnr_type = 'PTNR_ULT_CONSIGNEE'"
                                    + " ORDER BY hdr.user_varchar_5 ";
                        
                  m_Log.logDebug(" Query for retrieving documents with time : " + SQLSelect,1);
                  
                  EntitySQLDescriptor SqlRetrievedValue = new EntitySQLDescriptor(SQLSelect);
                  EntitySQLInput SqlInput = new EntitySQLInput(2);
                  SqlInput.SetColumnValue(1, sStartTime);
                  SqlInput.SetColumnValue(2, sCurrentTime);
    
                  // Executing the query...
                  m_Log.logDebug(" executing query to retrieve data from ems_ptnr :",1);
                  aTimesRecList = EntityManager.ExecuteQuerySelect(SqlRetrievedValue, SqlInput, m_aConnection);
                            
                  m_Log.logDebug(" Total records retrieved for Time........"+aTimesRecList.size(),1);
    
                  if ((aTimesRecList == null) || aTimesRecList.isEmpty() == true) {
                    m_Log.logDebug(" Delivery ship info record list is empty, no data for the report",1);
                  } else {
                    //do nothing
                  }
              } catch(Exception e) {
                  m_Log.logDebug("Exception in Fetching documents Via Time --> "+e.getMessage(), 1);
                  throw e;
              } 
              
              // ******************************************************************************
              // Add both the records fetch (Manual & Time) to generate PDF and TXT files
              // ******************************************************************************
               
               if (aManualRecList == null || aManualRecList.size() == 0) {
                  m_Log.logDebug(" Manual Records NOT AVAILABLE ",1);
                      //do nothing
               } else {
                  m_Log.logDebug(" Manual Record AVAILABLE",1);
                  if (aDocumentsRecList == null || aDocumentsRecList.size() == 0)
                    aDocumentsRecList = aManualRecList; 
                  else 
                    aDocumentsRecList.addAll(aManualRecList);
               }
              
               if (aTimesRecList == null || aTimesRecList.size() == 0)  {
                  m_Log.logDebug(" Time Record NOT AVAILABLE ",1);
                  //do nothing             
               } else {
                  m_Log.logDebug(" Time Record AVAILABLE ",1);
                  if (aDocumentsRecList == null || aDocumentsRecList.size() == 0)
                    aDocumentsRecList = aTimesRecList; 
                  else 
                    aDocumentsRecList.addAll(aTimesRecList);
               }          
    
           // ******************************************************************************
           // Generate PDF's
           // ******************************************************************************
    
    
           m_Log.logDebug(" If the documents list size is more than 0, then generate the PDF and the TXT file" , 1);
           if (aDocumentsRecList != null) {
               for (int doc = 0; doc < aDocumentsRecList.size(); doc++) {
                    DBRecord SourceRec = (DBRecord) aDocumentsRecList.elementAt(doc);
                    
                    sShipment = SourceRec.GetColumnValue("sShipment").toString();
                    sDelivery = SourceRec.GetColumnValue("sDelivery").toString();
                    sExptxType = SourceRec.GetColumnValue("sExptxType").toString();
                    sSubOrg = SourceRec.GetColumnValue("sSubOrg").toString();
                    sDocId = SourceRec.GetColumnValue("sDocId").toString();
                    sFileName = SourceRec.GetColumnValue("sFileName").toString();
            
                    m_Log.logDebug(" Generating PDF for : ShipMent Number : " + sShipment + " ,Exptx Type : " + sExptxType +" ,Sub Org : " + sSubOrg, 1);
                    ReportInput rptInput[] = new ReportInput[3]; // build the input parameters for the PDF Generation
            
                    rptInput[0] = new ReportInput(); // EXPTX_NUM - 1st Parameter
                    rptInput[0].m_InputParameter = "EXPTX_NUM";
                    rptInput[0].m_InputValue = sShipment;
            
                    rptInput[1] = new ReportInput();// EXPTX_Type - 2nd Parameter
                    rptInput[1].m_InputParameter = "EXPTX_TYPE";
                    rptInput[1].m_InputValue = sExptxType;
            
                    rptInput[2] = new ReportInput();// SUB_ORG - 3rd Parameter
                    rptInput[2].m_InputParameter = "SUB_ORG";
                    rptInput[2].m_InputValue = sSubOrg;
                    
                    // Create instance of ReportGenerator and initialize with init configurations
                    SLReportGenerator reportGenerator = new SLReportGenerator();    
                    reportGenerator.SLInit(SLGate.m_Config);
                    
                    byte[] rptByte = reportGenerator.GeneratePDF(report_name, 
                                                                 "", // Language:Should be dynamic
                                                                 SLThread.GetSLSessionInfo().m_TimeZone, 
                                                                 rptInput);
                    m_Log.logDebug(" PDF Generated for : ShipMent Number : " + sShipment + " ,Exptx Type : " + sExptxType +" ,Sub Org : " + sSubOrg ,1);
                    
                    
                    FileOutputStream fos = new FileOutputStream($TS_ROOT+ROOT_WORK_DIRECTORY +"/"+sFileName+".pdf");
                    fos.write(rptByte);
                    fos.flush();
                    fos.close();
                    
                    m_Log.logDebug(" PDF Written to the Location"+$TS_ROOT+ROOT_WORK_DIRECTORY, 1);
                }
           }
           
           // ******************************************************************************
           // Generate the index file 
           // ******************************************************************************
    
          Date onTime = new Date(Calendar.getInstance().getTimeInMillis()); // Get Current Time for the FileName
          
          SimpleDateFormat aDateFormatter = new SimpleDateFormat("yyMMddHHmmss");
          strDateTime = aDateFormatter.format(onTime);   // Format the Time in specific format                                           
          
          sIndexFileName = INDEX_FILE_NAME+abbrValue+ "_" + strDateTime + ".txt"; 
          
          FileOutputStream fos = new FileOutputStream($TS_ROOT+ROOT_WORK_DIRECTORY +"/"+sIndexFileName);
          // Write Contents to the file
           if (aDocumentsRecList != null ) {
              for (int k = 0; k < aDocumentsRecList.size(); k++) {
                DBRecord SourceRec = (DBRecord) aDocumentsRecList.elementAt(k);
                sIndexInfo = SourceRec.GetColumnValue("sIndexInfo").toString();
                //sIndexInfo = sIndexInfo +"\n"; // To move the next file name to the next line. // change
                sIndexInfo = sIndexInfo + System.getProperty("line.separator");
                fos.write(sIndexInfo.getBytes());
              }
           }
          
          // If The documents is 0, then the txt file should denote that there are no documents.
          if (aDocumentsRecList != null) 
            NumOfPS = aDocumentsRecList.size();
            
          m_Log.logDebug(" Documents Size : "+ NumOfPS, 1);
          if ( NumOfPS == 0) {
            if ("PS".equalsIgnoreCase(abbrValue))
                fos.write("NO PACKSLIP TO PROCESS".getBytes());
            else if ("CI".equalsIgnoreCase(abbrValue))
                fos.write("NO INVOICE TO PROCESS".getBytes());
          }
          fos.flush();
          fos.close();
      } // Close of all the PDF and TXT file generation. 
     
       // ******************************************************************************
       // FTP Code to move the generated PDF and the TXT files to the MOL server
       // ******************************************************************************
         
         Runtime rc = Runtime.getRuntime(); // Runtime instance to execute the FTP
           
         String[] strCmd =new String[] {"/bin/sh", "-c", "ftp -i -n "}; // FTP Command to execute the FTP Script

         Process osProcess = rc.exec(strCmd);
         
         PrintWriter toFTP = new PrintWriter(osProcess.getOutputStream(), true);
         toFTP.println("open "+ftpMap.get("SERVER_NAME").toString());          
         toFTP.println("user "+ ftpMap.get("USER_NAME").toString()+" "+ftpMap.get("USER_PASSWORD").toString());
         toFTP.println("cd "+ftpMap.get("SERVER_LOCATION").toString());
         toFTP.println("lcd "+$TS_ROOT+ROOT_WORK_DIRECTORY+"/");
         toFTP.println("binary");         
         toFTP.println("mput *.pdf");
         toFTP.println("asc");
         toFTP.println("mput *.txt");
         toFTP.println("asc");
         toFTP.println("bye");

          // trap exit code for FTP process
         int exit = osProcess.waitFor();

         if (exit == 0 ) {
               m_Log.logDebug(" Shell script executed successfully: ",1);
               m_Log.logDebug(" After Successful transfer, Delete all the PDF and TXT files generated... ",1);
               String[] delTXT = new String[] {"/bin/sh", "-c", "rm "+$TS_ROOT+ROOT_WORK_DIRECTORY+"/*.txt"};   
               Process delTXTProcess  = rc.exec(delTXT); 
               int nDelTxt = delTXTProcess.waitFor();
    
               m_Log.logDebug(" TXT File Deleted ..."+nDelTxt, 2);
    
    
               String[] delPDF = new String[] {"/bin/sh", "-c", "rm "+$TS_ROOT+ROOT_WORK_DIRECTORY+"/*.pdf"};
               Process delPDFProcess  = rc.exec(delPDF);
               int nDelPDF = delPDFProcess.waitFor();
               m_Log.logDebug(" PDF File Deleted ..."+nDelPDF, 2);
         } else {
               m_Log.logDebug(" OS Process returned the following return code: " + exit,1);
               m_Log.logError(new Exception(" OS Process returned the following return code: " + exit),1);
         }   
        
        m_Log.logDebug(" MOL Documents Genererated and FTPed to the MOL Server Successfully...",1);
        
      // ******************************************************************************
      // Update the Last Run Date Time to the Current Time
      // ******************************************************************************
      
        // in mot_mol_doc_upload_tracking table
        m_Log.logDebug( " Update the Last Run Date Time to the Current Time", 1 );
        DBRecord StatusUpdateRec = new DBRecord("mot_mol_doc_upload_tracking");
        String statusUpdateSQL = "Select exptx_num, exptx_type, sub_org , status , TO_CHAR(LAST_RUN_DATE, '" + MotProperties.MOT_DATE_FORMAT +
                                   "') as LAST_RUN_DATE from  mot_mol_doc_upload_tracking " +
                                   " where status is null" +
                                   " and LAST_RUN_DATE is null";
        m_Log.logDebug(" Query for Status of mot_mol_doc_upload_tracking ---> "+statusUpdateSQL,1);
                       
        aResultsList = TradeSphere.runSelectSql(statusUpdateSQL, StatusUpdateRec, m_aConnection);
          
        m_Log.logDebug(" Got Records from mot_mol_doc_upload_tracking ---> "+StatusUpdateRec,1);
        for (int k = 0; k < aResultsList.size(); k++) {
            StatusUpdateRec = (DBRecord) aResultsList.elementAt(k);
            
            StatusUpdateRec.SetTableName("mot_mol_doc_upload_tracking");
            StatusUpdateRec.SetColumnValue("status", "C");
            StatusUpdateRec.SetColumnValue("last_run_date", m_systemDate);              
            m_Log.logDebug(" Set status, last_run_date for mot_mol_doc_upload_tracking update... ",1);              
            //Update last run date and status in mot_mol_doc_upload_tracking
            TradeSphere.runUpdateSql(StatusUpdateRec, m_aConnection); 
        }
        m_Log.logDebug(" Update complete for mot_mol_doc_upload_tracking",1);
        
        // in ems_clienttype_value
        // Reset the user_varchar_1->last_run_date to the current date/time
        DBRecord TimeUpdateRec = new DBRecord ("ems_clienttype_value");
        String lastRunUpdateSQL = " Select user_varchar_1, client_type_group, client_type, sub_org, client_type_value from ems_clienttype_value  " 
                                  + " where client_type_group = :client_type_group "
                                  + " and client_type = :client_type "
                                  + " and sub_org = :sub_org" 
                                  + " and client_type_value = :client_type_value";
          
        m_Log.logDebug(" Query to update Time of ems_clienttype_value   ---> "+lastRunUpdateSQL,1);
          
        TimeUpdateRec.SetColumnValue("client_type_group", "MOT_FTP");
        TimeUpdateRec.SetColumnValue("client_type", "MOL_FTP");
        TimeUpdateRec.SetColumnValue("sub_org", "100");
        TimeUpdateRec.SetColumnValue("client_type_value", "LAST_RUN_DATE");
          
        aResultsList = TradeSphere.runSelectSql(lastRunUpdateSQL, TimeUpdateRec, m_aConnection);
        m_Log.logDebug(" Got status query result : Size -> "+aResultsList.size() +"..."+sCurrentTime,1 );
          
        if (aResultsList == null || aResultsList.size() == 0) {
             m_Log.logDebug(" No data found since LAST_RUN_DATE in ems_clienttype_value", 1);
        } else {
             TimeUpdateRec = (DBRecord) aResultsList.elementAt(0);
             TimeUpdateRec.SetTableName("ems_clienttype_value");
             TimeUpdateRec.SetColumnValue("user_varchar_1", sCurrentTime);
            
             TradeSphere.runUpdateSql(TimeUpdateRec, m_aConnection); //Update last run date in ems_clienttype_value table
             m_Log.logDebug(" Updating done for last_run_date...",1);
          } 
      } catch (Exception theException) {
          m_Log.logDebug(" Error while building the MOL Documents Report: " + theException.getMessage(),1);
          throw theException;
    } finally {
        // Unregister process
	TradeSphere.unregisterTsProcess(m_taskID);
        
        // Free connection
	EntityManager.FreeConnection(m_aConnection);
			
	m_Log.logExit(methodName, 1);
    }
  }


   /**
    * Method to used to select
    * records from ems_clienttype_value table, where client_type_group =
    * 'MOT_FTP' and client_type = 'MOL_FTP' and
    * get different client_type_value and user_varchar_1
   */
    private Vector selectClientTypeValueData(String clientType) throws Exception {

            Vector aResultsList = null;
            String methodName = "selectClientTypeValueData()"+clientType;

            m_Log.logEntry(methodName, 1);

            String strClientTypeQuery = "Select client_type_value, " + "user_varchar_1 "
                                        + "from ems_clienttype_value "
                                        + "where client_type_group = :client_type_group "
                                        + "and client_type = :client_type "
                                        + "and sub_org = :sub_org";

            m_Log.logDebug(" Query to retrieve data from ems_clienttype_value    "+ strClientTypeQuery, 1);
            
            DBRecord ClientTypeRec = new DBRecord("ems_clienttype_value");
            ClientTypeRec.SetColumnValue("client_type_group", "MOT_FTP");
            ClientTypeRec.SetColumnValue("client_type", clientType);
            ClientTypeRec.SetColumnValue("sub_org", "100");

            // Execute the query...
            aResultsList = TradeSphere.runSelectSql(strClientTypeQuery, ClientTypeRec, m_aConnection);
            // logging
            
            if (aResultsList == null || aResultsList.size() == 0) {
                    m_Log.logDebug(" Config data not found...",1);
                    return aResultsList;

            } else {
                    // returns the aResultsList                    
                    m_Log.logExit(methodName, 1);
                    return aResultsList;
            }
    }

	
}
