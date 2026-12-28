package com.mot.ts.expdet;

import java.math.BigDecimal;
import java.util.*;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.exportcompliance.ECUtils;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntitySQLDescriptor;


/**
 * <pre>
 *  This rule will be configured to run on shipment policies just before the Final Decision Rule 
 *  and will pull documents and their delivery destination from partner master and country master 
 *  to records in ems_exptx_doc and ems_exptx_doc_dest tables associated to the Ultimate Consignee.  
 *  Additionally, contact_email will be taken from the partners on the shipment and added as 
 *  document delivery destination to the shipment.  The contact_printer from the shipment exporter 
 *  will be added as document delivery destination to the shipment.
 *  
 *  <b>Log group:</b> <Mot_pull_shipment_documents_rule, mot_psdr> <b>Log level:</b> 1 
 *
 *  <b>Detailed design reference:</b> 3.3.14
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    cbqf63      02/18/2009   Initial creation
 *	  cbqf63      03/30/2009   Modified code to use correct suborg
 *	  cbqf63      04/17/2009   Changed customer type to PARTNER_EMAIL_EXCEPTION
 *	  bmwt63	02/28/2012   Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address
 *							 Adding logic to see if document profile is not disabled then add documents to shipment
 *	  khw743	05/18/2012	 Added filtering of email domains for intercompany consolidations (ems_exptx.user_varchar_15)
 * <pre>
 * @see <a href="http://compass.mot.com/doc/291706699/30639_-_TradeSphere_Technical_Design.doc ">Detailed technical design document</a>
 */

