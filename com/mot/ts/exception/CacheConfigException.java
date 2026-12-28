package com.mot.ts.exception;

import vastera.core.exception.VasteraException;

/**
 * <pre>
 *  This exception is thrown when MOT_CACHE array property is not set up
 *  correctly in the MOT.cfg file.
 *  
 *  MOT.cfg file will be in $TS_ROOT/config/TradeSphere_ext
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/01/2006	Initial creation
 * <pre>
 */

public class CacheConfigException extends VasteraException {
	public CacheConfigException() {
		super("Cache configuration missing, check client.cfg");
	}

	public CacheConfigException(String message) {
		super(message);
	}
}
