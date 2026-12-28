package com.mot.ts.expdet;

import java.sql.Date;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntitySQLDescriptor;
import vastera.core.entitymanagement.EntitySQLInput;
import vastera.core.utils.BusinessKey;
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

/**
 * <pre>
 *	This rule will check all line items in the Order and Shipment transactions to determine 
 *  if the line items qualify for an ELA. If so, rule will automatically assign the appropriate 
 *  ELA to the line item in the transaction
 *	
 *  This rule must run after the US Commerce License rule and Partner Gov rule
 *  
 *  <b>Log group:</b> <Mot_ELA_rule, mot_elar> <b>Log level:</b> 1
 *
 *  <b>Detailed design reference:</b> 3.3.7
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/19/2006   Initial creation
 *    rmh836      11/01/2010   Updated SQL for 81 to 82 schema changes.  Changed tse_lic_pd to tse_lic_pd_dtl.
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class ELARule extends GenericRule {
	
	private static String m_ClassName = ELARule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.ELA_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public ELARule() throws Exception {
		super();
	}

	/**
	 * Invokes the rule for a given transaction for Orders and Shipments
	 * 
	 * @param parameters
	 *            the transaction to run
	 * @see vastera.complianceengine.ComplianceEngineRuleInterface#RuleInvoke(vastera.complianceengine.ComplianceEngineInvocationParameters)
	 */
	public void RuleInvoke(ComplianceEngineInvocationParameters parameters)
			throws Exception {
		String methodName = "RuleInvoke()";
		// Logging
		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		StandardizedExecutionInfo aStdExecInfo = null;
		EntityConnection aConnection = null;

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
		aConnection = aParams.GetConnection();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		DBRecordKey anExptxKey = null; // Header Record
		DBRecord anEmsExptxRexRec = null;
		DBRecord anRexRecForUSCommerceLic = null;
		DBRecord aEmsExptxRec = null;
		DBRecord aEmsExptxItmRec = null;
		String strExptxNum = null;
		String strExptxType = null;
		String strSubOrg = null;
		String aRuleName = null;
		String aRuleStatus = null;
		Object anEmsExptxRexRuleNameObj = null;
		Object anEmsExptxRexRuleStatusObj = null;
		Object aExportDateObj = null;
		java.sql.Date aExportDate = null;
		String strExportDate = null;
		String aUSGovermentPartner = null;
		Vector aRexRecList = null; // For Rex table
		Vector anItmRecList = null; // For itm

		boolean UltConsExist = false;
		boolean ExporterExist = false;
		DBRecord aPartnerRec = null;
		String strPtnrID = null;
		String strPtnrType = null;
		String strCountryCode = null;

		String[] aMsgParams;

		int aSetId;

		try {
			// create record in rex table; if TRUE delete previous rex record
			// for rule
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.ELA_RULE_DESC);

			// obtain set_id to use for messages (order - 40006, shipment -
			// 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey()
					.GetColumnValue("exptx_type"));

			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName(
					"ems_exptx").elementAt(0);
			// Get the export date
			aExportDateObj = aEmsExptxRec.GetColumnValue("export_date");

			if (aExportDateObj != null) {
				String strdate = null;
				strdate = aExportDateObj.toString();
				SimpleDateFormat aDateFormatter = new SimpleDateFormat(
						"yyyy-MM-dd");
				aExportDate = new Date(aDateFormatter.parse(strdate).getTime());
				strExportDate = aExportDate.toString();

			}
			strExptxNum = (String) aEmsExptxRec.GetColumnValue("exptx_num");
			strExptxType = (String) aEmsExptxRec.GetColumnValue("exptx_type");
			strSubOrg = (String) aEmsExptxRec.GetColumnValue("sub_org");

			// get header key
			anExptxKey = (DBRecordKey) (aContainer.GetKey());

			// logging..
			m_Log.logDebug(" current EXPTX Record :"
					+ anExptxKey.toString(), 1);
					

			// Exporter Partner validation...
			Vector aPartnerData = null;
			// Get Partner data
			aPartnerData = aContainer.GetRecordsByTableName("ems_exptx_ptnr");

			// Check to see if partner data exists
			if (aPartnerData != null && aPartnerData.size() != 0) {
				for (int m = 0; m < aPartnerData.size(); m++) {
					Object aPtnrTypeObj = null;
					aPartnerRec = (DBRecord) aPartnerData.elementAt(m);
					aPtnrTypeObj = aPartnerRec.GetColumnValue("ptnr_type");

					if (DBCache.elementExistsInCache(
							MotProperties.CACHE_ULTIMATE_CONSIGNEE,
							aPtnrTypeObj.toString())) {

						if (aPartnerRec.GetColumnValue("user_varchar_2") == null) {
							aUSGovermentPartner = "";
						} else {
							aUSGovermentPartner = (String) aPartnerRec
									.GetColumnValue("user_varchar_2");
						}

						if (aPartnerRec.GetColumnValue("ctry_code") == null) {
							strCountryCode = "";
						} else {
							strCountryCode = (String) aPartnerRec
									.GetColumnValue("ctry_code");
						}

						UltConsExist = true;
					}

					if (DBCache.elementExistsInCache(
							MotProperties.CACHE_EXPORTER_PARTNER, aPtnrTypeObj
									.toString())) {
						// Get the ptnr_id column from the Exporter..

						strPtnrID = (String) aPartnerRec
								.GetColumnValue("ptnr_id");
						strPtnrType = (String) aPartnerRec
								.GetColumnValue("ptnr_type");
						ExporterExist = true;
					}

				}
			}

			// Check if the Exporter partner Exist in table ems_exptx_ptnr
			if (!ExporterExist) {
				handleErrorMsg(aSetId, MotProperties.MSG_ID_9008, strExptxNum,
						strExptxType, strSubOrg, timer, aContainer,
						aRuleExecInfo);
				return;
			}

			// Ultimate Consignee Partner validation...
			if (!UltConsExist) {
				handleErrorMsg(aSetId, MotProperties.MSG_ID_9005, strExptxNum,
						strExptxType, strSubOrg, timer, aContainer,
						aRuleExecInfo);
				return;
			}

			if (!aUSGovermentPartner.equals("Y")
					|| aUSGovermentPartner.equals("")) {
				// Do nothing just stop execution..
				return;
			}
			// loop through each record in ems_exptx_rex and check if the
			// following
			// rules fail "US Control Code Rule - EPCI",
			// "Country Control Code Rule - EMBARGO" if so End the rule..
			aRexRecList = aContainer.GetRecordsByTableName("ems_exptx_rex");
			if (aRexRecList != null && aRexRecList.size() != 0) {
				for (int i = 0; i < aRexRecList.size(); i++) {
					// Retrieving the ems_exptx_rex records to check whether
					// the status of the US commerce license rule, if pass then
					// this rule pass too.
					anEmsExptxRexRec = (DBRecord) aRexRecList.elementAt(i);

					aRuleName = null;
					aRuleStatus = null;

					// Get the rule name and the Status rule from ems_exptx_rex
					// table
					anEmsExptxRexRuleNameObj = null;
					anEmsExptxRexRuleStatusObj = null;
					anEmsExptxRexRuleNameObj = anEmsExptxRexRec
							.GetColumnValue("display_rule_name");
					anEmsExptxRexRuleStatusObj = anEmsExptxRexRec
							.GetColumnValue("rule_status");

					if ((anEmsExptxRexRuleNameObj != null)
							&& (anEmsExptxRexRuleStatusObj != null)) {
						// Retrieving the rule name and the status form
						// ems_exptx_rex
						aRuleName = (String) anEmsExptxRexRec
								.GetColumnValue("display_rule_name");
						aRuleStatus = (String) anEmsExptxRexRec
								.GetColumnValue("rule_status");

						m_Log.logDebug(" RULE NAME :"
								+ anEmsExptxRexRuleNameObj.toString()
								+ "  RULE STATUS :"
								+ anEmsExptxRexRuleStatusObj.toString(),
								1);
								
						if (aRuleName.equals(MotProperties.RULE_EPCI)
								&& (aRuleStatus.equals(MotProperties.RULE_FAIL) || aRuleStatus
										.equals(MotProperties.RULE_LIC_REQ))) {
							// Set the rule status based on whether any
							// individual records failed a validation
							// Do nothing just stop execution..
							return;
						}
						if (aRuleName.equals(MotProperties.RULE_EMBARGO)
								&& (aRuleStatus.equals(MotProperties.RULE_FAIL) || aRuleStatus
										.equals(MotProperties.RULE_LIC_REQ))) {
							// Set the rule status based on whether any
							// individual records failed a validation
							// Do nothing just stop execution..
							return;
						}
						// If the US Commerce License has a different status
						// than LICENSE_REQUIRED, stop execution..
						if (aRuleName.equals(MotProperties.RULE_US_COMM_LIC)
								&& !aRuleStatus
										.equals(MotProperties.RULE_LIC_REQ)) {
                                                        // Stop execution, since the ELA applies licenses
							return;
						}

						if (aRuleName.equals(MotProperties.RULE_US_COMM_LIC)) {
							// Hold the record where rulename = "US Commerce
							// License"
							anRexRecForUSCommerceLic = anEmsExptxRexRec;
						}
					}

				} // end For
			}

			// Get item Records...
			anItmRecList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			// If not records found in ems_exptx_itm, this rule can not continue
			m_Log.logDebug(
					"Getting the itm table records ",
					1);
					
			if (anItmRecList == null || anItmRecList.size() == 0) {
				// Rule will fail with message 9000 if there are no line items
				handleErrorMsg(aSetId, MotProperties.MSG_ID_9000, strExptxNum,
						strExptxType, strSubOrg, timer, aContainer,
						aRuleExecInfo);
				// Stop execution ...
				return;
			}
			// Counter to check if can PASS the USCommerceLicense Rule..
			int USCommerceLicenseRule = 0;
			m_Log.logDebug(
					"Start  cycle for itm table",
					1);
					
			for (int i = 0; i < anItmRecList.size(); i++) {
				// Item Record
				aEmsExptxItmRec = (DBRecord) anItmRecList.elementAt(i);
				// get the product_id from ems_exptx_itm..
				Object anEmsExptxItmObj = null;
				String strProductID = null;
				anEmsExptxItmObj = aEmsExptxItmRec.GetColumnValue("prod_id");

				if (anEmsExptxItmObj == null) {
					strProductID = "";
				} else {
					strProductID = (String) aEmsExptxItmRec
							.GetColumnValue("prod_id");
				}
				Vector anItmldRecList = null; // For itm_ld
				// Get child records from ems_exptx_itm_ld table..
				anItmldRecList = null;
				anItmldRecList = aEmsExptxItmRec
						.GetChildRecords("ems_exptx_itm_ld");
				m_Log.logDebug(
						"Number of Records in ems_exptx_itm_ld : "
								+ anItmldRecList.size(),
						1);
						
				// itm_ld record...

				if (anItmldRecList != null && anItmldRecList.isEmpty() == false) {
					m_Log.logDebug(
							"Start  cycle for itm_ld table",
							1);
							

					m_Log.logDebug(
							"First element from ems_exptx_itm_ld table "
									+ ((DBRecord) anItmldRecList.elementAt(0))
											.GetColumnValue("item_num"),
							1);
							
					for (int z = 0; z < anItmldRecList.size(); z++) {
						m_Log.logDebug(
								"**Enter for itm_ld table...*",
								1);
								
						String strSystemDec = null;
						DBRecord aEmsExptxItmLdRec = null;
						Object oLicPdId = null;
						aEmsExptxItmLdRec = (DBRecord) anItmldRecList
								.elementAt(z);

						// If it is not null, do not proceed further...
						if (aEmsExptxItmLdRec
								.GetColumnValue("user_lic_reqd_ind") == null) {
							m_Log.logDebug("No User Decision for item: "
													+ (String) aEmsExptxItmLdRec
															.GetColumnValue("item_num"),
											1);
											

						} else {
							m_Log.logDebug("User Decision exists for item: "
													+ (String) aEmsExptxItmLdRec
															.GetColumnValue("item_num"),
											1);
											
							continue;

						}

						if (aEmsExptxItmLdRec
								.GetColumnValue("sys_lic_reqd_ind") == null) {
							strSystemDec = "";
							m_Log.logDebug("System Decision value  "
													+ strSystemDec
													+ "  For item: "
													+ (String) aEmsExptxItmLdRec
															.GetColumnValue("item_num"),
											1);
											
						} else {

							strSystemDec = (String) aEmsExptxItmLdRec
									.GetColumnValue("sys_lic_reqd_ind");
							m_Log.logDebug("System Decision value  "
													+ strSystemDec
													+ "  For item: "
													+ (String) aEmsExptxItmLdRec
															.GetColumnValue("item_num"),
											1);
											

						}

						if (!strSystemDec.equals(MotProperties.LIC_DEC_LIC_REQ)) {
							continue;
						}

						if (strSystemDec.equals(MotProperties.LIC_DEC_LIC_REQ)) {

							Vector aResultsReturned = new Vector();
							// Get the available licenses ..
							m_Log.logDebug(
									" Retrieving licenses...",
									1);
									

							if ((strPtnrID == null || strPtnrID.equals(""))
									|| (strPtnrType == null || strPtnrType
											.equals(""))
									|| (strProductID == null || strProductID
											.equals(""))
									|| (strExportDate == null || strExportDate
											.equals(""))) {
								// This rule can not pass the US Commerce
								// License....
								// because the ELA Rule will not be able to find
								// ELA Licenses
								// because one or more of the search fields is
								// null..
								USCommerceLicenseRule = USCommerceLicenseRule + 1;
								continue;
							}
							aResultsReturned = searchlicenses(strPtnrID,
									strPtnrType, strProductID, strExportDate,
									aConnection);
							Vector ELAlist = new Vector();

							if (aResultsReturned != null) {
								for (int j = 0; j < aResultsReturned.size(); j++) {
									DBRecord LicRec = null;
									Object sysvarchar1Obj = null;
									String strsysvarchar1 = null;
									String strLicNum = null;
									String strLgaCode = null;
									String strLicType = null;
									String strSub_Org = null;
									
									LicRec = (DBRecord) aResultsReturned
											.elementAt(j);
									sysvarchar1Obj = LicRec
											.GetColumnValue("sys_varchar_1");
									strLicNum = (String) LicRec
											.GetColumnValue("lic_num");
									strLgaCode = (String) LicRec
											.GetColumnValue("lga_code");
									strLicType = (String) LicRec
											.GetColumnValue("lic_type");
									strSub_Org = (String) LicRec
											.GetColumnValue("sub_org");
									oLicPdId = LicRec.GetColumnValue("lic_pd_id");
									

									if (sysvarchar1Obj != null) {
										strsysvarchar1 = (String) LicRec
												.GetColumnValue("sys_varchar_1");

										if (strsysvarchar1.equals("EXCLUSIVE")) {
											boolean IsExclusive = false;
											IsExclusive = exclusiveorinclusivelicense(
													strCountryCode, strLicNum,
													strSub_Org, strLicType,
													strLgaCode, aConnection);
											if (IsExclusive == false) {
												ELAlist.add(LicRec);
											}

										} else if (strsysvarchar1
												.equals("INCLUSIVE")) {
											boolean IsInclusive = false;
											IsInclusive = exclusiveorinclusivelicense(
													strCountryCode, strLicNum,
													strSub_Org, strLicType,
													strLgaCode, aConnection);
											if (IsInclusive == true) {
												ELAlist.add(LicRec);
											}
										}

									}
								}// End For licenses..

							}

							if (ELAlist == null || ELAlist.size() == 0) {

								// Can not PASS the US Commerce License Rule
								// since no ELA License was found...
								USCommerceLicenseRule = USCommerceLicenseRule + 1;
								// do nothing...
								continue;
							} else if (ELAlist.size() > 1) {
								aMsgParams = new String[2];
								aMsgParams[0] = (String) aEmsExptxItmRec
										.GetColumnValue("item_num");
								aMsgParams[1] = (String) aEmsExptxItmRec
										.GetColumnValue("prod_id");

								aRuleExecInfo.CreateRexMessage(aSetId,
										MotProperties.MSG_ID_9006, aContainer
												.GetKey(), aMsgParams);
								// Can not PASS the US Commerce License Rule
								// Since more than one ELA License can be
								// applied
								// a warning message is displayed..
								USCommerceLicenseRule = USCommerceLicenseRule + 1;
							} else if (ELAlist.size() == 1) {
								m_Log.logDebug(
										" Found ELA license",
										1);
										
								// Insert record in ems_exptx_itm_ld_lic table
								DBRecord aLicenseRec = null;
								Object LicAppliedObj = null;
								String strLicNum = null;
								aLicenseRec = (DBRecord) ELAlist.elementAt(0);
								LicAppliedObj = aLicenseRec
										.GetColumnValue("lic_num");
								if (LicAppliedObj != null) {
									strLicNum = (String) aLicenseRec
											.GetColumnValue("lic_num");
								}
								insertEmsexptxitmldlicRec(aEmsExptxItmRec,
										strLicNum, oLicPdId, aContainer);
								// Get the item number field to know which
								// record from ems_exptx_rex_msg table can be
								// deleted.
								String item = (String) aEmsExptxItmLdRec
										.GetColumnValue("item_num");

								// Get child records from the table
								// ems_exptx_rex_msg
								// for the record where rule name = US Commerce
								// license record in ems_exptx_rex table
								// this is done to erase the rex_msg record..
								if (anRexRecForUSCommerceLic != null) {
									Vector Rexmsglist = anRexRecForUSCommerceLic
											.GetChildRecords("ems_exptx_rex_msg");
									if (Rexmsglist != null
											&& Rexmsglist.isEmpty() == false) {
										for (int m = 0; m < Rexmsglist.size(); m++) {
											DBRecord rexmesgRec = (DBRecord) Rexmsglist
													.elementAt(m);
											Object bussinesskeyObj = rexmesgRec
													.GetColumnValue("business_key");
											Object FixFieldObj = rexmesgRec
													.GetColumnValue("fix_field");
											String strFixField = null;
											String strbusinesskey = null;

											if (bussinesskeyObj != null
													&& FixFieldObj != null) {
												// Test this change.....
												BusinessKey bk = new BusinessKey(
														10);
												bk
														.SetText((String) rexmesgRec
																.GetColumnValue("business_key"));

												strbusinesskey = (String) bk
														.GetColumnValue("item_num");
												strFixField = (String) rexmesgRec
														.GetColumnValue("fix_field");
												// Only delete if the field to
												// fix is "user_lic_reqd_ind"
												// and the business key has the
												// item number which the ELA
												// license has been applied.
												if (strbusinesskey.equals(item)
														&& strFixField
																.equals("user_lic_reqd_ind")) {
													m_Log.logDebug(" Deleting record from ems_exptx_rex table"
																			+ rexmesgRec
																					.GetKey()
																					.toString(),
																	1);
																	
													aContainer
															.DeleteRecordByKey(rexmesgRec
																	.GetKey());
												}
											}
										}

									}
								}
							}
						}
					} // End For ems_exptx_itm_ld table
				} else {
					// We can not pass the rule since not there are records in
					// ems_exptx_it_ld...
					USCommerceLicenseRule = USCommerceLicenseRule + 1;
				}
			} // End For

			// Set the status = PASS for the rex record "US Commerce License..."
			if (anRexRecForUSCommerceLic != null && USCommerceLicenseRule == 0) {
				anRexRecForUSCommerceLic.SetColumnValue("rule_status",
						MotProperties.RULE_PASS);

			}
		} catch (Exception e) {
			m_Log.logError(e, 1);
					
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run the ELA rule", timer, 1);
					
			m_Log.logExit(methodName, 1);
		}
	}

	/**
	 * Method to create rex message
	 * for the following messages id 9005, 9005 and 9008 for Orders and
	 * Shipments
	 */
	private void handleErrorMsg(int pSetId, int msgID, String ExptxNum,
			String ExptxType, String ExptxSubOrg, StopWatch timer,
			EntityContainer aContainer, RuleExecutionInfo pRuleExecInfo)
			throws Exception {
		String[] aMsgParams;
		String methodName = "HandleErrorMsg()";
		// logging
		m_Log.logEntry(methodName, 1);

		aMsgParams = new String[3];
		aMsgParams[0] = ExptxNum;
		aMsgParams[1] = ExptxType;
		aMsgParams[2] = ExptxSubOrg;

		pRuleExecInfo.CreateRexMessage(pSetId, msgID, aContainer.GetKey(),
				aMsgParams);

		// logging...
		m_Log.logExit(methodName, 1);
	}

	/**
	 * Method to used to select records
	 * from tse_lic, tse_lic_psite and tse_lic_pd_dtl table....
	 * 
	 * @return A vector with licenses found in tse_lic table..
         * Revision History: 11.01.2010 Vle - Updated SQL for 81 to 82 schema changes.  Changed tse_lic_pd to tse_lic_pd_dtl.
	 */
	private Vector searchlicenses(String ptnr_id, String ptnrtype,
			String prod_id, String p_Exporter_date, EntityConnection pConnection)
			throws Exception {
		Vector aResultsList = null;
		String methodName = "SearchLicenses()";
		StringBuffer query;
		// logging..
		m_Log.logEntry(methodName, 1);
		// Creating query...
		EntitySQLDescriptor SqlRetrievedValue = null;
		query = new StringBuffer();
		query.append("select distinct tse_lic.lic_num as lic_num, ");
		query.append(" tse_lic.lic_type as lic_type, ");
		query.append(" tse_lic.sys_varchar_1 as sys_varchar_1, ");
		query.append(" tse_lic.lga_code as lga_code, ");
		query.append(" tse_lic.sub_org as sub_org, ");
		query.append(" tse_lic_pd_dtl.lic_pd_id as lic_pd_id ");
		query.append(" from tse_lic, tse_lic_psite, tse_lic_pd_dtl  ");
		query.append(" where ");
		query.append(" (tse_lic.sub_org = tse_lic_psite.sub_org and ");
		query.append(" tse_lic.lga_code = tse_lic_psite.lga_code and ");
		query.append(" tse_lic.lic_type = tse_lic_psite.lic_type ");
		query.append(" and tse_lic.lic_num = tse_lic_psite.lic_num and ");
		query.append(" tse_lic.ctry_code = tse_lic_psite.ctry_code) ");
		query.append(" and  ");
		query.append(" (tse_lic.sub_org = tse_lic_pd_dtl.sub_org and ");
		query.append(" tse_lic.lga_code = tse_lic_pd_dtl.lga_code and ");
		query.append(" tse_lic.lic_type = tse_lic_pd_dtl.lic_type ");
		query.append(" and tse_lic.lic_num = tse_lic_pd_dtl.lic_num and ");
		query.append(" tse_lic.ctry_code = tse_lic_pd_dtl.ctry_code) ");
		query.append(" and tse_lic.lic_type = 'ELA' and tse_lic.sub_org = ? ");
		query.append(" and (tse_lic_psite.ptnr_type = ? ");
		query.append(" and tse_lic_psite.ptnr_id = ?)");
		query.append(" and tse_lic.ctry_code = ?");
		query.append(" and tse_lic.lga_code = 'BIS'");
		query.append(" and tse_lic.status = 'OPEN'");
		query.append(" and tse_lic_pd_dtl.pd_id = ?");
		query.append(" and (tse_lic.effective_date <= to_date('"
				+ p_Exporter_date + "', 'YYYY-MM-DD')");
		query.append(" and tse_lic.expire_date >= to_date('" + p_Exporter_date
				+ "', 'YYYY-MM-DD'))");

		m_Log.logDebug("Executing sql: " + query.toString(),
				1); 
		
		SqlRetrievedValue = new EntitySQLDescriptor(query.toString());
		EntitySQLInput SqlInput = new EntitySQLInput(5);
		SqlInput.SetColumnValue(1, MotProperties.SUB_ORG_100);
		SqlInput.SetColumnValue(2, ptnrtype);
		SqlInput.SetColumnValue(3, ptnr_id);
		SqlInput.SetColumnValue(4, MotProperties.CTRY_CODE_US);
		SqlInput.SetColumnValue(5, prod_id);

		aResultsList = EntityManager.ExecuteQuerySelect(SqlRetrievedValue,
				SqlInput, pConnection);

		if ((aResultsList == null) || (aResultsList.isEmpty() == true)) {
			// ctry_code on ultimate consignee is not valid
			aResultsList = null;
		}

		m_Log.logExit(methodName, 1);
		return aResultsList;

	}

	/**
	 * Method to used to select
	 * records from tse_lic_oth table where oth_id = inputa parameter(country
	 * code)
	 * 
	 * @return boolean if the method found record record(s) in tse_lic_oth
	 */
	private boolean exclusiveorinclusivelicense(String p_countryCode,
			String p_licNum, String p_subOrg, String p_licType,
			String p_lgaCode, EntityConnection p_connection) throws Exception {
		Vector aResultsList = null;
		boolean blnFound = false;
		// logging..
		String methodName = "ExclusiveorInclusiveLicense";
		// logging...
		m_Log.logEntry(methodName, 1);

		// Creating the query...
		String strTseLicOthQuery = "Select lic_num from  tse_lic_oth"
				+ " where oth_id  = :oth_id " + " and lic_num = :lic_num "
				+ " and sub_org = :sub_org " + " and lic_type = :lic_type "
				+ " and lga_code = :lga_code ";
		// Passing parameters...
		DBRecord atselicothRec = new DBRecord("tse_lic_oth");
		atselicothRec.SetColumnValue("oth_id", p_countryCode);
		atselicothRec.SetColumnValue("lic_num", p_licNum);
		atselicothRec.SetColumnValue("sub_org", p_subOrg);
		atselicothRec.SetColumnValue("lic_type", p_licType);
		atselicothRec.SetColumnValue("lga_code", p_lgaCode);
		// Executing the query...
		aResultsList = TradeSphere.runSelectSql(strTseLicOthQuery,
				atselicothRec, p_connection);

		if ((aResultsList == null) || aResultsList.isEmpty() == true) {

			blnFound = false;
		} else {
			blnFound = true;
		}
		// logging...
		m_Log.logExit(methodName, 1);
		// return value...
		return blnFound;

	}

	/**
	 * Method to insert records
	 * in ems_exptx_itm_ld_lic table where ctry_code = 'US' and lic_category =
	 * 'LICENSE' and lic_applied = 'ELA'
	 * 
	 * @throws Exception
	 *             if any problem occurs when writting record in
	 *             ems_exptx_itm_ld_lic table..
	 */
	private void insertEmsexptxitmldlicRec(DBRecord itmRecord,
			String licApplied, Object oLicPdId, EntityContainer pContainer) throws Exception {
		DBRecord aItmldlicRec = null;
		// Method name..
		String methodName = "InsertEmsexptxitmldlicRec()";

		m_Log.logEntry(methodName, 1);

		if (itmRecord != null) {
			// Create new record in ems_exptx_rex_msg
			aItmldlicRec = new DBRecord("ems_exptx_itm_ld_lic");

			aItmldlicRec.SetColumnValue("exptx_num", itmRecord
					.GetColumnValue("exptx_num"));
			aItmldlicRec.SetColumnValue("exptx_type", itmRecord
					.GetColumnValue("exptx_type"));
			aItmldlicRec.SetColumnValue("sub_org", itmRecord
					.GetColumnValue("sub_org"));
			aItmldlicRec.SetColumnValue("item_num", itmRecord
					.GetColumnValue("item_num"));
			aItmldlicRec
					.SetColumnValue("ctry_code", MotProperties.CTRY_CODE_US);
			aItmldlicRec.SetColumnValue("lic_category", MotProperties.LIC_CATEGORY);
			aItmldlicRec.SetColumnValue("lic_applied", licApplied);
			aItmldlicRec.SetColumnValue("lic_type", MotProperties.LIC_TYP_ELA);
			aItmldlicRec.SetColumnValue("lga_code", MotProperties.LGA_CODE_BIS);
			aItmldlicRec.SetColumnValue("lic_applied_date", new Timestamp(
					Calendar.getInstance().getTimeInMillis()));
			aItmldlicRec.SetColumnValue("lic_applied_by",
					MotProperties.MOT_EXP_DET);
			aItmldlicRec.SetColumnValue("sys_varchar_2", licApplied);
			aItmldlicRec.SetColumnValue("lic_pd_id", oLicPdId);

			// Insert record in ems_exptx_itm_ld...
			pContainer.InsertRecord(aItmldlicRec);
			// logging...
			m_Log.logExit(methodName, 1);

		}
	}

}
