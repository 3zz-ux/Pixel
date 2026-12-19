package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side orchestrator for Pixel Map Sync (Xaero's Minimap & World Map integration):
 * - Syncs colored Land Claims, Clan Territories, and Golden Pixel Spawn Safe-Zones only when changed.
 * - Syncs each player's own active Pixel Gravestones whenever they die, recover a grave, or join.
 * - Streams live Clan member coordinates every 10 ticks (0.5s) for real-time Clan Radar tracking.
 */
public final class PixelMapSyncManager {
    private static final Map<UUID, Integer> LAST_TERR_HASH = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_GRAVE_HASH = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> HAD_CLAN_RADAR = new ConcurrentHashMap<>();

    public static void clearPlayerState(UUID uuid) {
        if (uuid == null) return;
        LAST_TERR_HASH.remove(uuid);
        LAST_GRAVE_HASH.remove(uuid);
        HAD_CLAN_RADAR.remove(uuid);
    }

    public static void clearAll() {
        LAST_TERR_HASH.clear();
        LAST_GRAVE_HASH.clear();
        HAD_CLAN_RADAR.clear();
    }

    public static void syncAllForPlayer(ServerPlayer sp) {
        if (sp == null) return;
        PixelMapPayloads.SyncTerritoriesPayload terr = buildTerritoriesPayload();
        LAST_TERR_HASH.put(sp.getUUID(), computeTerritoriesHash(terr));
        ServerPlayNetworking.send(sp, terr);

        syncGravesForPlayer(sp, true);
        syncClanRadarForPlayer(sp, sp.level().getServer());
    }

    public static void syncGravesForPlayer(ServerPlayer sp, boolean force) {
        if (sp == null) return;
        List<GravestoneManager.GraveEntry> list = GravestoneManager.getForOwner(sp.getStringUUID());
        List<PixelMapPayloads.GraveMarker> markers = new ArrayList<>(list.size());
        int hash = 17;
        for (GravestoneManager.GraveEntry g : list) {
            int count = g.items == null ? 0 : g.items.size();
            markers.add(new PixelMapPayloads.GraveMarker(g.id, g.dimension, g.x, g.y, g.z, count));
            hash = 31 * hash + Objects.hash(g.id, g.dimension, g.x, g.y, g.z, count);
        }
        Integer prev = LAST_GRAVE_HASH.get(sp.getUUID());
        if (!force && prev != null && prev == hash) return;
        LAST_GRAVE_HASH.put(sp.getUUID(), hash);
        ServerPlayNetworking.send(sp, new PixelMapPayloads.SyncGravesPayload(markers));
    }

    public static void tick(MinecraftServer server) {
        if (server == null) return;
        int tc = server.getTickCount();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;

        // Every 10 ticks (0.5s): stream live Clan Radar positions
        if (tc % 10 == 0) {
            for (ServerPlayer sp : players) {
                syncClanRadarForPlayer(sp, server);
            }
        }

        // Every 20 ticks (1s): check graves hash & territories hash (only sends packet if changed!)
        if (tc % 20 == 0) {
            PixelMapPayloads.SyncTerritoriesPayload terr = buildTerritoriesPayload();
            int terrHash = computeTerritoriesHash(terr);
            for (ServerPlayer sp : players) {
                Integer prevTerr = LAST_TERR_HASH.get(sp.getUUID());
                if (prevTerr == null || prevTerr != terrHash) {
                    LAST_TERR_HASH.put(sp.getUUID(), terrHash);
                    ServerPlayNetworking.send(sp, terr);
                }
                syncGravesForPlayer(sp, false);
            }
        }
    }

    private static void syncClanRadarForPlayer(ServerPlayer viewer, MinecraftServer server) {
        if (viewer == null || server == null) return;
        UUID selfUuid = viewer.getUUID();
        ClanManager.Clan clan = ClanManager.getClanForPlayer(viewer.getStringUUID());
        if (clan == null || clan.members == null || clan.members.size() <= 1) {
            if (Boolean.TRUE.equals(HAD_CLAN_RADAR.remove(selfUuid))) {
                ServerPlayNetworking.send(viewer, new PixelMapPayloads.SyncClanRadarPayload(List.of()));
            }
            return;
        }

        List<PixelMapPayloads.ClanMemberPos> list = new ArrayList<>();
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (other.getUUID().equals(selfUuid)) continue;
            if (!clan.members.containsKey(other.getStringUUID())) continue;
            if (other.isSpectator()) continue;
            list.add(new PixelMapPayloads.ClanMemberPos(
                    other.getUUID(),
                    other.getName().getString(),
                    other.level().dimension().identifier().toString(),
                    other.getX(),
                    other.getY(),
                    other.getZ(),
                    clan.colorRgb));
        }

        if (list.isEmpty()) {
            if (Boolean.TRUE.equals(HAD_CLAN_RADAR.remove(selfUuid))) {
                ServerPlayNetworking.send(viewer, new PixelMapPayloads.SyncClanRadarPayload(List.of()));
            }
            return;
        }

        HAD_CLAN_RADAR.put(selfUuid, Boolean.TRUE);
        ServerPlayNetworking.send(viewer, new PixelMapPayloads.SyncClanRadarPayload(list));
    }

    private static PixelMapPayloads.SyncTerritoriesPayload buildTerritoriesPayload() {
        List<ClaimManager.ClaimProfile> profiles = ClaimManager.getAllProfilesSnapshot();
        List<PixelMapPayloads.ClaimZoneInfo> claims = new ArrayList<>(profiles.size());
        for (ClaimManager.ClaimProfile p : profiles) {
            if (p == null || p.chunks == null || p.chunks.isEmpty()) continue;
            ClanManager.Clan clan = ClanManager.getClanForPlayer(p.ownerUuid);
            String clanTag = (clan != null && clan.tag != null) ? clan.tag : "";
            int color = (clan != null) ? clan.colorRgb : p.colorRgb;
            List<PixelMapPayloads.ChunkCoord> coords = new ArrayList<>(p.chunks.size());
            for (String key : p.chunks) {
                String[] parts = key.split("\\|");
                if (parts.length != 3) continue;
                try {
                    coords.add(new PixelMapPayloads.ChunkCoord(
                            parts[0],
                            Integer.parseInt(parts[1]),
                            Integer.parseInt(parts[2])));
                } catch (NumberFormatException ignored) {
                }
            }
            if (!coords.isEmpty()) {
                claims.add(new PixelMapPayloads.ClaimZoneInfo(
                        p.ownerUuid == null ? "" : p.ownerUuid,
                        p.ownerName == null ? "Player" : p.ownerName,
                        p.landName == null ? "Land" : p.landName,
                        clanTag,
                        color,
                        p.allowPvp,
                        p.unlockedNoEntry && p.activeNoEntry,
                        coords));
            }
        }

        List<ProtectedStructureManager.ProtectedBox> boxes = ProtectedStructureManager.getSafeZonesSnapshot();
        List<PixelMapPayloads.SafeZoneInfo> safeZones = new ArrayList<>(boxes.size());
        for (ProtectedStructureManager.ProtectedBox b : boxes) {
            safeZones.add(new PixelMapPayloads.SafeZoneInfo(
                    b.dimension,
                    b.minX >> 4,
                    b.minZ >> 4,
                    b.maxX >> 4,
                    b.maxZ >> 4,
                    (b.label != null && !b.label.isBlank()) ? b.label : "Pixel Spawn"));
        }
        return new PixelMapPayloads.SyncTerritoriesPayload(claims, safeZones);
    }

    private static int computeTerritoriesHash(PixelMapPayloads.SyncTerritoriesPayload p) {
        int h = 1;
        for (PixelMapPayloads.ClaimZoneInfo c : p.claims()) {
            h = 31 * h + Objects.hash(c.ownerUuid(), c.landName(), c.clanTag(), c.colorRgb(), c.allowPvp(), c.noEntry(), c.chunks().size());
            for (PixelMapPayloads.ChunkCoord cc : c.chunks()) {
                h = 31 * h + Objects.hash(cc.dimension(), cc.chunkX(), cc.chunkZ());
            }
        }
        for (PixelMapPayloads.SafeZoneInfo s : p.safeZones()) {
            h = 31 * h + Objects.hash(s.dimension(), s.minChunkX(), s.minChunkZ(), s.maxChunkX(), s.maxChunkZ(), s.label());
        }
        return h;
    }

    private PixelMapSyncManager() {}
}
