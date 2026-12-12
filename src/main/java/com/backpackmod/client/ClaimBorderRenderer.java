package com.backpackmod.client;

import com.backpackmod.ClaimPayloads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Ultra-smooth, single-batch GPU renderer for Pixel Land Claim outer borders and tall far-visible corner beacons.
 * Renders all visible territories in ONE batched RenderTypes.lines() call per frame with zero particle spam,
 * distance-based chunk culling, and optional gentle alpha breathing controlled by {@link PixelClientPerfConfig}.
 */
public final class ClaimBorderRenderer {
    private static volatile String cachedDimension = "";
    private static volatile List<ClaimPayloads.VisibleBorderChunk> cachedChunks = List.of();

    public static void updateBorders(String dimension, List<ClaimPayloads.VisibleBorderChunk> chunks) {
        cachedDimension = dimension == null ? "" : dimension;
        cachedChunks = (chunks == null || chunks.isEmpty()) ? List.of() : List.copyOf(chunks);
    }

    public static void clear() {
        cachedDimension = "";
        cachedChunks = List.of();
    }

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            PixelClientPerfConfig cfg = PixelClientPerfConfig.get();
            if (!cfg.usesGpuBorders()) return;

            List<ClaimPayloads.VisibleBorderChunk> chunks = cachedChunks;
            if (chunks.isEmpty()) return;

            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            if (level == null) return;
            String curDim = level.dimension().identifier().toString();
            if (!curDim.equals(cachedDimension)) return;

            Vec3 camPos = context.levelState().cameraRenderState.pos;
            int camCx = ((int) Math.floor(camPos.x)) >> 4;
            int camCz = ((int) Math.floor(camPos.z)) >> 4;
            int maxChunks = cfg.borderViewChunks;

            // Optional smooth breathing alpha shimmer (zero math when disabled)
            float pulse = 1.0f;
            if (cfg.smoothBorderPulse) {
                double sec = (System.nanoTime() * 1e-9) * 2.2;
                pulse = 0.86f + 0.14f * (float) Math.sin(sec);
            }
            final int railAlpha = Math.max(120, Math.min(255, (int) (220 * pulse)));
            final int pillarAlpha = Math.max(160, Math.min(255, (int) (255 * pulse)));

            float lineWidth = Math.max(2.6f,
                    context.gameRenderer().gameRenderState().windowRenderState.appropriateLineWidth);

