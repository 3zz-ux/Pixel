package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Networking payloads for the 3-tab Pixel Shop:
 * - Tab 0: Buy Items (customizable in Creative / Admin mode)
 * - Tab 1: Players' Items (player-to-player marketplace)
 * - Tab 2: List Item for Sale (post your own items with custom quantity & price)
 */
public final class ShopPayloads {
    public static final int ACTION_BUY_SERVER = 1;
    public static final int ACTION_BUY_PLAYER = 2;
    public static final int ACTION_CANCEL_LISTING = 3;
    public static final int ACTION_LIST_PLAYER_ITEM = 4;
    public static final int ACTION_CLAIM_COINS = 5;
    public static final int ACTION_ADMIN_ADD_OFFER = 6;
    public static final int ACTION_ADMIN_REMOVE_OFFER = 7;

    public record ServerOffer(String id, ItemStack stack, int priceCoins) {
        public static final StreamCodec<RegistryFriendlyByteBuf, ServerOffer> STREAM_CODEC = StreamCodec.of(
                (buf, o) -> {
                    buf.writeUtf(o.id == null ? "" : o.id, 64);
                    ItemStack.STREAM_CODEC.encode(buf, o.stack);
                    buf.writeVarInt(o.priceCoins);
                },
                buf -> new ServerOffer(buf.readUtf(64), ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt())
        );
    }

    public record PlayerListing(String id, ItemStack stack, int priceCoins, String sellerUuid, String sellerName) {
        public static final StreamCodec<RegistryFriendlyByteBuf, PlayerListing> STREAM_CODEC = StreamCodec.of(
                (buf, l) -> {
                    buf.writeUtf(l.id == null ? "" : l.id, 64);
                    ItemStack.STREAM_CODEC.encode(buf, l.stack);
                    buf.writeVarInt(l.priceCoins);
                    buf.writeUtf(l.sellerUuid == null ? "" : l.sellerUuid, 64);
                    buf.writeUtf(l.sellerName == null ? "" : l.sellerName, 64);
                },
                buf -> new PlayerListing(
                        buf.readUtf(64),
                        ItemStack.STREAM_CODEC.decode(buf),
                        buf.readVarInt(),
                        buf.readUtf(64),
                        buf.readUtf(64)
                )
        );
    }

    /** Server -> Client: full state snapshot for the Pixel Shop GUI. */
    public record SyncShopPayload(
            List<ServerOffer> serverOffers,
            List<PlayerListing> playerListings,
            int coinBalance,
            int pendingCoins,
            boolean openScreen,
            int initialTab,
            boolean editMode,
            boolean canEditShop,
            String playerUuid
    ) implements CustomPacketPayload {
        public static final Type<SyncShopPayload> TYPE = new Type<>(BackpackMod.id("sync_shop"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncShopPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.serverOffers.size());
                    for (ServerOffer o : p.serverOffers) ServerOffer.STREAM_CODEC.encode(buf, o);
                    buf.writeVarInt(p.playerListings.size());
                    for (PlayerListing l : p.playerListings) PlayerListing.STREAM_CODEC.encode(buf, l);
                    buf.writeVarInt(p.coinBalance);
                    buf.writeVarInt(p.pendingCoins);
                    buf.writeBoolean(p.openScreen);
                    buf.writeVarInt(p.initialTab);
                    buf.writeBoolean(p.editMode);
                    buf.writeBoolean(p.canEditShop);
                    buf.writeUtf(p.playerUuid == null ? "" : p.playerUuid, 64);
                },
                buf -> {
                    int nOffers = Math.min(256, Math.max(0, buf.readVarInt()));
                    List<ServerOffer> offers = new ArrayList<>(nOffers);
                    for (int i = 0; i < nOffers; i++) offers.add(ServerOffer.STREAM_CODEC.decode(buf));
                    int nListings = Math.min(256, Math.max(0, buf.readVarInt()));
                    List<PlayerListing> listings = new ArrayList<>(nListings);
                    for (int i = 0; i < nListings; i++) listings.add(PlayerListing.STREAM_CODEC.decode(buf));
                    int coins = buf.readVarInt();
                    int pending = buf.readVarInt();
                    boolean open = buf.readBoolean();
                    int tab = buf.readVarInt();
                    boolean editMode = buf.readBoolean();
                    boolean canEdit = buf.readBoolean();
                    String uuid = buf.readUtf(64);
                    return new SyncShopPayload(offers, listings, coins, pending, open, tab, editMode, canEdit, uuid);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> Server: buy, cancel, list item, claim coins, or Creative-edit server offers. */
    public record ShopActionPayload(int action, String targetId, int invSlot, int quantity, int price) implements CustomPacketPayload {
        public static final Type<ShopActionPayload> TYPE = new Type<>(BackpackMod.id("shop_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ShopActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.targetId == null ? "" : p.targetId, 64);
                    buf.writeVarInt(p.invSlot);
                    buf.writeVarInt(p.quantity);
                    buf.writeVarInt(p.price);
                },
                buf -> new ShopActionPayload(
                        buf.readVarInt(),
                        buf.readUtf(64),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt()
                )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private ShopPayloads() {}
}
