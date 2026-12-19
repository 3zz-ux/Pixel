package com.backpackmod.client;

import com.backpackmod.PixelHudPayloads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 3D Floating Overhead Health Bars (Pixel HUD Pro):
 * - Renders sleek, billboarded 3D health bars above mobs, animals, villagers, and other players
 *   within 12 blocks in front of the player AND in direct line of sight (NEVER through walls!).
 * - Features smooth animated white damage-trail drain, green->gold->red HP gradient,
 *   golden Absorption bar, exact HP readout, Villager profession, and Clan/Duel/PvP color accents!
 */
public final class PixelOverheadHealthRenderer {
    private static final double MAX_RANGE = 12.0;
    private static final int MAX_BARS = 24;
    private static final int FULL_BRIGHT = 0x00F000F0;

    private record BarData(
            double x, double y, double z,
            double distSq,
            String name,
            String hpLabel,
            float hpPct,
            float trailPct,
            float absPct,
            int barWidth,
            int accentArgb,
            int nameArgb
    ) {}

    private static final RenderStateDataKey<List<BarData>> OVERHEAD_BARS_KEY =
            RenderStateDataKey.create(() -> "backpackmod:overhead_health_bars");

    private static final Map<Integer, Float> TRAIL_HP = new HashMap<>();
    private static final Map<Integer, Long> TRAIL_SEEN = new HashMap<>();
    private static long lastFrameNs = System.nanoTime();

    public static void clear() {
        TRAIL_HP.clear();
        TRAIL_SEEN.clear();
    }

