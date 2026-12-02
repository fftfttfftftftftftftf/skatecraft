package com.skatecraft.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

/** Which entities the server told us are ragdolling (rammed), and for how long. */
public final class RagdollClient {
    /** Ticks after which a ragdoll has finished tumbling and lies still. */
    public static final float SETTLED_TIME = 200f;

    /** Entity id -> {start tick, duration (-1 = forever)}. */
    private static final Map<Integer, int[]> ragdolls = new HashMap<>();
    private static int clientTicks;

    private RagdollClient() { }

    public static void start(int entityId, int duration, boolean settled) {
        int startTick = settled ? clientTicks - (int) SETTLED_TIME : clientTicks;
        ragdolls.put(entityId, new int[]{startTick, duration});
    }

    /** Ragdoll time for this entity, or -1 if it isn't ragdolling. */
    public static float time(int entityId, float partialTick) {
        int[] r = ragdolls.get(entityId);
        if (r == null) return -1f;
        return Math.min(clientTicks - r[0] + partialTick, SETTLED_TIME);
    }

    public static void tick(Minecraft mc) {
        clientTicks++;
        if (mc.level == null) {
            ragdolls.clear();
            return;
        }
        ragdolls.entrySet().removeIf(e -> {
            int[] r = e.getValue();
            if (r[1] >= 0 && clientTicks - r[0] > r[1]) return true;
            // Forget entities that are gone (dead, unloaded) every few seconds.
            return clientTicks % 100 == 0 && mc.level.getEntity(e.getKey()) == null;
        });
        // Got rammed yourself? You're a limp noodle until it wears off.
        if (mc.player != null && ragdolls.containsKey(mc.player.getId())) {
            KeyMapping.releaseAll();
        }
    }
}
