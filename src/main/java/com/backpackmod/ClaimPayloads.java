package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for the Pixel Land Claim 9x9 Chunk Map, Trust, Settings, and Upgrades GUI.
 */
public final class ClaimPayloads {
    public static final int MAP_RADIUS = 4; // 9x9 grid (-4..+4)
    public static final int MAP_SIZE = MAP_RADIUS * 2 + 1;

    public static final int ACTION_UNLOCK_LAND = 1;
    public static final int ACTION_CLAIM_CHUNK = 2;
    public static final int ACTION_UNCLAIM_CHUNK = 3;
    public static final int ACTION_ADD_TRUST = 4;
    public static final int ACTION_REMOVE_TRUST = 5;
    public static final int ACTION_SET_NAME = 6;
    public static final int ACTION_SET_COLOR = 7;
    public static final int ACTION_TOGGLE_SETTING = 8;
    public static final int ACTION_UPGRADE = 9;
    public static final int ACTION_REFRESH = 10;

    public static final int SETTING_PVP = 1;
    public static final int SETTING_VISITOR_DOORS = 2;
    public static final int SETTING_SHOW_BORDERS = 3;

    public static final int UPGRADE_NO_ENTRY = 1;
    public static final int UPGRADE_CROP_BOOST = 2;
    public static final int UPGRADE_HEALING = 3;
    public static final int UPGRADE_NO_MOB = 4;

    /** One chunk cell on the 9x9 map with 4x4 sampled terrain RGB pixels + ownership metadata. */
    public record ChunkCell(
            int relX,
            int relZ,
            int[] terrainRgb16,
            String ownerUuid,
            String ownerName,
            String landName,
            int colorRgb,
            boolean trustedViewer
    ) {
        public boolean isClaimed() {
            return ownerUuid != null && !ownerUuid.isEmpty();
        }
    }

    public record PlayerEntry(String uuid, String name, boolean trusted) {}