    public static void register() {
        LevelExtractionEvents.END_EXTRACTION.register(ctx -> {
            if (!PixelHudPrefs.get().showOverheadBars || !PixelHudOverlay.isEnabled()) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            ClientLevel level = ctx.level();
            if (player == null || level == null || mc.gui.hud.isHidden()) return;

            long nowNs = System.nanoTime();
            float dt = Math.max(0.001f, Math.min(0.1f, (nowNs - lastFrameNs) / 1_000_000_000f));
            lastFrameNs = nowNs;
            long nowMs = System.currentTimeMillis();

            float partialTick = ctx.deltaTracker().getGameTimeDeltaPartialTick(true);
            Vec3 camPos = ctx.camera().position();
            Vec3 look = player.getViewVector(partialTick).normalize();
            AABB searchBox = player.getBoundingBox().inflate(MAX_RANGE + 1.0);
            boolean showPassive = PixelHudPrefs.get().overheadShowPassive;

            List<BarData> bars = new ArrayList<>();
            for (Entity e : level.getEntities(player, searchBox)) {
                if (!(e instanceof LivingEntity le)) continue;
                if (le == player || !le.isAlive() || le.isSpectator() || le.isInvisibleTo(player)) continue;
                if (le instanceof ArmorStand) continue;

                boolean isBoss = le.getMaxHealth() >= 80f;
                boolean isPlayer = le instanceof Player;
                boolean isMonster = le instanceof Monster;
                if (!showPassive && !isPlayer && !isMonster && !isBoss) continue;

                Vec3 pos = le.getPosition(partialTick);
                double centerY = pos.y + le.getBbHeight() * 0.55;
                Vec3 toEntity = new Vec3(pos.x - camPos.x, centerY - camPos.y, pos.z - camPos.z);
                double distSq = toEntity.lengthSqr();
                if (distSq > MAX_RANGE * MAX_RANGE || distSq < 0.15) continue;

                // Must be in front of the player
                double dot = toEntity.normalize().dot(look);
                if (dot < 0.12) continue;

                // Strict direct line of sight — NEVER renders through walls!
                if (!player.hasLineOfSight(le)) continue;

                float curHp = Math.max(0f, le.getHealth());
                float maxHp = Math.max(1f, le.getMaxHealth());
                float absHp = Math.max(0f, le.getAbsorptionAmount());

                // Smooth animated white damage trail
                int eid = le.getId();
                float prevTrail = TRAIL_HP.getOrDefault(eid, curHp);
                float nextTrail = (curHp >= prevTrail)
                        ? curHp
                        : Math.max(curHp, prevTrail - maxHp * dt * 0.85f);
                TRAIL_HP.put(eid, nextTrail);
                TRAIL_SEEN.put(eid, nowMs);

                float hpPct = Math.max(0f, Math.min(1f, curHp / maxHp));
                float trailPct = Math.max(hpPct, Math.min(1f, nextTrail / maxHp));
                float absPct = absHp > 0.05f ? Math.max(0f, Math.min(1f, absHp / maxHp)) : 0f;

                String label = buildNameLabel(le);
                String hpLabel = PixelTargetHud.formatHp(curHp) + "/" + PixelTargetHud.formatHp(maxHp) + " ♥";
                int width = isBoss ? 86 : (isPlayer ? 74 : (isMonster ? 64 : 56));
                double yOff = isPlayer ? (le.getBbHeight() + 0.88) : (le.getBbHeight() + 0.48);

                int accent = accentForEntity(le);
                int nameCol = isPlayer ? playerNameColor((Player) le) : 0xFFF8FAFC;

                bars.add(new BarData(
                        pos.x, pos.y + yOff, pos.z,
                        distSq, label, hpLabel,
                        hpPct, trailPct, absPct,
                        width, accent, nameCol
                ));
            }

            // Prune stale trail entries occasionally
            if (TRAIL_SEEN.size() > 64) {
                Iterator<Map.Entry<Integer, Long>> it = TRAIL_SEEN.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<Integer, Long> entry = it.next();
                    if (nowMs - entry.getValue() > 8000L) {
                        TRAIL_HP.remove(entry.getKey());
                        it.remove();
                    }
                }
            }

            if (bars.isEmpty()) return;
            bars.sort(Comparator.comparingDouble(BarData::distSq));
            if (bars.size() > MAX_BARS) {
                bars = new ArrayList<>(bars.subList(0, MAX_BARS));
            }
            ctx.levelState().setData(OVERHEAD_BARS_KEY, bars);
        });

        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            List<BarData> bars = ctx.levelState().getData(OVERHEAD_BARS_KEY);
            if (bars == null || bars.isEmpty()) return;

            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            PoseStack poseStack = ctx.poseStack();
            SubmitNodeCollector collector = ctx.submitNodeCollector();
            CameraRenderState camState = ctx.levelState().cameraRenderState;
            Vec3 camPos = camState.pos;

            for (BarData bar : bars) {
                poseStack.pushPose();
                poseStack.translate(bar.x() - camPos.x, bar.y() - camPos.y, bar.z() - camPos.z);
                poseStack.mulPose(camState.orientation);
                poseStack.scale(0.020f, -0.020f, 0.020f);

                FormattedCharSequence nameSeq = Component.literal(bar.name()).getVisualOrderText();
                FormattedCharSequence hpSeq = Component.literal(bar.hpLabel()).getVisualOrderText();
                int nameW = font.width(nameSeq);
                int hpW = font.width(hpSeq);
                int innerW = Math.max(bar.barWidth(), nameW + hpW + 8);
                float halfW = innerW / 2.0f;

                float padX = 3.0f;
                float cardLeft = -halfW - padX;
                float cardRight = halfW + padX;
                float cardTop = -12.0f;
                float cardBottom = 6.5f;

                float barLeft = -halfW;
                float barRight = halfW;
                float barTop = -0.5f;
                float barBottom = 4.0f;

                int hpCol = healthColor(bar.hpPct());

                // Order 1: Sleek dark backdrop + colored accent strip + bar track + smooth white trail + HP fill + gold absorption
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.textBackground(), (pose, vc) -> {
                    // Card backdrop & accent top edge
                    fillQuad(pose, vc, cardLeft, cardTop, cardRight, cardBottom, 0.04f, 0xB811151E);
                    fillQuad(pose, vc, cardLeft, cardTop, cardRight, cardTop + 1.2f, 0.03f, bar.accentArgb());

                    // Empty bar track
                    fillQuad(pose, vc, barLeft, barTop, barRight, barBottom, 0.02f, 0xE6222938);

                    // Animated white damage trail behind current HP
                    if (bar.trailPct() > bar.hpPct() + 0.005f) {
                        float trailX = barLeft + (barRight - barLeft) * bar.trailPct();
                        fillQuad(pose, vc, barLeft, barTop, trailX, barBottom, 0.015f, 0xEEFFFFFF);
                    }

                    // Active colored health bar
                    if (bar.hpPct() > 0f) {
                        float fillX = barLeft + (barRight - barLeft) * bar.hpPct();
                        fillQuad(pose, vc, barLeft, barTop, fillX, barBottom, 0.01f, hpCol);
                    }

                    // Golden Absorption bar overlay along top of health bar
                    if (bar.absPct() > 0f) {
                        float absX = barLeft + (barRight - barLeft) * bar.absPct();
                        fillQuad(pose, vc, barLeft, barTop, absX, barTop + 1.5f, 0.005f, 0xFFFFD54F);
                    }
                });

