package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Pickaxe-like unbreakable hammer. Tool/enchantable behaviour comes from Item.Properties#pickaxe + item tags. */
public class HammerItem extends Item {
    private final int size;

    public HammerItem(Properties p, int size) {
        super(p);
        this.size = size;
    }

    public int size() { return size; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.hammer_area", size, size)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.hammer_unbreakable")
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.hammer_vein_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * Rectangle of size x size blocks in the plane perpendicular to the struck face.
     * Supports both odd sizes (symmetric) and even sizes (extends one extra in positive directions).
     */
    public static List<BlockPos> area(BlockPos c, Direction face, int size) {
        int rLow = (size - 1) / 2;   // e.g. size=4 -> rLow=1, size=5 -> rLow=2
        int rHigh = size / 2;         // e.g. size=4 -> rHigh=2, size=5 -> rHigh=2
        List<BlockPos> out = new ArrayList<>();
        for (int a = -rLow; a <= rHigh; a++) {
            for (int b = -rLow; b <= rHigh; b++) {
                switch (face.getAxis()) {
                    case X -> out.add(c.offset(0, a, b));
                    case Y -> out.add(c.offset(a, 0, b));
                    case Z -> out.add(c.offset(a, b, 0));
                }
            }
        }
        return out;
    }
}
