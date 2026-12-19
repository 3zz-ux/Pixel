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
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

/**
 * World-persisted unbreakable, explosion-proof, and Safe-Zone region manager for Admin/Spawn structures
 * (Pixel Spawn City & Pixel Mob Traps):
 * - Only Creative-mode players can break or modify blocks inside any ProtectedBox.
 * - Safe-Zone boxes (safeZone = true) prevent non-duel player damage, grant smooth Regeneration + No-Hunger + Speed I,
 *   and block hostile monster spawning everywhere EXCEPT inside nested allowMobSpawns boxes (Mob Traps!).
 * - Mob Trap Power Switch (ON/OFF lever) lets players toggle all 16 spawners cleanly to eliminate server lag.
 * - Persists Spawn 1v1 Duel Arena coordinates so accepted 1v1 Duels auto-teleport fighters right into the Arena!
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
        public boolean spawnersEnabled = true;
        public boolean hasSwitch = false;
        public int switchX;
        public int switchY;
        public int switchZ;
        public int lampX;
        public int lampY;
        public int lampZ;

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
            this.spawnersEnabled = true;
        }

        public boolean contains(String dim, int x, int y, int z) {
            return dim.equals(this.dimension)
                    && x >= minX && x <= maxX
                    && y >= minY && y <= maxY
                    && z >= minZ && z <= maxZ;
        }

        public boolean isSwitchAt(String dim, BlockPos pos) {
            return hasSwitch && dim.equals(this.dimension)
                    && pos.getX() == switchX && pos.getY() == switchY && pos.getZ() == switchZ;
        }
    }

    public static final class DuelArenaInfo {
        public String dimension;
        public int redX, redY, redZ;
        public float redYaw;
        public int blueX, blueY, blueZ;
        public float blueYaw;
        public int centerX, centerY, centerZ;

        public DuelArenaInfo() {}

        public DuelArenaInfo(String dimension,
                             BlockPos redPos, float redYaw,
                             BlockPos bluePos, float blueYaw,
                             BlockPos centerPos) {
            this.dimension = dimension;
            this.redX = redPos.getX();
            this.redY = redPos.getY();
            this.redZ = redPos.getZ();
            this.redYaw = redYaw;
            this.blueX = bluePos.getX();
            this.blueY = bluePos.getY();
            this.blueZ = bluePos.getZ();
            this.blueYaw = blueYaw;
            this.centerX = centerPos.getX();
            this.centerY = centerPos.getY();
            this.centerZ = centerPos.getZ();
        }
    }

    private static final class PersistedState {
        public List<ProtectedBox> boxes = new ArrayList<>();
        public DuelArenaInfo duelArena = null;
    }

    private static final List<ProtectedBox> BOXES = new ArrayList<>();
    private static final Map<UUID, Long> LAST_DENY_MSG_MS = new ConcurrentHashMap<>();
    private static volatile DuelArenaInfo duelArena;
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        saveFile = server.getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve("pixel_protected_structures.json");
        BOXES.clear();
        LAST_DENY_MSG_MS.clear();
        duelArena = null;
        if (Files.exists(saveFile)) {
            try {
                PersistedState state = GSON.fromJson(Files.readString(saveFile), PersistedState.class);
                if (state != null) {
                    if (state.boxes != null) {
                        for (ProtectedBox b : state.boxes) {
                            if (b != null && b.id != null && b.dimension != null) {
                                BOXES.add(b);
                            }
                        }
                    }
                    duelArena = state.duelArena;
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
            state.duelArena = duelArena;
            Files.writeString(saveFile, GSON.toJson(state));
        } catch (IOException ignored) {
        }
    }

    public static void clearPlayerState(UUID uuid) {
        if (uuid != null) LAST_DENY_MSG_MS.remove(uuid);
    }

    public static synchronized void registerDuelArena(Level level,
                                                      BlockPos redPos, float redYaw,
                                                      BlockPos bluePos, float blueYaw,
                                                      BlockPos centerPos) {
        if (level == null || redPos == null || bluePos == null || centerPos == null) return;
        duelArena = new DuelArenaInfo(
                level.dimension().identifier().toString(),
                redPos, redYaw, bluePos, blueYaw, centerPos);
        save();
    }

    public static DuelArenaInfo getDuelArena() {
        return duelArena;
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

    public static synchronized void registerMobTrapSwitch(String boxId, BlockPos leverPos, BlockPos lampPos) {
        if (boxId == null || leverPos == null || lampPos == null) return;
        for (ProtectedBox b : BOXES) {
            if (boxId.equals(b.id)) {
                b.hasSwitch = true;
                b.spawnersEnabled = true;
                b.switchX = leverPos.getX();
                b.switchY = leverPos.getY();
                b.switchZ = leverPos.getZ();
                b.lampX = lampPos.getX();
                b.lampY = lampPos.getY();
                b.lampZ = lampPos.getZ();
                save();
                return;
            }
        }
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
     * Used by BaseSpawnerMixin: returns false whenever a Mob Trap's ON/OFF power switch is OFF,
     * pausing all 16 spawners cleanly with zero lag.
     */
    public static synchronized boolean areSpawnersEnabledAt(Level level, BlockPos pos) {
        if (level == null || pos == null || BOXES.isEmpty()) return true;
        String dim = level.dimension().identifier().toString();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (ProtectedBox b : BOXES) {
            if (b.allowMobSpawns && b.contains(dim, x, y, z)) {
                return b.spawnersEnabled;
            }
        }
        return true;
    }

    /**
     * Toggles a Mob Trap's ON/OFF power switch when right-clicked by any player.
     * Turning OFF halts all 16 spawners immediately and clears leftover hostile mobs inside the trap.
     */
    public static synchronized boolean tryToggleMobTrapSwitch(Player player, Level level, BlockPos clickedPos) {
        if (level == null || clickedPos == null || BOXES.isEmpty()) return false;
        String dim = level.dimension().identifier().toString();
        for (ProtectedBox b : BOXES) {
            if (!b.isSwitchAt(dim, clickedPos)) continue;
            b.spawnersEnabled = !b.spawnersEnabled;
            save();

            BlockState leverState = level.getBlockState(clickedPos);
            if (leverState.hasProperty(LeverBlock.POWERED)) {
                level.setBlock(clickedPos, leverState.setValue(LeverBlock.POWERED, b.spawnersEnabled), 3);
            }
            BlockPos lampPos = new BlockPos(b.lampX, b.lampY, b.lampZ);
            BlockState lampState = level.getBlockState(lampPos);
            if (lampState.hasProperty(RedstoneLampBlock.LIT)) {
                level.setBlock(lampPos, lampState.setValue(RedstoneLampBlock.LIT, b.spawnersEnabled), 3);
            }

            if (level instanceof ServerLevel sl) {
                if (!b.spawnersEnabled) {
                    AABB box = new AABB(b.minX, b.minY, b.minZ, b.maxX + 1.0, b.maxY + 1.0, b.maxZ + 1.0);
                    int cleared = 0;
                    for (Monster m : sl.getEntitiesOfClass(Monster.class, box)) {
                        if (!m.hasCustomName() && !m.isPersistenceRequired()) {
                            sl.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.8, m.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
                            m.discard();
                            cleared++;
                        }
                    }
                    sl.playSound(null, clickedPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 0.65f);
                    sl.playSound(null, clickedPos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.55f, 1.1f);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.translatable("message.backpackmod.mob_trap_switched_off", cleared)
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                    }
                } else {
                    sl.playSound(null, clickedPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 1.25f);
                    sl.playSound(null, clickedPos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.55f, 1.35f);
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            lampPos.getX() + 0.5, lampPos.getY() + 0.6, lampPos.getZ() + 0.5,
                            10, 0.35, 0.35, 0.35, 0.05);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.translatable("message.backpackmod.mob_trap_switched_on")
                                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                    }
                }
            }
            return true;
        }
        return false;
    }

    /**
     * Blocks hostile monster spawning inside Safe-Zones EXCEPT inside nested allowMobSpawns sub-boxes
     * (like the Pixel Mob Trap integrated into Pixel Spawn — ONLY while its switch is ON!).
     */
    public static synchronized boolean isNoMobSpawnAt(Level level, BlockPos pos) {
        if (level == null || pos == null || BOXES.isEmpty()) return false;
        String dim = level.dimension().identifier().toString();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        boolean inSafe = false;
        for (ProtectedBox b : BOXES) {
            if (!b.contains(dim, x, y, z)) continue;
            if (b.allowMobSpawns) {
                return !b.spawnersEnabled; // Mob Trap spawns ONLY when switched ON!
            }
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

    /**
     * - Every 2 ticks: vacuums nearby ExperienceOrbs inside/around Mob Traps & Pixel Spawn directly to the player
     *   so XP NEVER gets physically trapped behind the Mob Trap's safe 0.4375-block strike slit or market counters!
     * - Every 20 ticks: keeps players inside a Safe-Zone healed (Regeneration II), well-fed (no hunger loss),
     *   fire-free, and agile (gentle Speed I) — paused during an active 1v1 Duel!
     */
    public static void tick(MinecraftServer server) {
        if (BOXES.isEmpty()) return;
        int tc = server.getTickCount();

        // Fast XP Orb Vacuum for Mob Traps & Pixel Spawn (runs every 2 ticks!)
        if (tc % 2 == 0) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.isSpectator() || !sp.isAlive()) continue;
                if (!isProtected(sp.level(), sp.blockPosition())) continue;
                AABB xpBox = sp.getBoundingBox().inflate(9.0, 6.0, 9.0);
                List<ExperienceOrb> orbs = sp.level().getEntitiesOfClass(ExperienceOrb.class, xpBox, ExperienceOrb::isAlive);
                for (ExperienceOrb orb : orbs) {
                    sp.takeXpDelay = 0;
                    orb.setPos(sp.getX(), sp.getY() + 0.5, sp.getZ());
                    orb.playerTouch(sp);
                }
            }
        }

        if (tc % 20 != 0) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator() || !sp.isAlive()) continue;
            if (!isInSafeZone(sp.level(), sp.blockPosition())) continue;
            if (PixelSocialManager.isInActiveDuel(sp.getUUID())) continue;

            if (sp.getFoodData().getFoodLevel() < 20) {
                sp.getFoodData().setFoodLevel(20);
            }
            if (sp.getFoodData().getSaturationLevel() < 6.0f) {
                sp.getFoodData().setSaturation(6.0f);
            }
            if (sp.isOnFire()) {
                sp.clearFire();
            }
            // Smooth Regeneration II (healing) + Saturation I (no hunger) while in Pixel Spawn Safe-Zone (no Speed!)
            sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, true, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.SATURATION, 60, 0, true, false, true));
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

    public static synchronized List<ProtectedBox> getSafeZonesSnapshot() {
        List<ProtectedBox> out = new ArrayList<>();
        for (ProtectedBox b : BOXES) {
            if (b != null && b.safeZone) out.add(b);
        }
        return out;
    }

    private ProtectedStructureManager() {}
}
