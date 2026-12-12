package com.backpackmod.client;

import com.backpackmod.ClaimManager;
import com.backpackmod.ClaimPayloads;
import com.backpackmod.ModRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pixel Land Claim GUI (Unified Pixel Signature Theme):
 * - Tab 0: Live 9x9 Chunk Terrain Map (Left-Click claim, Right-Click unclaim, merged borders, compass & player yaw)
 * - Tab 1: Trust System (Trusted Friends + Online Players — zero commands needed)
 * - Tab 2: Settings (Custom Land Name, 8-Color Kingdom Palette, PvP / Visitor Doors / Particle Borders)
 * - Tab 3: Permanent Upgrades (No-Entry Shield, Crop Boost, Home Healing, No-Mob Spawn)
 */
public class PixelClaimScreen extends Screen {
    private static final int PANEL_W = 356;
    private static final int PANEL_H = 258;
    private static final int HEADER_H = 26;

    private static final int CELL_SIZE = 18;
    private static final int MAP_PX = ClaimPayloads.MAP_SIZE * CELL_SIZE; // 9 * 18 = 162px
    private static final int TRUST_PER_PAGE = 4;

    private ClaimPayloads.SyncClaimPayload data;
    private final Map<Long, ClaimPayloads.ChunkCell> cellMap = new HashMap<>();

    private int tab = 0; // 0 = Map, 1 = Trust, 2 = Settings, 3 = Upgrades
    private int trustedPage = 0;
    private int onlinePage = 0;

    private EditBox nameBox;
    private String nameDraft = "";

    public PixelClaimScreen(ClaimPayloads.SyncClaimPayload data) {
        super(Component.translatable("gui.backpackmod.claim_title"));
        applyData(data);
        this.nameDraft = data.landName();
    }

    private void applyData(ClaimPayloads.SyncClaimPayload payload) {
        this.data = payload;
        this.cellMap.clear();
        for (ClaimPayloads.ChunkCell c : payload.cells()) {
            this.cellMap.put(packRel(c.relX(), c.relZ()), c);
        }
    }

    public void updateData(ClaimPayloads.SyncClaimPayload payload) {
        boolean nameChangedOnServer = this.data == null || !this.data.landName().equals(payload.landName());
        applyData(payload);
        if (nameChangedOnServer) {
            this.nameDraft = payload.landName();
        }
        rebuildWidgets();
    }

    private static long packRel(int rx, int rz) {
        return (((long) rx) << 32) ^ (rz & 0xFFFFFFFFL);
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

    private int panelX() { return (this.width - PANEL_W) / 2; }
    private int panelY() { return (this.height - PANEL_H) / 2; }
    private int mapX() { return panelX() + 18; }
    private int mapY() { return panelY() + 68; }

    private void sendAction(int action, int argX, int argZ, String text) {
        ClientPlayNetworking.send(new ClaimPayloads.ClaimActionPayload(action, argX, argZ, text == null ? "" : text));
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        this.nameBox = null;

        int x = panelX();
        int y = panelY();

        // Close button + quick Client Performance shortcut button
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16)
                .build());
        addRenderableWidget(Button.builder(Component.literal("⚡").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        b -> {
                            if (this.minecraft != null) {
                                this.minecraft.gui.setScreen(new PixelPerfScreen(this));
                            }
                        })
                .bounds(x + PANEL_W - 42, y + 5, 16, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.perf_open_tip")))
                .build());

        // 4 Top Tabs
        int tabY = y + 31;
        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.claim_tab_map")
                                .withStyle(tab == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 0; rebuildWidgets(); })
                .bounds(x + 10, tabY, 80, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.claim_tab_trust")
                                .withStyle(tab == 1 ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 1; rebuildWidgets(); })
                .bounds(x + 95, tabY, 80, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.claim_tab_settings")
                                .withStyle(tab == 2 ? ChatFormatting.YELLOW : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 2; this.nameDraft = data.landName(); rebuildWidgets(); })
                .bounds(x + 180, tabY, 80, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.claim_tab_upgrades")
                                .withStyle(tab == 3 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> { tab = 3; rebuildWidgets(); })
                .bounds(x + 265, tabY, 81, 18).build());

