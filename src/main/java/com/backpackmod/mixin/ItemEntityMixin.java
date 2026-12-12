package com.backpackmod.mixin;

import com.backpackmod.BackpackLogic;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts ground item pickup BEFORE vanilla inserts items into the player's main inventory,
 * ensuring backpacks with Magnet enabled capture walked-over/mined drops first (while honoring the Magnet Ignore Filter).
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void backpackmod$interceptMagnetPickup(Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer sp)) return;
        ItemEntity self = (ItemEntity) (Object) this;
        if (!self.isAlive() || self.hasPickUpDelay()) return;
        if (BackpackLogic.tryInterceptPickup(sp, self)) {
            ci.cancel();
        }
    }
}
