/*
***********************************************************************************
*                                                                                 *
*  Copyright 2005, Vastera, Inc.           Company Proprietary and Confidential   *
*                                                                                 *
***********************************************************************************
*
*  This file is intended for Vastera internal use only.  Do not modify this file.
*
*  File Name:  $Workfile:   USStateDepartmentLicenseRule.java  $
*  File Path:  $Archive:   P:/archives/Tradesphere_exporter/archives/Development/java_source/vastera/exportcompliance/us/USStateDepartmentLicenseRule.java-arc  $
*  Revision Number:  $Revision:   1.9  $
*  Revision Date:  $Date:   Aug 08 2005 15:47:30  $
*
***********************************************************************************
*/


package vastera.exportcompliance.us;

/**
 *
 * @author  VladimirI
 */
import java.util.*;
import org.w3c.dom.*;

import vastera.core.utils.*;
import vastera.complianceengine.*;
import vastera.genericcompliance.*;
import vastera.genericcompliance.results.*;
import vastera.genericrepository.*;
import vastera.core.entitymanagement.*;
import vastera.exportcompliance.*;
import vastera.partneradmin.PartnerTypeDescriptor;

/**
 ************************************************************************************
 * <P>
 * </P>
 ************************************************************************************
 */
public class USStateDepartmentLicenseRule extends GenericRule
{
    public static final int MSG_NO_COUNTRY_CODE = 1450;
    public static final int MSG_NO_ULTIMATE_CONSIGNEE = 1451;
    public static final int MSG_NO_EXPORTER = 1453;
    public static final int MSG_ECCNUM_MISSING = 1454;
    public static final int MSG_NOT_VALID_ECCNUM = 1455;
    public static final int MSG_NO_VALID_LICENSE = 1456;
    public static final int MSG_NO_RESOURCE_PARTNER = 1457;
    public static final int MSG_LICENSE_REQUIRED = 1458;
    public static final int MSG_INCOMPLETE_COMPLIANCE_DATA = 1459;
    private static final String CLASS_NAME = USStateDepartmentLicenseRule.class.getName();
    private static final String COUNTRY_CODE_VALUE_US = "US";
    private static final String LGA_CODE_VALUE = "DDTC";
    private static final String CTL_CODE_VALUE = "EMBARGO";
     public USStateDepartmentLicenseRule() throws Exception
    {
    }

    /**
     ************************************************************************************
     * <P>
     * </P>
     *
     * @param <B><I>theParameters</I></B>       The policy/rule invocation parameters
     ************************************************************************************
     */
     public void RuleConfigure(Element theCompEngRuleCfg)
        throws Exception
    {
        super.RuleConfigure(theCompEngRuleCfg);
    }
    /**
     ************************************************************************************
     * <P>
     * </P>
     *
     * @param <B><I>theParameters</I></B>       The policy/rule invocation parameters
     ************************************************************************************
     */
    public void RuleInvoke(ComplianceEngineInvocationParameters theParameters)
        throws Exception
    {
        GenericDeterminationParameters      aParams = (GenericDeterminationParameters)theParameters;
        EntityContainer                     aContainer;
        EntityConnection                    aConnection;
        ComplianceEngineInvocationResults   aResults;
        ComponentInvocationResultSet        aResultSet;
        RuleExecutionInfo                   aRuleExecInfo;
        StandardizedExecutionInfo           aStdExecInfo;

        PartnerTypeDescriptor aUltConsPtnrTypeDesc = null;
        PartnerTypeDescriptor aExporterPtnrTypeDesc = null;
        DBRecord aUltConsRecord;
        DBRecord aExporterRecord;
        DBRecordKey aExptxKey = null;
        String aExpCtryCode = null;
        String aUCCtryCode = null;
        String aLgaCode = null;
        Vector aVItemRecords;
        DBRecord aItemRecord;
        DBRecordKey aItemCtryRecordKey;
        DBRecord aItemCtryRecord;
        boolean aContinueItemCheck = true;
		ExportTransactionPartnerManager aTransPtnrMgr;
		DBRecord dbrUltConsEmsExptxPtnr;
		DBRecord dbrExporterEmsExptxPtnr;
		
        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + " .RuleInvoke",SystemLogData.GROUP_EXPORT_COMPLIANCE);
        StopWatch oSW = new StopWatch();
        oSW.Fire();

        // Get a reference to the followng objects
        //      - policy execution results object
        //      - result set object for this ule
        //      - target transaction container
        //      - reserved database connection
        //      - standard execution info object

