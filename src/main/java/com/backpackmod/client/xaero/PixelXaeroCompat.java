package com.backpackmod.client.xaero;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Soft-dependency facade for optional Xaero's Minimap & Xaero's World Map integration.
 * Never imports any xaero.* class directly, guaranteeing 100% crash-free execution
 * even when neither Xaero mod is installed.
 */
public final class PixelXaeroCompat {
    private static final boolean MINIMAP_LOADED = FabricLoader.getInstance().isModLoaded("xaerominimap");
    private static final boolean WORLDMAP_LOADED = FabricLoader.getInstance().isModLoaded("xaeroworldmap");

    public static boolean isMinimapLoaded() {
        return MINIMAP_LOADED;
    }

    public static boolean isWorldMapLoaded() {
        return WORLDMAP_LOADED;
    }

    public static void init() {
        if (WORLDMAP_LOADED) {
            try {
                PixelWorldMapBridge.ensureRegistered();
            } catch (Throwable ignored) {
            }
        }
        if (MINIMAP_LOADED) {
            try {
                PixelMinimapBridge.ensureRegistered();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void onClientTick(Minecraft mc) {
        if (WORLDMAP_LOADED) {
            try {
                PixelWorldMapBridge.ensureRegistered();
            } catch (Throwable ignored) {
            }
        }
        if (MINIMAP_LOADED) {
            try {
                PixelMinimapBridge.onClientTick(mc);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void onTerritoriesUpdated() {
        if (WORLDMAP_LOADED) {
            try {
                PixelWorldMapBridge.refreshHighlights();
            } catch (Throwable ignored) {
            }
        }
        if (MINIMAP_LOADED) {
            try {
                PixelMinimapBridge.refreshHighlights();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void onGravesUpdated() {
        if (MINIMAP_LOADED) {
            try {
                PixelMinimapBridge.syncGraveWaypoints(Minecraft.getInstance());
            } catch (Throwable ignored) {
            }
        }
    }

    public static void onDisconnect() {
        if (MINIMAP_LOADED) {
            try {
                PixelMinimapBridge.clearWaypoints();
            } catch (Throwable ignored) {
            }
        }
    }

    private PixelXaeroCompat() {}
}
