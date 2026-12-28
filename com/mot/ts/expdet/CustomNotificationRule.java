package com.mot.ts.expdet;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.appnotif.ActionItemInfo;
import vastera.core.appnotif.MessageRequest;
import vastera.core.appnotif.NotificationManager;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.smartelink.SLGate;
import vastera.core.smartelink.SLThread;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  This export determination rule will send notifications for failed rules based on the configurations.
 *  Configurations must be set per policy run. Any changes to configurations will require an application
 *  bounce. 
 *
 *  <b>Log group:</b> <Mot_custom_notification_rule, mot_cnr> <b>Log level:</b> 1
 *
 *  <b>Detailed design reference:</b> 3.3.10
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1456c      06/23/2006   Initial creation
 *    Mike Linning  12/12/2008   Added conditional logic for Region filtering on Notifications (see MDL1)
 *    Rajesh Krishna 12/23/2008  Added conditional logic support for exporter_partner_id (Warehouse for CHS) (see RK1)
 *    Rajesh Krishna 12/23/2008  Changed region references to be user_varchar_13 instead of erp_varchar_2
 *    C18530	  12/16/2010   changes for ex det unsolicite response changes
 *    bmwt63	  03/07/2012    Added changes to send out the Event ID 10007, but only on SHIPMENTS that are in OPEN status
 *    C18530	  06/04/2012   changes to populate ems_edi with ems_exptx.exptx_sub_type
 *    khw743	  06/11/2012   RFC59981 changes
 * </pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */
public class CustomNotificationRule extends GenericRule {

	private static HashMap m_NotifConfigMap;
	private static String m_ClassName = CustomNotificationRule.class.getName();

	private static LogUtil m_Log;


	static {

		try {
			m_Log = new LogUtil(MotProperties.CUST_NOTF_RULE_LOG_GRP, m_ClassName);
			getCustomNotifications();
		} catch (Exception e) {
			m_Log.logError(e, 1);
		}
	}

