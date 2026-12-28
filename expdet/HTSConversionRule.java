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
 *  This rule will populate item.user_varchar_4 with HTS pulled from ems_prod_ctry based
 *  on the product id and item exporter country
 *
 *  <b>Log group:</b> <Mot_HTS_Conversion_rule,  mot_htscr> <b>Log level:</b> 1-100
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    khw743      10/18/2011   Initial creation
 *    bmwt63	  06/19/2012   RFC#60050 - Added logic to copy HTS DESC based on exporter partner country code
 *    bmwt63	  07/02/2012   QC 11238 - Skip item when INTANGIBLE_FLG is set to Y
 * <pre>
 *
 */

public class HTSConversionRule extends GenericRule {

	private static String m_ClassName = HTSConversionRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.HTS_CONV_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public HTSConversionRule() throws Exception {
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

		String strItmExpCtry;
		String strExptxType;
		String strRefNum;
		String strProd;
		String strCtryHTS;
		boolean isDomesticTransaction = false;
		Vector vItemList;

		try {
			//Create record in rex table; if TRUE delete previous rex record
			aRuleExecInfo.CreateRex(true);

			//aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", "HTS Conversion rule");
			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.HTS_VAL_RULE_DESC);
			//Get header record
			dbrExptx = aContainer.GetHeaderRecord();
			strExptxType = (String) dbrExptx.GetColumnValue("exptx_type");

			// obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			m_Log.logDebug("Processing HTS Conversion for Transaction :" + dbrExptx.GetKey().toString(),1);

			vItemList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			m_Log.logDebug("Total # of items: " + vItemList.size(), 5);

			for (int i=0; i<vItemList.size(); i++) {
				dbrItem = (DBRecord) vItemList.elementAt(i);
				m_Log.logDebug("Processing item: " + dbrItem.GetKey().toString(), 10);

				//Reset converted HTS to null
				//commenting the line as it is not required explicity to check if it resolves hts_num blank rule pass issue
				//dbrItem.SetColumnValue("user_varchar_4", null);

				//Check if SKIP_HTS item ref is set to Y
				strRefNum = BusinessUtil.getItemRefNum("SKIP_HTS", dbrItem, aContainer, m_Log);
				if (strRefNum != null && strRefNum.equalsIgnoreCase("Y")) {
					m_Log.logDebug("SKIP_HTS set to Y for item, conversion will be skipped: " + dbrItem.GetKey().toString(), 5);

					continue;
				}
				//Added for INTANGIBLE_FLG -- QC 11238
				boolean isIntangible = BusinessUtil.isIntangible(dbrItem, aContainer, m_Log);
				if(isIntangible){
					m_Log.logDebug("INTANGIBLE_FLG set to Y for item, Hts Conversion will be skipped: " + dbrItem.GetKey().toString(), 5);
					continue;
				}
				//QC 11238 - End
				//Get item exporter country
				strItmExpCtry = BusinessUtil.getExporterCtry(dbrItem, aContainer, m_Log);
                if(strItmExpCtry == null){
					//aRuleExecInfo
					BusinessUtil.handleRexMsg(aSetId, 9025, dbrItem, aRuleExecInfo,  aContainer, m_Log);
					continue;
				}
				strProd = (String) dbrItem.GetColumnValue("prod_id");
				String strShipToCountry = null;
				DBRecord shipToPartner = BusinessUtil.getItemPartner(MotProperties.PARTNER_TYPE_PTNR_SHIP_TO, dbrItem, aContainer, m_Log);
				DBRecord exporterPartner = BusinessUtil.getItemPartner(MotProperties.PARTNER_TYPE_PTNR_EXPORTER, dbrItem, aContainer, m_Log);
				
				//If exporter is US then just copy hts_num to UV4 and move to next item
				/*if (strItmExpCtry.equals("US")) {
					m_Log.logDebug("Exporter is US for item: " + dbrItem.GetKey().toString(), 30);
					dbrItem.SetColumnValue("user_varchar_4", dbrItem.GetColumnValue("hts_num"));
					//SIR#0017 - Start
					dbrItem.SetColumnValue("hts_desc",getHtsDescription(strProd, (String) dbrItem.GetColumnValue("user_varchar_4"), strItmExpCtry, aConnection));	
					//SIR#0017 - End
					continue;
				}*/
				
				if (shipToPartner != null && shipToPartner.GetColumnValue("ctry_code")!=null) {
					strShipToCountry = (String) shipToPartner.GetColumnValue("ctry_code");
					m_Log.logDebug("ShipTo country: " + strShipToCountry, 10);
				}
				
				if(strShipToCountry!=null && strShipToCountry.equalsIgnoreCase(strItmExpCtry)){
					isDomesticTransaction = true;
					m_Log.logDebug("ShipTo country: " + strShipToCountry +" is same as exporter country:  "+strItmExpCtry
							+"   Setting isDomesticTransaction to " + isDomesticTransaction, 10);
				}
				
				//Get Partner id from Exporter Partner
				String exporterPartnerID =  (String) exporterPartner.GetColumnValueConvertNull("ptnr_id");
				
				//Check HTS Conversion is enabled for this exporter Partner id
				if (DBCache.elementExistsInCache("MOT_PTNR_ID_HTS_CONVERSION_ENABLED", exporterPartnerID)) {

					Object oSkipHTSConversion = null;
					Object oHTSCtry = null;
					
					oSkipHTSConversion = DBCache.getCacheElementByColumn("MOT_PTNR_ID_HTS_CONVERSION_ENABLED", "skip_hts_domestic_flg", exporterPartnerID);
					oHTSCtry = DBCache.getCacheElementByColumn("MOT_PTNR_ID_HTS_CONVERSION_ENABLED", "hts_ctry", exporterPartnerID);
					
					//Check if Domestic Transaction and Skip is Enabled
					if(isDomesticTransaction && oSkipHTSConversion!=null && oSkipHTSConversion.toString().equalsIgnoreCase("Y")){
						m_Log.logDebug("Is Domestic Transaction and Skip HTS Domestic flag is set for item: " + dbrItem.GetKey().toString(), 30);
						continue;
					}else{
						if (oHTSCtry != null) {
                            //Get product HTS based on the HTS country from Cache
                            strCtryHTS = BusinessUtil.getProductCtryHTS(strProd, (String) oHTSCtry, aConnection, m_Log);
						}else{
                            //Get product HTS based on the export country
                            strCtryHTS = BusinessUtil.getProductCtryHTS(strProd, strItmExpCtry, aConnection, m_Log);
						}
						
						if (strCtryHTS == null) {
							m_Log.logDebug("Ctry HTS doesn't exist for product[" + strProd + "] and Ctry:" + strItmExpCtry, 5);
							//Create rex message 9007
							handleMsg(9007, dbrItem, strExptxType, strItmExpCtry, aRuleExecInfo);
						}
						else {
							m_Log.logDebug("HTS [" + strCtryHTS + "] for country: " + strItmExpCtry, 5);
							dbrItem.SetColumnValue("user_varchar_4", strCtryHTS);
							//SIR#0017 - Start
							dbrItem.SetColumnValue("hts_desc",getHtsDescription(strProd, (String) dbrItem.GetColumnValue("user_varchar_4"), strItmExpCtry, aConnection));	
							//SIR#0017 - End
						}

					}
					
				}else {
						m_Log.logDebug("HTS Conversion rule is NOT enabled for Partner: " + exporterPartnerID, 2);
	
						//For orders continue with the next item, for shipments just end the rule since there will be only one exporter
						if (strExptxType.equals("EXPTX_ORDER")) {
							continue;
						}else {	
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
			m_Log.logPerform("Total time to run HTS Conversion rule", timer,1);
			m_Log.logExit(methodName, 1);
		}
	}

	private void handleMsg(int p_iMsgId, DBRecord p_dbrItm, String p_strExptxType, String p_strExpCtry, RuleExecutionInfo p_RuleExecInfo) throws Exception {
		String methodName = "handleMsg()";
		m_Log.logEntry(methodName, 1);

		String[] aMsgParams;

		aMsgParams = new String[5];
		aMsgParams[0] = (String) p_dbrItm.GetColumnValue("item_num");
		aMsgParams[1] = (String) p_dbrItm.GetColumnValue("prod_id");
		aMsgParams[2] = p_strExpCtry;
		aMsgParams[3] = (String) p_dbrItm.GetColumnValue("hts_num");;

		p_RuleExecInfo.CreateRexMessage(ECUtils.GetSetID(p_strExptxType), p_iMsgId, p_dbrItm.GetKey(), aMsgParams);

		m_Log.logDebug("Creating 9007 for item: " + p_dbrItm.GetKey().toString(), 15);

		m_Log.logExit(methodName, 1);

	}

	//SIR#0017 - Start
	private String getHtsDescription(String strProductID, String srcHtsNum, String strCtryCode, EntityConnection p_connection) throws Exception{
		String htsDescription = "";
		htsDescription = getHTSDescFromProd(strProductID, strCtryCode, p_connection);
		if (htsDescription!=null && !htsDescription.trim().equals("")) {
			return htsDescription;
		}else{
			return getHtsDescFromCtry(srcHtsNum, strCtryCode, p_connection);
		}
	}
	
	private String getHTSDescFromProd(String strProductID, String strCtryCode, EntityConnection p_connection) throws Exception{
		String htsDesc = "";
		m_Log.logDebug(" creating query to retrieve data from ems_prod_ctry :", 1);
		
		String strHtsProductSourceQuery = "select hts_desc from ems_prod_ctry " +
				"where prod_id = :prod_id and ctry_code = :ctry_code and sub_org = :sub_org ";
			// Passing parameters...
			DBRecord hts_Desc_Rec = new DBRecord("ems_prod_ctry");
			hts_Desc_Rec.SetColumnValue("prod_id", strProductID);
			hts_Desc_Rec.SetColumnValue("ctry_code", strCtryCode);	
			hts_Desc_Rec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		// Executing the query...
		m_Log.logDebug(" executing query: "+strHtsProductSourceQuery, 1);
		m_Log.logDebug("With values: " + hts_Desc_Rec.toString(), 15);
		Vector aHtsReclist = null;
		aHtsReclist = TradeSphere.runSelectSql(strHtsProductSourceQuery, hts_Desc_Rec, p_connection);
		if ((aHtsReclist != null) && aHtsReclist.size() > 0) {
			// Read record and return htsDesc which would be updated in ems_exptx_itm table..
			DBRecord htsDescRec = (DBRecord) aHtsReclist.elementAt(0);
			htsDesc = (String) htsDescRec.GetColumnValueConvertNull("hts_desc");
		}
		m_Log.logDebug("htsDesc retrieved from ems_prod_ctry: " + htsDesc, 15);
		return htsDesc;
	}
	
	private String getHtsDescFromCtry(String srcHtsNum, String strCtryCode, EntityConnection p_connection) throws Exception{
		String description = "";
		m_Log.logDebug(" creating query to retrieve data from ems_ctry_hts :", 1);

		String strHtsDescSourceQuery = "Select description from ems_ctry_hts "
			+ " where hts_num = :hts_num  and ctry_code = :ctry_code and sub_org = :sub_org " +
			"and (deactivate_flg = 'N' or deactivate_flg is null) and (imp_only_flg = 'N' or imp_only_flg is null) " +
			"and (effective_beg_date <= SYSDATE AND effective_end_date >= SYSDATE)";

		// Passing parameters...
		DBRecord hts_Desc_Rec = new DBRecord("ems_ctry_hts");
		hts_Desc_Rec.SetColumnValue("hts_num", srcHtsNum);
		hts_Desc_Rec.SetColumnValue("ctry_code", strCtryCode);
		hts_Desc_Rec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		// Executing the query...
		m_Log.logDebug(" executing query: "+strHtsDescSourceQuery, 1);
		m_Log.logDebug("With values: " + hts_Desc_Rec.toString(), 15);
		Vector aHtsReclist = null;
		aHtsReclist = TradeSphere.runSelectSql(strHtsDescSourceQuery, hts_Desc_Rec, p_connection);
		if ((aHtsReclist != null) && aHtsReclist.size() > 0) {
			// Read record and return description which would be updated in ems_exptx_itm table..
			DBRecord htsDescRec = (DBRecord) aHtsReclist.elementAt(0);
			description = (String) htsDescRec.GetColumnValueConvertNull("description");
		}
		m_Log.logDebug("description retrieved from ems_ctry_hts: " + description, 15);
		return description;
	}
	
	//SIR#0017 - End
}

