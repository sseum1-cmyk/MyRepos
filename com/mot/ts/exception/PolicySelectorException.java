package com.mot.ts.exception;

import vastera.core.exception.VasteraException;

/**
 * <pre>
 *  This exception is thrown when there are problems in finding the 
 *  policy to run during export determination
 * 
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    c1406c      06/10/2006	Initial creation
 * <pre>
 */

public class PolicySelectorException extends VasteraException {
    public PolicySelectorException(String err) {
        super(err);
    }
}
