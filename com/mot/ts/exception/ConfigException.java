package com.mot.ts.exception;

import vastera.core.exception.VasteraException;

/**
 * <pre>
 *  This exception can be used when any of the mandatory configurations are 
 *  not set up correctly in the client type table.
 *  
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/01/2006	Initial creation
 * <pre>
 */

public class ConfigException extends VasteraException {

	public ConfigException(String RecordKey) {
		super("Configuration, not set properly for record: " + RecordKey);
	}

}
