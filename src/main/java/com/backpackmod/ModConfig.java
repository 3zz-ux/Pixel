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
    public double furnaceCookTicks = 5.0;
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
        xpMultiplier = clamp(xpMultiplier, 1, 10000);
        furnaceCookTicks = clampDouble(furnaceCookTicks, 0.001, 2000.0);
        veinMinerMaxBlocks = clamp(veinMinerMaxBlocks, 1, 4096);
        treeCapitatorMaxLogs = clamp(treeCapitatorMaxLogs, 1, 4096);
        magnetRadius = clamp(magnetRadius, 1, 64);
        structureConfirmSeconds = clamp(structureConfirmSeconds, 0, 60);
        hoeHarvestRadius = clamp(hoeHarvestRadius, 0, 8);
        homeTeleportCooldownSeconds = clamp(homeTeleportCooldownSeconds, 0, 3600);
        maxWaystonesPerPlayer = clamp(maxWaystonesPerPlayer, 1, 512);
        maxFlattenerBlocks = clamp(maxFlattenerBlocks, 64, 65536);
        claimUnlockCost = clamp(claimUnlockCost, 0, 100000);
        claimUpgradeNoEntryCost = clamp(claimUpgradeNoEntryCost, 0, 100000);
        claimUpgradeCropBoostCost = clamp(claimUpgradeCropBoostCost, 0, 100000);
        claimUpgradeHealingCost = clamp(claimUpgradeHealingCost, 0, 100000);
        claimUpgradeNoMobCost = clamp(claimUpgradeNoMobCost, 0, 100000);
        afkTimeoutSeconds = clamp(afkTimeoutSeconds, 10, 7200);
        maxStackSize = clamp(maxStackSize, 1, 64000);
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
                case "furnacecookticks" -> furnaceCookTicks = Double.parseDouble(v.replace(',', '.'));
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

    public static String formatNumber(Object value) {
        if (value instanceof Double d) {
            double rounded = Math.round(d * 1000.0) / 1000.0;
            if (Math.abs(rounded - Math.rint(rounded)) < 1e-6) {
                return String.valueOf((long) Math.rint(rounded));
            }
            String s = String.format(Locale.ROOT, "%.3f", rounded);
            int end = s.length();
            while (end > 0 && s.charAt(end - 1) == '0') end--;
            if (end > 0 && s.charAt(end - 1) == '.') end--;
            return s.substring(0, end);
        }
        return String.valueOf(value);
    }

    private static double clampDouble(double v, double min, double max) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return min;
        return Math.max(min, Math.min(max, v));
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
