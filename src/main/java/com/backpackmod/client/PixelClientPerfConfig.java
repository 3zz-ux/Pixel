package com.backpackmod.client;

import com.backpackmod.ClaimPayloads;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Client-side performance optimization settings for Pixel mod animations,
 * AOE/Vein outline caching, and smooth GPU-rendered Land Claim chunk borders.
 * Saved locally in config/pixel_client_perf.json.
 */
public final class PixelClientPerfConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "pixel_client_perf.json";

    public enum Preset {
        QUALITY,
        BALANCED,
        PERFORMANCE
    }

    public enum BorderRenderMode {
        SMOOTH_LINES,   // Native GPU batched wireframe + corner beacons (highest FPS, zero particle lag)
        HYBRID,         // Smooth GPU lines + subtle particle accents
        PARTICLES_ONLY, // Classic server-sent dust particles
        OFF             // Locally hide all claim borders for maximum FPS
    }

    public enum OutlineMode {
        FULL,           // Cached full AOE/Vein/Tree outlines
        REDUCED,        // Cached & capped to 24 blocks for low-end GPUs
        OFF             // Disable extra AOE/Vein/Tree outlines
    }

    public enum ParticleDensity {
        OFF(0),
        LOW(1),
        MEDIUM(2),
        HIGH(3);

        public final int level;

        ParticleDensity(int level) {
            this.level = level;
        }
    }

    // Core client-side optimization fields
    public BorderRenderMode borderRenderMode = BorderRenderMode.SMOOTH_LINES;
    public int borderViewChunks = 6; // 3..10 chunks (~48..160 blocks)
    public ParticleDensity borderParticleDensity = ParticleDensity.OFF;
    public boolean smoothBorderPulse = true;
    public boolean toolSwingAnimations = true;
    public boolean backpackPhysicsAnimation = true;
    public OutlineMode outlineMode = OutlineMode.FULL;

    private static PixelClientPerfConfig instance = new PixelClientPerfConfig();
    private static Path configFile;

    public static PixelClientPerfConfig get() {
        return instance;
    }

    public static void load() {
        configFile = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        if (Files.exists(configFile)) {
            try {
                String raw = Files.readString(configFile);
                PixelClientPerfConfig loaded = GSON.fromJson(raw, PixelClientPerfConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    instance = loaded;
                    return;
                }
            } catch (Exception ignored) {
                // Fall back to defaults cleanly
            }
        }
        instance = new PixelClientPerfConfig();
        instance.sanitize();
        save();
    }

    public static void save() {
        instance.sanitize();
        if (configFile == null) {
            configFile = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        }
        try {
            Files.createDirectories(configFile.getParent());
            Files.writeString(configFile, GSON.toJson(instance));
        } catch (IOException ignored) {
        }
    }

    public void sanitize() {
        if (borderRenderMode == null) borderRenderMode = BorderRenderMode.SMOOTH_LINES;
        if (outlineMode == null) outlineMode = OutlineMode.FULL;
        if (borderParticleDensity == null) borderParticleDensity = ParticleDensity.OFF;
        borderViewChunks = Math.max(3, Math.min(10, borderViewChunks));
    }

    public void applyPreset(Preset preset) {
        switch (preset) {
            case QUALITY -> {
                borderRenderMode = BorderRenderMode.HYBRID;
                borderViewChunks = 8;
                borderParticleDensity = ParticleDensity.LOW;
                smoothBorderPulse = true;
                toolSwingAnimations = true;
                backpackPhysicsAnimation = true;
                outlineMode = OutlineMode.FULL;
            }
            case BALANCED -> {
                borderRenderMode = BorderRenderMode.SMOOTH_LINES;
                borderViewChunks = 6;
                borderParticleDensity = ParticleDensity.OFF;
                smoothBorderPulse = true;
                toolSwingAnimations = true;
                backpackPhysicsAnimation = true;
                outlineMode = OutlineMode.FULL;
            }
            case PERFORMANCE -> {
                borderRenderMode = BorderRenderMode.SMOOTH_LINES;
                borderViewChunks = 4;
                borderParticleDensity = ParticleDensity.OFF;
                smoothBorderPulse = false;
                toolSwingAnimations = false;
                backpackPhysicsAnimation = false;
                outlineMode = OutlineMode.REDUCED;
            }
        }
        save();
        syncToServer();
    }

    public Preset detectActivePreset() {
        if (borderRenderMode == BorderRenderMode.HYBRID && borderViewChunks == 8
                && borderParticleDensity == ParticleDensity.LOW && smoothBorderPulse
                && toolSwingAnimations && backpackPhysicsAnimation && outlineMode == OutlineMode.FULL) {
            return Preset.QUALITY;
        }
        if (borderRenderMode == BorderRenderMode.SMOOTH_LINES && borderViewChunks == 6
                && borderParticleDensity == ParticleDensity.OFF && smoothBorderPulse
                && toolSwingAnimations && backpackPhysicsAnimation && outlineMode == OutlineMode.FULL) {
            return Preset.BALANCED;
        }
        if (borderRenderMode == BorderRenderMode.SMOOTH_LINES && borderViewChunks == 4
                && borderParticleDensity == ParticleDensity.OFF && !smoothBorderPulse
                && !toolSwingAnimations && !backpackPhysicsAnimation && outlineMode == OutlineMode.REDUCED) {
            return Preset.PERFORMANCE;
        }
        return null;
    }

    public boolean usesGpuBorders() {
        return borderRenderMode == BorderRenderMode.SMOOTH_LINES || borderRenderMode == BorderRenderMode.HYBRID;
    }

    /** Effective particle density sent to server (automatically 0 when using SMOOTH_LINES or OFF). */
    public int effectiveServerParticleLevel() {
        return switch (borderRenderMode) {
            case SMOOTH_LINES, OFF -> 0;
            case HYBRID -> Math.max(1, borderParticleDensity.level);
            case PARTICLES_ONLY -> Math.max(1, borderParticleDensity.level == 0 ? 2 : borderParticleDensity.level);
        };
    }

    /** Sends lightweight border view distance & particle density preference to server if connected. */
    public static void syncToServer() {
        try {
            if (ClientPlayNetworking.canSend(ClaimPayloads.SyncClientPerfPayload.TYPE)) {
                PixelClientPerfConfig cfg = get();
                ClientPlayNetworking.send(new ClaimPayloads.SyncClientPerfPayload(
                        cfg.borderViewChunks,
                        cfg.effectiveServerParticleLevel()
                ));
            }
        } catch (Exception ignored) {
        }
    }
}
