package com.mot.ts.batch;


import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Properties;
import java.util.Set;
import java.util.Vector;

import vastera.core.appnotif.MessageRequest;
import vastera.core.appnotif.NotificationManager;
import vastera.core.appnotif.NotificationParameter;
import vastera.core.appnotif.Subscription;
import vastera.core.appnotif.SubscriptionDelivery;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.invoker.SLMarshal_ToXML;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLService;
import vastera.core.smartelink.SLSessionInfo;
import vastera.core.smartelink.SLSessionInfoFactory;
import vastera.core.smartelink.SLThread;
import vastera.core.utils.Configuration;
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
import com.mot.ts.util.TradeSphere;


/**
 * <pre>
 *  This Delivery Class will be invoked as a subscription to notification 7105
 *  and will deliver the documents attached to the Shipment transaction.
 *  
 *  Log group: mot_ddh
 *  Log level: 1+
 *
 *  Runs under: TradeSphere Admin Service
 *  Log File: AdminServer_<date_time_stamp>.log
 *  
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    cbqf63      02/20/2009  	Initial creation
 *    cbqf63      04/02/2009  	Modified to allow processing subsequent documents upon delivery errors
 *    bmwt63 	  03/07/2012	Modified logic to send email per user with multiple attachments. existing logic for print remains.
 *    c18530      07/18/2012	modified SQL statement that fetches the execution ID so that if NULL is found, that 0 is returned 
 *								instead. search on c18530_120718
 * <pre>
 */

public class DocumentDeliveryHandler implements SubscriptionDelivery {



