package com.mot.ts.integration;

/**
 * <pre>
 *  This class will be used by TradeSphere while writing unsolicited RPL 
 *  response to ems_edi table. 
 *  An instance of this class will be serialized to a XML and stored 
 *  in ems_edi.response_message column. 
 *  
 *  Use Vastera APIs to deserialize and then use the getter methods to access 
 *  partner id, type and status. Sample code to deserialize:
 *  	String aMesg = response_mesg_from_ems_edi_table
 *  	Document aDoc = VasXMLUtils.GetDocumentBuilder().parse(
 *  					new InputSource(new StringReader(aMesg)));
 *  	PartnerResponse rplResponse = (PartnerResponse) SLMarshalFactory.DeserializeSingleValue(
 *  								"UTF-8", VasXMLUtils.GetElementContents(
 *  								aDoc.getDocumentElement()).getBytes("UTF-8"), Object.class);
 * 
 *	
 *
 *  <b>Detailed design reference:</b> 3.4.4
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/25/2006   Initial creation
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

public class PartnerResponse {
	public String strPartnerType;

	public String strPartnerID;

	public String strPartnerStatus;

	// Default constructor
	public PartnerResponse() {
	}

	// Set methods...
	protected void setPartnerIdValue(String PartnerID) {
		strPartnerID = PartnerID;
	}

	protected void setPartnerTypeValue(String PartnerType) {
		strPartnerType = PartnerType;
	}

	protected void setPartnerStatusValue(String PartnerStatus) {
		strPartnerStatus = PartnerStatus;
	}

	/**
	 * @return
	 * Returns the partner id of the customer
	 */
	public String getPartnerId() {
		return strPartnerID;
	}

	/**
	 * @return
	 * Returns the partner type of the customer as stored in TradeSphere
	 */
	public String getPartnerType() {
		return strPartnerType;
	}

	/**
	 * @return
	 * Returns the Partner Status, valid values are:
	 * P - Determined to be on RPL by the engine and 
	 * 			waiting to be reviewed by an user 
	 * N -  Partner is not on RPL
	 * Y -  User made a decison that partner is on the RPL
	 */
	public String getPartnerStatus() {
		return strPartnerStatus;
	}

}
