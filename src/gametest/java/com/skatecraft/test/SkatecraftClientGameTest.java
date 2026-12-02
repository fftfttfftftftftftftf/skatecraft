package com.skatecraft.test;

import com.mojang.datafixers.util.Pair;
import com.skatecraft.Skatecraft;
import com.skatecraft.block.SkateTrialBlockEntity;
import com.skatecraft.entity.HyperheartEntity;
import com.skatecraft.entity.SkateKing;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Finds a naturally generated skate park, then walks through the Skate King trial using
 * every way to damage a Hyperheart, and checks the altar, the sword, and the Crown drop.
 */
public class SkatecraftClientGameTest implements FabricClientGameTest {
    private static BlockPos altarPos;
    private static BlockPos villageChunkMid;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).create()) {
            sp.getClientWorld().waitForChunksRender();
            cmd(sp, "gamemode creative @a");
            cmd(sp, "time set noon");
            cmd(sp, "weather clear");

            boolean found = sp.getServer().computeOnServer(SkatecraftClientGameTest::locatePark);
            System.out.println("[SkatecraftTest] natural skate park found: " + found + " altar=" + altarPos);
            if (!found) return;

            cmd(sp, "tp @p " + altarPos.getX() + " " + (altarPos.getY() + 8) + " " + (altarPos.getZ() - 20) + " facing " + altarPos.getX() + " " + (altarPos.getY() - 2) + " " + altarPos.getZ());
            ctx.waitTicks(60);
            sp.getClientWorld().waitForChunksRender();

            // ---- Altar can't be broken, even in creative ----
            boolean broke = sp.getServer().computeOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                p.gameMode.destroyBlock(altarPos);
                return !server.overworld().getBlockState(altarPos).is(Skatecraft.SKATE_ALTAR);
            });
            System.out.println("[SkatecraftTest] altar broken by creative player: " + broke + " (want false)");
            cmd(sp, "setblock " + altarPos.getX() + " " + (altarPos.getY() + 20) + " " + altarPos.getZ() + " minecraft:tnt");

            // ---- Start the trial ----
            boolean started = sp.getServer().computeOnServer(server -> {
                ServerLevel level = server.overworld();
                if (level.getBlockEntity(altarPos) instanceof SkateTrialBlockEntity trial) {
                    trial.start(level);
                    return true;
                }
                return false;
            });
            System.out.println("[SkatecraftTest] trial started: " + started);
            ctx.waitTicks(60);

            // ---- Close-ups of the Hyperheart: day, then night ----
            lookAtHeart(sp, false);
            ctx.waitTicks(30);
            ctx.takeScreenshot("1_heart_day");
            cmd(sp, "time set midnight");
            ctx.waitTicks(20);
            ctx.takeScreenshot("2_heart_night_aura");
            cmd(sp, "time set noon");

            // ---- Plain netherite sword: no damage ----
            cmd(sp, "item replace entity @p weapon.mainhand with minecraft:netherite_sword");
            ctx.waitTicks(30);
            int before = sp.getServer().computeOnServer(server -> nearestHeart(server, false).health());
            sp.getServer().runOnServer(server -> swing(server, false));
            int afterPlain = sp.getServer().computeOnServer(server -> nearestHeart(server, false).health());
            System.out.println("[SkatecraftTest] plain sword: health " + before + " -> " + afterPlain + " (want unchanged)");

            // ---- Heart-Killer I: 5 hits ----
            cmd(sp, "item replace entity @p weapon.mainhand with minecraft:netherite_sword[minecraft:enchantments={\"skatecraft:heart_killer\":1}]");
            ctx.waitTicks(30);
            int swingsToKill = 0;
            int targetId = sp.getServer().computeOnServer(server -> nearestHeart(server, false).getId());
            for (int i = 0; i < 8; i++) {
                int health = sp.getServer().computeOnServer(server -> {
                    Entity e = server.overworld().getEntity(targetId);
                    return e instanceof HyperheartEntity h && h.isAlive() ? h.health() : -1;
                });
                if (health == -1) break;
                sp.getServer().runOnServer(server -> swing(server, false));
                swingsToKill++;
                System.out.println("[SkatecraftTest] heart-killer I swing " + swingsToKill + ": health was " + health);
                ctx.waitTicks(12);
            }
            System.out.println("[SkatecraftTest] heart-killer I swings to destroy: " + swingsToKill + " (want 5)");

            // ---- Heart-Killer II: 1 hit ----
            ctx.waitTicks(20);
            lookAtHeart(sp, false);
            cmd(sp, "item replace entity @p weapon.mainhand with minecraft:netherite_sword[minecraft:enchantments={\"skatecraft:heart_killer\":2}]");
            ctx.waitTicks(30);
            int fullId = sp.getServer().computeOnServer(server -> nearestHeart(server, false).getId());
            sp.getServer().runOnServer(server -> swing(server, false));
            ctx.waitTicks(5);
            boolean gone = sp.getServer().computeOnServer(server -> {
                Entity e = server.overworld().getEntity(fullId);
                return e == null || !e.isAlive();
            });
            System.out.println("[SkatecraftTest] heart-killer II destroyed a full-health heart in 1 swing: " + gone);

            // ---- God-Killer rams on the rest, then the King phase ----
            for (int i = 0; i < SkateTrialBlockEntity.HEARTS_IN_TEMPLE; i++) {
                sp.getServer().runOnServer(server -> breakHearts(server, false));
                ctx.waitTicks(4);
            }
            ctx.waitTicks(40);
            int shielded = sp.getServer().computeOnServer(server -> countKings(server, true));
            System.out.println("[SkatecraftTest] shielded kings after 15 hearts: " + shielded);
            cmd(sp, "tp @p " + altarPos.getX() + " " + (altarPos.getY() + 14) + " " + (altarPos.getZ() - 26) + " facing " + altarPos.getX() + " " + (altarPos.getY() - 2) + " " + altarPos.getZ());
            ctx.waitTicks(40);
            ctx.takeScreenshot("3_king_phase");

            // ---- Final heart with Heart-Killer II, then kill the King and look for the Crown ----
            cmd(sp, "item replace entity @p weapon.mainhand with minecraft:netherite_sword[minecraft:enchantments={\"skatecraft:heart_killer\":2}]");
            ctx.waitTicks(30);
            sp.getServer().runOnServer(server -> swing(server, true));
            ctx.waitTicks(10);
            int shieldedAfter = sp.getServer().computeOnServer(server -> countKings(server, true));
            System.out.println("[SkatecraftTest] shielded kings after final heart: " + shieldedAfter + " (want 0)");
            cmd(sp, "kill @e[type=skatecraft:skate_king]");
            ctx.waitTicks(20);
            int crowns = sp.getServer().computeOnServer(server -> {
                int n = 0;
                for (ItemEntity e : server.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(altarPos).inflate(60))) {
                    if (e.getItem().is(Skatecraft.KING_CROWN)) n++;
                }
                return n;
            });
            System.out.println("[SkatecraftTest] Skate King's Crowns dropped: " + crowns + " (want 1)");
            boolean idle = sp.getServer().computeOnServer(server ->
                    server.overworld().getBlockEntity(altarPos) instanceof SkateTrialBlockEntity t && !t.isRunning());
            System.out.println("[SkatecraftTest] trial finished and idle: " + idle);
            boolean altarStill = sp.getServer().computeOnServer(server -> server.overworld().getBlockState(altarPos).is(Skatecraft.SKATE_ALTAR));
            System.out.println("[SkatecraftTest] altar still there at the end (tnt placed above): " + altarStill);
        }
    }

    // ---------------------------------------------------------------- helpers

    private static void lookAtHeart(TestSingleplayerContext sp, boolean finalHeart) {
        BlockPos at = sp.getServer().computeOnServer(server -> {
            HyperheartEntity h = nearestHeart(server, finalHeart);
            return h == null ? null : h.blockPosition();
        });
        if (at == null) return;
        cmd(sp, "tp @p " + (at.getX() + 4) + " " + (at.getY() + 2) + " " + at.getZ() + " facing " + at.getX() + " " + (at.getY() + 1) + " " + at.getZ());
    }

    private static List<HyperheartEntity> hearts(MinecraftServer server) {
        return server.overworld().getEntitiesOfClass(HyperheartEntity.class, new AABB(altarPos).inflate(60));
    }

    private static HyperheartEntity nearestHeart(MinecraftServer server, boolean finalHeart) {
        HyperheartEntity best = null;
        for (HyperheartEntity h : hearts(server)) {
            if (h.isFinalHeart() != finalHeart || !h.isAlive()) continue;
            best = h;
        }
        return best;
    }

    /** The same call the game makes when a player left-clicks the heart. */
    private static void swing(MinecraftServer server, boolean finalHeart) {
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        HyperheartEntity h = nearestHeart(server, finalHeart);
        if (h != null) h.skipAttackInteraction(p);
    }

    private static boolean locatePark(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Holder<Structure> park = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE, Skatecraft.id("skate_park")));
        Pair<BlockPos, Holder<Structure>> result = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(park), level.getRespawnData().pos(), 64, false);
        if (result == null) return false;
        BlockPos start = result.getFirst();
        villageChunkMid = new BlockPos((start.getX() >> 4) * 16 + 8, start.getY(), (start.getZ() >> 4) * 16 + 8);
        int[][] offsets = {{80, 0}, {-80, 0}, {0, 80}, {0, -80}};
        for (int[] o : offsets) {
            int x = villageChunkMid.getX() + o[0], z = villageChunkMid.getZ() + o[1];
            for (int y = 200; y > -60; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos).is(Skatecraft.SKATE_ALTAR)) {
                    altarPos = pos;
                    return true;
                }
            }
        }
        return false;
    }

    private static void cmd(TestSingleplayerContext sp, String command) {
        try {
            sp.getServer().runCommand(command);
        } catch (Throwable t) {
            System.out.println("[SkatecraftTest] command failed: " + command + " -> " + t);
        }
    }

    private static int breakHearts(MinecraftServer server, boolean finalOnly) {
        ServerLevel level = server.overworld();
        int n = 0;
        for (HyperheartEntity heart : hearts(server)) {
            if (heart.isFinalHeart() != finalOnly) continue;
            heart.damage(level, HyperheartEntity.MAX_HEALTH);
            n++;
        }
        return n;
    }

    private static int countKings(MinecraftServer server, boolean shieldedOnly) {
        int n = 0;
        for (Entity e : server.overworld().getEntitiesOfClass(SkateKing.class, new AABB(altarPos).inflate(60))) {
            if (!shieldedOnly || ((SkateKing) e).isShielded()) n++;
        }
        return n;
    }
}
