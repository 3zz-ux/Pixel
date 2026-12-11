package com.backpackmod;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Right-click harvest & auto-replant for mature crops and Nether Wart.
 * Holding any Hoe harvests a 3x3 area (configurable radius); bare hand/other items harvest 1x1.
 */
public final class CropHarvestHandler {
    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (!ModConfig.get().rightClickCropHarvest) return InteractionResult.PASS;

        BlockPos center = hit.getBlockPos();
        BlockState centerState = level.getBlockState(center);
        if (!isMatureCrop(centerState)) return InteractionResult.PASS;

        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;

        ItemStack held = player.getMainHandItem();
        int radius = held.is(ItemTags.HOES) ? ModConfig.get().hoeHarvestRadius : 0;
        int harvested = 0;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                if (!sl.mayInteract(player, pos)) continue;
                BlockState state = sl.getBlockState(pos);
                if (!isMatureCrop(state)) continue;

                harvestAndReplant(sl, player, pos, state, held);
                harvested++;
            }
        }

        if (harvested > 0) {
            sl.playSound(null, center, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.85f, 1.05f);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    public static boolean isMatureCrop(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (block instanceof NetherWartBlock) {
            return state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        }
        return false;
    }

    private static void harvestAndReplant(ServerLevel level, Player player, BlockPos pos, BlockState state, ItemStack tool) {
        Block block = state.getBlock();
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, tool);
        Item seedItem = block.asItem();

        // Consume 1 matching seed/crop item from drops to replant fairly
        boolean consumedSeed = false;
        for (ItemStack drop : drops) {
            if (!consumedSeed && drop.is(seedItem) && drop.getCount() > 0) {
                drop.shrink(1);
                consumedSeed = true;
            }
            if (!drop.isEmpty()) {
                Block.popResource(level, pos, drop);
            }
        }

        if (block instanceof CropBlock crop) {
            level.setBlockAndUpdate(pos, crop.getStateForAge(0));
        } else if (block instanceof NetherWartBlock) {
            level.setBlockAndUpdate(pos, state.setValue(NetherWartBlock.AGE, 0));
        }
    }

    private CropHarvestHandler() {}
}
