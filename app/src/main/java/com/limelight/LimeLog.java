package com.limelight;

import java.util.logging.Logger;

public class LimeLog {
    private static final Logger LOGGER = Logger.getLogger(LimeLog.class.getName());
    private static final com.limelight.utils.RedactedLog REPORT_LOG = new com.limelight.utils.RedactedLog(System::currentTimeMillis);

    public static void info(String msg) {
        com.limelight.utils.NetworkLog.logged("INFO", REPORT_LOG.add("INFO", msg));
        LOGGER.info(msg);
    }
    
    public static void warning(String msg) {
        com.limelight.utils.NetworkLog.logged("WARNING", REPORT_LOG.add("WARNING", msg));
        LOGGER.warning(msg);
    }
    
    public static void severe(String msg) {
        com.limelight.utils.NetworkLog.logged("ERROR", REPORT_LOG.add("SEVERE", msg));
        LOGGER.severe(msg);
    }

    public static String getRedactedLog() {
        return REPORT_LOG.snapshot();
    }
}
