package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for the Creative-Only Pixel Admin Panel (Press O in Creative mode).
 * Replaces all legacy /pixel admin & /pixel config slash commands with a sleek interactive GUI.
 */
public final class PixelAdminPayloads {
    public static final int ACT_OPEN = 0;
    public static final int ACT_SET_CONFIG = 1;
    public static final int ACT_OPEN_SHOP_EDITOR = 2;
    public static final int ACT_GIVE_SHOP_TOOL = 3;
    public static final int ACT_SPAWN_MERCHANT = 4;
    public static final int ACT_RESET_SHOP = 5;
    public static final int ACT_CLEAR_MARKET = 6;
    public static final int ACT_RELOAD_CONFIG = 7;

    public record ConfigEntry(String key, String value, boolean isBool) {}

    public record SyncAdminPayload(
            boolean openScreen,
            List<ConfigEntry> entries
    ) implements CustomPacketPayload {
        public static final Type<SyncAdminPayload> TYPE = new Type<>(BackpackMod.id("sync_admin"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncAdminPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBoolean(p.openScreen);
                    buf.writeVarInt(p.entries.size());
                    for (ConfigEntry e : p.entries) {
                        buf.writeUtf(e.key(), 48);
                        buf.writeUtf(e.value(), 32);
                        buf.writeBoolean(e.isBool());
                    }
                },
                buf -> {
                    boolean open = buf.readBoolean();
                    int n = buf.readVarInt();
                    List<ConfigEntry> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(new ConfigEntry(buf.readUtf(48), buf.readUtf(32), buf.readBoolean()));
                    }
                    return new SyncAdminPayload(open, list);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record AdminActionPayload(int action, String key, String value) implements CustomPacketPayload {
        public static final Type<AdminActionPayload> TYPE = new Type<>(BackpackMod.id("admin_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, AdminActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.key == null ? "" : p.key, 48);
                    buf.writeUtf(p.value == null ? "" : p.value, 32);
                },
                buf -> new AdminActionPayload(buf.readVarInt(), buf.readUtf(48), buf.readUtf(32))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private PixelAdminPayloads() {}
}
