package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.LevelData;

/**
 * Pixel Spawn Core (Creative / Admin Only — 89 x 41 x 89 Complete Server Hub Generator):
 * Auto-flattens the terrain and builds an entire protected Safe-Zone server city in one click:
 * 1. Central Marble Plaza with Glowing Tiered Fountain, Public Spawn Waystone, Welcome Signs & Auto World Spawn.
 * 2. Pixel Market Quarter (West) with Striped Awning Pavilion, Pixel Merchant NPC, Stalls & Pixel Workbench.
 * 3. Integrated Protected 16-Spawner Mob Trap 3.0 (North-East) with Sweep-Attack Stairs & active spawners.
 * 4. 4 Medieval Village Starter Houses (Adventurer's Inn, Blacksmith Forge, Farmer's Cottage + Garden,
 *    Arcane Lv.30 Enchanting Library) with friendly invulnerable Villagers.
 * 5. Mini 1v1 Duel Arena (South-East) with Red/Blue Combat Ring & Raised Spectator Stands (1v1 Duels allowed!).
 * 6. Full Auto Safe-Zone Protection (unbreakable, explosion-proof, no damage/hunger loss, no monster spawns
 *    outside the Mob Trap, and golden "Pixel Spawn" HUD badge!).
 */
public class PixelSpawnItem extends Item {
    public static final StructureBuilder.Bounds BOUNDS = new StructureBuilder.Bounds(-44, 44, -5, 36, -44, 44);

