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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Pixel Portal Item (Upgraded):
 * Grand Pagoda Torii Nether Sanctuary with gilded blackstone trims, twin soul-fire braziers,
 * tranquil water koi basins with flowering azalea gardens, sweeping deepslate-tile roofs,
 * and a levitating amethyst crystal finial.
 */
public class PixelPortalItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-8, 8, -2, 18, -5, 5);

    public PixelPortalItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 17, 21, 11)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.portal_features")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_rotate")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_confirm_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return StructureBuilder.placeStructure(
                ctx,
                "pixel_portal",
                "item.backpackmod.pixel_portal",
                "message.backpackmod.pixel_portal_built",
                BOUNDS,
                false,
                true,
                new SoundEvent[] { SoundEvents.PORTAL_TRIGGER, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildGrandPagodaPortal
        );
    }

    private void buildGrandPagodaPortal(StructureBuilder.Placer p) {
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState mossyBricks = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState gildedBlackstone = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        BlockState stoneWall = Blocks.STONE_BRICK_WALL.defaultBlockState();
        BlockState stoneStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState();

        BlockState deepslateTiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState deepslateTileStairs = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
        BlockState deepslateTileSlab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        BlockState deepslateWall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();

        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState cryingObsidian = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X);
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState soulCampfire = Blocks.SOUL_CAMPFIRE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();

        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState hangingSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState chain = getBlockState("iron_chain", getBlockState("chain", Blocks.IRON_BARS.defaultBlockState()));
        BlockState azalea = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. Clear space
        for (int x = -8; x <= 8; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 0; y <= 18; y++) p.set(x, y, z, air);
            }
        }

        // 2. Solid sanctuary plinth + twin koi water basins on sides
        for (int x = -7; x <= 7; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int fy = -2; fy <= -1; fy++) p.set(x, fy, z, deepslateTiles);
                if (Math.abs(x) <= 6 && Math.abs(z) <= 3) {
                    boolean border = (Math.abs(x) == 6 || Math.abs(z) == 3);
                    boolean koiBasin = (Math.abs(x) == 5 && Math.abs(z) <= 1);
                    if (koiBasin) {
                        p.set(x, 0, z, water);
                    } else {
                        p.set(x, 0, z, border ? stoneBricks : deepslateTiles);
                    }
                } else {
                    p.set(x, -1, z, mossyBricks);
                }
            }
        }

        // Front & rear 5-wide stone approach steps
        for (int sx = -2; sx <= 2; sx++) {
            p.set(sx, 0, -4, stoneStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
            p.set(sx, 0, 4, stoneStairs.setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }

        // Twin Soul-Fire Braziers flanking front entrance + rear corner soul lantern shrines
        p.set(-4, 1, -3, gildedBlackstone);
        p.set(-4, 2, -3, soulCampfire);
        p.set(4, 1, -3, gildedBlackstone);
        p.set(4, 2, -3, soulCampfire);

        int[][] rearShrines = { { -5, 3 }, { 5, 3 }, { -6, -3 }, { 6, -3 } };
        for (int[] c : rearShrines) {
            p.set(c[0], 1, c[1], chiseledStone);
            p.set(c[0], 2, c[1], stoneWall);
            p.set(c[0], 3, c[1], soulLantern);
        }

        // Lush azalea shrine garden accents
        p.set(-6, 1, -1, azalea);
        p.set(-6, 1, 1, azalea);
        p.set(6, 1, -1, azalea);
        p.set(6, 1, 1, azalea);

        // 3. Ornate Obsidian & Crying Obsidian Portal Frame
        p.set(-2, 1, 0, obsidian);
        p.set(-1, 1, 0, cryingObsidian);
        p.set(0, 1, 0, obsidian);
        p.set(1, 1, 0, cryingObsidian);
        p.set(2, 1, 0, obsidian);

        for (int y = 2; y <= 6; y++) {
            p.set(-2, y, 0, (y % 2 == 0) ? cryingObsidian : obsidian);
            p.set(2, y, 0, (y % 2 == 1) ? cryingObsidian : obsidian);
        }
        p.set(-2, 7, 0, obsidian);
        p.set(-1, 7, 0, cryingObsidian);
        p.set(0, 7, 0, obsidian);
        p.set(1, 7, 0, cryingObsidian);
        p.set(2, 7, 0, obsidian);

        for (int x = -1; x <= 1; x++) {
            for (int y = 2; y <= 6; y++) p.set(x, y, 0, portal);
        }

        // 4. Grand Flanking Gilded Torii Shrine Pillars
        for (int y = 1; y <= 8; y++) {
            for (int z = -1; z <= 1; z++) {
                BlockState mat = (y == 1 || y == 8) ? gildedBlackstone : ((y % 3 == 0) ? mossyBricks : deepslateTiles);
                p.set(-3, y, z, mat);
                p.set(-4, y, z, mat);
                p.set(3, y, z, mat);
                p.set(4, y, z, mat);
            }
        }
        for (int y = 1; y <= 4; y++) {
            p.set(-5, y, 0, deepslateWall);
            p.set(5, y, 0, deepslateWall);
        }

        // Hanging chains with glowing soul lanterns
        for (int sx : new int[] { -3, 3 }) {
            for (int sz : new int[] { -2, 2 }) {
                p.set(sx, 6, sz, chain);
                p.set(sx, 5, sz, hangingSoulLantern);
            }
        }

        // 5. Lower sweeping Deepslate-Tile Pagoda Roof (Y = 8 to 10)
        for (int x = -6; x <= 6; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) >= 2 || Math.abs(z) >= 1) p.set(x, 8, z, deepslateTiles);
            }
        }
        for (int x = -5; x <= 5; x++) {
            p.set(x, 9, -2, deepslateTileStairs.setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM));
            p.set(x, 9, 2, deepslateTileStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        for (int z = -2; z <= 2; z++) {
            p.set(-6, 9, z, deepslateTileStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
            p.set(6, 9, z, deepslateTileStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        }

        // Upturned oriental corner horns + hanging soul lanterns
        p.set(-7, 10, -3, deepslateTileStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(7, 10, -3, deepslateTileStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(-7, 10, 3, deepslateTileStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(7, 10, 3, deepslateTileStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(-7, 9, -3, hangingSoulLantern);
        p.set(7, 9, -3, hangingSoulLantern);
        p.set(-7, 9, 3, hangingSoulLantern);
        p.set(7, 9, 3, hangingSoulLantern);

        // 6. Upper Gilded Shrine Pavilion
        for (int y = 10; y <= 12; y++) {
            p.set(-3, y, 0, gildedBlackstone);
            p.set(-2, y, 0, stoneBricks);
            p.set(0, y, 0, (y == 11) ? amethyst : cryingObsidian);
            p.set(2, y, 0, stoneBricks);
            p.set(3, y, 0, gildedBlackstone);
        }
        p.set(0, 11, -1, soulLantern);
        p.set(0, 11, 1, soulLantern);

        // 7. Upper Pagoda Roof & Levitating Amethyst Crystal Finial
        for (int x = -5; x <= 5; x++) {
            for (int z = -2; z <= 2; z++) p.set(x, 13, z, deepslateTiles);
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -1; z <= 1; z++) p.set(x, 14, z, deepslateTiles);
        }
        for (int x = -3; x <= 3; x++) p.set(x, 15, 0, deepslateTileSlab);
        p.set(-4, 15, 0, deepslateTileStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(4, 15, 0, deepslateTileStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 16, 0, amethyst);
        p.set(0, 17, 0, soulLantern);
    }

    private static BlockState getBlockState(String name, BlockState fallback) {
        try {
            Block b = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", name));
            if (b != null && b != Blocks.AIR) return b.defaultBlockState();
        } catch (Exception ignored) {}
        return fallback;
    }
}
