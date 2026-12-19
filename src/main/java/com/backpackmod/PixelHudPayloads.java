package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Lightweight S2C payloads powering Pixel HUD Pro:
 * - SyncHudStatePayload: live territory ownership, PvP status, clanmates, duel opponent, nearby padlocks, and online player badges.
 * - PixelToastPayload: sleek slide-in notification cards for Clan invites, TPA, Duels, Market sales, and Territory events.
 */
public final class PixelHudPayloads {
    public static final int TERR_WILD = 0;
    public static final int TERR_OWN = 1;
    public static final int TERR_TRUSTED = 2;
    public static final int TERR_OTHER = 3;
    public static final int TERR_SPAWN = 4;

    public static final int TOAST_INFO = 0;
    public static final int TOAST_CLAN = 1;
    public static final int TOAST_TPA = 2;
    public static final int TOAST_DUEL = 3;
    public static final int TOAST_MARKET = 4;
    public static final int TOAST_CLAIM = 5;

    public record PlayerHudInfo(
            String uuid,
            String clanTag,
            int clanColor,
            String title,
            int titleColor,
            boolean pvpEnabled
    ) {}

    public record PadlockHint(int x, int y, int z, String ownerName) {}

    public record SyncHudStatePayload(
            String territoryName,
            int territoryKind,
            boolean selfPvpEnabled,
            String activeDuelOpponentUuid,
            List<String> clanMemberUuids,
            List<PlayerHudInfo> players,
            List<PadlockHint> nearbyPadlocks
    ) implements CustomPacketPayload {
        public static final Type<SyncHudStatePayload> TYPE = new Type<>(BackpackMod.id("sync_hud_state"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncHudStatePayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeUtf(p.territoryName(), 64);
                    buf.writeVarInt(p.territoryKind());
                    buf.writeBoolean(p.selfPvpEnabled());
                    buf.writeUtf(p.activeDuelOpponentUuid(), 40);
                    buf.writeVarInt(p.clanMemberUuids().size());
                    for (String u : p.clanMemberUuids()) buf.writeUtf(u, 40);
                    buf.writeVarInt(p.players().size());
                    for (PlayerHudInfo pi : p.players()) {
                        buf.writeUtf(pi.uuid(), 40);
                        buf.writeUtf(pi.clanTag(), 16);
                        buf.writeInt(pi.clanColor());
                        buf.writeUtf(pi.title(), 32);
                        buf.writeInt(pi.titleColor());
                        buf.writeBoolean(pi.pvpEnabled());
                    }
                    buf.writeVarInt(p.nearbyPadlocks().size());
                    for (PadlockHint ph : p.nearbyPadlocks()) {
                        buf.writeVarInt(ph.x());
                        buf.writeVarInt(ph.y());
                        buf.writeVarInt(ph.z());
                        buf.writeUtf(ph.ownerName(), 32);
                    }
                },
                buf -> {
                    String terrName = buf.readUtf(64);
                    int terrKind = buf.readVarInt();
                    boolean pvp = buf.readBoolean();
                    String duelOpp = buf.readUtf(40);
                    int cn = buf.readVarInt();
                    List<String> clanIds = new ArrayList<>(cn);
                    for (int i = 0; i < cn; i++) clanIds.add(buf.readUtf(40));
                    int pn = buf.readVarInt();
                    List<PlayerHudInfo> players = new ArrayList<>(pn);
                    for (int i = 0; i < pn; i++) {
                        players.add(new PlayerHudInfo(
                                buf.readUtf(40),
                                buf.readUtf(16),
                                buf.readInt(),
                                buf.readUtf(32),
                                buf.readInt(),
                                buf.readBoolean()
                        ));
                    }
                    int ln = buf.readVarInt();
                    List<PadlockHint> locks = new ArrayList<>(ln);
                    for (int i = 0; i < ln; i++) {
                        locks.add(new PadlockHint(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(32)));
                    }
                    return new SyncHudStatePayload(terrName, terrKind, pvp, duelOpp, clanIds, players, locks);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PixelToastPayload(
            int kind,
            String titleKey,
            String bodyKey,
            String arg1,
            String arg2,
            String iconItemId
    ) implements CustomPacketPayload {
        public static final Type<PixelToastPayload> TYPE = new Type<>(BackpackMod.id("pixel_toast"));

        public static final StreamCodec<RegistryFriendlyByteBuf, PixelToastPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.kind());
                    buf.writeUtf(p.titleKey(), 96);
                    buf.writeUtf(p.bodyKey(), 128);
                    buf.writeUtf(p.arg1(), 64);
                    buf.writeUtf(p.arg2(), 64);
                    buf.writeUtf(p.iconItemId(), 64);
                },
                buf -> new PixelToastPayload(
                        buf.readVarInt(),
                        buf.readUtf(96),
                        buf.readUtf(128),
                        buf.readUtf(64),
                        buf.readUtf(64),
                        buf.readUtf(64)
                )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private PixelHudPayloads() {}
}
