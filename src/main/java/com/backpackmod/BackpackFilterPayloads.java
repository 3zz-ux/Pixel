package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for syncing and editing the currently open Backpack's Magnet Ignore Filter.
 */
public final class BackpackFilterPayloads {
    public static final int ACTION_ADD = 1;
    public static final int ACTION_REMOVE = 2;
    public static final int ACTION_CLEAR = 3;
    public static final int ACTION_REQUEST_SYNC = 4;

    public record FilterActionPayload(int action, String itemId) implements CustomPacketPayload {
        public static final Type<FilterActionPayload> TYPE = new Type<>(BackpackMod.id("backpack_filter_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, FilterActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.itemId == null ? "" : p.itemId, 128);
                },
                buf -> new FilterActionPayload(buf.readVarInt(), buf.readUtf(128))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SyncFilterPayload(List<String> ignoredIds) implements CustomPacketPayload {
        public static final Type<SyncFilterPayload> TYPE = new Type<>(BackpackMod.id("backpack_filter_sync"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncFilterPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.ignoredIds.size());
                    for (String id : p.ignoredIds) {
                        buf.writeUtf(id == null ? "" : id, 128);
                    }
                },
                buf -> {
                    int n = Math.min(BackpackUpgrades.MAX_FILTER_ITEMS, Math.max(0, buf.readVarInt()));
                    List<String> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) list.add(buf.readUtf(128));
                    return new SyncFilterPayload(list);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> Server: delete selected backpack slot indices in Select-to-Trash mode. */
    public record TrashSlotsPayload(List<Integer> slotIndices) implements CustomPacketPayload {
        public static final Type<TrashSlotsPayload> TYPE = new Type<>(BackpackMod.id("backpack_trash_slots"));

        public static final StreamCodec<RegistryFriendlyByteBuf, TrashSlotsPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    int n = Math.min(256, p.slotIndices.size());
                    buf.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        buf.writeVarInt(p.slotIndices.get(i));
                    }
                },
                buf -> {
                    int n = Math.min(256, Math.max(0, buf.readVarInt()));
                    List<Integer> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(buf.readVarInt());
                    }
                    return new TrashSlotsPayload(list);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private BackpackFilterPayloads() {}
}
