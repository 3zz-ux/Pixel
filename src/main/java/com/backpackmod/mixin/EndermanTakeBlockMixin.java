package com.backpackmod.mixin;

import com.backpackmod.ModConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smart Mob Grief Control: prevents Endermen from picking up blocks anywhere in the world.
 */
@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal")
public class EndermanTakeBlockMixin {
    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void backpackmod$preventEndermanPickup(CallbackInfoReturnable<Boolean> cir) {
        if (ModConfig.get().smartMobGriefControl) {
            cir.setReturnValue(false);
        }
    }
}
