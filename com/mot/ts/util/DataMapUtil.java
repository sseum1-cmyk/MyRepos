package com.mot.ts.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Vector;

import vastera.core.appnotif.MessageRequest;
import vastera.core.appnotif.NotificationManager;
import vastera.core.exception.InvalidValueException;

/**
 ************************************************************************************
 *  <pre>
 *   This class is used to send completion notification when data maps complete
 * 
 *   When called from a datamap and executed via a scheduled job - logging will be
 *   performed under the TransforamtionServer which writes to the TEngin_<datetime>.log 
 *   file.
 *
 *   <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      07/12/2012   Initial creation
 *  </pre>
 ************************************************************************************
 */


public class DataMapUtil
{
   
	private static LogUtil m_Log;
	private static String m_ClassName = DataMapUtil.class.getName();
	
	static {

		try {
			m_Log = new LogUtil("mot_datamaputil", m_ClassName);
			
		} catch (Exception e) {
			e.printStackTrace();
		}

	}
	
	public static  void SendDatamapCompletionNotification(String datamapName, String statusText, String detailedMessage,  
		Vector messagesArray, StopWatch timer, int m_recordsLoaded, int m_recordsNotLoaded) {
	   String methodName = "SendDatamapCompletionNotification";
	   m_Log.logEntry(methodName, 1);
           int notificationId = 11015;
           Date sysDate = new Date();
           SimpleDateFormat formatter = new SimpleDateFormat("yyyy.MM.dd.HH.mm.ss"); 
           String strSysDate = formatter.format(sysDate);
           String subject = "Datamap: " + datamapName + " completed: "  + statusText + " at: " +strSysDate;
           String body = "";
           if(detailedMessage!=null){
        	   body = detailedMessage +"\n\n";
           }
        
           m_Log.logDebug("DataMap Name:  "+datamapName, 5);
           m_Log.logDebug("Status:  "+statusText, 5);
           m_Log.logDebug("Detailed Message:  "+detailedMessage, 5);
           if(messagesArray!=null && messagesArray.size() > 0){
        	   body = body +"\n Errored Records: \n";
        	for (int n=0; n < messagesArray.size(); n++) {
        		body = body +"\n"+ messagesArray.get(n)+".";
        	}
           }
           
           if(timer!=null ){
        	   body = body + "\n\n"+ "Total Time Taken to Process the Records: "+timer.getDuration()+" Milli Seconds.";
        	   m_Log.logDebug("Total Time Taken to Process the Records: "+timer.getDuration()+" Milli Seconds.",5);
           }
           body = body + "\n"+ "Total Number of Records Read for Processing: "+m_recordsLoaded+".";
           body = body + "\n"+ "Total Number of Records Processed: "+(m_recordsLoaded-m_recordsNotLoaded)+".";
           body = body + "\n"+ "Total Number of Records Not Processed: "+m_recordsNotLoaded+".";
           
           m_Log.logDebug("Total Number of Records Read for Processing: "+m_recordsLoaded,5);
           m_Log.logDebug("Total Number of Records Processed: "+(m_recordsLoaded-m_recordsNotLoaded),5);
           m_Log.logDebug("Total Number of Records Not Processed: "+m_recordsNotLoaded,5);
           
           m_Log.logDebug("NotificationManager - Subject: "+subject,5);
           m_Log.logDebug("NotificationManager - Body: "+body,5);
           MessageRequest aMessageRequest = NotificationManager.CreateMessage("100", notificationId, datamapName, null, null, null);
           Integer aSetId = NotificationManager.CreateMessageSet();
        
           aMessageRequest.SetParameter(1, subject);
           aMessageRequest.SetParameter(2, body);
     
           aMessageRequest.SetCondition("datamap", datamapName);
           aMessageRequest.SetCondition("status", statusText);
        
    	   try {
    		m_Log.logDebug("Notification Manager Send Message ", 5);
    		NotificationManager.SendMessage(aSetId, aMessageRequest);
    		NotificationManager.CommitSend(aSetId);
    		m_Log.logDebug("Notification Manager Message Sent...", 5);
    	   } catch (Exception e) {
    		try {
    			m_Log.logDebug("Notification Manager Abort Message ", 5);
			NotificationManager.AbortSend(aSetId);
			m_Log.logDebug("Notification Manager Message Aborted...", 5);
		} catch (InvalidValueException e1) {
			e1.printStackTrace();
		        m_Log.logError(e1, 1);
		}
    	        m_Log.logError(e, 1);
    	   }
    	   m_Log.logExit(methodName, 1);
	}

}
