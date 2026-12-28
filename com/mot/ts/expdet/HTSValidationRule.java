package com.mot.ts.expdet;
import java.util.Vector;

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
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;

/**
 * <pre>
 *  This rule will be configured to run on both order and shipment policies 
 *  and will verify that a valid HTS number exists for the transaction line items.
 *  the message id 9001 is sent, if the line item(s) has not HTS number or 
 *  if it is not valid..  
 *  
 *  <b>Log group:</b> <Mot_HTS_validation_rule, mot_htsvr> <b>Log level:</b> 1
 *
 *  <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/25/2006   Initial creation
 *    khw743	  10/19/2011   Added logic to skip validation based on item ref SKIP_HTS
 *    bmwt63	  06/19/2012   RFC#60050 - Added logic to run rule based on exporter partner country code
 *    bmwt63	  07/02/2012   QC 11238 - Skip item when INTANGIBLE_FLG is set to Y
 * <pre>
 * 
 */



public class HTSValidationRule extends GenericRule 
{
	
	private static String m_ClassName = HTSValidationRule.class.getName();

	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.HTS_VAL_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}
	
	//Default constructor...
	public HTSValidationRule() throws Exception 
	{
		super();
	}

    /**
     * Invokes the rule for a given transaction for Orders and Shipments
	 * @param parameters the transaction to run
	 */

	public void RuleInvoke(ComplianceEngineInvocationParameters theParameters) throws Exception {
		//Method name
		String methodName = "RuleInvoke()";
		
		GenericDeterminationParameters aParams = (GenericDeterminationParameters) theParameters;
		EntityContainer aContainer;
		EntityConnection aConnection;
		ComplianceEngineInvocationResults aResults;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		StandardizedExecutionInfo aStdExecInfo;
		Vector exptxItms = new Vector();
		StopWatch timer = new StopWatch();


		// Get a reference to the followng objects
		// - policy execution results object
		// - result set object for this ule
		// - target transaction container
		// - reserved database connection
		// - standard execution info object
		
		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aConnection = aParams.GetConnection();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);
		
		String strRefNum;

		try {
			//Logging.. 
			m_Log.logEntry(methodName, 1);
			
			timer.start();
			String[] aMsgParams;
			DBRecord aEmsExptxRec = null;
			int aSetId;

			//create record in rex table; if TRUE delete previous rex record for rule
			aRuleExecInfo.CreateRex(true);
			
			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name", MotProperties.HTS_VAL_RULE_DESC);
										
			// obtain set_id to use for messages (order - 40006, shipment -  40007)
			aSetId = ECUtils.GetSetID((String)aContainer.GetKey().GetColumnValue("exptx_type"));
								
			// get header record
            aEmsExptxRec = (DBRecord)aContainer.GetRecordsByTableName("ems_exptx").elementAt(0);

            m_Log.logDebug("Running HTS Validation rule for :" + aEmsExptxRec.GetKey().toString(), 1);
            
			//Get records from Item table...
			exptxItms = aContainer.GetRecordsByTableName("ems_exptx_itm");

			
			if (exptxItms == null || exptxItms.size() == 0) 
			{
				//Create Rex message
				//Rule will fail with message 9000 if there are no line items
				
				aMsgParams = new String[3];
				aMsgParams[0] = (String)aEmsExptxRec.GetColumnValue("exptx_num");
				aMsgParams[1] = (String)aEmsExptxRec.GetColumnValue("exptx_type");
				aMsgParams[2] = (String)aEmsExptxRec.GetColumnValue("sub_org");
				
				//Create rex message and stop execution...
				aRuleExecInfo.CreateRexMessage(aSetId, MotProperties.MSG_ID_9000,aContainer.GetKey(), aMsgParams);
			
				return;
			}

			for (int i = 0; i < exptxItms.size(); i++) {
				
				//Get  record from ems_exptx_itm table.. 
				DBRecord ems_exptx_itm = (DBRecord) exptxItms.elementAt(i);
				
				//RFC#60050 - Start
				//Get the Exporter country for the line item
				String exporterCountry = BusinessUtil.getExporterCtry(ems_exptx_itm, aContainer, m_Log);
                if(exporterCountry == null){
					//aRuleExecInfo
					BusinessUtil.handleRexMsg(aSetId, 9025, ems_exptx_itm, aRuleExecInfo,  aContainer, m_Log);
					continue;
				}
				m_Log.logDebug("Exporter Country: " + exporterCountry, 5);
				
				//If Exporter Country is US
				if(exporterCountry.equals(MotProperties.CTRY_CODE_US)) {
				//RFC#60050 - End
					
					//Logic to skip the validation based on item ref SKIP_HTS
					m_Log.logDebug("Processing item: " + ems_exptx_itm.GetKey().toString(), 10);
					
					//Check if SKIP_HTS item ref is set to Y
					strRefNum = BusinessUtil.getItemRefNum("SKIP_HTS", ems_exptx_itm, aContainer, m_Log);
					if (strRefNum != null && strRefNum.equalsIgnoreCase("Y")) {
						m_Log.logDebug("SKIP_HTS set to Y for item, HTS validation will be skipped: " + ems_exptx_itm.GetKey().toString(), 5);
						continue;
					}
					//Added for INTANGIBLE_FLG -- QC 11238
					boolean isIntangible = BusinessUtil.isIntangible(ems_exptx_itm, aContainer, m_Log);
					if(isIntangible){
						m_Log.logDebug("INTANGIBLE_FLG set to Y for item, HTS validation will be skipped: " + ems_exptx_itm.GetKey().toString(), 5);
						continue;
					}
					//QC 11238 - End

					Object temp = ems_exptx_itm.GetColumnValue("hts_num");
					String strHTS_NUM = null;
					//If not entered value for hts_num field 
					if (temp == null || ((String)temp).trim().length() == 0) {
						//Create Rex message --9001
						handleMsg9001(ems_exptx_itm, aSetId,aRuleExecInfo);
					} else {
						//Get the HTS_NUM value from the line item...
						strHTS_NUM = (String)ems_exptx_itm.GetColumnValue("hts_num");

						m_Log.logDebug("Validating HTS: " + strHTS_NUM, 5);

						boolean isValidHTS = false;
						isValidHTS = selectHtsRecord(strHTS_NUM, aConnection);

						if (!isValidHTS) {
							//Create Rex message --9001
							m_Log.logDebug("Not a valid HTS: " + strHTS_NUM, 1);
							handleMsg9001(ems_exptx_itm, aSetId,aRuleExecInfo);
						}
					}
				//RFC#60050 - Start
				} //End If Exporter Country is US
				//RFC#60050 - End
			}
			
		} catch (Exception e) 
		{

			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			// Set the rule status based on whether any individual records
			// failed a validation
			aRuleExecInfo.SetRuleStatus();
			//Stop timer
			timer.stop();
			//Logging...
			m_Log.logPerform("Total time to run HTS Validation rule ", timer,1);
			m_Log.logExit(methodName, 1);


		}
	}
	/**
	 * Method used to check if the hts_num assigned to the line item is valid..
	 * it returns true if it find it, and false if it is not valid..
	 * @return
	 * returns true if the hts number is valid
	 * 		   false if it is not valid or not hts number on line item..
	 */
	private boolean selectHtsRecord(String p_htsNum, 
								 EntityConnection pConnection)throws Exception
	{
		//Select data from ems_ctry_hts table..
		Vector aResultsList = null;
		boolean blnFound = false;
		//logging..
		String methodName = "SelectHtsRecord";
		//logging...
		m_Log.logEntry(methodName, 1);
		
		//Creating the query...
		String stremsctryhtsQuery = "Select hts_num " +
									" from ems_ctry_hts " +
				 				    " where sub_org = :sub_org" +
				 				    " and ctry_code = 'US'" +
				 				    " and hts_num = :hts_num" +
				 				    " and (deactivate_flg is null or deactivate_flg = 'N')" +
				 				    " and (imp_only_flg = 'N' or imp_only_flg is null)" +
				 				    " and (effective_beg_date <= sysdate" +
				 				    " and effective_end_date >= sysdate)";
				 				    
		
		DBRecord aemsctryhtsRec = new DBRecord("ems_ctry_hts");		 				   
		aemsctryhtsRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		aemsctryhtsRec.SetColumnValue("hts_num", p_htsNum);
		
		m_Log.logDebug("Query to validate HTS: " + stremsctryhtsQuery, 65);
		
		//Executing the query...
		aResultsList = TradeSphere.runSelectSql(stremsctryhtsQuery, aemsctryhtsRec,
												pConnection);
		

		if (aResultsList == null || aResultsList.isEmpty()== true)
		{
			// ctry_code on ultimate consignee is not valid
			blnFound = false;
		}
		else
		{
			blnFound = true;
		}
		//logging...
		m_Log.logExit(methodName, 1);
		
		return blnFound;
		
	}
	/**
	* Method to create rex message for each line item that has not hts_num or has 
	* hts_num not valid...
	* @throws
	* exception if any problem raises when writting on ems_exptx_rex_msg table  (message id 9001)...
	*/
	private void handleMsg9001(
			DBRecord pEmsExptxItmRec,
			int pSetId,
			RuleExecutionInfo pRuleExecInfo) throws Exception
		{
			String[] aMsgParams;		
			DBRecordKey anEmsExptxItmKey;
			//method name
			String methodName = "handleMsg9001()";
			//logging
			m_Log.logEntry(methodName, 1);
			//Place holders Item number, Product_id, and HTS Number (if it exists)...
			aMsgParams = new String[3];
			aMsgParams[0] = (String)pEmsExptxItmRec.GetColumnValueConvertNull("item_num");
			aMsgParams[1] = (String)pEmsExptxItmRec.GetColumnValueConvertNull("prod_id");
			aMsgParams[2] = (String)pEmsExptxItmRec.GetColumnValueConvertNull("hts_num");
			if (pEmsExptxItmRec != null)
			{
				//Get item key
				anEmsExptxItmKey = pEmsExptxItmRec.GetKey();
				//Create rex message record..
				pRuleExecInfo.CreateRexMessage(pSetId, MotProperties.MSG_ID_9001, anEmsExptxItmKey, aMsgParams);
				//logging...
				m_Log.logExit(methodName, 1);
			}
		}
}//End class



