package com.mot.ts.integration;

/**
 * <pre>
 *  This class holds the customized TradeSphere compliance validation results for a transaction.
 *  An array of this object will be passed as the return value from the Transaction API.
 *  
 *  This class will also be used by TradeSphere while writing unsolicited export determination 
 *  results to ems_edi table. 
 *  An instance of this class will be serialized to a XML and stored 
 *  in ems_edi.response_message column. 
 *  Use Vastera APIs to deserialize and then use the getter methods to access 
 *  the attributes of this class. Sample code to deserialize:
 *  	String aMesg = response_mesg_from_ems_edi_table
 *  	Document aDoc = VasXMLUtils.GetDocumentBuilder().parse(
 *  					new InputSource(new StringReader(aMesg)));
 *  	TransactionResult result = (TransactionResult) SLMarshalFactory.DeserializeSingleValue(
 *  								"UTF-8", VasXMLUtils.GetElementContents(
 *  								aDoc.getDocumentElement()).getBytes("UTF-8"), Object.class);
 *
 *  <b>Detailed design reference:</b> 3.4.5
 *
 * <b>Maintenance History:</b>
 *    By          Date      Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/05/06  Intial creation
 *    rkrishn1    01/02/09  Added fields for forwarder's info
 *    rkrishn1    02/03/09  Added transaction holds member along with get/set methods.
 *    rkrishn1    02/16/09  Added logic to populate the hold data 
 * <pre>
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">Detailed design document</a>
 */

import java.util.*;

public class TransactionResult {
	public String m_TransType;
	public String m_TransNum;
	public String m_TransOrg;
	public String m_TransStatus;
	public String m_DeliveryId;

        public String m_forwarderId;
        public String m_forwarderName;
        public String m_forwarderAddr1;
        public String m_forwarderAddr2;
        public String m_forwarderAddr3;
        public String m_forwarderCity;
        public String m_forwarderState;
        public String m_forwarderZip;
        public String m_forwarderCountryCode;
        public String m_forwarderCountryName;

        /** 
         * A list of hold code and descriptions as to why the transaction/header
         * went on hold. 
         * NOTE: The array list class type cannot be serialized by TS serializer.
         */
        public ArrayList<Hold> transactionHolds = new ArrayList<Hold>();

        /**
         * This array will be populated by the contents of the transactionHolds ArrayList
         */
        public Hold[] headerHolds;
	
        public boolean m_LineHoldExists;
	
	public LineHold[] m_LineHoldList;
	
	public LineOpen[] m_LineRecivedList;
	
	public TrackingDetails trackingDetails;
	
	public TransactionResult() {
		trackingDetails = null;
	}
		
	public TrackingDetails getTrackingDetails() {
		return trackingDetails;
	}

	protected void setTrackingDetails(TrackingDetails trackingDetails) {
		this.trackingDetails = trackingDetails;
	}

	public TransactionResult(String transType, String transNum, String transOrg) {
		m_TransType = transType;
		m_TransNum = transNum;
		m_TransOrg = transOrg;
	}

	/**
	 * @return
	 * Value of true means this transaction has one or more line holds. 
	 * Value of false means this transaction has no line holds.
	 */
	public boolean lineHoldExists() {
		return m_LineHoldExists;
	}

	protected void setLineHoldExists(boolean lineHoldExists) {
		m_LineHoldExists = lineHoldExists;
	}
	
	/**
	 * @return
	 * Returns the TradeSphere transaction number (ems_exptx.exptx_num)
	 */
	public String getTransNum() {
		return m_TransNum;
	}

	protected void setTransNum(String transNum) {
		m_TransNum = transNum;
	}

	/**
	 * @return
	 * Returns the TradeSphere sub org (ems_exptx.sub_org)
	 */
	public String getTransOrg() {
		return m_TransOrg;
	}

	protected void setTransOrg(String transOrg) {
		m_TransOrg = transOrg;
	}

	/**
	 * @return
	 * Returns the customized transaction level status. 
	 * Valid values are OPEN and HOLD.
	 */
	public String getTransStatus() {
		return m_TransStatus;
	}

	protected void setTransStatus(String transStatus) {
		m_TransStatus = transStatus;
	}

	/**
	 * @return
	 * Returns the TradeSphere transaction type (ems_exptx.exptx_type)
	 * Valid values are EXPTX_ORDER and EXPTX_SHIPMENT
	 */
	public String getTransType() {
		return m_TransType;
	}

	protected void setTransType(String transType) {
		m_TransType = transType;
	}
	
	/**
	 * @return
	 * Returns the delivery id (ems_exptx.user_varchar_5)
	 * Valid only for shipments, for orders this will always return a null
	 */
	public String getDeliveryId() {
		return m_DeliveryId;
	}

