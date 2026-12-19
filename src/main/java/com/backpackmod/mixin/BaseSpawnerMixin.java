package com.backpackmod.mixin;

import com.backpackmod.ProtectedStructureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Halts Mob Trap spawner ticking cleanly whenever the Mob Trap's ON/OFF power switch is turned OFF,
 * eliminating spawn lag completely without breaking or removing spawner blocks.
 */
@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void backpackmod$respectMobTrapSwitch(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (!ProtectedStructureManager.areSpawnersEnabledAt(level, pos)) {
            ci.cancel();
        }
    }
}
