package com.skatecraft.client;

import com.skatecraft.WastedHandler;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;

/**
 * Client side of a bail: snap to a far third-person camera, ragdoll, show WASTED,
 * then skip the death screen and respawn straight away.
 */
public final class WastedClient {
    public static final RenderStateDataKey<Float> RAGDOLL = RenderStateDataKey.create(() -> "skatecraft:ragdoll");
    /** How far the camera pulls back while wasted (vanilla third person is 4 blocks). */
    public static final float CAMERA_ZOOM = 2.5f;
    private static final int TIMEOUT_TICKS = WastedHandler.RAGDOLL_TICKS + 100;

    private static boolean active;
    private static int ticks;
    private static boolean respawned;
    private static int afterRespawnTicks;
    private static CameraType previousCamera;

    private WastedClient() { }

    public static boolean isActive() {
        return active;
    }

    /** True while the local player should be drawn as a flailing ragdoll. */
    public static boolean isRagdolling() {
        return active && !respawned;
    }

    public static float ragdollTime(float partialTick) {
        return ticks + partialTick;
    }

    public static int ticks() {
        return ticks;
    }

    public static void start() {
        if (active) return;
        Minecraft mc = Minecraft.getInstance();
        active = true;
        ticks = 0;
        respawned = false;
        afterRespawnTicks = 0;
        previousCamera = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    public static void tick(Minecraft mc) {
        if (!active) return;
        ticks++;
        if (mc.player == null) {
            stop(mc);
            return;
        }
        if (!respawned) {
            // No steering your ragdoll, and no switching back to first person mid-flight.
            KeyMapping.releaseAll();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (mc.screen instanceof DeathScreen) {
                mc.player.respawn();
                mc.setScreen(null);
                respawned = true;
            } else if (ticks > TIMEOUT_TICKS) {
                stop(mc);
            }
        } else if (++afterRespawnTicks > 30) {
            stop(mc);
        }
    }

    private static void stop(Minecraft mc) {
        active = false;
        if (previousCamera != null) mc.options.setCameraType(previousCamera);
        previousCamera = null;
    }
}
