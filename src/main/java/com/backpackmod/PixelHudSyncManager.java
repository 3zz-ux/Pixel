package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side broadcaster for Pixel HUD Pro:
 * - Periodically syncs territory, PvP state, clanmates, active duel opponent, nearby padlocks, and online badges.
 * - Pushes instant Pixel Toast notification cards for Clan invites, TPA requests, 1v1 Duels, and Market sales.
 */
public final class PixelHudSyncManager {
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        if (online.isEmpty()) return;

        // Build shared online player badge list once per sync tick
        List<PixelHudPayloads.PlayerHudInfo> playerInfos = new ArrayList<>(online.size());
        for (ServerPlayer op : online) {
            String u = op.getStringUUID();
            ClanManager.Clan clan = ClanManager.getClanForPlayer(u);
            PixelSocialManager.PlayerPrefs prefs = PixelSocialManager.prefs(u);
            playerInfos.add(new PixelHudPayloads.PlayerHudInfo(
                    u,
                    clan != null && clan.tag != null ? clan.tag : "",
                    clan != null ? clan.colorRgb : 0x38BDF8,
                    prefs.customTitle != null ? prefs.customTitle : "",
                    prefs.titleColorRgb,
                    prefs.pvpEnabled
            ));
        }

        for (ServerPlayer sp : online) {
            syncOne(sp, playerInfos);
        }
    }

    public static void syncForPlayer(ServerPlayer sp) {
        if (sp == null || sp.level().getServer() == null) return;
        List<ServerPlayer> online = sp.level().getServer().getPlayerList().getPlayers();
        List<PixelHudPayloads.PlayerHudInfo> playerInfos = new ArrayList<>(online.size());
        for (ServerPlayer op : online) {
            String u = op.getStringUUID();
            ClanManager.Clan clan = ClanManager.getClanForPlayer(u);
            PixelSocialManager.PlayerPrefs prefs = PixelSocialManager.prefs(u);
            playerInfos.add(new PixelHudPayloads.PlayerHudInfo(
                    u,
                    clan != null && clan.tag != null ? clan.tag : "",
                    clan != null ? clan.colorRgb : 0x38BDF8,
                    prefs.customTitle != null ? prefs.customTitle : "",
                    prefs.titleColorRgb,
                    prefs.pvpEnabled
            ));
        }
        syncOne(sp, playerInfos);
    }

    private static void syncOne(ServerPlayer sp, List<PixelHudPayloads.PlayerHudInfo> playerInfos) {
        String uuid = sp.getStringUUID();
        String safeLabel = ProtectedStructureManager.getSafeZoneLabel(sp.level(), sp.blockPosition());
        ClaimManager.ClaimProfile claim = ClaimManager.getOwnerAt(sp.level(), sp.blockPosition());
        String terrName = "";
        int terrKind = PixelHudPayloads.TERR_WILD;
        if (safeLabel != null) {
            terrName = safeLabel;
            terrKind = PixelHudPayloads.TERR_SPAWN;
        } else if (claim != null) {
            if (uuid.equals(claim.ownerUuid)) {
                terrName = claim.ownerName != null ? claim.ownerName : sp.getName().getString();
                terrKind = PixelHudPayloads.TERR_OWN;
            } else if ((claim.trusted != null && claim.trusted.containsKey(uuid))
                    || ClanManager.areSameClan(uuid, claim.ownerUuid)) {
                ClanManager.Clan ownerClan = ClanManager.getClanForPlayer(claim.ownerUuid);
                terrName = (ownerClan != null && ownerClan.name != null && !ownerClan.name.isBlank())
                        ? ownerClan.name
                        : (claim.ownerName != null ? claim.ownerName : "Clan");
                terrKind = PixelHudPayloads.TERR_TRUSTED;
            } else {
                terrName = claim.ownerName != null ? claim.ownerName : "Claimed";
                terrKind = PixelHudPayloads.TERR_OTHER;
            }
        }

        boolean selfPvp = PixelSocialManager.prefs(uuid).pvpEnabled;
        String duelOpp = PixelSocialManager.getActiveDuelOpponentUuid(sp.getUUID());

        List<String> clanMembers = new ArrayList<>();
        ClanManager.Clan myClan = ClanManager.getClanForPlayer(uuid);
        if (myClan != null && myClan.members != null) {
            clanMembers.addAll(myClan.members.keySet());
        }

        List<PixelHudPayloads.PadlockHint> locks = PadlockManager.getNearbyLocks(sp.level(), sp.blockPosition(), 12);

        ServerPlayNetworking.send(sp, new PixelHudPayloads.SyncHudStatePayload(
                terrName, terrKind, selfPvp, duelOpp, clanMembers, playerInfos, locks));
    }

    public static void sendToast(ServerPlayer sp, int kind, String titleKey, String bodyKey,
                                 String arg1, String arg2, String iconItemId) {
        if (sp == null) return;
        ServerPlayNetworking.send(sp, new PixelHudPayloads.PixelToastPayload(
                kind,
                titleKey == null ? "" : titleKey,
                bodyKey == null ? "" : bodyKey,
                arg1 == null ? "" : arg1,
                arg2 == null ? "" : arg2,
                iconItemId == null ? "" : iconItemId
        ));
    }

    private PixelHudSyncManager() {}
}
