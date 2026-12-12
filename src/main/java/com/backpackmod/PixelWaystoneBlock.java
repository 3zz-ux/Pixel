package com.backpackmod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Placeable Pixel Waystone monument block.
 * Placing registers a shared Waystone at this spot; right-clicking opens the multi-location teleport menu.
 */
public class PixelWaystoneBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);

    public PixelWaystoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof ServerPlayer sp) {
            Component customName = stack.get(DataComponents.CUSTOM_NAME);
            String name = customName != null ? customName.getString().trim() : "";
            if (!name.isEmpty()) {
                WaystoneManager.addAtPlayer(sp, name, true, true, pos);
                WaystoneManager.openGui(sp);
            } else {
                WaystoneEntry added = WaystoneManager.addAtPlayerSilent(sp, "", true, true, pos);
                if (added != null) {
                    WaystoneManager.openGuiForPlacement(sp, added.id());
                }
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            WaystoneManager.openGui(sp);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            String dim = level.dimension().identifier().toString();
            WaystoneManager.removeAtBlock(dim, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
