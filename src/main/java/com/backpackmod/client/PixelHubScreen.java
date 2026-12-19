package com.backpackmod.client;

import com.backpackmod.ClanManager;
import com.backpackmod.ModRegistry;
import com.backpackmod.PixelSocialManager;
import com.backpackmod.PixelSocialPayloads;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Unified Pixel Hub Screen (Press P or /pixel menu):
 * - Tab 0: Pixel Settings (PvP Toggle, Smart AFK Shield, Smart Mob Grief Control, Personal Status)
 * - Tab 1: Pixel Clans (Create, Color, Invite, Accept/Decline, Members, Kick/Leave, Clan Chat)
 * - Tab 2: Social — TPA, Safe 1v1 Duel (Optional Challenger-Only Prize, Zero Gambling), & Padlock Trust
 * - Tab 3: Custom Pixel Title Creator (uses Pixel Title Ticket bought from Pixel Shop)
 * - Tab 4: Pixel Guide / Help Menu (7 bilingual interactive chapters)
 */
public class PixelHubScreen extends Screen {
    private static final int PANEL_W = 392;
    private static final int PANEL_H = 268;
    private static final int HEADER_H = 26;
    private static final int PLAYERS_PER_PAGE = 4;
    private static final int MEMBERS_PER_PAGE = 4;
    private static final int GUIDE_CHAPTERS = 7;

    private PixelSocialPayloads.SyncSocialPayload data;
    private int tab;
    private int settingsSubTab = 0; // 0 = General, 1 = Pixel HUD Pro
    private int playersPage = 0;
    private int membersPage = 0;
    private int guideChapter = 0;
    private static boolean guideArabic = false;

    // Clan creation drafts
    private EditBox clanNameBox;
    private EditBox clanTagBox;
    private EditBox clanChatBox;
    private String clanNameDraft = "";
    private String clanTagDraft = "";
    private String clanChatDraft = "";
    private int selectedClanColor = ClanManager.CLAN_COLORS[1];

    // Duel prize draft (challenger-only optional prize, 0 = friendly)
    private int duelPrizeCoins = 0;

    // Custom Title drafts
    private EditBox titleBox;
    private String titleDraft = "";
    private int selectedTitleColor = PixelSocialManager.TITLE_COLORS[0];

    public PixelHubScreen(PixelSocialPayloads.SyncSocialPayload data) {
        super(Component.translatable("gui.backpackmod.hub_title"));
        this.data = data;
        this.tab = Math.max(0, Math.min(4, data.initialTab()));
        this.titleDraft = data.customTitle();
        this.selectedTitleColor = data.titleColorRgb();
    }

