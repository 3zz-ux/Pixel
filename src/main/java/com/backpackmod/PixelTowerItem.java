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
 * Pixel Enchanting Tower:
 * Instant 3-level Wizard & Enchanting Tower (13x21x13) featuring:
 * - Ground Floor: Crafting & Fast-Smelting Workshop (Furnaces, Blast Furnace, Smoker, Anvil, Smithing Table, Stonecutter, Grindstone, Barrels)
 * - Second Floor: Complete Level-30 Enchanting Sanctum (Enchanting Table + 15 properly spaced Bookshelves + Brewing Stand + Ender Chest)
 * - Roof Deck: Crenellated Observatory Terrace with Amethyst Spire & Soul Lanterns
 */
public class PixelTowerItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-6, 6, -3, 21, -6, 6);

    public PixelTowerItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 13, 24, 13)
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
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledDeepslate = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceStairs = Blocks.SPRUCE_STAIRS.defaultBlockState();
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState purpleGlass = Blocks.STAINED_GLASS.purple().defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState deepslateWall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
        BlockState deepslateSlab = Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState();
        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState hangingSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState darkOakDoor = Blocks.DARK_OAK_DOOR.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. Clear air space and lay solid foundation
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int y = 0; y <= 21; y++) {
                    p.set(x, y, z, air);
                }
                if (isInsideTowerFootprint(x, z)) {
                    for (int fy = -3; fy <= -1; fy++) {
                        p.set(x, fy, z, deepslateBricks);
                    }
                    boolean edge = isTowerWall(x, z);
                    p.set(x, -1, z, edge ? deepslateBricks : ((x + z) % 2 == 0 ? stoneBricks : sprucePlanks));
                }
            }
        }

        // Front stone entrance landing (Z = -6)
        for (int x = -2; x <= 2; x++) {
            p.set(x, -1, -6, stoneBricks);
        }

        // 2. Tower Outer Walls (Y = 0 to 13) with Amethyst Pillars & Purple Stained Glass Windows
        for (int y = 0; y <= 13; y++) {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    if (!isTowerWall(x, z)) continue;

                    boolean isCornerPillar = (Math.abs(x) == 4 && Math.abs(z) == 4);
                    boolean isWindow = (y == 2 || y == 3 || y == 8 || y == 9)
                            && ((Math.abs(x) == 5 && Math.abs(z) <= 1) || (Math.abs(z) == 5 && Math.abs(x) <= 1 && z > 0));

                    BlockState mat;
                    if (isWindow) {
                        mat = purpleGlass;
                    } else if (isCornerPillar) {
                        mat = (y % 4 == 0) ? amethyst : chiseledDeepslate;
                    } else if (y == 0 || y == 6 || y == 13) {
                        mat = deepslateBricks;
                    } else {
                        mat = stoneBricks;
                    }
                    p.set(x, y, z, mat);
                }
            }
        }

        // Front Entrance Double Door at Z = -5, X = -1..0, Y = 0..1
        p.set(-1, 0, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(-1, 1, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(0, 0, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
        p.set(0, 1, -5, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
        p.set(-2, 2, -6, soulLantern);
        p.set(1, 2, -6, soulLantern);

        // 3. Ground Floor Workshop Stations (Y = 0..5)
        // West utility wall (X = -4)
        p.set(-4, 0, -2, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(-4, 0, -1, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
        p.set(-4, 0, 0, Blocks.SMITHING_TABLE.defaultBlockState());
        p.set(-4, 0, 1, Blocks.STONECUTTER.defaultBlockState());
        p.set(-4, 0, 2, Blocks.GRINDSTONE.defaultBlockState());

        // Rear smelting bay (Z = 4) — benefits from the mod's fast smelting!
        p.set(-2, 0, 4, Blocks.BLAST_FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-1, 0, 4, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(0, 0, 4, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(1, 0, 4, Blocks.SMOKER.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-2, 1, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(1, 1, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));

        // Ground floor hanging lantern
        p.set(0, 5, 0, hangingSoulLantern);

        // 4. Second Floor Slab (Y = 6) — Enchanting Sanctum
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (isInsideTowerFootprint(x, z) && !isTowerWall(x, z)) {
                    p.set(x, 6, z, sprucePlanks);
                }
            }
        }

        // Ground-to-2nd Floor Staircase along East wall (X = 4, Z = -2..3, ascending South)
        for (int s = 0; s <= 5; s++) {
            int sz = -2 + s;
            int sy = s;
            for (int fy = 0; fy < sy; fy++) {
                p.set(4, fy, sz, sprucePlanks);
            }
            p.set(4, sy, sz, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        // Open headroom above 1st->2nd staircase in Y = 6 floor
        for (int z = -2; z <= 2; z++) {
            p.set(4, 6, z, air);
        }
        // Protective railing beside 2nd floor stairwell
        for (int z = -2; z <= 2; z++) {
            p.set(3, 7, z, spruceFence);
        }

        // 5. Level-30 Enchanting Sanctum (Y = 7..12)
        // Enchanting Table at exact center (0, 7, 0) with guaranteed 1-block air ring around it!
        p.set(0, 7, 0, Blocks.ENCHANTING_TABLE.defaultBlockState());

        // Exact 15 Bookshelves at radius 2 (South, West, East, and back corners — leaving North open to walk in!)
        int[][] shelfCoords = {
                // Back (South, Z = 2): 5 shelves
                { -2, 2 }, { -1, 2 }, { 0, 2 }, { 1, 2 }, { 2, 2 },
                // West (X = -2): 4 shelves
                { -2, 1 }, { -2, 0 }, { -2, -1 }, { -2, -2 },
                // East (X = 2): 4 shelves
                { 2, 1 }, { 2, 0 }, { 2, -1 }, { 2, -2 },
                // Front flanks (Z = -2, leaving X = 0 open as entry): 2 shelves
                { -1, -2 }, { 1, -2 }
        };
        for (int[] sc : shelfCoords) {
            p.set(sc[0], 7, sc[1], Blocks.BOOKSHELF.defaultBlockState());
            p.set(sc[0], 8, sc[1], Blocks.BOOKSHELF.defaultBlockState());
        }

        // Extra sanctum utilities: Brewing Stand, Ender Chest, Lapis Barrel
        p.set(-3, 7, -3, Blocks.ENDER_CHEST.defaultBlockState());
        p.set(-3, 7, 3, Blocks.BREWING_STAND.defaultBlockState());
        p.set(0, 7, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(0, 12, 0, hangingSoulLantern);

        // 6. Roof Observatory Deck (Y = 13) & 2nd-to-Roof Staircase along West wall (X = -4, Z = -2..3)
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (isInsideTowerFootprint(x, z)) {
                    p.set(x, 13, z, deepslateBricks);
                }
            }
        }
        for (int s = 0; s <= 5; s++) {
            int sz = -2 + s;
            int sy = 7 + s;
            for (int fy = 7; fy < sy; fy++) {
                p.set(-4, fy, sz, sprucePlanks);
            }
            p.set(-4, sy, sz, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        for (int z = -2; z <= 2; z++) {
            p.set(-4, 13, z, air);
            p.set(-3, 14, z, spruceFence);
        }

        // Crenellated battlements & corner lanterns (Y = 14..15)
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (!isTowerWall(x, z)) continue;
                boolean merlon = ((x + z) & 1) == 0;
                p.set(x, 14, z, merlon ? deepslateBricks : deepslateWall);
                if (Math.abs(x) == 4 && Math.abs(z) == 4) {
                    p.set(x, 15, z, soulLantern);
                }
            }
        }

        // 7. Pointed Wizard Amethyst Spire Roof Floating on 4 Corner Arches (Y = 14..20)
        int[][] spirePillars = { { -2, -2 }, { 2, -2 }, { -2, 2 }, { 2, 2 } };
        for (int[] sp : spirePillars) {
            p.set(sp[0], 14, sp[1], deepslateWall);
            p.set(sp[0], 15, sp[1], deepslateWall);
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                p.set(x, 16, z, deepslateBricks);
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                p.set(x, 17, z, (x == 0 && z == 0) ? amethyst : deepslateBricks);
                p.set(x, 18, z, (x == 0 && z == 0) ? amethyst : deepslateSlab);
            }
        }
        p.set(0, 19, 0, amethyst);
        p.set(0, 20, 0, soulLantern);
    }

    private static boolean isInsideTowerFootprint(int x, int z) {
        return Math.abs(x) <= 5 && Math.abs(z) <= 5 && (Math.abs(x) + Math.abs(z)) <= 8;
    }

    private static boolean isTowerWall(int x, int z) {
        if (!isInsideTowerFootprint(x, z)) return false;
        return Math.abs(x) == 5 || Math.abs(z) == 5 || (Math.abs(x) + Math.abs(z)) == 8;
    }
}
