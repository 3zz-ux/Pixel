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
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Pixel Farm Item:
 * Instant rustic all-Spruce & Stone-Brick Integrated Farmstead featuring:
 * - 4 irrigated crop plots (Wheat, Carrots, Potatoes, Beetroots) with covered water channels
 * - Iconic rustic Spruce Windmill Tower with wool sails & grain storage room
 * - Dual fenced Animal Pens with hay bales, water troughs & shaded shelters
 * - Composters, Beehives, flower beds & warm farmyard lanterns
 */
public class PixelFarmItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-12, 12, -3, 18, -2, 22);

    public PixelFarmItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 25, 22, 25)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.farm_features")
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
                "pixel_farm",
                "item.backpackmod.pixel_farm",
                "message.backpackmod.pixel_farm_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildIntegratedFarm
        );
    }

    private void buildIntegratedFarm(StructureBuilder.Placer p) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirtPath = Blocks.DIRT_PATH.defaultBlockState();
        BlockState cobblestone = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState strippedSpruce = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState spruceSlab = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState spruceTopSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState spruceStairs = Blocks.SPRUCE_STAIRS.defaultBlockState();
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState spruceGate = Blocks.SPRUCE_FENCE_GATE.defaultBlockState();
        BlockState spruceDoor = Blocks.SPRUCE_DOOR.defaultBlockState();
        BlockState deepslateTileStairs = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
        BlockState deepslateTileSlab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        BlockState whiteWool = Blocks.WOOL.white().defaultBlockState();
        BlockState hayBale = Blocks.HAY_BLOCK.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState wetFarmland = Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState composter = Blocks.COMPOSTER.defaultBlockState();

        // 1. Level solid earth foundation (Y = -3..-1) and clear sky above (Y = 0..18)
        for (int x = -12; x <= 12; x++) {
            for (int z = -2; z <= 22; z++) {
                for (int y = 0; y <= 18; y++) p.set(x, y, z, air);
                for (int fy = -3; fy <= -2; fy++) p.set(x, fy, z, ((x + z) % 2 == 0) ? cobblestone : dirt);
                p.set(x, -1, z, grass);
            }
        }

        // 2. Central farmyard paths (crossroads)
        for (int z = -2; z <= 14; z++) {
            for (int x = -1; x <= 1; x++) {
                p.set(x, -1, z, (x == 0 && z % 2 == 0) ? cobblestone : dirtPath);
            }
        }
        for (int x = -11; x <= 11; x++) {
            p.set(x, -1, 8, (x % 3 == 0) ? cobblestone : dirtPath);
            p.set(x, -1, 14, (x % 3 == 0) ? cobblestone : dirtPath);
        }

        // 3. Perimeter rustic fence & front wooden welcome arch (Z = 0..22, X = -12..12)
        for (int x = -12; x <= 12; x++) {
            if (Math.abs(x) > 2) {
                p.set(x, 0, 0, (Math.abs(x) % 4 == 0) ? strippedSpruce : spruceFence);
            }
            p.set(x, 0, 22, (Math.abs(x) % 4 == 0) ? strippedSpruce : spruceFence);
        }
        for (int z = 1; z <= 21; z++) {
            p.set(-12, 0, z, (z % 4 == 0) ? strippedSpruce : spruceFence);
            p.set(12, 0, z, (z % 4 == 0) ? strippedSpruce : spruceFence);
        }
        // Corner lantern posts
        int[][] cornerPosts = { { -12, 0 }, { 12, 0 }, { -12, 22 }, { 12, 22 }, { -12, 8 }, { 12, 8 }, { -12, 14 }, { 12, 14 } };
        for (int[] cp : cornerPosts) {
            p.set(cp[0], 0, cp[1], chiseledStone);
            p.set(cp[0], 1, cp[1], spruceFence);
            p.set(cp[0], 2, cp[1], lantern);
        }

        // Front Entry Archway (X = -2..2, Z = 0)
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
        p.set(-3, 0, -1, Blocks.SUNFLOWER.defaultBlockState());
        p.set(3, 0, -1, Blocks.SUNFLOWER.defaultBlockState());

        // 4. Four Irrigated Crop Plots (Wheat, Carrots, Potatoes, Beetroots)
        buildCropPlot(p, -10, -3, 2, 7, wetFarmland, water, spruceTopSlab, spruceFence, lantern,
                Blocks.WHEAT.defaultBlockState());
        buildCropPlot(p, 3, 10, 2, 7, wetFarmland, water, spruceTopSlab, spruceFence, lantern,
                Blocks.CARROTS.defaultBlockState());
        buildCropPlot(p, -10, -3, 9, 13, wetFarmland, water, spruceTopSlab, spruceFence, lantern,
                Blocks.POTATOES.defaultBlockState());
        buildCropPlot(p, 3, 10, 9, 13, wetFarmland, water, spruceTopSlab, spruceFence, lantern,
                Blocks.BEETROOTS.defaultBlockState());

        // Composters & Beehives + flowers along the front edge
        p.set(-2, 0, 8, composter);
        p.set(2, 0, 8, composter);
        p.set(-10, 0, 1, Blocks.BEEHIVE.defaultBlockState());
        p.set(-9, 0, 1, Blocks.CORNFLOWER.defaultBlockState());
        p.set(10, 0, 1, Blocks.BEEHIVE.defaultBlockState());
        p.set(9, 0, 1, Blocks.CORNFLOWER.defaultBlockState());

        // 5. Iconic Rustic Spruce Windmill Tower (X = -3..3, Z = 15..21, Y = 0..17)
        for (int x = -3; x <= 3; x++) {
            for (int z = 15; z <= 21; z++) {
                p.set(x, -1, z, stoneBricks);
                boolean corner = (Math.abs(x) == 3 && (z == 15 || z == 21));
                boolean edge = (Math.abs(x) == 3 || z == 15 || z == 21);
                if (corner) continue; // chamfered octagonal tower base!
                if (edge) {
                    for (int y = 0; y <= 4; y++) {
                        boolean pillar = (Math.abs(x) == 2 && (z == 15 || z == 21)) || (Math.abs(x) == 3 && (z == 16 || z == 20));
                        p.set(x, y, z, (y == 0 || !pillar) ? stoneBricks : strippedSpruce);
                    }
                    for (int y = 5; y <= 11; y++) {
                        boolean pillar = (Math.abs(x) == 2 && (z == 15 || z == 21)) || (Math.abs(x) == 3 && (z == 16 || z == 20));
                        p.set(x, y, z, pillar ? strippedSpruce : sprucePlanks);
                    }
                }
            }
        }
        // Windmill Front Doorway (X = 0, Z = 15)
        p.set(0, 0, 15, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 1, 15, spruceDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        p.set(0, 2, 15, chiseledStone);
        p.set(0, 3, 14, hangingLantern);
        // Windmill tower upper windows
        p.set(-3, 7, 18, Blocks.GLASS_PANE.defaultBlockState());
        p.set(3, 7, 18, Blocks.GLASS_PANE.defaultBlockState());
        p.set(0, 7, 21, Blocks.GLASS_PANE.defaultBlockState());

        // Windmill Interior Grain Storage & Workroom
        p.set(-2, 0, 17, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(-2, 0, 18, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(2, 0, 17, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        p.set(2, 0, 18, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.LEFT));
        p.set(-1, 0, 20, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(0, 0, 20, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        p.set(1, 0, 20, hayBale);
        p.set(1, 1, 20, hayBale);
        p.set(0, 4, 18, hangingLantern);

        // Windmill Pyramidal Deepslate-Tile Cap (Y = 12..17)
        for (int step = 0; step <= 3; step++) {
            int rad = 3 - step;
            int ry = 12 + step;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.abs(dx) == rad || Math.abs(dz) == rad || rad == 0) {
                        p.set(dx, ry, 18 + dz, (rad == 0) ? deepslateTileSlab : deepslateTileStairs
                                .setValue(StairBlock.FACING, dz < 0 ? Direction.SOUTH : (dz > 0 ? Direction.NORTH : (dx < 0 ? Direction.EAST : Direction.WEST)))
                                .setValue(StairBlock.HALF, Half.BOTTOM));
                    }
                }
            }
        }
        p.set(0, 16, 18, spruceFence);
        p.set(0, 17, 18, lantern);

        // Iconic 4-Blade Windmill Sails mounted on Front Face (Z = 14, hub at (0, 9, 14))
        p.set(0, 9, 15, strippedSpruce);
        p.set(0, 9, 14, chiseledStone);
        for (int arm = 1; arm <= 4; arm++) {
            // Up blade
            p.set(0, 9 + arm, 14, spruceFence);
            p.set(1, 9 + arm, 14, whiteWool);
            // Down blade
            p.set(0, 9 - arm, 14, spruceFence);
            p.set(-1, 9 - arm, 14, whiteWool);
            // Left blade
            p.set(-arm, 9, 14, spruceFence);
            p.set(-arm, 10, 14, whiteWool);
            // Right blade
            p.set(arm, 9, 14, spruceFence);
            p.set(arm, 8, 14, whiteWool);
        }

        // 6. Dual Animal Paddocks with Shaded Spruce Shelters (West: X = -11..-5, East: X = 5..11, Z = 15..21)
        buildAnimalPen(p, -11, -5, 15, 21, spruceFence, spruceGate, strippedSpruce, spruceSlab, hayBale, water, lantern, true);
        buildAnimalPen(p, 5, 11, 15, 21, spruceFence, spruceGate, strippedSpruce, spruceSlab, hayBale, water, lantern, false);
    }

    private static void buildCropPlot(
            StructureBuilder.Placer p, int x1, int x2, int z1, int z2,
            BlockState wetFarmland, BlockState water, BlockState spruceTopSlab,
            BlockState spruceFence, BlockState lantern, BlockState crop
    ) {
        int midX = (x1 + x2) / 2;
        int midZ = (z1 + z2) / 2;
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if (x == midX && z == midZ) {
                    p.set(x, -1, z, water);
                    p.set(x, 0, z, spruceTopSlab);
                    p.set(x, 1, z, spruceFence);
                    p.set(x, 2, z, lantern);
                } else {
                    p.set(x, -1, z, wetFarmland);
                    p.set(x, 0, z, crop);
                }
            }
        }
    }

    private static void buildAnimalPen(
            StructureBuilder.Placer p, int x1, int x2, int z1, int z2,
            BlockState fence, BlockState gate, BlockState pillar, BlockState slab,
            BlockState hayBale, BlockState water, BlockState lantern, boolean isWest
    ) {
        int midX = (x1 + x2) / 2;
        for (int x = x1; x <= x2; x++) {
            p.set(x, 0, z1, (x == midX) ? gate.setValue(FenceGateBlock.FACING, Direction.SOUTH) : fence);
            p.set(x, 0, z2, fence);
        }
        for (int z = z1; z <= z2; z++) {
            p.set(x1, 0, z, fence);
            p.set(x2, 0, z, fence);
        }
        // Shaded rear overhang shelter (Z = 19..21)
        int[] postX = { x1, x2 };
        for (int px : postX) {
            for (int y = 0; y <= 2; y++) {
                p.set(px, y, z2, pillar);
                p.set(px, y, z2 - 2, pillar);
            }
        }
        for (int x = x1; x <= x2; x++) {
            for (int z = z2 - 2; z <= z2; z++) {
                p.set(x, 3, z, slab);
            }
        }
        // Hay bales & water trough inside the paddock
        int hayX = isWest ? x1 + 1 : x2 - 1;
        int troughX = isWest ? x2 - 1 : x1 + 1;
        p.set(hayX, 0, z2 - 1, hayBale);
        p.set(hayX, 1, z2 - 1, hayBale);
        p.set(troughX, -1, z2 - 1, water);
        p.set(midX, 2, z2 - 1, lantern.setValue(LanternBlock.HANGING, true));
    }
}
