package com.mot.ts.expdet;

import java.math.BigDecimal;
import java.util.*;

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
import vastera.partneradmin.PartnerTypeDescriptor;

import com.mot.ts.MotProperties;
import com.mot.ts.util.BusinessUtil;
import com.mot.ts.util.DBCache;
import com.mot.ts.util.LogUtil;
import com.mot.ts.util.StopWatch;
import com.mot.ts.util.TradeSphere;
import java.text.DecimalFormat;
import vastera.core.entitymanagement.EntityManager;
import vastera.core.entitymanagement.EntitySQLDescriptor;

/**
 * <pre>
 *  This rule will be configured to run on both order and shipment policies
 *  and will pull data  from ems_ptnr table and  ems_exptx_itm_ctry tables
 *  to records in ems_exptx_ptnr and ems_exptx_itm tables...
 *
 *  <b>Log group:</b> <Mot_pull_partner_item_notes_rule, mot_pinr> <b>Log level:</b> 1
 *
 *  DEBUGGING INFO
 *  --------------
 *  To debug this class enable logging on for the "Extension Engine" server
 *	Add Log Group "Mot_pull_partner_item_notes_rule (mot_pinr)"
 *	Logging output is captured in the ExtensionEngine_<date_time_stamp>.log file
 *
 *  <b>Detailed design reference:</b> 3.3.12
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/25/2006   Initial creation
 *    MFVT47      12/23/2008   Changes made for pulling country and state values - see MFVT47
 *    rkrishn1    12/29/2008   Added to repository (the code was developed offsite)
 *    mgi2079     01/05/2009   Get UOM_CONV_ID from ems_exptx_itm.UOM instead of ems_prod.uom_conv_id
 *    rkrishn1    03/16/2009   Added a priority based logic to calculate unit price for printing.
 *                             Use no charge unit price if exists
 *                             Use transfer price if exists
 *                             Use unit price
 * MFVT47      05/05/2009   IPF40743 - Fix for Contact Name copying
 * RKRISHN1    13-Jul-2010     Enhancement to populate product description on partner link table (for OM release 1.2)
 *                             Added populatePartnerLink method and called it from
 * khw743		10/20/2011		Trilogy enhancements:
 * 									1. Copy ctry_origin, net_wgt_kg, gross_wgt_kg from product to item (if doesn't exist already)
 * 									2. Lookup uom_conv_id in ems_uom using product_id
 * 									3. Pull data from ems_prod_data to ems_exptx_itm_ref
 * 									4. Modified partner pull to happen always (previously pull happened only when ems_exptx_ptnr.name_1 is null)
 * 									5. Copied item val_unit_pric to user_number_1 for MANUAL transactions
 * 									6. Removed all logic associated with Options
 *   Mike Linning 1/12/2012   Added user_varchar_14 and party_related_flag to partner copy logic; Note ems_ptnr has flag called party_related_flg but on transaction it is copied to related_party_flg
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 *
 *  Mike Linning 2/16/2012  Added logic to copy line numbers from GUI field to the user_varchar_9 field which is used in printing (mimics R12 values sent in)  seek MDL01 changes
 *                          Added logic to copy country of origin at line level to user_varchar_13 field for printing (COO String to mimic R12 values sent in)  For MANUAL SHIPMENTS.  Seek MDL01
 *
 *  bmwt63       03/20/2012 Added logic to copy hts_desc from ems_ctry_hts table instead of ems_prod_ctry table
 *  bmwt63 SG01  04/19/2012 Added logic to set all line items to have quantity order(ems_exptx_itm.qty_ord)= null when ems_exptx.exptx_type = "EXPTX_SHIPMENT"
 *  bmwt63 SG02  04/19/2012 Adding changes to include chargeAmount only when includeInTotalFlag is set to Y
 *  khw743 		05/16/2012		RFC:59063 interco consol changes,
 *  								1. Added logic to pull sub-component product description
 *  								2. Modified the logic to derive item user_number_4 and user_number_5
 *  								3. Added logic to populate incoterm fields based on the interco consol flag
 *
 *  bmwt63	SG018	06/18/2012	Moved the logic for set user_varchar_13 for COO fix.
 *
 *  c18530  GS		08/15/2012	Changes For Buy-Sell to allow for 5 digits after the decimal for Unit Pricing
 *
 *								Fundamentally changed how all unit prices and extended prices are set / calculated
 *								if a Buy-Sell transaction (auto_print_flag [ems_exptx.user_varchar_14] == "Y")
 *								Allow 5 decimal place for unit prices else allow only 2.
 *
 *								All unit price values are read in from the transaction and rounded to 2/5 decimal 
 *								places. 
 *
 *								Additionally all extended price value are calculated by multiplying the
 *								ordered/shipped quantity times the unit price value and then rounded to 2 decimal
 *								places. This is how the financial invoices calculates the extended price per
 *								Bob Wilson (cpdp684).
 *
 *	bmwt63 			09/06/2012	Deleting code for changes - INC000006938981- Canada Inter-company Transfer Price Rounding - R3.1.0.5
 *  bmwt63  SG026   08/29/2012	Changes for excluding Intangible items in extended price sub total.
 *
 *  c18530  GS		09/05/2012	Changes For Buy-Sell to lookup and add PTNR_FORWARDER for buy-sell shipments
 *								
 *								Added logic to use the carrier name (ems_exptx_trans.carrier_id) to lookup 
 *								the PTNR_FORWARDER partner ID in the MOT_BUY_SELL_FORWARDER cache and if
 *								found, to add the PTNR_FORWARDER partner to the ems_exptx_ptnr table
 *  predrags        05/08/2013  Changes requested TSE-003 DR524-OM-845 (updated) COO population from Product Vendor level prior population from Product level
 *
 */

public class PullPartnerandItemData extends GenericRule {

	private static String m_ClassName = PullPartnerandItemData.class.getName();
	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil(MotProperties.PULL_PTNR_ITM_NOTES_RULE_LOG_GRP, m_ClassName);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	// Default constructor
	public PullPartnerandItemData() throws Exception {
		super();
	}

