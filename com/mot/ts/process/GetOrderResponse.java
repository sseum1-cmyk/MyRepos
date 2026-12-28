package com.mot.ts.process;

import com.mot.ts.util.TradeSphere;
import com.mot.ts.exception.ConfigException;
import com.mot.ts.integration.TransactionResult;
//import com.mot.ts.integration.LineHold;
//import com.mot.ts.integration.LineOpen;
import com.mot.ts.integration.Hold;
import com.mot.ts.integration.*;
import com.mot.ts.util.LogUtil;


import java.util.*;

import vastera.core.invoker.*;
import vastera.core.utils.*;
import java.io.*;
import vastera.core.entitymanagement.*;
import java.sql.*;
import org.w3c.dom.*;
import org.xml.sax.*;



/**
 ************************************************************************************
 * <P>
 * </P>
 ************************************************************************************
 */
public class GetOrderResponse  // supply the edi_id as the input parameter
{

        // private static String m_ClassName = GetOrderResponse.class.getName();
        private static String m_ClassName = "";


	private static LogUtil m_Log;

	static {
		try {
			// Create an instance of LogUtil class
			m_Log = new LogUtil("mot_gor", m_ClassName);  // set logging debug 1 to 100 in extention engine
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(e);
		}
	}

	public void GetOrderResponse(int p_EdiId) throws Exception {   

		EntityConnection aEntityConnection = null;
		
		TransactionResult tr1;

		try {
                        aEntityConnection = EntityManager.GetDatabaseConnection();
                        String aSQL = "select response_message from ems_edi where edi_id = " + p_EdiId;
			PreparedStatement aStmt = aEntityConnection.PrepareStatement (aSQL);

			ResultSet aResultSet = aStmt.executeQuery();
                        
			// m_Log.logDebug("*** Start Get Order Response Program *** ",1);
                        m_Log.logDebug("*** EDI ID *** : " + p_EdiId,1);

                            
                        while (aResultSet.next()) {

                                String aSerializedWork = aResultSet.getString(1);

                                Document aDoc = VasXMLUtils.GetDocumentBuilder().parse(new InputSource(new StringReader(aSerializedWork)));

                                tr1 = (TransactionResult) SLMarshalFactory.DeserializeSingleValue("UTF-8", VasXMLUtils.GetElementContents(aDoc.getDocumentElement()).getBytes("UTF-8"), Object.class);

				
                                m_Log.logDebug("Order Header Id: "+ tr1.getTransNum(),1);
				m_Log.logDebug("Transaction Type: "+ tr1.getTransType(),1);
				m_Log.logDebug("Transaction Status: "+ tr1.getTransStatus(),1);
				m_Log.logDebug("Sub Org: "+ tr1.getTransOrg(),1);
				m_Log.logDebug("Line Hold Exists: "+ tr1.lineHoldExists(),1);
				// m_Log.logDebug("Forwarder Name: "+ tr1.getForwarderName(),1);

                                Hold header_holds[] = tr1.getHeaderHolds();
                                // m_Log.logDebug("Transaction Hold Count: "+ header_holds.length,1);

                                for (int n=0; n<header_holds.length; n++) {

                                    m_Log.logDebug("Transaction Hold_Code: "+ header_holds[n].getCode(),1);
                                    m_Log.logDebug("Transaction Hold_Desc: "+ header_holds[n].getDescription(),1);
                                }


                                // m_Log.logDebug("Transaction Hold List: " + tr1.getTransactionHolds(),1);


				LineHold lh_list[] = tr1.getLineHoldList();
				LineOpen lo_list[] = tr1.getLineOpenList();

				
				if (lh_list != null && lh_list.length > 0) {
					// m_Log.logDebug("Line Holds Count: "+lh_list.length,1);

			
					for (int i=0; i<lh_list.length; i++) {
                                                m_Log.logDebug("Hold Line_Id: "+lh_list[i].getLineNumber(),1);
						m_Log.logDebug("Hold Line_Number: "+lh_list[i].getLineId(),1);

                                                //m_Log.logDebug("Hold Count: "+lh_list[i].getHolds().length,1);

                                                Hold holds[] = lh_list[i].getHolds();


                                                for (int k=0; k<holds.length; k++) {

                                                    m_Log.logDebug("Line Hold_Code: "+ holds[k].getCode(),1);
                                                    m_Log.logDebug("Line Hold_Desc: "+ holds[k].getDescription(),1);
                                                }
 					}
				}
				
				if (lo_list != null && lo_list.length > 0) {
					m_Log.logDebug("Line Opens#: "+lo_list.length,1);	
		
					for (int i=0; i<lo_list.length; i++) {
                                            m_Log.logDebug("Open Line_Id: "+ lo_list[i].getLineNumber(),1);
                                            m_Log.logDebug("Open Line_Number: "+lo_list[i].getLineId(),1);
					}
				}
                        }

		} catch (Exception e) {

			e.printStackTrace();
		}
		finally
		{
			EntityManager.FreeConnection(aEntityConnection);
		}
	}
}

