package com.skatecraft.entity;

import com.skatecraft.SkateHudState;
import com.skatecraft.SkateInput;
import com.skatecraft.Skatecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.skatecraft.block.RampBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.skatecraft.Paralysis;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.item.Item;
import com.skatecraft.network.RamPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A rideable skateboard with arcade trick physics. Like boats, the rider's client
 * simulates the board and the server just accepts the result.
 */
public class SkateboardEntity extends Entity {
    // --- tuning ---
    private static final float PUSH_ACCEL = 0.035f;
    private static final float MAX_PUSH_SPEED = 0.75f;
    private static final float BRAKE = 0.05f;
    private static final double GRAVITY = 0.08;
    private static final float AIR_SPIN_RATE = 20f;
    private static final float DECK_HEIGHT = 0.22f;
    /** Spin within this many degrees of straight lands clean; anything worse is just sketchy. */
    private static final float CLEAN_LANDING_TOLERANCE = 45f;
    /** A flip this far along when you touch down still counts (sketchy). */
    private static final float FLIP_SAVE_PROGRESS = 0.6f;

    public enum Flip {
        KICKFLIP("Kickflip", 100, 10, 360, 0, 0),
        HEELFLIP("Heelflip", 100, 10, -360, 0, 0),
        SHOVE_IT("Pop Shove-It", 150, 10, 0, 180, 0),
        TRE_FLIP("360 Flip", 300, 14, 360, 360, 0),
        IMPOSSIBLE("Impossible", 250, 12, 0, 0, 360),
        HARDFLIP("Hardflip", 275, 12, 360, 0, 180),
        VARIAL_KICKFLIP("Varial Kickflip", 200, 12, 360, 180, 0),
        LASER_FLIP("Laser Flip", 350, 14, -360, -360, 0),
        INWARD_HEELFLIP("Inward Heelflip", 225, 12, -360, 180, 0),
        GROUND_KICKFLIP("Flatground Kickflip", 75, 10, 360, 0, 0);

        public final String label;
        public final int points, duration;
        public final float roll, yaw, pitch;

        Flip(String label, int points, int duration, float roll, float yaw, float pitch) {
            this.label = label;
            this.points = points;
            this.duration = duration;
            this.roll = roll;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    public enum Grab {
        METHOD("Method", 120, 25, 0),
        INDY("Indy", 100, 0, -25),
        MELON("Melon", 100, 0, 25),
        NOSEGRAB("Nosegrab", 110, -30, 0),
        TAILGRAB("Tailgrab", 110, 30, 0),
        CRAIL("Crail Grab", 140, -25, -20),
        ROCKET("Rocket Air", 160, -45, 0),
        BENIHANA("Benihana", 150, 35, 20),
        STALEFISH("Stalefish", 140, 20, -30),
        CHRIST_AIR("Christ Air", 250, 0, 90);

        public final String label;
        public final int points;
        public final float pitch, roll;

        Grab(String label, int points, float pitch, float roll) {
            this.label = label;
            this.points = points;
            this.pitch = pitch;
            this.roll = roll;
        }
    }

    private enum Landing { CLEAN, SKETCHY, BAIL }

    private static final String[] BAIL_LINES = {
            "BAIL!", "OUCH!", "Gravity wins.", "Pavement kiss!", "Yard sale!", "That's gonna leave a mark", "Slam!"
    };
    private static final String[] WOBBLY_LINES = {
            "These stairs are too wobbly!", "Wobbly stairs! WHOOOA", "Stairs: 1, You: 0", "The stairs said NO"
    };
    private static final String[] SKETCHY_LINES = {
            "Sketchy!", "Barely!", "Wobbly...", "Saved it!", "Close one!"
    };

    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);

    // --- physics state (only meaningful on the simulating side) ---
    public float speed;
    private float pendingRiderYaw;
    private int popCharge;
    private boolean jumpWasDown;
    private int bailCooldown;
    private int rampLaunchTicks;
    private int bankDelay;

    // --- ramming (server side) ---
    private static final double RAM_MIN_SPEED = 0.3;
    private static final double HEART_RAM_MIN_SPEED = 0.08;
    private Vec3 lastServerPos;
    private final Map<Integer, Long> ramCooldowns = new HashMap<>();