	/**
	 * Invokes the rule for a given transaction for Orders and Shipments
	 *
	 * @param parameters
	 *          the transaction to run
	 * @see vastera.complianceengine.ComplianceEngineRuleInterface#RuleInvoke(vastera.complianceengine.ComplianceEngineInvocationParameters)
	 */
	public void RuleInvoke(ComplianceEngineInvocationParameters parameters) throws Exception {
		// method name...
		String methodName = "RuleInvoke()";

		// logging..
		m_Log.logEntry(methodName, 1);

		StopWatch timer = new StopWatch();
		timer.start();

		GenericDeterminationParameters aParams = (GenericDeterminationParameters) parameters;
		EntityContainer aContainer = null;
		ComplianceEngineInvocationResults aResults = null;
		ComponentInvocationResultSet aResultSet = null;
		RuleExecutionInfo aRuleExecInfo = null;
		EntityConnection aConnection;
		StandardizedExecutionInfo aStdExecInfo = null;

		// Get a reference to the following objects
		// - policy execution results object
		// - result set object for this rule
		// - target transaction container
		// - reserved database connection
		// - standard execution info object

		aResults = aParams.GetResults();
		aResultSet = aResults.CreateResultSet(this.RuleGetId(),
				RepositoryResourceDescriptor.RESOURCE_TYPE_NAME_JAVA_CLASS);
		aResultSet.SetResultSetCreator(this);
		aContainer = aParams.GetTransactionContainer();
		aStdExecInfo = aParams.GetStandardizedExecutionInfo();
		aConnection = aParams.GetConnection();
		aRuleExecInfo = aStdExecInfo.CreateRuleExecInfo(this, null, null);

		// Variables....
		DBRecord aEmsExptxRec = null;
		DBRecord dbrExptxUserRec;
		DBRecord dbrExporterPtnr = null;
		String strPtnrType = "";
		Object CurrCodeObj = null;
		String strCurrCode = null;
		Vector<DBRecord> aPtnrRecList = null;
		Vector<DBRecord> aNotesList = null;
		Vector<DBRecord> anItmRecList = null;
		Vector<DBRecord> vExptxUserList = null;
		int aSetId = 0;

		String exptx_num;
		String exptx_type;
		String exptx_sub_type;
		String sub_org;

		boolean bManualTxn = false;
		boolean bIntercoConsol = false;

		try {
			// create record in rex table; if TRUE delete previous rex record for rule
			aRuleExecInfo.CreateRex(true);
			aRuleExecInfo.rexRecord.SetColumnValue("display_rule_name",
					MotProperties.PULL_PTNR_ITM_NOTES_RULE_DESC);

			// get header record
			aEmsExptxRec = (DBRecord) aContainer.GetRecordsByTableName("ems_exptx").elementAt(0);
			// get header key
			exptx_num = (String) aEmsExptxRec.GetColumnValue("exptx_num");
			exptx_type = (String) aEmsExptxRec.GetColumnValue("exptx_type");
			exptx_sub_type = (String) aEmsExptxRec.GetColumnValue("exptx_sub_type");
			sub_org = (String) aEmsExptxRec.GetColumnValue("sub_org");

			// get the currency code of the header record..
			m_Log.logDebug(" Get the currency code :", 1);
			CurrCodeObj = aEmsExptxRec.GetColumnValue("iso_curr_code_dnld");

			// obtain set_id to use for messages (order - 40006, shipment - 40007)
			aSetId = ECUtils.GetSetID((String) aContainer.GetKey().GetColumnValue("exptx_type"));

			if (CurrCodeObj != null) {
				strCurrCode = (String) aEmsExptxRec.GetColumnValue("iso_curr_code_dnld");
			} else {
				strCurrCode = "";
			}
			
			// ### GS 08/15/2012 Start ###
			int decimalPlaces = 7;
			
			// ### GS 08/15/2012 End ###
			
			// Get the no charge flag of the header
			Object NoChgFlgObj = aEmsExptxRec.GetColumnValue("nchg_flg");
			boolean bHeaderNoChg = false;
			
			if (NoChgFlgObj != null && NoChgFlgObj.toString().equals("Y")) {
				bHeaderNoChg = true;
				// Header no charge is true so have to set all the item's to no charge
				// except the options (done later) and set the header to null
				aEmsExptxRec.SetColumnValue("nchg_flg", null);
				
				m_Log.logDebug("Setting header no charge to null", 1);
			}

			if (aEmsExptxRec.GetColumnValue("b2b_source_system") != null && ((String)aEmsExptxRec.GetColumnValue("b2b_source_system")).equals("MANUAL")) {
				m_Log.logDebug("It is a Manual transaction: " + aEmsExptxRec.GetKey().toString(), 10);
				bManualTxn = true;
			}

			//Get the intercompany consolidation flag
			if (aEmsExptxRec.GetColumnValue("user_varchar_15") != null && ((String) aEmsExptxRec.GetColumnValue("user_varchar_15")).equalsIgnoreCase("Y")) {
				bIntercoConsol = true;
			}
			m_Log.logDebug("Intercompany Consol: " + bIntercoConsol, 5);


			//Populate incoterm fields using choice of values from ems_exptx_user depending on the interco consol flag
			vExptxUserList = aContainer.GetRecordsByTableName("ems_exptx_user");
			if (vExptxUserList != null && vExptxUserList.size() > 0) {
				dbrExptxUserRec = (DBRecord) vExptxUserList.elementAt(0);
				if (bIntercoConsol) {
					aEmsExptxRec.SetColumnValue("inco_terms_code", dbrExptxUserRec.GetColumnValue("user_varchar_1"));
					aEmsExptxRec.SetColumnValue("inco_city", dbrExptxUserRec.GetColumnValue("user_varchar_2"));
				}
				else {
					aEmsExptxRec.SetColumnValue("inco_terms_code", dbrExptxUserRec.GetColumnValue("user_varchar_3"));
					aEmsExptxRec.SetColumnValue("inco_city", dbrExptxUserRec.GetColumnValue("user_varchar_4"));
				}
			}

			// ### GS 09/05/2012 Start ###
			//
			// Check the required prerequisite conditions and if met, add the Freight Forwarder
			// patner to the Buy-Sell Shipment Transaction.
			buySellFreightForwarder(aSetId, aContainer);
			//
			// ### GS 09/05/2012 End   ###
			
			// get partner information...
			m_Log.logDebug(" Get the partner data :", 1);
			aPtnrRecList = aContainer.GetRecordsByTableName("ems_exptx_ptnr");
			
			// Loop through the partner information..
			if (aPtnrRecList != null && aPtnrRecList.size() > 0) {
				for (int i = 0; i < aPtnrRecList.size(); i++) {
					DBRecord aPartnerRec = null;

					// Get partner record
					aPartnerRec = (DBRecord) aPtnrRecList.elementAt(i);

					strPtnrType = (String)aPartnerRec.GetColumnValue("ptnr_type");
					if (strPtnrType != null && (MotProperties.PARTNER_TYPE_PTNR_EXPORTER).equals(strPtnrType)) {
						dbrExporterPtnr = aPartnerRec;
					}
					
					//Get ultimate consignee partner type
					PartnerTypeDescriptor ultConsPtnrTypeDesc;
					ultConsPtnrTypeDesc = ECUtils.getUltimateConsignee();
						
					boolean isManualTransaction = BusinessUtil.isManualTransaction(aEmsExptxRec.GetKey(),aConnection,m_Log);
					
					//Skip pulling partner details only when it is manual shipment and name_1 is already available as required by BPM/MANUAL SHIPMENTS. 
					if(!(isManualTransaction) || (isManualTransaction && aPartnerRec.GetColumnValue("name_1") == null)){					      
						partnerdata(aPartnerRec, aConnection);
						m_Log.logDebug(" Calling the partnerdata method for: " + aPartnerRec.GetKey().toString(), 1);
					}
					//Get UserRPSFlag irrespective of partnerdata
					pullEmsPtnrData(aPartnerRec, aContainer, aConnection);
				}
			}
			
			// get Notes information...
			m_Log.logDebug(" Get the NOTES data at transaction level ems_exptx_note table :", 1);
			aNotesList = aContainer.GetRecordsByTableName("ems_exptx_note");
			// Loop through the Notes information..
			if (aNotesList != null && aNotesList.size() > 0) {
				for (int i = 0; i < aNotesList.size(); i++) {
					DBRecord aNotesRec = null;
					Object NoteObj = null;
					aNotesRec = (DBRecord) aNotesList.elementAt(i);
					NoteObj = aNotesRec.GetColumnValue("note");
					if (NoteObj == null || NoteObj.toString().trim().equals("")) {
						m_Log.logDebug(" Calling the getNotesData method :", 1);
						getNotesData(aNotesRec, aConnection);
					}
				}
			}

			m_Log.logDebug(" Get the item information :", 1);
			anItmRecList = aContainer.GetRecordsByTableName("ems_exptx_itm");

			if (anItmRecList == null || anItmRecList.isEmpty() == true) { return; }

			// get item information
			if (anItmRecList != null && anItmRecList.size() > 0) {

				// Sum of the extended price at the main item level: ->
				// val_subtot_extprice
				// This may need to be reviewed when/if option logic is used.
				BigDecimal bdExtendedPriceSubTotal = new BigDecimal("0");

				for (int i = 0; i < anItmRecList.size(); i++) {
					DBRecord anItmRec = null;
					anItmRec = (DBRecord) anItmRecList.elementAt(i);

					// Main item number...
					String itemNum = (String) anItmRec.GetColumnValue("item_num");
					m_Log.logDebug("Processing item: " + anItmRec.GetKey().toString(), 1);

					//Pull sub-component description (ems_exptx_itm_sub.description)
					pullItemSubData(anItmRec, aContainer, aConnection);
					
					// For MANUAL transactions copy the gui line number to the so_line_num (user_varchar_9)
					if (bManualTxn) {
						// MDL01 - copy the line # field from the GUI to the user_varchar_9 field on Manual Shipments to display correctly on CI Doc
						anItmRec.SetColumnValue("user_varchar_9", anItmRec.GetColumnValue("item_num"));						
					}
					
					// For all items set the currency code from the header record...
					m_Log.logDebug(" Updating the currency code :", 1);
					anItmRec.SetColumnValue("iso_curr_code", strCurrCode);

					// Method used to update the fields desc_std and hts_num and insert
					// the corresponding record in ems_exptx_itm_ctry record if it does not exists..

					productdata(anItmRec, dbrExporterPtnr, aContainer, aConnection, aRuleExecInfo, aSetId);

					//Trilogy enhancement
					//Pull ems_prod_data into ems_exptx_itm_ref
					pullEmsProdData(anItmRec, aContainer, aConnection);

					//Fix ctry_origin to resolve US Create Shipment Rule failing
					if(!(anItmRec.GetColumnValue("ctry_origin")!=null)){
						anItmRec.SetColumnValue("ctry_origin",MotProperties.CTRY_CODE_US);
					}
					
					//This fix COO String would run only on Shipments (including Manuals) which don't have value set for user_varchar_13
					String user_varchar_13 = (String) anItmRec.GetColumnValueConvertNull("user_varchar_13");
					if(exptx_type.equals("EXPTX_SHIPMENT") && anItmRec.GetColumnValue("ctry_origin") != null && (user_varchar_13 == null || user_varchar_13.equals(""))){
                        DecimalFormat formatter = new DecimalFormat("0");
                        if(anItmRec.GetColumnValue("qty_shipped")!=null){
                        	anItmRec.SetColumnValue("user_varchar_13", anItmRec.GetColumnValue("ctry_origin") + " (" + formatter.format(anItmRec.GetColumnValue("qty_shipped")).toString() + ")" );
                        }
					}
					
					//Added for COO String display on Deliveries which don't have a value set for user_varchar_13
					if(exptx_sub_type.equals("DELIVERY") && anItmRec.GetColumnValue("ctry_origin") != null && (user_varchar_13 == null || user_varchar_13.equals(""))){
                        DecimalFormat formatter = new DecimalFormat("0");
                        if(anItmRec.GetColumnValue("qty_shipped")!=null){
                        	anItmRec.SetColumnValue("user_varchar_13", anItmRec.GetColumnValue("ctry_origin") + " (" + formatter.format(anItmRec.GetColumnValue("qty_shipped")).toString() + ")" );
                        }
						m_Log.logDebug("Setting COO String display for Delivery "+anItmRec.GetColumnValueConvertNull("user_varchar_13"), 10);
					}
					
					// RKRISHN1: Added following 2 lines for populating partner link table
					String prodDesc = (String) anItmRec.GetColumnValue("desc_std");

					m_Log.logDebug("Partner link: Calling populatePartnerLink.", 1);
					populatePartnerLink(aContainer, prodDesc, exptx_num, exptx_type, sub_org, itemNum);


					if (bHeaderNoChg) {
						m_Log.logDebug("Setting item no charge to Y for item: " + itemNum, 1);
						anItmRec.SetColumnValue("val_wrnt_flg", "Y");
					}

					m_Log.logDebug(" Updating record(s) in ems_exptx_itm_note table :", 1);
					getItemNotesData(anItmRec, aConnection);
					m_Log.logDebug(" Updated record(s) in ems_exptx_itm_note table", 1);

					// Line items to have quantity order(ems_exptx_itm.qty_ord)= null
					//  when ems_exptx.exptx_type = "EXPTX_SHIPMENT"
					m_Log.logDebug("Exptx Type: "+exptx_type, 1);
					if(exptx_type.equalsIgnoreCase("EXPTX_SHIPMENT")){
						anItmRec.SetColumnValue("qty_ord",null);
						m_Log.logDebug("Set qty_ord = "+anItmRec.GetColumnValue("qty_ord"), 1);
					}

					//Continue with the existing loigc if its not an ATO/PTO Model listed in MOT_ECCN_ROLLUP/ITEM_TYPES
					bdExtendedPriceSubTotal = processLineItem(anItmRec, decimalPlaces, bManualTxn, bIntercoConsol, aSetId, exptx_sub_type, bdExtendedPriceSubTotal, aContainer, aConnection);
		
				} // Item loop
				bdExtendedPriceSubTotal.setScale(2, BigDecimal.ROUND_HALF_UP);
				// RK: Compute sum total of printing extended price
				aEmsExptxRec.SetColumnValue("val_subtot_extpric", bdExtendedPriceSubTotal);

				// Set the Sub total of all charges
				BigDecimal chargeAmount = new BigDecimal("0");
				aEmsExptxRec.SetColumnValue("val_subtot_chgs", chargeAmount);

				// RK: Get Discount amount
				Number discountAmountNumber = (Number) aEmsExptxRec.GetColumnValue("val_disc_amt");
				if (discountAmountNumber == null)
					discountAmountNumber = new BigDecimal("0");

				// RK: Compute total amount value -- val_tot_amt
				// Extended Price - Discount Amount
				BigDecimal totalAmount = new BigDecimal(bdExtendedPriceSubTotal.doubleValue() - discountAmountNumber.doubleValue());
				aEmsExptxRec.SetColumnValue("val_tot_amt", totalAmount);
				
			} // end of "transaction has items check"
			
		} catch (Exception e) {
			m_Log.logError(e, 1);
			aResultSet.AddUnexpectedException(e);
		} finally {
			aRuleExecInfo.SetRuleStatus();
			timer.stop();
			// logging...
			m_Log.logPerform("Total time to run pull partner/item data rule", timer, 1);
			m_Log.logExit(methodName, 1);
		}
	}

