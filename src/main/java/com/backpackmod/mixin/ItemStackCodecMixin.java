package com.backpackmod.mixin;

import com.backpackmod.PixelStackHelper;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1. Raises ItemStack.CODEC count serialization ceiling from 99 to 64,000 so large stacks save & load cleanly.
 * 2. Appends exact comma-formatted stack count to the item tooltip whenever count >= 1,000.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackCodecMixin {
    @Shadow
    public abstract int getCount();

    @ModifyArg(
            method = "lambda$static$1",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ExtraCodecs;intRange(II)Lcom/mojang/serialization/Codec;"),
            index = 1
    )
    private static int backpackmod$raiseItemStackCodecMax(int originalMax) {
        return PixelStackHelper.HARD_MAX_STACK;
    }

    @Inject(method = "getTooltipLines", at = @At("RETURN"))
    private void backpackmod$appendExactCountTooltip(Item.TooltipContext context, Player player, TooltipFlag flag,
                                                     CallbackInfoReturnable<List<Component>> cir) {
        int count = this.getCount();
        if (count >= 1_000) {
            List<Component> lines = cir.getReturnValue();
            if (lines != null) {
                lines.add(Component.translatable("tooltip.backpackmod.exact_stack_count",
                                PixelStackHelper.formatExactCount(count))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }
}