    /** Server -> Client full sync of the 9x9 Chunk Map, player's land profile, trust list & upgrades. */
    public record SyncClaimPayload(
            boolean openScreen,
            String viewerUuid,
            int centerChunkX,
            int centerChunkZ,
            String dimension,
            float playerYaw,
            int coinBalance,
            boolean unlocked,
            int unlockCost,
            int ownedChunkCount,
            String landName,
            int colorRgb,
            boolean allowPvp,
            boolean allowVisitorDoors,
            boolean showBorders,
            boolean unlockedNoEntry,
            boolean activeNoEntry,
            int costNoEntry,
            boolean unlockedCropBoost,
            boolean activeCropBoost,
            int costCropBoost,
            boolean unlockedHealing,
            boolean activeHealing,
            int costHealing,
            boolean unlockedNoMob,
            boolean activeNoMob,
            int costNoMob,
            List<ChunkCell> cells,
            List<PlayerEntry> trustedList,
            List<PlayerEntry> onlinePlayers
    ) implements CustomPacketPayload {
        public static final Type<SyncClaimPayload> TYPE = new Type<>(BackpackMod.id("sync_claims"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncClaimPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBoolean(p.openScreen);
                    buf.writeUtf(safe(p.viewerUuid), 64);
                    buf.writeVarInt(p.centerChunkX);
                    buf.writeVarInt(p.centerChunkZ);
                    buf.writeUtf(safe(p.dimension), 64);
                    buf.writeFloat(p.playerYaw);
                    buf.writeVarInt(p.coinBalance);
                    buf.writeBoolean(p.unlocked);
                    buf.writeVarInt(p.unlockCost);
                    buf.writeVarInt(p.ownedChunkCount);
                    buf.writeUtf(safe(p.landName), 40);
                    buf.writeInt(p.colorRgb);
                    buf.writeBoolean(p.allowPvp);
                    buf.writeBoolean(p.allowVisitorDoors);
                    buf.writeBoolean(p.showBorders);

                    buf.writeBoolean(p.unlockedNoEntry);
                    buf.writeBoolean(p.activeNoEntry);
                    buf.writeVarInt(p.costNoEntry);
                    buf.writeBoolean(p.unlockedCropBoost);
                    buf.writeBoolean(p.activeCropBoost);
                    buf.writeVarInt(p.costCropBoost);
                    buf.writeBoolean(p.unlockedHealing);
                    buf.writeBoolean(p.activeHealing);
                    buf.writeVarInt(p.costHealing);
                    buf.writeBoolean(p.unlockedNoMob);
                    buf.writeBoolean(p.activeNoMob);
                    buf.writeVarInt(p.costNoMob);

                    buf.writeVarInt(p.cells.size());
                    for (ChunkCell c : p.cells) {
                        buf.writeByte(c.relX);
                        buf.writeByte(c.relZ);
                        for (int k = 0; k < 16; k++) {
                            buf.writeInt(c.terrainRgb16 != null && k < c.terrainRgb16.length ? c.terrainRgb16[k] : 0x3D5A3D);
                        }
                        buf.writeUtf(safe(c.ownerUuid), 64);
                        buf.writeUtf(safe(c.ownerName), 40);
                        buf.writeUtf(safe(c.landName), 40);
                        buf.writeInt(c.colorRgb);
                        buf.writeBoolean(c.trustedViewer);
                    }

                    writePlayers(buf, p.trustedList);
                    writePlayers(buf, p.onlinePlayers);
                },
                buf -> {
                    boolean open = buf.readBoolean();
                    String viewerUuid = buf.readUtf(64);
                    int cx = buf.readVarInt();
                    int cz = buf.readVarInt();
                    String dim = buf.readUtf(64);
                    float yaw = buf.readFloat();
                    int coins = buf.readVarInt();
                    boolean unlocked = buf.readBoolean();
                    int unlockCost = buf.readVarInt();
                    int ownedCount = buf.readVarInt();
                    String landName = buf.readUtf(40);
                    int colorRgb = buf.readInt();
                    boolean allowPvp = buf.readBoolean();
                    boolean allowVisitorDoors = buf.readBoolean();
                    boolean showBorders = buf.readBoolean();

                    boolean uNoEntry = buf.readBoolean();
                    boolean aNoEntry = buf.readBoolean();
                    int cNoEntry = buf.readVarInt();
                    boolean uCrop = buf.readBoolean();
                    boolean aCrop = buf.readBoolean();
                    int cCrop = buf.readVarInt();
                    boolean uHeal = buf.readBoolean();
                    boolean aHeal = buf.readBoolean();
                    int cHeal = buf.readVarInt();
                    boolean uMob = buf.readBoolean();
                    boolean aMob = buf.readBoolean();
                    int cMob = buf.readVarInt();

                    int cellCount = Math.min(121, Math.max(0, buf.readVarInt()));
                    List<ChunkCell> cells = new ArrayList<>(cellCount);
                    for (int i = 0; i < cellCount; i++) {
                        int rx = buf.readByte();
                        int rz = buf.readByte();
                        int[] rgb16 = new int[16];
                        for (int k = 0; k < 16; k++) rgb16[k] = buf.readInt();
                        String oUuid = buf.readUtf(64);
                        String oName = buf.readUtf(40);
                        String lName = buf.readUtf(40);
                        int col = buf.readInt();
                        boolean tr = buf.readBoolean();
                        cells.add(new ChunkCell(rx, rz, rgb16, oUuid, oName, lName, col, tr));
                    }

                    List<PlayerEntry> trusted = readPlayers(buf);
                    List<PlayerEntry> online = readPlayers(buf);

                    return new SyncClaimPayload(
                            open, viewerUuid, cx, cz, dim, yaw, coins, unlocked, unlockCost, ownedCount,
                            landName, colorRgb, allowPvp, allowVisitorDoors, showBorders,
                            uNoEntry, aNoEntry, cNoEntry, uCrop, aCrop, cCrop,
                            uHeal, aHeal, cHeal, uMob, aMob, cMob,
                            cells, trusted, online
                    );
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> Server action from Pixel Land Claim screen. */
    public record ClaimActionPayload(int action, int argX, int argZ, String text) implements CustomPacketPayload {
        public static final Type<ClaimActionPayload> TYPE = new Type<>(BackpackMod.id("claim_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ClaimActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeVarInt(p.argX);
                    buf.writeVarInt(p.argZ);
                    buf.writeUtf(safe(p.text), 64);
                },
                buf -> new ClaimActionPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One nearby claimed chunk with exposed outer-border edge bitmask for smooth GPU client rendering. */
    public record VisibleBorderChunk(int chunkX, int chunkZ, int groundY, int colorRgb, byte edgeMask) {
        public static final byte EDGE_NORTH = 1;
        public static final byte EDGE_SOUTH = 2;
        public static final byte EDGE_WEST = 4;
        public static final byte EDGE_EAST = 8;
    }

    /** Server -> Client lightweight sync of nearby visible claimed chunk edges (sent only on chunk/claim change). */
    public record SyncVisibleBordersPayload(String dimension, List<VisibleBorderChunk> chunks) implements CustomPacketPayload {
        public static final Type<SyncVisibleBordersPayload> TYPE = new Type<>(BackpackMod.id("sync_claim_borders"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncVisibleBordersPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeUtf(safe(p.dimension), 64);
                    int n = Math.min(512, p.chunks.size());
                    buf.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        VisibleBorderChunk c = p.chunks.get(i);
                        buf.writeVarInt(c.chunkX);
                        buf.writeVarInt(c.chunkZ);
                        buf.writeVarInt(c.groundY);
                        buf.writeInt(c.colorRgb);
                        buf.writeByte(c.edgeMask);
                    }
                },
                buf -> {
                    String dim = buf.readUtf(64);
                    int n = Math.min(512, Math.max(0, buf.readVarInt()));
                    List<VisibleBorderChunk> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(new VisibleBorderChunk(
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readInt(),
                                buf.readByte()
                        ));
                    }
                    return new SyncVisibleBordersPayload(dim, list);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> Server lightweight preference sync for chunk border radius & server particle density. */
    public record SyncClientPerfPayload(int borderViewChunks, int particleDensity) implements CustomPacketPayload {
        public static final Type<SyncClientPerfPayload> TYPE = new Type<>(BackpackMod.id("sync_client_perf"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncClientPerfPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.borderViewChunks);
                    buf.writeVarInt(p.particleDensity);
                },
                buf -> new SyncClientPerfPayload(buf.readVarInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void writePlayers(RegistryFriendlyByteBuf buf, List<PlayerEntry> list) {
        int n = Math.min(128, list.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            PlayerEntry e = list.get(i);
            buf.writeUtf(safe(e.uuid), 64);
            buf.writeUtf(safe(e.name), 40);
            buf.writeBoolean(e.trusted);
        }
    }

    private static List<PlayerEntry> readPlayers(RegistryFriendlyByteBuf buf) {
        int n = Math.min(128, Math.max(0, buf.readVarInt()));
        List<PlayerEntry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new PlayerEntry(buf.readUtf(64), buf.readUtf(40), buf.readBoolean()));
        }
        return list;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private ClaimPayloads() {}
}
