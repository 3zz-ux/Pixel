package com.backpackmod.mixin;

import com.backpackmod.ModConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smart Mob Grief Control: prevents Endermen from placing carried blocks onto builds.
 */
@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanLeaveBlockGoal")
public class EndermanLeaveBlockMixin {
    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void backpackmod$preventEndermanPlace(CallbackInfoReturnable<Boolean> cir) {
        if (ModConfig.get().smartMobGriefControl) {
            cir.setReturnValue(false);
        }
    }
}
