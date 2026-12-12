package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.ShopPayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 3-Tab Pixel Shop & Player Market Screen:
 * - Tab 0: Buy Items (Server Shop — editable in Creative / Admin mode with custom item, quantity, price)
 * - Tab 1: Players' Items (P2P Player Marketplace — buy from other players or cancel your own)
 * - Tab 2: List Item (pick any item from your inventory, set quantity & price, list for players to buy)
 */
public class PixelShopScreen extends Screen {
    private static final int PANEL_W = 328;
    private static final int PANEL_H = 246;
    private static final int PER_PAGE = 8; // 2 cols x 4 rows

    private List<ShopPayloads.ServerOffer> serverOffers;
    private List<ShopPayloads.PlayerListing> playerListings;
    private int coinBalance;
    private int pendingCoins;
    private int tab; // 0 = Buy Items, 1 = Players' Items, 2 = List Item
    private boolean editMode;
    private boolean canEditShop;
    private String playerUuid;

    private int page = 0;
    private int selectedInvSlot = -1;
    private String qtyText = "1";
    private String priceText = "5";

    private EditBox qtyBox;
    private EditBox priceBox;

    public PixelShopScreen(ShopPayloads.SyncShopPayload data) {
        super(Component.translatable("gui.backpackmod.shop_title"));
        this.serverOffers = new ArrayList<>(data.serverOffers());
        this.playerListings = new ArrayList<>(data.playerListings());
        this.coinBalance = data.coinBalance();
        this.pendingCoins = data.pendingCoins();
        this.tab = Math.max(0, Math.min(2, data.initialTab()));
        this.editMode = data.editMode() && data.canEditShop();
        this.canEditShop = data.canEditShop();
        this.playerUuid = data.playerUuid();
    }

    public void updateData(ShopPayloads.SyncShopPayload data) {
        this.serverOffers = new ArrayList<>(data.serverOffers());
        this.playerListings = new ArrayList<>(data.playerListings());
        this.coinBalance = data.coinBalance();
        this.pendingCoins = data.pendingCoins();
        this.canEditShop = data.canEditShop();
        if (!this.canEditShop) this.editMode = false;
        this.playerUuid = data.playerUuid();
        rebuildShopButtons();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        if (this.minecraft != null && this.minecraft.player != null && selectedInvSlot < 0) {
            selectedInvSlot = this.minecraft.player.getInventory().getSelectedSlot();
            syncDefaultQtyFromSelected();
        }
        rebuildShopButtons();
    }

    private void syncDefaultQtyFromSelected() {
        ItemStack s = getSelectedPlayerStack();
        if (!s.isEmpty()) {
            qtyText = String.valueOf(s.getCount());
        } else {
            qtyText = "1";
        }
    }

    private ItemStack getSelectedPlayerStack() {
        if (this.minecraft == null || this.minecraft.player == null) return ItemStack.EMPTY;
        if (selectedInvSlot < 0 || selectedInvSlot >= 36) return ItemStack.EMPTY;
        return this.minecraft.player.getInventory().getItem(selectedInvSlot);
    }

