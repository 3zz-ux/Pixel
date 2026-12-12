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
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Pixel XP Mob Trap Item:
 * Instant classic darkroom XP Mob Grinder tower featuring:
 * - Lightproof elevated darkroom with 4 spawning pads (8x8 each)
 * - 4 directional 8-block water canals lined with open trapdoors
 * - 21-block drop chute leaving mobs at ~1-2 HP for effortless 1-hit XP kills
 * - Safe strike window (top-slab barrier blocks baby mobs & creeper line-of-sight)
 * - 4 Hoppers funneling all loot directly into an accessible Double Chest
 * - Torch-lit roof & base perimeter so spawns focus inside the darkroom
 */
public class PixelMobTrapItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-9, 10, -2, 29, 0, 19);

    public PixelMobTrapItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 20, 32, 20)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.mob_trap_features")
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
                "pixel_mob_trap",
                "item.backpackmod.pixel_mob_trap",
                "message.backpackmod.pixel_mob_trap_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundEvents.ANVIL_USE },
                this::buildMobTrap
        );
    }

    private void buildMobTrap(StructureBuilder.Placer p) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState deepslateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState polishedDeepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState topSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState bottomSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState torch = Blocks.TORCH.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState glass = Blocks.TINTED_GLASS.defaultBlockState();

        // 1. Clear space & lay sturdy foundation for the kill room base (X = -5..6, Z = 3..15)
        for (int x = -9; x <= 10; x++) {
            for (int z = 0; z <= 19; z++) {
                for (int y = 0; y <= 29; y++) p.set(x, y, z, air);
            }
        }
        for (int x = -5; x <= 6; x++) {
            for (int z = 3; z <= 15; z++) {
                p.set(x, -2, z, cobble);
                p.set(x, -1, z, deepslateBricks);
                boolean rim = (x == -5 || x == 6 || z == 3 || z == 15);
                p.set(x, 0, z, rim ? polishedDeepslate : stoneBricks);
            }
        }

        // 2. Ground-Floor Safe XP Kill Room (X = -4..5, Z = 4..14, Y = 1..5)
        for (int y = 1; y <= 5; y++) {
            for (int x = -4; x <= 5; x++) {
                for (int z = 4; z <= 14; z++) {
                    boolean edge = (x == -4 || x == 5 || z == 4 || z == 14);
                    if (!edge) continue;
                    // Front doorway arch (X = 0..1, Z = 4, Y = 1..3)
                    if (z == 4 && (x == 0 || x == 1) && y <= 3) continue;
                    boolean corner = (x == -4 || x == 5) && (z == 4 || z == 14);
                    if (corner) {
                        p.set(x, y, z, deepslateBricks);
                    } else if (y == 5) {
                        p.set(x, y, z, polishedDeepslate);
                    } else if (y == 2 && (x == -4 || x == 5) && (z == 7 || z == 11)) {
                        p.set(x, y, z, glass);
                    } else {
                        p.set(x, y, z, stoneBricks);
                    }
                }
            }
        }
        // Kill room ceiling (Y = 5)
        for (int x = -4; x <= 5; x++) {
            for (int z = 4; z <= 14; z++) {
                if ((x == 0 || x == 1) && (z == 9 || z == 10)) continue; // keep drop chute open
                p.set(x, 5, z, polishedDeepslate);
            }
        }
        // Warm safe lighting & utility stations inside the kill room
        p.set(-3, 4, 6, hangingLantern);
        p.set(4, 4, 6, hangingLantern);
        p.set(-3, 4, 12, hangingLantern);
        p.set(4, 4, 12, hangingLantern);
        p.set(-1, 3, 3, lantern);
        p.set(2, 3, 3, lantern);
        p.set(-3, 1, 8, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(-3, 1, 9, Blocks.ANVIL.defaultBlockState());
        p.set(-3, 1, 10, Blocks.FURNACE.defaultBlockState());
        p.set(4, 1, 9, Blocks.GRINDSTONE.defaultBlockState());
        // Corner base perimeter torches
        p.set(-5, 1, 3, torch);
        p.set(6, 1, 3, torch);
        p.set(-5, 1, 15, torch);
        p.set(6, 1, 15, torch);

        // 3. 2x2 Drop Chute (X = 0..1, Z = 9..10) rising from Y = 1 to Y = 22
        // Chute walls sit around X = -1..2, Z = 8..11
        for (int y = 1; y <= 22; y++) {
            for (int x = -1; x <= 2; x++) {
                for (int z = 8; z <= 11; z++) {
                    boolean inside = (x == 0 || x == 1) && (z == 9 || z == 10);
                    if (inside) continue;
                    boolean corner = (x == -1 || x == 2) && (z == 8 || z == 11);
                    if (y == 1 && z == 8 && (x == 0 || x == 1)) continue; // Double Chest goes here
                    if (y == 2 && z == 8 && (x == 0 || x == 1)) {
                        // Top slab creates safe 0.5-block strike window at mob feet!
                        p.set(x, y, z, topSlab);
                        continue;
                    }
                    if (y == 3 && z == 8 && (x == 0 || x == 1)) {
                        // Tinted glass lets player watch mobs drop without letting light inside!
                        p.set(x, y, z, glass);
                        continue;
                    }
                    p.set(x, y, z, corner ? deepslateBricks : ((y % 4 == 0) ? chiseledStone : stoneBricks));
                }
            }
        }

        // Collection Double Chest at (0..1, 1, 8) + 4 Hoppers under the chute feeding into it!
        p.set(0, 1, 8, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(1, 1, 8, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));

        BlockState hopperNorth = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH);
        p.set(0, 1, 9, hopperNorth);
        p.set(1, 1, 9, hopperNorth);
        p.set(0, 1, 10, hopperNorth);
        p.set(1, 1, 10, hopperNorth);

        // 4. Elevated Darkroom Spawning Chamber (X = -9..10, Z = 0..19, Y = 22..27)
        // Channel floor at Y = 22
        for (int x = -9; x <= 10; x++) {
            for (int z = 0; z <= 19; z++) {
                boolean chuteHole = (x == 0 || x == 1) && (z == 9 || z == 10);
                if (chuteHole) continue;
                boolean inCross = ((x == 0 || x == 1) || (z == 9 || z == 10));
                boolean outerWall = (x == -9 || x == 10 || z == 0 || z == 19);
                if (inCross || outerWall) {
                    p.set(x, 22, z, cobble);
                }
            }
        }
        // Solid outer lightproof walls (Y = 23..27)
        for (int y = 23; y <= 27; y++) {
            for (int x = -9; x <= 10; x++) {
                for (int z = 0; z <= 19; z++) {
                    boolean outerWall = (x == -9 || x == 10 || z == 0 || z == 19);
                    if (!outerWall) continue;
                    boolean corner = (x == -9 || x == 10) && (z == 0 || z == 19);
                    p.set(x, y, z, corner ? deepslateBricks : ((y == 27) ? polishedDeepslate : cobble));
                }
            }
        }

        // Four 8x8 Spawning Pads at Y = 24 (solid floor under Y = 23..24 so completely dark)
        for (int x = -8; x <= 9; x++) {
            for (int z = 1; z <= 18; z++) {
                if (x == 0 || x == 1 || z == 9 || z == 10) continue; // keep 4 water canals open
                p.set(x, 23, z, cobble);
                p.set(x, 24, z, stoneBricks);
            }
        }

        // Open Trapdoors lining all 4 water canals at Y = 24 (tricks mob AI into walking off!)
        BlockState tdNorth = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, true);
        BlockState tdSouth = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
                .setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, true);
        BlockState tdWest = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.WEST)
                .setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, true);
        BlockState tdEast = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.EAST)
                .setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, true);

        // Along West & East canals (Z = 9 and Z = 10), trapdoors attached to pads at Z = 8 and Z = 11
        for (int x = -8; x <= -1; x++) {
            p.set(x, 24, 9, tdSouth);
            p.set(x, 24, 10, tdNorth);
        }
        for (int x = 2; x <= 9; x++) {
            p.set(x, 24, 9, tdSouth);
            p.set(x, 24, 10, tdNorth);
        }
        // Along North & South canals (X = 0 and X = 1), trapdoors attached to pads at X = -1 and X = 2
        for (int z = 1; z <= 8; z++) {
            p.set(0, 24, z, tdEast);
            p.set(1, 24, z, tdWest);
        }
        for (int z = 11; z <= 18; z++) {
            p.set(0, 24, z, tdEast);
            p.set(1, 24, z, tdWest);
        }

        // 4 Water Source pairs at the far ends of the 8-block canals (Y = 23)
        // Each flows exactly 8 blocks and stops cleanly right at the 2x2 drop chute!
        p.set(-8, 23, 9, water);
        p.set(-8, 23, 10, water);
        p.set(9, 23, 9, water);
        p.set(9, 23, 10, water);
        p.set(0, 23, 1, water);
        p.set(1, 23, 1, water);
        p.set(0, 23, 18, water);
        p.set(1, 23, 18, water);

        // Lightproof Roof at Y = 27 + Anti-spawn Slabs & Torches on top (Y = 28)
        for (int x = -9; x <= 10; x++) {
            for (int z = 0; z <= 19; z++) {
                p.set(x, 27, z, deepslateBricks);
                boolean torchSpot = ((x + 9) % 4 == 1) && (z % 4 == 1);
                p.set(x, 28, z, torchSpot ? torch : bottomSlab);
            }
        }
    }
}
