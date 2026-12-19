package com.backpackmod;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Hammer AOE, Tree Capitator (with Fast Leaf Decay & Auto-Replant), and Vein Miner. */
public final class BreakActions {
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    private static final int MAX_FAST_LEAVES = 256;

    public enum PreviewMode {
        NONE,
        HAMMER_AOE,
        VEIN_MINER,
        TREE_CAPITATOR
    }

    public record PreviewResult(PreviewMode mode, List<BlockPos> targets) {
        public static final PreviewResult EMPTY = new PreviewResult(PreviewMode.NONE, List.of());
    }

    /** PlayerBlockBreakEvents.BEFORE: return false to cancel the vanilla break (we handled it). */
    public static boolean before(Level level, Player player, BlockPos pos, BlockState state, BlockEntity be) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return true;
        if (!ProtectedStructureManager.canModify(sp, sl, pos)) return false;
        if (!ClaimManager.canModify(sp, sl, pos)) return false;
        ItemStack tool = sp.getMainHandItem();
        ModConfig cfg = ModConfig.get();

        if (sp.isShiftKeyDown() && canBreak(sl, sp, pos, state, tool)) {
            if (state.is(BlockTags.LOGS) && tool.is(ItemTags.AXES)) { // Tree Capitator
                Block logBlock = state.getBlock();
                List<BlockPos> logs = findChain(sl, sp, pos, tool, s -> s.is(BlockTags.LOGS), cfg.treeCapitatorMaxLogs);
                List<BlockPos> stumps = findStumpPositions(sl, logs);

                for (BlockPos f : logs) {
                    breakNoDamage(sl, sp, f, tool);
                }

                if (cfg.treeCapitatorFastLeafDecay) {
                    breakConnectedLeaves(sl, sp, logs, tool);
                }

                if (cfg.treeCapitatorAutoReplant && !stumps.isEmpty()) {
                    tryAutoReplant(sl, sp, logBlock, stumps);
                }
                return false;
            }
            if (state.is(ORES) && tool.is(ItemTags.PICKAXES)) { // Vein Miner (pickaxe or hammer)
                Block ore = state.getBlock();
                for (BlockPos f : findChain(sl, sp, pos, tool, s -> s.is(ore), cfg.veinMinerMaxBlocks)) {
                    breakNoDamage(sl, sp, f, tool);
                }
                return false;
            }
        }

