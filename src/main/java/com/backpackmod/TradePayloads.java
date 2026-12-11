package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Networking payloads for safe face-to-face Pixel Trade sessions.
 */
public final class TradePayloads {
    public static final int ACTION_ADD_SLOT = 1;
    public static final int ACTION_REMOVE_OFFER = 2;
    public static final int ACTION_TOGGLE_READY = 3;
    public static final int ACTION_CANCEL = 4;

    public record SyncTradePayload(
            boolean openScreen,
            boolean closeScreen,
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
                        buf.readUtf(64),
                        readStacks(buf),
                        readStacks(buf),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readVarInt()
                )
        );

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

    public record TradeActionPayload(int action, int index) implements CustomPacketPayload {
        public static final Type<TradeActionPayload> TYPE = new Type<>(BackpackMod.id("trade_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, TradeActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeVarInt(p.index);
                },
                buf -> new TradeActionPayload(buf.readVarInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private TradePayloads() {}
}
