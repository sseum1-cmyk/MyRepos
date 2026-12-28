package com.mot.ts.integration;

/**
 * <pre>
 *  This class will hold the Tracking Details for a transaction.
 *
 *   <b>Maintenance History:</b>
 *    By          Date      Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      11/06/12  Intial creation
 * <pre>
 * 
 */


public class TrackingDetails {
	public String trackingNumber;
	public String[] shipmentNumbers;

	public TrackingDetails() {
		trackingNumber = null;
		shipmentNumbers = new String[1];
	}



	public String getTrackingNumber() {
		return trackingNumber;
	}



	protected void setTrackingNumber(String trackingNumber) {
		this.trackingNumber = trackingNumber;
	}



	public String[] getShipmentNumbers() {
		return shipmentNumbers;
	}



	protected void setShipmentNumbers(String[] shipmentNumbers) {
		this.shipmentNumbers = shipmentNumbers;
	}
	
	public String toString()
    {
        StringBuffer st = new StringBuffer("");

        st.append("Tracking Number: ")
        .append(trackingNumber == null ? "** Not Defined **" : trackingNumber)
        .append(" - ")
        .append("Number Of Shipments: ")
        .append(shipmentNumbers == null ? 0 : shipmentNumbers.length)
        .append(" - ")
        .append("Shipments: [ ");
        if(shipmentNumbers!=null && shipmentNumbers.length>0){
        	for(int i=0;i<shipmentNumbers.length;i++){
        		st.append(shipmentNumbers[i]==null?"** None **" :shipmentNumbers[i]);
        		if(i+1<shipmentNumbers.length)
        			st.append(" , ");
        		else
        			st.append(" ]");
        	}
        }
        
        return st.toString();
    }
}