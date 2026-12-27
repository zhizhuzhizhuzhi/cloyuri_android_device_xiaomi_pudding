package miui.util;

public final class FeatureParser {
    public static Float getFloat(String key, float fallback) {
        if (key.equals("doze_hbm_nit_value") || key.equals("doze_lbm_nit_value")) return fallback;
        throw new IllegalArgumentException(key);
    }
    public static boolean getBoolean(String key, boolean fallback) {
        switch (key) {
            case "support_aod_fullscreen":
            case "support_special_localized_aod_brightness":
            case "support_manual_dimming":
            case "support_night_driving_mode": return true;
            case "input_enable_miui_gesture_rt_thread":
            case "config_outdoor_mode_available":
            case "support_limit_QRCode_brightness":
            case "use_daemon_sensor_policy":
            case "support_night_wakeup_mode":
            case "support_night_wakeup_mode_setting":
                return fallback;
            default: throw new IllegalArgumentException("Unmapped factory feature: " + key);
        }
    }
}