        switch (tab) {
            case 0 -> buildMapWidgets(x, y);
            case 1 -> buildTrustWidgets(x, y);
            case 2 -> buildSettingsWidgets(x, y);
            case 3 -> buildUpgradesWidgets(x, y);
            default -> {}
        }
    }

    private void buildMapWidgets(int x, int y) {
        int sideX = x + 194;
        int sideW = 152;

        // If player hasn't unlocked claiming yet -> prominent golden Unlock button (5 P)
        if (!data.unlocked()) {
            boolean canAfford = data.coinBalance() >= data.unlockCost();
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.backpackmod.claim_unlock_btn", data.unlockCost())
                                    .withStyle(canAfford ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD),
                            b -> sendAction(ClaimPayloads.ACTION_UNLOCK_LAND, 0, 0, ""))
                    .bounds(sideX + 8, y + 112, sideW - 16, 20)
                    .build());
        }

        // Quick Refresh map button
        addRenderableWidget(Button.builder(
                        Component.literal("↻").withStyle(ChatFormatting.AQUA),
                        b -> sendAction(ClaimPayloads.ACTION_REFRESH, 0, 0, ""))
                .bounds(sideX + sideW - 24, y + 220, 18, 18)
                .build());
    }

    private void buildTrustWidgets(int x, int y) {
        // Left column: Trusted Friends
        List<ClaimPayloads.PlayerEntry> trusted = data.trustedList();
        int maxTPage = Math.max(0, (trusted.size() - 1) / TRUST_PER_PAGE);
        if (trustedPage > maxTPage) trustedPage = maxTPage;
        int tStart = trustedPage * TRUST_PER_PAGE;
        int tEnd = Math.min(trusted.size(), tStart + TRUST_PER_PAGE);

        int colW = 164;
        int leftX = x + 10;
        int rightX = x + 182;
        int listTop = y + 74;

        for (int i = tStart; i < tEnd; i++) {
            int row = i - tStart;
            int ry = listTop + row * 36;
            ClaimPayloads.PlayerEntry entry = trusted.get(i);
            addRenderableWidget(Button.builder(
                            Component.literal("✕").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                            b -> sendAction(ClaimPayloads.ACTION_REMOVE_TRUST, 0, 0, entry.uuid()))
                    .bounds(leftX + colW - 26, ry + 7, 20, 18)
                    .build());
        }

        if (maxTPage > 0) {
            Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                        if (trustedPage > 0) { trustedPage--; rebuildWidgets(); }
                    }).bounds(leftX + 4, y + PANEL_H - 25, 22, 16).build());
            prev.active = trustedPage > 0;
            Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                        if (trustedPage < maxTPage) { trustedPage++; rebuildWidgets(); }
                    }).bounds(leftX + colW - 26, y + PANEL_H - 25, 22, 16).build());
            next.active = trustedPage < maxTPage;
        }

        // Right column: Online Players
        List<ClaimPayloads.PlayerEntry> online = data.onlinePlayers();
        int maxOPage = Math.max(0, (online.size() - 1) / TRUST_PER_PAGE);
        if (onlinePage > maxOPage) onlinePage = maxOPage;
        int oStart = onlinePage * TRUST_PER_PAGE;
        int oEnd = Math.min(online.size(), oStart + TRUST_PER_PAGE);

        for (int i = oStart; i < oEnd; i++) {
            int row = i - oStart;
            int ry = listTop + row * 36;
            ClaimPayloads.PlayerEntry entry = online.get(i);
            if (!entry.trusted()) {
                addRenderableWidget(Button.builder(
                                Component.translatable("gui.backpackmod.claim_trust_add_btn")
                                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                                b -> sendAction(ClaimPayloads.ACTION_ADD_TRUST, 0, 0, entry.uuid()))
                        .bounds(rightX + colW - 58, ry + 7, 52, 18)
                        .build());
            }
        }

        if (maxOPage > 0) {
            Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                        if (onlinePage > 0) { onlinePage--; rebuildWidgets(); }
                    }).bounds(rightX + 4, y + PANEL_H - 25, 22, 16).build());
            prev.active = onlinePage > 0;
            Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                        if (onlinePage < maxOPage) { onlinePage++; rebuildWidgets(); }
                    }).bounds(rightX + colW - 26, y + PANEL_H - 25, 22, 16).build());
            next.active = onlinePage < maxOPage;
        }
    }

    private void buildSettingsWidgets(int x, int y) {
        // Land Name EditBox + Save button
        this.nameBox = addRenderableWidget(new EditBox(
                this.font, x + 20, y + 78, 236, 18,
                Component.translatable("gui.backpackmod.claim_name_label")));
        this.nameBox.setMaxLength(32);
        this.nameBox.setValue(this.nameDraft);
        this.nameBox.setResponder(v -> this.nameDraft = v == null ? "" : v);

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.claim_save_name_btn")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        b -> {
                            String trimmed = this.nameDraft == null ? "" : this.nameDraft.trim();
                            if (!trimmed.isEmpty()) {
                                sendAction(ClaimPayloads.ACTION_SET_NAME, 0, 0, trimmed);
                            }
                        })
                .bounds(x + 264, y + 78, 72, 18)
                .build());

        // 3 Protection & Visual Toggles
        int toggleX = x + 266;
        addRenderableWidget(Button.builder(toggleLabel(data.allowPvp()),
                        b -> sendAction(ClaimPayloads.ACTION_TOGGLE_SETTING, ClaimPayloads.SETTING_PVP, 0, ""))
                .bounds(toggleX, y + 174, 70, 18).build());

        addRenderableWidget(Button.builder(toggleLabel(data.allowVisitorDoors()),
                        b -> sendAction(ClaimPayloads.ACTION_TOGGLE_SETTING, ClaimPayloads.SETTING_VISITOR_DOORS, 0, ""))
                .bounds(toggleX, y + 198, 70, 18).build());

        addRenderableWidget(Button.builder(toggleLabel(data.showBorders()),
                        b -> sendAction(ClaimPayloads.ACTION_TOGGLE_SETTING, ClaimPayloads.SETTING_SHOW_BORDERS, 0, ""))
                .bounds(toggleX, y + 222, 70, 18).build());
    }

    private void buildUpgradesWidgets(int x, int y) {
        int cardTop = y + 72;
        int btnX = x + PANEL_W - 104;

        addUpgradeButton(btnX, cardTop + 10, ClaimPayloads.UPGRADE_NO_ENTRY,
                data.unlockedNoEntry(), data.activeNoEntry(), data.costNoEntry());
        addUpgradeButton(btnX, cardTop + 44 + 10, ClaimPayloads.UPGRADE_CROP_BOOST,
                data.unlockedCropBoost(), data.activeCropBoost(), data.costCropBoost());
        addUpgradeButton(btnX, cardTop + 88 + 10, ClaimPayloads.UPGRADE_HEALING,
                data.unlockedHealing(), data.activeHealing(), data.costHealing());
        addUpgradeButton(btnX, cardTop + 132 + 10, ClaimPayloads.UPGRADE_NO_MOB,
                data.unlockedNoMob(), data.activeNoMob(), data.costNoMob());
    }

    private void addUpgradeButton(int bx, int by, int upgradeId, boolean unlocked, boolean active, int cost) {
        Component label;
        if (!unlocked) {
            boolean affordable = data.coinBalance() >= cost;
            label = Component.translatable("gui.backpackmod.claim_upgrade_buy_btn", cost)
                    .withStyle(affordable ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD);
        } else {
            label = toggleLabel(active);
        }
        addRenderableWidget(Button.builder(label, b -> sendAction(ClaimPayloads.ACTION_UPGRADE, upgradeId, 0, ""))
                .bounds(bx, by, 86, 20)
                .build());
    }

    private static Component toggleLabel(boolean enabled) {
        return Component.translatable(enabled ? "gui.backpackmod.claim_on" : "gui.backpackmod.claim_off")
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (tab == 2 && this.nameBox != null && this.nameBox.isFocused()) {
            int key = event.key();
            if (key == 257 || key == 335) { // Enter saves Land Name
                String trimmed = this.nameDraft == null ? "" : this.nameDraft.trim();
                if (!trimmed.isEmpty()) {
                    sendAction(ClaimPayloads.ACTION_SET_NAME, 0, 0, trimmed);
                }
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x();
        int my = (int) event.y();

        // Tab 0: Direct 9x9 Chunk Map Clicks (Left = Claim, Right = Unclaim)
        if (tab == 0 && (event.button() == 0 || event.button() == 1)) {
            int gx0 = mapX();
            int gy0 = mapY();
            if (mx >= gx0 && mx < gx0 + MAP_PX && my >= gy0 && my < gy0 + MAP_PX) {
                int col = (mx - gx0) / CELL_SIZE;
                int row = (my - gy0) / CELL_SIZE;
                int rx = col - ClaimPayloads.MAP_RADIUS;
                int rz = row - ClaimPayloads.MAP_RADIUS;
                int worldCx = data.centerChunkX() + rx;
                int worldCz = data.centerChunkZ() + rz;

                if (event.button() == 0) {
                    sendAction(ClaimPayloads.ACTION_CLAIM_CHUNK, worldCx, worldCz, "");
                } else {
                    sendAction(ClaimPayloads.ACTION_UNCLAIM_CHUNK, worldCx, worldCz, "");
                }
                return true;
            }
        }

        // Tab 2: Direct Clicks on the 8-Color Kingdom Palette Swatches
        if (tab == 2 && event.button() == 0) {
            int x = panelX();
            int y = panelY();
            int swY = y + 132;
            for (int i = 0; i < ClaimManager.PALETTE_COLORS.length; i++) {
                int swX = x + 22 + i * 39;
                if (mx >= swX && mx < swX + 30 && my >= swY && my < swY + 20) {
                    sendAction(ClaimPayloads.ACTION_SET_COLOR, ClaimManager.PALETTE_COLORS[i], 0, "");
                    return true;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, PixelUiTheme.COL_BACKDROP);

        int x = panelX();
        int y = panelY();

        PixelUiTheme.drawWindow(g, x, y, PANEL_W, PANEL_H, HEADER_H);
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(ModRegistry.PIXEL_LAND_CLAIM), this.title, x, y);
        PixelUiTheme.drawCoinPill(g, this.font, data.coinBalance(), x + PANEL_W - 48, y + 5);

        // Active tab glowing underline
        int tabY = y + 31;
        if (tab == 0) PixelUiTheme.drawActiveTabAccent(g, x + 10, tabY, 80, 18, PixelUiTheme.COL_GOLD);
        else if (tab == 1) PixelUiTheme.drawActiveTabAccent(g, x + 95, tabY, 80, 18, PixelUiTheme.COL_CYAN);
        else if (tab == 2) PixelUiTheme.drawActiveTabAccent(g, x + 180, tabY, 80, 18, PixelUiTheme.COL_GOLD);
        else if (tab == 3) PixelUiTheme.drawActiveTabAccent(g, x + 265, tabY, 81, 18, PixelUiTheme.COL_AMETHYST);

        PixelUiTheme.drawDivider(g, x + 10, y + 53, PANEL_W - 20);

        switch (tab) {
            case 0 -> drawMapTab(g, x, y, mouseX, mouseY);
            case 1 -> drawTrustTab(g, x, y);
            case 2 -> drawSettingsTab(g, x, y, mouseX, mouseY);
            case 3 -> drawUpgradesTab(g, x, y);
            default -> {}
        }
    }

    private void drawMapTab(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        int gx0 = mapX();
        int gy0 = mapY();

        // Compass labels around the 9x9 Chunk Map
        g.centeredText(this.font, "N", gx0 + MAP_PX / 2, gy0 - 11, PixelUiTheme.COL_TEXT_GOLD);
        g.centeredText(this.font, "S", gx0 + MAP_PX / 2, gy0 + MAP_PX + 4, PixelUiTheme.COL_TEXT_MUTED);
        g.text(this.font, "W", gx0 - 11, gy0 + MAP_PX / 2 - 4, PixelUiTheme.COL_TEXT_MUTED, false);
        g.text(this.font, "E", gx0 + MAP_PX + 5, gy0 + MAP_PX / 2 - 4, PixelUiTheme.COL_TEXT_MUTED, false);

        // Map outer frame
        PixelUiTheme.drawCard(g, gx0 - 2, gy0 - 2, MAP_PX + 4, MAP_PX + 4, 0xFF0A0D14, PixelUiTheme.COL_GOLD_DIM);

        ClaimPayloads.ChunkCell hoveredCell = null;

        for (int rz = -ClaimPayloads.MAP_RADIUS; rz <= ClaimPayloads.MAP_RADIUS; rz++) {
            for (int rx = -ClaimPayloads.MAP_RADIUS; rx <= ClaimPayloads.MAP_RADIUS; rx++) {
                int cellX = gx0 + (rx + ClaimPayloads.MAP_RADIUS) * CELL_SIZE;
                int cellY = gy0 + (rz + ClaimPayloads.MAP_RADIUS) * CELL_SIZE;
                ClaimPayloads.ChunkCell cell = cellMap.get(packRel(rx, rz));

                // 1. Subtle dark grid background
                g.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, 0xFF0E131D);

                // 2. 4x4 real terrain mini-pixels (4px each inside 16x16 inner region)
                int[] rgb16 = cell != null ? cell.terrainRgb16() : null;
                for (int pz = 0; pz < 4; pz++) {
                    for (int px = 0; px < 4; px++) {
                        int col = (rgb16 != null && (pz * 4 + px) < rgb16.length)
                                ? (0xFF000000 | (rgb16[pz * 4 + px] & 0xFFFFFF))
                                : 0xFF283445;
                        int x0 = cellX + 1 + px * 4;
                        int y0 = cellY + 1 + pz * 4;
                        g.fill(x0, y0, x0 + 4, y0 + 4, col);
                    }
                }

                // 3. Ownership tint + merged kingdom borders + lock glyph for strangers
                if (cell != null && cell.isClaimed()) {
                    int rgb = cell.colorRgb() & 0xFFFFFF;
                    int tint = 0x70000000 | rgb;
                    int borderCol = 0xFF000000 | rgb;
                    g.fill(cellX + 1, cellY + 1, cellX + CELL_SIZE - 1, cellY + CELL_SIZE - 1, tint);

                    // Merged outer borders: draw solid 2px border only where neighbor chunk has a different owner
                    if (!sameOwner(cell, rx, rz - 1)) g.fill(cellX, cellY, cellX + CELL_SIZE, cellY + 2, borderCol);
                    if (!sameOwner(cell, rx, rz + 1)) g.fill(cellX, cellY + CELL_SIZE - 2, cellX + CELL_SIZE, cellY + CELL_SIZE, borderCol);
                    if (!sameOwner(cell, rx - 1, rz)) g.fill(cellX, cellY, cellX + 2, cellY + CELL_SIZE, borderCol);
                    if (!sameOwner(cell, rx + 1, rz)) g.fill(cellX + CELL_SIZE - 2, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, borderCol);

                    // Crisp pixel padlock on other players' non-trusted chunks
                    boolean isMine = cell.ownerUuid().equals(data.viewerUuid());
                    if (!isMine && !cell.trustedViewer()) {
                        int lx = cellX + 6;
                        int ly = cellY + 6;
                        g.fill(lx + 1, ly - 1, lx + 5, ly + 2, 0xFF0A0D14);
                        g.fill(lx + 2, ly, lx + 4, ly + 2, 0xFFF2C14E);
                        g.fill(lx, ly + 2, lx + 6, ly + 7, 0xFF0A0D14);
                        g.fill(lx + 1, ly + 3, lx + 5, ly + 6, 0xFFEF4444);
                    }
                }

                // 4. Hover outline
                if (mouseX >= cellX && mouseX < cellX + CELL_SIZE && mouseY >= cellY && mouseY < cellY + CELL_SIZE) {
                    hoveredCell = cell;
                    int hl = 0xFFFFFFFF;
                    g.fill(cellX, cellY, cellX + CELL_SIZE, cellY + 1, hl);
                    g.fill(cellX, cellY + CELL_SIZE - 1, cellX + CELL_SIZE, cellY + CELL_SIZE, hl);
                    g.fill(cellX, cellY, cellX + 1, cellY + CELL_SIZE, hl);
                    g.fill(cellX + CELL_SIZE - 1, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, hl);
                }
            }
        }

        // 5. Center Player Reticle & Facing Direction Dot
        int pcx = gx0 + ClaimPayloads.MAP_RADIUS * CELL_SIZE + CELL_SIZE / 2;
        int pcy = gy0 + ClaimPayloads.MAP_RADIUS * CELL_SIZE + CELL_SIZE / 2;
        g.fill(pcx - 3, pcy - 3, pcx + 3, pcy + 3, 0xFF07090E);
        g.fill(pcx - 2, pcy - 2, pcx + 2, pcy + 2, 0xFFFFFFFF);
        double rad = Math.toRadians(data.playerYaw());
        int dirX = (int) Math.round(-Math.sin(rad) * 5.0);
        int dirZ = (int) Math.round(Math.cos(rad) * 5.0);
        g.fill(pcx + dirX - 1, pcy + dirZ - 1, pcx + dirX + 2, pcy + dirZ + 2, PixelUiTheme.COL_CYAN);

        // ==================== Right Side Info Cards ====================
        int sideX = x + 194;
        int sideW = 152;

        // Card 1: Kingdom Status (or Unlock Land CTA)
        int card1H = data.unlocked() ? 66 : 80;
        PixelUiTheme.drawCard(g, sideX, y + 58, sideW, card1H,
                PixelUiTheme.COL_CARD, data.unlocked() ? PixelUiTheme.COL_CARD_BORDER : PixelUiTheme.COL_GOLD);

        // Kingdom color pip + Land Name
        g.fill(sideX + 8, y + 66, sideX + 17, y + 75, 0xFF000000 | (data.colorRgb() & 0xFFFFFF));
        g.text(this.font, truncate(data.landName(), 16), sideX + 22, y + 67, PixelUiTheme.COL_TEXT_PRIMARY, true);

        g.text(this.font,
                Component.translatable("gui.backpackmod.claim_chunks_count", data.ownedChunkCount()),
                sideX + 8, y + 83, PixelUiTheme.COL_TEXT_MUTED, false);

        if (data.unlocked()) {
            g.text(this.font,
                    Component.translatable("gui.backpackmod.claim_free_expansion"),
                    sideX + 8, y + 98, PixelUiTheme.COL_TEXT_SUCCESS, true);
        } else {
            g.text(this.font,
                    Component.translatable("gui.backpackmod.claim_locked_notice", data.unlockCost()),
                    sideX + 8, y + 97, PixelUiTheme.COL_TEXT_GOLD, false);
        }

        // Card 2: Legend
        int card2Y = y + 58 + card1H + 6;
        PixelUiTheme.drawCard(g, sideX, card2Y, sideW, 56, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_legend_title"),
                sideX + 8, card2Y + 6, PixelUiTheme.COL_TEXT_GOLD, false);

        drawLegendRow(g, sideX + 8, card2Y + 19, 0xFF000000 | (data.colorRgb() & 0xFFFFFF),
                Component.translatable("gui.backpackmod.claim_legend_yours"));
        drawLegendRow(g, sideX + 80, card2Y + 19, PixelUiTheme.COL_CYAN,
                Component.translatable("gui.backpackmod.claim_legend_trusted"));
        drawLegendRow(g, sideX + 8, card2Y + 34, PixelUiTheme.COL_CRIMSON,
                Component.translatable("gui.backpackmod.claim_legend_other"));
        drawLegendRow(g, sideX + 80, card2Y + 34, 0xFF475569,
                Component.translatable("gui.backpackmod.claim_legend_free"));

        // Card 3: Controls hint
        int card3Y = y + 206;
        PixelUiTheme.drawCard(g, sideX, card3Y, sideW, 38, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_hint_left"),
                sideX + 8, card3Y + 7, PixelUiTheme.COL_TEXT_SUCCESS, false);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_hint_right"),
                sideX + 8, card3Y + 21, PixelUiTheme.COL_TEXT_DANGER, false);

        // Rich hover tooltip for hovered chunk cell
        if (hoveredCell != null) {
            int wcx = data.centerChunkX() + hoveredCell.relX();
            int wcz = data.centerChunkZ() + hoveredCell.relZ();
            int minBx = wcx << 4;
            int maxBx = minBx + 15;
            int minBz = wcz << 4;
            int maxBz = minBz + 15;

            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.backpackmod.claim_tip_chunk", wcx, wcz)
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            lines.add(Component.literal("X: " + minBx + ".." + maxBx + "  |  Z: " + minBz + ".." + maxBz)
                    .withStyle(ChatFormatting.GRAY));

            if (hoveredCell.isClaimed()) {
                boolean isMine = hoveredCell.ownerUuid().equals(data.viewerUuid());
                if (isMine) {
                    lines.add(Component.translatable("gui.backpackmod.claim_tip_yours", hoveredCell.landName())
                            .withStyle(ChatFormatting.GREEN));
                    lines.add(Component.translatable("gui.backpackmod.claim_tip_unclaim")
                            .withStyle(ChatFormatting.RED));
                } else if (hoveredCell.trustedViewer()) {
                    lines.add(Component.translatable("gui.backpackmod.claim_tip_trusted",
                                    hoveredCell.landName(), hoveredCell.ownerName())
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    lines.add(Component.translatable("gui.backpackmod.claim_tip_other",
                                    hoveredCell.landName(), hoveredCell.ownerName())
                            .withStyle(ChatFormatting.RED));
                }
            } else {
                lines.add(Component.translatable("gui.backpackmod.claim_tip_wilderness")
                        .withStyle(ChatFormatting.DARK_GRAY));
                if (data.unlocked()) {
                    lines.add(Component.translatable("gui.backpackmod.claim_tip_click_claim")
                            .withStyle(ChatFormatting.GREEN));
                } else {
                    lines.add(Component.translatable("gui.backpackmod.claim_tip_need_unlock", data.unlockCost())
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    private boolean sameOwner(ClaimPayloads.ChunkCell cell, int nrx, int nrz) {
        ClaimPayloads.ChunkCell n = cellMap.get(packRel(nrx, nrz));
        return n != null && n.isClaimed() && n.ownerUuid().equals(cell.ownerUuid());
    }

    private void drawLegendRow(GuiGraphicsExtractor g, int lx, int ly, int col, Component label) {
        g.fill(lx, ly + 1, lx + 7, ly + 8, col);
        g.text(this.font, label, lx + 10, ly + 1, PixelUiTheme.COL_TEXT_PRIMARY, false);
    }

    private void drawTrustTab(GuiGraphicsExtractor g, int x, int y) {
        int colW = 164;
        int leftX = x + 10;
        int rightX = x + 182;
        int listTop = y + 74;

        g.text(this.font, Component.translatable("gui.backpackmod.claim_trusted_header", data.trustedList().size()),
                leftX + 2, y + 60, PixelUiTheme.COL_TEXT_SUCCESS, true);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_online_header", data.onlinePlayers().size()),
                rightX + 2, y + 60, PixelUiTheme.COL_TEXT_CYAN, true);

        // Left: Trusted list
        List<ClaimPayloads.PlayerEntry> trusted = data.trustedList();
        if (trusted.isEmpty()) {
            PixelUiTheme.drawCard(g, leftX, listTop, colW, 56, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.centeredText(this.font, Component.translatable("gui.backpackmod.claim_trusted_empty"),
                    leftX + colW / 2, listTop + 23, PixelUiTheme.COL_TEXT_MUTED);
        } else {
            int start = trustedPage * TRUST_PER_PAGE;
            int end = Math.min(trusted.size(), start + TRUST_PER_PAGE);
            for (int i = start; i < end; i++) {
                int row = i - start;
                int ry = listTop + row * 36;
                ClaimPayloads.PlayerEntry e = trusted.get(i);
                PixelUiTheme.drawCard(g, leftX, ry, colW, 32, PixelUiTheme.COL_CARD, PixelUiTheme.COL_EMERALD);
                g.fill(leftX + 1, ry + 1, leftX + 4, ry + 31, PixelUiTheme.COL_EMERALD);
                g.text(this.font, truncate(e.name(), 14), leftX + 10, ry + 12, PixelUiTheme.COL_TEXT_PRIMARY, true);
            }
        }

        // Right: Online Players
        List<ClaimPayloads.PlayerEntry> online = data.onlinePlayers();
        if (online.isEmpty()) {
            PixelUiTheme.drawCard(g, rightX, listTop, colW, 56, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.centeredText(this.font, Component.translatable("gui.backpackmod.claim_online_empty"),
                    rightX + colW / 2, listTop + 23, PixelUiTheme.COL_TEXT_MUTED);
        } else {
            int start = onlinePage * TRUST_PER_PAGE;
            int end = Math.min(online.size(), start + TRUST_PER_PAGE);
            for (int i = start; i < end; i++) {
                int row = i - start;
                int ry = listTop + row * 36;
                ClaimPayloads.PlayerEntry e = online.get(i);
                PixelUiTheme.drawCard(g, rightX, ry, colW, 32, PixelUiTheme.COL_CARD,
                        e.trusted() ? PixelUiTheme.COL_EMERALD : PixelUiTheme.COL_CARD_BORDER);
                g.text(this.font, truncate(e.name(), 12), rightX + 10, ry + 12, PixelUiTheme.COL_TEXT_PRIMARY, true);
                if (e.trusted()) {
                    g.text(this.font, Component.translatable("gui.backpackmod.claim_already_trusted"),
                            rightX + colW - 56, ry + 12, PixelUiTheme.COL_TEXT_SUCCESS, true);
                }
            }
        }
    }

    private void drawSettingsTab(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        // Card 1: Land Name
        PixelUiTheme.drawCard(g, x + 10, y + 60, PANEL_W - 20, 46, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_name_label"),
                x + 20, y + 66, PixelUiTheme.COL_TEXT_GOLD, true);

        // Card 2: Kingdom Color Palette
        PixelUiTheme.drawCard(g, x + 10, y + 112, PANEL_W - 20, 48, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_color_label"),
                x + 20, y + 118, PixelUiTheme.COL_TEXT_GOLD, true);

        int swY = y + 132;
        for (int i = 0; i < ClaimManager.PALETTE_COLORS.length; i++) {
            int col = ClaimManager.PALETTE_COLORS[i];
            int swX = x + 22 + i * 39;
            boolean selected = (data.colorRgb() & 0xFFFFFF) == (col & 0xFFFFFF);
            boolean hovered = mouseX >= swX && mouseX < swX + 30 && mouseY >= swY && mouseY < swY + 20;

            int border = selected ? 0xFFFFFFFF : (hovered ? PixelUiTheme.COL_GOLD : PixelUiTheme.COL_SLOT_BORDER);
            g.fill(swX - 1, swY - 1, swX + 31, swY + 21, border);
            g.fill(swX + 1, swY + 1, swX + 29, swY + 19, 0xFF000000 | col);
            if (selected) {
                g.centeredText(this.font, "✓", swX + 15, swY + 6, 0xFF0A0D14);
            }
        }

        // Card 3: Protection & Visual Toggles
        PixelUiTheme.drawCard(g, x + 10, y + 166, PANEL_W - 20, 82, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_setting_pvp"),
                x + 22, y + 179, PixelUiTheme.COL_TEXT_PRIMARY, true);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_setting_doors"),
                x + 22, y + 203, PixelUiTheme.COL_TEXT_PRIMARY, true);
        g.text(this.font, Component.translatable("gui.backpackmod.claim_setting_borders"),
                x + 22, y + 227, PixelUiTheme.COL_TEXT_PRIMARY, true);
    }

    private void drawUpgradesTab(GuiGraphicsExtractor g, int x, int y) {
        g.centeredText(this.font, Component.translatable("gui.backpackmod.claim_upgrades_subtitle"),
                x + PANEL_W / 2, y + 58, PixelUiTheme.COL_TEXT_CYAN);

        int cardTop = y + 72;
        drawUpgradeCard(g, x + 10, cardTop, PANEL_W - 20, new ItemStack(Items.SHIELD),
                Component.translatable("gui.backpackmod.claim_upg_no_entry_title"),
                Component.translatable("gui.backpackmod.claim_upg_no_entry_desc"),
                data.unlockedNoEntry(), data.activeNoEntry());

        drawUpgradeCard(g, x + 10, cardTop + 44, PANEL_W - 20, new ItemStack(Items.WHEAT),
                Component.translatable("gui.backpackmod.claim_upg_crop_title"),
                Component.translatable("gui.backpackmod.claim_upg_crop_desc"),
                data.unlockedCropBoost(), data.activeCropBoost());

        drawUpgradeCard(g, x + 10, cardTop + 88, PANEL_W - 20, new ItemStack(Items.GOLDEN_APPLE),
                Component.translatable("gui.backpackmod.claim_upg_heal_title"),
                Component.translatable("gui.backpackmod.claim_upg_heal_desc"),
                data.unlockedHealing(), data.activeHealing());

        drawUpgradeCard(g, x + 10, cardTop + 132, PANEL_W - 20, new ItemStack(Items.SOUL_TORCH),
                Component.translatable("gui.backpackmod.claim_upg_nomob_title"),
                Component.translatable("gui.backpackmod.claim_upg_nomob_desc"),
                data.unlockedNoMob(), data.activeNoMob());
    }

    private void drawUpgradeCard(GuiGraphicsExtractor g, int cx, int cy, int cw, ItemStack icon,
                                 Component title, Component desc, boolean unlocked, boolean active) {
        int border = !unlocked
                ? PixelUiTheme.COL_GOLD_DIM
                : (active ? PixelUiTheme.COL_EMERALD : PixelUiTheme.COL_CARD_BORDER);
        int fill = (unlocked && active) ? PixelUiTheme.COL_EMERALD_BG : PixelUiTheme.COL_CARD;

        PixelUiTheme.drawCard(g, cx, cy, cw, 40, fill, border);
        // Left accent stripe
        int stripe = !unlocked ? PixelUiTheme.COL_GOLD : (active ? PixelUiTheme.COL_EMERALD : PixelUiTheme.COL_TEXT_MUTED);
        g.fill(cx + 1, cy + 1, cx + 4, cy + 39, stripe);

        // Icon well
        PixelUiTheme.drawSlot(g, cx + 10, cy + 11);
        g.item(icon, cx + 11, cy + 12);

        g.text(this.font, title, cx + 34, cy + 8, PixelUiTheme.COL_TEXT_PRIMARY, true);
        g.text(this.font, desc, cx + 34, cy + 22, PixelUiTheme.COL_TEXT_MUTED, false);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + "…";
    }
}
