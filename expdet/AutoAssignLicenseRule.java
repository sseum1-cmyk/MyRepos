package com.mot.ts.expdet;

import java.util.Arrays;
import java.util.Date;
import java.util.Vector;

import vastera.complianceengine.ComplianceEngineInvocationParameters;
import vastera.complianceengine.ComplianceEngineInvocationResults;
import vastera.complianceengine.ComponentInvocationResultSet;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.DBRecordKey;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityContainer;
import vastera.exportcompliance.ECUtils;
import vastera.exportcompliance.license.*;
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

/**
 * <pre>	
 *  This rule will try and auto assign a license for LIC_REQ items. For a license to be auto assigned
 *  the following conditions should be met:
 *  	1. License country should match item export country
 *  	2. License ultimate consignee country should match the item ultimate consignee country
 *   	3. Item product should be one of products within the license
 *  
 *  <b>Log group:</b> <Mot_auto_license_assign_rule, mot_alar> <b>Log level:</b> 1-100
 *	   Runs under: Extension Engine
 *     Log File: ExtensionEngine_<date_time_stamp>.log
 *  
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    khw743      02/01/2012   Initial creation
 *	  dvq634      17/02/2022   Q2OE-1011 DE2 Domestic Order License 
 * <pre>
 * 
 */

public class AutoAssignLicenseRule extends GenericRule {

	private static String m_ClassName = AutoAssignLicenseRule.class.getName();

	private static LogUtil m_Log;
	
	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.AUTO_LIC_ASSIGN_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public AutoAssignLicenseRule() throws Exception {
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
		DBRecord dbrItmLD = null;
		DBRecord dbrItemLDLic;
		DBRecord dbrMatchLic;
		DBRecord dbrConfig = null;
		
		String strItmExpCtry;
		String strItmUserDec;
		String strExptxType;
		String strSystemDec = "";
		String strLicValRuleName;
		
		Vector vItemList;
		Vector vLicenseList;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", "Auto assign license rule");

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");
            
            // obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			m_Log.logDebug("Processing auto assign license rule for Record :" + dbrExptx.GetKey().toString(),1);
					
			//Check if license was previously auto applied and remove 
			undoPreviousAutoAppliedLic(aContainer);
			
			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");
			
			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);
						
			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				//Get item exporter country
				DBRecord strItmExpPartner = BusinessUtil.getItemPartner(MotProperties.PARTNER_TYPE_PTNR_EXPORTER,dbrItem, aContainer, m_Log);
				String strItmPtnrId = (String) strItmExpPartner.GetColumnValueConvertNull("ptnr_id");
				strItmExpCtry = BusinessUtil.getExporterCtry(dbrItem, aContainer, m_Log);
                if(strItmExpCtry == null){
					//aRuleExecInfo
					BusinessUtil.handleRexMsg(aSetId, 9025, dbrItem, aRuleExecInfo,  aContainer, m_Log);
					continue;
				}
				
                                                     //Phase1
				DBRecord strItmSecExpPartner = BusinessUtil.getItemPartner(MotProperties.PARTNER_TYPE_PTNR_SECONDARY_EXPORTER, dbrItem, aContainer, m_Log);
				String strItmSecExpPtnrId = null;
				String strItmSecExpCtry = null;
                                                     if (strItmSecExpPartner != null) {
                                                            strItmSecExpPtnrId = (String) strItmSecExpPartner.GetColumnValueConvertNull("ptnr_id");
                                                            strItmSecExpCtry = BusinessUtil.getSecondaryExporterCtry(dbrItem, aContainer, m_Log);                                                        
                                                      }
    
				//Process the Secondary Exporter country for Auto Assign license validation
				if(strItmSecExpCtry != null){
					m_Log.logDebug("Secondary Exporter country: " + strItmSecExpCtry, 10);
					processSecondaryExporter(dbrItem, strItmSecExpCtry, aContainer, aConnection, strExptxType, aRuleExecInfo);
				}
				//End Phase1

				//Phase2-ICW
				String strItmICWCtry = BusinessUtil.getICWCtry(dbrItem, aContainer, m_Log);
				String strItmSecExpPtnr = BusinessUtil.getSecondaryExporterPtnr(dbrItem, aContainer, m_Log);
				String strItmICWPtnr = BusinessUtil.getICWPtnr(dbrItem, aContainer, m_Log);

