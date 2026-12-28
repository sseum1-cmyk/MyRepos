package com.mot.ts.util;

import java.util.Calendar;
import java.util.Date;

/**
 ************************************************************************************
 *  <pre>
 *   This class is used to format a date of any format into DD-MON-YYYY format where MON is in UPPER CASE. 
 *   Logging will be performed under the TransforamtionServer which writes to the TEngin_<datetime>.log 
 *   file.
 *
 *   <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    bmwt63      07/12/2012   Initial creation
 *  </pre>
 ************************************************************************************
 */

public class DateUtil {
	
	private static LogUtil m_Log;
	private static String m_ClassName = DateUtil.class.getName();
	
	static {

		try {
			m_Log = new LogUtil("mot_rutil", m_ClassName);
			
		} catch (Exception e) {
			e.printStackTrace();
		}

	}
	
	
	/**
     *  Format Date method takes date of any format as an input field 
     *  and returns the formated date in DD-MON(UPPERCASE)-YYYY format.
     */
	public static String formatDate(Date date){
                String methodName = "formatDate";
                m_Log.logEntry(methodName, 1);
		
        if(date==null){
       	    return "";
        }

		String strDate;
		int Month;
		int Date;
		String strMonth = null;
		String strYear;
                m_Log.logDebug("Input Date :  "+date, 5);

		Calendar theCalendar = Calendar.getInstance();
		theCalendar.setTime(date);

		Date	 	= theCalendar.get(Calendar.DATE);
		Month	 	= theCalendar.get(Calendar.MONTH);
		strYear 	= Integer.toString(theCalendar.get(Calendar.YEAR));

		if (Date < 10){
			strDate = new StringBuffer().append("0").append(Integer.toString(Date)).toString();
		}else{
			strDate = Integer.toString(Date);
		}

		switch (Month)
		 {
		            case 0:  strMonth = "JAN"; break;
		            case 1:  strMonth = "FEB"; break;
		            case 2:  strMonth = "MAR"; break;
		            case 3:  strMonth = "APR"; break;
		            case 4:  strMonth = "MAY"; break;
		            case 5:  strMonth = "JUN"; break;
		            case 6:  strMonth = "JUL"; break;
		            case 7:  strMonth = "AUG"; break;
		            case 8:  strMonth = "SEP"; break;
		            case 9:  strMonth = "OCT"; break;
		            case 10:  strMonth = "NOV"; break;
		            case 11:  strMonth = "DEC"; break;
		}

		return new StringBuffer().append(strDate).append("-").append(strMonth).append("-").append(strYear).toString();
	}
	
	/**
     *  Get Current Date method returns Current Date in DD-MON(UPPERCASE)-YYYY format.
     */
	public static String getCurrentDate(){
		String strDate;
		int Month;
		int Date;
		String strMonth = null;
		String strYear;


		Calendar theCalendar = Calendar.getInstance();
		theCalendar.setTime(new java.util.Date());

		Date	 	= theCalendar.get(Calendar.DATE);
		Month	 	= theCalendar.get(Calendar.MONTH);
		strYear 	= Integer.toString(theCalendar.get(Calendar.YEAR));

		if (Date < 10){
			strDate = new StringBuffer().append("0").append(Integer.toString(Date)).toString();
		}else{
			strDate = Integer.toString(Date);
		}

		switch (Month)
		 {
		            case 0:  strMonth = "JAN"; break;
		            case 1:  strMonth = "FEB"; break;
		            case 2:  strMonth = "MAR"; break;
		            case 3:  strMonth = "APR"; break;
		            case 4:  strMonth = "MAY"; break;
		            case 5:  strMonth = "JUN"; break;
		            case 6:  strMonth = "JUL"; break;
		            case 7:  strMonth = "AUG"; break;
		            case 8:  strMonth = "SEP"; break;
		            case 9:  strMonth = "OCT"; break;
		            case 10:  strMonth = "NOV"; break;
		            case 11:  strMonth = "DEC"; break;
		}

		return new StringBuffer().append(strDate).append("-").append(strMonth).append("-").append(strYear).toString();
	}
	
	/**
     *  Get Current Month returns month in MON(UPPERCASE) format for the Current Date.
     */
	public static String getCurrentMonthUpperCase(){
		int Month;
		String strMonth = null;

		Calendar theCalendar = Calendar.getInstance();
		theCalendar.setTime(new java.util.Date());

		Month = theCalendar.get(Calendar.MONTH);

		switch (Month)
		 {
		            case 0:  strMonth = "JAN"; break;
		            case 1:  strMonth = "FEB"; break;
		            case 2:  strMonth = "MAR"; break;
		            case 3:  strMonth = "APR"; break;
		            case 4:  strMonth = "MAY"; break;
		            case 5:  strMonth = "JUN"; break;
		            case 6:  strMonth = "JUL"; break;
		            case 7:  strMonth = "AUG"; break;
		            case 8:  strMonth = "SEP"; break;
		            case 9:  strMonth = "OCT"; break;
		            case 10:  strMonth = "NOV"; break;
		            case 11:  strMonth = "DEC"; break;
		}

		return strMonth;
	}

}
