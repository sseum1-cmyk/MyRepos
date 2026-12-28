package com.mot.ts.integration;

import java.sql.Timestamp;
import java.util.Vector;

import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.invoker.SLMarshal_ToXML;
import vastera.core.utils.VasXMLUtils;
import vastera.sequencemgmt.SequenceManagerProxy;
import vastera.transactionanalysis.TransactionAnalysisSupport;

import com.mot.ts.MotProperties;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  This class serves as the API for re-running export determination on already existing transactions in the ems_exptx tables.
 *  <b>Log group:</b> <Mot_reprocess_transaction_API, mot_retapi> <b>Log level:</b> 1
 *
 *  <b>Maintenance History:</b>
 *    By          Date      Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      07/29/16  Initial creation
 *    
 * <pre>
 */

public class ReProcessTransaction {
	EntityConnection m_Conn = null;
	private static String m_ClassName = ReProcessTransaction.class.getName();
	private DBRecordKey emsExptxKey;
	private DBRecord emsExptx;
	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.REPROCESS_TRANS_API_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}


	/**
	 * 
	 * @param exptxGPData
	 * GPData will be TransactionResult[] object
	 * This GPData data can contain multiple ems_exptx nodes to process more than one transaction.
	 * @throws Exception
	 */
	public TransactionResult[] reProcessExportTransaction(TransactionDetails[] exptxGPData) throws Exception {
		String methodName = "reProcessExportTransaction()";
		StopWatch timer = new StopWatch();
		m_Log.logEntry(methodName, 1);
		timer.start();
		TransactionResult[] trList = null;
		try {
			m_Conn = EntityManager.GetDatabaseConnection();

			if(exptxGPData!=null && exptxGPData.length > 0)
				m_Log.logDebug("exptxGPData Length  :  "+exptxGPData.length, 10);
			
			if (exptxGPData!=null && exptxGPData.length>0) {
				trList = new TransactionResult[exptxGPData.length];

				for (int i = 0; i < exptxGPData.length; i++) {
					String strExptxNum = exptxGPData[i].exptxNum!=null && !exptxGPData[i].exptxNum.equals("")?exptxGPData[i].exptxNum:null;
					String strExptxType = exptxGPData[i].exptxType!=null && !exptxGPData[i].exptxType.equals("")?exptxGPData[i].exptxType:null;
					String strExptxSubType = exptxGPData[i].exptxSubType!=null && !exptxGPData[i].exptxSubType.equals("")?exptxGPData[i].exptxSubType:null;
					String strSubOrg = exptxGPData[i].subOrg!=null && !exptxGPData[i].subOrg.equals("")?exptxGPData[i].subOrg:null;
					
					if(strExptxNum==null || strExptxType == null || strExptxSubType == null || strSubOrg == null){
						m_Log.logDebug("Key Parameters Null : Skip Record and Continue processing next record", 10);
						continue;
					}
					
					// Insert an entry in audit table
					DBRecord dbRecord = new DBRecord("mot_reprocess_exptx");
					dbRecord.SetColumnValue("exptx_num", strExptxNum);
					dbRecord.SetColumnValue("exptx_type", strExptxType);
					dbRecord.SetColumnValue("exptx_sub_type", strExptxSubType);
					dbRecord.SetColumnValue("sub_org", strSubOrg);
					dbRecord.SetColumnValue("status", "Received Record. Starting process Export Determination");
					
					int intCount = 1;
					Double countObject = null;
					DBRecord auditRecordExists = null;
					boolean recordExists = false;
					m_Log.logDebug("dbRecord.GetKey() :  "+dbRecord.GetKey(), 10);
					recordExists = DBRecord.RecordExists((DBRecordKey)dbRecord.GetKey(), m_Conn);
					if(recordExists){
						auditRecordExists = DBRecord.Retrieve((DBRecordKey)dbRecord.GetKey(), m_Conn);
					
						if(auditRecordExists!=null){
							dbRecord.SetColumnValue("created_date", auditRecordExists.GetColumnValue("created_date"));
							dbRecord.SetColumnValue("last_modified_date", new Timestamp(System.currentTimeMillis()));
							countObject =  (Double) auditRecordExists.GetColumnValue("reprocess_count");
							intCount = countObject.intValue();
							intCount = intCount + 1;
							dbRecord.SetColumnValue("reprocess_count", new Double(intCount));
							TradeSphere.runUpdateSql(dbRecord, m_Conn);
						}
					}else{
						dbRecord.SetColumnValue("created_date", new Timestamp(System.currentTimeMillis()));
						dbRecord.SetColumnValue("last_modified_date", new Timestamp(System.currentTimeMillis()));
						dbRecord.SetColumnValue("reprocess_count", new Double(intCount));
						TradeSphere.runInsertSql(dbRecord, m_Conn);
					}
					
					// 1.Load the transaction in TradeSphere
					this.emsExptxKey = new DBRecordKey("ems_exptx");
					this.emsExptxKey.SetColumnValue("exptx_num", strExptxNum);
					this.emsExptxKey.SetColumnValue("exptx_type", strExptxType);
					this.emsExptxKey.SetColumnValue("exptx_sub_type", strExptxSubType);
					this.emsExptxKey.SetColumnValue("sub_org", strSubOrg);
					this.emsExptx = DBRecord.Retrieve((DBRecordKey)this.emsExptxKey, m_Conn);
					
					if(this.emsExptx!=null){
						// 2.Run Export determination
						m_Log.logDebug("Running export determination for: "+ this.emsExptx.GetKey().toString(),1);
						m_Log.logDebug("Exptx Record is : "+ this.emsExptx.toString(),10);
	
						String theKeyText = this.emsExptx.GetKey().toString();
						m_Log.logDebug("theKeyText is : "+ theKeyText,10);
						TransactionAnalysisSupport.RunTransactionAnalysisWithConnection("ED.XX.DEFAULT", theKeyText, m_Conn, true);
	
						// 3.Customize the response
						m_Log.logDebug("Customizing response for: "+ this.emsExptx.GetKey().toString(),1);
						
						String status = getTradeSphereStatus(this.emsExptx.GetKey());
						
						m_Log.logDebug("TradeSphere Export det status: "+ status,1);
						trList[i] = new TransactionResult();
						trList[i] = ExpDetResponse.getCustomResponse(this.emsExptx.GetKey(), status);
						
						//Set a ems_edi response after re-running export determination
						String strSerializedMsg = VasXMLUtils
								.GetElementContents(new SLMarshal_ToXML(trList[i],
										Object.class, "TransactionResult").AsXMLDoc()
										.getDocumentElement());
						
						m_Log.logDebug("strSerializedMsg :  "+strSerializedMsg, 10);
						
						// Insert into ems_edi table
						m_Log.logDebug(" Inserting record in ems_edi table ",1);
						insertSerializedResponse(this.emsExptx, strSerializedMsg);
						dbRecord.SetColumnValue("status", "Successfully Processed record and inserted data into ems_edi table");
						TradeSphere.runUpdateSql(dbRecord, m_Conn);
					}else{
						m_Log.logDebug("Non-Existant Record being sent for Reprocessing :  "+exptxGPData[i].exptxNum +"  "
								+exptxGPData[i].exptxType+"  "+exptxGPData[i].exptxSubType+"  "+exptxGPData[i].subOrg, 10);
						dbRecord.SetColumnValue("status", "Non-Existant Record being sent for Reprocessing");
						TradeSphere.runUpdateSql(dbRecord, m_Conn);
					}
				}
				
			} else {
				m_Log.logDebug(
						"Export determination will not be run as the input parameter is null", 1);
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

	private void insertSerializedResponse(DBRecord exptxRec, String strSerializedMsg)
			throws Exception {

				String methodName = "insertSerializedResponse";

				m_Log.logEntry(methodName, 1);
				m_Log.logDebug(" Get the next number for edi_id field ",10);


				// Get the next sequence number
				long lNextSeqNbr = SequenceManagerProxy.getNextValueByName(MotProperties.MOT_RESPONSE_SEQUENCE_NUMBER);
				String strNextNumber = String.valueOf(lNextSeqNbr);
				String exptx_num = (String) exptxRec.GetColumnValue("exptx_num");
				String exptx_type = (String) exptxRec.GetColumnValue("exptx_type");
				String sub_org = (String) exptxRec.GetColumnValue("sub_org");
				String exptx_sub_type = (String) exptxRec.GetColumnValue("exptx_sub_type");
				double header_id = (double) exptxRec.GetColumnValueDoubleConvertNull("user_number_2");
				String source_system = (String) exptxRec.GetColumnValue("b2b_source_system");
				String erp_instance_id = (String)exptxRec.GetColumnValue("user_varchar_4");
				

				m_Log.logDebug( " Next edi_id: "+ strNextNumber, 1);


				DBRecord dbr = new DBRecord("ems_edi");
				dbr.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
				dbr.SetColumnValue("edi_id", strNextNumber);
				dbr.SetColumnValue("edi_type", exptx_type);
				dbr.SetColumnValue("edi_sub_type", exptx_num);
				dbr.SetColumnValue("sent_location", sub_org);
				dbr.SetColumnValue("edi_description", exptx_sub_type);
				dbr.SetColumnValue("user_varchar_1", exptx_sub_type);
				dbr.SetColumnValue("user_number_1", header_id);
				dbr.SetColumnValue("sent_by", source_system);
				dbr.SetColumnValue("user_varchar_2", erp_instance_id);
				dbr.SetColumnValue("edi_status", MotProperties.STATUS_NEW);
				dbr.SetColumnValue("response_date", new Timestamp(System.currentTimeMillis()));
				dbr.SetColumnValue("response_message", strSerializedMsg);

				// Insert record in ems_edi table..
				m_Log.logDebug(" Ready to insert record in ems_edi table ",10);
				
				TradeSphere.runInsertSql(dbr, m_Conn);
				
				m_Log.logDebug(" Inserted record in ems_edi table ",10);

				m_Log.logExit(methodName, 1);

			}

}
