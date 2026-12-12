package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Pixel Storage Item (Upgraded):
 * Grand Royal Cathedral Storage Vault with gilded blackstone trims, deepslate-tile ribbed arches,
 * rear stained-glass rose window, central crafting/sorting islands, and glowing chandeliers.
 */
public class PixelStorageItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-7, 7, -3, 19, -3, 30);

    public PixelStorageItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 15, 23, 34)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.storage_features")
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
                "pixel_storage",
                "item.backpackmod.pixel_storage",
                "message.backpackmod.pixel_storage_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildStorageVault
        );
    }

    private void buildStorageVault(StructureBuilder.Placer p) {
        int halfWidth = 6;
        int length = 29;
        int height = 18;

        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState chiseledBricks = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState smoothStone = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState gildedBlackstone = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        BlockState deepslateTiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState stoneStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState();
        BlockState darkOakPlanks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState darkOakStairs = Blocks.DARK_OAK_STAIRS.defaultBlockState();
        BlockState darkOakFence = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState glowstone = Blocks.GLOWSTONE.defaultBlockState();
        BlockState ochreFroglight = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
        BlockState chain = getBlockState("chain", getBlockState("iron_chain", Blocks.IRON_BARS.defaultBlockState()));
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState redCarpet = Blocks.CARPET.red().defaultBlockState();
        BlockState yellowCarpet = Blocks.CARPET.yellow().defaultBlockState();
        BlockState purpleGlass = Blocks.STAINED_GLASS.purple().defaultBlockState();
        BlockState yellowGlass = Blocks.STAINED_GLASS.yellow().defaultBlockState();
        BlockState potFern = Blocks.POTTED_FERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState standingLantern = Blocks.LANTERN.defaultBlockState();
        BlockState darkOakDoor = Blocks.DARK_OAK_DOOR.defaultBlockState();

        // 1. Solid foundation (Y = -3 to -1) & clear interior (Y = 0 to 19)
        for (int x = -halfWidth - 1; x <= halfWidth + 1; x++) {
            for (int z = -3; z <= length + 1; z++) {
                for (int fy = -3; fy <= -1; fy++) p.set(x, fy, z, stoneBricks);
                for (int y = 0; y <= height + 1; y++) p.set(x, y, z, air);
                if (z >= 0 && z <= length) {
                    if (Math.abs(x) == 2 && z % 6 == 0) p.set(x, -1, z, gildedBlackstone);
                    else if (Math.abs(x) == 2) p.set(x, -1, z, smoothStone);
                    else if (x == 0 && z % 3 == 0) p.set(x, -1, z, chiseledBricks);
                }
            }
        }

        // 2. Central royal runner carpet (Z = 2 to 24)
        for (int z = 2; z <= 24; z++) {
            for (int x = -1; x <= 1; x++) {
                boolean border = (z == 2 || z == 24 || x == -1 || x == 1);
                p.set(x, 0, z, border ? yellowCarpet : redCarpet);
            }
        }

        // 3. Side walls with exterior stone buttresses
        for (int z = 0; z <= length; z++) {
            boolean buttress = (z % 6 == 0);
            for (int y = 0; y <= 13; y++) {
                p.set(-halfWidth, y, z, (y == 0 || y == 13) ? deepslateTiles : stoneBricks);
                p.set(halfWidth, y, z, (y == 0 || y == 13) ? deepslateTiles : stoneBricks);
                if (buttress && y <= 11) {
                    p.set(-halfWidth - 1, y, z, (y == 11) ? chiseledBricks : stoneBricks);
                    p.set(halfWidth + 1, y, z, (y == 11) ? chiseledBricks : stoneBricks);
                }
            }
        }

        // 4. Pillars & gilded chest bays along Z = 0 to 24
        int[] pillarZ = { 0, 6, 12, 18, 24 };
        for (int pz : pillarZ) {
            for (int y = 0; y <= 12; y++) {
                BlockState pState = (y == 0 || y == 12) ? gildedBlackstone
                        : ((y == 4 || y == 8) ? chiseledBricks : stoneBricks);
                p.set(-5, y, pz, pState);
                p.set(5, y, pz, pState);
            }
            if (pz > 0 && pz < 24) {
                p.set(-4, 0, pz, stoneStairs.setValue(StairBlock.FACING, Direction.EAST));
                p.set(-4, 1, pz, potFern);
                p.set(-4, 3, pz, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST));
                p.set(-4, 7, pz, standingLantern);

                p.set(4, 0, pz, stoneStairs.setValue(StairBlock.FACING, Direction.WEST));
                p.set(4, 1, pz, potFern);
                p.set(4, 3, pz, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST));
                p.set(4, 7, pz, standingLantern);
            }
        }

        // 4 bays of double chests with glowing ochre froglight dividers
        int[] bayStarts = { 1, 7, 13, 19 };
        for (int bStart : bayStarts) {
            for (int y = 0; y <= 10; y++) {
                p.set(-5, y, bStart, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.LEFT));
                p.set(-5, y, bStart + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
                p.set(-5, y, bStart + 2, ochreFroglight);
                p.set(-5, y, bStart + 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.LEFT));
                p.set(-5, y, bStart + 4, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.RIGHT));

                p.set(5, y, bStart, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
                p.set(5, y, bStart + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.LEFT));
                p.set(5, y, bStart + 2, ochreFroglight);
                p.set(5, y, bStart + 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.RIGHT));
                p.set(5, y, bStart + 4, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST).setValue(ChestBlock.TYPE, ChestType.LEFT));
            }
        }

        for (int z = 0; z <= 24; z++) {
            p.set(-5, 11, z, darkOakPlanks);
            p.set(5, 11, z, darkOakPlanks);
        }

        // 5. Gothic ribbed corbel arches with deepslate-tile outer roofing
        for (int z = -2; z <= 30; z++) {
            boolean isArchRib = (z % 6 == 0) || (z == -2) || (z == 0) || (z == length);
            BlockState ribMat = isArchRib ? stoneBricks : deepslateTiles;

            p.set(-6, 13, z, deepslateTiles);
            p.set(6, 13, z, deepslateTiles);
            p.set(-5, 13, z, ribMat);
            p.set(5, 13, z, ribMat);
            p.set(-4, 14, z, ribMat);
            p.set(4, 14, z, ribMat);
            p.set(-3, 15, z, ribMat);
            p.set(3, 15, z, ribMat);
            p.set(-2, 16, z, ribMat);
            p.set(2, 16, z, ribMat);
            p.set(-1, 17, z, ribMat);
            p.set(1, 17, z, ribMat);
            p.set(0, 18, z, ribMat);
            p.set(0, 19, z, isArchRib ? gildedBlackstone : deepslateTiles);
        }

        // 6. Hanging grand chandeliers
        int[] chandelierZ = { 6, 12, 18 };
        for (int cz : chandelierZ) {
            for (int cy = 14; cy <= 18; cy++) p.set(0, cy, cz, chain);
            p.set(0, 13, cz, glowstone);
            p.set(1, 13, cz, darkOakFence);
            p.set(-1, 13, cz, darkOakFence);
            p.set(0, 13, cz + 1, darkOakFence);
            p.set(0, 13, cz - 1, darkOakFence);
            p.set(1, 12, cz, hangingLantern);
            p.set(-1, 12, cz, hangingLantern);
            p.set(0, 12, cz + 1, hangingLantern);
            p.set(0, 12, cz - 1, hangingLantern);
        }

        // 7. Central Sorting, Crafting & Smelting Utility Islands!
        // Front island (Z = 9..10): Crafting, Anvil, Ender Chest, Smithing, Barrels
        p.set(-1, 0, 9, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(0, 0, 9, Blocks.ENDER_CHEST.defaultBlockState());
        p.set(1, 0, 9, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.NORTH));
        p.set(-1, 0, 10, Blocks.SMITHING_TABLE.defaultBlockState());
        p.set(0, 0, 10, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        p.set(1, 0, 10, Blocks.GRINDSTONE.defaultBlockState());
        p.set(0, 1, 10, standingLantern);

        // Second island (Z = 15..16): Fast Smelting Station
        p.set(-1, 0, 15, Blocks.BLAST_FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(0, 0, 15, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(1, 0, 15, Blocks.SMOKER.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH));
        p.set(-1, 0, 16, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH));
        p.set(0, 0, 16, darkOakPlanks);
        p.set(1, 0, 16, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH));
        p.set(0, 1, 16, standingLantern);

        // 8. Elevated mezzanine balcony & staircase
        for (int step = 0; step <= 3; step++) {
            int sz = 25 + step;
            int sy = step;
            for (int sx = -2; sx <= 2; sx++) {
                for (int fy = 0; fy < sy; fy++) p.set(sx, fy, sz, stoneBricks);
                p.set(sx, sy, sz, stoneStairs.setValue(StairBlock.FACING, Direction.SOUTH));
            }
        }
        for (int bx = -4; bx <= 4; bx++) {
            for (int bz = 28; bz <= 29; bz++) p.set(bx, 4, bz, darkOakPlanks);
        }
        for (int bx = -4; bx <= 4; bx++) p.set(bx, 5, 28, darkOakFence);
        p.set(-4, 6, 28, standingLantern);
        p.set(4, 6, 28, standingLantern);

        // 9. Rear cathedral wall (Z = 30) with Glowing Purple & Gold Rose Window + Library
        for (int bx = -halfWidth; bx <= halfWidth; bx++) {
            for (int by = 0; by <= 18; by++) {
                int maxGableY = 18 - Math.abs(bx);
                if (by <= maxGableY) {
                    int distSq = bx * bx + (by - 12) * (by - 12);
                    if (distSq <= 1) p.set(bx, by, 30, yellowGlass);
                    else if (distSq <= 5) p.set(bx, by, 30, purpleGlass);
                    else p.set(bx, by, 30, stoneBricks);
                }
            }
        }
        for (int bx = -2; bx <= 2; bx++) {
            for (int by = 5; by <= 7; by++) p.set(bx, by, 29, Blocks.BOOKSHELF.defaultBlockState());
        }
        p.set(0, 5, 28, Blocks.LECTERN.defaultBlockState());
        p.set(0, 8, 29, hangingLantern);

        // 10. Front entrance facade & grand gilded porch canopy
        for (int bx = -halfWidth; bx <= halfWidth; bx++) {
            for (int by = 0; by <= 18; by++) {
                int maxGableY = 18 - Math.abs(bx);
                if (by <= maxGableY) {
                    int distSq = bx * bx + (by - 11) * (by - 11);
                    if (distSq <= 4) p.set(bx, by, 0, (distSq <= 1) ? yellowGlass : purpleGlass);
                    else p.set(bx, by, 0, stoneBricks);
                }
            }
        }
        for (int ex = -1; ex <= 0; ex++) {
            for (int ey = 0; ey <= 1; ey++) p.set(ex, ey, 0, air);
            p.set(ex, 2, 0, chiseledBricks);
        }
        p.set(-1, 0, 0, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(-1, 1, 0, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
        p.set(0, 0, 0, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
        p.set(0, 1, 0, darkOakDoor.setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));

        for (int py = 0; py <= 4; py++) {
            p.set(-3, py, -2, (py == 0 || py == 4) ? gildedBlackstone : stoneBricks);
            p.set(2, py, -2, (py == 0 || py == 4) ? gildedBlackstone : stoneBricks);
        }
        p.set(-3, 5, -2, standingLantern);
        p.set(2, 5, -2, standingLantern);

        for (int pz = -2; pz <= -1; pz++) {
            for (int px = -3; px <= 2; px++) p.set(px, 5, pz, darkOakPlanks);
            p.set(-3, 6, pz, darkOakStairs.setValue(StairBlock.FACING, Direction.EAST));
            p.set(-2, 6, pz, deepslateTiles);
            p.set(-1, 6, pz, stoneStairs.setValue(StairBlock.FACING, Direction.EAST));
            p.set(0, 6, pz, stoneStairs.setValue(StairBlock.FACING, Direction.WEST));
            p.set(1, 6, pz, deepslateTiles);
            p.set(2, 6, pz, darkOakStairs.setValue(StairBlock.FACING, Direction.WEST));
        }
        p.set(-1, 4, -1, hangingLantern);
        p.set(0, 4, -1, hangingLantern);

        for (int sx = -2; sx <= 1; sx++) {
            p.set(sx, -1, -1, smoothStone);
            p.set(sx, -1, -2, smoothStone);
            p.set(sx, -1, -3, stoneStairs.setValue(StairBlock.FACING, Direction.SOUTH));
        }
    }

    private static BlockState getBlockState(String name, BlockState fallback) {
        try {
            Block b = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", name));
            if (b != null && b != Blocks.AIR) return b.defaultBlockState();
        } catch (Exception ignored) {}
        return fallback;
    }
}
