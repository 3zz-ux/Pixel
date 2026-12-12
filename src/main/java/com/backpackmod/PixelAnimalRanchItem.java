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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Pixel Animal Ranch Item:
 * Instant rustic timber Animal Food Farm featuring:
 * - 3 separate fenced & shaded paddocks pre-stocked with live Cows, Sheep & Chickens!
 * - Hay bales, drinking troughs & warm hanging lanterns in every pen
 * - Dedicated Butcher & Cooking Shed with Smokers, Campfire, Crafting Table & Food Storage
 */
public class PixelAnimalRanchItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-9, 9, -2, 8, 0, 17);

    public PixelAnimalRanchItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 19, 11, 18)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.animal_ranch_features")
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
                "pixel_animal_ranch",
                "item.backpackmod.pixel_animal_ranch",
                "message.backpackmod.pixel_animal_ranch_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundEvents.WOOD_PLACE },
                this::buildAnimalRanch
        );
    }

    private void buildAnimalRanch(StructureBuilder.Placer p) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirtPath = Blocks.DIRT_PATH.defaultBlockState();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState strippedSpruce = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState spruceSlab = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState spruceTopSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState spruceGate = Blocks.SPRUCE_FENCE_GATE.defaultBlockState();
        BlockState hay = Blocks.HAY_BLOCK.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

        // 1. Solid leveled pasture ground (Y = -2..-1) & clear air (Y = 0..8)
        for (int x = -9; x <= 9; x++) {
            for (int z = 0; z <= 17; z++) {
                for (int y = 0; y <= 8; y++) p.set(x, y, z, air);
                p.set(x, -2, z, dirt);
                p.set(x, -1, z, grass);
            }
        }

        // 2. Central ranch paths (crossroads)
        for (int z = 0; z <= 16; z++) {
            for (int x = -1; x <= 1; x++) {
                p.set(x, -1, z, (x == 0 && z % 3 == 0) ? cobble : dirtPath);
            }
        }
        for (int x = -8; x <= 8; x++) {
            p.set(x, -1, 9, (x % 3 == 0) ? cobble : dirtPath);
        }

        // 3. Outer perimeter fence & rustic ranch entrance gate arch (Z = 0)
        for (int x = -9; x <= 9; x++) {
            if (Math.abs(x) > 2) p.set(x, 0, 0, (Math.abs(x) % 3 == 0) ? strippedSpruce : spruceFence);
            p.set(x, 0, 17, (Math.abs(x) % 3 == 0) ? strippedSpruce : spruceFence);
        }
        for (int z = 1; z <= 16; z++) {
            p.set(-9, 0, z, (z % 4 == 0) ? strippedSpruce : spruceFence);
            p.set(9, 0, z, (z % 4 == 0) ? strippedSpruce : spruceFence);
        }
        // Entrance Arch (X = -2..2, Z = 0)
        for (int ax : new int[] { -2, 2 }) {
            p.set(ax, 0, 0, chiseledStone);
            p.set(ax, 1, 0, strippedSpruce);
            p.set(ax, 2, 0, strippedSpruce);
            p.set(ax, 3, 0, strippedSpruce);
            p.set(ax, 4, 0, lantern);
        }
        for (int ax = -2; ax <= 2; ax++) {
            p.set(ax, 4, 0, (Math.abs(ax) == 2) ? sprucePlanks : spruceTopSlab);
        }
        p.set(0, 3, 0, hangingLantern);
        // Perimeter corner lanterns
        for (int[] c : new int[][] { { -9, 0 }, { 9, 0 }, { -9, 17 }, { 9, 17 }, { -9, 9 }, { 9, 9 } }) {
            p.set(c[0], 0, c[1], chiseledStone);
            p.set(c[0], 1, c[1], spruceFence);
            p.set(c[0], 2, c[1], lantern);
        }

        // 4. Three Fenced & Shaded Paddocks
        // Paddock A: Cows (West Front: X = -8..-2, Z = 2..8)
        buildPaddock(p, -8, -2, 2, 8, Direction.EAST, spruceFence, spruceGate, strippedSpruce, spruceSlab, hay, water, hangingLantern);
        // Paddock B: Sheep (East Front: X = 2..8, Z = 2..8)
        buildPaddock(p, 2, 8, 2, 8, Direction.WEST, spruceFence, spruceGate, strippedSpruce, spruceSlab, hay, water, hangingLantern);
        // Paddock C: Chickens (West Rear: X = -8..-2, Z = 10..16)
        buildPaddock(p, -8, -2, 10, 16, Direction.EAST, spruceFence, spruceGate, strippedSpruce, spruceSlab, hay, water, hangingLantern);

        // 5. Butcher & Cooking Shed (East Rear: X = 2..8, Z = 10..16)
        for (int x = 2; x <= 8; x++) {
            for (int z = 10; z <= 16; z++) {
                p.set(x, -1, z, stoneBricks);
                boolean rim = (x == 2 || x == 8 || z == 10 || z == 16);
                boolean corner = (x == 2 || x == 8) && (z == 10 || z == 16);
                if (corner) {
                    for (int y = 0; y <= 3; y++) p.set(x, y, z, strippedSpruce);
                } else if (rim && (x == 8 || z == 16)) {
                    p.set(x, 0, z, stoneBricks);
                    p.set(x, 1, z, sprucePlanks);
                    p.set(x, 2, z, sprucePlanks);
                    p.set(x, 3, z, sprucePlanks);
                } else if (rim && z == 10 && x >= 5) {
                    p.set(x, 0, z, spruceFence);
                }
                // Sloped / flat timber roof
                p.set(x, 4, z, (x == 2 || x == 8 || z == 10 || z == 16) ? spruceSlab : sprucePlanks);
            }
        }
        p.set(5, 3, 13, hangingLantern);
        p.set(3, 3, 10, hangingLantern);

        // Cooking & Food Storage Stations inside the shed
        p.set(7, 0, 11, Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING, Direction.WEST));
        p.set(7, 0, 12, Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING, Direction.WEST));
        p.set(7, 0, 13, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(7, 0, 14, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST));
        p.set(7, 0, 15, hay);
        p.set(7, 1, 15, hay);

        // Double Chests for Meat, Leather, Wool, Eggs & Breeding Feed
        p.set(4, 0, 15, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(5, 0, 15, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(3, 0, 15, Blocks.CAMPFIRE.defaultBlockState());

        // 6. Spawn Live Starter Livestock Inside Each Paddock (tracked for /pixel undo!)
        if (p.level() instanceof ServerLevel sl) {
            // 3 Cows in Paddock A
            spawnAnimal(p, sl, EntityTypes.COW, -6, 0, 5);
            spawnAnimal(p, sl, EntityTypes.COW, -4, 0, 4);
            spawnAnimal(p, sl, EntityTypes.COW, -5, 0, 6);

            // 3 Sheep in Paddock B
            spawnAnimal(p, sl, EntityTypes.SHEEP, 4, 0, 5);
            spawnAnimal(p, sl, EntityTypes.SHEEP, 6, 0, 4);
            spawnAnimal(p, sl, EntityTypes.SHEEP, 5, 0, 6);

            // 4 Chickens in Paddock C
            spawnAnimal(p, sl, EntityTypes.CHICKEN, -6, 0, 12);
            spawnAnimal(p, sl, EntityTypes.CHICKEN, -4, 0, 12);
            spawnAnimal(p, sl, EntityTypes.CHICKEN, -6, 0, 14);
            spawnAnimal(p, sl, EntityTypes.CHICKEN, -4, 0, 14);
        }
    }

    private static void buildPaddock(
            StructureBuilder.Placer p, int x1, int x2, int z1, int z2, Direction gateSide,
            BlockState fence, BlockState gate, BlockState pillar, BlockState slab,
            BlockState hay, BlockState water, BlockState hangingLantern
    ) {
        int midZ = (z1 + z2) / 2;
        for (int x = x1; x <= x2; x++) {
            p.set(x, 0, z1, fence);
            p.set(x, 0, z2, fence);
        }
        for (int z = z1; z <= z2; z++) {
            boolean westGate = (gateSide == Direction.WEST && z == midZ);
            boolean eastGate = (gateSide == Direction.EAST && z == midZ);
            p.set(x1, 0, z, westGate ? gate.setValue(FenceGateBlock.FACING, Direction.WEST) : fence);
            p.set(x2, 0, z, eastGate ? gate.setValue(FenceGateBlock.FACING, Direction.EAST) : fence);
        }
        // Shaded rear overhang along the outer side
        int backX = (gateSide == Direction.EAST) ? x1 : x2;
        int innerX = (gateSide == Direction.EAST) ? x1 + 2 : x2 - 2;
        for (int z : new int[] { z1, z2 }) {
            for (int y = 0; y <= 2; y++) {
                p.set(backX, y, z, pillar);
                p.set(innerX, y, z, pillar);
            }
        }
        int minRoofX = Math.min(backX, innerX);
        int maxRoofX = Math.max(backX, innerX);
        for (int x = minRoofX; x <= maxRoofX; x++) {
            for (int z = z1; z <= z2; z++) {
                p.set(x, 3, z, slab);
            }
        }
        // Hay bales, water trough & warm hanging lantern
        int hayX = (gateSide == Direction.EAST) ? x1 + 1 : x2 - 1;
        p.set(hayX, 0, z1 + 1, hay);
        p.set(hayX, 1, z1 + 1, hay);
        p.set(hayX, -1, z2 - 1, water);
        p.set(hayX, 2, midZ, hangingLantern);
    }

    private static <T extends Mob> void spawnAnimal(
            StructureBuilder.Placer p, ServerLevel level, EntityType<T> type, int dx, int dy, int dz
    ) {
        T mob = type.create(level, EntitySpawnReason.STRUCTURE);
        if (mob == null) return;
        BlockPos pos = p.worldPos(dx, dy, dz);
        float yaw = p.rotateYaw(0f);
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        p.trackSpawnedEntity(mob.getUUID());
    }
}
