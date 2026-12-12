package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.TradeManager;
import com.backpackmod.TradePayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Sleek Dark-Slate & Gold Dual-Mode Pixel Trade Screen (matching Pixel Shop's clean aesthetic):
 *
 * Mode A — Pixel Trade Hub (Lobby):
 *   - Incoming trade request banner with [Accept] & [Decline] buttons
 *   - Outgoing pending request banner with [Cancel] button
 *   - Paginated Online Players directory (live distance, status badge, instant [Trade ⇄] button)
 *
 * Mode B — Active Safe Face-to-Face Trade Window:
 *   - Left 3x3: Your Offer card (click to return item to inventory)
 *   - Right 3x3: Partner's Offer card (live view + full item tooltips)
 *   - Center: Dual-confirm Ready toggle, 3-second countdown bar, and Cancel button
 *   - Bottom 9x4: Interactive player inventory (Left-Click = full stack, Right-Click = 1 item!)
 */
public class PixelTradeScreen extends Screen {
    private static final int PANEL_W = 340;
    private static final int PANEL_H = 252;
    private static final int PLAYERS_PER_PAGE = 6; // 2 cols x 3 rows

    // Unified Dark-Slate + Warm Gold Palette
    private static final int COL_FRAME_OUTER = 0xFF0A0B0F;
    private static final int COL_BG = 0xFF161820;
    private static final int COL_HEADER = 0xFF1E222E;
    private static final int COL_GOLD = 0xFFD4A54A;
    private static final int COL_GOLD_DIM = 0xFF6B5326;
    private static final int COL_CARD = 0xFF212532;
    private static final int COL_CARD_BORDER = 0xFF343B4E;
    private static final int COL_SLOT_BG = 0xFF12141B;
    private static final int COL_SLOT_BORDER = 0xFF2D3344;
    private static final int COL_SLOT_HOVER = 0x55FFD54F;
    private static final int COL_READY_BORDER = 0xFF39C772;
    private static final int COL_READY_BG = 0xFF172E23;

    private boolean inSession;
    private int coinBalance;
    private String incomingFromUuid;
    private String incomingFromName;
    private String outgoingToUuid;
    private String outgoingToName;
    private List<TradePayloads.OnlinePlayerEntry> onlinePlayers;

    private String partnerName;
    private List<ItemStack> myOffer;
    private List<ItemStack> partnerOffer;
    private boolean myReady;
    private boolean partnerReady;
    private int countdownSeconds;

    private int page = 0;
    private boolean closedByServer = false;

    public PixelTradeScreen(TradePayloads.SyncTradePayload data) {
        super(Component.translatable("gui.backpackmod.trade_hub_title"));
        applyData(data);
    }

    private void applyData(TradePayloads.SyncTradePayload data) {
        this.inSession = data.inSession();
        this.coinBalance = data.coinBalance();
        this.incomingFromUuid = data.incomingFromUuid();
        this.incomingFromName = data.incomingFromName();
        this.outgoingToUuid = data.outgoingToUuid();
        this.outgoingToName = data.outgoingToName();
        this.onlinePlayers = new ArrayList<>(data.onlinePlayers());
        this.partnerName = data.partnerName();
        this.myOffer = new ArrayList<>(data.myOffer());
        this.partnerOffer = new ArrayList<>(data.partnerOffer());
        this.myReady = data.myReady();
        this.partnerReady = data.partnerReady();
        this.countdownSeconds = data.countdownSeconds();
    }

    public void updateData(TradePayloads.SyncTradePayload data) {
        if (data.closeScreen()) {
            this.closedByServer = true;
            onClose();
            return;
        }
        applyData(data);
        rebuildTradeWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        rebuildTradeWidgets();
    }

    @Override
    public void onClose() {
        if (inSession && !closedByServer) {
            ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(TradePayloads.ACTION_CANCEL, 0));
        }
        super.onClose();
    }

    private int panelX() { return (this.width - PANEL_W) / 2; }
    private int panelY() { return (this.height - PANEL_H) / 2; }

    private void rebuildTradeWidgets() {
        clearWidgets();
        int x = panelX();
        int y = panelY();

        // Top-right Close button
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 24, y + 6, 18, 16)
                .build());

        if (inSession) {
            buildSessionWidgets(x, y);
        } else {
            buildHubWidgets(x, y);
        }
    }

    private void buildHubWidgets(int x, int y) {
        // Refresh button next to Close
        addRenderableWidget(Button.builder(Component.literal("↻").withStyle(ChatFormatting.AQUA), b ->
                        ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(TradePayloads.ACTION_HUB_REFRESH, 0)))
                .bounds(x + PANEL_W - 45, y + 6, 18, 16)
                .build());

        int contentY = y + 34;

        // Banner 1: Incoming Trade Request (Accept / Decline right inside UI!)
        boolean hasIncoming = incomingFromName != null && !incomingFromName.isBlank();
        if (hasIncoming) {
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.trade_hub_accept_btn")
                                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(
                                    TradePayloads.ACTION_HUB_ACCEPT, 0)))
                    .bounds(x + PANEL_W - 126, contentY + 6, 56, 18)
                    .build());
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.trade_hub_decline_btn")
                                    .withStyle(ChatFormatting.RED),
                            b -> ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(
                                    TradePayloads.ACTION_HUB_DECLINE, 0)))
                    .bounds(x + PANEL_W - 66, contentY + 6, 52, 18)
                    .build());
            contentY += 34;
        }

        // Banner 2: Outgoing Pending Request (Cancel button)
        boolean hasOutgoing = outgoingToName != null && !outgoingToName.isBlank();
        if (hasOutgoing) {
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.shop_cancel_btn")
                                    .withStyle(ChatFormatting.RED),
                            b -> ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(
                                    TradePayloads.ACTION_HUB_CANCEL_OUTGOING, 0)))
                    .bounds(x + PANEL_W - 72, contentY + 6, 58, 18)
                    .build());
            contentY += 34;
        }

        // Paginated Online Players cards (2 cols x 3 rows)
        int gridTop = contentY + 16;
        int totalPages = Math.max(1, (onlinePlayers.size() + PLAYERS_PER_PAGE - 1) / PLAYERS_PER_PAGE);
        if (page >= totalPages) page = totalPages - 1;
        if (page < 0) page = 0;

        int start = page * PLAYERS_PER_PAGE;
        int end = Math.min(onlinePlayers.size(), start + PLAYERS_PER_PAGE);
        int cardW = 152;
        int cardH = 38;
        int gapX = 10;
        int gapY = 7;

        for (int i = start; i < end; i++) {
            TradePayloads.OnlinePlayerEntry entry = onlinePlayers.get(i);
            int rel = i - start;
            int col = rel % 2;
            int row = rel / 2;
            int cx = x + 13 + col * (cardW + gapX);
            int cy = gridTop + row * (cardH + gapY);

            Component btnLabel;
            boolean active = true;
            int actionToSend = TradePayloads.ACTION_HUB_SEND_REQUEST;
            if (entry.status() == TradePayloads.STATUS_BUSY) {
                btnLabel = Component.translatable("gui.backpackmod.trade_hub_busy").withStyle(ChatFormatting.GRAY);
                active = false;
            } else if (entry.status() == TradePayloads.STATUS_OUTGOING) {
                btnLabel = Component.translatable("gui.backpackmod.trade_hub_sent").withStyle(ChatFormatting.GOLD);
                active = false;
            } else if (entry.status() == TradePayloads.STATUS_INCOMING) {
                btnLabel = Component.translatable("gui.backpackmod.trade_hub_accept_btn").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
                actionToSend = TradePayloads.ACTION_HUB_ACCEPT;
            } else {
                btnLabel = Component.translatable("gui.backpackmod.trade_hub_send_btn").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            }

            final int finalAction = actionToSend;
            final String targetId = entry.uuid();
            Button tradeBtn = Button.builder(btnLabel, b ->
                            ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(finalAction, 0, targetId)))
                    .bounds(cx + cardW - 58, cy + 10, 52, 18)
                    .build();
            tradeBtn.active = active;
            addRenderableWidget(tradeBtn);
        }

        // Pagination footer if multiple pages
        if (totalPages > 1) {
            int footerY = y + PANEL_H - 24;
            Button prev = Button.builder(Component.literal("◀"), b -> { page--; rebuildTradeWidgets(); })
                    .bounds(x + PANEL_W / 2 - 58, footerY, 22, 16)
                    .build();
            prev.active = page > 0;
            addRenderableWidget(prev);

            Button next = Button.builder(Component.literal("▶"), b -> { page++; rebuildTradeWidgets(); })
                    .bounds(x + PANEL_W / 2 + 36, footerY, 22, 16)
                    .build();
            next.active = page < totalPages - 1;
            addRenderableWidget(next);
        }
    }

    private void buildSessionWidgets(int x, int y) {
        // Center Ready / Cancel controls
        int centerW = 104;
        int centerX = x + (PANEL_W - centerW) / 2;

        Component readyText = myReady
                ? Component.translatable("gui.backpackmod.trade_unready_btn").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
                : Component.translatable("gui.backpackmod.trade_ready_btn").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);

        addRenderableWidget(Button.builder(readyText, b ->
                        ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(TradePayloads.ACTION_TOGGLE_READY, 0)))
                .bounds(centerX, y + 72, centerW, 20)
                .build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_cancel_btn").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        b -> onClose())
                .bounds(centerX + 14, y + 98, centerW - 28, 18)
                .build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (inSession && (event.button() == 0 || event.button() == 1)) {
            int mx = (int) event.x();
            int my = (int) event.y();
            int x = panelX();
            int y = panelY();

            // 1. Check click on My Offer 3x3 slots -> return item to inventory
            int myGridX = x + 24;
            int offerGridY = y + 50;
            for (int i = 0; i < TradeManager.MAX_OFFER_SLOTS; i++) {
                int sx = myGridX + (i % 3) * 20;
                int sy = offerGridY + (i / 3) * 20;
                if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                    if (i < myOffer.size()) {
                        ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(
                                TradePayloads.ACTION_REMOVE_OFFER, i));
                        return true;
                    }
                    return false;
                }
            }

            // 2. Check click on bottom 9x4 Player Inventory slots
            // Left-Click = full stack, Right-Click = 1 single item!
            if (this.minecraft != null && this.minecraft.player != null) {
                int invX = x + (PANEL_W - 180) / 2;
                int invY = y + 154;
                Inventory inv = this.minecraft.player.getInventory();
                for (int slot = 0; slot < 36; slot++) {
                    int displayRow = slot < 9 ? 3 : (slot / 9) - 1;
                    int col = slot % 9;
                    int sx = invX + col * 20;
                    int sy = invY + displayRow * 20;
                    if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                        if (!inv.getItem(slot).isEmpty()) {
                            int act = event.button() == 1
                                    ? TradePayloads.ACTION_ADD_ONE
                                    : TradePayloads.ACTION_ADD_SLOT;
                            ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(act, slot));
                            return true;
                        }
                        return false;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = panelX();
        int y = panelY();

        // Outer shadow & sleek dark-slate frame with warm gold top trim
        g.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, COL_FRAME_OUTER);
        g.fill(x, y, x + PANEL_W, y + PANEL_H, COL_BG);
        g.fill(x, y, x + PANEL_W, y + 28, COL_HEADER);
        g.fill(x, y, x + PANEL_W, y + 2, COL_GOLD);
        g.fill(x, y + 28, x + PANEL_W, y + 29, COL_GOLD_DIM);
        g.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, COL_CARD_BORDER);
        g.fill(x, y, x + 1, y + PANEL_H, COL_CARD_BORDER);
        g.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, COL_CARD_BORDER);

        // Header title + Trade Contract icon + Coin balance pill
        g.item(new ItemStack(ModRegistry.PIXEL_TRADE), x + 8, y + 6);
        Component headerTitle = inSession
                ? Component.translatable("gui.backpackmod.trade_title", partnerName)
                : Component.translatable("gui.backpackmod.trade_hub_title");
        g.text(this.font, headerTitle, x + 28, y + 10, 0xFFFFE082, true);

        // Coin balance pill (right side before buttons)
        String coinStr = coinBalance + " P";
        int pillW = this.font.width(coinStr) + 24;
        int pillX = x + PANEL_W - (inSession ? 32 : 52) - pillW;
        g.fill(pillX, y + 6, pillX + pillW, y + 22, 0xFF12141B);
        g.fill(pillX, y + 6, pillX + pillW, y + 7, COL_GOLD_DIM);
        g.item(new ItemStack(ModRegistry.GOLD_COIN), pillX + 2, y + 6);
        g.text(this.font, coinStr, pillX + 19, y + 10, 0xFFFFD54F, true);

        if (inSession) {
            drawSessionBackground(g, x, y, mouseX, mouseY);
        } else {
            drawHubBackground(g, x, y);
        }
    }

    private void drawHubBackground(GuiGraphicsExtractor g, int x, int y) {
        int contentY = y + 34;

        // Incoming Request Banner
        boolean hasIncoming = incomingFromName != null && !incomingFromName.isBlank();
        if (hasIncoming) {
            drawBorderedBox(g, x + 12, contentY, PANEL_W - 24, 30, COL_READY_BG, COL_READY_BORDER);
            g.text(this.font,
                    Component.translatable("gui.backpackmod.trade_hub_incoming", incomingFromName),
                    x + 20, contentY + 11, 0xFFB9F6CA, true);
            contentY += 34;
        }

        // Outgoing Request Banner
        boolean hasOutgoing = outgoingToName != null && !outgoingToName.isBlank();
        if (hasOutgoing) {
            drawBorderedBox(g, x + 12, contentY, PANEL_W - 24, 30, 0xFF282315, COL_GOLD);
            g.text(this.font,
                    Component.translatable("gui.backpackmod.trade_hub_outgoing", outgoingToName),
                    x + 20, contentY + 11, 0xFFFFE082, true);
            contentY += 34;
        }

        // Section label
        g.text(this.font,
                Component.translatable("gui.backpackmod.trade_hub_players_header", onlinePlayers.size()),
                x + 14, contentY + 3, 0xFFB0BEC5, true);

        int gridTop = contentY + 16;
        if (onlinePlayers.isEmpty()) {
            drawBorderedBox(g, x + 14, gridTop + 8, PANEL_W - 28, 76, COL_CARD, COL_CARD_BORDER);
            g.centeredText(this.font,
                    Component.translatable("gui.backpackmod.trade_hub_no_players"),
                    x + PANEL_W / 2, gridTop + 34, 0xFFCFD8DC);
            g.centeredText(this.font,
                    Component.translatable("gui.backpackmod.trade_hub_no_players_sub"),
                    x + PANEL_W / 2, gridTop + 50, 0xFF78909C);
            return;
        }

        int totalPages = Math.max(1, (onlinePlayers.size() + PLAYERS_PER_PAGE - 1) / PLAYERS_PER_PAGE);
        int start = page * PLAYERS_PER_PAGE;
        int end = Math.min(onlinePlayers.size(), start + PLAYERS_PER_PAGE);
        int cardW = 152;
        int cardH = 38;
        int gapX = 10;
        int gapY = 7;

        for (int i = start; i < end; i++) {
            TradePayloads.OnlinePlayerEntry entry = onlinePlayers.get(i);
            int rel = i - start;
            int col = rel % 2;
            int row = rel / 2;
            int cx = x + 13 + col * (cardW + gapX);
            int cy = gridTop + row * (cardH + gapY);

            int border = switch (entry.status()) {
                case TradePayloads.STATUS_INCOMING -> COL_READY_BORDER;
                case TradePayloads.STATUS_OUTGOING -> COL_GOLD;
                default -> COL_CARD_BORDER;
            };
            drawBorderedBox(g, cx, cy, cardW, cardH, COL_CARD, border);

            // Player name (clipped cleanly so it never collides with button)
            String displayName = entry.name().length() > 13 ? entry.name().substring(0, 12) + "…" : entry.name();
            g.text(this.font, displayName, cx + 8, cy + 7, 0xFFFFFFFF, true);

            // Distance & status subline
            Component distText = entry.distanceBlocks() >= 0
                    ? Component.translatable("gui.backpackmod.trade_hub_dist", entry.distanceBlocks())
                    : Component.translatable("gui.backpackmod.trade_hub_other_dim");
            int dotColor = entry.status() == TradePayloads.STATUS_BUSY ? 0xFFEF5350 : 0xFF69F0AE;
            g.fill(cx + 8, cy + 23, cx + 12, cy + 27, dotColor);
            g.text(this.font, distText, cx + 16, cy + 21, 0xFF90A4AE, false);
        }

        if (totalPages > 1) {
            g.centeredText(this.font,
                    Component.translatable("gui.backpackmod.shop_page", page + 1, totalPages),
                    x + PANEL_W / 2, y + PANEL_H - 20, 0xFFB0BEC5);
        }
    }

    private void drawSessionBackground(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        // Left card: Your Offer (96 x 96)
        int myBoxX = x + 14;
        int partnerBoxX = x + PANEL_W - 110;
        int cardY = y + 34;
        int cardW = 96;
        int cardH = 96;

        drawBorderedBox(g, myBoxX, cardY, cardW, cardH, myReady ? COL_READY_BG : COL_CARD, myReady ? COL_READY_BORDER : COL_CARD_BORDER);
        g.centeredText(this.font, Component.translatable("gui.backpackmod.trade_your_offer"),
                myBoxX + cardW / 2, cardY + 5, 0xFFFFE082);
        g.centeredText(this.font,
                Component.translatable(myReady ? "gui.backpackmod.trade_status_ready" : "gui.backpackmod.trade_status_waiting"),
                myBoxX + cardW / 2, cardY + 83, myReady ? 0xFF69F0AE : 0xFF90A4AE);

        // Right card: Partner Offer (96 x 96)
        drawBorderedBox(g, partnerBoxX, cardY, cardW, cardH, partnerReady ? COL_READY_BG : COL_CARD, partnerReady ? COL_READY_BORDER : COL_CARD_BORDER);
        String shortPartner = partnerName.length() > 13 ? partnerName.substring(0, 12) + "…" : partnerName;
        g.centeredText(this.font, shortPartner, partnerBoxX + cardW / 2, cardY + 5, 0xFF80DEEA);
        g.centeredText(this.font,
                Component.translatable(partnerReady ? "gui.backpackmod.trade_status_ready" : "gui.backpackmod.trade_status_waiting"),
                partnerBoxX + cardW / 2, cardY + 83, partnerReady ? 0xFF69F0AE : 0xFF90A4AE);

        // Offer slots (3x3 left + 3x3 right)
        int offerGridY = y + 50;
        int myGridX = x + 24;
        int partnerGridX = x + PANEL_W - 92;
        for (int i = 0; i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int col = i % 3;
            int row = i / 3;
            drawSlotTile(g, myGridX + col * 20, offerGridY + row * 20, mouseX, mouseY);
            drawSlotTile(g, partnerGridX + col * 20, offerGridY + row * 20, mouseX, mouseY);
        }

        // Center live countdown / icon panel
        if (countdownSeconds > 0) {
            drawBorderedBox(g, x + 118, y + 38, 104, 26, COL_READY_BG, COL_READY_BORDER);
            g.centeredText(this.font,
                    Component.translatable("gui.backpackmod.trade_countdown", countdownSeconds),
                    x + PANEL_W / 2, y + 44, 0xFFFFEB3B);
            // Visual countdown progress bar
            int barW = Math.max(4, (96 * countdownSeconds) / 3);
            g.fill(x + 122, y + 57, x + 122 + barW, y + 60, 0xFF69F0AE);
        } else {
            g.centeredText(this.font, Component.literal("⇄"), x + PANEL_W / 2, y + 46, COL_GOLD);
        }

        // Bottom inventory section divider + click hint
        g.fill(x + 14, y + 136, x + PANEL_W - 14, y + 137, COL_CARD_BORDER);
        g.centeredText(this.font, Component.translatable("gui.backpackmod.trade_inv_hint"),
                x + PANEL_W / 2, y + 141, 0xFFB0BEC5);

        // Draw 9x4 player inventory recessed slot tiles
        int invX = x + (PANEL_W - 180) / 2;
        int invY = y + 154;
        for (int slot = 0; slot < 36; slot++) {
            int displayRow = slot < 9 ? 3 : (slot / 9) - 1;
            int col = slot % 9;
            drawSlotTile(g, invX + col * 20, invY + displayRow * 20, mouseX, mouseY);
        }
    }

    private void drawBorderedBox(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private void drawSlotTile(GuiGraphicsExtractor g, int sx, int sy, int mouseX, int mouseY) {
        g.fill(sx, sy, sx + 18, sy + 18, COL_SLOT_BORDER);
        g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT_BG);
        if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT_HOVER);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (!inSession) return;

        int x = panelX();
        int y = panelY();
        int offerGridY = y + 50;
        int myGridX = x + 24;
        int partnerGridX = x + PANEL_W - 92;

        ItemStack hoveredStack = ItemStack.EMPTY;
        Component hoveredHint = null;

        // Draw my offered items & counts
        for (int i = 0; i < myOffer.size() && i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int sx = myGridX + (i % 3) * 20;
            int sy = offerGridY + (i / 3) * 20;
            ItemStack st = myOffer.get(i);
            drawStack(g, st, sx + 1, sy + 1);
            if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                hoveredStack = st;
                hoveredHint = Component.translatable("gui.backpackmod.trade_remove_tip").withStyle(ChatFormatting.YELLOW);
            }
        }

        // Draw partner's offered items & counts
        for (int i = 0; i < partnerOffer.size() && i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int sx = partnerGridX + (i % 3) * 20;
            int sy = offerGridY + (i / 3) * 20;
            ItemStack st = partnerOffer.get(i);
            drawStack(g, st, sx + 1, sy + 1);
            if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                hoveredStack = st;
            }
        }

        // Draw bottom player inventory items & counts
        int invX = x + (PANEL_W - 180) / 2;
        int invY = y + 154;
        if (this.minecraft != null && this.minecraft.player != null) {
            Inventory inv = this.minecraft.player.getInventory();
            for (int slot = 0; slot < 36; slot++) {
                int displayRow = slot < 9 ? 3 : (slot / 9) - 1;
                int col = slot % 9;
                int sx = invX + col * 20;
                int sy = invY + displayRow * 20;
                ItemStack st = inv.getItem(slot);
                if (!st.isEmpty()) {
                    drawStack(g, st, sx + 1, sy + 1);
                    if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                        hoveredStack = st;
                        hoveredHint = Component.translatable("gui.backpackmod.trade_add_tip").withStyle(ChatFormatting.AQUA);
                    }
                }
            }
        }

        // Crisp item tooltip on hover
        if (!hoveredStack.isEmpty()) {
            if (hoveredHint != null) {
                List<Component> lines = List.of(
                        hoveredStack.getHoverName(),
                        hoveredHint
                );
                g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            } else {
                g.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
            }
        }
    }

    private void drawStack(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.item(stack, x, y);
        if (stack.getCount() > 1) {
            String cnt = String.valueOf(stack.getCount());
            g.text(this.font, cnt, x + 17 - this.font.width(cnt), y + 9, 0xFFFFFFFF, true);
        }
    }
}
