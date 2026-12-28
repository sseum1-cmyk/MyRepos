package com.mot.ts.expdet;

import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.exportcompliance.ECUtils;
import vastera.genericcompliance.GenericDeterminationParameters;
import vastera.genericcompliance.GenericRule;
import vastera.genericcompliance.results.RuleExecutionInfo;
import vastera.genericcompliance.results.StandardizedExecutionInfo;
import vastera.genericrepository.RepositoryResourceDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>	
 *  This rule will perform a check of ECCN/Sub ECCN to see if is in a custom list of controlled
 *  ECCN/Sub Eccns. 
 *  
 *  <b>Log group:</b> <Mot_license_validation_rule, mot_licvr> <b>Log level:</b> 1-100
 *	   Runs under: Extension Engine
 *     Log File: ExtensionEngine_<date_time_stamp>.log
 *   
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    khw743      10/14/2011   Initial creation
 * <pre>
 * 
 */

public class CustomCountryLicenseValidationRule extends GenericRule {

	private static String m_ClassName = CustomCountryLicenseValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.LIC_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public CustomCountryLicenseValidationRule() throws Exception {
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
		String methodName = "RuleInvoke()";

		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		EntityConnection aConnection;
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
		aConnection = aParams.GetConnection();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);
		int aSetId = 0;

		DBRecord dbrExptx = null;
		DBRecord dbrItem;
		DBRecord dbrItmLD;
		DBRecord dbrItmCtry;

		String strItmExpCtry; 
		String strItmSecExpCtry;
		//Phase2-ICW
		String strItmICWCtry;
		String strItmSecExpPtnr;
		String strItmICWPtnr;
		boolean isICWExporter = false;
		//End Phase2
		String strItmUserDec;
		String strExptxType;

