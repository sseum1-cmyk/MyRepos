package com.mot.ts.integration;

/**
 * <pre>
 *  This class holds the details of a line hold
 *
 *  <b>Detailed design reference:</b> 3.4.5
 *  
 * <b>Maintenance History:</b>
 *    By          Date      Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/05/06  Intial creation
 *    rkrishn1    02/03/09  Added holds variable along with get/set methods.
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

import java.util.ArrayList;

public class LineHold {

  public String m_LineId;

  public String m_LineNumber;

  public String[] m_Mesgs;

  /**
   * The hold code and description collection.
   * NOTE: ArrayList is not serializable by TS
   */
  public ArrayList<Hold> holdsList = new ArrayList<Hold>();
  public Hold[] holds;
  public LicenseDetails[] m_licenseDetails;
  public ArrayList<LicenseDetails> licenseList = new ArrayList<LicenseDetails>();

  /**
   * @return Returns the Oracle Line Id (ems_exptx_itm.item_num)
   */
  public String getLineId() {
    return m_LineId;
  }

  protected void setLineId(String lineId) {
    m_LineId = lineId;
  }

  /**
   * @return Returns the Oracle Line Number (ems_exptx_itm.user_varchar_3)
   */
  public String getLineNumber() {
    return m_LineNumber;
  }

  protected void setLineNumber(String lineNum) {
    m_LineNumber = lineNum;
  }

  protected String[] getMesgs() {
  // public String[] getMesgs() {
    return m_Mesgs;
  }

  protected void setMesgs(String[] mesgs) {
    m_Mesgs = mesgs;
  }

  public ArrayList<Hold> getHoldsList() {
    return holdsList;
  }

  public void setHoldsList(ArrayList<Hold> holdsList) {
    this.holdsList = holdsList;
  }


  public void setHolds(ArrayList dummyHoldsList)
  {
    if (holdsList.size() > 0)
    {
      holds = new Hold[dummyHoldsList.size()];
      
      for (int i = 0; i < dummyHoldsList.size(); ++i)
      {
        Hold h = (Hold)dummyHoldsList.get(i);
        holds[i] = new Hold(h.getCode(), h.getDescription());
      }
    }    
  }

  public void setHolds(Hold[] dummyHoldsList)
  {
	  this.holds = dummyHoldsList;
  }
  
  public Hold[] getHolds()
  {
    return holds;
  }

  public LicenseDetails[] getLicenseDetails() {
		return m_licenseDetails;
	}

  public void setLicenseDetails(LicenseDetails[] dummyHoldsList) {
	  this.m_licenseDetails = dummyHoldsList;
  }
  
  public void setLicenseDetails(ArrayList<LicenseDetails> dummyHoldsList) {
	if (dummyHoldsList.size() > 0){
		m_licenseDetails = new LicenseDetails[dummyHoldsList.size()];
      
		for (int i = 0; i < dummyHoldsList.size(); ++i){
			LicenseDetails ld = (LicenseDetails)dummyHoldsList.get(i);
      //APAC Phase 2 and Q2OE-1765 - Pheonix
			// m_licenseDetails[i] = new LicenseDetails(ld.getCtryCode(), ld.getLicenseDecision(), ld.getLicenseDetails(), ld.getLicenseExpiryDate(), ld.getLicenseValue());
      m_licenseDetails[i] = new LicenseDetails(ld.getCtryCode(), ld.getLicenseDecision(), ld.getLicenseDetails(), ld.getLicenseExpiryDate());
		}
    }    
  }
	
  public ArrayList<LicenseDetails> getLicenseList() {
	  return licenseList;
  }

  public void setLicenseList(ArrayList<LicenseDetails> licenseList) {
	  this.licenseList = licenseList;
  }
  
}
