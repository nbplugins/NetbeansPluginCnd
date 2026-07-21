package org.netbeans.modules.cnd.makeproject.ui.configurations;

public class Bundle {
    public static String ERR_missing_license(String s) {
        return "License not found: " + s;
    }
    public static String ERR_missing_license_template(String s) {
        return "License template not found: " + s;
    }
    public static String ERR_missing_license_path(String s) {
        return "License path not found: " + s;
    }
    public static String defaultProjectLicenseText() {
        return "# Default license";
    }
}
