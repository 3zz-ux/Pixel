package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for the multi-location Pixel Waystones GUI.
 */
public final class WaystonePayloads {
    public static final int ACTION_TELEPORT = 1;
    public static final int ACTION_ADD_HERE = 2;
    public static final int ACTION_RENAME = 3;
    public static final int ACTION_DELETE = 4;
    public static final int ACTION_TOGGLE_GLOBAL = 5;
    public static final int ACTION_CANCEL_PLACE = 6;

    /** Server -> Client: full list of waystones visible to this player. */
    public record SyncWaystonesPayload(
            List<WaystoneEntry> entries,
            boolean openScreen,
            boolean canAdmin,
            String playerUuid,
            boolean promptNewName,
            String requiredNameId
    ) implements CustomPacketPayload {
        public static final Type<SyncWaystonesPayload> TYPE =
                new Type<>(BackpackMod.id("sync_waystones"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncWaystonesPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.entries.size());
                    for (WaystoneEntry e : p.entries) {
                        WaystoneEntry.STREAM_CODEC.encode(buf, e);
                    }
                    buf.writeBoolean(p.openScreen);
                    buf.writeBoolean(p.canAdmin);
                    buf.writeUtf(p.playerUuid == null ? "" : p.playerUuid, 64);
                    buf.writeBoolean(p.promptNewName);
                    buf.writeUtf(p.requiredNameId == null ? "" : p.requiredNameId, 64);
                },
                buf -> {
                    int n = Math.min(256, Math.max(0, buf.readVarInt()));
                    List<WaystoneEntry> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(WaystoneEntry.STREAM_CODEC.decode(buf));
                    }
                    boolean open = buf.readBoolean();
                    boolean admin = buf.readBoolean();
                    String uuid = buf.readUtf(64);
                    boolean promptNew = buf.readBoolean();
                    String reqNameId = buf.readUtf(64);
                    return new SyncWaystonesPayload(list, open, admin, uuid, promptNew, reqNameId);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> Server: teleport, add, rename, delete, or share/private toggle. */
    public record WaystoneActionPayload(int action, String id, String text) implements CustomPacketPayload {
        public static final Type<WaystoneActionPayload> TYPE =
                new Type<>(BackpackMod.id("waystone_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, WaystoneActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.id == null ? "" : p.id, 64);
                    buf.writeUtf(p.text == null ? "" : p.text, 64);
                },
                buf -> new WaystoneActionPayload(buf.readVarInt(), buf.readUtf(64), buf.readUtf(64))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private WaystonePayloads() {}
}
