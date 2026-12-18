package com.backpackmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Pixel Workbench Block:
 * The exclusive crafting station for all Pixel mod tools, backpacks, upgrades, utilities, and megastructures.
 * Right-clicking opens the unified Pixel Workbench GUI with high-stack ingredients, equipped backpack auto-pull,
 * direct item-preserving backpack upgrades, and multi-craft support.
 */
public class PixelWorkbenchBlock extends Block {
    public PixelWorkbenchBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            PixelWorkbenchManager.openGui(sp);
        }
        return InteractionResult.CONSUME;
    }
}
