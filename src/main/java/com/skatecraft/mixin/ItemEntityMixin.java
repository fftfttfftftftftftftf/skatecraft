package com.skatecraft.mixin;

import com.skatecraft.Skatecraft;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A dropped God-Killer never despawns. */
@Mixin(ItemEntity.class)
public class ItemEntityMixin {
    @Unique
    private boolean skatecraft$checkedGodKiller;

    @Inject(method = "tick", at = @At("HEAD"))
    private void skatecraft$neverDespawn(CallbackInfo ci) {
        if (skatecraft$checkedGodKiller) return;
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.getItem().is(Skatecraft.GOD_KILLER_ITEM)) {
            self.setUnlimitedLifetime();
            skatecraft$checkedGodKiller = true;
        }
    }
}
