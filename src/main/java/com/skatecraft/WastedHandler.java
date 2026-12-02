package com.skatecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.storage.LevelData;

import com.skatecraft.block.StashBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side of a bail: the rider ragdolls through the air for a moment, then gets WASTED
 * and respawns at the nearest bed.
 */
public final class WastedHandler {
    public static final ResourceKey<DamageType> WASTED = ResourceKey.create(Registries.DAMAGE_TYPE, Skatecraft.id("wasted"));
    /** How long the ragdoll flight lasts before you die (ticks). Keep in sync with the client. */
    public static final int RAGDOLL_TICKS = 50;
    private static final int BED_SEARCH_RADIUS = 128;

    private static final Map<UUID, Integer> pending = new HashMap<>();

    private WastedHandler() { }

    public static void start(ServerPlayer player) {
        pending.putIfAbsent(player.getUUID(), RAGDOLL_TICKS);
    }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Integer>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.isDeadOrDying()) {
                it.remove();
                continue;
            }
            int left = entry.getValue() - 1;
            if (left > 0) {
                entry.setValue(left);
                continue;
            }
            it.remove();
            waste(player);
        }
    }

    private static void waste(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Optional<BlockPos> bed = level.getPoiManager().findClosest(
                holder -> holder.is(PoiTypes.HOME), player.blockPosition(), BED_SEARCH_RADIUS, PoiManager.Occupancy.ANY);
        bed.ifPresent(pos -> player.setRespawnPosition(
                new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(level.dimension(), pos, player.getYRot(), 0f), false), false));

        if (!level.getGameRules().get(GameRules.KEEP_INVENTORY)) stashItems(level, player);

        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(WASTED));
        player.hurtServer(level, source, Float.MAX_VALUE);
    }

    /** Moves everything the player carries into an unbreakable stash next to where they are. */
    private static void stashItems(ServerLevel level, ServerPlayer player) {
        Inventory inventory = player.getInventory();
        if (inventory.isEmpty()) return;
        BlockPos spot = findStashSpot(level, player.blockPosition());
        if (spot == null) return; // nowhere to put it: items drop normally

        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.removeItemNoUpdate(i);
            if (!stack.isEmpty()) stacks.add(stack);
        }
        level.setBlock(spot, Skatecraft.STASH.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, player.getDirection().getOpposite()), Block.UPDATE_ALL);
        if (level.getBlockEntity(spot) instanceof StashBlockEntity stash) {
            stash.fill(player, stacks);
        } else {
            stacks.forEach(s -> player.drop(s, true, false)); // should never happen, but don't lose items
        }
    }

    /** Ground level below the ragdoll, then a free spot beside it (or on it). */
    private static BlockPos findStashSpot(ServerLevel level, BlockPos start) {
        BlockPos pos = start;
        for (int i = 0; i < 40 && pos.getY() > level.getMinY() && level.getBlockState(pos.below()).canBeReplaced(); i++) {
            pos = pos.below();
        }
        List<BlockPos> options = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) options.add(pos.relative(d));
        options.add(pos);
        options.add(pos.above());
        for (BlockPos option : options) {
            if (level.isInWorldBounds(option) && level.getBlockState(option).canBeReplaced()
                    && level.getBlockEntity(option) == null) {
                return option;
            }
        }
        return null;
    }
}
