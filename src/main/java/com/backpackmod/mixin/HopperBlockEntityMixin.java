package com.backpackmod.mixin;

import com.backpackmod.PadlockManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents hoppers from draining items out of any container locked with a Pixel Padlock.
 */
@Mixin(HopperBlockEntity.class)
public class HopperBlockEntityMixin {
    @Inject(method = "getSourceContainer", at = @At("HEAD"), cancellable = true)
    private static void backpackmod$protectLockedContainers(Level level, Hopper hopper, BlockPos pos, BlockState state,
                                                            CallbackInfoReturnable<Container> cir) {
        if (level != null && !level.isClientSide() && pos != null && PadlockManager.isLocked(level, pos)) {
            cir.setReturnValue(null);
        }
    }
}
