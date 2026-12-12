package com.backpackmod.client;

import com.backpackmod.BackpackFilterPayloads;
import com.backpackmod.BackpackMenu;
import com.backpackmod.BackpackUpgrades;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Procedural Minecraft-beveled backpack GUI with live Search Bar, Select-to-Trash mode,
 * and docked side toolbar for Magnet, Magnet Ignore Filter, Auto-Feed, Auto-Refill, Auto-Compact,
 * Sort, Deposit & Pull actions.
 */
public class BackpackScreen extends AbstractContainerScreen<BackpackMenu> {
    private static final int TOOLBAR_W = 28;
    private static final int BTN_W = 22;
    private static final int BTN_H = 16;
    private static final int BTN_GAP = 2;
    private static final int FILTER_PANEL_W = 72;
    private static final int FILTER_PANEL_H = 104;
    private static final int TRASH_BAR_W = 176;
    private static final int TRASH_BAR_H = 24;

    private EditBox searchBox;
    private String searchQuery = "";

    private Button magnetButton;
    private Button filterToggleButton;
    private Button feedButton;
    private Button refillButton;
    private Button compactButton;
    private Button trashToggleButton;

    private boolean lastMagnetState;
    private boolean lastFeedState;
    private boolean lastRefillState;
    private boolean lastCompactState;

    private boolean filterPanelOpen = false;
    private List<String> ignoredIds = new ArrayList<>();
    private final List<Button> filterWidgets = new ArrayList<>();

    private boolean trashMode = false;
    private final Set<Integer> selectedTrashSlots = new HashSet<>();
    private final List<Button> trashBarWidgets = new ArrayList<>();

