package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Pixel Enchanting Tower (Upgraded):
 * Grand 3-level Wizard & Enchanting Tower with exterior stone buttresses, purple & magenta stained-glass
 * lancet windows, full ground-floor crafting/smelting workshop, Level-30 Enchanting Sanctum
 * (15 bookshelves + Lectern + Brewing Stand + Ender Chest + purple/gold carpet), and an
 * observatory deck crowned by a floating amethyst crystal spire.
 */
public class PixelTowerItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-6, 6, -3, 22, -6, 6);

    public PixelTowerItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 13, 26, 13)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.tower_features")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_rotate")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_confirm_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return StructureBuilder.placeStructure(
                ctx,
                "pixel_tower",
                "item.backpackmod.pixel_tower",
                "message.backpackmod.pixel_tower_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.ENCHANTMENT_TABLE_USE, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildEnchantingTower
        );
    }

    private void buildEnchantingTower(StructureBuilder.Placer p) {
        BlockState deepslateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState deepslateTiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledDeepslate = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        BlockState gildedBlackstone = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceStairs = Blocks.SPRUCE_STAIRS.defaultBlockState();
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState purpleGlass = Blocks.STAINED_GLASS.purple().defaultBlockState();
        BlockState magentaGlass = Blocks.STAINED_GLASS.magenta().defaultBlockState();
        BlockState purpleCarpet = Blocks.CARPET.purple().defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState deepslateWall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
        BlockState deepslateSlab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState hangingSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState darkOakDoor = Blocks.DARK_OAK_DOOR.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. Clear air space and lay solid foundation
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int y = 0; y <= 22; y++) p.set(x, y, z, air);
                if (isInsideTowerFootprint(x, z)) {
                    for (int fy = -3; fy <= -1; fy++) p.set(x, fy, z, deepslateBricks);
                    boolean edge = isTowerWall(x, z);
                    p.set(x, -1, z, edge ? deepslateBricks : ((x + z) % 2 == 0 ? stoneBricks : sprucePlanks));
                }
            }
        }

        // Front stone entrance landing & exterior arcane buttresses
        for (int x = -2; x <= 2; x++) p.set(x, -1, -6, stoneBricks);
        int[][] buttresses = { { -6, 0 }, { 6, 0 }, { 0, 6 } };
        for (int[] b : buttresses) {
            for (int y = 0; y <= 11; y++) {
                p.set(b[0], y, b[1], (y == 0 || y == 6 || y == 11) ? gildedBlackstone : deepslateWall);
            }
            p.set(b[0], 12, b[1], soulLantern);
        }

        // 2. Tower Outer Walls (Y = 0 to 13) with Amethyst Pillars & Lancet Stained Glass Windows
        for (int y = 0; y <= 13; y++) {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    if (!isTowerWall(x, z)) continue;

                    boolean isCornerPillar = (Math.abs(x) == 4 && Math.abs(z) == 4);
                    boolean isWindow = (y == 2 || y == 3 || y == 4 || y == 8 || y == 9 || y == 10)
                            && ((Math.abs(x) == 5 && Math.abs(z) <= 1) || (Math.abs(z) == 5 && Math.abs(x) <= 1 && z > 0));

                    BlockState mat;
                    if (isWindow) {
                        mat = (y == 3 || y == 9) ? magentaGlass : purpleGlass;
                    } else if (isCornerPillar) {
                        mat = (y % 4 == 0) ? amethyst : chiseledDeepslate;
                    } else if (y == 0 || y == 6 || y == 13) {
                        mat = deepslateTiles;
                    } else {
                        mat = stoneBricks;
                    }
                    p.set(x, y, z, mat);
                }
            }
        }

        // Front Entrance Double Door & Gilded Archway
        p.set(-1, 0, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(-1, 1, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(0, 0, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
        p.set(0, 1, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
        p.set(-1, 2, -5, gildedBlackstone);
        p.set(0, 2, -5, gildedBlackstone);
        p.set(-2, 2, -6, soulLantern);
        p.set(1, 2, -6, soulLantern);

        // 3. Ground Floor Workshop Stations (Y = 0..5)
        p.set(-4, 0, -2, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(-4, 0, -1, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
        p.set(-4, 0, 0, Blocks.SMITHING_TABLE.defaultBlockState());
        p.set(-4, 0, 1, Blocks.STONECUTTER.defaultBlockState());
        p.set(-4, 0, 2, Blocks.GRINDSTONE.defaultBlockState());

        p.set(-2, 0, 4, Blocks.BLAST_FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-1, 0, 4, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(0, 0, 4, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(1, 0, 4, Blocks.SMOKER.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-2, 1, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(1, 1, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(0, 5, 0, hangingSoulLantern);

        // 4. Second Floor Slab (Y = 6) & Staircase
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (isInsideTowerFootprint(x, z) && !isTowerWall(x, z)) p.set(x, 6, z, sprucePlanks);
            }
        }
        for (int s = 0; s <= 5; s++) {
            int sz = -2 + s, sy = s;
            for (int fy = 0; fy < sy; fy++) p.set(4, fy, sz, sprucePlanks);
            p.set(4, sy, sz, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        for (int z = -2; z <= 2; z++) {
            p.set(4, 6, z, air);
            p.set(3, 7, z, spruceFence);
        }

        // 5. Level-30 Enchanting Sanctum (Y = 7..12)
        // Enchanting Table at exact center (0, 7, 0) with guaranteed unobstructed 1-block ring!
        p.set(0, 7, 0, Blocks.ENCHANTING_TABLE.defaultBlockState());
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                p.set(x, 6, z, amethyst); // glowing crystal floor ring under carpet-free enchanting gap!
            }
        }

        int[][] shelfCoords = {
                { -2, 2 }, { -1, 2 }, { 0, 2 }, { 1, 2 }, { 2, 2 },
                { -2, 1 }, { -2, 0 }, { -2, -1 }, { -2, -2 },
                { 2, 1 }, { 2, 0 }, { 2, -1 }, { 2, -2 },
                { -1, -2 }, { 1, -2 }
        };
        for (int[] sc : shelfCoords) {
            p.set(sc[0], 7, sc[1], Blocks.BOOKSHELF.defaultBlockState());
            p.set(sc[0], 8, sc[1], Blocks.BOOKSHELF.defaultBlockState());
        }

        // Sanctum utilities + arcane purple carpet runner
        p.set(0, 7, -3, purpleCarpet);
        p.set(0, 7, -4, purpleCarpet);
        p.set(-3, 7, -3, Blocks.ENDER_CHEST.defaultBlockState());
        p.set(-3, 7, 3, Blocks.BREWING_STAND.defaultBlockState());
        p.set(3, 7, -3, Blocks.LECTERN.defaultBlockState());
        p.set(0, 7, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(0, 12, 0, hangingSoulLantern);

        // 6. Roof Observatory Deck (Y = 13) & 2nd-to-Roof Staircase
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (isInsideTowerFootprint(x, z)) p.set(x, 13, z, deepslateTiles);
            }
        }
        for (int s = 0; s <= 5; s++) {
            int sz = -2 + s, sy = 7 + s;
            for (int fy = 7; fy < sy; fy++) p.set(-4, fy, sz, sprucePlanks);
            p.set(-4, sy, sz, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        for (int z = -2; z <= 2; z++) {
            p.set(-4, 13, z, air);
            p.set(-3, 14, z, spruceFence);
        }

        // Crenellated battlements & corner soul lanterns
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (!isTowerWall(x, z)) continue;
                boolean merlon = ((x + z) & 1) == 0;
                p.set(x, 14, z, merlon ? deepslateTiles : deepslateWall);
                if (Math.abs(x) == 4 && Math.abs(z) == 4) p.set(x, 15, z, soulLantern);
            }
        }

        // 7. Pointed Wizard Amethyst Spire Roof with Levitating Crystal Crown (Y = 14..22)
        int[][] spirePillars = { { -2, -2 }, { 2, -2 }, { -2, 2 }, { 2, 2 } };
        for (int[] sp : spirePillars) {
            p.set(sp[0], 14, sp[1], deepslateWall);
            p.set(sp[0], 15, sp[1], deepslateWall);
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) p.set(x, 16, z, deepslateTiles);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                p.set(x, 17, z, (x == 0 && z == 0) ? amethyst : deepslateTiles);
                p.set(x, 18, z, (x == 0 && z == 0) ? amethyst : deepslateSlab);
            }
        }
        p.set(0, 19, 0, gildedBlackstone);
        p.set(0, 21, 0, amethyst); // floating arcane crystal!
        p.set(0, 22, 0, soulLantern);
    }

    private static boolean isInsideTowerFootprint(int x, int z) {
        return Math.abs(x) <= 5 && Math.abs(z) <= 5 && (Math.abs(x) + Math.abs(z)) <= 8;
    }

    private static boolean isTowerWall(int x, int z) {
        if (!isInsideTowerFootprint(x, z)) return false;
        return Math.abs(x) == 5 || Math.abs(z) == 5 || (Math.abs(x) + Math.abs(z)) == 8;
    }
}
