package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.PixelWorkbenchRecipes;
import com.backpackmod.WorkbenchPayloads;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Unified Pixel Workbench GUI:
 * - 4 organized categories (Tools, Backpacks & Upgrades, Pixel Utilities, Buildings)
 * - Live Inventory + Equipped Pixel Backpack auto-pull resource counts
 * - Direct item-preserving Backpack Tier & Module upgrades
 * - Multi-craft batch controls (x1 / x4 / x8 / MAX) for stackable items
 */
public class PixelWorkbenchScreen extends Screen {
    private static final int PANEL_W = 376;
    private static final int PANEL_H = 266;
    private static final int HEADER_H = 26;
    private static final int ROWS_PER_PAGE = 6;

    private WorkbenchPayloads.SyncWorkbenchPayload data;
    private final Map<String, WorkbenchPayloads.RecipeStatus> statusMap = new HashMap<>();

    private int category = PixelWorkbenchRecipes.CAT_TOOLS;
    private int page = 0;
    private String selectedId = "";
    private int craftTimes = 1;

    public PixelWorkbenchScreen(WorkbenchPayloads.SyncWorkbenchPayload data) {
        super(Component.translatable("gui.backpackmod.wb_title"));
        applyData(data);
        ensureValidSelection();
    }

    private void applyData(WorkbenchPayloads.SyncWorkbenchPayload payload) {
        this.data = payload;
        this.statusMap.clear();
        for (WorkbenchPayloads.RecipeStatus st : payload.statuses()) {
            this.statusMap.put(st.recipeId(), st);
        }
    }

    public void updateData(WorkbenchPayloads.SyncWorkbenchPayload payload) {
        applyData(payload);
        ensureValidSelection();
        clampCraftTimes();
        rebuildWidgets();
    }

    private List<PixelWorkbenchRecipes.WorkbenchRecipe> currentRecipes() {
        return PixelWorkbenchRecipes.byCategory(category);
    }

    private PixelWorkbenchRecipes.WorkbenchRecipe selectedRecipe() {
        PixelWorkbenchRecipes.WorkbenchRecipe r = PixelWorkbenchRecipes.byId(selectedId);
        if (r != null && r.category() == category) return r;
        List<PixelWorkbenchRecipes.WorkbenchRecipe> list = currentRecipes();
        return list.isEmpty() ? null : list.get(0);
    }

    private void ensureValidSelection() {
        List<PixelWorkbenchRecipes.WorkbenchRecipe> list = currentRecipes();
        if (list.isEmpty()) {
            selectedId = "";
            return;
        }
        for (var r : list) {
            if (r.id().equals(selectedId)) return;
        }
        selectedId = list.get(0).id();
        craftTimes = 1;
    }