                // Order 2: Crisp Name (left) + Exact HP (right) above bar
                collector.order(2).submitText(poseStack, barLeft, -10.0f, nameSeq, false,
                        Font.DisplayMode.NORMAL, FULL_BRIGHT, bar.nameArgb(), 0, 0);
                collector.order(2).submitText(poseStack, barRight - hpW, -10.0f, hpSeq, false,
                        Font.DisplayMode.NORMAL, FULL_BRIGHT, bar.absPct() > 0f ? 0xFFFFD54F : 0xFFFFB4B4, 0, 0);

                poseStack.popPose();
            }
        });
    }

    private static void fillQuad(PoseStack.Pose pose, VertexConsumer vc,
                                 float x1, float y1, float x2, float y2, float z, int argb) {
        vc.addVertex(pose, x1, y2, z).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(pose, x2, y2, z).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(pose, x2, y1, z).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(pose, x1, y1, z).setColor(argb).setLight(FULL_BRIGHT);
    }

    private static String buildNameLabel(LivingEntity le) {
        String base = le.getName().getString();
        if (le instanceof Villager v) {
            String prof = v.getVillagerData().profession().unwrapKey()
                    .map(k -> k.identifier().getPath()).orElse("none");
            if (!"none".equals(prof)) {
                String nice = Character.toUpperCase(prof.charAt(0)) + prof.substring(1).replace('_', ' ');
                return nice + " Lv." + v.getVillagerData().level();
            }
        }
        return base.length() > 16 ? base.substring(0, 15) + "…" : base;
    }

    public static int healthColor(float pct) {
        if (pct > 0.60f) return 0xFF4ADE80; // Emerald green
        if (pct > 0.30f) return 0xFFFACC15; // Warm gold
        return 0xFFF87171;                  // Bright coral-red
    }

    public static int accentForEntity(LivingEntity le) {
        if (le instanceof Player other) {
            String u = other.getStringUUID();
            if (PixelHudState.isDuelOpponent(u)) return 0xFFFF4D4D;
            if (PixelHudState.isClanmate(u)) return 0xFF4ADE80;
            PixelHudPayloads.PlayerHudInfo info = PixelHudState.playerInfo(u);
            if (info != null && info.pvpEnabled()) return 0xFFFB7185;
            return 0xFF38BDF8;
        }
        if (le.getMaxHealth() >= 80f) return 0xFFFBBF24;
        if (le instanceof Monster) return 0xFFEF4444;
        return 0xFF2DD4BF;
    }

    private static int playerNameColor(Player other) {
        String u = other.getStringUUID();
        if (PixelHudState.isDuelOpponent(u)) return 0xFFFF7B7B;
        if (PixelHudState.isClanmate(u)) return 0xFF86EFAC;
        return 0xFFE0F2FE;
    }

    private PixelOverheadHealthRenderer() {}
}