    // --- air / tricks ---
    public boolean airborne;
    private int airTicks;
    public float spin, spinO;
    public Flip flip;
    public int flipTime;
    private boolean doubleFlip;
    public Grab grab;
    private int grabTicks;
    private boolean manualArmed;

    // --- grind / manual (both use the balance meter) ---
    public boolean grinding;
    private Direction.Axis grindAxis;
    private double grindY;
    private String grindName;
    private int grindTicks;
    public boolean manualing;
    private String manualName;
    private int manualTicks;
    public float balance;
    private float balanceVel;

    // --- combo ---
    public final List<String> comboTricks = new ArrayList<>();
    public int comboPoints;

    public SkateboardEntity(EntityType<? extends SkateboardEntity> type, Level level) {
        super(type, level);
    }

    /** 0 = normal, 1 = Boss-Killer, 2 = God-Killer. */
    public static final int TIER_NORMAL = 0, TIER_BOSS_KILLER = 1, TIER_GOD_KILLER = 2;
    private static final EntityDataAccessor<Integer> TIER =
            SynchedEntityData.defineId(SkateboardEntity.class, EntityDataSerializers.INT);

    /** The exact item this board was placed from (keeps the God-Killer's durability). */
    private ItemStack boardStack = ItemStack.EMPTY;

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TIER, TIER_NORMAL);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        int tier = input.getIntOr("Tier", input.getBooleanOr("BossKiller", false) ? TIER_BOSS_KILLER : TIER_NORMAL);
        setTier(tier);
        boardStack = input.read("Item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Tier", tier());
        if (!boardStack.isEmpty()) output.store("Item", ItemStack.OPTIONAL_CODEC, boardStack);
    }

    public int tier() {
        return entityData.get(TIER);
    }

    public void setTier(int tier) {
        entityData.set(TIER, tier);
    }

    public void setBoardStack(ItemStack stack) {
        boardStack = stack.copyWithCount(1);
    }

    /** Boss-Killer and God-Killer can paralyze bosses. */
    public boolean isBossKiller() {
        return tier() >= TIER_BOSS_KILLER;
    }

    /** Only the God-Killer can crack Hyperhearts. */
    public boolean isGodKiller() {
        return tier() == TIER_GOD_KILLER;
    }

    public Item boardItem() {
        return switch (tier()) {
            case TIER_GOD_KILLER -> Skatecraft.GOD_KILLER_ITEM;
            case TIER_BOSS_KILLER -> Skatecraft.BOSS_KILLER_ITEM;
            default -> Skatecraft.SKATEBOARD_ITEM;
        };
    }

    private ItemStack pickupStack() {
        return boardStack.isEmpty() ? new ItemStack(boardItem()) : boardStack.copy();
    }

    /** God-Killer rams wear it out. Returns false if the board just broke. */
    private boolean useDurability(ServerLevel level, ServerPlayer rider) {
        if (!isGodKiller()) return true;
        if (boardStack.isEmpty()) boardStack = new ItemStack(boardItem());
        if (!boardStack.isDamageableItem()) return true;
        boardStack.setDamageValue(boardStack.getDamageValue() + 1);
        if (boardStack.getDamageValue() < boardStack.getMaxDamage()) return true;
        // Worn out: the board shatters under you.
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.2f, 0.7f);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.3, getZ(), 60, 0.4, 0.3, 0.4, 0.2);
        rider.displayClientMessage(net.minecraft.network.chat.Component.literal("Your God-Killer shattered!"), true);
        ejectPassengers();
        discard();
        return false;
    }

    // ------------------------------------------------------------------ riding

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive()) {
            // Sneak + use: pick the board back up.
            if (!level().isClientSide()) {
                if (!player.getAbilities().instabuild) player.getInventory().add(pickupStack());
                discard();
            }
            return InteractionResult.SUCCESS;
        }
        if (isVehicle()) return InteractionResult.PASS;
        if (!level().isClientSide()) player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        move.accept(passenger, getX(), getY() + DECK_HEIGHT, getZ());
        if (pendingRiderYaw != 0f && level().isClientSide()) {
            // Carving turns the camera with the board.
            passenger.setYRot(passenger.getYRot() + pendingRiderYaw);
            passenger.setYHeadRot(passenger.getYHeadRot() + pendingRiderYaw);
            pendingRiderYaw = 0f;
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity entity) {
        return false;
    }

    @Override
    public float maxUpStep() {
        return 0.6f;
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return interpolation;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(boardItem());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isRemoved() || isVehicle()) return false;
        if (!(source.getEntity() instanceof Player player)) return false;
        if (!player.getAbilities().instabuild) spawnAtLocation(level, pickupStack());
        discard();
        return true;
    }

    public Vec3 travelDirection() {
        double yaw = Math.toRadians(getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        interpolation.interpolate();
        spinO = spin;
        if (bailCooldown > 0) bailCooldown--;

        if (level() instanceof ServerLevel serverLevel && getControllingPassenger() instanceof ServerPlayer rider) {
            tickRamming(serverLevel, rider);
        } else {
            lastServerPos = null;
        }

        if (isLocalInstanceAuthoritative()) {
            if (getControllingPassenger() instanceof Player rider && level().isClientSide()) {
                tickRidden(rider);
            } else {
                tickUnridden();
            }
        }
    }

    // ------------------------------------------------------------------ ramming (server side)

    /**
     * The rider's client moves the board, so the server measures how far it went since last
     * tick and smacks anything living in the way. Fast enough = damage + big knockback.
     */
    private void tickRamming(ServerLevel level, ServerPlayer rider) {
        Vec3 now = position();
        Vec3 last = lastServerPos;
        lastServerPos = now;
        if (last == null) return;
        Vec3 moved = now.subtract(last);
        double serverSpeed = Math.sqrt(moved.x * moved.x + moved.z * moved.z);
        if (serverSpeed < HEART_RAM_MIN_SPEED || serverSpeed > 3.0) return; // > 3 = teleport, not a ram

        Vec3 dir = new Vec3(moved.x / serverSpeed, 0, moved.z / serverSpeed);
        long time = level.getGameTime();
        // Box covering the board and the rider standing on it, nudged forward.
        var box = getBoundingBox().expandTowards(0, 1.9, 0).inflate(0.35, 0, 0.35).move(dir.scale(0.3));
        java.util.Set<LivingEntity> targets = new java.util.LinkedHashSet<>();
        java.util.List<HyperheartEntity> hearts = new java.util.ArrayList<>();
        for (Entity e : level.getEntities(this, box, e -> e != rider && e.isAlive() && !e.isSpectator())) {
            // The ender dragon's hitbox is made of separate parts; ram the dragon itself.
            if (e instanceof EnderDragonPart part) targets.add(part.parentMob);
            else if (e instanceof LivingEntity living) targets.add(living);
            else if (e instanceof HyperheartEntity heart) hearts.add(heart);
        }

        // Hyperhearts: only the God-Killer can crack them, and it works at low speed
        // (so you can still hit the final one inside its obsidian cube).
        for (HyperheartEntity heart : hearts) {
            Long lastHit = ramCooldowns.get(heart.getId());
            if (lastHit != null && time - lastHit < 10) continue;
            ramCooldowns.put(heart.getId(), time);
            if (!isGodKiller()) {
                heart.bounceOff(rider);
                continue;
            }
            heart.hitByGodKiller(level, rider);
            ServerPlayNetworking.send(rider, new RamPayload("Hyperheart"));
            if (!useDurability(level, rider)) return;
        }

        if (serverSpeed < RAM_MIN_SPEED) return;
        for (LivingEntity target : targets) {
            if (target == rider || !target.isAlive()) continue;
            Long lastHit = ramCooldowns.get(target.getId());
            if (lastHit != null && time - lastHit < 10) continue;
            ramCooldowns.put(target.getId(), time);

            if (target.isPassenger()) target.stopRiding();
            // Boss-Killer: a flat 10 hearts every ram. Normal board: scales with speed.
            float damage = isBossKiller() ? 20f : (float) (3 + serverSpeed * 12);
            target.hurtServer(level, level.damageSources().playerAttack(rider), damage);
            double push = 0.6 + serverSpeed * 2.2;
            target.push(dir.x * push, 0.45 + serverSpeed * 0.4, dir.z * push);
            target.hurtMarked = true;
            if (target.isAlive()) Paralysis.tryApply(target, isBossKiller());
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.8f + random.nextFloat() * 0.3f);
            ServerPlayNetworking.send(rider, new RamPayload(target.getName().getString()));
            if (!useDurability(level, rider)) return;
        }
        if (time % 100 == 0) ramCooldowns.values().removeIf(t -> time - t > 40);
    }

    /** Client side: the server says we hit something. Counts as a trick and slows us down. */
    public void onRammed(String targetName) {
        addTrick("Rammed " + targetName, 200);
        speed *= 0.75f;
        SkateHudState.popup("RAMMED " + targetName.toUpperCase() + "!", 0xFFFF8844);
        if (!airborne && !grinding && !manualing) bankDelay = 20;
    }

    private void tickUnridden() {
        resetAirState();
        grinding = false;
        manualing = false;
        comboTricks.clear();
        comboPoints = 0;
        double vy = onGround() ? -GRAVITY : (getDeltaMovement().y - GRAVITY) * 0.98;
        if (onGround()) speed *= 0.9f;
        if (Math.abs(speed) < 0.005f) speed = 0f;
        Vec3 dir = travelDirection();
        setDeltaMovement(dir.x * speed, vy, dir.z * speed);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) speed = 0f;
    }

    private void tickRidden(Player rider) {
        boolean flipPressed = SkateInput.consumeFlip();
        boolean manualPressed = SkateInput.consumeManual();

        if (grinding) {
            tickGrind();
            return;
        }

        int turn = (SkateInput.right ? 1 : 0) - (SkateInput.left ? 1 : 0);
        double vy = getDeltaMovement().y;

        if (onGround() && !(airborne && airTicks < 2)) {
            if (airborne) {
                land();
                if (!isVehicle()) return;
            }
            // Keep pressing into the ground so Minecraft keeps reporting onGround
            // (a zero vertical move makes it flicker between ground and air every tick).
            vy = -GRAVITY;

            // Carving
            if (turn != 0) {
                float rate = 8f - Math.min(speed, 1f) * 2.5f;
                float d = turn * rate;
                setYRot(getYRot() + d);
                pendingRiderYaw += d;
            }

            // A ram on flat ground cashes in after a moment (unless you keep the combo going).
            if (bankDelay > 0 && --bankDelay == 0 && !manualing) bankCombo(true);

            if (manualing) {
                if (manualPressed) {
                    endManual(true);
                } else {
                    tickManual();
                }
            } else {
                if (manualPressed && speed > 0.1f) startManual();

                // Push / brake (not while balancing a manual)
                if (SkateInput.forward) {
                    if (speed < MAX_PUSH_SPEED) speed = Math.min(MAX_PUSH_SPEED, speed + PUSH_ACCEL);
                } else if (SkateInput.back) {
                    speed = Math.max(0f, speed - BRAKE);
                }
            }
            speed *= 0.992f;
            if (speed < 0.003f) speed = 0f;

            // Flatground flip: tap the flip key while rolling to pop straight into a kickflip.
            if (flipPressed && !SkateInput.jump) {
                if (manualing) endManual(false);
                vy = 0.5;
                popCharge = 0;
                airborne = true;
                airTicks = 0;
                startFlip(Flip.GROUND_KICKFLIP);
                playLocal(SoundEvents.WOOD_PLACE, 0.8f, 1.4f);
            } else if (SkateInput.jump) {
                // Ollie: hold jump to crouch, release to pop. Longer crouch = higher pop.
                popCharge = Math.min(popCharge + 1, 12);
            } else if (jumpWasDown) {
                if (manualing) endManual(false);
                vy = 0.42 + popCharge * 0.022;
                // Ollie off the lip of a ramp for extra height.
                if (rampLaunchTicks > 0) vy += speed * 0.5;
                rampLaunchTicks = 0;
                popCharge = 0;
                airborne = true;
                airTicks = 0;
                playLocal(SoundEvents.WOOD_PLACE, 0.8f, 1.4f);
            }
        } else {
            if (!airborne) {
                // Rolled off a ledge (or the top of a ramp).
                if (manualing) endManual(false);
                airborne = true;
                airTicks = 0;
                if (rampLaunchTicks > 0) {
                    vy = Math.max(vy, 0.15 + speed * 0.6);
                    rampLaunchTicks = 0;
                    playLocal(SoundEvents.WOOD_PLACE, 0.8f, 1.1f);
                }
            }
            airTicks++;
            popCharge = 0;

            // Press Manual in the air to land straight into a manual and keep the combo going.
            if (manualPressed) {
                manualArmed = !manualArmed;
                if (manualArmed) SkateHudState.popup("Manual ready", 0xFFAADDFF);
            }

            // Spins
            if (turn != 0) spin += turn * AIR_SPIN_RATE;

            // Flip tricks (tap again mid-flip for a double)
            if (flipPressed) {
                if (flip == null) startFlip(pickFlipFromInput());
                else if (!doubleFlip && flip != Flip.GROUND_KICKFLIP) {
                    doubleFlip = true;
                    playLocal(SoundEvents.WOOD_HIT, 0.6f, 1.8f);
                }
            }
            if (flip != null && ++flipTime >= flipDuration()) finishFlip();

            // Grabs
            if (SkateInput.grab) {
                if (grab == null) grab = pickGrab();
                grabTicks++;
            } else if (grab != null) {
                finishGrab();
            }

            vy = (vy - GRAVITY) * 0.98;
            if (vy < 0 && tryStartGrind(vy)) return;
        }
        jumpWasDown = SkateInput.jump;

        double prevY = getY();
        Vec3 dir = travelDirection();
        setDeltaMovement(dir.x * speed, vy, dir.z * speed);
        moveSubstepped(getDeltaMovement());

        if (horizontalCollision) {
            if (isClimbableAhead(dir)) {
                // Stairs, slabs and ramps just slow you down, they never throw you off.
                speed *= 0.5f;
            } else if (speed > 0.55f) {
                bail("Wall!");
                return;
            } else {
                speed = 0f;
            }
        }
        if (onGround() && !airborne) {
            // Rolling downhill picks up speed.
            double dy = getY() - prevY;
            if (dy < -0.01) speed = Math.min(1.4f, speed + (float) (-dy * 0.3));
            // Going up stairs? They're way too wobbly: you get flung into the air.
            if (dy > 0.1 && speed > 0.1f && isOnStairs()) {
                setDeltaMovement(getDeltaMovement().x, 0.65 + speed * 0.4, getDeltaMovement().z);
                airborne = true;
                airTicks = 0;
                SkateHudState.popup(WOBBLY_LINES[random.nextInt(WOBBLY_LINES.length)], 0xFFFF77FF);
                playLocal(SoundEvents.WOOD_BREAK, 1.0f, 0.7f);
                return;
            }
            // Remember riding up a ramp so rolling off its top launches you.
            if (isOnRampGoingUp(dir)) rampLaunchTicks = 3;
            else if (rampLaunchTicks > 0) rampLaunchTicks--;
        }
    }

    /**
     * Moves in small pieces so each piece climbs at most one stair/ramp step.
     * One big move at high speed would hit several steps at once and count as a wall.
     */
    private void moveSubstepped(Vec3 delta) {
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        int steps = Math.max(1, (int) Math.ceil(horizontal / 0.25));
        Vec3 piece = delta.scale(1.0 / steps);
        boolean hitWall = false;
        for (int i = 0; i < steps; i++) {
            move(MoverType.SELF, piece);
            if (horizontalCollision) {
                hitWall = true;
                break;
            }
        }
        horizontalCollision = hitWall;
    }

    private boolean isClimbableAhead(Vec3 dir) {
        for (double up : new double[]{0.1, 0.6}) {
            BlockPos ahead = BlockPos.containing(getX() + dir.x * 0.6, getY() + up, getZ() + dir.z * 0.6);
            BlockState state = level().getBlockState(ahead);
            if (state.getBlock() instanceof StairBlock || state.getBlock() instanceof SlabBlock
                    || state.getBlock() instanceof RampBlock) {
                return true;
            }
        }
        return false;
    }

    private boolean isOnStairs() {
        for (double down : new double[]{0.01, 0.51}) {
            if (level().getBlockState(BlockPos.containing(getX(), getY() - down, getZ())).getBlock() instanceof StairBlock) {
                return true;
            }
        }
        return false;
    }

    private boolean isOnRampGoingUp(Vec3 dir) {
        for (double down : new double[]{0.01, 0.51}) {
            BlockState state = level().getBlockState(BlockPos.containing(getX(), getY() - down, getZ()));
            if (state.getBlock() instanceof RampBlock) {
                Direction up = state.getValue(RampBlock.FACING);
                return dir.x * up.getStepX() + dir.z * up.getStepZ() > 0.5;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ tricks

    private Flip pickFlipFromInput() {
        boolean w = SkateInput.forward, s = SkateInput.back, a = SkateInput.left, d = SkateInput.right;
        if (w && a) return Flip.HARDFLIP;
        if (w && d) return Flip.VARIAL_KICKFLIP;
        if (s && a) return Flip.LASER_FLIP;
        if (s && d) return Flip.INWARD_HEELFLIP;
        if (a) return Flip.HEELFLIP;
        if (d) return Flip.SHOVE_IT;
        if (s) return Flip.TRE_FLIP;
        if (w) return Flip.IMPOSSIBLE;
        return Flip.KICKFLIP;
    }

    private void startFlip(Flip type) {
        flip = type;
        flipTime = 0;
        doubleFlip = false;
        playLocal(SoundEvents.WOOD_HIT, 0.6f, 1.6f);
    }

    private int flipDuration() {
        return doubleFlip ? flip.duration * 2 - 2 : flip.duration;
    }

    private void finishFlip() {
        if (doubleFlip) addTrick("Double " + flip.label, flip.points * 5 / 2);
        else addTrick(flip.label, flip.points);
        flip = null;
        flipTime = 0;
        doubleFlip = false;
    }

    private Grab pickGrab() {
        boolean w = SkateInput.forward, s = SkateInput.back, a = SkateInput.left, d = SkateInput.right;
        if (SkateInput.flipHeld) return Grab.CHRIST_AIR;
        if (w && a) return Grab.CRAIL;
        if (w && d) return Grab.ROCKET;
        if (s && a) return Grab.BENIHANA;
        if (s && d) return Grab.STALEFISH;
        if (w) return Grab.NOSEGRAB;
        if (s) return Grab.TAILGRAB;
        if (a) return Grab.INDY;
        if (d) return Grab.MELON;
        return Grab.METHOD;
    }

    private void finishGrab() {
        addTrick(grab.label, grab.points + grabTicks * 6);
        grab = null;
        grabTicks = 0;
    }

    private void addTrick(String name, int points) {
        comboTricks.add(name);
        comboPoints += points;
    }

    /**
     * Called when wheels hit the ground (or a rail) after being airborne.
     * Only a barely-started flip is a real bail; everything else is at worst "sketchy".
     */
    private Landing resolveLanding() {
        boolean sketchy = false;
        if (flip != null) {
            float progress = (float) flipTime / flipDuration();
            if (progress < FLIP_SAVE_PROGRESS) {
                bail("Mid-flip!");
                return Landing.BAIL;
            }
            finishFlip();
            sketchy = true;
        }
        if (grab != null) {
            finishGrab();
            sketchy = true;
        }
        float off = Math.abs(spin - Math.round(spin / 180f) * 180f);
        if (off > CLEAN_LANDING_TOLERANCE) sketchy = true;

        int halves = Math.round(Math.abs(spin) / 180f);
        if (halves > 0) {
            String side = spin > 0 ? "FS " : "BS ";
            addTrick(side + (halves * 180), 150 * halves + 50 * halves * (halves - 1));
        }
        resetAirState();

        if (sketchy) {
            comboPoints /= 2;
            speed *= 0.6f;
            SkateHudState.popup(SKETCHY_LINES[random.nextInt(SKETCHY_LINES.length)] + " (half points)", 0xFFFFAA33);
            return Landing.SKETCHY;
        }
        return Landing.CLEAN;
    }

    private void land() {
        boolean wantsManual = manualArmed;
        Landing result = resolveLanding();
        if (result == Landing.BAIL) return;
        playLocal(SoundEvents.WOOD_FALL, 1.0f, 0.9f);
        if (wantsManual && speed > 0.05f) startManual();
        else bankCombo(result == Landing.CLEAN);
    }

    private void bankCombo(boolean showPopup) {
        if (comboTricks.isEmpty()) return;
        long total = (long) comboPoints * comboTricks.size();
        SkateHudState.totalScore += total;
        if (total > SkateHudState.bestCombo) SkateHudState.bestCombo = total;
        if (showPopup) {
            String text = comboTricks.size() >= 4 ? "SICK! +" + total : "+" + total;
            SkateHudState.popup(text, 0xFF55FF55);
        }
        comboTricks.clear();
        comboPoints = 0;
    }

    private void resetAirState() {
        airborne = false;
        airTicks = 0;
        spin = 0f;
        spinO = 0f;
        flip = null;
        flipTime = 0;
        doubleFlip = false;
        grab = null;
        grabTicks = 0;
        manualArmed = false;
    }

    private void bail(String reason) {
        if (bailCooldown > 0) return;
        bailCooldown = 20;
        String line = BAIL_LINES[random.nextInt(BAIL_LINES.length)];
        SkateHudState.popup(line + "  (" + reason + ")", 0xFFFF5555);
        comboTricks.clear();
        comboPoints = 0;
        grinding = false;
        manualing = false;
        resetAirState();
        SkateInput.bailSender.accept(speed);
        speed *= 0.5f;
    }

    // ------------------------------------------------------------------ manuals

    private void startManual() {
        manualing = true;
        manualTicks = 0;
        manualName = SkateInput.forward ? "Nose Manual" : "Manual";
        balance = (random.nextFloat() - 0.5f) * 0.2f;
        balanceVel = 0f;
        SkateHudState.popup(manualName, 0xFFAADDFF);
    }

    private void tickManual() {
        manualTicks++;
        if (speed < 0.05f) {
            endManual(true);
            return;
        }
        // Balance with W / S. Tips a little slower than a grind.
        balanceVel += (random.nextFloat() - 0.5f) * 0.024f + balance * 0.02f;
        if (SkateInput.forward) balanceVel -= 0.012f;
        if (SkateInput.back) balanceVel += 0.012f;
        balanceVel *= 0.93f;
        balance += balanceVel;
        if (Math.abs(balance) > 1f) {
            // Not a bail: you just drop the wheels and lose the combo.
            manualing = false;
            comboTricks.clear();
            comboPoints = 0;
            SkateHudState.popup(balance > 0 ? "Tail drag!" : "Nose dive!", 0xFFFFAA33);
            playLocal(SoundEvents.WOOD_FALL, 1.0f, 0.6f);
        }
    }

    /** @param bank true when the rider stops the manual on purpose (combo is cashed in). */
    private void endManual(boolean bank) {
        if (!manualing) return;
        manualing = false;
        addTrick(manualName, 40 + manualTicks * 6);
        if (bank) bankCombo(true);
    }

    // ------------------------------------------------------------------ grinding

    private boolean tryStartGrind(double vy) {
        double feet = getY();
        BlockPos[] candidates = {
                BlockPos.containing(getX(), feet - 0.05, getZ()),
                BlockPos.containing(getX(), feet - 0.6, getZ())
        };
        for (BlockPos pos : candidates) {
            BlockState state = level().getBlockState(pos);
            if (!state.is(Skatecraft.GRINDABLE)) continue;
            double top = topOf(pos, state);
            if (feet >= top - 0.15 && feet + vy <= top + 0.05) {
                startGrind(pos, top);
                return true;
            }
        }
        return false;
    }

    private double topOf(BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level(), pos);
        return pos.getY() + (shape.isEmpty() ? 0.0625 : shape.max(Direction.Axis.Y));
    }

    private void startGrind(BlockPos pos, double top) {
        boolean wasGrabbing = grab != null;
        if (wasGrabbing) {
            grab = null;
            grabTicks = 0;
        }
        if (resolveLanding() == Landing.BAIL) return;

        Vec3 dir = travelDirection();
        grindAxis = Math.abs(dir.x) > Math.abs(dir.z) ? Direction.Axis.X : Direction.Axis.Z;
        float yaw;
        double x = getX(), z = getZ();
        if (grindAxis == Direction.Axis.X) {
            yaw = dir.x > 0 ? -90f : 90f;
            z = pos.getZ() + 0.5;
        } else {
            yaw = dir.z > 0 ? 0f : 180f;
            x = pos.getX() + 0.5;
        }
        pendingRiderYaw += Mth.wrapDegrees(yaw - getYRot());
        setYRot(yaw);
        grindY = top;
        setPos(x, top, z);
        setDeltaMovement(Vec3.ZERO);

        boolean w = SkateInput.forward, s = SkateInput.back, a = SkateInput.left, d = SkateInput.right;
        if (wasGrabbing || SkateInput.grab) grindName = "Boardslide";
        else if (SkateInput.flipHeld) grindName = "Nosegrind";
        else if (w) grindName = "Crooked Grind";
        else if (s) grindName = "5-0 Grind";
        else if (a) grindName = "Smith Grind";
        else if (d) grindName = "Feeble Grind";
        else grindName = "50-50 Grind";

        grinding = true;
        grindTicks = 0;
        balance = (random.nextFloat() - 0.5f) * 0.2f;
        balanceVel = 0f;
        speed = Math.max(speed, 0.25f);
        playLocal(SoundEvents.METAL_PLACE, 0.9f, 1.2f);
        SkateHudState.popup(grindName, 0xFFFFFF55);
    }

    private void tickGrind() {
        grindTicks++;
        speed = Math.max(0.2f, speed * 0.997f);

        // Balance: it wants to tip over, A/D keep you on.
        balanceVel += (random.nextFloat() - 0.5f) * 0.03f + balance * 0.025f;
        if (SkateInput.left) balanceVel -= 0.014f;
        if (SkateInput.right) balanceVel += 0.014f;
        balanceVel *= 0.93f;
        balance += balanceVel;
        if (Math.abs(balance) > 1f) {
            bail("Lost balance!");
            return;
        }

        if (grindTicks % 4 == 0) playLocal(SoundEvents.METAL_STEP, 0.5f, 1.5f + random.nextFloat() * 0.3f);

        // Jump off the rail.
        if (SkateInput.jump && !jumpWasDown) {
            endGrind(0.45);
            jumpWasDown = true;
            return;
        }
        jumpWasDown = SkateInput.jump;

        Vec3 dir = travelDirection();
        double nx = getX() + dir.x * speed;
        double nz = getZ() + dir.z * speed;
        BlockPos next = BlockPos.containing(nx, grindY - 0.05, nz);
        BlockState state = level().getBlockState(next);
        boolean railContinues = state.is(Skatecraft.GRINDABLE) && Math.abs(topOf(next, state) - grindY) < 0.2;

        if (!railContinues) {
            endGrind(0.12);
            return;
        }
        Vec3 target = new Vec3(nx, grindY, nz);
        if (!level().noCollision(this, getBoundingBox().move(target.subtract(position())))) {
            bail("Ate the wall!");
            return;
        }
        setDeltaMovement(dir.x * speed, 0, dir.z * speed);
        setPos(nx, grindY, nz);
    }

    private void endGrind(double popVy) {
        grinding = false;
        addTrick(grindName, 50 + grindTicks * 8);
        airborne = true;
        airTicks = 0;
        Vec3 dir = travelDirection();
        setDeltaMovement(dir.x * speed, popVy, dir.z * speed);
        move(MoverType.SELF, getDeltaMovement());
    }

    // ------------------------------------------------------------------ visuals

    /** Board rotation offsets for the renderer: {roll, pitch, yaw}. */
    public float[] trickAngles(float partialTick) {
        float roll = 0, pitch = 0, yaw = 0;
        if (flip != null) {
            float t = Mth.clamp((flipTime + partialTick) / flipDuration(), 0f, 1f);
            float mult = doubleFlip ? 2f : 1f;
            roll = flip.roll * t * mult;
            pitch = flip.pitch * t * mult;
            yaw = flip.yaw * t * mult;
        }
        if (grab != null) {
            float t = Math.min(1f, (grabTicks + partialTick) / 4f);
            roll += grab.roll * t;
            pitch += grab.pitch * t;
        }
        if (grinding) {
            switch (grindName) {
                case "Boardslide" -> yaw += 90f;
                case "Nosegrind", "Crooked Grind" -> pitch -= 12f;
                case "5-0 Grind" -> pitch += 12f;
                case "Smith Grind" -> roll -= 15f;
                case "Feeble Grind" -> roll += 15f;
                default -> { }
            }
        }
        if (manualing) pitch += "Nose Manual".equals(manualName) ? -15f : 15f;
        return new float[]{roll, pitch, yaw};
    }

    public boolean isCrouchingRider() {
        return popCharge > 0 || grab != null;
    }

    public int popCharge() {
        return popCharge;
    }

    private void playLocal(SoundEvent sound, float volume, float pitch) {
        if (level().isClientSide()) {
            level().playLocalSound(getX(), getY(), getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
        }
    }
}
