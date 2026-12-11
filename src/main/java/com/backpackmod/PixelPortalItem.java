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
 * Pixel Portal Item:
 * Grand Japanese Pagoda Torii Nether Portal Shrine with player-facing rotation,
 * double-click confirmation, protected-block safety, and /pixel undo support.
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
        BlockState stoneWall = Blocks.STONE_BRICK_WALL.defaultBlockState();
        BlockState stoneStairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState();

        BlockState deepslateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState deepslateStairs = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
        BlockState deepslateSlab = Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState();
        BlockState deepslateWall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();

        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState cryingObsidian = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X);

        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState hangingSoulLantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState chain = getBlockState("iron_chain", getBlockState("chain", Blocks.IRON_BARS.defaultBlockState()));
        BlockState azalea = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. Clear space
        for (int x = -8; x <= 8; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 0; y <= 18; y++) {
                    p.set(x, y, z, air);
                }
            }
        }

        // 2. Solid foundation & plinth
        for (int x = -6; x <= 6; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int fy = -2; fy <= -1; fy++) {
                    p.set(x, fy, z, deepslateBricks);
                }
                boolean border = (Math.abs(x) == 6 || Math.abs(z) == 3);
                p.set(x, 0, z, border ? stoneBricks : deepslateBricks);
            }
        }

        // Front 5-wide stone approach steps climbing South (+Z) onto plinth
        for (int sx = -2; sx <= 2; sx++) {
            p.set(sx, 0, -4, stoneStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }

        // 4 corner pedestals with soul lanterns
        int[][] corners = { { -5, -3 }, { 5, -3 }, { -5, 3 }, { 5, 3 } };
        for (int[] c : corners) {
            int cx = c[0], cz = c[1];
            p.set(cx, 1, cz, chiseledStone);
            p.set(cx, 2, cz, stoneWall);
            p.set(cx, 3, cz, soulLantern);
        }

        p.set(-6, 1, -2, azalea);
        p.set(6, 1, -2, azalea);
        p.set(-6, 1, 2, azalea);
        p.set(6, 1, 2, azalea);

        // 3. Ornate Obsidian & Crying Obsidian Nether Portal Frame
        p.set(-2, 1, 0, obsidian);
        p.set(-1, 1, 0, cryingObsidian);
        p.set(0, 1, 0, obsidian);
        p.set(1, 1, 0, cryingObsidian);
        p.set(2, 1, 0, obsidian);

        p.set(-2, 2, 0, cryingObsidian);
        p.set(-2, 3, 0, obsidian);
        p.set(-2, 4, 0, cryingObsidian);
        p.set(-2, 5, 0, obsidian);
        p.set(-2, 6, 0, cryingObsidian);

        p.set(2, 2, 0, obsidian);
        p.set(2, 3, 0, cryingObsidian);
        p.set(2, 4, 0, obsidian);
        p.set(2, 5, 0, cryingObsidian);
        p.set(2, 6, 0, obsidian);

        p.set(-2, 7, 0, obsidian);
        p.set(-1, 7, 0, cryingObsidian);
        p.set(0, 7, 0, obsidian);
        p.set(1, 7, 0, cryingObsidian);
        p.set(2, 7, 0, obsidian);

        for (int x = -1; x <= 1; x++) {
            for (int y = 2; y <= 6; y++) {
                p.set(x, y, 0, portal);
            }
        }

        // 4. Grand Flanking Torii Shrine Pillars
        for (int y = 1; y <= 8; y++) {
            for (int z = -1; z <= 1; z++) {
                BlockState mat = (y == 1 || y == 8) ? chiseledStone : ((y % 3 == 0) ? mossyBricks : deepslateBricks);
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

        // Hanging chains with soul lanterns
        p.set(-3, 6, -2, chain);
        p.set(-3, 5, -2, hangingSoulLantern);
        p.set(3, 6, -2, chain);
        p.set(3, 5, -2, hangingSoulLantern);
        p.set(-3, 6, 2, chain);
        p.set(-3, 5, 2, hangingSoulLantern);
        p.set(3, 6, 2, chain);
        p.set(3, 5, 2, hangingSoulLantern);

        // 5. Lower sweeping Pagoda roof (Y = 8 to 10)
        for (int x = -6; x <= 6; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) >= 2 || Math.abs(z) >= 1) {
                    p.set(x, 8, z, deepslateBricks);
                }
            }
        }

        for (int x = -5; x <= 5; x++) {
            p.set(x, 9, -2, deepslateStairs.setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM));
            p.set(x, 9, 2, deepslateStairs.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        for (int z = -2; z <= 2; z++) {
            p.set(-6, 9, z, deepslateStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
            p.set(6, 9, z, deepslateStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        }

        // Upturned oriental horns at corners
        p.set(-7, 10, -3, deepslateStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(7, 10, -3, deepslateStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(-7, 10, 3, deepslateStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(7, 10, 3, deepslateStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));

        p.set(-7, 9, -3, hangingSoulLantern);
        p.set(7, 9, -3, hangingSoulLantern);
        p.set(-7, 9, 3, hangingSoulLantern);
        p.set(7, 9, 3, hangingSoulLantern);

        // 6. Upper shrine pavilion
        for (int y = 10; y <= 12; y++) {
            p.set(-3, y, 0, chiseledStone);
            p.set(-2, y, 0, stoneBricks);
            p.set(0, y, 0, (y == 11) ? cryingObsidian : stoneBricks);
            p.set(2, y, 0, stoneBricks);
            p.set(3, y, 0, chiseledStone);
        }
        p.set(0, 11, -1, lantern);
        p.set(0, 11, 1, lantern);

        // 7. Upper Pagoda roof
        for (int x = -5; x <= 5; x++) {
            for (int z = -2; z <= 2; z++) {
                p.set(x, 13, z, deepslateBricks);
            }
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -1; z <= 1; z++) {
                p.set(x, 14, z, deepslateBricks);
            }
        }
        for (int x = -3; x <= 3; x++) {
            p.set(x, 15, 0, deepslateSlab);
        }
        p.set(-4, 15, 0, deepslateStairs.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(4, 15, 0, deepslateStairs.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM));
        p.set(0, 16, 0, soulLantern);
    }

    private static BlockState getBlockState(String name, BlockState fallback) {
        try {
            Block b = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", name));
            if (b != null && b != Blocks.AIR) return b.defaultBlockState();
        } catch (Exception ignored) {}
        return fallback;
    }
}
