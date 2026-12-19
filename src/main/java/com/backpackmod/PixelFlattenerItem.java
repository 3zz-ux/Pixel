package com.backpackmod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pixel Area Flattener:
 * - Shift + Left-Click (hit) OR Shift + Right-Click a block to mark Corner 1.
 * - Shift + Left-Click (hit) OR Shift + Right-Click a second block to mark Corner 2 and flatten the entire region!
 *   * Same Y level: flattens that layer + protruding hills/foliage above (up to +16 blocks).
 *   * Different Y levels: clears the exact 3D box between Corner 1 and Corner 2.
 * - Shift + Right-Click in air clears Corner 1 selection.
 * - Protects bedrock & block entities (chests, furnaces, waystones), routes drops into Magnet Backpack, and supports /pixel undo!
 */
public class PixelFlattenerItem extends Item {
    public static final int SAME_Y_EXTRA_HEIGHT = 16;
    private static final long DEBOUNCE_MS = 200L;
    private static final Map<UUID, Long> LAST_ACTION_MS = new ConcurrentHashMap<>();

    public record FlattenBox(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        public long volume() {
            return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        }
    }

    public PixelFlattenerItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).fireResistant());
    }

    public static void clearPlayerState(UUID uuid) {
        LAST_ACTION_MS.remove(uuid);
    }

    /** Pure box calculation (unit-testable). */
    public static FlattenBox computeBox(BlockPos p1, BlockPos p2, int worldMaxY) {
        int minX = Math.min(p1.getX(), p2.getX());
        int maxX = Math.max(p1.getX(), p2.getX());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxZ = Math.max(p1.getZ(), p2.getZ());
        int minY = Math.min(p1.getY(), p2.getY());
        int maxY = (p1.getY() == p2.getY())
                ? Math.min(worldMaxY, p1.getY() + SAME_Y_EXTRA_HEIGHT)
                : Math.max(p1.getY(), p2.getY());
        return new FlattenBox(minX, maxX, minY, maxY, minZ, maxZ);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.flattener_hint1")
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.flattener_hint2")
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.flattener_undo")
                .withStyle(ChatFormatting.GRAY));
        BlockPos pos1 = stack.get(ModRegistry.FLATTENER_POS);
        if (pos1 != null) {
            tooltip.accept(Component.translatable("tooltip.backpackmod.flattener_pos1",
                    pos1.getX(), pos1.getY(), pos1.getZ()).withStyle(ChatFormatting.GREEN));
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(ModRegistry.FLATTENER_POS)) {
            if (!level.isClientSide()) {
                stack.remove(ModRegistry.FLATTENER_POS);
                player.sendOverlayMessage(Component.translatable("message.backpackmod.flattener_cleared"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        return handlePointSelect(player, ctx.getLevel(), ctx.getItemInHand(), ctx.getClickedPos());
    }

    /** Hook for AttackBlockCallback: Shift + Left-Click (hitting a block) selects Corner 1 / flattens to Corner 2! */
    public static InteractionResult onAttackBlock(Player player, Level level, InteractionHand hand, BlockPos pos, Direction dir) {
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof PixelFlattenerItem)) return InteractionResult.PASS;
        return handlePointSelect(player, level, stack, pos);
    }

    private static InteractionResult handlePointSelect(Player player, Level level, ItemStack stack, BlockPos pos) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.PASS;

        long now = System.currentTimeMillis();
        long prev = LAST_ACTION_MS.getOrDefault(sp.getUUID(), 0L);
        if (now - prev < DEBOUNCE_MS) return InteractionResult.SUCCESS;
        LAST_ACTION_MS.put(sp.getUUID(), now);

        BlockPos pos1 = stack.get(ModRegistry.FLATTENER_POS);
        if (pos1 == null) {
            if (!ProtectedStructureManager.canModify(sp, sl, pos) || !ClaimManager.canModify(sp, sl, pos)) return InteractionResult.FAIL;
            stack.set(ModRegistry.FLATTENER_POS, pos.immutable());
            sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                    12, 0.25, 0.25, 0.25, 0.02);
            sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.3f);
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.flattener_pos1_set",
                    pos.getX(), pos.getY(), pos.getZ()));
            return InteractionResult.SUCCESS;
        }

        // Second corner selected — flatten the region!
        stack.remove(ModRegistry.FLATTENER_POS);

        int maxBlocks = ModConfig.get().maxFlattenerBlocks;
        FlattenBox box = computeBox(pos1, pos, sl.getMaxY() - 1);

        // Count actual breakable non-air blocks first so flattening hills doesn't prematurely fail on empty sky air!
        List<BlockPos> targets = new ArrayList<>();
        int skippedProtected = 0;
        long spanFootprint = (long) (box.maxX() - box.minX() + 1) * (box.maxZ() - box.minZ() + 1);
        if (spanFootprint > (long) maxBlocks * 2L) {
            sp.sendSystemMessage(Component.translatable("message.backpackmod.flattener_too_large", maxBlocks));
            sl.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 0.9f);
            return InteractionResult.SUCCESS;
        }

        for (int y = box.maxY(); y >= box.minY(); y--) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    BlockState st = sl.getBlockState(bp);
                    if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                    if (st.getDestroySpeed(sl, bp) < 0 || st.hasBlockEntity() || st.is(ModRegistry.PIXEL_WAYSTONE_BLOCK)
                            || !ProtectedStructureManager.canModify(sp, sl, bp)
                            || !ClaimManager.canModify(sp, sl, bp)) {
                        skippedProtected++;
                        continue;
                    }
                    targets.add(bp);
                    if (targets.size() > maxBlocks) {
                        sp.sendSystemMessage(Component.translatable("message.backpackmod.flattener_too_large", maxBlocks));
                        sl.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 0.9f);
                        return InteractionResult.SUCCESS;
                    }
                }
            }
        }

        if (targets.isEmpty()) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.flattener_empty"));
            return InteractionResult.SUCCESS;
        }

        // Snapshot for /pixel undo and break cleanly with merged loot routing
        Map<BlockPos, BlockState> undoSnapshot = new LinkedHashMap<>(targets.size());
        List<ItemStack> mergedDrops = new ArrayList<>();
        boolean survival = !sp.isCreative();

        for (BlockPos bp : targets) {
            BlockState st = sl.getBlockState(bp);
            undoSnapshot.put(bp.immutable(), st);
            if (survival) {
                List<ItemStack> drops = Block.getDrops(st, sl, bp, null, sp, stack);
                for (ItemStack drop : drops) {
                    mergeStack(mergedDrops, drop);
                }
            }
            sl.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }

        // Deliver merged loot straight to Magnet Backpack -> Inventory -> Ground stacks (zero entity lag!)
        if (survival) {
            for (ItemStack drop : mergedDrops) {
                ItemStack rem = BackpackLogic.insertIntoMagnetBackpacks(sp, drop);
                if (!rem.isEmpty()) {
                    if (!sp.getInventory().add(rem)) {
                        sp.drop(rem, false);
                    }
                }
            }
            sp.getInventory().setChanged();
        }

        StructureBuilder.recordExternalUndo(sp, "item.backpackmod.pixel_flattener", sl.dimension(), undoSnapshot);
        spawnFlattenSweepParticles(sl, box);
        sl.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.7f, 1.25f);
        sp.sendSystemMessage(Component.translatable("message.backpackmod.flattener_done", targets.size()));
        if (skippedProtected > 0) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.flattener_skipped", skippedProtected));
        }
        return InteractionResult.SUCCESS;
    }

    private static void spawnFlattenSweepParticles(ServerLevel sl, FlattenBox box) {
        double y = box.minY() + 0.35;
        double cx = (box.minX() + box.maxX() + 1) * 0.5;
        double cz = (box.minZ() + box.maxZ() + 1) * 0.5;
        double rx = Math.min(12.0, (box.maxX() - box.minX() + 1) * 0.45);
        double rz = Math.min(12.0, (box.maxZ() - box.minZ() + 1) * 0.45);
        sl.sendParticles(ParticleTypes.END_ROD, cx, y, cz, 28, rx, 0.25, rz, 0.02);
        sl.sendParticles(ParticleTypes.WAX_ON, cx, y + 0.15, cz, 20, rx, 0.15, rz, 0.01);
        sl.sendParticles(ParticleTypes.CLOUD, cx, y + 0.1, cz, 14, rx, 0.15, rz, 0.03);
    }

    private static void mergeStack(List<ItemStack> list, ItemStack incoming) {
        if (incoming == null || incoming.isEmpty()) return;
        ItemStack copy = incoming.copy();
        for (ItemStack existing : list) {
            if (ItemStack.isSameItemSameComponents(existing, copy) && existing.getCount() < existing.getMaxStackSize()) {
                int move = Math.min(existing.getMaxStackSize() - existing.getCount(), copy.getCount());
                existing.grow(move);
                copy.shrink(move);
                if (copy.isEmpty()) return;
            }
        }
        if (!copy.isEmpty()) list.add(copy);
    }
}
