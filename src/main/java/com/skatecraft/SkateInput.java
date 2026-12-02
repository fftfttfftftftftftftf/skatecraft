package com.skatecraft;

import java.util.function.Consumer;

/**
 * Bridge between client key presses and the board physics. Board physics run on the
 * rider's own client (like boats), so the client fills these fields every tick.
 * Nothing in common code touches client classes directly.
 */
public final class SkateInput {
    public static boolean forward, back, left, right, jump, grab, flipHeld;
    private static boolean flipQueued;

    /** Set by the client entrypoint: sends the bail packet to the server. */
    public static Consumer<Float> bailSender = speed -> { };

    private SkateInput() { }

    public static void queueFlip() {
        flipQueued = true;
    }

    public static boolean consumeFlip() {
        boolean f = flipQueued;
        flipQueued = false;
        return f;
    }

    private static boolean manualQueued;

    public static void queueManual() {
        manualQueued = true;
    }

    public static boolean consumeManual() {
        boolean m = manualQueued;
        manualQueued = false;
        return m;
    }
}
