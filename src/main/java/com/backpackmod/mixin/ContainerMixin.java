package com.backpackmod.mixin;

import com.backpackmod.PixelStackHelper;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Raises the default Container max stack size from 99 up to 64,000 so Player Inventory, Chests, Barrels,
 * Furnaces, Hoppers, Shulker Boxes, and Pixel Backpacks all store and transfer large stacks seamlessly.
 */
@Mixin(Container.class)
public interface ContainerMixin {
    @Inject(method = "getMaxStackSize()I", at = @At("HEAD"), cancellable = true)
    private void backpackmod$raiseContainerStackLimit(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(PixelStackHelper.containerMaxStack());
    }
}
