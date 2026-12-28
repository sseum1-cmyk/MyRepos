package com.mot.ts.exception;

import vastera.core.exception.VasteraException;

/**
 * <pre>
 *  This exception is thrown when a lock cannot be aquired on 
 *  any record
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1546c      06/25/2006	Initial creation
 * <pre>
 */

public class CouldNotGetLockException extends VasteraException {

	public CouldNotGetLockException(String Record) {
		super("Could not get lock on Record: " + Record);
	}

}
