package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for the unified Pixel Hub Screen:
 * Settings (PvP, Smart AFK, Mob Grief Control), Pixel Clans, TPA & Safe 1v1 Duel,
 * Custom Pixel Titles, and Interactive Pixel Guide.
 */
public final class PixelSocialPayloads {
    public static final int TAB_SETTINGS = 0;
    public static final int TAB_CLANS = 1;
    public static final int TAB_SOCIAL = 2;
    public static final int TAB_TITLE = 3;
    public static final int TAB_GUIDE = 4;

    // C2S Action codes
    public static final int ACT_OPEN_HUB = 0;
    public static final int ACT_TOGGLE_PVP = 1;
    public static final int ACT_TOGGLE_AFK_SHIELD = 2;
    public static final int ACT_TOGGLE_TITLE_VIS = 3;
    public static final int ACT_TOGGLE_MOB_GRIEF = 4; // Admin-only
    public static final int ACT_CLAN_CREATE = 10;
    public static final int ACT_CLAN_INVITE = 11;
    public static final int ACT_CLAN_ACCEPT = 12;
    public static final int ACT_CLAN_DECLINE = 13;
    public static final int ACT_CLAN_LEAVE = 14;
    public static final int ACT_CLAN_KICK = 15;
    public static final int ACT_CLAN_CHAT = 16;
    public static final int ACT_TPA_SEND = 20;
    public static final int ACT_TPA_ACCEPT = 21;
    public static final int ACT_TPA_DECLINE = 22;
    public static final int ACT_DUEL_CHALLENGE = 30;
    public static final int ACT_DUEL_ACCEPT = 31;
    public static final int ACT_DUEL_DECLINE = 32;
    public static final int ACT_TITLE_APPLY = 40;
    public static final int ACT_PADLOCK_TRUST = 50;
    public static final int ACT_UNDO_STRUCTURE = 51;

    public record OnlinePlayerInfo(String uuid, String name, boolean pvpOn, boolean afk, String clanTag, boolean padlockTrusted) {}
    public record ClanMemberInfo(String uuid, String name, boolean leader, boolean online) {}

