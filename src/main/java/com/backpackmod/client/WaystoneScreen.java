package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.WaystoneEntry;
import com.backpackmod.WaystonePayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Waystones-style multi-location teleport screen with dedicated Name-Before-Save
 * and interactive Rename modes (including Enter/Escape keyboard support).
 */
public class WaystoneScreen extends Screen {
    private static final int PANEL_W = 328;
    private static final int PANEL_H = 248;
    private static final int PER_PAGE = 4;

    private static final int MODAL_W = 248;
    private static final int MODAL_H = 112;

    private enum Mode {
        BROWSE,
        ADD_NEW,
        RENAME,
        PLACE_NAME
    }

    private List<WaystoneEntry> entries;
    private boolean canAdmin;
    private String playerUuid;
    private int page = 0;

    private Mode mode;
    private String renamingId = "";
    private String renamingOldName = "";
    private EditBox nameBox;
    private String nameText = "";
    private Component errorMessage = null;

    public WaystoneScreen(List<WaystoneEntry> entries, boolean canAdmin, String playerUuid, boolean promptNewName, String requiredNameId) {
        super(Component.translatable("gui.backpackmod.waystones_title"));
        this.entries = new ArrayList<>(entries);
        this.canAdmin = canAdmin;
        this.playerUuid = playerUuid;
        if (requiredNameId != null && !requiredNameId.isEmpty()) {
            this.mode = Mode.PLACE_NAME;
            this.renamingId = requiredNameId;
        } else {
            this.mode = promptNewName ? Mode.ADD_NEW : Mode.BROWSE;
        }
    }

