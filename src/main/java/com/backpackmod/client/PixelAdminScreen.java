package com.backpackmod.client;

import com.backpackmod.ModConfig;
import com.backpackmod.ModRegistry;
import com.backpackmod.PixelAdminPayloads;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Creative-Only Pixel Admin Panel (Press O in Creative mode):
 * - Tab 0: Gameplay & World Settings (interactive toggles, smart steppers & direct typed numeric inputs!)
 * - Tab 1: Land Claim Pricing (unlock & upgrade costs with direct typed inputs)
 * - Tab 2: Shop & Server Admin Tools (Shop Editor, Merchant NPC, Reset Shop, Clear Market, Reload Config)
 */
public class PixelAdminScreen extends Screen {
    private static final int PANEL_W = 396;
    private static final int PANEL_H = 272;
    private static final int HEADER_H = 26;
    private static final int ROWS_PER_PAGE = 6;

    private static final double[] FURNACE_PRESETS = {
            0.001, 0.01, 0.05, 0.1, 0.25, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 40.0, 100.0, 200.0
    };

    private PixelAdminPayloads.SyncAdminPayload data;
    private int tab = 0; // 0 = Gameplay Config, 1 = Claim Pricing, 2 = Admin Tools
    private int configPage = 0;
    private final Map<String, EditBox> numberInputs = new LinkedHashMap<>();

    public PixelAdminScreen(PixelAdminPayloads.SyncAdminPayload data) {
        super(Component.translatable("gui.backpackmod.admin_title"));
        this.data = data;
    }

    public void updateData(PixelAdminPayloads.SyncAdminPayload payload) {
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

    private void send(int act, String k, String v) {
        ClientPlayNetworking.send(new PixelAdminPayloads.AdminActionPayload(act, k, v));
    }

    private List<PixelAdminPayloads.ConfigEntry> gameplayEntries() {
        List<PixelAdminPayloads.ConfigEntry> out = new ArrayList<>();
        for (var e : data.entries()) {
            if (!e.key().startsWith("claim")) out.add(e);
        }
        return out;
    }

    private List<PixelAdminPayloads.ConfigEntry> claimEntries() {
        List<PixelAdminPayloads.ConfigEntry> out = new ArrayList<>();
        for (var e : data.entries()) {
            if (e.key().startsWith("claim")) out.add(e);
        }
        return out;
    }

    private static boolean isDecimalKey(String key) {
        return "furnaceCookTicks".equals(key);
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        numberInputs.clear();
        int x = px();
        int y = py();

        // Close button
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16).build());

        // 3 Top Tabs
        int tabY = y + 31;
        String[] tabKeys = {
                "gui.backpackmod.admin_tab_config",
                "gui.backpackmod.admin_tab_claims",
                "gui.backpackmod.admin_tab_tools"
        };
        int tabW = 122;
        for (int i = 0; i < 3; i++) {
            final int ti = i;
            addRenderableWidget(Button.builder(
                    Component.translatable(tabKeys[i]).withStyle(tab == ti ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY),
                    b -> { this.tab = ti; rebuildWidgets(); })
                    .bounds(x + 10 + i * (tabW + 5), tabY, tabW, 18).build());
        }

