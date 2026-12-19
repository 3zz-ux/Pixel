package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted Pixel Clans system:
 * - Players create clans with custom name, short tag (2-5 chars), and signature color.
 * - Clan members automatically share Pixel Land Claims, Chunk Anchors, and friendly-fire protection.
 * - Includes invite/accept/decline, leave/kick/disband, and dedicated Clan Chat.
 */
public final class ClanManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int MAX_MEMBERS = 16;

    public static final int[] CLAN_COLORS = {
            0xF2C14E, // Pixel Gold
            0x38BDF8, // Pixel Cyan
            0x34D399, // Emerald
            0xF43F5E, // Crimson
            0xC084FC, // Amethyst
            0xFB923C, // Orange
            0x60A5FA, // Royal Blue
            0xA3E635  // Lime
    };

    public static final class Clan {
        public String id;
        public String name;
        public String tag;
        public int colorRgb = 0x38BDF8;
        public String leaderUuid;
        public String leaderName;
        public Map<String, String> members = new LinkedHashMap<>(); // uuid -> cached name
        public long createdMs;
    }

    public record PendingInvite(String clanId, String clanName, String inviterName, long expiresAtMs) {}

    private static final class Persisted {
        public Map<String, Clan> clans = new LinkedHashMap<>();
    }

    private static final Map<String, Clan> CLANS = new ConcurrentHashMap<>();
    private static final Map<String, String> PLAYER_TO_CLAN = new ConcurrentHashMap<>();
    private static final Map<String, PendingInvite> PENDING_INVITES = new ConcurrentHashMap<>(); // targetUuid -> invite
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_clans.json");
        CLANS.clear();
        PLAYER_TO_CLAN.clear();
        PENDING_INVITES.clear();
        if (saveFile == null || !Files.exists(saveFile)) return;
        try {
            Persisted p = GSON.fromJson(Files.readString(saveFile), Persisted.class);
            if (p != null && p.clans != null) {
                for (Clan c : p.clans.values()) {
                    if (c == null || c.id == null || c.leaderUuid == null) continue;
                    if (c.members == null) c.members = new LinkedHashMap<>();
                    c.members.putIfAbsent(c.leaderUuid, c.leaderName != null ? c.leaderName : "Leader");
                    CLANS.put(c.id, c);
                    for (String mUuid : c.members.keySet()) {
                        PLAYER_TO_CLAN.put(mUuid, c.id);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static synchronized void save() {
        if (saveFile == null) return;
        try {
            Files.createDirectories(saveFile.getParent());
            Persisted p = new Persisted();
            p.clans = new LinkedHashMap<>(CLANS);
            Files.writeString(saveFile, GSON.toJson(p));
        } catch (IOException ignored) {
        }
    }

    public static Clan getClanForPlayer(String playerUuid) {
        if (playerUuid == null) return null;
        String cid = PLAYER_TO_CLAN.get(playerUuid);
        return cid != null ? CLANS.get(cid) : null;
    }

    public static boolean areSameClan(String uuidA, String uuidB) {
        if (uuidA == null || uuidB == null) return false;
        if (uuidA.equals(uuidB)) return true;
        String ca = PLAYER_TO_CLAN.get(uuidA);
        return ca != null && ca.equals(PLAYER_TO_CLAN.get(uuidB));
    }

    public static PendingInvite getPendingInvite(String playerUuid) {
        PendingInvite inv = PENDING_INVITES.get(playerUuid);
        if (inv != null && System.currentTimeMillis() > inv.expiresAtMs()) {
            PENDING_INVITES.remove(playerUuid);
            return null;
        }
        return inv;
    }

    public static synchronized boolean createClan(ServerPlayer sp, String rawName, String rawTag, int colorRgb) {
        String uuid = sp.getStringUUID();
        if (PLAYER_TO_CLAN.containsKey(uuid)) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_already_in").withStyle(ChatFormatting.RED));
            return false;
        }
        String name = sanitize(rawName, 18);
        String tag = sanitize(rawTag, 5).toUpperCase(Locale.ROOT);
        if (name.length() < 2 || tag.length() < 2) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_invalid_input").withStyle(ChatFormatting.RED));
            return false;
        }
        for (Clan existing : CLANS.values()) {
            if (existing.name.equalsIgnoreCase(name) || existing.tag.equalsIgnoreCase(tag)) {
                sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_taken").withStyle(ChatFormatting.RED));
                return false;
            }
        }

        Clan c = new Clan();
        c.id = UUID.randomUUID().toString().substring(0, 8);
        c.name = name;
        c.tag = tag;
        c.colorRgb = colorRgb & 0xFFFFFF;
        c.leaderUuid = uuid;
        c.leaderName = sp.getName().getString();
        c.members.put(uuid, c.leaderName);
        c.createdMs = System.currentTimeMillis();

        CLANS.put(c.id, c);
        PLAYER_TO_CLAN.put(uuid, c.id);
        save();

        PixelSocialManager.refreshPlayerName(sp);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.1f);
        sp.sendSystemMessage(Component.translatable("message.backpackmod.clan_created", c.name, c.tag)
                .withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static synchronized boolean invitePlayer(ServerPlayer inviter, ServerPlayer target) {
        Clan c = getClanForPlayer(inviter.getStringUUID());
        if (c == null) {
            inviter.sendOverlayMessage(Component.translatable("message.backpackmod.clan_not_in").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!c.leaderUuid.equals(inviter.getStringUUID())) {
            inviter.sendOverlayMessage(Component.translatable("message.backpackmod.clan_leader_only").withStyle(ChatFormatting.RED));
            return false;
        }
        if (target == null || target.getUUID().equals(inviter.getUUID())) return false;
        if (PLAYER_TO_CLAN.containsKey(target.getStringUUID())) {
            inviter.sendOverlayMessage(Component.translatable("message.backpackmod.clan_target_has_clan", target.getName().getString())
                    .withStyle(ChatFormatting.YELLOW));
            return false;
        }
        if (c.members.size() >= MAX_MEMBERS) {
            inviter.sendOverlayMessage(Component.translatable("message.backpackmod.clan_full", MAX_MEMBERS)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        PENDING_INVITES.put(target.getStringUUID(),
                new PendingInvite(c.id, c.name, inviter.getName().getString(), System.currentTimeMillis() + 120_000L));
        inviter.sendOverlayMessage(Component.translatable("message.backpackmod.clan_invited", target.getName().getString())
                .withStyle(ChatFormatting.GREEN));
        target.sendSystemMessage(Component.translatable("message.backpackmod.clan_invite_received",
                c.name, inviter.getName().getString()).withStyle(ChatFormatting.AQUA));
        PixelHudSyncManager.sendToast(target, PixelHudPayloads.TOAST_CLAN,
                "gui.backpackmod.toast_clan_title", "gui.backpackmod.toast_clan_body",
                c.name, inviter.getName().getString(), "minecraft:shield");
        target.level().playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.65f, 1.25f);
        return true;
    }

    public static synchronized boolean acceptInvite(ServerPlayer sp) {
        String uuid = sp.getStringUUID();
        PendingInvite inv = getPendingInvite(uuid);
        if (inv == null) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_no_invite").withStyle(ChatFormatting.YELLOW));
            return false;
        }
        if (PLAYER_TO_CLAN.containsKey(uuid)) {
            PENDING_INVITES.remove(uuid);
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_already_in").withStyle(ChatFormatting.RED));
            return false;
        }
        Clan c = CLANS.get(inv.clanId());
        PENDING_INVITES.remove(uuid);
        if (c == null || c.members.size() >= MAX_MEMBERS) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_no_invite").withStyle(ChatFormatting.RED));
            return false;
        }

        c.members.put(uuid, sp.getName().getString());
        PLAYER_TO_CLAN.put(uuid, c.id);
        save();

        PixelSocialManager.refreshPlayerName(sp);
        ChunkAnchorManager.reconcileForcedChunks(sp.level().getServer());
        broadcastToClan(sp.level().getServer(), c,
                Component.translatable("message.backpackmod.clan_joined", sp.getName().getString(), c.name)
                        .withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static synchronized void declineInvite(ServerPlayer sp) {
        PENDING_INVITES.remove(sp.getStringUUID());
        sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_invite_declined").withStyle(ChatFormatting.GRAY));
    }

    public static synchronized boolean leaveOrDisband(ServerPlayer sp) {
        String uuid = sp.getStringUUID();
        Clan c = getClanForPlayer(uuid);
        if (c == null) return false;
        MinecraftServer server = sp.level().getServer();

        if (c.leaderUuid.equals(uuid)) {
            // Disband clan
            List<String> memberUuids = new ArrayList<>(c.members.keySet());
            CLANS.remove(c.id);
            for (String m : memberUuids) {
                PLAYER_TO_CLAN.remove(m);
            }
            save();
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (memberUuids.contains(online.getStringUUID())) {
                    PixelSocialManager.refreshPlayerName(online);
                    online.sendSystemMessage(Component.translatable("message.backpackmod.clan_disbanded", c.name)
                            .withStyle(ChatFormatting.RED));
                }
            }
        } else {
            c.members.remove(uuid);
            PLAYER_TO_CLAN.remove(uuid);
            save();
            PixelSocialManager.refreshPlayerName(sp);
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.clan_left", c.name).withStyle(ChatFormatting.YELLOW));
            broadcastToClan(server, c,
                    Component.translatable("message.backpackmod.clan_member_left", sp.getName().getString())
                            .withStyle(ChatFormatting.YELLOW));
        }
        ChunkAnchorManager.reconcileForcedChunks(server);
        return true;
    }

    public static synchronized boolean kickMember(ServerPlayer leader, String targetUuid) {
        Clan c = getClanForPlayer(leader.getStringUUID());
        if (c == null || !c.leaderUuid.equals(leader.getStringUUID())) return false;
        if (targetUuid == null || targetUuid.equals(leader.getStringUUID())) return false;
        String removedName = c.members.remove(targetUuid);
        if (removedName == null) return false;
        PLAYER_TO_CLAN.remove(targetUuid);
        save();

        MinecraftServer server = leader.level().getServer();
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (online.getStringUUID().equals(targetUuid)) {
                PixelSocialManager.refreshPlayerName(online);
                online.sendSystemMessage(Component.translatable("message.backpackmod.clan_kicked", c.name)
                        .withStyle(ChatFormatting.RED));
            }
        }
        leader.sendOverlayMessage(Component.translatable("message.backpackmod.clan_kicked_ok", removedName)
                .withStyle(ChatFormatting.YELLOW));
        ChunkAnchorManager.reconcileForcedChunks(server);
        return true;
    }

    public static void sendClanChat(ServerPlayer sender, String message) {
        Clan c = getClanForPlayer(sender.getStringUUID());
        if (c == null) {
            sender.sendOverlayMessage(Component.translatable("message.backpackmod.clan_not_in").withStyle(ChatFormatting.RED));
            return;
        }
        String clean = message == null ? "" : message.trim();
        if (clean.isEmpty()) return;
        MutableComponent line = Component.literal("[" + c.tag + "] ")
                .withStyle(s -> s.withColor(TextColor.fromRgb(c.colorRgb)).withBold(true))
                .append(Component.literal(sender.getName().getString() + ": ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(clean).withStyle(ChatFormatting.AQUA));
        broadcastToClan(sender.level().getServer(), c, line);
    }

    public static void broadcastToClan(MinecraftServer server, Clan c, Component msg) {
        if (server == null || c == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (c.members.containsKey(p.getStringUUID())) {
                p.sendSystemMessage(msg);
            }
        }
    }

    public static void updateMemberName(ServerPlayer sp) {
        Clan c = getClanForPlayer(sp.getStringUUID());
        if (c != null) {
            String cur = sp.getName().getString();
            c.members.put(sp.getStringUUID(), cur);
            if (c.leaderUuid.equals(sp.getStringUUID())) c.leaderName = cur;
        }
    }

    private static String sanitize(String raw, int maxLen) {
        if (raw == null) return "";
        String trimmed = raw.trim().replaceAll("[\\r\\n§]", "");
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private ClanManager() {}
}