    public void updateData(List<WaystoneEntry> newEntries, boolean newCanAdmin, String newPlayerUuid, boolean promptNewName, String requiredNameId) {
        this.entries = new ArrayList<>(newEntries);
        this.canAdmin = newCanAdmin;
        this.playerUuid = newPlayerUuid;
        if (requiredNameId != null && !requiredNameId.isEmpty()) {
            this.mode = Mode.PLACE_NAME;
            this.renamingId = requiredNameId;
            this.renamingOldName = "";
            this.nameText = "";
            this.errorMessage = null;
            rebuildWaystoneButtons();
            return;
        }
        if (promptNewName) {
            enterAddMode();
            return;
        }
        if ((mode == Mode.RENAME || mode == Mode.PLACE_NAME) && entries.stream().noneMatch(e -> e.id().equals(renamingId))) {
            exitInputMode();
        } else {
            rebuildWaystoneButtons();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return this.mode != Mode.PLACE_NAME;
    }

    @Override
    protected void init() {
        super.init();
        rebuildWaystoneButtons();
    }

    private void enterAddMode() {
        this.mode = Mode.ADD_NEW;
        this.renamingId = "";
        this.renamingOldName = "";
        this.nameText = "";
        this.errorMessage = null;
        rebuildWaystoneButtons();
    }

    private void enterRenameMode(WaystoneEntry entry) {
        this.mode = Mode.RENAME;
        this.renamingId = entry.id();
        this.renamingOldName = entry.name();
        this.nameText = entry.name();
        this.errorMessage = null;
        rebuildWaystoneButtons();
    }

    private void exitInputMode() {
        this.mode = Mode.BROWSE;
        this.renamingId = "";
        this.renamingOldName = "";
        this.nameText = "";
        this.errorMessage = null;
        rebuildWaystoneButtons();
    }

    private void cancelPlacement() {
        if (!this.renamingId.isEmpty()) {
            ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                    WaystonePayloads.ACTION_CANCEL_PLACE, this.renamingId, ""));
        }
        onClose();
    }

    private void submitInput() {
        String trimmed = this.nameText == null ? "" : this.nameText.trim();
        if (trimmed.isEmpty()) {
            this.errorMessage = Component.translatable("gui.backpackmod.waystone_name_required");
            if (this.nameBox != null) {
                setFocused(this.nameBox);
                this.nameBox.setFocused(true);
            }
            return;
        }
        if (this.mode == Mode.PLACE_NAME && !this.renamingId.isEmpty()) {
            ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                    WaystonePayloads.ACTION_RENAME, this.renamingId, trimmed));
            onClose();
            return;
        }
        if (this.mode == Mode.ADD_NEW) {
            ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                    WaystonePayloads.ACTION_ADD_HERE, "", trimmed));
            exitInputMode();
        } else if (this.mode == Mode.RENAME && !this.renamingId.isEmpty()) {
            ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                    WaystonePayloads.ACTION_RENAME, this.renamingId, trimmed));
            exitInputMode();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (this.mode == Mode.PLACE_NAME) {
            if (key == 257 || key == 335) { // Enter or Numpad Enter
                submitInput();
                return true;
            }
            if (key == 256) { // Escape reminds player to name or click Cancel & Pick Up
                this.errorMessage = Component.translatable("gui.backpackmod.waystone_place_esc_hint");
                if (this.nameBox != null) {
                    setFocused(this.nameBox);
                    this.nameBox.setFocused(true);
                }
                return true;
            }
            return super.keyPressed(event);
        }
        if (this.mode != Mode.BROWSE) {
            if (key == 257 || key == 335) { // Enter or Numpad Enter
                submitInput();
                return true;
            }
            if (key == 256) { // Escape exits edit/add mode first instead of closing screen
                exitInputMode();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void rebuildWaystoneButtons() {
        clearWidgets();
        this.nameBox = null;

        if (this.mode == Mode.PLACE_NAME) {
            int mx = (this.width - MODAL_W) / 2;
            int my = (this.height - MODAL_H) / 2;

            this.nameBox = addRenderableWidget(new EditBox(
                    this.font, mx + 16, my + 46, MODAL_W - 32, 20,
                    Component.translatable("gui.backpackmod.waystone_name_hint")));
            this.nameBox.setMaxLength(32);
            this.nameBox.setHint(Component.translatable("gui.backpackmod.waystone_name_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
            this.nameBox.setValue(this.nameText);
            this.nameBox.setResponder(v -> {
                this.nameText = v == null ? "" : v;
                this.errorMessage = null;
            });
            setFocused(this.nameBox);
            this.nameBox.setFocused(true);

            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.waystone_place_confirm_btn")
                                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> submitInput())
                    .bounds(mx + 16, my + 82, 108, 20)
                    .build());

            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.waystone_place_cancel_btn")
                                    .withStyle(ChatFormatting.RED),
                            b -> cancelPlacement())
                    .bounds(mx + MODAL_W - 118, my + 82, 102, 20)
                    .build());
            return;
        }

        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        if (this.mode == Mode.BROWSE) {
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.waystone_add_btn")
                                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            b -> enterAddMode())
                    .bounds(x + PANEL_W - 116, y + 26, 104, 18)
                    .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.waystone_add_tooltip")))
                    .build());
        } else {
            // Dedicated Name-Before-Save or Rename input bar
            this.nameBox = addRenderableWidget(new EditBox(
                    this.font, x + 12, y + 36, 178, 18,
                    Component.translatable("gui.backpackmod.waystone_name_hint")));
            this.nameBox.setMaxLength(32);
            this.nameBox.setHint(Component.translatable("gui.backpackmod.waystone_name_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
            this.nameBox.setValue(this.nameText);
            this.nameBox.setResponder(v -> {
                this.nameText = v == null ? "" : v;
                this.errorMessage = null;
            });
            setFocused(this.nameBox);
            this.nameBox.setFocused(true);

            Component confirmLabel = Component.translatable(
                    this.mode == Mode.RENAME
                            ? "gui.backpackmod.waystone_confirm_rename_btn"
                            : "gui.backpackmod.waystone_confirm_save_btn"
            ).withStyle(this.mode == Mode.RENAME ? ChatFormatting.YELLOW : ChatFormatting.GREEN, ChatFormatting.BOLD);

            addRenderableWidget(Button.builder(confirmLabel, b -> submitInput())
                    .bounds(x + 194, y + 36, 66, 18)
                    .build());

            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.shop_cancel_btn").withStyle(ChatFormatting.GRAY),
                            b -> exitInputMode())
                    .bounds(x + 264, y + 36, 52, 18)
                    .build());
        }

        int listTop = (this.mode == Mode.BROWSE) ? (y + 54) : (y + 68);
        int maxPage = Math.max(0, (entries.size() - 1) / PER_PAGE);
        if (page > maxPage) page = maxPage;
        int start = page * PER_PAGE;
        int end = Math.min(entries.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int row = i - start;
            int ry = listTop + row * 37;
            WaystoneEntry entry = entries.get(i);
            boolean owner = entry.canManage(playerUuid, canAdmin);

            // Teleport button
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.waystone_tp_btn")
                                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> {
                                ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_TELEPORT, entry.id(), ""));
                                onClose();
                            })
                    .bounds(x + (owner ? 188 : 252), ry + 7, 56, 18)
                    .build());

            if (owner) {
                boolean isTarget = (this.mode == Mode.RENAME && entry.id().equals(this.renamingId));
                // Interactive Rename button — opens Rename Mode pre-filled with this Waystone's current name!
                addRenderableWidget(Button.builder(
                                Component.literal("✎").withStyle(isTarget ? ChatFormatting.GOLD : ChatFormatting.YELLOW, ChatFormatting.BOLD),
                                b -> enterRenameMode(entry))
                        .bounds(x + 247, ry + 7, 20, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.waystone_rename_tooltip")))
                        .build());

                // Share / Private toggle
                addRenderableWidget(Button.builder(
                                Component.literal(entry.global() ? "🌐" : "🔒")
                                        .withStyle(entry.global() ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                                b -> ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_TOGGLE_GLOBAL, entry.id(), "")))
                        .bounds(x + 269, ry + 7, 20, 18)
                        .tooltip(Tooltip.create(Component.translatable(
                                entry.global() ? "gui.backpackmod.waystone_global_tip" : "gui.backpackmod.waystone_private_tip")))
                        .build());

                // Delete button
                addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), b ->
                                ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_DELETE, entry.id(), "")))
                        .bounds(x + 291, ry + 7, 20, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.waystone_delete_tooltip")))
                        .build());
            }
        }

        // Pagination
        Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                    if (page > 0) { page--; rebuildWaystoneButtons(); }
                })
                .bounds(x + PANEL_W - 64, y + PANEL_H - 25, 22, 18).build());
        prev.active = page > 0;

        Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                    if (page < maxPage) { page++; rebuildWaystoneButtons(); }
                })
                .bounds(x + PANEL_W - 36, y + PANEL_H - 25, 22, 18).build());
        next.active = page < maxPage;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (this.mode == Mode.PLACE_NAME) {
            int mx = (this.width - MODAL_W) / 2;
            int my = (this.height - MODAL_H) / 2;

            // Dim backdrop + crisp beveled naming modal
            g.fill(0, 0, this.width, this.height, 0x88000000);
            g.fill(mx, my, mx + MODAL_W, my + MODAL_H, 0xFF000000);
            g.fill(mx + 1, my + 1, mx + MODAL_W - 1, my + MODAL_H - 1, 0xFFC6C6C6);
            g.fill(mx + 1, my + 1, mx + MODAL_W - 2, my + 3, 0xFFFFFFFF);
            g.fill(mx + 1, my + 1, mx + 3, my + MODAL_H - 2, 0xFFFFFFFF);
            g.fill(mx + 2, my + MODAL_H - 3, mx + MODAL_W - 1, my + MODAL_H - 1, 0xFF555555);
            g.fill(mx + MODAL_W - 3, my + 2, mx + MODAL_W - 1, my + MODAL_H - 1, 0xFF555555);

            // Header bar with amethyst accent
            g.fill(mx + 6, my + 6, mx + MODAL_W - 6, my + 26, 0xFF2B2440);
            g.item(new ItemStack(ModRegistry.PIXEL_WAYSTONE_ITEM), mx + 10, my + 8);
            g.text(this.font, Component.translatable("gui.backpackmod.waystone_place_title"), mx + 30, my + 12, 0xFFE6C8FF);

            g.text(this.font, Component.translatable("gui.backpackmod.waystone_place_prompt"), mx + 16, my + 33, 0xFF2B2B2B, false);
            if (this.errorMessage != null) {
                g.text(this.font, this.errorMessage, mx + 16, my + 70, 0xFFC62828, false);
            }
            return;
        }

        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        // Outer beveled panel
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xFF000000);
        g.fill(x + 1, y + 1, x + PANEL_W - 1, y + PANEL_H - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + PANEL_W - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + PANEL_H - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + PANEL_H - 3, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF555555);
        g.fill(x + PANEL_W - 3, y + 2, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF555555);

        // Header icon & title
        g.item(new ItemStack(ModRegistry.PIXEL_WAYSTONE_ITEM), x + 10, y + 5);
        g.text(this.font, this.title, x + 30, y + 9, 0xFF2B2B2B, false);

        if (this.mode == Mode.BROWSE) {
            g.text(this.font, Component.translatable("gui.backpackmod.waystone_browse_hint"),
                    x + 12, y + 31, 0xFF4A4A4A, false);
        } else {
            // Highlighted naming banner
            int bannerBorder = (this.mode == Mode.RENAME) ? 0xFFD4A017 : 0xFF2E9AFE;
            g.fill(x + 9, y + 22, x + PANEL_W - 9, y + 63, bannerBorder);
            g.fill(x + 10, y + 23, x + PANEL_W - 10, y + 62, 0xFF3A3A3A);

            Component prompt = (this.mode == Mode.RENAME)
                    ? Component.translatable("gui.backpackmod.waystone_rename_prompt", truncate(renamingOldName, 18))
                    : Component.translatable("gui.backpackmod.waystone_add_prompt");
            g.text(this.font, prompt, x + 14, y + 25, 0xFFFFE082, false);

            if (this.errorMessage != null) {
                g.text(this.font, this.errorMessage, x + 14, y + 55, 0xFFFF6B6B, false);
            }
        }

        int listTop = (this.mode == Mode.BROWSE) ? (y + 54) : (y + 68);
        if (entries.isEmpty()) {
            g.text(this.font, Component.translatable("gui.backpackmod.waystone_empty"), x + 18, listTop + 44, 0xFF505050, false);
        } else {
            int start = page * PER_PAGE;
            int end = Math.min(entries.size(), start + PER_PAGE);
            for (int i = start; i < end; i++) {
                int row = i - start;
                int ry = listTop + row * 37;
                WaystoneEntry entry = entries.get(i);
                boolean isTarget = (this.mode == Mode.RENAME && entry.id().equals(this.renamingId));

                g.fill(x + 10, ry, x + PANEL_W - 10, ry + 33, isTarget ? 0xFFFFD54F : 0xFF373737);
                g.fill(x + 11, ry + 1, x + PANEL_W - 11, ry + 32, isTarget ? 0xFF6B6348 : 0xFF8B8B8B);
                g.fill(x + 14, ry + 6, x + 34, ry + 26, 0xFF505050);

                ItemStack icon = new ItemStack(entry.blockBound() ? ModRegistry.PIXEL_WAYSTONE_ITEM : ModRegistry.PIXEL_RETURN_STONE);
                g.item(icon, x + 16, ry + 8);

                String titleText = truncate(entry.name(), 18);
                g.text(this.font, titleText, x + 39, ry + 6, 0xFFFFFFFF);

                int dimColor = dimensionColor(entry.dimension());
                String coords = shortDim(entry.dimension()) + "  " + Math.round(entry.x()) + ", " + Math.round(entry.y()) + ", " + Math.round(entry.z());
                g.text(this.font, coords, x + 39, ry + 18, dimColor);
            }
        }

        int maxPage = Math.max(0, (entries.size() - 1) / PER_PAGE);
        Component footer = Component.translatable("gui.backpackmod.shop_page", page + 1, maxPage + 1);
        g.text(this.font, footer, x + 12, y + PANEL_H - 20, 0xFF404040, false);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + "…";
    }

    private static String shortDim(String dim) {
        if (dim == null) return "Overworld";
        if (dim.endsWith("overworld")) return "Overworld";
        if (dim.endsWith("the_nether")) return "Nether";
        if (dim.endsWith("the_end")) return "The End";
        int idx = dim.indexOf(':');
        return idx >= 0 ? dim.substring(idx + 1) : dim;
    }

    private static int dimensionColor(String dim) {
        if (dim == null) return 0xFFA5D6A7;
        if (dim.endsWith("the_nether")) return 0xFFFF8A80;
        if (dim.endsWith("the_end")) return 0xFFCE93D8;
        return 0xFFA5D6A7;
    }
}
