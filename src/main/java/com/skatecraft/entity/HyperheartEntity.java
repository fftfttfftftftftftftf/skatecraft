package com.skatecraft.entity;

import com.skatecraft.Skatecraft;
import com.skatecraft.block.SkateTrialBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A floating block-shaped Hyperheart with a glowing aura. Immune to everything except:
 * <ul>
 *   <li>God-Killer skateboard rams: 1/16 of its health each (16 rams)</li>
 *   <li>A netherite sword enchanted Heart-Killer I: 1/5 of its health per swing (5 hits)</li>
 *   <li>A netherite sword enchanted Heart-Killer II: destroys it in 1 swing</li>
 * </ul>
 */
public class HyperheartEntity extends Entity {
    /** Health is counted in fifths-of-sixteenths so all three attacks divide evenly. */
    public static final int MAX_HEALTH = 80;
    public static final int GOD_KILLER_DAMAGE = MAX_HEALTH / 16; // 16 hits
    public static final int HEART_KILLER_1_DAMAGE = MAX_HEALTH / 5; // 5 hits
    public static final int HEART_KILLER_2_DAMAGE = MAX_HEALTH; // 1 hit

    public static final ResourceKey<Enchantment> HEART_KILLER = ResourceKey.create(Registries.ENCHANTMENT, Skatecraft.id("heart_killer"));

    private static final EntityDataAccessor<Integer> HEALTH = SynchedEntityData.defineId(HyperheartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FINAL = SynchedEntityData.defineId(HyperheartEntity.class, EntityDataSerializers.BOOLEAN);

    private BlockPos altarPos;
    private long lastSwordHit = -100;

    public HyperheartEntity(EntityType<? extends HyperheartEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public void setup(BlockPos altar, boolean finalHeart) {
        this.altarPos = altar;
        entityData.set(FINAL, finalHeart);
        updateName();
    }

    public boolean isFinalHeart() {
        return entityData.get(FINAL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HEALTH, MAX_HEALTH);
        builder.define(FINAL, false);
    }

    public int health() {
        return entityData.get(HEALTH);
    }

    public float healthFraction() {
        return Math.max(0f, health() / (float) MAX_HEALTH);
    }

    /** How many God-Killer rams are left (for the trial's progress bar). */
    public int hitsLeft() {
        return (int) Math.ceil(health() / (float) GOD_KILLER_DAMAGE);
    }

    private void updateName() {
        int percent = Math.round(healthFraction() * 100f);
        setCustomName(Component.literal((isFinalHeart() ? "Final Hyperheart " : "Hyperheart ") + percent + "%"));
        setCustomNameVisible(true);
    }

    // ------------------------------------------------------------------ damage

    /** A God-Killer skateboard ram. */
    public void hitByGodKiller(ServerLevel level, ServerPlayer rider) {
        damage(level, GOD_KILLER_DAMAGE);
    }

    /** Apply damage points; destroys the heart when health runs out. */
    public void damage(ServerLevel level, int amount) {
        if (!isAlive()) return;
        int left = Math.max(0, health() - amount);
        entityData.set(HEALTH, left);
        updateName();
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f + random.nextFloat() * 0.3f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2f, 0.8f);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, getX(), getY() + 0.5, getZ(), 12, 0.4, 0.4, 0.4, 0.2);
        level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFFE0208A), getX(), getY() + 0.5, getZ(), 25, 0.4, 0.4, 0.4, 0.15);
        if (left > 0) return;

        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.7f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.5, getZ(), 20, 0.6, 0.6, 0.6, 0.1);
        discard();
        if (altarPos != null && level.getBlockEntity(altarPos) instanceof SkateTrialBlockEntity trial) {
            trial.onHeartDestroyed(this);
        }
    }

    /** How hard a netherite sword with Heart-Killer hits; 0 if it isn't one. */
    private static int swordDamage(ServerLevel level, ItemStack weapon) {
        if (!weapon.is(Items.NETHERITE_SWORD)) return 0;
        Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(HEART_KILLER);
        int enchantLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, weapon);
        if (enchantLevel >= 2) return HEART_KILLER_2_DAMAGE;
        if (enchantLevel == 1) return HEART_KILLER_1_DAMAGE;
        return 0;
    }

    /** Called when a player left-clicks the heart. Returning true cancels the normal attack. */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (!(attacker instanceof Player player)) return false;
        if (!(level() instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) return true;

        ItemStack weapon = player.getMainHandItem();
        int dmg = swordDamage(serverLevel, weapon);
        if (dmg == 0) {
            long now = serverLevel.getGameTime();
            if (now - lastSwordHit > 10) {
                lastSwordHit = now;
                serverPlayer.displayClientMessage(Component.literal(
                        "A Hyperheart only breaks to a God-Killer, or a netherite sword with Heart-Killer!"), true);
                serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6f, 1.6f);
            }
            return true;
        }
        // Needs a fully charged swing, so you can't spam-click through it.
        if (player.getAttackStrengthScale(0.5f) < 0.9f || serverLevel.getGameTime() - lastSwordHit < 8) return true;
        lastSwordHit = serverLevel.getGameTime();
        weapon.hurtAndBreak(1, serverPlayer, EquipmentSlot.MAINHAND);
        damage(serverLevel, dmg);
        return true;
    }

    /** Anything that isn't a God-Killer just bounces off. */
    public void bounceOff(ServerPlayer rider) {
        rider.displayClientMessage(Component.literal("Only a God-Killer Skateboard can crack a Hyperheart by ramming!"), true);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6f, 1.6f);
    }

    // ------------------------------------------------------------------ aura

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;

        // Aura: a swirling red cloud rising off the heart, with the odd floating heart.
        double t = tickCount * 0.25;
        double r = 0.9;
        for (int i = 0; i < 2; i++) {
            double a = t + i * Math.PI;
            level().addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFFD01060),
                    getX() + Math.cos(a) * r, getY() + 0.5 + Math.sin(t * 0.7 + i) * 0.4, getZ() + Math.sin(a) * r, 0, 0, 0);
        }
        if (random.nextInt(2) == 0) {
            level().addParticle(ParticleTypes.CRIMSON_SPORE, getRandomX(1.4), getY() + random.nextDouble() * 1.2, getRandomZ(1.4),
                    0, 0.04 + random.nextDouble() * 0.04, 0);
        }
        if (random.nextInt(18) == 0) {
            level().addParticle(ParticleTypes.HEART, getRandomX(1.0), getY() + 1.0 + random.nextDouble() * 0.4, getRandomZ(1.0), 0, 0.05, 0);
        }
    }

    // --- no weaknesses ---
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        entityData.set(HEALTH, input.getIntOr("Health", MAX_HEALTH));
        entityData.set(FINAL, input.getBooleanOr("Final", false));
        altarPos = input.read("Altar", BlockPos.CODEC).orElse(null);
        updateName();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Health", health());
        output.putBoolean("Final", isFinalHeart());
        if (altarPos != null) output.store("Altar", BlockPos.CODEC, altarPos);
    }
}
