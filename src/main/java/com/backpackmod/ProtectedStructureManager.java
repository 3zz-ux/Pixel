package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted unbreakable, explosion-proof, and Safe-Zone region manager for Admin/Spawn structures
 * (Pixel Spawn City & Pixel Mob Traps).
 * - Only Creative-mode players can break or modify blocks inside any ProtectedBox.
 * - Safe-Zone boxes (safeZone = true) prevent all non-duel player damage, keep hunger full,
 *   and block hostile monster spawning everywhere EXCEPT inside nested allowMobSpawns boxes (Mob Traps!).
 */
public final class ProtectedStructureManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class ProtectedBox {
        public String id;
        public String dimension;
        public int minX;
        public int minY;
        public int minZ;
        public int maxX;
        public int maxY;
        public int maxZ;
        public String label;
        public boolean safeZone = false;
        public boolean allowMobSpawns = false;

        public ProtectedBox() {}

        public ProtectedBox(String id, String dimension,
                            int minX, int minY, int minZ,
                            int maxX, int maxY, int maxZ,
                            String label, boolean safeZone, boolean allowMobSpawns) {
            this.id = id;
            this.dimension = dimension;
            this.minX = Math.min(minX, maxX);
            this.minY = Math.min(minY, maxY);
            this.minZ = Math.min(minZ, maxZ);
            this.maxX = Math.max(minX, maxX);
            this.maxY = Math.max(minY, maxY);
            this.maxZ = Math.max(minZ, maxZ);
            this.label = label;
            this.safeZone = safeZone;
            this.allowMobSpawns = allowMobSpawns;
        }

