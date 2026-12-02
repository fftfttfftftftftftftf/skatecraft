package com.skatecraft.mixin;

import com.skatecraft.Paralysis;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Paralyzed = immobile: no walking or jumping input, but knockback and gravity still apply. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
    private void skatecraft$paralyzed(CallbackInfoReturnable<Boolean> cir) {
        if (Paralysis.isParalyzed((LivingEntity) (Object) this)) cir.setReturnValue(true);
    }
}