	private void partnerdata(DBRecord p_PartnerRecord, EntityConnection p_connection)
	throws Exception {
		Vector aPartnerReclist = null;
		// logging..
		String methodName = "partnerdata()";
		String strPartnerID = null;
		String strPartnerType = null;

		// logging...
		m_Log.logEntry(methodName, 1);
		strPartnerID = (String) p_PartnerRecord.GetColumnValue("ptnr_id");
		strPartnerType = (String) p_PartnerRecord.GetColumnValue("ptnr_type");

		// Creating the query...
		String strPartnerSourceQuery = "Select name_1, name_2, address_1, address_2,"
			+ " address_3, address_4, address_5, city, postal_code, "
			+ " state_code, ctry_code, contact_name, contact_email, "
			+ " contact_printer, contact_fax, doc_dest_flg, tax_num, "
			+ " user_varchar_1, user_varchar_2, user_varchar_3, user_varchar_6, "
			+ " milit_end_user_flg, user_varchar_14, party_related_flg from ems_ptnr" + " where ptnr_id = :ptnr_id  and"
			+ " ptnr_type = :ptnr_type and " + " sub_org = :sub_org";
		// Passing parameters...
		DBRecord aemsptnrRec = new DBRecord("ems_ptnr");
		aemsptnrRec.SetColumnValue("ptnr_id", strPartnerID);
		aemsptnrRec.SetColumnValue("ptnr_type", strPartnerType);
		aemsptnrRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		// Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_ptnr :", 1);
		aPartnerReclist = TradeSphere.runSelectSql(strPartnerSourceQuery, aemsptnrRec, p_connection);

		if ((aPartnerReclist == null) || aPartnerReclist.isEmpty() == true) {
			return;
		} else {
			m_Log.logDebug(" updating data in ems_exptx_ptnr table.. :", 1);
			DBRecord SourceRec = (DBRecord) aPartnerReclist.elementAt(0);
			p_PartnerRecord.SetColumnValue("name_1", SourceRec.GetColumnValue("name_1"));
			p_PartnerRecord.SetColumnValue("name_2", SourceRec.GetColumnValue("name_2"));
			p_PartnerRecord.SetColumnValue("address_1", SourceRec.GetColumnValue("address_1"));
			p_PartnerRecord.SetColumnValue("address_2", SourceRec.GetColumnValue("address_2"));
			p_PartnerRecord.SetColumnValue("address_3", SourceRec.GetColumnValue("address_3"));
			p_PartnerRecord.SetColumnValue("address_4", SourceRec.GetColumnValue("address_4"));
			// IPF40743 - Fix for Contact Name copying
			p_PartnerRecord.SetColumnValue("address_5", SourceRec.GetColumnValue("address_5"));
			// IPF40743 - Till this
			p_PartnerRecord.SetColumnValue("city", SourceRec.GetColumnValue("city"));
			p_PartnerRecord.SetColumnValue("postal_code", SourceRec.GetColumnValue("postal_code"));
			p_PartnerRecord.SetColumnValue("state_code", SourceRec.GetColumnValue("state_code"));
			p_PartnerRecord.SetColumnValue("ctry_code", SourceRec.GetColumnValue("ctry_code"));
			// IPF40743 - Fix for Contact Name copying
			p_PartnerRecord.SetColumnValue("user_varchar_3", SourceRec.GetColumnValue("user_varchar_3"));
			p_PartnerRecord.SetColumnValue("user_varchar_6", SourceRec.GetColumnValue("user_varchar_6"));
			p_PartnerRecord.SetColumnValue("user_varchar_14", SourceRec.GetColumnValue("user_varchar_14"));
			p_PartnerRecord.SetColumnValue("related_party_flg", SourceRec.GetColumnValue("party_related_flg"));

			p_PartnerRecord.SetColumnValue("milit_end_user_flg", SourceRec
					.GetColumnValue("milit_end_user_flg"));
			p_PartnerRecord.SetColumnValue("contact_name", SourceRec.GetColumnValue("contact_name"));
			// IPF40743 - Till this
			p_PartnerRecord.SetColumnValue("contact_email", SourceRec.GetColumnValue("contact_email"));
			p_PartnerRecord
			.SetColumnValue("contact_printer", SourceRec.GetColumnValue("contact_printer"));
			p_PartnerRecord.SetColumnValue("contact_fax", SourceRec.GetColumnValue("contact_fax"));
			p_PartnerRecord.SetColumnValue("doc_dest_flg", SourceRec.GetColumnValue("doc_dest_flg"));
			p_PartnerRecord.SetColumnValue("tax_num", SourceRec.GetColumnValue("tax_num"));
			p_PartnerRecord.SetColumnValue("user_varchar_1", SourceRec.GetColumnValue("user_varchar_1"));
			p_PartnerRecord.SetColumnValue("user_varchar_2", SourceRec.GetColumnValue("user_varchar_2"));

			// MFVT47 Added - For pulling country name and state name
			String aCtryNameSqlQuery;
			String aStateNameSqlQuery;
			Vector aQueryResults;
			EntitySQLDescriptor aSqlDesc;
			DBRecord aDBRecord;

			String aCtryCode = (String) SourceRec.GetColumnValue("ctry_code");
			String aCtryName = (String) SourceRec.GetColumnValue("ctry_name");
			String aStateCode = (String) SourceRec.GetColumnValue("state_code");
			String aStateName = (String) SourceRec.GetColumnValue("state_name");

			m_Log.logDebug("Starting country name logic", 1);

			// pull ems_ctry.ctry_name if ctry_name is blank or null
			if ((aCtryCode != null) && (!aCtryCode.equals(""))) {
				if ((aCtryName == null) || (aCtryName.equals(""))) {
					aCtryNameSqlQuery = "select ems_ctry.ctry_name from ems_ctry where " + "ctry_code = '" +
					aCtryCode + "' and " + "sub_org = '100' ";
					m_Log.logDebug("aCtryNameSqlQuery-->" + aCtryNameSqlQuery, 1);

					aSqlDesc = new EntitySQLDescriptor(aCtryNameSqlQuery);
					aQueryResults = EntityManager.ExecuteQuerySelect(aSqlDesc, null, p_connection);

					if (aQueryResults.size() > 0) {
						aDBRecord = (DBRecord) aQueryResults.elementAt(0);
						aCtryName = (String) aDBRecord.GetColumnValueConvertNull("ctry_name");
						m_Log.logDebug("Setting ctry_name to [" + aCtryName + "]", 1);

						p_PartnerRecord.SetColumnValue("CTRY_NAME", aCtryName);
					} else {
						m_Log.logDebug("Unable to find ctry_name.  Value will not be set.", 1);
					}
				} // Check Name Closing
			} // Check Ctry Code Closing

			m_Log.logDebug("Finished country name logic", 1);

			// pull ems_ctry_state.state_name if state_name is blank or null
			if ((aCtryCode != null) && (!aCtryCode.equals("")) && (aStateCode != null) &&
					(!aStateCode.equals(""))) {
				if ((aStateName == null) || (aStateName.equals(""))) {
					aStateNameSqlQuery = "select ems_ctry_state.state_name from ems_ctry_state where " +
					"ctry_code = '" + aCtryCode + "' and " + "sub_org = '100' and " + "state_code = '" +
					aStateCode + "' ";

					aSqlDesc = new EntitySQLDescriptor(aStateNameSqlQuery);
					aQueryResults = EntityManager.ExecuteQuerySelect(aSqlDesc, null, p_connection);

					if (aQueryResults.size() > 0) {
						aDBRecord = (DBRecord) aQueryResults.elementAt(0);
						aStateName = (String) aDBRecord.GetColumnValueConvertNull("state_name");
						m_Log.logDebug("Setting state_name to [" + aStateName + "]", 1);
						p_PartnerRecord.SetColumnValue("STATE_NAME", aStateName);
					} else {
						m_Log.logDebug("Unable to find ctry_name.  Value will not be set.", 1);
					}
				} // State and Ctry Name condition
			} // closed aCtryCode and aStateCode condition checking
		} // closed aPartnerReclist condition else part
		// MFVT47- Country and State Name pull - Code Changes Till this
		// logging...
		m_Log.logExit(methodName, 1);
		// return value...
	}

	private void pullEmsPtnrData(DBRecord p_dbrPartner, EntityContainer p_aContainer, EntityConnection p_aConnection) throws Exception {
		String methodName = "pullEmsPtnrData";
		m_Log.logEntry(methodName, 30);
		
		String strPtnrId = (String) p_dbrPartner.GetColumnValue("ptnr_id");
		String strPtnrType = (String) p_dbrPartner.GetColumnValue("ptnr_type");
		
		Vector vEmsPtnrDataList;
		DBRecord dbrPtnrCtl;
		DBRecord dbrPtnrData = new DBRecord();
		
		String strQuery = "SELECT data_type, data_value " +
		"FROM ems_ptnr_data WHERE sub_org = 100 and data_type = :data_type and ptnr_id = :ptnr_id and ptnr_type = :ptnr_type";
		
		dbrPtnrData.SetColumnValue("data_type", MotProperties.MANUAL_REVIEW_FLAG);
		dbrPtnrData.SetColumnValue("ptnr_id", strPtnrId);
		dbrPtnrData.SetColumnValue("ptnr_type", strPtnrType);
		
		vEmsPtnrDataList = TradeSphere.runSelectSql(strQuery, dbrPtnrData, p_aConnection);

		if (vEmsPtnrDataList == null || vEmsPtnrDataList.size() ==0) {
			m_Log.logDebug("Nothing in ems_ptnr_data to pull for partner: " + strPtnrId +" of type: "+strPtnrType, 30);
			return;
		}

		for (int i = 0; i < vEmsPtnrDataList.size(); i++) {
			dbrPtnrData = (DBRecord) vEmsPtnrDataList.elementAt(i);
			m_Log.logDebug("Processing ems_ptnr_data: " + dbrPtnrData.toString(), 30);
			
			dbrPtnrCtl = BusinessUtil.getTransactionPartnerExpCtl(p_dbrPartner, MotProperties.MANUAL_REVIEW_FLAG,p_aContainer, m_Log);
			
			if (dbrPtnrCtl == null) {
				m_Log.logDebug("Partner ctl record doesn't exist, will create one", 1);
				dbrPtnrCtl = new DBRecord("ems_exptx_ptnr_exp");
				dbrPtnrCtl.SetColumnValue("exptx_num", p_dbrPartner.GetColumnValue("exptx_num"));
				dbrPtnrCtl.SetColumnValue("exptx_type", p_dbrPartner.GetColumnValue("exptx_type"));
				dbrPtnrCtl.SetColumnValue("sub_org", p_dbrPartner.GetColumnValue("sub_org"));
				dbrPtnrCtl.SetColumnValue("ptnr_id", p_dbrPartner.GetColumnValue("ptnr_id"));
				dbrPtnrCtl.SetColumnValue("ptnr_type", p_dbrPartner.GetColumnValue("ptnr_type"));
				dbrPtnrCtl.SetColumnValue("ctl_code", dbrPtnrData.GetColumnValue("data_type"));
				dbrPtnrCtl.SetColumnValue("ctl_value", dbrPtnrData.GetColumnValue("data_value"));
				
				// Insert record in ems_exptx_ptnr_ctl table...
				p_aContainer.InsertRecord(dbrPtnrCtl);
				m_Log.logDebug(" Inserted record in  ems_exptx_ptnr_exp :" + dbrPtnrCtl.GetKey().toString(), 10);
			}
		}

		m_Log.logExit(methodName, 30);
	}
	
