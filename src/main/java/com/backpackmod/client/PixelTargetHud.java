package com.backpackmod.client;

import com.backpackmod.PixelHudPayloads;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Top-Center Jade/WAILA-style Target HUD:
 * - Aiming at a Block: displays icon, localized name, tool harvest check (✓/✕), crop growth %, or Padlock owner.
 * - Aiming at a LivingEntity/Player (up to 12 blocks in direct line of sight):
 *   displays name, live HP bar + exact HP, Absorption, Armor, Villager profession, or Player Clan/Title/PvP badge!
 */
public final class PixelTargetHud {
    private static final int COL_BG = 0xCC14171F;
    private static final int COL_BORDER = 0xFF343B4E;

    public static void render(GuiGraphicsExtractor g, Minecraft mc, Font font) {
        if (!PixelHudPrefs.get().showTargetHud) return;
        if (mc.player == null || mc.level == null) return;

        LivingEntity aimedEntity = findAimedEntity(mc, 12.0);
        if (aimedEntity != null) {
            renderEntityCard(g, mc, font, aimedEntity);
            return;
        }

        if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bhr.getBlockPos();
            BlockState state = mc.level.getBlockState(pos);
            if (!state.isAir()) {
                renderBlockCard(g, mc, font, pos, state);
            }
        }
    }

    private static void renderBlockCard(GuiGraphicsExtractor g, Minecraft mc, Font font, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        Item item = block.asItem();
        ItemStack icon = (item != Items.AIR) ? new ItemStack(item) : ItemStack.EMPTY;
        String name = block.getName().getString();

        // Determine harvestability (✓ / ✕) for breakable non-instant blocks
        boolean showToolCheck = state.requiresCorrectToolForDrops();
        boolean canHarvest = !showToolCheck || mc.player.hasCorrectToolForDrops(state);
        String toolBadge = showToolCheck ? (canHarvest ? "  ✓" : "  ✕") : "";
        int toolBadgeCol = canHarvest ? 0xFF69F0AE : 0xFFFF5252;

        // Contextual second line: Padlock owner > Crop growth % > Mod namespace
        String subText;
        int subColor;
        int accentCol = 0xFFD4A54A;

        String lockOwner = PixelHudState.getPadlockOwner(pos);
        if (lockOwner != null && !lockOwner.isEmpty()) {
            subText = Component.translatable("gui.backpackmod.hud_target_locked", lockOwner).getString();
            subColor = 0xFFFFD54F;
            accentCol = 0xFFF59E0B;
        } else {
            int growthPct = computeCropGrowthPercent(state);
            if (growthPct >= 0) {
                if (growthPct >= 100) {
                    subText = Component.translatable("gui.backpackmod.hud_target_mature").getString();
                    subColor = 0xFF69F0AE;
                    accentCol = 0xFF22C55E;
                } else {
                    subText = Component.translatable("gui.backpackmod.hud_target_growth", growthPct).getString();
                    subColor = 0xFF80DEEA;
                    accentCol = 0xFF38BDF8;
                }
            } else {
                String ns = BuiltInRegistries.BLOCK.getKey(block).getNamespace();
                if ("backpackmod".equals(ns)) {
                    subText = "Pixel Mod";
                    subColor = 0xFFD4A54A;
                } else {
                    subText = capitalize(ns);
                    subColor = 0xFF94A3B8;
                }
            }
        }

        int leftPad = icon.isEmpty() ? 8 : 28;
        int line1W = font.width(name) + font.width(toolBadge);
        int line2W = font.width(subText);
        int boxW = Math.max(112, leftPad + Math.max(line1W, line2W) + 10);
        int boxH = 29;
        int x = (g.guiWidth() - boxW) / 2;
        int y = 6;

        drawCard(g, x, y, boxW, boxH, accentCol);

        if (!icon.isEmpty()) {
            g.item(icon, x + 7, y + 7);
        }
        g.text(font, name, x + leftPad, y + 6, 0xFFF5F6FA, true);
        if (!toolBadge.isEmpty()) {
            g.text(font, toolBadge, x + leftPad + font.width(name), y + 6, toolBadgeCol, true);
        }
        g.text(font, subText, x + leftPad, y + 17, subColor, false);
    }

    private static void renderEntityCard(GuiGraphicsExtractor g, Minecraft mc, Font font, LivingEntity entity) {
        String name = entity.getDisplayName().getString();
        float hp = Math.max(0f, entity.getHealth());
        float maxHp = Math.max(1f, entity.getMaxHealth());
        float abs = Math.max(0f, entity.getAbsorptionAmount());
        int armor = entity.getArmorValue();

        String hpText = formatHp(hp) + " / " + formatHp(maxHp) + " ♥";
        if (abs > 0.05f) {
            hpText += " +" + formatHp(abs);
        }

        String badgeText = "";
        int badgeColor = 0xFF94A3B8;
        int accentCol = PixelOverheadHealthRenderer.accentForEntity(entity);

        if (entity instanceof Player other) {
            PixelHudPayloads.PlayerHudInfo info = PixelHudState.playerInfo(other.getStringUUID());
            if (info != null) {
                StringBuilder sb = new StringBuilder();
                if (!info.clanTag().isEmpty()) sb.append("[").append(info.clanTag()).append("] ");
                if (!info.title().isEmpty()) sb.append(info.title()).append(" • ");
                sb.append(info.pvpEnabled()
                        ? Component.translatable("gui.backpackmod.hud_pvp_on").getString()
                        : Component.translatable("gui.backpackmod.hud_pvp_off").getString());
                badgeText = sb.toString();
                badgeColor = info.pvpEnabled() ? 0xFFFF7B7B : 0xFF69F0AE;
            }
        } else if (entity instanceof Villager v) {
            String prof = v.getVillagerData().profession().unwrapKey()
                    .map(k -> capitalize(k.identifier().getPath())).orElse("Villager");
            int lvl = v.getVillagerData().level();
            badgeText = prof + " • Lv." + lvl;
            badgeColor = 0xFF80DEEA;
        } else if (armor > 0) {
            badgeText = "🛡 " + armor;
            badgeColor = 0xFFCBD5E1;
        }

        int barW = 116;
        int textRowW = Math.max(font.width(name) + 8 + font.width(hpText), font.width(badgeText));
        int boxW = Math.max(barW + 18, textRowW + 18);
        int boxH = badgeText.isEmpty() ? 29 : 39;
        int x = (g.guiWidth() - boxW) / 2;
        int y = 6;

        drawCard(g, x, y, boxW, boxH, accentCol);

        // Row 1: Name (left) + Exact HP (right)
        g.text(font, name, x + 8, y + 6, 0xFFF8FAFC, true);
        int hpX = x + boxW - font.width(hpText) - 8;
        g.text(font, hpText, hpX, y + 6, abs > 0.05f ? 0xFFFFD54F : 0xFFFF8A80, true);

        // Row 2: Crisp colored health progress bar + golden absorption bar
        int bx = x + 8;
        int by = y + 18;
        int bw = boxW - 16;
        int bh = 6;
        g.fill(bx, by, bx + bw, by + bh, 0xFF1E2430);
        float pct = Math.max(0f, Math.min(1f, hp / maxHp));
        int fillW = Math.round(bw * pct);
        if (fillW > 0) {
            g.fill(bx, by, bx + fillW, by + bh, PixelOverheadHealthRenderer.healthColor(pct));
        }
        if (abs > 0.05f) {
            float absPct = Math.max(0f, Math.min(1f, abs / maxHp));
            int absW = Math.max(2, Math.round(bw * absPct));
            g.fill(bx, by, bx + absW, by + 2, 0xFFFFD54F);
        }

        // Row 3 (optional): Player Clan/Title/PvP, Villager Profession, or Armor
        if (!badgeText.isEmpty()) {
            g.text(font, badgeText, x + 8, y + 27, badgeColor, false);
        }
    }

    private static LivingEntity findAimedEntity(Minecraft mc, double maxDist) {
        if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le && le.isAlive()) {
            return le;
        }
        Entity cam = mc.getCameraEntity();
        if (cam == null || mc.level == null) return null;

        double limit = maxDist;
        if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            limit = Math.min(maxDist, cam.getEyePosition(1.0f).distanceTo(bhr.getLocation()));
        }

        Vec3 eye = cam.getEyePosition(1.0f);
        Vec3 look = cam.getViewVector(1.0f);
        Vec3 end = eye.add(look.scale(limit));
        AABB search = cam.getBoundingBox().expandTowards(look.scale(limit)).inflate(1.0);

        LivingEntity best = null;
        double bestDistSq = limit * limit;
        for (Entity e : mc.level.getEntities(cam, search, ent -> ent instanceof LivingEntity le
                && le.isAlive() && !ent.isSpectator() && !ent.isInvisibleTo(mc.player))) {
            AABB box = e.getBoundingBox().inflate(0.2);
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double dSq = eye.distanceToSqr(hit.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = (LivingEntity) e;
                }
            }
        }
        return best;
    }

    private static int computeCropGrowthPercent(BlockState state) {
        Block b = state.getBlock();
        if (b instanceof CropBlock crop) {
            int max = crop.getMaxAge();
            int cur = crop.getAge(state);
            return max <= 0 ? 100 : Math.round((cur * 100f) / max);
        }
        if (b instanceof NetherWartBlock && state.hasProperty(NetherWartBlock.AGE)) {
            return Math.round((state.getValue(NetherWartBlock.AGE) * 100f) / 3f);
        }
        if (b instanceof CocoaBlock && state.hasProperty(CocoaBlock.AGE)) {
            return Math.round((state.getValue(CocoaBlock.AGE) * 100f) / 2f);
        }
        if (b instanceof SweetBerryBushBlock && state.hasProperty(SweetBerryBushBlock.AGE)) {
            return Math.round((state.getValue(SweetBerryBushBlock.AGE) * 100f) / 3f);
        }
        return -1;
    }

    private static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
        g.fill(x, y, x + w, y + h, COL_BG);
        g.fill(x, y, x + w, y + 2, accent);
        g.fill(x, y + h - 1, x + w, y + h, COL_BORDER);
        g.fill(x, y + 2, x + 1, y + h, COL_BORDER);
        g.fill(x + w - 1, y + 2, x + w, y + h, COL_BORDER);
    }

    public static String formatHp(float v) {
        if (Math.abs(v - Math.round(v)) < 0.05f) {
            return String.valueOf(Math.round(v));
        }
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        String[] parts = s.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) sb.append(p.substring(1));
        }
        return sb.toString();
    }

    private PixelTargetHud() {}
}
