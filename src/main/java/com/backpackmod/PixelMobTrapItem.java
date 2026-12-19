package com.backpackmod;

import com.backpackmod.mixin.BaseSpawnerAccessor;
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
import net.minecraft.world.level.block.FenceGateBlock;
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
 * Grand Pixel XP Mob Trap 2.0 (8-Spawner Dual-Tier Dry-Chute Edition — 24 x 35 x 24):
 * - Ground Floor Kill & Mega-Storage Hall (Y = -2..6):
 *     * 100% BONE-DRY drop chute landing on 4 Hoppers (Y = 2) topped with Gray Carpet (Y = 3).
 *     * Raised 0.4375-block Safe Strike Slit (Carpet at Y=3.0625 + Top Slab at Y=3.5..4.0 + Tinted Glass at Y=4):
 *       Blocks 100% of Creeper line-of-sight (ZERO explosions!), Baby Zombies, Spiders, AND Cave Spiders!
 *     * 4 Auto-Fed Double Chests (216 auto-collected slots) + 6 Backup Barrels (162 slots) = 378 slots total!
 *     * Built-in Safe Lava Cauldron Trash Can with Trapdoor Lid right next to the chests!
 * - Middle Tier (Y = 16..22):
 *     * 4 Mob Spawners (Zombie, 2x Skeleton, Creeper) with RequiredPlayerRange = 32 blocks!
 *     * Packed-Ice inward water floor stopped 100% cleanly by 4 Open Fence Gates inside the 2x2 chute (ZERO water drop!).
 * - Upper Tier (Y = 23..32):
 *     * 4 MORE Mob Spawners (Zombie, Skeleton, 2x Creeper) with RequiredPlayerRange = 32 blocks!
 *     * Exact 8-block Packed-Ice water canals with open trapdoors 1 block ABOVE the water (zero blockage!)
 *       + 4 Open Fence Gates at the chute lip so mobs plummet 21+ blocks straight to 1-Hit Kill with ZERO water!
 */