    public BackpackScreen(BackpackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, BackpackMenu.width(menu.tier()), BackpackMenu.height(menu.tier()));
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = (this.imageWidth - 162) / 2;
        this.inventoryLabelY = 18 + menu.tier().rows * 18 + 3;
    }

    public void updateMagnetFilter(List<String> ids) {
        this.ignoredIds = new ArrayList<>(ids);
        refreshFilterToggleLabel();
        if (this.filterPanelOpen) {
            rebuildFilterPanelWidgets();
        }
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
        this.filterToggleButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
                    this.filterPanelOpen = !this.filterPanelOpen;
                    rebuildFilterPanelWidgets();
                    refreshFilterToggleLabel();
                })
                .bounds(bx, by + step, BTN_W, BTN_H).build());
        this.feedButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_FEED))
                .bounds(bx, by + step * 2, BTN_W, BTN_H).build());
        this.refillButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_REFILL))
                .bounds(bx, by + step * 3, BTN_W, BTN_H).build());
        this.compactButton = addRenderableWidget(Button.builder(Component.empty(), b -> sendButton(BackpackMenu.BTN_TOGGLE_COMPACT))
                .bounds(bx, by + step * 4, BTN_W, BTN_H).build());

        int actionStart = by + step * 5 + 4;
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

        this.trashToggleButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleTrashMode())
                .bounds(bx, actionStart + step * 4, BTN_W, BTN_H)
                .build());

        refreshToggleButtons(true);
        refreshFilterToggleLabel();
        refreshTrashToggleLabel();
        rebuildFilterPanelWidgets();
        rebuildTrashBarWidgets();
        ClientPlayNetworking.send(new BackpackFilterPayloads.FilterActionPayload(
                BackpackFilterPayloads.ACTION_REQUEST_SYNC, ""));
    }

    private void toggleTrashMode() {
        this.trashMode = !this.trashMode;
        this.selectedTrashSlots.clear();
        refreshTrashToggleLabel();
        rebuildTrashBarWidgets();
    }

    private void exitTrashMode() {
        if (!this.trashMode) return;
        this.trashMode = false;
        this.selectedTrashSlots.clear();
        refreshTrashToggleLabel();
        rebuildTrashBarWidgets();
    }

    private void confirmTrashSelected() {
        if (this.selectedTrashSlots.isEmpty()) return;
        ClientPlayNetworking.send(new BackpackFilterPayloads.TrashSlotsPayload(
                new ArrayList<>(this.selectedTrashSlots)));
        exitTrashMode();
    }

    private void refreshTrashToggleLabel() {
        if (this.trashToggleButton == null) return;
        this.trashToggleButton.setMessage(Component.literal("🗑")
                .withStyle(this.trashMode ? ChatFormatting.RED : ChatFormatting.GRAY, ChatFormatting.BOLD));
        this.trashToggleButton.setTooltip(Tooltip.create(Component.translatable(
                this.trashMode ? "gui.backpackmod.trash_mode_on_tip" : "gui.backpackmod.trash_mode_off_tip")));
    }

    private void rebuildTrashBarWidgets() {
        for (Button w : this.trashBarWidgets) {
            removeWidget(w);
        }
        this.trashBarWidgets.clear();
        if (!this.trashMode) return;

        int barX = this.leftPos + (this.imageWidth - TRASH_BAR_W) / 2;
        int barY = this.topPos + this.imageHeight + 3;
        int count = this.selectedTrashSlots.size();

        Button deleteBtn = addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.trash_delete_btn", count)
                                .withStyle(count > 0 ? ChatFormatting.RED : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD),
                        b -> confirmTrashSelected())
                .bounds(barX + 6, barY + 4, 102, 16)
                .build());
        deleteBtn.active = count > 0;
        this.trashBarWidgets.add(deleteBtn);

        Button cancelBtn = addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.shop_cancel_btn").withStyle(ChatFormatting.GRAY),
                        b -> exitTrashMode())
                .bounds(barX + 112, barY + 4, 58, 16)
                .build());
        this.trashBarWidgets.add(cancelBtn);
    }

    private void rebuildFilterPanelWidgets() {
        for (Button w : this.filterWidgets) {
            removeWidget(w);
        }
        this.filterWidgets.clear();
        if (!this.filterPanelOpen) return;

        int fx = this.leftPos - FILTER_PANEL_W - 2;
        int fy = this.topPos + 4;
        int gridX = fx + 9;
        int gridY = fy + 20;

        for (int idx = 0; idx < BackpackUpgrades.MAX_FILTER_ITEMS; idx++) {
            int col = idx % 3;
            int row = idx / 3;
            int sx = gridX + col * 18;
            int sy = gridY + row * 18;
            final int slotIdx = idx;

            String existingId = slotIdx < ignoredIds.size() ? ignoredIds.get(slotIdx) : null;
            Component tip = existingId != null
                    ? Component.translatable("gui.backpackmod.filter_slot_filled_tip", resolveStack(existingId).getHoverName())
                    : Component.translatable("gui.backpackmod.filter_slot_empty_tip");

            Button slotBtn = addRenderableWidget(Button.builder(Component.empty(), b -> handleFilterSlotClick(slotIdx))
                    .bounds(sx, sy, 18, 18)
                    .tooltip(Tooltip.create(tip))
                    .build());
            this.filterWidgets.add(slotBtn);
        }

        Button clearBtn = addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.filter_clear_btn").withStyle(ChatFormatting.RED),
                        b -> ClientPlayNetworking.send(new BackpackFilterPayloads.FilterActionPayload(
                                BackpackFilterPayloads.ACTION_CLEAR, "")))
                .bounds(fx + 8, fy + FILTER_PANEL_H - 22, FILTER_PANEL_W - 16, 15)
                .build());
        this.filterWidgets.add(clearBtn);
    }

    private void handleFilterSlotClick(int slotIdx) {
        ItemStack carried = this.menu.getCarried();
        if (!carried.isEmpty()) {
            String id = BuiltInRegistries.ITEM.getKey(carried.getItem()).toString();
            ClientPlayNetworking.send(new BackpackFilterPayloads.FilterActionPayload(
                    BackpackFilterPayloads.ACTION_ADD, id));
        } else if (slotIdx < ignoredIds.size()) {
            ClientPlayNetworking.send(new BackpackFilterPayloads.FilterActionPayload(
                    BackpackFilterPayloads.ACTION_REMOVE, ignoredIds.get(slotIdx)));
        }
    }

    private void refreshFilterToggleLabel() {
        if (this.filterToggleButton == null) return;
        boolean hasItems = !this.ignoredIds.isEmpty();
        this.filterToggleButton.setMessage(Component.literal("⊘")
                .withStyle(this.filterPanelOpen ? ChatFormatting.GOLD : (hasItems ? ChatFormatting.YELLOW : ChatFormatting.GRAY), ChatFormatting.BOLD));
        this.filterToggleButton.setTooltip(Tooltip.create(Component.translatable(
                "gui.backpackmod.filter_btn_tooltip", this.ignoredIds.size(), BackpackUpgrades.MAX_FILTER_ITEMS)));
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ContainerInput type) {
        if (this.trashMode) {
            if (slot != null && slot.index < this.menu.tier().slots()) {
                if (this.selectedTrashSlots.contains(slot.index)) {
                    this.selectedTrashSlots.remove(slot.index);
                    rebuildTrashBarWidgets();
                } else if (slot.hasItem()) {
                    this.selectedTrashSlots.add(slot.index);
                    rebuildTrashBarWidgets();
                }
            }
            return;
        }
        super.slotClicked(slot, slotId, button, type);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                return true;
            }
            if (this.searchBox.keyPressed(event)) return true;
            return true;
        }
        if (this.trashMode && event.key() == InputConstants.KEY_ESCAPE) {
            exitTrashMode();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshToggleButtons(false);
        if (this.trashMode && !this.selectedTrashSlots.isEmpty()) {
            boolean pruned = this.selectedTrashSlots.removeIf(idx ->
                    idx < 0 || idx >= this.menu.slots.size() || !this.menu.slots.get(idx).hasItem());
            if (pruned) rebuildTrashBarWidgets();
        }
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
        if (slot.index >= this.menu.tier().slots()) return;

        int sx = slot.x;
        int sy = slot.y;

        if (!searchQuery.isEmpty()) {
            ItemStack stack = slot.getItem();
            boolean matches = !stack.isEmpty()
                    && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(searchQuery);
            if (matches) {
                g.fill(sx, sy, sx + 16, sy + 1, 0xFFFFD54F);
                g.fill(sx, sy + 15, sx + 16, sy + 16, 0xFFFFD54F);
                g.fill(sx, sy, sx + 1, sy + 16, 0xFFFFD54F);
                g.fill(sx + 15, sy, sx + 16, sy + 16, 0xFFFFD54F);
            } else {
                g.fill(sx, sy, sx + 16, sy + 16, 0x99000000);
            }
        }

        if (this.trashMode && this.selectedTrashSlots.contains(slot.index)) {
            // Bold crimson overlay + border + crisp corner marker for slots queued to delete
            g.fill(sx, sy, sx + 16, sy + 16, 0x66D32F2F);
            g.fill(sx, sy, sx + 16, sy + 1, 0xFFFF5252);
            g.fill(sx, sy + 15, sx + 16, sy + 16, 0xFFFF5252);
            g.fill(sx, sy, sx + 1, sy + 16, 0xFFFF5252);
            g.fill(sx + 15, sy, sx + 16, sy + 16, 0xFFFF5252);
            g.fill(sx + 11, sy + 1, sx + 15, sy + 5, 0xFFB71C1C);
            g.fill(sx + 12, sy + 2, sx + 14, sy + 4, 0xFFFFFFFF);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;

        drawBevelPanel(g, x, y, w, h);

        int toolbarH = (BTN_H + BTN_GAP) * 10 + 14;
        drawBevelPanel(g, x + w + 1, y + 4, TOOLBAR_W, toolbarH);

        if (this.filterPanelOpen) {
            int fx = x - FILTER_PANEL_W - 2;
            int fy = y + 4;
            drawBevelPanel(g, fx, fy, FILTER_PANEL_W, FILTER_PANEL_H);
            g.text(this.font, Component.translatable("gui.backpackmod.filter_title"), fx + 7, fy + 7, 0xFF2B2B2B, false);
        }

        if (this.trashMode) {
            int barX = x + (w - TRASH_BAR_W) / 2;
            int barY = y + h + 3;
            drawBevelPanel(g, barX, barY, TRASH_BAR_W, TRASH_BAR_H);
            // Red warning border glow around backpack grid area so player clearly knows Trash Mode is ON
            g.fill(x + 4, y + 16, x + w - 4, y + 17, 0xFFD32F2F);
        }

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

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        // Draw ignored item icons ON TOP of filter slot buttons when the filter panel is open
        if (this.filterPanelOpen) {
            int fx = this.leftPos - FILTER_PANEL_W - 2;
            int fy = this.topPos + 4;
            int gridX = fx + 9;
            int gridY = fy + 20;
            for (int idx = 0; idx < BackpackUpgrades.MAX_FILTER_ITEMS; idx++) {
                int col = idx % 3;
                int row = idx / 3;
                int sx = gridX + col * 18;
                int sy = gridY + row * 18;
                if (idx < ignoredIds.size()) {
                    ItemStack st = resolveStack(ignoredIds.get(idx));
                    if (!st.isEmpty()) {
                        g.item(st, sx + 1, sy + 1);
                        // Subtle red corner dot indicating "ignored by magnet"
                        g.fill(sx + 13, sy + 2, sx + 16, sy + 5, 0xFFE53935);
                    }
                }
            }
        }
    }

    private static ItemStack resolveStack(String itemId) {
        try {
            Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId));
            if (item != null && item != Items.AIR) return new ItemStack(item);
        } catch (Exception ignored) {}
        return ItemStack.EMPTY;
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
