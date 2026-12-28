package com.mot.ts;

import vastera.core.smartelink.SLGate;

/**
 * <pre>
 *	This class holds all the contants used in this project implementation.
 * 	Constants are grouped according the programs they are used in.
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006   Initial creation
 *    CBQF63      02/18/2009   Added constants for PullShipmentDocumentsRule class
 *    CBQF63      02/20/2009   Added constants for DocumentDeliveryHandler class
 *    C18530	  12/16/2010   changes for ex det unsolicite response changes
 *    c18530      04/17/2010   testing GIT - no acutal changes besides this comment were made
 *    bmwt63 SG013 06/01/2012  Adding constants for Interco Consolidation changes
 *    predrags    05/08/2013   Adding constants for loger typs for new Change Order Copy and Save User License decisions TSE-033 DR524-OM-848 and DR524-OM-856
 * <pre>
 */

public class MotProperties {

	//Misc constants
	public static final String SUB_ORG_100 = "100";

	public static final String ORDER = "EXPTX_ORDER";

	public static final String SHIPMENT = "EXPTX_SHIPMENT";

	public static final String DELIVERY = "DELIVERY";

	public static final String MOT_EXP_DET = "EXPORT_DETERMINATION";

	public static final String CTRY_CODE_US = "US";
	
	public static final String CTRY_CODE_GB = "GB";

	public static final String LGA_CODE_BIS = "BIS";

	public static final String PARTNER_STATUS_INACTIVE = "INACTIVE";

	public static final String MOT_RESPONSE_SEQUENCE_NUMBER = "MOT_RESPONSE_SEQ";

	public static final String MOT_DATE_FORMAT = "MM/DD/YYYY hh24:mi:ss";

	public static final String EXT_ENGINE_SG_NAME = "Extension Engine";

	public static final String STATUS_NEW = "NEW";

	public static final String STATUS_HOLD = "HOLD";

	public static final String STATUS_OPEN = "OPEN";

	public static final String STATUS_RESUBMIT = "RESUBMIT";

	//Standard rule names
	public static final String RULE_EPCI = "US Control Code Rule - EPCI";

	public static final String RULE_EMBARGO = "Country Control Code Rule - EMBARGO";

	public static final String RULE_US_COMM_LIC = "US Commerce License Rule";

	public static final String RULE_US_CREATE_SHPMNT = "US Create Shipment Rule";


	//Rule status
	public static final String RULE_PASS = "PASS";

	public static final String RULE_FAIL = "FAIL";

	public static final String RULE_LIC_REQ = "LICENSE_REQUIRED";

	public static final String RULE_WARN = "WARNING";


	//License related
	public static final String LIC_TYP_LIC_EXC_REQ = "LIC_EXC_REQ";

	public static final String LIC_TYP_ELA = "ELA";

	public static final String LIC_APPLIED_GOV = "GOV";

	public static final String LIC_CATEGORY = "LICENSE";


	//License decisions
	public static final String LIC_DEC_NLR = "NLR";

	public static final String LIC_DEC_LIC_REQ = "LIC_REQ";

	public static final String LIC_DEC_LIC_EXC_REQ = "LIC_EXC_REQ";


	//Rex mesg status
	public static final String MSG_STATUS_ERROR = "ERROR";

	public static final String MSG_STATUS_ERROR_LINK = "ERROR_LINK";

	public static final String MSG_STATUS_WARNING = "WARNING";

	public static final String MSG_STATUS_WARNING_LINK = "WARNING_LINK";


	//Cache names
	public static final String CACHE_MOT_SERVICE_ACCT = "MOT_SERVICE_ACCOUNT_CACHE";

	public static final String CACHE_EXPORTER_PARTNER = "PTNR_EXPORTER_CACHE";

	public static final String CACHE_ULTIMATE_CONSIGNEE = "PTNR_ULT_CONSIGNEE_CACHE";


	//Constants used in DBCache utility
	public static final String DB_CACHE_LOG_GRP = "mot_cache";


	// Constants used in TradeSphere utility
	public static final String TRADESPHERE_LOG_GRP = "mot_util";


	// Constants used in External Authentication
	public static final String EXT_AUTH_LOG_GRP = "mot_ldap";

