	package com.mot.ts.integration;

	import java.util.ArrayList;

	/**
	 * <pre>
	 *  This class holds the details of a line that passed TradeSphere compliance validation
	 *  
	 *  <b>Detailed design reference:</b> 3.4.5
	 *
	 * <b>Maintenance History:</b>
	 *    By          Date      Comments
	 *    ----------------------------------------------------------------------
	 *    c1406c      06/05/06  Intial creation
	 * <pre>
	 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
	 */

	public class LineOpen {

		public String m_LineId;
		
		public String m_LineNumber;
		
		public LicenseDetails[] m_licenseDetails;
		
		public ArrayList<LicenseDetails> licenseList = new ArrayList<LicenseDetails>();
		
		
		/**
		 * @return
		 * Returns the Oracle Line Id (ems_exptx_itm.item_num) 
		 */
		public String getLineId() {
			return m_LineId;
		}

		protected void setLineId(String lineId) {
			m_LineId = lineId;
		}
		
		/**
		 * @return
		 * Returns the Oracle Line Number (ems_exptx_itm.user_varchar_3) 
		 */
		public String getLineNumber() {
			return m_LineNumber;
		}

		protected void setLineNumber(String lineNum) {
			m_LineNumber = lineNum;
		}

		public LicenseDetails[] getLicenseDetails() {
			return m_licenseDetails;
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
		
		public void setLicenseDetails(LicenseDetails[] dummyHoldList) {
			this.m_licenseDetails = dummyHoldList;
		}
		
		public ArrayList<LicenseDetails> getLicenseList() {
			return licenseList;
		}

		public void setLicenseList(ArrayList<LicenseDetails> licenseList) {
			this.licenseList = licenseList;
		}

		
	}


