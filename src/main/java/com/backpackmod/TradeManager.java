package com.backpackmod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative escrow manager for face-to-face Pixel Trade sessions.
 * Features anti-dupe server escrow, automatic ready-reset on any offer change,
 * 3-second dual-confirm countdown, and instant escrow refund on cancel/disconnect/death.
 */
public final class TradeManager {
    public static final int MAX_OFFER_SLOTS = 9;
    public static final long REQUEST_TIMEOUT_MS = 30_000L;
    public static final int COUNTDOWN_TICKS = 60; // 3 seconds

    public record TradeRequest(UUID senderUuid, String senderName, long expiresAtMs) {}

    public static final class TradeSession {
        public final UUID playerA;
        public final UUID playerB;
        public final String nameA;
        public final String nameB;
        public final List<ItemStack> offerA = new ArrayList<>();
        public final List<ItemStack> offerB = new ArrayList<>();
        public boolean readyA = false;
        public boolean readyB = false;
        public int countdownTicks = 0;

        public TradeSession(UUID playerA, String nameA, UUID playerB, String nameB) {
            this.playerA = playerA;
            this.nameA = nameA;
            this.playerB = playerB;
            this.nameB = nameB;
        }

        public boolean isA(UUID id) { return playerA.equals(id); }
        public List<ItemStack> offerOf(UUID id) { return isA(id) ? offerA : offerB; }
        public List<ItemStack> partnerOfferOf(UUID id) { return isA(id) ? offerB : offerA; }
        public boolean isReady(UUID id) { return isA(id) ? readyA : readyB; }
        public boolean isPartnerReady(UUID id) { return isA(id) ? readyB : readyA; }
        public String partnerNameOf(UUID id) { return isA(id) ? nameB : nameA; }

        public void resetReady() {
            readyA = false;
            readyB = false;
            countdownTicks = 0;
        }

        public void toggleReady(UUID id) {
            if (isA(id)) readyA = !readyA;
            else readyB = !readyB;
            if (readyA && readyB) {
                countdownTicks = COUNTDOWN_TICKS;
            } else {
                countdownTicks = 0;
            }
        }

        public int countdownSeconds() {
            return countdownTicks <= 0 ? 0 : ((countdownTicks + 19) / 20);
        }
    }

    // Target player UUID -> incoming trade request
    private static final Map<UUID, TradeRequest> PENDING_REQUESTS = new ConcurrentHashMap<>();
    // Participant UUID -> active TradeSession (both players map to the same session object)
    private static final Map<UUID, TradeSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();

    public static void clearAll() {
        PENDING_REQUESTS.clear();
        ACTIVE_SESSIONS.clear();
    }

    public static boolean hasActiveSession(UUID playerUuid) {
        return ACTIVE_SESSIONS.containsKey(playerUuid);
    }

    public static boolean hasPendingRequest(UUID targetUuid) {
        TradeRequest req = PENDING_REQUESTS.get(targetUuid);
        if (req == null) return false;
        if (System.currentTimeMillis() > req.expiresAtMs()) {
            PENDING_REQUESTS.remove(targetUuid);
            return false;
        }
        return true;
    }

    /** Sends a trade request from {@code sender} to {@code target}, or starts trading immediately if mutual. */
    public static boolean requestTrade(ServerPlayer sender, ServerPlayer target) {
        if (sender.getUUID().equals(target.getUUID())) {
            sender.sendSystemMessage(Component.translatable("message.backpackmod.trade_self"));
            return false;
        }
        if (ACTIVE_SESSIONS.containsKey(sender.getUUID()) || ACTIVE_SESSIONS.containsKey(target.getUUID())) {
            sender.sendSystemMessage(Component.translatable("message.backpackmod.trade_busy"));
            return false;
        }

        // If target already sent a pending request to sender, accept it immediately!
        TradeRequest reverse = PENDING_REQUESTS.get(sender.getUUID());
        if (reverse != null && reverse.senderUuid().equals(target.getUUID())
                && System.currentTimeMillis() <= reverse.expiresAtMs()) {
            PENDING_REQUESTS.remove(sender.getUUID());
            startSession(target, sender);
            return true;
        }

        PENDING_REQUESTS.put(target.getUUID(), new TradeRequest(
                sender.getUUID(),
                sender.getName().getString(),
                System.currentTimeMillis() + REQUEST_TIMEOUT_MS
        ));
        sender.sendSystemMessage(Component.translatable("message.backpackmod.trade_sent", target.getName().getString()));
        target.sendSystemMessage(Component.translatable("message.backpackmod.trade_received", sender.getName().getString()));
        playSound(sender, SoundEvents.UI_BUTTON_CLICK.value(), 1.1f);
        playSound(target, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f);
        return true;
    }