	public static final String EXT_AUTH_INTERNAL_LDAP_SERVER = "MOT_LDAP_INTSERVER";

	public static final String EXT_AUTH_INTERNAL_LDAP_SERVER_PORT = "MOT_LDAP_INTSERVER_PORT";

	public static final String EXT_AUTH_INTERNAL_LDAP_USER_SEARCHBASE = "MOT_LDAP_INTUSER_SEARCH_BASE";

	public static final String EXT_AUTH_INTERNAL_LDAP_SA_SEARCHBASE = "MOT_LDAP_INTSA_SEARCH_BASE";

	public static final String EXT_AUTH_EXTERNAL_LDAP_SERVER = "MOT_LDAP_EXTSERVER";

	public static final String EXT_AUTH_EXTERNAL_LDAP_SERVER_PORT = "MOT_LDAP_EXTSERVER_PORT";

	public static final String EXT_AUTH_EXTERNAL_LDAP_USER_SEARCHBASE = "MOT_LDAP_EXTUSER_SEARCH_BASE";

	public static final String EXT_AUTH_EXTERNAL_LDAP_SA_SEARCHBASE = "MOT_LDAP_EXTSA_SEARCH_BASE";

	public static final String EXT_AUTH_LDAP_USER_FILTER = "MOT_LDAP_USER_FILTER";

	public static final String EXT_AUTH_LDAP_SA_FILTER = "MOT_LDAP_SA_FILTER";


	//Constants used in Transaction API
	public static final String TRANS_API_LOG_GRP = "mot_tapi";
	public static final String REPROCESS_TRANS_API_LOG_GRP = "mot_retapi";

	// Constants used in Export Det Response
	public static final String EXPDET_RESPONSE_LOG_GRP = "mot_edr";

	public static final String EXPDET_RESPONSE_CLNT_TYPE = "EXPDET_RESPONSE";


	//Constants used in RPLResponses process.
	public static final String RPL_RESPONSES_LOG_GRP = "mot_rplr";

	public static final String RPL_RESPONSES_TASK_NAME = "MOT:RPL Unsolicited Responses";

	public static final String RPL_RESPONSES_PASS = "N";

	public static final String RPL_RESPONSES_PENDING = "P";

	public static final String RPL_RESPONSES_FAIL = "Y";


	// Constants used in Export Det listener process.
	public static final String EXP_DET_LISTENER_LOG_GRP = "mot_edl";


	// Constants used in Policy Selector
	public static final String POLICY_SELECTOR_LOG_GRP = "mot_ps";

	public static final String POLICY_SELECTOR_CLNT_TYPE_GRP = "EXPORT_DETERMINATION";

	public static final String POLICY_SELECTOR_CLNT_TYPE = "POLICY_SELECTOR";

	public static final String POLICY_SELECTOR_CONFIG_EXCEPTION = "ExportDetermination policy configuration doesn't exist, set it up in type table";


	// Constants used in Pull resource data rule.
	public static final String PULL_PTNR_ITM_NOTES_RULE_LOG_GRP = "mot_pinr";

	public static final String PULL_PTNR_ITM_NOTES_RULE_DESC = "Pull Resource Data";


	// Constants used in HTS Validation rule
	public static final String HTS_VAL_RULE_LOG_GRP = "mot_htsvr";

	public static final String HTS_VAL_RULE_DESC = "Local Country HTS Validation Rule";
	
	
	public static final String CUSTOM_MANUAL_REVIEW_RULE_DESC = "Custom Manual Review Screening Rule";


	// Constants used in Country of Origin Validation rule
	public static final String CTRY_ORIGIN_VAL_RULE_LOG_GRP = "mot_covr";

	public static final String CTRY_ORIGIN_VAL_DESC = "Country Of Origin Validation Rule";


	// Constants used in Unit Value Validation rule
	public static final String UNIT_VALUE_VAL_RULE_LOG_GRP = "mot_uvvr";

	public static final String UNIT_VALUE_VAL_RULE_DESC = "Unit Value Validation Rule";


	// Constants used in ECCN Validation rule
	public static final String ECCN_VAL_RULE_LOG_GRP = "mot_ecnvr";

