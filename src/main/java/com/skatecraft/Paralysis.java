package com.skatecraft;

import com.skatecraft.network.RagdollPayload;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Rammed entities go limp: no walking, no jumping, no AI, but they still fly from the hit.
 * Mobs stay paralyzed forever (saved as an entity tag). Players recover after a few seconds.
 * Bosses can only be paralyzed by the Boss-Killer skateboard.
 */
public final class Paralysis {
    public static final int PLAYER_RAGDOLL_TICKS = 60;
    /** Entity tag that marks a permanently paralyzed mob. Remove with /tag to un-paralyze. */
    public static final String TAG = "skatecraft_paralyzed";
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, Skatecraft.id("bosses"));

    /** Players only: player -> game time when they can move again. */
    private static final Map<LivingEntity, Long> playerParalyzedUntil = new WeakHashMap<>();

    private Paralysis() { }

    public static void init() {
        // Players who walk up later still see paralyzed mobs lying there.
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof LivingEntity living && living.getTags().contains(TAG)) {
                ServerPlayNetworking.send(player, new RagdollPayload(living.getId(), -1, true));
            }
        });
    }

    public static boolean isBoss(LivingEntity entity) {
        return entity.getType().is(BOSSES);
    }

    /** @return true if the target was paralyzed. */
    public static boolean tryApply(LivingEntity target, boolean bossKiller) {
        // The Skate King can't be stunned by anything, not even the God-Killer.
        if (target instanceof com.skatecraft.entity.SkateKing) return false;
        if (isBoss(target) && !bossKiller) return false;

        int ticks;
        if (target instanceof Player) {
            playerParalyzedUntil.put(target, target.level().getGameTime() + PLAYER_RAGDOLL_TICKS);
            ticks = PLAYER_RAGDOLL_TICKS;
        } else {
            target.addTag(TAG);
            ticks = -1; // forever
        }

        RagdollPayload payload = new RagdollPayload(target.getId(), ticks, false);
        for (ServerPlayer watcher : PlayerLookup.tracking(target)) {
            ServerPlayNetworking.send(watcher, payload);
        }
        if (target instanceof ServerPlayer self) ServerPlayNetworking.send(self, payload);
        return true;
    }

    public static boolean isParalyzed(LivingEntity entity) {
        if (entity.level().isClientSide() || !entity.isAlive()) return false;
        if (entity.getTags().contains(TAG)) return true;
        Long until = playerParalyzedUntil.get(entity);
        if (until == null) return false;
        if (entity.level().getGameTime() >= until) {
            playerParalyzedUntil.remove(entity);
            return false;
        }
        return true;
    }
}
