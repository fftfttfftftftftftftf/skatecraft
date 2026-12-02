package com.skatecraft.client.mixin;

import com.skatecraft.client.WastedClient;
import com.skatecraft.entity.SkateboardEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Riders stand sideways on the board (instead of sitting) and spin with it. */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void skatecraft$standOnBoard(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (entity == Minecraft.getInstance().player && WastedClient.isRagdolling() && !entity.isPassenger()) {
            // Ragdoll: tumbling handled in LivingEntityRendererMixin, here the limbs flail wildly.
            float t = WastedClient.ragdollTime(partialTick);
            state.setData(WastedClient.RAGDOLL, t);
            state.walkAnimationPos = t * 1.9f;
            state.walkAnimationSpeed = 1.8f;
            state.isCrouching = false;
            return;
        }
        if (!(entity.getVehicle() instanceof SkateboardEntity board)) return;
        float boardYaw = Mth.rotLerp(partialTick, board.yRotO, board.getYRot()) + Mth.lerp(partialTick, board.spinO, board.spin);
        float headYaw = state.bodyRot + state.yRot;
        state.isPassenger = false;
        state.bodyRot = boardYaw - 90f;
        state.yRot = Mth.clamp(Mth.wrapDegrees(headYaw - state.bodyRot), -85f, 85f);
        if (board.isCrouchingRider()) state.isCrouching = true;
    }
}