	public static final String ECCN_VAL_RULE_DESC = "US ECCN Validation Rule";

	// Constants used in Custom Country Embargo Validation rule
	public static final String EMABARGO_VAL_RULE_DESC = "Local Country Embargo Validation Rule";

	// Constants used in Custom Country Embargo Brokerage rule
	public static final String EMABARGO_BROKERAGE_RULE_DESC = "EU Embargo Brokerage Rule";
	
	// Constants used in Custom Country UK Embargo Brokerage rule
		public static final String UK_EMABARGO_BROKERAGE_RULE_DESC = "UK Embargo Brokerage Rule";
	
	// Constants used in Custom Country License Validation rule
	public static final String LIC_VAL_RULE_DESC = "Local Country License Validation Rule";
	

	// Constants used in MOT & UOM Validation rule
	public static final String MOTUOM_VAL_RULE_LOG_GRP = "mot_muvr";

	public static final String MOTUOM_VAL_RULE_DESC = "MOT UOM Validation Rule";


	// Constants used in Partner Gov rule
	public static final String PTNRGOV_RULE_LOG_GRP = "mot_pgr";

	public static final String PTNRGOV_RULE_DESC = "Partner GOV Rule";


	// Constants used in ELA rule
	public static final String ELA_RULE_LOG_GRP = "mot_elar";

	public static final String ELA_RULE_DESC = "ELA Rule";


	// Constants used in Custom Notifications Rule
	public static final String CUST_NOTF_RULE_LOG_GRP = "mot_cnr";

	public static final String CUST_NOTF_RULE_DESC = "Custom Notification Rule";

	public static final String CUST_NOTF_RULE_CLNT_TYP = "EXPDET_NOTIFICATION";

	//Constants used in Pre Create shipment Rule
	public static final String PRE_CS_RULE_LOG_GRP = "mot_precs";

	public static final String PRE_CS_RULE_DESC = "Pre Create Shipment Rule";


	//Constants used in Pre Create shipment Rule
	public static final String POST_CS_RULE_LOG_GRP = "mot_postcs";

	public static final String POST_CS_RULE_DESC = "Post Create Shipment Rule";


	//Constants used in Canada CI extract
	public static final String CAN_CI_EXTRACT_LOG_GRP = "mot_ccie";

	public static final String CAN_CI_EXTRACT_TASK_NAME = "MOT:Canada CI Extract";

    //Constants used in CheckICW Rule
	public static final String CHECK_ICW_RULE_LOG_GRP = "mot_ciw";
	public static final String CHECK_ICW_RULE_DESC = "Check ICW Country Rule";



	// Generic Message id's
	public static final int MSG_ID_9000 = 9000;

	public static final int MSG_ID_9001 = 9001;

	public static final int MSG_ID_9002 = 9002;

	public static final int MSG_ID_9004 = 9004;

	public static final int MSG_ID_9005 = 9005;

	public static final int MSG_ID_9006 = 9006;

	public static final int MSG_ID_9008 = 9008;

	//Export det noitification ids
	// C18530 12/16/2010 - change begin
	// public static final int EXP_DET_ORDER_PASS = 7103;
	// public static final int EXP_DET_ORDER_FAIL = 7104;
	// public static final int EXP_DET_SHPMNT_PASS = 7105;
	// public static final int EXP_DET_SHPMNT_FAIL = 7106;
	// C18530 12/16/2010 - change end

	// mol packing slips  ids

	public static final String MOL_LOG_GRP = "mot_mol";

	public static final String MOT_MOL_TASK_NAME = "MOT:MOL Packing Slips";

	// Constants used in copy order/delivery data rule

	public static final String COPY_ORDER_DELIVERY_RULE_LOG_GRP = "mot_cpy";

	public static final String COPY_ORDER_DELIVERY_RULE_DESC = "Copy Order/Delivery Data Rule";

	//CBQF63 Added - Constants for PullShipmentDocumentsRule class
	public static final String PULL_SHIPMENT_DOCUMENTS_RULE_LOG_GRP = "mot_psdr";
	public static final String PULL_SHIPMENT_DOCUMENTS_RULE_DESC = "Pull Shipment Documents Rule Data";
	public static final String FROM_EMAIL = SLGate.m_Config.GetStringProperty("DEFAULT_FROM_EMAIL_ADDRESS");