    public static boolean acceptRequest(ServerPlayer target) {
        TradeRequest req = PENDING_REQUESTS.remove(target.getUUID());
        if (req == null || System.currentTimeMillis() > req.expiresAtMs()) {
            target.sendSystemMessage(Component.translatable("message.backpackmod.trade_no_request"));
            return false;
        }
        if (ACTIVE_SESSIONS.containsKey(target.getUUID())) {
            target.sendSystemMessage(Component.translatable("message.backpackmod.trade_busy"));
            return false;
        }
        ServerPlayer sender = target.level().getServer().getPlayerList().getPlayer(req.senderUuid());
        if (sender == null || ACTIVE_SESSIONS.containsKey(sender.getUUID())) {
            target.sendSystemMessage(Component.translatable("message.backpackmod.trade_partner_offline"));
            return false;
        }
        startSession(sender, target);
        return true;
    }

    public static boolean declineRequest(ServerPlayer target) {
        TradeRequest req = PENDING_REQUESTS.remove(target.getUUID());
        if (req == null || System.currentTimeMillis() > req.expiresAtMs()) {
            target.sendSystemMessage(Component.translatable("message.backpackmod.trade_no_request"));
            return false;
        }
        target.sendSystemMessage(Component.translatable("message.backpackmod.trade_declined_self", req.senderName()));
        ServerPlayer sender = target.level().getServer().getPlayerList().getPlayer(req.senderUuid());
        if (sender != null) {
            sender.sendSystemMessage(Component.translatable("message.backpackmod.trade_declined_other", target.getName().getString()));
        }
        return true;
    }

    private static void startSession(ServerPlayer a, ServerPlayer b) {
        TradeSession session = new TradeSession(a.getUUID(), a.getName().getString(), b.getUUID(), b.getName().getString());
        ACTIVE_SESSIONS.put(a.getUUID(), session);
        ACTIVE_SESSIONS.put(b.getUUID(), session);
        syncBoth(a.level().getServer(), session, true, false);
        playSound(a, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f);
        playSound(b, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f);
    }

    public static void handleAction(ServerPlayer player, TradePayloads.TradeActionPayload payload) {
        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) return;
        MinecraftServer server = player.level().getServer();

