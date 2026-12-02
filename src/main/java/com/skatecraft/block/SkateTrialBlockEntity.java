package com.skatecraft.block;

import com.skatecraft.Skatecraft;
import com.skatecraft.entity.HyperheartEntity;
import com.skatecraft.entity.PatternShooter;
import com.skatecraft.entity.SkateKing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs the Skate King trial from the altar:
 * <ol>
 *   <li>TEMPLE: a temple rises around the altar and fires skateboard patterns while 15 Hyperhearts
 *       appear one at a time around the park. Each takes 16 God-Killer rams.</li>
 *   <li>KING: a 5x5x5 obsidian cube appears with the final Hyperheart inside, and the Skate King
 *       comes out, shielded. Break the final heart to drop his shield, then kill him.</li>
 * </ol>
 */
public class SkateTrialBlockEntity extends BlockEntity {
    public static final int HEARTS_IN_TEMPLE = 15;
    private static final int GIVE_UP_TICKS = 1200; // 1 minute with nobody around = trial resets

    private enum Phase { IDLE, TEMPLE, KING }

    private Phase phase = Phase.IDLE;
    private int heartsDestroyed;
    private UUID heartId;
    private UUID kingId;
    private BlockPos cubeCenter;
    private final List<BlockPos> templeBlocks = new ArrayList<>();
    private int lonelyTicks;
    private int respawnCheck;

    private final PatternShooter templeGuns = new PatternShooter(70);
    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("Temple of the Skate King"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_12);

    public SkateTrialBlockEntity(BlockPos pos, BlockState state) {
        super(Skatecraft.TRIAL_BLOCK_ENTITY, pos, state);
    }

    public boolean isRunning() {
        return phase != Phase.IDLE;
    }

    // ------------------------------------------------------------------ flow

    public void start(ServerLevel level) {
        phase = Phase.TEMPLE;
        heartsDestroyed = 0;
        lonelyTicks = 0;
        buildTemple(level);
        broadcast(level, "The Temple of the Skate King awakens! Destroy 15 Hyperhearts with a God-Killer or a Heart-Killer sword.");
        level.playSound(null, worldPosition, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5f, 0.7f);
        spawnHeart(level, false);
        setChanged();
    }

