package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Lightweight S2C map sync payloads powering optional Xaero's Minimap & World Map integration:
 * 1. SyncTerritoriesPayload — Colored Land Claims, Clan Territories, and Golden Pixel Spawn Safe-Zones
 * 2. SyncGravesPayload      — Player's own active Pixel Gravestones (auto-add / auto-delete death waypoints)
 * 3. SyncClanRadarPayload   — Live dimension-wide Clan Member coordinates for Clan Radar tracking
 */
public final class PixelMapPayloads {
    public record ChunkCoord(String dimension, int chunkX, int chunkZ) {}

    public record ClaimZoneInfo(
            String ownerUuid,
            String ownerName,
            String landName,
            String clanTag,
            int colorRgb,
            boolean allowPvp,
            boolean noEntry,
            List<ChunkCoord> chunks
    ) {}

    public record SafeZoneInfo(
            String dimension,
            int minChunkX,
            int minChunkZ,
            int maxChunkX,
            int maxChunkZ,
            String label
    ) {}

    public record SyncTerritoriesPayload(
            List<ClaimZoneInfo> claims,
            List<SafeZoneInfo> safeZones
    ) implements CustomPacketPayload {
        public static final Type<SyncTerritoriesPayload> TYPE = new Type<>(BackpackMod.id("map_territories"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncTerritoriesPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.claims.size());
                    for (ClaimZoneInfo c : p.claims) {
                        buf.writeUtf(c.ownerUuid(), 40);
                        buf.writeUtf(c.ownerName(), 32);
                        buf.writeUtf(c.landName(), 48);
                        buf.writeUtf(c.clanTag(), 12);
                        buf.writeInt(c.colorRgb());
                        buf.writeBoolean(c.allowPvp());
                        buf.writeBoolean(c.noEntry());
                        buf.writeVarInt(c.chunks().size());
                        for (ChunkCoord cc : c.chunks()) {
                            buf.writeUtf(cc.dimension(), 64);
                            buf.writeVarInt(cc.chunkX());
                            buf.writeVarInt(cc.chunkZ());
                        }
                    }
                    buf.writeVarInt(p.safeZones.size());
                    for (SafeZoneInfo s : p.safeZones) {
                        buf.writeUtf(s.dimension(), 64);
                        buf.writeVarInt(s.minChunkX());
                        buf.writeVarInt(s.minChunkZ());
                        buf.writeVarInt(s.maxChunkX());
                        buf.writeVarInt(s.maxChunkZ());
                        buf.writeUtf(s.label(), 48);
                    }
                },
                buf -> {
                    int claimCount = buf.readVarInt();
                    List<ClaimZoneInfo> claims = new ArrayList<>(claimCount);
                    for (int i = 0; i < claimCount; i++) {
                        String ownerUuid = buf.readUtf(40);
                        String ownerName = buf.readUtf(32);
                        String landName = buf.readUtf(48);
                        String clanTag = buf.readUtf(12);
                        int colorRgb = buf.readInt();
                        boolean allowPvp = buf.readBoolean();
                        boolean noEntry = buf.readBoolean();
                        int ccCount = buf.readVarInt();
                        List<ChunkCoord> chunks = new ArrayList<>(ccCount);
                        for (int j = 0; j < ccCount; j++) {
                            chunks.add(new ChunkCoord(buf.readUtf(64), buf.readVarInt(), buf.readVarInt()));
                        }
                        claims.add(new ClaimZoneInfo(ownerUuid, ownerName, landName, clanTag, colorRgb, allowPvp, noEntry, chunks));
                    }
                    int szCount = buf.readVarInt();
                    List<SafeZoneInfo> safeZones = new ArrayList<>(szCount);
                    for (int i = 0; i < szCount; i++) {
                        safeZones.add(new SafeZoneInfo(
                                buf.readUtf(64),
                                buf.readVarInt(), buf.readVarInt(),
                                buf.readVarInt(), buf.readVarInt(),
                                buf.readUtf(48)));
                    }
                    return new SyncTerritoriesPayload(claims, safeZones);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record GraveMarker(
            String id,
            String dimension,
            int x,
            int y,
            int z,
            int itemCount
    ) {}

    public record SyncGravesPayload(List<GraveMarker> graves) implements CustomPacketPayload {
        public static final Type<SyncGravesPayload> TYPE = new Type<>(BackpackMod.id("map_graves"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncGravesPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.graves.size());
                    for (GraveMarker g : p.graves) {
                        buf.writeUtf(g.id(), 48);
                        buf.writeUtf(g.dimension(), 64);
                        buf.writeVarInt(g.x());
                        buf.writeVarInt(g.y());
                        buf.writeVarInt(g.z());
                        buf.writeVarInt(g.itemCount());
                    }
                },
                buf -> {
                    int count = buf.readVarInt();
                    List<GraveMarker> graves = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        graves.add(new GraveMarker(
                                buf.readUtf(48),
                                buf.readUtf(64),
                                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                                buf.readVarInt()));
                    }
                    return new SyncGravesPayload(graves);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ClanMemberPos(
            UUID uuid,
            String name,
            String dimension,
            double x,
            double y,
            double z,
            int clanColorRgb
    ) {}

    public record SyncClanRadarPayload(List<ClanMemberPos> members) implements CustomPacketPayload {
        public static final Type<SyncClanRadarPayload> TYPE = new Type<>(BackpackMod.id("map_clan_radar"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncClanRadarPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.members.size());
                    for (ClanMemberPos m : p.members) {
                        buf.writeUUID(m.uuid());
                        buf.writeUtf(m.name(), 32);
                        buf.writeUtf(m.dimension(), 64);
                        buf.writeDouble(m.x());
                        buf.writeDouble(m.y());
                        buf.writeDouble(m.z());
                        buf.writeInt(m.clanColorRgb());
                    }
                },
                buf -> {
                    int count = buf.readVarInt();
                    List<ClanMemberPos> members = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        members.add(new ClanMemberPos(
                                buf.readUUID(),
                                buf.readUtf(32),
                                buf.readUtf(64),
                                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                                buf.readInt()));
                    }
                    return new SyncClanRadarPayload(members);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private PixelMapPayloads() {}
}
