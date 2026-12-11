package com.backpackmod.client;

import com.backpackmod.BackpackMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Procedural Minecraft-beveled backpack GUI with a docked side toolbar for
 * Magnet, Auto-Feed, Sort, Deposit Matching, Deposit All, and Pull All.
 */
public class BackpackScreen extends AbstractContainerScreen<BackpackMenu> {
    private static final int TOOLBAR_W = 28;
    private static final int BTN_W = 22;
    private static final int BTN_H = 18;
    private static final int BTN_GAP = 3;

    private Button magnetButton;
    private Button feedButton;
    private boolean lastMagnetState;
    private boolean lastFeedState;

    public BackpackScreen(BackpackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, BackpackMenu.width(menu.tier()), BackpackMenu.height(menu.tier()));
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = (this.imageWidth - 162) / 2;
        this.inventoryLabelY = 18 + menu.tier().rows * 18 + 3;
    }

    @Override
    protected void init() {
        super.init();
        int bx = this.leftPos + this.imageWidth + 4;
        int by = this.topPos + 10;
        int step = BTN_H + BTN_GAP;

        this.magnetButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_MAGNET))
                .bounds(bx, by, BTN_W, BTN_H).build());
        this.feedButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_FEED))
                .bounds(bx, by + step, BTN_W, BTN_H).build());

        addRenderableWidget(Button.builder(Component.literal("⇅"), b -> sendButton(BackpackMenu.BTN_SORT))
                .bounds(bx, by + step * 2 + 4, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.sort_tooltip")))
                .build());

        addRenderableWidget(Button.builder(Component.literal("↓"), b -> sendButton(BackpackMenu.BTN_DEPOSIT_MATCHING))
                .bounds(bx, by + step * 3 + 4, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.deposit_matching_tooltip")))
                .build());

        addRenderableWidget(Button.builder(Component.literal("⇓"), b -> sendButton(BackpackMenu.BTN_DEPOSIT_ALL))
                .bounds(bx, by + step * 4 + 4, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.deposit_all_tooltip")))
                .build());

        addRenderableWidget(Button.builder(Component.literal("⇑"), b -> sendButton(BackpackMenu.BTN_PULL_ALL))
                .bounds(bx, by + step * 5 + 4, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.pull_all_tooltip")))
                .build());

        refreshToggleButtons(true);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshToggleButtons(false);
    }

    private void refreshToggleButtons(boolean force) {
        boolean magnet = this.menu.isMagnetEnabled();
        boolean feed = this.menu.isAutoFeedEnabled();
        if (!force && magnet == lastMagnetState && feed == lastFeedState) return;
        this.lastMagnetState = magnet;
        this.lastFeedState = feed;

        if (this.magnetButton != null) {
            this.magnetButton.setMessage(Component.literal("M")
                    .withStyle(magnet ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD));
            this.magnetButton.setTooltip(Tooltip.create(Component.translatable(
                    magnet ? "gui.backpackmod.magnet_on" : "gui.backpackmod.magnet_off")));
        }
        if (this.feedButton != null) {
            this.feedButton.setMessage(Component.literal("F")
                    .withStyle(feed ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD));
            this.feedButton.setTooltip(Tooltip.create(Component.translatable(
                    feed ? "gui.backpackmod.feed_on" : "gui.backpackmod.feed_off")));
        }
    }

    private void sendButton(int buttonId) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;

        // Main backpack panel with authentic Minecraft 3D bevel frame
        drawBevelPanel(g, x, y, w, h);

        // Docked right-side toolbar backing panel
        int toolbarH = (BTN_H + BTN_GAP) * 6 + 13;
        drawBevelPanel(g, x + w + 1, y + 4, TOOLBAR_W, toolbarH);

        // Recessed 18x18 slots with classic dark top-left & white bottom-right bevel
        for (Slot s : menu.slots) {
            int sx = x + s.x - 1;
            int sy = y + s.y - 1;
            g.fill(sx, sy, sx + 18, sy + 1, 0xFF373737);
            g.fill(sx, sy, sx + 1, sy + 18, 0xFF373737);
            g.fill(sx + 1, sy + 17, sx + 18, sy + 18, 0xFFFFFFFF);
            g.fill(sx + 17, sy + 1, sx + 18, sy + 18, 0xFFFFFFFF);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF8B8B8B);
        }
    }

    private static void drawBevelPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
        // Top & left bright bevel
        g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
        // Bottom & right shadow bevel
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, 0xFF555555);
    }
}
