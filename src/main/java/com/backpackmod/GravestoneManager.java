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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted Pixel Gravestone manager:
 * - Captures all items on death into a protected gravestone block (zero scatter/despawn).
 * - Gives owner a temporary Lodestone Grave Compass on respawn pointing directly to their grave.
 * - Emits a tall glowing owner-only light beam above the grave so it's easy to spot from afar.
 * - Strictly protects graves from breaking, stealing, and explosions by non-owners.
 */
public final class GravestoneManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String GRAVE_COMPASS_TAG = "pixel_grave_id";
    private static final DustParticleOptions BEAM_CYAN = new DustParticleOptions(0x38BDF8, 1.55f);
    private static final DustParticleOptions BEAM_GOLD = new DustParticleOptions(0xF2C14E, 1.35f);

    public static final class GraveEntry {
        public String id;
        public String ownerUuid;
        public String ownerName;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public long createdMs;
        public List<ItemStack> items = new ArrayList<>();

        public BlockPos pos() { return new BlockPos(x, y, z); }
        public String posKey() { return dimension + "|" + x + "|" + y + "|" + z; }
    }

    private static final Map<String, GraveEntry> GRAVES_BY_POS = new ConcurrentHashMap<>();
    private static final Map<String, String> PENDING_COMPASS_GRAVE_ID = new ConcurrentHashMap<>(); // playerUuid -> graveId
    private static Path saveFile;
    private static HolderLookup.Provider registryAccess;

    public static synchronized void loadForServer(MinecraftServer server) {
        registryAccess = server.registryAccess();
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_gravestones.json");
        GRAVES_BY_POS.clear();
        PENDING_COMPASS_GRAVE_ID.clear();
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
     * Called right when a player dies (from ALLOW_DEATH fallback or BEFORE inventory drop):
     * Captures all items into a Pixel Gravestone and clears inventory so vanilla drops nothing.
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
            if (s.isEmpty() || isGraveCompass(s)) continue;
            saved.add(s.copy());
        }
        if (saved.isEmpty()) return;

        // Clear inventory so nothing scatters on the ground
        inv.clearContent();
        inv.setChanged();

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
        entry.items = saved;

        // Ensure support block if floating over void
        if (target.getY() <= level.getMinY() + 1 && level.getBlockState(target.below()).isAir()) {
            level.setBlockAndUpdate(target.below(), Blocks.COBBLESTONE.defaultBlockState());
        }
        level.setBlockAndUpdate(target, ModRegistry.PIXEL_GRAVESTONE_BLOCK.defaultBlockState());
        GRAVES_BY_POS.put(entry.posKey(), entry);
        PENDING_COMPASS_GRAVE_ID.put(sp.getStringUUID(), entry.id);
        save();

        sp.sendSystemMessage(Component.translatable("message.backpackmod.grave_created",
                target.getX(), target.getY(), target.getZ(), saved.size()).withStyle(ChatFormatting.AQUA));
    }

    /** Gives the owner a temporary Lodestone Grave Compass upon respawn pointing to their latest grave. */
    public static void giveCompassOnRespawn(ServerPlayer sp) {
        if (sp == null) return;
        String graveId = PENDING_COMPASS_GRAVE_ID.remove(sp.getStringUUID());
        if (graveId == null) return;
        GraveEntry entry = findById(graveId);
        if (entry == null) return;

        ItemStack compass = new ItemStack(Items.COMPASS);
        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(entry.dimension));
        compass.set(DataComponents.LODESTONE_TRACKER,
                new LodestoneTracker(Optional.of(GlobalPos.of(dimKey, entry.pos())), false));
        compass.set(DataComponents.CUSTOM_NAME,
                Component.translatable("item.backpackmod.grave_compass", entry.x, entry.y, entry.z)
                        .withStyle(ChatFormatting.GOLD));
        CompoundTag tag = new CompoundTag();
        tag.putString(GRAVE_COMPASS_TAG, entry.id);
        compass.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        if (!sp.getInventory().add(compass)) {
            sp.drop(compass, false);
        }
        sp.sendOverlayMessage(Component.translatable("message.backpackmod.grave_compass_given")
                .withStyle(ChatFormatting.GOLD));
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
        removeGraveCompass(sp, g.id);

        for (ItemStack stack : g.items) {
            if (stack == null || stack.isEmpty()) continue;
            ItemStack copy = stack.copy();
            if (!sp.getInventory().add(copy)) {
                sp.drop(copy, false);
            }
        }
        sp.getInventory().setChanged();
        sp.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        sp.level().playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.25f);
        sp.level().sendParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 22, 0.35, 0.5, 0.35, 0.06);
        sp.sendOverlayMessage(Component.translatable("message.backpackmod.grave_claimed", g.items.size())
                .withStyle(ChatFormatting.GREEN));
        save();
    }

    /** Renders a glowing owner-only vertical light beam above active gravestones so owners spot them effortlessly. */
    public static void tick(MinecraftServer server) {
        if (GRAVES_BY_POS.isEmpty() || server.getTickCount() % 8 != 0) return;

        Map<String, ServerPlayer> online = new LinkedHashMap<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            online.put(sp.getStringUUID(), sp);
        }

        Iterator<Map.Entry<String, GraveEntry>> it = GRAVES_BY_POS.entrySet().iterator();
        while (it.hasNext()) {
            GraveEntry g = it.next().getValue();
            ServerPlayer owner = online.get(g.ownerUuid);
            if (owner == null) continue;
            ServerLevel level = owner.level();
            if (!level.dimension().identifier().toString().equals(g.dimension)) continue;

            double dx = owner.getX() - (g.x + 0.5);
            double dz = owner.getZ() - (g.z + 0.5);
            if (dx * dx + dz * dz > 192.0 * 192.0) continue;

            // Owner-only vertical cyan & gold beacon beam rising 36 blocks high
            double cx = g.x + 0.5;
            double cz = g.z + 0.5;
            for (int dy = 1; dy <= 36; dy += 2) {
                DustParticleOptions dust = (dy % 4 == 1) ? BEAM_CYAN : BEAM_GOLD;
                level.sendParticles(owner, dust, true, true, cx, g.y + dy * 0.85, cz, 1, 0.08, 0.12, 0.08, 0.0);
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

    private static GraveEntry findById(String id) {
        for (GraveEntry g : GRAVES_BY_POS.values()) {
            if (id.equals(g.id)) return g;
        }
        return null;
    }

    private static boolean isGraveCompass(ItemStack stack) {
        if (stack == null || !stack.is(Items.COMPASS)) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().contains(GRAVE_COMPASS_TAG);
    }

    private static void removeGraveCompass(ServerPlayer sp, String graveId) {
        Inventory inv = sp.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(Items.COMPASS)) continue;
            CustomData cd = s.get(DataComponents.CUSTOM_DATA);
            if (cd != null && graveId.equals(cd.copyTag().getStringOr(GRAVE_COMPASS_TAG, ""))) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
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
