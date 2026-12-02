package com.skatecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * The fake ragdoll: tumble end over end, slow down, and come to rest lying on one side.
 * Pivot and resting height scale with the entity's size, so ravagers and chickens both look right.
 */
public final class RagdollPose {
    private RagdollPose() { }

    /** 0 right after the hit, approaching 1 as the body comes to rest. */
    public static float settle(float t) {
        return 1f - (float) Math.exp(-t / 15f);
    }

    public static void apply(PoseStack pose, float t, float height, float width) {
        float s = settle(t);
        float pivot = height / 2f;
        // Lying on its side, the body's middle sits width/2 off the ground instead of height/2.
        float drop = Math.max(0f, pivot - width / 2f) * s;
        pose.translate(0f, pivot - drop, 0f);
        pose.mulPose(Axis.XP.rotationDegrees(720f * s));
        pose.mulPose(Axis.YP.rotationDegrees(200f * s));
        pose.mulPose(Axis.ZP.rotationDegrees(450f * s)); // ends at 90 degrees: on its side
        pose.translate(0f, -pivot, 0f);
    }

    /** Limbs flail hard at first, then go still. */
    public static float flailSpeed(float t) {
        return 1.8f * (float) Math.exp(-t / 40f);
    }
}