public class PullShipmentDocumentsRule extends GenericRule
{
	private static String m_ClassName = PullShipmentDocumentsRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.PULL_SHIPMENT_DOCUMENTS_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}



	//Default constructor
	public PullShipmentDocumentsRule() throws Exception
	{
		super();  
	}


	/**
	 * Invokes the rule for a given transaction Shipments
	 * @param parameters the transaction to run
	 * @see vastera.complianceengine.ComplianceEngineRuleInterface#RuleInvoke(vastera.complianceengine.ComplianceEngineInvocationParameters)
	 */
	public void RuleInvoke(ComplianceEngineInvocationParameters parameters) throws Exception 
	{
		//method name...
		String methodName = "RuleInvoke()";
		//logging..
		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters)parameters;
		EntityContainer aContainer = null;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		EntityConnection aConnection;
		StandardizedExecutionInfo aStdExecInfo = null;

		// Get a reference to the following objects
		//      - policy execution results object
		//      - result set object for this rule
		//      - target transaction container
		//      - reserved database connection
		//      - standard execution info object

		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aConnection = aParams.GetConnection();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		//Variables....	
		DBRecord aEmsExptxRec = null;
		DBRecord aEmsExptxPtnrExporterRec = null;
		//DBRecord aEmsExptxPtnrUltConsigneeRec = null;
		DBRecord aEmsPtnrExporterRec = null;
		String strWarehousePrinterID = null;
		String strWarehousePtnrID = null;
		DBRecord aEmsPtnrBillToRec = null;
		DBRecord aEmsPtnrRec = null;
		Vector aEmsExptxPtrnRecList = null;
		Vector aNotesList = null;
		Vector anItmRecList = null;
		int aSetId = 0;

		//HashMap docIDsMap = new HashMap();//Holds the distinct list of documents that will get added to the shipment
		HashMap<String, List<DBRecord>> docIDsTypeMap = new HashMap<String, List<DBRecord>>();
		HashMap docIDsMaxDestIDMap = new HashMap();//Holds the distinct list of documents and the max dest_id value  
		String exptx_num = "";
		String exptx_type = "";
		String sub_org = "";
		String strSubjectFixed = ""; 

		boolean isBillToPartnerEmailException = false;
		boolean bIntercoConsol = false;
		
		try 
		{
			//create record in rex table; if TRUE delete previous rex record for rule
			aRuleExecInfo.CreateRex(true);
			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.PULL_SHIPMENT_DOCUMENTS_RULE_DESC);

			//get header record
			aEmsExptxRec = (DBRecord)aContainer.GetRecordsByTableName("ems_exptx").elementAt(0);
			m_Log.logDebug("Execution Id: "+aRuleExecInfo.rexRecord.GetColumnValue("execution_id"),1);
			//get header key
			exptx_num = (String)aEmsExptxRec.GetColumnValue("exptx_num");
			exptx_type = (String)aEmsExptxRec.GetColumnValue("exptx_type");
			sub_org = (String)aEmsExptxRec.GetColumnValue("sub_org");

			//obtain set_id to use for messages (order - 40006, shipment -  40007)
			aSetId = ECUtils.GetSetID((String)aContainer.GetKey().GetColumnValue("exptx_type"));		       		        

			//Get the intercompany consolidation flag 
			if (aEmsExptxRec.GetColumnValue("user_varchar_15") != null && ((String) aEmsExptxRec.GetColumnValue("user_varchar_15")).equalsIgnoreCase("Y")) {
				bIntercoConsol = true;
			}
			m_Log.logDebug("Intercompany Consol: " + bIntercoConsol, 5);
			
			//get partner information...
			m_Log.logDebug("Get the partner data :", 1);
			aEmsExptxPtrnRecList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");


			//get Exporter partner record from ems_exptx_ptnr where ptnr_type = 'PTNR_EXPORTER'
			if( aEmsExptxPtrnRecList != null)
			{
				aEmsExptxPtnrExporterRec = getPartnerRecord(aEmsExptxPtrnRecList, "PTNR_EXPORTER");
			}
			else
			{
				return;
			}

			//get data for the Exporter from ems_ptnr
			if( aEmsExptxPtnrExporterRec != null)
			{
				aEmsPtnrExporterRec = getPartnerMasterRecord(aEmsExptxPtnrExporterRec, aConnection);
			}

			//get warehouse printer
			if(aEmsPtnrExporterRec != null)
			{
				strWarehousePrinterID = (String) aEmsPtnrExporterRec.GetColumnValue("contact_printer");
				strWarehousePtnrID = (String) aEmsPtnrExporterRec.GetColumnValue("ptnr_id");
				m_Log.logDebug("strWarehousePtnrID = " + strWarehousePtnrID + " and strWarehousePrinterID = " + strWarehousePrinterID, 1);
			}


			//get Bill-To partner record form ems_extpx_ptnr where ptnr_type = 'PTNR_BILL_TO'
			aEmsPtnrBillToRec = getPartnerRecord(aEmsExptxPtrnRecList, "PTNR_BILL_TO");

			//Determine if the Bill-To partner is in the PTNR_EMAIL_EXCEPTION client type
			if(aEmsPtnrBillToRec != null)
			{
				isBillToPartnerEmailException = doesPartnerExistForEmailException(aEmsPtnrBillToRec, aConnection);
			}



			//Loop through the partner information and get the document list  
			if (aEmsExptxPtrnRecList != null && aEmsExptxPtrnRecList.size()> 0)
			{
				for (int i = 0; i < aEmsExptxPtrnRecList.size(); i++)
				{
					DBRecord aEmsExptxPtnrRec = null;
					String strPtnrType = null;
					boolean isDocumentProfileDisabled = false;

					//Get partner record
					aEmsExptxPtnrRec = (DBRecord)aEmsExptxPtrnRecList.elementAt(i);

					//	strPtnrType = (String) aEmsExptxPtnrRec.GetColumnValueConvertNull("ptnr_type");

					//if( strPtnrType != null && strPtnrType.equals("PTNR_ULT_CONSIGNEE"))
					//{
					//aEmsExptxPtnrUltConsigneeRec = aEmsExptxPtnrRec;
					//bmwt63 - Start
					//Added logic to check if document profile is disabled.
					String erp_varchar_1 = "";
					aEmsPtnrRec = getPartnerMasterRecord(aEmsExptxPtnrRec, aConnection);
					if(aEmsPtnrRec!=null){
						erp_varchar_1 = (String) (aEmsPtnrRec.GetColumnValue("erp_varchar_1")!=null?aEmsPtnrRec.GetColumnValue("erp_varchar_1"):"");
					}
					m_Log.logDebug("erp_varchar_1 = " + erp_varchar_1, 1);

					if(erp_varchar_1 !=null && !erp_varchar_1.trim().equalsIgnoreCase("") 
							&& erp_varchar_1.trim().equalsIgnoreCase("Y") && !isDocumentProfileDisabled){
						isDocumentProfileDisabled = true;
					}
					//bmwt63 - End
					//Get document list from ems_ptnr_doc table and build doc_id list in distinct docIDsTypeMap HashMap
					Vector aEmsPtnrDocRecList  = getDocIDsFromEmsPtnrDoc(aEmsExptxPtnrRec, aConnection);
					if(aEmsPtnrDocRecList != null && aEmsPtnrDocRecList.size()> 0 && !isDocumentProfileDisabled)
					{

						for (int j = 0; j < aEmsPtnrDocRecList.size(); j++)
						{
							DBRecord aEmsPtnrDocRec = null;
							//Get partner document record
							aEmsPtnrDocRec = (DBRecord)aEmsPtnrDocRecList.elementAt(j);
							if(aEmsPtnrDocRec != null)
							{
								String strDocId = (String) aEmsPtnrDocRec.GetColumnValue("doc_id");

								if(strDocId != null)
								{
									//Build distinct list of document IDs and the max dest_id value initialized to 0
									//docIDsMap.put(strDocId, strDocId);

									//max dest_id value is set to 0 since all documents will be removed before addition
									docIDsMaxDestIDMap.put(strDocId,new Integer(0));

									if(docIDsTypeMap!=null && docIDsTypeMap.containsKey(strDocId)){
										docIDsTypeMap.get(strDocId).add(aEmsExptxPtnrRec);
										m_Log.logDebug("Found key: "+strDocId+"  inserting record value: "+aEmsExptxPtnrRec.GetColumnValue("ptnr_type"),1);
									}else{
										List<DBRecord> aEmsExptxPtnrRecList = new ArrayList<DBRecord>();
										aEmsExptxPtnrRecList.add(aEmsExptxPtnrRec);
										docIDsTypeMap.put(strDocId, aEmsExptxPtnrRecList);
										m_Log.logDebug("Adding record -  key: "+strDocId+"  value: "+aEmsExptxPtnrRec.GetColumnValue("ptnr_type"),1);
									}
								}
							}                                                    

						}
					} //END - if(aEmsPtnrDocRecList != null && aEmsPtnrDocRecList.size()> 0)

					//BMWT63 - Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address - Start
					/*
						//Get document list from ems_ctry_doc table and build doc_id list in distinct docIDsMap HashMap
						Vector aEmsCtryDocRecList  = getDocIDsFromEmsCtryDoc(aEmsExptxPtnrRec, aConnection);
						if(aEmsCtryDocRecList != null && aEmsCtryDocRecList.size()> 0)
						{                                                
							for (int j = 0; j < aEmsCtryDocRecList.size(); j++)
							{
								DBRecord aEmsCtryDocRec = null;
								//Get partner document record
								aEmsCtryDocRec = (DBRecord)aEmsCtryDocRecList.elementAt(j);
								if(aEmsCtryDocRec != null)
								{
									String strDocId = (String) aEmsCtryDocRec.GetColumnValue("doc_id");
									if(strDocId != null)
									{
										//Build distinct list of document IDs and the max dest_id value initialized to 0
										docIDsMap.put(strDocId, strDocId);
										//max dest_id value is set to 0 since all documents will be removed before addition
										docIDsMaxDestIDMap.put(strDocId,new Integer(0));

									}
								}                                                    

							}
						} //END - if(aEmsCtryDocRecList != null && aEmsCtryDocRecList.size()> 0)
					 */
					//BMWT63 - Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address - End
					//	} //END - if( strPatnerType != null && strPatnerType.equals("PTNR_ULT_CONSIGNEE"))

				} //END - for (int i = 0; i < aEmsExptxPtrnRecList.size(); i++)
			} //END - if (aEmsExptxPtrnRecList != null && aEmsExptxPtrnRecList.size()> 0)


			//Delete all the documents associated to the shipment
			aContainer.DeleteRecordsByTableName("ems_exptx_doc_dest"); 	
			aContainer.DeleteRecordsByTableName("ems_exptx_doc");


			//determine the fix portion of the subject text
			/*if(aEmsExptxPtnrUltConsigneeRec != null)
			{
				String strName1 = (String) aEmsExptxPtnrUltConsigneeRec.GetColumnValue("name_1");

				if(strName1 != null)
				{
					if(strName1.length() > 40)
					{
						//BMWT63 - Commenting logic for - Format Subject  - Start
						strSubjectFixed = exptx_num + " - Motorola Solutions Shipping Documents - " + strName1.substring(1,40);
					}
					else
					{
						strSubjectFixed = exptx_num + " - Motorola Solutions Shipping Documents - " + strName1;
						//BMWT63 - Commenting logic for - Format Subject  - End
					} 
				}
			}*/
			strSubjectFixed = exptx_num + " - Motorola Solutions Shipping Documents";
			if (docIDsTypeMap!=null && docIDsTypeMap.size() > 0)
			{

				for(Iterator iter = docIDsTypeMap.keySet().iterator(); iter.hasNext();)
				{                                
					Object docIDObj = iter.next();

					String strDocID = (String)docIDObj.toString();
					Integer iMaxDestIdObj = (Integer)docIDsMaxDestIDMap.get(strDocID);
					int iMaxDestId = iMaxDestIdObj.intValue();

					m_Log.logDebug("Processing Document: " + strDocID, 1);

					//BMWT63 - Commenting logic for - Format Subject  - Start
					//String strDocAbbr = getDocumentAbbreviation(strDocID, sub_org, aConnection);
					//String strSubject = strDocAbbr + " "  + strSubjectFixed;
					//BMWT63 - Commenting logic for - Format Subject  - End

					//insert record in ems_exptx_doc table
					DBRecord aEmsExptxDocRec = null;
					aEmsExptxDocRec = new DBRecord("ems_exptx_doc");
					aEmsExptxDocRec.SetColumnValue("doc_id",strDocID);
					aEmsExptxDocRec.SetColumnValue("exptx_num", exptx_num);
					aEmsExptxDocRec.SetColumnValue("exptx_type", exptx_type);
					aEmsExptxDocRec.SetColumnValue("sub_org", sub_org);
					aEmsExptxDocRec.SetColumnValue("from_user", MotProperties.FROM_EMAIL);
					aEmsExptxDocRec.SetColumnValue("subject",strSubjectFixed);

					m_Log.logDebug("Inserted record in  ems_exptx_doc:" , 1);
					//Insert record in ems_exptx_doc table...
					aContainer.InsertRecord(aEmsExptxDocRec);

					List<DBRecord> aEmsExptxRecList = (List<DBRecord>) docIDsTypeMap.get(docIDObj);

					if(aEmsExptxRecList != null && aEmsExptxRecList.size() > 0)
					{
						for(int k=0;k<aEmsExptxRecList.size();k++){
							DBRecord aEmsExptxPtnrRec = aEmsExptxRecList.get(k);
							String strPtnrId = (String) aEmsExptxPtnrRec.GetColumnValue("ptnr_id");                                             
							String strPtnrType = (String) aEmsExptxPtnrRec.GetColumnValue("ptnr_type");
							String strCtryCode = (String) aEmsExptxPtnrRec.GetColumnValue("ctry_code");

							//add to ems_exptx_doc_dest table the rows from ems_ptnr_doc_dest table for all partners
							Vector aEmsPtnrDocDestRecList = getEmsPtnrDocDestRecList(aEmsExptxPtnrRec, strDocID, aConnection);
							if(aEmsPtnrDocDestRecList != null && aEmsPtnrDocDestRecList.size()> 0)
							{   

								m_Log.logDebug("Adding delivery destination from Partner Type[ " + strPtnrType + "] for " + strDocID, 1);
								for (int j = 0; j < aEmsPtnrDocDestRecList.size(); j++)
								{
									DBRecord aEmsPtnrDocDestRec = null;
									//Get partner document dest record
									aEmsPtnrDocDestRec = (DBRecord)aEmsPtnrDocDestRecList.elementAt(j); 
									String strDestType = (String) aEmsPtnrDocDestRec.GetColumnValue("dest_type");
									String strDestAddr = (String) aEmsPtnrDocDestRec.GetColumnValue("dest_addr");
									Double dNumCopiesObj = (Double) aEmsPtnrDocDestRec.GetColumnValueConvertNull("num_copies");
									if( !(strDestType == null || strDestType.trim().equals("")))
									{
										if (strDestType.equals("EMAIL") && bIntercoConsol ) {
											m_Log.logDebug("Dest type is Email and it is an intercompany Consolidation, will go forward with domain filter logic", 10);
											String strDomain;
											if (strDestAddr != null && strDestAddr.trim().length() > 0) {
												m_Log.logDebug("Email id: " + strDestAddr, 10);
												strDomain = strDestAddr.substring(strDestAddr.lastIndexOf("@") + 1);
												m_Log.logDebug("Email domain: " + strDomain, 11);
												if (!strDomain.equalsIgnoreCase("motorolasolutions.com")) { //if motorolasolutions.com then go ahead with insert
													if (DBCache.elementExistsInCache("MOT_DOMAIN_WHITE_LIST", strDomain)) {
														m_Log.logDebug("Domain [" + strDomain + "] is part of white list, will create doc_dest record", 10);
													}
													else {
														m_Log.logDebug("Domain [" + strDomain + "] is NOT part of white list, will NOT create doc_dest record", 10);
														continue;
													}
												}
											}
											else {
												m_Log.logDebug("Dest type is Email but no email id is available, so skipping this record", 10);
												continue;
											}
										}
										m_Log.logDebug("Adding " +  strDestType + " " + strDestAddr + " to " + strDocID, 1);
										
										//insert record in ems_exptx_doc_dest table
										DBRecord aEmsExptxDocDestRec = null;
										aEmsExptxDocDestRec = new DBRecord("ems_exptx_doc_dest");
										aEmsExptxDocDestRec.SetColumnValue("doc_id",strDocID);
										aEmsExptxDocDestRec.SetColumnValue("exptx_num", exptx_num);
										aEmsExptxDocDestRec.SetColumnValue("exptx_type", exptx_type);
										aEmsExptxDocDestRec.SetColumnValue("sub_org", sub_org);
										aEmsExptxDocDestRec.SetColumnValue("dest_type", strDestType);
										aEmsExptxDocDestRec.SetColumnValue("dest_addr", strDestAddr);
										aEmsExptxDocDestRec.SetColumnValue("num_copies", dNumCopiesObj);
										aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_id", strPtnrId);
										aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_type",strPtnrType);
										aEmsExptxDocDestRec.SetColumnValue("dest_id", new Integer(++iMaxDestId) );

										m_Log.logDebug("Inserted record in  ems_exptx_doc_dest: doc_id = "+strDocID+" dest_addr = "+strDestAddr , 1);
										//Insert record in ems_exptx_doc_dest table...
										aContainer.InsertRecord(aEmsExptxDocDestRec);
									}

								} //END - for (int j = 0; j < aEmsPtnrDocDestRecList.size(); j++)
							} //END - if(aEmsPtnrDocDestRecList != null && aEmsPtnrDocDestRecList.size()> 0)
						}
						//BMWT63 - Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address - Start
						/*
						//add to ems_exptx_doc_dest table the rows from ems_ctry_doc_dest table for country of the Ultimate Consignee
						Vector aEmsCtryDocDestRecList = getEmsCtryDocDestRecList(strCtryCode, strDocID, sub_org, aConnection);                                    
						if(aEmsCtryDocDestRecList != null && aEmsCtryDocDestRecList.size()> 0)
						{   
							m_Log.logDebug("Adding delivery destination from ctry " + strCtryCode + " for " + strDocID, 1);

							for (int j = 0; j < aEmsCtryDocDestRecList.size(); j++)
							{
								DBRecord aEmsCtryDocDestRec = null;
								//Get partner document dest record
								aEmsCtryDocDestRec = (DBRecord)aEmsCtryDocDestRecList.elementAt(j); 
								String strDestType = (String) aEmsCtryDocDestRec.GetColumnValue("dest_type");
								String strDestAddr = (String) aEmsCtryDocDestRec.GetColumnValue("dest_addr");
								Double dNumCopiesObj = (Double) aEmsCtryDocDestRec.GetColumnValueConvertNull("num_copies");
								if( !(strDestType == null || strDestType.trim().equals("")))
								{
									m_Log.logDebug("Adding " +  strDestType + " " + strDestAddr + " to " + strDocID, 1);

									//insert record in ems_exptx_doc_dest table
									DBRecord aEmsExptxDocDestRec = null;
									aEmsExptxDocDestRec = new DBRecord("ems_exptx_doc_dest");
									aEmsExptxDocDestRec.SetColumnValue("doc_id",strDocID);
									aEmsExptxDocDestRec.SetColumnValue("exptx_num", exptx_num);
									aEmsExptxDocDestRec.SetColumnValue("exptx_type", exptx_type);
									aEmsExptxDocDestRec.SetColumnValue("sub_org", sub_org);
									aEmsExptxDocDestRec.SetColumnValue("dest_type", strDestType);
									aEmsExptxDocDestRec.SetColumnValue("dest_addr", strDestAddr);
									aEmsExptxDocDestRec.SetColumnValue("num_copies", dNumCopiesObj);
									aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_id", strPtnrId);
									aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_type",strPtnrType);
									aEmsExptxDocDestRec.SetColumnValue("dest_id", new Integer(++iMaxDestId));

									m_Log.logDebug(  " Inserted record in  ems_exptx_doc_dest:" , 1);
									//Insert record in ems_exptx_doc_dest table...
									aContainer.InsertRecord(aEmsExptxDocDestRec);
								}

							} //END - for (int j = 0; j < aEmsCtryDocDestRecList.size(); j++)
						} //END - if(aEmsCtryDocDestRecList != null && aEmsCtryDocDestRecList.size()> 0)
						 */
						//BMWT63 - Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address - End
					} //END - if(aEmsExptxRecList != null)

					//BMWT63 - Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address - Start
					/*
					//add to ems_exptx_doc_dest table the contact emails for each the partners on the shipment
					if(aEmsExptxPtrnRecList != null && aEmsExptxPtrnRecList.size()> 0)
					{
						m_Log.logDebug("Adding contact email for each partner", 1);
						for (int i = 0; i < aEmsExptxPtrnRecList.size(); i++)
						{
							DBRecord aEmsExptxPtnrRec = null;
							//Get partner record
							aEmsExptxPtnrRec = (DBRecord)aEmsExptxPtrnRecList.elementAt(i);
							String strPtnrId = (String) aEmsExptxPtnrRec.GetColumnValue("ptnr_id");                                             
							String strPtnrType = (String) aEmsExptxPtnrRec.GetColumnValue("ptnr_type");
							String strContactEmail = (String) aEmsExptxPtnrRec.GetColumnValue("contact_email");

							//only exclude the contact email of the Ultimate Consignee if the Bill-To partner is setup
							//for email exception.
							if(!(strContactEmail == null || strContactEmail.trim().equals("")) &&
									!(isBillToPartnerEmailException == true && strPtnrType.trim().equals("PTNR_ULT_CONSIGNEE")) )
							{

								m_Log.logDebug("Adding contact email" + strContactEmail + " to " + strDocID, 1);

								//insert record in ems_exptx_doc_dest table
								DBRecord aEmsExptxDocDestRec = null;
								aEmsExptxDocDestRec = new DBRecord("ems_exptx_doc_dest");
								aEmsExptxDocDestRec.SetColumnValue("doc_id",strDocID);
								aEmsExptxDocDestRec.SetColumnValue("exptx_num", exptx_num);
								aEmsExptxDocDestRec.SetColumnValue("exptx_type", exptx_type);
								aEmsExptxDocDestRec.SetColumnValue("sub_org", sub_org);
								aEmsExptxDocDestRec.SetColumnValue("dest_type", "EMAIL");
								aEmsExptxDocDestRec.SetColumnValue("dest_addr", strContactEmail);
								aEmsExptxDocDestRec.SetColumnValue("num_copies", new Double(1));
								aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_id", strPtnrId);
								aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_type",strPtnrType);
								aEmsExptxDocDestRec.SetColumnValue("dest_id", new Integer(++iMaxDestId));

								m_Log.logDebug(  " Inserted record in  ems_exptx_doc_dest:" , 1);
								//Insert record in ems_exptx_doc_dest table...
								aContainer.InsertRecord(aEmsExptxDocDestRec);                                           

							}

						}
					}
					 */
					//BMWT63 - Commenting logic for adding email address from ems_ctry_doc_dest table and ems_exptx_doc_dest contact email address - End

					m_Log.logDebug("strWarehousePrinterID = " + strWarehousePrinterID, 1);
					//Adding Warehouse (Exporter) contact printer to each document
					if( !(strWarehousePrinterID == null || strWarehousePrinterID.trim().equals("")))
					{
						m_Log.logDebug("Adding Warehouse Printer " + strWarehousePrinterID + " to " + strDocID, 1);

						//insert record in ems_exptx_doc_dest table
						DBRecord aEmsExptxDocDestRec = null;
						aEmsExptxDocDestRec = new DBRecord("ems_exptx_doc_dest");
						aEmsExptxDocDestRec.SetColumnValue("doc_id",strDocID);
						aEmsExptxDocDestRec.SetColumnValue("exptx_num", exptx_num);
						aEmsExptxDocDestRec.SetColumnValue("exptx_type", exptx_type);
						aEmsExptxDocDestRec.SetColumnValue("sub_org", sub_org);
						aEmsExptxDocDestRec.SetColumnValue("dest_type", "PRINT");
						aEmsExptxDocDestRec.SetColumnValue("dest_addr", strWarehousePrinterID);
						aEmsExptxDocDestRec.SetColumnValue("num_copies", new Double(1));
						aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_id", strWarehousePtnrID);
						aEmsExptxDocDestRec.SetColumnValue("doc_ptnr_type","PTNR_EXPORTER");
						aEmsExptxDocDestRec.SetColumnValue("dest_id", new Integer(++iMaxDestId));

						m_Log.logDebug("Inserted record in  ems_exptx_doc_dest:" , 1);
						//Insert record in ems_exptx_doc_dest table...
						aContainer.InsertRecord(aEmsExptxDocDestRec);                                     
					}


					// Retain the max dest_id value for later use
					docIDsMaxDestIDMap.put(strDocID, new Integer(iMaxDestId));

				} //END - for(Iterator iter = docIDsMap.keySet().iterator(); iter.hasNext();)


			} //END - if (docIDsMap.size() > 0)

		}
		catch (Exception e) 
		{
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		}
		finally 
		{
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			//logging...
			m_Log.logPerform("Total time to run pull partner/item data rule", timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}


	/**
	 * Gets master partner header information
	 * 
	 * @param p_partnerRecord - DBRecord shipment partner record.
	 * @param p_connection - EntityConnection.
	 * @return DBRecord partner master header record
	 */
	private DBRecord getPartnerMasterRecord(DBRecord p_partnerRecord, EntityConnection p_connection)throws Exception
	{


		//logging...
		String methodName = "getPartnerMasterRecord()";
		m_Log.logEntry(methodName, 1);


		String strPtnrID = null;
		String strPtnrType = null;
		String strSubOrg = null;
		Vector aPartnerReclist = null;
		DBRecord returnEmsPtnrRec = null;

		strPtnrID = (String)p_partnerRecord.GetColumnValue("ptnr_id");
		strPtnrType = (String)p_partnerRecord.GetColumnValue("ptnr_type");
		strSubOrg = (String)p_partnerRecord.GetColumnValue("sub_org");

		DBRecordKey partnerRecordKey = p_partnerRecord.GetKey();
		m_Log.logDebug("Getting record from ems_ptnr table for :" + partnerRecordKey.toString() , 1);

		//Creating the query...
		String strPartnerSourceQuery = "select name_1, name_2, address_1, address_2," +
		" address_3, address_4, city, postal_code, " +
		" state_code, ctry_code, contact_email, " +
		" contact_printer, contact_fax, doc_dest_flg, tax_num, " +
		" user_varchar_1, user_varchar_2, erp_varchar_1 " +
		" from ems_ptnr " +
		" where ptnr_id = :ptnr_id  and " +
		" ptnr_type = :ptnr_type and " +
		" sub_org = :sub_org"; 

		m_Log.logDebug("Query = " + strPartnerSourceQuery, 1);

		//Passing parameters...	
		DBRecord aEmsPtnrRecord = new DBRecord("ems_ptnr");		 				   
		aEmsPtnrRecord.SetColumnValue("ptnr_id", strPtnrID);
		aEmsPtnrRecord.SetColumnValue("ptnr_type", strPtnrType);

		if(EntityManager.IsSubOrgEnabled(null, "ems_ptnr") == false)
		{
			aEmsPtnrRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmsPtnrRecord.SetColumnValue("sub_org", strSubOrg);
		}

		m_Log.logDebug("Query Input = " + aEmsPtnrRecord.toString(), 1);

		//Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_ptnr :" , 1);
		aPartnerReclist = TradeSphere.runSelectSql(strPartnerSourceQuery, aEmsPtnrRecord, p_connection);

		if (!(aPartnerReclist == null || aPartnerReclist.isEmpty()))
		{

			m_Log.logDebug(" found record in ems_ptnr table.. :" , 1);
			returnEmsPtnrRec = (DBRecord)aPartnerReclist.elementAt(0);
			m_Log.logDebug("Master partner record " + returnEmsPtnrRec.toString(), 1);
		}
		m_Log.logExit(methodName, 1);
		return returnEmsPtnrRec;
	}


	/**
	 * Gets shipment partner record of specified partner type 
	 * 
	 * @param p_aEmsExptxPtrnRecList - Vector shipment partner record list.
	 * @param p_strPtnrType - String the partner type.
	 * @return DBRecord shipment partner record
	 */
	private DBRecord getPartnerRecord(Vector p_aEmsExptxPtrnRecList, String p_strPtnrType)throws Exception

	{

		//logging..
		String methodName = "getPartnerRecord()";
		DBRecord returnPartnerRecord = null;

		//logging...
		m_Log.logEntry(methodName, 1);

		if (!(p_aEmsExptxPtrnRecList == null || p_aEmsExptxPtrnRecList.isEmpty()== true))
		{


			for (int i = 0; i < p_aEmsExptxPtrnRecList.size(); i++)
			{

				DBRecord partnerRecord = (DBRecord)p_aEmsExptxPtrnRecList.elementAt(i);
				if( partnerRecord != null)     
				{
					String strPtnrType = (String)partnerRecord.GetColumnValue("ptnr_type");

					if(strPtnrType != null && strPtnrType.trim().equals(p_strPtnrType))
					{
						m_Log.logDebug("Record for partner type " + strPtnrType + " " + partnerRecord.toString(), 1);
						returnPartnerRecord = partnerRecord;
						break;
					}	
				}

			}


		}
		m_Log.logExit(methodName, 1);
		return returnPartnerRecord;
	}




	/**
	 * Gets partner master document id list associted to a specified partner on the shipment
	 * 
	 * @param p_partnerRecord - DBRecord shipment partner record.
	 * @param p_connection - EntityConnection.
	 * @return Vector document IDs
	 */
	private Vector getDocIDsFromEmsPtnrDoc(DBRecord p_partnerRecord, EntityConnection p_connection)throws Exception
	{


		//logging...
		String methodName = "getDocumentsFromEmsPtnrDoc()";
		m_Log.logEntry(methodName, 1);


		String strPtnrID = null;
		String strPtnrType = null;
		String strSubOrg = null;
		Vector returnEmsPtnrDocRecList = null;

		strPtnrID = (String)p_partnerRecord.GetColumnValue("ptnr_id");
		strPtnrType = (String)p_partnerRecord.GetColumnValue("ptnr_type");
		strSubOrg = (String)p_partnerRecord.GetColumnValue("sub_org");

		DBRecordKey partnerRecordKey = p_partnerRecord.GetKey();
		m_Log.logDebug("Getting record from ems_ptnr table for :" + partnerRecordKey.toString() , 1);

		//Creating the query...
		String strPartnerDocumentQuery = "select distinct(doc_id), user_varchar_1 from ems_ptnr_doc " +
		" where ptnr_id = :ptnr_id " +
		" and ptnr_type = :ptnr_type " +
		" and sub_org = :sub_org"; 
		//Passing parameters...	
		DBRecord aEmsPtnrDocRecord = new DBRecord("ems_ptnr_doc");		 				   
		aEmsPtnrDocRecord.SetColumnValue("ptnr_id", strPtnrID);
		aEmsPtnrDocRecord.SetColumnValue("ptnr_type", strPtnrType);

		if(EntityManager.IsSubOrgEnabled(null, "ems_ptnr") == false)
		{
			aEmsPtnrDocRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmsPtnrDocRecord.SetColumnValue("sub_org", strSubOrg);
		}

		//Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_ptnr_doc :" , 1);
		returnEmsPtnrDocRecList = TradeSphere.runSelectSql(strPartnerDocumentQuery, aEmsPtnrDocRecord, p_connection);


		m_Log.logExit(methodName, 1);
		return returnEmsPtnrDocRecList;
	}



	/**
	 * Gets ctry master document id list associated to a specified partner on the shipment
	 * 
	 * @param p_partnerRecord - DBRecord shipment partner record.
	 * @param p_connection - EntityConnection.
	 * @return Vector document IDs
	 */
	private Vector getDocIDsFromEmsCtryDoc(DBRecord p_partnerRecord, EntityConnection p_connection)throws Exception
	{


		//logging...
		String methodName = "getDocIDsFromEmsCtryDoc()";
		m_Log.logEntry(methodName, 1);


		String strCtryCode = null;
		Vector returnEmsCtryDocRecList = null;

		strCtryCode = (String)p_partnerRecord.GetColumnValue("ctry_code");

		//  cbqf63 03/30/2009   Modified code to use correct suborg	NEW.start
		String strSubOrg = null;
		strSubOrg = (String)p_partnerRecord.GetColumnValue("sub_org");
		//  cbqf63 03/30/2009   Modified code to use correct suborg	NEW.end

		m_Log.logDebug("Getting record from ems_ctry_doc table for :" + strCtryCode, 1);

		//Creating the query...
		String strCtryDocumentQuery = "select distinct(doc_id) from ems_ctry_doc " +
		" where ctry_code = :ctry_code " +
		" and  sub_org = :sub_org"; 
		//Passing parameters...	
		DBRecord aEmsCtryDocRecord = new DBRecord("ems_ctry_doc");		 				   
		aEmsCtryDocRecord.SetColumnValue("ctry_code", strCtryCode);

		//  cbqf63 03/30/2009   Modified code to use correct suborg	OLD.start	
		//	aEmsCtryDocRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		//  cbqf63 03/30/2009   Modified code to use correct suborg	OLD.end

		//  cbqf63 03/30/2009   Modified code to use correct suborg	NEW.start
		if(EntityManager.IsSubOrgEnabled(null, "ems_ctry") == false)
		{
			aEmsCtryDocRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmsCtryDocRecord.SetColumnValue("sub_org", strSubOrg);
		}
		//  cbqf63 03/30/2009   Modified code to use correct suborg	NEW.end

		//Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_ctry_doc :" , 1);
		returnEmsCtryDocRecList = TradeSphere.runSelectSql(strCtryDocumentQuery, aEmsCtryDocRecord, p_connection);


		m_Log.logExit(methodName, 1);
		return returnEmsCtryDocRecList;
	}

	/**
	 * Gets document id abbreviation for a given document and sub org
	 * 
	 * @param p_strDocId - String document id.
	 * @param p_strSubOrg - String sub org.
	 * @param p_connection - EntityConnection.
	 * @return String  for the document abbreviation
	 */
	private String getDocumentAbbreviation(String p_strDocId, String p_strSubOrg, EntityConnection p_connection)throws Exception
	{

		//logging...
		String methodName = "getDocumentAbbreviation()";
		m_Log.logEntry(methodName, 1);


		String returnDocAbbreviation = "";

		Vector aDocAbbreviationRecList = null;

		m_Log.logDebug("Getting document abbreviation for :" + p_strDocId, 1);

		//Creating the query...
		String strClientTypeQuery = "select description as doc_abbreviation " + 
		" from ems_clienttype_value " +
		" where client_type_group = 'EXPORT_DETERMINATION' " +
		" and client_type = 'CHS_EMAILSUB_DOCINFO' " + 
		" and sub_org = :sub_org " +
		" and client_type_value = :client_type_value "; 
		//Passing parameters...	
		DBRecord aEmssClienttypeValueRecord = new DBRecord("ems_clienttype_value");		 				   
		aEmssClienttypeValueRecord.SetColumnValue("client_type_value", p_strDocId);

		if(EntityManager.IsSubOrgEnabled(null, "ems_clienttype") == false)
		{
			aEmssClienttypeValueRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmssClienttypeValueRecord.SetColumnValue("sub_org", p_strSubOrg);
		}

		//Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_clienttype_value for the document abbreviation:" , 1);
		aDocAbbreviationRecList = TradeSphere.runSelectSql(strClientTypeQuery, aEmssClienttypeValueRecord, p_connection);

		if ( !(aDocAbbreviationRecList == null || aDocAbbreviationRecList.isEmpty()))
		{
			DBRecord aDocAbbreviationRec = (DBRecord)aDocAbbreviationRecList.elementAt(0);
			returnDocAbbreviation = (String)aDocAbbreviationRec.GetColumnValueConvertNull("doc_abbreviation");

		}

		m_Log.logDebug("Document abbreviation:" + returnDocAbbreviation, 1);
		m_Log.logExit(methodName, 1);
		return returnDocAbbreviation;
	}



	/**
	 * Gets document delivery list from the partner master for a given shipment partner and document id
	 * 
	 * @param p_partnerRecord - DBRecord shipment partner record.
	 * @param p_strDocId - String document id.
	 * @param p_connection - EntityConnection.
	 * @return Vector of document delivery records from the partner master 
	 */
	private Vector getEmsPtnrDocDestRecList(DBRecord p_partnerRecord, String p_strDocId, EntityConnection p_connection)throws Exception
	{


		//logging...
		String methodName = "getEmsPtnrDocDestRecList()";
		m_Log.logEntry(methodName, 1);


		String strPtnrID = null;
		String strPtnrType = null;
		String strSubOrg = null;
		Vector returnEmsPtnrDocDestRecList = null;

		strPtnrID = (String)p_partnerRecord.GetColumnValue("ptnr_id");
		strPtnrType = (String)p_partnerRecord.GetColumnValue("ptnr_type");
		strSubOrg = (String)p_partnerRecord.GetColumnValue("sub_org");


		DBRecordKey partnerRecordKey = p_partnerRecord.GetKey();
		m_Log.logDebug("Getting record from ems_ptnr_doc_dest table for :" + partnerRecordKey.toString() + " doc_id " +  p_strDocId, 1);


		//Creating the query...
		String strPartnerDocumentDestQuery = "select dest_type, dest_addr, num_copies from ems_ptnr_doc_dest " +
		" where ptnr_id = :ptnr_id " +
		" and ptnr_type = :ptnr_type " +
		" and doc_id = :doc_id " +
		" and dest_type <> 'FAX' " +
		" and sub_org = :sub_org"; 
		//Passing parameters...	
		DBRecord aEmsPtnrDocDestRecord = new DBRecord("ems_ptnr_doc_dest");		 				   
		aEmsPtnrDocDestRecord.SetColumnValue("ptnr_id", strPtnrID);
		aEmsPtnrDocDestRecord.SetColumnValue("ptnr_type", strPtnrType);
		aEmsPtnrDocDestRecord.SetColumnValue("doc_id", p_strDocId);
		if(EntityManager.IsSubOrgEnabled(null, "ems_ptnr") == false)
		{
			aEmsPtnrDocDestRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmsPtnrDocDestRecord.SetColumnValue("sub_org", strSubOrg);
		}

		//Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_ptnr_doc_dest :" , 1);
		returnEmsPtnrDocDestRecList = TradeSphere.runSelectSql(strPartnerDocumentDestQuery, aEmsPtnrDocDestRecord, p_connection);


		m_Log.logExit(methodName, 1);
		return returnEmsPtnrDocDestRecList;
	}

	/**
	 * Gets document delivery list from the country master for a given country code, document id and sub org
	 * 
	 * @param p_strCtryCode - String country code.
	 * @param p_strDocId - String document id.
	 * @param p_strSubOrg - String sub org.
	 * @param p_connection - EntityConnection.
	 * @return Vector of document delivery records from the country master 
	 */
	private Vector getEmsCtryDocDestRecList(String p_strCtryCode, String p_strDocId, String p_strSubOrg, EntityConnection p_connection)throws Exception
	{


		//logging...
		String methodName = "getEmsCtryDocDestRecList()";
		m_Log.logEntry(methodName, 1);



		String strSubOrg = null;
		Vector returnEmsCtryDocDestRecList = null;

		m_Log.logDebug("Getting record from ems_ctry_doc_dest table for " + p_strCtryCode + " doc_id " +  p_strDocId, 1);


		//Creating the query...
		String strCtryDocumentDestQuery = "select dest_type, dest_addr, num_copies " +
		" from ems_ctry_doc_dest " +
		" where ctry_code = :ctry_code " +
		" and doc_id = :doc_id " +
		" and dest_type <> 'FAX' " +
		" and sub_org = :sub_org"; 
		//Passing parameters...	
		DBRecord aEmsCtryDocDestRecord = new DBRecord("ems_ctry_doc_dest");		 				   
		aEmsCtryDocDestRecord.SetColumnValue("ctry_code", p_strCtryCode);
		aEmsCtryDocDestRecord.SetColumnValue("doc_id", p_strDocId);
		//  cbqf63 03/30/2009   Modified code to use correct suborg	OLD.start	
		//	aEmsCtryDocDestRecord.SetColumnValue("sub_org", p_strSubOrg);
		//  cbqf63 03/30/2009   Modified code to use correct suborg	OLD.end

		//  cbqf63 03/30/2009   Modified code to use correct suborg	NEW.start
		if(EntityManager.IsSubOrgEnabled(null, "ems_ctry") == false)
		{
			aEmsCtryDocDestRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmsCtryDocDestRecord.SetColumnValue("sub_org", p_strSubOrg);
		}
		//  cbqf63 03/30/2009   Modified code to use correct suborg	NEW.end

		//Executing the query...
		m_Log.logDebug("executing query to retrieve data from ems_ctry_doc_dest:" , 1);
		returnEmsCtryDocDestRecList = TradeSphere.runSelectSql(strCtryDocumentDestQuery, aEmsCtryDocDestRecord, p_connection);


		m_Log.logExit(methodName, 1);
		return returnEmsCtryDocDestRecList;
	}


	/**
	 * Determine if the partner is a email exception in client_type('PTNR_EMAIL_EXCEPTION').client_type_group('EXPORT_DETERMINATION')
	 * 
	 * @param p_partnerRecord - DBRecord shipment partner record.
	 * @param p_connection - EntityConnection.
	 * @return boolean true is partner is an email exception
	 */
	private boolean doesPartnerExistForEmailException(DBRecord p_partnerRecord, EntityConnection p_connection)throws Exception
	{

		//logging...
		String methodName = "doesPartnerExistForEmailException()";
		m_Log.logEntry(methodName, 1);

		String strPtnrID = null;
		String strPtnrType = null;
		String strSubOrg = null;

		strPtnrID = (String)p_partnerRecord.GetColumnValue("ptnr_id");
		strPtnrType = (String)p_partnerRecord.GetColumnValue("ptnr_type");
		strSubOrg = (String)p_partnerRecord.GetColumnValue("sub_org");


		boolean isPartnerEmailException = false;

		Vector aPartnerEmailExceptionRecList = null;

		//Creating the query...
		String strClientTypeQuery = "select count(*) as icount " + 
		" from ems_clienttype_value " +
		" where client_type_group = 'EXPORT_DETERMINATION' " +
		" and client_type = 'PARTNER_EMAIL_EXCEPTION' " + 
		" and description  = :description " + 
		" and client_type_value = :client_type_value " +
		" and sub_org = :sub_org "; 
		//Passing parameters...	
		DBRecord aEmssClienttypeValueRecord = new DBRecord("ems_clienttype_value");		 				   
		aEmssClienttypeValueRecord.SetColumnValue("description", strPtnrType);
		aEmssClienttypeValueRecord.SetColumnValue("client_type_value", strPtnrID);
		if(EntityManager.IsSubOrgEnabled(null, "ems_clienttype") == false)
		{
			aEmssClienttypeValueRecord.SetColumnValue("sub_org", EntityManager.SUB_ORG_DEFAULT_VALUE);
		}
		else
		{
			aEmssClienttypeValueRecord.SetColumnValue("sub_org", strSubOrg);
		}

		//Executing the query...
		m_Log.logDebug("executing query to retrieve data from ems_clienttype_value for the parnter email exception:" , 1);
		aPartnerEmailExceptionRecList = TradeSphere.runSelectSql(strClientTypeQuery, aEmssClienttypeValueRecord, p_connection);

		if ( !(aPartnerEmailExceptionRecList == null || aPartnerEmailExceptionRecList.isEmpty()))
		{
			DBRecord aPartnerEmailExceptionRec = (DBRecord)aPartnerEmailExceptionRecList.elementAt(0);

			Double iCountObj = (Double)aPartnerEmailExceptionRec.GetColumnValue("icount");
			int iCount = iCountObj.intValue();
			m_Log.logDebug("The count is " +  iCount, 1);                        
			if( iCount > 0)
			{
				isPartnerEmailException = true;
			}
		}

		m_Log.logExit(methodName, 1);
		return isPartnerEmailException;
	}
}