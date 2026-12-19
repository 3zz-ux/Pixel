package com.backpackmod.client.xaero;

import com.backpackmod.client.PixelClientMapData;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.highlight.ChunkHighlighter;

/**
 * Xaero's World Map ChunkHighlighter rendering colored Pixel Land Claims, Clan Territories,
 * and Golden Pixel Spawn Safe-Zones directly onto the World Map with crisp borders & hover tooltips.
 */
public class PixelWorldMapHighlighter extends ChunkHighlighter {
    private final int[] colorStore = new int[5];

    public PixelWorldMapHighlighter() {
        super(true);
    }

    @Override
    public int calculateRegionHash(ResourceKey<Level> dimension, int regionX, int regionZ) {
        return PixelClientMapData.regionHash(dimension, regionX, regionZ);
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
    public Component getChunkHighlightSubtleTooltip(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        return PixelXaeroColors.buildTerritoryTooltip(PixelClientMapData.getTerritory(dimension, chunkX, chunkZ));
    }

    @Override
    public Component getChunkHighlightBluntTooltip(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        return null;
    }

    @Override
    public void addMinimapBlockHighlightTooltips(List<Component> list, ResourceKey<Level> dimension,
                                                 int blockX, int blockZ, int width) {
        Component tip = PixelXaeroColors.buildTerritoryTooltip(
                PixelClientMapData.getTerritory(dimension, blockX >> 4, blockZ >> 4));
        if (tip != null) {
            list.add(tip);
        }
    }
}
