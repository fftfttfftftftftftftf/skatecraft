package com.skatecraft.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skatecraft.client.RagdollClient;
import com.skatecraft.client.RagdollPose;
import com.skatecraft.client.WastedClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ragdoll for every mob with a normal body: players, ravagers, wither, warden, cows... */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    /** Mark rammed mobs/players as ragdolls and make their limbs flail. */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void skatecraft$rammedRagdoll(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        float t = RagdollClient.time(entity.getId(), partialTick);
        if (t < 0f || entity.isDeadOrDying()) return;
        state.setData(WastedClient.RAGDOLL, t);
        state.walkAnimationPos = t * 1.9f;
        state.walkAnimationSpeed = RagdollPose.flailSpeed(t);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void skatecraft$ragdollTumble(LivingEntityRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
        Float t = state.getData(WastedClient.RAGDOLL);
        if (t == null) return;
        RagdollPose.apply(pose, t, state.boundingBoxHeight, state.boundingBoxWidth);
    }
}