		Vector vItemList;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.LIC_VAL_RULE_DESC);

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");

            // obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));


			m_Log.logDebug("Processing Custom country license validation for Record :" + dbrExptx.GetKey().toString(),1);

			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);

			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				//Get item exporter country
				strItmExpCtry = BusinessUtil.getExporterCtry(dbrItem, aContainer, m_Log); 
        		m_Log.logDebug("Exporter country: " + strItmExpCtry, 10);

				//Phase1
				//Get item Secondary Exporter country
				strItmSecExpCtry = BusinessUtil.getSecondaryExporterCtry(dbrItem, aContainer, m_Log);
				m_Log.logDebug("Secondary Exporter country: " + strItmSecExpCtry, 10);
				//End Phase1

				//Phase1
				if(strItmSecExpCtry != null){
					m_Log.logDebug("Secondary Exporter country: " + strItmSecExpCtry, 10);
					processSecondaryExporter(dbrItem, strItmSecExpCtry, aContainer, aConnection, strExptxType, aRuleExecInfo);
				}
				//End Phase1
				
				//Phase2-ICW
				strItmICWCtry = BusinessUtil.getICWCtry(dbrItem, aContainer, m_Log);
				strItmSecExpPtnr = BusinessUtil.getSecondaryExporterPtnr(dbrItem, aContainer, m_Log);
				strItmICWPtnr = BusinessUtil.getICWPtnr(dbrItem, aContainer, m_Log);
				m_Log.logDebug("ICW country: " + strItmICWCtry, 10);
				//End Phase2

				//Phase2-ICW
				//Checking if the Secondary Exporter country and ICW country are the same or not
				if(strItmSecExpCtry != null && strItmICWCtry != null && strItmSecExpPtnr != null && strItmICWPtnr != null 
					&& strItmSecExpCtry.equals(strItmICWCtry) && strItmSecExpPtnr.equals(strItmICWPtnr)){
					m_Log.logDebug("The Secondary Exporter country: " + strItmSecExpCtry + " and ICW country: " + strItmICWCtry + " are the same, so skipping the re-screening", 10);
					m_Log.logDebug("The Secondary Exporter partner: " + strItmSecExpPtnr + " and ICW partner: " + strItmICWPtnr + " are the same, so skipping.", 10);
					isICWExporter = false;
				}
				else {
					m_Log.logDebug("The Secondary Exporter country: " + strItmSecExpCtry + " and ICW country: " + strItmICWCtry + " are NOT the same, so running the re-screening", 10);
					m_Log.logDebug("The Secondary Exporter partner: " + strItmSecExpPtnr + " and ICW partner: " + strItmICWPtnr + " are NOT the same, so treating ICW as the third exporter.", 10);
					isICWExporter = true;
				}
				
				if(strItmICWCtry != null && isICWExporter){
					m_Log.logDebug("ICW country: " + strItmICWCtry, 10);
					processICWPartner(dbrItem, strItmICWCtry, aContainer, aConnection, strExptxType, aRuleExecInfo);
				}
				//End Phase2

				if(strItmExpCtry == null){
					//aRuleExecInfo
					BusinessUtil.handleRexMsg(aSetId, 9025, dbrItem, aRuleExecInfo,  aContainer, m_Log);
					continue;
				}

				
				//Phase2-ICW
				// Check for the value of the location tag in the ems_exptx_ptnr_lnk table. If it's PTNR_ICW it means that the order is at the ICW
				// If Secondary exporter and ICW are different i.e runRescreening is true then check for the existing records in the ems_exptx_itm_ld_lic table
				// and copy all the lines for the Primary and Secondary exporter to the mot_exptx_itm_ld_lic table
				// even if the licenses have expired.

				// Check if the order is at ICW location by examining the ems_exptx_ptnr_lnk table
				boolean isAtICWLocation = BusinessUtil.isOrderAtICWLocation(dbrItem, aContainer, m_Log);
				m_Log.logDebug("Order at ICW location: " + isAtICWLocation, 10);

				
				// Only run if runRescreening is true, both secondary exporter and ICW country are present, and order is at ICW location
				//if (runRescreening.equals("true") && strItmSecExpCtry != null && strItmICWCtry != null && isAtICWLocation) {
				// if(isAtICWLocation){
				// 	// Get all license decision records for primary and secondary exporter
				// 	Vector<DBRecord> ldLicRecords = new Vector<>();
				// 	DBRecord ldPrimary = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strItmExpCtry, aContainer, m_Log);
				// 	DBRecord ldSecondary = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strItmSecExpCtry, aContainer, m_Log);

				// 	if (ldPrimary != null) {
				// 		Vector<DBRecord> primaryLicLines = BusinessUtil.getChildRecords("ems_exptx_itm_ld_lic", ldPrimary, aContainer, m_Log);
				// 		ldLicRecords.addAll(primaryLicLines);
				// 	}
				// 	if (ldSecondary != null) {
				// 		Vector<DBRecord> secondaryLicLines = BusinessUtil.getChildRecords("ems_exptx_itm_ld_lic", ldSecondary, aContainer, m_Log);
				// 		ldLicRecords.addAll(secondaryLicLines);
				// 	}

				// 	for (DBRecord ldLicRecord : ldLicRecords) {
				// 		// Copy each license line to mot_exptx_itm_ld_lic table
				// 		BusinessUtil.copyLicLineToMot(ldLicRecord, aContainer, m_Log);
				// 		m_Log.logDebug("Copied license line from ems_exptx_itm_ld_lic to mot_exptx_itm_ld_lic for item: " + dbrItem.GetKey().toString(), 10);
				// 	}
				// }
				//End Phase-2
				
				
		//Get items US ECCN and Sub-ECCN record from ems_exptx_itm_ctry
		String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", strItmExpCtry);
		
		if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
			dbrItmCtry = BusinessUtil.getItemCountryRecord(dbrItem, strItmExpCtry, aContainer, m_Log);
		}else{
			dbrItmCtry = BusinessUtil.getItemCountryRecord(dbrItem, MotProperties.CTRY_CODE_US, aContainer, m_Log);
		}			
		
				//Check custom license validation is enabled for this exporter  
				if (DBCache.elementExistsInCache("MOT_CUSTOM_LICENSE_ENABLED", strItmExpCtry)) {
					m_Log.logDebug("Custom License validation is enabled for country: " + strItmExpCtry, 2);
					boolean isLicenseUnknown = true;	
										
					if (dbrItmCtry != null) {
						
						if (BusinessUtil.controlledItem(dbrItmCtry, strItmExpCtry, aConnection, m_Log)) {
							m_Log.logDebug("Item is controlled: " + dbrItem.GetKey().toString(), 1);
							
							boolean nlrIfDomesticFlag = false;
							Object oNlrIfDomesticFlag = 
									DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "nlr_if_domestic", strItmExpCtry);
							m_Log.logDebug("Object oNlrIfDomesticFlag: " + oNlrIfDomesticFlag.toString(), 10);
							if (oNlrIfDomesticFlag!= null && oNlrIfDomesticFlag.toString().equalsIgnoreCase("Y")) {
								nlrIfDomesticFlag = true;
							}
							m_Log.logDebug("nlrIfDomesticFlag value: " + nlrIfDomesticFlag, 10);
							String strItmUltConsigneeCtry = BusinessUtil.getUltimateConsigneeCtry(dbrItem, aContainer, m_Log);
							m_Log.logDebug("strItmUltConsigneeCtry value: " + strItmUltConsigneeCtry, 10);
							String systemLicenseDecision = "LIC_REQ";
							int rexMessageId = 9011;
							if(strItmExpCtry.equals(strItmUltConsigneeCtry) && nlrIfDomesticFlag){
								systemLicenseDecision = "NLR";
								rexMessageId = 9016;
							}
							
							//Check if a license decision already exists
							dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strItmExpCtry, aContainer, m_Log);
							
							if (dbrItmLD == null) {
								m_Log.logDebug("Item is controlled, but[" + strItmExpCtry + "] lic dec doesn't exist for :" + dbrItem.GetKey().toString(), 1);
								//Create a LIC_REQ ld record and create rex message 
								BusinessUtil.createItemLDRecord(dbrItem, strItmExpCtry, systemLicenseDecision, aContainer, m_Log);
								handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
								if (systemLicenseDecision.equals("NLR")) {
									isLicenseUnknown = false;
								}
							}
							else {
								//Lic decision record exists, so inspect the user decision
								//Update the system decision 
								dbrItmLD.SetColumnValue("sys_lic_reqd_ind", systemLicenseDecision);
								if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
									strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
									m_Log.logDebug("User decision: " + strItmUserDec, 1);
									
									if (strItmUserDec.equals("NLR")) {
										m_Log.logDebug("User decision is NLR, so skipping this item ", 1);
										isLicenseUnknown = false;
										continue;
									}
									else {
										//User decision is either LIC_EXC_REQ or LIC_REQ, check for a record in ems_exptx_itm_ld_lic
										if (BusinessUtil.childRecordExists("ems_exptx_itm_ld_lic", dbrItmLD, aContainer, m_Log)){
											m_Log.logDebug("User has applied either a license or an exception, so skipping this item", 1);
											isLicenseUnknown = false;
											continue;
										}
										else {
											//Lic or lic_exception is not applied, create Rex message
											m_Log.logDebug("LD exists but ld_lic doesn't so will create "+rexMessageId+" mesg ", 1);
											handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
										}
									}
								}
								else {
									m_Log.logDebug("LD exists but user decision is not set, so will create "+rexMessageId+" mesg ", 1);
									//User decision is null create rex message
									handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
								}
							}
							
							if(!(BusinessUtil.isEccnValid(dbrItem, dbrItmCtry, aConnection, m_Log))){
								systemLicenseDecision = "LIC_REQ";
								rexMessageId = 9027;
								handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
								//Create a LIC_REQ ld record and create rex message 
								BusinessUtil.createItemLDRecord(dbrItem, strItmExpCtry, systemLicenseDecision, aContainer, m_Log);

								//Check if the ECCN and sub are in controlled list
							}
						}else{
							//Set the NLR as System License Decision for exporter country if Item is not controlled
							//if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
								
							String systemLicenseDecision = "NLR";
							int rexMessageId = 9016;
					
							//Check if a license decision already exists
							dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strItmExpCtry, aContainer, m_Log);
							
							if (dbrItmLD == null) {
								m_Log.logDebug("Item is not controlled, but[" + strItmExpCtry + "] lic dec doesn't exist for :" + dbrItem.GetKey().toString(), 1);
								//Create a LIC_REQ ld record and create rex message 
								BusinessUtil.createItemLDRecord(dbrItem, strItmExpCtry, systemLicenseDecision, aContainer, m_Log);
								handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
								isLicenseUnknown = false;
							}
							else {
								//Lic decision record exists, so inspect the user decision
								//Update the system decision 
								dbrItmLD.SetColumnValue("sys_lic_reqd_ind", systemLicenseDecision);
								if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
									strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
									m_Log.logDebug("User decision: " + strItmUserDec, 1);
									
									if (strItmUserDec.equals("NLR")) {
										m_Log.logDebug("User decision is NLR, so skipping this item ", 1);
										isLicenseUnknown = false;
										continue;
									}
									else {
										//User decision is either LIC_EXC_REQ or LIC_REQ, check for a record in ems_exptx_itm_ld_lic
										if (BusinessUtil.childRecordExists("ems_exptx_itm_ld_lic", dbrItmLD, aContainer, m_Log)){
											m_Log.logDebug("User has applied either a license or an exception, so skipping this item", 1);
											isLicenseUnknown = false;
											continue;
										}
									}
								}
								else {
									m_Log.logDebug("LD exists but user decision is not set, so will create "+rexMessageId+" mesg ", 1);
									//User decision is null create rex message
									handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
								}
							}
							//}
						}
						
						//Check if the product Eccn sub-eccn is null for country and update System Decision accordingly
						if(dbrItmCtry == null || (isLicenseUnknown && !(BusinessUtil.isECCNRollUpApplicable(dbrItem, aConnection, m_Log)) 
								&& !(BusinessUtil.isProdCtryEccnAvailable(dbrItem, dbrItmCtry, aConnection, m_Log)))){
							String systemLicenseDecision = "UNKNOWN";
							int rexMessageId = 9028;
							m_Log.logDebug("lic dec is UNKNOWN for :" + dbrItem.GetKey().toString(), 1);
							//Create a LIC_REQ ld record and create rex message 
							BusinessUtil.createItemLDRecord(dbrItem, strItmExpCtry, systemLicenseDecision, aContainer, m_Log);

							handleRexMsg(aContainer, dbrItem, rexMessageId, strExptxType, strItmExpCtry, dbrItmCtry, aRuleExecInfo);
						}
						

					}

					
				}else {
					m_Log.logDebug("Custom License validation is NOT enabled for country: " + strItmExpCtry, 2);

					//For orders continue with the next item, for shipments just end the rule since there will be only one exporter
					if (strExptxType.equals("EXPTX_ORDER")) {
						continue;
					}
					else {
						break;
					}
				}                        
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Custom License Validation rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}
	

	/**
	 * Process a single secondary exporter for an item
	 * This method contains the logic previously in the main rule method
	 * 
	 * @param p_dbrItem - the item record
	 * @param p_strSecExpCtry - the secondary exporter country
	 * @param p_contEmsExptx - the transaction container
	 * @param p_eConnection - the database connection
	 * @param p_strExptxType - the transaction type
	 * @param p_RuleExecInfo - the rule execution info
	 * @throws Exception
	 */
	private void processSecondaryExporter(DBRecord p_dbrItem, String p_strSecExpCtry, EntityContainer p_contEmsExptx, EntityConnection p_eConnection, String p_strExptxType, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "processSecondaryExporter()";
		m_Log.logEntry(methodName, 10);

		DBRecord dbrItmLD;
		DBRecord dbrItmCtry;
		String strItmUserDec;

		m_Log.logDebug("Secondary Exporter country is: " + p_strSecExpCtry, 10);
		
		boolean isAtICWLocation = BusinessUtil.isOrderAtICWLocation(p_dbrItem, p_contEmsExptx, m_Log);
		m_Log.logDebug("Order at ICW location: " + isAtICWLocation, 10);
		// if(isAtICWLocation){
		// 	m_Log.logDebug("Order is at ICW location, checking for existing licenses in mot_exptx_itm_ld_lic table", 10);
					
		// 			// Get the transaction key information
		// 			String exptxNum = (String) p_dbrItem.GetColumnValue("exptx_num");
		// 			String exptxType = (String) p_dbrItem.GetColumnValue("exptx_type");
		// 			String subOrg = (String) p_dbrItem.GetColumnValue("sub_org");
		// 			String itemNum = (String) p_dbrItem.GetColumnValue("item_num");
					
		// 			m_Log.logDebug("Looking for mot_exptx_itm_ld_lic records for exptx_num: " + exptxNum + ", exptx_type: " + exptxType + ", item_num: " + itemNum, 10);
					
		// 			// Check for existing records in mot_exptx_itm_ld_lic table using SQL query
		// 			try {
		// 				// Create SQL to find matching records in mot_exptx_itm_ld_lic
		// 				String sqlQuery = "SELECT * FROM mot_exptx_itm_ld_lic WHERE exptx_num = :exptx_num AND exptx_type = :exptx_type AND sub_org = :sub_org AND item_num = :item_num";
						
		// 				// Create a DBRecord with the parameter values
		// 				DBRecord queryParams = new DBRecord("mot_exptx_itm_ld_lic");
		// 				queryParams.SetColumnValue("exptx_num", exptxNum);
		// 				queryParams.SetColumnValue("exptx_type", exptxType);
		// 				queryParams.SetColumnValue("sub_org", subOrg);
		// 				queryParams.SetColumnValue("item_num", itemNum);
						
		// 				// Execute query to get mot license records
		// 				Vector motLicenseRecords = TradeSphere.runSelectSql(sqlQuery, queryParams, p_eConnection);
						
		// 				if (motLicenseRecords != null && motLicenseRecords.size() > 0) {
		// 					m_Log.logDebug("Found " + motLicenseRecords.size() + " license records in mot_exptx_itm_ld_lic for item: " + p_dbrItem.GetKey().toString(), 10);
							
		// 					// Copy each license from mot_exptx_itm_ld_lic to ems_exptx_itm_ld_lic
		// 					for (int licIdx = 0; licIdx < motLicenseRecords.size(); licIdx++) {
		// 						try {
		// 							DBRecord motLicRecord = (DBRecord) motLicenseRecords.elementAt(licIdx);
									
		// 							// Create a new record for ems_exptx_itm_ld_lic table
		// 							DBRecord dbrEmsLicLine = new DBRecord("ems_exptx_itm_ld_lic");
									
		// 							// Copy all relevant fields from MOT record to EMS record
		// 							dbrEmsLicLine.SetColumnValue("exptx_num", motLicRecord.GetColumnValue("exptx_num"));
		// 							dbrEmsLicLine.SetColumnValue("exptx_type", motLicRecord.GetColumnValue("exptx_type"));
		// 							dbrEmsLicLine.SetColumnValue("sub_org", motLicRecord.GetColumnValue("sub_org"));
		// 							dbrEmsLicLine.SetColumnValue("item_num", motLicRecord.GetColumnValue("item_num"));
		// 							dbrEmsLicLine.SetColumnValue("ctry_code", motLicRecord.GetColumnValue("ctry_code"));
									
									
		// 							// Copy license information fields
		// 							dbrEmsLicLine.SetColumnValue("lic_applied", motLicRecord.GetColumnValue("lic_applied"));
		// 							dbrEmsLicLine.SetColumnValue("lic_type", motLicRecord.GetColumnValue("lic_type"));
		// 							dbrEmsLicLine.SetColumnValue("lga_code", motLicRecord.GetColumnValue("lga_code"));
		// 							dbrEmsLicLine.SetColumnValue("lic_category", motLicRecord.GetColumnValue("lic_category"));
		// 							dbrEmsLicLine.SetColumnValue("lic_applied_date", motLicRecord.GetColumnValue("lic_applied_date"));
		// 							dbrEmsLicLine.SetColumnValue("lic_applied_by", motLicRecord.GetColumnValue("lic_applied_by"));
        //                                                                                                                 dbrEmsLicLine.SetColumnValue("lic_pd_id", motLicRecord.GetColumnValue("lic_pd_id"));
									
									
									
		// 							// Check if record already exists to avoid duplicates
		// 							DBRecord dbrFoundEmsLicLine = p_contEmsExptx.FindRecord(dbrEmsLicLine.GetKey());
		// 							if (dbrFoundEmsLicLine == null) {
		// 								p_contEmsExptx.InsertRecord(dbrEmsLicLine);
		// 								m_Log.logDebug("Successfully copied license from mot_exptx_itm_ld_lic to ems_exptx_itm_ld_lic for item: " + p_dbrItem.GetKey().toString(), 5);
		// 							} else {
		// 								m_Log.logDebug("License record already exists in ems_exptx_itm_ld_lic, skipping insert for item: " + p_dbrItem.GetKey().toString(), 5);
		// 							}
									
		// 						} catch (Exception e) {
		// 							m_Log.logDebug("Error copying license from mot_exptx_itm_ld_lic to ems_exptx_itm_ld_lic for item: " + p_dbrItem.GetKey().toString() + " - " + e.getMessage(), 1);
		// 						}
		// 					}
		// 				} else {
		// 					m_Log.logDebug("No existing license records found in mot_exptx_itm_ld_lic for item: " + p_dbrItem.GetKey().toString(), 10);
		// 				}
		// 			} catch (Exception e) {
		// 				m_Log.logDebug("Error querying mot_exptx_itm_ld_lic table for item: " + p_dbrItem.GetKey().toString() + " - " + e.getMessage(), 1);
		// 			}
				
		// }

		// else{
			m_Log.logDebug("Order is NOT at ICW location, so continuing with Secondary Exporter processing", 1);
		


		String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", p_strSecExpCtry);
		if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
			dbrItmCtry = BusinessUtil.getItemCountryRecord(p_dbrItem, p_strSecExpCtry, p_contEmsExptx, m_Log);
		}else{
			dbrItmCtry = BusinessUtil.getItemCountryRecord(p_dbrItem, MotProperties.CTRY_CODE_US, p_contEmsExptx, m_Log);
		}

		//Check custom license validation is enabled for this exporter  
		if (DBCache.elementExistsInCache("MOT_CUSTOM_LICENSE_ENABLED", p_strSecExpCtry)) {
			m_Log.logDebug("Custom License validation is enabled for secondary exporter country: " + p_strSecExpCtry, 2);
			boolean isLicenseUnknown = true;	
									
			if (dbrItmCtry != null) {
			
				if (BusinessUtil.controlledItem(dbrItmCtry, p_strSecExpCtry, p_eConnection, m_Log)) {
					m_Log.logDebug("Item is controlled: " + p_dbrItem.GetKey().toString(), 1);
				
					boolean nlrIfDomesticFlag = false;
					Object oNlrIfDomesticFlag = 
						DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "nlr_if_domestic", p_strSecExpCtry);
					m_Log.logDebug("Object oNlrIfDomesticFlag: " + oNlrIfDomesticFlag.toString(), 10);
					if (oNlrIfDomesticFlag!= null && oNlrIfDomesticFlag.toString().equalsIgnoreCase("Y")) {
						nlrIfDomesticFlag = true;
					}
					m_Log.logDebug("nlrIfDomesticFlag value: " + nlrIfDomesticFlag, 10);
					String strItmUltConsigneeCtry = BusinessUtil.getUltimateConsigneeCtry(p_dbrItem, p_contEmsExptx, m_Log);
					m_Log.logDebug("strItmUltConsigneeCtry value: " + strItmUltConsigneeCtry, 10);
					String systemLicenseDecision = "LIC_REQ";
					int rexMessageId = 9011;
					if(p_strSecExpCtry.equals(strItmUltConsigneeCtry) && nlrIfDomesticFlag){
						systemLicenseDecision = "NLR";
						rexMessageId = 9016;
					}
				    m_Log.logDebug("Item level secondary exporter: " + p_strSecExpCtry + " and the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
	            	m_Log.logDebug("Checking: " + (p_strSecExpCtry.equals(strItmUltConsigneeCtry) + " and checking this too: " + (!p_strSecExpCtry.equals(strItmUltConsigneeCtry))), 10);
						
	            	if(!p_strSecExpCtry.equals(strItmUltConsigneeCtry)){
	                	m_Log.logDebug("Item level secondary exporter does not match the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
						systemLicenseDecision = "LIC_REQ";
						rexMessageId = 9011;
					}

					// Check if a license decision already exists
					dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(p_dbrItem, p_strSecExpCtry, p_contEmsExptx,
							m_Log);

					if (dbrItmLD == null) {
						m_Log.logDebug("Item is controlled, but[" + p_strSecExpCtry
								+ "] lic dec doesn't exist for :" + p_dbrItem.GetKey().toString(), 1);
						// Create a LIC_REQ ld record and create rex message
						BusinessUtil.createItemLDRecord(p_dbrItem, p_strSecExpCtry, systemLicenseDecision,
								p_contEmsExptx, m_Log);
						handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry, dbrItmCtry,
								p_RuleExecInfo);
						if (systemLicenseDecision.equals("NLR")) {
							isLicenseUnknown = false;
						}
					} else {
						// Lic decision record exists, so inspect the user decision
						// Update the system decision
						dbrItmLD.SetColumnValue("sys_lic_reqd_ind", systemLicenseDecision);
						if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
							strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
							m_Log.logDebug("User decision: " + strItmUserDec, 1);

							if (strItmUserDec.equals("NLR")) {
								m_Log.logDebug("User decision is NLR, so skipping this secondary exporter ", 1);
								isLicenseUnknown = false;
								return;
							} else {
								// User decision is either LIC_EXC_REQ or LIC_REQ, check for a record in
								// ems_exptx_itm_ld_lic
								if (BusinessUtil.childRecordExists("ems_exptx_itm_ld_lic", dbrItmLD,
										p_contEmsExptx, m_Log)) {
									m_Log.logDebug(
											"User has applied either a license or an exception, so skipping this secondary exporter",
											1);
									isLicenseUnknown = false;
									return;
								} else {
									// Lic or lic_exception is not applied, create Rex message
									m_Log.logDebug("LD exists but ld_lic doesn't so will create "
											+ rexMessageId + " mesg ", 1);
									handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry,
											dbrItmCtry, p_RuleExecInfo);
								}
							}
						} else {
							m_Log.logDebug("LD exists but user decision is not set, so will create "
									+ rexMessageId + " mesg ", 1);
							// User decision is null create rex message
							handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry, dbrItmCtry,
									p_RuleExecInfo);
						}
					}

					if (!(BusinessUtil.isEccnValid(p_dbrItem, dbrItmCtry, p_eConnection, m_Log))) {
						systemLicenseDecision = "LIC_REQ";
						rexMessageId = 9027;
						handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry, dbrItmCtry,
								p_RuleExecInfo);
						// Create a LIC_REQ ld record and create rex message
						BusinessUtil.createItemLDRecord(p_dbrItem, p_strSecExpCtry, systemLicenseDecision,
								p_contEmsExptx, m_Log);

						// Check if the ECCN and sub are in controlled list
					}
				} else {
					// Set the NLR as System License Decision for exporter country if Item is not
					// controlled
					String systemLicenseDecision = "NLR";
					int rexMessageId = 9016;
					String strItmUltConsigneeCtry = BusinessUtil.getUltimateConsigneeCtry(p_dbrItem, p_contEmsExptx, m_Log);
					m_Log.logDebug("Item level secondary exporter: " + p_strSecExpCtry + " and the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
	            	m_Log.logDebug("In else block as the item is uncontrolled. Checking: " + (p_strSecExpCtry.equals(strItmUltConsigneeCtry) + " and checking this too: " + (!p_strSecExpCtry.equals(strItmUltConsigneeCtry))), 10);
						
	            	if(!p_strSecExpCtry.equals(strItmUltConsigneeCtry)){
	                	m_Log.logDebug("Item is uncontrolled and the Item level secondary exporter does not match the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
						systemLicenseDecision = "NLR";
						rexMessageId = 9016;
					}

					// Check if a license decision already exists
					dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(p_dbrItem, p_strSecExpCtry, p_contEmsExptx,
							m_Log);

					if (dbrItmLD == null) {
						m_Log.logDebug("Item is not controlled, but[" + p_strSecExpCtry
								+ "] lic dec doesn't exist for :" + p_dbrItem.GetKey().toString(), 1);
						// Create a LIC_REQ ld record and create rex message
						BusinessUtil.createItemLDRecord(p_dbrItem, p_strSecExpCtry, systemLicenseDecision,
								p_contEmsExptx, m_Log);
						handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry, dbrItmCtry,
								p_RuleExecInfo);
						isLicenseUnknown = false;
					} else {
						// Lic decision record exists, so inspect the user decision
						// Update the system decision
						dbrItmLD.SetColumnValue("sys_lic_reqd_ind", systemLicenseDecision);
						if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
							strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
							m_Log.logDebug("User decision: " + strItmUserDec, 1);

							if (strItmUserDec.equals("NLR")) {
								m_Log.logDebug("User decision is NLR, so skipping this secondary exporter ", 1);
								isLicenseUnknown = false;
								return;
							} else {
								// User decision is either LIC_EXC_REQ or LIC_REQ, check for a record in
								// ems_exptx_itm_ld_lic
								if (BusinessUtil.childRecordExists("ems_exptx_itm_ld_lic", dbrItmLD,
										p_contEmsExptx, m_Log)) {
									m_Log.logDebug(
											"User has applied either a license or an exception, so skipping this secondary exporter",
											1);
									isLicenseUnknown = false;
									return;
								}
							}
						} else {
							m_Log.logDebug("LD exists but user decision is not set, so will create "
									+ rexMessageId + " mesg ", 1);
							// User decision is null create rex message
							handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry, dbrItmCtry,
									p_RuleExecInfo);
						}
					}
				}

				// Check if the product Eccn sub-eccn is null for country and update System
				// Decision accordingly
				if (dbrItmCtry == null || (isLicenseUnknown
						&& !(BusinessUtil.isECCNRollUpApplicable(p_dbrItem, p_eConnection, m_Log))
						&& !(BusinessUtil.isProdCtryEccnAvailable(p_dbrItem, dbrItmCtry, p_eConnection,
								m_Log)))) {
					String systemLicenseDecision = "UNKNOWN";
					int rexMessageId = 9028;
					m_Log.logDebug("lic dec is UNKNOWN for :" + p_dbrItem.GetKey().toString(), 1);
					// Create a LIC_REQ ld record and create rex message
					BusinessUtil.createItemLDRecord(p_dbrItem, p_strSecExpCtry, systemLicenseDecision,
							p_contEmsExptx, m_Log);

					handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strSecExpCtry, dbrItmCtry,
							p_RuleExecInfo);
				}
			}
		} else {
			m_Log.logDebug("Custom License validation is NOT enabled for secondary exporter country: " + p_strSecExpCtry, 2);

			// For orders continue with the next item, for shipments just end the rule since
			// there will be only one exporter
			if (p_strExptxType.equals("EXPTX_ORDER")) {
				return;
			}
		}
		// copyLicLineToMotCustomCountry(p_contEmsExptx, p_dbrItem, p_strSecExpCtry, p_RuleExecInfo);
		
		// }
		m_Log.logExit(methodName, 10);
	}

	/**
	 * Process a single ICW partner for an item
	 * This method contains similar logic to processSecondaryExporter but for ICW partners
	 * 
	 * @param p_dbrItem - the item record
	 * @param p_strICWCtry - the ICW partner country
	 * @param p_contEmsExptx - the transaction container
	 * @param p_eConnection - the database connection
	 * @param p_strExptxType - the transaction type
	 * @param p_RuleExecInfo - the rule execution info
	 * @throws Exception
	 */
	private void processICWPartner(DBRecord p_dbrItem, String p_strICWCtry, EntityContainer p_contEmsExptx, EntityConnection p_eConnection, String p_strExptxType, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "processICWPartner()";
		m_Log.logEntry(methodName, 10);

		DBRecord dbrItmLD;
		DBRecord dbrItmCtry;
		String strItmUserDec;

		m_Log.logDebug("ICW Partner country is: " + p_strICWCtry, 10);

		String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", p_strICWCtry);
		if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
			dbrItmCtry = BusinessUtil.getItemCountryRecord(p_dbrItem, p_strICWCtry, p_contEmsExptx, m_Log);
		}else{
			dbrItmCtry = BusinessUtil.getItemCountryRecord(p_dbrItem, MotProperties.CTRY_CODE_US, p_contEmsExptx, m_Log);
		}

		//Check custom license validation is enabled for this ICW partner  
		if (DBCache.elementExistsInCache("MOT_CUSTOM_LICENSE_ENABLED", p_strICWCtry)) {
			m_Log.logDebug("Custom License validation is enabled for ICW partner country: " + p_strICWCtry, 2);
			boolean isLicenseUnknown = true;	
									
			if (dbrItmCtry != null) {
			
				if (BusinessUtil.controlledItem(dbrItmCtry, p_strICWCtry, p_eConnection, m_Log)) {
					m_Log.logDebug("Item is controlled: " + p_dbrItem.GetKey().toString(), 1);
				
					boolean nlrIfDomesticFlag = false;
					Object oNlrIfDomesticFlag = 
						DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "nlr_if_domestic", p_strICWCtry);
					m_Log.logDebug("Object oNlrIfDomesticFlag: " + oNlrIfDomesticFlag.toString(), 10);
					if (oNlrIfDomesticFlag!= null && oNlrIfDomesticFlag.toString().equalsIgnoreCase("Y")) {
						nlrIfDomesticFlag = true;
					}
					m_Log.logDebug("nlrIfDomesticFlag value: " + nlrIfDomesticFlag, 10);
					String strItmUltConsigneeCtry = BusinessUtil.getUltimateConsigneeCtry(p_dbrItem, p_contEmsExptx, m_Log);
					m_Log.logDebug("strItmUltConsigneeCtry value: " + strItmUltConsigneeCtry, 10);
					String systemLicenseDecision = "LIC_REQ";
					int rexMessageId = 9011;
					if(p_strICWCtry.equals(strItmUltConsigneeCtry) && nlrIfDomesticFlag){
						systemLicenseDecision = "NLR";
						rexMessageId = 9016;
					}
				    m_Log.logDebug("Item level ICW partner: " + p_strICWCtry + " and the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
	            	m_Log.logDebug("Checking: " + (p_strICWCtry.equals(strItmUltConsigneeCtry) + " and checking this too: " + (!p_strICWCtry.equals(strItmUltConsigneeCtry))), 10);
						
	            	if(!p_strICWCtry.equals(strItmUltConsigneeCtry)){
	                	m_Log.logDebug("Item level ICW partner does not match the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
						systemLicenseDecision = "LIC_REQ";
						rexMessageId = 9011;
					}

					// Check if a license decision already exists
					dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(p_dbrItem, p_strICWCtry, p_contEmsExptx,
							m_Log);

					if (dbrItmLD == null) {
						m_Log.logDebug("Item is controlled, but[" + p_strICWCtry
								+ "] lic dec doesn't exist for :" + p_dbrItem.GetKey().toString(), 1);
						// Create a LIC_REQ ld record and create rex message
						BusinessUtil.createItemLDRecord(p_dbrItem, p_strICWCtry, systemLicenseDecision,
								p_contEmsExptx, m_Log);
						handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry, dbrItmCtry,
								p_RuleExecInfo);
						if (systemLicenseDecision.equals("NLR")) {
							isLicenseUnknown = false;
						}
					} else {
						// Lic decision record exists, so inspect the user decision
						// Update the system decision
						dbrItmLD.SetColumnValue("sys_lic_reqd_ind", systemLicenseDecision);
						if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
							strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
							m_Log.logDebug("User decision: " + strItmUserDec, 1);

							if (strItmUserDec.equals("NLR")) {
								m_Log.logDebug("User decision is NLR, so skipping this ICW partner ", 1);
								isLicenseUnknown = false;
								return;
							} else {
								// User decision is either LIC_EXC_REQ or LIC_REQ, check for a record in
								// ems_exptx_itm_ld_lic
								if (BusinessUtil.childRecordExists("ems_exptx_itm_ld_lic", dbrItmLD,
										p_contEmsExptx, m_Log)) {
									m_Log.logDebug(
											"User has applied either a license or an exception, so skipping this ICW partner",
											1);
									isLicenseUnknown = false;
									return;
								} else {
									// Lic or lic_exception is not applied, create Rex message
									m_Log.logDebug("LD exists but ld_lic doesn't so will create "
											+ rexMessageId + " mesg ", 1);
									handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry,
											dbrItmCtry, p_RuleExecInfo);
								}
							}
						} else {
							m_Log.logDebug("LD exists but user decision is not set, so will create "
									+ rexMessageId + " mesg ", 1);
							// User decision is null create rex message
							handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry, dbrItmCtry,
									p_RuleExecInfo);
						}
					}

					if (!(BusinessUtil.isEccnValid(p_dbrItem, dbrItmCtry, p_eConnection, m_Log))) {
						systemLicenseDecision = "LIC_REQ";
						rexMessageId = 9027;
						handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry, dbrItmCtry,
								p_RuleExecInfo);
						// Create a LIC_REQ ld record and create rex message
						BusinessUtil.createItemLDRecord(p_dbrItem, p_strICWCtry, systemLicenseDecision,
								p_contEmsExptx, m_Log);

						// Check if the ECCN and sub are in controlled list
					}
				} else {
					// Set the NLR as System License Decision for ICW country if Item is not
					// controlled
					String systemLicenseDecision = "NLR";
					int rexMessageId = 9016;
					String strItmUltConsigneeCtry = BusinessUtil.getUltimateConsigneeCtry(p_dbrItem, p_contEmsExptx, m_Log);
					m_Log.logDebug("Item level ICW partner: " + p_strICWCtry + " and the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
	            	m_Log.logDebug("In else block as the item is uncontrolled. Checking: " + (p_strICWCtry.equals(strItmUltConsigneeCtry) + " and checking this too: " + (!p_strICWCtry.equals(strItmUltConsigneeCtry))), 10);
						
	            	if(!p_strICWCtry.equals(strItmUltConsigneeCtry)){
	                	m_Log.logDebug("Item is uncontrolled and the Item level ICW partner does not match the item ultimate consignee country: " + strItmUltConsigneeCtry, 10);
						systemLicenseDecision = "NLR";
						rexMessageId = 9016;
					}

					// Check if a license decision already exists
					dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(p_dbrItem, p_strICWCtry, p_contEmsExptx,
							m_Log);

					if (dbrItmLD == null) {
						m_Log.logDebug("Item is not controlled, but[" + p_strICWCtry
								+ "] lic dec doesn't exist for :" + p_dbrItem.GetKey().toString(), 1);
						// Create a LIC_REQ ld record and create rex message
						BusinessUtil.createItemLDRecord(p_dbrItem, p_strICWCtry, systemLicenseDecision,
								p_contEmsExptx, m_Log);
						handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry, dbrItmCtry,
								p_RuleExecInfo);
						isLicenseUnknown = false;
					} else {
						// Lic decision record exists, so inspect the user decision
						// Update the system decision
						dbrItmLD.SetColumnValue("sys_lic_reqd_ind", systemLicenseDecision);
						if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
							strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
							m_Log.logDebug("User decision: " + strItmUserDec, 1);

							if (strItmUserDec.equals("NLR")) {
								m_Log.logDebug("User decision is NLR, so skipping this ICW partner ", 1);
								isLicenseUnknown = false;
								return;
							} else {
								// User decision is either LIC_EXC_REQ or LIC_REQ, check for a record in
								// ems_exptx_itm_ld_lic
								if (BusinessUtil.childRecordExists("ems_exptx_itm_ld_lic", dbrItmLD,
										p_contEmsExptx, m_Log)) {
									m_Log.logDebug(
											"User has applied either a license or an exception, so skipping this ICW partner",
											1);
									isLicenseUnknown = false;
									return;
								}
							}
						} else {
							m_Log.logDebug("LD exists but user decision is not set, so will create "
									+ rexMessageId + " mesg ", 1);
							// User decision is null create rex message
							handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry, dbrItmCtry,
									p_RuleExecInfo);
						}
					}
				}

				// Check if the product Eccn sub-eccn is null for country and update System
				// Decision accordingly
				if (dbrItmCtry == null || (isLicenseUnknown
						&& !(BusinessUtil.isECCNRollUpApplicable(p_dbrItem, p_eConnection, m_Log))
						&& !(BusinessUtil.isProdCtryEccnAvailable(p_dbrItem, dbrItmCtry, p_eConnection,
								m_Log)))) {
					String systemLicenseDecision = "UNKNOWN";
					int rexMessageId = 9028;
					m_Log.logDebug("lic dec is UNKNOWN for :" + p_dbrItem.GetKey().toString(), 1);
					// Create a LIC_REQ ld record and create rex message
					BusinessUtil.createItemLDRecord(p_dbrItem, p_strICWCtry, systemLicenseDecision,
							p_contEmsExptx, m_Log);

					handleRexMsg(p_contEmsExptx, p_dbrItem, rexMessageId, p_strExptxType, p_strICWCtry, dbrItmCtry,
							p_RuleExecInfo);
				}
			}
		} else {
			m_Log.logDebug("Custom License validation is NOT enabled for ICW partner country: " + p_strICWCtry, 2);

			// For orders continue with the next item, for shipments just end the rule since
			// there will be only one exporter
			if (p_strExptxType.equals("EXPTX_ORDER")) {
				return;
			}
		}
	
		m_Log.logExit(methodName, 10);
	}

	private void copyLicLineToMotCustomCountry(EntityContainer p_aContainer, DBRecord p_dbrItm, String p_dbrItmCtry, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "copyLicLineToMotCustomCountry()";
		m_Log.logEntry(methodName, 1);

		// Implementation for copying license line to MOT
		Vector<DBRecord> ldLicRecords = new Vector<>();
		String strItmExpCtry = BusinessUtil.getExporterCtry(p_dbrItm, p_aContainer, m_Log);
		DBRecord ldPrimary = BusinessUtil.getItemCountryLicDecRecord(p_dbrItm, strItmExpCtry, p_aContainer, m_Log);
		DBRecord ldSecondary = BusinessUtil.getItemCountryLicDecRecord(p_dbrItm, p_dbrItmCtry, p_aContainer, m_Log);

					if (ldPrimary != null) {
						Vector<DBRecord> primaryLicLines = BusinessUtil.getChildRecords("ems_exptx_itm_ld_lic", ldPrimary, p_aContainer, m_Log);
						ldLicRecords.addAll(primaryLicLines);
					}
					if (ldSecondary != null) {
						Vector<DBRecord> secondaryLicLines = BusinessUtil.getChildRecords("ems_exptx_itm_ld_lic", ldSecondary, p_aContainer, m_Log);
						ldLicRecords.addAll(secondaryLicLines);
					}

					for (DBRecord ldLicRecord : ldLicRecords) {
						// Copy each license line to mot_exptx_itm_ld_lic table
						BusinessUtil.copyLicLineToMot(ldLicRecord, p_aContainer, m_Log);
						m_Log.logDebug("Copied license line from ems_exptx_itm_ld_lic to mot_exptx_itm_ld_lic for item: " + p_dbrItm.GetKey().toString(), 10);
					}

		m_Log.logExit(methodName, 1);
	}

	private void handleRexMsg(EntityContainer p_aContainer, DBRecord p_dbrItm, int p_rexMessageId, String p_strExptxType, String p_strExpCtry, DBRecord p_dbrItmCtry, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "handleRexMsg()";
		m_Log.logEntry(methodName, 1);

		String[] aMsgParams;
		String strECCN = "";
		String strSubECCN = "";	
		String strItmUltConsigneeCtry = BusinessUtil.getUltimateConsigneeCtry(p_dbrItm, p_aContainer, m_Log);

		if (p_dbrItmCtry != null && p_dbrItmCtry.GetColumnValue("eccn_num") != null) {
			strECCN = (String) p_dbrItmCtry.GetColumnValue("eccn_num");
		}
		
		if (p_dbrItmCtry != null && p_dbrItmCtry.GetColumnValue("sub_eccn_num") != null) {
			strSubECCN = (String) p_dbrItmCtry.GetColumnValue("sub_eccn_num");
		}

		aMsgParams = new String[6];
		aMsgParams[0] = (String) p_dbrItm.GetColumnValue("item_num");
		aMsgParams[1] = (String) p_dbrItm.GetColumnValue("prod_id");
		
		if(p_rexMessageId == 9011 || p_rexMessageId == 9027 ){
			aMsgParams[2] = p_strExpCtry;
			aMsgParams[3] = strECCN;
			aMsgParams[4] = strSubECCN;
			aMsgParams[5] = strItmUltConsigneeCtry;
		}
		
		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID(p_strExptxType), p_rexMessageId, p_dbrItm.GetKey(), aMsgParams);
		
		m_Log.logDebug("Creating "+p_rexMessageId+" for item: " + p_dbrItm.GetKey().toString(), 15);

		m_Log.logExit(methodName, 1);

	}

	
} 

