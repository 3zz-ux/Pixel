package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

/**
 * Unified server manager for:
 * - Per-player Pixel Settings: PvP Toggle (with 15s combat lock), Smart AFK Shield, Custom Pixel Titles.
 * - Pixel TPA (safe cross-dimension teleport requests with accept/decline & cooldown).
 * - Pixel Safe 1v1 Duel: Optional challenger-only Pixel Coin prize (ZERO gambling!), zero item loss,
 *   and strict 1v1 isolation so no third player can interfere even with PvP ON.
 */
public final class PixelSocialManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long COMBAT_LOCK_MS = 15_000L;
    private static final long TPA_EXPIRE_MS = 60_000L;
    private static final long TPA_COOLDOWN_MS = 10_000L;
    private static final long DUEL_INVITE_EXPIRE_MS = 60_000L;
    private static final long DUEL_MAX_DURATION_MS = 300_000L;

    public static final int[] TITLE_COLORS = {
            0xF2C14E, // Pixel Gold
            0x38BDF8, // Pixel Cyan
            0x34D399, // Emerald
            0xC084FC, // Royal Amethyst
            0xF43F5E, // Crimson
            0xFB923C, // Sunset Orange
            0xF472B6, // Sakura Pink
            0xA3E635, // Lime
            0x60A5FA, // Sky Blue
            0xF8FAFC  // Pure White
    };

    public static final class PlayerPrefs {
        public boolean pvpEnabled = false;
        public boolean afkShieldEnabled = true;
        public String customTitle = "";
        public int titleColorRgb = 0xF2C14E;
        public boolean titleVisible = true;
    }

    private static final class Persisted {
        public Map<String, PlayerPrefs> players = new LinkedHashMap<>();
    }

    private record ReturnPoint(String dimId, double x, double y, double z, float yRot, float xRot) {}
    private record TpaRequest(UUID requesterUuid, String requesterName, long expiresAtMs) {}
    private record DuelRequest(UUID challengerUuid, String challengerName, int prizeCoins, long expiresAtMs) {}
    private record ActiveDuel(UUID challengerUuid, String challengerName, UUID opponentUuid, String opponentName,
                              int escrowedPrizeCoins, long fightStartsAtMs, long endsAtMs,
                              ReturnPoint challengerReturn, ReturnPoint opponentReturn, boolean inSpawnArena) {
        boolean involves(UUID u) { return challengerUuid.equals(u) || opponentUuid.equals(u); }
        UUID other(UUID u) { return challengerUuid.equals(u) ? opponentUuid : challengerUuid; }
    }

    private static final class AfkTrack {
        double x, y, z;
        float yRot, xRot;
        long lastActivityMs;
        boolean afk;
    }

    private static final Map<String, PlayerPrefs> PREFS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COMBAT_UNTIL_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, TpaRequest> PENDING_TPA = new ConcurrentHashMap<>(); // target -> req
    private static final Map<UUID, Long> TPA_COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, DuelRequest> PENDING_DUEL = new ConcurrentHashMap<>(); // target -> req
    private static final Map<UUID, ActiveDuel> ACTIVE_DUELS = new ConcurrentHashMap<>(); // both participants -> duel
    private static final Map<UUID, AfkTrack> AFK_STATE = new ConcurrentHashMap<>();
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_players.json");
        PREFS.clear();
        COMBAT_UNTIL_MS.clear();
        PENDING_TPA.clear();
        TPA_COOLDOWN_UNTIL.clear();
        PENDING_DUEL.clear();
        ACTIVE_DUELS.clear();
        AFK_STATE.clear();
        if (saveFile == null || !Files.exists(saveFile)) return;
        try {
            Persisted p = GSON.fromJson(Files.readString(saveFile), Persisted.class);
            if (p != null && p.players != null) {
                for (Map.Entry<String, PlayerPrefs> e : p.players.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null) {
                        if (e.getValue().customTitle == null) e.getValue().customTitle = "";
                        PREFS.put(e.getKey(), e.getValue());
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
            p.players = new LinkedHashMap<>(PREFS);
            Files.writeString(saveFile, GSON.toJson(p));
        } catch (IOException ignored) {
        }
    }

    public static PlayerPrefs prefs(String uuid) {
        return PREFS.computeIfAbsent(uuid, k -> new PlayerPrefs());
    }

    public static boolean isAfk(UUID uuid) {
        AfkTrack tr = AFK_STATE.get(uuid);
        return tr != null && tr.afk;
    }

    public static boolean isInActiveDuel(UUID uuid) {
        return uuid != null && ACTIVE_DUELS.containsKey(uuid);
    }

    public static String getActiveDuelOpponentUuid(UUID uuid) {
        if (uuid == null) return "";
        ActiveDuel d = ACTIVE_DUELS.get(uuid);
        if (d == null) return "";
        UUID opp = d.other(uuid);
        return opp == null ? "" : opp.toString();
    }

    public static void markActivity(ServerPlayer sp) {
        if (sp == null) return;
        AfkTrack tr = AFK_STATE.computeIfAbsent(sp.getUUID(), k -> new AfkTrack());
        tr.x = sp.getX();
        tr.y = sp.getY();
        tr.z = sp.getZ();
        tr.yRot = sp.getYRot();
        tr.xRot = sp.getXRot();
        tr.lastActivityMs = System.currentTimeMillis();
        if (tr.afk) {
            tr.afk = false;
            refreshPlayerName(sp);
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.afk_off").withStyle(ChatFormatting.GREEN));
        }
    }

    public static void onPlayerJoin(ServerPlayer sp) {
        ClanManager.updateMemberName(sp);
        markActivity(sp);
        refreshPlayerName(sp);
        ChunkAnchorManager.reconcileForcedChunks(sp.level().getServer());
    }

    public static void onPlayerDisconnect(ServerPlayer sp) {
        UUID u = sp.getUUID();
        COMBAT_UNTIL_MS.remove(u);
        PENDING_TPA.remove(u);
        TPA_COOLDOWN_UNTIL.remove(u);
        PENDING_DUEL.remove(u);
        AFK_STATE.remove(u);
        // Resolve any active duel safely (disconnecting player forfeits cleanly)
        ActiveDuel duel = ACTIVE_DUELS.get(u);
        if (duel != null) {
            UUID winnerUuid = duel.other(u);
            finishDuel(sp.level().getServer(), duel, winnerUuid);
        }
        ChunkAnchorManager.reconcileForcedChunks(sp.level().getServer());
    }

    public static void shutdown(MinecraftServer server) {
        // Refund any escrowed duel coins before server stops
        Set<ActiveDuel> unique = new HashSet<>(ACTIVE_DUELS.values());
        ACTIVE_DUELS.clear();
        for (ActiveDuel d : unique) {
            if (d.escrowedPrizeCoins() > 0) {
                ServerPlayer challenger = server.getPlayerList().getPlayer(d.challengerUuid());
                if (challenger != null) {
                    PixelShopCatalog.giveOrDrop(challenger, ModRegistry.GOLD_COIN, d.escrowedPrizeCoins());
                }
            }
        }
        save();
    }

    // ==================== DAMAGE & DUEL PROTECTION HOOKS ====================

    /**
     * Master damage gate invoked from ServerLivingEntityEvents.ALLOW_DAMAGE:
     * 1. Enforces strict 1v1 Duel isolation (NO outsider can hurt duelists, duelists only hurt each other).
     * 2. Enforces Smart AFK Shield (AFK players are immune to mobs & players).
     * 3. Enforces Clan Friendly-Fire protection & PvP Toggle (BOTH players must have PvP ON).
     */
    public static boolean allowDamage(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source) {
        if (victim == null) return true;
        UUID vUuid = victim.getUUID();
        ServerPlayer attacker = extractPlayerAttacker(source);

        // 1. Active Duel strict isolation (takes precedence over PvP toggle!)
        ActiveDuel vDuel = ACTIVE_DUELS.get(vUuid);
        ActiveDuel aDuel = attacker != null ? ACTIVE_DUELS.get(attacker.getUUID()) : null;
        if (vDuel != null || aDuel != null) {
            ActiveDuel active = vDuel != null ? vDuel : aDuel;
            if (System.currentTimeMillis() < active.fightStartsAtMs()) {
                return false; // Hold damage cleanly during 3..2..1 arena countdown!
            }
            if (attacker == null) {
                return true;
            }
            if (vDuel != null && vDuel == aDuel && !vUuid.equals(attacker.getUUID())) {
                return true; // The two duelists fighting each other!
            }
            attacker.sendOverlayMessage(Component.translatable("message.backpackmod.duel_isolated")
                    .withStyle(ChatFormatting.RED));
            return false; // Third-party interference blocked!
        }

        // 2. Smart AFK Shield
        if (isAfk(vUuid) && prefs(victim.getStringUUID()).afkShieldEnabled) {
            if (attacker != null) {
                attacker.sendOverlayMessage(Component.translatable("message.backpackmod.afk_protected", victim.getName().getString())
                        .withStyle(ChatFormatting.YELLOW));
            }
            return false;
        }

        // 3. Player vs Player checks (Clan friendly fire + PvP Toggle)
        if (attacker != null && !attacker.getUUID().equals(vUuid)) {
            if (ClanManager.areSameClan(attacker.getStringUUID(), victim.getStringUUID())) {
                attacker.sendOverlayMessage(Component.translatable("message.backpackmod.pvp_same_clan")
                        .withStyle(ChatFormatting.AQUA));
                return false;
            }
            boolean aPvp = prefs(attacker.getStringUUID()).pvpEnabled;
            boolean vPvp = prefs(victim.getStringUUID()).pvpEnabled;
            if (!aPvp) {
                attacker.sendOverlayMessage(Component.translatable("message.backpackmod.pvp_self_off")
                        .withStyle(ChatFormatting.YELLOW));
                return false;
            }
            if (!vPvp) {
                attacker.sendOverlayMessage(Component.translatable("message.backpackmod.pvp_target_off", victim.getName().getString())
                        .withStyle(ChatFormatting.YELLOW));
                return false;
            }
            // Mark both in combat for 15 seconds so nobody disables PvP mid-fight
            long until = System.currentTimeMillis() + COMBAT_LOCK_MS;
            COMBAT_UNTIL_MS.put(attacker.getUUID(), until);
            COMBAT_UNTIL_MS.put(vUuid, until);
            markActivity(attacker);
            markActivity(victim);
        }

        return true;
    }

    /**
     * Intercepts lethal hits during a Safe 1v1 Duel (ALLOW_DEATH):
     * Cancels death completely (ZERO item loss!) and awards the duel winner.
     */
    public static boolean allowDeath(ServerPlayer dying) {
        if (dying == null) return true;
        ActiveDuel duel = ACTIVE_DUELS.get(dying.getUUID());
        if (duel == null) return true;

        // Cancel death cleanly!
        dying.setHealth(dying.getMaxHealth());
        dying.getFoodData().setFoodLevel(20);
        dying.clearFire();
        dying.removeAllEffects();

        UUID winnerUuid = duel.other(dying.getUUID());
        finishDuel(dying.level().getServer(), duel, winnerUuid);
        return false;
    }

    private static ServerPlayer extractPlayerAttacker(net.minecraft.world.damagesource.DamageSource source) {
        if (source == null) return null;
        Entity direct = source.getDirectEntity();
        if (direct instanceof ServerPlayer sp) return sp;
        Entity owner = source.getEntity();
        if (owner instanceof ServerPlayer sp) return sp;
        if (direct instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer sp) return sp;
        return null;
    }

    // ==================== TICK: SMART AFK & DUEL TIMEOUTS ====================

    public static void tick(MinecraftServer server) {
        int t = server.getTickCount();
        long now = System.currentTimeMillis();

        // Check active duel countdowns & timeouts every second
        if (t % 20 == 0 && !ACTIVE_DUELS.isEmpty()) {
            Set<ActiveDuel> unique = new HashSet<>(ACTIVE_DUELS.values());
            for (ActiveDuel d : unique) {
                ServerPlayer ch = server.getPlayerList().getPlayer(d.challengerUuid());
                ServerPlayer op = server.getPlayerList().getPlayer(d.opponentUuid());
                long untilStart = d.fightStartsAtMs() - now;
                if (untilStart > 0) {
                    int sec = (int) Math.ceil(untilStart / 1000.0);
                    Component cd = Component.translatable("message.backpackmod.duel_countdown", sec)
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
                    if (ch != null) {
                        ch.sendOverlayMessage(cd);
                        ch.level().playSound(null, ch.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
                    }
                    if (op != null) {
                        op.sendOverlayMessage(cd);
                        op.level().playSound(null, op.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
                    }
                } else if (untilStart > -1000L) {
                    Component go = Component.translatable("message.backpackmod.duel_fight_go")
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
                    if (ch != null) {
                        ch.sendOverlayMessage(go);
                        ch.level().playSound(null, ch.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.55f, 1.25f);
                    }
                    if (op != null) {
                        op.sendOverlayMessage(go);
                        op.level().playSound(null, op.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.55f, 1.25f);
                    }
                }
                if (now >= d.endsAtMs()) {
                    // Timeout draw -> refund challenger & return both players cleanly
                    ACTIVE_DUELS.remove(d.challengerUuid());
                    ACTIVE_DUELS.remove(d.opponentUuid());
                    if (ch != null && d.escrowedPrizeCoins() > 0) {
                        PixelShopCatalog.giveOrDrop(ch, ModRegistry.GOLD_COIN, d.escrowedPrizeCoins());
                    }
                    if (d.inSpawnArena()) {
                        teleportBack(server, ch, d.challengerReturn());
                        teleportBack(server, op, d.opponentReturn());
                    }
                    Component msg = Component.translatable("message.backpackmod.duel_timeout", d.challengerName(), d.opponentName())
                            .withStyle(ChatFormatting.YELLOW);
                    if (ch != null) ch.sendSystemMessage(msg);
                    if (op != null) op.sendSystemMessage(msg);
                }
            }
        }

        // Smart AFK detection & mob target clearing every second
        if (t % 20 == 0) {
            long timeoutMs = ModConfig.get().afkTimeoutSeconds * 1000L;
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                AfkTrack tr = AFK_STATE.computeIfAbsent(sp.getUUID(), k -> {
                    AfkTrack n = new AfkTrack();
                    n.x = sp.getX(); n.y = sp.getY(); n.z = sp.getZ();
                    n.yRot = sp.getYRot(); n.xRot = sp.getXRot();
                    n.lastActivityMs = now;
                    return n;
                });

                boolean moved = Math.abs(sp.getX() - tr.x) > 0.05
                        || Math.abs(sp.getY() - tr.y) > 0.05
                        || Math.abs(sp.getZ() - tr.z) > 0.05
                        || Math.abs(sp.getYRot() - tr.yRot) > 1.5f
                        || Math.abs(sp.getXRot() - tr.xRot) > 1.5f;
                if (moved) {
                    tr.x = sp.getX(); tr.y = sp.getY(); tr.z = sp.getZ();
                    tr.yRot = sp.getYRot(); tr.xRot = sp.getXRot();
                    tr.lastActivityMs = now;
                    if (tr.afk) {
                        tr.afk = false;
                        refreshPlayerName(sp);
                        sp.sendOverlayMessage(Component.translatable("message.backpackmod.afk_off").withStyle(ChatFormatting.GREEN));
                    }
                } else if (!tr.afk
                        && prefs(sp.getStringUUID()).afkShieldEnabled
                        && !isInActiveDuel(sp.getUUID())
                        && now >= COMBAT_UNTIL_MS.getOrDefault(sp.getUUID(), 0L)
                        && (now - tr.lastActivityMs) >= timeoutMs) {
                    tr.afk = true;
                    refreshPlayerName(sp);
                    sp.sendSystemMessage(Component.translatable("message.backpackmod.afk_on").withStyle(ChatFormatting.AQUA));
                }

                // Clear nearby hostile mob targeting on AFK players so mobs ignore them safely
                if (tr.afk && prefs(sp.getStringUUID()).afkShieldEnabled) {
                    AABB box = sp.getBoundingBox().inflate(20.0);
                    for (Mob mob : sp.level().getEntitiesOfClass(Mob.class, box)) {
                        if (mob.getTarget() == sp) {
                            mob.setTarget(null);
                        }
                    }
                }
            }
        }
    }

    // ==================== TPA SYSTEM ====================

    public static void sendTpa(ServerPlayer sender, ServerPlayer target) {
        if (sender == null || target == null || sender.getUUID().equals(target.getUUID())) return;
        long now = System.currentTimeMillis();
        long cd = TPA_COOLDOWN_UNTIL.getOrDefault(sender.getUUID(), 0L);
        if (now < cd) {
            long sec = Math.max(1, (cd - now + 999) / 1000);
            sender.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_cooldown", sec).withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (isInActiveDuel(sender.getUUID()) || isInActiveDuel(target.getUUID())) {
            sender.sendOverlayMessage(Component.translatable("message.backpackmod.duel_busy").withStyle(ChatFormatting.RED));
            return;
        }
        PENDING_TPA.put(target.getUUID(), new TpaRequest(sender.getUUID(), sender.getName().getString(), now + TPA_EXPIRE_MS));
        sender.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_sent", target.getName().getString())
                .withStyle(ChatFormatting.AQUA));
        target.sendSystemMessage(Component.translatable("message.backpackmod.tpa_received", sender.getName().getString())
                .withStyle(ChatFormatting.GOLD));
        PixelHudSyncManager.sendToast(target, PixelHudPayloads.TOAST_TPA,
                "gui.backpackmod.toast_tpa_title", "gui.backpackmod.toast_tpa_body",
                sender.getName().getString(), "", "minecraft:ender_pearl");
        target.level().playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.3f);
    }

    public static void acceptTpa(ServerPlayer target) {
        TpaRequest req = PENDING_TPA.remove(target.getUUID());
        if (req == null || System.currentTimeMillis() > req.expiresAtMs()) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_none").withStyle(ChatFormatting.YELLOW));
            return;
        }
        ServerPlayer requester = target.level().getServer().getPlayerList().getPlayer(req.requesterUuid());
        if (requester == null) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.player_offline").withStyle(ChatFormatting.RED));
            return;
        }
        if (isInActiveDuel(requester.getUUID()) || isInActiveDuel(target.getUUID())) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.duel_busy").withStyle(ChatFormatting.RED));
            return;
        }

        ServerLevel destLevel = target.level();
        requester.teleportTo(destLevel, target.getX(), target.getY() + 0.1, target.getZ(), Set.of(), target.getYRot(), target.getXRot(), false);
        destLevel.sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + 1.0, target.getZ(), 28, 0.4, 0.7, 0.4, 0.12);
        destLevel.playSound(null, target.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.15f);

        TPA_COOLDOWN_UNTIL.put(requester.getUUID(), System.currentTimeMillis() + TPA_COOLDOWN_MS);
        requester.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_accepted_sender", target.getName().getString())
                .withStyle(ChatFormatting.GREEN));
        target.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_accepted_target", requester.getName().getString())
                .withStyle(ChatFormatting.GREEN));
    }

    public static void declineTpa(ServerPlayer target) {
        TpaRequest req = PENDING_TPA.remove(target.getUUID());
        if (req == null) return;
        target.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_declined").withStyle(ChatFormatting.GRAY));
        ServerPlayer requester = target.level().getServer().getPlayerList().getPlayer(req.requesterUuid());
        if (requester != null) {
            requester.sendOverlayMessage(Component.translatable("message.backpackmod.tpa_declined_sender", target.getName().getString())
                    .withStyle(ChatFormatting.RED));
        }
    }

    // ==================== SAFE 1v1 DUEL (CHALLENGER-ONLY PRIZE, ZERO GAMBLING) ====================

    public static void challengeDuel(ServerPlayer challenger, ServerPlayer target, int prizeCoins) {
        if (challenger == null || target == null || challenger.getUUID().equals(target.getUUID())) return;
        int prize = Math.max(0, Math.min(10_000, prizeCoins));

        if (isInActiveDuel(challenger.getUUID()) || isInActiveDuel(target.getUUID())) {
            challenger.sendOverlayMessage(Component.translatable("message.backpackmod.duel_busy").withStyle(ChatFormatting.RED));
            return;
        }
        if (prize > 0) {
            int owned = PixelWorkbenchManager.countMatching(challenger,
                    PixelWorkbenchRecipes.IngredientReq.of(ModRegistry.GOLD_COIN, 1));
            if (owned < prize) {
                challenger.sendOverlayMessage(Component.translatable("message.backpackmod.duel_not_enough_coins", prize)
                        .withStyle(ChatFormatting.RED));
                return;
            }
        }

        PENDING_DUEL.put(target.getUUID(), new DuelRequest(
                challenger.getUUID(), challenger.getName().getString(), prize,
                System.currentTimeMillis() + DUEL_INVITE_EXPIRE_MS));

        challenger.sendOverlayMessage(Component.translatable("message.backpackmod.duel_sent", target.getName().getString(), prize)
                .withStyle(ChatFormatting.GOLD));
        target.sendSystemMessage(Component.translatable(
                prize > 0 ? "message.backpackmod.duel_received_prize" : "message.backpackmod.duel_received_friendly",
                challenger.getName().getString(), prize).withStyle(ChatFormatting.GOLD));
        PixelHudSyncManager.sendToast(target, PixelHudPayloads.TOAST_DUEL,
                "gui.backpackmod.toast_duel_title",
                prize > 0 ? "gui.backpackmod.toast_duel_body_prize" : "gui.backpackmod.toast_duel_body_free",
                challenger.getName().getString(), String.valueOf(prize), "minecraft:diamond_sword");
        target.level().playSound(null, target.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.45f, 1.4f);
    }

    public static void acceptDuel(ServerPlayer target) {
        DuelRequest req = PENDING_DUEL.remove(target.getUUID());
        if (req == null || System.currentTimeMillis() > req.expiresAtMs()) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.duel_none").withStyle(ChatFormatting.YELLOW));
            return;
        }
        ServerPlayer challenger = target.level().getServer().getPlayerList().getPlayer(req.challengerUuid());
        if (challenger == null) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.player_offline").withStyle(ChatFormatting.RED));
            return;
        }
        if (isInActiveDuel(challenger.getUUID()) || isInActiveDuel(target.getUUID())) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.duel_busy").withStyle(ChatFormatting.RED));
            return;
        }

        // Escrow optional challenger-only prize coins (opponent NEVER stakes or loses anything!)
        int escrowed = 0;
        if (req.prizeCoins() > 0) {
            var coinReq = PixelWorkbenchRecipes.IngredientReq.of(ModRegistry.GOLD_COIN, req.prizeCoins());
            if (!PixelWorkbenchManager.consumeMatching(challenger, coinReq, req.prizeCoins())) {
                target.sendOverlayMessage(Component.translatable("message.backpackmod.duel_challenger_no_coins")
                        .withStyle(ChatFormatting.RED));
                challenger.sendOverlayMessage(Component.translatable("message.backpackmod.duel_not_enough_coins", req.prizeCoins())
                        .withStyle(ChatFormatting.RED));
                return;
            }
            escrowed = req.prizeCoins();
        }

        // Clear AFK, remove Spawn ambient buffs, and restore full health/food for a fair 1v1
        markActivity(challenger);
        markActivity(target);
        challenger.removeAllEffects();
        target.removeAllEffects();
        challenger.clearFire();
        target.clearFire();
        challenger.setHealth(challenger.getMaxHealth());
        challenger.getFoodData().setFoodLevel(20);
        challenger.getFoodData().setSaturation(10.0f);
        target.setHealth(target.getMaxHealth());
        target.getFoodData().setFoodLevel(20);
        target.getFoodData().setSaturation(10.0f);

        // Save original locations and auto-teleport BOTH fighters into the Pixel Spawn 1v1 Duel Arena!
        ReturnPoint chRet = captureReturn(challenger);
        ReturnPoint opRet = captureReturn(target);
        boolean warpedToArena = false;
        ProtectedStructureManager.DuelArenaInfo arena = ProtectedStructureManager.getDuelArena();
        MinecraftServer srv = target.level().getServer();
        if (arena != null && srv != null) {
            ServerLevel arenaLevel = findLevelById(srv, arena.dimension);
            if (arenaLevel != null) {
                challenger.teleportTo(arenaLevel, arena.redX + 0.5, arena.redY + 0.1, arena.redZ + 0.5,
                        Set.of(), arena.redYaw, 0.0f, false);
                target.teleportTo(arenaLevel, arena.blueX + 0.5, arena.blueY + 0.1, arena.blueZ + 0.5,
                        Set.of(), arena.blueYaw, 0.0f, false);
                arenaLevel.sendParticles(ParticleTypes.FLAME, arena.redX + 0.5, arena.redY + 1.0, arena.redZ + 0.5, 22, 0.4, 0.6, 0.4, 0.05);
                arenaLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, arena.blueX + 0.5, arena.blueY + 1.0, arena.blueZ + 0.5, 22, 0.4, 0.6, 0.4, 0.05);
                warpedToArena = true;
            }
        }

        long now = System.currentTimeMillis();
        long fightStartsAt = warpedToArena ? (now + 3_200L) : now;
        ActiveDuel duel = new ActiveDuel(
                challenger.getUUID(), challenger.getName().getString(),
                target.getUUID(), target.getName().getString(),
                escrowed, fightStartsAt, now + DUEL_MAX_DURATION_MS,
                chRet, opRet, warpedToArena);
        ACTIVE_DUELS.put(challenger.getUUID(), duel);
        ACTIVE_DUELS.put(target.getUUID(), duel);

        Component startMsg = Component.translatable(
                escrowed > 0 ? "message.backpackmod.duel_started_prize" : "message.backpackmod.duel_started_friendly",
                duel.challengerName(), duel.opponentName(), escrowed).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        challenger.sendSystemMessage(startMsg);
        target.sendSystemMessage(startMsg);
        if (warpedToArena) {
            Component arenaNotice = Component.translatable("message.backpackmod.duel_arena_teleported")
                    .withStyle(ChatFormatting.AQUA);
            challenger.sendSystemMessage(arenaNotice);
            target.sendSystemMessage(arenaNotice);
            challenger.level().playSound(null, challenger.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.1f);
        } else {
            challenger.level().playSound(null, challenger.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.55f, 1.2f);
            target.level().playSound(null, target.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.55f, 1.2f);
        }
    }

    public static void declineDuel(ServerPlayer target) {
        DuelRequest req = PENDING_DUEL.remove(target.getUUID());
        if (req == null) return;
        target.sendOverlayMessage(Component.translatable("message.backpackmod.duel_declined").withStyle(ChatFormatting.GRAY));
        ServerPlayer challenger = target.level().getServer().getPlayerList().getPlayer(req.challengerUuid());
        if (challenger != null) {
            challenger.sendOverlayMessage(Component.translatable("message.backpackmod.duel_declined_sender", target.getName().getString())
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static void finishDuel(MinecraftServer server, ActiveDuel duel, UUID winnerUuid) {
        ACTIVE_DUELS.remove(duel.challengerUuid());
        ACTIVE_DUELS.remove(duel.opponentUuid());

        boolean challengerWon = duel.challengerUuid().equals(winnerUuid);
        String winnerName = challengerWon ? duel.challengerName() : duel.opponentName();
        String loserName = challengerWon ? duel.opponentName() : duel.challengerName();

        ServerPlayer winner = server.getPlayerList().getPlayer(winnerUuid);
        ServerPlayer loser = server.getPlayerList().getPlayer(duel.other(winnerUuid));
        if (winner != null) {
            winner.setHealth(winner.getMaxHealth());
            winner.clearFire();
            winner.level().playSound(null, winner.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.15f);
        }

        // Halal Challenger-Only Prize Payout:
        // - If Challenger wins: keeps their own coins back (opponent loses nothing!).
        // - If Opponent wins: receives the Challenger's prize coins!
        if (duel.escrowedPrizeCoins() > 0 && winner != null) {
            PixelShopCatalog.giveOrDrop(winner, ModRegistry.GOLD_COIN, duel.escrowedPrizeCoins());
        }

        Component announce;
        if (duel.escrowedPrizeCoins() > 0 && !challengerWon) {
            announce = Component.translatable("message.backpackmod.duel_won_prize", winnerName, loserName, duel.escrowedPrizeCoins())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        } else {
            announce = Component.translatable("message.backpackmod.duel_won_friendly", winnerName, loserName)
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
        }
        // Return both fighters smoothly to their original locations if fought in the Spawn 1v1 Arena
        if (duel.inSpawnArena()) {
            ServerPlayer ch = server.getPlayerList().getPlayer(duel.challengerUuid());
            ServerPlayer op = server.getPlayerList().getPlayer(duel.opponentUuid());
            teleportBack(server, ch, duel.challengerReturn());
            teleportBack(server, op, duel.opponentReturn());
        }

        server.getPlayerList().broadcastSystemMessage(announce, false);
        if (loser != null) {
            loser.sendOverlayMessage(Component.translatable("message.backpackmod.duel_safe_no_loss").withStyle(ChatFormatting.GREEN));
        }
    }

    private static ReturnPoint captureReturn(ServerPlayer sp) {
        return new ReturnPoint(
                sp.level().dimension().identifier().toString(),
                sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot());
    }

    private static ServerLevel findLevelById(MinecraftServer server, String dimId) {
        if (server == null || dimId == null) return null;
        for (ServerLevel sl : server.getAllLevels()) {
            if (sl.dimension().identifier().toString().equals(dimId)) return sl;
        }
        return null;
    }

    private static void teleportBack(MinecraftServer server, ServerPlayer sp, ReturnPoint ret) {
        if (server == null || sp == null || ret == null) return;
        ServerLevel level = findLevelById(server, ret.dimId());
        if (level == null) return;
        sp.teleportTo(level, ret.x(), ret.y() + 0.1, ret.z(), Set.of(), ret.yRot(), ret.xRot(), false);
        level.sendParticles(ParticleTypes.PORTAL, ret.x(), ret.y() + 1.0, ret.z(), 18, 0.35, 0.6, 0.35, 0.08);
    }

    // ==================== CUSTOM PIXEL TITLES & DISPLAY NAME FORMATTING ====================

    public static Component formatDisplayName(Player player, Component baseName) {
        if (player == null) return baseName;
        String uuid = player.getStringUUID();
        PlayerPrefs pref = PREFS.get(uuid);
        ClanManager.Clan clan = ClanManager.getClanForPlayer(uuid);
        boolean afk = isAfk(player.getUUID());

        boolean hasTitle = pref != null && pref.titleVisible && pref.customTitle != null && !pref.customTitle.isBlank();
        if (!afk && clan == null && !hasTitle) return baseName;

        MutableComponent out = Component.empty();
        if (afk) {
            out.append(Component.literal("[AFK] ").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        if (clan != null) {
            int cCol = clan.colorRgb;
            out.append(Component.literal("[" + clan.tag + "] ")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(cCol)).withBold(true)));
        }
        if (hasTitle) {
            int tCol = pref.titleColorRgb;
            out.append(Component.literal("[" + pref.customTitle + "] ")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(tCol))));
        }
        out.append(baseName.copy());
        return out;
    }

    public static void refreshPlayerName(ServerPlayer sp) {
        if (sp == null || sp.level() == null || sp.level().getServer() == null) return;
        var packet = new ClientboundPlayerInfoUpdatePacket(
                ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, sp);
        sp.level().getServer().getPlayerList().broadcastAll(packet);
    }

    public static boolean applyCustomTitle(ServerPlayer sp, String rawTitle, int colorRgb) {
        String clean = rawTitle == null ? "" : rawTitle.trim().replaceAll("[\\r\\n§]", "");
        if (clean.length() > 20) clean = clean.substring(0, 20);
        if (clean.isEmpty()) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.title_empty").withStyle(ChatFormatting.RED));
            return false;
        }

        // Consume 1 Pixel Title Ticket (from inventory or equipped backpack) unless Creative/Admin
        if (!PixelCommands.isCreativeOrAdmin(sp)) {
            var ticketReq = PixelWorkbenchRecipes.IngredientReq.of(ModRegistry.PIXEL_TITLE_TICKET, 1);
            if (!PixelWorkbenchManager.consumeMatching(sp, ticketReq, 1)) {
                sp.sendOverlayMessage(Component.translatable("message.backpackmod.title_need_ticket").withStyle(ChatFormatting.RED));
                return false;
            }
        }

        PlayerPrefs p = prefs(sp.getStringUUID());
        p.customTitle = clean;
        p.titleColorRgb = colorRgb & 0xFFFFFF;
        p.titleVisible = true;
        save();
        refreshPlayerName(sp);

        sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.75f, 1.2f);
        sp.sendSystemMessage(Component.translatable("message.backpackmod.title_applied", clean).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    // ==================== HUB GUI SYNC & C2S ACTION HANDLER ====================

    public static void openHub(ServerPlayer sp, int initialTab) {
        syncHub(sp, true, initialTab);
    }

    public static void syncHub(ServerPlayer sp, boolean openScreen, int initialTab) {
        if (sp == null || sp.level() == null || sp.level().getServer() == null) return;
        MinecraftServer server = sp.level().getServer();
        String uuid = sp.getStringUUID();
        PlayerPrefs pref = prefs(uuid);
        boolean admin = PixelCommands.isCreativeOrAdmin(sp);

        int coins = PixelWorkbenchManager.countMatching(sp, PixelWorkbenchRecipes.IngredientReq.of(ModRegistry.GOLD_COIN, 1));
        int tickets = PixelWorkbenchManager.countMatching(sp, PixelWorkbenchRecipes.IngredientReq.of(ModRegistry.PIXEL_TITLE_TICKET, 1));

        ClanManager.Clan clan = ClanManager.getClanForPlayer(uuid);
        List<PixelSocialPayloads.ClanMemberInfo> members = new ArrayList<>();
        Set<String> onlineSet = new HashSet<>();
        for (ServerPlayer op : server.getPlayerList().getPlayers()) onlineSet.add(op.getStringUUID());
        if (clan != null) {
            for (Map.Entry<String, String> me : clan.members.entrySet()) {
                members.add(new PixelSocialPayloads.ClanMemberInfo(
                        me.getKey(), me.getValue(),
                        me.getKey().equals(clan.leaderUuid),
                        onlineSet.contains(me.getKey())));
            }
        }
        ClanManager.PendingInvite clanInv = ClanManager.getPendingInvite(uuid);

        TpaRequest tpa = PENDING_TPA.get(sp.getUUID());
        if (tpa != null && System.currentTimeMillis() > tpa.expiresAtMs()) {
            PENDING_TPA.remove(sp.getUUID());
            tpa = null;
        }
        DuelRequest dReq = PENDING_DUEL.get(sp.getUUID());
        if (dReq != null && System.currentTimeMillis() > dReq.expiresAtMs()) {
            PENDING_DUEL.remove(sp.getUUID());
            dReq = null;
        }
        ActiveDuel activeDuel = ACTIVE_DUELS.get(sp.getUUID());
        String activeDuelOpp = "";
        if (activeDuel != null) {
            activeDuelOpp = activeDuel.challengerUuid().equals(sp.getUUID())
                    ? activeDuel.opponentName() : activeDuel.challengerName();
        }

        List<String> trustedNames = PadlockManager.getTrustedNames(uuid);
        List<PixelSocialPayloads.OnlinePlayerInfo> onlinePlayers = new ArrayList<>();
        for (ServerPlayer op : server.getPlayerList().getPlayers()) {
            if (op.getUUID().equals(sp.getUUID())) continue;
            ClanManager.Clan oc = ClanManager.getClanForPlayer(op.getStringUUID());
            onlinePlayers.add(new PixelSocialPayloads.OnlinePlayerInfo(
                    op.getStringUUID(),
                    op.getName().getString(),
                    prefs(op.getStringUUID()).pvpEnabled,
                    isAfk(op.getUUID()),
                    oc != null ? oc.tag : "",
                    trustedNames.contains(op.getName().getString())));
        }

        ServerPlayNetworking.send(sp, new PixelSocialPayloads.SyncSocialPayload(
                openScreen,
                initialTab,
                admin,
                coins,
                tickets,
                pref.pvpEnabled,
                pref.afkShieldEnabled,
                isAfk(sp.getUUID()),
                ModConfig.get().smartMobGriefControl,
                GravestoneManager.getForOwner(uuid).size(),
                ChunkAnchorManager.countForOwner(uuid),
                ModConfig.get().maxChunkAnchorsPerPlayer,
                PadlockManager.countLocksForOwner(uuid),
                pref.customTitle,
                pref.titleColorRgb,
                pref.titleVisible,
                clan != null,
                clan != null && clan.leaderUuid.equals(uuid),
                clan != null ? clan.name : "",
                clan != null ? clan.tag : "",
                clan != null ? clan.colorRgb : 0x38BDF8,
                members,
                clanInv != null ? clanInv.clanName() : "",
                clanInv != null ? clanInv.inviterName() : "",
                tpa != null ? tpa.requesterName() : "",
                dReq != null ? dReq.challengerName() : "",
                dReq != null ? dReq.prizeCoins() : 0,
                activeDuel != null,
                activeDuelOpp,
                onlinePlayers));
    }

    public static void handleAction(ServerPlayer sp, PixelSocialPayloads.SocialActionPayload payload) {
        if (sp == null) return;
        markActivity(sp);
        MinecraftServer server = sp.level().getServer();
        String uuid = sp.getStringUUID();

        switch (payload.action()) {
            case PixelSocialPayloads.ACT_OPEN_HUB -> {
                openHub(sp, payload.intArg());
                return;
            }
            case PixelSocialPayloads.ACT_TOGGLE_PVP -> {
                PlayerPrefs pref = prefs(uuid);
                long now = System.currentTimeMillis();
                long combatUntil = COMBAT_UNTIL_MS.getOrDefault(sp.getUUID(), 0L);
                if (pref.pvpEnabled && now < combatUntil) {
                    long sec = Math.max(1, (combatUntil - now + 999) / 1000);
                    sp.sendOverlayMessage(Component.translatable("message.backpackmod.pvp_combat_lock", sec)
                            .withStyle(ChatFormatting.RED));
                } else {
                    pref.pvpEnabled = !pref.pvpEnabled;
                    save();
                    sp.sendOverlayMessage(Component.translatable(
                            pref.pvpEnabled ? "message.backpackmod.pvp_enabled" : "message.backpackmod.pvp_disabled")
                            .withStyle(pref.pvpEnabled ? ChatFormatting.RED : ChatFormatting.GREEN));
                }
                syncHub(sp, false, PixelSocialPayloads.TAB_SETTINGS);
            }
            case PixelSocialPayloads.ACT_TOGGLE_AFK_SHIELD -> {
                PlayerPrefs pref = prefs(uuid);
                pref.afkShieldEnabled = !pref.afkShieldEnabled;
                save();
                syncHub(sp, false, PixelSocialPayloads.TAB_SETTINGS);
            }
            case PixelSocialPayloads.ACT_TOGGLE_TITLE_VIS -> {
                PlayerPrefs pref = prefs(uuid);
                pref.titleVisible = !pref.titleVisible;
                save();
                refreshPlayerName(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_TITLE);
            }
            case PixelSocialPayloads.ACT_TOGGLE_MOB_GRIEF -> {
                if (PixelCommands.isCreativeOrAdmin(sp)) {
                    ModConfig.get().smartMobGriefControl = !ModConfig.get().smartMobGriefControl;
                    ModConfig.save();
                }
                syncHub(sp, false, PixelSocialPayloads.TAB_SETTINGS);
            }
            case PixelSocialPayloads.ACT_CLAN_CREATE -> {
                ClanManager.createClan(sp, payload.arg1(), payload.arg2(), payload.intArg());
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_CLAN_INVITE -> {
                ServerPlayer target = findOnlineByUuidOrName(server, payload.arg1());
                if (target != null) ClanManager.invitePlayer(sp, target);
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_CLAN_ACCEPT -> {
                ClanManager.acceptInvite(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_CLAN_DECLINE -> {
                ClanManager.declineInvite(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_CLAN_LEAVE -> {
                ClanManager.leaveOrDisband(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_CLAN_KICK -> {
                ClanManager.kickMember(sp, payload.arg1());
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_CLAN_CHAT -> {
                ClanManager.sendClanChat(sp, payload.arg1());
                syncHub(sp, false, PixelSocialPayloads.TAB_CLANS);
            }
            case PixelSocialPayloads.ACT_TPA_SEND -> {
                ServerPlayer target = findOnlineByUuidOrName(server, payload.arg1());
                if (target != null) sendTpa(sp, target);
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_TPA_ACCEPT -> {
                acceptTpa(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_TPA_DECLINE -> {
                declineTpa(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_DUEL_CHALLENGE -> {
                ServerPlayer target = findOnlineByUuidOrName(server, payload.arg1());
                if (target != null) challengeDuel(sp, target, payload.intArg());
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_DUEL_ACCEPT -> {
                acceptDuel(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_DUEL_DECLINE -> {
                declineDuel(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_TITLE_APPLY -> {
                applyCustomTitle(sp, payload.arg1(), payload.intArg());
                syncHub(sp, false, PixelSocialPayloads.TAB_TITLE);
            }
            case PixelSocialPayloads.ACT_PADLOCK_TRUST -> {
                ServerPlayer target = findOnlineByUuidOrName(server, payload.arg1());
                if (target != null) {
                    boolean added = PadlockManager.toggleTrustOnLocks(sp, target.getStringUUID(), target.getName().getString());
                    sp.sendOverlayMessage(Component.translatable(
                            added ? "message.backpackmod.padlock_trusted_add" : "message.backpackmod.padlock_trusted_rem",
                            target.getName().getString()).withStyle(ChatFormatting.AQUA));
                }
                syncHub(sp, false, PixelSocialPayloads.TAB_SOCIAL);
            }
            case PixelSocialPayloads.ACT_UNDO_STRUCTURE -> {
                StructureBuilder.undoLast(sp);
                syncHub(sp, false, PixelSocialPayloads.TAB_SETTINGS);
            }
        }
    }

    private static ServerPlayer findOnlineByUuidOrName(MinecraftServer server, String key) {
        if (server == null || key == null || key.isBlank()) return null;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.getStringUUID().equals(key) || sp.getName().getString().equalsIgnoreCase(key)) return sp;
        }
        return null;
    }

    private PixelSocialManager() {}
}
