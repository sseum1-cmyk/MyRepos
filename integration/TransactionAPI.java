package com.mot.ts.integration; 

import org.w3c.dom.*; 
import vastera.core.invoker.*; 
import vastera.core.utils.*; 
import vastera.core.smartelink.*; 

/** 
 * <pre> 
 *  This is a proxy class for com.mot.ts.integration.Transaction. 
 *  This class can be used by external application to invoke Transaction.processExportTransaction(), 
 *  which will load the transactions into TradeSphere. 
 *  
 *
 *  Detailed design reference: 3.4.5
 *
 * <b>Maintenance History:</b> 
 *    By          Date      Comments 
 *    ---------------------------------------------------------------------- 
 *    c1406c      06/05/06  Intial creation 
 * <pre> 
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */ 

public class TransactionAPI 
{ 
        protected SLClientConnection m_SLConnection; 
        protected SLSessionInfo m_SessionInfo = null; 

        public TransactionAPI(SLClientConnection theSLConnection) 
        { 
                m_SLConnection = theSLConnection; 
        } 

        public TransactionAPI(SLClientConnection theSLConnection, SLSessionInfo theSessionInfo) 
        { 
                m_SLConnection = theSLConnection; 
                m_SessionInfo = theSessionInfo; 
        } 

        /** 
         * 
         * @param exptxGPDataXML 
         * GPData mapped to ems_exptx table. Refer to B2B API guide for generating a GPData. 
         * This GPData XML can contain multiple ems_exptx nodes to process more than one transaction. 
         * @param runExpDet 
         * Boolean to indicate whether to run export determination process or not. 
         * A value of true will run export determination. 
         * @return 
         * Returns an array of TransactionResult objects. If runExpDet flag was passed as false then 
         * the return result must be ignored. 
         * @throws Exception 
         */ 
        public TransactionResult[] processExportTransaction(Element exptxGPDataXML, boolean runExpDet) throws Exception 
        { 
                long aTotalStartTime = 0, aStartTime = 0; 
                boolean performanceLogging = SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_PERFORMANCE, 1);

                if ((performanceLogging) || (SLGate.m_SGLogMgr.IsLevelEnabled(SystemLogData.GROUP_SLMESSAGING, SystemLogData.TYPE_DEBUG, 1)))

                        SLGate.m_SGLogMgr.PrintLine( 
                                SystemLogData.GROUP_SLMESSAGING, 
                                SystemLogData.TYPE_PERFORMANCE, 
                                1, 
                                "SmarteLink Request TransactionAPI.processExportTransaction."); 

                if (performanceLogging) 
                        aTotalStartTime = aStartTime = System.currentTimeMillis(); 

                SLMarshalSerializer aSerializer = m_SLConnection.ConstructSerializer("com.mot.ts.integration.Transaction.processExportTransaction", 0, "", "ComplianceEngine");

                aSerializer.SerializeSLParam(exptxGPDataXML, Element.class); 
                aSerializer.SerializeSLParam(new Boolean(runExpDet), boolean.class); 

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
                                "Total TransactionAPI.processExportTransaction Time: " + (System.currentTimeMillis() - aTotalStartTime));

                }

                return tr; 
        } 

} 
  