public class PixelMobTrapItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-11, 12, -2, 32, 0, 23);

    public PixelMobTrapItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 24, 35, 24)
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
        BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
        BlockState topSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState bottomSlab = Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState torch = Blocks.TORCH.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState glass = Blocks.TINTED_GLASS.defaultBlockState();
        BlockState carpet = Blocks.MOSS_CARPET.defaultBlockState();
        BlockState openGate = Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, true);

        // 1. Clear full 24x33x24 footprint
        for (int x = -11; x <= 12; x++) {
            for (int z = 0; z <= 23; z++) {
                for (int y = 0; y <= 32; y++) p.set(x, y, z, air);
            }
        }

        // 2. Grand Armored Ground-Floor Kill & Mega-Storage Hall (X = -7..8, Z = 4..19, Y = -2..6)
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
                    // Wide arched front entrance (X = 0..1, Z = 5, Y = 1..3)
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

        // 6 Backup storage barrels along east wall
        for (int z = 9; z <= 14; z++) {
            p.set(6, 1, z, Blocks.BARREL.defaultBlockState());
        }

        // Safe Lava Cauldron Trash Can (with closed Oak Trapdoor lid so you never step in!)
        // Located at (-2, 1, 9) — one step left of the kill window for instant bow/armor disposal
        p.set(-2, 1, 9, Blocks.LAVA_CAULDRON.defaultBlockState());
        p.set(-2, 2, 9, Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.BOTTOM)
                .setValue(TrapDoorBlock.OPEN, false));
        p.set(-3, 1, 9, polishedDeepslate);

        // Exterior base perimeter torches
        p.set(-7, 1, 4, torch);
        p.set(8, 1, 4, torch);
        p.set(-7, 1, 19, torch);
        p.set(8, 1, 19, torch);

        // 3. Central 2x2 Reinforced Drop Chute (X = 0..1, Z = 11..12) rising from Y = 1 to Y = 23
        // Opened at Middle Spawner Chamber (Y = 17..21)
        for (int y = 1; y <= 23; y++) {
            if (y >= 17 && y <= 21) continue; // open inside Middle Spawner Chamber!
            for (int x = -1; x <= 2; x++) {
                for (int z = 10; z <= 13; z++) {
                    boolean inside = (x == 0 || x == 1) && (z == 11 || z == 12);
                    if (inside) continue;
                    boolean corner = (x == -1 || x == 2) && (z == 10 || z == 13);
                    // Front chest slots at Y = 1 & Y = 2
                    if ((y == 1 || y == 2) && z == 10 && (x == 0 || x == 1)) continue;
                    // Side hopper feed slots at Y = 1 for West & East Mega Double Chests
                    if (y == 1 && (x == -1 || x == 2) && (z == 11 || z == 12)) continue;
                    // Raised Safe Strike Slit at Y = 3 (Top Slab -> 0.4375-block gap over carpet!)
                    // 100% blocks Creeper line of sight (ZERO explosions!), Baby Zombies, Spiders & Cave Spiders!
                    if (y == 3 && z == 10 && (x == 0 || x == 1)) {
                        p.set(x, y, z, topSlab);
                        continue;
                    }
                    // Tinted Glass viewing window at Y = 4 (zero light leak!)
                    if (y == 4 && z == 10 && (x == 0 || x == 1)) {
                        p.set(x, y, z, glass);
                        continue;
                    }
                    p.set(x, y, z, corner ? deepslateBricks : ((y % 4 == 0) ? chiseledStone : stoneBricks));
                }
            }
        }

        // 4 Auto-Fed Double Chests (216 auto-collected slots!) + Hoppers + Cave-Spider-Proof Carpet Floor
        // Front Bottom Double Chest (#1) at (0..1, 1, 10) — NORTH clockwise is EAST (+X), so X=0 is LEFT, X=1 is RIGHT!
        p.set(0, 1, 10, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(1, 1, 10, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        // Front Top Double Chest (#2) at (0..1, 2, 10) — opens cleanly beneath Top Slab!
        p.set(0, 2, 10, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(1, 2, 10, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        // West Wing Double Chest (#3) at (-2, 1, 11..12) — WEST clockwise is NORTH (-Z), so Z=12 is LEFT, Z=11 is RIGHT!
        p.set(-2, 1, 11, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(-2, 1, 12, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));

        // East Wing Double Chest (#4) at (3, 1, 11..12) — EAST clockwise is SOUTH (+Z), so Z=11 is LEFT, Z=12 is RIGHT!
        p.set(3, 1, 11, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(3, 1, 12, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        // Hoppers at Y = 2 (mob landing floor) + Y = 1 (cascade drain into all 4 Double Chests!)
        BlockState hopperNorth = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH);
        BlockState hopperWest = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST);
        BlockState hopperEast = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST);

        // Landing Hoppers (Y = 2): point NORTH so if lower wing chests fill, overflow cascades to Front Top Chest!
        p.set(0, 2, 11, hopperNorth);
        p.set(1, 2, 11, hopperNorth);
        p.set(0, 2, 12, hopperNorth);
        p.set(1, 2, 12, hopperNorth);

        // Lower Distribution Hoppers (Y = 1): pull from landing hoppers into Bottom Front, West, and East Double Chests!
        p.set(0, 1, 11, hopperNorth);
        p.set(1, 1, 11, hopperNorth);
        p.set(0, 1, 12, hopperWest);
        p.set(-1, 1, 12, hopperWest);
        p.set(-1, 1, 11, polishedDeepslate);
        p.set(1, 1, 12, hopperEast);
        p.set(2, 1, 12, hopperEast);
        p.set(2, 1, 11, polishedDeepslate);

        // Gray Carpet on top of the 4 Landing Hoppers (Y = 3):
        // Reduces strike slit to 0.4375 blocks (blocks Cave Spiders too!) & prevents XP orbs snagging in hopper bowls!
        p.set(0, 3, 11, carpet);
        p.set(1, 3, 11, carpet);
        p.set(0, 3, 12, carpet);
        p.set(1, 3, 12, carpet);

        // 4. MIDDLE TIER — Active 4-Spawner Chamber (X = -6..7, Z = 5..18, Y = 16..22)
        // Packed-Ice floor at Y = 16, water flows inward at Y = 17, 4 Open Fence Gates at (0..1, 17, 11..12) stop 100% of water!
        for (int x = -6; x <= 7; x++) {
            for (int z = 5; z <= 18; z++) {
                boolean chuteHole = (x == 0 || x == 1) && (z == 11 || z == 12);
                boolean innerFloor = (x >= -5 && x <= 6 && z >= 6 && z <= 17);
                if (!chuteHole) {
                    p.set(x, 16, z, innerFloor ? packedIce : deepslateBricks);
                    p.set(x, 22, z, deepslateBricks); // solid lightproof ceiling
                }
            }
        }
        // Lightproof outer walls of Middle Spawner Chamber (Y = 17..21)
        for (int y = 17; y <= 21; y++) {
            for (int x = -6; x <= 7; x++) {
                for (int z = 5; z <= 18; z++) {
                    boolean edge = (x == -6 || x == 7 || z == 5 || z == 18);
                    if (!edge) continue;
                    boolean corner = (x == -6 || x == 7) && (z == 5 || z == 18);
                    p.set(x, y, z, corner ? polishedDeepslate : deepslateBricks);
                }
            }
        }
        // Place 4 Open Fence Gates inside the 2x2 chute at Y = 17 BEFORE placing water -> ZERO water leaks down!
        p.set(0, 17, 11, openGate);
        p.set(1, 17, 11, openGate);
        p.set(0, 17, 12, openGate);
        p.set(1, 17, 12, openGate);

        // Raised outer water ledge (X = -5, 6 or Z = 6, 17) at Y = 17 with water sources at Y = 18 pushing smoothly inward!
        for (int x = -5; x <= 6; x++) {
            for (int z = 6; z <= 17; z++) {
                boolean outerRing = (x == -5 || x == 6 || z == 6 || z == 17);
                if (outerRing) {
                    p.set(x, 17, z, stoneBricks);
                    p.set(x, 18, z, water);
                }
            }
        }

        // 4 Real Mob Spawners in Middle Chamber (Y = 19, RequiredPlayerRange = 32, slab cap at Y = 20!)
        placeSpawner(p, -3, 19, 8, EntityTypes.ZOMBIE);
        p.set(-3, 20, 8, bottomSlab);

        placeSpawner(p, 4, 19, 8, EntityTypes.SKELETON);
        p.set(4, 20, 8, bottomSlab);

        placeSpawner(p, -3, 19, 15, EntityTypes.CREEPER);
        p.set(-3, 20, 15, bottomSlab);

        placeSpawner(p, 4, 19, 15, EntityTypes.SKELETON);
        p.set(4, 20, 15, bottomSlab);

        // 5. UPPER TIER — Lightproof Darkroom + 4 Upper Spawners (X = -9..10, Z = 2..21, Y = 23..32)
        // Exact 8-block Packed-Ice Water Canals (X = -8..-1, X = 2..9, Z = 3..10, Z = 13..20)
        // Water at Y = 24 flows EXACTLY 8 blocks and stops right at the 2x2 chute!
        // Open Trapdoors sit at Y = 25 (1 full block ABOVE the water!) so NOTHING blocks the water!
        for (int x = -9; x <= 10; x++) {
            for (int z = 2; z <= 21; z++) {
                boolean chuteHole = (x == 0 || x == 1) && (z == 11 || z == 12);
                if (chuteHole) continue;
                boolean inCross = (x == 0 || x == 1 || z == 11 || z == 12);
                boolean outerWall = (x == -9 || x == 10 || z == 2 || z == 21);
                if (inCross && !outerWall) {
                    p.set(x, 23, z, packedIce); // fast Packed-Ice canal floor!
                } else {
                    p.set(x, 23, z, deepslateBricks);
                }
            }
        }
        // Tall solid outer walls (Y = 24..31)
        for (int y = 24; y <= 31; y++) {
            for (int x = -9; x <= 10; x++) {
                for (int z = 2; z <= 21; z++) {
                    boolean outerWall = (x == -9 || x == 10 || z == 2 || z == 21);
                    if (!outerWall) continue;
                    boolean corner = (x == -9 || x == 10) && (z == 2 || z == 21);
                    p.set(x, y, z, corner ? deepslateBricks : ((y == 31) ? polishedDeepslate : stoneBricks));
                }
            }
        }

        // Four 8x8 Spawning Pads at Y = 25 (solid cobble base at Y = 24, stone brick floor at Y = 25)
        for (int x = -8; x <= 9; x++) {
            for (int z = 3; z <= 20; z++) {
                if (x == 0 || x == 1 || z == 11 || z == 12) continue;
                p.set(x, 24, z, cobble);
                p.set(x, 25, z, stoneBricks);
            }
        }

        // Open Fence Gates at the Upper Chute Lip (Y = 24) as double leak-proof insurance!
        p.set(0, 24, 11, openGate);
        p.set(1, 24, 11, openGate);
        p.set(0, 24, 12, openGate);
        p.set(1, 24, 12, openGate);

        // Open Trapdoors lining ALL 4 canals at Y = 25 (flush with pads, 1 full block ABOVE the Y = 24 water!)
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
            p.set(x, 25, 11, tdSouth);
            p.set(x, 25, 12, tdNorth);
        }
        for (int x = 2; x <= 9; x++) {
            p.set(x, 25, 11, tdSouth);
            p.set(x, 25, 12, tdNorth);
        }
        for (int z = 3; z <= 10; z++) {
            p.set(0, 25, z, tdEast);
            p.set(1, 25, z, tdWest);
        }
        for (int z = 13; z <= 20; z++) {
            p.set(0, 25, z, tdEast);
            p.set(1, 25, z, tdWest);
        }

        // Place Exact 8-Block Water Sources at the outer ends of all 4 canals (Y = 24) AFTER walls/trapdoors/gates!
        // West canal (-8..-1): sources at (-8, 24, 11..12) -> flows 8 blocks cleanly to (-1, 24, 11..12)!
        p.set(-8, 24, 11, water);
        p.set(-8, 24, 12, water);
        // East canal (9..2): sources at (9, 24, 11..12) -> flows 8 blocks cleanly to (2, 24, 11..12)!
        p.set(9, 24, 11, water);
        p.set(9, 24, 12, water);
        // North canal (3..10): sources at (0..1, 24, 3) -> flows 8 blocks cleanly to (0..1, 24, 10)!
        p.set(0, 24, 3, water);
        p.set(1, 24, 3, water);
        // South canal (20..13): sources at (0..1, 24, 20) -> flows 8 blocks cleanly to (0..1, 24, 13)!
        p.set(0, 24, 20, water);
        p.set(1, 24, 20, water);

        // 4 Real Mob Spawners in Upper Tier (Y = 27, RequiredPlayerRange = 32, slab cap at Y = 28!)
        // Distance from Kill Hall player (0, 1, 9) is ~27 blocks -> ALL 8 spawners stay 100% active nonstop!
        placeSpawner(p, -4, 27, 7, EntityTypes.ZOMBIE);
        p.set(-4, 28, 7, bottomSlab);

        placeSpawner(p, 5, 27, 7, EntityTypes.CREEPER);
        p.set(5, 28, 7, bottomSlab);

        placeSpawner(p, -4, 27, 16, EntityTypes.SKELETON);
        p.set(-4, 28, 16, bottomSlab);

        placeSpawner(p, 5, 27, 16, EntityTypes.CREEPER);
        p.set(5, 28, 16, bottomSlab);

        // Lightproof Roof at Y = 31 + Anti-spawn Slabs & Torches on top (Y = 32)
        for (int x = -9; x <= 10; x++) {
            for (int z = 2; z <= 21; z++) {
                p.set(x, 31, z, deepslateBricks);
                boolean torchSpot = ((x + 9) % 4 == 1) && ((z - 2) % 4 == 1);
                p.set(x, 32, z, torchSpot ? torch : bottomSlab);
            }
        }
    }

    private static void placeSpawner(StructureBuilder.Placer p, int dx, int dy, int dz, EntityType<?> entityType) {
        p.set(dx, dy, dz, Blocks.SPAWNER.defaultBlockState());
        BlockPos wp = p.worldPos(dx, dy, dz);
        if (p.level().getBlockEntity(wp) instanceof SpawnerBlockEntity spawner) {
            spawner.setEntityId(entityType, p.level().getRandom());
            ((BaseSpawnerAccessor) spawner.getSpawner()).backpackmod$setRequiredPlayerRange(32);
            spawner.setChanged();
            p.level().sendBlockUpdated(wp, spawner.getBlockState(), spawner.getBlockState(), 3);
        }
    }
}
