package com.mot.ts.util;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import vastera.core.appnotif.MessageRequest;
import vastera.core.appnotif.NotificationManager;
import vastera.core.entitymanagement.DBRecord;
import vastera.core.entitymanagement.EntityConnection;
import vastera.core.entitymanagement.EntityManager;

public class SanityCheck {
	
	private static LogUtil m_log;
	private static String m_ClassName = SanityCheck.class.getName();
	private static EntityConnection aConnection;
		
	static {

		try {
			m_log = new LogUtil("mot_datamaputil", m_ClassName);
			
		} catch (Exception e) {
			e.printStackTrace();
		}

	}
	
	public static  void validate(){
		Integer aSetId = null;
		List<String> errorsList = new ArrayList<String>();
		String[] validPartnerTypes = { "PTNR_INTER_CONSIGNEE","PTNR_VENDOR", "PTNR_BILL_TO", "PTNR_SHIP_TO","PTNR_ULT_CONSIGNEE", "PTNR_INVOICE_TO","PTNR_DST_CNTR_BILL_TO", "PTNR_DST_CNTR_SHIP_TO" };
		String datamapValue = null;
		String[] invalidCharacters = {"\u00BF","?","*"};
		String[] validYesNoTypes = {"Y","N"};
		String[] validUltimateConsigneeTypes = {"D","G","O","R"};
		String[] validMSIRelatedParty = {"MOTOROLA  SOLUTIONS","ADVANCED INTERNATIONAL ELECTRONIC EQUIPMENT COMPANY", "AGENT VIDEO INTELLIGENCE LTD.", "BAR-MOT COMMUNICATION LTD.", "BLUEFIRE SECURITY TECHNOLOGIES, INC.", "BRIEFCAM LTD.", "CLARIGO TECHNOLOGY (SHANGHAI) CO., LTD.", "COMPXCHANGE, INC.", "CRISNET, INC.", "DANSK BEREDSKABSKOMMUNIKATION A/S", "EMERGENCY CALLWORKS, INC.", "INFOPOWER, INC.", "INO SERVICOS ESPECIALIZADOS DE TELECOMUNICACOES, LTDA", "INVISIX, INC.", "IRIDIUM INDIA TELECOM, LTD.", "IRIDIUM SUDAMERICA CORPORATION", "MESHNETWORKS, INC.", "MICROPOWER TECHNOLOGIES, INC.", "MOTOROLA BULGARIA EAD", "MOTOROLA CARD, INC.", "MOTOROLA CYPRUS HOLDING LIMITED", "MOTOROLA ELECTRONICA DE PUERTO RICO, INC." , "MOTOROLA INTERNATIONAL NETWORK VENTURES, INC.", "MOTOROLA IRIDIUM NETWORK INVESTMENTS, INC.",  "MOTOROLA MAROC SA", "MOTOROLA NIGERIA LIMITED", "MOTOROLA PACIFIC COMMUNICATIONS, INC.", "MOTOROLA SISTEM COZUMLERI TICARET VE SERVIS LIMITED SIRKETI", "MOTOROLA SMR, INC.", "MOTOROLA SUDAMERICA HOLDINGS, INC.", "MOTOROLA TELECOMMUNICATIONS BANGLADESH PRIVATE LIMITED",  "MV I LLC", "NETWORK VENTURES I, INC.", "OQO, INC.", "PACIFIC IRIDIUM GATEWAY TAIWAN COMPANY, LIMITED", "PELLION TECHNOLOGIES INC.", "PERSONAL SECURITY AND SAFETY SYSTEMS, INC.",  "POLSKA TELEFONIA WIEJSKA \"PTW\" SP. Z.O.O.",  "PT MOTOROLA SOLUTIONS INDONESIA", "SEED VENTURE FUND",  "SHANGHAI NEW MARGIN VENTURE CAPITAL CO. LTD.", "SHANGHAI NEW MARGIN VENTURE CAPITAL ENTERPRISE",  "SHOTSPOTTER, INC.", "SIRESP - GESTAO DE REDES DIGITAIS DE SEGURANCA E EMERGENCIA S.A.", "SOFTWARE CORPORATION OF AMERICA, INC", "SPEAKTOIT, INC.", "SPORTVISION, INC.", "TALKING DRUM, INC." , "TCS INSURANCE COMPANY OF IRELAND LIMITED", "TCS REINSURANCE COMPANY OF IRELAND, LTD.", "TEKION, INC.", "TETRA IRELAND COMMUNICATIONS LIMITED ", "TETRON SICHERHEITSNETZ EINRICHTUNGS- UND BETRIEBSGMBH", "TRX SYSTEMS, INC.", "TWISTED PAIR SOLUTIONS UK, INC.", "TWISTED PAIR SOLUTIONS, INC.", "U.S. LEO SERVICES, INC.", "VERTEX STANDARD (SUZHOU) CO., LTD.", "VERTEX STANDARD LMR, INC.", "VERTEX STANDARD TRADEMARK HOLDING LLC", "VERTEX STANDARD USA, INC.", "WINPHORIA NETWORKS HOLDINGS, INC."};
		String flagYes = "Y";
		String flagNo = "N";
		
		try {
			
			// Get Connection
			aConnection = EntityManager.GetDatabaseConnection();
			
			String GET_DATAMAP_PARTNER_LOAD_VALUE_SQL = "select alt_value from ems_clienttype_value where client_type_group = 'MOT_DATAMAP_USER' and client_type = 'DATAMAP_TYPES' and client_type_value = 'MOT_PARTNER_LOAD'";
			Vector vList = TradeSphere.runSelectSql(GET_DATAMAP_PARTNER_LOAD_VALUE_SQL, null, aConnection);
			
			if(vList!=null){
				DBRecord dbrCacheElement = (DBRecord) vList.elementAt(0);
				datamapValue = (String) dbrCacheElement.GetColumnValue("alt_value");
			}
			
			m_log.logDebug("Datamap Value : "+datamapValue,10);
			String PARTNERS_LOAD_SQL = "select ptnr_id, ptnr_type, sub_org, name_1, name_2, address_1, address_2, ctry_code, milit_end_user_flg, " +
					"user_varchar_1, user_varchar_2, party_related_flg, sys_varchar_3 from ems_ptnr where b2b_source_system = 'GREENFIELD' " +
					"and user_varchar_7 = '"+datamapValue+"'";
			m_log.logDebug("PARTNERS_LOAD_SQL  "+PARTNERS_LOAD_SQL, 10);
			
			PreparedStatement ps = aConnection.PrepareStatement(PARTNERS_LOAD_SQL);
			ResultSet rs = ps.executeQuery();
			
			/*DBRecord fetchPtnrRec = new DBRecord();
			fetchPtnrRec.SetColumnValue("user_varchar_7", datamapValue);*/
			//Vector vPartnerList = TradeSphere.runSelectSql(PARTNERS_LOAD_SQL, null, aConnection);

            boolean printStart = true;
            int counter = 0;
            //if(vPartnerList!=null && vPartnerList.size()>0){
            	//for(int i=0;i<vPartnerList.size();i++){
            	while(rs.next()){
            		boolean isRelatedPartyMSI = false;
            		String nameMatch = "";
            		//DBRecord ptnrRec = (DBRecord)vPartnerList.elementAt(i);
            		
	                if(printStart){
	                      m_log.logDebug("Loaded Data... Finding errors....", 10);
	                      
	                      printStart = false;
	                }
	                counter++;
	                if(counter%100000==0){
	                      m_log.logDebug("Processed "+counter+ " records", 10);
	                      
	                }
	                
	                /*String partnerId = (String) (ptnrRec.GetColumnValue("ptnr_id")!=null?ptnrRec.GetColumnValue("ptnr_id"):null);
	                String partnerType = (String) (ptnrRec.GetColumnValue("ptnr_type")!=null?ptnrRec.GetColumnValue("ptnr_type"):null);
	                String name1 = (String) (ptnrRec.GetColumnValue("name_1")!=null?ptnrRec.GetColumnValue("name_1"):null);
	                String name2 = (String) (ptnrRec.GetColumnValue("name_2")!=null?ptnrRec.GetColumnValue("name_2"):null);
	                String address1 = (String) (ptnrRec.GetColumnValue("address_1")!=null?ptnrRec.GetColumnValue("address_1"):null);
	                String address2 = (String) (ptnrRec.GetColumnValue("address_2")!=null?ptnrRec.GetColumnValue("address_2"):null);
	                String ctryCode = (String) (ptnrRec.GetColumnValue("ctry_code")!=null?ptnrRec.GetColumnValue("ctry_code"):null);
	                String militEndUserFlg = (String) (ptnrRec.GetColumnValue("milit_end_user_flg")!=null?ptnrRec.GetColumnValue("milit_end_user_flg"):null);
	                String govCustUSFlg = (String) (ptnrRec.GetColumnValue("user_varchar_1")!=null?ptnrRec.GetColumnValue("user_varchar_1"):null);
	                String govCustNonUSFlg = (String) (ptnrRec.GetColumnValue("user_varchar_2")!=null?ptnrRec.GetColumnValue("user_varchar_2"):null);
	                String partyRelatedFlg = (String) (ptnrRec.GetColumnValue("party_related_flg")!=null?ptnrRec.GetColumnValue("party_related_flg"):null);
	                //String relatedParty = (String) (ptnrRec.GetColumnValue("user_varchar_3");
	                String ultimateConsigneeType = (String) (ptnrRec.GetColumnValue("sys_varchar_3")!=null?ptnrRec.GetColumnValue("sys_varchar_3"):null);*/
	                String partnerId = rs.getString("ptnr_id");
	                String partnerType = rs.getString("ptnr_type");
	                String name1 = rs.getString("name_1");
	                String name2 = rs.getString("name_2");
	                String address1 = rs.getString("address_1");
	                String address2 = rs.getString("address_2");
	                String ctryCode = rs.getString("ctry_code");
	                String militEndUserFlg = rs.getString("milit_end_user_flg");
	                String govCustUSFlg = rs.getString("user_varchar_1");
	                String govCustNonUSFlg = rs.getString("user_varchar_2");
	                String partyRelatedFlg = rs.getString("party_related_flg");
	                //String relatedParty = (String) (ptnrRec.GetColumnValue("user_varchar_3");
	                String ultimateConsigneeType = rs.getString("sys_varchar_3");
	                
	                
	                if(!StringUtil.isNumeric(partnerId)){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"PTNR_ID"+"|"+"Found Non-numeric Partner ID ");
	                      m_log.logDebug("Found Non-numeric Partner ID "+partnerId, 10);
	                }
	                
	                
	                if(!Arrays.asList(validPartnerTypes).contains(partnerType.toUpperCase())){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"PTNR_TYPE"+"|"+"Found Invalid Partner Type ");
	                      m_log.logDebug("Found Invalid Partner Type "+partnerType+" for Partner Id "+partnerId, 10);
	                }
	                
	                if(name1==null || name1.equals("")){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"NAME_1"+"|"+"Name_1 is null ");
	                      m_log.logDebug("Name_1 is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                if(name2==null || name2.equals("")){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"NAME_2"+"|"+"Name_2 is null ");
	                      m_log.logDebug("Name_2 is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                if(address1==null || address1.equals("")){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"ADDRESS_1"+"|"+"Address_1 is null ");
	                      m_log.logDebug("Address_1 is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                if(ctryCode==null || ctryCode.equals("")){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"CTRY_CODE"+"|"+"Country Code is null ");
	                      m_log.logDebug("Country Code is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                //validate Military Flag, GOV CUST US Flag, GOV CUST NON-US Flag only for Customers
	                if(partnerType!=null && !partnerType.equalsIgnoreCase("PTNR_VENDOR")){
	                      if(militEndUserFlg==null || militEndUserFlg.equals("")){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"MILIT_END_USER_FLG"+"|"+"Military Flag is null ");
	                            m_log.logDebug("Military Flag is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      
	                      if(govCustUSFlg==null || govCustUSFlg.equals("")){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"USER_VARCHAR_1"+"|"+"Gov Cust US Flag is null ");
	                            m_log.logDebug("Gov Cust US Flag is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      
	                      if(govCustNonUSFlg==null || govCustNonUSFlg.equals("")){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"USER_VARCHAR_2"+"|"+"Gov Cust Non-US Flag is null ");
	                            m_log.logDebug("Gov Cust Non-US Flag is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                }
	                
	                if(partyRelatedFlg==null || partyRelatedFlg.equals("")){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"PARTY_RELATED_FLG"+"|"+"Party Related Flag is null ");
	                      m_log.logDebug("Party Related Flag is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                if(partnerType!=null && partnerType.equals("PTNR_ULT_CONSIGNEE")){
	                      if(ctryCode!=null && !ctryCode.equals("US") && (ultimateConsigneeType==null || ultimateConsigneeType.equals(""))){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"SYS_VARCHAR_3"+"|"+"Ultimate Consignee Type is null ");
	                            m_log.logDebug("Ultimate Consignee Type is null for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      if(ctryCode!=null && !ctryCode.equals("US") && ultimateConsigneeType!=null && !Arrays.asList(validUltimateConsigneeTypes).contains(ultimateConsigneeType.toUpperCase())){
	                      	 errorsList.add(partnerId+"|"+partnerType+"|"+"SYS_VARCHAR_3"+"|"+"Found Invalid Data in UltimateConsigneeType "+ ultimateConsigneeType);
	                           m_log.logDebug("Found Invalid Data in UltimateConsigneeType "+ ultimateConsigneeType +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                }
	                
	                if(hasInvalidWhiteSpaces(partnerId)){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"PTNR_ID"+"|"+"Found 2 or More Spaces in Partner ID ");
	                      m_log.logDebug("Found 2 or More Spaces in Partner ID "+partnerId, 10);
	                }
	                
	                if(hasInvalidWhiteSpaces(partnerType)){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"PTNR_TYPE"+"|"+"Found 2 or More Spaces in Partner Type ");
	                      m_log.logDebug("Found 2 or More Spaces in Partner Type "+partnerType+" for Partner Id "+partnerId, 10);
	                }
	                
	                if(hasInvalidWhiteSpaces(name1)){
	                	errorsList.add(partnerId+"|"+partnerType+"|"+"NAME_1"+"|"+"Found 2 or More Spaces in Name_1 "+name1);
                    m_log.logDebug("Found 2 or More Spaces in Name_1 "+name1 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                if(hasInvalidWhiteSpaces(name2)){
	                      errorsList.add(partnerId+"|"+partnerType+"|"+"NAME_2"+"|"+"Found 2 or More Spaces in Name_2 "+name2);
                    m_log.logDebug("Found 2 or More Spaces in Name_2 "+name2 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	               /* if(hasInvalidWhiteSpaces(address1)){
	                      errorsList.add("Found 2 or More Spaces in Address_1 "+address1 +" for Partner Id "+partnerId+" and Partner Type "+partnerType);
                    m_log.logDebug("Found 2 or More Spaces in Address_1 "+address1 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                if(hasInvalidWhiteSpaces(address2)){
	                      errorsList.add("Found 2 or More Spaces in Address_2 "+address2 +" for Partner Id "+partnerId+" and Partner Type "+partnerType);
                      m_log.logDebug("Found 2 or More Spaces in Address_2 "+address2 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                }
	                
	                for(String validMSIParty : validMSIRelatedParty){
	                	if(name1 !=null && !name1.trim().equals("") && name1.toUpperCase().contains(validMSIParty)){
	                		isRelatedPartyMSI = true;
	                		nameMatch = name1;
	                	}
	                	
	                	if(!isRelatedPartyMSI && name2 !=null && !name2.trim().equals("") && name2.toUpperCase().contains(validMSIParty)){
	                		isRelatedPartyMSI = true;
	                		nameMatch = name2;
	                	}
	                }
	                */
	                //Need AI to understand Related Party is MSI Entity
          	 	/*if(isRelatedPartyMSI && partyRelatedFlg!=null && partyRelatedFlg.equalsIgnoreCase(flagNo)){
          	 		errorsList.add("Party Related Flag "+partyRelatedFlg +" with MSI Entity match "+nameMatch+" for Partner Id "+partnerId+" and Partner Type "+partnerType );
                      m_log.logDebug("Party Related Flag "+partyRelatedFlg +" with MSI Entity match "+nameMatch+" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
          	 	}*/
	                 	
	                for(String s : invalidCharacters){
	                      if(partnerType!=null && !partnerType.trim().equals("") && partnerType.contains(s)){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"PTNR_TYPE"+"|"+"Found Invalid Data "+partnerType);
	                            m_log.logDebug("Found Invalid Data "+partnerType+" for Partner Id "+partnerId, 10);
	                      }
	                      
	                      if(name1!=null && !name1.trim().equals("") && name1.toUpperCase().contains(s)){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"NAME_1"+"|"+"Found Invalid Data in Name_1 "+name1);
	                            m_log.logDebug("Found Invalid Data in Name_1 "+name1 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);         
	                      }
	                      
	                      if(name2!=null && !name2.trim().equals("") && name2.toUpperCase().contains(s)){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"NAME_2"+"|"+"Found Invalid Data in Name_2 "+name2);
	                            m_log.logDebug("Found Invalid Data in Name_2 "+name2 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      
	                      if(address1!=null && !address1.trim().equals("") && address1.toUpperCase().contains(s)){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"ADDRESS_1"+"|"+"Found Invalid Data in Address_1 "+address1);
	                            m_log.logDebug("Found Invalid Data in Address_1 "+address1 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      
	                      if(address2!=null && !address2.trim().equals("") && address2.toUpperCase().contains(s)){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"ADDRESS_2"+"|"+"Found Invalid Data in Address_2 "+address2);
	                            m_log.logDebug("Found Invalid Data in Address_2 "+address2 +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      
	                      if(ctryCode!=null && !ctryCode.trim().equals("") && ctryCode.toUpperCase().contains(s)){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"CTRY_CODE"+"|"+"Found Invalid Data in Country Code "+ctryCode);
	                            m_log.logDebug("Found Invalid Data in Country Code "+ctryCode +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }
	                      
	                      if(militEndUserFlg!=null && ((!militEndUserFlg.trim().equals("") && militEndUserFlg.toUpperCase().contains(s)) || 
	                                  !Arrays.asList(validYesNoTypes).contains(militEndUserFlg.toUpperCase()))){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"MILIT_END_USER_FLG"+"|"+"Found Invalid Data in Military Flag "+militEndUserFlg);
	                            m_log.logDebug("Found Invalid Data in Military Flag "+militEndUserFlg +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }else if(militEndUserFlg!=null && Arrays.asList(validYesNoTypes).contains(militEndUserFlg.toUpperCase())){
	                            
	                            //Validate GOV_CUST_US and GOV_CUST_NON_US
	                            if(govCustUSFlg!=null && (!govCustUSFlg.trim().equals("") && govCustUSFlg.toUpperCase().contains(s) || 
	                                        !Arrays.asList(validYesNoTypes).contains(govCustUSFlg.toUpperCase()))){
	                                  errorsList.add(partnerId+"|"+partnerType+"|"+"USER_VARCHAR_1"+"|"+"Found Invalid Data in Gov Cust US Flag "+govCustUSFlg);
	                                  m_log.logDebug("Found Invalid Data in Gov Cust US Flag "+govCustUSFlg +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                            }
	                            
	                            
	                            if(govCustNonUSFlg!=null && (!govCustNonUSFlg.trim().equals("") && govCustNonUSFlg.toUpperCase().contains(s) || 
	                                        !Arrays.asList(validYesNoTypes).contains(govCustNonUSFlg.toUpperCase()))){
	                                  errorsList.add(partnerId+"|"+partnerType+"|"+"USER_VARCHAR_2"+"|"+"Found Invalid Data in Gov Cust Non-US Flag "+govCustNonUSFlg);
	                                  m_log.logDebug("Found Invalid Data in Gov Cust Non-US Flag "+govCustNonUSFlg +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                            }
	                      }
	                      
	                      if(partyRelatedFlg!=null && (!partyRelatedFlg.trim().equals("") && partyRelatedFlg.toUpperCase().contains(s) || 
	                                  !Arrays.asList(validYesNoTypes).contains(partyRelatedFlg.toUpperCase()))){
	                            errorsList.add(partnerId+"|"+partnerType+"|"+"PARTY_RELATED_FLG"+"|"+"Found Invalid Data in Party Related Flag "+partyRelatedFlg);
	                            m_log.logDebug("Found Invalid Data in Party Related Flag "+partyRelatedFlg +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                      }else if(partyRelatedFlg!=null && partyRelatedFlg.equalsIgnoreCase(flagYes)){
	                            //Need AI to understand Related Party is MSI Entity
	                    	 	/*if(!isRelatedPartyMSI){
	                    	 		errorsList.add("Party Related Flag "+partyRelatedFlg +" with No MSI Entity match "+nameMatch+" for Partner Id "+partnerId+" and Partner Type "+partnerType );
		                            m_log.logDebug("Party Related Flag "+partyRelatedFlg +" with No MSI Entity match "+nameMatch+" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                    	 	}*/
	                      }
	                      
	                      if(partnerType!=null && partnerType.equals("PTNR_ULT_CONSIGNEE")){
	                    	  if(ultimateConsigneeType!=null && (!ultimateConsigneeType.trim().equals("") && ultimateConsigneeType.toUpperCase().contains(s) || 
	                    		  !Arrays.asList(validUltimateConsigneeTypes).contains(ultimateConsigneeType.toUpperCase()))){
	                    		  errorsList.add(partnerId+"|"+partnerType+"|"+"SYS_VARCHAR_3"+"|"+"Found Invalid Data in UltimateConsigneeType "+ ultimateConsigneeType);
	                              m_log.logDebug("Found Invalid Data in UltimateConsigneeType "+ ultimateConsigneeType +" for Partner Id "+partnerId+" and Partner Type "+partnerType, 10);
	                          }
	                    }
	                }
            	}
          //}
            m_log.logDebug("Completed Processing "+counter+ " records", 10);
          //Send email with errors caught
			if(errorsList!=null && errorsList.size() > 0){
				int notificationId = 11016;
	           String body = "";
	           Date sysDate = new Date();
	           SimpleDateFormat formatter = new SimpleDateFormat("dd-MMM-yyyy HH:mm"); 
	           String strSysDate = formatter.format(sysDate);
	           String subject = "Sanity Check for Customer Load Completed at "+strSysDate;
	        	   body = body +"\n Errored Records: \n\n";
	        	   body = body +"PARTNER ID|PARTNER TYPE|ERROR FIELD|DETAILS";
	        	for (int n=0; n < errorsList.size(); n++) {
	        		body = body +"\n"+ errorsList.get(n);
	        	}
	           
	           body = body + "\n \n"+ "Total Number of Records Processed: "+counter+".";

	           m_log.logDebug("NotificationManager - Subject: "+subject,5);
	           m_log.logDebug("NotificationManager - Body: "+body,5);
	           MessageRequest aMessageRequest = NotificationManager.CreateMessage("100", notificationId, "SanityCheckLoad", null, null, null);
	           aSetId = NotificationManager.CreateMessageSet();
	        
	           aMessageRequest.SetParameter(1, subject);
	           aMessageRequest.SetParameter(2, body);

	           
	           m_log.logDebug("Notification Manager Send Message ", 5);
	    		NotificationManager.SendMessage(aSetId, aMessageRequest);
	    		NotificationManager.CommitSend(aSetId);
	    		m_log.logDebug("Notification Manager Message Sent...", 5);
			}
		} catch (Exception e) {
    		e.printStackTrace();
	        m_log.logError(e, 1);
	   }
	}
	
	private static boolean hasInvalidWhiteSpaces(String value){
		boolean hasInvalidWhiteSpaces = false;
		String IS_INVALID_WHITESPACE = "\\p{javaWhitespace}{2,}$";
		Pattern pattern = Pattern.compile(IS_INVALID_WHITESPACE);
	    if(value!=null){
	    	value.split(" ");
	    	Matcher matcher = pattern.matcher(value);
		    
		    if (matcher.find()) {
		    	hasInvalidWhiteSpaces = true;
		    }
	    }
	    return hasInvalidWhiteSpaces;
	}
}
