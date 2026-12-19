package com.backpackmod.mixin;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Ensures optional Xaero's Minimap & Xaero's World Map mixins are ONLY applied when their
 * respective mod is installed, keeping Pixel Mod 100% standalone and crash-free without Xaero.
 */
public class PixelMixinPlugin implements IMixinConfigPlugin {
    private static final boolean HAS_WORLDMAP = FabricLoader.getInstance().isModLoaded("xaeroworldmap");
    private static final boolean HAS_MINIMAP = FabricLoader.getInstance().isModLoaded("xaerominimap");

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".XaeroWorldMapHighlighterMixin")) {
            return HAS_WORLDMAP;
        }
        if (mixinClassName.endsWith(".XaeroMinimapHighlighterMixin")) {
            return HAS_MINIMAP;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