    private int parsePositive(String raw, int fallback) {
        try {
            int v = Integer.parseInt(raw.trim());
            return v > 0 ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private void rebuildShopButtons() {
        clearWidgets();
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        // Close button matching all Pixel screens
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16).build());

        // 3 Top Tabs
        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_buy_tab")
                                .withStyle(tab == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 0; page = 0; rebuildShopButtons(); })
                .bounds(x + 10, y + 30, 92, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_players_tab", playerListings.size())
                                .withStyle(tab == 1 ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 1; page = 0; rebuildShopButtons(); })
                .bounds(x + 106, y + 30, 106, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_list_tab")
                                .withStyle(tab == 2 ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 2; page = 0; rebuildShopButtons(); })
                .bounds(x + 216, y + 30, 102, 18).build());

        // Claim pending offline coins button (visible on any tab if > 0)
        if (pendingCoins > 0) {
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.shop_claim_btn", pendingCoins)
                                    .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                            b -> ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(
                                    ShopPayloads.ACTION_CLAIM_COINS, "", 0, 0, 0)))
                    .bounds(x + 10, y + PANEL_H - 25, 134, 18).build());
        }

        if (tab == 0) {
            buildBuyTabWidgets(x, y);
        } else if (tab == 1) {
            buildPlayersMarketWidgets(x, y);
        } else {
            buildListItemWidgets(x, y, false);
        }
    }

    private void buildBuyTabWidgets(int x, int y) {
        // Creative Edit Mode toggle button (only visible in Creative / Admin)
        if (canEditShop) {
            addRenderableWidget(Button.builder(
                            Component.translatable(editMode ? "gui.backpackmod.shop_edit_done" : "gui.backpackmod.shop_edit_mode")
                                    .withStyle(editMode ? ChatFormatting.GREEN : ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                            b -> { editMode = !editMode; rebuildShopButtons(); })
                    .bounds(x + 148, y + PANEL_H - 25, 108, 18).build());
        }

        if (editMode && canEditShop) {
            // Dedicated Creative Add-to-Shop picker UI
            buildListItemWidgets(x, y, true);
            return;
        }

        int maxPage = Math.max(0, (serverOffers.size() - 1) / PER_PAGE);
        if (page > maxPage) page = maxPage;
        int start = page * PER_PAGE;
        int end = Math.min(serverOffers.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % 2;
            int row = local / 2;
            int rx = x + 10 + col * 156;
            int ry = y + 54 + row * 40;

            ShopPayloads.ServerOffer offer = serverOffers.get(i);
            int buyW = canEditShop ? 40 : 50;
            int buyX = canEditShop ? rx + 88 : rx + 98;

            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.shop_buy_btn", offer.priceCoins())
                                    .withStyle(ChatFormatting.GOLD),
                            b -> ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(
                                    ShopPayloads.ACTION_BUY_SERVER, offer.id(), 0, 0, 0)))
                    .bounds(buyX, ry + 9, buyW, 18)
                    .tooltip(Tooltip.create(offer.stack().getHoverName()))
                    .build());

            if (canEditShop) {
                addRenderableWidget(Button.builder(
                                Component.literal("✕").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                                b -> ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(
                                        ShopPayloads.ACTION_ADMIN_REMOVE_OFFER, offer.id(), 0, 0, 0)))
                        .bounds(rx + 130, ry + 9, 18, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.shop_remove_offer_tip")))
                        .build());
            }
        }

        addPaginationButtons(x, y, maxPage);
    }

    private void buildPlayersMarketWidgets(int x, int y) {
        int maxPage = Math.max(0, (playerListings.size() - 1) / PER_PAGE);
        if (page > maxPage) page = maxPage;
        int start = page * PER_PAGE;
        int end = Math.min(playerListings.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % 2;
            int row = local / 2;
            int rx = x + 10 + col * 156;
            int ry = y + 54 + row * 40;

            ShopPayloads.PlayerListing listing = playerListings.get(i);
            boolean isMine = listing.sellerUuid().equals(playerUuid);

            if (isMine) {
                addRenderableWidget(Button.builder(
                                Component.translatable("gui.backpackmod.shop_cancel_btn").withStyle(ChatFormatting.RED),
                                b -> ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(
                                        ShopPayloads.ACTION_CANCEL_LISTING, listing.id(), 0, 0, 0)))
                        .bounds(rx + 96, ry + 9, 52, 18)
                        .tooltip(Tooltip.create(listing.stack().getHoverName()))
                        .build());
            } else {
                int buyW = canEditShop ? 40 : 52;
                int buyX = canEditShop ? rx + 88 : rx + 96;
                addRenderableWidget(Button.builder(
                                Component.translatable("gui.backpackmod.shop_buy_btn", listing.priceCoins())
                                        .withStyle(ChatFormatting.AQUA),
                                b -> ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(
                                        ShopPayloads.ACTION_BUY_PLAYER, listing.id(), 0, 0, 0)))
                        .bounds(buyX, ry + 9, buyW, 18)
                        .tooltip(Tooltip.create(listing.stack().getHoverName()))
                        .build());

                if (canEditShop) {
                    addRenderableWidget(Button.builder(
                                    Component.literal("✕").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                                    b -> ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(
                                            ShopPayloads.ACTION_CANCEL_LISTING, listing.id(), 0, 0, 0)))
                            .bounds(rx + 130, ry + 9, 18, 18)
                            .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.shop_remove_offer_tip")))
                            .build());
                }
            }
        }

        addPaginationButtons(x, y, maxPage);
    }

    /** Shared inventory-picker + Quantity + Price form used by Tab 2 (List Item) AND Creative Shop Editor mode! */
    private void buildListItemWidgets(int x, int y, boolean creativeAddToServer) {
        // Clickable buttons over the 36-slot player inventory grid (9 cols x 4 rows)
        int gridX = x + 14;
        int gridY = y + 66;
        if (this.minecraft != null && this.minecraft.player != null) {
            Inventory inv = this.minecraft.player.getInventory();
            for (int slot = 0; slot < 36; slot++) {
                int displayRow = slot < 9 ? 3 : (slot / 9) - 1; // main 3 rows on top, hotbar on bottom
                int col = slot % 9;
                int sx = gridX + col * 20;
                int sy = gridY + displayRow * 20;
                final int targetSlot = slot;
                ItemStack st = inv.getItem(slot);
                Button slotBtn = Button.builder(Component.empty(), b -> {
                            selectedInvSlot = targetSlot;
                            syncDefaultQtyFromSelected();
                            if (qtyBox != null) qtyBox.setValue(qtyText);
                        })
                        .bounds(sx, sy, 18, 18)
                        .build();
                if (!st.isEmpty()) {
                    slotBtn.setTooltip(Tooltip.create(st.getHoverName()));
                }
                addRenderableWidget(slotBtn);
            }
        }

        // Right-side form: Quantity + Price + Submit
        int formX = x + 206;
        this.qtyBox = addRenderableWidget(new EditBox(
                this.font, formX, y + 106, 108, 16,
                Component.translatable("gui.backpackmod.shop_qty_label")));
        this.qtyBox.setMaxLength(4);
        this.qtyBox.setValue(qtyText);
        this.qtyBox.setResponder(v -> qtyText = v == null ? "1" : v.replaceAll("[^0-9]", ""));

        this.priceBox = addRenderableWidget(new EditBox(
                this.font, formX, y + 140, 108, 16,
                Component.translatable("gui.backpackmod.shop_price_label")));
        this.priceBox.setMaxLength(6);
        this.priceBox.setValue(priceText);
        this.priceBox.setResponder(v -> priceText = v == null ? "1" : v.replaceAll("[^0-9]", ""));

        Component submitLabel = Component.translatable(
                creativeAddToServer ? "gui.backpackmod.shop_admin_add_btn" : "gui.backpackmod.shop_list_submit_btn"
        ).withStyle(creativeAddToServer ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN, ChatFormatting.BOLD);

        addRenderableWidget(Button.builder(submitLabel, b -> {
                    int qty = parsePositive(qtyText, 1);
                    int price = parsePositive(priceText, 1);
                    int action = creativeAddToServer
                            ? ShopPayloads.ACTION_ADMIN_ADD_OFFER
                            : ShopPayloads.ACTION_LIST_PLAYER_ITEM;
                    ClientPlayNetworking.send(new ShopPayloads.ShopActionPayload(action, "", selectedInvSlot, qty, price));
                    if (creativeAddToServer) {
                        editMode = false;
                    } else {
                        tab = 1; // jump to Players' Items to see your new listing!
                    }
                })
                .bounds(formX, y + 166, 108, 20)
                .build());
    }

    private void addPaginationButtons(int x, int y, int maxPage) {
        Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                    if (page > 0) { page--; rebuildShopButtons(); }
                })
                .bounds(x + PANEL_W - 60, y + PANEL_H - 25, 22, 18).build());
        prev.active = page > 0;

        Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                    if (page < maxPage) { page++; rebuildShopButtons(); }
                })
                .bounds(x + PANEL_W - 34, y + PANEL_H - 25, 22, 18).build());
        next.active = page < maxPage;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, PixelUiTheme.COL_BACKDROP);

        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        PixelUiTheme.drawWindow(g, x, y, PANEL_W, PANEL_H, 26);
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(ModRegistry.PIXEL_SHOP), this.title, x, y);
        PixelUiTheme.drawCoinPill(g, this.font, coinBalance, x + PANEL_W - 28, y + 5);

        // Glowing active tab accent underline
        if (tab == 0) PixelUiTheme.drawActiveTabAccent(g, x + 10, y + 30, 92, 18, PixelUiTheme.COL_GOLD);
        else if (tab == 1) PixelUiTheme.drawActiveTabAccent(g, x + 106, y + 30, 106, 18, PixelUiTheme.COL_CYAN);
        else PixelUiTheme.drawActiveTabAccent(g, x + 216, y + 30, 102, 18, PixelUiTheme.COL_EMERALD);

        if (tab == 0 && !(editMode && canEditShop)) {
            drawServerOffers(g, x, y);
        } else if (tab == 1) {
            drawPlayerListings(g, x, y);
        } else {
            drawInventoryPickerPanel(g, x, y, tab == 0 && editMode);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        // Draw inventory item icons ON TOP of slot buttons in Tab 2 / Creative Edit mode!
        if (tab == 2 || (tab == 0 && editMode && canEditShop)) {
            int x = (this.width - PANEL_W) / 2;
            int y = (this.height - PANEL_H) / 2;
            int gridX = x + 14;
            int gridY = y + 66;
            if (this.minecraft != null && this.minecraft.player != null) {
                Inventory inv = this.minecraft.player.getInventory();
                for (int slot = 0; slot < 36; slot++) {
                    int displayRow = slot < 9 ? 3 : (slot / 9) - 1;
                    int col = slot % 9;
                    int sx = gridX + col * 20;
                    int sy = gridY + displayRow * 20;
                    if (slot == selectedInvSlot) {
                        g.fill(sx - 1, sy - 1, sx + 19, sy, PixelUiTheme.COL_GOLD);
                        g.fill(sx - 1, sy + 18, sx + 19, sy + 19, PixelUiTheme.COL_GOLD);
                        g.fill(sx - 1, sy - 1, sx, sy + 19, PixelUiTheme.COL_GOLD);
                        g.fill(sx + 18, sy - 1, sx + 19, sy + 19, PixelUiTheme.COL_GOLD);
                    }
                    ItemStack st = inv.getItem(slot);
                    if (!st.isEmpty()) {
                        g.item(st, sx + 1, sy + 1);
                    }
                }
            }
            // Selected preview icon
            ItemStack sel = getSelectedPlayerStack();
            if (!sel.isEmpty()) {
                g.item(sel, x + 210, y + 69);
            }
        }
    }

    private void drawServerOffers(GuiGraphicsExtractor g, int x, int y) {
        if (serverOffers.isEmpty()) {
            PixelUiTheme.drawCard(g, x + 10, y + 66, PANEL_W - 20, 74, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.centeredText(this.font, Component.translatable("gui.backpackmod.shop_empty_server"),
                    x + PANEL_W / 2, y + 98, PixelUiTheme.COL_TEXT_MUTED);
        } else {
            int start = page * PER_PAGE;
            int end = Math.min(serverOffers.size(), start + PER_PAGE);
            for (int i = start; i < end; i++) {
                int local = i - start;
                int col = local % 2;
                int row = local / 2;
                int rx = x + 10 + col * 156;
                int ry = y + 54 + row * 40;

                PixelUiTheme.drawCard(g, rx, ry, 152, 36, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
                PixelUiTheme.drawSlot(g, rx + 5, ry + 9);

                ShopPayloads.ServerOffer offer = serverOffers.get(i);
                g.item(offer.stack(), rx + 6, ry + 10);

                String name = truncate(offer.stack().getHoverName().getString(), 10);
                g.text(this.font, name, rx + 27, ry + 7, PixelUiTheme.COL_TEXT_PRIMARY, true);
                g.text(this.font, "x" + offer.stack().getCount(), rx + 27, ry + 20, PixelUiTheme.COL_TEXT_GOLD, false);
            }
        }
        PixelUiTheme.drawDivider(g, x + 10, y + PANEL_H - 30, PANEL_W - 20);
        int maxPage = Math.max(0, (serverOffers.size() - 1) / PER_PAGE);
        if (pendingCoins <= 0) {
            g.text(this.font, Component.translatable("gui.backpackmod.shop_page", page + 1, maxPage + 1),
                    x + 12, y + PANEL_H - 20, PixelUiTheme.COL_TEXT_MUTED, false);
        }
    }

    private void drawPlayerListings(GuiGraphicsExtractor g, int x, int y) {
        if (playerListings.isEmpty()) {
            PixelUiTheme.drawCard(g, x + 10, y + 66, PANEL_W - 20, 74, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.centeredText(this.font, Component.translatable("gui.backpackmod.shop_empty_players"),
                    x + PANEL_W / 2, y + 98, PixelUiTheme.COL_TEXT_MUTED);
        } else {
            int start = page * PER_PAGE;
            int end = Math.min(playerListings.size(), start + PER_PAGE);
            for (int i = start; i < end; i++) {
                int local = i - start;
                int col = local % 2;
                int row = local / 2;
                int rx = x + 10 + col * 156;
                int ry = y + 54 + row * 40;

                PixelUiTheme.drawCard(g, rx, ry, 152, 36, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CYAN_DIM);
                PixelUiTheme.drawSlot(g, rx + 5, ry + 9);

                ShopPayloads.PlayerListing listing = playerListings.get(i);
                g.item(listing.stack(), rx + 6, ry + 10);

                String name = truncate(listing.stack().getHoverName().getString(), 10);
                g.text(this.font, name + " x" + listing.stack().getCount(), rx + 27, ry + 7, PixelUiTheme.COL_TEXT_PRIMARY, true);
                g.text(this.font, truncate(listing.sellerName(), 11), rx + 27, ry + 20, PixelUiTheme.COL_TEXT_CYAN, false);
            }
        }
        PixelUiTheme.drawDivider(g, x + 10, y + PANEL_H - 30, PANEL_W - 20);
        int maxPage = Math.max(0, (playerListings.size() - 1) / PER_PAGE);
        if (pendingCoins <= 0) {
            g.text(this.font, Component.translatable("gui.backpackmod.shop_page", page + 1, maxPage + 1),
                    x + 12, y + PANEL_H - 20, PixelUiTheme.COL_TEXT_MUTED, false);
        }
    }

    private void drawInventoryPickerPanel(GuiGraphicsExtractor g, int x, int y, boolean creativeAdd) {
        Component header = Component.translatable(
                creativeAdd ? "gui.backpackmod.shop_admin_pick_hint" : "gui.backpackmod.shop_list_pick_hint");
        g.text(this.font, header, x + 14, y + 54, PixelUiTheme.COL_TEXT_CYAN, false);

        // Selected item preview card on right
        int formX = x + 206;
        PixelUiTheme.drawCard(g, formX, y + 66, 108, 22, PixelUiTheme.COL_CARD, PixelUiTheme.COL_GOLD_DIM);
        ItemStack sel = getSelectedPlayerStack();
        String selName = sel.isEmpty()
                ? Component.translatable("gui.backpackmod.shop_none_selected").getString()
                : truncate(sel.getHoverName().getString(), 11);
        g.text(this.font, selName, formX + 24, y + 73, PixelUiTheme.COL_TEXT_PRIMARY, true);

        g.text(this.font, Component.translatable("gui.backpackmod.shop_qty_label"), formX, y + 95, PixelUiTheme.COL_TEXT_GOLD, false);
        g.text(this.font, Component.translatable("gui.backpackmod.shop_price_label"), formX, y + 129, PixelUiTheme.COL_TEXT_GOLD, false);
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + "…";
    }
}