        public boolean contains(String dim, int x, int y, int z) {
            return dim.equals(this.dimension)
                    && x >= minX && x <= maxX
                    && y >= minY && y <= maxY
                    && z >= minZ && z <= maxZ;
        }
    }

    private static final class PersistedState {
        public List<ProtectedBox> boxes = new ArrayList<>();
    }

    private static final List<ProtectedBox> BOXES = new ArrayList<>();
    private static final Map<UUID, Long> LAST_DENY_MSG_MS = new ConcurrentHashMap<>();
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        saveFile = server.getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve("pixel_protected_structures.json");
        BOXES.clear();
        LAST_DENY_MSG_MS.clear();
        if (Files.exists(saveFile)) {
            try {
                PersistedState state = GSON.fromJson(Files.readString(saveFile), PersistedState.class);
                if (state != null && state.boxes != null) {
                    for (ProtectedBox b : state.boxes) {
                        if (b != null && b.id != null && b.dimension != null) {
                            BOXES.add(b);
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
            PersistedState state = new PersistedState();
            state.boxes = new ArrayList<>(BOXES);
            Files.writeString(saveFile, GSON.toJson(state));
        } catch (IOException ignored) {
        }
    }

    public static void clearPlayerState(UUID uuid) {
        if (uuid != null) LAST_DENY_MSG_MS.remove(uuid);
    }

    public static synchronized String registerFromBounds(
            Level level, BlockPos origin, StructureBuilder.Bounds bounds, Rotation rotation, String label) {
        return registerFromBounds(level, origin, bounds, rotation, label, false, true);
    }

    public static synchronized String registerFromBounds(
            Level level, BlockPos origin, StructureBuilder.Bounds bounds, Rotation rotation,
            String label, boolean safeZone, boolean allowMobSpawns) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int[] xs = { bounds.minX(), bounds.maxX() };
        int[] ys = { bounds.minY(), bounds.maxY() };
        int[] zs = { bounds.minZ(), bounds.maxZ() };
        for (int dx : xs) {
            for (int dy : ys) {
                for (int dz : zs) {
                    BlockPos wp = StructureBuilder.transform(origin, dx, dy, dz, rotation);
                    if (wp.getX() < minX) minX = wp.getX();
                    if (wp.getY() < minY) minY = wp.getY();
                    if (wp.getZ() < minZ) minZ = wp.getZ();
                    if (wp.getX() > maxX) maxX = wp.getX();
                    if (wp.getY() > maxY) maxY = wp.getY();
                    if (wp.getZ() > maxZ) maxZ = wp.getZ();
                }
            }
        }
        String id = UUID.randomUUID().toString().substring(0, 8);
        String dim = level.dimension().identifier().toString();
        BOXES.add(new ProtectedBox(id, dim, minX, minY, minZ, maxX, maxY, maxZ, label, safeZone, allowMobSpawns));
        save();
        return id;
    }

    public static synchronized boolean unregisterBox(String id) {
        if (id == null || id.isBlank()) return false;
        boolean removed = BOXES.removeIf(b -> id.equals(b.id));
        if (removed) save();
        return removed;
    }

    public static synchronized boolean isProtected(Level level, BlockPos pos) {
        if (level == null || pos == null || BOXES.isEmpty()) return false;
        String dim = level.dimension().identifier().toString();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (ProtectedBox b : BOXES) {
            if (b.contains(dim, x, y, z)) return true;
        }
        return false;
    }

    public static synchronized boolean isInSafeZone(Level level, BlockPos pos) {
        if (level == null || pos == null || BOXES.isEmpty()) return false;
        String dim = level.dimension().identifier().toString();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (ProtectedBox b : BOXES) {
            if (b.safeZone && b.contains(dim, x, y, z)) return true;
        }
        return false;
    }

    public static synchronized String getSafeZoneLabel(Level level, BlockPos pos) {
        if (level == null || pos == null || BOXES.isEmpty()) return null;
        String dim = level.dimension().identifier().toString();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (ProtectedBox b : BOXES) {
            if (b.safeZone && b.contains(dim, x, y, z)) {
                return (b.label != null && !b.label.isBlank()) ? b.label : "Pixel Spawn";
            }
        }
        return null;
    }

    /**
     * Blocks hostile monster spawning inside Safe-Zones EXCEPT inside nested allowMobSpawns sub-boxes
     * (like the Pixel Mob Trap integrated into Pixel Spawn!).
     */
    public static synchronized boolean isNoMobSpawnAt(Level level, BlockPos pos) {
        if (level == null || pos == null || BOXES.isEmpty()) return false;
        String dim = level.dimension().identifier().toString();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        boolean inSafe = false;
        for (ProtectedBox b : BOXES) {
            if (!b.contains(dim, x, y, z)) continue;
            if (b.allowMobSpawns) return false; // Mob Trap inside Spawn overrides Safe-Zone mob suppression!
            if (b.safeZone) inSafe = true;
        }
        return inSafe;
    }

    /**
     * Only Creative-mode players may break or place/modify blocks inside a protected structure.
     * Survival & Adventure players are strictly blocked (and explosions are always blocked).
     */
    public static boolean canModify(Player player, Level level, BlockPos pos) {
        if (!isProtected(level, pos)) return true;
        if (player != null && player.isCreative()) return true;
        notifyDenied(player);
        return false;
    }

    public static BlockPos findConflict(Player player, Level level, BlockPos origin,
                                        StructureBuilder.Bounds bounds, Rotation rotation) {
        if (player != null && player.isCreative()) return null;
        if (BOXES.isEmpty()) return null;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos wp = StructureBuilder.transform(origin, x, y, z, rotation);
                    if (isProtected(level, wp)) return wp;
                }
            }
        }
        return null;
    }

    /** Keeps players inside a Safe-Zone well-fed and fire-free (unless currently in a 1v1 Duel). */
    public static void tick(MinecraftServer server) {
        if (BOXES.isEmpty() || server.getTickCount() % 20 != 0) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator() || !sp.isAlive()) continue;
            if (!isInSafeZone(sp.level(), sp.blockPosition())) continue;
            if (PixelSocialManager.isInActiveDuel(sp.getUUID())) continue;
            if (sp.getFoodData().getFoodLevel() < 20) {
                sp.getFoodData().setFoodLevel(20);
            }
            if (sp.getFoodData().getSaturationLevel() < 5.0f) {
                sp.getFoodData().setSaturation(5.0f);
            }
            if (sp.isOnFire()) {
                sp.clearFire();
            }
        }
    }

    private static void notifyDenied(Player player) {
        if (!(player instanceof ServerPlayer sp)) return;
        long now = System.currentTimeMillis();
        Long prev = LAST_DENY_MSG_MS.get(sp.getUUID());
        if (prev != null && now - prev < 1500L) return;
        LAST_DENY_MSG_MS.put(sp.getUUID(), now);
        sp.sendOverlayMessage(Component.translatable("message.backpackmod.protected_structure_no_break"));
    }

    private ProtectedStructureManager() {}
}
