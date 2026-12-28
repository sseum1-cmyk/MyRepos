package com.mot.ts.util;

import java.util.StringTokenizer;

public class StringUtil {
	
	/**
     * Replace a substring within a string with another string
     *
     * @param oldstr string containing the original complete string
     * @param replstr string containing the string value that will be searched for and replaced
     * @param newstr string containing the new string to replace the replstr string
     * @return string with replstr string replaced with newstr string
     */
	public static String replaceStr(String oldstr, String replstr, String newstr)
    {
        StringBuffer sb = new StringBuffer();
        int end = oldstr.indexOf(replstr);
        int start = 0;
        int stringSize = replstr.length();

        while( end != -1 )
        {
            sb.append(oldstr.substring(start, end));
            sb.append(newstr);
            start = end + stringSize;
            end = oldstr.indexOf(replstr, start);
        }

        end = oldstr.length();
        sb.append(oldstr.substring(start, end));

        return sb.toString();
    }

    
    public static boolean isNumeric(String str)
    {
        if (str == null) {
          return false;
        }
	
        int stringSize = str.length();
        for (int i = 0; i < stringSize; i++) {
        	if (!Character.isDigit(str.charAt(i))) {
        		return false;
        	}
        }
        return true;
    }
    
    public static String toProperCase(String inputString) {
		StringBuffer result = new StringBuffer();
		String[] list = null;
		StringTokenizer tokens = null;
		int n = 0;
		
		if(inputString!=null && inputString.length()>0) {
			tokens = new StringTokenizer(inputString);
			if (tokens.hasMoreElements()){
				list = new String[tokens.countTokens()];
			}
			
			while (tokens.hasMoreElements()){
				list[n] = (String) tokens.nextElement();
				n++;
			}
			
			if (list != null && list.length > 0) {
				for (int i = 0; i < list.length; i++) {
					String str = list[i];
					str = str.toLowerCase();
					char[] charArray = str.toCharArray();
					charArray[0] = Character.toUpperCase(charArray[0]);
					result.append(new String(charArray));
					if (i < list.length){
						result.append(" ");
					}
				}
			}
		}
		return result.toString();
	}
}
