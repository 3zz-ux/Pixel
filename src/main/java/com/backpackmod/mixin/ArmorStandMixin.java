package com.backpackmod.mixin;

import com.backpackmod.PixelDpsDummyManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Intercepts hits & interactions on Pixel DPS Combat Training Dummies:
 * - Captures exact real weapon damage (including enchants, crits, potions, bows & tridents) without breaking the dummy.
 * - Accumulates live combo damage + DPS readout above the dummy & in the attacker's action bar.
 * - Prevents Survival players from removing the dummy's gear (Creative + Shift-hit removes the dummy cleanly).
 */
@Mixin(ArmorStand.class)
public abstract class ArmorStandMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void backpackmod$interceptDpsDummyHit(ServerLevel level, DamageSource source, float amount,
                                                  CallbackInfoReturnable<Boolean> cir) {
        ArmorStand self = (ArmorStand) (Object) this;
        if (!PixelDpsDummyManager.isDpsDummy(self)) return;

        // Allow Creative Admin to remove the dummy by Sneak + Punching it
        if (source.getEntity() instanceof Player p && p.isCreative() && p.isShiftKeyDown()) {
            return;
        }
        PixelDpsDummyManager.onDummyHit(self, level, source, amount);
        cir.setReturnValue(true);
    }

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void backpackmod$protectDpsDummyGear(Player player, InteractionHand hand, Vec3 location,
                                                 CallbackInfoReturnable<InteractionResult> cir) {
        ArmorStand self = (ArmorStand) (Object) this;
        if (!PixelDpsDummyManager.isDpsDummy(self)) return;
        if (player != null && !player.isCreative()) {
            cir.setReturnValue(InteractionResult.CONSUME);
        }
    }
}
