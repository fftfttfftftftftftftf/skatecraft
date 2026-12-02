package com.skatecraft.entity;

import com.skatecraft.Skatecraft;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A skateboard thrown by the Skate King. It follows a fixed path from where it was thrown:
 * a straight line ("---") or a sine wave ("~~~"). The path settings are synced so the
 * client draws the same smooth curve the server uses.
 */
public class SkateboardProjectile extends ThrowableItemProjectile {
    public enum Path { LINE, WAVE, BIG_WAVE }

    private static final float SPEED = 0.45f;
    private static final int LIFETIME = 70;
    private static final float DAMAGE = 6f; // 3 hearts

    private static final EntityDataAccessor<Float> ORIGIN_X = SynchedEntityData.defineId(SkateboardProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ORIGIN_Y = SynchedEntityData.defineId(SkateboardProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ORIGIN_Z = SynchedEntityData.defineId(SkateboardProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(SkateboardProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PATH = SynchedEntityData.defineId(SkateboardProjectile.class, EntityDataSerializers.INT);

    public SkateboardProjectile(EntityType<? extends SkateboardProjectile> type, Level level) {
        super(type, level);
    }

    /** @param angleDeg horizontal direction in degrees (0 = +Z). */
    public static SkateboardProjectile create(Level level, LivingEntity owner, Vec3 origin, float angleDeg, Path path) {
        SkateboardProjectile p = new SkateboardProjectile(Skatecraft.SKATEBOARD_PROJECTILE, level);
        p.setOwner(owner);
        p.setPos(origin);
        p.entityData.set(ORIGIN_X, (float) origin.x);
        p.entityData.set(ORIGIN_Y, (float) origin.y);
        p.entityData.set(ORIGIN_Z, (float) origin.z);
        p.entityData.set(ANGLE, angleDeg);
        p.entityData.set(PATH, path.ordinal());
        return p;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ORIGIN_X, 0f);
        builder.define(ORIGIN_Y, 0f);
        builder.define(ORIGIN_Z, 0f);
        builder.define(ANGLE, 0f);
        builder.define(PATH, 0);
    }

    @Override
    protected Item getDefaultItem() {
        return Skatecraft.SKATEBOARD_ITEM;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    /** Where the board should be after this many ticks of flight. */
    private Vec3 pathPoint(float t) {
        Vec3 origin = new Vec3(entityData.get(ORIGIN_X), entityData.get(ORIGIN_Y), entityData.get(ORIGIN_Z));
        double a = Math.toRadians(entityData.get(ANGLE));
        Vec3 dir = new Vec3(-Math.sin(a), 0, Math.cos(a));
        Vec3 side = new Vec3(dir.z, 0, -dir.x);
        double sideways = switch (Path.values()[entityData.get(PATH)]) {
            case LINE -> 0;
            case WAVE -> Math.sin(t * 0.35) * 1.0;      // "~~~"
            case BIG_WAVE -> Math.sin(t * 0.17) * 1.6;  // the S of the "$"
        };
        return origin.add(dir.scale(SPEED * t)).add(side.scale(sideways));
    }

    @Override
    public void tick() {
        if (!level().isClientSide() && tickCount > LIFETIME) {
            discard();
            return;
        }
        // Steer onto the path; ThrowableProjectile then moves us and checks for hits.
        Vec3 next = pathPoint(tickCount + 1);
        setDeltaMovement(next.subtract(position()).scale(1.0 / 0.99)); // undo the built-in air drag
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (target instanceof SkateKing || target instanceof SkateboardProjectile) return false;
        return target != getOwner() && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel serverLevel && hit.getEntity() instanceof LivingEntity target) {
            target.hurtServer(serverLevel, damageSources().thrown(this, getOwner()), DAMAGE);
            Vec3 push = getDeltaMovement().normalize();
            target.push(push.x * 0.6, 0.3, push.z * 0.6);
            target.hurtMarked = true;
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!level().isClientSide()) discard();
    }
}
