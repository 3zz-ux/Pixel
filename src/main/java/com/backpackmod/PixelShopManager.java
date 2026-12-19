package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted economy manager powering the 3-tab Pixel Shop:
 * 1. Customizable Server Shop ("Buy Items") — editable in Creative / Admin mode.
 * 2. Player Market ("Players' Items") — P2P player listings with full ItemStack preservation.
 * 3. Offline-safe Pending Coin Earnings mailbox for sellers.
 */
public final class PixelShopManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int MAX_LISTINGS_PER_PLAYER = 12;
    public static final int MAX_PRICE = 100000;

    private static final List<ShopPayloads.ServerOffer> SERVER_OFFERS = new ArrayList<>();
    private static final List<ShopPayloads.PlayerListing> PLAYER_LISTINGS = new ArrayList<>();
    private static final Map<String, Integer> PENDING_COINS = new HashMap<>();
    private static final Set<UUID> ACTIVE_EDITORS = ConcurrentHashMap.newKeySet();

    private static Path saveFile;
    private static HolderLookup.Provider registryAccess;
    private static boolean initializedDefaults = false;

    public static synchronized void loadForServer(MinecraftServer server) {
        registryAccess = server.registryAccess();
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_shop_data.json");
        loadFromDisk();
    }

    public static synchronized void clearAll() {
        SERVER_OFFERS.clear();
        PLAYER_LISTINGS.clear();
        PENDING_COINS.clear();
        ACTIVE_EDITORS.clear();
        saveFile = null;
        registryAccess = null;
        initializedDefaults = false;
    }

    public static void clearPlayerState(UUID uuid) {
        if (uuid != null) ACTIVE_EDITORS.remove(uuid);
    }

    public static boolean isEditorSession(UUID uuid) {
        return uuid != null && ACTIVE_EDITORS.contains(uuid);
    }

    public static void setEditorSession(UUID uuid, boolean enabled) {
        if (uuid == null) return;
        if (enabled) ACTIVE_EDITORS.add(uuid);
        else ACTIVE_EDITORS.remove(uuid);
    }

    public static synchronized void ensureDefaults() {
        if (!initializedDefaults && SERVER_OFFERS.isEmpty()) {
            resetServerOffersToDefaults();
            return;
        }
        // Auto-add Pixel Title Ticket to existing shops if not present yet
        if (ModRegistry.PIXEL_TITLE_TICKET != null) {
            boolean hasTicket = SERVER_OFFERS.stream().anyMatch(o -> o.stack().is(ModRegistry.PIXEL_TITLE_TICKET));
            if (!hasTicket) {
                SERVER_OFFERS.add(0, new ShopPayloads.ServerOffer(newId(), new ItemStack(ModRegistry.PIXEL_TITLE_TICKET, 1), 5));
                save();
            }
        }
    }

    public static synchronized void resetServerOffersToDefaults() {
        SERVER_OFFERS.clear();
        if (ModRegistry.PIXEL_TITLE_TICKET != null) addDefaultOffer(ModRegistry.PIXEL_TITLE_TICKET, 1, 5);
        addDefaultOffer(Items.IRON_INGOT, 16, 4);
        addDefaultOffer(Items.GOLD_INGOT, 8, 5);
        addDefaultOffer(Items.DIAMOND, 4, 12);
        addDefaultOffer(Items.NETHERITE_SCRAP, 2, 16);
        addDefaultOffer(Items.ENDER_PEARL, 8, 4);
        addDefaultOffer(Items.BLAZE_ROD, 4, 5);
        addDefaultOffer(Items.EXPERIENCE_BOTTLE, 16, 4);
        addDefaultOffer(Items.GOLDEN_APPLE, 4, 6);
        addDefaultOffer(Items.TOTEM_OF_UNDYING, 1, 24);
        addDefaultOffer(Items.ELYTRA, 1, 48);
        addDefaultOffer(Items.SHULKER_SHELL, 2, 12);
        if (ModRegistry.PIXEL_WAYSTONE_ITEM != null) addDefaultOffer(ModRegistry.PIXEL_WAYSTONE_ITEM, 1, 8);
        if (ModRegistry.PIXEL_RETURN_STONE != null) addDefaultOffer(ModRegistry.PIXEL_RETURN_STONE, 1, 10);
        if (ModRegistry.PIXEL_HOUSE != null) addDefaultOffer(ModRegistry.PIXEL_HOUSE, 1, 20);
        if (ModRegistry.PIXEL_STORAGE != null) addDefaultOffer(ModRegistry.PIXEL_STORAGE, 1, 16);
        if (ModRegistry.PIXEL_PORTAL != null) addDefaultOffer(ModRegistry.PIXEL_PORTAL, 1, 18);
        if (ModRegistry.PIXEL_TOWER != null) addDefaultOffer(ModRegistry.PIXEL_TOWER, 1, 22);
        if (ModRegistry.PIXEL_FARM != null) addDefaultOffer(ModRegistry.PIXEL_FARM, 1, 18);
        if (ModRegistry.PIXEL_TRADE != null) addDefaultOffer(ModRegistry.PIXEL_TRADE, 1, 4);
        if (ModRegistry.PIXEL_FLATTENER != null) addDefaultOffer(ModRegistry.PIXEL_FLATTENER, 1, 14);
        initializedDefaults = true;
        save();
    }

    private static void addDefaultOffer(Item item, int count, int coins) {
        if (item == null) return;
        SERVER_OFFERS.add(new ShopPayloads.ServerOffer(newId(), new ItemStack(item, count), coins));
    }

    private static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static synchronized void loadFromDisk() {
        SERVER_OFFERS.clear();
        PLAYER_LISTINGS.clear();
        PENDING_COINS.clear();
        initializedDefaults = false;

        if (saveFile == null || !Files.exists(saveFile) || registryAccess == null) {
            resetServerOffersToDefaults();
            return;
        }
        try {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            JsonObject root = JsonParser.parseString(Files.readString(saveFile)).getAsJsonObject();

            if (root.has("serverOffers") && root.get("serverOffers").isJsonArray()) {
                initializedDefaults = true;
                for (JsonElement el : root.getAsJsonArray("serverOffers")) {
                    JsonObject obj = el.getAsJsonObject();
                    String id = obj.has("id") ? obj.get("id").getAsString() : newId();
                    int price = Math.max(1, obj.get("price").getAsInt());
                    ItemStack stack = ItemStack.CODEC.parse(ops, obj.get("item")).result().orElse(ItemStack.EMPTY);
                    if (!stack.isEmpty()) {
                        SERVER_OFFERS.add(new ShopPayloads.ServerOffer(id, stack, price));
                    }
                }
            }
            if (root.has("playerListings") && root.get("playerListings").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("playerListings")) {
                    JsonObject obj = el.getAsJsonObject();
                    String id = obj.has("id") ? obj.get("id").getAsString() : newId();
                    int price = Math.max(1, obj.get("price").getAsInt());
                    String sellerUuid = obj.get("sellerUuid").getAsString();
                    String sellerName = obj.get("sellerName").getAsString();
                    ItemStack stack = ItemStack.CODEC.parse(ops, obj.get("item")).result().orElse(ItemStack.EMPTY);
                    if (!stack.isEmpty()) {
                        PLAYER_LISTINGS.add(new ShopPayloads.PlayerListing(id, stack, price, sellerUuid, sellerName));
                    }
                }
            }
            if (root.has("pendingCoins") && root.get("pendingCoins").isJsonObject()) {
                for (var entry : root.getAsJsonObject("pendingCoins").entrySet()) {
                    int val = entry.getValue().getAsInt();
                    if (val > 0) PENDING_COINS.put(entry.getKey(), val);
                }
            }
            if (!initializedDefaults) resetServerOffersToDefaults();
        } catch (Exception ignored) {
            resetServerOffersToDefaults();
        }
    }

    public static synchronized void save() {
        if (saveFile == null || registryAccess == null) return;
        try {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            JsonObject root = new JsonObject();

            JsonArray offersArr = new JsonArray();
            for (ShopPayloads.ServerOffer o : SERVER_OFFERS) {
                var encoded = ItemStack.CODEC.encodeStart(ops, o.stack()).result();
                if (encoded.isEmpty()) continue;
                JsonObject obj = new JsonObject();
                obj.addProperty("id", o.id());
                obj.addProperty("price", o.priceCoins());
                obj.add("item", encoded.get());
                offersArr.add(obj);
            }
            root.add("serverOffers", offersArr);

            JsonArray listingsArr = new JsonArray();
            for (ShopPayloads.PlayerListing l : PLAYER_LISTINGS) {
                var encoded = ItemStack.CODEC.encodeStart(ops, l.stack()).result();
                if (encoded.isEmpty()) continue;
                JsonObject obj = new JsonObject();
                obj.addProperty("id", l.id());
                obj.addProperty("price", l.priceCoins());
                obj.addProperty("sellerUuid", l.sellerUuid());
                obj.addProperty("sellerName", l.sellerName());
                obj.add("item", encoded.get());
                listingsArr.add(obj);
            }
            root.add("playerListings", listingsArr);

            JsonObject pendingObj = new JsonObject();
            for (var entry : PENDING_COINS.entrySet()) {
                if (entry.getValue() > 0) pendingObj.addProperty(entry.getKey(), entry.getValue());
            }
            root.add("pendingCoins", pendingObj);

            Files.createDirectories(saveFile.getParent());
            Files.writeString(saveFile, GSON.toJson(root));
        } catch (IOException ignored) {
        }
    }

    // ---- Pure state operations (testable without a running server) ----

    public static synchronized List<ShopPayloads.ServerOffer> getServerOffers() {
        ensureDefaults();
        return List.copyOf(SERVER_OFFERS);
    }

    public static synchronized List<ShopPayloads.PlayerListing> getPlayerListings() {
        return List.copyOf(PLAYER_LISTINGS);
    }

    public static synchronized int getPendingCoins(String playerUuid) {
        return PENDING_COINS.getOrDefault(playerUuid, 0);
    }

    public static synchronized ShopPayloads.ServerOffer addServerOffer(ItemStack template, int quantity, int priceCoins) {
        if (template == null || template.isEmpty()) return null;
        int clampedPrice = Math.max(1, Math.min(MAX_PRICE, priceCoins));
        int clampedQty = Math.max(1, Math.min(template.getMaxStackSize(), quantity));
        ItemStack stack = template.copyWithCount(clampedQty);
        ShopPayloads.ServerOffer offer = new ShopPayloads.ServerOffer(newId(), stack, clampedPrice);
        SERVER_OFFERS.add(offer);
        initializedDefaults = true;
        save();
        return offer;
    }

    public static synchronized boolean removeServerOffer(String id) {
        boolean removed = SERVER_OFFERS.removeIf(o -> o.id().equals(id));
        if (removed) save();
        return removed;
    }

    public static synchronized ShopPayloads.PlayerListing addPlayerListing(
            ItemStack stack, int priceCoins, String sellerUuid, String sellerName, boolean bypassLimit) {
        if (stack == null || stack.isEmpty()) return null;
        int clampedPrice = Math.max(1, Math.min(MAX_PRICE, priceCoins));
        if (!bypassLimit) {
            long count = PLAYER_LISTINGS.stream().filter(l -> sellerUuid.equals(l.sellerUuid())).count();
            if (count >= MAX_LISTINGS_PER_PLAYER) return null;
        }
        ShopPayloads.PlayerListing listing = new ShopPayloads.PlayerListing(
                newId(), stack.copy(), clampedPrice, sellerUuid, sellerName);
        PLAYER_LISTINGS.add(listing);
        save();
        return listing;
    }

    public static synchronized ShopPayloads.PlayerListing takeListing(String id) {
        for (int i = 0; i < PLAYER_LISTINGS.size(); i++) {
            if (PLAYER_LISTINGS.get(i).id().equals(id)) {
                ShopPayloads.PlayerListing removed = PLAYER_LISTINGS.remove(i);
                save();
                return removed;
            }
        }
        return null;
    }

    public static synchronized void addPendingCoins(String sellerUuid, int coins) {
        if (coins <= 0) return;
        PENDING_COINS.merge(sellerUuid, coins, Integer::sum);
        save();
    }

    public static synchronized int takePendingCoins(String playerUuid) {
        Integer amt = PENDING_COINS.remove(playerUuid);
        if (amt != null && amt > 0) {
            save();
            return amt;
        }
        return 0;
    }

    public static synchronized int clearPlayerMarket() {
        int count = PLAYER_LISTINGS.size();
        PLAYER_LISTINGS.clear();
        save();
        return count;
    }

    // ---- ServerPlayer networking & transactions ----

    public static void openShop(ServerPlayer player, int initialTab, boolean editorSession) {
        ensureDefaults();
        boolean allowEdit = editorSession && PixelCommands.isCreativeOrAdmin(player);
        setEditorSession(player.getUUID(), allowEdit);
        syncTo(player, true, initialTab, allowEdit);
    }

    public static void syncTo(ServerPlayer player, boolean openScreen, int initialTab, boolean editMode) {
        boolean canEdit = isEditorSession(player.getUUID()) && PixelCommands.isCreativeOrAdmin(player);
        int coins = PixelShopCatalog.countInInventory(player.getInventory(), ModRegistry.GOLD_COIN);
        int pending = getPendingCoins(player.getStringUUID());
        ServerPlayNetworking.send(player, new ShopPayloads.SyncShopPayload(
                getServerOffers(),
                getPlayerListings(),
                coins,
                pending,
                openScreen,
                initialTab,
                editMode && canEdit,
                canEdit,
                player.getStringUUID()
        ));
    }

    public static void handleAction(ServerPlayer player, ShopPayloads.ShopActionPayload payload) {
        boolean canEditSession = isEditorSession(player.getUUID()) && PixelCommands.isCreativeOrAdmin(player);
        boolean bypassListingLimit = PixelCommands.isCreativeOrAdmin(player);
        switch (payload.action()) {
            case ShopPayloads.ACTION_BUY_SERVER -> handleBuyServer(player, payload.targetId());
            case ShopPayloads.ACTION_BUY_PLAYER -> handleBuyPlayerListing(player, payload.targetId());
            case ShopPayloads.ACTION_CANCEL_LISTING -> handleCancelListing(player, payload.targetId(), canEditSession);
            case ShopPayloads.ACTION_LIST_PLAYER_ITEM -> handleListPlayerItem(player, payload.invSlot(), payload.quantity(), payload.price(), bypassListingLimit);
            case ShopPayloads.ACTION_CLAIM_COINS -> handleClaimCoins(player);
            case ShopPayloads.ACTION_ADMIN_ADD_OFFER -> {
                if (!canEditSession) {
                    player.sendSystemMessage(Component.translatable("message.backpackmod.creative_only"));
                    playSound(player, SoundEvents.VILLAGER_NO, 0.9f);
                    return;
                }
                handleAdminAddOffer(player, payload.invSlot(), payload.quantity(), payload.price());
            }
            case ShopPayloads.ACTION_ADMIN_REMOVE_OFFER -> {
                if (!canEditSession) {
                    player.sendSystemMessage(Component.translatable("message.backpackmod.creative_only"));
                    playSound(player, SoundEvents.VILLAGER_NO, 0.9f);
                    return;
                }
                if (removeServerOffer(payload.targetId())) {
                    playSound(player, SoundEvents.ITEM_BREAK.value(), 1.0f);
                }
            }
            default -> {}
        }
        syncTo(player, false, 0, false);
    }

    private static void handleBuyServer(ServerPlayer player, String offerId) {
        ShopPayloads.ServerOffer found = null;
        for (ShopPayloads.ServerOffer o : getServerOffers()) {
            if (o.id().equals(offerId)) { found = o; break; }
        }
        if (found == null) return;
        if (!player.isCreative() && !PixelShopCatalog.consumeFromInventory(player.getInventory(), ModRegistry.GOLD_COIN, found.priceCoins())) {
            playSound(player, SoundEvents.VILLAGER_NO, 0.9f);
            player.sendOverlayMessage(Component.translatable("message.backpackmod.shop_not_enough_coins", found.priceCoins()));
            return;
        }
        giveStackOrDrop(player, found.stack().copy());
        playSound(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.15f);
    }

    private static void handleBuyPlayerListing(ServerPlayer buyer, String listingId) {
        ShopPayloads.PlayerListing listing;
        synchronized (PixelShopManager.class) {
            listing = null;
            for (ShopPayloads.PlayerListing l : PLAYER_LISTINGS) {
                if (l.id().equals(listingId)) { listing = l; break; }
            }
            if (listing == null) return;
            if (listing.sellerUuid().equals(buyer.getStringUUID())) {
                // Clicking your own listing shouldn't buy from yourself
                playSound(buyer, SoundEvents.VILLAGER_NO, 0.9f);
                return;
            }
            if (!buyer.isCreative() && !PixelShopCatalog.consumeFromInventory(buyer.getInventory(), ModRegistry.GOLD_COIN, listing.priceCoins())) {
                playSound(buyer, SoundEvents.VILLAGER_NO, 0.9f);
                buyer.sendOverlayMessage(Component.translatable("message.backpackmod.shop_not_enough_coins", listing.priceCoins()));
                return;
            }
            PLAYER_LISTINGS.remove(listing);
            save();
        }

        giveStackOrDrop(buyer, listing.stack().copy());
        playSound(buyer, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25f);
        buyer.sendSystemMessage(Component.translatable(
                "message.backpackmod.market_bought",
                listing.stack().getCount(), listing.stack().getHoverName(), listing.sellerName(), listing.priceCoins()
        ));

        // Pay seller directly if online, otherwise store safely in Pending Coins mailbox
        ServerPlayer seller = null;
        try {
            seller = buyer.level().getServer().getPlayerList().getPlayer(UUID.fromString(listing.sellerUuid()));
        } catch (IllegalArgumentException ignored) {
        }
        if (seller != null) {
            PixelShopCatalog.giveOrDrop(seller, ModRegistry.GOLD_COIN, listing.priceCoins());
            playSound(seller, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f);
            seller.sendSystemMessage(Component.translatable(
                    "message.backpackmod.market_sold_online",
                    buyer.getName().getString(), listing.stack().getCount(), listing.stack().getHoverName(), listing.priceCoins()
            ));
            PixelHudSyncManager.sendToast(seller, PixelHudPayloads.TOAST_MARKET,
                    "gui.backpackmod.toast_market_title", "gui.backpackmod.toast_market_body",
                    buyer.getName().getString(), String.valueOf(listing.priceCoins()), "backpackmod:gold_coin");
        } else {
            addPendingCoins(listing.sellerUuid(), listing.priceCoins());
        }
    }

    private static void handleCancelListing(ServerPlayer actor, String listingId, boolean isAdmin) {
        ShopPayloads.PlayerListing target = null;
        synchronized (PixelShopManager.class) {
            for (ShopPayloads.PlayerListing l : PLAYER_LISTINGS) {
                if (l.id().equals(listingId)) {
                    if (!isAdmin && !l.sellerUuid().equals(actor.getStringUUID())) return;
                    target = l;
                    PLAYER_LISTINGS.remove(l);
                    save();
                    break;
                }
            }
        }
        if (target == null) return;
        giveStackOrDrop(actor, target.stack().copy());
        playSound(actor, SoundEvents.ITEM_PICKUP, 0.9f);
        actor.sendOverlayMessage(Component.translatable("message.backpackmod.market_cancelled"));
    }

    private static void handleListPlayerItem(ServerPlayer seller, int invSlot, int quantity, int price, boolean bypassLimit) {
        if (invSlot < 0 || invSlot >= 36) return;
        if (price <= 0 || price > MAX_PRICE) {
            playSound(seller, SoundEvents.VILLAGER_NO, 0.9f);
            return;
        }
        ItemStack slotStack = seller.getInventory().getItem(invSlot);
        if (slotStack.isEmpty()) {
            playSound(seller, SoundEvents.VILLAGER_NO, 0.9f);
            return;
        }
        if (slotStack.is(ModRegistry.GOLD_COIN)) {
            seller.sendOverlayMessage(Component.translatable("message.backpackmod.market_no_coins"));
            playSound(seller, SoundEvents.VILLAGER_NO, 0.9f);
            return;
        }
        int qty = Math.max(1, Math.min(quantity, slotStack.getCount()));
        ItemStack toList = slotStack.copyWithCount(qty);
        ShopPayloads.PlayerListing created = addPlayerListing(
                toList, price, seller.getStringUUID(), seller.getName().getString(), bypassLimit);
        if (created == null) {
            seller.sendOverlayMessage(Component.translatable("message.backpackmod.market_limit", MAX_LISTINGS_PER_PLAYER));
            playSound(seller, SoundEvents.VILLAGER_NO, 0.9f);
            return;
        }
        slotStack.shrink(qty);
        if (slotStack.isEmpty()) seller.getInventory().setItem(invSlot, ItemStack.EMPTY);
        seller.getInventory().setChanged();

        playSound(seller, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.1f);
        seller.sendSystemMessage(Component.translatable(
                "message.backpackmod.market_listed", qty, toList.getHoverName(), price));
    }

    private static void handleAdminAddOffer(ServerPlayer admin, int invSlot, int quantity, int price) {
        if (invSlot < 0 || invSlot >= 36) return;
        ItemStack slotStack = admin.getInventory().getItem(invSlot);
        if (slotStack.isEmpty()) {
            playSound(admin, SoundEvents.VILLAGER_NO, 0.9f);
            return;
        }
        ShopPayloads.ServerOffer added = addServerOffer(slotStack, quantity, price);
        if (added != null) {
            playSound(admin, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3f);
            admin.sendSystemMessage(Component.translatable(
                    "message.backpackmod.shop_admin_added", added.stack().getCount(), added.stack().getHoverName(), added.priceCoins()));
        }
    }

    private static void handleClaimCoins(ServerPlayer player) {
        int coins = takePendingCoins(player.getStringUUID());
        if (coins <= 0) return;
        PixelShopCatalog.giveOrDrop(player, ModRegistry.GOLD_COIN, coins);
        playSound(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f);
        player.sendSystemMessage(Component.translatable("message.backpackmod.market_claimed", coins));
    }

    public static void notifyPendingOnJoin(ServerPlayer player) {
        int pending = getPendingCoins(player.getStringUUID());
        if (pending > 0) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.market_pending_join", pending));
            PixelHudSyncManager.sendToast(player, PixelHudPayloads.TOAST_MARKET,
                    "gui.backpackmod.toast_market_offline_title", "gui.backpackmod.toast_market_offline_body",
                    String.valueOf(pending), "", "backpackmod:gold_coin");
        }
    }

    private static void giveStackOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        player.getInventory().setChanged();
    }

    private static void playSound(ServerPlayer p, SoundEvent sound, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, 0.65f, pitch);
    }

    private PixelShopManager() {}
}
