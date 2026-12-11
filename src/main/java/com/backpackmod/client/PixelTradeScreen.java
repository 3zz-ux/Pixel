package com.backpackmod.client;

import com.backpackmod.TradeManager;
import com.backpackmod.TradePayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Safe Face-to-Face Pixel Trade Screen:
 * - Left 3x3: Your Offer (click to remove item back to inventory)
 * - Right 3x3: Partner's Offer (live view)
 * - Center: Ready / Confirm button, live 3-second countdown, and Cancel button
 * - Bottom 9x4: Clickable player inventory (click any item to add it to your offer)
 */
public class PixelTradeScreen extends Screen {
    private static final int PANEL_W = 328;
    private static final int PANEL_H = 248;

    private String partnerName;
    private List<ItemStack> myOffer;
    private List<ItemStack> partnerOffer;
    private boolean myReady;
    private boolean partnerReady;
    private int countdownSeconds;
    private boolean closedByServer = false;

    public PixelTradeScreen(TradePayloads.SyncTradePayload data) {
        super(Component.translatable("gui.backpackmod.trade_title"));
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
        this.partnerName = data.partnerName();
        this.myOffer = new ArrayList<>(data.myOffer());
        this.partnerOffer = new ArrayList<>(data.partnerOffer());
        this.myReady = data.myReady();
        this.partnerReady = data.partnerReady();
        this.countdownSeconds = data.countdownSeconds();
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
        if (!closedByServer) {
            ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(TradePayloads.ACTION_CANCEL, 0));
        }
        super.onClose();
    }

    private void rebuildTradeWidgets() {
        clearWidgets();
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        // Left 3x3: My Offer clickable slots (click to return to inventory)
        int myGridX = x + 18;
        int offerGridY = y + 40;
        for (int i = 0; i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int col = i % 3;
            int row = i / 3;
            int sx = myGridX + col * 20;
            int sy = offerGridY + row * 20;
            final int idx = i;
            Button btn = Button.builder(Component.empty(), b -> {
                        if (idx < myOffer.size()) {
                            ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(
                                    TradePayloads.ACTION_REMOVE_OFFER, idx));
                        }
                    })
                    .bounds(sx, sy, 18, 18)
                    .build();
            if (i < myOffer.size()) {
                btn.setTooltip(Tooltip.create(Component.translatable(
                        "gui.backpackmod.trade_remove_tip", myOffer.get(i).getHoverName())));
            }
            addRenderableWidget(btn);
        }

        // Right 3x3: Partner Offer hover-tooltip slots (read-only)
        int partnerGridX = x + PANEL_W - 76;
        for (int i = 0; i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int col = i % 3;
            int row = i / 3;
            int sx = partnerGridX + col * 20;
            int sy = offerGridY + row * 20;
            Button btn = Button.builder(Component.empty(), b -> {})
                    .bounds(sx, sy, 18, 18)
                    .build();
            btn.active = false;
            if (i < partnerOffer.size()) {
                btn.setTooltip(Tooltip.create(partnerOffer.get(i).getHoverName()));
            }
            addRenderableWidget(btn);
        }

        // Center action controls: Ready / Unready + Cancel
        int centerX = x + (PANEL_W - 110) / 2;
        Component readyText = myReady
                ? Component.translatable("gui.backpackmod.trade_unready_btn").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
                : Component.translatable("gui.backpackmod.trade_ready_btn").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        addRenderableWidget(Button.builder(readyText, b ->
                        ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(TradePayloads.ACTION_TOGGLE_READY, 0)))
                .bounds(centerX, y + 66, 110, 20)
                .build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_cancel_btn").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        b -> onClose())
                .bounds(centerX + 18, y + 92, 74, 18)
                .build());

        // Bottom 9x4 Player Inventory grid (click any stack to add to trade offer!)
        int invX = x + (PANEL_W - 180) / 2;
        int invY = y + 148;
        if (this.minecraft != null && this.minecraft.player != null) {
            Inventory inv = this.minecraft.player.getInventory();
            for (int slot = 0; slot < 36; slot++) {
                int displayRow = slot < 9 ? 3 : (slot / 9) - 1;
                int col = slot % 9;
                int sx = invX + col * 20;
                int sy = invY + displayRow * 20;
                final int targetSlot = slot;
                ItemStack st = inv.getItem(slot);
                Button slotBtn = Button.builder(Component.empty(), b -> {
                            if (!st.isEmpty()) {
                                ClientPlayNetworking.send(new TradePayloads.TradeActionPayload(
                                        TradePayloads.ACTION_ADD_SLOT, targetSlot));
                            }
                        })
                        .bounds(sx, sy, 18, 18)
                        .build();
                if (!st.isEmpty()) {
                    slotBtn.setTooltip(Tooltip.create(Component.translatable(
                            "gui.backpackmod.trade_add_tip", st.getHoverName())));
                }
                addRenderableWidget(slotBtn);
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        // Outer beveled Minecraft container frame
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xFF000000);
        g.fill(x + 1, y + 1, x + PANEL_W - 1, y + PANEL_H - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + PANEL_W - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + PANEL_H - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + PANEL_H - 3, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF555555);
        g.fill(x + PANEL_W - 3, y + 2, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF555555);

        // Header
        g.centeredText(this.font, this.title, x + PANEL_W / 2, y + 8, 0xFF2B2B2B);

        // Offer panel backdrops
        int myBoxX = x + 12;
        int partnerBoxX = x + PANEL_W - 84;
        g.fill(myBoxX, y + 24, myBoxX + 72, y + 120, myReady ? 0xFF2E7D32 : 0xFF555555);
        g.fill(myBoxX + 1, y + 25, myBoxX + 71, y + 119, 0xFFA8A8A8);
        g.centeredText(this.font, Component.translatable("gui.backpackmod.trade_your_offer"),
                myBoxX + 36, y + 28, 0xFF1F1F1F);
        g.centeredText(this.font,
                Component.translatable(myReady ? "gui.backpackmod.trade_status_ready" : "gui.backpackmod.trade_status_waiting"),
                myBoxX + 36, y + 106, myReady ? 0xFF1B5E20 : 0xFF424242);

        g.fill(partnerBoxX, y + 24, partnerBoxX + 72, y + 120, partnerReady ? 0xFF2E7D32 : 0xFF555555);
        g.fill(partnerBoxX + 1, y + 25, partnerBoxX + 71, y + 119, 0xFFA8A8A8);
        String shortPartner = partnerName.length() > 10 ? partnerName.substring(0, 9) + "…" : partnerName;
        g.centeredText(this.font, shortPartner, partnerBoxX + 36, y + 28, 0xFF1F1F1F);
        g.centeredText(this.font,
                Component.translatable(partnerReady ? "gui.backpackmod.trade_status_ready" : "gui.backpackmod.trade_status_waiting"),
                partnerBoxX + 36, y + 106, partnerReady ? 0xFF1B5E20 : 0xFF424242);

        // Center live countdown / arrow banner
        if (countdownSeconds > 0) {
            g.fill(x + 114, y + 36, x + PANEL_W - 114, y + 58, 0xFF2E7D32);
            g.fill(x + 115, y + 37, x + PANEL_W - 115, y + 57, 0xFF1B5E20);
            g.centeredText(this.font,
                    Component.translatable("gui.backpackmod.trade_countdown", countdownSeconds),
                    x + PANEL_W / 2, y + 43, 0xFFFFEB3B);
        } else {
            g.centeredText(this.font, Component.literal("⇄"), x + PANEL_W / 2, y + 42, 0xFF424242);
        }

        // Inventory divider & hint
        g.fill(x + 12, y + 128, x + PANEL_W - 12, y + 129, 0xFF707070);
        g.centeredText(this.font, Component.translatable("gui.backpackmod.trade_inv_hint"),
                x + PANEL_W / 2, y + 134, 0xFF333333);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;
        int offerGridY = y + 40;

        // Draw my offered items & counts
        int myGridX = x + 18;
        for (int i = 0; i < myOffer.size() && i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int sx = myGridX + (i % 3) * 20;
            int sy = offerGridY + (i / 3) * 20;
            drawStack(g, myOffer.get(i), sx + 1, sy + 1);
        }

        // Draw partner's offered items & counts
        int partnerGridX = x + PANEL_W - 76;
        for (int i = 0; i < partnerOffer.size() && i < TradeManager.MAX_OFFER_SLOTS; i++) {
            int sx = partnerGridX + (i % 3) * 20;
            int sy = offerGridY + (i / 3) * 20;
            drawStack(g, partnerOffer.get(i), sx + 1, sy + 1);
        }

        // Draw bottom player inventory items & counts
        int invX = x + (PANEL_W - 180) / 2;
        int invY = y + 148;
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
                }
            }
        }
    }

    private void drawStack(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.item(stack, x, y);
        if (stack.getCount() > 1) {
            String cnt = String.valueOf(stack.getCount());
            g.text(this.font, cnt, x + 17 - this.font.width(cnt), y + 9, 0xFFFFFFFF);
        }
    }
}
