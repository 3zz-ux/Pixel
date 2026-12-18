package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for the dedicated Pixel Padlock Manager GUI:
 * - Manage trusted friends per locked chest/door (add/remove)
 * - Unlock the container and return the Pixel Padlock item to the owner's inventory
 */
public final class PadlockPayloads {
    public static final int ACT_ADD_TRUST = 1;
    public static final int ACT_REMOVE_TRUST = 2;
    public static final int ACT_UNLOCK_REFUND = 3;

    public record PlayerEntry(String uuid, String name) {}

    public record SyncPadlockPayload(
            boolean openScreen,
            boolean closeScreen,
            String lockKey,
            int x,
            int y,
            int z,
            String ownerName,
            List<PlayerEntry> trusted,
            List<PlayerEntry> onlineAddable
    ) implements CustomPacketPayload {
        public static final Type<SyncPadlockPayload> TYPE = new Type<>(BackpackMod.id("sync_padlock"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPadlockPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBoolean(p.openScreen);
                    buf.writeBoolean(p.closeScreen);
                    buf.writeUtf(p.lockKey, 96);
                    buf.writeVarInt(p.x);
                    buf.writeVarInt(p.y);
                    buf.writeVarInt(p.z);
                    buf.writeUtf(p.ownerName, 32);
                    buf.writeVarInt(p.trusted.size());
                    for (PlayerEntry e : p.trusted) {
                        buf.writeUtf(e.uuid(), 40);
                        buf.writeUtf(e.name(), 32);
                    }
                    buf.writeVarInt(p.onlineAddable.size());
                    for (PlayerEntry e : p.onlineAddable) {
                        buf.writeUtf(e.uuid(), 40);
                        buf.writeUtf(e.name(), 32);
                    }
                },
                buf -> {
                    boolean open = buf.readBoolean();
                    boolean close = buf.readBoolean();
                    String key = buf.readUtf(96);
                    int x = buf.readVarInt();
                    int y = buf.readVarInt();
                    int z = buf.readVarInt();
                    String owner = buf.readUtf(32);
                    int tc = buf.readVarInt();
                    List<PlayerEntry> trusted = new ArrayList<>(tc);
                    for (int i = 0; i < tc; i++) trusted.add(new PlayerEntry(buf.readUtf(40), buf.readUtf(32)));
                    int oc = buf.readVarInt();
                    List<PlayerEntry> online = new ArrayList<>(oc);
                    for (int i = 0; i < oc; i++) online.add(new PlayerEntry(buf.readUtf(40), buf.readUtf(32)));
                    return new SyncPadlockPayload(open, close, key, x, y, z, owner, trusted, online);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PadlockActionPayload(int action, String lockKey, String targetArg) implements CustomPacketPayload {
        public static final Type<PadlockActionPayload> TYPE = new Type<>(BackpackMod.id("padlock_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, PadlockActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.lockKey == null ? "" : p.lockKey, 96);
                    buf.writeUtf(p.targetArg == null ? "" : p.targetArg, 48);
                },
                buf -> new PadlockActionPayload(buf.readVarInt(), buf.readUtf(96), buf.readUtf(48))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private PadlockPayloads() {}
}
