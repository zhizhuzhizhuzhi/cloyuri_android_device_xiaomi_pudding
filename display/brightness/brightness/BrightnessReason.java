package com.xiaomi.pudding.brightness.stock.brightness;

public final class BrightnessReason {
    public static final int REASON_AUTOMATIC = 4;
    private int reason, modifier;
    private CharSequence tag;
    public void set(BrightnessReason other) { set(other.reason, other.modifier, other.tag); }
    public void set(int why, int modifiers, CharSequence source) {
        reason = why;
        modifier = modifiers;
        tag = source;
    }
    public int getReason() { return reason; }
    public int getModifier() { return modifier; }
    public CharSequence getTag() { return tag; }
}
