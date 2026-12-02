package com.skatecraft.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The three skateboard attack patterns, fired in rotation. Used by the Skate King
 * and by the temple during the Hyperheart trial.
 * <ul>
 *   <li>"~~~": 8 boards in wavy lines (3 volleys, each rotated a little)</li>
 *   <li>"---": 8 boards in straight lines (4 quick volleys)</li>
 *   <li>"$": 4 directions, 2 boards each: one straight, one snaking across it in an S</li>
 * </ul>
 */
public class PatternShooter {
    private enum Attack { WAVES, LINES, DOLLARS }

    private int cooldownBetweenAttacks;
    private int cooldown = 40;
    private Attack nextAttack = Attack.WAVES;
    private Attack current;
    private int volleysLeft;
    private int volleyTimer;
    private float volleyAngle;

    public PatternShooter(int cooldownBetweenAttacks) {
        this.cooldownBetweenAttacks = cooldownBetweenAttacks;
    }

    public void setCooldownBetweenAttacks(int ticks) {
        this.cooldownBetweenAttacks = ticks;
    }

    public boolean isAttacking() {
        return current != null;
    }

    /**
     * @param aimAt where to aim the first volley; null = no target (finish the current attack only)
     * @param owner who threw the boards (may be null for the temple)
     */
    public void tick(ServerLevel level, Vec3 origin, Vec3 aimAt, LivingEntity owner) {
        if (current != null) {
            if (--volleyTimer <= 0) fireVolley(level, origin, owner);
            return;
        }
        if (aimAt == null || --cooldown > 0) return;

        current = nextAttack;
        nextAttack = Attack.values()[(current.ordinal() + 1) % Attack.values().length];
        volleysLeft = switch (current) {
            case WAVES -> 3;
            case LINES -> 4;
            case DOLLARS -> 2;
        };
        Vec3 to = aimAt.subtract(origin);
        volleyAngle = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        fireVolley(level, origin, owner);
    }

    private void fireVolley(ServerLevel level, Vec3 origin, LivingEntity owner) {
        switch (current) {
            case WAVES -> {
                for (int i = 0; i < 8; i++) spawn(level, owner, origin, volleyAngle + i * 45f, SkateboardProjectile.Path.WAVE);
                volleyAngle += 22.5f;
                volleyTimer = 8;
            }
            case LINES -> {
                for (int i = 0; i < 8; i++) spawn(level, owner, origin, volleyAngle + i * 45f, SkateboardProjectile.Path.LINE);
                volleyAngle += 22.5f;
                volleyTimer = 5;
            }
            case DOLLARS -> {
                for (int i = 0; i < 4; i++) {
                    float a = volleyAngle + i * 90f;
                    spawn(level, owner, origin, a, SkateboardProjectile.Path.LINE);     // the | of the $
                    spawn(level, owner, origin, a, SkateboardProjectile.Path.BIG_WAVE); // the S of the $
                }
                volleyAngle += 45f;
                volleyTimer = 15;
            }
        }
        level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.7f, 1.4f + level.random.nextFloat() * 0.3f);
        if (--volleysLeft <= 0) {
            current = null;
            cooldown = cooldownBetweenAttacks;
        }
    }

    private static void spawn(ServerLevel level, LivingEntity owner, Vec3 origin, float angle, SkateboardProjectile.Path path) {
        level.addFreshEntity(SkateboardProjectile.create(level, owner, origin, angle, path));
    }
}
