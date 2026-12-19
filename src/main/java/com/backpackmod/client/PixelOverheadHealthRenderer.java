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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 3D Floating Overhead Health Bars (Neat-Inspired Pro Edition):
 * - Renders crisp, full-bright billboarded Neat-style plates above mobs, animals, villagers, and players
 *   within 12 blocks in front of the player AND in direct line of sight (NEVER through walls!).
 * - Exact Neat-style health bar layout: Entity Name + Armor/Role badge on top, tall vibrant green->gold->orange->red
 *   bar underneath with [Current HP] on left, [XX%] in center, and [Max HP] on right, plus smooth animated
 *   white damage-drain trail, top specular gloss, and golden Absorption bar!
 * - Uses MC 26.2 TextDisplayRenderer conventions (negative Z back-to-front quads on order 0, front-facing winding,
 *   and POLYGON_OFFSET shadowed text on order 1) so bars & text stay 100% crisp and full-bright even in pitch-black farms!
 */
public final class PixelOverheadHealthRenderer {
    private static final double MAX_RANGE = 12.0;
    private static final int MAX_BARS = 24;
    private static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;

    private record BarData(
            double x, double y, double z,
            double distSq,
            String name,
            String badge,
            int badgeArgb,
            String curLabel,
            String pctLabel,
            String maxLabel,
            float hpPct,
            float trailPct,
            float absPct,
            int minBarWidth,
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
                if (le instanceof ArmorStand && le.entityTags().contains(com.backpackmod.PixelDpsDummyManager.DUMMY_TAG)) continue;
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
                        : Math.max(curHp, prevTrail - maxHp * dt * 0.90f);
                TRAIL_HP.put(eid, nextTrail);
                TRAIL_SEEN.put(eid, nowMs);

                float hpPct = Math.max(0f, Math.min(1f, curHp / maxHp));
                float trailPct = Math.max(hpPct, Math.min(1f, nextTrail / maxHp));
                float absPct = absHp > 0.05f ? Math.max(0f, Math.min(1f, absHp / maxHp)) : 0f;

                String label = buildNameLabel(le);
                String curLabel = PixelTargetHud.formatHp(curHp + absHp);
                int pctInt = Math.max(0, Math.min(100, Math.round(hpPct * 100f)));
                String pctLabel = pctInt + "%";
                String maxLabel = PixelTargetHud.formatHp(maxHp);

                // Upgraded right-side badge (Boss / Clan / Duel / PvP / Armor)
                String badge = "";
                int badgeColor = 0xFF93C5FD;
                int armor = le.getArmorValue();
                if (isPlayer) {
                    String u = le.getStringUUID();
                    if (PixelHudState.isDuelOpponent(u)) {
                        badge = "DUEL";
                        badgeColor = 0xFFFF6B6B;
                    } else if (PixelHudState.isClanmate(u)) {
                        badge = "CLAN";
                        badgeColor = 0xFF86EFAC;
                    } else if (armor > 0) {
                        badge = "\uD83D\uDEE1" + armor;
                        badgeColor = 0xFF7DD3FC;
                    }
                } else if (isBoss) {
                    badge = "\u2605 BOSS";
                    badgeColor = 0xFFFDE047;
                } else if (armor > 0) {
                    badge = "ARM " + armor;
                    badgeColor = 0xFF93C5FD;
                }

                int minWidth = isBoss ? 108 : (isPlayer ? 96 : (isMonster ? 86 : 78));
                double yOff = isPlayer ? (le.getBbHeight() + 0.96) : (le.getBbHeight() + 0.56);

                int accent = accentForEntity(le);
                int nameCol = isPlayer ? playerNameColor((Player) le) : 0xFFFFFFFF;

                bars.add(new BarData(
                        pos.x, pos.y + yOff, pos.z,
                        distSq, label, badge, badgeColor,
                        curLabel, pctLabel, maxLabel,
                        hpPct, trailPct, absPct,
                        minWidth, accent, nameCol
                ));
            }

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
            // Pick closest MAX_BARS, then sort farthest-first so closer translucent plates draw on top
            bars.sort(Comparator.comparingDouble(BarData::distSq));
            if (bars.size() > MAX_BARS) {
                bars = new ArrayList<>(bars.subList(0, MAX_BARS));
            }
            bars.sort(Comparator.comparingDouble(BarData::distSq).reversed());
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
                // Exact MC nameplate/TextDisplay billboard scale (+X right, +Y down, +Z toward camera)
                poseStack.scale(0.022f, -0.022f, 0.022f);

                FormattedCharSequence nameSeq = Component.literal(bar.name()).getVisualOrderText();
                FormattedCharSequence badgeSeq = bar.badge().isEmpty() ? null
                        : Component.literal(bar.badge()).getVisualOrderText();
                FormattedCharSequence curSeq = Component.literal(bar.curLabel()).getVisualOrderText();
                FormattedCharSequence pctSeq = Component.literal(bar.pctLabel()).getVisualOrderText();
                FormattedCharSequence maxSeq = Component.literal(bar.maxLabel()).getVisualOrderText();

                int nameW = font.width(nameSeq);
                int badgeW = badgeSeq != null ? font.width(badgeSeq) : 0;
                int curW = font.width(curSeq);
                int pctW = font.width(pctSeq);
                int maxW = font.width(maxSeq);

                int topRowMinW = nameW + (badgeW > 0 ? badgeW + 8 : 0);
                int barTextMinW = curW + pctW + maxW + 18;
                int barW = Math.max(bar.minBarWidth(), Math.max(topRowMinW, barTextMinW));
                float halfW = barW / 2.0f;

