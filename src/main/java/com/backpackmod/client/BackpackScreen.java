package com.backpackmod.client;

import com.backpackmod.BackpackMenu;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Procedural Minecraft-beveled backpack GUI with live Search Bar and docked side toolbar for
 * Magnet, Auto-Feed, Auto-Refill, Auto-Compact, Sort, Deposit Matching, Deposit All, and Pull All.
 */
public class BackpackScreen extends AbstractContainerScreen<BackpackMenu> {
    private static final int TOOLBAR_W = 28;
    private static final int BTN_W = 22;
    private static final int BTN_H = 16;
    private static final int BTN_GAP = 2;

    private EditBox searchBox;
    private String searchQuery = "";

    private Button magnetButton;
    private Button feedButton;
    private Button refillButton;
    private Button compactButton;

    private boolean lastMagnetState;
    private boolean lastFeedState;
    private boolean lastRefillState;
    private boolean lastCompactState;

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

        // Compact live search box neatly aligned in top-right header
        int searchW = Math.min(92, Math.max(66, this.imageWidth - 102));
        this.searchBox = addRenderableWidget(new EditBox(
                this.font,
                this.leftPos + this.imageWidth - searchW - 7,
                this.topPos + 4,
                searchW,
                12,
                Component.translatable("gui.backpackmod.search_hint")
        ));
        this.searchBox.setMaxLength(40);
        this.searchBox.setHint(Component.translatable("gui.backpackmod.search_hint").withStyle(ChatFormatting.DARK_GRAY));
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(v -> this.searchQuery = v == null ? "" : v.trim().toLowerCase(Locale.ROOT));

        int bx = this.leftPos + this.imageWidth + 4;
        int by = this.topPos + 8;
        int step = BTN_H + BTN_GAP;

        this.magnetButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_MAGNET))
                .bounds(bx, by, BTN_W, BTN_H).build());
        this.feedButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_FEED))
                .bounds(bx, by + step, BTN_W, BTN_H).build());
        this.refillButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_REFILL))
                .bounds(bx, by + step * 2, BTN_W, BTN_H).build());
        this.compactButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_COMPACT))
                .bounds(bx, by + step * 3, BTN_W, BTN_H).build());

        int actionStart = by + step * 4 + 4;
        addRenderableWidget(Button.builder(Component.literal("⇅"), b -> sendButton(BackpackMenu.BTN_SORT))
                .bounds(bx, actionStart, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.sort_tooltip")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("↓"), b -> sendButton(BackpackMenu.BTN_DEPOSIT_MATCHING))
                .bounds(bx, actionStart + step, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.deposit_matching_tooltip")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("⇓"), b -> sendButton(BackpackMenu.BTN_DEPOSIT_ALL))
                .bounds(bx, actionStart + step * 2, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.deposit_all_tooltip")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("⇑"), b -> sendButton(BackpackMenu.BTN_PULL_ALL))
                .bounds(bx, actionStart + step * 3, BTN_W, BTN_H)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.pull_all_tooltip")))
                .build());

        refreshToggleButtons(true);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                return true;
            }
            if (this.searchBox.keyPressed(event)) return true;
            return true; // prevent 'E' or 'B' from closing the backpack while typing
        }
        return super.keyPressed(event);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshToggleButtons(false);
    }

    private void refreshToggleButtons(boolean force) {
        boolean magnet = this.menu.isMagnetEnabled();
        boolean feed = this.menu.isAutoFeedEnabled();
        boolean refill = this.menu.isAutoRefillEnabled();
        boolean compact = this.menu.isAutoCompactEnabled();

        if (!force && magnet == lastMagnetState && feed == lastFeedState
                && refill == lastRefillState && compact == lastCompactState) return;
        this.lastMagnetState = magnet;
        this.lastFeedState = feed;
        this.lastRefillState = refill;
        this.lastCompactState = compact;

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
        if (this.refillButton != null) {
            this.refillButton.setMessage(Component.literal("R")
                    .withStyle(refill ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD));
            this.refillButton.setTooltip(Tooltip.create(Component.translatable(
                    refill ? "gui.backpackmod.refill_on" : "gui.backpackmod.refill_off")));
        }
        if (this.compactButton != null) {
            this.compactButton.setMessage(Component.literal("C")
                    .withStyle(compact ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD));
            this.compactButton.setTooltip(Tooltip.create(Component.translatable(
                    compact ? "gui.backpackmod.compact_on" : "gui.backpackmod.compact_off")));
        }
    }

    private void sendButton(int buttonId) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);
        if (searchQuery.isEmpty() || slot.index >= this.menu.tier().slots()) return;

        ItemStack stack = slot.getItem();
        boolean matches = !stack.isEmpty()
                && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(searchQuery);
        int sx = slot.x;
        int sy = slot.y;
        if (matches) {
            // Subtle gold highlight border around matching items
            g.fill(sx, sy, sx + 16, sy + 1, 0xFFFFD54F);
            g.fill(sx, sy + 15, sx + 16, sy + 16, 0xFFFFD54F);
            g.fill(sx, sy, sx + 1, sy + 16, 0xFFFFD54F);
            g.fill(sx + 15, sy, sx + 16, sy + 16, 0xFFFFD54F);
        } else {
            // Dim non-matching backpack slots
            g.fill(sx, sy, sx + 16, sy + 16, 0x99000000);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;

        drawBevelPanel(g, x, y, w, h);

        int toolbarH = (BTN_H + BTN_GAP) * 8 + 14;
        drawBevelPanel(g, x + w + 1, y + 4, TOOLBAR_W, toolbarH);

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
        g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, 0xFF555555);
    }
}
