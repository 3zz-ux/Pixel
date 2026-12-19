package com.backpackmod.client;

import com.backpackmod.PixelMapPayloads;
import com.backpackmod.client.xaero.PixelXaeroCompat;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Thread-safe client-side map cache for Pixel territories (Land Claims, Clan Territories, Pixel Spawn),
 * player's active Gravestones, and live Clan Radar member positions.
 * Optimized for O(1) chunk & region lookups from Xaero's World Map & Minimap rendering threads.
 */
public final class PixelClientMapData {
    public static final int SPAWN_GOLD_RGB = 0xF2C14E;

    public record ChunkTerritoryInfo(
            String zoneKey,
            String ownerName,
            String landName,
            String clanTag,
            int colorRgb,
            boolean isSpawn,
            boolean allowPvp,
            boolean noEntry
    ) {}

    private static volatile Map<String, Map<Long, ChunkTerritoryInfo>> territoriesByDim = Collections.emptyMap();
    private static volatile Map<String, Set<Long>> activeRegionsByDim = Collections.emptyMap();
    private static volatile Map<String, Map<Long, Integer>> regionHashesByDim = Collections.emptyMap();
    private static final AtomicInteger TERRITORY_VERSION = new AtomicInteger(1);

    private static volatile List<PixelMapPayloads.GraveMarker> activeGraves = Collections.emptyList();
    private static volatile List<PixelMapPayloads.ClanMemberPos> clanMembers = Collections.emptyList();

    public static long packXZ(int x, int z) {
        return (((long) x) << 32) | (z & 0xFFFFFFFFL);
    }

    public static void applyTerritories(PixelMapPayloads.SyncTerritoriesPayload payload) {
        Map<String, Map<Long, ChunkTerritoryInfo>> byDim = new HashMap<>();
        Map<String, Set<Long>> regionsByDim = new HashMap<>();
        Map<String, Map<Long, Integer>> hashesByDim = new HashMap<>();

        if (payload != null) {
            // 1. Land Claims & Clan Territories
            for (PixelMapPayloads.ClaimZoneInfo c : payload.claims()) {
                ChunkTerritoryInfo info = new ChunkTerritoryInfo(
                        "claim:" + c.ownerUuid(),
                        c.ownerName(),
                        c.landName(),
                        c.clanTag(),
                        c.colorRgb(),
                        false,
                        c.allowPvp(),
                        c.noEntry());
                for (PixelMapPayloads.ChunkCoord cc : c.chunks()) {
                    putChunk(byDim, regionsByDim, hashesByDim, cc.dimension(), cc.chunkX(), cc.chunkZ(), info);
                }
            }
            // 2. Pixel Spawn Safe-Zones (gold highlight takes priority!)
            int spawnIdx = 0;
            for (PixelMapPayloads.SafeZoneInfo s : payload.safeZones()) {
                ChunkTerritoryInfo info = new ChunkTerritoryInfo(
                        "spawn:" + (spawnIdx++),
                        "",
                        s.label(),
                        "",
                        SPAWN_GOLD_RGB,
                        true,
                        false,
                        false);
                int minX = Math.min(s.minChunkX(), s.maxChunkX());
                int maxX = Math.max(s.minChunkX(), s.maxChunkX());
                int minZ = Math.min(s.minChunkZ(), s.maxChunkZ());
                int maxZ = Math.max(s.minChunkZ(), s.maxChunkZ());
                for (int cx = minX; cx <= maxX; cx++) {
                    for (int cz = minZ; cz <= maxZ; cz++) {
                        putChunk(byDim, regionsByDim, hashesByDim, s.dimension(), cx, cz, info);
                    }
                }
            }
        }

        territoriesByDim = byDim;
        activeRegionsByDim = regionsByDim;
        regionHashesByDim = hashesByDim;
        TERRITORY_VERSION.incrementAndGet();
        PixelXaeroCompat.onTerritoriesUpdated();
    }

    private static void putChunk(Map<String, Map<Long, ChunkTerritoryInfo>> byDim,
                                 Map<String, Set<Long>> regionsByDim,
                                 Map<String, Map<Long, Integer>> hashesByDim,
                                 String dim, int cx, int cz, ChunkTerritoryInfo info) {
        if (dim == null || dim.isBlank()) return;
        byDim.computeIfAbsent(dim, k -> new HashMap<>()).put(packXZ(cx, cz), info);
        long rKey = packXZ(cx >> 5, cz >> 5);
        regionsByDim.computeIfAbsent(dim, k -> new HashSet<>()).add(rKey);
        Map<Long, Integer> rHashes = hashesByDim.computeIfAbsent(dim, k -> new HashMap<>());
        int prev = rHashes.getOrDefault(rKey, 17);
        int next = prev * 31 + ((cx & 31) << 5) + (cz & 31) + info.colorRgb() + info.zoneKey().hashCode();
        rHashes.put(rKey, next);
    }

    public static void applyGraves(PixelMapPayloads.SyncGravesPayload payload) {
        activeGraves = (payload == null || payload.graves() == null)
                ? Collections.emptyList()
                : List.copyOf(payload.graves());
        PixelXaeroCompat.onGravesUpdated();
    }

    public static void applyClanRadar(PixelMapPayloads.SyncClanRadarPayload payload) {
        clanMembers = (payload == null || payload.members() == null)
                ? Collections.emptyList()
                : List.copyOf(payload.members());
    }

    public static void clear() {
        territoriesByDim = Collections.emptyMap();
        activeRegionsByDim = Collections.emptyMap();
        regionHashesByDim = Collections.emptyMap();
        TERRITORY_VERSION.incrementAndGet();
        activeGraves = Collections.emptyList();
        clanMembers = Collections.emptyList();
        PixelXaeroCompat.onDisconnect();
    }

    public static int territoryVersion() {
        return TERRITORY_VERSION.get();
    }

    public static boolean regionHasHighlights(ResourceKey<Level> dimension, int regionX, int regionZ) {
        if (dimension == null) return false;
        Set<Long> set = activeRegionsByDim.get(dimension.identifier().toString());
        return set != null && set.contains(packXZ(regionX, regionZ));
    }

    public static int regionHash(ResourceKey<Level> dimension, int regionX, int regionZ) {
        if (dimension == null) return 0;
        Map<Long, Integer> map = regionHashesByDim.get(dimension.identifier().toString());
        if (map == null) return 0;
        Integer h = map.get(packXZ(regionX, regionZ));
        return h == null ? 0 : (h ^ (TERRITORY_VERSION.get() * 0x9E3779B9));
    }

    public static ChunkTerritoryInfo getTerritory(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        if (dimension == null) return null;
        Map<Long, ChunkTerritoryInfo> map = territoriesByDim.get(dimension.identifier().toString());
        return map == null ? null : map.get(packXZ(chunkX, chunkZ));
    }

    public static List<PixelMapPayloads.GraveMarker> getActiveGraves() {
        return activeGraves;
    }

    public static List<PixelMapPayloads.ClanMemberPos> getClanMembers() {
        return clanMembers;
    }

    private PixelClientMapData() {}
}
