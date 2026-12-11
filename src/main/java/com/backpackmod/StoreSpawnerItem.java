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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Pixel Grand Bazaar Spawner (Upgraded, Creative-only):
 * Transforms the flat box into a Grand Domed Pixel Market Hall featuring:
 * - Stepped glass skylight dome with quartz pillar & gold ribs
 * - Columned grand portico entrance with prismarine cornice
 * - 4 color-coded striped wool awning market stalls with barrels & chests
 * - Central sparkling fountain plaza & an integrated Pixel Waystone!
 */
public class StoreSpawnerItem extends Item {
    private static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-10, 10, -2, 16, -11, 10);

    public StoreSpawnerItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 21, 19, 22)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.store_features")
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.creative_only")
                .withStyle(ChatFormatting.RED));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_rotate")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_confirm_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return StructureBuilder.placeStructure(
                ctx,
                "pixel_store_spawner",
                "item.backpackmod.pixel_store_spawner",
                "message.backpackmod.pixel_store_built",
                BOUNDS,
                true,
                false,
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE },
                this::buildGrandBazaar
        );
    }

    private void buildGrandBazaar(StructureBuilder.Placer p) {
        int r = 9;
        int wallH = 7;

        BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        BlockState quartzPillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
        BlockState chiseledQuartz = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
        BlockState quartzStairs = Blocks.QUARTZ_STAIRS.defaultBlockState();
        BlockState quartzSlab = Blocks.QUARTZ_SLAB.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState prismarine = Blocks.PRISMARINE_BRICKS.defaultBlockState();
        BlockState prismarineSlab = Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState cyanGlass = Blocks.STAINED_GLASS.cyan().defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState chest = Blocks.CHEST.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState whiteWool = Blocks.WOOL.white().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. Solid marble foundation & clear interior
        for (int x = -10; x <= 10; x++) {
            for (int z = -11; z <= 10; z++) {
                for (int y = 0; y <= 16; y++) p.set(x, y, z, air);
                for (int fy = -2; fy <= -1; fy++) p.set(x, fy, z, blackstone);
                if (Math.abs(x) <= r && Math.abs(z) <= r) {
                    boolean pattern = ((x + z) % 2 == 0);
                    boolean walkway = (Math.abs(x) <= 1 || Math.abs(z) <= 1);
                    p.set(x, -1, z, walkway ? chiseledQuartz : (pattern ? quartz : blackstone));
                } else {
                    p.set(x, -1, z, quartz);
                }
            }
        }

        // 2. Columned Grand Walls & Arched Panoramic Windows
        for (int y = 0; y < wallH; y++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    boolean border = (Math.abs(x) == r || Math.abs(z) == r);
                    if (!border) continue;

                    boolean corner = (Math.abs(x) >= r - 1 && Math.abs(z) >= r - 1);
                    if (corner) {
                        p.set(x, y, z, (y == 0 || y == wallH - 1) ? gold : quartzPillar);
                        continue;
                    }

                    // Front grand entrance arch (z == -r, x in -2..2)
                    if (z == -r && Math.abs(x) <= 2) {
                        if (y < 4) p.set(x, y, z, air);
                        else if (y == 4 && Math.abs(x) == 2) p.set(x, y, z, gold);
                        else if (y == 4) p.set(x, y, z, seaLantern);
                        else p.set(x, y, z, prismarine);
                        continue;
                    }

                    boolean pillar = (Math.abs(x) % 3 == 0 && Math.abs(z) == r) || (Math.abs(z) % 3 == 0 && Math.abs(x) == r);
                    if (y == 0) {
                        p.set(x, y, z, blackstone);
                    } else if (y == wallH - 1) {
                        p.set(x, y, z, prismarine);
                    } else if (pillar) {
                        p.set(x, y, z, (y == 3) ? seaLantern : quartzPillar);
                    } else {
                        p.set(x, y, z, (y == 5) ? cyanGlass : glass);
                    }
                }
            }
        }

        // 3. Front Columned Entrance Portico (Z = -11..-10) + Integrated Waystone Courtyard!
        for (int px : new int[] { -3, 3 }) {
            p.set(px, 0, -11, gold);
            for (int py = 1; py <= 5; py++) p.set(px, py, -11, quartzPillar);
            p.set(px, 6, -11, gold);
            p.set(px, 7, -11, lantern);
        }
        for (int x = -3; x <= 3; x++) {
            p.set(x, 6, -10, prismarine);
            p.set(x, 6, -11, prismarine);
            p.set(x, 7, -10, prismarineSlab);
        }
        p.set(0, 5, -10, hangingLantern);
        // Place a real Pixel Waystone right beside the entrance!
        if (ModRegistry.PIXEL_WAYSTONE_BLOCK != null) {
            p.set(-5, 0, -10, ModRegistry.PIXEL_WAYSTONE_BLOCK.defaultBlockState());
        }
        p.set(5, 0, -10, chiseledQuartz);
        p.set(5, 1, -10, lantern);

        // 4. Stepped Glass Skylight Dome & Prismarine Cornice (Y = 7 to 14)
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                if (Math.abs(x) == r + 1 || Math.abs(z) == r + 1) {
                    p.set(x, wallH, z, prismarineSlab);
                } else if (Math.abs(x) >= 6 || Math.abs(z) >= 6) {
                    boolean light = (Math.abs(x) % 4 == 0 && Math.abs(z) % 4 == 0);
                    p.set(x, wallH, z, light ? seaLantern : quartz);
                }
            }
        }
        // Tiered octagonal glass dome rising above the central hall
        int[] domeRadii = { 6, 5, 4, 3, 2, 1 };
        for (int step = 0; step < domeRadii.length; step++) {
            int dr = domeRadii[step];
            int dy = wallH + 1 + step;
            for (int x = -dr; x <= dr; x++) {
                for (int z = -dr; z <= dr; z++) {
                    boolean rim = (Math.abs(x) == dr || Math.abs(z) == dr);
                    if (!rim && step < domeRadii.length - 1) continue;
                    boolean rib = (x == 0 || z == 0 || Math.abs(x) == Math.abs(z));
                    p.set(x, dy, z, rib ? (step == domeRadii.length - 1 ? gold : quartz) : cyanGlass);
                }
            }
        }
        p.set(0, wallH + domeRadii.length + 1, 0, gold);
        p.set(0, wallH + domeRadii.length + 2, 0, seaLantern);

        // 5. Central Sparkling Fountain Plaza (X = -2..2, Z = -2..2)
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean edge = (Math.abs(x) == 2 || Math.abs(z) == 2);
                if (edge) {
                    p.set(x, 0, z, quartzSlab);
                } else {
                    p.set(x, 0, z, water);
                }
            }
        }
        p.set(0, 0, 0, seaLantern);
        p.set(0, 1, 0, quartzPillar);
        p.set(0, 2, 0, gold);
        p.set(0, 3, 0, water);

        // 6. 4 Color-Coded Striped Awning Market Stalls in the 4 Quadrants!
        BlockState[] stallColors = {
                Blocks.WOOL.red().defaultBlockState(),
                Blocks.WOOL.blue().defaultBlockState(),
                Blocks.WOOL.green().defaultBlockState(),
                Blocks.WOOL.yellow().defaultBlockState()
        };
        int[][] stallCenters = { { -5, -5 }, { 5, -5 }, { -5, 5 }, { 5, 5 } };
        for (int i = 0; i < stallCenters.length; i++) {
            int sx = stallCenters[i][0];
            int sz = stallCenters[i][1];
            BlockState accent = stallColors[i];

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        p.set(sx, 0, sz, chest);
                    } else if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                        p.set(sx + dx, 0, sz + dz, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                        p.set(sx + dx, 1, sz + dz, spruceFence);
                        p.set(sx + dx, 2, sz + dz, spruceFence);
                    } else {
                        p.set(sx + dx, 0, sz + dz, sprucePlanks);
                    }
                    // Striped market canopy roof at Y = 3
                    p.set(sx + dx, 3, sz + dz, ((dx + dz) & 1) == 0 ? accent : whiteWool);
                }
            }
            p.set(sx, 2, sz, hangingLantern);
        }
        // Subtle glowing gold roof trim crest facing entrance
        for (int x = -4; x <= 4; x++) {
            p.set(x, wallH + 1, -r, (Math.abs(x) == 4) ? gold : quartzStairs.setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM));
        }
        p.set(0, wallH + 2, -r, gold);
    }
}