            PoseStack poseStack = context.poseStack();
            SubmitNodeCollector collector = context.submitNodeCollector();

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
                for (int i = 0; i < chunks.size(); i++) {
                    ClaimPayloads.VisibleBorderChunk c = chunks.get(i);
                    int dx = Math.abs(c.chunkX() - camCx);
                    int dz = Math.abs(c.chunkZ() - camCz);
                    if (dx > maxChunks || dz > maxChunks) continue;

                    byte mask = c.edgeMask();
                    if (mask == 0) continue;

                    int rgb = c.colorRgb();
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b = rgb & 0xFF;

                    float minX = (c.chunkX() << 4) + 0.03f;
                    float maxX = (c.chunkX() << 4) + 15.97f;
                    float minZ = (c.chunkZ() << 4) + 0.03f;
                    float maxZ = (c.chunkZ() << 4) + 15.97f;
                    float baseY = c.groundY() + 0.35f;

                    boolean openN = (mask & ClaimPayloads.VisibleBorderChunk.EDGE_NORTH) != 0;
                    boolean openS = (mask & ClaimPayloads.VisibleBorderChunk.EDGE_SOUTH) != 0;
                    boolean openW = (mask & ClaimPayloads.VisibleBorderChunk.EDGE_WEST) != 0;
                    boolean openE = (mask & ClaimPayloads.VisibleBorderChunk.EDGE_EAST) != 0;

                    // 3 stacked horizontal glowing rails + midpoint stanchion on each exposed outer edge
                    if (openN) emitEdgeWall(pose, vc, minX, minZ, maxX, minZ, baseY, r, g, b, railAlpha, lineWidth);
                    if (openS) emitEdgeWall(pose, vc, minX, maxZ, maxX, maxZ, baseY, r, g, b, railAlpha, lineWidth);
                    if (openW) emitEdgeWall(pose, vc, minX, minZ, minX, maxZ, baseY, r, g, b, railAlpha, lineWidth);
                    if (openE) emitEdgeWall(pose, vc, maxX, minZ, maxX, maxZ, baseY, r, g, b, railAlpha, lineWidth);

                    // Tall unmistakable 22-block glowing corner beacon columns visible from far away
                    if (openN && openW) emitCornerBeacon(pose, vc, minX, minZ, baseY, r, g, b, pillarAlpha, lineWidth);
                    if (openN && openE) emitCornerBeacon(pose, vc, maxX, minZ, baseY, r, g, b, pillarAlpha, lineWidth);
                    if (openS && openW) emitCornerBeacon(pose, vc, minX, maxZ, baseY, r, g, b, pillarAlpha, lineWidth);
                    if (openS && openE) emitCornerBeacon(pose, vc, maxX, maxZ, baseY, r, g, b, pillarAlpha, lineWidth);
                }
            });

            poseStack.popPose();
        });
    }

    private static void emitEdgeWall(PoseStack.Pose pose, VertexConsumer vc,
                                     float x1, float z1, float x2, float z2, float baseY,
                                     int r, int g, int b, int a, float lineWidth) {
        // Three horizontal glowing rails: low (baseY), mid (+3.0), high (+6.0)
        float yLow = baseY;
        float yMid = baseY + 3.0f;
        float yHigh = baseY + 6.0f;
        float nx = (x2 == x1) ? 0f : 1f;
        float nz = (z2 == z1) ? 0f : 1f;

        emitLine(pose, vc, x1, yLow, z1, x2, yLow, z2, r, g, b, a, nx, 0f, nz, lineWidth);
        emitLine(pose, vc, x1, yMid, z1, x2, yMid, z2, r, g, b, a, nx, 0f, nz, lineWidth);
        emitLine(pose, vc, x1, yHigh, z1, x2, yHigh, z2, r, g, b, a, nx, 0f, nz, lineWidth);

        // Clean vertical posts at endpoints & midpoint so the boundary reads like an energy fence
        float midX = (x1 + x2) * 0.5f;
        float midZ = (z1 + z2) * 0.5f;
        int postA = Math.max(90, a - 40);
        emitLine(pose, vc, x1, yLow, z1, x1, yHigh, z1, r, g, b, postA, 0f, 1f, 0f, lineWidth);
        emitLine(pose, vc, midX, yLow, midZ, midX, yHigh, midZ, r, g, b, postA, 0f, 1f, 0f, lineWidth);
        emitLine(pose, vc, x2, yLow, z2, x2, yHigh, z2, r, g, b, postA, 0f, 1f, 0f, lineWidth);
    }

    private static void emitCornerBeacon(PoseStack.Pose pose, VertexConsumer vc,
                                         float x, float z, float baseY,
                                         int r, int g, int b, int a, float lineWidth) {
        float topY = baseY + 22.0f;
        // Bright double-thickness vertical beacon column + glowing white-tinted X crown at top
        emitLine(pose, vc, x, baseY, z, x, topY, z, r, g, b, a, 0f, 1f, 0f, lineWidth * 1.25f);
        int br = Math.min(255, r + 65);
        int bg = Math.min(255, g + 65);
        int bb = Math.min(255, b + 65);
        emitLine(pose, vc, x - 0.55f, topY, z, x + 0.55f, topY, z, br, bg, bb, a, 1f, 0f, 0f, lineWidth);
        emitLine(pose, vc, x, topY, z - 0.55f, x, topY, z + 0.55f, br, bg, bb, a, 0f, 0f, 1f, lineWidth);
        emitLine(pose, vc, x, topY - 0.7f, z, x, topY + 0.9f, z, 255, 255, 255, a, 0f, 1f, 0f, lineWidth);
    }

    private static void emitLine(PoseStack.Pose pose, VertexConsumer vc,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 int r, int g, int b, int a,
                                 float nx, float ny, float nz,
                                 float lineWidth) {
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
    }

    private ClaimBorderRenderer() {}
}
