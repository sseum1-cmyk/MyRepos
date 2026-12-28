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
import com.mot.ts.util.StringUtil;

/**
 * <pre>	
 *  This rule will perform a check of the Ultimate consignee's country to see if is in 
 *  a custom list of embargoed countries.
 *  
 *  <b>Log group:</b> <Mot_UK_embargo_brokerage_rule, mot_ukembbr> <b>Log level:</b> 1-100
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      01/04/2021   Initial creation
 * <pre>
 * 
 */

public class CustomCountryUKEmbargoBrokerageRule extends GenericRule {

	private static String m_ClassName = CustomCountryUKEmbargoBrokerageRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.EMBARGO_UK_BROKERAGE_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}	

	// Default constructor
	public CustomCountryUKEmbargoBrokerageRule() throws Exception {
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
		DBRecord dbrPartner;
		DBRecord dbrExptxPtnrCtl;
		
		String strExpCtry;
		String strSellOUCtry = null;
		String strExptxType;

		Vector vPartnersList;

		try {
			//Create record in rex table; if TRUE delete previous rex record 
			aRuleExecInfo.CreateRex(true);

			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.UK_EMABARGO_BROKERAGE_RULE_DESC);

			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");
            // obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));



			m_Log.logDebug("Processing UK embargo brokerage for Record :" + dbrExptx.GetKey().toString(),1);

			vPartnersList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");

			m_Log.logDebug("Total # of Partners obtained: " + vPartnersList.size(), 5);
			//Check if there are multiple exporters and see if any of exporter countries is in list of embargo validation countries.
			//if yes, then we pass the rule as the embargo rule has already failed.
			boolean isNonEUExpPtnrAvailable = false;
			for (int i=0; i<vPartnersList.size(); i++) {
				dbrPartner = (DBRecord) vPartnersList.elementAt(i);
				m_Log.logDebug("Processing Partner: " + dbrPartner.GetKey().toString(), 10);
				//Check the exporter partner types
				if(dbrPartner!=null && dbrPartner.GetColumnValueConvertNull("ptnr_type")!=null 
						&& dbrPartner.GetColumnValueConvertNull("ptnr_type").equals(MotProperties.PARTNER_TYPE_PTNR_EXPORTER)){
					strExpCtry = (String) dbrPartner.GetColumnValueConvertNull("ctry_code");
					//Check custom embargo validation is enabled for this exporter  
					//if (!DBCache.elementExistsInCache("MOT_UK_STATES_LIST", strExpCtry)) {
					if (!strExpCtry.equals(MotProperties.CTRY_CODE_GB)) {
						isNonEUExpPtnrAvailable = true;
						m_Log.logDebug("Custom Country Embargo Brokerage rule is skipped as embargo validation is enabled for exporter country: " + strExpCtry, 2);
						break;
					}
				}
			}//end of for loop partnersList

			DBRecord sellOUPartner = BusinessUtil.getExporterPartner(MotProperties.PARTNER_TYPE_PTNR_SELLING_OU, aContainer, m_Log);
			//Check the Selling ou partner type and get the country code
			if(sellOUPartner!=null){
				strSellOUCtry = (String) sellOUPartner.GetColumnValueConvertNull("ctry_code");
			}
			
			//Check if Exporter country is not embargo enabled and selling OU country within the European Union(EU)
			//if (isNonEUExpPtnrAvailable && DBCache.elementExistsInCache("MOT_EU_STATES_LIST", strSellOUCtry)) {
			if (isNonEUExpPtnrAvailable && strSellOUCtry.equals(MotProperties.CTRY_CODE_GB)) {
				m_Log.logDebug("Custom Embargo Brokerage rule is enabled for country: " + strSellOUCtry, 2);
				for(int j=0;j<vPartnersList.size();j++){
					DBRecord dbrExptxPtnrRec = (DBRecord) vPartnersList.elementAt(j);
					String strPtnrType = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ptnr_type");
					String strPtnrCtry = (String) dbrExptxPtnrRec.GetColumnValueConvertNull("ctry_code");
					String stryCtryEmbargo = "UK_BROKERAGE";
					
					//If embargo partner type matches the partner type on transaction
					if(DBCache.elementExistsInCache("MOT_EMBARGOED_PARTNER_TYPES_CACHE", strPtnrType)){
						//Get the partner export control
						dbrExptxPtnrCtl = BusinessUtil.getTransactionPartnerExpCtl(dbrExptxPtnrRec, stryCtryEmbargo, aContainer, m_Log);
	
						if (dbrExptxPtnrCtl == null) {
							m_Log.logDebug("UK Brokerage control is not set on this partner: " + dbrExptxPtnrRec.GetKey().toString(), 2);
							//Go forward with the validation
						}else {
							if (dbrExptxPtnrCtl.GetColumnValue("ctl_value") != null && ((String)dbrExptxPtnrCtl.GetColumnValue("ctl_value")).equals("N")) {
								m_Log.logDebug("EU Brokerage control is set to N for "+strPtnrType+", so skipping validation for this: " + dbrExptxPtnrRec.GetKey().toString(), 2);
								continue;
							}
						}
						
						//Check if Partner ctry is in list for EU embargo countries
						if (strPtnrCtry!= null) {
							if (DBCache.elementExistsInCache("MOT_CUSTOM_UK_BROKERAGE_LIST", strPtnrCtry)) {
								//Embargoed
								m_Log.logDebug("Partner "+strPtnrType +" ctry code [" + strPtnrCtry + "] IS Embargoed for Selling OU ctry: " + strSellOUCtry, 10);
								handleMsg9030(strExptxType, StringUtil.toProperCase((String) DBCache.getCacheElementByColumn("MOT_EMBARGOED_PARTNER_TYPES_CACHE", "description", strPtnrType)), dbrExptxPtnrRec, strSellOUCtry, aRuleExecInfo);
							}else{
								//Not embargoed
								m_Log.logDebug("Partner "+strPtnrType +" ctry code [" + strPtnrCtry + "] is NOT Embargoed for Selling OU ctry: " + strSellOUCtry, 10);
							}
						}
					}
				}//end of for loop
			}else{
				if(!isNonEUExpPtnrAvailable){
					m_Log.logDebug("UK Embargo Validation "+!isNonEUExpPtnrAvailable+" for Exporter Country", 20);
				}else{
					m_Log.logDebug("Custom Country UK Embargo Brokerage is NOT enabled for Selling OU country: " + strSellOUCtry, 20);
				}
			}

		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			m_Log.logPerform("Total time to run Custom Embargo Validation rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	private void handleMsg9030(String p_strExptxType, String p_strPtnrType, DBRecord p_dbrExptxPtnr, String p_strSellOUCtry, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "handleMsg9030()";
		m_Log.logEntry(methodName, 1);

		String[] aMsgParams;

		aMsgParams = new String[5];
		aMsgParams[0] = p_strSellOUCtry;
		aMsgParams[1] = p_strPtnrType;
		aMsgParams[2] = (String) p_dbrExptxPtnr.GetColumnValue("ctry_code");;
		aMsgParams[3] = (String) p_dbrExptxPtnr.GetColumnValue("ptnr_id");
		aMsgParams[4] = "UK";
		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID(p_strExptxType), 9030, p_dbrExptxPtnr.GetKey(), aMsgParams);

		m_Log.logExit(methodName, 1);

	}

} 