        synchronized (session) {
            if (!ACTIVE_SESSIONS.containsKey(player.getUUID())) return;
            switch (payload.action()) {
                case TradePayloads.ACTION_ADD_SLOT -> {
                    int slot = payload.index();
                    if (slot < 0 || slot >= 36) return;
                    List<ItemStack> myOffer = session.offerOf(player.getUUID());
                    if (myOffer.size() >= MAX_OFFER_SLOTS) {
                        playSound(player, SoundEvents.VILLAGER_NO, 0.9f);
                        return;
                    }
                    ItemStack stack = player.getInventory().getItem(slot);
                    if (stack.isEmpty()) return;
                    myOffer.add(stack.copy());
                    player.getInventory().setItem(slot, ItemStack.EMPTY);
                    player.getInventory().setChanged();
                    session.resetReady();
                    playSound(player, SoundEvents.ITEM_PICKUP, 1.15f);
                    syncBoth(server, session, false, false);
                }
                case TradePayloads.ACTION_REMOVE_OFFER -> {
                    int idx = payload.index();
                    List<ItemStack> myOffer = session.offerOf(player.getUUID());
                    if (idx < 0 || idx >= myOffer.size()) return;
                    ItemStack removed = myOffer.remove(idx);
                    giveOrDrop(player, removed);
                    session.resetReady();
                    playSound(player, SoundEvents.ITEM_PICKUP, 0.9f);
                    syncBoth(server, session, false, false);
                }
                case TradePayloads.ACTION_TOGGLE_READY -> {
                    session.toggleReady(player.getUUID());
                    playSound(player, SoundEvents.UI_BUTTON_CLICK.value(), session.isReady(player.getUUID()) ? 1.25f : 0.85f);
                    syncBoth(server, session, false, false);
                }
                case TradePayloads.ACTION_CANCEL -> cancelSession(server, session, player.getName().getString());
                default -> {}
            }
        }
    }

    /** Server tick driving the 3-second dual-confirm countdown atomically. */
    public static void tick(MinecraftServer server) {
        if (ACTIVE_SESSIONS.isEmpty()) return;
        Set<TradeSession> unique = new HashSet<>(ACTIVE_SESSIONS.values());
        for (TradeSession session : unique) {
            synchronized (session) {
                if (!ACTIVE_SESSIONS.containsKey(session.playerA)) continue;
                if (session.readyA && session.readyB && session.countdownTicks > 0) {
                    int beforeSec = session.countdownSeconds();
                    session.countdownTicks--;
                    int afterSec = session.countdownSeconds();
                    if (session.countdownTicks <= 0) {
                        completeSession(server, session);
                    } else if (afterSec != beforeSec) {
                        ServerPlayer a = server.getPlayerList().getPlayer(session.playerA);
                        ServerPlayer b = server.getPlayerList().getPlayer(session.playerB);
                        if (a != null) playSound(a, SoundEvents.UI_BUTTON_CLICK.value(), 1.3f);
                        if (b != null) playSound(b, SoundEvents.UI_BUTTON_CLICK.value(), 1.3f);
                        syncBoth(server, session, false, false);
                    }
                }
            }
        }
    }

    private static void completeSession(MinecraftServer server, TradeSession session) {
        ACTIVE_SESSIONS.remove(session.playerA);
        ACTIVE_SESSIONS.remove(session.playerB);

        ServerPlayer a = server.getPlayerList().getPlayer(session.playerA);
        ServerPlayer b = server.getPlayerList().getPlayer(session.playerB);
        if (a == null || b == null) {
            // One player vanished on the exact tick — refund safely
            if (a != null) for (ItemStack s : session.offerA) giveOrDrop(a, s);
            if (b != null) for (ItemStack s : session.offerB) giveOrDrop(b, s);
            return;
        }

        // Atomic swap!
        for (ItemStack s : session.offerB) giveOrDrop(a, s);
        for (ItemStack s : session.offerA) giveOrDrop(b, s);
        session.offerA.clear();
        session.offerB.clear();

        syncBoth(server, session, false, true);
        playSound(a, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f);
        playSound(b, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f);
        a.sendSystemMessage(Component.translatable("message.backpackmod.trade_complete", b.getName().getString()));
        b.sendSystemMessage(Component.translatable("message.backpackmod.trade_complete", a.getName().getString()));
    }

    public static void cancelForPlayer(ServerPlayer player) {
        PENDING_REQUESTS.remove(player.getUUID());
        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session != null) {
            cancelSession(player.level().getServer(), session, player.getName().getString());
        }
    }

    private static void cancelSession(MinecraftServer server, TradeSession session, String cancellerName) {
        synchronized (session) {
            if (!ACTIVE_SESSIONS.containsKey(session.playerA) && !ACTIVE_SESSIONS.containsKey(session.playerB)) return;
            ACTIVE_SESSIONS.remove(session.playerA);
            ACTIVE_SESSIONS.remove(session.playerB);

            ServerPlayer a = server.getPlayerList().getPlayer(session.playerA);
            ServerPlayer b = server.getPlayerList().getPlayer(session.playerB);
            if (a != null) {
                for (ItemStack s : session.offerA) giveOrDrop(a, s);
                a.sendSystemMessage(Component.translatable("message.backpackmod.trade_cancelled", cancellerName));
                playSound(a, SoundEvents.VILLAGER_NO, 0.9f);
            }
            if (b != null) {
                for (ItemStack s : session.offerB) giveOrDrop(b, s);
                b.sendSystemMessage(Component.translatable("message.backpackmod.trade_cancelled", cancellerName));
                playSound(b, SoundEvents.VILLAGER_NO, 0.9f);
            }
            session.offerA.clear();
            session.offerB.clear();
            syncBoth(server, session, false, true);
        }
    }

    private static void syncBoth(MinecraftServer server, TradeSession session, boolean open, boolean close) {
        ServerPlayer a = server.getPlayerList().getPlayer(session.playerA);
        ServerPlayer b = server.getPlayerList().getPlayer(session.playerB);
        if (a != null) {
            ServerPlayNetworking.send(a, new TradePayloads.SyncTradePayload(
                    open, close, session.nameB,
                    List.copyOf(session.offerA), List.copyOf(session.offerB),
                    session.readyA, session.readyB, session.countdownSeconds()));
        }
        if (b != null) {
            ServerPlayNetworking.send(b, new TradePayloads.SyncTradePayload(
                    open, close, session.nameA,
                    List.copyOf(session.offerB), List.copyOf(session.offerA),
                    session.readyB, session.readyA, session.countdownSeconds()));
        }
    }

    private static void giveOrDrop(ServerPlayer p, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        ItemStack copy = stack.copy();
        if (!p.getInventory().add(copy)) {
            p.drop(copy, false);
        }
        p.getInventory().setChanged();
    }

    private static void playSound(ServerPlayer p, SoundEvent sound, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, 0.6f, pitch);
    }

    private TradeManager() {}
}
