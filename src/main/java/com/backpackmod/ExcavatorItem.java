package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Shovel-like unbreakable AOE excavator for fast terrain clearing (dirt, sand, gravel, snow, clay). */
public class ExcavatorItem extends Item {
    private final int size;

    public ExcavatorItem(Properties p, int size) {
        super(p);
        this.size = size;
    }

    public int size() { return size; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.excavator_area", size, size)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.hammer_unbreakable")
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.excavator_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