	protected void setDeliveryId(String deliveryId) {
		m_DeliveryId = deliveryId;
	}

	/**
	 * @return
	 * Returns the list of line holds. 
	 * null is returned when there are no line holds or when 
	 * export determination response was not customized.
	 */
	public LineHold[] getLineHoldList() {
		return m_LineHoldList;
	}

	protected void setLineHoldList(LineHold[] lineHoldList) {
		m_LineHoldList = lineHoldList;
	}
	
	/**
	 * @return
	 * Returns the list of lines that passed all complaince validations.
	 * null is returned when there are no lines that passed validation or when 
	 * export determination response was not customized.
	 */
	public LineOpen[] getLineOpenList() {
		return m_LineRecivedList;
	}

	protected void setLineOpenList(LineOpen[] lineOpenList) {
		m_LineRecivedList = lineOpenList;
	}

        public String getForwarderID() {
          return m_forwarderId;
        }
      
        public void setForwarderID(String forwarderId) {
          this.m_forwarderId = forwarderId;
        }
      
        public String getForwarderName() {
          return m_forwarderName;
        }
      
        public void setForwarderName(String forwarderName) {
          this.m_forwarderName = forwarderName;
        }
      
        public String getForwarderAddr1() {
          return m_forwarderAddr1;
        }
      
        public void setForwarderAddr1(String forwarderAddr1) {
          this.m_forwarderAddr1 = forwarderAddr1;
        }
      
        public String getForwarderAddr2() {
          return m_forwarderAddr2;
        }
      
        public void setForwarderAddr2(String forwarderAddr2) {
          this.m_forwarderAddr2 = forwarderAddr2;
        }
      
        public String getForwarderAddr3() {
          return m_forwarderAddr3;
        }
      
        public void setForwarderAddr3(String forwarderAddr3) {
          this.m_forwarderAddr3 = forwarderAddr3;
        }
      
        public String getForwarderCity() {
          return m_forwarderCity;
        }
      
        public void setForwarderCity(String forwarderCity) {
          this.m_forwarderCity = forwarderCity;
        }
      
        public String getForwarderState() {
          return m_forwarderState;
        }
      
        public void setForwarderState(String forwarderState) {
          this.m_forwarderState = forwarderState;
        }
      
        public String getForwarderZip() {
          return m_forwarderZip;
        }
      
        public void setForwarderZip(String forwarderZip) {
          this.m_forwarderZip = forwarderZip;
        }
      
        public String getForwarderCountryName() {
          return m_forwarderCountryName;
        }
      
        public void setForwarderCountryName(String forwarderCountryName) {
          this.m_forwarderCountryName = forwarderCountryName;
        }

        public String getForwarderCountryCode() {
          return m_forwarderCountryCode;
        }
      
        public void setForwarderCountryCode(String forwarderCountryCode) {
          this.m_forwarderCountryCode = forwarderCountryCode;
        }

        /**
         * Concatenate City, State and Zip code.
         * A comma and a space is used as the delimiter between the city and the state.
         * A double space is used as the delimiter between the state and postal code.
         * A double space is used between the postal code and countrycode
         * Null fields will be replace with "".
         * @return Concatenated city, state and zip code.
         */
        public String getForwarderCityStateZip()
        {
          StringBuffer result = new StringBuffer("");
          
          result.append(m_forwarderCity == null ? "" : m_forwarderCity)
                .append(", ")
                .append(m_forwarderState == null ? "" : m_forwarderState)
                .append("  ")
                .append(m_forwarderZip == null ? "" : m_forwarderZip)
                .append("  ")
                .append(m_forwarderCountryCode == null ? "" : m_forwarderCountryCode);

          // If all the fields are empty, we don't want to return a string with just a comma
          // in it
          if (result.equals(","))
            return "";
          else
            return result.toString();
        }

        public ArrayList<Hold> getTransactionHolds() {
          return transactionHolds;
        }

        public void setTransactionHolds(ArrayList<Hold> transactionHolds) {
            this.transactionHolds = transactionHolds;
        }

        public void setHeaderHolds(ArrayList holds)
        {
            if (holds.size() > 0)
            {
                headerHolds = new Hold[holds.size()];
                for (int i = 0; i < holds.size(); ++i)
                {
                    Hold h = (Hold)holds.get(i);
                    // Create a new instance of Hold object as the hold object
                    // in the arraylist cannot be serialized.
                    //new Hold(new String(h.getCode()), new String(h.getDescription()));

                    headerHolds[i] = new Hold(h.getCode(), 
                                                h.getDescription());
                }
            }
        }


        public Hold[] getHeaderHolds() 
        {
            return headerHolds;
        }
}