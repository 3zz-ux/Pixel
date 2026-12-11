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
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Waystones-style multi-location teleport screen.
 * Allows teleporting to any saved Waystone, saving your current spot with a custom name,
 * renaming, toggling Global/Private visibility, and deleting owned waystones.
 */
public class WaystoneScreen extends Screen {
    private static final int PANEL_W = 320;
    private static final int PANEL_H = 240;
    private static final int PER_PAGE = 4;

    private List<WaystoneEntry> entries;
    private boolean canAdmin;
    private String playerUuid;
    private int page = 0;

    private EditBox nameBox;
    private String nameText = "";

    public WaystoneScreen(List<WaystoneEntry> entries, boolean canAdmin, String playerUuid) {
        super(Component.translatable("gui.backpackmod.waystones_title"));
        this.entries = new ArrayList<>(entries);
        this.canAdmin = canAdmin;
        this.playerUuid = playerUuid;
    }

    public void updateData(List<WaystoneEntry> newEntries, boolean newCanAdmin, String newPlayerUuid) {
        this.entries = new ArrayList<>(newEntries);
        this.canAdmin = newCanAdmin;
        this.playerUuid = newPlayerUuid;
        rebuildWaystoneButtons();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        rebuildWaystoneButtons();
    }

    private void rebuildWaystoneButtons() {
        clearWidgets();
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;

        // Top bar: Name input + Save Here button
        this.nameBox = addRenderableWidget(new EditBox(
                this.font, x + 12, y + 26, 204, 18,
                Component.translatable("gui.backpackmod.waystone_name_hint")));
        this.nameBox.setMaxLength(32);
        this.nameBox.setHint(Component.translatable("gui.backpackmod.waystone_name_hint").withStyle(ChatFormatting.DARK_GRAY));
        this.nameBox.setValue(this.nameText);
        this.nameBox.setResponder(v -> this.nameText = v == null ? "" : v);

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.waystone_add_btn").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        b -> {
                            ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                    WaystonePayloads.ACTION_ADD_HERE, "", this.nameText));
                            this.nameText = "";
                            if (this.nameBox != null) this.nameBox.setValue("");
                        })
                .bounds(x + 220, y + 26, 88, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.waystone_add_tooltip")))
                .build());

        int maxPage = Math.max(0, (entries.size() - 1) / PER_PAGE);
        if (page > maxPage) page = maxPage;
        int start = page * PER_PAGE;
        int end = Math.min(entries.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int row = i - start;
            int ry = y + 54 + row * 38;
            WaystoneEntry entry = entries.get(i);
            boolean owner = entry.canManage(playerUuid, canAdmin);

            // Teleport button
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.waystone_tp_btn").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> {
                                ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_TELEPORT, entry.id(), ""));
                                onClose();
                            })
                    .bounds(x + (owner ? 182 : 244), ry + 7, 56, 18)
                    .build());

            if (owner) {
                // Rename button (uses top input box text)
                addRenderableWidget(Button.builder(Component.literal("✎").withStyle(ChatFormatting.YELLOW), b -> {
                            if (!this.nameText.trim().isEmpty()) {
                                ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_RENAME, entry.id(), this.nameText));
                                this.nameText = "";
                                if (this.nameBox != null) this.nameBox.setValue("");
                            }
                        })
                        .bounds(x + 241, ry + 7, 20, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.waystone_rename_tooltip")))
                        .build());

                // Share / Private toggle
                addRenderableWidget(Button.builder(
                                Component.literal(entry.global() ? "🌐" : "🔒")
                                        .withStyle(entry.global() ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                                b -> ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_TOGGLE_GLOBAL, entry.id(), "")))
                        .bounds(x + 263, ry + 7, 20, 18)
                        .tooltip(Tooltip.create(Component.translatable(
                                entry.global() ? "gui.backpackmod.waystone_global_tip" : "gui.backpackmod.waystone_private_tip")))
                        .build());

                // Delete button
                addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), b ->
                                ClientPlayNetworking.send(new WaystonePayloads.WaystoneActionPayload(
                                        WaystonePayloads.ACTION_DELETE, entry.id(), "")))
                        .bounds(x + 285, ry + 7, 20, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.waystone_delete_tooltip")))
                        .build());
            }
        }

        // Pagination
        Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                    if (page > 0) { page--; rebuildWaystoneButtons(); }
                })
                .bounds(x + PANEL_W - 64, y + PANEL_H - 26, 22, 18).build());
        prev.active = page > 0;

        Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                    if (page < maxPage) { page++; rebuildWaystoneButtons(); }
                })
                .bounds(x + PANEL_W - 36, y + PANEL_H - 26, 22, 18).build());
        next.active = page < maxPage;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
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

        if (entries.isEmpty()) {
            g.text(this.font, Component.translatable("gui.backpackmod.waystone_empty"), x + 18, y + 110, 0xFF505050, false);
        } else {
            int start = page * PER_PAGE;
            int end = Math.min(entries.size(), start + PER_PAGE);
            for (int i = start; i < end; i++) {
                int row = i - start;
                int ry = y + 54 + row * 38;
                WaystoneEntry entry = entries.get(i);

                g.fill(x + 10, ry, x + PANEL_W - 10, ry + 34, 0xFF373737);
                g.fill(x + 11, ry + 1, x + PANEL_W - 11, ry + 33, 0xFF8B8B8B);
                g.fill(x + 14, ry + 7, x + 34, ry + 27, 0xFF505050);

                ItemStack icon = new ItemStack(entry.blockBound() ? ModRegistry.PIXEL_WAYSTONE_ITEM : ModRegistry.PIXEL_RETURN_STONE);
                g.item(icon, x + 16, ry + 9);

                String titleText = entry.name();
                if (titleText.length() > 18) titleText = titleText.substring(0, 17) + "…";
                g.text(this.font, titleText, x + 39, ry + 6, 0xFFFFFFFF);

                int dimColor = dimensionColor(entry.dimension());
                String coords = shortDim(entry.dimension()) + "  " + Math.round(entry.x()) + ", " + Math.round(entry.y()) + ", " + Math.round(entry.z());
                g.text(this.font, coords, x + 39, ry + 19, dimColor);
            }
        }

        int maxPage = Math.max(0, (entries.size() - 1) / PER_PAGE);
        Component footer = Component.translatable("gui.backpackmod.shop_page", page + 1, maxPage + 1);
        g.text(this.font, footer, x + 12, y + PANEL_H - 21, 0xFF404040, false);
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
