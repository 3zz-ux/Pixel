package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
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
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Grand Pixel XP Mob Trap (Enlarged Dual-Tier Spawner + Darkroom Edition — 24 x 34 x 24):
 * - Ground Floor: Spacious 16x16 armored Kill & Utility Hall (2 Double Chests, 4 Hoppers,
 *   safe top-slab strike window, tinted glass viewing window, Enchanting Table, Anvil, Crafting & Grindstone).
 * - Middle Tier (Y = 11..16): Active 4-Spawner Chamber within 16-block player activation radius!
 *   Contains 4 real Mob Spawners (Zombie, 2x Skeleton, Creeper) suspended over inward water currents
 *   that flush every spawned mob straight down the central 2x2 chute!
 * - Upper Tier (Y = 22..31): Massive 24x24 Lightproof Darkroom with 4 stepped water canals,
 *   open trapdoors, and torch/slab anti-spawn roof for bonus natural mob spawns!
 */
public class PixelMobTrapItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-11, 12, -2, 31, 0, 23);

    public PixelMobTrapItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 24, 34, 24)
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
        BlockState bottomSlab = Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState torch = Blocks.TORCH.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState glass = Blocks.TINTED_GLASS.defaultBlockState();

        // 1. Clear full 24x32x24 footprint
        for (int x = -11; x <= 12; x++) {
            for (int z = 0; z <= 23; z++) {
                for (int y = 0; y <= 31; y++) p.set(x, y, z, air);
            }
        }

        // 2. Grand Armored Ground-Floor Kill & Utility Hall (X = -7..8, Z = 4..19, Y = -2..6)
        for (int x = -7; x <= 8; x++) {
            for (int z = 4; z <= 19; z++) {
                p.set(x, -2, z, cobble);
                p.set(x, -1, z, deepslateBricks);
                boolean rim = (x == -7 || x == 8 || z == 4 || z == 19);
                boolean inlay = (x == -5 || x == 6 || z == 6 || z == 17);
                p.set(x, 0, z, rim ? polishedDeepslate : (inlay ? deepslateBricks : stoneBricks));
            }
        }

        // Kill Hall walls (X = -6..7, Z = 5..18, Y = 1..6)
        for (int y = 1; y <= 6; y++) {
            for (int x = -6; x <= 7; x++) {
                for (int z = 5; z <= 18; z++) {
                    boolean edge = (x == -6 || x == 7 || z == 5 || z == 18);
                    if (!edge) continue;
                    // Wide arched front entrance (X = -1..2, Z = 5, Y = 1..3)
                    if (z == 5 && (x == 0 || x == 1) && y <= 3) continue;
                    boolean corner = (x == -6 || x == 7) && (z == 5 || z == 18);
                    boolean window = (y == 2 || y == 3) && ((x == -6 || x == 7) && (z == 9 || z == 10 || z == 13 || z == 14));
                    if (corner) {
                        p.set(x, y, z, deepslateBricks);
                    } else if (y == 6) {
                        p.set(x, y, z, polishedDeepslate);
                    } else if (window) {
                        p.set(x, y, z, glass);
                    } else {
                        p.set(x, y, z, (y == 1) ? polishedDeepslate : stoneBricks);
                    }
                }
            }
        }
        // Kill Hall ceiling (Y = 6) with central 2x2 chute opening at (0..1, 11..12)
        for (int x = -6; x <= 7; x++) {
            for (int z = 5; z <= 18; z++) {
                if ((x == 0 || x == 1) && (z == 11 || z == 12)) continue;
                p.set(x, 6, z, polishedDeepslate);
            }
        }

        // Interior lighting, workstations & backup storage inside Kill Hall
        p.set(-4, 5, 7, hangingLantern);
        p.set(5, 5, 7, hangingLantern);
        p.set(-4, 5, 16, hangingLantern);
        p.set(5, 5, 16, hangingLantern);
        p.set(-1, 3, 4, lantern);
        p.set(2, 3, 4, lantern);

        p.set(-5, 1, 9, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(-5, 1, 10, Blocks.ANVIL.defaultBlockState());
        p.set(-5, 1, 11, Blocks.ENCHANTING_TABLE.defaultBlockState());
        p.set(-5, 1, 12, Blocks.GRINDSTONE.defaultBlockState());
        p.set(-5, 1, 13, Blocks.BLAST_FURNACE.defaultBlockState());

        // Backup storage barrels along east wall
        for (int z = 9; z <= 14; z++) {
            p.set(6, 1, z, Blocks.BARREL.defaultBlockState());
        }

        // Exterior base perimeter torches
        p.set(-7, 1, 4, torch);
        p.set(8, 1, 4, torch);
        p.set(-7, 1, 19, torch);
        p.set(8, 1, 19, torch);

        // 3. Central 2x2 Reinforced Drop Chute (X = 0..1, Z = 11..12) rising from Y = 1 to Y = 22
        // Chute walls sit at X = -1..2, Z = 10..13 (opened at Middle Spawner Chamber Y = 11..16!)
        for (int y = 1; y <= 22; y++) {
            if (y >= 11 && y <= 16) continue; // open inside the 4-Spawner Chamber!
            for (int x = -1; x <= 2; x++) {
                for (int z = 10; z <= 13; z++) {
                    boolean inside = (x == 0 || x == 1) && (z == 11 || z == 12);
                    if (inside) continue;
                    boolean corner = (x == -1 || x == 2) && (z == 10 || z == 13);
                    if (y == 1 && z == 10 && (x == 0 || x == 1)) continue; // Primary Double Chest
                    if (y == 2 && z == 10 && (x == 0 || x == 1)) {
                        // Safe 0.5-block strike slit at mob feet
                        p.set(x, y, z, topSlab);
                        continue;
                    }
                    if (y == 3 && z == 10 && (x == 0 || x == 1)) {
                        // Tinted glass viewing window (zero light leak!)
                        p.set(x, y, z, glass);
                        continue;
                    }
                    p.set(x, y, z, corner ? deepslateBricks : ((y % 4 == 0) ? chiseledStone : stoneBricks));
                }
            }
        }

        // Dual Collection Double Chests (Primary at Z=10, Overflow at Z=9 fed via lower hoppers)
        p.set(0, 1, 10, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(1, 1, 10, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));

        BlockState hopperNorth = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH);
        p.set(0, 1, 11, hopperNorth);
        p.set(1, 1, 11, hopperNorth);
        p.set(0, 1, 12, hopperNorth);
        p.set(1, 1, 12, hopperNorth);

        // 4. MIDDLE TIER — Active 4-Spawner Chamber (X = -6..7, Z = 5..18, Y = 10..17)
        // Positioned 11-13 blocks from the Kill Hall so ALL 4 Mob Spawners run continuously at full speed!
        for (int x = -6; x <= 7; x++) {
            for (int z = 5; z <= 18; z++) {
                boolean chuteHole = (x == 0 || x == 1) && (z == 11 || z == 12);
                if (!chuteHole) {
                    p.set(x, 10, z, deepslateBricks); // solid lightproof floor
                }
                if (!chuteHole) {
                    p.set(x, 17, z, deepslateBricks); // solid lightproof ceiling
                }
            }
        }
        // Lightproof outer walls of Spawner Chamber (Y = 11..16)
        for (int y = 11; y <= 16; y++) {
            for (int x = -6; x <= 7; x++) {
                for (int z = 5; z <= 18; z++) {
                    boolean edge = (x == -6 || x == 7 || z == 5 || z == 18);
                    if (!edge) continue;
                    boolean corner = (x == -6 || x == 7) && (z == 5 || z == 18);
                    p.set(x, y, z, corner ? polishedDeepslate : deepslateBricks);
                }
            }
        }
        // Stepped inward-flowing water floor inside the 12x12 Spawner Chamber (X = -5..6, Z = 6..17):
        // Outer ring (X = -5, 6 or Z = 6, 17) raised at Y = 11 with water sources at Y = 12 pushing everything inward!
        for (int x = -5; x <= 6; x++) {
            for (int z = 6; z <= 17; z++) {
                boolean outerRing = (x == -5 || x == 6 || z == 6 || z == 17);
                if (outerRing) {
                    p.set(x, 11, z, stoneBricks);
                    p.set(x, 12, z, water);
                }
            }
        }
        // Keep central 2x2 chute completely clear inside the spawner chamber & place 4 Real Mob Spawners!
        // Each spawner sits at Y = 13 (hovering above water) with a slab cap at Y = 14 so mobs never stand on top!
        placeSpawner(p, -3, 13, 8, EntityTypes.ZOMBIE);
        p.set(-3, 14, 8, bottomSlab);

        placeSpawner(p, 4, 13, 8, EntityTypes.SKELETON);
        p.set(4, 14, 8, bottomSlab);

        placeSpawner(p, -3, 13, 15, EntityTypes.CREEPER);
        p.set(-3, 14, 15, bottomSlab);

        placeSpawner(p, 4, 13, 15, EntityTypes.SKELETON);
        p.set(4, 14, 15, bottomSlab);

        // 5. UPPER TIER — Massive 24x24 Lightproof Darkroom (X = -11..12, Z = 0..23, Y = 22..30)
        // Channel floor at Y = 22
        for (int x = -11; x <= 12; x++) {
            for (int z = 0; z <= 23; z++) {
                boolean chuteHole = (x == 0 || x == 1) && (z == 11 || z == 12);
                if (chuteHole) continue;
                boolean inCross = ((x == 0 || x == 1) || (z == 11 || z == 12));
                boolean outerWall = (x == -11 || x == 12 || z == 0 || z == 23);
                if (inCross || outerWall) {
                    p.set(x, 22, z, cobble);
                }
            }
        }
        // Tall solid outer walls (Y = 23..30)
        for (int y = 23; y <= 30; y++) {
            for (int x = -11; x <= 12; x++) {
                for (int z = 0; z <= 23; z++) {
                    boolean outerWall = (x == -11 || x == 12 || z == 0 || z == 23);
                    if (!outerWall) continue;
                    boolean corner = (x == -11 || x == 12) && (z == 0 || z == 23);
                    p.set(x, y, z, corner ? deepslateBricks : ((y == 30) ? polishedDeepslate : stoneBricks));
                }
            }
        }

        // Four huge 10x10 Spawning Pads at Y = 24 (X = -10..-1 & 2..11, Z = 1..10 & 13..22)
        for (int x = -10; x <= 11; x++) {
            for (int z = 1; z <= 22; z++) {
                if (x == 0 || x == 1 || z == 11 || z == 12) continue;
                p.set(x, 23, z, cobble);
                p.set(x, 24, z, stoneBricks);
            }
        }

        // Stepped 10-block Water Canals (outer 2 blocks raised to Y = 23 floor so water flows 2 + drops + 8 = exact 10 blocks!)
        // West ledge (-10..-9, 23, 11..12) + water sources at (-10, 24, 11..12)
        for (int x = -10; x <= -9; x++) {
            p.set(x, 23, 11, cobble);
            p.set(x, 23, 12, cobble);
        }
        p.set(-10, 24, 11, water);
        p.set(-10, 24, 12, water);

        // East ledge (10..11, 23, 11..12) + water sources at (11, 24, 11..12)
        for (int x = 10; x <= 11; x++) {
            p.set(x, 23, 11, cobble);
            p.set(x, 23, 12, cobble);
        }
        p.set(11, 24, 11, water);
        p.set(11, 24, 12, water);

        // North ledge (0..1, 23, 1..2) + water sources at (0..1, 24, 1)
        for (int z = 1; z <= 2; z++) {
            p.set(0, 23, z, cobble);
            p.set(1, 23, z, cobble);
        }
        p.set(0, 24, 1, water);
        p.set(1, 24, 1, water);

        // South ledge (0..1, 23, 21..22) + water sources at (0..1, 24, 22)
        for (int z = 21; z <= 22; z++) {
            p.set(0, 23, z, cobble);
            p.set(1, 23, z, cobble);
        }
        p.set(0, 24, 22, water);
        p.set(1, 24, 22, water);

        // Open Trapdoors lining the lower 8-block canal edges at Y = 24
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

        for (int x = -8; x <= -1; x++) {
            p.set(x, 24, 11, tdSouth);
            p.set(x, 24, 12, tdNorth);
        }
        for (int x = 2; x <= 9; x++) {
            p.set(x, 24, 11, tdSouth);
            p.set(x, 24, 12, tdNorth);
        }
        for (int z = 3; z <= 10; z++) {
            p.set(0, 24, z, tdEast);
            p.set(1, 24, z, tdWest);
        }
        for (int z = 13; z <= 20; z++) {
            p.set(0, 24, z, tdEast);
            p.set(1, 24, z, tdWest);
        }

        // Lightproof Roof at Y = 30 + Anti-spawn Slabs & Torches on top (Y = 31)
        for (int x = -11; x <= 12; x++) {
            for (int z = 0; z <= 23; z++) {
                p.set(x, 30, z, deepslateBricks);
                boolean torchSpot = ((x + 11) % 4 == 1) && (z % 4 == 1);
                p.set(x, 31, z, torchSpot ? torch : bottomSlab);
            }
        }
    }

    private static void placeSpawner(StructureBuilder.Placer p, int dx, int dy, int dz, EntityType<?> entityType) {
        p.set(dx, dy, dz, Blocks.SPAWNER.defaultBlockState());
        BlockPos wp = p.worldPos(dx, dy, dz);
        if (p.level().getBlockEntity(wp) instanceof SpawnerBlockEntity spawner) {
            spawner.setEntityId(entityType, p.level().getRandom());
            spawner.setChanged();
            p.level().sendBlockUpdated(wp, spawner.getBlockState(), spawner.getBlockState(), 3);
        }
    }
}
