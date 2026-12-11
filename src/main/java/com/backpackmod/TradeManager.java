package com.backpackmod;

import java.util.ArrayList;
import java.util.Comparator;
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
 * Server-authoritative escrow & Hub manager for Pixel Trade:
 * - Standalone Trade Hub GUI (browse online players, send/accept/decline/cancel requests — no commands required!)
 * - Safe face-to-face escrow trading (left-click full stack, right-click single item, auto-merge,
 *   ready-reset on any change, 3-second dual-confirm countdown, instant refund on cancel/disconnect/death).
 */
public final class TradeManager {
    public static final int MAX_OFFER_SLOTS = 9;
    public static final long REQUEST_TIMEOUT_MS = 60_000L;
    public static final int COUNTDOWN_TICKS = 60; // 3 seconds

    public record TradeRequest(UUID senderUuid, String senderName, UUID targetUuid, String targetName, long expiresAtMs) {}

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
        return getIncomingRequest(targetUuid) != null;
    }

    private static TradeRequest getIncomingRequest(UUID targetUuid) {
        TradeRequest req = PENDING_REQUESTS.get(targetUuid);
        if (req == null) return null;
        if (System.currentTimeMillis() > req.expiresAtMs()) {
            PENDING_REQUESTS.remove(targetUuid);
            return null;
        }
        return req;
    }

    private static TradeRequest getOutgoingRequest(UUID senderUuid) {
        long now = System.currentTimeMillis();
        for (var entry : PENDING_REQUESTS.entrySet()) {
            TradeRequest req = entry.getValue();
            if (now > req.expiresAtMs()) {
                PENDING_REQUESTS.remove(entry.getKey());
                continue;
            }
            if (req.senderUuid().equals(senderUuid)) {
                return req;
            }
        }
        return null;
    }

    private static void removeOutgoingRequests(UUID senderUuid) {
        PENDING_REQUESTS.entrySet().removeIf(e -> e.getValue().senderUuid().equals(senderUuid));
    }

    /** Opens the standalone Pixel Trade Hub GUI (or active session GUI if already trading). */
    public static void openTradeHub(ServerPlayer player) {
        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session != null) {
            syncPlayerSession(player, session, true, false);
            return;
        }
        syncHub(player, true);
    }

    /** Sends a trade request from {@code sender} to {@code target}, or starts trading immediately if mutual. */
    public static boolean requestTrade(ServerPlayer sender, ServerPlayer target) {
        if (sender.getUUID().equals(target.getUUID())) {
            sender.sendOverlayMessage(Component.translatable("message.backpackmod.trade_self"));
            return false;
        }
        if (ACTIVE_SESSIONS.containsKey(sender.getUUID()) || ACTIVE_SESSIONS.containsKey(target.getUUID())) {
            sender.sendOverlayMessage(Component.translatable("message.backpackmod.trade_busy"));
            return false;
        }

        // If target already sent a pending request to sender, accept it immediately!
        TradeRequest reverse = getIncomingRequest(sender.getUUID());
        if (reverse != null && reverse.senderUuid().equals(target.getUUID())) {
            PENDING_REQUESTS.remove(sender.getUUID());
            removeOutgoingRequests(sender.getUUID());
            removeOutgoingRequests(target.getUUID());
            startSession(target, sender);
            return true;
        }

        // Replace any previous outgoing request from this sender
        removeOutgoingRequests(sender.getUUID());

        PENDING_REQUESTS.put(target.getUUID(), new TradeRequest(
                sender.getUUID(),
                sender.getName().getString(),
                target.getUUID(),
                target.getName().getString(),
                System.currentTimeMillis() + REQUEST_TIMEOUT_MS
        ));
        sender.sendOverlayMessage(Component.translatable("message.backpackmod.trade_sent", target.getName().getString()));
        target.sendSystemMessage(Component.translatable("message.backpackmod.trade_received", sender.getName().getString()));
        playSound(sender, SoundEvents.UI_BUTTON_CLICK.value(), 1.1f);
        playSound(target, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f);
        syncHub(sender, false);
        syncHub(target, false);
        return true;
    }

    public static boolean acceptRequest(ServerPlayer target) {
        TradeRequest req = getIncomingRequest(target.getUUID());
        PENDING_REQUESTS.remove(target.getUUID());
        if (req == null) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.trade_no_request"));
            syncHub(target, false);
            return false;
        }
        if (ACTIVE_SESSIONS.containsKey(target.getUUID())) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.trade_busy"));
            return false;
        }
        ServerPlayer sender = target.level().getServer().getPlayerList().getPlayer(req.senderUuid());
        if (sender == null || ACTIVE_SESSIONS.containsKey(sender.getUUID())) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.trade_partner_offline"));
            syncHub(target, false);
            return false;
        }
        removeOutgoingRequests(target.getUUID());
        removeOutgoingRequests(sender.getUUID());
        startSession(sender, target);
        return true;
    }

    public static boolean declineRequest(ServerPlayer target) {
        TradeRequest req = getIncomingRequest(target.getUUID());
        PENDING_REQUESTS.remove(target.getUUID());
        if (req == null) {
            target.sendOverlayMessage(Component.translatable("message.backpackmod.trade_no_request"));
            syncHub(target, false);
            return false;
        }
        target.sendOverlayMessage(Component.translatable("message.backpackmod.trade_declined_self", req.senderName()));
        ServerPlayer sender = target.level().getServer().getPlayerList().getPlayer(req.senderUuid());
        if (sender != null) {
            sender.sendOverlayMessage(Component.translatable("message.backpackmod.trade_declined_other", target.getName().getString()));
            syncHub(sender, false);
        }
        syncHub(target, false);
        return true;
    }

    public static void cancelOutgoingRequest(ServerPlayer sender) {
        TradeRequest out = getOutgoingRequest(sender.getUUID());
        if (out == null) {
            syncHub(sender, false);
            return;
        }
        PENDING_REQUESTS.remove(out.targetUuid());
        sender.sendOverlayMessage(Component.translatable("message.backpackmod.trade_request_cancelled", out.targetName()));
        ServerPlayer target = sender.level().getServer().getPlayerList().getPlayer(out.targetUuid());
        if (target != null) {
            syncHub(target, false);
        }
        syncHub(sender, false);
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
        MinecraftServer server = player.level().getServer();
        int action = payload.action();

        // Hub actions (can be called when not in an active trade session)
        switch (action) {
            case TradePayloads.ACTION_HUB_REFRESH -> {
                if (ACTIVE_SESSIONS.containsKey(player.getUUID())) {
                    syncPlayerSession(player, ACTIVE_SESSIONS.get(player.getUUID()), false, false);
                } else {
                    syncHub(player, false);
                }
                return;
            }
            case TradePayloads.ACTION_HUB_SEND_REQUEST -> {
                if (payload.targetUuid() == null || payload.targetUuid().isBlank()) return;
                try {
                    UUID targetId = UUID.fromString(payload.targetUuid());
                    ServerPlayer target = server.getPlayerList().getPlayer(targetId);
                    if (target == null) {
                        player.sendOverlayMessage(Component.translatable("message.backpackmod.trade_partner_offline"));
                        syncHub(player, false);
                        return;
                    }
                    requestTrade(player, target);
                } catch (IllegalArgumentException ignored) {}
                return;
            }
            case TradePayloads.ACTION_HUB_ACCEPT -> {
                acceptRequest(player);
                return;
            }
            case TradePayloads.ACTION_HUB_DECLINE -> {
                declineRequest(player);
                return;
            }
            case TradePayloads.ACTION_HUB_CANCEL_OUTGOING -> {
                cancelOutgoingRequest(player);
                return;
            }
            default -> {}
        }

        // Active trade session actions
        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) return;

        synchronized (session) {
            if (!ACTIVE_SESSIONS.containsKey(player.getUUID())) return;
            switch (action) {
                case TradePayloads.ACTION_ADD_SLOT -> addFromInventory(server, player, session, payload.index(), false);
                case TradePayloads.ACTION_ADD_ONE -> addFromInventory(server, player, session, payload.index(), true);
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

    private static void addFromInventory(MinecraftServer server, ServerPlayer player, TradeSession session,
                                         int slot, boolean singleItem) {
        if (slot < 0 || slot >= 36) return;
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack.isEmpty()) return;

        List<ItemStack> myOffer = session.offerOf(player.getUUID());
        int moveCount = singleItem ? 1 : stack.getCount();
        ItemStack toAdd = stack.copyWithCount(moveCount);

        // Try merging into existing matching stack in offer first
        int remaining = toAdd.getCount();
        for (ItemStack existing : myOffer) {
            if (remaining <= 0) break;
            if (ItemStack.isSameItemSameComponents(existing, toAdd) && existing.getCount() < existing.getMaxStackSize()) {
                int space = existing.getMaxStackSize() - existing.getCount();
                int take = Math.min(space, remaining);
                existing.grow(take);
                remaining -= take;
            }
        }

        if (remaining > 0) {
            if (myOffer.size() >= MAX_OFFER_SLOTS) {
                int actuallyMoved = moveCount - remaining;
                if (actuallyMoved <= 0) {
                    playSound(player, SoundEvents.VILLAGER_NO, 0.9f);
                    return;
                }
                stack.shrink(actuallyMoved);
                if (stack.isEmpty()) player.getInventory().setItem(slot, ItemStack.EMPTY);
            } else {
                myOffer.add(toAdd.copyWithCount(remaining));
                stack.shrink(moveCount);
                if (stack.isEmpty()) player.getInventory().setItem(slot, ItemStack.EMPTY);
            }
        } else {
            stack.shrink(moveCount);
            if (stack.isEmpty()) player.getInventory().setItem(slot, ItemStack.EMPTY);
        }

        player.getInventory().setChanged();
        session.resetReady();
        playSound(player, SoundEvents.ITEM_PICKUP, singleItem ? 1.3f : 1.15f);
        syncBoth(server, session, false, false);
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
        removeOutgoingRequests(player.getUUID());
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

    private static void syncHub(ServerPlayer player, boolean openScreen) {
        if (player == null) return;
        MinecraftServer server = player.level().getServer();
        UUID selfId = player.getUUID();
        TradeRequest incoming = getIncomingRequest(selfId);
        TradeRequest outgoing = getOutgoingRequest(selfId);

        List<TradePayloads.OnlinePlayerEntry> players = new ArrayList<>();
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (other.getUUID().equals(selfId)) continue;
            int dist = other.level() == player.level()
                    ? (int) Math.round(player.distanceTo(other))
                    : -1;
            int status;
            if (ACTIVE_SESSIONS.containsKey(other.getUUID())) {
                status = TradePayloads.STATUS_BUSY;
            } else if (incoming != null && incoming.senderUuid().equals(other.getUUID())) {
                status = TradePayloads.STATUS_INCOMING;
            } else if (outgoing != null && outgoing.targetUuid().equals(other.getUUID())) {
                status = TradePayloads.STATUS_OUTGOING;
            } else {
                status = TradePayloads.STATUS_AVAILABLE;
            }
            players.add(new TradePayloads.OnlinePlayerEntry(
                    other.getUUID().toString(),
                    other.getName().getString(),
                    dist,
                    status
            ));
        }

        // Sort: incoming first, outgoing second, then nearest players in same dimension
        players.sort(Comparator
                .comparingInt((TradePayloads.OnlinePlayerEntry e) -> switch (e.status()) {
                    case TradePayloads.STATUS_INCOMING -> 0;
                    case TradePayloads.STATUS_OUTGOING -> 1;
                    case TradePayloads.STATUS_AVAILABLE -> 2;
                    default -> 3;
                })
                .thenComparingInt(e -> e.distanceBlocks() < 0 ? Integer.MAX_VALUE : e.distanceBlocks())
                .thenComparing(TradePayloads.OnlinePlayerEntry::name));

        int coins = PixelShopCatalog.countInInventory(player.getInventory(), ModRegistry.GOLD_COIN);
        ServerPlayNetworking.send(player, new TradePayloads.SyncTradePayload(
                openScreen,
                false,
                false,
                coins,
                incoming == null ? "" : incoming.senderUuid().toString(),
                incoming == null ? "" : incoming.senderName(),
                outgoing == null ? "" : outgoing.targetUuid().toString(),
                outgoing == null ? "" : outgoing.targetName(),
                players,
                "",
                List.of(),
                List.of(),
                false,
                false,
                0
        ));
    }

    private static void syncPlayerSession(ServerPlayer p, TradeSession session, boolean open, boolean close) {
        if (p == null) return;
        boolean isA = session.isA(p.getUUID());
        int coins = PixelShopCatalog.countInInventory(p.getInventory(), ModRegistry.GOLD_COIN);
        ServerPlayNetworking.send(p, new TradePayloads.SyncTradePayload(
                open,
                close,
                true,
                coins,
                "", "", "", "",
                List.of(),
                isA ? session.nameB : session.nameA,
                List.copyOf(isA ? session.offerA : session.offerB),
                List.copyOf(isA ? session.offerB : session.offerA),
                isA ? session.readyA : session.readyB,
                isA ? session.readyB : session.readyA,
                session.countdownSeconds()
        ));
    }

    private static void syncBoth(MinecraftServer server, TradeSession session, boolean open, boolean close) {
        syncPlayerSession(server.getPlayerList().getPlayer(session.playerA), session, open, close);
        syncPlayerSession(server.getPlayerList().getPlayer(session.playerB), session, open, close);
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