        if (tab == 0) {
            buildConfigRows(x, y, gameplayEntries(), true);
        } else if (tab == 1) {
            buildConfigRows(x, y, claimEntries(), false);
        } else {
            buildToolsTab(x, y);
        }
    }

    private void buildConfigRows(int x, int y, List<PixelAdminPayloads.ConfigEntry> list, boolean paginated) {
        int maxPage = paginated ? Math.max(0, (list.size() - 1) / ROWS_PER_PAGE) : 0;
        configPage = Math.min(configPage, maxPage);
        int start = paginated ? configPage * ROWS_PER_PAGE : 0;
        int end = paginated ? Math.min(list.size(), start + ROWS_PER_PAGE) : list.size();

        for (int idx = start; idx < end; idx++) {
            var e = list.get(idx);
            int row = idx - start;
            int rowY = y + 60 + row * 30;

            if (e.isBool()) {
                boolean cur = Boolean.parseBoolean(e.value());
                Component lbl = Component.translatable(cur ? "gui.backpackmod.claim_on" : "gui.backpackmod.claim_off")
                        .withStyle(cur ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD);
                addRenderableWidget(Button.builder(lbl,
                        b -> send(PixelAdminPayloads.ACT_SET_CONFIG, e.key(), String.valueOf(!cur)))
                        .bounds(x + PANEL_W - 96, rowY + 2, 80, 18).build());
            } else {
                final boolean decimal = isDecimalKey(e.key());

                // [-] Step down button
                addRenderableWidget(Button.builder(Component.literal("-").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        b -> {
                            String nextVal = decimal
                                    ? ModConfig.formatNumber(stepFurnace(parseDoubleSafe(e.value(), 1.0), -1))
                                    : String.valueOf(Math.max(0, parseIntSafe(e.value(), 0) - stepForKey(e.key())));
                            send(PixelAdminPayloads.ACT_SET_CONFIG, e.key(), nextVal);
                        })
                        .bounds(x + PANEL_W - 156, rowY + 2, 24, 18).build());

                // Direct Editable Number Box (type any custom value freely!)
                EditBox box = new EditBox(this.font, x + PANEL_W - 129, rowY + 2, 58, 18,
                        Component.translatable("gui.backpackmod.cfg_" + e.key()));
                box.setMaxLength(10);
                box.setValue(e.value());
                box.setTextColor(0xFFFFD54F);
                box.setResponder(s -> {
                    StringBuilder cleaned = new StringBuilder(s.length());
                    boolean seenDot = false;
                    for (int i = 0; i < s.length(); i++) {
                        char ch = s.charAt(i);
                        if (ch >= '0' && ch <= '9') {
                            cleaned.append(ch);
                        } else if (decimal && (ch == '.' || ch == ',') && !seenDot) {
                            seenDot = true;
                            cleaned.append('.');
                        }
                    }
                    String sanitized = cleaned.toString();
                    if (!sanitized.equals(s)) {
                        box.setValue(sanitized);
                    }
                });
                if (decimal) {
                    box.setTooltip(Tooltip.create(Component.translatable("gui.backpackmod.cfg_furnace_decimal_tip")));
                }
                addRenderableWidget(box);
                numberInputs.put(e.key(), box);

                // [✓] Apply typed value button
                addRenderableWidget(Button.builder(Component.literal("✓").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        b -> submitInput(e.key(), box))
                        .bounds(x + PANEL_W - 68, rowY + 2, 22, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.admin_apply_tip")))
                        .build());

                // [+] Step up button
                addRenderableWidget(Button.builder(Component.literal("+").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        b -> {
                            String nextVal = decimal
                                    ? ModConfig.formatNumber(stepFurnace(parseDoubleSafe(e.value(), 1.0), +1))
                                    : String.valueOf(parseIntSafe(e.value(), 0) + stepForKey(e.key()));
                            send(PixelAdminPayloads.ACT_SET_CONFIG, e.key(), nextVal);
                        })
                        .bounds(x + PANEL_W - 43, rowY + 2, 24, 18).build());
            }
        }

        if (paginated && maxPage > 0) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> { configPage = Math.max(0, configPage - 1); rebuildWidgets(); })
                    .bounds(x + 14, y + PANEL_H - 26, 28, 18).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> { configPage = Math.min(maxPage, configPage + 1); rebuildWidgets(); })
                    .bounds(x + PANEL_W - 42, y + PANEL_H - 26, 28, 18).build());
        }
    }

    private void submitInput(String key, EditBox box) {
        if (box == null) return;
        String raw = box.getValue().trim().replace(',', '.');
        if (raw.isEmpty() || ".".equals(raw)) return;
        send(PixelAdminPayloads.ACT_SET_CONFIG, key, raw);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == 257 || keyCode == 335) { // Enter / Numpad Enter applies focused numeric box!
            for (Map.Entry<String, EditBox> entry : numberInputs.entrySet()) {
                if (entry.getValue().isFocused()) {
                    submitInput(entry.getKey(), entry.getValue());
                    return true;
                }
            }
        }
        return super.keyPressed(event);
    }

    private void buildToolsTab(int x, int y) {
        int col1 = x + 14;
        int col2 = x + 202;
        int bw = 180;

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.admin_tool_shop_edit").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                b -> send(PixelAdminPayloads.ACT_OPEN_SHOP_EDITOR, "", ""))
                .bounds(col1, y + 66, bw, 24).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.admin_tool_give_editor").withStyle(ChatFormatting.LIGHT_PURPLE),
                b -> send(PixelAdminPayloads.ACT_GIVE_SHOP_TOOL, "", ""))
                .bounds(col2, y + 66, bw, 24).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.admin_tool_spawn_npc").withStyle(ChatFormatting.GREEN),
                b -> send(PixelAdminPayloads.ACT_SPAWN_MERCHANT, "", ""))
                .bounds(col1, y + 104, bw, 24).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.admin_tool_reload").withStyle(ChatFormatting.AQUA),
                b -> send(PixelAdminPayloads.ACT_RELOAD_CONFIG, "", ""))
                .bounds(col2, y + 104, bw, 24).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.admin_tool_reset_shop").withStyle(ChatFormatting.YELLOW),
                b -> send(PixelAdminPayloads.ACT_RESET_SHOP, "", ""))
                .bounds(col1, y + 150, bw, 24).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.admin_tool_clear_market").withStyle(ChatFormatting.RED),
                b -> send(PixelAdminPayloads.ACT_CLEAR_MARKET, "", ""))
                .bounds(col2, y + 150, bw, 24).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, PixelUiTheme.COL_BACKDROP);
        int x = px();
        int y = py();

        PixelUiTheme.drawWindow(g, x, y, PANEL_W, PANEL_H, HEADER_H);
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(ModRegistry.PIXEL_SHOP_EDITOR),
                Component.translatable("gui.backpackmod.admin_title"), x, y);

        // Creative-Only badge
        g.text(this.font, Component.translatable("gui.backpackmod.admin_badge"),
                x + PANEL_W - 140, y + 10, PixelUiTheme.COL_AMETHYST, true);

        PixelUiTheme.drawActiveTabAccent(g, x + 10 + tab * 127, y + 31, 122, 18, PixelUiTheme.COL_AMETHYST);

        if (tab == 0) {
            drawConfigList(g, x, y, gameplayEntries(), true);
        } else if (tab == 1) {
            drawConfigList(g, x, y, claimEntries(), false);
        } else {
            PixelUiTheme.drawCard(g, x + 10, y + 58, PANEL_W - 20, 126, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            PixelUiTheme.drawCard(g, x + 10, y + 194, PANEL_W - 20, 64, PixelUiTheme.COL_CARD, PixelUiTheme.COL_AMETHYST);
            g.item(new ItemStack(Items.COMMAND_BLOCK), x + 20, y + 216);
            g.text(this.font, Component.translatable("gui.backpackmod.admin_tools_note1"),
                    x + 44, y + 208, PixelUiTheme.COL_TEXT_GOLD, true);
            g.text(this.font, Component.translatable("gui.backpackmod.admin_tools_note2"),
                    x + 44, y + 224, PixelUiTheme.COL_TEXT_MUTED, false);
            g.text(this.font, Component.translatable("gui.backpackmod.admin_tools_note3"),
                    x + 44, y + 238, PixelUiTheme.COL_TEXT_CYAN, false);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawConfigList(GuiGraphicsExtractor g, int x, int y, List<PixelAdminPayloads.ConfigEntry> list, boolean paginated) {
        int maxPage = paginated ? Math.max(0, (list.size() - 1) / ROWS_PER_PAGE) : 0;
        int start = paginated ? configPage * ROWS_PER_PAGE : 0;
        int end = paginated ? Math.min(list.size(), start + ROWS_PER_PAGE) : list.size();

        for (int idx = start; idx < end; idx++) {
            var e = list.get(idx);
            int row = idx - start;
            int rowY = y + 58 + row * 30;
            PixelUiTheme.drawCard(g, x + 10, rowY, PANEL_W - 20, 26, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.text(this.font, Component.translatable("gui.backpackmod.cfg_" + e.key()),
                    x + 18, rowY + 9, PixelUiTheme.COL_TEXT_PRIMARY, true);
        }

        if (paginated && maxPage > 0) {
            g.centeredText(this.font, (configPage + 1) + " / " + (maxPage + 1),
                    x + PANEL_W / 2, y + PANEL_H - 21, PixelUiTheme.COL_TEXT_MUTED);
        }
    }

    private static double stepFurnace(double cur, int dir) {
        if (dir < 0) {
            for (int i = FURNACE_PRESETS.length - 1; i >= 0; i--) {
                if (FURNACE_PRESETS[i] < cur - 1e-6) return FURNACE_PRESETS[i];
            }
            return FURNACE_PRESETS[0];
        } else {
            for (double p : FURNACE_PRESETS) {
                if (p > cur + 1e-6) return p;
            }
            return cur + 20.0;
        }
    }

    private static int stepForKey(String key) {
        return switch (key) {
            case "maxStackSize" -> 1000;
            case "maxFlattenerBlocks" -> 256;
            case "afkTimeoutSeconds" -> 30;
            case "veinMinerMaxBlocks", "treeCapitatorMaxLogs" -> 16;
            case "homeTeleportCooldownSeconds", "claimUnlockCost",
                 "claimUpgradeNoEntryCost", "claimUpgradeCropBoostCost",
                 "claimUpgradeHealingCost", "claimUpgradeNoMobCost" -> 5;
            default -> 1;
        };
    }

    private static int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static double parseDoubleSafe(String s, double def) {
        try { return Double.parseDouble(s.trim().replace(',', '.')); } catch (Exception e) { return def; }
    }
}
