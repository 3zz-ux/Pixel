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
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Pixel House Item (Wave 4 Overhaul):
 * Cohesive all-Spruce 3-story Alpine Luxury Manor + Attached Medium Rear Storage Hall:
 * - 100% unified Spruce wood palette (planks, stripped logs, stairs, slabs, fences, trapdoors, doors)
 * - Floor 1: Grand living lounge with L-sofa, brick fireplace & smoking chimney, dining table, full kitchen/workshop
 * - Floor 2: Ornate 4-Poster Spruce Canopy Master Bed, wardrobes, front viewing balcony (clean, no rear bookshelves)
 * - Floor 3: Guaranteed Level-30 Enchanting Library (Enchanting Table + 30 Bookshelves with clear air ring, Brewing, Anvil, Lectern)
 * - Attached Rear Storage Annex: Direct rear doorway into a 20-Double-Chest (40 chests) illuminated vault wing!
 */
public class PixelHouseItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-13, 13, -5, 25, -8, 28);

    public PixelHouseItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 27, 31, 37)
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
        // Unified Stone & Roofing Materials
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState cobblestone = Blocks.COBBLESTONE.defaultBlockState();
        BlockState smoothStone = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState stoneStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState();
        BlockState stoneSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState();
        BlockState stoneWall = Blocks.STONE_BRICK_WALL.defaultBlockState();
        BlockState bricks = Blocks.BRICKS.defaultBlockState();
        BlockState brickWall = Blocks.BRICK_WALL.defaultBlockState();
        BlockState deepslateTileStairs = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
        BlockState deepslateTileSlab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();

        // 100% Unified SPRUCE Wood Family (zero mixed wood colors!)
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState strippedSpruceLog = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState spruceStairs = Blocks.SPRUCE_STAIRS.defaultBlockState();
        BlockState spruceSlab = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState spruceTopSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState spruceTrapdoor = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
        BlockState spruceDoor = Blocks.SPRUCE_DOOR.defaultBlockState();

        // Lighting, Decor & Glass
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState soulHangingLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState ochreFroglight = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirtPath = Blocks.DIRT_PATH.defaultBlockState();
        BlockState potFern = Blocks.POTTED_FERN.defaultBlockState();
        BlockState potFlower = Blocks.POTTED_CORNFLOWER.defaultBlockState();
        BlockState redCarpet = Blocks.CARPET.red().defaultBlockState();
        BlockState yellowCarpet = Blocks.CARPET.yellow().defaultBlockState();
        BlockState redWool = Blocks.WOOL.red().defaultBlockState();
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
        BlockState purpleGlassX = Blocks.STAINED_GLASS_PANE.purple().defaultBlockState()
                .setValue(CrossCollisionBlock.EAST, true)
                .setValue(CrossCollisionBlock.WEST, true);

        int minX = -13, maxX = 13;
        int minZ = -8, maxZ = 28;

        // 1. Deep solid stone foundation & clear space above (Manor + Rear Storage Annex)
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean insideFootprint = (z >= 0 && z <= 18) || (z > 18 && z <= 27 && Math.abs(x) <= 7);
                for (int y = 0; y <= 25; y++) {
                    if (z <= 18 || Math.abs(x) <= 8) {
                        p.set(x, y, z, air);
                    }
                }
                if (z <= 18 || Math.abs(x) <= 8) {
                    for (int fy = -5; fy <= -2; fy++) {
                        p.set(x, fy, z, ((x + z) % 2 == 0) ? stoneBricks : cobblestone);
                    }
                    p.set(x, -1, z, insideFootprint ? stoneBricks : Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }

        // Front approach path with stone curbs, hedges, lantern posts & flower beds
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
                boolean isEdge = (Math.abs(x) == 12 || z == 0 || (z == 18 && Math.abs(x) > 6));
                p.set(x, 2, z, isEdge ? smoothStone : sprucePlanks);
            }
        }

        // Terrace balustrade (open across the middle-rear where Rear Storage Annex connects!)
        for (int x = -11; x <= -3; x++) p.set(x, 3, 0, spruceFence);
        for (int x = 3; x <= 11; x++) p.set(x, 3, 0, spruceFence);
        for (int x = -11; x <= -7; x++) p.set(x, 3, 18, spruceFence);
        for (int x = 7; x <= 11; x++) p.set(x, 3, 18, spruceFence);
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

        // 4. First floor exterior walls (Y = 3 to 7, X = -9..9, Z = 4..16) — Unified Spruce + Stone Plinth!
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean isCorner = (Math.abs(x) == 9 && (z == 4 || z == 10 || z == 16)) || (Math.abs(x) == 3 && z == 4);
                boolean isWall = (Math.abs(x) == 9 || z == 4 || z == 16);
                if (isWall) {
                    for (int y = 3; y <= 7; y++) {
                        BlockState mat;
                        if (y == 3) mat = stoneBricks;
                        else if (isCorner) mat = strippedSpruceLog;
                        else mat = sprucePlanks;
                        p.set(x, y, z, mat);
                    }
                }
            }
        }

        // Grand entrance portico (Spruce door at X = 0, Z = 4 with warm glass sidelights!)
        p.set(0, 3, 4, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 4, 4, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        p.set(-1, 4, 4, glassPaneX);
        p.set(1, 4, 4, glassPaneX);
        p.set(0, 5, 4, chiseledStone);

        for (int pz = 2; pz <= 3; pz++) {
            for (int px = -1; px <= 1; px++) {
                p.set(px, 3, pz, air);
                p.set(px, 4, pz, air);
            }
        }
        p.set(-2, 3, 3, chiseledStone);
        p.set(-2, 4, 3, strippedSpruceLog);
        p.set(-2, 5, 3, strippedSpruceLog);
        p.set(-2, 6, 3, lantern);

        p.set(2, 3, 3, chiseledStone);
        p.set(2, 4, 3, strippedSpruceLog);
        p.set(2, 5, 3, strippedSpruceLog);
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

        // Side timber verandas (all Stripped Spruce + Spruce Slabs)
        for (int z = 5; z <= 15; z += 3) {
            p.set(-11, 3, z, strippedSpruceLog);
            p.set(-11, 4, z, strippedSpruceLog);
            p.set(-11, 5, z, strippedSpruceLog);
            p.set(11, 3, z, strippedSpruceLog);
            p.set(11, 4, z, strippedSpruceLog);
            p.set(11, 5, z, strippedSpruceLog);
        }
        for (int z = 4; z <= 16; z++) {
            for (int sx = -11; sx <= -10; sx++) p.set(sx, 6, z, spruceSlab);
            for (int sx = 10; sx <= 11; sx++) p.set(sx, 6, z, spruceSlab);
        }

        // 5. GROUND FLOOR INTERIOR (Upgraded Living Lounge + Fireplace + Dining Nook + Kitchen/Workshop + Rear Storage Doorway!)
        for (int x = -8; x <= 8; x++) {
            for (int z = 5; z <= 15; z++) {
                boolean border = (Math.abs(x) == 8 || z == 5 || z == 15);
                p.set(x, 2, z, border ? strippedSpruceLog : sprucePlanks);
            }
        }
        // Subtle exposed spruce ceiling rafters at Y = 7 along Z = 8 and Z = 12
        for (int x = -8; x <= 8; x++) {
            if (x != -8) { // leave fireplace flue
                p.set(x, 7, 8, spruceTopSlab);
                p.set(x, 7, 12, spruceTopSlab);
            }
        }

        // Living room red & gold centerpiece rug (X = -6..-2, Z = 8..12)
        for (int x = -6; x <= -2; x++) {
            for (int z = 8; z <= 12; z++) {
                boolean rim = (x == -6 || x == -2 || z == 8 || z == 12);
                p.set(x, 3, z, rim ? yellowCarpet : redCarpet);
            }
        }

        // Brick & Stone Hearth Fireplace on West wall (X = -8, Z = 9..11) with smoking chimney!
        p.set(-8, 3, 9, bricks);
        p.set(-8, 3, 11, bricks);
        p.set(-8, 3, 10, Blocks.CAMPFIRE.defaultBlockState());
        p.set(-8, 4, 9, bricks);
        p.set(-8, 4, 11, bricks);
        p.set(-8, 4, 10, Blocks.IRON_BARS.defaultBlockState());
        // Fireplace mantel shelf + warm decorations
        p.set(-7, 5, 9, spruceTopSlab);
        p.set(-7, 5, 10, spruceTopSlab);
        p.set(-7, 5, 11, spruceTopSlab);
        p.set(-7, 6, 9, potFlower);
        p.set(-7, 6, 11, lantern);
        for (int cy = 5; cy <= 23; cy++) {
            p.set(-8, cy, 10, bricks);
        }
        p.set(-8, 24, 10, Blocks.CAMPFIRE.defaultBlockState()); // smoking chimney cap!
        p.set(-8, 24, 9, brickWall);
        p.set(-8, 24, 11, brickWall);

        // Cozy L-Shaped Spruce Sofa facing Fireplace + Coffee Table
        p.set(-3, 3, 9, spruceStairs.setValue(StairBlock.FACING, Direction.EAST));
        p.set(-3, 3, 10, spruceStairs.setValue(StairBlock.FACING, Direction.EAST));
        p.set(-3, 3, 11, spruceStairs.setValue(StairBlock.FACING, Direction.EAST));
        p.set(-4, 3, 12, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH));
        p.set(-5, 3, 12, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH));
        // Coffee table with lantern & flower
        p.set(-5, 3, 10, spruceTopSlab);
        p.set(-5, 4, 10, lantern);
        p.set(-5, 3, 9, spruceTopSlab);
        p.set(-5, 4, 9, potFern);

        // Front-East Dining Area (X = 2..5, Z = 6..8)
        p.set(3, 3, 7, spruceFence);
        p.set(4, 3, 7, spruceFence);
        p.set(3, 4, 7, spruceSlab);
        p.set(4, 4, 7, spruceSlab);
        p.set(3, 5, 7, potFlower);
        p.set(4, 5, 7, lantern);
        p.set(3, 3, 6, spruceStairs.setValue(StairBlock.FACING, Direction.NORTH));
        p.set(4, 3, 6, spruceStairs.setValue(StairBlock.FACING, Direction.NORTH));
        p.set(3, 3, 8, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH));
        p.set(4, 3, 8, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH));

        // Rear Kitchen & Smelting Counter (Left of Rear Storage Archway: Z = 15, X = -7..-3)
        p.set(-7, 3, 15, Blocks.CAULDRON.defaultBlockState());
        p.set(-6, 3, 15, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(-5, 3, 15, Blocks.BLAST_FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-4, 3, 15, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-3, 3, 15, Blocks.SMOKER.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        for (int cx = -7; cx <= -3; cx++) {
            p.set(cx, 5, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        }

        // Rear Workshop Station (Right of Rear Storage Archway: Z = 15, X = 2..5)
        p.set(2, 3, 15, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.NORTH));
        p.set(3, 3, 15, Blocks.SMITHING_TABLE.defaultBlockState());
        p.set(4, 3, 15, Blocks.STONECUTTER.defaultBlockState());
        p.set(5, 3, 15, Blocks.ENDER_CHEST.defaultBlockState());
        for (int cx = 2; cx <= 5; cx++) {
            p.set(cx, 5, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        }

        // Rear Storage Annex Double-Door Archway (X = -1..0, Z = 16, Y = 3..4)
        p.set(-2, 3, 16, chiseledStone);
        p.set(-2, 4, 16, strippedSpruceLog);
        p.set(-2, 5, 16, strippedSpruceLog);
        p.set(1, 3, 16, chiseledStone);
        p.set(1, 4, 16, strippedSpruceLog);
        p.set(1, 5, 16, strippedSpruceLog);
        p.set(-1, 5, 16, chiseledStone);
        p.set(0, 5, 16, chiseledStone);
        p.set(-1, 3, 16, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(-1, 4, 16, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(0, 3, 16, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
        p.set(0, 4, 16, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));

        // Central walkway runner leading straight from front door (Z = 5) to Rear Storage Annex (Z = 15)
        for (int wz = 5; wz <= 15; wz++) {
            p.set(0, 3, wz, redCarpet);
        }

        // Ground floor chandeliers
        p.set(0, 7, 6, hangingLantern);
        p.set(0, 7, 14, hangingLantern);
        p.set(-4, 7, 10, hangingLantern);
        p.set(4, 7, 10, hangingLantern);

        // Second floor slab (Y = 8) — Unified Spruce Planks
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                if (x == -8 && z == 10) continue; // preserve brick chimney flue
                p.set(x, 8, z, sprucePlanks);
            }
        }

        // Ground to 2nd floor staircase (X = 7..8, Z = 8..13) — Unified Spruce Stairs
        for (int s = 0; s <= 5; s++) {
            int sz = 8 + s;
            int sy = 3 + s;
            for (int sx = 7; sx <= 8; sx++) {
                for (int fy = 3; fy < sy; fy++) p.set(sx, fy, sz, sprucePlanks);
                p.set(sx, sy, sz, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
        }
        for (int x = 7; x <= 8; x++) {
            for (int z = 8; z <= 12; z++) p.set(x, 8, z, air);
        }
        for (int bz = 8; bz <= 13; bz++) p.set(6, 9, bz, spruceFence);
        p.set(6, 9, 7, spruceFence);
        p.set(7, 9, 7, spruceFence);
        p.set(8, 9, 7, spruceFence);

        // 6. SECOND FLOOR EXTERIOR WALLS & ROYAL CANOPY BEDROOM (Y = 9 to 13) — Unified Spruce, NO Rear Bookshelves!
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean isCorner = (Math.abs(x) == 9 && (z == 4 || z == 10 || z == 16));
                boolean isWall = (Math.abs(x) == 9 || z == 4 || z == 16);
                if (isWall) {
                    for (int y = 9; y <= 13; y++) {
                        p.set(x, y, z, isCorner ? strippedSpruceLog : sprucePlanks);
                    }
                }
            }
        }

        // Second floor front balcony doorway & terrace over portico
        p.set(0, 9, 4, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 10, 4, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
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
        // Second floor side windows for bright open ambiance
        for (int wz : new int[] { 7, 13 }) {
            p.set(-9, 10, wz, glassPaneZ);
            p.set(-9, 11, wz, glassPaneZ);
            p.set(9, 10, wz, glassPaneZ);
            p.set(9, 11, wz, glassPaneZ);
        }

        // === ORNATE 4-POSTER SPRUCE CANOPY MASTER BED (Centered at X = 0..1, Z = 13..15) ===
        BlockState redBed = Blocks.BED.red().defaultBlockState();
        p.set(0, 9, 15, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
        p.set(0, 9, 14, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));
        p.set(1, 9, 15, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
        p.set(1, 9, 14, redBed.setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));

        // Carved spruce headboard & warm accent glow above pillows
        p.set(0, 10, 15, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
        p.set(1, 10, 15, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
        p.set(0, 11, 15, spruceTopSlab);
        p.set(1, 11, 15, spruceTopSlab);

        // 4 Tall Canopy Corner Posts (rear at Z = 15, front at Z = 13)
        int[][] canopyPosts = { { -1, 15 }, { 2, 15 }, { -1, 13 }, { 2, 13 } };
        for (int[] cp : canopyPosts) {
            p.set(cp[0], 9, cp[1], (cp[1] == 15) ? strippedSpruceLog : spruceFence);
            p.set(cp[0], 10, cp[1], spruceFence);
            p.set(cp[0], 11, cp[1], spruceFence);
        }
        // Overhead Canopy Frame & Royal Red Valance at Y = 12
        for (int cx = -1; cx <= 2; cx++) {
            for (int cz = 13; cz <= 15; cz++) {
                boolean rim = (cx == -1 || cx == 2 || cz == 13 || cz == 15);
                p.set(cx, 12, cz, rim ? spruceTopSlab : redWool);
            }
        }
        // Flanking Nightstands with warm Lantern & Cornflower (X = -2 and X = 3, Z = 15)
        p.set(-2, 9, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(-2, 10, 15, lantern);
        p.set(3, 9, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(3, 10, 15, potFlower);

        // Plush Royal Bedroom Rug in front of the Canopy Bed (X = -2..3, Z = 9..12)
        for (int rx = -2; rx <= 3; rx++) {
            for (int rz = 9; rz <= 12; rz++) {
                boolean border = (rx == -2 || rx == 3 || rz == 9 || rz == 12);
                p.set(rx, 9, rz, border ? yellowCarpet : redCarpet);
            }
        }
        // Bedroom Wardrobe & Personal Chest Corner (X = 4..6, Z = 15) — clean, NO bookshelves!
        p.set(5, 9, 15, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(6, 9, 15, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(5, 11, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(6, 11, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        p.set(4, 9, 15, Blocks.ENDER_CHEST.defaultBlockState());

        // Cozy Front-West Seating Corner (X = -7, Z = 6)
        p.set(-7, 9, 6, spruceStairs.setValue(StairBlock.FACING, Direction.WEST));
        p.set(-7, 9, 7, spruceTopSlab);
        p.set(-7, 10, 7, potFern);
        p.set(0, 12, 8, hangingLantern);
        p.set(-6, 12, 6, hangingLantern);
        p.set(5, 12, 11, hangingLantern);

        // 7. CONTRASTING DEEPSLATE-TILE ALPINE PITCHED ROOF WITH OVERHANGING EAVES (Y = 13 to 22)
        for (int z = 3; z <= 17; z++) {
            boolean isEaveEdge = (z == 3 || z == 17);
            BlockState trimStair = isEaveEdge ? stoneStairs : deepslateTileStairs;

            for (int step = 0; step <= 8; step++) {
                int rx = 9 - step;
                int ry = 13 + step;
                if (rx == 8 && z == 10) {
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

        // Front and rear gable walls (Unified Spruce + Stripped Spruce timber framing)
        for (int gz : new int[] { 4, 16 }) {
            for (int gx = -8; gx <= 8; gx++) {
                int maxGy = 21 - Math.abs(gx);
                for (int gy = 13; gy <= maxGy; gy++) {
                    p.set(gx, gy, gz, (Math.abs(gx) == 4) ? strippedSpruceLog : sprucePlanks);
                }
            }
        }
        for (int gx = -1; gx <= 1; gx++) {
            p.set(gx, 16, 4, (gx == 0) ? purpleGlassX : blueGlassX);
            p.set(gx, 17, 4, (gx == 0) ? purpleGlassX : blueGlassX);
            p.set(gx, 16, 16, (gx == 0) ? purpleGlassX : blueGlassX);
            p.set(gx, 17, 16, (gx == 0) ? purpleGlassX : blueGlassX);
        }
        p.set(0, 15, 3, potFlower);
        p.set(0, 20, 3, hangingLantern);

        // 8. THIRD FLOOR: COMPLETE LEVEL-30 ENCHANTING LIBRARY (Y = 13 to 20)
        for (int x = -8; x <= 8; x++) {
            for (int z = 5; z <= 15; z++) {
                if (x == -8 && z == 10) continue;
                p.set(x, 13, z, sprucePlanks);
            }
        }
        for (int x = -5; x <= 5; x++) {
            for (int z = 5; z <= 15; z++) {
                int maxH = 20 - Math.abs(x);
                for (int y = 14; y <= maxH; y++) p.set(x, y, z, air);
            }
        }

        // Guaranteed Level-30 Enchanting Table at (1, 14, 10)
        // Outer 5x5 ring: X in -1..3, Z in 8..12 (30 Bookshelves across Y = 14..15; clean entrance gap at X = -1, Z = 10)
        // Inner 3x3 ring: X in 0..2, Z in 9..11 at Y = 14..15 is 100% pure AIR (unobstructed!)
        BlockState bookshelf = Blocks.BOOKSHELF.defaultBlockState();
        for (int bx = -1; bx <= 3; bx++) {
            for (int bz = 8; bz <= 12; bz++) {
                boolean outerRing = (bx == -1 || bx == 3 || bz == 8 || bz == 12);
                if (!outerRing) continue;
                if (bx == -1 && bz == 10) continue; // front entrance gap facing staircase!
                p.set(bx, 14, bz, bookshelf);
                p.set(bx, 15, bz, bookshelf);
            }
        }
        // Double-guarantee inner 3x3 air ring around the Enchanting Table
        for (int ax = 0; ax <= 2; ax++) {
            for (int az = 9; az <= 11; az++) {
                p.set(ax, 14, az, air);
                p.set(ax, 15, az, air);
            }
        }
        p.set(1, 14, 10, Blocks.ENCHANTING_TABLE.defaultBlockState());

        // Arcane Library Utilities (well outside the 5x5 enchanting ring!)
        p.set(-1, 14, 6, Blocks.BREWING_STAND.defaultBlockState());
        p.set(0, 14, 6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP)); // Lapis storage
        p.set(1, 14, 6, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.SOUTH));
        p.set(2, 14, 6, Blocks.GRINDSTONE.defaultBlockState());
        p.set(0, 14, 14, Blocks.LECTERN.defaultBlockState());
        p.set(2, 14, 14, Blocks.ENDER_CHEST.defaultBlockState());
        p.set(1, 14, 14, Blocks.CRAFTING_TABLE.defaultBlockState());

        // Ambient magical soul & warm lanterns hanging high overhead (Y = 19)
        p.set(0, 19, 7, hangingLantern);
        p.set(1, 19, 10, soulHangingLantern);
        p.set(0, 19, 13, hangingLantern);

        // 9. 2nd to 3rd floor staircase (X = -5..-4) — Unified Spruce Stairs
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
                p.set(sx, sy, sz, spruceStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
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

        // 10. ATTACHED MEDIUM REAR STORAGE ANNEX (X = -6..6, Z = 17..26, seamless from Floor 1!)
        // Raised foundation plinth & Spruce floor matching Floor 1 (Y = 0..2)
        for (int x = -6; x <= 6; x++) {
            for (int z = 17; z <= 26; z++) {
                p.set(x, 0, z, stoneBricks);
                p.set(x, 1, z, ((x + z) % 2 == 0) ? cobblestone : stoneBricks);
                boolean rim = (Math.abs(x) == 6 || z == 26);
                p.set(x, 2, z, rim ? smoothStone : sprucePlanks);
            }
        }

        // Storage Annex Walls (Y = 3..7): Stone brick base, Stripped Spruce pillars, Spruce planks
        for (int x = -6; x <= 6; x++) {
            for (int z = 17; z <= 26; z++) {
                boolean isWall = (Math.abs(x) == 6 || z == 26);
                if (!isWall) continue;
                boolean isPillar = (Math.abs(x) == 6 && (z == 17 || z == 21 || z == 26))
                        || (z == 26 && Math.abs(x) == 2);
                for (int y = 3; y <= 7; y++) {
                    BlockState mat = (y == 3) ? stoneBricks : (isPillar ? strippedSpruceLog : sprucePlanks);
                    p.set(x, y, z, mat);
                }
            }
        }

        // Rear stained-glass accent window on the back gable wall (Z = 26)
        for (int wx = -1; wx <= 0; wx++) {
            p.set(wx, 5, 26, blueGlassX);
            p.set(wx, 6, 26, blueGlassX);
        }

        // Pitched Deepslate-Tile Roof over Rear Storage Annex (Z = 17..27, rising Y = 8..14)
        for (int z = 17; z <= 27; z++) {
            boolean isRearEave = (z == 27);
            BlockState roofStair = isRearEave ? stoneStairs : deepslateTileStairs;
            for (int step = 0; step <= 6; step++) {
                int rx = 7 - step;
                int ry = 7 + step;
                p.set(-rx, ry, z, roofStair.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
                p.set(rx, ry, z, roofStair.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
                if (step >= 1 && z <= 26) {
                    p.set(-rx, ry - 1, z, sprucePlanks);
                    p.set(rx, ry - 1, z, sprucePlanks);
                }
            }
            p.set(0, 13, z, sprucePlanks);
            p.set(0, 14, z, isRearEave ? stoneSlab : deepslateTileSlab);
        }
        // Rear Storage Annex gable fill at Z = 26
        for (int gx = -5; gx <= 5; gx++) {
            int maxGy = 13 - Math.abs(gx);
            for (int gy = 8; gy <= maxGy; gy++) {
                p.set(gx, gy, 26, (Math.abs(gx) == 2) ? strippedSpruceLog : sprucePlanks);
            }
        }
        p.set(0, 10, 26, purpleGlassX);
        p.set(0, 11, 26, purpleGlassX);
        p.set(0, 12, 27, hangingLantern);

        // Clear annex interior (X = -5..5, Z = 17..25, Y = 3..7)
        for (int x = -5; x <= 5; x++) {
            for (int z = 17; z <= 25; z++) {
                for (int y = 3; y <= 7; y++) p.set(x, y, z, air);
            }
        }
        // Ceiling beams inside Rear Storage Annex
        for (int x = -5; x <= 5; x++) {
            p.set(x, 7, 20, spruceTopSlab);
            p.set(x, 7, 23, spruceTopSlab);
        }

        // === 20 DOUBLE CHESTS (40 FULL CHESTS!) + OCHRE FROGLIGHT DIVIDERS ===
        // Left wall (X = -5, facing EAST) & Right wall (X = 5, facing WEST): 2 bays x 4 tiers each = 16 double chests
        int[] annexBays = { 18, 21 };
        for (int bStart : annexBays) {
            for (int y = 3; y <= 6; y++) {
                p.set(-5, y, bStart, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.LEFT));
                p.set(-5, y, bStart + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
                p.set(5, y, bStart, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
                p.set(5, y, bStart + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.LEFT));
            }
        }
        // Glowing Ochre Froglight columns separating the chest bays + corner barrels
        for (int y = 3; y <= 6; y++) {
            p.set(-5, y, 20, ochreFroglight);
            p.set(5, y, 20, ochreFroglight);
            p.set(-5, y, 23, ochreFroglight);
            p.set(5, y, 23, ochreFroglight);
            p.set(-5, y, 17, strippedSpruceLog);
            p.set(5, y, 17, strippedSpruceLog);
            p.set(-5, y, 24, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.EAST));
            p.set(5, y, 24, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST));
        }

        // Rear wall chests (Z = 25, X = -4..-3 and X = 3..4, Y = 3..4) = 4 more double chests (total 20 double chests!)
        for (int y = 3; y <= 4; y++) {
            p.set(-4, y, 25, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
            p.set(-3, y, 25, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
            p.set(3, y, 25, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
            p.set(4, y, 25, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        }
        // Rear sorting bench (X = -1..1, Z = 25)
        p.set(-1, 3, 25, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(0, 3, 25, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.NORTH));
        p.set(1, 3, 25, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));

        // Central red & gold runner carpet down the Storage Annex
        for (int z = 17; z <= 24; z++) {
            p.set(-1, 3, z, yellowCarpet);
            p.set(0, 3, z, redCarpet);
            p.set(1, 3, z, yellowCarpet);
        }
        // Overhead warm lanterns in Rear Storage Annex
        p.set(0, 7, 18, hangingLantern);
        p.set(0, 7, 22, hangingLantern);
        p.set(0, 7, 25, hangingLantern);

        // Exterior rear landscaping lanterns
        p.set(-6, 0, 27, stoneWall);
        p.set(-6, 1, 27, lantern);
        p.set(6, 0, 27, stoneWall);
        p.set(6, 1, 27, lantern);
    }
}
