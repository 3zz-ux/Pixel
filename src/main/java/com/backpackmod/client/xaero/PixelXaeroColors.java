package com.backpackmod.client.xaero;

import com.backpackmod.client.PixelClientMapData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Shared pure-Java helper for Xaero highlighter color packing, perimeter edge detection,
 * rich localized chunk hover tooltips, and dimension ResourceKey parsing.
 */
public final class PixelXaeroColors {
    private static final int FILL_ALPHA = 92;    // ~36% translucent interior fill
    private static final int BORDER_ALPHA = 215; // ~84% crisp outer perimeter border

    /**
     * Packs standard 0xRRGGBB + alpha (0..255) into Xaero's native 0xBBGGRRAA highlighter integer.
     */
    public static int packXaeroColor(int rgb, int alpha) {
        int b = rgb & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int r = (rgb >> 16) & 0xFF;
        return (b << 24) | (g << 16) | (r << 8) | (alpha & 0xFF);
    }

    /**
     * Populates Xaero's 5-element ChunkHighlighter color array:
     * [0] = center fill, [1] = North (z-1), [2] = East (x+1), [3] = South (z+1), [4] = West (x-1).
     */
    public static int[] fillChunkColors(ResourceKey<Level> dimension, int chunkX, int chunkZ, int[] store) {
        PixelClientMapData.ChunkTerritoryInfo self = PixelClientMapData.getTerritory(dimension, chunkX, chunkZ);
        if (self == null) return null;

        int fill = packXaeroColor(self.colorRgb(), FILL_ALPHA);
        int border = packXaeroColor(self.colorRgb(), BORDER_ALPHA);
        String key = self.zoneKey();

        PixelClientMapData.ChunkTerritoryInfo north = PixelClientMapData.getTerritory(dimension, chunkX, chunkZ - 1);
        PixelClientMapData.ChunkTerritoryInfo east = PixelClientMapData.getTerritory(dimension, chunkX + 1, chunkZ);
        PixelClientMapData.ChunkTerritoryInfo south = PixelClientMapData.getTerritory(dimension, chunkX, chunkZ + 1);
        PixelClientMapData.ChunkTerritoryInfo west = PixelClientMapData.getTerritory(dimension, chunkX - 1, chunkZ);

        store[0] = fill;
        store[1] = sameZone(north, key) ? fill : border;
        store[2] = sameZone(east, key) ? fill : border;
        store[3] = sameZone(south, key) ? fill : border;
        store[4] = sameZone(west, key) ? fill : border;
        return store;
    }

    private static boolean sameZone(PixelClientMapData.ChunkTerritoryInfo other, String key) {
        return other != null && key.equals(other.zoneKey());
    }

    public static Component buildTerritoryTooltip(PixelClientMapData.ChunkTerritoryInfo info) {
        if (info == null) return null;
        if (info.isSpawn()) {
            return Component.translatable("gui.backpackmod.map_spawn_tooltip", info.landName())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        }
        MutableComponent base;
        if (info.clanTag() != null && !info.clanTag().isBlank()) {
            base = Component.literal("[" + info.clanTag() + "] ")
                    .withStyle(s -> s.withColor(info.colorRgb()).withBold(true))
                    .append(Component.literal(info.landName()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" (" + info.ownerName() + ")").withStyle(ChatFormatting.GRAY));
        } else {
            base = Component.literal(info.landName())
                    .withStyle(s -> s.withColor(info.colorRgb()).withBold(true))
                    .append(Component.literal(" (" + info.ownerName() + ")").withStyle(ChatFormatting.GRAY));
        }
        if (info.noEntry()) {
            base.append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("gui.backpackmod.map_tag_no_entry").withStyle(ChatFormatting.RED));
        } else if (info.allowPvp()) {
            base.append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("gui.backpackmod.map_tag_pvp").withStyle(ChatFormatting.RED));
        }
        return base;
    }

    public static ResourceKey<Level> parseDimensionKey(String dimId) {
        if (dimId == null || dimId.isBlank()) return Level.OVERWORLD;
        try {
            return ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimId));
        } catch (Exception e) {
            return Level.OVERWORLD;
        }
    }

    private PixelXaeroColors() {}
}
