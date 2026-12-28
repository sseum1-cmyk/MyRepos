package com.mot.ts.integration; 

import vastera.core.invoker.SLMarshalDeserializer;
import vastera.core.invoker.SLMarshalSerializer;
import vastera.core.smartelink.SLClientConnection;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLSessionInfo;
import vastera.core.smartelink.SLThread;
import vastera.core.utils.SystemLogData;

/** 
 * <pre> 
 *  This is a proxy class for com.mot.ts.integration.ReProcessTransaction. 
 *  This class can be used by external application to invoke ReProcessTransaction.reProcessExportTransaction(), 
 *  which will re-run Export Determination on the existing transactions into TradeSphere. 
 *  
 *   <b>Maintenance History:</b> 
 *    By          Date      Comments 
 *    ---------------------------------------------------------------------- 
 *    bmwt63      07/29/16  Initial creation 
 * <pre> 
 *
 **/ 

public class ReProcessTransactionAPI 
{ 
        protected SLClientConnection m_SLConnection; 
        protected SLSessionInfo m_SessionInfo = null; 

        public ReProcessTransactionAPI(SLClientConnection theSLConnection) throws Exception 
        { 
                m_SLConnection = theSLConnection;
                m_SessionInfo = SLThread.GetSLSessionInfo();
        } 

        public ReProcessTransactionAPI(SLClientConnection theSLConnection, SLSessionInfo theSessionInfo) 
        { 
                m_SLConnection = theSLConnection; 
                m_SessionInfo = theSessionInfo; 
        } 

        /** 
         * 
         * @param exptxGPData
         * TransactionDetails pertaining to ems_exptx table.  
         * This TransactionDetails object array can contain multiple ems_exptx nodes to process more than one transaction. 
         * @throws Exception 
         */ 
        public void reProcessExportTransaction(TransactionDetails[] exptxGPData) throws Exception 
        { 
        	
        	SLGate.m_SGLogMgr.PrintLine( 
                    SystemLogData.GROUP_SLMESSAGING, 
                    SystemLogData.TYPE_PERFORMANCE, 
                    1, 
                    "exptxGPData Length :"+exptxGPData.length); 

        		long aTotalStartTime = 0, aStartTime = 0; 
                boolean performanceLogging = SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_PERFORMANCE, 1);

                if ((performanceLogging) || (SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_DEBUG, 1)))

                        SLGate.m_SGLogMgr.PrintLine( 
                                SystemLogData.GROUP_SLMESSAGING, 
                                SystemLogData.TYPE_PERFORMANCE, 
                                1, 
                                "SmarteLink Request ReProcessTransactionAPI.reProcessExportTransaction."); 

                if (performanceLogging) 
                        aTotalStartTime = aStartTime = System.currentTimeMillis(); 

                SLMarshalSerializer aSerializer = m_SLConnection.ConstructSerializer("com.mot.ts.integration.ReProcessTransaction.reProcessExportTransaction", 0, "", "ComplianceEngine");

                aSerializer.SerializeSLParam(exptxGPData, TransactionDetails[].class); 

                if (performanceLogging) 
                { 
                        SLGate.m_SGLogMgr.PrintLine( 
                                SystemLogData.GROUP_SLMESSAGING, 
                                SystemLogData.TYPE_PERFORMANCE, 
                                1, 
                                "Total Marshal Time: " + (System.currentTimeMillis() - aStartTime)); 
                        aStartTime = System.currentTimeMillis(); 
                } 

                TransactionResult[] tr = null; 
                SLMarshalDeserializer aDeserializer = m_SLConnection.SendSLRequest(aSerializer, m_SessionInfo); 

                tr = (TransactionResult[])aDeserializer.DeserializeSLParam((new TransactionResult[0]).getClass());


                if (performanceLogging) 
                { 
                        SLGate.m_SGLogMgr.PrintLine( 
                                SystemLogData.GROUP_SLMESSAGING, 
                                SystemLogData.TYPE_PERFORMANCE, 
                                1, 
                                "Total DeMarshal Time: " + (System.currentTimeMillis() - aStartTime)); 

                        SLGate.m_SGLogMgr.PrintLine( 
                                SystemLogData.GROUP_SLMESSAGING, 
                                SystemLogData.TYPE_PERFORMANCE, 
                                1, 
                                "Total ReProcessTransactionAPI.reProcessExportTransaction Time: " + (System.currentTimeMillis() - aTotalStartTime));

                }
        } 

} 
  