        int aoe = aoeSize(tool);
        if (aoe > 1) { // Hammer or Excavator AOE
            List<BlockPos> extra = findHammerAreaTargets(sl, sp, pos, face(sp, pos), tool, aoe, false);
            for (BlockPos p : extra) {
                breakNoDamage(sl, sp, p, tool);
            }
            if (!extra.isEmpty()) {
                spawnToolImpactParticles(sl, pos, tool);
            }
        }
        return true; // origin block breaks normally (Fortune / Silk Touch apply via the tool)
    }

    private static void spawnToolImpactParticles(ServerLevel sl, BlockPos center, ItemStack tool) {
        double cx = center.getX() + 0.5;
        double cy = center.getY() + 0.5;
        double cz = center.getZ() + 0.5;
        if (tool.getItem() instanceof HammerItem) {
            // Crisp radial spark & dust burst for weighty hammer slam feel
            sl.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 10, 0.55, 0.45, 0.55, 0.14);
            sl.sendParticles(ParticleTypes.CLOUD, cx, cy, cz, 6, 0.45, 0.25, 0.45, 0.04);
            sl.playSound(null, center, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.16f, 0.72f);
        } else if (tool.getItem() instanceof ExcavatorItem) {
            // Crisp sweeping dust puff for wide earth-scoop dig
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, cx, cy + 0.1, cz, 1, 0.0, 0.0, 0.0, 0.0);
            sl.sendParticles(ParticleTypes.POOF, cx, cy, cz, 8, 0.6, 0.25, 0.6, 0.05);
        }
    }

    public static int aoeSize(ItemStack tool) {
        if (tool.getItem() instanceof HammerItem h) return h.size();
        if (tool.getItem() instanceof ExcavatorItem e) return e.size();
        return 1;
    }

    /** Computes preview targets and mode for Hammers, Excavators, Vein Miner (Shift + Pickaxe), and Tree Capitator (Shift + Axe). */
    public static PreviewResult previewTargets(Level level, Player player, BlockPos pos, Direction face, ItemStack tool) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !level.mayInteract(player, pos)) return PreviewResult.EMPTY;
        ModConfig cfg = ModConfig.get();

        if (player.isShiftKeyDown() && canBreak(level, player, pos, state, tool)) {
            if (state.is(BlockTags.LOGS) && tool.is(ItemTags.AXES)) {
                return new PreviewResult(PreviewMode.TREE_CAPITATOR,
                        findChain(level, player, pos, tool, s -> s.is(BlockTags.LOGS), cfg.treeCapitatorMaxLogs));
            }
            if (state.is(ORES) && tool.is(ItemTags.PICKAXES)) {
                Block ore = state.getBlock();
                return new PreviewResult(PreviewMode.VEIN_MINER,
                        findChain(level, player, pos, tool, s -> s.is(ore), cfg.veinMinerMaxBlocks));
            }
        }

        int aoe = aoeSize(tool);
        if (aoe > 1) {
            if (cfg.hammerAlwaysOutline || player.isShiftKeyDown()) {
                return new PreviewResult(PreviewMode.HAMMER_AOE,
                        findHammerAreaTargets(level, player, pos, face, tool, aoe, true));
            }
        }

        return PreviewResult.EMPTY;
    }

    /** Kept for compatibility with any caller expecting just the target list. */
    public static List<BlockPos> previewHammerTargets(Level level, Player player, BlockPos pos, Direction face, ItemStack tool) {
        return previewTargets(level, player, pos, face, tool).targets();
    }

    private static List<BlockPos> findHammerAreaTargets(Level level, Player player, BlockPos pos, Direction face,
                                                        ItemStack tool, int size, boolean includeOrigin) {
        List<BlockPos> targets = new ArrayList<>();
        if (includeOrigin) {
            BlockState originState = level.getBlockState(pos);
            if (!originState.isAir() && level.mayInteract(player, pos)
                    && (player.isCreative() || originState.getDestroySpeed(level, pos) >= 0)) {
                targets.add(pos);
            }
        }
        for (BlockPos p : HammerItem.area(pos, face, size)) {
            if (p.equals(pos)) continue;
            BlockState s = level.getBlockState(p);
            if (tool.getDestroySpeed(s) > 1.0f && canBreak(level, player, p, s, tool)) {
                targets.add(p);
            }
        }
        return targets;
    }

    /** Clears non-persistent leaves adjacent to felled logs (up to 4 hops away, bounded by MAX_FAST_LEAVES). */
    private static void breakConnectedLeaves(ServerLevel level, ServerPlayer player, List<BlockPos> logs, ItemStack tool) {
        Set<BlockPos> visited = new HashSet<>(logs);
        ArrayDeque<Map.Entry<BlockPos, Integer>> queue = new ArrayDeque<>();
        for (BlockPos log : logs) {
            queue.add(Map.entry(log, 0));
        }

        List<BlockPos> leavesToBreak = new ArrayList<>();
        while (!queue.isEmpty() && leavesToBreak.size() < MAX_FAST_LEAVES) {
            var entry = queue.poll();
            BlockPos cur = entry.getKey();
            int dist = entry.getValue();
            if (dist >= 4) continue;

            for (Direction dir : Direction.values()) {
                BlockPos next = cur.relative(dir);
                if (!visited.add(next)) continue;
                BlockState ns = level.getBlockState(next);
                if (!ns.is(BlockTags.LEAVES)) continue;
                if (ns.hasProperty(LeavesBlock.PERSISTENT) && ns.getValue(LeavesBlock.PERSISTENT)) continue;
                if (!level.mayInteract(player, next)) continue;
                if (!ProtectedStructureManager.canModify(player, level, next)) continue;
                if (!ClaimManager.canModify(player, level, next)) continue;

                leavesToBreak.add(next);
                queue.add(Map.entry(next, dist + 1));
                if (leavesToBreak.size() >= MAX_FAST_LEAVES) break;
            }
        }

        for (BlockPos leafPos : leavesToBreak) {
            BlockState ls = level.getBlockState(leafPos);
            if (ls.isAir()) continue;
            if (!player.isCreative()) {
                // Drop natural leaf loot (saplings, apples, sticks) without Silk Touching leaves
                Block.dropResources(ls, level, leafPos, null, player, ItemStack.EMPTY);
            }
            level.destroyBlock(leafPos, false, player);
        }
    }

    /** Finds the lowest log block(s) sitting directly on soil (supports 1x1 and 2x2 trunks). */
    private static List<BlockPos> findStumpPositions(ServerLevel level, List<BlockPos> logs) {
        if (logs.isEmpty()) return List.of();
        int minY = Integer.MAX_VALUE;
        for (BlockPos p : logs) {
            if (p.getY() < minY) minY = p.getY();
        }
        List<BlockPos> stumps = new ArrayList<>();
        for (BlockPos p : logs) {
            if (p.getY() != minY) continue;
            BlockState below = level.getBlockState(p.below());
            if (below.is(BlockTags.DIRT) || below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.MUD)) {
                stumps.add(p);
            }
        }
        return stumps;
    }

    private static void tryAutoReplant(ServerLevel level, ServerPlayer player, Block logBlock, List<BlockPos> stumps) {
        Identifier logId = BuiltInRegistries.BLOCK.getKey(logBlock);
        if (!"minecraft".equals(logId.getNamespace())) return;
        String saplingPath = TreeSaplingMatcher.saplingPathForLogPath(logId.getPath());
        if (saplingPath == null) return;

        Block saplingBlock = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", saplingPath));
        if (saplingBlock == null || saplingBlock == Blocks.AIR) return;
        Item saplingItem = saplingBlock.asItem();

        for (BlockPos stump : stumps) {
            if (!level.getBlockState(stump).isAir()) continue;
            if (!saplingBlock.defaultBlockState().canSurvive(level, stump)) continue;

            if (player.isCreative() || consumeSapling(level, player, stump, saplingItem)) {
                level.setBlockAndUpdate(stump, saplingBlock.defaultBlockState());
            }
        }
    }

    private static boolean consumeSapling(ServerLevel level, ServerPlayer player, BlockPos stump, Item saplingItem) {
        // 1. Prefer a dropped sapling entity right around the felled tree
        AABB search = new AABB(stump).inflate(8.0, 12.0, 8.0);
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, search,
                ie -> ie.isAlive() && ie.getItem().is(saplingItem))) {
            ItemStack st = entity.getItem();
            st.shrink(1);
            if (st.isEmpty()) entity.discard();
            else entity.setItem(st);
            return true;
        }
        // 2. Otherwise consume 1 sapling from player's inventory
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(saplingItem)) {
                st.shrink(1);
                inv.setItem(i, st.isEmpty() ? ItemStack.EMPTY : st);
                return true;
            }
        }
        return false;
    }

    private static Direction face(ServerPlayer p, BlockPos pos) {
        HitResult hr = p.pick(p.blockInteractionRange(), 1.0f, false);
        if (hr instanceof BlockHitResult b && b.getBlockPos().equals(pos)) return b.getDirection();
        return Direction.orderedByNearest(p)[0];
    }

    private static boolean canBreak(Level l, Player p, BlockPos pos, BlockState s, ItemStack tool) {
        if (s.isAir() || s.getDestroySpeed(l, pos) < 0 || !l.mayInteract(p, pos)) return false;
        if (!l.isClientSide() && (!ProtectedStructureManager.canModify(p, l, pos) || !ClaimManager.canModify(p, l, pos))) return false;
        return !s.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(s);
    }

    private static List<BlockPos> findChain(Level l, Player p, BlockPos origin, ItemStack tool, Predicate<BlockState> match, int max) {
        Set<BlockPos> seen = new HashSet<>(List.of(origin));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(origin));
        List<BlockPos> found = new ArrayList<>();
        while (!queue.isEmpty() && found.size() < max) {
            BlockPos c = queue.poll();
            found.add(c);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos n = c.offset(dx, dy, dz);
                        if (!seen.add(n)) continue;
                        BlockState s = l.getBlockState(n);
                        if (match.test(s) && canBreak(l, p, n, s, tool)) queue.add(n);
                    }
                }
            }
        }
        return found;
    }

    /** Drops resolve through the held tool, so Fortune and Silk Touch apply to every block. */
    private static void breakNoDamage(ServerLevel l, ServerPlayer p, BlockPos pos, ItemStack tool) {
        BlockState s = l.getBlockState(pos);
        if (s.isAir()) return;
        BlockEntity be = l.getBlockEntity(pos);
        if (!p.isCreative()) Block.dropResources(s, l, pos, be, p, tool); // also spawns ore XP
        l.destroyBlock(pos, false, p);
    }

    private BreakActions() {}
}
