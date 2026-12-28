package com.mot.ts.batch;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.mail.SLMailer;
import vastera.core.smartelink.SLService;
import vastera.core.smartelink.SLThread;
import vastera.report.delivery.DeliveryInfo;
import vastera.report.delivery.EMailDeliveryInfo;
import vastera.report.delivery.PrintDeliveryInfo;
import vastera.report.delivery.ReportGenerationInfo;
import vastera.report.delivery.ReportSetResults;
import vastera.report.delivery.SLReportDeliveryManager;
import vastera.report.delivery.SLReportDeliveryManagerProxy;
import vastera.report.generationengine.ReportInput;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;

/**
 ************************************************************************************
 *  <pre>
 *   Helper class used to Print and Email Shipment Documents when called from GUI
 *  
 *  Log group: Log Group Mot_document_profile_distribution , mot_dpd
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
public class DocumentProfileDistribution {
	private static LogUtil m_Log;
	private static String m_ClassName = DocumentProfileDistribution.class.getName();
	private static SLReportDeliveryManagerProxy m_Proxy; 
	
	
    static {

		try {
			m_Log = new LogUtil(MotProperties.DOCUMENTS_PROFILE_DISTRIBUTION_LOG_GRP, m_ClassName);
			m_Proxy = new SLReportDeliveryManagerProxy(new SLService(SLReportDeliveryManagerProxy.REPORTDELIVERY_SERVICENAME, null));
			
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

    public DocumentProfileDistribution() throws Exception {
	   super();
	}

	public static void CustomPrintRequest(String p_strExptxNum, String p_strExptxType, String p_strSubOrg) throws Exception {

		String methodName = "DocumentProfileDistribution()";
		m_Log.logEntry(methodName,1);
		
		if(p_strExptxNum == null || p_strExptxNum.equals("") || 
			p_strExptxType == null || p_strExptxType.equals("")||
			p_strSubOrg == null || p_strSubOrg.equals("")){
				return;
		}
		
		StopWatch timer = new StopWatch();
		timer.start();

		EntityConnection aConnection = null;
		EntityContainer aContainer = null;
		DBRecord dbEmsExptx = null;
		try {	

			// Get Connection
			aConnection = EntityManager.GetDatabaseConnection();

			// Parse Key
			DBRecord dbTranKey =  new DBRecordKey("ems_exptx");
			dbTranKey.SetTableName("ems_exptx");
			dbTranKey.SetColumnValue("exptx_num", p_strExptxNum);
			dbTranKey.SetColumnValue("exptx_type", p_strExptxType);
			dbTranKey.SetColumnValue("sub_org", p_strSubOrg);
			
			// Build Container
			String[] theTables = { "ems_exptx", "ems_exptx_doc", "ems_exptx_doc_dest" };
			aContainer = EntityContainer.CreateContainer(dbTranKey.GetTableName(), theTables, dbTranKey, aConnection, aConnection.GetSchemaId());
			m_Log.logDebug("aContainer = [" + aContainer + "]", 1);
			if (aContainer != null && aContainer.GetHeaderRecord()!=null && 
			 (MotProperties.STATUS_OPEN.equals(aContainer.GetHeaderRecord().GetColumnValue("status")) 
			  || MotProperties.STATUS_CLOSED.equals(aContainer.GetHeaderRecord().GetColumnValue("status")))) 
			{
				List<String> aResultsList = generateDocs(aContainer.GetHeaderRecord(), aContainer);
				
				if(aResultsList !=null && aResultsList.size() > 0){
					SendEmailResults(p_strExptxNum, p_strExptxType, p_strSubOrg, aConnection, aResultsList);
				}
			} 
			
			
		}catch (Exception e)
		{
			e.printStackTrace();
			m_Log.logError(e, 1);
			throw new RuntimeException(e);
		} finally {
			EntityManager.FreeConnection(aConnection);
			// Stop the timer...
			timer.stop();
			m_Log.logPerform("Time to run Print Documents", timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}
	
	private static List<String> generateDocs(DBRecord p_dbrHeader, EntityContainer p_aContainer) throws Exception {
		String methodName = "generateDocs()";

		m_Log.logEntry(methodName, 1);
		List<String> aResultsList = new ArrayList<String>();
		ReportInput[] theReportInputList;
		ReportGenerationInfo theReportInfo;
		DeliveryInfo[] theDeliveryList;
		Set<ReportGenerationInfo> documentList;
		HashMap<DeliveryInfo, Set<ReportGenerationInfo>> emailHashMap = new HashMap<DeliveryInfo, Set<ReportGenerationInfo>>();
		
		try {
			theReportInputList = new ReportInput[3];
			theReportInputList[0] = new ReportInput("exptx_num");
			theReportInputList[0].m_InputValue = p_dbrHeader.GetColumnValue("exptx_num");
			theReportInputList[1] = new ReportInput("exptx_type");
			theReportInputList[1].m_InputValue = p_dbrHeader.GetColumnValue("exptx_type");
			theReportInputList[2] = new ReportInput("sub_org");
			theReportInputList[2].m_InputValue = p_dbrHeader.GetColumnValue("sub_org");

			p_aContainer.EnsureLoaded("ems_exptx_doc");
			p_aContainer.EnsureLoaded("ems_exptx_doc_dest");
			
			Vector<DBRecord> vExptxDocList = p_aContainer.GetRecordsByTableName("ems_exptx_doc");

			if (vExptxDocList != null && vExptxDocList.size() > 0) {
				m_Log.logDebug("No of records in ems_exptx_doc: " + vExptxDocList.size(), 1);
				
				for (int i = 0; i < vExptxDocList.size(); i++) {
					DBRecord dbrDocRec = (DBRecord) vExptxDocList.elementAt(i);
					String strDoc = (String)dbrDocRec.GetColumnValue("doc_id");

					m_Log.logDebug("Processing document: " + strDoc, 5);

					theReportInfo = new ReportGenerationInfo();
					theReportInfo = new ReportGenerationInfo(strDoc, null, null, theReportInputList);

					Vector<DBRecord> vDocDestList = p_aContainer.GetChildRecords(dbrDocRec.GetKey(), "ems_exptx_doc_dest");
					
					if (vDocDestList != null && vDocDestList.size() > 0) {
						m_Log.logDebug("No of records in the ems_exptx_doc_dest: " + vDocDestList.size(), 5);
						
						for (int j = 0; j < vDocDestList.size(); j++) {
							boolean noMatch = false;
							PrintDeliveryInfo aPrint;
							EMailDeliveryInfo aEmail;
							DBRecord dbrDocDestRec = (DBRecord) vDocDestList.elementAt(j);
							
							String strDestAddr = (String)dbrDocDestRec.GetColumnValueConvertNull("dest_addr");
							m_Log.logDebug("dest_addr: " + strDestAddr, 5);	

							int iDestId = dbrDocDestRec.GetColumnValueDoubleConvertNull("dest_id").intValue();
							m_Log.logDebug("dest_id: " + iDestId, 5);

							String strDestType = (String)dbrDocDestRec.GetColumnValueConvertNull("dest_type");
							m_Log.logDebug("dest_type: " + strDestType, 5);

							int iNumCopies = dbrDocDestRec.GetColumnValue("num_copies")!= null?
								dbrDocDestRec.GetColumnValueDoubleConvertNull("num_copies").intValue():0;
							m_Log.logDebug("num_copies: " + iNumCopies, 5);

							//Print each document as it comes to.. there is no need to consolidate
							if (strDestType != null && strDestType.equals("PRINT")) {
								aPrint = new PrintDeliveryInfo();
								aPrint.m_PrinterName = strDestAddr;
								aPrint.m_NumCopies = iNumCopies;

								//Existing logic will remain same for Printer logic
								ReportSetResults aResult = m_Proxy.PrintReport(theReportInfo, aPrint, SLReportDeliveryManager.REPORT_ALWAYS);
								 aResultsList.add(aResult.GetHTMLReport());
								if (aResult.AnyErrors()) {
									m_Log.logError(aResult.GetException(), 1);
								} 
							}
							
							//Consolidate based on the email id of the person do not send the documents until all documents read 
							if (strDestType != null && strDestType.equals("EMAIL")) {
								aEmail = new EMailDeliveryInfo();
								aEmail.m_FromAddress = (String)dbrDocRec.GetColumnValue("from_user");;
								aEmail.m_ToAddress = (String)dbrDocDestRec.GetColumnValueConvertNull("dest_addr");
								aEmail.m_Subject = (String)dbrDocRec.GetColumnValueConvertNull("subject");
								aEmail.m_Body = (String)dbrDocRec.GetColumnValueConvertNull("content");

								if(emailHashMap != null && !emailHashMap.isEmpty() && emailHashMap.size() > 0){
									Iterator<DeliveryInfo> iterator = emailHashMap.keySet().iterator();
									while (iterator.hasNext()) { 
										EMailDeliveryInfo key = (EMailDeliveryInfo)iterator.next();
										
										m_Log.logDebug("key.m_ToAddress:  "+key.m_ToAddress, 10);
										m_Log.logDebug("aEmail.m_ToAddress:  "+aEmail.m_ToAddress, 10);
										
										if(key.m_ToAddress.trim().equalsIgnoreCase(aEmail.m_ToAddress.trim())){
											Set<ReportGenerationInfo> existingValues = emailHashMap.get(key);
											if(existingValues!=null && existingValues.size() > 0 && !existingValues.contains(theReportInfo)){
												emailHashMap.get(key).add(theReportInfo);
												noMatch = false;
											}else{
												noMatch = false;
											}
											break;
										}else{
											noMatch = true;
										}
									}
									if(noMatch){
										documentList = new HashSet<ReportGenerationInfo>();
										documentList.add(theReportInfo);
										emailHashMap.put(aEmail,documentList );
										noMatch = false;
									}
								}else{
									//Empty hashmap so directly insert value applicable for first time
									documentList = new HashSet<ReportGenerationInfo>();
									documentList.add(theReportInfo);
									emailHashMap.put(aEmail,documentList );
								}
							}
						}
					} else {
						m_Log.logDebug("No of records in the ems_exptx_doc_dest: 0", 5);
					}
				}
			} else {
				m_Log.logDebug("No of records in ems_exptx_doc: 0", 1);
			}
            if(!emailHashMap.isEmpty() && emailHashMap.size() > 0){
            	m_Log.logDebug("Delivering Reports Size: " + emailHashMap.size(), 1);
				Iterator<DeliveryInfo> iterator = emailHashMap.keySet().iterator();  
				while (iterator.hasNext()) {  
					DeliveryInfo key = iterator.next(); 
                    //Adding logger to check the Delivery Info Values
					EMailDeliveryInfo aEmail = (EMailDeliveryInfo) key;
					
					m_Log.logDebug("Email From User: " + aEmail.m_FromAddress, 1);
					m_Log.logDebug("Email To Address: " + aEmail.m_ToAddress, 1);
					m_Log.logDebug("Email Subject: " + aEmail.m_Subject, 1);
					m_Log.logDebug("Email Content: " + aEmail.m_Body, 1);
                                        
                    theDeliveryList = new DeliveryInfo[1];
					theDeliveryList[0] = key;
                    Set<ReportGenerationInfo> value = emailHashMap.get(key);
                    ReportGenerationInfo[] reportList = new ReportGenerationInfo[value.size()];
                    Iterator<ReportGenerationInfo> it = value.iterator();
                    int count = 0;
                    m_Log.logDebug("Report Values : ",15);
                    while (it.hasNext()){
                    	ReportGenerationInfo report = it.next();
                    	 m_Log.logDebug(report.m_ReportName +" , ",1);
                    	reportList[count] = report;
                    	count++;
                    }
                   
                    ReportSetResults aResult = m_Proxy.DeliverReportSet(reportList, theDeliveryList, false, SLReportDeliveryManager.REPORT_ALWAYS);
                    aResultsList.add(aResult.GetHTMLReport());
					if (aResult!=null && aResult.AnyErrors()) {
						m_Log.logError(aResult.GetException(), 1);
					}
					
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			m_Log.logError(e, 1);
		}
		
		for(int i=0;i<aResultsList.size();i++){
			m_Log.logDebug("aResultsList  "+aResultsList.get(i).toString() , 5);	
		}
		
		m_Log.logExit(methodName, 1);
		
		return aResultsList;
	}
	
	private static void SendEmailResults(String p_strExptxNum, String p_strExptxType, String p_strSubOrg, EntityConnection aConnection, List<String> aResultsList) throws Exception{

		String userId = SLThread.GetSLSessionInfo().m_UserId;
	
		String strEmail = null;
		String p_aMessage = "";
		String status = "SUCCESS";
		String p_aMessage_HTML = "";
		boolean hasErrors = false;
		PreparedStatement aSQLStmt = null;
		ResultSet aResults = null;
		
			try {
			      	aSQLStmt = aConnection.PrepareStatement("select ts_user.email from ts_user where upper(ts_user.user_id) = upper(?)");
			      	aSQLStmt.setString(1, userId);      
			      	aResults = aSQLStmt.executeQuery();
			      	if (aResults.next()) 
			      	{
			      		strEmail = aResults.getString(1);
			      	}
			}
			catch(SQLException ee) {
			}
		
			
			
			if(strEmail!=null && !strEmail.trim().equals("")){
				
				m_Log.logDebug("strEmail : "+strEmail, 20);		
				
				String[] mailRecipient = new String[1];
				  		 
				mailRecipient[0] = strEmail;
		
				m_Log.logDebug(" mailRecipient: "+mailRecipient[0].toString(),20);
				
				for (int i=0; i < aResultsList.size(); i++)
				{
					if(aResultsList.get(i).indexOf("Generation Results")>-1)
					{
						p_aMessage = p_aMessage.concat((String) aResultsList.get(i).replace("Generation Results","Delivery # "+(i+1)));
					}
					if(aResultsList.get(i).indexOf("Failed")>-1){
						hasErrors = true;
					}
				}
				
				if(hasErrors){
					status = "FAILED";
				}
				
				String strSubject = "TSE DOCUMENT DISTRIBUTION RESULTS - Shipment#: "+p_strExptxNum + "  SubOrg: " +  p_strSubOrg +" - "+status;
				
				p_aMessage_HTML = "<HTML><HEAD></HEAD><BODY> " + p_aMessage + " </BODY></HTML>";
				
	            SLMailer localSLMailer = new SLMailer(strSubject.toUpperCase(), MotProperties.FROM_EMAIL, mailRecipient, p_aMessage_HTML, "text/html", null);
	
	            m_Log.logDebug("localSLMailer "+localSLMailer, 20);
	           
	            localSLMailer.Send(1, MotProperties.EMAIL_SERVER, null);
	            
	            m_Log.logDebug("Sent email to the recipient...",20);
			}
	} 
	
}
		