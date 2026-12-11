package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Networking payloads for the standalone Pixel Trade Hub & safe face-to-face Trade GUI.
 * Zero commands required — everything is driven cleanly through the Pixel Trade screen.
 */
public final class TradePayloads {
    // Active trade session actions
    public static final int ACTION_ADD_SLOT = 1;
    public static final int ACTION_ADD_ONE = 2;
    public static final int ACTION_REMOVE_OFFER = 3;
    public static final int ACTION_TOGGLE_READY = 4;
    public static final int ACTION_CANCEL = 5;

    // Trade Hub lobby actions
    public static final int ACTION_HUB_REFRESH = 10;
    public static final int ACTION_HUB_SEND_REQUEST = 11;
    public static final int ACTION_HUB_ACCEPT = 12;
    public static final int ACTION_HUB_DECLINE = 13;
    public static final int ACTION_HUB_CANCEL_OUTGOING = 14;

    // Online player status constants for Hub cards
    public static final int STATUS_AVAILABLE = 0;
    public static final int STATUS_OUTGOING = 1;
    public static final int STATUS_INCOMING = 2;
    public static final int STATUS_BUSY = 3;

    public record OnlinePlayerEntry(
            String uuid,
            String name,
            int distanceBlocks, // -1 if in another dimension
            int status
    ) {}

    public record SyncTradePayload(
            boolean openScreen,
            boolean closeScreen,
            boolean inSession,
            int coinBalance,
            String incomingFromUuid,
            String incomingFromName,
            String outgoingToUuid,
            String outgoingToName,
            List<OnlinePlayerEntry> onlinePlayers,
            String partnerName,
            List<ItemStack> myOffer,
            List<ItemStack> partnerOffer,
            boolean myReady,
            boolean partnerReady,
            int countdownSeconds
    ) implements CustomPacketPayload {
        public static final Type<SyncTradePayload> TYPE = new Type<>(BackpackMod.id("sync_trade"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncTradePayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBoolean(p.openScreen);
                    buf.writeBoolean(p.closeScreen);
                    buf.writeBoolean(p.inSession);
                    buf.writeVarInt(p.coinBalance);
                    buf.writeUtf(p.incomingFromUuid == null ? "" : p.incomingFromUuid, 40);
                    buf.writeUtf(p.incomingFromName == null ? "" : p.incomingFromName, 64);
                    buf.writeUtf(p.outgoingToUuid == null ? "" : p.outgoingToUuid, 40);
                    buf.writeUtf(p.outgoingToName == null ? "" : p.outgoingToName, 64);
                    writePlayers(buf, p.onlinePlayers);
                    buf.writeUtf(p.partnerName == null ? "" : p.partnerName, 64);
                    writeStacks(buf, p.myOffer);
                    writeStacks(buf, p.partnerOffer);
                    buf.writeBoolean(p.myReady);
                    buf.writeBoolean(p.partnerReady);
                    buf.writeVarInt(p.countdownSeconds);
                },
                buf -> new SyncTradePayload(
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readVarInt(),
                        buf.readUtf(40),
                        buf.readUtf(64),
                        buf.readUtf(40),
                        buf.readUtf(64),
                        readPlayers(buf),
                        buf.readUtf(64),
                        readStacks(buf),
                        readStacks(buf),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readVarInt()
                )
        );

        private static void writePlayers(RegistryFriendlyByteBuf buf, List<OnlinePlayerEntry> list) {
            int n = Math.min(64, list.size());
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++) {
                OnlinePlayerEntry e = list.get(i);
                buf.writeUtf(e.uuid() == null ? "" : e.uuid(), 40);
                buf.writeUtf(e.name() == null ? "" : e.name(), 64);
                buf.writeVarInt(e.distanceBlocks());
                buf.writeVarInt(e.status());
            }
        }

        private static List<OnlinePlayerEntry> readPlayers(RegistryFriendlyByteBuf buf) {
            int n = Math.min(64, Math.max(0, buf.readVarInt()));
            List<OnlinePlayerEntry> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                out.add(new OnlinePlayerEntry(
                        buf.readUtf(40),
                        buf.readUtf(64),
                        buf.readVarInt(),
                        buf.readVarInt()
                ));
            }
            return out;
        }

        private static void writeStacks(RegistryFriendlyByteBuf buf, List<ItemStack> list) {
            buf.writeVarInt(list.size());
            for (ItemStack s : list) {
                ItemStack.STREAM_CODEC.encode(buf, s);
            }
        }

        private static List<ItemStack> readStacks(RegistryFriendlyByteBuf buf) {
            int n = Math.min(9, Math.max(0, buf.readVarInt()));
            List<ItemStack> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                out.add(ItemStack.STREAM_CODEC.decode(buf));
            }
            return out;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record TradeActionPayload(int action, int index, String targetUuid) implements CustomPacketPayload {
        public static final Type<TradeActionPayload> TYPE = new Type<>(BackpackMod.id("trade_action"));

        public TradeActionPayload(int action, int index) {
            this(action, index, "");
        }

        public static final StreamCodec<RegistryFriendlyByteBuf, TradeActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeVarInt(p.index);
                    buf.writeUtf(p.targetUuid == null ? "" : p.targetUuid, 40);
                },
                buf -> new TradeActionPayload(buf.readVarInt(), buf.readVarInt(), buf.readUtf(40))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private TradePayloads() {}
}
