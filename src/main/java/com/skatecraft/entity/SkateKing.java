package com.skatecraft.entity;

import com.skatecraft.Skatecraft;
import com.skatecraft.block.SkateTrialBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Skate King: a big skater boss that throws skateboards in three patterns (see PatternShooter).
 * Nothing can stun him. When summoned by the Hyperheart trial he is shielded until the final
 * Hyperheart (inside the obsidian cube) is destroyed, and he is much tougher.
 */
public class SkateKing extends Monster {
    private final ServerBossEvent bossBar =
            new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final PatternShooter shooter = new PatternShooter(50);

    private boolean shielded;
    private BlockPos trialPos;

    public SkateKing(EntityType<? extends SkateKing> type, Level level) {
        super(type, level);
        this.xpReward = 100;
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Skatecraft.SKATEBOARD_ITEM));
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.SCALE, 1.5);
    }

    /** Trial version: 300 hearts, faster attacks, shielded until the final Hyperheart breaks. */
    public void makeTrialBoss(BlockPos altar) {
        trialPos = altar;
        shielded = true;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
        getAttribute(Attributes.ARMOR).setBaseValue(14.0);
        setHealth(getMaxHealth());
        shooter.setCooldownBetweenAttacks(30);
        bossBar.setName(Component.literal("The Skate King (shielded)"));
        bossBar.setColor(BossEvent.BossBarColor.RED);
    }

    public void dropShield() {
        if (!shielded) return;
        shielded = false;
        bossBar.setName(getDisplayName());
        bossBar.setColor(BossEvent.BossBarColor.PURPLE);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5f, 0.8f);
    }

    public boolean isShielded() {
        return shielded;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (shielded && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1f, 0.6f);
            if (source.getEntity() instanceof Player p) {
                p.displayClientMessage(Component.literal("The King is shielded! Break the final Hyperheart inside the obsidian cube first."), true);
            }
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (trialPos != null && level().getBlockEntity(trialPos) instanceof SkateTrialBlockEntity trial) {
            trial.onKingDefeated();
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        bossBar.setProgress(getHealth() / getMaxHealth());

        LivingEntity target = getTarget();
        Vec3 aim = target != null && target.isAlive() && distanceToSqr(target) < 30 * 30 ? target.position() : null;
        boolean wasAttacking = shooter.isAttacking();
        shooter.tick(level, position().add(0, getBbHeight() * 0.55, 0), aim, this);
        if (!wasAttacking && shooter.isAttacking()) swing(InteractionHand.MAIN_HAND);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Shielded", shielded);
        if (trialPos != null) output.store("TrialPos", BlockPos.CODEC, trialPos);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        shielded = input.getBooleanOr("Shielded", false);
        trialPos = input.read("TrialPos", BlockPos.CODEC).orElse(null);
        if (trialPos != null) shooter.setCooldownBetweenAttacks(30);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