	//CBQF63 Added -  Constants for DocumentDeliveryHandler class
	public static final String DOCUMENTS_DELIVERY_HANDLER_LOG_GRP = "mot_ddh";
	public static final Integer SLEEP_INTERVAL = SLGate.m_Config.GetIntegerProperty("SLEEP_INTERVAL");
	public static final Integer MAX_ATTEMPTS = SLGate.m_Config.GetIntegerProperty("MAX_ATTEMPTS");


	// rmh836 - Mass License Assignment logging
	public static final String MASS_LIC_ASSIGNMENT_LOG_GRP = "mot_mla";

	//Trilogy enhancements
	public static final String EMBARGO_VAL_RULE_LOG_GRP = "mot_embvr";
	public static final String EMBARGO_BROKERAGE_RULE_LOG_GRP = "mot_embbr";
	public static final String EMBARGO_UK_BROKERAGE_RULE_LOG_GRP = "mot_ukembbr";
	public static final String LIC_VAL_RULE_LOG_GRP = "mot_licvr";
	public static final String HTS_CONV_RULE_LOG_GRP = "mot_htscr";
	public static final String CUSTOM_MANUAL_REVIEW_RULE_LOG_GRP = "mot_cmrr";
	public static final String AUTO_LIC_ASSIGN_RULE_LOG_GRP = "mot_alar";
	public static final String CHANGE_ORDER_COPY_RULE_LOG_GRP = "mot_chordcpy";
	public static final String SAVE_USER_LICENSE_DECISIONS_LOG_GRP = "mot_savusrlic";

	public static final String PARTNER_TYPE_PTNR_EXPORTER = "PTNR_EXPORTER";
	public static final String PARTNER_TYPE_PTNR_ULT_CONSIGNEE = "PTNR_ULT_CONSIGNEE";
	//SG013 - Added - Constants for Interco Consolidation Changes - Start
	public static final String PARTNER_TYPE_PTNR_BILL_TO = "PTNR_BILL_TO";
	public static final String PARTNER_TYPE_PTNR_SHIP_TO = "PTNR_SHIP_TO";
	public static final String PARTNER_TYPE_PTNR_DST_CNTR_BILL_TO = "PTNR_DST_CNTR_BILL_TO";
	public static final String PARTNER_TYPE_PTNR_DST_CNTR_SHIP_TO = "PTNR_DST_CNTR_SHIP_TO";
    public static final String PARTNER_TYPE_PTNR_INTER_CONSIGNEE = "PTNR_INTER_CONSIGNEE";
    public static final String PARTNER_TYPE_PTNR_SELLING_OU = "PTNR_SELLING_OU";
	public static final String PARTNER_TYPE_PTNR_DST_CNTR_SELLING_OU = "PTNR_DST_CNTR_SELLING_OU";
    public static final String PARTNER_TYPE_PTNR_SECONDARY_EXPORTER = "PTNR_SECONDARY_EXPORTER";
    //Phase2-ICW
	public static final String PARTNER_TYPE_PTNR_ICW = "PTNR_ICW";
    
        
        //SG013 - End

    public static final String EMAIL_SERVER = SLGate.m_Config.GetStringProperty("DEFAULT_EMAIL_SERVER");
	public static final String MANUAL_REVIEW_FLAG = "ManualReview";
	public static final String NO_ROLLUP_PRINT_CI_FORMAT = "NoRollup";
	public static final String ROLLUP_PRINT_CI_FORMAT = "Rollup";
	public static final String HIDE_OPTION_PRINT_CI_FORMAT = "HideOptions";
    public static final String DOCUMENTS_PROFILE_DISTRIBUTION_LOG_GRP = "mot_dpd";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String INTANGIBLE_FLG = "INTANGIBLE_FLG";
    public static final String PRE_EXPORT_NOTIFICATION = "PRE_EXPORT_NOTIFICATION";
    public static final String PRE_EXPORT_VALIDATION_RULE_LOG_GRP = "mot_pev";
    public static final String REPROCESS_EXPORT_DETERMINATION_LOG_GRP = "mot_rped";

}
