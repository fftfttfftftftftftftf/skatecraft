package com.skatecraft.entity;

import com.skatecraft.Skatecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A skeleton on a skateboard. Instead of shooting, it charges you: a fast straight-line
 * skate that slams into you for big knockback. Burns in daylight like any skeleton.
 */
public class SkateboardSkelly extends Monster {
    private static final int CHARGE_TICKS = 18;
    private static final int CHARGE_COOLDOWN = 60;
    private static final double CHARGE_SPEED = 0.85;

    private int chargeTicks;
    private int chargeCooldown = 40;
    private Vec3 chargeDir = Vec3.ZERO;

    public SkateboardSkelly(EntityType<? extends SkateboardSkelly> type, Level level) {
        super(type, level);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Skatecraft.SKATEBOARD_ITEM));
        setDropChance(EquipmentSlot.MAINHAND, 0f); // the loot table handles drops
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean isCharging() {
        return chargeTicks > 0;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();

        if (chargeTicks > 0) {
            chargeTicks--;
            getNavigation().stop();
            setDeltaMovement(chargeDir.x * CHARGE_SPEED, getDeltaMovement().y, chargeDir.z * CHARGE_SPEED);
            setYRot((float) Math.toDegrees(Math.atan2(-chargeDir.x, chargeDir.z)));
            yBodyRot = getYRot();
            if (tickCount % 3 == 0) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_STEP, SoundSource.HOSTILE, 0.5f, 1.6f);
            if (target != null && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
                slam(level, target);
                chargeTicks = 0;
            }
            if (horizontalCollision) chargeTicks = 0;
            return;
        }

        if (chargeCooldown > 0) chargeCooldown--;
        if (target == null || !target.isAlive() || chargeCooldown > 0 || !onGround()) return;
        double dist = distanceTo(target);
        if (dist < 3.5 || dist > 14 || !hasLineOfSight(target)) return;

        // Start a charge straight at the target.
        Vec3 to = target.position().subtract(position());
        chargeDir = new Vec3(to.x, 0, to.z).normalize();
        chargeTicks = CHARGE_TICKS;
        chargeCooldown = CHARGE_COOLDOWN;
        setDeltaMovement(getDeltaMovement().add(0, 0.25, 0)); // little ollie to start
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_PLACE, SoundSource.HOSTILE, 0.9f, 1.4f);
    }

    private void slam(ServerLevel level, LivingEntity target) {
        target.hurtServer(level, damageSources().mobAttack(this), 6f);
        target.push(chargeDir.x * 1.4, 0.5, chargeDir.z * 1.4);
        target.hurtMarked = true;
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1f, 0.9f);
    }

    @Override
    public void aiStep() {
        // Burn in daylight, like a normal skeleton (a helmet protects it).
        if (!level().isClientSide() && isAlive() && level().isBrightOutside() && random.nextInt(40) == 0
                && getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !isInWater()
                && level().canSeeSky(BlockPos.containing(getX(), getEyeY(), getZ()))
                && !level().isRainingAt(blockPosition())) {
            igniteForSeconds(8f);
        }
        super.aiStep();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }
}