    public void updateData(PixelSocialPayloads.SyncSocialPayload payload) {
        this.data = payload;
        if (payload.openScreen()) {
            this.tab = Math.max(0, Math.min(4, payload.initialTab()));
        }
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

    private void sendAction(int act, String a1, String a2, int iv) {
        ClientPlayNetworking.send(new PixelSocialPayloads.SocialActionPayload(
                act, a1 == null ? "" : a1, a2 == null ? "" : a2, iv));
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        clanNameBox = null;
        clanTagBox = null;
        clanChatBox = null;
        titleBox = null;

        int x = px();
        int y = py();

        // Close button
        addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED), b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16).build());

        // 5 Top Navigation Tabs
        int tabY = y + 31;
        int tabW = 72;
        int gap = 4;
        int startX = x + 8;
        String[] tabKeys = {
                "gui.backpackmod.hub_tab_settings",
                "gui.backpackmod.hub_tab_clans",
                "gui.backpackmod.hub_tab_social",
                "gui.backpackmod.hub_tab_title",
                "gui.backpackmod.hub_tab_guide"
        };
        for (int i = 0; i < 5; i++) {
            final int ti = i;
            addRenderableWidget(Button.builder(
                    Component.translatable(tabKeys[i]).withStyle(tab == ti ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                    b -> { this.tab = ti; rebuildWidgets(); })
                    .bounds(startX + i * (tabW + gap), tabY, tabW, 18).build());
        }

        switch (tab) {
            case PixelSocialPayloads.TAB_SETTINGS -> buildSettingsWidgets(x, y);
            case PixelSocialPayloads.TAB_CLANS -> buildClansWidgets(x, y);
            case PixelSocialPayloads.TAB_SOCIAL -> buildSocialWidgets(x, y);
            case PixelSocialPayloads.TAB_TITLE -> buildTitleWidgets(x, y);
            case PixelSocialPayloads.TAB_GUIDE -> buildGuideWidgets(x, y);
        }
    }

    // ==================== TAB 0: SETTINGS ====================

    private void buildSettingsWidgets(int x, int y) {
        // Sub-tab switcher: [ General ] | [ Pixel HUD Pro ]
        addRenderableWidget(Button.builder(
                Component.translatable("gui.backpackmod.set_sub_general")
                        .withStyle(settingsSubTab == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                b -> { settingsSubTab = 0; rebuildWidgets(); })
                .bounds(x + 12, y + 54, 182, 16).build());
        addRenderableWidget(Button.builder(
                Component.translatable("gui.backpackmod.set_sub_hud")
                        .withStyle(settingsSubTab == 1 ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                b -> { settingsSubTab = 1; rebuildWidgets(); })
                .bounds(x + 202, y + 54, 182, 16).build());

        if (settingsSubTab == 1) {
            PixelHudPrefs hp = PixelHudPrefs.get();
            int bx = x + PANEL_W - 92;
            addRenderableWidget(Button.builder(toggleLabel(hp.showTargetHud, false), b -> {
                hp.showTargetHud = !hp.showTargetHud; PixelHudPrefs.save(); rebuildWidgets();
            }).bounds(bx, y + 79, 74, 18).build());

            addRenderableWidget(Button.builder(toggleLabel(hp.showOverheadBars, false), b -> {
                hp.showOverheadBars = !hp.showOverheadBars; PixelHudPrefs.save(); rebuildWidgets();
            }).bounds(bx, y + 108, 74, 18).build());

            addRenderableWidget(Button.builder(toggleLabel(hp.overheadShowPassive, false), b -> {
                hp.overheadShowPassive = !hp.overheadShowPassive; PixelHudPrefs.save(); rebuildWidgets();
            }).bounds(bx, y + 137, 74, 18).build());

            addRenderableWidget(Button.builder(toggleLabel(hp.showLootFeed, false), b -> {
                hp.showLootFeed = !hp.showLootFeed; PixelHudPrefs.save(); rebuildWidgets();
            }).bounds(bx, y + 166, 74, 18).build());

            addRenderableWidget(Button.builder(toggleLabel(hp.showTerritoryBar, false), b -> {
                hp.showTerritoryBar = !hp.showTerritoryBar; PixelHudPrefs.save(); rebuildWidgets();
            }).bounds(bx, y + 195, 74, 18).build());

            addRenderableWidget(Button.builder(toggleLabel(hp.showToasts, false), b -> {
                hp.showToasts = !hp.showToasts; PixelHudPrefs.save(); rebuildWidgets();
            }).bounds(bx, y + 224, 74, 18).build());
            return;
        }

        int bx = x + PANEL_W - 100;

        // PvP Toggle
        addRenderableWidget(Button.builder(toggleLabel(data.pvpEnabled(), true),
                b -> sendAction(PixelSocialPayloads.ACT_TOGGLE_PVP, "", "", 0))
                .bounds(bx, y + 81, 82, 18).build());

        // Smart AFK Shield Toggle
        addRenderableWidget(Button.builder(toggleLabel(data.afkShieldEnabled(), false),
                b -> sendAction(PixelSocialPayloads.ACT_TOGGLE_AFK_SHIELD, "", "", 0))
                .bounds(bx, y + 119, 82, 18).build());

        // Smart Mob Grief Control (clickable for Admins, status display for players)
        Button griefBtn = Button.builder(toggleLabel(data.smartMobGriefControl(), false),
                b -> sendAction(PixelSocialPayloads.ACT_TOGGLE_MOB_GRIEF, "", "", 0))
                .bounds(bx, y + 157, 82, 18).build();
        griefBtn.active = data.isAdmin();
        addRenderableWidget(griefBtn);

        // Undo Last Structure button (replaces /pixel undo with zero slash commands)
        addRenderableWidget(Button.builder(
                Component.translatable("gui.backpackmod.set_undo_btn").withStyle(ChatFormatting.GOLD),
                b -> sendAction(PixelSocialPayloads.ACT_UNDO_STRUCTURE, "", "", 0))
                .bounds(x + PANEL_W - 118, y + 234, 100, 18).build());
    }

    // ==================== TAB 1: CLANS ====================

    private void buildClansWidgets(int x, int y) {
        // Pending invite banner actions
        if (!data.pendingClanInviteName().isEmpty() && !data.inClan()) {
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.hub_accept").withStyle(ChatFormatting.GREEN),
                    b -> sendAction(PixelSocialPayloads.ACT_CLAN_ACCEPT, "", "", 0))
                    .bounds(x + PANEL_W - 122, y + 58, 52, 18).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.hub_decline").withStyle(ChatFormatting.RED),
                    b -> sendAction(PixelSocialPayloads.ACT_CLAN_DECLINE, "", "", 0))
                    .bounds(x + PANEL_W - 66, y + 58, 52, 18).build());
        }

        if (!data.inClan()) {
            int formY = data.pendingClanInviteName().isEmpty() ? y + 76 : y + 100;
            clanNameBox = new EditBox(this.font, x + 20, formY + 14, 195, 18, Component.translatable("gui.backpackmod.clan_name_label"));
            clanNameBox.setMaxLength(18);
            clanNameBox.setValue(clanNameDraft);
            clanNameBox.setResponder(s -> clanNameDraft = s);
            addRenderableWidget(clanNameBox);

            clanTagBox = new EditBox(this.font, x + 225, formY + 14, 80, 18, Component.translatable("gui.backpackmod.clan_tag_label"));
            clanTagBox.setMaxLength(5);
            clanTagBox.setValue(clanTagDraft);
            clanTagBox.setResponder(s -> clanTagDraft = s);
            addRenderableWidget(clanTagBox);

            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.clan_create_btn").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    b -> sendAction(PixelSocialPayloads.ACT_CLAN_CREATE, clanNameDraft, clanTagDraft, selectedClanColor))
                    .bounds(x + 20, formY + 76, 150, 20).build());
            return;
        }

        // In Clan: Leave/Disband button
        String leaveKey = data.isClanLeader() ? "gui.backpackmod.clan_disband_btn" : "gui.backpackmod.clan_leave_btn";
        addRenderableWidget(Button.builder(Component.translatable(leaveKey).withStyle(ChatFormatting.RED),
                b -> sendAction(PixelSocialPayloads.ACT_CLAN_LEAVE, "", "", 0))
                .bounds(x + PANEL_W - 92, y + 60, 78, 18).build());

        // Members list (left column)
        List<PixelSocialPayloads.ClanMemberInfo> members = data.clanMembers();
        int maxPage = Math.max(0, (members.size() - 1) / MEMBERS_PER_PAGE);
        membersPage = Math.min(membersPage, maxPage);
        int start = membersPage * MEMBERS_PER_PAGE;
        for (int i = 0; i < MEMBERS_PER_PAGE && start + i < members.size(); i++) {
            var m = members.get(start + i);
            int rowY = y + 98 + i * 26;
            if (data.isClanLeader() && !m.leader()) {
                addRenderableWidget(Button.builder(Component.literal("✕").withStyle(ChatFormatting.RED),
                        b -> sendAction(PixelSocialPayloads.ACT_CLAN_KICK, m.uuid(), "", 0))
                        .bounds(x + 178, rowY + 3, 18, 18).build());
            }
        }
        if (maxPage > 0) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> { membersPage = Math.max(0, membersPage - 1); rebuildWidgets(); })
                    .bounds(x + 12, y + 206, 22, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> { membersPage = Math.min(maxPage, membersPage + 1); rebuildWidgets(); })
                    .bounds(x + 174, y + 206, 22, 16).build());
        }

        // Invite online players (right column, for leader)
        if (data.isClanLeader()) {
            List<PixelSocialPayloads.OnlinePlayerInfo> invitable = data.onlinePlayers().stream()
                    .filter(p -> p.clanTag().isEmpty()).toList();
            for (int i = 0; i < Math.min(4, invitable.size()); i++) {
                var target = invitable.get(i);
                int rowY = y + 98 + i * 26;
                addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.clan_invite_btn").withStyle(ChatFormatting.GREEN),
                        b -> sendAction(PixelSocialPayloads.ACT_CLAN_INVITE, target.uuid(), "", 0))
                        .bounds(x + PANEL_W - 66, rowY + 3, 52, 18).build());
            }
        }

        // Bottom Clan Chat bar
        clanChatBox = new EditBox(this.font, x + 12, y + PANEL_H - 30, PANEL_W - 92, 18, Component.translatable("gui.backpackmod.clan_chat_hint"));
        clanChatBox.setMaxLength(100);
        clanChatBox.setValue(clanChatDraft);
        clanChatBox.setResponder(s -> clanChatDraft = s);
        addRenderableWidget(clanChatBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.clan_send_btn").withStyle(ChatFormatting.AQUA), b -> {
            if (!clanChatDraft.isBlank()) {
                sendAction(PixelSocialPayloads.ACT_CLAN_CHAT, clanChatDraft, "", 0);
                clanChatDraft = "";
                if (clanChatBox != null) clanChatBox.setValue("");
            }
        }).bounds(x + PANEL_W - 74, y + PANEL_H - 30, 62, 18).build());
    }

    // ==================== TAB 2: SOCIAL (TPA + SAFE 1v1 DUEL + PADLOCK TRUST) ====================

    private void buildSocialWidgets(int x, int y) {
        int topY = y + 56;

        // Incoming TPA banner buttons
        if (!data.incomingTpaFromName().isEmpty()) {
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.hub_accept").withStyle(ChatFormatting.GREEN),
                    b -> sendAction(PixelSocialPayloads.ACT_TPA_ACCEPT, "", "", 0))
                    .bounds(x + PANEL_W - 122, topY + 3, 52, 18).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.hub_decline").withStyle(ChatFormatting.RED),
                    b -> sendAction(PixelSocialPayloads.ACT_TPA_DECLINE, "", "", 0))
                    .bounds(x + PANEL_W - 66, topY + 3, 52, 18).build());
            topY += 28;
        }

        // Incoming Duel banner buttons
        if (!data.incomingDuelFromName().isEmpty()) {
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.hub_accept").withStyle(ChatFormatting.GOLD),
                    b -> sendAction(PixelSocialPayloads.ACT_DUEL_ACCEPT, "", "", 0))
                    .bounds(x + PANEL_W - 122, topY + 3, 52, 18).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.hub_decline").withStyle(ChatFormatting.RED),
                    b -> sendAction(PixelSocialPayloads.ACT_DUEL_DECLINE, "", "", 0))
                    .bounds(x + PANEL_W - 66, topY + 3, 52, 18).build());
            topY += 28;
        }

        // Duel Optional Challenger-Only Prize Controls (0 = Friendly, +1/+5/+10)
        int prizeY = topY + 2;
        addRenderableWidget(Button.builder(Component.literal("0"), b -> { duelPrizeCoins = 0; rebuildWidgets(); })
                .bounds(x + PANEL_W - 140, prizeY, 24, 18).build());
        addRenderableWidget(Button.builder(Component.literal("-1"), b -> { duelPrizeCoins = Math.max(0, duelPrizeCoins - 1); rebuildWidgets(); })
                .bounds(x + PANEL_W - 114, prizeY, 26, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+1"), b -> { duelPrizeCoins = Math.min(999, duelPrizeCoins + 1); rebuildWidgets(); })
                .bounds(x + PANEL_W - 86, prizeY, 26, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+5"), b -> { duelPrizeCoins = Math.min(999, duelPrizeCoins + 5); rebuildWidgets(); })
                .bounds(x + PANEL_W - 58, prizeY, 26, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+10"), b -> { duelPrizeCoins = Math.min(999, duelPrizeCoins + 10); rebuildWidgets(); })
                .bounds(x + PANEL_W - 30, prizeY, 22, 18).build());

        // Online players rows
        List<PixelSocialPayloads.OnlinePlayerInfo> list = data.onlinePlayers();
        int maxPage = Math.max(0, (list.size() - 1) / PLAYERS_PER_PAGE);
        playersPage = Math.min(playersPage, maxPage);
        int start = playersPage * PLAYERS_PER_PAGE;
        int listTop = prizeY + 28;
        int maxRows = Math.min(PLAYERS_PER_PAGE, (y + PANEL_H - 26 - listTop) / 28);
        for (int i = 0; i < maxRows && start + i < list.size(); i++) {
            var p = list.get(start + i);
            int rowY = listTop + i * 28;
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.social_tpa_btn").withStyle(ChatFormatting.AQUA),
                    b -> sendAction(PixelSocialPayloads.ACT_TPA_SEND, p.uuid(), "", 0))
                    .bounds(x + PANEL_W - 178, rowY + 4, 42, 18).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.backpackmod.social_duel_btn").withStyle(ChatFormatting.GOLD),
                    b -> sendAction(PixelSocialPayloads.ACT_DUEL_CHALLENGE, p.uuid(), "", duelPrizeCoins))
                    .bounds(x + PANEL_W - 132, rowY + 4, 52, 18).build());
            Component lockLbl = Component.translatable(p.padlockTrusted() ? "gui.backpackmod.social_lock_yes" : "gui.backpackmod.social_lock_no")
                    .withStyle(p.padlockTrusted() ? ChatFormatting.GREEN : ChatFormatting.GRAY);
            addRenderableWidget(Button.builder(lockLbl,
                    b -> sendAction(PixelSocialPayloads.ACT_PADLOCK_TRUST, p.uuid(), "", 0))
                    .bounds(x + PANEL_W - 76, rowY + 4, 64, 18).build());
        }

        if (maxPage > 0) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> { playersPage = Math.max(0, playersPage - 1); rebuildWidgets(); })
                    .bounds(x + 12, y + PANEL_H - 22, 24, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> { playersPage = Math.min(maxPage, playersPage + 1); rebuildWidgets(); })
                    .bounds(x + PANEL_W - 36, y + PANEL_H - 22, 24, 16).build());
        }
    }

    // ==================== TAB 3: CUSTOM PIXEL TITLE ====================

    private void buildTitleWidgets(int x, int y) {
        titleBox = new EditBox(this.font, x + 20, y + 118, PANEL_W - 40, 20, Component.translatable("gui.backpackmod.title_input_hint"));
        titleBox.setMaxLength(20);
        titleBox.setValue(titleDraft);
        titleBox.setResponder(s -> titleDraft = s);
        addRenderableWidget(titleBox);

        boolean canApply = (data.titleTicketCount() > 0 || data.isAdmin()) && !titleDraft.trim().isEmpty();
        Button applyBtn = Button.builder(Component.translatable("gui.backpackmod.title_apply_btn").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                b -> sendAction(PixelSocialPayloads.ACT_TITLE_APPLY, titleDraft, "", selectedTitleColor))
                .bounds(x + 20, y + 196, 175, 22).build();
        applyBtn.active = canApply;
        addRenderableWidget(applyBtn);

        if (!data.customTitle().isEmpty()) {
            addRenderableWidget(Button.builder(
                    Component.translatable(data.titleVisible() ? "gui.backpackmod.title_hide_btn" : "gui.backpackmod.title_show_btn")
                            .withStyle(data.titleVisible() ? ChatFormatting.YELLOW : ChatFormatting.GREEN),
                    b -> sendAction(PixelSocialPayloads.ACT_TOGGLE_TITLE_VIS, "", "", 0))
                    .bounds(x + 205, y + 196, 165, 22).build());
        }
    }

    // ==================== TAB 4: PIXEL GUIDE / HELP MENU (WITH INSTANT AR/EN TOGGLE) ====================

    private void buildGuideWidgets(int x, int y) {
        // One-click Arabic / English Guide Translator Button!
        Component langBtnText = guideArabic
                ? Component.literal("English ⇄ عربي").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                : Component.literal("ترجمة عربي ⇄ EN").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        addRenderableWidget(Button.builder(langBtnText, b -> {
            guideArabic = !guideArabic;
            rebuildWidgets();
        }).bounds(x + PANEL_W - 112, y + 61, 94, 16).build());

        for (int i = 0; i < PixelGuideContent.CHAPTER_COUNT; i++) {
            final int ci = i;
            addRenderableWidget(Button.builder(
                    Component.literal(PixelGuideContent.title(i, guideArabic))
                            .withStyle(guideChapter == ci ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                    b -> { guideChapter = ci; rebuildWidgets(); })
                    .bounds(x + 12, y + 58 + i * 28, 118, 22).build());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int mx = (int) event.x();
            int my = (int) event.y();
            int x = px();
            int y = py();

            // Clan color swatch clicks
            if (tab == PixelSocialPayloads.TAB_CLANS && !data.inClan()) {
                int formY = data.pendingClanInviteName().isEmpty() ? y + 76 : y + 100;
                int swY = formY + 46;
                for (int i = 0; i < ClanManager.CLAN_COLORS.length; i++) {
                    int swX = x + 20 + i * 36;
                    if (mx >= swX && mx < swX + 28 && my >= swY && my < swY + 18) {
                        selectedClanColor = ClanManager.CLAN_COLORS[i];
                        return true;
                    }
                }
            }

            // Title color swatch clicks
            if (tab == PixelSocialPayloads.TAB_TITLE) {
                int swY = y + 158;
                for (int i = 0; i < PixelSocialManager.TITLE_COLORS.length; i++) {
                    int swX = x + 20 + i * 35;
                    if (mx >= swX && mx < swX + 28 && my >= swY && my < swY + 20) {
                        selectedTitleColor = PixelSocialManager.TITLE_COLORS[i];
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, PixelUiTheme.COL_BACKDROP);

        int x = px();
        int y = py();
        PixelUiTheme.drawWindow(g, x, y, PANEL_W, PANEL_H, HEADER_H);
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(ModRegistry.PIXEL_WORKBENCH_ITEM),
                Component.translatable("gui.backpackmod.hub_title"), x, y);
        PixelUiTheme.drawCoinPill(g, this.font, data.coinBalance(), x + PANEL_W - 28, y + 5);

        // Active tab underline
        int tabX = x + 8 + tab * 76;
        PixelUiTheme.drawActiveTabAccent(g, tabX, y + 31, 72, 18, PixelUiTheme.COL_GOLD);

        switch (tab) {
            case PixelSocialPayloads.TAB_SETTINGS -> drawSettingsTab(g, x, y);
            case PixelSocialPayloads.TAB_CLANS -> drawClansTab(g, x, y, mouseX, mouseY);
            case PixelSocialPayloads.TAB_SOCIAL -> drawSocialTab(g, x, y);
            case PixelSocialPayloads.TAB_TITLE -> drawTitleTab(g, x, y, mouseX, mouseY);
            case PixelSocialPayloads.TAB_GUIDE -> drawGuideTab(g, x, y);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawSettingsTab(GuiGraphicsExtractor g, int x, int y) {
        if (settingsSubTab == 1) {
            PixelHudPrefs hp = PixelHudPrefs.get();
            drawHudToggleRow(g, x + 12, y + 75, PANEL_W - 24, new ItemStack(Items.SPYGLASS),
                    "gui.backpackmod.hud_opt_target", hp.showTargetHud);
            drawHudToggleRow(g, x + 12, y + 104, PANEL_W - 24, new ItemStack(Items.GOLDEN_APPLE),
                    "gui.backpackmod.hud_opt_overhead", hp.showOverheadBars);
            drawHudToggleRow(g, x + 12, y + 133, PANEL_W - 24, new ItemStack(Items.WHEAT),
                    "gui.backpackmod.hud_opt_passive", hp.overheadShowPassive);
            drawHudToggleRow(g, x + 12, y + 162, PANEL_W - 24, new ItemStack(ModRegistry.GOLD_COIN),
                    "gui.backpackmod.hud_opt_loot", hp.showLootFeed);
            drawHudToggleRow(g, x + 12, y + 191, PANEL_W - 24, new ItemStack(ModRegistry.PIXEL_LAND_CLAIM),
                    "gui.backpackmod.hud_opt_territory", hp.showTerritoryBar);
            drawHudToggleRow(g, x + 12, y + 220, PANEL_W - 24, new ItemStack(Items.BELL),
                    "gui.backpackmod.hud_opt_toasts", hp.showToasts);
            return;
        }

        // Card 1: PvP Toggle
        drawSettingCard(g, x + 12, y + 74, PANEL_W - 24, 34, new ItemStack(Items.DIAMOND_SWORD),
                Component.translatable("gui.backpackmod.set_pvp_title"),
                Component.translatable("gui.backpackmod.set_pvp_desc"),
                data.pvpEnabled() ? PixelUiTheme.COL_CRIMSON : PixelUiTheme.COL_EMERALD);

        // Card 2: Smart AFK Shield
        drawSettingCard(g, x + 12, y + 112, PANEL_W - 24, 34, new ItemStack(Items.SHIELD),
                Component.translatable("gui.backpackmod.set_afk_title"),
                Component.translatable("gui.backpackmod.set_afk_desc"),
                data.afkShieldEnabled() ? PixelUiTheme.COL_CYAN : PixelUiTheme.COL_BORDER);

        // Card 3: Smart Mob Grief Control
        drawSettingCard(g, x + 12, y + 150, PANEL_W - 24, 34, new ItemStack(Items.CREEPER_HEAD),
                Component.translatable("gui.backpackmod.set_grief_title"),
                Component.translatable("gui.backpackmod.set_grief_desc"),
                data.smartMobGriefControl() ? PixelUiTheme.COL_EMERALD : PixelUiTheme.COL_BORDER);

        // Bottom Personal Protection Summary Card
        PixelUiTheme.drawCard(g, x + 12, y + 190, PANEL_W - 24, 66, PixelUiTheme.COL_CARD, PixelUiTheme.COL_GOLD_DIM);
        g.text(this.font, Component.translatable("gui.backpackmod.set_summary_title"), x + 22, y + 198, PixelUiTheme.COL_TEXT_GOLD, true);

        g.item(new ItemStack(ModRegistry.PIXEL_GRAVESTONE_ITEM), x + 20, y + 216);
        g.text(this.font, Component.translatable("gui.backpackmod.set_stat_graves", data.activeGravesCount()),
                x + 40, y + 220, PixelUiTheme.COL_TEXT_PRIMARY, false);

        g.item(new ItemStack(ModRegistry.PIXEL_CHUNK_ANCHOR_ITEM), x + 145, y + 216);
        g.text(this.font, Component.translatable("gui.backpackmod.set_stat_anchors", data.usedChunkAnchors(), data.maxChunkAnchors()),
                x + 165, y + 220, PixelUiTheme.COL_TEXT_CYAN, false);

        g.item(new ItemStack(ModRegistry.PIXEL_PADLOCK), x + 275, y + 216);
        g.text(this.font, Component.translatable("gui.backpackmod.set_stat_locks", data.ownedPadlocksCount()),
                x + 295, y + 220, PixelUiTheme.COL_TEXT_GOLD, false);

        g.text(this.font, Component.translatable("gui.backpackmod.set_hotkey_hint"),
                x + 22, y + 240, PixelUiTheme.COL_TEXT_MUTED, false);
    }

    private void drawHudToggleRow(GuiGraphicsExtractor g, int x, int y, int w, ItemStack icon, String key, boolean on) {
        PixelUiTheme.drawCard(g, x, y, w, 26, PixelUiTheme.COL_CARD, on ? PixelUiTheme.COL_CYAN : PixelUiTheme.COL_CARD_BORDER);
        g.item(icon, x + 7, y + 5);
        g.text(this.font, Component.translatable(key), x + 28, y + 9, PixelUiTheme.COL_TEXT_PRIMARY, true);
    }

    private void drawSettingCard(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, ItemStack icon,
                                 Component title, Component desc, int accent) {
        PixelUiTheme.drawCard(g, cx, cy, cw, ch, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.fill(cx + 1, cy + 1, cx + 4, cy + ch - 1, accent);
        PixelUiTheme.drawSlot(g, cx + 10, cy + 10);
        g.item(icon, cx + 11, cy + 11);
        g.text(this.font, title, cx + 34, cy + 8, PixelUiTheme.COL_TEXT_PRIMARY, true);
        g.text(this.font, desc, cx + 34, cy + 21, PixelUiTheme.COL_TEXT_MUTED, false);
    }

    private void drawClansTab(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        if (!data.pendingClanInviteName().isEmpty() && !data.inClan()) {
            PixelUiTheme.drawCard(g, x + 12, y + 54, PANEL_W - 24, 26, PixelUiTheme.COL_EMERALD_BG, PixelUiTheme.COL_EMERALD);
            g.text(this.font, Component.translatable("gui.backpackmod.clan_invite_banner",
                    data.pendingClanInviteName(), data.pendingClanInviter()), x + 18, y + 63, PixelUiTheme.COL_TEXT_SUCCESS, true);
        }

        if (!data.inClan()) {
            int formY = data.pendingClanInviteName().isEmpty() ? y + 76 : y + 100;
            PixelUiTheme.drawCard(g, x + 12, formY - 12, PANEL_W - 24, 126, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.text(this.font, Component.translatable("gui.backpackmod.clan_create_title"), x + 20, formY - 6, PixelUiTheme.COL_TEXT_GOLD, true);
            g.text(this.font, Component.translatable("gui.backpackmod.clan_name_label"), x + 20, formY + 4, PixelUiTheme.COL_TEXT_MUTED, false);
            g.text(this.font, Component.translatable("gui.backpackmod.clan_tag_label"), x + 225, formY + 4, PixelUiTheme.COL_TEXT_MUTED, false);
            g.text(this.font, Component.translatable("gui.backpackmod.clan_color_label"), x + 20, formY + 36, PixelUiTheme.COL_TEXT_MUTED, false);

            int swY = formY + 46;
            for (int i = 0; i < ClanManager.CLAN_COLORS.length; i++) {
                int col = ClanManager.CLAN_COLORS[i];
                int swX = x + 20 + i * 36;
                boolean sel = (col == selectedClanColor);
                boolean hov = mouseX >= swX && mouseX < swX + 28 && mouseY >= swY && mouseY < swY + 18;
                g.fill(swX - 1, swY - 1, swX + 29, swY + 19, sel ? 0xFFFFFFFF : (hov ? PixelUiTheme.COL_GOLD : PixelUiTheme.COL_BORDER));
                g.fill(swX + 1, swY + 1, swX + 27, swY + 17, 0xFF000000 | col);
                if (sel) g.centeredText(this.font, "✓", swX + 14, swY + 5, 0xFF090D14);
            }
            g.text(this.font, Component.translatable("gui.backpackmod.clan_perks_note"), x + 20, formY + 101, PixelUiTheme.COL_TEXT_CYAN, false);
            return;
        }

        // In Clan header card
        PixelUiTheme.drawCard(g, x + 12, y + 54, PANEL_W - 24, 30, PixelUiTheme.COL_CARD, 0xFF000000 | data.clanColorRgb());
        MutableComponent clanTitle = Component.literal("[" + data.clanTag() + "] ")
                .withStyle(s -> s.withColor(TextColor.fromRgb(data.clanColorRgb())).withBold(true))
                .append(Component.literal(data.clanName()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        g.text(this.font, clanTitle, x + 20, y + 60, 0xFFFFFFFF, true);
        g.text(this.font, Component.translatable("gui.backpackmod.clan_shared_note", data.clanMembers().size()),
                x + 20, y + 72, PixelUiTheme.COL_TEXT_MUTED, false);

        // Left: Members card
        PixelUiTheme.drawCard(g, x + 12, y + 88, 190, 140, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.clan_members_hdr"), x + 18, y + 92, PixelUiTheme.COL_TEXT_GOLD, true);
        List<PixelSocialPayloads.ClanMemberInfo> members = data.clanMembers();
        int start = membersPage * MEMBERS_PER_PAGE;
        for (int i = 0; i < MEMBERS_PER_PAGE && start + i < members.size(); i++) {
            var m = members.get(start + i);
            int rowY = y + 104 + i * 26;
            PixelUiTheme.drawCard(g, x + 16, rowY - 4, 182, 22, PixelUiTheme.COL_CARD_ALT, PixelUiTheme.COL_SLOT_BORDER);
            int dotCol = m.online() ? PixelUiTheme.COL_EMERALD : PixelUiTheme.COL_TEXT_MUTED;
            g.fill(x + 22, rowY + 4, x + 27, rowY + 9, dotCol);
            String prefix = m.leader() ? "★ " : "";
            g.text(this.font, prefix + m.name(), x + 32, rowY + 3,
                    m.leader() ? PixelUiTheme.COL_TEXT_GOLD : PixelUiTheme.COL_TEXT_PRIMARY, true);
        }

        // Right: Invite Online Players card
        PixelUiTheme.drawCard(g, x + 208, y + 88, PANEL_W - 220, 140, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.clan_invite_hdr"), x + 214, y + 92, PixelUiTheme.COL_TEXT_CYAN, true);
        List<PixelSocialPayloads.OnlinePlayerInfo> invitable = data.onlinePlayers().stream()
                .filter(p -> p.clanTag().isEmpty()).toList();
        if (invitable.isEmpty()) {
            g.text(this.font, Component.translatable("gui.backpackmod.clan_no_invitable"), x + 214, y + 114, PixelUiTheme.COL_TEXT_MUTED, false);
        } else {
            for (int i = 0; i < Math.min(4, invitable.size()); i++) {
                var target = invitable.get(i);
                int rowY = y + 104 + i * 26;
                PixelUiTheme.drawCard(g, x + 212, rowY - 4, PANEL_W - 228, 22, PixelUiTheme.COL_CARD_ALT, PixelUiTheme.COL_SLOT_BORDER);
                g.text(this.font, target.name(), x + 218, rowY + 3, PixelUiTheme.COL_TEXT_PRIMARY, false);
            }
        }
    }

    private void drawSocialTab(GuiGraphicsExtractor g, int x, int y) {
        int topY = y + 56;

        if (!data.incomingTpaFromName().isEmpty()) {
            PixelUiTheme.drawCard(g, x + 12, topY, PANEL_W - 24, 24, PixelUiTheme.COL_CARD_ALT, PixelUiTheme.COL_CYAN);
            g.text(this.font, Component.translatable("gui.backpackmod.social_tpa_incoming", data.incomingTpaFromName()),
                    x + 18, topY + 8, PixelUiTheme.COL_TEXT_CYAN, true);
            topY += 28;
        }
        if (!data.incomingDuelFromName().isEmpty()) {
            PixelUiTheme.drawCard(g, x + 12, topY, PANEL_W - 24, 24, PixelUiTheme.COL_CARD_ALT, PixelUiTheme.COL_GOLD);
            g.text(this.font, Component.translatable("gui.backpackmod.social_duel_incoming",
                    data.incomingDuelFromName(), data.incomingDuelPrizeCoins()), x + 18, topY + 8, PixelUiTheme.COL_TEXT_GOLD, true);
            topY += 28;
        }

        // Duel Prize Bar (Challenger-only optional prize, ZERO betting!)
        PixelUiTheme.drawCard(g, x + 12, topY, PANEL_W - 24, 22, PixelUiTheme.COL_CARD, PixelUiTheme.COL_GOLD_DIM);
        g.text(this.font, Component.translatable("gui.backpackmod.social_duel_prize_lbl", duelPrizeCoins),
                x + 18, topY + 7, PixelUiTheme.COL_TEXT_GOLD, true);

        int listTop = topY + 30;
        List<PixelSocialPayloads.OnlinePlayerInfo> list = data.onlinePlayers();
        if (list.isEmpty()) {
            PixelUiTheme.drawCard(g, x + 12, listTop, PANEL_W - 24, 40, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
            g.centeredText(this.font, Component.translatable("gui.backpackmod.social_no_players"),
                    x + PANEL_W / 2, listTop + 16, PixelUiTheme.COL_TEXT_MUTED);
        } else {
            int start = playersPage * PLAYERS_PER_PAGE;
            int maxRows = Math.min(PLAYERS_PER_PAGE, (y + PANEL_H - 26 - listTop) / 28);
            for (int i = 0; i < maxRows && start + i < list.size(); i++) {
                var p = list.get(start + i);
                int rowY = listTop + i * 28;
                PixelUiTheme.drawCard(g, x + 12, rowY, PANEL_W - 24, 25, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
                String prefix = p.clanTag().isEmpty() ? "" : "[" + p.clanTag() + "] ";
                g.text(this.font, prefix + p.name(), x + 18, rowY + 5, PixelUiTheme.COL_TEXT_PRIMARY, true);
                String status = (p.afk() ? "AFK  " : "") + (p.pvpOn() ? "PvP: ON" : "PvP: OFF");
                g.text(this.font, status, x + 18, rowY + 15, p.pvpOn() ? PixelUiTheme.COL_TEXT_DANGER : PixelUiTheme.COL_TEXT_MUTED, false);
            }
        }

        if (data.inActiveDuel()) {
            g.centeredText(this.font, Component.translatable("gui.backpackmod.social_active_duel", data.activeDuelOpponentName()),
                    x + PANEL_W / 2, y + PANEL_H - 18, PixelUiTheme.COL_TEXT_GOLD);
        }
    }

    private void drawTitleTab(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        // Preview Card
        PixelUiTheme.drawCard(g, x + 12, y + 56, PANEL_W - 24, 48, PixelUiTheme.COL_CARD, PixelUiTheme.COL_GOLD_DIM);
        g.text(this.font, Component.translatable("gui.backpackmod.title_preview_lbl"), x + 20, y + 63, PixelUiTheme.COL_TEXT_MUTED, false);

        String playerName = this.minecraft != null && this.minecraft.player != null
                ? this.minecraft.player.getName().getString() : "Player";
        String shownTitle = titleDraft.trim().isEmpty() ? data.customTitle() : titleDraft.trim();
        MutableComponent preview = Component.empty();
        if (data.inClan()) {
            preview.append(Component.literal("[" + data.clanTag() + "] ")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(data.clanColorRgb())).withBold(true)));
        }
        if (!shownTitle.isEmpty()) {
            preview.append(Component.literal("[" + shownTitle + "] ")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(selectedTitleColor))));
        }
        preview.append(Component.literal(playerName).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        g.centeredText(this.font, preview, x + PANEL_W / 2, y + 81, 0xFFFFFFFF);

        // Input & Color Picker Card
        PixelUiTheme.drawCard(g, x + 12, y + 108, PANEL_W - 24, 146, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.item(new ItemStack(ModRegistry.PIXEL_TITLE_TICKET), x + 20, y + 228);
        g.text(this.font, Component.translatable("gui.backpackmod.title_tickets_owned", data.titleTicketCount()),
                x + 40, y + 232, data.titleTicketCount() > 0 ? PixelUiTheme.COL_TEXT_SUCCESS : PixelUiTheme.COL_TEXT_DANGER, true);
        g.text(this.font, Component.translatable("gui.backpackmod.title_color_lbl"), x + 20, y + 145, PixelUiTheme.COL_TEXT_MUTED, false);

        int swY = y + 158;
        for (int i = 0; i < PixelSocialManager.TITLE_COLORS.length; i++) {
            int col = PixelSocialManager.TITLE_COLORS[i];
            int swX = x + 20 + i * 35;
            boolean sel = (col == selectedTitleColor);
            boolean hov = mouseX >= swX && mouseX < swX + 28 && mouseY >= swY && mouseY < swY + 20;
            g.fill(swX - 1, swY - 1, swX + 29, swY + 21, sel ? 0xFFFFFFFF : (hov ? PixelUiTheme.COL_GOLD : PixelUiTheme.COL_BORDER));
            g.fill(swX + 1, swY + 1, swX + 27, swY + 19, 0xFF000000 | col);
            if (sel) g.centeredText(this.font, "✓", swX + 14, swY + 6, 0xFF090D14);
        }
    }

    private void drawGuideTab(GuiGraphicsExtractor g, int x, int y) {
        int rx = x + 136;
        int rw = PANEL_W - 148;
        PixelUiTheme.drawCard(g, rx, y + 58, rw, 196, PixelUiTheme.COL_CARD, PixelUiTheme.COL_GOLD_DIM);

        g.text(this.font, Component.literal(PixelGuideContent.title(guideChapter, guideArabic)),
                rx + 10, y + 65, PixelUiTheme.COL_TEXT_GOLD, true);
        PixelUiTheme.drawDivider(g, rx + 8, y + 80, rw - 16);

        List<FormattedCharSequence> lines = this.font.split(
                Component.literal(PixelGuideContent.body(guideChapter, guideArabic)), rw - 20);
        int ly = y + 88;
        for (FormattedCharSequence line : lines) {
            if (ly > y + 240) break;
            g.text(this.font, line, rx + 10, ly, PixelUiTheme.COL_TEXT_PRIMARY, false);
            ly += 11;
        }
    }

    private static Component toggleLabel(boolean enabled, boolean dangerOn) {
        ChatFormatting col = enabled ? (dangerOn ? ChatFormatting.RED : ChatFormatting.GREEN) : ChatFormatting.GRAY;
        return Component.translatable(enabled ? "gui.backpackmod.claim_on" : "gui.backpackmod.claim_off")
                .withStyle(col, ChatFormatting.BOLD);
    }
}
