package com.backpackmod.mixin;

import com.backpackmod.PixelStackHelper;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Raises ItemStackTemplate CODEC count ceiling from 99 to 64,000 for consistent data serialization. */
@Mixin(ItemStackTemplate.class)
public abstract class ItemStackTemplateMixin {
    @ModifyArg(
            method = "lambda$static$0",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ExtraCodecs;intRange(II)Lcom/mojang/serialization/Codec;"),
            index = 1
    )
    private static int backpackmod$raiseTemplateCodecMax(int originalMax) {
        return PixelStackHelper.HARD_MAX_STACK;
    }
}
