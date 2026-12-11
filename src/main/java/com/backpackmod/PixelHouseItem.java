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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Pixel House Item (Upgraded):
 * Fully-furnished 3-story Alpine Luxury Manor with deepslate-tile pitched roof, brick fireplace
 * & smoking campfire chimney, spruce shutters, front flower garden, kitchen/workshop,
 * furnished master suite with beds & library, and penthouse skylight study.
 */
public class PixelHouseItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-13, 13, -5, 25, -8, 18);

    public PixelHouseItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 27, 31, 27)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.house_features")
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_rotate")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_confirm_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return StructureBuilder.placeStructure(
                ctx,
                "pixel_house",
                "item.backpackmod.pixel_house",
                "message.backpackmod.pixel_house_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildLuxuryManor
        );
    }

    private void buildLuxuryManor(StructureBuilder.Placer p) {
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState cobblestone = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState();
        BlockState stoneSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState();
        BlockState stoneWall = Blocks.STONE_BRICK_WALL.defaultBlockState();
        BlockState bricks = Blocks.BRICKS.defaultBlockState();
        BlockState brickWall = Blocks.BRICK_WALL.defaultBlockState();
        BlockState oakPlanks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState strippedDarkLog = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        BlockState oakStairs = Blocks.OAK_STAIRS.defaultBlockState();
        BlockState spruceStairs = Blocks.SPRUCE_STAIRS.defaultBlockState();
        BlockState spruceSlab = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState deepslateTileStairs = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
        BlockState deepslateTileSlab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState spruceTrapdoor = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirtPath = Blocks.DIRT_PATH.defaultBlockState();
        BlockState darkOakDoor = Blocks.DARK_OAK_DOOR.defaultBlockState();
        BlockState potFern = Blocks.POTTED_FERN.defaultBlockState();
        BlockState potFlower = Blocks.POTTED_CORNFLOWER.defaultBlockState();
        BlockState smoothStone = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState redCarpet = Blocks.CARPET.red().defaultBlockState();
        BlockState yellowCarpet = Blocks.CARPET.yellow().defaultBlockState();
        BlockState azalea = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();

        BlockState glassPaneX = Blocks.GLASS_PANE.defaultBlockState()
                .setValue(CrossCollisionBlock.EAST, true)
                .setValue(CrossCollisionBlock.WEST, true);
        BlockState glassPaneZ = Blocks.GLASS_PANE.defaultBlockState()
                .setValue(CrossCollisionBlock.NORTH, true)
                .setValue(CrossCollisionBlock.SOUTH, true);
        BlockState blueGlassX = Blocks.STAINED_GLASS_PANE.lightBlue().defaultBlockState()
                .setValue(CrossCollisionBlock.EAST, true)
                .setValue(CrossCollisionBlock.WEST, true);

        int minX = -13, maxX = 13;
        int minZ = -8, maxZ = 18;

        // 1. Deep solid stone foundation & clear space above
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = 0; y <= 25; y++) {
                    p.set(x, y, z, air);
                }
                for (int fy = -5; fy <= -2; fy++) {
                    p.set(x, fy, z, ((x + z) % 2 == 0) ? stoneBricks : cobblestone);
                }
                if (z >= 0 && z <= maxZ) {
                    p.set(x, -1, z, stoneBricks);
                } else {
                    p.set(x, -1, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }

        // Front approach path with stone curbs, hedges & flowers
        for (int z = -8; z <= -4; z++) {
            for (int x = -2; x <= 2; x++) {
                p.set(x, -1, z, (Math.abs(x) == 2) ? smoothStone : dirtPath);
            }
            if (z == -7 || z == -5) {
                p.set(-3, 0, z, azalea);
                p.set(3, 0, z, azalea);
            }
        }
        p.set(-4, 0, -6, stoneWall);
        p.set(-4, 1, -6, lantern);
        p.set(4, 0, -6, stoneWall);
        p.set(4, 1, -6, lantern);
        p.set(-6, 0, -5, Blocks.CORNFLOWER.defaultBlockState());
        p.set(-5, 0, -4, Blocks.SUNFLOWER.defaultBlockState());
        p.set(6, 0, -5, Blocks.CORNFLOWER.defaultBlockState());
        p.set(5, 0, -4, Blocks.SUNFLOWER.defaultBlockState());

        // 2. Raised stone & spruce terrace plinth (Y = 0 to 2, X = -12..12, Z = 0..18)
        for (int x = -12; x <= 12; x++) {
            for (int z = 0; z <= 18; z++) {
                p.set(x, 0, z, stoneBricks);
                p.set(x, 1, z, ((x + z) % 2 == 0) ? cobblestone : stoneBricks);
                boolean isEdge = (Math.abs(x) == 12 || z == 0 || z == 18);
                p.set(x, 2, z, isEdge ? smoothStone : sprucePlanks);
            }
        }

        // Terrace balustrade
        for (int x = -11; x <= -3; x++) p.set(x, 3, 0, spruceFence);
        for (int x = 3; x <= 11; x++) p.set(x, 3, 0, spruceFence);
        for (int x = -11; x <= 11; x++) p.set(x, 3, 18, spruceFence);
        for (int z = 1; z <= 17; z++) {
            p.set(-12, 3, z, spruceFence);
            p.set(12, 3, z, spruceFence);
        }

        int[][] terracePosts = { { -12, 0 }, { 12, 0 }, { -12, 18 }, { 12, 18 }, { -6, 0 }, { 6, 0 } };
        for (int[] tp : terracePosts) {
            p.set(tp[0], 3, tp[1], chiseledStone);
            p.set(tp[0], 4, tp[1], lantern);
        }

        // 3. Grand central entrance staircase
        for (int step = 0; step <= 2; step++) {
            int z = -3 + step;
            int y = step;
            for (int x = -2; x <= 2; x++) {
                for (int fy = 0; fy < y; fy++) p.set(x, fy, z, stoneBricks);
                p.set(x, y, z, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
            p.set(-3, y, z, stoneBricks);
            p.set(-3, y + 1, z, stoneWall);
            p.set(3, y, z, stoneBricks);
            p.set(3, y + 1, z, stoneWall);
        }
        p.set(-3, 3, 0, chiseledStone);
        p.set(-3, 4, 0, lantern);
        p.set(3, 3, 0, chiseledStone);
        p.set(3, 4, 0, lantern);

        // 4. First floor exterior walls (Y = 3 to 7, X = -9..9, Z = 4..16)
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean isCorner = (Math.abs(x) == 9 && (z == 4 || z == 10 || z == 16)) || (Math.abs(x) == 3 && z == 4);
                boolean isWall = (Math.abs(x) == 9 || z == 4 || z == 16);
                if (isWall) {
                    for (int y = 3; y <= 7; y++) {
                        BlockState mat;
                        if (y == 3) mat = stoneBricks;
                        else if (isCorner) mat = strippedDarkLog;
                        else mat = oakPlanks;
                        p.set(x, y, z, mat);
                    }
                }
            }
        }

        // Grand entrance portico (Dark Oak door at X = 0, Z = 4)
        p.set(0, 3, 4, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 4, 4, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));

        for (int pz = 2; pz <= 3; pz++) {
            for (int px = -1; px <= 1; px++) {
                p.set(px, 3, pz, air);
                p.set(px, 4, pz, air);
            }
        }
        p.set(-2, 3, 3, chiseledStone);
        p.set(-2, 4, 3, strippedDarkLog);
        p.set(-2, 5, 3, strippedDarkLog);
        p.set(-2, 6, 3, lantern);

        p.set(2, 3, 3, chiseledStone);
        p.set(2, 4, 3, strippedDarkLog);
        p.set(2, 5, 3, strippedDarkLog);
        p.set(2, 6, 3, lantern);

        p.set(-1, 5, 3, spruceStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
        p.set(0, 5, 3, sprucePlanks);
        p.set(1, 5, 3, spruceStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        p.set(-1, 6, 3, deepslateTileStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 6, 3, sprucePlanks);
        p.set(1, 6, 3, deepslateTileStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 7, 3, deepslateTileSlab);

        p.set(-2, 3, 2, potFlower);
        p.set(2, 3, 2, potFlower);
        p.set(-2, 4, 2, spruceFence);
        p.set(2, 4, 2, spruceFence);
        p.set(-2, 5, 2, spruceFence);
        p.set(2, 5, 2, spruceFence);

        p.set(-1, 5, 2, deepslateTileStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 5, 2, deepslateTileSlab);
        p.set(1, 5, 2, deepslateTileStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 6, 2, deepslateTileSlab);

        // Front facade windows with flower boxes & spruce shutters
        BlockState shutterNorth = spruceTrapdoor.setValue(TrapDoorBlock.FACING, Direction.NORTH).setValue(TrapDoorBlock.OPEN, true);
        int[] winX = { -6, -5, 5, 6 };
        for (int wx : winX) {
            p.set(wx, 4, 4, glassPaneX);
            p.set(wx, 5, 4, glassPaneX);
            p.set(wx, 3, 3, (wx % 2 == 0) ? potFlower : potFern);
        }
        for (int sx : new int[] { -7, -4, 4, 7 }) {
            p.set(sx, 4, 3, shutterNorth);
            p.set(sx, 5, 3, shutterNorth);
        }

        // Side windows
        int[] sideWinZ = { 7, 8, 12, 13 };
        for (int wz : sideWinZ) {
            p.set(-9, 4, wz, glassPaneZ);
            p.set(-9, 5, wz, glassPaneZ);
            p.set(9, 4, wz, glassPaneZ);
            p.set(9, 5, wz, glassPaneZ);
        }

        // Side timber verandas
        for (int z = 5; z <= 15; z += 3) {
            p.set(-11, 3, z, strippedDarkLog);
            p.set(-11, 4, z, strippedDarkLog);
            p.set(-11, 5, z, strippedDarkLog);
            p.set(11, 3, z, strippedDarkLog);
            p.set(11, 4, z, strippedDarkLog);
            p.set(11, 5, z, strippedDarkLog);
        }
        for (int z = 4; z <= 16; z++) {
            for (int sx = -11; sx <= -10; sx++) p.set(sx, 6, z, spruceSlab);
            for (int sx = 10; sx <= 11; sx++) p.set(sx, 6, z, spruceSlab);
        }

        // 5. GROUND FLOOR INTERIOR (Fully Furnished Living Lounge + Brick Fireplace + Kitchen/Workshop!)
        for (int x = -8; x <= 8; x++) {
            for (int z = 5; z <= 15; z++) {
                boolean border = (Math.abs(x) == 8 || z == 5 || z == 15);
                p.set(x, 2, z, border ? sprucePlanks : oakPlanks);
            }
        }

        // Living room red & gold centerpiece rug (X = -3..2, Z = 7..12)
        for (int x = -3; x <= 2; x++) {
            for (int z = 7; z <= 12; z++) {
                boolean rim = (x == -3 || x == 2 || z == 7 || z == 12);
                p.set(x, 3, z, rim ? yellowCarpet : redCarpet);
            }
        }

        // Cozy seating sofa facing fireplace
        p.set(-2, 3, 9, spruceStairs.setValue(StairBlock.FACING, Direction.EAST));
        p.set(-2, 3, 10, spruceStairs.setValue(StairBlock.FACING, Direction.EAST));
        p.set(-2, 3, 11, spruceStairs.setValue(StairBlock.FACING, Direction.EAST));
        p.set(0, 3, 10, oakPlanks); // coffee table
        p.set(0, 4, 10, lantern);

        // Brick Fireplace on West wall (X = -8, Z = 10) with chimney rising all the way past the roof!
        p.set(-8, 3, 9, bricks);
        p.set(-8, 3, 11, bricks);
        p.set(-8, 3, 10, Blocks.CAMPFIRE.defaultBlockState());
        p.set(-8, 4, 9, bricks);
        p.set(-8, 4, 11, bricks);
        p.set(-8, 4, 10, Blocks.IRON_BARS.defaultBlockState());
        for (int cy = 5; cy <= 23; cy++) {
            p.set(-8, cy, 10, bricks);
        }
        p.set(-8, 24, 10, Blocks.CAMPFIRE.defaultBlockState()); // smoking chimney cap!
        p.set(-8, 24, 9, brickWall);
        p.set(-8, 24, 11, brickWall);

        // Rear Kitchen & Crafting Workshop (Z = 15, X = -6..4)
        p.set(-6, 3, 15, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(-5, 3, 15, Blocks.BLAST_FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-4, 3, 15, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-3, 3, 15, Blocks.SMOKER.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-2, 3, 15, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.NORTH));
        p.set(-1, 3, 15, Blocks.SMITHING_TABLE.defaultBlockState());
        p.set(1, 3, 15, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(2, 3, 15, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(3, 3, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(4, 3, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        // Overhead kitchen cabinets
        for (int cx = -6; cx <= -1; cx++) {
            p.set(cx, 5, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        }

        // Ground floor chandeliers
        p.set(0, 7, 7, hangingLantern);
        p.set(0, 7, 13, hangingLantern);
        p.set(-4, 7, 10, hangingLantern);
        p.set(4, 7, 10, hangingLantern);

        // Second floor slab (Y = 8)
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                if (x == -8 && z == 10) continue; // preserve brick chimney flue
                p.set(x, 8, z, oakPlanks);
            }
        }

        // Ground to 2nd floor staircase (X = 7..8, Z = 8..13)
        for (int s = 0; s <= 5; s++) {
            int sz = 8 + s;
            int sy = 3 + s;
            for (int sx = 7; sx <= 8; sx++) {
                for (int fy = 3; fy < sy; fy++) p.set(sx, fy, sz, sprucePlanks);
                p.set(sx, sy, sz, oakStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
        }
        for (int x = 7; x <= 8; x++) {
            for (int z = 8; z <= 12; z++) p.set(x, 8, z, air);
        }
        for (int bz = 8; bz <= 13; bz++) p.set(6, 9, bz, spruceFence);
        p.set(6, 9, 7, spruceFence);
        p.set(7, 9, 7, spruceFence);
        p.set(8, 9, 7, spruceFence);

        // 6. SECOND FLOOR EXTERIOR WALLS & FURNISHED MASTER SUITE (Y = 9 to 13)
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean isCorner = (Math.abs(x) == 9 && (z == 4 || z == 10 || z == 16));
                boolean isWall = (Math.abs(x) == 9 || z == 4 || z == 16);
                if (isWall) {
                    for (int y = 9; y <= 13; y++) {
                        p.set(x, y, z, isCorner ? strippedDarkLog : oakPlanks);
                    }
                }
            }
        }

        // Second floor front balcony doorway & terrace over portico
        p.set(0, 9, 4, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 10, 4, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int bx = -2; bx <= 2; bx++) {
            p.set(bx, 8, 2, sprucePlanks);
            p.set(bx, 8, 3, sprucePlanks);
            p.set(bx, 9, 2, spruceFence);
        }
        p.set(-2, 9, 3, spruceFence);
        p.set(2, 9, 3, spruceFence);
        p.set(-2, 10, 2, lantern);
        p.set(2, 10, 2, lantern);

        for (int wx : new int[] { -5, 5 }) {
            p.set(wx, 10, 4, glassPaneX);
            p.set(wx, 11, 4, glassPaneX);
            p.set(wx, 9, 3, potFlower);
        }

        // Master Bedroom Furniture (Z = 14..15, X = -1..3)
        BlockState redBed = Blocks.BED.red().defaultBlockState();
        p.set(0, 9, 15, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
        p.set(0, 9, 14, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));
        p.set(1, 9, 15, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
        p.set(1, 9, 14, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));
        p.set(-1, 9, 15, sprucePlanks);
        p.set(-1, 10, 15, lantern);
        p.set(2, 9, 15, sprucePlanks);
        p.set(2, 10, 15, potFlower);

        // Library wall & study desk on 2nd floor
        for (int lx = -7; lx <= -3; lx++) {
            p.set(lx, 9, 15, Blocks.BOOKSHELF.defaultBlockState());
            p.set(lx, 10, 15, Blocks.BOOKSHELF.defaultBlockState());
        }
        p.set(4, 9, 15, Blocks.ENDER_CHEST.defaultBlockState());
        p.set(5, 9, 15, Blocks.LECTERN.defaultBlockState());
        for (int rx = -1; rx <= 2; rx++) {
            for (int rz = 11; rz <= 13; rz++) {
                p.set(rx, 9, rz, (rx == -1 || rx == 2) ? yellowCarpet : redCarpet);
            }
        }
        p.set(0, 12, 10, hangingLantern);

        // 7. CONTRASTING DEEPSLATE-TILE ALPINE PITCHED ROOF WITH OVERHANGING EAVES (Y = 13 to 22)
        for (int z = 3; z <= 17; z++) {
            boolean isEaveEdge = (z == 3 || z == 17);
            BlockState trimStair = isEaveEdge ? stoneStairs : deepslateTileStairs;

            for (int step = 0; step <= 8; step++) {
                int rx = 9 - step;
                int ry = 13 + step;
                if (rx == 8 && z == 10) {
                    // leave brick chimney protruding through west roof slope
                    p.set(rx, ry, z, trimStair.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
                    continue;
                }
                p.set(-rx, ry, z, trimStair.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
                p.set(rx, ry, z, trimStair.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
                if (step >= 1 && z >= 4 && z <= 16) {
                    p.set(-rx, ry - 1, z, sprucePlanks);
                    p.set(rx, ry - 1, z, sprucePlanks);
                }
            }
            p.set(0, 21, z, sprucePlanks);
            p.set(0, 22, z, isEaveEdge ? stoneSlab : deepslateTileSlab);
        }

        // Front and rear gable walls with stained-glass accent windows
        for (int gz : new int[] { 4, 16 }) {
            for (int gx = -8; gx <= 8; gx++) {
                int maxGy = 21 - Math.abs(gx);
                for (int gy = 13; gy <= maxGy; gy++) {
                    p.set(gx, gy, gz, (Math.abs(gx) == 4) ? strippedDarkLog : oakPlanks);
                }
            }
        }
        for (int gx = -1; gx <= 1; gx++) {
            p.set(gx, 16, 4, blueGlassX);
            p.set(gx, 17, 4, blueGlassX);
            p.set(gx, 16, 16, blueGlassX);
            p.set(gx, 17, 16, blueGlassX);
        }
        p.set(0, 15, 3, potFlower);
        p.set(0, 20, 3, hangingLantern);

        // 8. Third floor penthouse study (Y = 13 to 20)
        for (int x = -8; x <= 8; x++) {
            for (int z = 5; z <= 15; z++) {
                if (x == -8 && z == 10) continue;
                p.set(x, 13, z, oakPlanks);
            }
        }
        for (int x = -5; x <= 5; x++) {
            for (int z = 5; z <= 15; z++) {
                int maxH = 20 - Math.abs(x);
                for (int y = 14; y <= maxH; y++) p.set(x, y, z, air);
            }
        }
        // Attic bookshelves, study table & lanterns
        for (int az = 7; az <= 13; az += 2) {
            p.set(4, 14, az, Blocks.BOOKSHELF.defaultBlockState());
            p.set(4, 15, az, Blocks.BOOKSHELF.defaultBlockState());
        }
        p.set(0, 14, 10, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(0, 15, 10, lantern);
        p.set(0, 19, 7, hangingLantern);
        p.set(0, 19, 10, hangingLantern);
        p.set(0, 19, 13, hangingLantern);

        // 9. 2nd to 3rd floor staircase (X = -5..-4)
        for (int sx = -5; sx <= -4; sx++) {
            for (int z = 6; z <= 14; z++) {
                for (int y = 9; y <= 12; y++) p.set(sx, y, z, air);
            }
        }
        int[][] steps3rd = { { 8, 9 }, { 9, 10 }, { 10, 11 }, { 11, 12 }, { 12, 13 } };
        for (int[] st : steps3rd) {
            int sz = st[0], sy = st[1];
            for (int sx = -5; sx <= -4; sx++) {
                for (int fy = 8; fy < sy; fy++) p.set(sx, fy, sz, sprucePlanks);
                p.set(sx, sy, sz, oakStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
        }
        for (int sx = -5; sx <= -4; sx++) {
            for (int z = 8; z <= 11; z++) p.set(sx, 13, z, air);
            for (int z = 8; z <= 14; z++) {
                int maxH = 20 - Math.abs(sx);
                for (int y = 14; y <= Math.min(17, maxH); y++) p.set(sx, y, z, air);
            }
        }
        for (int bz = 8; bz <= 12; bz++) p.set(-3, 14, bz, spruceFence);
        p.set(-3, 14, 7, spruceFence);
        p.set(-4, 14, 7, spruceFence);
        p.set(-5, 14, 7, spruceFence);
    }
}
