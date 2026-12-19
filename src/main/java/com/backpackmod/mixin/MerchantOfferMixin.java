package com.backpackmod.mixin;

import com.backpackmod.ModConfig;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes all Villager trades unlimited (never lock out with red X) when ModConfig.unlimitedVillagerTrades is enabled.
 */
@Mixin(MerchantOffer.class)
public abstract class MerchantOfferMixin {
    @Inject(method = "isOutOfStock", at = @At("HEAD"), cancellable = true)
    private void backpackmod$neverOutOfStock(CallbackInfoReturnable<Boolean> cir) {
        if (ModConfig.get().unlimitedVillagerTrades) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "increaseUses", at = @At("HEAD"), cancellable = true)
    private void backpackmod$unlimitedUses(CallbackInfo ci) {
        if (ModConfig.get().unlimitedVillagerTrades) {
            ci.cancel();
        }
    }
}