                // Neat-inspired frosted glass plate geometry (+Y goes downward!)
                float padX = 4.0f;
                float cardLeft = -halfW - padX;
                float cardRight = halfW + padX;
                float cardTop = -21.5f;
                float cardBottom = 6.5f;

                float barLeft = -halfW;
                float barRight = halfW;
                float barTop = -7.5f;
                float barBottom = 3.0f; // 10.5px tall vibrant bar — houses [cur | pct% | max] cleanly!

                int hpCol = healthColor(bar.hpPct());

                // Order 0: Back-to-front NEGATIVE Z quads (always strictly BEHIND text at z = 0.0f!)
                collector.order(0).submitCustomGeometry(poseStack, RenderTypes.textBackground(), (pose, vc) -> {
                    // 1. Neat-style frosted slate plate backdrop (furthest back)
                    fillQuad(pose, vc, cardLeft, cardTop, cardRight, cardBottom, -0.32f, 0x9C222D40);

                    // 2. Crisp 1px outer frame & colored top accent strip
                    fillQuad(pose, vc, cardLeft, cardTop, cardRight, cardTop + 1.4f, -0.26f, bar.accentArgb());
                    fillQuad(pose, vc, cardLeft, cardBottom - 0.8f, cardRight, cardBottom, -0.26f, 0x88475569);
                    fillQuad(pose, vc, cardLeft, cardTop, cardLeft + 0.8f, cardBottom, -0.26f, 0x66475569);
                    fillQuad(pose, vc, cardRight - 0.8f, cardTop, cardRight, cardBottom, -0.26f, 0x66475569);

                    // 3. Recessed dark health bar track
                    fillQuad(pose, vc, barLeft, barTop, barRight, barBottom, -0.20f, 0xDD0F172A);

                    // 4. Smooth animated white damage-drain trail
                    if (bar.trailPct() > bar.hpPct() + 0.005f) {
                        float trailX = barLeft + (barRight - barLeft) * bar.trailPct();
                        fillQuad(pose, vc, barLeft, barTop, trailX, barBottom, -0.15f, 0xF0FFFFFF);
                    }

                    // 5. Vibrant FULL-BRIGHT Neat health bar fill
                    if (bar.hpPct() > 0f) {
                        float fillX = barLeft + (barRight - barLeft) * bar.hpPct();
                        fillQuad(pose, vc, barLeft, barTop, fillX, barBottom, -0.10f, hpCol);
                        // 6. Subtle bright top gloss sheen for a sleek modern finish
                        fillQuad(pose, vc, barLeft, barTop, fillX, barTop + 2.8f, -0.06f, 0x3AFFFFFF);
                    }

                    // 7. Golden Absorption overlay along top of health bar
                    if (bar.absPct() > 0f) {
                        float absX = barLeft + (barRight - barLeft) * bar.absPct();
                        fillQuad(pose, vc, barLeft, barTop, absX, barTop + 2.2f, -0.03f, 0xFFFFD54F);
                    }
                });

                // Order 1: Crisp shadowed text at z = 0.0f with POLYGON_OFFSET (exact MC TextDisplayRenderer pattern!)
                var textCollector = collector.order(1);
                // Top row: Name (left) + Armor / Boss / Clan / Duel badge (right)
                textCollector.submitText(poseStack, barLeft, -18.2f, nameSeq, true,
                        Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, bar.nameArgb(), 0, 0);
                if (badgeSeq != null) {
                    textCollector.submitText(poseStack, barRight - badgeW, -18.2f, badgeSeq, true,
                            Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, bar.badgeArgb(), 0, 0);
                }

                // Inside the Health Bar (Exact Neat Style: Current HP | XX% | Max HP)
                float barTextY = -6.0f;
                int curColor = bar.absPct() > 0f ? 0xFFFFE066 : 0xFFFFFFFF;
                textCollector.submitText(poseStack, barLeft + 2.5f, barTextY, curSeq, true,
                        Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, curColor, 0, 0);
                textCollector.submitText(poseStack, -pctW / 2.0f, barTextY, pctSeq, true,
                        Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, 0xFFFFFFFF, 0, 0);
                textCollector.submitText(poseStack, barRight - maxW - 2.5f, barTextY, maxSeq, true,
                        Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, 0xFFE2E8F0, 0, 0);

                poseStack.popPose();
            }
        });
    }

    /** Front-facing quad winding matching MC 26.2 TextDisplayRenderer (top-left -> bottom-left -> bottom-right -> top-right). */
    private static void fillQuad(PoseStack.Pose pose, VertexConsumer vc,
                                 float x1, float y1, float x2, float y2, float z, int argb) {
        vc.addVertex(pose, x1, y1, z).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(pose, x1, y2, z).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(pose, x2, y2, z).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(pose, x2, y1, z).setColor(argb).setLight(FULL_BRIGHT);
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
        return base.length() > 18 ? base.substring(0, 17) + "\u2026" : base;
    }

    public static int healthColor(float pct) {
        if (pct > 0.60f) return 0xFF5CE65C; // Vibrant Neat emerald green
        if (pct > 0.35f) return 0xFFFACC15; // Crisp bright gold
        if (pct > 0.15f) return 0xFFFB923C; // Vivid sunset orange
        return 0xFFEF4444;                  // High-contrast crimson red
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
        return 0xFF5CE65C;
    }

    private static int playerNameColor(Player other) {
        String u = other.getStringUUID();
        if (PixelHudState.isDuelOpponent(u)) return 0xFFFF8A8A;
        if (PixelHudState.isClanmate(u)) return 0xFF86EFAC;
        return 0xFFE0F2FE;
    }

    private PixelOverheadHealthRenderer() {}
}
