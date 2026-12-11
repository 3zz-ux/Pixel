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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Pixel House Item:
 * Grand 3-story Victorian Alpine Luxury Manor House with player-facing rotation,
 * double-click confirmation, protected-block safety, and /pixel undo support.
 */
public class PixelHouseItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-13, 13, -5, 24, -8, 18);

    public PixelHouseItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 27, 30, 27)
                .withStyle(ChatFormatting.AQUA));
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
        BlockState cobblestone = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState();
        BlockState stoneSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState();
        BlockState stoneWall = Blocks.STONE_BRICK_WALL.defaultBlockState();
        BlockState oakPlanks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState strippedLog = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
        BlockState oakStairs = Blocks.OAK_STAIRS.defaultBlockState();
        BlockState oakSlab = Blocks.OAK_SLAB.defaultBlockState();
        BlockState oakFence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirtPath = Blocks.DIRT_PATH.defaultBlockState();
        BlockState oakDoor = Blocks.OAK_DOOR.defaultBlockState();
        BlockState potFern = Blocks.POTTED_FERN.defaultBlockState();
        BlockState smoothStone = Blocks.SMOOTH_STONE.defaultBlockState();

        BlockState glassPaneX = Blocks.GLASS_PANE.defaultBlockState()
                .setValue(CrossCollisionBlock.EAST, true)
                .setValue(CrossCollisionBlock.WEST, true);
        BlockState glassPaneZ = Blocks.GLASS_PANE.defaultBlockState()
                .setValue(CrossCollisionBlock.NORTH, true)
                .setValue(CrossCollisionBlock.SOUTH, true);

        int minX = -13, maxX = 13;
        int minZ = -8, maxZ = 18;

        // 1. Deep solid stone foundation (Y = -5 to -1) and clear space above (Y = 0 to 24)
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = 0; y <= 24; y++) {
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

        // Front approach dirt/stone path leading to the grand staircase
        for (int z = -8; z <= -4; z++) {
            for (int x = -2; x <= 2; x++) {
                p.set(x, -1, z, (Math.abs(x) == 2) ? smoothStone : dirtPath);
            }
        }

        // 2. Raised stone terrace plinth (Y = 0 to 2, X = -12 to 12, Z = 0 to 18)
        for (int x = -12; x <= 12; x++) {
            for (int z = 0; z <= 18; z++) {
                p.set(x, 0, z, stoneBricks);
                p.set(x, 1, z, ((x + z) % 2 == 0) ? cobblestone : stoneBricks);
                boolean isEdge = (Math.abs(x) == 12 || z == 0 || z == 18);
                p.set(x, 2, z, isEdge ? smoothStone : oakPlanks);
            }
        }

        // Continuous terrace balustrade (Y = 3)
        for (int x = -11; x <= -3; x++) p.set(x, 3, 0, oakFence);
        for (int x = 3; x <= 11; x++) p.set(x, 3, 0, oakFence);
        for (int x = -11; x <= 11; x++) p.set(x, 3, 18, oakFence);
        for (int z = 1; z <= 17; z++) {
            p.set(-12, 3, z, oakFence);
            p.set(12, 3, z, oakFence);
        }

        // Terrace corner posts with lanterns
        int[][] terracePosts = { { -12, 0 }, { 12, 0 }, { -12, 18 }, { 12, 18 }, { -6, 0 }, { 6, 0 } };
        for (int[] tp : terracePosts) {
            p.set(tp[0], 3, tp[1], stoneBricks);
            p.set(tp[0], 4, tp[1], lantern);
        }

        // 3. Wide grand central entrance staircase (X = -2 to 2, Z = -3 to -1)
        for (int step = 0; step <= 2; step++) {
            int z = -3 + step;
            int y = step;
            for (int x = -2; x <= 2; x++) {
                for (int fy = 0; fy < y; fy++) {
                    p.set(x, fy, z, stoneBricks);
                }
                p.set(x, y, z, oakStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
            p.set(-3, y, z, stoneBricks);
            p.set(-3, y + 1, z, stoneWall);
            p.set(3, y, z, stoneBricks);
            p.set(3, y + 1, z, stoneWall);
        }
        p.set(-3, 3, 0, stoneBricks);
        p.set(-3, 4, 0, lantern);
        p.set(3, 3, 0, stoneBricks);
        p.set(3, 4, 0, lantern);

        // 4. First floor exterior walls (Y = 3 to 7, X = -9 to 9, Z = 4 to 16)
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean isCorner = (Math.abs(x) == 9 && (z == 4 || z == 10 || z == 16)) || (Math.abs(x) == 3 && z == 4);
                boolean isWall = (Math.abs(x) == 9 || z == 4 || z == 16);
                if (isWall) {
                    for (int y = 3; y <= 7; y++) {
                        BlockState mat;
                        if (y == 3) mat = stoneBricks;
                        else if (isCorner) mat = strippedLog;
                        else mat = oakPlanks;
                        p.set(x, y, z, mat);
                    }
                }
            }
        }

        // Grand entrance portico (Center door at X = 0, Z = 4)
        p.set(0, 3, 4, oakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 4, 4, oakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));

        for (int pz = 2; pz <= 3; pz++) {
            for (int px = -1; px <= 1; px++) {
                p.set(px, 3, pz, air);
                p.set(px, 4, pz, air);
            }
        }

        p.set(-2, 3, 3, stoneBricks);
        p.set(-2, 4, 3, strippedLog);
        p.set(-2, 5, 3, strippedLog);
        p.set(-2, 6, 3, lantern);

        p.set(2, 3, 3, stoneBricks);
        p.set(2, 4, 3, strippedLog);
        p.set(2, 5, 3, strippedLog);
        p.set(2, 6, 3, lantern);

        p.set(-1, 5, 3, oakStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
        p.set(0, 5, 3, oakPlanks);
        p.set(1, 5, 3, oakStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));

        p.set(-1, 6, 3, oakStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 6, 3, oakPlanks);
        p.set(1, 6, 3, oakStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 7, 3, oakSlab);

        p.set(-2, 3, 2, potFern);
        p.set(2, 3, 2, potFern);
        p.set(-2, 4, 2, oakFence);
        p.set(2, 4, 2, oakFence);
        p.set(-2, 5, 2, oakFence);
        p.set(2, 5, 2, oakFence);

        p.set(-1, 5, 2, oakStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 5, 2, oakSlab);
        p.set(1, 5, 2, oakStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 6, 2, oakSlab);

        // Front facade windows
        int[] winX = { -6, -5, 5, 6 };
        for (int wx : winX) {
            p.set(wx, 4, 4, glassPaneX);
            p.set(wx, 5, 4, glassPaneX);
            p.set(wx, 3, 3, potFern);
        }

        // West side windows
        int[] sideWinZ = { 8, 9, 12, 13 };
        for (int wz : sideWinZ) {
            p.set(-9, 4, wz, glassPaneZ);
            p.set(-9, 5, wz, glassPaneZ);
        }

        // Side pergolas / verandas
        for (int z = 5; z <= 15; z += 3) {
            p.set(-11, 3, z, strippedLog);
            p.set(-11, 4, z, strippedLog);
            p.set(-11, 5, z, strippedLog);
            p.set(11, 3, z, strippedLog);
            p.set(11, 4, z, strippedLog);
            p.set(11, 5, z, strippedLog);
        }
        for (int z = 4; z <= 16; z++) {
            for (int sx = -11; sx <= -10; sx++) p.set(sx, 6, z, oakSlab);
            for (int sx = 10; sx <= 11; sx++) p.set(sx, 6, z, oakSlab);
        }

        // 5. First floor interior
        for (int x = -8; x <= 8; x++) {
            for (int z = 5; z <= 15; z++) {
                p.set(x, 2, z, oakPlanks);
            }
        }
        p.set(0, 7, 7, hangingLantern);
        p.set(0, 7, 13, hangingLantern);
        p.set(-4, 7, 10, hangingLantern);
        p.set(4, 7, 10, hangingLantern);

        // Second floor slab (Y = 8)
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                p.set(x, 8, z, oakPlanks);
            }
        }

        // Ground to 2nd floor staircase (X = 7..8, Z = 8..13)
        for (int s = 0; s <= 5; s++) {
            int sz = 8 + s;
            int sy = 3 + s;
            for (int sx = 7; sx <= 8; sx++) {
                for (int fy = 3; fy < sy; fy++) {
                    p.set(sx, fy, sz, oakPlanks);
                }
                p.set(sx, sy, sz, oakStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
            for (int wy = 3; wy <= 8; wy++) {
                p.set(9, wy, sz, oakPlanks);
            }
        }
        for (int sx = 7; sx <= 8; sx++) {
            p.set(sx, 8, 14, oakPlanks);
            p.set(sx, 8, 15, oakPlanks);
        }

        // Stairwell opening in 2nd floor ceiling
        for (int x = 7; x <= 8; x++) {
            for (int z = 8; z <= 12; z++) {
                p.set(x, 8, z, air);
            }
            for (int z = 8; z <= 15; z++) {
                p.set(x, 9, z, air);
                p.set(x, 10, z, air);
                p.set(x, 11, z, air);
            }
        }

        // Protective stairwell balustrade on 2nd floor
        for (int bz = 8; bz <= 13; bz++) p.set(6, 9, bz, oakFence);
        p.set(6, 9, 7, oakFence);
        p.set(7, 9, 7, oakFence);
        p.set(8, 9, 7, oakFence);

        // 6. Second floor exterior walls (Y = 9 to 13)
        for (int x = -9; x <= 9; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean isCorner = (Math.abs(x) == 9 && (z == 4 || z == 10 || z == 16));
                boolean isWall = (Math.abs(x) == 9 || z == 4 || z == 16);
                if (isWall) {
                    for (int y = 9; y <= 13; y++) {
                        p.set(x, y, z, isCorner ? strippedLog : oakPlanks);
                    }
                }
            }
        }

        p.set(0, 9, 4, oakPlanks);
        p.set(0, 10, 4, oakPlanks);
        p.set(0, 11, 4, oakPlanks);
        p.set(0, 10, 3, lantern);

        for (int wx : new int[] { -5, 5 }) {
            p.set(wx, 10, 4, glassPaneX);
            p.set(wx, 11, 4, glassPaneX);
            p.set(wx, 9, 3, potFern);
        }

        p.set(0, 12, 10, hangingLantern);

        // 7. Alpine pitched roof (Y = 13 to 22)
        for (int z = 4; z <= 16; z++) {
            boolean isEaveEdge = (z == 4 || z == 16);
            BlockState trimStair = isEaveEdge ? stoneStairs : oakStairs;

            for (int step = 0; step <= 8; step++) {
                int rx = 9 - step;
                int ry = 13 + step;
                p.set(-rx, ry, z, trimStair.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
                p.set(rx, ry, z, trimStair.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
                if (step >= 1) {
                    p.set(-rx, ry - 1, z, oakPlanks);
                    p.set(rx, ry - 1, z, oakPlanks);
                }
            }
            p.set(0, 21, z, oakPlanks);
            p.set(0, 22, z, isEaveEdge ? stoneSlab : oakSlab);
        }

        // Front and rear gable walls
        for (int gz : new int[] { 4, 16 }) {
            for (int gx = -8; gx <= 8; gx++) {
                int maxGy = 21 - Math.abs(gx);
                for (int gy = 13; gy <= maxGy; gy++) {
                    p.set(gx, gy, gz, oakPlanks);
                }
            }
        }

        // Front & rear 3rd floor gable windows
        p.set(0, 16, 4, glassPaneX);
        p.set(0, 17, 4, glassPaneX);
        p.set(0, 15, 3, potFern);
        p.set(0, 20, 3, hangingLantern);
        p.set(0, 16, 16, glassPaneX);
        p.set(0, 17, 16, glassPaneX);

        // 8. Third floor penthouse attic (Y = 13 to 21)
        for (int x = -8; x <= 8; x++) {
            for (int z = 5; z <= 15; z++) {
                p.set(x, 13, z, oakPlanks);
            }
        }
        for (int x = -5; x <= 5; x++) {
            for (int z = 5; z <= 15; z++) {
                int maxH = 20 - Math.abs(x);
                for (int y = 14; y <= maxH; y++) {
                    p.set(x, y, z, air);
                }
            }
        }

        p.set(0, 19, 7, hangingLantern);
        p.set(0, 19, 10, hangingLantern);
        p.set(0, 19, 13, hangingLantern);

        // 9. 2nd to 3rd floor staircase (X = -5..-4)
        for (int sx = -8; sx <= 0; sx++) {
            for (int z = 4; z <= 16; z++) {
                p.set(sx, 8, z, oakPlanks);
            }
        }
        for (int sx = -5; sx <= -4; sx++) {
            for (int z = 6; z <= 15; z++) {
                for (int y = 9; y <= 12; y++) {
                    p.set(sx, y, z, air);
                }
            }
        }

        int[][] steps3rd = { { 8, 9 }, { 9, 10 }, { 10, 11 }, { 11, 12 }, { 12, 13 } };
        for (int[] st : steps3rd) {
            int sz = st[0];
            int sy = st[1];
            for (int sx = -5; sx <= -4; sx++) {
                for (int fy = 8; fy < sy; fy++) {
                    p.set(sx, fy, sz, oakPlanks);
                }
                p.set(sx, sy, sz, oakStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            }
        }

        for (int sx = -5; sx <= -4; sx++) {
            for (int z = 13; z <= 15; z++) {
                for (int fy = 8; fy <= 13; fy++) {
                    p.set(sx, fy, z, oakPlanks);
                }
            }
        }
        for (int sx = -5; sx <= -4; sx++) {
            for (int z = 8; z <= 11; z++) {
                p.set(sx, 13, z, air);
            }
        }
        for (int sx = -5; sx <= -4; sx++) {
            for (int z = 8; z <= 15; z++) {
                int maxH = 20 - Math.abs(sx);
                for (int y = 14; y <= Math.min(17, maxH); y++) {
                    p.set(sx, y, z, air);
                }
            }
        }

        for (int bz = 8; bz <= 12; bz++) p.set(-3, 14, bz, oakFence);
        p.set(-3, 14, 7, oakFence);
        p.set(-4, 14, 7, oakFence);
        p.set(-5, 14, 7, oakFence);
    }
}
