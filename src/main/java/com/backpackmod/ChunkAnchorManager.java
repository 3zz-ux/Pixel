package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted Pixel Chunk Anchor Manager:
 * - Enforces per-player max anchor limit (default 2) to keep SMP servers lag-free.
 * - Keeps 1x1 (radius 0) or 3x3 (radius 1) chunks force-loaded ONLY when active AND owner or a Clan member is online.
 * - Automatically unloads chunks when owner & clan go offline or when the block is broken.
 */
public final class ChunkAnchorManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DustParticleOptions ANCHOR_DUST = new DustParticleOptions(0x38BDF8, 1.35f);

    public static final class AnchorEntry {
        public String ownerUuid;
        public String ownerName;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public int radius = 1; // 0 = 1x1 chunk, 1 = 3x3 chunks
        public boolean active = true;
        public boolean showBorders = true;

        public String posKey() { return dimension + "|" + x + "|" + y + "|" + z; }
    }

    private static final class Persisted {
        public Map<String, AnchorEntry> anchors = new LinkedHashMap<>();
    }

    private static final Map<String, AnchorEntry> ANCHORS = new ConcurrentHashMap<>();
    private static final Map<String, Set<Long>> CURRENTLY_FORCED = new ConcurrentHashMap<>(); // dim -> packed chunk longs
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_chunk_anchors.json");
        ANCHORS.clear();
        CURRENTLY_FORCED.clear();
        if (saveFile != null && Files.exists(saveFile)) {
            try {
                Persisted p = GSON.fromJson(Files.readString(saveFile), Persisted.class);
                if (p != null && p.anchors != null) {
                    ANCHORS.putAll(p.anchors);
                }
            } catch (Exception ignored) {
            }
        }
        reconcileForcedChunks(server);
    }

    public static synchronized void save() {
        if (saveFile == null) return;
        try {
            Files.createDirectories(saveFile.getParent());
            Persisted p = new Persisted();
            p.anchors = new LinkedHashMap<>(ANCHORS);
            Files.writeString(saveFile, GSON.toJson(p));
        } catch (IOException ignored) {
        }
    }

    public static synchronized void shutdown(MinecraftServer server) {
        // Release all mod-managed forced chunks cleanly before stopping
        for (Map.Entry<String, Set<Long>> e : CURRENTLY_FORCED.entrySet()) {
            ServerLevel lvl = findLevel(server, e.getKey());
            if (lvl == null) continue;
            for (long packed : e.getValue()) {
                lvl.setChunkForced(unpackX(packed), unpackZ(packed), false);
            }
        }
        CURRENTLY_FORCED.clear();
        save();
    }

    public static void onPlaced(ServerPlayer sp, BlockPos pos) {
        String uuid = sp.getStringUUID();
        int max = ModConfig.get().maxChunkAnchorsPerPlayer;
        long existing = ANCHORS.values().stream().filter(a -> uuid.equals(a.ownerUuid)).count();
        if (existing >= max && !PixelCommands.isCreativeOrAdmin(sp)) {
            sp.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            ItemStack refund = new ItemStack(ModRegistry.PIXEL_CHUNK_ANCHOR_ITEM);
            if (!sp.getInventory().add(refund)) sp.drop(refund, false);
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.anchor_limit", max)
                    .withStyle(ChatFormatting.RED));
            sp.level().playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.7f, 0.9f);
            return;
        }

        AnchorEntry a = new AnchorEntry();
        a.ownerUuid = uuid;
        a.ownerName = sp.getName().getString();
        a.dimension = sp.level().dimension().identifier().toString();
        a.x = pos.getX();
        a.y = pos.getY();
        a.z = pos.getZ();
        a.radius = 1;
        a.active = true;
        a.showBorders = true;
        ANCHORS.put(a.posKey(), a);
        save();
        reconcileForcedChunks(sp.level().getServer());

        sp.sendSystemMessage(Component.translatable("message.backpackmod.anchor_placed",
                (existing + 1), max).withStyle(ChatFormatting.AQUA));
        sp.level().playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.65f, 1.25f);
    }

    public static void onInteract(ServerPlayer sp, BlockPos pos, boolean sneaking) {
        AnchorEntry a = ANCHORS.get(posKey(sp.level(), pos));
        if (a == null) return;
        boolean allowed = a.ownerUuid.equals(sp.getStringUUID())
                || ClanManager.areSameClan(a.ownerUuid, sp.getStringUUID())
                || PixelCommands.isCreativeOrAdmin(sp);
        if (!allowed) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.anchor_not_owner", a.ownerName)
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (sneaking) {
            a.showBorders = !a.showBorders;
            sp.sendOverlayMessage(Component.translatable(
                    a.showBorders ? "message.backpackmod.anchor_borders_on" : "message.backpackmod.anchor_borders_off")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            // Cycle: 3x3 Active -> 1x1 Active -> Paused -> 3x3 Active
            if (a.active && a.radius == 1) {
                a.radius = 0;
            } else if (a.active && a.radius == 0) {
                a.active = false;
            } else {
                a.active = true;
                a.radius = 1;
            }
            String mode = !a.active ? "OFF" : (a.radius == 1 ? "3x3" : "1x1");
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.anchor_mode", mode)
                    .withStyle(a.active ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        }
        sp.level().playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.15f);
        save();
        reconcileForcedChunks(sp.level().getServer());
    }

    public static void onBroken(Level level, BlockPos pos) {
        AnchorEntry removed = ANCHORS.remove(posKey(level, pos));
        if (removed != null) {
            save();
            if (level instanceof ServerLevel sl) {
                reconcileForcedChunks(sl.getServer());
            }
        }
    }

    public static void tick(MinecraftServer server) {
        int t = server.getTickCount();
        if (t % 40 == 0) {
            reconcileForcedChunks(server);
        }
        if (t % 12 == 0 && !ANCHORS.isEmpty()) {
            renderBorders(server);
        }
    }

    public static synchronized void reconcileForcedChunks(MinecraftServer server) {
        if (server == null) return;
        Set<String> onlineUuids = new HashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            onlineUuids.add(sp.getStringUUID());
        }

        Map<String, Set<Long>> desired = new LinkedHashMap<>();
        for (AnchorEntry a : ANCHORS.values()) {
            if (!a.active) continue;
            if (!isOwnerOrClanOnline(a.ownerUuid, onlineUuids)) continue;

            int ccx = a.x >> 4;
            int ccz = a.z >> 4;
            int r = Math.max(0, Math.min(1, a.radius));
            Set<Long> set = desired.computeIfAbsent(a.dimension, k -> new HashSet<>());
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    set.add(pack(ccx + dx, ccz + dz));
                }
            }
        }

        // Unforce chunks no longer desired
        for (Map.Entry<String, Set<Long>> e : CURRENTLY_FORCED.entrySet()) {
            String dim = e.getKey();
            ServerLevel lvl = findLevel(server, dim);
            Set<Long> want = desired.getOrDefault(dim, Set.of());
            for (long packed : e.getValue()) {
                if (!want.contains(packed) && lvl != null) {
                    lvl.setChunkForced(unpackX(packed), unpackZ(packed), false);
                }
            }
        }

        // Force newly desired chunks
        for (Map.Entry<String, Set<Long>> e : desired.entrySet()) {
            String dim = e.getKey();
            ServerLevel lvl = findLevel(server, dim);
            if (lvl == null) continue;
            Set<Long> prev = CURRENTLY_FORCED.getOrDefault(dim, Set.of());
            for (long packed : e.getValue()) {
                if (!prev.contains(packed)) {
                    lvl.setChunkForced(unpackX(packed), unpackZ(packed), true);
                }
            }
        }

        CURRENTLY_FORCED.clear();
        CURRENTLY_FORCED.putAll(desired);
    }

    private static void renderBorders(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            String dim = sp.level().dimension().identifier().toString();
            for (AnchorEntry a : ANCHORS.values()) {
                if (!a.active || !a.showBorders || !dim.equals(a.dimension)) continue;
                double dx = sp.getX() - a.x;
                double dz = sp.getZ() - a.z;
                if (dx * dx + dz * dz > 96.0 * 96.0) continue;

                int r = Math.max(0, Math.min(1, a.radius));
                int minX = ((a.x >> 4) - r) << 4;
                int maxX = (((a.x >> 4) + r + 1) << 4);
                int minZ = ((a.z >> 4) - r) << 4;
                int maxZ = (((a.z >> 4) + r + 1) << 4);
                double py = a.y + 1.1;

                ServerLevel lvl = sp.level();
                for (int x = minX; x <= maxX; x += 4) {
                    lvl.sendParticles(sp, ANCHOR_DUST, true, false, x, py, minZ, 1, 0, 0, 0, 0);
                    lvl.sendParticles(sp, ANCHOR_DUST, true, false, x, py, maxZ, 1, 0, 0, 0, 0);
                }
                for (int z = minZ; z <= maxZ; z += 4) {
                    lvl.sendParticles(sp, ANCHOR_DUST, true, false, minX, py, z, 1, 0, 0, 0, 0);
                    lvl.sendParticles(sp, ANCHOR_DUST, true, false, maxX, py, z, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    private static boolean isOwnerOrClanOnline(String ownerUuid, Set<String> onlineUuids) {
        if (onlineUuids.contains(ownerUuid)) return true;
        for (String online : onlineUuids) {
            if (ClanManager.areSameClan(ownerUuid, online)) return true;
        }
        return false;
    }

    public static int countForOwner(String ownerUuid) {
        int n = 0;
        for (AnchorEntry a : ANCHORS.values()) {
            if (ownerUuid.equals(a.ownerUuid)) n++;
        }
        return n;
    }

    private static ServerLevel findLevel(MinecraftServer server, String dimStr) {
        try {
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimStr));
            return server.getLevel(key);
        } catch (Exception e) {
            return null;
        }
    }

    private static String posKey(Level level, BlockPos pos) {
        return level.dimension().identifier().toString() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private static long pack(int cx, int cz) { return ((long) cx << 32) | (cz & 0xffffffffL); }
    private static int unpackX(long p) { return (int) (p >> 32); }
    private static int unpackZ(long p) { return (int) p; }

    private ChunkAnchorManager() {}
}