    public record SyncSocialPayload(
            boolean openScreen,
            int initialTab,
            boolean isAdmin,
            int coinBalance,
            int titleTicketCount,
            // Settings
            boolean pvpEnabled,
            boolean afkShieldEnabled,
            boolean currentlyAfk,
            boolean smartMobGriefControl,
            int activeGravesCount,
            int usedChunkAnchors,
            int maxChunkAnchors,
            int ownedPadlocksCount,
            // Title
            String customTitle,
            int titleColorRgb,
            boolean titleVisible,
            // Clan
            boolean inClan,
            boolean isClanLeader,
            String clanName,
            String clanTag,
            int clanColorRgb,
            List<ClanMemberInfo> clanMembers,
            String pendingClanInviteName,
            String pendingClanInviter,
            // Pending TPA & Duel
            String incomingTpaFromName,
            String incomingDuelFromName,
            int incomingDuelPrizeCoins,
            boolean inActiveDuel,
            String activeDuelOpponentName,
            // Online players
            List<OnlinePlayerInfo> onlinePlayers
    ) implements CustomPacketPayload {
        public static final Type<SyncSocialPayload> TYPE = new Type<>(BackpackMod.id("sync_social"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncSocialPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBoolean(p.openScreen);
                    buf.writeVarInt(p.initialTab);
                    buf.writeBoolean(p.isAdmin);
                    buf.writeVarInt(p.coinBalance);
                    buf.writeVarInt(p.titleTicketCount);

                    buf.writeBoolean(p.pvpEnabled);
                    buf.writeBoolean(p.afkShieldEnabled);
                    buf.writeBoolean(p.currentlyAfk);
                    buf.writeBoolean(p.smartMobGriefControl);
                    buf.writeVarInt(p.activeGravesCount);
                    buf.writeVarInt(p.usedChunkAnchors);
                    buf.writeVarInt(p.maxChunkAnchors);
                    buf.writeVarInt(p.ownedPadlocksCount);

                    buf.writeUtf(p.customTitle, 32);
                    buf.writeInt(p.titleColorRgb);
                    buf.writeBoolean(p.titleVisible);

                    buf.writeBoolean(p.inClan);
                    buf.writeBoolean(p.isClanLeader);
                    buf.writeUtf(p.clanName, 32);
                    buf.writeUtf(p.clanTag, 12);
                    buf.writeInt(p.clanColorRgb);
                    buf.writeVarInt(p.clanMembers.size());
                    for (ClanMemberInfo m : p.clanMembers) {
                        buf.writeUtf(m.uuid(), 40);
                        buf.writeUtf(m.name(), 32);
                        buf.writeBoolean(m.leader());
                        buf.writeBoolean(m.online());
                    }
                    buf.writeUtf(p.pendingClanInviteName, 32);
                    buf.writeUtf(p.pendingClanInviter, 32);

                    buf.writeUtf(p.incomingTpaFromName, 32);
                    buf.writeUtf(p.incomingDuelFromName, 32);
                    buf.writeVarInt(p.incomingDuelPrizeCoins);
                    buf.writeBoolean(p.inActiveDuel);
                    buf.writeUtf(p.activeDuelOpponentName, 32);

                    buf.writeVarInt(p.onlinePlayers.size());
                    for (OnlinePlayerInfo op : p.onlinePlayers) {
                        buf.writeUtf(op.uuid(), 40);
                        buf.writeUtf(op.name(), 32);
                        buf.writeBoolean(op.pvpOn());
                        buf.writeBoolean(op.afk());
                        buf.writeUtf(op.clanTag(), 12);
                        buf.writeBoolean(op.padlockTrusted());
                    }
                },
                buf -> {
                    boolean openScreen = buf.readBoolean();
                    int initialTab = buf.readVarInt();
                    boolean isAdmin = buf.readBoolean();
                    int coinBalance = buf.readVarInt();
                    int titleTicketCount = buf.readVarInt();

                    boolean pvpEnabled = buf.readBoolean();
                    boolean afkShieldEnabled = buf.readBoolean();
                    boolean currentlyAfk = buf.readBoolean();
                    boolean smartMobGriefControl = buf.readBoolean();
                    int activeGravesCount = buf.readVarInt();
                    int usedChunkAnchors = buf.readVarInt();
                    int maxChunkAnchors = buf.readVarInt();
                    int ownedPadlocksCount = buf.readVarInt();

                    String customTitle = buf.readUtf(32);
                    int titleColorRgb = buf.readInt();
                    boolean titleVisible = buf.readBoolean();

                    boolean inClan = buf.readBoolean();
                    boolean isClanLeader = buf.readBoolean();
                    String clanName = buf.readUtf(32);
                    String clanTag = buf.readUtf(12);
                    int clanColorRgb = buf.readInt();
                    int mCount = buf.readVarInt();
                    List<ClanMemberInfo> clanMembers = new ArrayList<>(mCount);
                    for (int i = 0; i < mCount; i++) {
                        clanMembers.add(new ClanMemberInfo(buf.readUtf(40), buf.readUtf(32), buf.readBoolean(), buf.readBoolean()));
                    }
                    String pendingClanInviteName = buf.readUtf(32);
                    String pendingClanInviter = buf.readUtf(32);

                    String incomingTpaFromName = buf.readUtf(32);
                    String incomingDuelFromName = buf.readUtf(32);
                    int incomingDuelPrizeCoins = buf.readVarInt();
                    boolean inActiveDuel = buf.readBoolean();
                    String activeDuelOpponentName = buf.readUtf(32);

                    int opCount = buf.readVarInt();
                    List<OnlinePlayerInfo> onlinePlayers = new ArrayList<>(opCount);
                    for (int i = 0; i < opCount; i++) {
                        onlinePlayers.add(new OnlinePlayerInfo(
                                buf.readUtf(40), buf.readUtf(32), buf.readBoolean(), buf.readBoolean(),
                                buf.readUtf(12), buf.readBoolean()));
                    }

                    return new SyncSocialPayload(
                            openScreen, initialTab, isAdmin, coinBalance, titleTicketCount,
                            pvpEnabled, afkShieldEnabled, currentlyAfk, smartMobGriefControl,
                            activeGravesCount, usedChunkAnchors, maxChunkAnchors, ownedPadlocksCount,
                            customTitle, titleColorRgb, titleVisible,
                            inClan, isClanLeader, clanName, clanTag, clanColorRgb, clanMembers,
                            pendingClanInviteName, pendingClanInviter,
                            incomingTpaFromName, incomingDuelFromName, incomingDuelPrizeCoins,
                            inActiveDuel, activeDuelOpponentName, onlinePlayers);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SocialActionPayload(int action, String arg1, String arg2, int intArg) implements CustomPacketPayload {
        public static final Type<SocialActionPayload> TYPE = new Type<>(BackpackMod.id("social_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SocialActionPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.arg1 == null ? "" : p.arg1, 128);
                    buf.writeUtf(p.arg2 == null ? "" : p.arg2, 64);
                    buf.writeInt(p.intArg);
                },
                buf -> new SocialActionPayload(buf.readVarInt(), buf.readUtf(128), buf.readUtf(64), buf.readInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private PixelSocialPayloads() {}
}