	private static String m_ClassName = DocumentDeliveryHandler.class.getName();
	private static LogUtil m_Log;
	private static SLReportDeliveryManagerProxy m_Proxy;


	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.DOCUMENTS_DELIVERY_HANDLER_LOG_GRP, m_ClassName);
			m_Proxy = new SLReportDeliveryManagerProxy(new SLService(SLReportDeliveryManagerProxy.REPORTDELIVERY_SERVICENAME, null));
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}




	/**
	 * Default constructor
	 */
	public DocumentDeliveryHandler() throws Exception {
		super();
	}


	public void DeliverMessageRequest(MessageRequest theMessageRequest, Subscription theSubscription) throws Exception {



		String methodName = "DeliverMessageRequest()";
		m_Log.logEntry(methodName,1);


		StopWatch timer = new StopWatch();
		timer.start();


		EntityConnection aConnection = null;
		EntityContainer aContainer = null;
		String strEmsExptx_exptx_num = "";
		String strEmsExptx_exptx_type = "";
		String strEmsExptx_sub_org = "";
		String strDeliveryFlag = "";
		DBRecord dbEmsExptx = null;

		try {	

			//Set session info
			setSessionCredentials();

			// Get Connection
			aConnection = EntityManager.GetDatabaseConnection();


			// Get Transaction Key
			NotificationParameter[] parameters = theMessageRequest.parameters;
			
			int exec_id = 0;
			strEmsExptx_exptx_num = parameters[0].param_value;
			strEmsExptx_exptx_type = parameters[1].param_value;
			strEmsExptx_sub_org = parameters[2].param_value;
			String strEmsExptx_status = parameters[3].param_value;
			exec_id = Integer.parseInt(parameters[4].param_value.toString());
			m_Log.logDebug("Notification Param exec_id = [" + exec_id + "]", 1);
			m_Log.logDebug("Notification Param txn_status = [" + strEmsExptx_status + "]", 1);
			
			// Parse Key
			DBRecord dbTranKey =  new DBRecordKey("ems_exptx");//DBRecord.LoadText(sTranKey, DBRecord.class);
			dbTranKey.SetTableName("ems_exptx");
			dbTranKey.SetColumnValue("exptx_num", strEmsExptx_exptx_num);
			dbTranKey.SetColumnValue("exptx_type", strEmsExptx_exptx_type);
			dbTranKey.SetColumnValue("sub_org", strEmsExptx_sub_org);
			
			Integer iMaxAttemptsObj = MotProperties.MAX_ATTEMPTS;
			int iMaxAttempts = iMaxAttemptsObj.intValue();
			Integer iSleepIntervalObj = MotProperties.SLEEP_INTERVAL;
			int iSleepInterval = iSleepIntervalObj.intValue();
			int iCountAttempts = 0;
			boolean isStatusOpen = false;
			String strStatus = null;
			int transExecId = getTransExecId(strEmsExptx_exptx_num, strEmsExptx_exptx_type, strEmsExptx_sub_org, aConnection);
			
             m_Log.logDebug("transExecId = [" + transExecId + "]", 1);
             for (iCountAttempts = 0; iCountAttempts < iMaxAttempts && transExecId < exec_id; iCountAttempts++) {
             	m_Log.logDebug("[before sleep (ms): " + iSleepInterval + "] trans exec id: " + transExecId + " watiting", 3);
					Thread.sleep(iSleepInterval);		
					m_Log.logDebug("[after sleep (ms): " + iSleepInterval + "]", 3);
					m_Log.logDebug("Waited " + (iCountAttempts + 1) + " times, for a trans exec id equall to or greater than " + exec_id + ". trans exec id: " + transExecId, 2);
					transExecId = getTransExecId(strEmsExptx_exptx_num, strEmsExptx_exptx_type, strEmsExptx_sub_org, aConnection);
					m_Log.logDebug("end loop (new) trans exec id: " + transExecId, 1);
			}
             
             if (iCountAttempts == iMaxAttempts && transExecId < exec_id) {
					m_Log.logDebug("Warning! trans exec id: " + transExecId + "! Waited max retries of: " + iMaxAttempts + " each (ms): " + iSleepInterval + " and did not get trans exec id equal to (or greater than) " + exec_id + "!!", 1);
					//
					// need to throw an exception here "unable to get non pending status after waiting X ms for Y times"
					//
				} else {
					m_Log.logDebug("trans exec id of: " + transExecId + " found. Waited " + iSleepInterval + " ms, " + iCountAttempts + " times.", 1);
					// Keep checking status until OPEN or max attempts are reached 
					while (true)
					{

						strStatus = getTrasactionStatus(dbTranKey, aConnection); 

						if(strStatus != null && strStatus.equals("OPEN"))

						{
							isStatusOpen = true;
							break;  
						}

						if(iCountAttempts++ > iMaxAttempts)

						{
							break;
						}


						Thread.sleep(iSleepInterval);
					}
				}
                        
			
           //bmwt63 - End

			if(isStatusOpen == true)
			{
				// Build Container
				String[] theTables = { "ems_exptx", "ems_exptx_rex", "ems_exptx_doc", "ems_exptx_doc_dest" };
				aContainer = EntityContainer.CreateContainer(dbTranKey.GetTableName(), theTables, dbTranKey, aConnection, aConnection.GetSchemaId());
				m_Log.logDebug("aContainer = [" + aContainer + "]", 1);
				if (aContainer != null) 
				{
					// Check for Open record
					dbEmsExptx = aContainer.GetHeaderRecord();
					m_Log.logDebug("dbEmsExptx = [" + dbEmsExptx + "]", 1);

                    //bmwt63 - Start
					String strEmsExptx_AutoPrintFlag  = (String) dbEmsExptx.GetColumnValue("user_varchar_14");
					m_Log.logDebug("strEmsExptx_AutoPrintFlag = [" + strEmsExptx_AutoPrintFlag + "]", 1);

					boolean bSuccessfull = false;

						if (dbEmsExptx != null) 
						{

							// Print Documents only if status is OPEN and AutoPrintFlag is Y
							m_Log.logDebug("Printing/Emailing documents because the status is = [" + strEmsExptx_status + "] and strEmsExptx_AutoPrintFlag is = ["+strEmsExptx_AutoPrintFlag+ "]", 1);
							if(strEmsExptx_AutoPrintFlag!=null && !strEmsExptx_AutoPrintFlag.trim().equals("") && 
								strEmsExptx_AutoPrintFlag.equalsIgnoreCase("Y")){
									
									bSuccessfull = generateDocs(dbEmsExptx, aContainer);
							}


	    					if (!bSuccessfull) 
							{
								// Print was not successful
								m_Log.logDebug("Print/Email was not successful.", 1);

								//Send notification 10004 because some delivery failed
								Vector vstrParmList = new Vector();
								vstrParmList.addElement(strEmsExptx_exptx_num);
								vstrParmList.addElement(strEmsExptx_sub_org);
								SendNotification(vstrParmList, 10004);	
							}
						} 
					//}	
                    //bmwt63 - End
				} 
			}
			else
			{
				// Do not print documents
				m_Log.logDebug("Not printing/emailing documents because the status is = [" + strStatus + "]",1);


				//Send notification 10005 because transaction status was not OPEN
				Vector vstrParmList = new Vector();
				vstrParmList.addElement(strEmsExptx_exptx_num);
				vstrParmList.addElement(strEmsExptx_sub_org);
				SendNotification(vstrParmList, 10005);


			}
		} 
		catch (Exception e) 
		{
			e.printStackTrace();
			m_Log.logError(e, 1);
			throw new RuntimeException(e);
		} finally {
			EntityManager.FreeConnection(aConnection);
			// Stop the timer...
			timer.stop();
			m_Log.logPerform("Time to run Dell Print Documents", timer, 1);
			m_Log.logExit(methodName, 1);
		}

	}

	public void ConfigureSubscriptionDelivery(Configuration theConfiguration) {
		String methodName = "ConfigureSubscriptionDelivery()";
		m_Log.logEntry(methodName, 1);
		m_Log.logExit(methodName, 1);
	}



	private void setSessionCredentials () throws Exception {

		String methodName = "setSessionCredentials()";

		m_Log.logEntry(methodName, 1);

		Properties oProp = new Properties();

		oProp.put(SLSessionInfoFactory.SESSION_USER_ID, "TSADMIN");
		oProp.put(SLSessionInfoFactory.SESSION_USER_CTRY, "US");
		oProp.put(SLSessionInfoFactory.SESSION_USER_ROLE, "TS_ADMIN");
		oProp.put(SLSessionInfoFactory.SESSION_USER_SUBORG, "100");
		oProp.put(SLSessionInfoFactory.SESSION_USER_TIMEZONE, "");
		oProp.put(SLSessionInfoFactory.SESSION_USER_LOCALE, "");


		SLSessionInfoFactory oSessionFactory = SLSessionInfoFactory.GetInstance();
		SLSessionInfo oInfo = oSessionFactory.CreateSLSessionInfo(oProp);

		SLThread.SetSessionData("UTF8",
				new SLMarshal_ToXML(oInfo,
						SLSessionInfo.class,
				"SessionInfo").GetContent("UTF8"),
				SLGate.m_SLGateInstance.GetSLGateAddress());
		m_Log.logExit(methodName, 1);
	}



	/**
	 * Generate and deliver documents
	 * 
	 * @param p_dbrHeader - DBRecord of the shipment header record.
	 * @param p_strEmailFrom - String for the Email From address.
	 * @param p_aContainer - EntityContainer holding the container for the shipment.
	 * @return boolean true indicates that the delivery was successful  
	 */
	private static boolean generateDocs(DBRecord p_dbrHeader, EntityContainer p_aContainer) throws Exception {
		String methodName = "generateDocs()";

		m_Log.logEntry(methodName, 1);

		ReportInput[] theReportInputList;
		ReportGenerationInfo theReportInfo;
		DeliveryInfo[] theDeliveryList;
		Set<ReportGenerationInfo> documentList;
		HashMap<DeliveryInfo, Set<ReportGenerationInfo>> emailHashMap = new HashMap<DeliveryInfo, Set<ReportGenerationInfo>>();
		
		boolean bSuccess = true;
		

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
			Vector vExptxDocList = p_aContainer.GetRecordsByTableName("ems_exptx_doc");

			if (vExptxDocList != null && vExptxDocList.size() > 0) {
				m_Log.logDebug("No of records in ems_exptx_doc: " + vExptxDocList.size(), 1);
				
				
				for (int i = 0; i < vExptxDocList.size(); i++) {
					DBRecord dbrDocRec = (DBRecord) vExptxDocList.elementAt(i);
					String strDoc = (String)dbrDocRec.GetColumnValue("doc_id");


					m_Log.logDebug("Processing document: " + strDoc, 1);

					theReportInfo = new ReportGenerationInfo();
					theReportInfo = new ReportGenerationInfo(strDoc, null, null, theReportInputList);

					Vector vDocDestList = p_aContainer.GetChildRecords(dbrDocRec.GetKey(), "ems_exptx_doc_dest");

					if (vDocDestList != null && vDocDestList.size() > 0) {
						int iDocDestList = vDocDestList.size();
						m_Log.logDebug("No of records in the ems_exptx_doc_dest: " + iDocDestList, 1);
						
						for (int j = 0; j < vDocDestList.size(); j++) {
							boolean noMatch = false;
							DBRecord dbrDocDestRec = (DBRecord) vDocDestList.elementAt(j);

							PrintDeliveryInfo aPrint;
							EMailDeliveryInfo aEmail;

							String strDestAddr = (String)dbrDocDestRec.GetColumnValueConvertNull("dest_addr");
							m_Log.logDebug("dest_addr: " + strDestAddr, 1);	

							int iDestId = (int)((Double)dbrDocDestRec.GetColumnValueConvertNull("dest_id")).intValue();
							m_Log.logDebug("dest_id: " + iDestId, 1);

							String strDestType = (String)dbrDocDestRec.GetColumnValueConvertNull("dest_type");
							m_Log.logDebug("dest_type: " + strDestType, 1);


							int iNumCopies = 0;

							if(dbrDocDestRec.GetColumnValue("num_copies") != null)
							{	
								iNumCopies = (int)((Double)dbrDocDestRec.GetColumnValueConvertNull("num_copies")).intValue();
							}

							m_Log.logDebug("num_copies: " + iNumCopies, 1);

							if (strDestType != null && strDestType.equals("PRINT")) {
								aPrint = new PrintDeliveryInfo();
								aPrint.m_PrinterName = strDestAddr;
								aPrint.m_NumCopies = iNumCopies;

								//Existing logic will remain same for Printer logic
								ReportSetResults aResult = m_Proxy.PrintReport(theReportInfo, aPrint, SLReportDeliveryManager.REPORT_ALWAYS);

								if (aResult.AnyErrors()) {
									m_Log.logError(aResult.GetException(), 1);
									bSuccess = false;
								} 
							}
							if (strDestType != null && strDestType.equals("EMAIL")) {
								aEmail = new EMailDeliveryInfo();
								aEmail.m_FromAddress = (String)dbrDocRec.GetColumnValue("from_user");;
								aEmail.m_ToAddress = (String)dbrDocDestRec.GetColumnValueConvertNull("dest_addr");
								aEmail.m_Subject = (String)dbrDocRec.GetColumnValueConvertNull("subject");
								aEmail.m_Body = (String)dbrDocRec.GetColumnValueConvertNull("content");

								m_Log.logDebug("Email From User: " + aEmail.m_FromAddress, 10);
								m_Log.logDebug("Email To Address: " + aEmail.m_ToAddress, 10);
								m_Log.logDebug("Email Subject: " + aEmail.m_Subject, 10);
								m_Log.logDebug("Email Content: " + aEmail.m_Body, 10);

								if(emailHashMap != null && !emailHashMap.isEmpty() && emailHashMap.size() > 0){
									Iterator<DeliveryInfo> iterator = emailHashMap.keySet().iterator();
									while (iterator.hasNext()) { 
										EMailDeliveryInfo key = (EMailDeliveryInfo)iterator.next();
										m_Log.logDebug("Key Value:  "+key.m_ToAddress+"     Email Value:  "+aEmail.m_ToAddress,1);
										if(key.m_ToAddress.trim().equalsIgnoreCase(aEmail.m_ToAddress.trim())){
											m_Log.logDebug("Match Found:  "+aEmail.m_ToAddress,1);

											Set<ReportGenerationInfo> existingValues = emailHashMap.get(key);
                                                                                        
											if(existingValues!=null && existingValues.size() > 0 && 
                                               !existingValues.contains(theReportInfo)){
													emailHashMap.get(key).add(theReportInfo);
													noMatch = false;
													m_Log.logDebug("Element updated to Hashmap",1);
												}else{
													noMatch = false;
												}
												break;
											}else{
											noMatch = true;
										}
									}
									if(noMatch){
										m_Log.logDebug("No Key match Found...",1);
										documentList = new HashSet<ReportGenerationInfo>();
										documentList.add(theReportInfo);
										m_Log.logDebug("Adding document:  "+theReportInfo.m_ReportName +"   to email:  "+aEmail.m_ToAddress,1);
										emailHashMap.put(aEmail,documentList );
										noMatch = false;
									}
								}else{

									//Empty hashmap so directly insert value applicable for first time
									m_Log.logDebug("Adding document:  "+theReportInfo.m_ReportName +"   to email:  "+aEmail.m_ToAddress,1);
									documentList = new HashSet<ReportGenerationInfo>();
									documentList.add(theReportInfo);
									emailHashMap.put(aEmail,documentList );
								}
							}
						}

						m_Log.logDebug("Delivering document ID = " +  strDoc, 1);

						
					} else {
						m_Log.logDebug("No of records in the ems_exptx_doc_dest: 0", 1);
					}
				}
			} else {
				m_Log.logDebug("No of records in ems_exptx_doc: 0", 1);
			}

			if(emailHashMap != null && !emailHashMap.isEmpty() && emailHashMap.size() > 0){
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
                    m_Log.logDebug("Report Values : ",1);
                    while (it.hasNext()){
                    	ReportGenerationInfo report = it.next();
                    	 m_Log.logDebug(report.m_ReportName +" , ",1);
                    	reportList[count] = report;
                    	count++;
                    }
                   
					ReportSetResults aResult = m_Proxy.DeliverReportSet(reportList, theDeliveryList, false, SLReportDeliveryManager.REPORT_ALWAYS);
			
					if (aResult!=null && aResult.AnyErrors()) {
						m_Log.logError(aResult.GetException(), 1);
						bSuccess = false;
						break;
					}
					
				}
			}
		} catch (Exception e) {
			bSuccess = false;
			e.printStackTrace();
			m_Log.logError(e, 1);
		}
		m_Log.logExit(methodName, 1);
		return bSuccess;
	}



	/**
	 * Get transaction status from database
	 * 
	 * @param p_dbTranKey - DBRecord holds the transaction header information 
	 * @param p_aConnection - EntityConnection is the connection used in the query .
	 * @return String for the transaction status
	 */
	private static String getTrasactionStatus(DBRecord p_dbTranKey, EntityConnection p_aConnection) throws Exception 
	{
		String methodName = "getTrasactionStatus()";
		m_Log.logEntry(methodName,1);
		String returnStrStatus = null;


		String strEmsExptx_exptx_num = (String) p_dbTranKey.GetColumnValue("exptx_num");
		m_Log.logDebug("strEmsExptx_exptx_num = [" + strEmsExptx_exptx_num + "]", 1);

		String strEmsExptx_exptx_type = (String) p_dbTranKey.GetColumnValue("exptx_type");
		m_Log.logDebug("strEmsExptx_exptx_type = [" + strEmsExptx_exptx_type + "]", 1);

		String strEmsExptx_sub_org = (String) p_dbTranKey.GetColumnValue("sub_org");
		m_Log.logDebug("strEmsExptx_sub_org = [" + strEmsExptx_sub_org + "]", 1);


		// Query to retrieve data..
		String strEmsExptxQuery = "select status "
			+ " from ems_exptx "
			+ " where exptx_num = :exptx_num "
			+ " and exptx_type = :exptx_type  "
			+ " and sub_org = :sub_org ";


		//Passing parameters...	
		DBRecord aEmsExptxKey = new DBRecord("ems_exptx");		 				   
		aEmsExptxKey.SetColumnValue("exptx_num", strEmsExptx_exptx_num);
		aEmsExptxKey.SetColumnValue("exptx_type", strEmsExptx_exptx_type);
		aEmsExptxKey.SetColumnValue("sub_org", strEmsExptx_sub_org);


		//Executing the query...
		m_Log.logDebug("executing query to retrieve transaction status:" , 1);
		Vector aEmsExptxRecList = TradeSphere.runSelectSql(strEmsExptxQuery, aEmsExptxKey, p_aConnection);

		if (aEmsExptxRecList != null && aEmsExptxRecList.size() > 0) {
			DBRecord aEmsExptxRec = (DBRecord) aEmsExptxRecList.elementAt(0);
			returnStrStatus = (String) aEmsExptxRec.GetColumnValue("status");
		}
		m_Log.logExit(methodName, 1);
		return returnStrStatus;
	}


	/**
	 * Sends notification  
	 * 
	 * @param p_aConnection - EntityConnection is the connection used in the query .
	 * @return DBRecord for the client value record containing the Delivery Flag and Email From address 
	 */
	private static DBRecord getDocumentDeliveryClientTypeValue(EntityConnection p_aConnection) throws Exception 
	{
		String methodName = "getDocumentDeliveryClientType()";
		m_Log.logEntry(methodName,1);
		DBRecord returnRec = null;

		// Query to retrieve data..
		String strQuery = "select alt_value as delivery_flag, description as email_from "
			+ " from ems_clienttype_value "
			+ " where client_type = 'DOCUMENT_DELIVERY' and "
			+ " client_type_group = 'DELL' and "
			+ " sub_org = '100' and "
			+ " client_type_value = 'DELIVER_DOCUMENTS' ";


		// Executing the query...
		Vector results = TradeSphere.runSelectSql(strQuery,null, p_aConnection);
		if (results != null && results.size() > 0) {
			returnRec = (DBRecord) results.elementAt(0);
		}
		m_Log.logExit(methodName, 1);
		return returnRec;
	}


	/**
	 * Sends notification  
	 * 
	 * @param p_vstrParmList - Vector containing Shipment number and Sub Org that is used in the subject and body.
	 * @param p_iNotificationId - int containing notification ID.
	 */
	private static void SendNotification(Vector p_vstrParmList, int p_iNotificationId) 
	throws Exception
	{
		String methodnameStr = "SendNotification()";

		// Logging method entry
		m_Log.logEntry(methodnameStr,1);

		m_Log.logDebug("p_vstrParmList: ".concat(p_vstrParmList.toString()), 1);

		// Create the message set identifier
		Integer nMessageSet = NotificationManager.CreateMessageSet();

		try
		{
			// Create the message
			MessageRequest oMessageRequest = NotificationManager.CreateMessage(SLThread.GetSLSessionInfo().m_SubOrg, 
					p_iNotificationId, m_ClassName, null, null, null);

			if (p_vstrParmList != null)
			{
				for (int i=0; i < p_vstrParmList.size(); i++)
				{
					m_Log.logDebug("Calling oMessageRequest.SetParameter with: theParamId [".
							concat(Integer.toString(i + 1)).concat("] theValue [").concat((String)p_vstrParmList.elementAt(i)).
							concat("]"), 1); 

					oMessageRequest.SetParameter((i + 1),(String)p_vstrParmList.elementAt(i));
				}
			}

			// Send the message
			NotificationManager.SendMessage(nMessageSet, oMessageRequest);


			// Commit the message
			NotificationManager.CommitSend(nMessageSet);
		}
		catch (Exception e)
		{
			// Abort the message
			NotificationManager.AbortSend(nMessageSet);
			throw e;
		}
		finally
		{
			m_Log.logExit(methodnameStr, 1);
		}
	}

        private int getTransExecId(String exptx_num, String exptx_type, String sub_org, EntityConnection m_Conn) throws Exception {
		Vector aResultsList = null;
		String methodName = "getTransExecId()";

		// logging..
		m_Log.logEntry(methodName, 1);
		
		// c18530_120718 start
		m_Log.logDebug("getTransExecId Sub Org: " + sub_org, 5);
		m_Log.logDebug("getTransExecId Exptx Type: " + exptx_type, 5);
		m_Log.logDebug("getTransExecId Exptx Num: " + exptx_num, 5);
		// c18530_120718 end
		
		// Creating query...
		// c18530_120718 start
		String strquery = "Select nvl(max(execution_id), 0) as max_exec_id from ems_exptx_rex "
		// c18530_120718 end
			+ " where exptx_num =:exptx_num and exptx_type =:exptx_type and " 
			+ " sub_org = :sub_org";

		

		DBRecord params = new DBRecord("ems_exptx_rex");
		params.SetColumnValue("exptx_num", exptx_num);
		params.SetColumnValue("exptx_type", exptx_type);
		params.SetColumnValue("sub_org", sub_org);

		// Executing the query...
		aResultsList = TradeSphere.runSelectSql(strquery, params, m_Conn);

		if ((aResultsList == null) || (aResultsList.isEmpty() == true)) {
			m_Log.logExit(methodName, 1);
			return 0;		// #### cannot return null for an int need to return 0, should we use Integer type here instead of int?
		} else {
			DBRecord MaxValRecord = (DBRecord) aResultsList.elementAt(0);

			m_Log.logDebug("FOUND " + aResultsList.size() + " records", 1);
			m_Log.logDebug("DATA " + MaxValRecord.GetColumnValue("MAX_EXEC_ID"), 1);
			//int exec_id = Integer.parseInt(MaxValRecord.GetColumnValue("max_exec_id").toString());
			int exec_id = ((Number)MaxValRecord.GetColumnValue("max_exec_id")).intValue();

			m_Log.logExit(methodName, 1);
			return exec_id;

		}

	}
}
