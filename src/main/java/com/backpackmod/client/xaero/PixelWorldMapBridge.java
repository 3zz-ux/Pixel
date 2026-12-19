package com.backpackmod.client.xaero;

import com.backpackmod.PixelMapPayloads;
import com.backpackmod.client.PixelClientMapData;
import java.util.Iterator;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.MapProcessor;
import xaero.map.WorldMap;
import xaero.map.WorldMapSession;
import xaero.map.radar.tracker.system.IPlayerTrackerSystem;
import xaero.map.radar.tracker.system.ITrackedPlayerReader;
import xaero.map.world.MapDimension;
import xaero.map.world.MapWorld;

/**
 * Isolated Xaero's World Map bridge (ONLY classloaded when xaeroworldmap is installed):
 * - Registers live Clan Radar Player Tracker System so Clan members appear anywhere on the World Map.
 * - Immediately invalidates cached highlight region hashes when Land Claims or Pixel Spawn change.
 */
public final class PixelWorldMapBridge {
    private static boolean trackerRegistered = false;

    private static final ITrackedPlayerReader<PixelMapPayloads.ClanMemberPos> CLAN_READER =
            new ITrackedPlayerReader<>() {
                @Override
                public UUID getId(PixelMapPayloads.ClanMemberPos player) {
                    return player.uuid();
                }

                @Override
                public double getX(PixelMapPayloads.ClanMemberPos player) {
                    return player.x();
                }

                @Override
                public double getY(PixelMapPayloads.ClanMemberPos player) {
                    return player.y();
                }

                @Override
                public double getZ(PixelMapPayloads.ClanMemberPos player) {
                    return player.z();
                }

                @Override
                public ResourceKey<Level> getDimension(PixelMapPayloads.ClanMemberPos player) {
                    return PixelXaeroColors.parseDimensionKey(player.dimension());
                }
            };

    private static final IPlayerTrackerSystem<PixelMapPayloads.ClanMemberPos> CLAN_TRACKER =
            new IPlayerTrackerSystem<>() {
                @Override
                public ITrackedPlayerReader<PixelMapPayloads.ClanMemberPos> getReader() {
                    return CLAN_READER;
                }

                @Override
                public Iterator<PixelMapPayloads.ClanMemberPos> getTrackedPlayerIterator() {
                    return PixelClientMapData.getClanMembers().iterator();
                }
            };

    public static void ensureRegistered() {
        if (trackerRegistered) return;
        if (WorldMap.playerTrackerSystemManager != null) {
            WorldMap.playerTrackerSystemManager.register("pixel_clan_radar", CLAN_TRACKER);
            trackerRegistered = true;
        }
    }

    public static void refreshHighlights() {
        WorldMapSession session = WorldMapSession.getCurrentSession();
        if (session == null) return;
        MapProcessor processor = session.getMapProcessor();
        if (processor == null) return;
        MapWorld mapWorld = processor.getMapWorld();
        if (mapWorld == null) return;
        for (MapDimension dim : mapWorld.getDimensionsList()) {
            if (dim == null) continue;
            if (dim.getHighlightHandler() != null) {
                dim.getHighlightHandler().clearCachedHashes();
            }
            dim.onClearCachedHighlightHashes();
        }
    }

    private PixelWorldMapBridge() {}
}
