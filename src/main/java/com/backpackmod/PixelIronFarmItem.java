package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Pixel Iron Farm Item:
 * Complete, self-contained Survival Automatic Iron Golem Farm featuring:
 * - Elevated 3-Villager sleeping pod (3 beds + glass view) at Y=8 (isolated from ground)
 * - Enclosed sun-proof persistent Zombie chamber with safe sightline to scare villagers
 * - 9x9 elevated Stone-Brick spawning deck at Y=11 with full-coverage water streams
 * - 3x2 drop chute funneling Iron Golems into a ground-level Lava Blade kill chamber
 * - 6 Hoppers underneath collecting every Iron Ingot & Poppy straight into a Double Chest
 */
public class PixelIronFarmItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-5, 5, -2, 16, 0, 11);

    public PixelIronFarmItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 11, 19, 12)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.iron_farm_features")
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
                "pixel_iron_farm",
                "item.backpackmod.pixel_iron_farm",
                "message.backpackmod.pixel_iron_farm_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundEvents.IRON_GOLEM_REPAIR },
                this::buildIronFarm
        );
    }

    private void buildIronFarm(StructureBuilder.Placer p) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState polishedDeepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState ironBlock = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState smoothStoneSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState lava = Blocks.LAVA.defaultBlockState();
        BlockState torch = Blocks.TORCH.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();

        // 1. Clear airspace (Y = 0..16) and build solid ground pad (Y = -2..0)
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 11; z++) {
                for (int y = 0; y <= 16; y++) p.set(x, y, z, air);
                p.set(x, -2, z, cobble);
                p.set(x, -1, z, polishedDeepslate);
                boolean rim = (Math.abs(x) == 5 || z == 0 || z == 11);
                p.set(x, 0, z, rim ? polishedDeepslate : stoneBricks);
            }
        }
        // Perimeter corner lanterns & torches on ground
        for (int[] c : new int[][] { { -5, 0 }, { 5, 0 }, { -5, 11 }, { 5, 11 } }) {
            p.set(c[0], 1, c[1], ironBlock);
            p.set(c[0], 2, c[1], lantern);
        }

        // 2. Four Corner Support Columns rising from Y = 1..11
        for (int y = 1; y <= 11; y++) {
            p.set(-4, y, 1, polishedDeepslate);
            p.set(4, y, 1, polishedDeepslate);
            p.set(-4, y, 9, polishedDeepslate);
            p.set(4, y, 9, polishedDeepslate);
        }

        // 3. Ground-Level Glass-Walled Lava Kill Chamber & 6-Hopper Collection Bay (X = -2..2, Z = 1..4, Y = 1..11)
        // Front Double Chest at (0, 1, 0) & (-1, 1, 0)
        p.set(-1, 1, 0, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(0, 1, 0, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(1, 1, 0, Blocks.CRAFTING_TABLE.defaultBlockState());

        // 6 Hoppers under the 3x2 kill chamber (X = -1..1, Z = 1..2, Y = 1) draining into the Double Chest
        BlockState hopperNorth = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH);
        BlockState hopperWest = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST);
        p.set(-1, 1, 1, hopperNorth);
        p.set(0, 1, 1, hopperNorth);
        p.set(1, 1, 1, hopperWest); // feeds into (0, 1, 1) -> chest
        p.set(-1, 1, 2, hopperNorth);
        p.set(0, 1, 2, hopperNorth);
        p.set(1, 1, 2, hopperNorth);

        // Chute & Kill Chamber Walls around X = -2..2, Z = 0..3 from Y = 1..11
        for (int y = 1; y <= 11; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = 0; z <= 3; z++) {
                    boolean interior = (x >= -1 && x <= 1 && z >= 1 && z <= 2);
                    if (interior) continue;
                    // Front chest access at Z = 0, Y = 1..2
                    if (z == 0 && y <= 2 && x >= -1 && x <= 1) continue;
                    boolean corner = (Math.abs(x) == 2) && (z == 0 || z == 3);
                    if (corner) {
                        p.set(x, y, z, polishedDeepslate);
                    } else if (z == 0 && y >= 3 && y <= 5 && x >= -1 && x <= 1) {
                        // Glass viewing window right into the Lava Kill Chamber!
                        p.set(x, y, z, glass);
                    } else if (y <= 5 && Math.abs(x) == 2 && (z == 1 || z == 2)) {
                        p.set(x, y, z, glass);
                    } else {
                        p.set(x, y, z, stoneBricks);
                    }
                }
            }
        }
        // Oak Wall Signs at Y = 2 holding the Lava Blade safely at Y = 3 (zero item burn!)
        BlockState signNorth = Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH);
        for (int x = -1; x <= 1; x++) {
            p.set(x, 2, 2, signNorth);
            p.set(x, 2, 1, signNorth);
        }
        // Lava sources at Y = 3 (burns Iron Golem upper body; drops fall safely onto Hoppers at Y = 1)
        p.set(0, 3, 2, lava);
        p.set(0, 3, 1, lava);

        // 4. Elevated Villager Sleeping Pod (X = -2..2, Z = 4..7, Y = 7..10) + Zombie Chamber (X = -1..1, Z = 7..10, Y = 7..10)
        // Floor at Y = 7
        for (int x = -2; x <= 2; x++) {
            for (int z = 4; z <= 7; z++) {
                p.set(x, 7, z, stoneBricks);
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = 8; z <= 10; z++) {
                p.set(x, 7, z, stoneBricks);
            }
        }
        // Glass walls for Villager Pod (Y = 8..10)
        for (int y = 8; y <= 10; y++) {
            for (int x = -2; x <= 2; x++) {
                p.set(x, y, 4, (Math.abs(x) == 2) ? polishedDeepslate : glass);
                if (x != 0 || y != 9) {
                    p.set(x, y, 7, (Math.abs(x) == 2) ? polishedDeepslate : glass);
                }
            }
            for (int z = 4; z <= 7; z++) {
                p.set(-2, y, z, glass);
                p.set(2, y, z, glass);
            }
        }
        // Sightline barrier between Villagers (Z = 6) and Zombie (Z = 8) at (0, 9, 7):
        // Open bottom trapdoor blocks pathing while preserving clear scare eye-contact!
        p.set(0, 8, 7, smoothStoneSlab);
        p.set(0, 9, 7, Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
                .setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, false));

        // 3 Red Beds inside Villager Pod (X = -1, 0, 1; Foot at Z = 6, Head at Z = 5)
        BlockState bedFoot = Blocks.BED.red().defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.FOOT);
        BlockState bedHead = Blocks.BED.red().defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.HEAD);
        for (int bx = -1; bx <= 1; bx++) {
            p.set(bx, 8, 6, bedFoot);
            p.set(bx, 8, 5, bedHead);
        }
        p.set(0, 10, 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // Enclosed Zombie Pod around (0, 8..9, 8)
        for (int y = 8; y <= 10; y++) {
            p.set(-1, y, 8, glass);
            p.set(1, y, 8, glass);
            p.set(-1, y, 9, polishedDeepslate);
            p.set(0, y, 9, glass);
            p.set(1, y, 9, polishedDeepslate);
        }
        // Anti-spawn slab cap over Zombie roof extension
        for (int x = -1; x <= 1; x++) {
            p.set(x, 11, 10, smoothStoneSlab);
        }

        // 5. Elevated 9x9 Iron Golem Spawning Deck (X = -4..4, Z = 1..9, Floor at Y = 11, Water at Y = 12)
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 10; z++) {
                boolean chuteHole = (x >= -1 && x <= 1 && z >= 1 && z <= 2);
                if (!chuteHole) {
                    p.set(x, 11, z, (Math.abs(x) == 5 || z == 0 || z == 10) ? polishedDeepslate : stoneBricks);
                }
                boolean outerWall = (Math.abs(x) == 5 || z == 0 || z == 10);
                if (outerWall) {
                    boolean corner = (Math.abs(x) == 5 && (z == 0 || z == 10));
                    p.set(x, 12, z, corner ? ironBlock : stoneBricks);
                    p.set(x, 13, z, corner ? polishedDeepslate : glass);
                    p.set(x, 14, z, corner ? ironBlock : polishedDeepslate);
                    // Bottom slabs all around top rim so golems NEVER spawn on top of the walls!
                    p.set(x, 15, z, smoothStoneSlab);
                }
            }
        }
        // Corner torches on the rim posts for clean night lighting
        p.set(-5, 15, 0, lantern);
        p.set(5, 15, 0, lantern);
        p.set(-5, 15, 10, lantern);
        p.set(5, 15, 10, lantern);

        // Full-coverage Water Streams on Y = 12 pushing every Golem straight into the 3x2 chute!
        // Back wall Z = 9 water sources flow 8 blocks North to Z = 2
        for (int x = -4; x <= 4; x++) {
            p.set(x, 12, 9, water);
        }
        // Front side-wing water sources push golems from X = -4..-2 and X = 2..4 into the center chute (X = -1..1)
        p.set(-4, 12, 1, water);
        p.set(4, 12, 1, water);
        p.set(-4, 12, 2, water);
        p.set(4, 12, 2, water);

        // Ground lighting torches inside base
        p.set(-3, 1, 5, torch);
        p.set(3, 1, 5, torch);

        // 6. Spawn 3 Persistent Villagers + 1 Sun-Safe Persistent Zombie (tracked for /pixel undo!)
        if (p.level() instanceof ServerLevel sl) {
            for (int vx = -1; vx <= 1; vx++) {
                Villager v = EntityTypes.VILLAGER.create(sl, EntitySpawnReason.STRUCTURE);
                if (v != null) {
                    BlockPos vp = p.worldPos(vx, 8, 5);
                    v.snapTo(vp.getX() + 0.5, vp.getY() + 0.6, vp.getZ() + 0.5, p.rotateYaw(0f), 0f);
                    v.setPersistenceRequired();
                    sl.addFreshEntity(v);
                    p.trackSpawnedEntity(v.getUUID());
                }
            }
            Zombie zmb = EntityTypes.ZOMBIE.create(sl, EntitySpawnReason.STRUCTURE);
            if (zmb != null) {
                BlockPos zp = p.worldPos(0, 8, 8);
                zmb.snapTo(zp.getX() + 0.5, zp.getY(), zp.getZ() + 0.5, p.rotateYaw(180f), 0f);
                zmb.setPersistenceRequired();
                zmb.setCustomName(Component.literal("Iron Guard"));
                zmb.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                zmb.setDropChance(EquipmentSlot.HEAD, 0.0f);
                sl.addFreshEntity(zmb);
                p.trackSpawnedEntity(zmb.getUUID());
            }
        }
    }
}
