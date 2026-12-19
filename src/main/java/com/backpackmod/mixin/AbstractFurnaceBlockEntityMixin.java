package com.backpackmod.mixin;

import com.backpackmod.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Powers sub-tick Super Furnace smelting when ModConfig.furnaceCookTicks < 1.0:
 * - 0.5   -> 2 items smelted per tick (40 items/sec)
 * - 0.1   -> 10 items smelted per tick (200 items/sec)
 * - 0.01  -> 100 items smelted per tick (2,000 items/sec)
 * - 0.001 -> 1,000 items smelted per tick (20,000 items/sec!)
 * Works on Furnaces, Blast Furnaces, and Smokers with authentic fuel, XP, and output stack support.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    @Shadow
    private int cookingTotalTime;

    private static final ThreadLocal<Boolean> BACKPACKMOD_SUBTICK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void backpackmod$syncLiveCookTotalTime(ServerLevel level, BlockPos pos, BlockState state,
                                                          AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        int desired = Math.max(1, (int) Math.round(ModConfig.get().furnaceCookTicks));
        AbstractFurnaceBlockEntityMixin self = (AbstractFurnaceBlockEntityMixin) (Object) furnace;
        if (self.cookingTotalTime > desired) {
            self.cookingTotalTime = desired;
        }
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void backpackmod$subTickSuperCook(ServerLevel level, BlockPos pos, BlockState state,
                                                     AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        if (BACKPACKMOD_SUBTICK.get()) return;
        double cookTicks = ModConfig.get().furnaceCookTicks;
        if (cookTicks >= 1.0) return;

        // Fast-exit when input slot is empty (zero overhead on idle furnaces)
        if (furnace.getItem(0).isEmpty()) return;

        int totalCycles = Math.min(1000, Math.max(2, (int) Math.round(1.0 / Math.max(0.001, cookTicks))));
        int extraCycles = totalCycles - 1;

        BACKPACKMOD_SUBTICK.set(Boolean.TRUE);
        try {
            for (int i = 0; i < extraCycles; i++) {
                if (furnace.getItem(0).isEmpty()) break;
                int beforeIn = furnace.getItem(0).getCount();
                int beforeOut = furnace.getItem(2).getCount();
                BlockState curState = level.getBlockState(pos);
                AbstractFurnaceBlockEntity.serverTick(level, pos, curState, furnace);
                // Stop immediately if out of fuel, unsmeltable, or output slot is full
                if (furnace.getItem(0).getCount() == beforeIn && furnace.getItem(2).getCount() == beforeOut) {
                    break;
                }
            }
        } finally {
            BACKPACKMOD_SUBTICK.set(Boolean.FALSE);
        }
    }
}
