package com.mot.ts.integration;

/**
 * <pre>
 *  This class holds the details of a license details
 *
 *  <b>Detailed design reference:</b> 3.4.5
 *  
 * <b>Maintenance History:</b>
 *    By          Date      Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      07/01/16  Intial creation
 *    
 * <pre>
 * 
 */


public class LicenseDetails {

	public String m_CtryCode;
  
	public String m_LicenseDecision;
  
	public String m_LicenseDetails;

    public String m_LicenseExpiryDate;
            
    // //Q2OE-1765 - Pheonix
	// public String m_LicenseValue;

	public LicenseDetails(){
		
	}
	//Pheonix
			// public LicenseDetails(String m_CtryCode, String m_LicenseDecision, String m_LicenseDetails, String m_LicenseExpiryDate, String m_LicenseValue){
    public LicenseDetails(String m_CtryCode, String m_LicenseDecision, String m_LicenseDetails, String m_LicenseExpiryDate) {
		this.m_CtryCode = m_CtryCode;
		this.m_LicenseDecision = m_LicenseDecision;
		this.m_LicenseDetails = m_LicenseDetails;
        this.m_LicenseExpiryDate = m_LicenseExpiryDate;
        // //Q2OE-1765 - Pheonix
		// this.m_LicenseValue = m_LicenseValue;
	}
	
	public String getCtryCode() {
		return m_CtryCode;
	}
	
	public void setCtryCode(String m_CtryCode) {
		this.m_CtryCode = m_CtryCode;
	}
	
	public String getLicenseDecision() {
		return m_LicenseDecision;
	}
	
	public void setLicenseDecision(String m_LicenseDecision) {
		this.m_LicenseDecision = m_LicenseDecision;
	}
	
	public String getLicenseDetails() {
		return m_LicenseDetails;
	}
	
	public void setLicenseDetails(String m_LicenseDetails) {
		this.m_LicenseDetails = m_LicenseDetails;
	}

	//APAC off COf - Phase2
	public String getLicenseExpiryDate() {
		return m_LicenseExpiryDate;
	}

	public void setLicenseExpiryDate(String m_LicenseExpiryDate) {
		this.m_LicenseExpiryDate = m_LicenseExpiryDate;
	}
	//APAC off COF - Phase 2 - End
	
	// //Q2OE-1765 - Pheonix
	// public String getLicenseValue() {
	// 	return m_LicenseValue;
	// }

	// public void setLicenseValue(String m_LicenseValue) {
	// 	this.m_LicenseValue = m_LicenseValue;
	// }
	// //End Q2OE-1765 - Pheonix
  
}