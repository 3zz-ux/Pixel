package com.backpackmod.mixin;

import com.backpackmod.PixelStackHelper;
import net.minecraft.core.component.DataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Raises DataComponents.MAX_STACK_SIZE persistent codec ceiling from 99 to 64,000. */
@Mixin(DataComponents.class)
public abstract class DataComponentsMixin {
    @ModifyArg(
            method = "lambda$static$1",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ExtraCodecs;intRange(II)Lcom/mojang/serialization/Codec;"),
            index = 1
    )
    private static int backpackmod$raiseMaxStackComponentCeiling(int originalMax) {
        return PixelStackHelper.HARD_MAX_STACK;
    }
}
