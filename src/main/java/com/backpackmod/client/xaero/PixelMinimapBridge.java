package com.backpackmod.client.xaero;

import com.backpackmod.BackpackMod;
import com.backpackmod.PixelMapPayloads;
import com.backpackmod.client.PixelClientMapData;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.HudMod;
import xaero.common.minimap.MinimapProcessor;
import xaero.common.minimap.highlight.DimensionHighlighterHandler;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.common.minimap.write.MinimapWriter;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.player.tracker.system.IRenderedPlayerTracker;
import xaero.hud.minimap.player.tracker.system.ITrackedPlayerReader;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;
import xaero.hud.minimap.world.MinimapWorldManager;

/**
 * Isolated Xaero's Minimap bridge (ONLY classloaded when xaerominimap is installed):
 * - Registers live Clan Radar RenderedPlayerTracker so Clan members appear on the Minimap anywhere in the dimension.
 * - Manages automatic Pixel Gravestone custom waypoints (auto-added on death, auto-removed on recovery!).
 * - Refreshes Minimap chunk highlights immediately whenever Land Claims or Pixel Spawn change.
 */
public final class PixelMinimapBridge {
    private static final Identifier GRAVE_WAYPOINT_GROUP = BackpackMod.id("gravestones");
    private static boolean trackerRegistered = false;
    private static String lastSyncedDim = "";
    private static boolean gravesDirty = true;

    private static final ITrackedPlayerReader<PixelMapPayloads.ClanMemberPos> CLAN_READER =
            new ITrackedPlayerReader<>() {
                @Override
                public UUID getId(PixelMapPayloads.ClanMemberPos player) {
                    return player.uuid();
                }

                @Override
                public double getX(PixelMapPayloads.ClanMemberPos player) {
                    return player.x();
                }

                @Override
                public double getY(PixelMapPayloads.ClanMemberPos player) {
                    return player.y();
                }

                @Override
                public double getZ(PixelMapPayloads.ClanMemberPos player) {
                    return player.z();
                }

                @Override
                public ResourceKey<Level> getDimension(PixelMapPayloads.ClanMemberPos player) {
                    return PixelXaeroColors.parseDimensionKey(player.dimension());
                }
            };

    private static final IRenderedPlayerTracker<PixelMapPayloads.ClanMemberPos> CLAN_TRACKER =
            new IRenderedPlayerTracker<>() {
                @Override
                public ITrackedPlayerReader<PixelMapPayloads.ClanMemberPos> getReader() {
                    return CLAN_READER;
                }

                @Override
                public Iterator<PixelMapPayloads.ClanMemberPos> getTrackedPlayerIterator() {
                    return PixelClientMapData.getClanMembers().iterator();
                }
            };

    public static void ensureRegistered() {
        if (trackerRegistered) return;
        HudMod inst = HudMod.INSTANCE;
        if (inst != null && inst.getRenderedPlayerTrackerManager() != null) {
            inst.getRenderedPlayerTrackerManager().register("pixel_clan_radar", CLAN_TRACKER);
            trackerRegistered = true;
        }
    }

    public static void onClientTick(Minecraft mc) {
        ensureRegistered();
        if (mc == null || mc.level == null || mc.player == null) return;
        String currentDim = mc.level.dimension().identifier().toString();
        if (gravesDirty || !Objects.equals(currentDim, lastSyncedDim)) {
            syncGraveWaypoints(mc);
        }
    }

    public static void syncGraveWaypoints(Minecraft mc) {
        gravesDirty = true;
        if (mc == null || mc.level == null) return;
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        if (session == null) return;
        MinimapWorldManager worldManager = session.getWorldManager();
        if (worldManager == null) return;

        Int2ObjectMap<Waypoint> custom = worldManager.getCustomWaypoints(GRAVE_WAYPOINT_GROUP);
        if (custom == null) return;

        String currentDim = mc.level.dimension().identifier().toString();
        custom.clear();

        List<PixelMapPayloads.GraveMarker> graves = PixelClientMapData.getActiveGraves();
        int idx = 1;
        for (PixelMapPayloads.GraveMarker g : graves) {
            if (!currentDim.equals(g.dimension())) continue;
            String label = g.itemCount() > 0
                    ? Component.translatable("gui.backpackmod.map_grave_waypoint_items", g.itemCount()).getString()
                    : Component.translatable("gui.backpackmod.map_grave_waypoint").getString();
            Waypoint wp = new Waypoint(
                    g.x(), g.y(), g.z(),
                    label,
                    "X",
                    WaypointColor.RED,
                    WaypointPurpose.DEATH,
                    false,
                    true);
            custom.put(idx++, wp);
        }

        lastSyncedDim = currentDim;
        gravesDirty = false;
    }

    public static void clearWaypoints() {
        lastSyncedDim = "";
        gravesDirty = true;
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        if (session == null) return;
        MinimapWorldManager worldManager = session.getWorldManager();
        if (worldManager == null) return;
        Int2ObjectMap<Waypoint> custom = worldManager.getCustomWaypoints(GRAVE_WAYPOINT_GROUP);
        if (custom != null) custom.clear();
    }

    public static void refreshHighlights() {
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        if (session == null) return;
        MinimapProcessor processor = session.getProcessor();
        if (processor == null) return;
        MinimapWriter writer = processor.getMinimapWriter();
        if (writer == null) return;
        DimensionHighlighterHandler handler = writer.getDimensionHighlightHandler();
        if (handler != null) {
            handler.requestRefresh();
        }
    }

    private PixelMinimapBridge() {}
}