	private void productdata(DBRecord p_ItemRecord, DBRecord p_dbrExporter, EntityContainer pContainer,
			EntityConnection p_connection, RuleExecutionInfo aRuleExecInfo, int aSetId) throws Exception {
		Vector aProductReclist = null;
		String strProductID = null;
		// logging..
		String methodName = "productdata()";

		//MotorolaWork SOW #PR8358318 - TSE-033
		// DR524-OM-845
		//dev: predrags
		String strVendCOO = null;
		boolean bSkipCOOPopulation = false;

		/* if (p_dbrExporter != null && BusinessUtil.isNullZeroSpace(p_ItemRecord.GetColumnValue("ctry_origin"), m_Log)) {

			m_Log.logDebug("Trying to find corresponding record in ems_prod_vend", 1);

			Vector vEmsProdVend = null;

			// Creating the query...
			m_Log.logDebug(" creating query to retrieve data from ems_prod_vend :", 1);
			String strProductVendorQuery = "select * from ems_prod_vend"
				+ " where sub_org = :sub_org and prod_id = :prod_id"
				+ " and vend_ptnr_id = :vend_ptnr_id and vend_ptnr_type = :vend_ptnr_type";
			// Passing parameters...
			DBRecord ems_prod_vend = new DBRecord("ems_prod_vend");
			ems_prod_vend.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
			ems_prod_vend.SetColumnValue("prod_id", p_ItemRecord.GetColumnValue("prod_id"));
			ems_prod_vend.SetColumnValue("vend_ptnr_id", p_dbrExporter.GetColumnValue("ptnr_id"));
			ems_prod_vend.SetColumnValue("vend_ptnr_type", MotProperties.PARTNER_TYPE_PTNR_EXPORTER);
			// Executing the query...
			m_Log.logDebug(" executing query to retrieve data from ems_prod_vend :", 1);
			vEmsProdVend = TradeSphere.runSelectSql(strProductVendorQuery, ems_prod_vend, p_connection);

			int aVectorSize = vEmsProdVend.size();

			if (aVectorSize > 0) {

				if (aVectorSize == 1) {
					DBRecord dbrEmsProdVend = (DBRecord)vEmsProdVend.elementAt(0);

					m_Log.logDebug("One EmsProdVend DBRecord found:" + dbrEmsProdVend.toString(), 1);
					m_Log.logDebug("Populating Items ctry_origin", 1);

					strVendCOO = (String)dbrEmsProdVend.GetColumnValue("ctry_origin");
					p_ItemRecord.SetColumnValue("ctry_origin", strVendCOO.trim());

				} else {
					m_Log.logDebug("More then one EmsProdVend DBRecord found!", 1);
					p_ItemRecord.SetColumnValue("ctry_origin", null);
					bSkipCOOPopulation = true;
				}

			} else {
				m_Log.logDebug("EmsProdVend DBRecord NOT found", 1);
			}
		} */
        if (BusinessUtil.isNullZeroSpace(p_ItemRecord.GetColumnValue("ctry_origin"), m_Log))
		{
			m_Log.logDebug("ctry_origin is null", 1);
		}

		strProductID = (String) p_ItemRecord.GetColumnValue("prod_id");

		DBRecord ems_prod = getProdDetail(strProductID, p_connection);

		if (ems_prod != null) {
			p_ItemRecord.SetColumnValue("desc_std", ems_prod.GetColumnValue("std_desc"));

			//Trilogy enhancement copy ctry_origin, net_wgt_kg, gross_wgt_kg if it is null in ems_exptx_itm
			/* if (BusinessUtil.isNullZeroSpace(p_ItemRecord.GetColumnValue("ctry_origin"), m_Log)) {
				if (bSkipCOOPopulation) {
					m_Log.logDebug("More then one EmsProdVend DBRecord found, skipping population of ctry_origin", 1);
				} else {
					p_ItemRecord.SetColumnValue("ctry_origin", ems_prod.GetColumnValue("ctry_origin"));
				}
			} */
                                           
			if (BusinessUtil.isNullZeroSpace(p_ItemRecord.GetColumnValue("net_wgt_kg"), m_Log)) {
				p_ItemRecord.SetColumnValue("net_wgt_kg", ems_prod.GetColumnValue("net_wgt_kg"));
			}
			if (BusinessUtil.isNullZeroSpace(p_ItemRecord.GetColumnValue("gross_wgt_kg"), m_Log)) {
				p_ItemRecord.SetColumnValue("gross_wgt_kg", ems_prod.GetColumnValue("gross_wgt_kg"));
			}
		}

		//uom_conv_id logic:
		//1. Do a lookup in ems_uom using the product
		//2. If it exists set item uom_conv_id to product id else set it to uom

		//Check if uom_conv_id already exists
		if (emsUomExistsForProduct(strProductID, p_connection)) {
			p_ItemRecord.SetColumnValue("uom_conv_id", strProductID);
			m_Log.logDebug("Setting uom_conv_id to: " + strProductID, 33);
		}
		else {
			p_ItemRecord.SetColumnValue("uom_conv_id", (String) p_ItemRecord.GetColumnValue("uom"));
		}

		// logging...
		m_Log.logEntry(methodName, 1);

		// Creating the query...
		m_Log.logDebug(" creating query to retrieve data from ems_prod_ctry :", 1);
		String strProductSourceQuery = "Select hts_num, eccn_num, sub_eccn_num, "
			+ " exp_desc, imp_desc, lga_code from ems_prod_ctry " + " where prod_id = :prod_id  and"
			+ " ctry_code = :ctry_code and " + " sub_org = :sub_org";
		// Passing parameters...
		DBRecord aemsprodRec = new DBRecord("ems_prod_ctry");
		aemsprodRec.SetColumnValue("prod_id", strProductID);
		aemsprodRec.SetColumnValue("ctry_code", MotProperties.CTRY_CODE_US);
		aemsprodRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		// Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_prod_ctry :", 1);
		aProductReclist = TradeSphere.runSelectSql(strProductSourceQuery, aemsprodRec, p_connection);

		if ((aProductReclist == null) || aProductReclist.isEmpty() == true) {
			return;
		} else {

			// update record in ems_exptx_itm table..
			DBRecord SourceRec = (DBRecord) aProductReclist.elementAt(0);
			m_Log.logDebug("updating item record :", 1);
			// Check if the hts_num column, if it is populated do not pull data from
			// the source for
			// HTS_NUM % HTS_DESC fields
			Object HtsNumObj = null;
			HtsNumObj = p_ItemRecord.GetColumnValue("hts_num");

			if (HtsNumObj == null || HtsNumObj.toString().trim().equals("")) {
				String srcHtsNum = (String) SourceRec.GetColumnValueConvertNull("hts_num");
				p_ItemRecord.SetColumnValue("hts_num", srcHtsNum);
			}
			p_ItemRecord.SetColumnValue("desc_exp", SourceRec.GetColumnValue("exp_desc"));
			p_ItemRecord.SetColumnValue("desc_imp", SourceRec.GetColumnValue("imp_desc"));

			m_Log.logDebug("Eccn num :" + SourceRec.GetColumnValue("eccn_num"), 5);
			m_Log.logDebug("Item record: " + p_ItemRecord.toString(), 5);

			if (SourceRec.GetColumnValue("eccn_num") != null)createOrUpdateItemCtryRecords(p_ItemRecord, SourceRec, pContainer, p_connection, aRuleExecInfo, aSetId);
			
			if (strProductID.toString().trim().equals("NON_DEMAND_ITEM")) { 
				setLgaCode(p_ItemRecord, SourceRec, pContainer, p_connection, aRuleExecInfo, aSetId);
			}
		}
		m_Log.logExit(methodName, 1);
	}

	/**
	 *
	 * @param prodDesc
	 * @param exptx_num
	 * @param exptx_type
	 * @param sub_org
	 * @param itemNum
	 * @throws Exception
	 */
	private void populatePartnerLink(EntityContainer aContainer, String prodDesc,
			String exptx_num,
			String exptx_type, String sub_org, String itemNum) throws Exception {

		m_Log.logDebug("Partner link: Product Description: " + prodDesc, 1);
		m_Log.logDebug("Partner link: exptx_num: " + exptx_num, 1);
		m_Log.logDebug("Partner link: exptx_type: " + exptx_type, 1);
		m_Log.logDebug("Partner link: sub_org: " + sub_org, 1);


		Vector aPtnrLnkRecList = aContainer.GetRecordsByTableName("ems_exptx_ptnr_lnk");

		if (aPtnrLnkRecList != null && aPtnrLnkRecList.isEmpty() != true) {

			m_Log.logDebug("Partner link: Record set size: " + aPtnrLnkRecList.size(), 1);

			for (int j = 0; j < aPtnrLnkRecList.size(); j++) {
				DBRecord aPtnrLnkRec = (DBRecord) aPtnrLnkRecList.elementAt(j);
				String ptnr_link_id = (String) aPtnrLnkRec.GetColumnValue("ptnr_lnk_id");

				if (ptnr_link_id != null && ptnr_link_id.equals(itemNum))
					aPtnrLnkRec.SetColumnValue("sys_varchar_2", prodDesc);
			}
		}
	}

	private DBRecord getProdDetail(String strProductID, EntityConnection p_connection)
	throws Exception {
		String methodName = "getProdDetail()";
		String sql = "Select std_desc, uom_conv_id, ctry_origin, net_wgt_kg, gross_wgt_kg from ems_prod where prod_id = :prod_id and sub_org = :sub_org";
		m_Log.logEntry(methodName, 1);
		DBRecord aemsprodRec = new DBRecord("ems_prod");
		aemsprodRec.SetColumnValue("prod_id", strProductID);
		aemsprodRec.SetColumnValue("sub_org", "100");
		m_Log.logDebug(" executing query to retrieve std_desc :", 1);
		Vector aProductReclist = TradeSphere.runSelectSql(sql, aemsprodRec, p_connection);
		if (aProductReclist == null || aProductReclist.isEmpty()) {
			m_Log.logDebug("record doesnt exist in ems_prod ", 1);
			m_Log.logExit(methodName, 1);
			return null;
		} else {
			DBRecord SourceRec = (DBRecord) aProductReclist.elementAt(0);
			m_Log.logDebug("record exists in ems_prod", 1);
			m_Log.logExit(methodName, 1);
			return SourceRec;
		}
	}

	private void getNotesData(DBRecord p_NoteRecord, EntityConnection p_connection) throws Exception {
		Vector aNotesReclist = null;
		// logging..
		String methodName = "partnerdata()";
		String strNoteCode = null;

		// logging...
		m_Log.logEntry(methodName, 1);
		strNoteCode = (String) p_NoteRecord.GetColumnValue("note_code");

		// Creating the query...
		m_Log.logDebug(" creating query to retrieve data from ems_note table :", 1);
		String strNotesSourceQuery = "Select note from ems_note" + " where note_code = :note_code  and"
		+ " sub_org = :sub_org";
		// Passing parameters...
		DBRecord aemsNoteRec = new DBRecord("ems_note");
		aemsNoteRec.SetColumnValue("note_code", strNoteCode);
		aemsNoteRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
		// Executing the query...
		m_Log.logDebug(" executing query to retrieve data from ems_note :", 1);
		aNotesReclist = TradeSphere.runSelectSql(strNotesSourceQuery, aemsNoteRec, p_connection);

		if ((aNotesReclist == null) || aNotesReclist.isEmpty() == true) {
			return;
		} else {
			m_Log.logDebug(" updating data in ems_exptx_note table.. :", 1);
			DBRecord SourceRec = (DBRecord) aNotesReclist.elementAt(0);
			p_NoteRecord.SetColumnValue("note", SourceRec.GetColumnValue("note"));
			m_Log.logDebug(" Updated data in ems_exptx_note table.. :", 1);
		}
		// logging...
		m_Log.logExit(methodName, 1);
		// return value...
	}

