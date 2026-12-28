package com.mot.ts.integration;

/**
 * <pre>
 *  This class holds the line hold code and its description.
 *
 *  <b>Log group:</b> <Mot_export_det_response, mot_edr> <b>Log level:</b> 1
 *
 *  <b>Detailed design reference:</b> 3.3.13
 *
 * <b>Maintenance History:</b>
 *    By          Date      	Comments
 *    ----------------------------------------------------------------------
 *    rkrishn1    02/03/2009   Initial creation
 * <pre>
 *
 * @see <a href="http://compass.mot.com/doc/198755007/Vastera_Detailed_Design.doc">
 * Detailed design document</a>
 */

public class Hold
{
    public String code;
    public String description;

    public Hold()
    {
    }

    public Hold(String hc, String hd)
    {
      this.code = hc;
      this.description = hd;
    }

    public String getCode() {
      return code;
    }

    public void setCode(String code) {
      this.code = code;
    }

    public String getDescription() {
      return description;
    }

    public void setDescription(String description) {
      this.description = description;
    }

    public String toString()
    {
        StringBuffer st = new StringBuffer("");

        st.append("Code: [")
        .append(code == null ? "" : code)
        .append("] ")
        .append("Descirption: [")
        .append(description == null ? "" : description)
        .append("] ");

        return st.toString();
    }
}