    public void onHeartDestroyed(HyperheartEntity heart) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        heartId = null;
        if (heart.isFinalHeart()) {
            if (kingId != null && serverLevel.getEntity(kingId) instanceof SkateKing king) king.dropShield();
            broadcast(serverLevel, "The final Hyperheart shatters! The Skate King's shield is down!");
        } else if (phase == Phase.TEMPLE) {
            heartsDestroyed++;
            if (heartsDestroyed >= HEARTS_IN_TEMPLE) {
                startKingPhase(serverLevel);
            } else {
                broadcast(serverLevel, "Hyperheart destroyed! " + (HEARTS_IN_TEMPLE - heartsDestroyed) + " to go.");
                spawnHeart(serverLevel, false);
            }
        }
        setChanged();
    }

    public void onKingDefeated() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        broadcast(serverLevel, "THE SKATE KING HAS FALLEN!");
        serverLevel.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.HOSTILE, 2f, 1f);
        finish(serverLevel);
    }

    private void startKingPhase(ServerLevel level) {
        phase = Phase.KING;
        broadcast(level, "The temple falls silent... THE SKATE KING RISES! Find the final Hyperheart in the obsidian cube.");

        // 5x5x5 obsidian cube with the final Hyperheart in its hollow centre, 14 blocks from the altar.
        Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(level.random);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldPosition.relative(side, 14));
        cubeCenter = ground.above(2);
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            BlockPos p = cubeCenter.offset(dx, dy, dz);
            level.setBlockAndUpdate(p, (dx == 0 && dy == 0 && dz == 0) ? Blocks.AIR.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
        }
        HyperheartEntity finalHeart = new HyperheartEntity(Skatecraft.HYPERHEART, level);
        finalHeart.setup(worldPosition, true);
        finalHeart.snapTo(cubeCenter.getX() + 0.5, cubeCenter.getY(), cubeCenter.getZ() + 0.5);
        level.addFreshEntity(finalHeart);

        SkateKing king = Skatecraft.SKATE_KING.create(level, EntitySpawnReason.EVENT);
        if (king != null) {
            king.snapTo(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 0f, 0f);
            king.makeTrialBoss(worldPosition);
            level.addFreshEntity(king);
            kingId = king.getUUID();
        }
        level.playSound(null, worldPosition, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2f, 0.8f);
        bar.removeAllPlayers();
    }

    /** Victory or give-up: tear the temple down and go back to idle. */
    private void finish(ServerLevel level) {
        for (BlockPos p : templeBlocks) {
            if (level.getBlockState(p).is(Blocks.PURPUR_PILLAR) || level.getBlockState(p).is(Blocks.PURPUR_SLAB)
                    || level.getBlockState(p).is(Blocks.END_ROD)) {
                level.destroyBlock(p, false);
            }
        }
        templeBlocks.clear();
        if (heartId != null && level.getEntity(heartId) instanceof HyperheartEntity heart) heart.discard();
        heartId = null;
        kingId = null;
        phase = Phase.IDLE;
        bar.removeAllPlayers();
        setChanged();
    }

    // ------------------------------------------------------------------ tick

    public void serverTick(ServerLevel level) {
        if (phase == Phase.IDLE) return;

        List<ServerPlayer> nearby = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 48 * 48);
        if (nearby.isEmpty()) {
            if (++lonelyTicks > GIVE_UP_TICKS && phase == Phase.TEMPLE) {
                // Everyone left or died: the temple goes back to sleep. Your Hyperheart is lost.
                finish(level);
            }
            return;
        }
        lonelyTicks = 0;

        if (phase == Phase.TEMPLE) {
            // Boss bar: total progress through the 15 hearts.
            float progress = 1f - (heartsDestroyed / (float) HEARTS_IN_TEMPLE);
            if (heartId != null && level.getEntity(heartId) instanceof HyperheartEntity heart) {
                progress -= (1f - heart.healthFraction()) / HEARTS_IN_TEMPLE;
            }
            bar.setProgress(Math.max(0f, progress));
            bar.setName(Component.literal("Temple of the Skate King - Hyperhearts " + heartsDestroyed + "/" + HEARTS_IN_TEMPLE));
            if (level.getGameTime() % 20 == 0) {
                for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!nearby.contains(p)) bar.removePlayer(p);
                for (ServerPlayer p : nearby) bar.addPlayer(p);
            }

            // The temple shoots at the nearest player.
            ServerPlayer target = nearby.get(0);
            for (ServerPlayer p : nearby) if (p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < target.distanceToSqr(Vec3.atCenterOf(worldPosition))) target = p;
            templeGuns.tick(level, Vec3.atCenterOf(worldPosition).add(0, 3, 0), target.position(), null);

            // If the current heart vanished (unloaded chunk, /kill...), bring a new one.
            if (++respawnCheck >= 100) {
                respawnCheck = 0;
                if (heartId == null || !(level.getEntity(heartId) instanceof HyperheartEntity)) spawnHeart(level, false);
            }
        }
    }

    // ------------------------------------------------------------------ building

    private void spawnHeart(ServerLevel level, boolean finalHeart) {
        double angle = level.random.nextDouble() * Math.PI * 2;
        double radius = 6 + level.random.nextDouble() * 10;
        int x = worldPosition.getX() + (int) Math.round(Math.cos(angle) * radius);
        int z = worldPosition.getZ() + (int) Math.round(Math.sin(angle) * radius);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));

        HyperheartEntity heart = new HyperheartEntity(Skatecraft.HYPERHEART, level);
        heart.setup(worldPosition, finalHeart);
        heart.snapTo(x + 0.5, ground.getY() + 0.6, z + 0.5);
        level.addFreshEntity(heart);
        heartId = heart.getUUID();
        level.playSound(null, heart.getX(), heart.getY(), heart.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.5f, 1.4f);
    }

    /** Four purple pillars with end rods and a slab roof ring around the altar. */
    private void buildTemple(ServerLevel level) {
        templeBlocks.clear();
        int baseY = worldPosition.getY();
        for (int cx : new int[]{-3, 3}) for (int cz : new int[]{-3, 3}) {
            for (int dy = 0; dy < 5; dy++) place(level, worldPosition.offset(cx, dy, cz), Blocks.PURPUR_PILLAR.defaultBlockState());
            place(level, worldPosition.offset(cx, 6, cz), Blocks.END_ROD.defaultBlockState());
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            if (Math.abs(dx) == 3 || Math.abs(dz) == 3) place(level, new BlockPos(worldPosition.getX() + dx, baseY + 5, worldPosition.getZ() + dz), Blocks.PURPUR_SLAB.defaultBlockState());
        }
    }

    private void place(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.getBlockState(pos).canBeReplaced()) return;
        level.setBlockAndUpdate(pos, state);
        templeBlocks.add(pos.immutable());
    }

    private void broadcast(ServerLevel level, String message) {
        for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 96 * 96)) {
            p.displayClientMessage(Component.literal(message), false);
        }
    }

    // ------------------------------------------------------------------ save

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Phase", phase.name());
        output.putInt("HeartsDestroyed", heartsDestroyed);
        if (heartId != null) output.store("Heart", UUIDUtil.CODEC, heartId);
        if (kingId != null) output.store("King", UUIDUtil.CODEC, kingId);
        if (cubeCenter != null) output.store("Cube", BlockPos.CODEC, cubeCenter);
        output.store("TempleBlocks", BlockPos.CODEC.listOf(), List.copyOf(templeBlocks));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        try {
            phase = Phase.valueOf(input.getStringOr("Phase", "IDLE"));
        } catch (IllegalArgumentException e) {
            phase = Phase.IDLE;
        }
        heartsDestroyed = input.getIntOr("HeartsDestroyed", 0);
        heartId = input.read("Heart", UUIDUtil.CODEC).orElse(null);
        kingId = input.read("King", UUIDUtil.CODEC).orElse(null);
        cubeCenter = input.read("Cube", BlockPos.CODEC).orElse(null);
        templeBlocks.clear();
        input.read("TempleBlocks", BlockPos.CODEC.listOf()).ifPresent(templeBlocks::addAll);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        bar.removeAllPlayers();
    }
}
