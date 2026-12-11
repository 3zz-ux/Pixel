package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.PixelShopCatalog;
import com.backpackmod.PixelShopMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Clean Buy & Sell GUI for the Pixel Shop using Pixel Coins (ModRegistry.GOLD_COIN).
 */
public class PixelShopScreen extends AbstractContainerScreen<PixelShopMenu> {
    private static final int PANEL_W = 292;
    private static final int PANEL_H = 224;
    private static final int PER_PAGE = 8; // 2 columns x 4 rows

    private boolean sellTab = false;
    private int page = 0;

    private Button buyTabBtn;
    private Button sellTabBtn;
    private Button prevBtn;
    private Button nextBtn;
    private final List<Button> offerButtons = new ArrayList<>();

    public PixelShopScreen(PixelShopMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, PANEL_W, PANEL_H);
        this.titleLabelX = 10;
        this.titleLabelY = 8;
        this.inventoryLabelY = 10000; // hidden (no inventory slots in shop window)
    }

    @Override
    protected void init() {
        super.init();
        rebuildShopButtons();
    }

    private void rebuildShopButtons() {
        clearWidgets();
        offerButtons.clear();

        int x = this.leftPos;
        int y = this.topPos;

        this.buyTabBtn = addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_buy_tab")
                                .withStyle(!sellTab ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { sellTab = false; page = 0; rebuildShopButtons(); })
                .bounds(x + 10, y + 26, 86, 18).build());

        this.sellTabBtn = addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_sell_tab")
                                .withStyle(sellTab ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { sellTab = true; page = 0; rebuildShopButtons(); })
                .bounds(x + 100, y + 26, 86, 18).build());

        List<PixelShopCatalog.Offer> offers = currentOffers();
        int maxPage = Math.max(0, (offers.size() - 1) / PER_PAGE);
        if (page > maxPage) page = maxPage;

        int start = page * PER_PAGE;
        int end = Math.min(offers.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % 2;
            int row = local / 2;
            int rx = x + 10 + col * 138;
            int ry = y + 50 + row * 36;

            PixelShopCatalog.Offer offer = offers.get(i);
            final int buttonId = sellTab ? (PixelShopMenu.SELL_OFFSET + i) : i;
            Component label = Component.translatable(
                    sellTab ? "gui.backpackmod.shop_sell_btn" : "gui.backpackmod.shop_buy_btn",
                    offer.coins()
            ).withStyle(sellTab ? ChatFormatting.GREEN : ChatFormatting.GOLD);

            Button btn = addRenderableWidget(Button.builder(label, b -> sendClick(buttonId))
                    .bounds(rx + 84, ry + 7, 46, 18)
                    .tooltip(Tooltip.create(offer.createStack().getHoverName()))
                    .build());
            offerButtons.add(btn);
        }

        this.prevBtn = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                    if (page > 0) { page--; rebuildShopButtons(); }
                })
                .bounds(x + PANEL_W - 60, y + PANEL_H - 25, 22, 18).build());
        this.prevBtn.active = page > 0;

        this.nextBtn = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                    if (page < maxPage) { page++; rebuildShopButtons(); }
                })
                .bounds(x + PANEL_W - 34, y + PANEL_H - 25, 22, 18).build());
        this.nextBtn.active = page < maxPage;
    }

    private List<PixelShopCatalog.Offer> currentOffers() {
        return sellTab ? PixelShopCatalog.SELL_OFFERS : PixelShopCatalog.BUY_OFFERS;
    }

    private void sendClick(int buttonId) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        // Outer beveled Minecraft container frame
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xFF000000);
        g.fill(x + 1, y + 1, x + PANEL_W - 1, y + PANEL_H - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + PANEL_W - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + PANEL_H - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + PANEL_H - 3, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF555555);
        g.fill(x + PANEL_W - 3, y + 2, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF555555);

        // Coin balance pill on header right
        int coinBoxX = x + PANEL_W - 96;
        int coinBoxY = y + 6;
        g.fill(coinBoxX, coinBoxY, coinBoxX + 86, coinBoxY + 18, 0xFF2B2B2B);
        g.fill(coinBoxX + 1, coinBoxY + 1, coinBoxX + 85, coinBoxY + 17, 0xFF424242);
        g.item(new ItemStack(ModRegistry.GOLD_COIN), coinBoxX + 2, coinBoxY + 1);
        g.text(this.font, String.valueOf(this.menu.coinBalance()), coinBoxX + 22, coinBoxY + 5, 0xFFFFD54F);

        // Offer cards (2 cols x 4 rows)
        List<PixelShopCatalog.Offer> offers = currentOffers();
        int start = page * PER_PAGE;
        int end = Math.min(offers.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % 2;
            int row = local / 2;
            int rx = x + 10 + col * 138;
            int ry = y + 50 + row * 36;

            g.fill(rx, ry, rx + 134, ry + 32, 0xFF373737);
            g.fill(rx + 1, ry + 1, rx + 133, ry + 31, 0xFF8B8B8B);
            g.fill(rx + 4, ry + 6, rx + 24, ry + 26, 0xFF505050);

            PixelShopCatalog.Offer offer = offers.get(i);
            ItemStack icon = offer.createStack();
            g.item(icon, rx + 6, ry + 8);

            String shortName = icon.getHoverName().getString();
            if (shortName.length() > 10) shortName = shortName.substring(0, 9) + "…";
            g.text(this.font, shortName, rx + 27, ry + 6, 0xFFFFFFFF);
            g.text(this.font, "x" + offer.count(), rx + 27, ry + 18, 0xFFE0E0E0);
        }

        // Page indicator
        int maxPage = Math.max(0, (offers.size() - 1) / PER_PAGE);
        Component pageText = Component.translatable("gui.backpackmod.shop_page", page + 1, maxPage + 1);
        g.text(this.font, pageText, x + 12, y + PANEL_H - 20, 0xFF404040, false);
    }
}
