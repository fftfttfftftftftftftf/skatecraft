package com.skatecraft.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skatecraft.client.RagdollClient;
import com.skatecraft.client.RagdollPose;
import com.skatecraft.client.WastedClient;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The ender dragon has its own renderer, so it gets its own ragdoll hook. */
@Mixin(EnderDragonRenderer.class)
public class EnderDragonRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;F)V", at = @At("TAIL"))
    private void skatecraft$markRagdoll(EnderDragon dragon, EnderDragonRenderState state, float partialTick, CallbackInfo ci) {
        float t = RagdollClient.time(dragon.getId(), partialTick);
        if (t >= 0f && !dragon.isDeadOrDying()) state.setData(WastedClient.RAGDOLL, t);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("HEAD"))
    private void skatecraft$tumbleStart(EnderDragonRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        Float t = state.getData(WastedClient.RAGDOLL);
        if (t == null) return;
        pose.pushPose();
        RagdollPose.apply(pose, t, 4f, 8f);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("RETURN"))
    private void skatecraft$tumbleEnd(EnderDragonRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state.getData(WastedClient.RAGDOLL) != null) pose.popPose();
    }
}