	private void getItemNotesData(DBRecord p_ItemNoteRecord, EntityConnection p_connection)
	throws Exception {

		// logging..
		String methodName = "getItemNotesData()";
		String strNoteCode = null;

		// logging...
		m_Log.logEntry(methodName, 1);
		Vector ItemNotesList = null;
		// Get child records from ems_exptx_itm_note table
		ItemNotesList = p_ItemNoteRecord.GetChildRecords("ems_exptx_itm_note");

		if (ItemNotesList == null || ItemNotesList.isEmpty() == true) { return; }

		for (int i = 0; i < ItemNotesList.size(); i++) {
			Vector aItemNotesReclist = null;
			Object NoteObj = null;
			DBRecord ItemNote = null;
			ItemNote = (DBRecord) ItemNotesList.elementAt(i);
			strNoteCode = (String) ItemNote.GetColumnValue("note_code");
			NoteObj = ItemNote.GetColumnValue("note");

			if (NoteObj != null && !NoteObj.toString().trim().equals("")) {
				continue;
			}
			// Creating the query...
			m_Log.logDebug(" creating query to retrieve data from ems_note table :", 1);

			String strNotesSourceQuery = "Select note" + " from ems_note"
			+ " where note_code = :note_code  and" + " sub_org = :sub_org";
			// Passing parameters...
			DBRecord aemsNoteRec = new DBRecord("ems_note");
			aemsNoteRec.SetColumnValue("note_code", strNoteCode);
			aemsNoteRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);
			// Executing the query...
			m_Log.logDebug(" executing query to retrieve data from ems_note data :", 1);
			aItemNotesReclist = TradeSphere.runSelectSql(strNotesSourceQuery, aemsNoteRec, p_connection);

			if ((aItemNotesReclist == null) || aItemNotesReclist.isEmpty() == true) {
				continue;
			} else {
				m_Log.logDebug(" updating data in ems_exptx_itm_note table.. :", 1);
				DBRecord SourceRec = (DBRecord) aItemNotesReclist.elementAt(0);
				ItemNote.SetColumnValue("note", SourceRec.GetColumnValue("note"));
				m_Log.logDebug(" Updated data in ems_exptx_itm_note table.. :", 1);
			}
			// logging...
			m_Log.logExit(methodName, 1);
		}
	}

	private boolean emsUomExistsForProduct(String p_strProductId, EntityConnection p_connection) throws Exception {
		String methodName = "emsUomExistsForProduct";
		m_Log.logEntry(methodName, 30);

		Vector aNotesReclist = null;
		boolean bExists;

		int iCount = 0;

		String strQuery = "SELECT COUNT(*) COUNT FROM ems_uom WHERE uom_conv_id = '" + p_strProductId + "'";

		m_Log.logDebug("Executing query to retrieve data from ems_uom :" + strQuery, 30);
		aNotesReclist = TradeSphere.runSelectSql(strQuery, null, p_connection);

		iCount = ((Number)((DBRecord)(aNotesReclist.elementAt(0))).GetColumnValue("count")).intValue();

		if (iCount == 0) {
			bExists = false;
			m_Log.logDebug("Ems_uom doesn't exist for product: " + p_strProductId, 32);
		}
		else {
			bExists = true;
			m_Log.logDebug("Ems_uom exists for product: " + p_strProductId, 32);
		}

		m_Log.logExit(methodName, 30);
		return bExists;
	}

	private void pullEmsProdData(DBRecord p_dbrItem, EntityContainer p_aContainer, EntityConnection p_aConnection) throws Exception {
		String methodName = "pullEmsProdData";
		m_Log.logEntry(methodName, 30);

		String strProductId = (String) p_dbrItem.GetColumnValue("prod_id");
		String strQuery = "SELECT data_type, data_value " +
		"FROM ems_prod_data a, emss_type_value b " +
		"WHERE a.data_type = b.value " +
		"AND b.external_value = 'Y' " +
		"AND b.TYPE = 'V_TSE_TX_ITEM_REF_IND' " +
		"AND a.prod_id = '" + strProductId + "'";
		Vector vEmsProdDataList;
		DBRecord dbrProdData;
		DBRecord dbrItemRef;
		String strDataType;

		vEmsProdDataList = TradeSphere.runSelectSql(strQuery, null, p_aConnection);

		if (vEmsProdDataList == null || vEmsProdDataList.size() ==0) {
			m_Log.logDebug("Nothing in ems_prod_data to pull for product: " + strProductId, 30);
			return;
		}

		for (int i = 0; i < vEmsProdDataList.size(); i++) {
			dbrProdData = (DBRecord) vEmsProdDataList.elementAt(i);
			m_Log.logDebug("Processing ems_prod_data: " + dbrProdData.toString(), 30);
			strDataType = (String) dbrProdData.GetColumnValue("data_type");

			//Check if this data_type already exists in ems_exptx_itm_ref, update if exists otherwise insert
			dbrItemRef = BusinessUtil.getItemRef(strDataType, p_dbrItem, p_aContainer, m_Log);

			if (dbrItemRef == null) { //Create a new ems_exptx_itm_ref
				dbrItemRef = new DBRecord("ems_exptx_itm_ref");
				dbrItemRef.SetColumnValue("exptx_type", p_dbrItem.GetColumnValue("exptx_type"));
				dbrItemRef.SetColumnValue("exptx_num", p_dbrItem.GetColumnValue("exptx_num"));
				dbrItemRef.SetColumnValue("sub_org", p_dbrItem.GetColumnValue("sub_org"));
				dbrItemRef.SetColumnValue("item_num", p_dbrItem.GetColumnValue("item_num"));
				dbrItemRef.SetColumnValue("itm_ref_id", new Double(BusinessUtil.getNextId(p_dbrItem, "ems_exptx_itm_ref", "itm_ref_id", p_aContainer, m_Log)));
				dbrItemRef.SetColumnValue("reference_type", dbrProdData.GetColumnValue("data_type"));
				dbrItemRef.SetColumnValue("reference_num", dbrProdData.GetColumnValue("data_value"));
				p_aContainer.InsertRecord(dbrItemRef);
			}
			else {
				//Update the existing ems_exptx_itm_ref
				dbrItemRef.SetColumnValue("reference_type", dbrProdData.GetColumnValue("data_type"));
				dbrItemRef.SetColumnValue("reference_num", dbrProdData.GetColumnValue("data_value"));
			}
		}

		m_Log.logExit(methodName, 30);
	}

	private void setLgaCode(DBRecord p_dbrItem, DBRecord p_dbrProdCtry, EntityContainer p_aContainer, EntityConnection p_connection, RuleExecutionInfo aRuleExecInfo, int aSetId) throws Exception{
		String methodName = "setLgaCode";
		m_Log.logEntry(methodName, 30);
		m_Log.logDebug("Item is: " + p_dbrItem.GetKey().toString(), 2);
		m_Log.logDebug("Item is NON_DEMAND_ITEM", 2);
		String strItmExpCtry = BusinessUtil.getExporterCtry(p_dbrItem, p_aContainer, m_Log);
		m_Log.logDebug("Item export country: " + strItmExpCtry + " For item: " + p_dbrItem.GetKey().toString(),
				5);

		if (strItmExpCtry == null) {
			m_Log.logDebug("Item export country: " + strItmExpCtry + " is null ", 5);
		} else {
			DBRecord dbrItmCtryExp = BusinessUtil.getItemCountryRecord(p_dbrItem, strItmExpCtry, p_aContainer, m_Log);
			DBRecord dbrItmCtryExpNew =  new DBRecord("ems_exptx_itm_ctry");
			// Set LGA Code for the items exporter partner country code
			if (strItmExpCtry.equals("MY")) {
				dbrItmCtryExp.SetColumnValue("lga_code", "MITI");
			} else if (strItmExpCtry.equals("AU")) {
				dbrItmCtryExp.SetColumnValue("lga_code", "DECO");
			} else if (strItmExpCtry.equals("CA")) {
				dbrItmCtryExp.SetColumnValue("lga_code", "DFAIT");
			} else if (strItmExpCtry.equals("US")) {
				dbrItmCtryExp.SetColumnValue("lga_code", "BIS");
			} else if(strItmExpCtry.equals("DE")){
				dbrItmCtryExp.SetColumnValue("lga_code", "BAFA");
			}

			//String itemEccn = BusinessUtil.getEccnAndSubEccn(dbrItmCtryExp, strItmExpCtry, p_connection, m_Log);
			String strECCN = "";
			String strSubECCN = "";	
		    
			try {
				m_Log.logDebug("Getting ECCN from: " + dbrItmCtryExp.GetKey().toString(), 10);
				m_Log.logDebug("ECCN: " + dbrItmCtryExp.GetColumnValue("eccn_num").toString(), 10);
				if (dbrItmCtryExp.GetColumnValue("eccn_num") != null) {
					strECCN = (String) dbrItmCtryExp.GetColumnValue("eccn_num");
					strSubECCN = (String) dbrItmCtryExp.GetColumnValue("sub_eccn_num");
					if (strECCN.equals("5A002") && strSubECCN == null) {
						m_Log.logDebug("Eccn Num is 5A002 and subEccn is null. Inserting the sub-eccn as a. ", 5);
						dbrItmCtryExp.SetColumnValue("sub_eccn_num", "a.");
					}
					m_Log.logDebug("Eccn num [" + strECCN + "] sub Eccn [" + strSubECCN + "] for item: "+ dbrItmCtryExp.GetKey().toString(), 5);
				}
			} catch (Exception e) {
				m_Log.logError(e, 1);
			}
			// Insert record in ems_exptx_itm_ctry table... for item exporter country
			dbrItmCtryExpNew = dbrItmCtryExp.CopyRecord(true);
			m_Log.logDebug("Deleting record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10); 
			p_aContainer.DeleteRecordByKey(dbrItmCtryExp.GetKey());
			m_Log.logDebug("Inserting record in  ems_exptx_itm_ctry :" + dbrItmCtryExpNew.GetKey().toString(), 10); 
			p_aContainer.InsertRecord(dbrItmCtryExpNew);
			m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExpNew.GetKey().toString(), 10); 
			
			// Inserting the LGA code for US when the PTNR_EXPORTER is not US
			if(!strItmExpCtry.equals("US")){
				DBRecord dbrItmCtryExpUS = BusinessUtil.getItemCountryRecord(p_dbrItem, "US", p_aContainer, m_Log);
				
				if(dbrItmCtryExpUS != null){
					dbrItmCtryExpUS.SetColumnValue("lga_code", "BIS");
					
					DBRecord dbrItmCtryExpUSNew =  new DBRecord("ems_exptx_itm_ctry");
					dbrItmCtryExpUSNew = dbrItmCtryExpUS.CopyRecord(true);

					m_Log.logDebug("Deleting record in  ems_exptx_itm_ctry for US:" + dbrItmCtryExpUS.GetKey().toString(), 10); 
					p_aContainer.DeleteRecordByKey(dbrItmCtryExpUS.GetKey());
					
					m_Log.logDebug("Inserting record in  ems_exptx_itm_ctry for US:" + dbrItmCtryExpUSNew.GetKey().toString(), 10); 
					p_aContainer.InsertRecord(dbrItmCtryExpUSNew);
					m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry for US:" + dbrItmCtryExpUSNew.GetKey().toString(), 10);
				}
			}
		}
		m_Log.logExit(methodName, 30);
	}
	
	private void createOrUpdateItemCtryRecords(DBRecord p_dbrItem, DBRecord p_dbrProdCtry, EntityContainer p_aContainer, EntityConnection p_connection, RuleExecutionInfo aRuleExecInfo, int aSetId) throws Exception {
		String methodName = "createOrUpdateItemCtryRecords";
		m_Log.logEntry(methodName, 30);

		//Check if item_ctry record exists for US
		boolean bJustCreatedUSItemCtry = false;
		boolean bInsert = false;
		DBRecord dbrItmCtryUS = BusinessUtil.getItemCountryRecord(p_dbrItem, "US", p_aContainer, m_Log);
		if (dbrItmCtryUS == null || dbrItmCtryUS.GetColumnValue("eccn_num") == null) {
			bJustCreatedUSItemCtry = true;

			if (dbrItmCtryUS == null) {
				bInsert = true;
				m_Log.logDebug("Item country doesn't exist for US, will create one", 1);
				dbrItmCtryUS = new DBRecord("ems_exptx_itm_ctry");
			}
			else {
				m_Log.logDebug("Item country does exist for US with null ECCN, will update that", 1);
			}
			dbrItmCtryUS.SetColumnValue("ctry_code", MotProperties.CTRY_CODE_US);
			dbrItmCtryUS.SetColumnValue("item_num", p_dbrItem.GetColumnValue("item_num"));
			dbrItmCtryUS.SetColumnValue("exptx_num", p_dbrItem.GetColumnValue("exptx_num"));
			dbrItmCtryUS.SetColumnValue("exptx_type", p_dbrItem.GetColumnValue("exptx_type"));
			dbrItmCtryUS.SetColumnValue("sub_org", p_dbrItem.GetColumnValue("sub_org"));
			dbrItmCtryUS.SetColumnValue("lga_code", p_dbrProdCtry.GetColumnValue("lga_code"));
			
			//Check isECCNRollUpApplicable which returns ATO/PTO Models from Cache
			if(!BusinessUtil.isECCNRollUpApplicable(p_dbrItem, p_connection, m_Log)){
				dbrItmCtryUS.SetColumnValue("eccn_num", p_dbrProdCtry.GetColumnValue("eccn_num"));
				dbrItmCtryUS.SetColumnValue("sub_eccn_num", p_dbrProdCtry.GetColumnValue("sub_eccn_num"));
			}

			// Insert record in ems_exptx_itm_ctry table... for US
			if (bInsert) {
				p_aContainer.InsertRecord(dbrItmCtryUS);
				m_Log.logDebug(" Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryUS.GetKey().toString(), 10);
			}
		}
		
		String existingECCNValue = (String) p_dbrProdCtry.GetColumnValueConvertNull("eccn_num");
		
		m_Log.logDebug("existingECCNValue: " + existingECCNValue + " For item: " + p_dbrItem.GetKey().toString(), 5);
		/*
		if(existingECCNValue!=null && !existingECCNValue.equals("")){
			performEccnRollUp(p_dbrItem, dbrItmCtryUS, p_aContainer, p_connection);
		}
		m_Log.logDebug(" ECCN Value updated to "+dbrItmCtryUS.GetColumnValueConvertNull("eccn_num"), 10);
		*/
		//Check the item exporter country is configured for custom license rule,
		//If yes then possibly create a row in ems_exptx_itm_ctry for that ctry using the US item ctry record

		//Get item exporter country
		String strItmExpCtry = BusinessUtil.getExporterCtry(p_dbrItem, p_aContainer, m_Log);
     
                           //Phase1
                           //Get item secondary country
                           String strItmSecExpCtry = BusinessUtil.getSecondaryExporterCtry(p_dbrItem, p_aContainer, m_Log);
		m_Log.logDebug("Item export country: " + strItmExpCtry + " For item: " + p_dbrItem.GetKey().toString(), 5);

                           //Secondary Exporter Country Logic
		if(strItmSecExpCtry != null){
			m_Log.logDebug("Item secondary export country: " + strItmSecExpCtry + " For item: " + p_dbrItem.GetKey().toString(), 5);
				if (DBCache.elementExistsInCache("MOT_CUSTOM_LICENSE_ENABLED", strItmSecExpCtry)) {
				m_Log.logDebug("Custom License validation is enabled for country: " + strItmSecExpCtry, 2);
	
				//Check if item_ctry record exists for item exporter country
				DBRecord dbrItmCtryExp = BusinessUtil.getItemCountryRecord(p_dbrItem, strItmSecExpCtry, p_aContainer, m_Log);
				if (dbrItmCtryExp == null || dbrItmCtryExp.GetColumnValue("eccn_num") == null || bJustCreatedUSItemCtry) {
	
					if (dbrItmCtryExp != null) {
						m_Log.logDebug("Item country does exist for [" + strItmSecExpCtry + "], will delete and create a new one", 1);
						p_aContainer.DeleteRecordByKey(dbrItmCtryExp.GetKey());
					}
					else {
						m_Log.logDebug("Item country doesn't exist for [" + strItmSecExpCtry + "], will create one if ECCN/Sub is controlled", 1);
					}
	
					dbrItmCtryExp = dbrItmCtryUS.CopyRecord(true);
					dbrItmCtryExp.SetColumnValue("ctry_code", strItmSecExpCtry);
					String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", strItmSecExpCtry);
					
					m_Log.logDebug("Country Set :  "+dbrItmCtryExp.GetColumnValue("ctry_code"), 10);
					m_Log.logDebug("Lookup Value:  "+licType, 10);
					
					if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
						m_Log.logDebug("Inside Lookup logic.. will update eccn and sub eccn for exporter country:", 10);
						//copy eccn and sub eccn if available
						UpdateExportCountryEccnSubEccn(p_dbrItem, dbrItmCtryExp, p_connection);
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
					//Check if ECCN/sub is controlled
					}else if (BusinessUtil.controlledItem(dbrItmCtryExp, strItmSecExpCtry, p_connection, m_Log)) {
						m_Log.logDebug("Item is controlled: " + dbrItmCtryExp.GetKey().toString(), 2);
						//Get LGA Code for the items exporter partner country code
						dbrItmCtryExp.SetColumnValue("lga_code", DBCache.getCacheElementByColumn("MOT_CUSTOM_CTRY_LGA", "lga_code", strItmSecExpCtry + dbrItmCtryExp.GetColumnValue("eccn_num")));
	
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
	
					}else{
						m_Log.logDebug("Item is not controlled: " + dbrItmCtryExp.GetKey().toString(), 2);
						//Set LGA Code for the items exporter partner country code
						if(strItmSecExpCtry.equals("MY")){
							dbrItmCtryExp.SetColumnValue("lga_code", "MITI");
						}else if(strItmSecExpCtry.equals("AU")){
							dbrItmCtryExp.SetColumnValue("lga_code", "DECO");
						}else if(strItmSecExpCtry.equals("CA")){
							dbrItmCtryExp.SetColumnValue("lga_code", "DFAIT");
						}
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
	
					}
	
				}
	
			}
		}
        //End Phase1

        //Phase2-ICW
		String strItmICWCtry = BusinessUtil.getICWCtry(p_dbrItem, p_aContainer, m_Log);
		String strItmSecExpPtnr = BusinessUtil.getSecondaryExporterPtnr(p_dbrItem, p_aContainer, m_Log);
		String strItmICWPtnr = BusinessUtil.getICWPtnr(p_dbrItem, p_aContainer, m_Log);
		boolean isICWExporter = false;
		//Checking if the Secondary Exporter country and ICW country are the same or not
		if(strItmSecExpCtry != null && strItmICWCtry != null && strItmSecExpPtnr != null && strItmICWPtnr != null 
		&& strItmSecExpCtry.equals(strItmICWCtry) && strItmSecExpPtnr.equals(strItmICWPtnr)){
			m_Log.logDebug("The Secondary Exporter country: " + strItmSecExpCtry + " and ICW country: " + strItmICWCtry + " are the same, so skipping.", 10);
			m_Log.logDebug("The Secondary Exporter partner: " + strItmSecExpPtnr + " and ICW partner: " + strItmICWPtnr + " are the same, so skipping.", 10);
			isICWExporter = false;
		}
		else {
			m_Log.logDebug("The Secondary Exporter country: " + strItmSecExpCtry + " and ICW country: " + strItmICWCtry + " are NOT the same.", 10);
			m_Log.logDebug("The Secondary Exporter partner: " + strItmSecExpPtnr + " and ICW partner: " + strItmICWPtnr + " are NOT the same, so treating ICW as the third exporter.", 10);
			isICWExporter = true;
		}
		//ICW Country Logic
		if(strItmICWCtry != null && isICWExporter){
			m_Log.logDebug("Item ICW country: " + strItmICWCtry + " For item: " + p_dbrItem.GetKey().toString(), 5);
				if (DBCache.elementExistsInCache("MOT_CUSTOM_LICENSE_ENABLED", strItmICWCtry)) {
				m_Log.logDebug("Custom License validation is enabled for ICW country: " + strItmICWCtry, 2);
	
				//Check if item_ctry record exists for item exporter country
				DBRecord dbrItmCtryExp = BusinessUtil.getItemCountryRecord(p_dbrItem, strItmICWCtry, p_aContainer, m_Log);
				if (dbrItmCtryExp == null || dbrItmCtryExp.GetColumnValue("eccn_num") == null || bJustCreatedUSItemCtry) {
	
					if (dbrItmCtryExp != null) {
						m_Log.logDebug("Item country does exist for [" + strItmICWCtry + "], will delete and create a new one", 1);
						p_aContainer.DeleteRecordByKey(dbrItmCtryExp.GetKey());
					}
					else {
						m_Log.logDebug("Item country doesn't exist for [" + strItmICWCtry + "], will create one if ECCN/Sub is controlled", 1);
					}
	
					dbrItmCtryExp = dbrItmCtryUS.CopyRecord(true);
					dbrItmCtryExp.SetColumnValue("ctry_code", strItmICWCtry);
					String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", strItmICWCtry);
					
					m_Log.logDebug("Country Set :  "+dbrItmCtryExp.GetColumnValue("ctry_code"), 10);
					m_Log.logDebug("Lookup Value:  "+licType, 10);
					
					if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
						m_Log.logDebug("Inside Lookup logic.. will update eccn and sub eccn for exporter country:", 10);
						//copy eccn and sub eccn if available
						UpdateExportCountryEccnSubEccn(p_dbrItem, dbrItmCtryExp, p_connection);
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
					//Check if ECCN/sub is controlled
					}else if (BusinessUtil.controlledItem(dbrItmCtryExp, strItmICWCtry, p_connection, m_Log)) {
						m_Log.logDebug("Item is controlled: " + dbrItmCtryExp.GetKey().toString(), 2);
						//Get LGA Code for the items exporter partner country code
						dbrItmCtryExp.SetColumnValue("lga_code", DBCache.getCacheElementByColumn("MOT_CUSTOM_CTRY_LGA", "lga_code", strItmICWCtry + dbrItmCtryExp.GetColumnValue("eccn_num")));
	
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
	
					}else{
						m_Log.logDebug("Item is not controlled: " + dbrItmCtryExp.GetKey().toString(), 2);
						//Set LGA Code for the items exporter partner country code
						if(strItmICWCtry.equals("MY")){
							dbrItmCtryExp.SetColumnValue("lga_code", "MITI");
						}else if(strItmICWCtry.equals("AU")){
							dbrItmCtryExp.SetColumnValue("lga_code", "DECO");
						}else if(strItmICWCtry.equals("CA")){
							dbrItmCtryExp.SetColumnValue("lga_code", "DFAIT");
						}
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
	
					}
	
				}
	
			}
		}
		//End Phase2


		if(strItmExpCtry == null){
			//aRuleExecInfo
			BusinessUtil.handleRexMsg(aSetId, 9025, p_dbrItem, aRuleExecInfo,  p_aContainer, m_Log);
		}else{
		
			if (DBCache.elementExistsInCache("MOT_CUSTOM_LICENSE_ENABLED", strItmExpCtry)) {
				m_Log.logDebug("Custom License validation is enabled for country: " + strItmExpCtry, 2);
	
				//Check if item_ctry record exists for item exporter country
				DBRecord dbrItmCtryExp = BusinessUtil.getItemCountryRecord(p_dbrItem, strItmExpCtry, p_aContainer, m_Log);
				if (dbrItmCtryExp == null || dbrItmCtryExp.GetColumnValue("eccn_num") == null || bJustCreatedUSItemCtry) {
	
					if (dbrItmCtryExp != null) {
						m_Log.logDebug("Item country does exist for [" + strItmExpCtry + "], will delete and create a new one", 1);
						p_aContainer.DeleteRecordByKey(dbrItmCtryExp.GetKey());
					}
					else {
						m_Log.logDebug("Item country doesn't exist for [" + strItmExpCtry + "], will create one if ECCN/Sub is controlled", 1);
					}
	
					dbrItmCtryExp = dbrItmCtryUS.CopyRecord(true);
					dbrItmCtryExp.SetColumnValue("ctry_code", strItmExpCtry);
					String licType = (String) DBCache.getCacheElementByColumn("MOT_CUSTOM_LICENSE_ENABLED", "lic_type", strItmExpCtry);
					
					m_Log.logDebug("Country Set :  "+dbrItmCtryExp.GetColumnValue("ctry_code"), 10);
					m_Log.logDebug("Lookup Value:  "+licType, 10);
					
					if(licType!=null && licType.equalsIgnoreCase("LOOKUP")){
						m_Log.logDebug("Inside Lookup logic.. will update eccn and sub eccn for exporter country:", 10);
						//copy eccn and sub eccn if available
						UpdateExportCountryEccnSubEccn(p_dbrItem, dbrItmCtryExp, p_connection);
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
					//Check if ECCN/sub is controlled
					}else if (BusinessUtil.controlledItem(dbrItmCtryExp, strItmExpCtry, p_connection, m_Log)) {
						m_Log.logDebug("Item is controlled: " + dbrItmCtryExp.GetKey().toString(), 2);
						//Get LGA Code for the items exporter partner country code
						dbrItmCtryExp.SetColumnValue("lga_code", DBCache.getCacheElementByColumn("MOT_CUSTOM_CTRY_LGA", "lga_code", strItmExpCtry + dbrItmCtryExp.GetColumnValue("eccn_num")));
	
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
	
					}else{
						m_Log.logDebug("Item is not controlled: " + dbrItmCtryExp.GetKey().toString(), 2);
						//Set LGA Code for the items exporter partner country code
						if(strItmExpCtry.equals("MY")){
							dbrItmCtryExp.SetColumnValue("lga_code", "MITI");
						}else if(strItmExpCtry.equals("AU")){
							dbrItmCtryExp.SetColumnValue("lga_code", "DECO");
						}else if(strItmExpCtry.equals("CA")){
							dbrItmCtryExp.SetColumnValue("lga_code", "DFAIT");
						}
						m_Log.logDebug("Inserted record in  ems_exptx_itm_ctry :" + dbrItmCtryExp.GetKey().toString(), 10);
						// Insert record in ems_exptx_itm_ctry table... for item exporter country
						p_aContainer.InsertRecord(dbrItmCtryExp);
	
					}
	
				}
	
			}
		}
		m_Log.logExit(methodName, 30);
	}

	private void pullItemSubData(DBRecord p_dbrItem, EntityContainer p_aContainer, EntityConnection p_aConnection) throws Exception {
		String methodName = "pullItemSubData";
		m_Log.logEntry(methodName, 30);

		Vector vItemSubList;
		DBRecord dbrItmSub;
		DBRecord dbrEmsProd;
		String strSubProdId = "";
		String strDesc = "N/A";

		//Check if item sub exists and proceed only if it exists
		vItemSubList = p_aContainer.GetChildRecords(p_dbrItem.GetKey(), "ems_exptx_itm_sub");

		if (vItemSubList == null || vItemSubList.size() == 0) {
			m_Log.logDebug("Item sub doesn't exist for item: " + p_dbrItem.GetKey().toString(), 90);
			m_Log.logExit(methodName, 30);
			return;
		}

		//Iterate through sub items and pull the description
		for (int i=0; i<vItemSubList.size(); i++) {
			dbrItmSub = (DBRecord) vItemSubList.elementAt(i);
			if (dbrItmSub.GetColumnValue("prod_id") != null) {
				strSubProdId = (String) dbrItmSub.GetColumnValue("prod_id");
			}

			m_Log.logDebug("Processing Sub prod id [" + strSubProdId + "] for sub item: " + dbrItmSub.GetKey().toString(), 30);

			if (strSubProdId != null && strSubProdId.trim().length() != 0) { //Get the description
				dbrEmsProd = getProdDetail(strSubProdId, p_aConnection);
				if (dbrEmsProd != null && dbrEmsProd.GetColumnValue("std_desc") != null) strDesc = (String) dbrEmsProd.GetColumnValue("std_desc");

				m_Log.logDebug("Sub prod id [" + strSubProdId + "], and its description: " + strDesc, 30);
				dbrItmSub.SetColumnValue("description", strDesc);
			}
		}

		m_Log.logExit(methodName, 30);
	}

	// ### GS 08/15/2012 Start ###
	
	//
	// round the unit price value to the appropriate number of decimal places
	// if the unit price value is null then set it to zero
	//
	// this method reads the unit price column value, rounds it, then updates the unit price column value
	//
	private BigDecimal roundUnitPrice(DBRecord itemRecord, String unitPriceColName, int decimalPlaces) throws Exception {
		String methodName = "roundUnitPrice";
		m_Log.logEntry(methodName, 30);
		
		BigDecimal bdUnitPriceValue;
		Object UnitPriceObj = itemRecord.GetColumnValue(unitPriceColName);
		
		if (UnitPriceObj != null) {
			m_Log.logDebug(" CALCULATING unit price value for : " + unitPriceColName, 5);
			double dUnitPriceValue = ((Number) itemRecord.GetColumnValue(unitPriceColName)).doubleValue();
			bdUnitPriceValue = new BigDecimal(dUnitPriceValue);
			bdUnitPriceValue = bdUnitPriceValue.setScale(decimalPlaces, BigDecimal.ROUND_HALF_UP);
		} else {
			m_Log.logDebug(" unit price value set to 0 for: " + unitPriceColName, 5);
			bdUnitPriceValue = new BigDecimal("0");
		}
		
		itemRecord.SetColumnValue(unitPriceColName, bdUnitPriceValue);
		m_Log.logDebug(" setting unit price value for : " + unitPriceColName + " to: " + bdUnitPriceValue, 1);
		
		m_Log.logExit(methodName, 30);
		return bdUnitPriceValue;
	}
	
	//
	// calculates and round the extended price value to the 2 decimal places
	// the extended price value is the unit price value times the quantity (ordered or shipped)
	//
	// this method takes the unit price value passed in, calculates the extended price, rounds it, 
	// then updates the extended price column value
	//
	private BigDecimal roundExtendedPrice(DBRecord itemRecord, String extendedPriceColName, BigDecimal bdUnitPriceValue, BigDecimal bdQty) throws Exception {
		String methodName = "roundExtendedPrice";
		m_Log.logEntry(methodName, 30);
		
		BigDecimal bdExtendedPriceValue;
		
		bdExtendedPriceValue = bdUnitPriceValue.multiply(bdQty);
		bdExtendedPriceValue = bdExtendedPriceValue.setScale(2, BigDecimal.ROUND_HALF_UP);
		
		itemRecord.SetColumnValue(extendedPriceColName, bdExtendedPriceValue);
		m_Log.logDebug(" setting extended price value for : " + extendedPriceColName + " to: " + bdExtendedPriceValue, 1);
		
		m_Log.logExit(methodName, 30);
		return bdExtendedPriceValue;
	}

	// ### GS 08/15/2012 End ###
	
	// ### GS 09/05/2012 Start ###
	//
	private void buySellFreightForwarder(int pSetId, EntityContainer pContainer) throws Exception {
		String methodName = "buySellFreightForwarder";
		m_Log.logEntry(methodName, 30);
		
		// get the ems_exptx and ems_exptx_trans records so we can access a few key fields.
		DBRecord aEmsExptxRec = (DBRecord) pContainer.GetRecordsByTableName("ems_exptx").elementAt(0);
	
		DBRecord aEmsExptxTransRec = null;
		Vector<DBRecord> aEmsExptxTransRecList = (Vector<DBRecord>) pContainer.GetRecordsByTableName("ems_exptx_trans");
		
		if(aEmsExptxTransRecList!=null && aEmsExptxTransRecList.size() > 0){
			aEmsExptxTransRec = aEmsExptxTransRecList.elementAt(0);
		}
		// get the buy sell indicator and carrier name fields
		Object buySellIndObj = aEmsExptxRec.GetColumnValue("user_varchar_6");
		Object carrierNameObj = null;
		
		if(aEmsExptxTransRec!=null){
			carrierNameObj = aEmsExptxTransRec.GetColumnValue("carrier_id");
		}
		
		// set the buy sell indicator to TRUE if ems_exptx.user_varchar_6 is Y, else set it to FALSE (if NULL or N)
		boolean buySellInd =  buySellIndObj != null && ((String) buySellIndObj).equalsIgnoreCase("Y") ? true : false;
		
		// check if this is a buy sell transaction and that it is a shipment transaction
		if (buySellInd && pSetId == 40007) {
			m_Log.logDebug(" Transaction is a Buy-Sell Shipment", 5);
			
			Vector aEmsExptxPtnrList = pContainer.GetRecordsByTableName("ems_exptx_ptnr");
			
			// check if there is one or more partners on the transaction
			if (aEmsExptxPtnrList != null && aEmsExptxPtnrList.size() > 0 ) {
				m_Log.logDebug("ems_exptx_ptnr list size: " + aEmsExptxPtnrList.size(), 5);
				
				boolean forwarderFoundInd = false;
				
				// iterate over all partners on the transaction to see if there is an
				// existing freight forwarder partner on the transaction
				for (int i = 0; i < aEmsExptxPtnrList.size(); i++) {
					DBRecord aPtnrRec = null;
					aPtnrRec = (DBRecord) aEmsExptxPtnrList.elementAt(i);
					
					m_Log.logDebug(" ### sub_org: " + aPtnrRec.GetColumnValue("sub_org") +
							", exptx_type: " + aPtnrRec.GetColumnValue("exptx_type") +
							", exptx_num: " + aPtnrRec.GetColumnValue("exptx_num") +
							", ptnr_type: " + aPtnrRec.GetColumnValue("ptnr_type") +
							", ptnr_id: " + aPtnrRec.GetColumnValue("ptnr_id") +
							", name_1: " + aPtnrRec.GetColumnValue("name_1"), 10
					);
					
					// check if the current partner has a partner type of PTNR_FORWARDER
					if (((String) aPtnrRec.GetColumnValue("ptnr_type")).equals("PTNR_FORWARDER")) {
						m_Log.logDebug(" found existing PTNR_FORWARDER, deleting: " + aPtnrRec.GetKey().toString(), 1);
						forwarderFoundInd = true;
						
						// delete the existing freight forwarder parnter from the list of transaction partners
						pContainer.DeleteRecordByKey(aPtnrRec.GetKey());
						break;
					}
				}
				
				if (!forwarderFoundInd) {
					m_Log.logDebug(" existing PTNR_FORWARDER was not found", 1);
				}
				
			} else {
				m_Log.logDebug("ems_exptx_ptnr list is null or size is 0", 5);
			}
			
			// check if the Carrier Name (ems_exptx_trans.carrier_id) is populated
			if (carrierNameObj != null && ((String) carrierNameObj).trim().length() != 0) {
				String carrierName = (String) carrierNameObj;
				
				m_Log.logDebug(" Carrier Name: " + carrierName, 1);
				
				// check if there is a corresponding freight forwarder partner id for the specified carrier name
				if (DBCache.elementExistsInCache("MOT_BUY_SELL_FORWARDER", carrierName)) {
					
					// get the PTNR_FORWARDER partner id from the db cache based on the carrier name interfaced from R12
					String forwarderPtnrId = (String) DBCache.getCacheElementByColumn("MOT_BUY_SELL_FORWARDER", "ptnr_id", carrierName);
					
					m_Log.logDebug(" Forwarder Partner ID found in MOT_BUY_SELL_FORWARDER cache: " + forwarderPtnrId + " adding PTNR_FORWARDER partner", 1);
					
					// Create a new ems_exptx_ptnr record with the values needed for the PTNR_FORWARDER transaction partner record
					DBRecord forwarderEmsExptxPtnr = new DBRecord("ems_exptx_ptnr");
					forwarderEmsExptxPtnr.SetColumnValue("ptnr_type", "PTNR_FORWARDER");
					forwarderEmsExptxPtnr.SetColumnValue("exptx_num", aEmsExptxRec.GetColumnValue("exptx_num"));
					forwarderEmsExptxPtnr.SetColumnValue("exptx_type", aEmsExptxRec.GetColumnValue("exptx_type"));
					forwarderEmsExptxPtnr.SetColumnValue("sub_org", aEmsExptxRec.GetColumnValue("sub_org"));
					forwarderEmsExptxPtnr.SetColumnValue("ptnr_id", forwarderPtnrId);

					// add the new freight forwarder parnter to the list of transaction partners
					pContainer.InsertRecord(forwarderEmsExptxPtnr);
					
				} else {
					m_Log.logDebug(" Forwarder Partner ID Not found in MOT_BUY_SELL_FORWARDER cache no PTNR_FORWARDER partner will be added", 1);
				}
				
			} else {
				m_Log.logDebug(" Carrier Name is NULL or is the empty string, No Freight Forwarder added", 1);
			}
			
		} else {
			m_Log.logDebug(" Not a Buy-Sell Shipment Transaction", 5);
		}
		
		m_Log.logExit(methodName, 30);
	}
	//
	// ### GS 09/05/2012 End   ###

	private BigDecimal processLineItem(DBRecord anItmRec, int decimalPlaces, boolean bManualTxn, boolean bIntercoConsol, int aSetId, 
		String strExptxSubType, BigDecimal bdExtendedPriceSubTotal, EntityContainer aContainer, EntityConnection aConnection) 
		throws Exception {	
		
			// define BigDecimal objects to hold all unit and extended prices
			BigDecimal bdSalesUnitPrice, bdCustomsUnitPrice, bdTranferUnitPrice, bdPrintUnitPrice, bdUnitValue;
			BigDecimal bdSalesExtPrice, bdCustomsExtPrice, bdTranferExtPrice, bdPrintExtPrice, bdExtValue, bdAddExtPrice;
			
			// for each unit price, read in the interfaced value, round it to the appropriate number of
			// decimal places (5) then update the column value
			bdSalesUnitPrice   = roundUnitPrice(anItmRec, "val_unit_pric", decimalPlaces);
			bdCustomsUnitPrice = roundUnitPrice(anItmRec, "val_nchg_unit_pric", decimalPlaces);
			bdTranferUnitPrice = roundUnitPrice(anItmRec, "val_tfer_unit_pric", decimalPlaces);

			if (bManualTxn) {
				//For MANUAL transactions copy val_unit_pric to user_number_1
				bdUnitValue = bdSalesUnitPrice;
				anItmRec.SetColumnValue("user_number_1", bdUnitValue);
			} else {
				// else just round it to the appropriate number of decimal places
				bdUnitValue = roundUnitPrice(anItmRec, "user_number_1", decimalPlaces);
			}
			
			// if the customs unit price (val_nchg_unit_pric) is > 0 then use that else use sales unit 
			// price (val_unit_pric), additionally check if the txn is interco consol and the partner 
			// exporter is configured, if true then use the transfer unit price
			m_Log.logDebug("Using priority logic to decide the unit price to print", 1);
			bdPrintUnitPrice = new BigDecimal("0");
	
			if (bdCustomsUnitPrice.doubleValue() > 0.0) {
				m_Log.logDebug("Choosing no charge/customs unit price for printing", 1);
				bdPrintUnitPrice = bdCustomsUnitPrice;
				anItmRec.SetColumnValue("val_wrnt_flg", "Y");
			} else {
				m_Log.logDebug("Choosing sales unit price for printing", 1);
				bdPrintUnitPrice = bdSalesUnitPrice;
			}
	
			m_Log.logDebug("Checking transfer unit price value :", 1);
			
			if (bIntercoConsol) {
				//Get exporter
				String strItemExporter = BusinessUtil.getItemExporterID(anItmRec, aContainer, m_Log);
				//Check if this exporter is configured for interco consol
				if (DBCache.elementExistsInCache("MOT_INTERCON_EXP", strItemExporter)) {
					m_Log.logDebug("Exporter [" + strItemExporter + "] is configured for interco consol",1);
					m_Log.logDebug("User number4 override for interco consol ==> Choosing transfer unit price for printing: " + bdTranferUnitPrice.doubleValue(), 1);
						bdPrintUnitPrice = bdTranferUnitPrice;
				}
				else {
					m_Log.logDebug("Exporter [" + strItemExporter + "] is NOT configured for interco consol",90);
				}
			}
			
			m_Log.logDebug("Storing unit price for printing in user_number_4 field: " + bdPrintUnitPrice.doubleValue(), 1);
			
			anItmRec.SetColumnValue("user_number_4", bdPrintUnitPrice);
			
			// determine the quantity for the transaction 
			// qty_ord for orders and qty_shipped for shipments & deliveries
			BigDecimal bdQty;
			Number numQty;
			
			//Existing logic would work for Order and Shipment
			Object qtyObj = anItmRec.GetColumnValue(aSetId == 40006 ? "qty_ord" : "qty_shipped");
			
			//Now check if its a Delivery and update qtyObj
			if(strExptxSubType!=null && strExptxSubType.equals("DELIVERY")){
				qtyObj = anItmRec.GetColumnValue("qty_shipped");
				m_Log.logDebug("This transaction has Delivery as EXPTX_SUB_TYPE - Setting qtyObj with qty_shipped ", 10);
			}
			
			if (qtyObj != null) {
				
				//Existing logic would work for Order and Shipment
				numQty = (Number) anItmRec.GetColumnValue(aSetId == 40006 ? "qty_ord" : "qty_shipped");
				
				//Now check if its a Delivery and update numQty	
				if(strExptxSubType!=null && strExptxSubType.equals("DELIVERY")){
					numQty = (Number) anItmRec.GetColumnValue("qty_shipped");
					m_Log.logDebug("This transaction has Delivery as EXPTX_SUB_TYPE - Setting numQty with qty_shipped "+numQty, 10);
				}
				
				double dQty = numQty.doubleValue();
				bdQty = new BigDecimal(dQty);
			} else {
				bdQty = new BigDecimal("0");
			}
			
			// for each extended price, calculate it (qty * unit price) then round it to 2 decimal places
			// finally updated the column value
			bdSalesExtPrice   = roundExtendedPrice(anItmRec, "val_ext_pric",      bdSalesUnitPrice,   bdQty);
			bdCustomsExtPrice = roundExtendedPrice(anItmRec, "val_nchg_ext_pric", bdCustomsUnitPrice, bdQty);
			bdTranferExtPrice = roundExtendedPrice(anItmRec, "val_tfer_ext_pric", bdTranferUnitPrice, bdQty);
			bdPrintExtPrice   = roundExtendedPrice(anItmRec, "user_number_5",     bdPrintUnitPrice,   bdQty);
			bdExtValue        = roundExtendedPrice(anItmRec, "user_number_2",     bdUnitValue,        bdQty);
			bdAddExtPrice = bdPrintUnitPrice.multiply(bdQty);
			// Check if item is not an Intangible and then add to bdExtendedPriceSubTotal if it is not
			if(!(BusinessUtil.isIntangible(anItmRec, aContainer, m_Log))){
	    	   // sum up the extended printing price as the extended price sub total
	    	   bdExtendedPriceSubTotal = bdExtendedPriceSubTotal.add(bdAddExtPrice);
                   m_Log.logDebug("Adding "+bdAddExtPrice +" to bdExtendedPriceSubTotal: "+bdExtendedPriceSubTotal, 10);
	        }
			
			m_Log.logDebug("processLineItem - bdExtendedPriceSubTotal: "+bdExtendedPriceSubTotal, 10);
	        return bdExtendedPriceSubTotal;
	}
	
	private void UpdateExportCountryEccnSubEccn(DBRecord p_dbrItem, DBRecord dbrItmCtryExp, EntityConnection aConnection) throws Exception {
			// Creating the query...
			m_Log.logDebug(" creating query to retrieve data from ems_prod_ctry :", 1);
			String strProductSourceQuery = "Select eccn_num, sub_eccn_num, lga_code from ems_prod_ctry " 
					+ " where prod_id = :prod_id  and ctry_code = :ctry_code and " + " sub_org = :sub_org";
			// Passing parameters...
			DBRecord aemsprodctryRec = new DBRecord("ems_prod_ctry");
			aemsprodctryRec.SetColumnValue("prod_id", p_dbrItem.GetColumnValue("prod_id"));
			aemsprodctryRec.SetColumnValue("ctry_code", dbrItmCtryExp.GetColumnValue("ctry_code"));
			aemsprodctryRec.SetColumnValue("sub_org", MotProperties.SUB_ORG_100);

			// Executing the query...
			m_Log.logDebug(" executing query to retrieve data from ems_prod_ctry :", 1);
			Vector aProductReclist = TradeSphere.runSelectSql(strProductSourceQuery, aemsprodctryRec, aConnection);

			if ((aProductReclist == null) || aProductReclist.isEmpty() == true) {
				//No Records Obtained for the Exporter Country so Nullify the US Values so that it gets caught in ECCNValidationRule.
				dbrItmCtryExp.SetColumnValue("eccn_num", null);
				dbrItmCtryExp.SetColumnValue("sub_eccn_num", null);
				dbrItmCtryExp.SetColumnValue("lga_code", null);
				return;
			} else {

				// update record in ems_exptx_itm table..
				DBRecord SourceRec = (DBRecord) aProductReclist.elementAt(0);
				m_Log.logDebug("updating dbrItmCtryExp record :", 1);
				//Check isECCNRollUpApplicable which returns ATO/PTO Models from Cache
				if(!BusinessUtil.isECCNRollUpApplicable(p_dbrItem, aConnection, m_Log)){
					dbrItmCtryExp.SetColumnValue("eccn_num", SourceRec.GetColumnValue("eccn_num"));
					dbrItmCtryExp.SetColumnValue("sub_eccn_num", SourceRec.GetColumnValue("sub_eccn_num"));
				}
				dbrItmCtryExp.SetColumnValue("lga_code", SourceRec.GetColumnValue("lga_code"));
				
			}
				
		}
}