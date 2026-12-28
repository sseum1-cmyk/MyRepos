package com.mot.ts.integration;

import org.w3c.dom.Element;
import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.TradeSphere;
import com.mot.ts.util.StopWatch;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.utils.VasXMLUtils;
import vastera.transactionanalysis.*;
import java.util.*;


//cbqf63 04/24/09  Added code to set correct suboug on the Session object NEW.start
import vastera.core.invoker.SLMarshal_ToXML;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLSessionInfo;
import vastera.core.smartelink.SLSessionInfoFactory;
import vastera.core.smartelink.SLThread;
//cbqf63 04/24/09  Added code to set correct suboug on the Session object NEW.end

/**
 * <pre>
 *  This class serves as the API for loading the transactions into ems_exptx tables.
 *  
 *  <b>Log group:</b> <Mot_transaction_API, mot_tapi> <b>Log level:</b> 1
 *
 *  <b>Detailed design reference:</b> 3.4.5
 *
 * <b>Maintenance History:</b>
 *    By          Date      Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/05/06  Intial creation
 *    cbqf63      04/24/09  Added code to set correct suboug on the Session object
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class Transaction {
	EntityConnection m_Conn = null;
	private static String m_ClassName = Transaction.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.TRANS_API_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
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
	public TransactionResult[] processExportTransaction(Element exptxGPDataXML,
			boolean runExpDet) throws Exception {
		String methodName = "processExportTransaction()";
		StopWatch timer = new StopWatch();

		Vector result = new Vector();
		
		TransactionResult[] trList = null;

		m_Log.logEntry(methodName, 1);

		timer.start();

		try {
			m_Conn = EntityManager.GetDatabaseConnection();

			// 1.Load/update the transaction in TradeSphere
			m_Log.logDebug(
					"Processing Transaction XML: " + VasXMLUtils.GetElementContents(exptxGPDataXML),
					1);
								
			result = EntityManager.XMLDocumentSave(exptxGPDataXML, true,
					EntityManager.SchemaManagerGet(null), m_Conn);

			m_Log.logDebug(
					"Total transactions loaded in TradeSphere: " + result.size(),
					1);
					
			if (runExpDet) {
				
				trList = new TransactionResult[result.size()];
				
				for (int i = 0; i < result.size(); i++) {
					EntityContainer eCont = (EntityContainer) result
							.elementAt(0);

					// 2.Run Export determination
					m_Log.logDebug(
							"Running export determination on : "
									+ eCont.GetKey().toString(),
							1);



                                        //cbqf63 04/24/09  Added code to set correct suborg on the Session object NEW.start
                                        String strSubOrg =  (String) eCont.GetKey().GetColumnValue("sub_org");
			                //Set session info
                                        SLSessionInfo oInfo = SLThread.GetSLSessionInfo();
                                        oInfo.m_SubOrg = strSubOrg; 
                                        oInfo.m_Role = "EXPORT_CONTROL";  
                                        
		                        SLThread.SetSessionData("UTF8",
				                        new SLMarshal_ToXML(oInfo,
						        SLSessionInfo.class,
				                        "SessionInfo").GetContent("UTF8"),
				                        SLGate.m_SLGateInstance.GetSLGateAddress());      
                                        //cbqf63 04/24/09  Added code to set correct suboug on the Session object NEW.end

							
					TransactionAnalysisSupport
							.RunTransactionAnalysisWithConnection(
									"ED.XX.DEFAULT", eCont.GetKey().toString(),
									m_Conn, true);

					// 3.Customize the response
					m_Log.logDebug(
							"Customizing response for: "
									+ eCont.GetKey().toString(),
							1);
					
					String status = getTradeSphereStatus(eCont.GetKey());
					
					m_Log.logDebug(
							"TradeSphere Export det status: "
									+ status,
							1);

					trList[i] = new TransactionResult();
					
					trList[i] = ExpDetResponse
							.getCustomResponse(eCont.GetKey(),
									status);
				}

			} else {
				m_Log.logDebug(
						"Export determination will not be run as per the input parameter: "
								+ runExpDet, 1);
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);

			e.printStackTrace();
			throw e;

		} finally {
			EntityManager.FreeConnection(m_Conn);
			timer.stop();

			m_Log.logPerform("Total time to process the API call", timer, 1);

			m_Log.logExit(methodName, 1);
		}

		return trList;

	}
	
	private String getTradeSphereStatus (DBRecordKey dbr_key) throws Exception {
		String methodName = "getTradeSphereStatus()";
		String sql = "select status from ems_exptx where exptx_num = :exptx_num and exptx_type = :exptx_type and sub_org = :sub_org";
		
		m_Log.logEntry(methodName, 1);
		
		Vector list = TradeSphere.runSelectSql(sql, dbr_key, m_Conn);
		
		m_Log.logExit(methodName, 1);
		return (String)((DBRecord)list.elementAt(0)).GetColumnValue("status");
	}


}
