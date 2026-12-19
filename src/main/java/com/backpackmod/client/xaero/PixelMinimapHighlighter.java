package com.backpackmod.client.xaero;

import com.backpackmod.client.PixelClientMapData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.minimap.highlight.ChunkHighlighter;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;

/**
 * Xaero's Minimap ChunkHighlighter rendering colored Pixel Land Claims, Clan Territories,
 * and Golden Pixel Spawn Safe-Zones directly onto the Minimap + Info Display tooltips.
 */
public class PixelMinimapHighlighter extends ChunkHighlighter {
    private final int[] colorStore = new int[5];

    public PixelMinimapHighlighter() {
        super(true);
    }

    @Override
    public boolean regionHasHighlights(ResourceKey<Level> dimension, int regionX, int regionZ) {
        return PixelClientMapData.regionHasHighlights(dimension, regionX, regionZ);
    }

    @Override
    public boolean chunkIsHighlit(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        return PixelClientMapData.getTerritory(dimension, chunkX, chunkZ) != null;
    }

    @Override
    protected int[] getColors(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        return PixelXaeroColors.fillChunkColors(dimension, chunkX, chunkZ, this.colorStore);
    }

    @Override
    public void addChunkHighlightTooltips(InfoDisplayCompiler compiler, ResourceKey<Level> dimension,
                                          int chunkX, int chunkZ, int width) {
        Component tip = PixelXaeroColors.buildTerritoryTooltip(
                PixelClientMapData.getTerritory(dimension, chunkX, chunkZ));
        if (tip != null) {
            compiler.addLine(tip);
        }
    }
}
