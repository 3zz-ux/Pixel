package com.backpackmod.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Persistent client-side preferences for Pixel HUD Pro (saved in config/pixel_hud_prefs.json).
 * Controlled cleanly from Pixel Hub (P) -> Settings tab!
 */
public final class PixelHudPrefs {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile PixelHudPrefs instance = new PixelHudPrefs();
    private static Path path;

    public boolean showTargetHud = true;
    public boolean showLootFeed = true;
    public boolean showTerritoryBar = true;
    public boolean showToasts = true;
    public boolean showOverheadBars = true;
    public boolean overheadShowPassive = true;

    public static PixelHudPrefs get() {
        return instance;
    }

    public static void load() {
        path = FabricLoader.getInstance().getConfigDir().resolve("pixel_hud_prefs.json");
        if (Files.exists(path)) {
            try {
                PixelHudPrefs loaded = GSON.fromJson(Files.readString(path), PixelHudPrefs.class);
                if (loaded != null) {
                    instance = loaded;
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        instance = new PixelHudPrefs();
        save();
    }

    public static void save() {
        if (path == null) {
            path = FabricLoader.getInstance().getConfigDir().resolve("pixel_hud_prefs.json");
        }
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(instance));
        } catch (IOException ignored) {
        }
    }
}
