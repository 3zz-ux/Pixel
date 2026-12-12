package com.backpackmod;

import java.util.Locale;

/**
 * Pure helper mapping vanilla log block paths (e.g. "oak_log", "spruce_wood", "stripped_cherry_log")
 * to their matching sapling block path (e.g. "oak_sapling", "mangrove_propagule").
 */
public final class TreeSaplingMatcher {
    public static String saplingPathForLogPath(String logPath) {
        if (logPath == null || logPath.isBlank()) return null;
        String clean = logPath.toLowerCase(Locale.ROOT);
        if (clean.startsWith("stripped_")) {
            clean = clean.substring("stripped_".length());
        }
        if (clean.endsWith("_log")) {
            clean = clean.substring(0, clean.length() - "_log".length());
        } else if (clean.endsWith("_wood")) {
            clean = clean.substring(0, clean.length() - "_wood".length());
        } else {
            return null;
        }
        return switch (clean) {
            case "oak" -> "oak_sapling";
            case "spruce" -> "spruce_sapling";
            case "birch" -> "birch_sapling";
            case "jungle" -> "jungle_sapling";
            case "acacia" -> "acacia_sapling";
            case "dark_oak" -> "dark_oak_sapling";
            case "cherry" -> "cherry_sapling";
            case "pale_oak" -> "pale_oak_sapling";
            case "mangrove" -> "mangrove_propagule";
            default -> null;
        };
    }

    private TreeSaplingMatcher() {}
}
