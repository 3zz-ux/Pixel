package com.backpackmod.mixin;

import com.backpackmod.PixelStackHelper;
import net.minecraft.world.item.ItemInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Raises max stack size for all naturally stackable items (vanilla max > 1) up to ModConfig.maxStackSize (default 64,000)
 * while strictly keeping tools, armor, backpacks, shulkers, and all 1-stack items at 1.
 */
@Mixin(ItemInstance.class)
public interface ItemInstanceMixin {
    @Inject(method = "getMaxStackSize()I", at = @At("RETURN"), cancellable = true)
    private void backpackmod$raiseMaxStackSize(CallbackInfoReturnable<Integer> cir) {
        int base = cir.getReturnValueI();
        if (base > 1) {
            int scaled = PixelStackHelper.computeMaxStack(base);
            if (scaled != base) {
                cir.setReturnValue(scaled);
            }
        }
    }
}
