package com.backpackmod.client;

import com.backpackmod.PixelHudPayloads;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * Client-side live cache of server-synced HUD data (Territory, PvP, Clan, Duel, Online Player badges, Nearby Padlocks).
 */
public final class PixelHudState {
    private static boolean initialized = false;
    private static String territoryName = "";
    private static int territoryKind = PixelHudPayloads.TERR_WILD;
    private static boolean selfPvpEnabled = false;
    private static String activeDuelOpponentUuid = "";
    private static final Set<String> CLAN_MEMBERS = new HashSet<>();
    private static final Map<String, PixelHudPayloads.PlayerHudInfo> PLAYERS = new HashMap<>();
    private static final Map<Long, String> PADLOCKS = new HashMap<>();

    public static void applySync(PixelHudPayloads.SyncHudStatePayload p) {
        String prevTerr = territoryName;
        int prevKind = territoryKind;

        territoryName = p.territoryName() == null ? "" : p.territoryName();
        territoryKind = p.territoryKind();
        selfPvpEnabled = p.selfPvpEnabled();
        activeDuelOpponentUuid = p.activeDuelOpponentUuid() == null ? "" : p.activeDuelOpponentUuid();

        CLAN_MEMBERS.clear();
        CLAN_MEMBERS.addAll(p.clanMemberUuids());

        PLAYERS.clear();
        for (PixelHudPayloads.PlayerHudInfo info : p.players()) {
            PLAYERS.put(info.uuid(), info);
        }

        PADLOCKS.clear();
        for (PixelHudPayloads.PadlockHint hint : p.nearbyPadlocks()) {
            PADLOCKS.put(BlockPos.asLong(hint.x(), hint.y(), hint.z()), hint.ownerName());
        }

        // Fire a smooth Territory Toast when crossing into a new claimed area or leaving into Wilderness
        if (initialized && (territoryKind != prevKind || !territoryName.equals(prevTerr))) {
            PixelToastManager.pushTerritoryTransition(territoryKind, territoryName);
        }
        initialized = true;
    }

    public static void clear() {
        initialized = false;
        territoryName = "";
        territoryKind = PixelHudPayloads.TERR_WILD;
        selfPvpEnabled = false;
        activeDuelOpponentUuid = "";
        CLAN_MEMBERS.clear();
        PLAYERS.clear();
        PADLOCKS.clear();
    }

    public static String territoryName() { return territoryName; }
    public static int territoryKind() { return territoryKind; }
    public static boolean selfPvpEnabled() { return selfPvpEnabled; }
    public static String activeDuelOpponentUuid() { return activeDuelOpponentUuid; }
    public static boolean isClanmate(String uuid) { return uuid != null && CLAN_MEMBERS.contains(uuid); }
    public static boolean isDuelOpponent(String uuid) { return uuid != null && !activeDuelOpponentUuid.isEmpty() && activeDuelOpponentUuid.equals(uuid); }
    public static PixelHudPayloads.PlayerHudInfo playerInfo(String uuid) { return uuid == null ? null : PLAYERS.get(uuid); }
    public static Set<String> clanMembers() { return Collections.unmodifiableSet(CLAN_MEMBERS); }

    public static String getPadlockOwner(BlockPos pos) {
        return pos == null ? null : PADLOCKS.get(pos.asLong());
    }

    private PixelHudState() {}
}