				//Checking if the Secondary Exporter country and ICW country are the same or not
				boolean isICWExporter = false;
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
					//Process the ICW Partner country for Auto Assign license validation
					processICWPartner(dbrItem, strItmICWCtry, aContainer, aConnection, strExptxType, aRuleExecInfo);
				}
				//End Phase2

				//Get the license decision record for export ctry
				dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strItmExpCtry, aContainer, m_Log);
				
				//Get the system decision
				if (dbrItmLD != null && dbrItmLD.GetColumnValue("sys_lic_reqd_ind") != null) {
					strSystemDec = (String) dbrItmLD.GetColumnValue("sys_lic_reqd_ind");
					if (!strSystemDec.equals("LIC_REQ")) {
						m_Log.logDebug("System decision: " + strSystemDec + ", so skipping this item. System decision must be LIC_REQ"  , 1);
						continue;
					}
				}
				else {
					m_Log.logDebug("System decision is not populated so skipping this. System decision must be LIC_REQ"  , 1);
					continue;
				}
				
				//Check if a user decision already exists
				if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
					strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
					m_Log.logDebug("User decision: " + strItmUserDec + " exists, so skipping this item"  , 2);
					continue;
				}
				
				m_Log.logDebug("Proceeding further since sys dec is LIC_REQ and user dec is null: " + dbrItmLD.GetKey().toString()  , 10);
				boolean isDomesticAutoLicense = false;
				 m_Log.logDebug("Does Domestic Order cache exist: " + DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strItmExpCtry), 20);
				if (DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strItmExpCtry)) {
					isDomesticAutoLicense = true;	
					m_Log.logDebug("Domestic License Assignment is enabled for country: " + strItmExpCtry, 20);

					//Validate client type config
					dbrConfig = DBCache.getCacheElement("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strItmExpCtry);
					m_Log.logDebug("dbrConfig " + dbrConfig, 20);
					m_Log.logDebug("dbrConfig " + dbrConfig.GetColumnValue("description"), 20);
					m_Log.logDebug("dbrConfig " + dbrConfig.GetColumnValue("user_varchar_2"), 20);
					m_Log.logDebug("dbrConfig " + dbrConfig.GetColumnValue("user_varchar_3"), 20);
					
					checkConfig(dbrConfig, strItmExpCtry);
					
					strLicValRuleName = (String) dbrConfig.GetColumnValue("description");
					String[] validPartnerIds = ((String) dbrConfig.GetColumnValue("user_varchar_2")).split(",");
					String[] rexMsgIds= ((String) dbrConfig.GetColumnValue("user_varchar_3")).split(",");
					m_Log.logDebug("Domestic License Assignment is valid for Partner Ids: " + Arrays.toString(validPartnerIds), 20);
					if(Arrays.asList(validPartnerIds).contains(strItmPtnrId)){
						m_Log.logDebug("Match found for Item Partner "+strItmPtnrId+" in list of Partner Ids: " + Arrays.toString(validPartnerIds), 20);
						// Get Matching method
						String strMatchingMethod = (String) dbrConfig.GetColumnValueConvertNull("user_varchar_1");
						m_Log.logDebug("Domestic License Assignment - Matching Method: " + strMatchingMethod, 5);
						vLicenseList = BusinessUtil.getMatchingLicense(strMatchingMethod, dbrExptx, dbrItem, dbrItmLD, aContainer, aConnection, m_Log);
						
						if (vLicenseList == null || vLicenseList.size() == 0) {
							m_Log.logDebug("No matching license found for item: " + dbrItem.GetKey().toString(), 5);
							
							handleMsg(9012, dbrItem, strExptxType, strItmExpCtry, null, aRuleExecInfo, aContainer);
							continue;
						}
						
						if (vLicenseList.size() > 1) {
							m_Log.logDebug("Multiple matching licenses found for item: " + dbrItem.GetKey().toString(), 5);
							
							handleMsg(9013, dbrItem, strExptxType, strItmExpCtry, null, aRuleExecInfo, aContainer);
							continue;
						}
						
						//Only one license found, create ld_lic record
						//Set user decision to LIC_REQ
						dbrItmLD.SetColumnValue("user_lic_reqd_ind", "LIC_REQ");
						
						dbrMatchLic = (DBRecord) vLicenseList.elementAt(0);
						m_Log.logDebug("Found this license: " + dbrMatchLic.toString(), 5);
						String missingKey = validateLicenseKeyFields(dbrMatchLic);
						if(missingKey!=null && !missingKey.equals("")){
							handleMsg(9017, dbrItem, strExptxType, strItmExpCtry, missingKey, aRuleExecInfo, aContainer);
							continue;
						}
						dbrItemLDLic = new DBRecord("ems_exptx_itm_ld_lic");
						dbrItemLDLic.SetColumnValues(dbrItmLD.GetKey(), false, true);
						dbrItemLDLic.SetColumnValue("lga_code", dbrMatchLic.GetColumnValue("lga_code"));
						dbrItemLDLic.SetColumnValue("lic_category", dbrMatchLic.GetColumnValue("lic_category"));
						dbrItemLDLic.SetColumnValue("lic_applied", dbrMatchLic.GetColumnValue("lga_lic_num"));
						dbrItemLDLic.SetColumnValue("sys_varchar_2", dbrMatchLic.GetColumnValue("lic_num"));
						dbrItemLDLic.SetColumnValue("lic_type", dbrMatchLic.GetColumnValue("lic_type"));
						dbrItemLDLic.SetColumnValue("lic_applied_date", new Date(System.currentTimeMillis()));
						if("DOMESTIC_ORDER".equals(strMatchingMethod)){
							dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_ASSIGN_DOMESTIC_LIC_RULE");
						}
						dbrItemLDLic.SetColumnValue("lic_pd_id", dbrMatchLic.GetColumnValue("lic_pd_id"));
						
						if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
							DBRecord dbrFndItemLdLic = aContainer.FindRecord(dbrItemLDLic.GetKey());
							if(dbrFndItemLdLic==null){
								aContainer.InsertRecord(dbrItemLDLic);
							}
						}
						
						for(int j=0;j<rexMsgIds.length;j++){
							//Delete the rex message created by the corresponding License Validation Rule
							removeRexMsgRecord(aContainer, dbrItem, Integer.parseInt(rexMsgIds[j]));
						
							//Pass corresponding license validation rule if a license was applied to all LIC_REQ items and no more rex mesgs exists
							if (!BusinessUtil.rexMessageExists(Integer.parseInt(rexMsgIds[j]), aContainer, m_Log)) {
								m_Log.logDebug("Domestic License assignment rule will PASS the [" + strLicValRuleName + "]", 2);
								BusinessUtil.setRuleToPass(strLicValRuleName, aContainer, m_Log);
							}
						}
					}
					 else{
						isDomesticAutoLicense = false;
						m_Log.logDebug("Domestic License Assignment is not enabled for exporter: " + strItmPtnrId, 20);
						m_Log.logDebug("Proceeding further", 20);
					}
				}						
				if (!isDomesticAutoLicense && DBCache.elementExistsInCache("MOT_AUTO_LICENSE_ENABLED", strItmExpCtry)) {				
					m_Log.logDebug("Auto License Assignment is enabled for country: " + strItmExpCtry, 20);
					//Validate client type config
					dbrConfig = DBCache.getCacheElement("MOT_AUTO_LICENSE_ENABLED", strItmExpCtry);
					checkConfig(dbrConfig, strItmExpCtry);
					
					strLicValRuleName = (String) dbrConfig.GetColumnValue("description");
					String[] validPartnerIds = ((String) dbrConfig.GetColumnValue("user_varchar_2")).split(",");
					String[] rexMsgIds= ((String) dbrConfig.GetColumnValue("user_varchar_3")).split(",");
					m_Log.logDebug("Auto License Assignment is valid for Partner Ids: " + Arrays.toString(validPartnerIds), 20);
					if(Arrays.asList(validPartnerIds).contains(strItmPtnrId)){
						m_Log.logDebug("Match found for Item Partner "+strItmPtnrId+" in list of Partner Ids: " + Arrays.toString(validPartnerIds), 20);
						// Get Matching method
						String strMatchingMethod = (String) dbrConfig.GetColumnValueConvertNull("user_varchar_1");
						m_Log.logDebug("Auto License Assignment - Matching Method: " + strMatchingMethod, 5);
						vLicenseList = BusinessUtil.getMatchingLicense(strMatchingMethod, dbrExptx, dbrItem, dbrItmLD, aContainer, aConnection, m_Log);
						
						if (vLicenseList == null || vLicenseList.size() == 0) {
							m_Log.logDebug("No matching license found for item: " + dbrItem.GetKey().toString(), 5);
							
							handleMsg(9012, dbrItem, strExptxType, strItmExpCtry, null, aRuleExecInfo, aContainer);
							continue;
						}
						
						if (vLicenseList.size() > 1) {
							m_Log.logDebug("Multiple matching licenses found for item: " + dbrItem.GetKey().toString(), 5);
							
							handleMsg(9013, dbrItem, strExptxType, strItmExpCtry, null, aRuleExecInfo, aContainer);
							continue;
						}
						
						//Only one license found, create ld_lic record
						//Set user decision to LIC_REQ
						dbrItmLD.SetColumnValue("user_lic_reqd_ind", "LIC_REQ");
						
						dbrMatchLic = (DBRecord) vLicenseList.elementAt(0);
						m_Log.logDebug("Found this license: " + dbrMatchLic.toString(), 5);
						String missingKey = validateLicenseKeyFields(dbrMatchLic);
						if(missingKey!=null && !missingKey.equals("")){
							handleMsg(9017, dbrItem, strExptxType, strItmExpCtry, missingKey, aRuleExecInfo, aContainer);
							continue;
						}
						dbrItemLDLic = new DBRecord("ems_exptx_itm_ld_lic");
						dbrItemLDLic.SetColumnValues(dbrItmLD.GetKey(), false, true);
						dbrItemLDLic.SetColumnValue("lga_code", dbrMatchLic.GetColumnValue("lga_code"));
						dbrItemLDLic.SetColumnValue("lic_category", dbrMatchLic.GetColumnValue("lic_category"));
						dbrItemLDLic.SetColumnValue("lic_applied", dbrMatchLic.GetColumnValue("lga_lic_num"));
						dbrItemLDLic.SetColumnValue("sys_varchar_2", dbrMatchLic.GetColumnValue("lic_num"));
						dbrItemLDLic.SetColumnValue("lic_type", dbrMatchLic.GetColumnValue("lic_type"));
						dbrItemLDLic.SetColumnValue("lic_applied_date", new Date(System.currentTimeMillis()));
						if("EU_REPAIR_ORDER".equals(strMatchingMethod)){
							dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_RELEASED_EU_REPAIR");
						}else{
							dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_ASSIGN_LIC_RULE");
						}
						dbrItemLDLic.SetColumnValue("lic_pd_id", dbrMatchLic.GetColumnValue("lic_pd_id"));
						
						if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
							DBRecord dbrFndItemLdLic = aContainer.FindRecord(dbrItemLDLic.GetKey());
							if(dbrFndItemLdLic==null){
								aContainer.InsertRecord(dbrItemLDLic);
							}
						}
						
						for(int j=0;j<rexMsgIds.length;j++){
							//Delete the rex message created by the corresponding License Validation Rule
							removeRexMsgRecord(aContainer, dbrItem, Integer.parseInt(rexMsgIds[j]));
						
							//Pass corresponding license validation rule if a license was applied to all LIC_REQ items and no more rex mesgs exists
							if (!BusinessUtil.rexMessageExists(Integer.parseInt(rexMsgIds[j]), aContainer, m_Log)) {
								m_Log.logDebug("Auto License assignment rule will PASS the [" + strLicValRuleName + "]", 2);
								BusinessUtil.setRuleToPass(strLicValRuleName, aContainer, m_Log);
							}
						}
					}else {
						m_Log.logDebug("Auto License assignment is NOT enabled for country: " + strItmExpCtry, 2);
	
						//For orders continue with the next item, for shipments just end the rule since there will be only one exporter
						if (strExptxType.equals("EXPTX_ORDER")) {
							continue;
						}
						else {
							break;
						}
					}
				}
			}//End for
		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Auto License Assignment rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}
	
	private void checkConfig(DBRecord p_dbrConfig, String p_strItmExpCtry) throws Exception {
		String methodName = "checkConfig";
		m_Log.logEntry(methodName, 1);
		
		if (p_dbrConfig.GetColumnValue("description") == null) {
			throw new Exception("Client Type MOT_CUSTOM_COUNTRY/AUTO_LICENSE is not setup properly for [" + p_strItmExpCtry + "]. Populate description column with the corresponding License validation rule name");
		}
		
		/*if (p_dbrConfig.GetColumnValue("user_number_1") == null) {
			throw new Exception("Client Type MOT_CUSTOM_COUNTRY/AUTO_LICENSE is not setup properly for [" + p_strItmExpCtry + "]. Populate user_number_1 column with the corresponding message id from License validation rule");
		}*/
				
		if (p_dbrConfig.GetColumnValue("user_varchar_1") == null) {
			throw new Exception("Client Type MOT_CUSTOM_COUNTRY/AUTO_LICENSE is not setup properly for [" + p_strItmExpCtry + "]. Populate user_varchar_1 column with the appropriate Match Method");
		}
		
		if (p_dbrConfig.GetColumnValue("user_varchar_2") == null) {
			throw new Exception("Client Type MOT_CUSTOM_COUNTRY/AUTO_LICENSE is not setup properly for [" + p_strItmExpCtry + "]. Populate user_varchar_2 column with the appropriate Partner ID's");
		}
		
		if (p_dbrConfig.GetColumnValue("user_varchar_3") == null) {
			throw new Exception("Client Type MOT_CUSTOM_COUNTRY/AUTO_LICENSE is not setup properly for [" + p_strItmExpCtry + "]. Populate user_varchar_3 column with the corresponding message id's from License validation rule");
		}
		m_Log.logExit(methodName, 1);

	}
	
	private void undoPreviousAutoAppliedLic(EntityContainer p_aContainer) throws Exception {
		String methodName = "undoPreviousAutoAppliedLic";
		m_Log.logEntry(methodName, 1);
		
		Vector vItemLDList;
		DBRecord dbrItmLD;
		String strUserDec = "";
		
		vItemLDList = p_aContainer.GetRecordsByTableName("ems_exptx_itm_ld");
		
		for (int i=0; i<vItemLDList.size(); i++) {
			dbrItmLD = (DBRecord) vItemLDList.elementAt(i);
			m_Log.logDebug("Processing item LD: " + dbrItmLD.GetKey().toString(), 10);
			strUserDec = "";
			if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
				strUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
			}
			
			if (strUserDec.equals("LIC_REQ")) {
				m_Log.logDebug("Previous user dec is LIC_REQ, might have to undo this", 10);
				//Check if license was previously auto applied and remove 
				removePreviousAutoAppliedLic(dbrItmLD, p_aContainer);
			}
		}
		m_Log.logExit(methodName, 1);
	}
	
	private void removePreviousAutoAppliedLic(DBRecord p_dbrItemLd, EntityContainer p_aContainer) throws Exception {
		String methodName = "removePreviousAutoAppliedLic";
		m_Log.logEntry(methodName, 1);
		
		String strLicAppBy = "";
		String[] astrLDLicKey = new String [1];
		
		DBRecord dbrItemLDLic;
		
		Vector vLDLicList = null;

		vLDLicList = p_aContainer.GetChildRecords(p_dbrItemLd.GetKey(), "ems_exptx_itm_ld_lic");
				
		if (vLDLicList != null && vLDLicList.size() > 0) {
			dbrItemLDLic = (DBRecord) vLDLicList.elementAt(0);
			if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
				if (dbrItemLDLic.GetColumnValue("lic_applied_by") != null) {
					strLicAppBy = (String) dbrItemLDLic.GetColumnValue("lic_applied_by");
				}
				
				if (strLicAppBy.equals("AUTO_ASSIGN_LIC_RULE")) {
					m_Log.logDebug("Undoing previous auto applied license on item: " + p_dbrItemLd.GetKey().toString(), 10);
					p_dbrItemLd.SetColumnValue("user_lic_reqd_ind", null);
					
					API ecLicAPI = new API();
					astrLDLicKey[0] = dbrItemLDLic.GetKey().toString();
					ecLicAPI.ReleaseExportLicenses(astrLDLicKey, false);
					m_Log.logDebug("Released the license and deleting : " + dbrItemLDLic.GetKey().toString(), 10);
					p_aContainer.DeleteRecordByKey(dbrItemLDLic.GetKey());
				}
			}
		}
		
		m_Log.logExit(methodName, 1);

	}
	
	private void handleMsg(int p_MesgId, DBRecord p_dbrItm, String p_strExptxType, String p_strExpCtry, String fieldName, RuleExecutionInfo p_RuleExecInfo, EntityContainer p_aContainer) throws Exception {
		String methodName = "handleMsg()";
		m_Log.logEntry(methodName, 1);
		
		String[] aMsgParams;
			aMsgParams = new String[5];
		aMsgParams[0] = (String) p_dbrItm.GetColumnValue("item_num");
		aMsgParams[1] = (String) p_dbrItm.GetColumnValue("prod_id");
		aMsgParams[2] = p_strExpCtry;
		aMsgParams[3] = BusinessUtil.getUltimateConsigneeCtry(p_dbrItm, p_aContainer, m_Log);
		if(p_MesgId==9017){
			aMsgParams[4] = fieldName;
		}
		
		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID(p_strExptxType), p_MesgId, p_dbrItm.GetKey(), aMsgParams);
		
		m_Log.logDebug("Creating [" + p_MesgId + "] for item: " + p_dbrItm.GetKey().toString(), 15);

		m_Log.logExit(methodName, 1);

	}

	private void removeRexMsgRecord(EntityContainer p_aContainer, DBRecord p_dbrItem, int p_iRexMsgId) throws Exception {
		String methodName = "removeRexMsgRecord()";
		m_Log.logEntry(methodName, 1);

		Vector vRexmsgList;
		DBRecord dbrRexMsg;
		String strRexBusKey = "";
		String strRexItem = "";
		String strItemNum;
		int iMsgId = 0;
		
		strItemNum = (String) p_dbrItem.GetColumnValue("item_num");

		// Get records from ems_exptx_rex_msg
		vRexmsgList = p_aContainer.GetRecordsByTableName("ems_exptx_rex_msg");
		if (vRexmsgList != null && vRexmsgList.size() > 0) {
			for (int i = 0; i < vRexmsgList.size(); i++) {
				dbrRexMsg = (DBRecord) vRexmsgList.elementAt(i);

				if (dbrRexMsg.GetColumnValue("msg_id") != null) iMsgId = ((Number) dbrRexMsg.GetColumnValue("msg_id")).intValue();
				
				if (iMsgId == p_iRexMsgId) {
					if (dbrRexMsg.GetColumnValue("business_key") != null) {
						strRexBusKey = (String) dbrRexMsg.GetColumnValue("business_key");
						strRexItem = (String) DBRecord.LoadText(strRexBusKey, DBRecordKey.class).GetColumnValue("item_num");
						
						if (strRexItem.equals(strItemNum)) {
							m_Log.logDebug("Removing rex msg: " + dbrRexMsg.GetKey().toString(), 20);
							p_aContainer.DeleteRecordByKey(dbrRexMsg.GetKey());
							break;
						}
					}
				}
			}
		}
		m_Log.logExit(methodName, 1);
	}

	private String validateLicenseKeyFields(DBRecord dbrMatchLic) throws Exception{
		
		if(dbrMatchLic.GetColumnValue("lga_code")==null || dbrMatchLic.GetColumnValue("lga_code").equals("")){
			m_Log.logDebug("license found, but no lga_code # populated" + dbrMatchLic.toString(), 5);
			return "LGA_CODE";
		}
		if(dbrMatchLic.GetColumnValue("lic_category")==null || dbrMatchLic.GetColumnValue("lic_category").equals("")){
			m_Log.logDebug("license found, but no lic_category # populated" + dbrMatchLic.toString(), 5);
			return "LIC_CATEGORY";
		}
		if(dbrMatchLic.GetColumnValue("lga_lic_num")==null || dbrMatchLic.GetColumnValue("lga_lic_num").equals("")){
			m_Log.logDebug("license found, but no lga_lic_num # populated" + dbrMatchLic.toString(), 5);
			return "LGA_LIC_NUM";
		}
		if(dbrMatchLic.GetColumnValue("lic_num")==null || dbrMatchLic.GetColumnValue("lic_num").equals("")){
			m_Log.logDebug("license found, but no lic_num # populated" + dbrMatchLic.toString(), 5);
			return "LIC_NUM";
		}
		if(dbrMatchLic.GetColumnValue("lic_type")==null || dbrMatchLic.GetColumnValue("lic_type").equals("")){
			m_Log.logDebug("license found, but no lic_type # populated" + dbrMatchLic.toString(), 5);
			return "LIC_TYPE";
		}
		if(dbrMatchLic.GetColumnValue("lic_pd_id")==null || dbrMatchLic.GetColumnValue("lic_pd_id").equals("")){
			m_Log.logDebug("license found, but no lic_pd_id # populated" + dbrMatchLic.toString(), 5);
			return "LIC_PD_ID";
		}
		
		return null;
	}

            
	/**
	 * Process Secondary Exporter with auto license assignment logic
	 * 
	 * @param dbrItem - Item record
	 * @param strSecExpCtry - Secondary Exporter Country
	 * @param aContainer - Entity Container
	 * @param aConnection - Entity Connection
	 * @param strExptxType - Export Transaction Type
	 * @param aRuleExecInfo - Rule Execution Info
	 * @throws Exception
	 */
	
	private void processSecondaryExporter(DBRecord dbrItem, String strSecExpCtry, EntityContainer aContainer, 
			EntityConnection aConnection, String strExptxType, RuleExecutionInfo aRuleExecInfo) throws Exception {
		
		String methodName = "processSecondaryExporter()";
		m_Log.logEntry(methodName, 1);
		
		DBRecord dbrItmLD = null;
		DBRecord dbrItemLDLic;
		DBRecord dbrMatchLic;
		DBRecord dbrConfig = null;
		
		String strItmUserDec;
		String strSystemDec = "";
		String strLicValRuleName;
		
		Vector vLicenseList;
		
		try {
			m_Log.logDebug("Processing Secondary Exporter for item: " + dbrItem.GetKey().toString() + " with country: " + strSecExpCtry, 10);
			
			//Get secondary exporter partner
			DBRecord strItmSecExpPartner = BusinessUtil.getItemPartner(MotProperties.PARTNER_TYPE_PTNR_SECONDARY_EXPORTER, dbrItem, aContainer, m_Log);
			String strItmSecExpPtnrId = (String) strItmSecExpPartner.GetColumnValueConvertNull("ptnr_id");
			
			//Get the license decision record for secondary export country
			dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strSecExpCtry, aContainer, m_Log);
			
			//Get the system decision
			if (dbrItmLD != null && dbrItmLD.GetColumnValue("sys_lic_reqd_ind") != null) {
				strSystemDec = (String) dbrItmLD.GetColumnValue("sys_lic_reqd_ind");
				if (!strSystemDec.equals("LIC_REQ")) {
					m_Log.logDebug("Secondary Exporter - System decision: " + strSystemDec + ", so skipping this item. System decision must be LIC_REQ", 1);
					return;
				}
			}
			else {
				m_Log.logDebug("Secondary Exporter - System decision is not populated so skipping this. System decision must be LIC_REQ", 1);
				return;
			}
			
			//Check if a user decision already exists
			if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
				strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
				m_Log.logDebug("Secondary Exporter - User decision: " + strItmUserDec + " exists, so skipping this item", 2);
				return;
			}
			
			m_Log.logDebug("Secondary Exporter - Proceeding further since sys dec is LIC_REQ and user dec is null: " + dbrItmLD.GetKey().toString(), 10);
			
			boolean isDomesticAutoLicense = false;
			m_Log.logDebug("Secondary Exporter - Does Domestic Order cache exist: " + DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strSecExpCtry), 20);
			
			if (DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strSecExpCtry)) {
				isDomesticAutoLicense = true;	
				m_Log.logDebug("Secondary Exporter - Domestic License Assignment is enabled for country: " + strSecExpCtry, 20);

				//Validate client type config
				dbrConfig = DBCache.getCacheElement("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strSecExpCtry);
				checkConfig(dbrConfig, strSecExpCtry);
				
				strLicValRuleName = (String) dbrConfig.GetColumnValue("description");
				String[] validPartnerIds = ((String) dbrConfig.GetColumnValue("user_varchar_2")).split(",");
				String[] rexMsgIds= ((String) dbrConfig.GetColumnValue("user_varchar_3")).split(",");
				m_Log.logDebug("Secondary Exporter - Domestic License Assignment is valid for Partner Ids: " + Arrays.toString(validPartnerIds), 20);
				
				if(Arrays.asList(validPartnerIds).contains(strItmSecExpPtnrId)){
					m_Log.logDebug("Secondary Exporter - Match found for Item Partner "+strItmSecExpPtnrId+" in list of Partner Ids: " + Arrays.toString(validPartnerIds), 20);
					// Get Matching method
					String strMatchingMethod = (String) dbrConfig.GetColumnValueConvertNull("user_varchar_1");
					m_Log.logDebug("Secondary Exporter - Domestic License Assignment - Matching Method: " + strMatchingMethod, 5);
					vLicenseList = BusinessUtil.getMatchingLicense(strMatchingMethod, aContainer.GetHeaderRecord(), dbrItem, dbrItmLD, aContainer, aConnection, m_Log);
					
					if (vLicenseList == null || vLicenseList.size() == 0) {
						m_Log.logDebug("Secondary Exporter - No matching license found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9012, dbrItem, strExptxType, strSecExpCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					if (vLicenseList.size() > 1) {
						m_Log.logDebug("Secondary Exporter - Multiple matching licenses found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9013, dbrItem, strExptxType, strSecExpCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					//Only one license found, create ld_lic record
					//Set user decision to LIC_REQ
					dbrItmLD.SetColumnValue("user_lic_reqd_ind", "LIC_REQ");
					
					dbrMatchLic = (DBRecord) vLicenseList.elementAt(0);
					m_Log.logDebug("Secondary Exporter - Found this license: " + dbrMatchLic.toString(), 5);
					String missingKey = validateLicenseKeyFields(dbrMatchLic);
					if(missingKey!=null && !missingKey.equals("")){
						handleMsg(9017, dbrItem, strExptxType, strSecExpCtry, missingKey, aRuleExecInfo, aContainer);
						return;
					}
					
					dbrItemLDLic = new DBRecord("ems_exptx_itm_ld_lic");
					dbrItemLDLic.SetColumnValues(dbrItmLD.GetKey(), false, true);
					dbrItemLDLic.SetColumnValue("lga_code", dbrMatchLic.GetColumnValue("lga_code"));
					dbrItemLDLic.SetColumnValue("lic_category", dbrMatchLic.GetColumnValue("lic_category"));
					dbrItemLDLic.SetColumnValue("lic_applied", dbrMatchLic.GetColumnValue("lga_lic_num"));
					dbrItemLDLic.SetColumnValue("sys_varchar_2", dbrMatchLic.GetColumnValue("lic_num"));
					dbrItemLDLic.SetColumnValue("lic_type", dbrMatchLic.GetColumnValue("lic_type"));
					dbrItemLDLic.SetColumnValue("lic_applied_date", new Date(System.currentTimeMillis()));
					if("DOMESTIC_ORDER".equals(strMatchingMethod)){
						dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_ASSIGN_DOMESTIC_LIC_RULE");
					}
					dbrItemLDLic.SetColumnValue("lic_pd_id", dbrMatchLic.GetColumnValue("lic_pd_id"));
					
					if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
						DBRecord dbrFndItemLdLic = aContainer.FindRecord(dbrItemLDLic.GetKey());
						if(dbrFndItemLdLic==null){
							aContainer.InsertRecord(dbrItemLDLic);
						}
					}
					
					for(int j=0;j<rexMsgIds.length;j++){
						//Delete the rex message created by the corresponding License Validation Rule
						removeRexMsgRecord(aContainer, dbrItem, Integer.parseInt(rexMsgIds[j]));
					
						//Pass corresponding license validation rule if a license was applied to all LIC_REQ items and no more rex mesgs exists
						if (!BusinessUtil.rexMessageExists(Integer.parseInt(rexMsgIds[j]), aContainer, m_Log)) {
							m_Log.logDebug("Secondary Exporter - Domestic License assignment rule will PASS the [" + strLicValRuleName + "]", 2);
							BusinessUtil.setRuleToPass(strLicValRuleName, aContainer, m_Log);
						}
					}
				} else {
					isDomesticAutoLicense = false;
					m_Log.logDebug("Secondary Exporter - Domestic License Assignment is not enabled for exporter: " + strItmSecExpPtnrId, 20);
					m_Log.logDebug("Secondary Exporter - Proceeding further", 20);
				}
			}
			
			if (!isDomesticAutoLicense && DBCache.elementExistsInCache("MOT_AUTO_LICENSE_ENABLED", strSecExpCtry)) {				
				m_Log.logDebug("Secondary Exporter - Auto License Assignment is enabled for country: " + strSecExpCtry, 20);
				//Validate client type config
				dbrConfig = DBCache.getCacheElement("MOT_AUTO_LICENSE_ENABLED", strSecExpCtry);
				checkConfig(dbrConfig, strSecExpCtry);
				
				strLicValRuleName = (String) dbrConfig.GetColumnValue("description");
				String[] validPartnerIds = ((String) dbrConfig.GetColumnValue("user_varchar_2")).split(",");
				String[] rexMsgIds= ((String) dbrConfig.GetColumnValue("user_varchar_3")).split(",");
				m_Log.logDebug("Secondary Exporter - Auto License Assignment is valid for Partner Ids: " + Arrays.toString(validPartnerIds), 20);
				
				if(Arrays.asList(validPartnerIds).contains(strItmSecExpPtnrId)){
					m_Log.logDebug("Secondary Exporter - Match found for Item Partner "+strItmSecExpPtnrId+" in list of Partner Ids: " + Arrays.toString(validPartnerIds), 20);
					// Get Matching method
					String strMatchingMethod = (String) dbrConfig.GetColumnValueConvertNull("user_varchar_1");
					m_Log.logDebug("Secondary Exporter - Auto License Assignment - Matching Method: " + strMatchingMethod, 5);
					vLicenseList = BusinessUtil.getMatchingLicense(strMatchingMethod, aContainer.GetHeaderRecord(), dbrItem, dbrItmLD, aContainer, aConnection, m_Log);
					
					if (vLicenseList == null || vLicenseList.size() == 0) {
						m_Log.logDebug("Secondary Exporter - No matching license found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9012, dbrItem, strExptxType, strSecExpCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					if (vLicenseList.size() > 1) {
						m_Log.logDebug("Secondary Exporter - Multiple matching licenses found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9013, dbrItem, strExptxType, strSecExpCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					//Only one license found, create ld_lic record
					//Set user decision to LIC_REQ
					dbrItmLD.SetColumnValue("user_lic_reqd_ind", "LIC_REQ");
					
					dbrMatchLic = (DBRecord) vLicenseList.elementAt(0);
					m_Log.logDebug("Secondary Exporter - Found this license: " + dbrMatchLic.toString(), 5);
					String missingKey = validateLicenseKeyFields(dbrMatchLic);
					if(missingKey!=null && !missingKey.equals("")){
						handleMsg(9017, dbrItem, strExptxType, strSecExpCtry, missingKey, aRuleExecInfo, aContainer);
						return;
					}
					
					dbrItemLDLic = new DBRecord("ems_exptx_itm_ld_lic");
					dbrItemLDLic.SetColumnValues(dbrItmLD.GetKey(), false, true);
					dbrItemLDLic.SetColumnValue("lga_code", dbrMatchLic.GetColumnValue("lga_code"));
					dbrItemLDLic.SetColumnValue("lic_category", dbrMatchLic.GetColumnValue("lic_category"));
					dbrItemLDLic.SetColumnValue("lic_applied", dbrMatchLic.GetColumnValue("lga_lic_num"));
					dbrItemLDLic.SetColumnValue("sys_varchar_2", dbrMatchLic.GetColumnValue("lic_num"));
					dbrItemLDLic.SetColumnValue("lic_type", dbrMatchLic.GetColumnValue("lic_type"));
					dbrItemLDLic.SetColumnValue("lic_applied_date", new Date(System.currentTimeMillis()));
					if("EU_REPAIR_ORDER".equals(strMatchingMethod)){
						dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_RELEASED_EU_REPAIR");
					}else{
						dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_ASSIGN_LIC_RULE");
					}
					dbrItemLDLic.SetColumnValue("lic_pd_id", dbrMatchLic.GetColumnValue("lic_pd_id"));
					
					if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
						DBRecord dbrFndItemLdLic = aContainer.FindRecord(dbrItemLDLic.GetKey());
						if(dbrFndItemLdLic==null){
							aContainer.InsertRecord(dbrItemLDLic);
						}
					}
					
					for(int j=0;j<rexMsgIds.length;j++){
						//Delete the rex message created by the corresponding License Validation Rule
						removeRexMsgRecord(aContainer, dbrItem, Integer.parseInt(rexMsgIds[j]));
					
						//Pass corresponding license validation rule if a license was applied to all LIC_REQ items and no more rex mesgs exists
						if (!BusinessUtil.rexMessageExists(Integer.parseInt(rexMsgIds[j]), aContainer, m_Log)) {
							m_Log.logDebug("Secondary Exporter - Auto License assignment rule will PASS the [" + strLicValRuleName + "]", 2);
							BusinessUtil.setRuleToPass(strLicValRuleName, aContainer, m_Log);
						}
					}
				} else {
					m_Log.logDebug("Secondary Exporter - Auto License assignment is NOT enabled for country: " + strSecExpCtry, 2);
				}
			}
			
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		} finally {
			m_Log.logExit(methodName, 1);
		}
	}

	/**
	 * Process ICW Partner with auto license assignment logic
	 * 
	 * @param dbrItem - Item record
	 * @param strICWCtry - ICW Partner Country
	 * @param aContainer - Entity Container
	 * @param aConnection - Entity Connection
	 * @param strExptxType - Export Transaction Type
	 * @param aRuleExecInfo - Rule Execution Info
	 * @throws Exception
	 */
	private void processICWPartner(DBRecord dbrItem, String strICWCtry, EntityContainer aContainer, 
			EntityConnection aConnection, String strExptxType, RuleExecutionInfo aRuleExecInfo) throws Exception {
		
		String methodName = "processICWPartner()";
		m_Log.logEntry(methodName, 1);
		
		DBRecord dbrItmLD = null;
		DBRecord dbrItemLDLic;
		DBRecord dbrMatchLic;
		DBRecord dbrConfig = null;
		
		String strItmUserDec;
		String strSystemDec = "";
		String strLicValRuleName;
		
		Vector vLicenseList;
		
		try {
			m_Log.logDebug("Processing ICW Partner for item: " + dbrItem.GetKey().toString() + " with country: " + strICWCtry, 10);
			
			//Get ICW partner
			String strItmICWPtnrId = BusinessUtil.getICWPtnr(dbrItem, aContainer, m_Log);
			
			//Get the license decision record for ICW country
			dbrItmLD = BusinessUtil.getItemCountryLicDecRecord(dbrItem, strICWCtry, aContainer, m_Log);
			
			//Get the system decision
			if (dbrItmLD != null && dbrItmLD.GetColumnValue("sys_lic_reqd_ind") != null) {
				strSystemDec = (String) dbrItmLD.GetColumnValue("sys_lic_reqd_ind");
				if (!strSystemDec.equals("LIC_REQ")) {
					m_Log.logDebug("ICW Partner - System decision: " + strSystemDec + ", so skipping this item. System decision must be LIC_REQ", 1);
					return;
				}
			}
			else {
				m_Log.logDebug("ICW Partner - System decision is not populated so skipping this. System decision must be LIC_REQ", 1);
				return;
			}
			
			//Check if a user decision already exists
			if (dbrItmLD.GetColumnValue("user_lic_reqd_ind") != null) {
				strItmUserDec = (String) dbrItmLD.GetColumnValue("user_lic_reqd_ind");
				m_Log.logDebug("ICW Partner - User decision: " + strItmUserDec + " exists, so skipping this item", 2);
				return;
			}
			
			m_Log.logDebug("ICW Partner - Proceeding further since sys dec is LIC_REQ and user dec is null: " + dbrItmLD.GetKey().toString(), 10);
			
			boolean isDomesticAutoLicense = false;
			m_Log.logDebug("ICW Partner - Does Domestic Order cache exist: " + DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strICWCtry), 20);
			
			if (DBCache.elementExistsInCache("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strICWCtry)) {
				isDomesticAutoLicense = true;	
				m_Log.logDebug("ICW Partner - Domestic License Assignment is enabled for country: " + strICWCtry, 20);

				//Validate client type config
				dbrConfig = DBCache.getCacheElement("MOT_AUTO_DOMESTIC_LICENSE_ENABLED", strICWCtry);
				checkConfig(dbrConfig, strICWCtry);
				
				strLicValRuleName = (String) dbrConfig.GetColumnValue("description");
				String[] validPartnerIds = ((String) dbrConfig.GetColumnValue("user_varchar_2")).split(",");
				String[] rexMsgIds= ((String) dbrConfig.GetColumnValue("user_varchar_3")).split(",");
				m_Log.logDebug("ICW Partner - Domestic License Assignment is valid for Partner Ids: " + Arrays.toString(validPartnerIds), 20);
				
				if(Arrays.asList(validPartnerIds).contains(strItmICWPtnrId)){
					m_Log.logDebug("ICW Partner - Match found for Item Partner "+strItmICWPtnrId+" in list of Partner Ids: " + Arrays.toString(validPartnerIds), 20);
					// Get Matching method
					String strMatchingMethod = (String) dbrConfig.GetColumnValueConvertNull("user_varchar_1");
					m_Log.logDebug("ICW Partner - Domestic License Assignment - Matching Method: " + strMatchingMethod, 5);
					vLicenseList = BusinessUtil.getMatchingLicense(strMatchingMethod, aContainer.GetHeaderRecord(), dbrItem, dbrItmLD, aContainer, aConnection, m_Log);
					
					if (vLicenseList == null || vLicenseList.size() == 0) {
						m_Log.logDebug("ICW Partner - No matching license found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9012, dbrItem, strExptxType, strICWCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					if (vLicenseList.size() > 1) {
						m_Log.logDebug("ICW Partner - Multiple matching licenses found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9013, dbrItem, strExptxType, strICWCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					//Only one license found, create ld_lic record
					//Set user decision to LIC_REQ
					dbrItmLD.SetColumnValue("user_lic_reqd_ind", "LIC_REQ");
					
					dbrMatchLic = (DBRecord) vLicenseList.elementAt(0);
					m_Log.logDebug("ICW Partner - Found this license: " + dbrMatchLic.toString(), 5);
					String missingKey = validateLicenseKeyFields(dbrMatchLic);
					if(missingKey!=null && !missingKey.equals("")){
						handleMsg(9017, dbrItem, strExptxType, strICWCtry, missingKey, aRuleExecInfo, aContainer);
						return;
					}
					
					dbrItemLDLic = new DBRecord("ems_exptx_itm_ld_lic");
					dbrItemLDLic.SetColumnValues(dbrItmLD.GetKey(), false, true);
					dbrItemLDLic.SetColumnValue("lga_code", dbrMatchLic.GetColumnValue("lga_code"));
					dbrItemLDLic.SetColumnValue("lic_category", dbrMatchLic.GetColumnValue("lic_category"));
					dbrItemLDLic.SetColumnValue("lic_applied", dbrMatchLic.GetColumnValue("lga_lic_num"));
					dbrItemLDLic.SetColumnValue("sys_varchar_2", dbrMatchLic.GetColumnValue("lic_num"));
					dbrItemLDLic.SetColumnValue("lic_type", dbrMatchLic.GetColumnValue("lic_type"));
					dbrItemLDLic.SetColumnValue("lic_applied_date", new Date(System.currentTimeMillis()));
					if("DOMESTIC_ORDER".equals(strMatchingMethod)){
						dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_ASSIGN_DOMESTIC_LIC_RULE");
					}
					dbrItemLDLic.SetColumnValue("lic_pd_id", dbrMatchLic.GetColumnValue("lic_pd_id"));
					
					if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
						DBRecord dbrFndItemLdLic = aContainer.FindRecord(dbrItemLDLic.GetKey());
						if(dbrFndItemLdLic==null){
							aContainer.InsertRecord(dbrItemLDLic);
						}
					}
					
					for(int j=0;j<rexMsgIds.length;j++){
						//Delete the rex message created by the corresponding License Validation Rule
						removeRexMsgRecord(aContainer, dbrItem, Integer.parseInt(rexMsgIds[j]));
					
						//Pass corresponding license validation rule if a license was applied to all LIC_REQ items and no more rex mesgs exists
						if (!BusinessUtil.rexMessageExists(Integer.parseInt(rexMsgIds[j]), aContainer, m_Log)) {
							m_Log.logDebug("ICW Partner - Domestic License assignment rule will PASS the [" + strLicValRuleName + "]", 2);
							BusinessUtil.setRuleToPass(strLicValRuleName, aContainer, m_Log);
						}
					}
				} else {
					isDomesticAutoLicense = false;
					m_Log.logDebug("ICW Partner - Domestic License Assignment is not enabled for exporter: " + strItmICWPtnrId, 20);
					m_Log.logDebug("ICW Partner - Proceeding further", 20);
				}
			}
			
			if (!isDomesticAutoLicense && DBCache.elementExistsInCache("MOT_AUTO_LICENSE_ENABLED", strICWCtry)) {				
				m_Log.logDebug("ICW Partner - Auto License Assignment is enabled for country: " + strICWCtry, 20);
				//Validate client type config
				dbrConfig = DBCache.getCacheElement("MOT_AUTO_LICENSE_ENABLED", strICWCtry);
				checkConfig(dbrConfig, strICWCtry);
				
				strLicValRuleName = (String) dbrConfig.GetColumnValue("description");
				String[] validPartnerIds = ((String) dbrConfig.GetColumnValue("user_varchar_2")).split(",");
				String[] rexMsgIds= ((String) dbrConfig.GetColumnValue("user_varchar_3")).split(",");
				m_Log.logDebug("ICW Partner - Auto License Assignment is valid for Partner Ids: " + Arrays.toString(validPartnerIds), 20);
				
				if(Arrays.asList(validPartnerIds).contains(strItmICWPtnrId)){
					m_Log.logDebug("ICW Partner - Match found for Item Partner "+strItmICWPtnrId+" in list of Partner Ids: " + Arrays.toString(validPartnerIds), 20);
					// Get Matching method
					String strMatchingMethod = (String) dbrConfig.GetColumnValueConvertNull("user_varchar_1");
					m_Log.logDebug("ICW Partner - Auto License Assignment - Matching Method: " + strMatchingMethod, 5);
					vLicenseList = BusinessUtil.getMatchingLicense(strMatchingMethod, aContainer.GetHeaderRecord(), dbrItem, dbrItmLD, aContainer, aConnection, m_Log);
					
					if (vLicenseList == null || vLicenseList.size() == 0) {
						m_Log.logDebug("ICW Partner - No matching license found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9012, dbrItem, strExptxType, strICWCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					if (vLicenseList.size() > 1) {
						m_Log.logDebug("ICW Partner - Multiple matching licenses found for item: " + dbrItem.GetKey().toString(), 5);
						handleMsg(9013, dbrItem, strExptxType, strICWCtry, null, aRuleExecInfo, aContainer);
						return;
					}
					
					//Only one license found, create ld_lic record
					//Set user decision to LIC_REQ
					dbrItmLD.SetColumnValue("user_lic_reqd_ind", "LIC_REQ");
					
					dbrMatchLic = (DBRecord) vLicenseList.elementAt(0);
					m_Log.logDebug("ICW Partner - Found this license: " + dbrMatchLic.toString(), 5);
					String missingKey = validateLicenseKeyFields(dbrMatchLic);
					if(missingKey!=null && !missingKey.equals("")){
						handleMsg(9017, dbrItem, strExptxType, strICWCtry, missingKey, aRuleExecInfo, aContainer);
						return;
					}
					
					dbrItemLDLic = new DBRecord("ems_exptx_itm_ld_lic");
					dbrItemLDLic.SetColumnValues(dbrItmLD.GetKey(), false, true);
					dbrItemLDLic.SetColumnValue("lga_code", dbrMatchLic.GetColumnValue("lga_code"));
					dbrItemLDLic.SetColumnValue("lic_category", dbrMatchLic.GetColumnValue("lic_category"));
					dbrItemLDLic.SetColumnValue("lic_applied", dbrMatchLic.GetColumnValue("lga_lic_num"));
					dbrItemLDLic.SetColumnValue("sys_varchar_2", dbrMatchLic.GetColumnValue("lic_num"));
					dbrItemLDLic.SetColumnValue("lic_type", dbrMatchLic.GetColumnValue("lic_type"));
					dbrItemLDLic.SetColumnValue("lic_applied_date", new Date(System.currentTimeMillis()));
					if("EU_REPAIR_ORDER".equals(strMatchingMethod)){
						dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_RELEASED_EU_REPAIR");
					}else{
						dbrItemLDLic.SetColumnValue("lic_applied_by", "AUTO_ASSIGN_LIC_RULE");
					}
					dbrItemLDLic.SetColumnValue("lic_pd_id", dbrMatchLic.GetColumnValue("lic_pd_id"));
					
					if(dbrItemLDLic!=null && dbrItemLDLic.GetKey()!=null){
						DBRecord dbrFndItemLdLic = aContainer.FindRecord(dbrItemLDLic.GetKey());
						if(dbrFndItemLdLic==null){
							aContainer.InsertRecord(dbrItemLDLic);
						}
					}
					
					for(int j=0;j<rexMsgIds.length;j++){
						//Delete the rex message created by the corresponding License Validation Rule
						removeRexMsgRecord(aContainer, dbrItem, Integer.parseInt(rexMsgIds[j]));
					
						//Pass corresponding license validation rule if a license was applied to all LIC_REQ items and no more rex mesgs exists
						if (!BusinessUtil.rexMessageExists(Integer.parseInt(rexMsgIds[j]), aContainer, m_Log)) {
							m_Log.logDebug("ICW Partner - Auto License assignment rule will PASS the [" + strLicValRuleName + "]", 2);
							BusinessUtil.setRuleToPass(strLicValRuleName, aContainer, m_Log);
						}
					}
				} else {
					m_Log.logDebug("ICW Partner - Auto License assignment is NOT enabled for country: " + strICWCtry, 2);
				}
			}
			
		} catch (Exception e) {
			m_Log.logError(e, 1);
			throw e;
		} finally {
			m_Log.logExit(methodName, 1);
		}
	}



} 

