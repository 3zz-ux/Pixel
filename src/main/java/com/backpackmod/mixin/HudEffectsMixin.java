package com.backpackmod.mixin;

import com.backpackmod.client.PixelHudOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses vanilla's top-right status effect squares whenever Pixel HUD Pro is visible
 * so active potion/beacon/spawn effects render cleanly integrated directly below the Pixel HUD card
 * without ever overlapping coordinates, clock, or biome text.
 */
@Mixin(Hud.class)
public class HudEffectsMixin {
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void backpackmod$hideVanillaTopRightEffects(GuiGraphicsExtractor g, DeltaTracker deltaTracker, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (PixelHudOverlay.isEnabled()
                && !mc.gui.hud.isHidden()
                && !mc.gui.hud.getDebugOverlay().showDebugScreen()
                && mc.gui.screen() == null) {
            ci.cancel();
        }
    }
}
