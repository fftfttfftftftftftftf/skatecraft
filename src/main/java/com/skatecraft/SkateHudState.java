package com.skatecraft;

/** Score and popup text shown by the HUD. Only ever changed on the client. */
public final class SkateHudState {
    public static long totalScore;
    public static long bestCombo;
    public static String popup = "";
    public static int popupColor = 0xFFFFFFFF;
    public static int popupTicks;

    private SkateHudState() { }

    public static void popup(String text, int color) {
        popup = text;
        popupColor = color;
        popupTicks = 40;
    }

    public static void tick() {
        if (popupTicks > 0) popupTicks--;
    }
}
