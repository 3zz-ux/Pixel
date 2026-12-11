package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Creative-only instant builder for the Grand Pixel Store at spawn.
 * Uses StructureBuilder for 4-way rotation, double-click confirmation, protected-block safety, and /pixel undo.
 */
public class StoreSpawnerItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-9, 9, -1, 12, -9, 9);

    public StoreSpawnerItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 19, 14, 19)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.creative_only")
                .withStyle(ChatFormatting.RED));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_rotate")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_confirm_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return StructureBuilder.placeStructure(
                ctx,
                "pixel_store_spawner",
                "item.backpackmod.pixel_store_spawner",
                "message.backpackmod.pixel_store_built",
                BOUNDS,
                true,
                false,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildStore
        );
    }

    private void buildStore(StructureBuilder.Placer p) {
        int radius = 9;
        int height = 7;

        BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState glass = Blocks.TINTED_GLASS.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState chest = Blocks.CHEST.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. Checkered marble floor & clear interior
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean check = ((dx + dz) % 2 == 0);
                p.set(dx, -1, dz, check ? quartz : blackstone);
                for (int dy = 0; dy <= height; dy++) {
                    p.set(dx, dy, dz, air);
                }
            }
        }

        // 2. Walls and panoramic windows
        for (int dy = 0; dy < height; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    boolean isBorder = (Math.abs(dx) == radius || Math.abs(dz) == radius);
                    if (!isBorder) continue;

                    boolean isCorner = (Math.abs(dx) >= radius - 1 && Math.abs(dz) >= radius - 1);
                    if (isCorner) {
                        p.set(dx, dy, dz, (dy == 0 || dy == height - 1) ? gold : quartz);
                        continue;
                    }

                    // Front entrance door (dz == -radius, dx between -2 and 2)
                    if (dz == -radius && Math.abs(dx) <= 2) {
                        if (dy < 4) p.set(dx, dy, dz, air);
                        else p.set(dx, dy, dz, (dy == 4) ? lantern : quartz);
                        continue;
                    }

                    if (dy >= 1 && dy <= height - 2 && Math.abs(dx) % 3 != 0 && Math.abs(dz) % 3 != 0) {
                        p.set(dx, dy, dz, glass);
                    } else if (dy == 0 || dy == height - 1) {
                        p.set(dx, dy, dz, quartz);
                    } else {
                        p.set(dx, dy, dz, (dy % 2 == 0) ? lantern : quartz);
                    }
                }
            }
        }

        // 3. Ceiling with sea lantern grid
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean isLight = (Math.abs(dx) % 4 == 0 && Math.abs(dz) % 4 == 0);
                p.set(dx, height, dz, isLight ? lantern : quartz);
            }
        }

        // 4. Interior market stalls
        int[][] stallOffsets = { { -4, -4 }, { 4, -4 }, { -4, 4 }, { 4, 4 } };
        for (int[] offset : stallOffsets) {
            int sx = offset[0];
            int sz = offset[1];
            for (int cdx = -1; cdx <= 1; cdx++) {
                for (int cdz = -1; cdz <= 1; cdz++) {
                    p.set(sx + cdx, 0, sz + cdz, (cdx == 0 && cdz == 0) ? chest : sprucePlanks);
                }
            }
            p.set(sx, height - 1, sz, lantern);
        }

        // 5. Glowing rooftop sign
        buildRoofSign(p, height + 1, -radius + 1);
    }

    private void buildRoofSign(StructureBuilder.Placer p, int baseY, int baseZ) {
        BlockState backBlock = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState goldBlock = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();

        int signWidth = 17;
        int signHeight = 4;

        for (int dx = -signWidth / 2; dx <= signWidth / 2; dx++) {
            for (int dy = 0; dy < signHeight; dy++) {
                p.set(dx, baseY + dy, baseZ, backBlock);
            }
        }
        for (int dx = -signWidth / 2; dx <= signWidth / 2; dx++) {
            p.set(dx, baseY + signHeight, baseZ, lantern);
            p.set(dx, baseY - 1, baseZ, goldBlock);
        }
        for (int dy = 0; dy < signHeight; dy++) {
            p.set(-signWidth / 2, baseY + dy, baseZ, goldBlock);
            p.set(signWidth / 2, baseY + dy, baseZ, goldBlock);
        }
        p.set(0, baseY + 1, baseZ + 1, goldBlock);
        p.set(0, baseY + 2, baseZ + 1, lantern);
    }
}
