package com.backpackmod.mixin;

import com.backpackmod.client.xaero.PixelWorldMapHighlighter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.highlight.AbstractHighlighter;
import xaero.map.highlight.HighlighterRegistry;

/**
 * Registers Pixel Mod's Land Claim, Clan Territory, and Golden Spawn Safe-Zone highlighter
 * directly into Xaero's World Map HighlighterRegistry right before it seals.
 */
@Mixin(value = HighlighterRegistry.class, remap = false)
public abstract class XaeroWorldMapHighlighterMixin {
    @Shadow
    public abstract void register(AbstractHighlighter highlighter);

    @Inject(method = "end", at = @At("HEAD"))
    private void backpackmod$registerPixelWorldMapHighlighter(CallbackInfo ci) {
        this.register(new PixelWorldMapHighlighter());
    }
}
