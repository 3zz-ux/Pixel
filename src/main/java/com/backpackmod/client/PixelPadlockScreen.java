package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.PadlockPayloads;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Dedicated Pixel Padlock Manager GUI:
 * Opened by Shift+Right-Clicking your locked chest/door (even with an empty hand!) or Right-Clicking with a Padlock.
 * Allows adding/removing trusted friends specifically on THIS lock and unlocking to return the Pixel Padlock item.
 */
public class PixelPadlockScreen extends Screen {
    private static final int PANEL_W = 348;
    private static final int PANEL_H = 246;
    private static final int HEADER_H = 26;
    private static final int PER_PAGE = 4;

    private PadlockPayloads.SyncPadlockPayload data;
    private int trustedPage = 0;
    private int onlinePage = 0;
    private EditBox addNameBox;
    private String nameDraft = "";

    public PixelPadlockScreen(PadlockPayloads.SyncPadlockPayload data) {
        super(Component.translatable("gui.backpackmod.padlock_gui_title"));
        this.data = data;
    }

    public void updateData(PadlockPayloads.SyncPadlockPayload payload) {
        if (payload.closeScreen()) {
            onClose();
            return;
        }
        this.data = payload;
        rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    private int px() { return (this.width - PANEL_W) / 2; }
    private int py() { return (this.height - PANEL_H) / 2; }

    private void send(int act, String arg) {
        ClientPlayNetworking.send(new PadlockPayloads.PadlockActionPayload(act, data.lockKey(), arg == null ? "" : arg));
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        addNameBox = null;
        int x = px();
        int y = py();

        // Close
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16).build());

        // Left: Trusted list remove buttons
        List<PadlockPayloads.PlayerEntry> trusted = data.trusted();
        int tMax = Math.max(0, (trusted.size() - 1) / PER_PAGE);
        trustedPage = Math.min(trustedPage, tMax);
        int tStart = trustedPage * PER_PAGE;
        for (int i = 0; i < PER_PAGE && tStart + i < trusted.size(); i++) {
            var e = trusted.get(tStart + i);
            int rowY = y + 72 + i * 24;
            addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED),
                    b -> send(PadlockPayloads.ACT_REMOVE_TRUST, e.uuid()))
                    .bounds(x + 148, rowY + 1, 18, 18).build());
        }
        if (tMax > 0) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> { trustedPage = Math.max(0, trustedPage - 1); rebuildWidgets(); })
                    .bounds(x + 14, y + 170, 22, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> { trustedPage = Math.min(tMax, trustedPage + 1); rebuildWidgets(); })
                    .bounds(x + 144, y + 170, 22, 16).build());
        }

        // Right: Online players add buttons
        List<PadlockPayloads.PlayerEntry> online = data.onlineAddable();
        int oMax = Math.max(0, (online.size() - 1) / PER_PAGE);
        onlinePage = Math.min(onlinePage, oMax);
        int oStart = onlinePage * PER_PAGE;
        for (int i = 0; i < PER_PAGE && oStart + i < online.size(); i++) {
            var e = online.get(oStart + i);
            int rowY = y + 72 + i * 24;
            addRenderableWidget(Button.builder(Component.literal("+").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    b -> send(PadlockPayloads.ACT_ADD_TRUST, e.uuid()))
                    .bounds(x + PANEL_W - 32, rowY + 1, 18, 18).build());
        }

        // Manual name input + Add button
        addNameBox = new EditBox(this.font, x + 178, y + 170, 108, 18, Component.translatable("gui.backpackmod.padlock_add_hint"));
        addNameBox.setMaxLength(20);
        addNameBox.setValue(nameDraft);
        addNameBox.setResponder(s -> nameDraft = s);
        addRenderableWidget(addNameBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.padlock_add_btn").withStyle(ChatFormatting.GREEN), b -> {
            if (!nameDraft.trim().isEmpty()) {
                send(PadlockPayloads.ACT_ADD_TRUST, nameDraft.trim());
                nameDraft = "";
                if (addNameBox != null) addNameBox.setValue("");
            }
        }).bounds(x + 290, y + 170, 44, 18).build());

        // Bottom: BIG Unlock & Return Padlock button!
        addRenderableWidget(Button.builder(
                Component.translatable("gui.backpackmod.padlock_unlock_btn").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                b -> send(PadlockPayloads.ACT_UNLOCK_REFUND, ""))
                .bounds(x + 14, y + PANEL_H - 34, PANEL_W - 28, 22).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, PixelUiTheme.COL_BACKDROP);
        int x = px();
        int y = py();

        PixelUiTheme.drawWindow(g, x, y, PANEL_W, PANEL_H, HEADER_H);
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(ModRegistry.PIXEL_PADLOCK),
                Component.translatable("gui.backpackmod.padlock_gui_title"), x, y);

        // Subtitle with block coordinates & owner
        g.text(this.font, Component.translatable("gui.backpackmod.padlock_gui_sub", data.ownerName(), data.x(), data.y(), data.z()),
                x + 14, y + 34, PixelUiTheme.COL_TEXT_CYAN, false);

        // Left Column: Trusted Players
        PixelUiTheme.drawCard(g, x + 12, y + 50, 160, 146, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.padlock_trusted_hdr", data.trusted().size()),
                x + 18, y + 56, PixelUiTheme.COL_TEXT_GOLD, true);

        List<PadlockPayloads.PlayerEntry> trusted = data.trusted();
        if (trusted.isEmpty()) {
            g.text(this.font, Component.translatable("gui.backpackmod.padlock_no_trusted"), x + 18, y + 80, PixelUiTheme.COL_TEXT_MUTED, false);
        } else {
            int tStart = trustedPage * PER_PAGE;
            for (int i = 0; i < PER_PAGE && tStart + i < trusted.size(); i++) {
                var e = trusted.get(tStart + i);
                int rowY = y + 72 + i * 24;
                PixelUiTheme.drawCard(g, x + 16, rowY, 152, 20, PixelUiTheme.COL_CARD_ALT, PixelUiTheme.COL_SLOT_BORDER);
                g.text(this.font, e.name(), x + 22, rowY + 6, PixelUiTheme.COL_TEXT_SUCCESS, false);
            }
        }

        // Right Column: Add Online Players
        PixelUiTheme.drawCard(g, x + 176, y + 50, 160, 146, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.padlock_online_hdr"),
                x + 182, y + 56, PixelUiTheme.COL_TEXT_CYAN, true);

        List<PadlockPayloads.PlayerEntry> online = data.onlineAddable();
        if (online.isEmpty()) {
            g.text(this.font, Component.translatable("gui.backpackmod.padlock_no_online"), x + 182, y + 80, PixelUiTheme.COL_TEXT_MUTED, false);
        } else {
            int oStart = onlinePage * PER_PAGE;
            for (int i = 0; i < PER_PAGE && oStart + i < online.size(); i++) {
                var e = online.get(oStart + i);
                int rowY = y + 72 + i * 24;
                PixelUiTheme.drawCard(g, x + 180, rowY, 152, 20, PixelUiTheme.COL_CARD_ALT, PixelUiTheme.COL_SLOT_BORDER);
                g.text(this.font, e.name(), x + 186, rowY + 6, PixelUiTheme.COL_TEXT_PRIMARY, false);
            }
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
