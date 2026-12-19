package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Persistent JSON configuration for the Pixel mod (stored in config/pixel_mod.json).
 * Pure parsing/clamping helpers are kept free of Minecraft runtime classes for unit testing.
 */
public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile ModConfig instance = new ModConfig();
    private static Path configPath;

    public int xpMultiplier = 6;
    public int furnaceCookTicks = 5;
    public int veinMinerMaxBlocks = 64;
    public int treeCapitatorMaxLogs = 128;
    public boolean treeCapitatorFastLeafDecay = true;
    public boolean treeCapitatorAutoReplant = true;
    public int magnetRadius = 6;
    public boolean hammerAlwaysOutline = true;
    public int structureConfirmSeconds = 4;
    public boolean structureProtectValuableBlocks = true;
    public boolean rightClickCropHarvest = true;
    public int hoeHarvestRadius = 1;
    public int homeTeleportCooldownSeconds = 10;
    public int maxWaystonesPerPlayer = 32;
    public int maxFlattenerBlocks = 4096;
    public int claimUnlockCost = 5;
    public int claimUpgradeNoEntryCost = 15;
    public int claimUpgradeCropBoostCost = 15;
    public int claimUpgradeHealingCost = 20;
    public int claimUpgradeNoMobCost = 25;
    public boolean smartMobGriefControl = true;
    public int afkTimeoutSeconds = 180;
    public int maxChunkAnchorsPerPlayer = 2;
    public boolean gravestoneEnabled = true;
    public int maxStackSize = 64000;
    public boolean unlimitedVillagerTrades = true;
    public boolean villagerRefreshAnytime = true;

    public static ModConfig get() {
        return instance;
    }

    public static void load(Path dir) {
        configPath = dir.resolve("pixel_mod.json");
        reload();
    }

    public static void reload() {
        if (configPath == null) {
            instance = new ModConfig();
            return;
        }
        if (Files.exists(configPath)) {
            try {
                String json = Files.readString(configPath);
                instance = fromJson(json);
                save();
                return;
            } catch (IOException ignored) {
            }
        }
        instance = new ModConfig();
        save();
    }

    public static void save() {
        if (configPath == null) return;
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, instance.toJson());
        } catch (IOException ignored) {
        }
    }

    public static ModConfig fromJson(String json) {
        ModConfig cfg = null;
        if (json != null && !json.isBlank()) {
            try {
                cfg = GSON.fromJson(json, ModConfig.class);
            } catch (JsonSyntaxException ignored) {
            }
        }
        if (cfg == null) cfg = new ModConfig();
        cfg.sanitize();
        return cfg;
    }

    public String toJson() {
        sanitize();
        return GSON.toJson(this);
    }

    public void sanitize() {
        xpMultiplier = clamp(xpMultiplier, 1, 100);
        furnaceCookTicks = clamp(furnaceCookTicks, 1, 200);
        veinMinerMaxBlocks = clamp(veinMinerMaxBlocks, 1, 256);
        treeCapitatorMaxLogs = clamp(treeCapitatorMaxLogs, 1, 512);
        magnetRadius = clamp(magnetRadius, 1, 16);
        structureConfirmSeconds = clamp(structureConfirmSeconds, 0, 15);
        hoeHarvestRadius = clamp(hoeHarvestRadius, 0, 3);
        homeTeleportCooldownSeconds = clamp(homeTeleportCooldownSeconds, 0, 300);
        maxWaystonesPerPlayer = clamp(maxWaystonesPerPlayer, 1, 128);
        maxFlattenerBlocks = clamp(maxFlattenerBlocks, 64, 16384);
        claimUnlockCost = clamp(claimUnlockCost, 0, 1000);
        claimUpgradeNoEntryCost = clamp(claimUpgradeNoEntryCost, 0, 1000);
        claimUpgradeCropBoostCost = clamp(claimUpgradeCropBoostCost, 0, 1000);
        claimUpgradeHealingCost = clamp(claimUpgradeHealingCost, 0, 1000);
        claimUpgradeNoMobCost = clamp(claimUpgradeNoMobCost, 0, 1000);
        afkTimeoutSeconds = clamp(afkTimeoutSeconds, 30, 1800);
        maxChunkAnchorsPerPlayer = clamp(maxChunkAnchorsPerPlayer, 1, 16);
        maxStackSize = clamp(maxStackSize, 64, 64000);
    }

    public static List<String> keys() {
        return List.of(
                "xpMultiplier",
                "furnaceCookTicks",
                "veinMinerMaxBlocks",
                "treeCapitatorMaxLogs",
                "treeCapitatorFastLeafDecay",
                "treeCapitatorAutoReplant",
                "magnetRadius",
                "hammerAlwaysOutline",
                "structureConfirmSeconds",
                "structureProtectValuableBlocks",
                "rightClickCropHarvest",
                "hoeHarvestRadius",
                "homeTeleportCooldownSeconds",
                "maxWaystonesPerPlayer",
                "maxFlattenerBlocks",
                "claimUnlockCost",
                "claimUpgradeNoEntryCost",
                "claimUpgradeCropBoostCost",
                "claimUpgradeHealingCost",
                "claimUpgradeNoMobCost",
                "smartMobGriefControl",
                "afkTimeoutSeconds",
                "maxChunkAnchorsPerPlayer",
                "gravestoneEnabled",
                "maxStackSize",
                "unlimitedVillagerTrades",
                "villagerRefreshAnytime"
        );
    }

    public Map<String, Object> asMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("xpMultiplier", xpMultiplier);
        map.put("furnaceCookTicks", furnaceCookTicks);
        map.put("veinMinerMaxBlocks", veinMinerMaxBlocks);
        map.put("treeCapitatorMaxLogs", treeCapitatorMaxLogs);
        map.put("treeCapitatorFastLeafDecay", treeCapitatorFastLeafDecay);
        map.put("treeCapitatorAutoReplant", treeCapitatorAutoReplant);
        map.put("magnetRadius", magnetRadius);
        map.put("hammerAlwaysOutline", hammerAlwaysOutline);
        map.put("structureConfirmSeconds", structureConfirmSeconds);
        map.put("structureProtectValuableBlocks", structureProtectValuableBlocks);
        map.put("rightClickCropHarvest", rightClickCropHarvest);
        map.put("hoeHarvestRadius", hoeHarvestRadius);
        map.put("homeTeleportCooldownSeconds", homeTeleportCooldownSeconds);
        map.put("maxWaystonesPerPlayer", maxWaystonesPerPlayer);
        map.put("maxFlattenerBlocks", maxFlattenerBlocks);
        map.put("claimUnlockCost", claimUnlockCost);
        map.put("claimUpgradeNoEntryCost", claimUpgradeNoEntryCost);
        map.put("claimUpgradeCropBoostCost", claimUpgradeCropBoostCost);
        map.put("claimUpgradeHealingCost", claimUpgradeHealingCost);
        map.put("claimUpgradeNoMobCost", claimUpgradeNoMobCost);
        map.put("smartMobGriefControl", smartMobGriefControl);
        map.put("afkTimeoutSeconds", afkTimeoutSeconds);
        map.put("maxChunkAnchorsPerPlayer", maxChunkAnchorsPerPlayer);
        map.put("gravestoneEnabled", gravestoneEnabled);
        map.put("maxStackSize", maxStackSize);
        map.put("unlimitedVillagerTrades", unlimitedVillagerTrades);
        map.put("villagerRefreshAnytime", villagerRefreshAnytime);
        return map;
    }

    /** Updates a setting by key (case-insensitive) and clamps it. Returns true if valid. */
    public boolean setSetting(String key, String rawValue) {
        if (key == null || rawValue == null) return false;
        String k = key.trim().toLowerCase(Locale.ROOT);
        String v = rawValue.trim();
        try {
            switch (k) {
                case "xpmultiplier" -> xpMultiplier = Integer.parseInt(v);
                case "furnacecookticks" -> furnaceCookTicks = Integer.parseInt(v);
                case "veinminermaxblocks" -> veinMinerMaxBlocks = Integer.parseInt(v);
                case "treecapitatormaxlogs" -> treeCapitatorMaxLogs = Integer.parseInt(v);
                case "treecapitatorfastleafdecay" -> treeCapitatorFastLeafDecay = parseBoolStrict(v);
                case "treecapitatorautoreplant" -> treeCapitatorAutoReplant = parseBoolStrict(v);
                case "magnetradius" -> magnetRadius = Integer.parseInt(v);
                case "hammeralwaysoutline" -> hammerAlwaysOutline = parseBoolStrict(v);
                case "structureconfirmseconds" -> structureConfirmSeconds = Integer.parseInt(v);
                case "structureprotectvaluableblocks" -> structureProtectValuableBlocks = parseBoolStrict(v);
                case "rightclickcropharvest" -> rightClickCropHarvest = parseBoolStrict(v);
                case "hoeharvestradius" -> hoeHarvestRadius = Integer.parseInt(v);
                case "hometeleportcooldownseconds" -> homeTeleportCooldownSeconds = Integer.parseInt(v);
                case "maxwaystonesperplayer" -> maxWaystonesPerPlayer = Integer.parseInt(v);
                case "maxflattenerblocks" -> maxFlattenerBlocks = Integer.parseInt(v);
                case "claimunlockcost" -> claimUnlockCost = Integer.parseInt(v);
                case "claimupgradenoentrycost" -> claimUpgradeNoEntryCost = Integer.parseInt(v);
                case "claimupgradecropboostcost" -> claimUpgradeCropBoostCost = Integer.parseInt(v);
                case "claimupgradehealingcost" -> claimUpgradeHealingCost = Integer.parseInt(v);
                case "claimupgradenomobcost" -> claimUpgradeNoMobCost = Integer.parseInt(v);
                case "smartmobgriefcontrol" -> smartMobGriefControl = parseBoolStrict(v);
                case "afktimeoutseconds" -> afkTimeoutSeconds = Integer.parseInt(v);
                case "maxchunkanchorsperplayer" -> maxChunkAnchorsPerPlayer = Integer.parseInt(v);
                case "gravestoneenabled" -> gravestoneEnabled = parseBoolStrict(v);
                case "maxstacksize" -> maxStackSize = Integer.parseInt(v);
                case "unlimitedvillagertrades" -> unlimitedVillagerTrades = parseBoolStrict(v);
                case "villagerrefreshanytime" -> villagerRefreshAnytime = parseBoolStrict(v);
                default -> { return false; }
            }
            sanitize();
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean parseBoolStrict(String value) {
        if ("true".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value) || "1".equals(value)) return true;
        if ("false".equalsIgnoreCase(value) || "off".equalsIgnoreCase(value) || "0".equals(value)) return false;
        throw new IllegalArgumentException("Invalid boolean: " + value);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
