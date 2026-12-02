package com.skatecraft.mixin;

import com.skatecraft.Paralysis;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The dragon and the wither fly themselves around in aiStep (not through normal mob AI),
 * so a paralyzed one has to skip aiStep entirely: it freezes in mid-air.
 */
@Mixin({EnderDragon.class, WitherBoss.class})
public class BossAiMixin {
    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    private void skatecraft$frozenBoss(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Paralysis.isParalyzed(self)) {
            self.setDeltaMovement(self.getDeltaMovement().scale(0.5));
            ci.cancel();
        }
    }
}