	/**
	 * Method to select data from ems_clienttype_value 
	 * where sub_org = '100' and client_type = 'EXPDET_NOTIFICATION'
	 */
	private static void getCustomNotifications() throws Exception {

		EntityConnection oCon = null;
		Vector aResultsList = null;
		// method name...
		String methodName = "GetCustomNotifications()";
		// Get connection..
		try {
			oCon = EntityManager.GetDatabaseConnection();
			// logging..
			m_Log.logEntry(methodName, 1);

			// Creating query..
			String strClientTypeQuery = "Select client_type_group, client_type_value,"
					+ " alt_value, user_number_1, nvl(user_varchar_1, 'HEADER') user_varchar_1"
					+ " from ems_clienttype_value"
					+ " where sub_org = :sub_org "
					+ " and client_type = :client_type"
					+ " order by client_type_group";
			// Passing parameters
			DBRecord ClientTypeRec = new DBRecord("ems_clienttype_value");
			ClientTypeRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
			ClientTypeRec.SetColumnValue("client_type", MotProperties.CUST_NOTF_RULE_CLNT_TYP);
			// Executing query..
			aResultsList = TradeSphere.runSelectSql(strClientTypeQuery,
					ClientTypeRec, oCon);

			if (aResultsList != null) {
				String strPolicy = null;
				String strRuleName = null;
				String strKey = null;

				m_NotifConfigMap = new HashMap();

				for (int j = 0; j < aResultsList.size(); j++) {
					DBRecord db = (DBRecord) aResultsList.elementAt(j);

					strPolicy = (String) db.GetColumnValue("client_type_group");
					strRuleName = (String) db
							.GetColumnValue("client_type_value");
					// Create key to find record...
					strKey = strPolicy + strRuleName;

					if (!m_NotifConfigMap.containsKey(strKey)) {
						m_NotifConfigMap.put(strKey, db);
					}
				}
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
		} finally {
			// logging...
			m_Log.logExit(methodName, 1);
			EntityManager.FreeConnection(oCon);
		}
	}

	// Default Constructor..
	public CustomNotificationRule() throws Exception {
		super();
	}

	/**
	 * Invokes the rule for a given transaction for Orders and Shipments
	 * 
	 * @param parameters
	 *            the transaction to run
	 */
	public void RuleInvoke(ComplianceEngineInvocationParameters parameters)
			throws Exception {
		// method name...
		String methodName = "RuleInvoke()";
		// logging
		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		StandardizedExecutionInfo aStdExecInfo = null;

		// Get a reference to the following objects
		// - policy execution results object
		// - result set object for this rule
		// - target transaction container
		// - reserved database connection
		// - standard execution info object

		// Variables....
		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),
				RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		try {

			DBRecord aEmsExptxRec = null;
			String strExptx_num = null;
			String strExptx_type = null;
			String strExptx_subOrg = null;
			String strb2bSourSys = null;
			Object b2bSourSysObj = null;
			Object exptxsubtypeObj = null;
			String strexptxsubtype = null;
			Object businessUnitObj = null;
			String strBusUnit = null;
			String strErpInstanceId = null;
	/*MDL1*/
                        Object regionObj = null;
                        String strRegion = null;
	// C18530 12/16/2010 - change begin
			Object statusObj = null;
			String strStatus = null;
			// C18530 12/16/2010 - change end
			
			
			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.CUST_NOTF_RULE_DESC);
					
			// Get Header Record...
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName(
					"ems_exptx").elementAt(0);
			m_Log.logDebug(
					" Get header record and some fields :",
					1);
					
			// Get the key fields for ems_exptx table
			strExptx_num = (String) aEmsExptxRec.GetColumnValue("exptx_num");
			strExptx_type = (String) aEmsExptxRec.GetColumnValue("exptx_type");
			strExptx_subOrg = (String) aEmsExptxRec.GetColumnValue("sub_org");

			// Get several fields from ems_exptx table..
			b2bSourSysObj = aEmsExptxRec.GetColumnValue("b2b_source_system");
			exptxsubtypeObj = aEmsExptxRec.GetColumnValue("exptx_sub_type");
			businessUnitObj = aEmsExptxRec.GetColumnValue("user_varchar_3");
			strErpInstanceId = (String) aEmsExptxRec.GetColumnValueConvertNull("user_varchar_4");
	/*MDL1*/
                        regionObj = aEmsExptxRec.GetColumnValue("user_varchar_13");
	/*MDL1*/

			if (b2bSourSysObj != null) {
				strb2bSourSys = (String) aEmsExptxRec
						.GetColumnValue("b2b_source_system");
			} else {
				strb2bSourSys = "";
			}

			if (exptxsubtypeObj != null) {
				strexptxsubtype = (String) aEmsExptxRec
						.GetColumnValue("exptx_sub_type");
			} else {
				strexptxsubtype = "";
			}

			if (businessUnitObj != null) {
				strBusUnit = (String) aEmsExptxRec
						.GetColumnValue("user_varchar_3");
			} else {
				strBusUnit = "";
			}
	/*MDL1*/
			if (regionObj != null) {
				strRegion = (String) aEmsExptxRec
						.GetColumnValue("user_varchar_13");
			} else {
				strRegion = "";
			}
	/*MDL1*/
			
			// C18530 12/16/2010 - change begin
			// send out custom notification application event ID 10006 to invoke ExpDetListener subscription
			
			statusObj = aEmsExptxRec.GetColumnValue("status");
			if (statusObj != null) {
				strStatus = (String) aEmsExptxRec
						.GetColumnValue("status");
			} else {
				strStatus = "";
			}
			
			int intExec_Id = ((Number)aRuleExecInfo.rexRecord.GetColumnValue("execution_id")).intValue();
			
			// C18530 06/04/2012 - change start
			sendExpDetListenerNotification(strExptx_num, strExptx_type, strExptx_subOrg, strStatus, intExec_Id, strb2bSourSys, strexptxsubtype, 10006, strErpInstanceId);
			// C18530 06/04/2012 - change end
			// C18530 12/16/2010 - change end
			
			//bmwt63 - Change start
				if(strExptx_type!=null && !strExptx_type.trim().equalsIgnoreCase("") 
					&& strExptx_type.trim().equalsIgnoreCase("EXPTX_SHIPMENT") && strStatus!=null && !strStatus.trim().equalsIgnoreCase("") 
					&& strStatus.trim().equalsIgnoreCase("OPEN")){
					// C18530 06/04/2012 - change start
					sendExpDetListenerNotification(strExptx_num, strExptx_type, strExptx_subOrg, strStatus, intExec_Id, strb2bSourSys, strexptxsubtype, 10007, strErpInstanceId);
					// C18530 06/04/2012 - change end
				}
			//bmwt63 - Change end
			m_Log.logDebug(
					" Check if m_NotifConfigMap HashMap has data :",
					1);
					
			if (m_NotifConfigMap == null || m_NotifConfigMap.isEmpty() == true) {
				// if configuratiuon does not exist for policy..
				// do nothing...
				m_Log.logDebug(
						" Notif configurations doesn't exist ",
						1);
						
				return;
			}

			// get policy name..
			Vector aRexRecList = null;
			// Get the rex records from ems_exptx_rex table..
			m_Log.logDebug(
					" Retrieving the ems_exptx_rex records :",
					1);
					
			aRexRecList = aContainer.GetRecordsByTableName("ems_exptx_rex");
			if (aRexRecList != null) {
				// Cycle for ems_exptx_rex table records...
				m_Log.logDebug(
						" There are records in ems_exptx_rex table :",
						1);
						
				m_Log.logDebug(
						" NotifConfigMap size:" + m_NotifConfigMap.size(),
						1);
						
				for (int j = 0; j < aRexRecList.size(); j++) { // For Rex table

					Object RuleNameObj = null;
					Object RuleStatusObj = null;
					Object PolicyNameObj = null;
					String strPolicy = null;
					String strRuleName = null;
					String strRuleStatus = null;
					
					// Record in ems_exptx_rex
					DBRecord aRexRec = (DBRecord) aRexRecList.elementAt(j);

					RuleNameObj = aRexRec.GetColumnValue("display_rule_name");
					RuleStatusObj = aRexRec.GetColumnValue("rule_status");
					PolicyNameObj = aRexRec
							.GetColumnValue("display_policy_name");
					// Get the Rule status
					if (RuleStatusObj != null) {
						strRuleStatus = (String) aRexRec
								.GetColumnValue("rule_status");
					} else {
						strRuleStatus = "";
					}

					// Get the Rule Name
					if (RuleNameObj != null) {
						strRuleName = (String) aRexRec
								.GetColumnValue("display_rule_name");
					} else {
						strRuleName = "";
					}

					// Get the Rule Name
					if (PolicyNameObj != null) {
						strPolicy = (String) aRexRec
								.GetColumnValue("display_policy_name");
					} else {
						strPolicy = "";
					}
					String Key = strPolicy + strRuleName;
					m_Log.logDebug(
							"key POLICYNAME + POLICY RULE :" + strPolicy + " "
									+ strRuleName,
							1);
							

					m_Log.logDebug(
							"Rule Status :" + strRuleStatus,
							1);
							

					if (m_NotifConfigMap.containsKey(Key)) {
						m_Log.logDebug(
								"Notification configuration exists for rule",
								1);
								
						Object UserNumber1Obj = null;
						Object AltValueObj = null;
						Number UserNumber1 = null;
						String strAltValue = null;
						int UserNumber = 0;
						
						boolean bLineLevel = false;
						HashMap hmExporterMsgList = new HashMap();

						// Get the rule name configured...
						DBRecord aCustomNotRec = (DBRecord) m_NotifConfigMap
								.get(Key);
						// Get columns from the client_typevalue table..
						UserNumber1Obj = aCustomNotRec
								.GetColumnValue("user_number_1");
						AltValueObj = aCustomNotRec.GetColumnValue("alt_value");

						if (UserNumber1Obj != null) {
							UserNumber1 = (Number) aCustomNotRec
									.GetColumnValue("user_number_1");
							UserNumber = UserNumber1.intValue();
						}

						if (AltValueObj != null) {
							strAltValue = (String) aCustomNotRec
									.GetColumnValue("alt_value");
						} else {
							strAltValue = "";
						}
						
						//Check if this is a line level failure
						if (((String)aCustomNotRec.GetColumnValue("user_varchar_1")).equalsIgnoreCase("LINE")) {
							m_Log.logDebug("Line level failure: " + Key, 5);
							bLineLevel = true;
						}

						Vector aRexMsgRecList = null;
						aRexMsgRecList = aRexRec
								.GetChildRecords("ems_exptx_rex_msg");
						if (aRexMsgRecList != null) {
							String strRexMessages = "";
							// Cycle for ems_exptx_rex_msg records..
							for (int l = 0; l < aRexMsgRecList.size(); l++) {
								Object RexMessagesObj = null;
								Object ValStatusObj = null;
								String strValStatus = null;
								DBRecord aRexMsgRec = null;
								Object oItemNum;
								String strItemNum;
								aRexMsgRec = (DBRecord) aRexMsgRecList
										.elementAt(l);

								ValStatusObj = aRexMsgRec
										.GetColumnValue("val_status");
								if (ValStatusObj != null) {
									strValStatus = (String) aRexMsgRec
											.GetColumnValue("val_status");
									if (strValStatus.equals(MotProperties.MSG_STATUS_ERROR)
											|| strValStatus
													.equals(MotProperties.MSG_STATUS_ERROR_LINK)
											|| strValStatus.equals(MotProperties.MSG_STATUS_WARNING)
											|| strValStatus
													.equals(MotProperties.MSG_STATUS_WARNING_LINK)) {
										// Getting all the messages from
										// ems_exptx_rex_msg table..
										RexMessagesObj = aRexMsgRec
												.GetColumnValue("message");
										if (RexMessagesObj != null) {
											strRexMessages = strRexMessages
													+ (String) aRexMsgRec
															.GetColumnValue("message")
													+ " \n";
										}
										
										//For line level rules group messages based on exporter
										if (bLineLevel) {
											m_Log.logDebug("Processing Rex Msg: " + aRexMsgRec.GetKey().toString(), 5);
											DBRecordKey dbrkItem = null;
											DBRecord dbrExporter = null;
											String strMessage;
											dbrkItem = getItemBusinessKey(aRexMsgRec);
											if (dbrkItem != null) {
												m_Log.logDebug("Item level business key: " + dbrkItem.toString(), 5);
												//Get exporter to group mesgs based on exporter
												dbrExporter = BusinessUtil.getItemPartner("PTNR_EXPORTER", dbrkItem, aContainer, m_Log);
											}
                                                                                        
											if(dbrkItem==null){
												dbrkItem = getPartnerBusinessKey(aRexMsgRec);
												if (dbrkItem != null) {
													m_Log.logDebug("Partner level business key: " + dbrkItem.toString(), 5);
													//Get exporter to group mesgs based on exporter
                                                    dbrExporter = BusinessUtil.getExporterPartner(MotProperties.PARTNER_TYPE_PTNR_EXPORTER,aContainer, m_Log);
												}
											}
        
											if (hmExporterMsgList.containsKey(dbrExporter)) {
												strMessage = (String)hmExporterMsgList.get(dbrExporter);
												strMessage = strMessage + (String) aRexMsgRec.GetColumnValue("message") + " \n";
											}
											else strMessage = (String) aRexMsgRec.GetColumnValue("message") + " \n";
											hmExporterMsgList.put(dbrExporter, strMessage);
										}
									}

								}
							}
							
							//For line level rules send messages grouped based on exporter
							if (bLineLevel) {
								if (hmExporterMsgList != null && hmExporterMsgList.size() >0) {
									sendLineLevelNotification(hmExporterMsgList, strExptx_num, strExptx_type,
											strExptx_subOrg, strAltValue, strBusUnit,
											UserNumber, strPolicy, strb2bSourSys,
											strexptxsubtype, strRegion);
								}
							}
							else {
								if (!strRexMessages.trim().equals("")) {
									m_Log.logDebug(
											"sendNotification :",
											1);
										
									// Send Notifications
									// passing the trans. number, type, sub_org....
									sendNotification(strExptx_num, strExptx_type,
											strExptx_subOrg, strAltValue,
											strRexMessages, strBusUnit,
											UserNumber, strPolicy, strb2bSourSys,
											strexptxsubtype, strRegion, null, null);
								}
							}

						}
					}

				} // FOR Rex table
			}
		} catch (Exception e) {

			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run the Custom Notification rule", timer,1);
			m_Log.logExit(methodName, 1);
		}

	}

	// C18530 12/16/2010 - change begin
	
	private void sendExpDetListenerNotification(String p_exptxnum, String p_exptxType,
			// C18530 06/04/2012 - change start
			String p_subOrg, String p_status, int p_exec_id, String p_b2bSourSys, String p_exptxsubtype, int notificationId, String p_erpInstanceId) throws Exception {
			// C18530 06/04/2012 - change end
		
		// method name...
		String methodName = "sendExpDetListenerNotification()";
		// logging
		m_Log.logEntry(methodName, 1);
		m_Log.logDebug("send ExpDetListener Notification - exptx num: " + p_exptxnum + ", exptx type: " + p_exptxType + ", sub org: " + p_subOrg + ", status: " + p_status + ", ems_exptx_rex.execution_id: " + p_exec_id + ", b2b source system: " + p_b2bSourSys, 1);

		// Send Notification to User
		MessageRequest aMessageRequest = null;
		Integer aSetId = NotificationManager.CreateMessageSet();
		aMessageRequest = NotificationManager.CreateMessage(
				SLThread.GetSLSessionInfo().m_SubOrg,
				notificationId,
				SLThread.GetSLSessionInfo().m_UserId, 
				null, null, null
		);

		aMessageRequest.SetParameter(1, p_exptxnum);   		// transaction number
		aMessageRequest.SetParameter(2, p_exptxType);  		// transaction type
		aMessageRequest.SetParameter(3, p_subOrg);     		// sub org
		aMessageRequest.SetParameter(4, p_status);     		// transaction status
		aMessageRequest.SetParameter(5, p_exec_id);    		// rex execution_id
		// C18530 06/04/2012 - change start
		aMessageRequest.SetParameter(6, p_exptxsubtype);    // transaction sub type
		// C18530 06/04/2012 - change end

		aMessageRequest.SetCondition("b2b_source_system", p_b2bSourSys);
		aMessageRequest.SetCondition("erp_instance_id", p_erpInstanceId);
		// send notifications..
		m_Log.logDebug("sending notification for Application Event ID: " + notificationId +" with set id of: " + aSetId, 1);
		//RFC59981 aMessageRequest.actionItemData = new ActionItemInfo();
		NotificationManager.SendMessage(aSetId, aMessageRequest);

		try {
			NotificationManager.CommitSend(aSetId);
		} catch (Exception e) {
			// Error occurred sending messages
			NotificationManager.AbortSend(aSetId);
			m_Log.logError(e, 1);
		}
		// logging
		m_Log.logExit(methodName, 1);
		
	}
	
	// C18530 12/16/2010 - change end
	
	
	private DBRecordKey getItemBusinessKey(DBRecord p_dbrRexMsg) throws Exception {
		String methodName = "getItemBusinessKey()";
		
		m_Log.logEntry(methodName, 1);
		
		String strBusinessKey = null;
		DBRecordKey dbrKey = null;
		
		if (p_dbrRexMsg.GetColumnValue("business_key") != null) {
			strBusinessKey = (String) p_dbrRexMsg.GetColumnValue("business_key");
			dbrKey = TradeSphere.getDBRecordKeyFromBKText(strBusinessKey);
			
			if (!dbrKey.GetTableName().startsWith("ems_exptx_itm", 0)) {
				m_Log.logDebug("Rex msg bus key exists, but not an item level table", 5);
				dbrKey = null;
			}
		}
				
		m_Log.logExit(methodName, 1);
		
		return dbrKey;
	}
	
        
        private DBRecordKey getPartnerBusinessKey(DBRecord p_dbrRexMsg) throws Exception {
		String methodName = "getPartnerBusinessKey()";
		
		m_Log.logEntry(methodName, 1);
		
		String strBusinessKey = null;
		DBRecordKey dbrKey = null;
		
		if (p_dbrRexMsg.GetColumnValue("business_key") != null) {
			strBusinessKey = (String) p_dbrRexMsg.GetColumnValue("business_key");
			dbrKey = TradeSphere.getDBRecordKeyFromBKText(strBusinessKey);
			
			if (!dbrKey.GetTableName().startsWith("ems_exptx_ptnr", 0)) {
				m_Log.logDebug("Rex msg bus key exists, but not an partner level table", 5);
				dbrKey = null;
			}
		}
				
		m_Log.logExit(methodName, 1);
		
		return dbrKey;
	}

	private void sendLineLevelNotification(HashMap p_hmMessages, String p_exptxnum, String p_exptxType,
			String p_subOrg, String p_Alt_Value, String p_Bussiness_Unit, int p_NotID, String p_PolicyName,
			String p_b2bSourSys, String p_subtypeObj, String p_Region) throws Exception {
		
		String methodName = "sendLineLevelNotification()";
		m_Log.logEntry(methodName, 1);

		DBRecord dbrExporter;
		String strExporterId = null;
		String strExporterCtry = null;
		String strMessages;
		Iterator itKeyIterator = p_hmMessages.keySet().iterator();
		m_Log.logDebug("About to send line level notif, based on exporter", 5);
				
		while (itKeyIterator.hasNext()) {
			dbrExporter = (DBRecord) itKeyIterator.next();
			
			if (dbrExporter != null) {
				strExporterId = (String) dbrExporter.GetColumnValue("ptnr_id");
				m_Log.logDebug("Exporter: " + strExporterId, 5);
			}
			if (dbrExporter != null && dbrExporter.GetColumnValue("ctry_code") != null) {
				strExporterCtry = (String) dbrExporter.GetColumnValue("ctry_code");
			}
			
			strMessages = (String) p_hmMessages.get(dbrExporter);
			m_Log.logDebug("Messages: " + strMessages, 5);
						
			sendNotification(p_exptxnum, p_exptxType, p_subOrg, p_Alt_Value, strMessages,
							p_Bussiness_Unit, p_NotID, p_PolicyName, p_b2bSourSys, 
							p_subtypeObj, p_Region, strExporterId, strExporterCtry);
		}
		
		m_Log.logExit(methodName, 1);

	}
	
	private void sendNotification(String p_exptxnum, String p_exptxType,
			String p_subOrg, String p_Alt_Value, String p_aMessage,
			String p_Bussiness_Unit, int p_NotID, String p_PolicyName,
			String p_b2bSourSys, String p_subtypeObj, String p_Region,
                        String p_exporterId, String p_exporterCtry) throws Exception {
		String methodName = "sendNotification()";
		m_Log.logEntry(methodName, 1);

		// Send Notification to User
		MessageRequest aMessageRequest = null;
		Integer aSetId = NotificationManager.CreateMessageSet();
		aMessageRequest = NotificationManager.CreateMessage(SLThread
				.GetSLSessionInfo().m_SubOrg, p_NotID, SLThread
				.GetSLSessionInfo().m_UserId, null, null, null);
		
		String strTseInstance = SLGate.m_Config.GetStringProperty("TSE_INSTANCE");
		m_Log.logDebug("TSE Instance: " + strTseInstance, 5);
		m_Log.logDebug("Sending Notif: " + p_NotID, 6);
        String strMeta = (!strTseInstance.equals("PROD") ? strTseInstance + " " : "") + p_b2bSourSys + " " + p_subOrg + " " +  p_subtypeObj;
        m_Log.logDebug("strMeta: " + strMeta, 5);
        m_Log.logDebug("Sending Message: " + p_aMessage, 6);
        
		aMessageRequest.SetParameter(1, strMeta);  // optional TSE instance, source system, sub org, exptx sub type
		aMessageRequest.SetParameter(2, p_exptxnum);   // transaction number
		aMessageRequest.SetParameter(3, p_Alt_Value);  // // failing rule name
		aMessageRequest.SetParameter(4, p_exporterId);     // exporter partner id
		aMessageRequest.SetParameter(5, p_aMessage);   // ems_exptx_rex_msg.messge details for all failing items

		aMessageRequest.SetCondition("user_id",
				SLThread.GetSLSessionInfo().m_UserId);
		aMessageRequest.SetCondition("b2b_source_system", p_b2bSourSys);
		aMessageRequest.SetCondition("policy_name", p_PolicyName);
		aMessageRequest.SetCondition("rule_alt_name", p_Alt_Value);
		aMessageRequest.SetCondition("exptx_type", p_exptxType);
		aMessageRequest.SetCondition("exptx_sub_type", p_subtypeObj);
		aMessageRequest.SetCondition("sub_org", p_subOrg);
		aMessageRequest.SetCondition("business_unit", p_Bussiness_Unit);
		aMessageRequest.SetCondition("region", p_Region);
	    aMessageRequest.SetCondition("exporter_partner_id", p_exporterId);
	    aMessageRequest.SetCondition("exporter_country", p_exporterCtry);
	                
		// send notifications..
		//RFC59981 aMessageRequest.actionItemData = new ActionItemInfo();
		NotificationManager.SendMessage(aSetId, aMessageRequest);

		try {
			NotificationManager.CommitSend(aSetId);
		} catch (Exception e) {
			// Error occurred sending messages
			NotificationManager.AbortSend(aSetId);
			m_Log.logError(e, 1);
		}
		// logging
		m_Log.logExit(methodName, 1);

	}

}// End class..

