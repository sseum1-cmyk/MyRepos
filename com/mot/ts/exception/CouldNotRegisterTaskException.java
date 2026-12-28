package com.mot.ts.exception;

import vastera.core.exception.VasteraException;

/**
 * <pre>
 *  This exception is thrown when a task cannot be registered with 
 *  TradeSphere task monitor
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/25/2006	Initial creation
 * <pre>
 */

public class CouldNotRegisterTaskException extends VasteraException{
    public CouldNotRegisterTaskException(String error) {
        super("Could not register process with TS task monitor: " + error);
    }
}
