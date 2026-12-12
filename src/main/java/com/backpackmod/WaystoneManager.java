package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted multi-location Waystone manager (inspired by Waystones).
 * Supports both placed Pixel Waystone blocks (shared/global by default) and personal Warp Stone bookmarks.
 */
public final class WaystoneManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<WaystoneEntry>>() {}.getType();

    private static final List<WaystoneEntry> ENTRIES = new ArrayList<>();
    private static final Map<UUID, Long> LAST_TELEPORT_MS = new ConcurrentHashMap<>();
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        Path path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_waystones.json");
        loadFromPath(path);
    }

    public static synchronized void loadFromPath(Path path) {
        saveFile = path;
        ENTRIES.clear();
        if (path != null && Files.exists(path)) {
            try {
                String json = Files.readString(path);
                List<WaystoneEntry> loaded = GSON.fromJson(json, LIST_TYPE);
                if (loaded != null) {
                    for (WaystoneEntry e : loaded) {
                        if (e != null && e.id() != null && !e.id().isBlank()) {
                            ENTRIES.add(e);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    public static synchronized void save() {
        if (saveFile == null) return;
        try {
            Files.createDirectories(saveFile.getParent());
            Files.writeString(saveFile, GSON.toJson(ENTRIES, LIST_TYPE));
        } catch (IOException ignored) {
        }
    }

    public static synchronized void clearAll() {
        ENTRIES.clear();
        LAST_TELEPORT_MS.clear();
        saveFile = null;
    }

    public static void clearPlayerState(UUID uuid) {
        LAST_TELEPORT_MS.remove(uuid);
    }

    /** Sanitizes a user-provided waystone name (trimmed, max 32 chars). */
    public static String sanitizeName(String raw, String fallback) {
        if (raw == null) return fallback;
        String clean = raw.replace('\n', ' ').replace('\r', ' ').trim();
        if (clean.isEmpty()) return fallback;
        if (clean.length() > 32) clean = clean.substring(0, 32).trim();
        return clean.isEmpty() ? fallback : clean;
    }

    /** Pure logic add (also usable in unit tests). */
    public static synchronized WaystoneEntry addEntry(
            String name, String dimension, double x, double y, double z, float yaw, float pitch,
            String ownerUuid, String ownerName, boolean global, boolean blockBound, int maxPerOwner, boolean unlimited) {
        if (!unlimited && maxPerOwner > 0) {
            long owned = ENTRIES.stream().filter(e -> ownerUuid.equals(e.ownerUuid())).count();
            if (owned >= maxPerOwner) return null;
        }
        String finalName = sanitizeName(name, "Waystone #" + (ENTRIES.size() + 1));
        WaystoneEntry entry = new WaystoneEntry(
                UUID.randomUUID().toString().substring(0, 8),
                finalName,
                dimension,
                x, y, z, yaw, pitch,
                ownerUuid,
                ownerName,
                global,
                blockBound
        );
        ENTRIES.add(entry);
        save();
        return entry;
    }

    public static synchronized List<WaystoneEntry> getVisibleFor(String viewerUuid, boolean isAdmin) {
        List<WaystoneEntry> out = new ArrayList<>();
        for (WaystoneEntry e : ENTRIES) {
            if (e.isVisibleTo(viewerUuid, isAdmin)) out.add(e);
        }
        return out;
    }

    public static synchronized Optional<WaystoneEntry> findById(String id) {
        for (WaystoneEntry e : ENTRIES) {
            if (e.id().equals(id)) return Optional.of(e);
        }
        return Optional.empty();
    }

    public static synchronized Optional<WaystoneEntry> findByNameForPlayer(String name, String viewerUuid, boolean isAdmin) {
        if (name == null || name.isBlank()) return Optional.empty();
        String needle = name.trim().toLowerCase(Locale.ROOT);
        for (WaystoneEntry e : ENTRIES) {
            if (e.isVisibleTo(viewerUuid, isAdmin) && e.name().toLowerCase(Locale.ROOT).equals(needle)) {
                return Optional.of(e);
            }
        }
        for (WaystoneEntry e : ENTRIES) {
            if (e.isVisibleTo(viewerUuid, isAdmin) && e.name().toLowerCase(Locale.ROOT).startsWith(needle)) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    public static synchronized boolean renameEntry(String id, String newName, String actorUuid, boolean isAdmin) {
        String clean = sanitizeName(newName, "");
        if (clean.isEmpty()) return false;
        for (int i = 0; i < ENTRIES.size(); i++) {
            WaystoneEntry e = ENTRIES.get(i);
            if (e.id().equals(id)) {
                if (!e.canManage(actorUuid, isAdmin)) return false;
                ENTRIES.set(i, e.withName(clean));
                save();
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean toggleGlobal(String id, String actorUuid, boolean isAdmin) {
        for (int i = 0; i < ENTRIES.size(); i++) {
            WaystoneEntry e = ENTRIES.get(i);
            if (e.id().equals(id)) {
                if (!e.canManage(actorUuid, isAdmin)) return false;
                ENTRIES.set(i, e.withGlobal(!e.global()));
                save();
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean removeEntry(String id, String actorUuid, boolean isAdmin) {
        for (int i = 0; i < ENTRIES.size(); i++) {
            WaystoneEntry e = ENTRIES.get(i);
            if (e.id().equals(id)) {
                if (!e.canManage(actorUuid, isAdmin)) return false;
                ENTRIES.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public static synchronized void removeAtBlock(String dimension, BlockPos pos) {
        boolean removed = ENTRIES.removeIf(e ->
                e.blockBound()
                        && e.dimension().equals(dimension)
                        && Math.floor(e.x()) == pos.getX()
                        && Math.floor(e.z()) == pos.getZ()
                        && Math.abs(e.y() - (pos.getY() + 1.0)) <= 1.5
        );
        if (removed) save();
    }

    /** Migrates any legacy single-home Wave 2 attachment into a Waystone entry once. */
    private static void migrateLegacyHome(ServerPlayer player) {
        HomeLocation legacy = player.getAttached(ModRegistry.HOME_LOCATION);
        if (legacy == null) return;
        addEntry("Home", legacy.dimension(), legacy.x(), legacy.y(), legacy.z(),
                legacy.yaw(), legacy.pitch(),
                player.getStringUUID(), player.getName().getString(),
                false, false, ModConfig.get().maxWaystonesPerPlayer, true);
        player.removeAttached(ModRegistry.HOME_LOCATION);
    }

    public static void openGui(ServerPlayer player) {
        migrateLegacyHome(player);
        syncTo(player, true, false, "");
    }

    public static void openGuiForNew(ServerPlayer player) {
        migrateLegacyHome(player);
        syncTo(player, true, true, "");
    }

    public static void openGuiForPlacement(ServerPlayer player, String waystoneId) {
        migrateLegacyHome(player);
        syncTo(player, true, false, waystoneId == null ? "" : waystoneId);
    }

    public static void syncTo(ServerPlayer player, boolean openScreen) {
        syncTo(player, openScreen, false, "");
    }

    public static void syncTo(ServerPlayer player, boolean openScreen, boolean promptNewName) {
        syncTo(player, openScreen, promptNewName, "");
    }

    public static void syncTo(ServerPlayer player, boolean openScreen, boolean promptNewName, String requiredNameId) {
        boolean admin = PixelCommands.isCreativeOrAdmin(player);
        List<WaystoneEntry> visible = getVisibleFor(player.getStringUUID(), admin);
        ServerPlayNetworking.send(player, new WaystonePayloads.SyncWaystonesPayload(
                visible, openScreen, admin, player.getStringUUID(), promptNewName, requiredNameId == null ? "" : requiredNameId));
    }

    public static WaystoneEntry addAtPlayer(ServerPlayer player, String requestedName, boolean global, boolean blockBound, BlockPos blockPos) {
        return addAtPlayerInternal(player, requestedName, global, blockBound, blockPos, true);
    }

    public static WaystoneEntry addAtPlayerSilent(ServerPlayer player, String requestedName, boolean global, boolean blockBound, BlockPos blockPos) {
        return addAtPlayerInternal(player, requestedName, global, blockBound, blockPos, false);
    }

    private static WaystoneEntry addAtPlayerInternal(ServerPlayer player, String requestedName, boolean global, boolean blockBound, BlockPos blockPos, boolean announce) {
        migrateLegacyHome(player);
        boolean admin = PixelCommands.isCreativeOrAdmin(player);
        double x = blockPos != null ? blockPos.getX() + 0.5 : player.getX();
        double y = blockPos != null ? blockPos.getY() + 1.0 : player.getY();
        double z = blockPos != null ? blockPos.getZ() + 0.5 : player.getZ();
        String dim = player.level().dimension().identifier().toString();

        WaystoneEntry added = addEntry(
                requestedName, dim, x, y, z, player.getYRot(), player.getXRot(),
                player.getStringUUID(), player.getName().getString(),
                global, blockBound, ModConfig.get().maxWaystonesPerPlayer, admin
        );
        if (added == null) {
            player.sendOverlayMessage(Component.translatable("message.backpackmod.waystone_limit", ModConfig.get().maxWaystonesPerPlayer));
            return null;
        }
        if (announce) {
            ServerLevel level = player.level();
            level.sendParticles(ParticleTypes.ENCHANT, x, y + 0.8, z, 28, 0.5, 0.7, 0.5, 0.12);
            level.playSound(null, x, y, z, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.85f, 1.15f);
            player.sendSystemMessage(Component.translatable("message.backpackmod.waystone_added",
                    added.name(), Math.round(x), Math.round(y), Math.round(z)));
        }
        return added;
    }

    public static boolean teleportTo(ServerPlayer player, WaystoneEntry entry) {
        boolean admin = PixelCommands.isCreativeOrAdmin(player);
        if (!entry.isVisibleTo(player.getStringUUID(), admin)) return false;

        int cooldownSec = ModConfig.get().homeTeleportCooldownSeconds;
        long now = System.currentTimeMillis();
        if (!player.isCreative() && cooldownSec > 0) {
            long last = LAST_TELEPORT_MS.getOrDefault(player.getUUID(), 0L);
            long remainingMs = (last + cooldownSec * 1000L) - now;
            if (remainingMs > 0) {
                long sec = (remainingMs + 999) / 1000;
                player.sendOverlayMessage(Component.translatable("message.backpackmod.home_cooldown", sec));
                return false;
            }
        }

        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(entry.dimension()));
        ServerLevel targetLevel = player.level().getServer().getLevel(targetKey);
        if (targetLevel == null) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.home_missing_dim"));
            return false;
        }
        if (!player.isCreative() && cooldownSec > 0) {
            LAST_TELEPORT_MS.put(player.getUUID(), now);
        }

        ServerLevel originLevel = player.level();
        originLevel.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 32, 0.4, 0.8, 0.4, 0.2);
        originLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.0f);

        player.teleportTo(targetLevel, entry.x(), entry.y(), entry.z(), Set.of(), entry.yaw(), entry.pitch(), true);
        player.fallDistance = 0.0f;

        targetLevel.sendParticles(ParticleTypes.PORTAL, entry.x(), entry.y() + 1.0, entry.z(), 36, 0.4, 0.8, 0.4, 0.2);
        targetLevel.playSound(null, entry.x(), entry.y(), entry.z(),
                SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.15f);
        player.sendOverlayMessage(Component.translatable("message.backpackmod.waystone_teleported", entry.name()));
        return true;
    }

    public static void handleAction(ServerPlayer player, WaystonePayloads.WaystoneActionPayload payload) {
        boolean admin = PixelCommands.isCreativeOrAdmin(player);
        switch (payload.action()) {
            case WaystonePayloads.ACTION_TELEPORT -> findById(payload.id()).ifPresent(e -> teleportTo(player, e));
            case WaystonePayloads.ACTION_ADD_HERE -> {
                addAtPlayer(player, payload.text(), false, false, null);
                syncTo(player, false);
            }
            case WaystonePayloads.ACTION_RENAME -> {
                if (renameEntry(payload.id(), payload.text(), player.getStringUUID(), admin)) {
                    findById(payload.id()).ifPresent(updated -> {
                        ServerLevel level = player.level();
                        level.sendParticles(ParticleTypes.ENCHANT, updated.x(), updated.y() + 0.8, updated.z(), 24, 0.45, 0.65, 0.45, 0.1);
                        level.playSound(null, updated.x(), updated.y(), updated.z(),
                                SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.8f, 1.15f);
                        player.sendSystemMessage(Component.translatable("message.backpackmod.waystone_added",
                                updated.name(), Math.round(updated.x()), Math.round(updated.y()), Math.round(updated.z())));
                    });
                    syncTo(player, false);
                }
            }
            case WaystonePayloads.ACTION_DELETE -> {
                if (removeEntry(payload.id(), player.getStringUUID(), admin)) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.6f, 1.0f);
                    syncTo(player, false);
                }
            }
            case WaystonePayloads.ACTION_TOGGLE_GLOBAL -> {
                if (toggleGlobal(payload.id(), player.getStringUUID(), admin)) {
                    syncTo(player, false);
                }
            }
            case WaystonePayloads.ACTION_CANCEL_PLACE -> {
                findById(payload.id()).ifPresent(entry -> {
                    if (!entry.blockBound() || !entry.canManage(player.getStringUUID(), admin)) return;
                    removeEntry(entry.id(), player.getStringUUID(), admin);
                    ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(entry.dimension()));
                    ServerLevel level = player.level().getServer().getLevel(targetKey);
                    if (level != null) {
                        BlockPos bp = BlockPos.containing(entry.x(), entry.y() - 1.0, entry.z());
                        if (level.getBlockState(bp).is(ModRegistry.PIXEL_WAYSTONE_BLOCK)) {
                            level.removeBlock(bp, false);
                            level.playSound(null, bp, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);
                            if (!player.isCreative()) {
                                var refund = new net.minecraft.world.item.ItemStack(ModRegistry.PIXEL_WAYSTONE_ITEM);
                                if (!player.getInventory().add(refund)) {
                                    player.drop(refund, false);
                                }
                            }
                        }
                    }
                    player.sendOverlayMessage(Component.translatable("message.backpackmod.waystone_place_cancelled"));
                });
            }
            default -> {}
        }
    }

    private WaystoneManager() {}
}
