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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Grand Pixel XP Mob Trap 3.0 (Admin Spawn Edition — 16 Turbo Spawners + Sweep-Attack Platform + Indestructible):
 * - Creative / Admin Mode ONLY to place (designed for the Pixel Server Spawn!).
 * - 100% Unbreakable & Explosion-Proof for Survival/Adventure players (Creative Admins only can break/modify blocks).
 * - Raised 4-Block-Wide Sweep-Attack Killing Platform + Grand Stairs directly flush with the 2-wide Safe Strike Slit
 *   so players stand right up against the mobs and Sweeping-Edge hit the ENTIRE pile at once!
 * - 4 Auto-Fed Double Chests (216 auto-collected slots) moved cleanly to West & East wings (2 stacked double chests
 *   per side) + 6 Backup Barrels (162 slots) = 378 slots total, with ZERO chests blocking your swing reach!
 * - Built-in Safe Lava Cauldron Trash Can with closed Oak Trapdoor lid right beside the stairs.
 * - 16 Turbo Mob Spawners (6 Middle Tier + 10 Upper Tier), all tuned with 36-block activation range, faster spawn
 *   delay (5-12s), and higher spawn counts, pouring nonstop down the 100% dry 2x2 drop chute!
 */
public class PixelMobTrapItem extends Item {
    public static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-11, 12, -2, 32, 0, 23);

    public PixelMobTrapItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.creative_only")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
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
                true,  // Creative / Admin Mode ONLY!
                false, // Never consumed (Admin tool)
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundEvents.ANVIL_USE },
                PixelMobTrapItem::buildMobTrap
        );
    }

    public static void buildMobTrap(StructureBuilder.Placer p) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState deepslateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState polishedDeepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
        BlockState topSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState bottomSlab = Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState killStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH)
                .setValue(StairBlock.HALF, Half.BOTTOM);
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
        // Located at (-3, 1, 9) — one step left of the stairs for instant bow/armor disposal
        p.set(-3, 1, 9, Blocks.LAVA_CAULDRON.defaultBlockState());
        p.set(-3, 2, 9, Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.BOTTOM)
                .setValue(TrapDoorBlock.OPEN, false));
        p.set(-3, 1, 8, polishedDeepslate);

        // Mob Trap ON/OFF Power Switch Pillar right beside the Sweep Stairs (X = 4, Z = 9)
        // Clicking the lever toggles all 16 spawners ON/OFF instantly to eliminate server lag!
        p.set(4, 1, 9, polishedDeepslate);
        p.set(4, 2, 9, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true));
        p.set(4, 1, 8, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH)
                .setValue(LeverBlock.POWERED, true));
        p.set(5, 1, 8, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8));
        BlockPos signWp = p.worldPos(5, 1, 8);
        if (p.level().getBlockEntity(signWp) instanceof SignBlockEntity sign) {
            sign.updateText(t -> t
                    .setColor(DyeColor.LIME)
                    .setHasGlowingText(true)
                    .setMessage(0, Component.literal("⚡ تحكم الموب تراب"))
                    .setMessage(1, Component.literal("اضغط المفتاح للتشغيل"))
                    .setMessage(2, Component.literal("أو الإطفاء لمنع اللاق"))
                    .setMessage(3, Component.literal("16 سبونر نشط")), true);
            sign.setWaxed(true);
            sign.setChanged();
            p.level().sendBlockUpdated(signWp, sign.getBlockState(), sign.getBlockState(), 3);
        }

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
                    // Side hopper feed slots at Y = 1 & Y = 2 for West & East Stacked Double Chests!
                    if ((y == 1 || y == 2) && (x == -1 || x == 2) && (z == 11 || z == 12)) continue;
                    // Sleek solid front counter right below the strike slit (Z = 10, Y = 1..2)
                    if (y == 1 && z == 10 && (x == 0 || x == 1)) {
                        p.set(x, y, z, polishedDeepslate);
                        continue;
                    }
                    if (y == 2 && z == 10 && (x == 0 || x == 1)) {
                        p.set(x, y, z, chiseledStone);
                        continue;
                    }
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

        // 3b. GRAND RAISED SWEEP-ATTACK PLATFORM & STAIRS right flush against the Strike Slit!
        // Standing on Y = 1 platform (feet at Y = 2.0, eyes at Y = 3.62) puts your sword sweep dead-level with the
        // mobs' legs/torso at Y = 3.06..3.50 with ZERO chests blocking you -> one sweep hits ALL mobs at once!
        for (int x = -1; x <= 2; x++) {
            // Wide 4-block Stone Brick Stairs stepping up from Kill Hall floor (Z = 8, Y = 1)
            p.set(x, 1, 8, killStairs);
            // Wide 4-block Raised Killing Deck flush against the strike counter (Z = 9, Y = 1)
            p.set(x, 1, 9, (x == 0 || x == 1) ? stoneBricks : polishedDeepslate);
        }

        // 4 Auto-Fed Double Chests (216 auto-collected slots!) neatly arranged on West & East Wings!
        // West Wing Bottom Double Chest (#1) at (-2, 1, 11..12)
        p.set(-2, 1, 11, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(-2, 1, 12, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));

        // West Wing Top Double Chest (#2) at (-2, 2, 11..12) — AIR above at Y = 3 so both chests open cleanly!
        p.set(-2, 2, 11, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(-2, 2, 12, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));

        // East Wing Bottom Double Chest (#3) at (3, 1, 11..12)
        p.set(3, 1, 11, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(3, 1, 12, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        // East Wing Top Double Chest (#4) at (3, 2, 11..12) — AIR above at Y = 3 so both chests open cleanly!
        p.set(3, 2, 11, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(3, 2, 12, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        // Double-Tier Hopper Cascade (Y = 2 mob landing floor -> Y = 1 lower wing chests -> overflow to Y = 2 wing chests!)
        BlockState hopperWest = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST);
        BlockState hopperEast = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST);

        // Landing Hoppers (Y = 2): West half feeds West Wing, East half feeds East Wing!
        p.set(0, 2, 11, hopperWest);
        p.set(0, 2, 12, hopperWest);
        p.set(-1, 2, 11, hopperWest);
        p.set(-1, 2, 12, hopperWest);

        p.set(1, 2, 11, hopperEast);
        p.set(1, 2, 12, hopperEast);
        p.set(2, 2, 11, hopperEast);
        p.set(2, 2, 12, hopperEast);

        // Lower Distribution Hoppers (Y = 1): pull vertically from landing/wing hoppers into Bottom Double Chests first!
        p.set(0, 1, 11, hopperWest);
        p.set(0, 1, 12, hopperWest);
        p.set(-1, 1, 11, hopperWest);
        p.set(-1, 1, 12, hopperWest);

        p.set(1, 1, 11, hopperEast);
        p.set(1, 1, 12, hopperEast);
        p.set(2, 1, 11, hopperEast);
        p.set(2, 1, 12, hopperEast);

        // Moss Carpet on top of the 4 Landing Hoppers (Y = 3):
        // Reduces strike slit to 0.4375 blocks (blocks Cave Spiders too!) & prevents XP orbs snagging in hopper bowls!
        p.set(0, 3, 11, carpet);
        p.set(1, 3, 11, carpet);
        p.set(0, 3, 12, carpet);
        p.set(1, 3, 12, carpet);

        // 4. MIDDLE TIER — Active 6-Spawner Chamber (X = -6..7, Z = 5..18, Y = 16..22)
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

        // 6 Turbo Mob Spawners in Middle Chamber (Y = 19, slab cap at Y = 20!)
        placeSpawner(p, -3, 19, 8, EntityTypes.ZOMBIE);
        p.set(-3, 20, 8, bottomSlab);

        placeSpawner(p, 4, 19, 8, EntityTypes.SKELETON);
        p.set(4, 20, 8, bottomSlab);

        placeSpawner(p, -3, 19, 15, EntityTypes.CREEPER);
        p.set(-3, 20, 15, bottomSlab);

        placeSpawner(p, 4, 19, 15, EntityTypes.SKELETON);
        p.set(4, 20, 15, bottomSlab);

        placeSpawner(p, -3, 19, 11, EntityTypes.ZOMBIE);
        p.set(-3, 20, 11, bottomSlab);

        placeSpawner(p, 4, 19, 12, EntityTypes.CREEPER);
        p.set(4, 20, 12, bottomSlab);

        // 5. UPPER TIER — Lightproof Darkroom + 10 Turbo Upper Spawners (X = -9..10, Z = 2..21, Y = 23..32)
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
                    p.set(x, 23, z, packedIce);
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

        // Exact 8-Block Water Sources at the outer ends of all 4 canals (Y = 24)
        p.set(-8, 24, 11, water);
        p.set(-8, 24, 12, water);
        p.set(9, 24, 11, water);
        p.set(9, 24, 12, water);
        p.set(0, 24, 3, water);
        p.set(1, 24, 3, water);
        p.set(0, 24, 20, water);
        p.set(1, 24, 20, water);

        // 10 Turbo Mob Spawners in Upper Tier (Y = 27, slab cap at Y = 28, RequiredPlayerRange = 36!)
        // NW Pad
        placeSpawner(p, -6, 27, 5, EntityTypes.ZOMBIE);
        p.set(-6, 28, 5, bottomSlab);
        placeSpawner(p, -3, 27, 8, EntityTypes.SKELETON);
        p.set(-3, 28, 8, bottomSlab);
        placeSpawner(p, -6, 27, 9, EntityTypes.CREEPER);
        p.set(-6, 28, 9, bottomSlab);

        // NE Pad
        placeSpawner(p, 7, 27, 5, EntityTypes.CREEPER);
        p.set(7, 28, 5, bottomSlab);
        placeSpawner(p, 4, 27, 8, EntityTypes.ZOMBIE);
        p.set(4, 28, 8, bottomSlab);
        placeSpawner(p, 7, 27, 9, EntityTypes.SKELETON);
        p.set(7, 28, 9, bottomSlab);

        // SW Pad
        placeSpawner(p, -6, 27, 18, EntityTypes.SKELETON);
        p.set(-6, 28, 18, bottomSlab);
        placeSpawner(p, -3, 27, 15, EntityTypes.CREEPER);
        p.set(-3, 28, 15, bottomSlab);

        // SE Pad
        placeSpawner(p, 7, 27, 18, EntityTypes.ZOMBIE);
        p.set(7, 28, 18, bottomSlab);
        placeSpawner(p, 4, 27, 15, EntityTypes.CREEPER);
        p.set(4, 28, 15, bottomSlab);

        // Lightproof Roof at Y = 31 + Anti-spawn Slabs & Torches on top (Y = 32)
        for (int x = -9; x <= 10; x++) {
            for (int z = 2; z <= 21; z++) {
                p.set(x, 31, z, deepslateBricks);
                boolean torchSpot = ((x + 9) % 4 == 1) && ((z - 2) % 4 == 1);
                p.set(x, 32, z, torchSpot ? torch : bottomSlab);
            }
        }

        // 6. Register entire Mob Trap bounding box as 100% Unbreakable & Explosion-Proof (Creative Only can edit!)
        // allowMobSpawns = true so its 16 spawners stay 100% active even when embedded inside Pixel Spawn Safe-Zone,
        // and link the ON/OFF power lever + lamp so any player can pause/resume all 16 spawners cleanly!
        String boxId = p.registerProtectedBounds(BOUNDS, "Pixel Mob Trap", false, true);
        ProtectedStructureManager.registerMobTrapSwitch(boxId, p.worldPos(4, 1, 8), p.worldPos(4, 2, 9));
    }

    private static void placeSpawner(StructureBuilder.Placer p, int dx, int dy, int dz, EntityType<?> entityType) {
        p.set(dx, dy, dz, Blocks.SPAWNER.defaultBlockState());
        BlockPos wp = p.worldPos(dx, dy, dz);
        if (p.level().getBlockEntity(wp) instanceof SpawnerBlockEntity spawner) {
            spawner.setEntityId(entityType, p.level().getRandom());
            BaseSpawnerAccessor acc = (BaseSpawnerAccessor) spawner.getSpawner();
            acc.backpackmod$setRequiredPlayerRange(36);
            acc.backpackmod$setMinSpawnDelay(100);
            acc.backpackmod$setMaxSpawnDelay(240);
            acc.backpackmod$setSpawnCount(5);
            acc.backpackmod$setMaxNearbyEntities(14);
            spawner.setChanged();
            p.level().sendBlockUpdated(wp, spawner.getBlockState(), spawner.getBlockState(), 3);
        }
    }
}
