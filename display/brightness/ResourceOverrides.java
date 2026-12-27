package com.xiaomi.pudding.brightness.stock;
public final class ResourceOverrides extends android.content.res.Resources {public ResourceOverrides(android.content.res.AssetManager a,android.util.DisplayMetrics m,android.content.res.Configuration c){super(a,m,c);}
private android.content.res.Resources deviceOverlay;
private synchronized android.content.res.Resources deviceOverlay() {
    if (deviceOverlay == null) {
        try {
            android.content.res.AssetManager assets = android.content.res.AssetManager.class.getConstructor().newInstance();
            if ((Integer) android.content.res.AssetManager.class.getMethod("addAssetPath", String.class)
                    .invoke(assets, "/system_ext/etc/pudding-brightness/framework-device-overlay.apk") == 0) {
                throw new IllegalStateException("Missing pudding device resource overlay");
            }
            deviceOverlay = new android.content.res.Resources(assets, getDisplayMetrics(), getConfiguration());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
    return deviceOverlay;
}
@Override public int[] getIntArray(int id) {
    if (id == 0x11030058) return deviceOverlay().getIntArray(0x7f01000b);
    if (id == 0x1103004a) return deviceOverlay().getIntArray(0x7f010007);
    if (id == 0x11030110) return deviceOverlay().getIntArray(0x7f010008);
    if (id == 0x1103004b) return deviceOverlay().getIntArray(0x7f010009);
    if (id == 0x11030111) return deviceOverlay().getIntArray(0x7f01000a);
    if (id == 0x110300fb) return deviceOverlay().getIntArray(0x7f010001);
    return super.getIntArray(id);
}
@Override public android.content.res.TypedArray obtainTypedArray(int id) {
    if (id == 0x1103010a) return deviceOverlay().obtainTypedArray(0x7f010005);
    if (id == 0x1103010c) return deviceOverlay().obtainTypedArray(0x7f010006);
    if (id == 0x110300fc) return deviceOverlay().obtainTypedArray(0x7f010002);
    return super.obtainTypedArray(id);
}
@Override public String getString(int id){switch(id){case 286195871: return "com.xiaomi.aon/com.xiaomi.aon.AonFlareService"; // config_aon_flare_component
default:return super.getString(id);}}
@Override public boolean getBoolean(int id){switch(id){case 0x01110253: return true; // stock android:config_refactor_brightness_policy
case 0x11050083: return deviceOverlay().getBoolean(0x7f02001b);
case 0x1105006c: return deviceOverlay().getBoolean(0x7f020015);
case 0x110500d0: return deviceOverlay().getBoolean(0x7f020016);
case 0x111029d: return true; // config_subDozeAlwaysOnEnabled
case 0x11050087: case 0x11050088: return true; // thermal and NTC policies
case 0x11050010: return true; // pudding config_brightness_useaonflare
case 285540519: return true; // config_brightness_step_mode_supported
case 285540525: return true; // config_gamebrightness_useprox
case 0x11050012: return true;
case 0x11050011: return true;
default:return super.getBoolean(id);}}
@Override public int getInteger(int id){switch(id){
case 0x110b0010: return deviceOverlay().getInteger(0x7f040005);
case 0x110b001d: return deviceOverlay().getInteger(0x7f040017);
case 0x110b001e: return deviceOverlay().getInteger(0x7f040018);
case 0x010e003c: return 250; // stock android:config_autoBrightnessLightSensorRate
case 0x010e00df: return 0; // stock android:config_lightSensorWarmupTime
case 0x110b0008: return 3000;
case 0x10e0162: return 16383;
case 0x110b000d: return 1000;
default:return super.getInteger(id);}}
@Override public float getFloat(int id){switch(id){
case 0x105011d: return Float.intBitsToFloat(0x3e5486a4);
case 0x105011e: return Float.intBitsToFloat(0x3e6ddbb7);
case 0x11070109: return Float.intBitsToFloat(0x3f3ff600);
default:return super.getFloat(id);}}
}