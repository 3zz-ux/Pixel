package com.backpackmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Pixel Chunk Anchor Block:
 * Keeps surrounding chunks (1x1 or 3x3) force-loaded while the owner or any Clan member is online.
 * Right-click cycles radius/active state & displays live status; Shift+Right-click toggles border preview.
 */
public class PixelChunkAnchorBlock extends Block {
    public PixelChunkAnchorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof ServerPlayer sp) {
            ChunkAnchorManager.onPlaced(sp, pos);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            ChunkAnchorManager.onInteract(sp, pos, sp.isShiftKeyDown());
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            ChunkAnchorManager.onBroken(level, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
