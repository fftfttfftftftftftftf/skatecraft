package com.skatecraft.mixin;

import com.skatecraft.Paralysis;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Paralyzed mobs skip their brain entirely: no pathing, no attacking, no looking around. */
@Mixin(Mob.class)
public class MobMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void skatecraft$noBrain(CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        if (Paralysis.isParalyzed(self)) {
            self.getNavigation().stop();
            ci.cancel();
        }
    }
}