    public PixelSpawnItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.creative_only")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.structure_size", 89, 41, 89)
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.spawn_features")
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
                "pixel_spawn_core",
                "item.backpackmod.pixel_spawn_core",
                "message.backpackmod.pixel_spawn_built",
                BOUNDS,
                true,  // Creative / Admin Mode ONLY!
                false, // Never consumed
                new SoundEvent[] { SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundEvents.BEACON_ACTIVATE },
                this::buildPixelSpawn
        );
    }

    private void buildPixelSpawn(StructureBuilder.Placer p) {
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState mossyBricks = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState chiseledStone = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState deepslateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState polishedDeepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        BlockState quartzPillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
        BlockState chiseledQuartz = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState oakFence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState water = Blocks.WATER.defaultBlockState();

        // 1. AUTO-FLATTEN CITY + 20-BLOCK OUTER BUFFER & SMOOTH TERRAIN BLENDING ([-64..64])
        // Ensures NO mountains, cliffs, trees, or water pits block any of the 4 outer town gates!
        for (int x = -64; x <= 64; x++) {
            for (int z = -64; z <= 64; z++) {
                int outerDist = Math.max(Math.abs(x), Math.abs(z)) - 44;
                if (outerDist <= 0) {
                    for (int y = 1; y <= 36; y++) {
                        p.clearIfNotAir(x, y, z);
                    }
                    p.set(x, -5, z, stone);
                    p.set(x, -4, z, stone);
                    p.set(x, -3, z, stone);
                    p.set(x, -2, z, dirt);
                    p.set(x, -1, z, dirt);
                    p.set(x, 0, z, grass);
                } else if (outerDist <= 12) {
                    // Completely flat 12-block apron right outside all 4 walls & gates
                    for (int y = 1; y <= 36; y++) {
                        p.clearIfNotAir(x, y, z);
                    }
                    for (int y = -4; y <= -2; y++) {
                        if (!p.level().getBlockState(p.worldPos(x, y, z)).isSolidRender()) {
                            p.set(x, y, z, stone);
                        }
                    }
                    if (!p.level().getBlockState(p.worldPos(x, -1, z)).isSolidRender()) {
                        p.set(x, -1, z, dirt);
                    }
                    p.set(x, 0, z, grass);
                } else {
                    // Smooth natural stepped hill blending from 13..20 blocks outside the walls
                    int startClearY = Math.max(1, (outerDist - 12) * 2);
                    for (int y = startClearY; y <= 36; y++) {
                        p.clearIfNotAir(x, y, z);
                    }
                    // Keep the 4 extended gate road corridors flat all the way out to 64!
                    boolean roadCorridor = Math.abs(x) <= 4 || Math.abs(z) <= 4;
                    if (roadCorridor) {
                        for (int y = 1; y < startClearY; y++) {
                            p.clearIfNotAir(x, y, z);
                        }
                        if (!p.level().getBlockState(p.worldPos(x, -1, z)).isSolidRender()) {
                            p.set(x, -1, z, dirt);
                        }
                        p.set(x, 0, z, grass);
                    }
                }
            }
        }

        // 2. GRAND CARDINAL AVENUES (extending 16 blocks OUTSIDE all 4 gates!) & CONNECTING BRANCH ROADS
        for (int i = -60; i <= 60; i++) {
            for (int w = -2; w <= 2; w++) {
                BlockState pave = (Math.abs(w) == 2) ? polishedDeepslate
                        : ((Math.abs(i + w) % 5 == 0) ? mossyBricks : stoneBricks);
                p.set(w, 0, i, pave);
                p.set(i, 0, w, pave);
            }
        }
        // Roadside lampposts along the 4 outer extended gateway avenues
        int[] outerLampDist = { -58, -50, 50, 58 };
        for (int d : outerLampDist) {
            placeLamppost(p, -3, d, polishedDeepslate, oakFence, lantern);
            placeLamppost(p, 3, d, polishedDeepslate, oakFence, lantern);
            placeLamppost(p, d, -3, polishedDeepslate, oakFence, lantern);
            placeLamppost(p, d, 3, polishedDeepslate, oakFence, lantern);
        }
        // Branch road to Mob Trap entrance (North-East: X = 2..30 along Z = -32..-30, plus entry apron)
        for (int x = 3; x <= 31; x++) {
            for (int z = -33; z <= -31; z++) {
                p.set(x, 0, z, (z == -33 || z == -31) ? polishedDeepslate : stoneBricks);
            }
        }
        for (int x = 27; x <= 30; x++) {
            for (int z = -31; z <= -28; z++) {
                p.set(x, 0, z, stoneBricks);
            }
        }
        // Branch road to Duel Arena (South-East: from East Ave Z=3..17 at X=29..31 & South Ave X=3..21 at Z=25..27)
        for (int z = 3; z <= 17; z++) {
            for (int x = 29; x <= 31; x++) {
                p.set(x, 0, z, (x == 29 || x == 31) ? polishedDeepslate : stoneBricks);
            }
        }
        for (int x = 3; x <= 21; x++) {
            for (int z = 25; z <= 27; z++) {
                p.set(x, 0, z, (z == 25 || z == 27) ? polishedDeepslate : stoneBricks);
            }
        }
        // Branch paths to Village houses (NW Inn, SW Forge, South Cottage & Library)
        for (int z = -22; z <= -3; z++) {
            for (int x = -30; x <= -28; x++) p.set(x, 0, z, stoneBricks);
        }
        for (int z = 3; z <= 18; z++) {
            for (int x = -30; x <= -28; x++) p.set(x, 0, z, stoneBricks);
        }
        for (int x = -11; x <= 11; x++) {
            for (int z = 16; z <= 18; z++) p.set(x, 0, z, stoneBricks);
        }

        // 3. GRAND PERIMETER WALL & 4 OPEN ARCHED TOWN GATEWAYS (X = ±43, Z = ±43)
        for (int i = -43; i <= 43; i++) {
            boolean gateGap = Math.abs(i) <= 2;
            boolean gatePillar = Math.abs(i) == 3;
            boolean post = (Math.abs(i) % 8 == 3);
            if (!gateGap) {
                buildWallSegment(p, i, -43, gatePillar, post, stoneBricks, deepslateBricks, oakFence, lantern);
                buildWallSegment(p, i, 43, gatePillar, post, stoneBricks, deepslateBricks, oakFence, lantern);
                buildWallSegment(p, -43, i, gatePillar, post, stoneBricks, deepslateBricks, oakFence, lantern);
                buildWallSegment(p, 43, i, gatePillar, post, stoneBricks, deepslateBricks, oakFence, lantern);
            }
        }
        // Overhead gateway arches on N, S, E, W entrances
        for (int g = -3; g <= 3; g++) {
            BlockState archMat = (g == 0) ? gold : ((Math.abs(g) == 3) ? deepslateBricks : stoneBricks);
            p.set(g, 5, -43, archMat);
            p.set(g, 5, 43, archMat);
            p.set(-43, 5, g, archMat);
            p.set(43, 5, g, archMat);
            if (Math.abs(g) == 2) {
                p.set(g, 4, -43, hangingLantern);
                p.set(g, 4, 43, hangingLantern);
                p.set(-43, 4, g, hangingLantern);
                p.set(43, 4, g, hangingLantern);
            }
        }

        // 4. IDEA 1 — CENTRAL MARBLE PLAZA, ILLUMINATED FOUNTAIN, PUBLIC WAYSTONE & WELCOME SIGNS
        for (int x = -11; x <= 11; x++) {
            for (int z = -11; z <= 11; z++) {
                int manhattan = Math.abs(x) + Math.abs(z);
                if (manhattan > 16) continue;
                boolean outerRing = (manhattan == 16 || Math.abs(x) == 11 || Math.abs(z) == 11);
                boolean axisLine = (x == 0 || z == 0);
                boolean lanternInlay = (Math.abs(x) == 6 && Math.abs(z) == 6)
                        || (Math.abs(x) == 8 && z == 0) || (x == 0 && Math.abs(z) == 8);
                if (lanternInlay) {
                    p.set(x, 0, z, seaLantern);
                } else if (outerRing) {
                    p.set(x, 0, z, polishedDeepslate);
                } else if (axisLine) {
                    p.set(x, 0, z, chiseledQuartz);
                } else {
                    p.set(x, 0, z, ((x + z) % 2 == 0) ? quartz : stoneBricks);
                }
            }
        }
        // Tiered Illuminated Centerpiece Fountain (X = -3..3, Z = -3..3)
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) == 3 && Math.abs(z) == 3) continue;
                boolean rim = (Math.abs(x) == 3 || Math.abs(z) == 3 || (Math.abs(x) == 2 && Math.abs(z) == 2));
                p.set(x, 0, z, seaLantern);
                if (rim) {
                    p.set(x, 1, z, ((x + z) % 2 == 0) ? chiseledQuartz : quartz);
                } else {
                    p.set(x, 1, z, water);
                }
            }
        }
        // Central fountain spire
        p.set(0, 1, 0, quartzPillar);
        p.set(0, 2, 0, quartzPillar);
        p.set(0, 3, 0, chiseledQuartz);
        p.set(0, 4, 0, seaLantern);
        p.set(0, 5, 0, gold);
        // Upper fountain bowl rim
        p.set(-1, 3, 0, Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        p.set(1, 3, 0, Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        p.set(0, 3, -1, Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        p.set(0, 3, 1, Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        p.set(0, 6, 0, water); // cascades gracefully down the spire into the pool!

        // 4 Plaza Corner Lampposts
        int[][] plazaLamps = { {-9, -9}, {9, -9}, {-9, 9}, {9, 9} };
        for (int[] lp : plazaLamps) {
            placeLamppost(p, lp[0], lp[1], polishedDeepslate, oakFence, lantern);
        }

        // Public Spawn Waystone Pedestal at (0, 1, -10)
        p.set(-1, 0, -10, gold);
        p.set(1, 0, -10, gold);
        p.set(0, 0, -10, chiseledQuartz);
        if (ModRegistry.PIXEL_WAYSTONE_BLOCK != null) {
            p.set(0, 1, -10, ModRegistry.PIXEL_WAYSTONE_BLOCK.defaultBlockState());
        }

        // Glowing Arabic Welcome & Directory Signs flanking the Arrival Pad
        placeGlowingSign(p, -3, 1, -8, 0, DyeColor.YELLOW,
                "★ سبون بكسل ★", "أهلاً بك في السيرفر", "منطقة آمنة ومحمية", "شفاء تلقائي ولا جوع");
        placeGlowingSign(p, 3, 1, -8, 0, DyeColor.CYAN,
                "◄ الغرب: السوق والتاجر", "شمال شرق: الموب تراب", "جنوب شرق: حلبة 1v1", "الجنوب: القرية والمكتبة ▼");

        // 5. IDEA 2 — PIXEL MARKET QUARTER (WEST WING: X = -38..-18, Z = -11..11)
        buildMarketQuarter(p);

        // 6. IDEA 3 — INTEGRATED PROTECTED 16-SPAWNER MOB TRAP 3.0 (NORTH-EAST: offset (28, 0, -34))
        // Mob Trap registers its own sub-box with allowMobSpawns = true & its own ON/OFF lag-free power switch!
        PixelMobTrapItem.buildMobTrap(p.offset(28, 0, -34));
        placeGlowingSign(p, 26, 1, -30, 8, DyeColor.LIME,
                "★ موب تراب بكسل ★", "16 سبونر سريع", "زر تشغيل وإطفاء بالداخل", "درج للضرب الجماعي");

        // 7. IDEA 4 — VILLAGE QUARTER (4 COHESIVE MEDIEVAL STARTER HOUSES + VILLAGERS WITH FULL TRADES)
        buildAdventurersInn(p, -36, -34);        // NW: X = -36..-22, Z = -34..-22
        buildBlacksmithForge(p, -36, 18);        // SW: X = -36..-22, Z = 18..30
        buildFarmersCottage(p, -16, 19);         // SW-Center: X = -16..-5, Z = 19..31 (+ Garden Z = 32..37)
        buildArcaneLibrary(p, 5, 19);            // SE-Center: X = 5..16, Z = 19..31 (Full Lv.30 Enchanting!)

        // 8. IDEA 5 — MINI 1v1 DUEL ARENA (SOUTH-EAST: X = 21..39, Z = 17..35) + DPS TRAINING DUMMY
        buildDuelArena(p, 30, 26);
        placeGlowingSign(p, 27, 1, 16, 8, DyeColor.RED,
                "⚔ حلبة النزال 1v1 ⚔", "تحدَّ لاعب من زر [P]", "انتقال تلقائي للحلبة", "بدون خسارة أغراض!");
        buildDpsDummyStation(p, 19, 21);

        // 9. GRAND ILLUMINATED NETHER PORTAL PAVILION (North-West Plaza: X = -15..-6, Z = -34..-24)
        buildNetherPortalPavilion(p, -15, -33);
        // Connecting walkway from North Avenue straight to the Nether Portal
        for (int x = -5; x <= -3; x++) {
            for (int z = -29; z <= -27; z++) p.set(x, 0, z, stoneBricks);
        }

        // 10 ROAMING LIVELY VILLAGERS walking around the Plaza, Market & Village streets (all with full trades!)
        spawnRoamingSpawnVillagers(p);

        int[][] treeSpots = {
                {-40, -38}, {-40, 38}, {40, 38}, {-19, -39}, {-19, 39}, {19, 39},
                {-15, -16}, {12, -18}, {12, -28}, {-40, -16}, {-40, 16}
        };
        for (int[] ts : treeSpots) {
            placeMiniTree(p, ts[0], ts[1]);
        }
        // Avenue lampposts every 10 blocks
        int[] roadPosts = { -35, -25, -15, 15, 25, 35 };
        for (int d : roadPosts) {
            placeLamppost(p, -3, d, polishedDeepslate, oakFence, lantern);
            placeLamppost(p, 3, d, polishedDeepslate, oakFence, lantern);
            if (Math.abs(d) > 15 || d > 0) {
                placeLamppost(p, d, -3, polishedDeepslate, oakFence, lantern);
                placeLamppost(p, d, 3, polishedDeepslate, oakFence, lantern);
            }
        }
        // Flower accents along central walkways
        BlockState[] flowers = {
                Blocks.POPPY.defaultBlockState(),
                Blocks.DANDELION.defaultBlockState(),
                Blocks.CORNFLOWER.defaultBlockState()
        };
        int fi = 0;
        for (int d = -38; d <= 38; d += 6) {
            if (Math.abs(d) <= 13) continue;
            if (p.level().getBlockState(p.worldPos(-4, 0, d)).is(Blocks.GRASS_BLOCK)
                    && p.level().getBlockState(p.worldPos(-4, 1, d)).isAir()) {
                p.set(-4, 1, d, flowers[fi++ % flowers.length]);
            }
            if (p.level().getBlockState(p.worldPos(4, 0, d)).is(Blocks.GRASS_BLOCK)
                    && p.level().getBlockState(p.worldPos(4, 1, d)).isAir()) {
                p.set(4, 1, d, flowers[fi++ % flowers.length]);
            }
        }

        // 10. IDEA 8 — REGISTER AUTO SAFE-ZONE, WORLD SPAWN POINT & GLOBAL PUBLIC WAYSTONE!
        // Safe-Zone protects all 89x41x89 blocks, keeps players invulnerable & fed (except active 1v1 duels!),
        // and suppresses monster spawning everywhere EXCEPT inside the nested Mob Trap sub-box!
        p.registerProtectedBounds(BOUNDS, "Pixel Spawn", true, false);

        if (p.level() instanceof ServerLevel sl) {
            // Set server World Spawn right at the Plaza arrival pad (0, 1, -7) facing the Fountain!
            BlockPos spawnPos = p.worldPos(0, 1, -7);
            float spawnYaw = p.rotateYaw(0.0f);
            sl.setRespawnData(LevelData.RespawnData.of(sl.dimension(), spawnPos, spawnYaw, 0.0f));

            // Register the Plaza Waystone as a Global Public Waystone so every player can warp back to Spawn!
            BlockPos wsPos = p.worldPos(0, 1, -10);
            WaystoneManager.addEntry(
                    "★ سبون بكسل",
                    sl.dimension().identifier().toString(),
                    wsPos.getX() + 0.5, wsPos.getY() + 1.0, wsPos.getZ() + 0.5,
                    spawnYaw, 0.0f,
                    "00000000-0000-0000-0000-000000000000",
                    "Pixel Server",
                    true, true, 0, true
            );

            // Register the 1v1 Duel Arena Red & Blue fighter pads so accepted 1v1 duels auto-teleport here!
            BlockPos redPad = p.worldPos(26, 1, 26);
            BlockPos bluePad = p.worldPos(34, 1, 26);
            BlockPos arenaCenter = p.worldPos(30, 1, 26);
            ProtectedStructureManager.registerDuelArena(
                    sl,
                    redPad, p.rotateYaw(-90.0f),
                    bluePad, p.rotateYaw(90.0f),
                    arenaCenter
            );
        }
    }

    // ---- District 2: Pixel Market Quarter (X = -38..-18, Z = -11..11) ----
    private static void buildMarketQuarter(StructureBuilder.Placer p) {
        BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        BlockState chiseledQuartz = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
        BlockState quartzPillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceLog = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState spruceFence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState spruceSlab = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState whiteWool = Blocks.WOOL.white().defaultBlockState();
        BlockState yellowWool = Blocks.WOOL.yellow().defaultBlockState();
        BlockState cyanWool = Blocks.WOOL.cyan().defaultBlockState();
        BlockState redWool = Blocks.WOOL.red().defaultBlockState();
        BlockState limeWool = Blocks.WOOL.lime().defaultBlockState();

        // Marble & timber market courtyard floor
        for (int x = -38; x <= -18; x++) {
            for (int z = -11; z <= 11; z++) {
                boolean rim = (x == -38 || x == -18 || z == -11 || z == 11);
                boolean walkway = (Math.abs(z) <= 2);
                p.set(x, 0, z, rim ? spruceLog : (walkway ? chiseledQuartz : (((x + z) % 2 == 0) ? quartz : sprucePlanks)));
            }
        }
        // Open-air Pavilion Columns & Timber Roof Beams
        int[] colX = { -37, -31, -25, -19 };
        int[] colZ = { -10, -4, 4, 10 };
        for (int cx : colX) {
            for (int cz : colZ) {
                boolean outer = (cx == -37 || cx == -19 || cz == -10 || cz == 10);
                if (!outer) continue;
                for (int y = 1; y <= 5; y++) {
                    p.set(cx, y, cz, (y == 1 || y == 5) ? chiseledQuartz : quartzPillar);
                }
            }
        }
        // Grand Pavilion Canopy Roof (Y = 6) with glowing sea-lantern skylights
        for (int x = -38; x <= -18; x++) {
            for (int z = -11; z <= 11; z++) {
                boolean border = (x == -38 || x == -18 || z == -11 || z == 11);
                boolean skylight = (x >= -34 && x <= -22 && z >= -2 && z <= 2 && (x % 3 == 0));
                if (border) {
                    p.set(x, 6, z, sprucePlanks);
                } else if (skylight) {
                    p.set(x, 6, z, seaLantern);
                } else {
                    p.set(x, 6, z, spruceSlab);
                }
            }
        }
        // Hanging lanterns under beams
        p.set(-22, 5, -3, hangingLantern);
        p.set(-22, 5, 3, hangingLantern);
        p.set(-30, 5, -3, hangingLantern);
        p.set(-30, 5, 3, hangingLantern);

        // 4 Colorful Decorated Market Stalls along North (Z = -9..-7) & South (Z = 7..9) walls
        buildMarketStall(p, -34, -9, true, yellowWool, whiteWool);
        buildMarketStall(p, -26, -9, true, cyanWool, whiteWool);
        buildMarketStall(p, -34, 7, false, redWool, whiteWool);
        buildMarketStall(p, -26, 7, false, limeWool, whiteWool);

        // Free Community Pixel Workbench inside Market Pavilion
        if (ModRegistry.PIXEL_WORKBENCH_BLOCK != null) {
            p.set(-21, 1, -5, ModRegistry.PIXEL_WORKBENCH_BLOCK.defaultBlockState());
            p.set(-21, 2, -5, lantern);
        }
        p.set(-21, 1, 5, Blocks.ENDER_CHEST.defaultBlockState());

        // Central Pixel Merchant Reception Counter (X = -35..-33, Z = -2..2) facing East (+X toward Plaza!)
        for (int z = -2; z <= 2; z++) {
            p.set(-33, 1, z, (Math.abs(z) == 2) ? gold : sprucePlanks);
            if (Math.abs(z) == 2) p.set(-33, 2, z, lantern);
            p.set(-36, 1, z, chiseledQuartz);
            p.set(-36, 2, z, quartzPillar);
            p.set(-36, 3, z, gold);
        }
        p.set(-34, 4, 0, hangingLantern);
        p.set(-35, 1, -2, spruceFence);
        p.set(-35, 1, 2, spruceFence);

        // Spawn invulnerable stationary Pixel Merchant NPC behind counter facing East (-90° yaw in MC!)
        if (p.level() instanceof ServerLevel sl) {
            BlockPos npcPos = p.worldPos(-35, 1, 0);
            float yaw = p.rotateYaw(-90.0f);
            Villager merchant = StoreSpawnerItem.spawnMerchantNpc(
                    sl, npcPos.getX() + 0.5, npcPos.getY(), npcPos.getZ() + 0.5, yaw);
            if (merchant != null) p.trackSpawnedEntity(merchant.getUUID());
        }

        placeGlowingSign(p, -18, 1, -3, 12, DyeColor.YELLOW,
                "★ سوق بكسل ★", "اضغط على التاجر", "المتجر الرسمي و", "سوق اللاعبين");
    }

    private static void buildMarketStall(StructureBuilder.Placer p, int startX, int startZ,
                                         boolean northSide, BlockState colorWool, BlockState whiteWool) {
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState barrel = Blocks.BARREL.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        int counterZ = northSide ? startZ + 2 : startZ;
        int backZ = northSide ? startZ : startZ + 2;

        for (int dx = 0; dx <= 4; dx++) {
            int x = startX + dx;
            p.set(x, 1, counterZ, (dx == 2) ? barrel : planks);
            if (dx == 0 || dx == 4) {
                p.set(x, 2, counterZ, fence);
                p.set(x, 3, counterZ, fence);
                p.set(x, 1, backZ, barrel);
                p.set(x, 2, backZ, fence);
                p.set(x, 3, backZ, fence);
            }
            BlockState awning = (dx % 2 == 0) ? colorWool : whiteWool;
            p.set(x, 4, startZ, awning);
            p.set(x, 4, startZ + 1, awning);
            p.set(x, 4, startZ + 2, awning);
        }
        p.set(startX + 2, 2, counterZ, lantern);
    }

    // ---- District 4: 4 Cohesive Medieval Village Starter Houses ----
    private static void buildHouseShell(StructureBuilder.Placer p, int x0, int z0, int w, int d,
                                        Direction doorSide, BlockState baseBlock, BlockState wallBlock) {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState roofStairN = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        BlockState roofStairS = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        BlockState roofSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);

        int x1 = x0 + w - 1;
        int z1 = z0 + d - 1;
        int midX = (x0 + x1) / 2;
        int midZ = (z0 + z1) / 2;

        // Floor
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = (x == x0 || x == x1 || z == z0 || z == z1);
                p.set(x, 0, z, rim ? baseBlock : planks);
            }
        }
        // Walls (Y = 1..4)
        for (int y = 1; y <= 4; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = (x == x0 || x == x1 || z == z0 || z == z1);
                    if (!edge) continue;
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    boolean isDoorSpot = (y <= 2) && (
                            (doorSide == Direction.NORTH && z == z0 && x == midX)
                                    || (doorSide == Direction.SOUTH && z == z1 && x == midX)
                                    || (doorSide == Direction.WEST && x == x0 && z == midZ)
                                    || (doorSide == Direction.EAST && x == x1 && z == midZ));
                    if (isDoorSpot) continue;

                    boolean window = (y == 2 || y == 3) && !corner && (
                            ((z == z0 || z == z1) && Math.abs(x - midX) == 3)
                                    || ((x == x0 || x == x1) && Math.abs(z - midZ) == 2));
                    if (corner) {
                        p.set(x, y, z, log);
                    } else if (window) {
                        p.set(x, y, z, glass);
                    } else if (y == 1) {
                        p.set(x, y, z, baseBlock);
                    } else if (y == 4) {
                        p.set(x, y, z, log);
                    } else {
                        p.set(x, y, z, wallBlock);
                    }
                }
            }
        }
        // Doorway
        int doorX = (doorSide == Direction.WEST) ? x0 : ((doorSide == Direction.EAST) ? x1 : midX);
        int doorZ = (doorSide == Direction.NORTH) ? z0 : ((doorSide == Direction.SOUTH) ? z1 : midZ);
        BlockState doorLower = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, doorSide.getOpposite())
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState doorUpper = doorLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        p.set(doorX, 1, doorZ, doorLower);
        p.set(doorX, 2, doorZ, doorUpper);

        // Pitched Gable Spruce Roof (overhanging by 1 block!)
        int layers = (d / 2) + 1;
        for (int step = 0; step <= layers; step++) {
            int rzN = (z0 - 1) + step;
            int rzS = (z1 + 1) - step;
            int ry = 5 + step;
            if (rzN > rzS) break;
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                if (rzN == rzS) {
                    p.set(x, ry, rzN, roofSlab);
                } else {
                    p.set(x, ry, rzN, roofStairN);
                    p.set(x, ry, rzS, roofStairS);
                    // Fill gable walls on X ends
                    if (x == x0 || x == x1) {
                        for (int gz = rzN + 1; gz <= rzS - 1; gz++) {
                            p.set(x, ry, gz, wallBlock);
                        }
                    }
                }
            }
        }
        // Ceiling planks & warm hanging interior lantern
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                p.set(x, 5, z, planks);
            }
        }
        p.set(midX, 4, midZ, lantern);
    }

    private static void buildAdventurersInn(StructureBuilder.Placer p, int x0, int z0) {
        buildHouseShell(p, x0, z0, 14, 12, Direction.SOUTH,
                Blocks.STONE_BRICKS.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState());
        // Interior: Warm Adventurer's Community Hall (Crafting, Furnaces, Ender Chest, Barrels, Lanterns)
        p.set(x0 + 2, 1, z0 + 2, Blocks.CRAFTING_TABLE.defaultBlockState());
        p.set(x0 + 3, 1, z0 + 2, Blocks.FURNACE.defaultBlockState());
        p.set(x0 + 4, 1, z0 + 2, Blocks.FURNACE.defaultBlockState());
        p.set(x0 + 5, 1, z0 + 2, Blocks.SMOKER.defaultBlockState());
        p.set(x0 + 11, 1, z0 + 2, Blocks.ENDER_CHEST.defaultBlockState());
        p.set(x0 + 10, 1, z0 + 2, Blocks.BARREL.defaultBlockState());
        p.set(x0 + 9, 1, z0 + 2, Blocks.BARREL.defaultBlockState());
        // Dining tables
        p.set(x0 + 3, 1, z0 + 7, Blocks.OAK_FENCE.defaultBlockState());
        p.set(x0 + 3, 2, z0 + 7, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
        p.set(x0 + 10, 1, z0 + 7, Blocks.OAK_FENCE.defaultBlockState());
        p.set(x0 + 10, 2, z0 + 7, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
        spawnVillageNpc(p, x0 + 7, 1, z0 + 5, 0f, VillagerProfession.CLERIC, "صاحب النُّزل");
    }

    private static void buildBlacksmithForge(StructureBuilder.Placer p, int x0, int z0) {
        buildHouseShell(p, x0, z0, 14, 12, Direction.NORTH,
                Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState());
        // Forge hearth, Blast Furnaces, Anvils, Grindstone & safe Lava Cauldron behind Iron Bars
        p.set(x0 + 2, 1, z0 + 9, Blocks.BLAST_FURNACE.defaultBlockState());
        p.set(x0 + 3, 1, z0 + 9, Blocks.BLAST_FURNACE.defaultBlockState());
        p.set(x0 + 4, 1, z0 + 9, Blocks.LAVA_CAULDRON.defaultBlockState());
        p.set(x0 + 4, 2, z0 + 8, Blocks.IRON_BARS.defaultBlockState());
        p.set(x0 + 9, 1, z0 + 9, Blocks.ANVIL.defaultBlockState());
        p.set(x0 + 10, 1, z0 + 9, Blocks.GRINDSTONE.defaultBlockState());
        p.set(x0 + 11, 1, z0 + 9, Blocks.SMITHING_TABLE.defaultBlockState());
        p.set(x0 + 2, 1, z0 + 4, Blocks.BARREL.defaultBlockState());
        p.set(x0 + 2, 1, z0 + 5, Blocks.CHEST.defaultBlockState());
        spawnVillageNpc(p, x0 + 7, 1, z0 + 6, 180f, VillagerProfession.WEAPONSMITH, "الحداد");
    }

    private static void buildFarmersCottage(StructureBuilder.Placer p, int x0, int z0) {
        buildHouseShell(p, x0, z0, 12, 12, Direction.NORTH,
                Blocks.COBBLESTONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState());
        p.set(x0 + 2, 1, z0 + 9, Blocks.SMOKER.defaultBlockState());
        p.set(x0 + 3, 1, z0 + 9, Blocks.COMPOSTER.defaultBlockState());
        p.set(x0 + 8, 1, z0 + 9, Blocks.HAY_BLOCK.defaultBlockState());
        p.set(x0 + 9, 1, z0 + 9, Blocks.HAY_BLOCK.defaultBlockState());
        p.set(x0 + 9, 2, z0 + 9, Blocks.HAY_BLOCK.defaultBlockState());
        p.set(x0 + 2, 1, z0 + 5, Blocks.BARREL.defaultBlockState());
        // Cute fenced Wheat Garden right behind the cottage (Z = z0+12 .. z0+18)
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState farmland = Blocks.FARMLAND.defaultBlockState();
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        for (int x = x0; x <= x0 + 11; x++) {
            for (int z = z0 + 13; z <= z0 + 18; z++) {
                boolean rim = (x == x0 || x == x0 + 11 || z == z0 + 13 || z == z0 + 18);
                if (rim) {
                    p.set(x, 1, z, fence);
                } else if (x == x0 + 5 && z == z0 + 15) {
                    p.set(x, 0, z, Blocks.WATER.defaultBlockState());
                } else {
                    p.set(x, 0, z, farmland);
                    p.set(x, 1, z, wheat);
                }
            }
        }
        spawnVillageNpc(p, x0 + 6, 1, z0 + 6, 180f, VillagerProfession.FARMER, "المزارع");
    }

    private static void buildArcaneLibrary(StructureBuilder.Placer p, int x0, int z0) {
        buildHouseShell(p, x0, z0, 12, 12, Direction.NORTH,
                Blocks.STONE_BRICKS.defaultBlockState(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        // Full Level-30 Enchanting Room (Enchanting Table + 15 Bookshelves in classic 5x5 ring!)
        int cx = x0 + 6;
        int cz = z0 + 7;
        p.set(cx, 1, cz, Blocks.ENCHANTING_TABLE.defaultBlockState());
        BlockState shelf = Blocks.BOOKSHELF.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean ring = (Math.abs(dx) == 2 || Math.abs(dz) == 2);
                if (!ring) continue;
                // Leave front opening toward North door
                if (dz == -2 && Math.abs(dx) <= 1) continue;
                p.set(cx + dx, 1, cz + dz, shelf);
                p.set(cx + dx, 2, cz + dz, shelf);
            }
        }
        p.set(x0 + 2, 1, z0 + 2, Blocks.LECTERN.defaultBlockState());
        p.set(x0 + 9, 1, z0 + 2, Blocks.BREWING_STAND.defaultBlockState());
        spawnVillageNpc(p, x0 + 3, 1, z0 + 4, 180f, VillagerProfession.LIBRARIAN, "أمين المكتبة");
        placeGlowingSign(p, x0 + 4, 1, z0 - 1, 8, DyeColor.LIGHT_BLUE,
                "★ مكتبة التطوير ★", "تطوير لفل 30 كامل", "مفتوحة للجميع", "سبون بكسل");
    }

    // ---- District 5: Mini 1v1 Duel Arena (centered at cx=30, cz=26, 19x19) ----
    private static void buildDuelArena(StructureBuilder.Placer p, int cx, int cz) {
        BlockState sandstone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        BlockState cutSandstone = Blocks.CUT_SANDSTONE.defaultBlockState();
        BlockState deepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState redWool = Blocks.WOOL.red().defaultBlockState();
        BlockState blueWool = Blocks.WOOL.blue().defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState openGate = Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, false);

        int outerR = 9;
        int ringR = 5;

        // Combat floor (11x11 clear ring) + Raised Spectator Gallery (ringR+1 .. outerR)
        for (int dx = -outerR; dx <= outerR; dx++) {
            for (int dz = -outerR; dz <= outerR; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                int x = cx + dx;
                int z = cz + dz;

                if (ax <= ringR && az <= ringR) {
                    // Arena Combat Floor
                    boolean centerCross = (dx == 0 && Math.abs(dz) <= 1) || (dz == 0 && Math.abs(dx) <= 1);
                    boolean redPad = (dx <= -3 && ax <= 4 && az <= 1);
                    boolean bluePad = (dx >= 3 && ax <= 4 && az <= 1);
                    if (dx == 0 && dz == 0) {
                        p.set(x, 0, z, gold);
                    } else if (centerCross) {
                        p.set(x, 0, z, seaLantern);
                    } else if (redPad) {
                        p.set(x, 0, z, redWool);
                    } else if (bluePad) {
                        p.set(x, 0, z, blueWool);
                    } else {
                        p.set(x, 0, z, ((dx + dz) % 2 == 0) ? sandstone : cutSandstone);
                    }
                } else if (ax == ringR + 1 || az == ringR + 1) {
                    // Inner arena barrier wall (height 2) with 2 Fighter Gates on North & West
                    boolean gate = (dz == -(ringR + 1) && Math.abs(dx) <= 1) || (dx == -(ringR + 1) && Math.abs(dz) <= 1);
                    p.set(x, 0, z, deepslate);
                    if (gate) {
                        if (dx == 0 || dz == 0) p.set(x, 1, z, openGate);
                    } else {
                        p.set(x, 1, z, stoneBricks);
                        p.set(x, 2, z, fence);
                    }
                } else {
                    // Spectator Walkway & Raised Bleachers (Y = 1..2 base, Y = 3 outer rim)
                    boolean outerEdge = (ax == outerR || az == outerR);
                    boolean entryGap = (dz < -ringR && Math.abs(dx) <= 1) || (dx < -ringR && Math.abs(dz) <= 1);
                    p.set(x, 0, z, stoneBricks);
                    if (entryGap) continue;
                    p.set(x, 1, z, deepslate);
                    p.set(x, 2, z, stoneBricks);
                    if (outerEdge) {
                        boolean corner = (ax == outerR && az == outerR);
                        p.set(x, 3, z, corner ? gold : ((dx < 0) ? redWool : blueWool));
                        if (corner || (ax == 0 || az == 0)) {
                            p.set(x, 4, z, lantern);
                        } else {
                            p.set(x, 4, z, fence);
                        }
                    }
                }
            }
        }
        // Spectator access stairs on North-East & South-West outer corners
        BlockState stairS = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        p.set(cx + 3, 1, cz - outerR, stairS);
        p.set(cx + 4, 1, cz - outerR, stairS);
        p.set(cx + 3, 2, cz - outerR + 1, stairS);
        p.set(cx + 4, 2, cz - outerR + 1, stairS);
    }

    // ---- Grand Illuminated Nether Portal Pavilion (X = -15..-6, Z = -33..-24) ----
    private static void buildNetherPortalPavilion(StructureBuilder.Placer p, int x0, int z0) {
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState gilded = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        BlockState crying = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState portalX = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X);
        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();

        // Ornate dark basalt/blackstone courtyard platform (10x10)
        for (int x = x0; x <= x0 + 9; x++) {
            for (int z = z0; z <= z0 + 9; z++) {
                boolean rim = (x == x0 || x == x0 + 9 || z == z0 || z == z0 + 9);
                boolean accent = (x == x0 + 2 || x == x0 + 7) && (z == z0 + 2 || z == z0 + 7);
                p.set(x, 0, z, rim ? gilded : (accent ? crying : blackstone));
            }
        }
        // Corner decorative pillars with glowing Soul Lanterns
        int[][] corners = { {x0, z0}, {x0 + 9, z0}, {x0, z0 + 9}, {x0 + 9, z0 + 9} };
        for (int[] c : corners) {
            p.set(c[0], 1, c[1], gilded);
            p.set(c[0], 2, c[1], crying);
            p.set(c[0], 3, c[1], soulLantern);
        }

        // Grand 5-wide x 6-tall Nether Portal centered at X = x0+2..x0+6, Z = z0+4
        // Complete the full Obsidian frame FIRST so neighbor updates keep every portal block intact & glowing!
        int pz = z0 + 4;
        for (int dx = 2; dx <= 6; dx++) {
            p.set(x0 + dx, 1, pz, (dx == 2 || dx == 6) ? crying : obsidian);
            p.set(x0 + dx, 6, pz, (dx == 2 || dx == 6) ? crying : obsidian);
        }
        for (int y = 2; y <= 5; y++) {
            p.set(x0 + 2, y, pz, obsidian);
            p.set(x0 + 6, y, pz, obsidian);
        }
        for (int y = 2; y <= 5; y++) {
            for (int dx = 3; dx <= 5; dx++) {
                p.set(x0 + dx, y, pz, portalX);
            }
        }
        // Crown crest & front steps
        p.set(x0 + 4, 7, pz, gold);
        p.set(x0 + 3, 7, pz, soulLantern);
        p.set(x0 + 5, 7, pz, soulLantern);
        BlockState step = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        for (int dx = 3; dx <= 5; dx++) {
            p.set(x0 + dx, 1, pz + 1, step);
        }

        placeGlowingSign(p, x0 + 8, 1, z0 + 6, 4, DyeColor.MAGENTA,
                "★ بوابة النذر ★", "جاهزة ومفتوحة للجميع", "انتقل لعالم النذر", "سبون بكسل");
    }

    // ---- DPS Combat Training Dummy Station right outside the 1v1 Duel Arena ----
    private static void buildDpsDummyStation(StructureBuilder.Placer p, int cx, int cz) {
        BlockState deepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState target = Blocks.TARGET.defaultBlockState();
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                p.set(cx + dx, 0, cz + dz, (dx == 0 && dz == 0) ? target : deepslate);
            }
        }
        p.set(cx + 1, 1, cz - 1, fence);
        p.set(cx + 1, 2, cz - 1, lantern);
        p.set(cx + 1, 1, cz + 1, fence);
        p.set(cx + 1, 2, cz + 1, lantern);

        placeGlowingSign(p, cx - 1, 1, cz - 2, 8, DyeColor.ORANGE,
                "⚔ دمية اختبار الدمج", "اضرب لتجربة سلاحك", "تحسب الضربة والـ DPS", "تجمع دمجك بالكامل!");

        if (p.level() instanceof ServerLevel sl) {
            BlockPos wp = p.worldPos(cx, 1, cz);
            float yaw = p.rotateYaw(90.0f); // faces West toward approaching players
            ArmorStand dummy = PixelDpsDummyManager.spawnDpsDummy(
                    sl, wp.getX() + 0.5, wp.getY(), wp.getZ() + 0.5, yaw);
            if (dummy != null) p.trackSpawnedEntity(dummy.getUUID());
        }
    }

    // ---- Lively Roaming Villagers throughout Pixel Spawn ----
    private static void spawnRoamingSpawnVillagers(StructureBuilder.Placer p) {
        if (!(p.level() instanceof ServerLevel sl)) return;
        Object[][] specs = {
                { -7, -6, VillagerProfession.FARMER },
                { 7, -6, VillagerProfession.LIBRARIAN },
                { -7, 7, VillagerProfession.MASON },
                { 7, 7, VillagerProfession.SHEPHERD },
                { -15, 0, VillagerProfession.FISHERMAN },
                { 14, 0, VillagerProfession.BUTCHER },
                { 0, 14, VillagerProfession.CARTOGRAPHER },
                { -24, 13, VillagerProfession.ARMORER },
                { 18, -14, VillagerProfession.TOOLSMITH },
                { -24, -15, VillagerProfession.FLETCHER }
        };
        for (Object[] sp : specs) {
            int dx = (Integer) sp[0];
            int dz = (Integer) sp[1];
            @SuppressWarnings("unchecked")
            ResourceKey<VillagerProfession> prof = (ResourceKey<VillagerProfession>) sp[2];
            BlockPos pos = p.worldPos(dx, 1, dz);
            Villager v = EntityTypes.VILLAGER.create(sl, EntitySpawnReason.STRUCTURE);
            if (v == null) continue;
            float yaw = p.rotateYaw((dx * 37 + dz * 19) % 360);
            v.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
            v.setNoAi(false); // Freely roams around Pixel Spawn!
            v.setInvulnerable(true);
            v.setPersistenceRequired();
            v.setVillagerData(v.getVillagerData()
                    .withProfession(sl.registryAccess(), prof)
                    .withLevel(2));
            PixelVillagerTradeHelper.populateOffersForCurrentLevel(sl, v);
            sl.addFreshEntity(v);
            p.trackSpawnedEntity(v.getUUID());
        }
    }

    // ---- Helpers ----
    private static void buildWallSegment(StructureBuilder.Placer p, int x, int z,
                                         boolean gatePillar, boolean post,
                                         BlockState stoneBricks, BlockState deepslateBricks,
                                         BlockState fence, BlockState lantern) {
        p.set(x, 1, z, deepslateBricks);
        p.set(x, 2, z, (gatePillar || post) ? deepslateBricks : stoneBricks);
        if (gatePillar) {
            p.set(x, 3, z, deepslateBricks);
            p.set(x, 4, z, stoneBricks);
        } else if (post) {
            p.set(x, 3, z, stoneBricks);
            p.set(x, 4, z, lantern);
        } else {
            p.set(x, 3, z, fence);
        }
    }

    private static void placeLamppost(StructureBuilder.Placer p, int x, int z,
                                      BlockState base, BlockState fence, BlockState lantern) {
        p.set(x, 1, z, base);
        p.set(x, 2, z, fence);
        p.set(x, 3, z, fence);
        p.set(x, 4, z, lantern);
    }

    private static void placeMiniTree(StructureBuilder.Placer p, int x, int z) {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState();
        for (int y = 1; y <= 4; y++) p.set(x, y, z, log);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                if (!(dx == 0 && dz == 0)) {
                    p.set(x + dx, 3, z + dz, leaves);
                    p.set(x + dx, 4, z + dz, leaves);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                p.set(x + dx, 5, z + dz, leaves);
            }
        }
        p.set(x, 6, z, leaves);
    }

    private static void placeGlowingSign(StructureBuilder.Placer p, int dx, int dy, int dz,
                                         int rotation16, DyeColor color,
                                         String l1, String l2, String l3, String l4) {
        p.set(dx, dy, dz, Blocks.OAK_SIGN.defaultBlockState()
                .setValue(StandingSignBlock.ROTATION, rotation16));
        BlockPos wp = p.worldPos(dx, dy, dz);
        if (p.level().getBlockEntity(wp) instanceof SignBlockEntity sign) {
            sign.updateText(t -> t
                    .setColor(color)
                    .setHasGlowingText(true)
                    .setMessage(0, Component.literal(l1))
                    .setMessage(1, Component.literal(l2))
                    .setMessage(2, Component.literal(l3))
                    .setMessage(3, Component.literal(l4)), true);
            sign.setWaxed(true);
            sign.setChanged();
            p.level().sendBlockUpdated(wp, sign.getBlockState(), sign.getBlockState(), 3);
        }
    }

    private static void spawnVillageNpc(StructureBuilder.Placer p, int dx, int dy, int dz,
                                        float baseYaw, ResourceKey<VillagerProfession> profession, String name) {
        if (!(p.level() instanceof ServerLevel sl)) return;
        BlockPos pos = p.worldPos(dx, dy, dz);
        Villager v = EntityTypes.VILLAGER.create(sl, EntitySpawnReason.STRUCTURE);
        if (v == null) return;
        float yaw = p.rotateYaw(baseYaw);
        v.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
        v.setYHeadRot(yaw);
        v.setYBodyRot(yaw);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        v.setCustomName(Component.literal(name).withStyle(ChatFormatting.AQUA));
        v.setCustomNameVisible(true);
        v.setVillagerData(v.getVillagerData()
                .withProfession(sl.registryAccess(), profession)
                .withLevel(3));
        PixelVillagerTradeHelper.populateOffersForCurrentLevel(sl, v);
        sl.addFreshEntity(v);
        p.trackSpawnedEntity(v.getUUID());
    }
}