    private void clampCraftTimes() {
        var sel = selectedRecipe();
        if (sel == null || !sel.isMultiCraftable()) {
            craftTimes = 1;
            return;
        }
        boolean creative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
        if (creative) {
            craftTimes = Math.max(1, Math.min(64, craftTimes));
            return;
        }
        WorkbenchPayloads.RecipeStatus st = statusMap.get(sel.id());
        int max = st != null ? Math.max(1, st.maxCraftable()) : 1;
        craftTimes = Math.max(1, Math.min(max, craftTimes));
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

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        ensureValidSelection();
        clampCraftTimes();

        int x = panelX();
        int y = panelY();

        // Close button
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16)
                .build());

        // 4 Category Tabs
        int tabY = y + 31;
        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.wb_tab_tools")
                                .withStyle(category == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> switchCategory(0))
                .bounds(x + 10, tabY, 85, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.wb_tab_backpacks")
                                .withStyle(category == 1 ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> switchCategory(1))
                .bounds(x + 100, tabY, 85, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.wb_tab_utilities")
                                .withStyle(category == 2 ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> switchCategory(2))
                .bounds(x + 190, tabY, 85, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.wb_tab_buildings")
                                .withStyle(category == 3 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> switchCategory(3))
                .bounds(x + 280, tabY, 86, 18).build());

        // Left column pagination
        List<PixelWorkbenchRecipes.WorkbenchRecipe> list = currentRecipes();
        int maxPage = Math.max(0, (list.size() - 1) / ROWS_PER_PAGE);
        if (page > maxPage) page = maxPage;

        if (maxPage > 0) {
            Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                        if (page > 0) { page--; rebuildWidgets(); }
                    }).bounds(x + 12, y + PANEL_H - 26, 24, 16).build());
            prev.active = page > 0;

            Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                        if (page < maxPage) { page++; rebuildWidgets(); }
                    }).bounds(x + 134, y + PANEL_H - 26, 24, 16).build());
            next.active = page < maxPage;
        }

        // Right detail controls
        var sel = selectedRecipe();
        if (sel != null) {
            boolean creative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
            WorkbenchPayloads.RecipeStatus st = statusMap.get(sel.id());
            int maxPossible = creative ? 64 : (st != null ? st.maxCraftable() : 0);
            boolean canCraft = creative || maxPossible >= craftTimes;

            // Multi-Craft controls for stackable items
            if (sel.isMultiCraftable()) {
                int mcY = y + 204;
                int rx = x + 174;
                int capMax = Math.max(1, maxPossible);

                addRenderableWidget(Button.builder(Component.literal("-"), b -> {
                            craftTimes = Math.max(1, craftTimes - 1);
                            rebuildWidgets();
                        }).bounds(rx, mcY, 20, 16).build()).active = craftTimes > 1;

                addRenderableWidget(Button.builder(Component.literal("+"), b -> {
                            craftTimes = Math.min(capMax, craftTimes + 1);
                            rebuildWidgets();
                        }).bounds(rx + 22, mcY, 20, 16).build()).active = craftTimes < capMax;

                addRenderableWidget(Button.builder(Component.literal("x1")
                                .withStyle(craftTimes == 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY), b -> {
                            craftTimes = 1;
                            rebuildWidgets();
                        }).bounds(rx + 48, mcY, 28, 16).build());

                Button b4 = addRenderableWidget(Button.builder(Component.literal("x4")
                                .withStyle(craftTimes == 4 ? ChatFormatting.GOLD : ChatFormatting.GRAY), b -> {
                            craftTimes = Math.min(capMax, 4);
                            rebuildWidgets();
                        }).bounds(rx + 79, mcY, 28, 16).build());
                b4.active = capMax >= 4;

                Button b8 = addRenderableWidget(Button.builder(Component.literal("x8")
                                .withStyle(craftTimes == 8 ? ChatFormatting.GOLD : ChatFormatting.GRAY), b -> {
                            craftTimes = Math.min(capMax, 8);
                            rebuildWidgets();
                        }).bounds(rx + 110, mcY, 28, 16).build());
                b8.active = capMax >= 8;

                Button bMax = addRenderableWidget(Button.builder(
                                Component.translatable("gui.backpackmod.wb_max_btn")
                                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), b -> {
                            craftTimes = capMax;
                            rebuildWidgets();
                        }).bounds(rx + 141, mcY, 43, 16).build());
                bMax.active = capMax > 1;
            }

            // Main Craft / Upgrade Button
            Component craftLabel;
            if (sel.kind() != PixelWorkbenchRecipes.RecipeKind.STANDARD) {
                craftLabel = Component.translatable("gui.backpackmod.wb_upgrade_btn")
                        .withStyle(canCraft ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD);
            } else if (sel.isMultiCraftable() && craftTimes > 1) {
                craftLabel = Component.translatable("gui.backpackmod.wb_craft_multi_btn", craftTimes)
                        .withStyle(canCraft ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD);
            } else {
                craftLabel = Component.translatable("gui.backpackmod.wb_craft_btn")
                        .withStyle(canCraft ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD);
            }

            Button craftBtn = addRenderableWidget(Button.builder(craftLabel, b ->
                            ClientPlayNetworking.send(new WorkbenchPayloads.CraftWorkbenchPayload(sel.id(), craftTimes)))
                    .bounds(x + 174, y + 226, 184, 22)
                    .build());
            craftBtn.active = canCraft;
        }
    }

    private void switchCategory(int nextCat) {
        if (this.category != nextCat) {
            this.category = nextCat;
            this.page = 0;
            this.craftTimes = 1;
            ensureValidSelection();
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int x = panelX();
            int y = panelY();
            double mx = event.x();
            double my = event.y();

            List<PixelWorkbenchRecipes.WorkbenchRecipe> list = currentRecipes();
            int start = page * ROWS_PER_PAGE;
            int end = Math.min(list.size(), start + ROWS_PER_PAGE);
            for (int i = start; i < end; i++) {
                int row = i - start;
                int rx = x + 10;
                int ry = y + 58 + row * 28;
                if (mx >= rx && mx < rx + 150 && my >= ry && my < ry + 26) {
                    String clickedId = list.get(i).id();
                    if (!clickedId.equals(selectedId)) {
                        selectedId = clickedId;
                        craftTimes = 1;
                        rebuildWidgets();
                    }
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
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(ModRegistry.PIXEL_WORKBENCH_ITEM), this.title, x, y);

        // Coin balance pill
        PixelUiTheme.drawCoinPill(g, this.font, data.coinBalance(), x + PANEL_W - 28, y + 5);

        // Equipped Backpack Auto-Pull indicator badge in header
        Component bpBadge = Component.translatable(
                data.hasEquippedBackpack() ? "gui.backpackmod.wb_bp_linked" : "gui.backpackmod.wb_bp_none");
        int bpW = this.font.width(bpBadge) + 12;
        int coinW = Math.max(46, this.font.width(data.coinBalance() + " P") + 24);
        int bpX = x + PANEL_W - 28 - coinW - 6 - bpW;
        int bpBg = data.hasEquippedBackpack() ? PixelUiTheme.COL_EMERALD_BG : PixelUiTheme.COL_SLOT_BG;
        int bpBorder = data.hasEquippedBackpack() ? PixelUiTheme.COL_EMERALD : PixelUiTheme.COL_BORDER;
        int bpTextCol = data.hasEquippedBackpack() ? PixelUiTheme.COL_TEXT_SUCCESS : PixelUiTheme.COL_TEXT_MUTED;
        PixelUiTheme.drawCard(g, bpX, y + 5, bpW, 16, bpBg, bpBorder);
        g.centeredText(this.font, bpBadge, bpX + bpW / 2, y + 9, bpTextCol);

        // Active tab glowing accent
        int tabY = y + 31;
        if (category == 0) PixelUiTheme.drawActiveTabAccent(g, x + 10, tabY, 85, 18, PixelUiTheme.COL_GOLD);
        else if (category == 1) PixelUiTheme.drawActiveTabAccent(g, x + 100, tabY, 85, 18, PixelUiTheme.COL_CYAN);
        else if (category == 2) PixelUiTheme.drawActiveTabAccent(g, x + 190, tabY, 85, 18, PixelUiTheme.COL_EMERALD);
        else if (category == 3) PixelUiTheme.drawActiveTabAccent(g, x + 280, tabY, 86, 18, PixelUiTheme.COL_AMETHYST);

        PixelUiTheme.drawDivider(g, x + 10, y + 53, PANEL_W - 20);

        boolean creative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();

        // === Left Column: Recipe List ===
        List<PixelWorkbenchRecipes.WorkbenchRecipe> list = currentRecipes();
        int maxPage = Math.max(0, (list.size() - 1) / ROWS_PER_PAGE);
        int start = page * ROWS_PER_PAGE;
        int end = Math.min(list.size(), start + ROWS_PER_PAGE);

        for (int i = start; i < end; i++) {
            int row = i - start;
            var r = list.get(i);
            int rx = x + 10;
            int ry = y + 58 + row * 28;
            boolean isSel = r.id().equals(selectedId);
            boolean hovered = mouseX >= rx && mouseX < rx + 150 && mouseY >= ry && mouseY < ry + 26;

            WorkbenchPayloads.RecipeStatus st = statusMap.get(r.id());
            boolean craftable = creative || (st != null && st.maxCraftable() > 0);

            int fill = isSel ? PixelUiTheme.COL_CARD_ALT : (hovered ? 0xFF1F273B : PixelUiTheme.COL_CARD);
            int border = isSel ? PixelUiTheme.COL_GOLD : (hovered ? PixelUiTheme.COL_CYAN_DIM : PixelUiTheme.COL_CARD_BORDER);
            PixelUiTheme.drawCard(g, rx, ry, 150, 26, fill, border);
            if (isSel) {
                g.fill(rx + 1, ry + 1, rx + 4, ry + 25, PixelUiTheme.COL_GOLD);
            }

            g.item(new ItemStack(r.outputItem()), rx + 7, ry + 5);
            String label = truncate(r.displayTitle().getString(), 17);
            g.text(this.font, label, rx + 26, ry + 9,
                    isSel ? PixelUiTheme.COL_TEXT_GOLD : PixelUiTheme.COL_TEXT_PRIMARY, isSel);

            // Green/gray craftable status pip on right of row
            int dotCol = craftable ? PixelUiTheme.COL_EMERALD : 0xFF475569;
            g.fill(rx + 140, ry + 11, rx + 145, ry + 16, dotCol);
        }

        if (maxPage > 0) {
            g.centeredText(this.font, (page + 1) + " / " + (maxPage + 1),
                    x + 85, y + PANEL_H - 22, PixelUiTheme.COL_TEXT_MUTED);
        }

        // === Right Column: Selected Recipe Inspector ===
        int dx = x + 166;
        int dw = 200;
        PixelUiTheme.drawCard(g, dx, y + 58, dw, 198, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);

        var sel = selectedRecipe();
        if (sel == null) return;

        WorkbenchPayloads.RecipeStatus st = statusMap.get(sel.id());

        // Top Preview Banner
        PixelUiTheme.drawCard(g, dx + 6, y + 64, dw - 12, 38, PixelUiTheme.COL_HEADER, PixelUiTheme.COL_GOLD_DIM);
        PixelUiTheme.drawSlot(g, dx + 12, y + 74);
        g.item(new ItemStack(sel.outputItem()), dx + 13, y + 75);
        if (sel.isMultiCraftable() && craftTimes > 1) {
            g.text(this.font, "x" + (sel.outputCount() * craftTimes), dx + 14, y + 84, PixelUiTheme.COL_GOLD, true);
        }

        String titleStr = truncate(sel.displayTitle().getString(), 22);
        g.text(this.font, titleStr, dx + 36, y + 70, PixelUiTheme.COL_TEXT_GOLD, true);

        if (sel.subtitleKey() != null && !sel.subtitleKey().isEmpty()) {
            String sub = truncate(Component.translatable(sel.subtitleKey()).getString(), 28);
            g.text(this.font, sub, dx + 36, y + 83,
                    sel.kind() != PixelWorkbenchRecipes.RecipeKind.STANDARD
                            ? PixelUiTheme.COL_TEXT_SUCCESS : PixelUiTheme.COL_TEXT_CYAN, false);
        }

        // Ingredients Header
        g.text(this.font, Component.translatable("gui.backpackmod.wb_ingredients_header"),
                dx + 10, y + 107, PixelUiTheme.COL_TEXT_MUTED, false);

        int rowY = y + 118;
        int rowStep = 17;

        // If Backpack Tier Upgrade or Module Upgrade -> show base backpack requirement row first!
        if (sel.kind() != PixelWorkbenchRecipes.RecipeKind.STANDARD) {
            boolean hasBp = creative || (st != null && st.hasBaseBackpack());
            ItemStack bpIcon = sel.sourceBackpackTier() != null
                    ? new ItemStack(ModRegistry.BACKPACKS.get(sel.sourceBackpackTier()))
                    : new ItemStack(ModRegistry.BACKPACKS.get(com.backpackmod.BackpackTier.LEATHER));
            Component bpName = sel.sourceBackpackTier() != null
                    ? bpIcon.getHoverName()
                    : Component.translatable("gui.backpackmod.wb_any_backpack");

            drawIngredientRow(g, dx + 8, rowY, dw - 16, bpIcon, bpName.getString(), hasBp ? 1 : 0, 1, hasBp);
            rowY += rowStep;
        }

        // Required High-Stack Ingredients
        int[] ownedArr = st != null ? st.ingredientOwned() : new int[0];
        for (int i = 0; i < sel.ingredients().size(); i++) {
            var req = sel.ingredients().get(i);
            int needed = req.count() * craftTimes;
            int owned = i < ownedArr.length ? ownedArr[i] : 0;
            boolean ok = creative || owned >= needed;
            drawIngredientRow(g, dx + 8, rowY, dw - 16,
                    new ItemStack(req.displayItem()), req.displayName().getString(), owned, needed, ok);
            rowY += rowStep;
        }

        // Hint above craft button when not multi-craftable
        if (!sel.isMultiCraftable()) {
            Component hint = sel.kind() != PixelWorkbenchRecipes.RecipeKind.STANDARD
                    ? Component.translatable("gui.backpackmod.wb_preserve_hint")
                    : Component.translatable("gui.backpackmod.wb_autopull_hint");
            g.centeredText(this.font, hint, dx + dw / 2, y + 210, PixelUiTheme.COL_TEXT_SUCCESS);
        }
    }

    private void drawIngredientRow(GuiGraphicsExtractor g, int rx, int ry, int rw,
                                   ItemStack icon, String name, int owned, int needed, boolean ok) {
        int bg = ok ? 0xFF13221D : 0xFF23151B;
        int border = ok ? 0xFF1F4E3D : 0xFF4F222C;
        g.fill(rx, ry, rx + rw, ry + 16, border);
        g.fill(rx + 1, ry + 1, rx + rw - 1, ry + 15, bg);

        g.item(icon, rx + 2, ry);
        String shortName = truncate(name, 16);
        g.text(this.font, shortName, rx + 21, ry + 4, PixelUiTheme.COL_TEXT_PRIMARY, false);

        String ratio = owned + "/" + needed;
        int ratioW = this.font.width(ratio);
        g.text(this.font, ratio, rx + rw - ratioW - 5, ry + 4,
                ok ? PixelUiTheme.COL_TEXT_SUCCESS : PixelUiTheme.COL_TEXT_DANGER, true);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "…";
    }
}
