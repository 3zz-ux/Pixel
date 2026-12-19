package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted Pixel Gravestone manager:
 * - Captures ALL items AND full player XP on death into a protected gravestone block (zero scatter/despawn).
 * - Draws animated glowing particle guide lines straight from the player toward their gravestone
 *   plus a tall vertical light beam above the grave (no compass item clutter!).
 * - Strictly protects graves from breaking, stealing, and explosions by non-owners.
 */
public final class GravestoneManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DustParticleOptions BEAM_CYAN = new DustParticleOptions(0x38BDF8, 1.55f);
    private static final DustParticleOptions BEAM_GOLD = new DustParticleOptions(0xF2C14E, 1.35f);
    private static final DustParticleOptions TRAIL_CYAN = new DustParticleOptions(0x38BDF8, 1.15f);
    private static final DustParticleOptions TRAIL_GOLD = new DustParticleOptions(0xF2C14E, 1.15f);

    public static final class GraveEntry {
        public String id;
        public String ownerUuid;
        public String ownerName;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public long createdMs;
        public int storedXp = 0;
        public List<ItemStack> items = new ArrayList<>();

        public BlockPos pos() { return new BlockPos(x, y, z); }
        public String posKey() { return dimension + "|" + x + "|" + y + "|" + z; }
    }

    private static final Map<String, GraveEntry> GRAVES_BY_POS = new ConcurrentHashMap<>();
    private static Path saveFile;
    private static HolderLookup.Provider registryAccess;

    public static synchronized void loadForServer(MinecraftServer server) {
        registryAccess = server.registryAccess();
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_gravestones.json");
        GRAVES_BY_POS.clear();
        if (saveFile == null || !Files.exists(saveFile)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(saveFile)).getAsJsonObject();
            JsonArray arr = root.getAsJsonArray("graves");
            if (arr == null) return;
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject o = el.getAsJsonObject();
                GraveEntry g = new GraveEntry();
                g.id = str(o, "id", UUID.randomUUID().toString());
                g.ownerUuid = str(o, "ownerUuid", "");
                g.ownerName = str(o, "ownerName", "Player");
                g.dimension = str(o, "dimension", "minecraft:overworld");
                g.x = o.has("x") ? o.get("x").getAsInt() : 0;
                g.y = o.has("y") ? o.get("y").getAsInt() : 64;
                g.z = o.has("z") ? o.get("z").getAsInt() : 0;
                g.createdMs = o.has("createdMs") ? o.get("createdMs").getAsLong() : System.currentTimeMillis();
                g.storedXp = o.has("storedXp") ? o.get("storedXp").getAsInt() : 0;
                if (o.has("items") && o.get("items").isJsonArray()) {
                    for (JsonElement ie : o.getAsJsonArray("items")) {
                        ItemStack.CODEC.parse(ops, ie).result().ifPresent(s -> {
                            if (!s.isEmpty()) g.items.add(s);
                        });
                    }
                }
                if (!g.ownerUuid.isBlank()) {
                    GRAVES_BY_POS.put(g.posKey(), g);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static synchronized void save() {
        if (saveFile == null || registryAccess == null) return;
        try {
            Files.createDirectories(saveFile.getParent());
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            JsonObject root = new JsonObject();
            JsonArray arr = new JsonArray();
            for (GraveEntry g : GRAVES_BY_POS.values()) {
                JsonObject o = new JsonObject();
                o.addProperty("id", g.id);
                o.addProperty("ownerUuid", g.ownerUuid);
                o.addProperty("ownerName", g.ownerName);
                o.addProperty("dimension", g.dimension);
                o.addProperty("x", g.x);
                o.addProperty("y", g.y);
                o.addProperty("z", g.z);
                o.addProperty("createdMs", g.createdMs);
                o.addProperty("storedXp", g.storedXp);
                JsonArray itemsArr = new JsonArray();
                for (ItemStack s : g.items) {
                    if (s == null || s.isEmpty()) continue;
                    ItemStack.CODEC.encodeStart(ops, s).result().ifPresent(itemsArr::add);
                }
                o.add("items", itemsArr);
                arr.add(o);
            }
            root.add("graves", arr);
            Files.writeString(saveFile, GSON.toJson(root));
        } catch (IOException ignored) {
        }
    }

    public static boolean isGraveAt(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        return GRAVES_BY_POS.containsKey(posKey(level, pos));
    }

    public static boolean canBreak(Player player, Level level, BlockPos pos) {
        if (level == null || pos == null) return true;
        GraveEntry g = GRAVES_BY_POS.get(posKey(level, pos));
        if (g == null) return true;
        if (player == null) return false;
        if (player instanceof ServerPlayer sp && PixelCommands.isCreativeOrAdmin(sp)) return true;
        if (g.ownerUuid.equals(player.getStringUUID())) return true;
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.grave_not_owner", g.ownerName)
                    .withStyle(ChatFormatting.RED));
        }
        return false;
    }

    /**
     * Captures all inventory items AND full XP points into a protected Pixel Gravestone on death,
     * clearing both inventory and player XP so vanilla drops zero items and zero XP orbs.
     */
    public static void captureOnDeath(ServerPlayer sp) {
        if (sp == null || !ModConfig.get().gravestoneEnabled) return;
        ServerLevel level = sp.level();
        Boolean keepInv = level.getGameRules().get(GameRules.KEEP_INVENTORY);
        if (Boolean.TRUE.equals(keepInv)) return;
        if (PixelSocialManager.isInActiveDuel(sp.getUUID())) return;

        Inventory inv = sp.getInventory();
        List<ItemStack> saved = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) saved.add(s.copy());
        }
        int savedXp = calculateTotalXp(sp);
        if (saved.isEmpty() && savedXp <= 0) return;

        // Clear inventory & XP so vanilla drops nothing
        inv.clearContent();
        inv.setChanged();
        sp.experienceLevel = 0;
        sp.experienceProgress = 0.0f;
        sp.totalExperience = 0;

        BlockPos target = findSafeGravePos(level, sp.blockPosition());
        String dim = level.dimension().identifier().toString();

        GraveEntry entry = new GraveEntry();
        entry.id = UUID.randomUUID().toString().substring(0, 8);
        entry.ownerUuid = sp.getStringUUID();
        entry.ownerName = sp.getName().getString();
        entry.dimension = dim;
        entry.x = target.getX();
        entry.y = target.getY();
        entry.z = target.getZ();
        entry.createdMs = System.currentTimeMillis();
        entry.storedXp = savedXp;
        entry.items = saved;

        if (target.getY() <= level.getMinY() + 1 && level.getBlockState(target.below()).isAir()) {
            level.setBlockAndUpdate(target.below(), Blocks.COBBLESTONE.defaultBlockState());
        }
        level.setBlockAndUpdate(target, ModRegistry.PIXEL_GRAVESTONE_BLOCK.defaultBlockState());
        GRAVES_BY_POS.put(entry.posKey(), entry);
        save();
        PixelMapSyncManager.syncGravesForPlayer(sp, true);

        sp.sendSystemMessage(Component.translatable("message.backpackmod.grave_created",
                target.getX(), target.getY(), target.getZ(), saved.size()).withStyle(ChatFormatting.AQUA));
    }

    /** Notifies player upon respawn that glowing guide lines are actively leading to their gravestone. */
    public static void notifyTrailOnRespawn(ServerPlayer sp) {
        if (sp == null) return;
        PixelMapSyncManager.syncGravesForPlayer(sp, true);
        if (!getForOwner(sp.getStringUUID()).isEmpty()) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.grave_trail_hint")
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    public static void tryClaim(ServerPlayer sp, BlockPos pos) {
        String key = posKey(sp.level(), pos);
        GraveEntry g = GRAVES_BY_POS.get(key);
        if (g == null) {
            sp.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            return;
        }
        boolean allowed = g.ownerUuid.equals(sp.getStringUUID()) || PixelCommands.isCreativeOrAdmin(sp);
        if (!allowed) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.grave_not_owner", g.ownerName)
                    .withStyle(ChatFormatting.RED));
            sp.level().playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.7f, 0.9f);
            return;
        }
        restoreAndRemove(sp, pos, g);
    }

    public static void onManualBreak(ServerPlayer sp, BlockPos pos) {
        String key = posKey(sp.level(), pos);
        GraveEntry g = GRAVES_BY_POS.get(key);
        if (g == null) return;
        boolean allowed = g.ownerUuid.equals(sp.getStringUUID()) || PixelCommands.isCreativeOrAdmin(sp);
        if (!allowed) return;
        restoreAndRemove(sp, pos, g);
    }

    private static void restoreAndRemove(ServerPlayer sp, BlockPos pos, GraveEntry g) {
        GRAVES_BY_POS.remove(g.posKey());

        for (ItemStack stack : g.items) {
            if (stack == null || stack.isEmpty()) continue;
            ItemStack copy = stack.copy();
            if (!sp.getInventory().add(copy)) {
                sp.drop(copy, false);
            }
        }
        sp.getInventory().setChanged();

        if (g.storedXp > 0) {
            sp.giveExperiencePoints(g.storedXp);
        }

        sp.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        sp.level().playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75f, 1.25f);
        sp.level().sendParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 24, 0.35, 0.5, 0.35, 0.06);
        sp.sendOverlayMessage(Component.translatable("message.backpackmod.grave_claimed_xp", g.items.size(), g.storedXp)
                .withStyle(ChatFormatting.GREEN));
        save();
        PixelMapSyncManager.syncGravesForPlayer(sp, true);
        if (g.ownerUuid != null && !g.ownerUuid.equals(sp.getStringUUID()) && sp.level().getServer() != null) {
            try {
                ServerPlayer owner = sp.level().getServer().getPlayerList().getPlayer(UUID.fromString(g.ownerUuid));
                if (owner != null) PixelMapSyncManager.syncGravesForPlayer(owner, true);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    /**
     * Renders owner-only glowing guiding trail lines straight from the player toward their nearest gravestone
     * (pulsing forward smoothly!) PLUS a tall beacon column directly above the gravestone.
     */
    public static void tick(MinecraftServer server) {
        int tick = server.getTickCount();
        if (GRAVES_BY_POS.isEmpty() || tick % 5 != 0) return;

        Map<String, ServerPlayer> online = new LinkedHashMap<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            online.put(sp.getStringUUID(), sp);
        }

        // Find each online player's nearest active grave in their current dimension for the guiding trail
        Map<String, GraveEntry> nearestByOwner = new LinkedHashMap<>();
        Map<String, Double> nearestDistSq = new LinkedHashMap<>();

        for (GraveEntry g : GRAVES_BY_POS.values()) {
            ServerPlayer owner = online.get(g.ownerUuid);
            if (owner == null || !owner.isAlive()) continue;
            ServerLevel level = owner.level();
            if (!level.dimension().identifier().toString().equals(g.dimension)) continue;

            double dx = (g.x + 0.5) - owner.getX();
            double dy = (g.y + 0.8) - (owner.getY() + 1.0);
            double dz = (g.z + 0.5) - owner.getZ();
            double distSq = dx * dx + dy * dy + dz * dz;

            // Track nearest grave for the directional trail
            Double prev = nearestDistSq.get(g.ownerUuid);
            if (prev == null || distSq < prev) {
                nearestDistSq.put(g.ownerUuid, distSq);
                nearestByOwner.put(g.ownerUuid, g);
            }

            // Tall vertical beacon beam above the grave (every 10 ticks, visible up to 192 blocks)
            if (tick % 10 == 0 && distSq <= 192.0 * 192.0) {
                double cx = g.x + 0.5;
                double cz = g.z + 0.5;
                for (int h = 1; h <= 36; h += 2) {
                    DustParticleOptions dust = (h % 4 == 1) ? BEAM_CYAN : BEAM_GOLD;
                    level.sendParticles(owner, dust, true, true, cx, g.y + h * 0.85, cz, 1, 0.06, 0.1, 0.06, 0.0);
                }
            }
        }

        // Draw animated glowing guide line from player toward their nearest grave!
        double phase = ((tick / 5) % 4) * 0.45;
        for (Map.Entry<String, GraveEntry> e : nearestByOwner.entrySet()) {
            ServerPlayer owner = online.get(e.getKey());
            if (owner == null) continue;
            GraveEntry g = e.getValue();
            ServerLevel level = owner.level();

            double sx = owner.getX();
            double sy = owner.getY() + 1.05;
            double sz = owner.getZ();
            double tx = g.x + 0.5;
            double ty = g.y + 0.9;
            double tz = g.z + 0.5;

            double dx = tx - sx;
            double dy = ty - sy;
            double dz = tz - sz;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < 2.2) continue;

            double ux = dx / dist;
            double uy = dy / dist;
            double uz = dz / dist;

            // Draw a glowing guiding ribbon extending up to 26 blocks in front of the player
            double maxLen = Math.min(dist - 0.5, 26.0);
            int stepIdx = 0;
            for (double d = 2.0 + phase; d <= maxLen; d += 1.65) {
                double px = sx + ux * d;
                double py = sy + uy * d;
                double pz = sz + uz * d;
                DustParticleOptions col = (stepIdx % 2 == 0) ? TRAIL_CYAN : TRAIL_GOLD;
                level.sendParticles(owner, col, true, true, px, py, pz, 1, 0.02, 0.02, 0.02, 0.0);
                stepIdx++;
            }
        }
    }

    public static List<GraveEntry> getForOwner(String ownerUuid) {
        List<GraveEntry> list = new ArrayList<>();
        for (GraveEntry g : GRAVES_BY_POS.values()) {
            if (g.ownerUuid.equals(ownerUuid)) list.add(g);
        }
        return list;
    }

    /** Exact vanilla XP point calculation from current level + progress bar. */
    private static int calculateTotalXp(ServerPlayer sp) {
        int lvl = Math.max(0, sp.experienceLevel);
        int base;
        if (lvl <= 16) {
            base = lvl * lvl + 6 * lvl;
        } else if (lvl <= 31) {
            base = (int) (2.5 * lvl * lvl - 40.5 * lvl + 360);
        } else {
            base = (int) (4.5 * lvl * lvl - 162.5 * lvl + 2220);
        }
        int barPoints = Math.round(sp.experienceProgress * sp.getXpNeededForNextLevel());
        return Math.max(0, base + barPoints);
    }

    private static BlockPos findSafeGravePos(ServerLevel level, BlockPos origin) {
        int minY = level.getMinY() + 2;
        int maxY = level.getMaxY() - 2;
        int y = Math.max(minY, Math.min(maxY, origin.getY()));
        BlockPos start = new BlockPos(origin.getX(), y, origin.getZ());

        if (isReplaceableForGrave(level, start)) return start;
        for (int r = 1; r <= 5; r++) {
            for (int dy = 0; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        BlockPos cand = start.offset(dx, dy, dz);
                        if (cand.getY() >= minY && cand.getY() <= maxY && isReplaceableForGrave(level, cand)) {
                            return cand;
                        }
                    }
                }
            }
        }
        return start;
    }

    private static boolean isReplaceableForGrave(ServerLevel level, BlockPos pos) {
        if (GRAVES_BY_POS.containsKey(posKey(level, pos))) return false;
        BlockState st = level.getBlockState(pos);
        return st.isAir() || st.canBeReplaced();
    }

    private static String posKey(Level level, BlockPos pos) {
        return level.dimension().identifier().toString() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : def;
    }

    private GravestoneManager() {}
}
