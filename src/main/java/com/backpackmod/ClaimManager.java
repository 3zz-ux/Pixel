package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * World-persisted Pixel Land Claim manager:
 * - One-time 5 Pixel Coin unlock (configurable) -> FREE unlimited chunk expansion afterwards!
 * - Strict no-overlap protection so no player can ever claim or build over another player's land.
 * - Full protection: block break/place, containers, animals/villagers, PvP toggle, explosions,
 *   Hammers/Excavators, Area Flattener, and Instant Structures.
 * - 4 Permanent Pixel-Coin Upgrades (No-Entry Shield, Crop Growth Boost, Home Healing, No-Mob Spawn)
 *   that can be toggled ON/OFF freely once purchased.
 * - Live entry/exit Actionbar banners & outer-perimeter colored Particle Borders.
 */
public final class ClaimManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int[] PALETTE_COLORS = {
            0xF2C14E, // Pixel Gold
            0x38BDF8, // Pixel Cyan
            0x34D399, // Emerald
            0xF43F5E, // Crimson Rose
            0xC084FC, // Amethyst
            0xFB923C, // Sunset Orange
            0x60A5FA, // Royal Blue
            0xA3E635  // Lime
    };

    public static final class ClaimProfile {
        public String ownerUuid;
        public String ownerName;
        public String landName;
        public int colorRgb = 0x34D399;
        public boolean unlocked = false;

        public boolean allowPvp = false;
        public boolean allowVisitorDoors = true;
        public boolean showBorders = true;

        public boolean unlockedNoEntry = false;
        public boolean activeNoEntry = false;
        public boolean unlockedCropBoost = false;
        public boolean activeCropBoost = false;
        public boolean unlockedHealing = false;
        public boolean activeHealing = false;
        public boolean unlockedNoMob = false;
        public boolean activeNoMob = false;

        public Map<String, String> trusted = new LinkedHashMap<>(); // uuid -> cached name
        public Set<String> chunks = new LinkedHashSet<>(); // "dim|cx|cz"

        public boolean isTrusted(String playerUuid) {
            return ownerUuid != null && (ownerUuid.equals(playerUuid) || (trusted != null && trusted.containsKey(playerUuid)));
        }
    }

    private static final class PersistedState {
        public Map<String, ClaimProfile> profiles = new LinkedHashMap<>();
    }

    private static final Map<String, ClaimProfile> PROFILES = new ConcurrentHashMap<>();
    private static final Map<String, String> CHUNK_TO_OWNER = new ConcurrentHashMap<>();

    private record ClientBorderPref(int viewChunks, int particleDensity) {
        static final ClientBorderPref DEFAULT = new ClientBorderPref(6, 0);
    }

    // Per-player live tracking (entry banners, safe position outside No-Entry land, deny message throttle, client perf prefs)
    private static final Map<UUID, String> LAST_REGION_OWNER = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> LAST_SAFE_POS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_DENY_MSG_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, ClientBorderPref> CLIENT_BORDER_PREFS = new ConcurrentHashMap<>();
    private static final Map<UUID, String> LAST_BORDER_SYNC_CHUNK = new ConcurrentHashMap<>();
    private static Path saveFile;

    public static String chunkKey(String dimension, int cx, int cz) {
        return dimension + "|" + cx + "|" + cz;
    }

    public static String chunkKey(Level level, BlockPos pos) {
        return chunkKey(level.dimension().identifier().toString(), pos.getX() >> 4, pos.getZ() >> 4);
    }

    public static synchronized void loadForServer(MinecraftServer server) {
        Path path = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("data").resolve("pixel_claims.json");
        loadFromPath(path);
    }

    public static synchronized void loadFromPath(Path path) {
        saveFile = path;
        PROFILES.clear();
        CHUNK_TO_OWNER.clear();
        LAST_REGION_OWNER.clear();
        LAST_SAFE_POS.clear();
        LAST_DENY_MSG_MS.clear();

        if (path != null && Files.exists(path)) {
            try {
                String json = Files.readString(path);
                PersistedState state = GSON.fromJson(json, PersistedState.class);
                if (state != null && state.profiles != null) {
                    for (Map.Entry<String, ClaimProfile> e : state.profiles.entrySet()) {
                        ClaimProfile p = e.getValue();
                        if (p == null || p.ownerUuid == null || p.ownerUuid.isBlank()) continue;
                        if (p.trusted == null) p.trusted = new LinkedHashMap<>();
                        if (p.chunks == null) p.chunks = new LinkedHashSet<>();
                        if (p.landName == null || p.landName.isBlank()) {
                            p.landName = (p.ownerName != null ? p.ownerName : "Player") + "'s Land";
                        }
                        PROFILES.put(p.ownerUuid, p);
                        for (String ck : p.chunks) {
                            CHUNK_TO_OWNER.putIfAbsent(ck, p.ownerUuid);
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
            state.profiles = new LinkedHashMap<>(PROFILES);
            Files.writeString(saveFile, GSON.toJson(state));
        } catch (IOException ignored) {
        }
    }

    public static void clearPlayerState(UUID uuid) {
        LAST_REGION_OWNER.remove(uuid);
        LAST_SAFE_POS.remove(uuid);
        LAST_DENY_MSG_MS.remove(uuid);
        CLIENT_BORDER_PREFS.remove(uuid);
        LAST_BORDER_SYNC_CHUNK.remove(uuid);
    }

    public static void updateClientPerf(ServerPlayer player, int viewChunks, int particleDensity) {
        int clampedChunks = Math.max(3, Math.min(10, viewChunks));
        int clampedDensity = Math.max(0, Math.min(3, particleDensity));
        CLIENT_BORDER_PREFS.put(player.getUUID(), new ClientBorderPref(clampedChunks, clampedDensity));
        syncVisibleBordersTo(player);
    }

    public static void syncVisibleBordersTo(ServerPlayer viewer) {
        ServerLevel level = viewer.level();
        String dim = level.dimension().identifier().toString();
        int pcx = viewer.blockPosition().getX() >> 4;
        int pcz = viewer.blockPosition().getZ() >> 4;
        ClientBorderPref pref = CLIENT_BORDER_PREFS.getOrDefault(viewer.getUUID(), ClientBorderPref.DEFAULT);
        int radius = pref.viewChunks();

        LAST_BORDER_SYNC_CHUNK.put(viewer.getUUID(), dim + "|" + pcx + "|" + pcz + "|" + radius);

        List<ClaimPayloads.VisibleBorderChunk> visible = new ArrayList<>();
        if (!CHUNK_TO_OWNER.isEmpty()) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int cx = pcx + dx;
                    int cz = pcz + dz;
                    String ownerId = CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz));
                    if (ownerId == null) continue;
                    ClaimProfile profile = PROFILES.get(ownerId);
                    if (profile == null || !profile.showBorders) continue;
                    if (!level.hasChunk(cx, cz)) continue;

                    byte mask = 0;
                    if (!ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz - 1)))) mask |= ClaimPayloads.VisibleBorderChunk.EDGE_NORTH;
                    if (!ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz + 1)))) mask |= ClaimPayloads.VisibleBorderChunk.EDGE_SOUTH;
                    if (!ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx - 1, cz)))) mask |= ClaimPayloads.VisibleBorderChunk.EDGE_WEST;
                    if (!ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx + 1, cz)))) mask |= ClaimPayloads.VisibleBorderChunk.EDGE_EAST;
                    if (mask == 0) continue;

                    int sampleX = (cx << 4) + 8;
                    int sampleZ = (cz << 4) + 8;
                    int groundY = Math.max(level.getMinY() + 1,
                            level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sampleX, sampleZ));
                    visible.add(new ClaimPayloads.VisibleBorderChunk(cx, cz, groundY, profile.colorRgb, mask));
                }
            }
        }
        ServerPlayNetworking.send(viewer, new ClaimPayloads.SyncVisibleBordersPayload(dim, visible));
    }

    public static void broadcastVisibleBorders(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            syncVisibleBordersTo(sp);
        }
    }

    public static synchronized ClaimProfile getOrCreateProfile(ServerPlayer player) {
        String uuid = player.getStringUUID();
        String name = player.getName().getString();
        ClaimProfile p = PROFILES.get(uuid);
        if (p == null) {
            p = new ClaimProfile();
            p.ownerUuid = uuid;
            p.ownerName = name;
            p.landName = name + "'s Land";
            p.colorRgb = PALETTE_COLORS[Math.abs(uuid.hashCode()) % PALETTE_COLORS.length];
            PROFILES.put(uuid, p);
        } else {
            p.ownerName = name;
        }
        return p;
    }

    public static ClaimProfile getOwnerAt(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        String ownerUuid = CHUNK_TO_OWNER.get(chunkKey(level, pos));
        return ownerUuid != null ? PROFILES.get(ownerUuid) : null;
    }

    public static ClaimProfile getOwnerAt(String dim, int cx, int cz) {
        String ownerUuid = CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz));
        return ownerUuid != null ? PROFILES.get(ownerUuid) : null;
    }

    public static boolean isClaimed(Level level, BlockPos pos) {
        return getOwnerAt(level, pos) != null;
    }

    public static boolean isBypassAdmin(Player player) {
        return player instanceof ServerPlayer sp && PixelCommands.isCreativeOrAdmin(sp);
    }

    /** Checks whether {@code player} can break, place, or modify blocks at {@code pos}. */
    public static boolean canModify(Player player, Level level, BlockPos pos) {
        ClaimProfile owner = getOwnerAt(level, pos);
        if (owner == null) return true;
        if (player == null) return false;
        if (owner.isTrusted(player.getStringUUID()) || isBypassAdmin(player)) return true;
        notifyDenied(player, owner);
        return false;
    }

    /** Checks whether {@code player} can right-click/interact with a block (chests, furnaces, doors, buttons, etc.). */
    public static boolean canInteract(Player player, Level level, BlockPos pos, BlockState state) {
        ClaimProfile owner = getOwnerAt(level, pos);
        if (owner == null) return true;
        if (player == null) return false;
        if (owner.isTrusted(player.getStringUUID()) || isBypassAdmin(player)) return true;

        // Allow doors/gates/buttons/levers if the land owner enabled Visitor Doors
        if (owner.allowVisitorDoors && state != null && isVisitorInteractable(state)) {
            return true;
        }
        notifyDenied(player, owner);
        return false;
    }

    private static boolean isVisitorInteractable(BlockState state) {
        var block = state.getBlock();
        return block instanceof DoorBlock
                || block instanceof FenceGateBlock
                || block instanceof TrapDoorBlock
                || block instanceof ButtonBlock
                || block instanceof LeverBlock
                || block instanceof PressurePlateBlock
                || block == ModRegistry.PIXEL_WAYSTONE_BLOCK;
    }

    /** Checks whether {@code attacker} can hurt {@code target} inside claimed land. */
    public static boolean canAttackEntity(Player attacker, Entity target) {
        if (attacker == null || target == null) return true;
        ClaimProfile owner = getOwnerAt(target.level(), target.blockPosition());
        if (owner == null) return true;
        if (isBypassAdmin(attacker)) return true;

        // Hostile monsters are always fightable so players can defend themselves!
        if (target instanceof Monster) return true;

        // PvP check
        if (target instanceof Player) {
            if (owner.allowPvp) return true;
            notifyDenied(attacker, owner, "message.backpackmod.claim_no_pvp");
            return false;
        }

        // Animals, villagers, golems, armor stands, item frames -> owner & trusted only!
        if (owner.isTrusted(attacker.getStringUUID())) return true;
        notifyDenied(attacker, owner);
        return false;
    }

    /** Checks whether a structure footprint overlaps ANY chunk claimed by another player. */
    public static BlockPos findClaimConflict(Player player, Level level, BlockPos origin, StructureBuilder.Bounds b, Rotation rot) {
        if (level == null || player == null || isBypassAdmin(player)) return null;
        String playerUuid = player.getStringUUID();
        String dim = level.dimension().identifier().toString();

        // Check every corner & 8-block sample across the footprint to catch all touched chunks cleanly
        int stepX = Math.max(1, Math.min(8, b.maxX() - b.minX()));
        int stepZ = Math.max(1, Math.min(8, b.maxZ() - b.minZ()));
        for (int dx = b.minX(); dx <= b.maxX(); dx += stepX) {
            for (int dz = b.minZ(); dz <= b.maxZ(); dz += stepZ) {
                BlockPos wp = StructureBuilder.transform(origin, dx, 0, dz, rot);
                ClaimProfile owner = getOwnerAt(dim, wp.getX() >> 4, wp.getZ() >> 4);
                if (owner != null && !owner.isTrusted(playerUuid)) return wp;
            }
        }
        // Always check exact 4 corners too
        int[][] corners = {
                { b.minX(), b.minZ() }, { b.maxX(), b.minZ() },
                { b.minX(), b.maxZ() }, { b.maxX(), b.maxZ() }
        };
        for (int[] c : corners) {
            BlockPos wp = StructureBuilder.transform(origin, c[0], 0, c[1], rot);
            ClaimProfile owner = getOwnerAt(dim, wp.getX() >> 4, wp.getZ() >> 4);
            if (owner != null && !owner.isTrusted(playerUuid)) return wp;
        }
        return null;
    }

    /** Checks whether hostile natural monster spawns should be blocked at {@code pos}. */
    public static boolean isNoMobSpawnAt(Level level, BlockPos pos) {
        ClaimProfile owner = getOwnerAt(level, pos);
        return owner != null && owner.unlockedNoMob && owner.activeNoMob;
    }

    private static void notifyDenied(Player player, ClaimProfile owner) {
        notifyDenied(player, owner, "message.backpackmod.claim_protected");
    }

    private static void notifyDenied(Player player, ClaimProfile owner, String key) {
        if (!(player instanceof ServerPlayer sp)) return;
        long now = System.currentTimeMillis();
        long prev = LAST_DENY_MSG_MS.getOrDefault(sp.getUUID(), 0L);
        if (now - prev < 900) return;
        LAST_DENY_MSG_MS.put(sp.getUUID(), now);
        sp.sendOverlayMessage(Component.translatable(key, owner.landName, owner.ownerName));
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.5f, 1.0f);
    }

    // ==================== GUI SYNC & ACTIONS ====================

    public static void openGui(ServerPlayer player) {
        syncTo(player, true);
    }

    public static void syncTo(ServerPlayer player, boolean openScreen) {
        ClaimProfile profile = getOrCreateProfile(player);
        ModConfig cfg = ModConfig.get();
        ServerLevel level = player.level();
        String dim = level.dimension().identifier().toString();
        int centerCx = player.blockPosition().getX() >> 4;
        int centerCz = player.blockPosition().getZ() >> 4;
        String viewerUuid = player.getStringUUID();

        List<ClaimPayloads.ChunkCell> cells = new ArrayList<>(ClaimPayloads.MAP_SIZE * ClaimPayloads.MAP_SIZE);
        for (int rz = -ClaimPayloads.MAP_RADIUS; rz <= ClaimPayloads.MAP_RADIUS; rz++) {
            for (int rx = -ClaimPayloads.MAP_RADIUS; rx <= ClaimPayloads.MAP_RADIUS; rx++) {
                int cx = centerCx + rx;
                int cz = centerCz + rz;
                int[] rgb16 = sampleChunkTerrain16(level, cx, cz);
                ClaimProfile owner = getOwnerAt(dim, cx, cz);
                if (owner != null) {
                    cells.add(new ClaimPayloads.ChunkCell(
                            rx, rz, rgb16,
                            owner.ownerUuid, owner.ownerName, owner.landName,
                            owner.colorRgb, owner.isTrusted(viewerUuid)
                    ));
                } else {
                    cells.add(new ClaimPayloads.ChunkCell(rx, rz, rgb16, "", "", "", 0, false));
                }
            }
        }

        List<ClaimPayloads.PlayerEntry> trustedList = new ArrayList<>();
        for (Map.Entry<String, String> te : profile.trusted.entrySet()) {
            trustedList.add(new ClaimPayloads.PlayerEntry(te.getKey(), te.getValue(), true));
        }

        List<ClaimPayloads.PlayerEntry> onlineList = new ArrayList<>();
        var server = level.getServer();
        if (server != null) {
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other.getUUID().equals(player.getUUID())) continue;
                String oUuid = other.getStringUUID();
                onlineList.add(new ClaimPayloads.PlayerEntry(
                        oUuid, other.getName().getString(), profile.trusted.containsKey(oUuid)));
            }
        }

        int coins = PixelShopCatalog.countInInventory(player.getInventory(), ModRegistry.GOLD_COIN);

        ServerPlayNetworking.send(player, new ClaimPayloads.SyncClaimPayload(
                openScreen,
                viewerUuid,
                centerCx,
                centerCz,
                dim,
                player.getYRot(),
                coins,
                profile.unlocked,
                cfg.claimUnlockCost,
                profile.chunks.size(),
                profile.landName,
                profile.colorRgb,
                profile.allowPvp,
                profile.allowVisitorDoors,
                profile.showBorders,
                profile.unlockedNoEntry,
                profile.activeNoEntry,
                cfg.claimUpgradeNoEntryCost,
                profile.unlockedCropBoost,
                profile.activeCropBoost,
                cfg.claimUpgradeCropBoostCost,
                profile.unlockedHealing,
                profile.activeHealing,
                cfg.claimUpgradeHealingCost,
                profile.unlockedNoMob,
                profile.activeNoMob,
                cfg.claimUpgradeNoMobCost,
                cells,
                trustedList,
                onlineList
        ));
    }

    /** Samples a crisp 4x4 grid of real top-surface block map colors for a single chunk. */
    private static int[] sampleChunkTerrain16(ServerLevel level, int cx, int cz) {
        int[] out = new int[16];
        int baseX = cx << 4;
        int baseZ = cz << 4;
        boolean loaded = level.hasChunk(cx, cz);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int sz = 0; sz < 4; sz++) {
            for (int sx = 0; sx < 4; sx++) {
                int idx = sz * 4 + sx;
                if (!loaded) {
                    out[idx] = 0x222A38;
                    continue;
                }
                int wx = baseX + sx * 4 + 2;
                int wz = baseZ + sz * 4 + 2;
                int topY = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                if (topY < level.getMinY()) {
                    out[idx] = 0x1A2230;
                    continue;
                }
                mpos.set(wx, topY, wz);
                BlockState st = level.getBlockState(mpos);
                int col = st.getMapColor(level, mpos).col;
                if (col == 0 && topY > level.getMinY()) {
                    mpos.set(wx, topY - 1, wz);
                    col = level.getBlockState(mpos).getMapColor(level, mpos).col;
                }
                // Slight height shading for subtle topographic depth
                int shade = Math.max(-18, Math.min(18, (topY - 64) / 4));
                out[idx] = shiftRgb(col == 0 ? 0x3D5A3D : col, shade);
            }
        }
        return out;
    }

    private static int shiftRgb(int rgb, int delta) {
        int r = Math.max(0, Math.min(255, ((rgb >> 16) & 0xFF) + delta));
        int g = Math.max(0, Math.min(255, ((rgb >> 8) & 0xFF) + delta));
        int b = Math.max(0, Math.min(255, (rgb & 0xFF) + delta));
        return (r << 16) | (g << 8) | b;
    }

    public static synchronized void handleAction(ServerPlayer player, ClaimPayloads.ClaimActionPayload payload) {
        ClaimProfile profile = getOrCreateProfile(player);
        ModConfig cfg = ModConfig.get();
        ServerLevel level = player.level();
        String dim = level.dimension().identifier().toString();

        switch (payload.action()) {
            case ClaimPayloads.ACTION_UNLOCK_LAND -> {
                if (!profile.unlocked) {
                    int cost = cfg.claimUnlockCost;
                    if (!player.isCreative() && cost > 0) {
                        if (!PixelShopCatalog.consumeFromInventory(player.getInventory(), ModRegistry.GOLD_COIN, cost)) {
                            player.sendOverlayMessage(Component.translatable("message.backpackmod.shop_not_enough_coins", cost));
                            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                    SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 1.0f);
                            syncTo(player, false);
                            return;
                        }
                    }
                    profile.unlocked = true;
                    save();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.15f);
                    player.sendSystemMessage(Component.translatable("message.backpackmod.claim_unlocked"));
                }
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_CLAIM_CHUNK -> {
                if (!profile.unlocked) {
                    player.sendOverlayMessage(Component.translatable("message.backpackmod.claim_need_unlock", cfg.claimUnlockCost));
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 1.0f);
                    syncTo(player, false);
                    return;
                }
                // Limit clicks to the visible 9x9 radius around player for anti-spoof safety
                int pcx = player.blockPosition().getX() >> 4;
                int pcz = player.blockPosition().getZ() >> 4;
                int cx = payload.argX();
                int cz = payload.argZ();
                if (Math.abs(cx - pcx) > ClaimPayloads.MAP_RADIUS + 1 || Math.abs(cz - pcz) > ClaimPayloads.MAP_RADIUS + 1) {
                    syncTo(player, false);
                    return;
                }

                String key = chunkKey(dim, cx, cz);
                String existingOwner = CHUNK_TO_OWNER.get(key);
                if (existingOwner != null) {
                    if (!existingOwner.equals(profile.ownerUuid)) {
                        ClaimProfile other = PROFILES.get(existingOwner);
                        player.sendOverlayMessage(Component.translatable(
                                "message.backpackmod.claim_already_owned",
                                other != null ? other.ownerName : "Player"));
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 1.0f);
                    }
                    syncTo(player, false);
                    return;
                }

                CHUNK_TO_OWNER.put(key, profile.ownerUuid);
                profile.chunks.add(key);
                save();
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.25f);
                syncTo(player, false);
                broadcastVisibleBorders(level.getServer());
            }

            case ClaimPayloads.ACTION_UNCLAIM_CHUNK -> {
                int cx = payload.argX();
                int cz = payload.argZ();
                String key = chunkKey(dim, cx, cz);
                String existingOwner = CHUNK_TO_OWNER.get(key);
                boolean admin = PixelCommands.isCreativeOrAdmin(player);
                if (existingOwner != null && (existingOwner.equals(profile.ownerUuid) || admin)) {
                    CHUNK_TO_OWNER.remove(key);
                    ClaimProfile targetProfile = PROFILES.get(existingOwner);
                    if (targetProfile != null) targetProfile.chunks.remove(key);
                    save();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 0.85f);
                    broadcastVisibleBorders(level.getServer());
                }
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_ADD_TRUST -> {
                String targetUuid = payload.text() == null ? "" : payload.text().trim();
                if (!targetUuid.isEmpty() && !targetUuid.equals(profile.ownerUuid)) {
                    String resolvedName = targetUuid;
                    var server = level.getServer();
                    if (server != null) {
                        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                            if (sp.getStringUUID().equals(targetUuid)) {
                                resolvedName = sp.getName().getString();
                                sp.sendSystemMessage(Component.translatable(
                                        "message.backpackmod.claim_trusted_notify", profile.ownerName, profile.landName));
                                break;
                            }
                        }
                    }
                    profile.trusted.put(targetUuid, resolvedName);
                    save();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.45f, 1.3f);
                }
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_REMOVE_TRUST -> {
                String targetUuid = payload.text() == null ? "" : payload.text().trim();
                if (profile.trusted.remove(targetUuid) != null) {
                    save();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 0.85f);
                }
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_SET_NAME -> {
                String clean = WaystoneManager.sanitizeName(payload.text(), "");
                if (!clean.isEmpty()) {
                    profile.landName = clean;
                    save();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.6f, 1.15f);
                }
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_SET_COLOR -> {
                int col = payload.argX() & 0xFFFFFF;
                if (col != 0) {
                    profile.colorRgb = col;
                    save();
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.45f, 1.2f);
                    broadcastVisibleBorders(level.getServer());
                }
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_TOGGLE_SETTING -> {
                boolean borderToggled = false;
                switch (payload.argX()) {
                    case ClaimPayloads.SETTING_PVP -> profile.allowPvp = !profile.allowPvp;
                    case ClaimPayloads.SETTING_VISITOR_DOORS -> profile.allowVisitorDoors = !profile.allowVisitorDoors;
                    case ClaimPayloads.SETTING_SHOW_BORDERS -> {
                        profile.showBorders = !profile.showBorders;
                        borderToggled = true;
                    }
                    default -> {}
                }
                save();
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.45f, 1.1f);
                syncTo(player, false);
                if (borderToggled) {
                    broadcastVisibleBorders(level.getServer());
                }
            }

            case ClaimPayloads.ACTION_UPGRADE -> {
                handleUpgradeClick(player, profile, payload.argX(), cfg);
                syncTo(player, false);
            }

            case ClaimPayloads.ACTION_REFRESH -> syncTo(player, false);
            default -> {}
        }
    }

    private static void handleUpgradeClick(ServerPlayer player, ClaimProfile profile, int upgradeId, ModConfig cfg) {
        ServerLevel level = player.level();
        boolean alreadyUnlocked;
        int cost;
        switch (upgradeId) {
            case ClaimPayloads.UPGRADE_NO_ENTRY -> { alreadyUnlocked = profile.unlockedNoEntry; cost = cfg.claimUpgradeNoEntryCost; }
            case ClaimPayloads.UPGRADE_CROP_BOOST -> { alreadyUnlocked = profile.unlockedCropBoost; cost = cfg.claimUpgradeCropBoostCost; }
            case ClaimPayloads.UPGRADE_HEALING -> { alreadyUnlocked = profile.unlockedHealing; cost = cfg.claimUpgradeHealingCost; }
            case ClaimPayloads.UPGRADE_NO_MOB -> { alreadyUnlocked = profile.unlockedNoMob; cost = cfg.claimUpgradeNoMobCost; }
            default -> { return; }
        }

        if (!alreadyUnlocked) {
            if (!player.isCreative() && cost > 0) {
                if (!PixelShopCatalog.consumeFromInventory(player.getInventory(), ModRegistry.GOLD_COIN, cost)) {
                    player.sendOverlayMessage(Component.translatable("message.backpackmod.shop_not_enough_coins", cost));
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 1.0f);
                    return;
                }
            }
            switch (upgradeId) {
                case ClaimPayloads.UPGRADE_NO_ENTRY -> { profile.unlockedNoEntry = true; profile.activeNoEntry = true; }
                case ClaimPayloads.UPGRADE_CROP_BOOST -> { profile.unlockedCropBoost = true; profile.activeCropBoost = true; }
                case ClaimPayloads.UPGRADE_HEALING -> { profile.unlockedHealing = true; profile.activeHealing = true; }
                case ClaimPayloads.UPGRADE_NO_MOB -> { profile.unlockedNoMob = true; profile.activeNoMob = true; }
                default -> {}
            }
            save();
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.2f);
            player.sendOverlayMessage(Component.translatable("message.backpackmod.claim_upgrade_bought"));
        } else {
            switch (upgradeId) {
                case ClaimPayloads.UPGRADE_NO_ENTRY -> profile.activeNoEntry = !profile.activeNoEntry;
                case ClaimPayloads.UPGRADE_CROP_BOOST -> profile.activeCropBoost = !profile.activeCropBoost;
                case ClaimPayloads.UPGRADE_HEALING -> profile.activeHealing = !profile.activeHealing;
                case ClaimPayloads.UPGRADE_NO_MOB -> profile.activeNoMob = !profile.activeNoMob;
                default -> {}
            }
            save();
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.45f, 1.15f);
        }
    }

    // ==================== LIVE WORLD TICKING ====================

    public static void tick(MinecraftServer server) {
        int ticks = server.getTickCount();
        boolean checkEntryAndShield = (ticks % 4 == 0);
        boolean drawBorders = (ticks % 8 == 0);
        boolean tickCrops = (ticks % 20 == 0);
        boolean tickHealing = (ticks % 40 == 0);

        if (!checkEntryAndShield && !drawBorders && !tickCrops && !tickHealing) return;

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator()) continue;
            ServerLevel level = sp.level();
            BlockPos pos = sp.blockPosition();
            ClaimProfile region = getOwnerAt(level, pos);

            // 1. No-Entry Shield & Entry/Exit Actionbar Notification
            if (checkEntryAndShield) {
                boolean blockedEntry = region != null
                        && region.unlockedNoEntry && region.activeNoEntry
                        && !region.isTrusted(sp.getStringUUID())
                        && !isBypassAdmin(sp);
                if (blockedEntry) {
                    Vec3 safe = LAST_SAFE_POS.get(sp.getUUID());
                    if (safe != null && safe.distanceToSqr(sp.position()) < 64.0) {
                        sp.teleportTo(level, safe.x, safe.y, safe.z, Set.of(), sp.getYRot(), sp.getXRot(), true);
                    } else {
                        // Push straight outside the nearest chunk border
                        int cx = pos.getX() >> 4;
                        int cz = pos.getZ() >> 4;
                        double minX = cx << 4;
                        double maxX = minX + 16.0;
                        double minZ = cz << 4;
                        double maxZ = minZ + 16.0;
                        double dW = Math.abs(sp.getX() - minX);
                        double dE = Math.abs(maxX - sp.getX());
                        double dN = Math.abs(sp.getZ() - minZ);
                        double dS = Math.abs(maxZ - sp.getZ());
                        double tx = sp.getX(), tz = sp.getZ();
                        double m = Math.min(Math.min(dW, dE), Math.min(dN, dS));
                        if (m == dW) tx = minX - 1.2;
                        else if (m == dE) tx = maxX + 1.2;
                        else if (m == dN) tz = minZ - 1.2;
                        else tz = maxZ + 1.2;
                        sp.teleportTo(level, tx, sp.getY(), tz, Set.of(), sp.getYRot(), sp.getXRot(), true);
                    }
                    notifyDenied(sp, region, "message.backpackmod.claim_no_entry");
                    continue;
                }

                // Record safe position outside any No-Entry zone
                LAST_SAFE_POS.put(sp.getUUID(), sp.position());

                String newOwnerId = region != null ? region.ownerUuid : "";
                String prevOwnerId = LAST_REGION_OWNER.put(sp.getUUID(), newOwnerId);
                if (prevOwnerId != null && !prevOwnerId.equals(newOwnerId)) {
                    if (region != null) {
                        sp.sendOverlayMessage(Component.translatable(
                                "message.backpackmod.claim_enter", region.landName, region.ownerName));
                    } else {
                        sp.sendOverlayMessage(Component.translatable("message.backpackmod.claim_wilderness"));
                    }
                }
            }

            // 2. Lightweight GPU border sync (only when player enters a new chunk or dimension)
            if (tickCrops) {
                ClientBorderPref pref = CLIENT_BORDER_PREFS.getOrDefault(sp.getUUID(), ClientBorderPref.DEFAULT);
                String syncKey = level.dimension().identifier().toString()
                        + "|" + (pos.getX() >> 4) + "|" + (pos.getZ() >> 4) + "|" + pref.viewChunks();
                if (!syncKey.equals(LAST_BORDER_SYNC_CHUNK.get(sp.getUUID()))) {
                    syncVisibleBordersTo(sp);
                }
            }

            // 3. Optional Particle Borders (respects per-client particle density preference for max FPS!)
            if (drawBorders) {
                ClientBorderPref pref = CLIENT_BORDER_PREFS.getOrDefault(sp.getUUID(), ClientBorderPref.DEFAULT);
                if (pref.particleDensity() > 0) {
                    boolean cadenceMatch = switch (pref.particleDensity()) {
                        case 1 -> (ticks % 16 == 0); // LOW
                        case 2 -> (ticks % 12 == 0); // MEDIUM
                        default -> true;             // HIGH (every 8 ticks)
                    };
                    if (cadenceMatch) {
                        spawnVisibleNearbyBorders(sp, level, pref);
                    }
                }
            }

            // 4. Home Healing Upgrade (Regeneration I for owner & trusted friends)
            if (tickHealing && region != null && region.unlockedHealing && region.activeHealing
                    && region.isTrusted(sp.getStringUUID())) {
                sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 70, 0, true, false, true));
            }

            // 5. Crop Growth Boost Upgrade (accelerates crops inside claimed chunk around player)
            if (tickCrops && region != null && region.unlockedCropBoost && region.activeCropBoost) {
                boostNearbyCrops(level, pos, region);
            }
        }
    }

    /**
     * Renders optional particle ribbons & corner beacons scaled by each player's client performance setting.
     * Skipped completely when the client uses pure GPU Smooth Lines or disables borders locally.
     */
    private static void spawnVisibleNearbyBorders(ServerPlayer viewer, ServerLevel level, ClientBorderPref pref) {
        if (CHUNK_TO_OWNER.isEmpty()) return;
        String dim = level.dimension().identifier().toString();
        int pcx = viewer.blockPosition().getX() >> 4;
        int pcz = viewer.blockPosition().getZ() >> 4;
        int radiusChunks = pref.viewChunks();
        int density = pref.particleDensity();

        Map<String, DustParticleOptions> wallDustCache = new HashMap<>();
        Map<String, DustParticleOptions> pillarDustCache = new HashMap<>();

        for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
            for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
                int cx = pcx + dx;
                int cz = pcz + dz;
                String ownerId = CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz));
                if (ownerId == null) continue;
                ClaimProfile profile = PROFILES.get(ownerId);
                if (profile == null || !profile.showBorders) continue;
                if (!level.hasChunk(cx, cz)) continue;

                boolean openN = !ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz - 1)));
                boolean openS = !ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx, cz + 1)));
                boolean openW = !ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx - 1, cz)));
                boolean openE = !ownerId.equals(CHUNK_TO_OWNER.get(chunkKey(dim, cx + 1, cz)));
                if (!openN && !openS && !openW && !openE) continue;

                DustParticleOptions wallDust = wallDustCache.computeIfAbsent(
                        ownerId, k -> new DustParticleOptions(profile.colorRgb, density >= 3 ? 2.2f : 1.8f));
                DustParticleOptions pillarDust = pillarDustCache.computeIfAbsent(
                        ownerId, k -> new DustParticleOptions(profile.colorRgb, density >= 3 ? 3.0f : 2.3f));

                int minX = cx << 4;
                int minZ = cz << 4;
                int distChunks = Math.max(Math.abs(dx), Math.abs(dz));
                int step = switch (density) {
                    case 1 -> 4;
                    case 2 -> (distChunks <= 3 ? 3 : 4);
                    default -> (distChunks <= 3 ? 2 : 4);
                };

                // Horizontal glowing ribbons
                if (openN) drawBorderRibbon(viewer, level, wallDust, minX, minZ, true, 0.08, step, density);
                if (openS) drawBorderRibbon(viewer, level, wallDust, minX, minZ, true, 15.92, step, density);
                if (openW) drawBorderRibbon(viewer, level, wallDust, minX, minZ, false, 0.08, step, density);
                if (openE) drawBorderRibbon(viewer, level, wallDust, minX, minZ, false, 15.92, step, density);

                // Tall glowing corner pillars visible from far away
                if (openN && openW) drawCornerPillar(viewer, level, pillarDust, minX + 0.15, minZ + 0.15, density);
                if (openN && openE) drawCornerPillar(viewer, level, pillarDust, minX + 15.85, minZ + 0.15, density);
                if (openS && openW) drawCornerPillar(viewer, level, pillarDust, minX + 0.15, minZ + 15.85, density);
                if (openS && openE) drawCornerPillar(viewer, level, pillarDust, minX + 15.85, minZ + 15.85, density);
            }
        }
    }

    private static void drawBorderRibbon(ServerPlayer viewer, ServerLevel level, DustParticleOptions dust,
                                         int minX, int minZ, boolean alongX, double fixedOffset, int step, int density) {
        for (int i = 0; i <= 16; i += step) {
            double wx = alongX ? (minX + i) : (minX + fixedOffset);
            double wz = alongX ? (minZ + fixedOffset) : (minZ + i);
            int groundY = Math.max(level.getMinY() + 1,
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(wx), (int) Math.floor(wz)));
            level.sendParticles(viewer, dust, true, true, wx, groundY + 0.8, wz, 1, 0, 0.15, 0, 0);
            if (density >= 2) {
                level.sendParticles(viewer, dust, true, true, wx, groundY + 3.2, wz, 1, 0, 0.15, 0, 0);
            }
            if (density >= 3) {
                level.sendParticles(viewer, dust, true, true, wx, groundY + 6.0, wz, 1, 0, 0.15, 0, 0);
            }
        }
    }

    private static void drawCornerPillar(ServerPlayer viewer, ServerLevel level, DustParticleOptions dust,
                                         double wx, double wz, int density) {
        int groundY = Math.max(level.getMinY() + 1,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(wx), (int) Math.floor(wz)));
        double stepY = density >= 3 ? 2.0 : (density == 2 ? 3.5 : 5.0);
        for (double h = 1.0; h <= 20.0; h += stepY) {
            level.sendParticles(viewer, dust, true, true, wx, groundY + h, wz, 1, 0, 0.2, 0, 0);
        }
        level.sendParticles(viewer, ParticleTypes.END_ROD, true, true, wx, groundY + 21.0, wz, 1, 0.05, 0.2, 0.05, 0.0);
    }

    private static void boostNearbyCrops(ServerLevel level, BlockPos center, ClaimProfile region) {
        var rand = level.getRandom();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 10; attempt++) {
            int x = center.getX() + rand.nextInt(17) - 8;
            int y = center.getY() + rand.nextInt(7) - 3;
            int z = center.getZ() + rand.nextInt(17) - 8;
            mp.set(x, y, z);
            ClaimProfile here = getOwnerAt(level, mp);
            if (here != region) continue;
            BlockState st = level.getBlockState(mp);
            var b = st.getBlock();
            if (b instanceof CropBlock || b instanceof SugarCaneBlock || b instanceof SaplingBlock
                    || b instanceof SweetBerryBushBlock || b == Blocks.BAMBOO) {
                st.randomTick(level, mp.immutable(), rand);
                if (rand.nextInt(5) == 0) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x + 0.5, y + 0.6, z + 0.5, 1, 0.25, 0.25, 0.25, 0.0);
                }
            }
        }
    }

    private ClaimManager() {}
}
