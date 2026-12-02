package com.skatecraft.client.mixin;

import com.skatecraft.client.WastedClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Pulls the third-person camera way back while you're getting WASTED. */
@Mixin(Camera.class)
public class CameraMixin {
    @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
    private float skatecraft$zoomOut(float distance) {
        return WastedClient.isActive() ? distance * WastedClient.CAMERA_ZOOM : distance;
    }
}
