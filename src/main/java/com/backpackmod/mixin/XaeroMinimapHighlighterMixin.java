package com.backpackmod.mixin;

import com.backpackmod.client.xaero.PixelMinimapHighlighter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.minimap.highlight.AbstractHighlighter;
import xaero.common.minimap.highlight.HighlighterRegistry;

/**
 * Registers Pixel Mod's Land Claim, Clan Territory, and Golden Spawn Safe-Zone highlighter
 * directly into Xaero's Minimap HighlighterRegistry right before it seals.
 */
@Mixin(value = HighlighterRegistry.class, remap = false)
public abstract class XaeroMinimapHighlighterMixin {
    @Shadow
    public abstract void register(AbstractHighlighter highlighter);

    @Inject(method = "end", at = @At("HEAD"))
    private void backpackmod$registerPixelMinimapHighlighter(CallbackInfo ci) {
        this.register(new PixelMinimapHighlighter());
    }
}