        aResults = aParams.GetResults();
        aResultSet = aResults.CreateResultSet(this.RuleGetId(), RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
        aResultSet.SetResultSetCreator(this);
        aContainer = aParams.GetTransactionContainer();
        aConnection = aParams.GetConnection();
        aStdExecInfo = aParams.GetStandardizedExecutionInfo();
        aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);
		aTransPtnrMgr = ExportTransactionPartnerManager.GetTransactionPartnerManager(aParams);

        try
		{
            aRuleExecInfo.CreateRex(true);
            aExptxKey = (DBRecordKey)(aContainer.GetKey());

            //Checking Ultimate Consignee Parner
            if (aTransPtnrMgr.IsUltimateConsigneeSpecified() == false)
            {
				aUltConsPtnrTypeDesc = ECUtils.getUltimateConsignee();
                ECUtils.CreateRexMessage(aRuleExecInfo, ECUtils.GetSetID((String)aExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_NO_ULTIMATE_CONSIGNEE, aExptxKey,
                                new Object[]{aUltConsPtnrTypeDesc.partnerType});

                return;
            }

            //Checking Exporter Parner
	    if (aTransPtnrMgr.IsExporterSpecified() == false)
            {
				aExporterPtnrTypeDesc = ECUtils.getExporter();
                ECUtils.CreateRexMessage(aRuleExecInfo, ECUtils.GetSetID((String)aExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_NO_EXPORTER, aExptxKey,
                                new Object[]{aExporterPtnrTypeDesc.partnerType});
                return;
            }
            dbrExporterEmsExptxPtnr = aTransPtnrMgr.GetExporter(aExptxKey.GetKey());
            if (dbrExporterEmsExptxPtnr == null)
            {
                aExporterPtnrTypeDesc = ECUtils.getExporter();
                ECUtils.CreateRexMessage(aRuleExecInfo, ECUtils.GetSetID((String)aExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_NO_EXPORTER, aExptxKey,
                                new Object[]{aExporterPtnrTypeDesc.partnerType});
                return;
            }
            //TSELogMgr.WriteDebugToLog(CLASS_NAME + " dbrExporterEmsExptxPtnr  " + dbrExporterEmsExptxPtnr, SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            aExpCtryCode = (String)dbrExporterEmsExptxPtnr.GetColumnValue("ctry_code");
            if ((aExpCtryCode == null || (aExpCtryCode.equals(""))) || (!ECUtils.ValidateCountry(aConnection , aExpCtryCode ,(String)aExptxKey.GetColumnValue("sub_org"))))
            {
                   ECUtils.CreateRexMessage(aRuleExecInfo, ECUtils.GetSetID((String)aExptxKey.GetColumnValue("exptx_type")),
			USStateDepartmentLicenseRule.MSG_NO_COUNTRY_CODE, dbrExporterEmsExptxPtnr.GetKey(),
                        new Object[]{aExpCtryCode , (String)dbrExporterEmsExptxPtnr.GetColumnValue("ptnr_id"),
			(String)dbrExporterEmsExptxPtnr.GetColumnValue("ptnr_type")});
                        return;
            }
            aVItemRecords = aContainer.GetChildRecords(aExptxKey ,"ems_exptx_itm");
			//For each Transaction Item check ItmCtry Records
            for(int i = 0; i < aVItemRecords.size(); i++)
            {
				// reset this each time
				aExpCtryCode = null;
				aUCCtryCode = null;
				aItemRecord = (DBRecord)aVItemRecords.elementAt(i);
				// get the current ult cons record for this item and validate
				// the country code
				dbrUltConsEmsExptxPtnr = aTransPtnrMgr.GetUltimateConsignee(aItemRecord.GetKey());
                    if (dbrUltConsEmsExptxPtnr == null)
                    {
                        aUltConsPtnrTypeDesc = ECUtils.getUltimateConsignee();
                        ECUtils.CreateRexMessage(aRuleExecInfo, ECUtils.GetSetID((String)aExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_NO_ULTIMATE_CONSIGNEE, aItemRecord.GetKey(),
                                new Object[]{aUltConsPtnrTypeDesc.partnerType});
                        continue;
                    }
                    aUCCtryCode = (String)dbrUltConsEmsExptxPtnr.GetColumnValue("ctry_code");
                    if ((aUCCtryCode == null || (aUCCtryCode.equals(""))) || (!ECUtils.ValidateCountry(aConnection , aUCCtryCode ,(String)aExptxKey.GetColumnValue("sub_org"))))
                    {
                        ECUtils.CreateRexMessage(aRuleExecInfo, ECUtils.GetSetID((String)aExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_NO_COUNTRY_CODE, dbrUltConsEmsExptxPtnr.GetKey(),
                                new Object[]{aUCCtryCode , (String)dbrUltConsEmsExptxPtnr.GetColumnValue("ptnr_id"), 
								(String)dbrUltConsEmsExptxPtnr.GetColumnValue("ptnr_type")});
                        continue;
                    }
				
				// get the current exporter record for this item and validate
				// the country code
                    aItemCtryRecordKey = new DBRecordKey();
                    aItemCtryRecordKey.SetTableName("ems_exptx_itm_ctry");
                    aItemCtryRecordKey.SetColumnValues(aItemRecord.GetKey(), false, true);
                    aItemCtryRecordKey.SetColumnValue("ctry_code", USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US);
                    aItemCtryRecord = aContainer.FindRecord(aItemCtryRecordKey);
                    if(aItemCtryRecord != null)
                    {
                    	
                    	aLgaCode = (String)aItemCtryRecord.GetColumnValue("lga_code");
                        if((aLgaCode != null) && (aLgaCode.equals(USStateDepartmentLicenseRule.LGA_CODE_VALUE)))
                        {
                        	//Does exists ItmCtry Records where ctry_code = 'US' and lga_code  = 'DDTC'?
                        	//If Yes Check Country Control License Decision
                        	// need to do this here since we could have different ult cons partner
                        	// records per line item
                            aContinueItemCheck = CountryControlLicenseDecision(aRuleExecInfo, aContainer, aExptxKey, aExpCtryCode, dbrUltConsEmsExptxPtnr,aItemRecord);
                            
                            //If  Country Control License Decision pass Contionue with CheckItems
                            if(aContinueItemCheck)
                            {
                                 CheckItems(aItemCtryRecord,aContainer,aExptxKey,aRuleExecInfo);
                            }
                        }
                   }
            }

            
        }
        catch (Exception e)
        {
            aResultSet.AddUnexpectedException(e);
        }
        finally{
            oSW.Split();
            aRuleExecInfo.SetRuleStatus();
            TSELogMgr.WritePerformanceToLog(CLASS_NAME + " :RuleInvoke", "Total Time for Execution ", 20, oSW, SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :RuleInvoke",20,SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
     }
	
    //CheckItems for each ItemCtry Record where ctry_code = 'US' and lga_code  = 'DDTC'?
     private void CheckItems(DBRecord pItemCtryRecord,
                           EntityContainer pContainer,
                           DBRecordKey pExptxKey,
                           RuleExecutionInfo pRuleExecInfo) throws Exception {
         DBRecord aItmRecord;
         EntitySQLDescriptor aSqlRetrievedValues;
         EntitySQLInput aSqlInput;
         Vector aVResults = null;
         String aSubOrg = null;
         String aEccnNum;
         StringBuffer aBuffer;

          TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". CheckItems",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
          try{

                    aItmRecord = pContainer.FindRecord(pItemCtryRecord.GetParentKey("ems_exptx_itm"));


                    aEccnNum = (String)pItemCtryRecord.GetColumnValue("eccn_num");
                    if(aEccnNum != null && !aEccnNum.equals(""))
                    {
                            if(EntityManager.IsSubOrgEnabled(pContainer.GetPreferredConnection().GetSchemaId(), "ems_ctry_eccn") == false)
                            {
                                aSubOrg = EntityManager.SUB_ORG_DEFAULT_VALUE;
                            }
                            else
                            {
                                aSubOrg =(String)pExptxKey.GetColumnValue("sub_org");
                            }
                            aBuffer = new StringBuffer();
                            aBuffer.append("select count(*) count from ems_ctry_eccn ");
                            aBuffer.append("where ctry_code = ? and sub_org = ? ");
                            aBuffer.append("and eccn_num = ? and lic_ga_code = ? ");
                            aSqlRetrievedValues = new EntitySQLDescriptor(aBuffer.toString());

                            aSqlInput = new EntitySQLInput(4);
                            aSqlInput.SetColumnValue(1, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US);
                            aSqlInput.SetColumnValue(2, aSubOrg);
                            aSqlInput.SetColumnValue(3, aEccnNum);
                            aSqlInput.SetColumnValue(4, USStateDepartmentLicenseRule.LGA_CODE_VALUE);


                            aVResults = EntityManager.ExecuteQuerySelect(aSqlRetrievedValues, aSqlInput, pContainer.GetPreferredConnection());
                            if (aVResults != null || aVResults.size() > 0)
                            {
                                Number aCount = ((Number)((DBRecord)aVResults.elementAt(0)).GetColumnValue("count"));
                                if (aCount != null && aCount.intValue() > 0)
                                {
                                    CheckItemLicense(aItmRecord,pContainer,pRuleExecInfo, pExptxKey);
                                }
                                else
                                {
                                    ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                                        USStateDepartmentLicenseRule.MSG_NOT_VALID_ECCNUM, pItemCtryRecord.GetKey(),
                                        new Object[]{(String)aItmRecord.GetColumnValue("item_num"),aEccnNum});
                                }
                          }
                          else
                          {
                                  ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                                    USStateDepartmentLicenseRule.MSG_NOT_VALID_ECCNUM, pItemCtryRecord.GetKey(),
                                    new Object[]{(String)aItmRecord.GetColumnValue("item_num"),aEccnNum});
                          }
                   }
                   else
                   {
                   ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_ECCNUM_MISSING, pItemCtryRecord.GetKey(),
                                new Object[]{(String)aItmRecord.GetColumnValue("item_num")});

                    }
          }
          catch(Exception e){
            TSELogMgr.WriteDebugToLog(CLASS_NAME + " CheckItems Exception ocured in CheckItemLicense  " , SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            e.printStackTrace();
            throw e;
          }

         TSELogMgr.WriteMethodExitToLog(CLASS_NAME + ". CheckItems",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
    }

    private void CheckItemLicense(DBRecord pItmRecord ,
                                  EntityContainer pContainer,
                                  RuleExecutionInfo pRuleExecInfo,
                                  DBRecordKey pExptxKey)throws Exception
    {

         DBRecord aItemLdRecord ;
         Vector aItemLdRecords;
         String aUserDecision;
         String aLicAplied;
         String aLdCtryCode;
         Vector aItmLdLicRecords;
         DBRecord aItmLdLicRecord;
         DBRecord aItmLdRecordUpdate;
         boolean aIsLicApplied = false;
         boolean aUpdateInsertLd = true;
         
         TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + " CheckItemLicense",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
         try{
            aItemLdRecords = pContainer.GetChildRecords(pItmRecord.GetKey() , "ems_exptx_itm_ld");
            for (int p = 0; p < aItemLdRecords.size(); p++)
            {
            	
                aItemLdRecord = (DBRecord)aItemLdRecords.elementAt(p);
                aUserDecision = (String)aItemLdRecord.GetColumnValue("user_lic_reqd_ind");
                aLdCtryCode = (String)aItemLdRecord.GetColumnValue("ctry_code");
                
                //Bojana: if license is created and created by is not set
                String aCreatedBy = (String)aItemLdRecord.GetColumnValueConvertNull("created_by");
                if(aCreatedBy.equals(""))
                {
                	aItemLdRecord.SetColumnValue("created_date",new java.util.Date(System.currentTimeMillis()));
                	aItemLdRecord.SetColumnValue("created_by",ECConstants.EXP_DET_PROCESS_NAME);
                }
                
                
                if(aLdCtryCode.equals(USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US))
                {
                	
                    aUpdateInsertLd = false;
                    if ((aUserDecision == null) || (aUserDecision.equals("")))
                    {
                    	
                        ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                            USStateDepartmentLicenseRule.MSG_NO_VALID_LICENSE, aItemLdRecord.GetKey(),
                            new Object[]{(String)pItmRecord.GetColumnValue("item_num"),(String)pItmRecord.GetColumnValue("prod_id")});
                        
                        LicDecisionMgr.SetLicDecision(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
                                ECConstants.LIC_CAT_LICENSE,
                                ECConstants.LIC_DECISION_LIC_REQ);  
                        
                    }
                    else if(aLdCtryCode.equals(USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US)&&
                        (aUserDecision != null) && !(aUserDecision.equals("NLR")))

                    {
                    	
	                    aItmLdLicRecords = pContainer.GetChildRecords(aItemLdRecord.GetKey(), "ems_exptx_itm_ld_lic");
	                    for(int j = 0; j < aItmLdLicRecords.size(); j++)
	                    {
	                    	
	                    	
	                            aItmLdLicRecord = (DBRecord)aItmLdLicRecords.elementAt(j);
	                            aLicAplied = (String)aItmLdLicRecord.GetColumnValue("lic_applied");
	                            if((aLicAplied != null) && !(aLicAplied.equals("")))
	                            {
	                            	//Nikola added - BUG disappearing system license
	                            	LicDecisionMgr.SetLicDecision(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
	                                        ECConstants.LIC_CAT_LICENSE,
	                                        ECConstants.LIC_DECISION_LIC_REQ);
	                            	
	                                aIsLicApplied = true;
	                            }
	                    }
	                    if(!aIsLicApplied)
	                    {
	                        ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
	                         USStateDepartmentLicenseRule.MSG_NO_VALID_LICENSE, aItemLdRecord.GetKey(),
	                         new Object[]{(String)pItmRecord.GetColumnValue("item_num"),(String)pItmRecord.GetColumnValue("prod_id")});
	                        //Nikola added - BUG disappearing system license
	                        LicDecisionMgr.SetLicDecision(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
	                                ECConstants.LIC_CAT_LICENSE,
	                                ECConstants.LIC_DECISION_LIC_REQ);
	                    }
                   }
                    //Nikola added - BUG disappearing system license
                    //need to handle case when User decision is NLR
                    else if(aLdCtryCode.equals(USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US)&&
                            (aUserDecision != null) && (aUserDecision.equals("NLR")))
                    {
                    	LicDecisionMgr.SetLicDecision(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
                                ECConstants.LIC_CAT_LICENSE,
                                ECConstants.LIC_DECISION_LIC_REQ);
                    }
              }


            }
            if (aUpdateInsertLd)
              {
            	//Bojana - BUG Created By & Date being blank
            	 LicDecisionMgr.CreateLDRec(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
            			ECConstants.LIC_CAT_LICENSE, ECConstants.LIC_DECISION_LIC_REQ);
            	 
                 ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                            USStateDepartmentLicenseRule.MSG_NO_VALID_LICENSE, pItmRecord.GetKey(),
                            new Object[]{(String)pItmRecord.GetColumnValue("item_num"),(String)pItmRecord.GetColumnValue("prod_id")});
            
              }

         }
         catch(Exception e){
            TSELogMgr.WriteDebugToLog(CLASS_NAME + " CheckItemLicense Exception ocured in CheckItemLicense  " , SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            e.printStackTrace();
            throw e;
         }
         TSELogMgr.WriteMethodExitToLog(CLASS_NAME + ". CheckItemLicense",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
    }

	 private boolean CountryControlLicenseDecision(RuleExecutionInfo pRuleExecInfo,
                                              EntityContainer pContainer,
                                              DBRecordKey pExptxKey,
                                              String pCtryCode,
                                              DBRecord pUltConsRecord,
                                              DBRecord aItemRecord ) throws Exception
    {
		 
        String aPtnrId;
        String aUltimateConsType;
        String aPtnrCtlValue = null;
        String aUCCtryCode;
        String aExptxPtnrCtlValue = null;
        String aCtryCtlValues = null;
        DBRecord aPtnrExpRecord;
        boolean aContinueItem = true;
        boolean aCreateItemsRexMessage = false;

        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". CountryControlLicenseDecision",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        try{
                aUltimateConsType = (String)pUltConsRecord.GetColumnValue("ptnr_type");
                aUCCtryCode = (String)pUltConsRecord.GetColumnValue("ctry_code");
                aPtnrId = (String)pUltConsRecord.GetColumnValue("ptnr_id");
            	aExptxPtnrCtlValue = FindExptxPtnrCtlValue(pUltConsRecord ,pContainer);
                if (!FindResourcePartner(aPtnrId,aUltimateConsType,pContainer,pExptxKey))
                {
                                    ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                                        USStateDepartmentLicenseRule.MSG_NO_RESOURCE_PARTNER, pUltConsRecord.GetKey(),
                                        new Object[]{ aUltimateConsType});
                                        aContinueItem = false;
                }
                else
                {
                	
                    if (aExptxPtnrCtlValue != null && aExptxPtnrCtlValue.equals("Y"))
                    {
                    	
                        aCreateItemsRexMessage = true;
                        aContinueItem = false;
                    }
                    else if (aExptxPtnrCtlValue == null)
                    {
                    	
                        aPtnrCtlValue = FindPtnrCtlValue(aPtnrId, aUltimateConsType,pContainer, pExptxKey);
                        if (aPtnrCtlValue != null && aPtnrCtlValue.equals("Y"))
                        {
                        	
                            aCreateItemsRexMessage = true;
                            aContinueItem = false;
                        }
                        else if(aPtnrCtlValue == null)
                        {
                        	
                            aCtryCtlValues = FindCtryCtlValue(aUCCtryCode, pContainer, pExptxKey);
                            if (aCtryCtlValues == null || aCtryCtlValues.equals(""))
                            {
                            	
                           
                                ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                                USStateDepartmentLicenseRule.MSG_INCOMPLETE_COMPLIANCE_DATA, pUltConsRecord.GetKey(),
                                new Object[]{aPtnrId, aUltimateConsType, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US});
                                aContinueItem = false;
                            }
                            else if (aCtryCtlValues.equals("Y"))
                            {
                            	
                                aCreateItemsRexMessage = true;
                                aContinueItem = false;
                            }
                        
                        }
                    }
                }
                if (aCreateItemsRexMessage)
                {
                    CreateItemsRexMessage(pContainer ,pRuleExecInfo, pExptxKey, aPtnrId, aItemRecord);
                }
                return aContinueItem;
        }

        catch (Exception e)
        {
             TSELogMgr.WriteDebugToLog(CLASS_NAME + " CountryControlLicenseDecision Exception ocured in CheckItemLicense  " , SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            e.printStackTrace();
            throw e;
        }
        finally{
        TSELogMgr.WriteMethodExitToLog(CLASS_NAME + ". CountryControlLicenseDecision",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
    }

	private boolean FindResourcePartner(String pPtnrId ,
                                      String pUltimateConsType ,
                                      EntityContainer pContainer,
                                      DBRecordKey pExptxKey) throws Exception{

        EntitySQLDescriptor aSqlRetrievedValues;
        EntitySQLInput aSqlInput;
        String aSubOrg = null;
        Vector aVResults;
        StringBuffer aBuffer;
        Number aCount;
        boolean aFindPtnr = false;

        try{
            TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". FindResourcePartner",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            if(EntityManager.IsSubOrgEnabled(pContainer.GetPreferredConnection().GetSchemaId(), "ems_ptnr") == false)

            {
                  aSubOrg = EntityManager.SUB_ORG_DEFAULT_VALUE;
            }
             else
             {
                  aSubOrg =(String)pExptxKey.GetColumnValue("sub_org");
            }

            aBuffer = new StringBuffer();
            aBuffer.append("select count(*) count from ems_ptnr ");
            aBuffer.append("where ptnr_id = ? and ptnr_type = ? and sub_org = ?");

            aSqlRetrievedValues = new EntitySQLDescriptor(aBuffer.toString());
         //aSqlRetrievedValues = new EntitySQLDescriptor("select * from ems_ptnr where ptnr_id = ? and ptnr_type = and sub_org = ?");

            aSqlInput = new EntitySQLInput(3);
            aSqlInput.SetColumnValue(1, pPtnrId);
            aSqlInput.SetColumnValue(2, pUltimateConsType);
            aSqlInput.SetColumnValue(3, aSubOrg);
            aVResults = EntityManager.ExecuteQuerySelect(aSqlRetrievedValues, aSqlInput, pContainer.GetPreferredConnection());


            if (aVResults != null || aVResults.size() > 0) {
                aCount = ((Number)((DBRecord)aVResults.elementAt(0)).GetColumnValue("count"));
                 if (aCount != null && aCount.intValue() > 0) {
                    aFindPtnr = true;
                }

            }
           return aFindPtnr;
        }

        catch(Exception e){
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " : FindResourcePartner Exception occured",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
             e.printStackTrace();
            throw e;
        }
        finally{
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :FindResourcePartner",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
    }
         private String FindCtryCtlValue(String pUCCtryCode,
                                   EntityContainer pContainer,
                                   DBRecordKey pExptxKey)throws Exception
    {
        EntitySQLDescriptor aSqlRetrievedValues;
        EntitySQLInput aSqlInput;
        String aSubOrg = null;
        String aCtlValue = null;
        StringBuffer aBuffer;
        Vector aVResults;
        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". FindCtryCtlValue",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        try{
            if(EntityManager.IsSubOrgEnabled(pContainer.GetPreferredConnection().GetSchemaId(), "ems_ctry_ctl_exp") == false)

            {
                 aSubOrg = EntityManager.SUB_ORG_DEFAULT_VALUE;
            }
             else
             {
                  aSubOrg =(String)pExptxKey.GetColumnValue("sub_org");
            }
            aBuffer = new StringBuffer();
            aBuffer.append("select ctl_value from ems_ctry_ctl_exp ");
            aBuffer.append("where ctry_code = ?  and ");
            aBuffer.append("ctl_ctry = ? and ctl_code  = ? and sub_org = ? ");
            aSqlRetrievedValues = new EntitySQLDescriptor(aBuffer.toString());
            // aSqlRetrievedValues = new EntitySQLDescriptor("select ctl_value from ems_ctry_ctl_exp where ctry_code = ? and ctl_ctry = ? and ctl_code  = ? and sub_org = ? ");

            aSqlInput = new EntitySQLInput(4);
            aSqlInput.SetColumnValue(1, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US);
            aSqlInput.SetColumnValue(2, pUCCtryCode);
            aSqlInput.SetColumnValue(3, USStateDepartmentLicenseRule.CTL_CODE_VALUE);
            aSqlInput.SetColumnValue(4, aSubOrg);
            aVResults = EntityManager.ExecuteQuerySelect(aSqlRetrievedValues, aSqlInput, pContainer.GetPreferredConnection());
            if (aVResults != null && aVResults.size() > 0) {
                aCtlValue = (String)((DBRecord)aVResults.elementAt(0)).GetColumnValue("ctl_value");
                TSELogMgr.WriteDebugToLog("aCtlValue : " + aCtlValue, SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            }
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :FindCtryCtlValue ",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
        catch(Exception e)
        {
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :FindCtryCtlValue Exception occured",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
             e.printStackTrace();
            throw e;
        }
         return aCtlValue;
    }
	private String FindPtnrCtlValue(String pPtnrId,
                                  String pUltimateConsType,
                                  EntityContainer pContainer,
                                  DBRecordKey pExptxKey ) throws Exception{

        EntitySQLDescriptor aSqlRetrievedValues;
        EntitySQLInput aSqlInput;
        String aSubOrg = null;
        Vector aVResults;
        String aCtlValue = null;
        StringBuffer aBuffer;
        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". FindPtnrCtlValue",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        try{
            if(EntityManager.IsSubOrgEnabled(pContainer.GetPreferredConnection().GetSchemaId(), "ems_ptnr_ctl_exp") == false)

            {
                 aSubOrg = EntityManager.SUB_ORG_DEFAULT_VALUE;
            }
             else
             {
                  aSubOrg =(String)pExptxKey.GetColumnValue("sub_org");
            }
            aBuffer = new  StringBuffer();
            aBuffer.append("select ctl_value from ems_ptnr_ctl_exp ");
            aBuffer.append("where ptnr_id = ? and ptnr_type = ? and ");
            aBuffer.append("sub_org = ? and ctry_code = ? and ctl_code = ?");

            aSqlRetrievedValues = new EntitySQLDescriptor(aBuffer.toString());
        //aSqlRetrievedValues = new EntitySQLDescriptor("select ctl_value from ems_ptnr_ctl_exp where ptnr_id = ? and ptnr_type = ? and sub_org = ? and ctry_code = ? and ctl_code = ?");

            aSqlInput = new EntitySQLInput(5);
            aSqlInput.SetColumnValue(1, pPtnrId);
            aSqlInput.SetColumnValue(2, pUltimateConsType);
            aSqlInput.SetColumnValue(3, aSubOrg);
            aSqlInput.SetColumnValue(4, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US);
            aSqlInput.SetColumnValue(5, USStateDepartmentLicenseRule.CTL_CODE_VALUE);

            aVResults = EntityManager.ExecuteQuerySelect(aSqlRetrievedValues, aSqlInput, pContainer.GetPreferredConnection());
            if (aVResults != null && aVResults.size() > 0) {
                aCtlValue = (String)((DBRecord)aVResults.elementAt(0)).GetColumnValue("ctl_value");
                TSELogMgr.WriteDebugToLog("aCtlValue : " + aCtlValue, SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            }
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :FindPtnrCtlValue ",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
        catch(Exception e)
        {
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :FindPtnrCtlValue Exception occured",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
             e.printStackTrace();
            throw e;
        }
         return aCtlValue;

    }
	
   private String FindExptxPtnrCtlValue(DBRecord pUltConsRecord,
                                          EntityContainer pContainer ) throws Exception{
        DBRecordKey aPtnrExpRecordKey;
        DBRecord aPtnrExpRecord;
        String aCtlValue = null;
        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". FindExptxPtnrExpRecord",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        try{
            aPtnrExpRecordKey = new DBRecordKey();
            aPtnrExpRecordKey.SetTableName("ems_exptx_ptnr_exp");
            aPtnrExpRecordKey.SetColumnValues(pUltConsRecord.GetKey(), false, true);
            aPtnrExpRecordKey.SetColumnValue("ctl_code", USStateDepartmentLicenseRule.CTL_CODE_VALUE);
            aPtnrExpRecord = pContainer.FindRecord(aPtnrExpRecordKey);
            if (aPtnrExpRecord != null){
                aCtlValue = (String)aPtnrExpRecord.GetColumnValue("ctl_value");
            }
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + ". FindExptxPtnrExpRecord",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
            return aCtlValue;
        }
        catch(Exception e){
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :FindExptxPtnrExpRecord Exception occured",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
             e.printStackTrace();
            throw e;
        }
    }
	
    private void UpdateingItemLicense(EntityContainer pContainer,
                                    DBRecord pItmRecord)throws Exception{
        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". UpdateingItemLicense",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        
        DBRecord aItmLdRecordUpdate ;
        DBRecord aItmLdRecord;
        String aCtryCode;
        String aSysLicReqInd;
        Vector aItemLdRecords;
        boolean aUSRecordExist = true;
       
        try{
            aItemLdRecords = pContainer.GetChildRecords(pItmRecord.GetKey(),"ems_exptx_itm_ld");
            for(int i = 0; i < aItemLdRecords.size(); i++){
            	
                aItmLdRecord = (DBRecord)aItemLdRecords.elementAt(i);
                aCtryCode = (String)aItmLdRecord.GetColumnValue("ctry_code");
                if (aCtryCode.equals(USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US))
                {
                	
                    aUSRecordExist = false;
                    aSysLicReqInd = (String)aItmLdRecord.GetColumnValue("sys_lic_reqd_ind");
                    if(aSysLicReqInd == null || !aSysLicReqInd.equals(ECConstants.LIC_DECISION_LIC_REQ)){
                        LicDecisionMgr.SetLicDecision(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
                                ECConstants.LIC_CAT_LICENSE,
                                ECConstants.LIC_DECISION_LIC_REQ);
                    }
                }

            }
            if(aUSRecordExist){
            	//Bojana - BUG Created By & Date being blank
            	LicDecisionMgr.CreateLDRec(pItmRecord, pContainer, USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US, 
             			ECConstants.LIC_CAT_LICENSE, ECConstants.LIC_DECISION_LIC_REQ);
               
            }

        TSELogMgr.WriteMethodExitToLog(CLASS_NAME + ". UpdateingItemLicense",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
        catch(Exception e){
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :UpdateingItemLicense Exception occured",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
             e.printStackTrace();
            throw e;
        }
    }
	
    private void CreateItemsRexMessage(EntityContainer pContainer ,
                                      RuleExecutionInfo pRuleExecInfo,
                                      DBRecordKey pExptxKey ,
                                      String pPtnrId,
                                      DBRecord aItemRecord)throws Exception{
        Vector aVItmLdRecords = null;
        DBRecord aItemLdRecord = null;
        String aUserDecision;
        boolean aDisplayMessage = false ;
        String aItemLdCtryCode = null;
        boolean isItmLdCtryCodeUS = false;
        TSELogMgr.WriteMethodEntryToLog(CLASS_NAME + ". CreateItemsRexMessage",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        try{
                 aVItmLdRecords = aItemRecord.GetChildRecords("ems_exptx_itm_ld");
                 if(aVItmLdRecords == null || aVItmLdRecords.size() == 0){
                        aDisplayMessage = true;  
                 }
                 else
                 {
                     for (int j = 0 ; j < aVItmLdRecords.size(); j++)
                     {
                            aItemLdRecord = (DBRecord)aVItmLdRecords.elementAt(j);
                            aItemLdCtryCode = (String)aItemLdRecord.GetColumnValue("ctry_code");
                            if (aItemLdCtryCode != null && aItemLdCtryCode.equals(USStateDepartmentLicenseRule.COUNTRY_CODE_VALUE_US))
                            {
                                    isItmLdCtryCodeUS = true;
                                    aUserDecision = (String)aItemLdRecord.GetColumnValue("user_lic_reqd_ind");
                                    if (aUserDecision == null || aUserDecision == "")
                                    {
                                        aDisplayMessage = true;  
                                    }
                             }
                       }
                 }
                 if (aDisplayMessage || !isItmLdCtryCodeUS)
                 {
                        ECUtils.CreateRexMessage(pRuleExecInfo, ECUtils.GetSetID((String)pExptxKey.GetColumnValue("exptx_type")),
                                                        USStateDepartmentLicenseRule.MSG_LICENSE_REQUIRED,aItemRecord.GetKey(),
                                                       new Object[]{ (String)aItemRecord.GetColumnValue("item_num") , (String)aItemRecord.GetColumnValue("prod_id"), pPtnrId});  
                                        UpdateingItemLicense(pContainer,aItemRecord);
                 }
        TSELogMgr.WriteMethodExitToLog(CLASS_NAME + ". CreateItemsRexMessage",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
        }
        catch(Exception e){
            TSELogMgr.WriteMethodExitToLog(CLASS_NAME + " :CreateItemsRexMessage Exception occured",SystemLogData.GROUP_EXPORT_COMPLIANCE_US);
             e.printStackTrace();
            throw e;
        }

    }

}
