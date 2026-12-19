package com.backpackmod.client;

import com.backpackmod.BackpackItem;
import com.backpackmod.BackpackLogic;
import com.backpackmod.BackpackMod;
import com.backpackmod.BackpackUpgrades;
import com.backpackmod.ModRegistry;
import com.backpackmod.PixelHudPayloads;
import com.backpackmod.PixelShopCatalog;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Pixel HUD Pro Overlay (cycle modes with 'H': FULL -> COMPACT -> OFF):
 *
 * 1. Top-Right Info Card:
 *    - Row 1: Coordinates, Cardinal Direction, Biome & Dimension badge
 *    - Row 2: Real-World Local Clock (12h AM/PM), Live Color-Coded FPS, Ping (ms), In-Game Day & Night Vision badge
 *    - Row 3: Pixel Coin balance, Equipped Backpack slots & live upgrade badges (M / F / R / C)
 *    - Row 4: Territory Owner Strip (Your Land / Clan Land / Claimed / Wilderness) + Live PvP ON/OFF badge
 * 2. Top-Center Jade-style Target HUD (Blocks, Crops, Padlocks, Mobs, Villagers, Players)
 * 3. Bottom-Left Live Loot Pickup Feed
 * 4. Slide-In Pixel Toast Notifications (directly below Top-Right Card)
 * 5. Bottom-Right Floating Armor & Tools HUD
 */
public final class PixelHudOverlay {
    public enum HudMode {
        FULL,
        COMPACT,
        OFF
    }

    private static final int COL_BG = 0xCC14171F;
    private static final int COL_GOLD = 0xFFD4A54A;
    private static final int COL_BORDER = 0xFF343B4E;
    private static final int COL_DIVIDER = 0x66465068;

    private static final DateTimeFormatter REAL_CLOCK_FMT =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ROOT);

    private static final Identifier TEX_EMPTY_HELMET = BackpackMod.id("textures/gui/hud_empty_helmet.png");
    private static final Identifier TEX_EMPTY_CHESTPLATE = BackpackMod.id("textures/gui/hud_empty_chestplate.png");
    private static final Identifier TEX_EMPTY_LEGGINGS = BackpackMod.id("textures/gui/hud_empty_leggings.png");
    private static final Identifier TEX_EMPTY_BOOTS = BackpackMod.id("textures/gui/hud_empty_boots.png");
    private static final Identifier TEX_EMPTY_SWORD = BackpackMod.id("textures/gui/hud_empty_sword.png");
    private static final Identifier TEX_EMPTY_SHIELD = BackpackMod.id("textures/gui/hud_empty_shield.png");

    private static HudMode mode = HudMode.FULL;
    private static int lastTopCardWidth = 180;

    public static HudMode getMode() {
        return mode;
    }

    public static void setMode(HudMode next) {
        mode = next == null ? HudMode.FULL : next;
    }

    public static HudMode cycleMode() {
        mode = switch (mode) {
            case FULL -> HudMode.COMPACT;
            case COMPACT -> HudMode.OFF;
            case OFF -> HudMode.FULL;
        };
        return mode;
    }

    public static boolean isEnabled() {
        return mode != HudMode.OFF;
    }

    public static boolean toggle() {
        mode = (mode == HudMode.OFF) ? HudMode.FULL : HudMode.OFF;
        return mode != HudMode.OFF;
    }

    public static void register() {
        HudElementRegistry.addLast(BackpackMod.id("pixel_hud"), (g, deltaTracker) -> render(g));
    }

    private static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.gui.hud.isHidden()) return;
        if (mc.gui.hud.getDebugOverlay().showDebugScreen()) return;
        if (mc.gui.screen() != null) return;

        Font font = mc.font;

        if (mode == HudMode.OFF) {
            // Even when HUD is off, still allow important slide-in toasts if enabled
            PixelToastManager.render(g, font, 8);
            return;
        }

        BlockPos pos = mc.player.blockPosition();
        Direction facing = mc.player.getDirection();
        String dirTag = switch (facing) {
            case NORTH -> "N";
            case SOUTH -> "S";
            case EAST -> "E";
            case WEST -> "W";
            default -> "";
        };

        String biomeName = formatBiomeName(mc.level.getBiome(pos)
                .unwrapKey()
                .map(k -> k.identifier().getPath())
                .orElse("plains"));
        String dimTag = formatDimensionTag(mc.level.dimension().identifier().getPath());

        // Real-world local clock time
        LocalTime now = LocalTime.now();
        String realClockStr = formatRealWorldTime(now);
        boolean realDay = isRealWorldDaytime(now);
        String clockGlyph = realDay ? "☀" : "☾";
        int clockGlyphColor = realDay ? 0xFFFFD54F : 0xFFB39DDB;

        int fps = mc.getFps();
        String fpsStr = fps + " FPS";
        int fpsCol = fpsColor(fps);

        int pingMs = readPlayerPing(mc);
        long inGameDay = (Math.max(0L, mc.level.getOverworldClockTime()) / 24000L) + 1L;

        int coins = PixelShopCatalog.countInInventory(mc.player.getInventory(), ModRegistry.GOLD_COIN);
        String coinText = coins + " P";
        boolean nvOn = BackpackClient.isNightVisionActive();

        // 1. Render Top-Right Info Card (FULL or COMPACT) and capture bottom Y for sliding Toasts
        int topCardBottomY;
        if (mode == HudMode.COMPACT) {
            topCardBottomY = renderCompact(g, font, pos, dirTag, clockGlyph, clockGlyphColor, realClockStr,
                    fpsStr, fpsCol, pingMs, coinText, nvOn);
        } else {
            topCardBottomY = renderFullTopRight(g, mc, font, pos, dirTag, biomeName, dimTag, clockGlyph, clockGlyphColor,
                    realClockStr, fpsStr, fpsCol, pingMs, inGameDay, coinText, nvOn);
        }

        // 1b. Render Active Status Effects cleanly integrated beneath the Top-Right card
        int effectsBottomY = renderStatusEffectsStrip(g, mc, font, topCardBottomY + 4, lastTopCardWidth);

        // 2. Render Top-Center Jade-style Target HUD (Blocks / Crops / Padlocks / Entities / Players)
        PixelTargetHud.render(g, mc, font);

        // 3. Render Bottom-Left Live Loot Pickup Feed
        PixelLootFeed.render(g, font);

        // 4. Render Sliding Pixel Toast Notifications cleanly below the Top-Right card & Status Effects
        PixelToastManager.render(g, font, effectsBottomY + 6);

        // 5. Render Bottom-Right Floating Armor & Tools HUD (transparent, no box)
        renderBottomRightGearHud(g, mc, font);
    }

    private static int renderFullTopRight(GuiGraphicsExtractor g, Minecraft mc, Font font,
                                          BlockPos pos, String dirTag, String biomeName, String dimTag,
                                          String clockGlyph, int clockGlyphColor, String realClockStr,
                                          String fpsStr, int fpsCol, int pingMs, long inGameDay,
                                          String coinText, boolean nvOn) {
        boolean showTerr = PixelHudPrefs.get().showTerritoryBar;

        String coordNumbers = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        String dirPart = " [" + dirTag + "] ";
        String dimBadge = dimTag.isEmpty() ? "" : (" [" + dimTag + "]");

        int row1W = font.width("XYZ ") + font.width(coordNumbers) + font.width(dirPart)
                + font.width(biomeName) + (dimBadge.isEmpty() ? 0 : font.width(dimBadge) + 2);

        String clockLabel = " " + realClockStr;
        String pingStr = pingMs > 0 ? (pingMs + "ms") : "";
        String dayStr = Component.translatable("gui.backpackmod.hud_day", inGameDay).getString();
        int row2W = font.width(clockGlyph) + font.width(clockLabel)
                + font.width(" • ") + font.width(fpsStr)
                + (pingStr.isEmpty() ? 0 : font.width(" • ") + font.width(pingStr))
                + (showTerr ? (font.width(" • ") + font.width(dayStr)) : 0)
                + (nvOn ? font.width(" NV") : 0);

        ItemStack eqPack = BackpackLogic.equipped(mc.player);
        boolean hasPack = eqPack.getItem() instanceof BackpackItem;
        String packText = "";
        BackpackUpgrades up = BackpackUpgrades.NONE;
        if (hasPack) {
            BackpackItem bi = (BackpackItem) eqPack.getItem();
            packText = BackpackLogic.countFilledSlots(eqPack) + "/" + bi.tier().slots();
            up = BackpackLogic.upgrades(eqPack);
        }
        int row3W = 18 + font.width(coinText)
                + (hasPack ? (10 + 18 + font.width(packText) + 8 + font.width("M F R C")) : 0);

        String terrLabel = "";
        int terrCol = 0xFF94A3B8;
        String pvpLabel = "";
        int pvpCol = 0xFF69F0AE;
        int row4W = 0;
        if (showTerr) {
            int tk = PixelHudState.territoryKind();
            String tn = PixelHudState.territoryName();
            if (tk == PixelHudPayloads.TERR_SPAWN) {
                terrLabel = Component.translatable("gui.backpackmod.hud_terr_spawn").getString();
                terrCol = COL_GOLD;
            } else if (tk == PixelHudPayloads.TERR_OWN) {
                terrLabel = Component.translatable("gui.backpackmod.hud_terr_own").getString();
                terrCol = 0xFF69F0AE;
            } else if (tk == PixelHudPayloads.TERR_TRUSTED) {
                terrLabel = Component.translatable("gui.backpackmod.hud_terr_clan", tn).getString();
                terrCol = 0xFF38BDF8;
            } else if (tk == PixelHudPayloads.TERR_OTHER) {
                terrLabel = Component.translatable("gui.backpackmod.hud_terr_other", tn).getString();
                terrCol = 0xFFFFD54F;
            } else {
                terrLabel = Component.translatable("gui.backpackmod.hud_terr_wild").getString();
                terrCol = 0xFF94A3B8;
            }
            if (tk == PixelHudPayloads.TERR_SPAWN && PixelHudState.activeDuelOpponentUuid().isEmpty()) {
                pvpLabel = Component.translatable("gui.backpackmod.hud_safe_zone").getString();
                pvpCol = 0xFF4ADE80;
            } else {
                boolean pvpOn = PixelHudState.selfPvpEnabled();
                pvpLabel = Component.translatable(pvpOn ? "gui.backpackmod.hud_pvp_on" : "gui.backpackmod.hud_pvp_off").getString();
                pvpCol = pvpOn ? 0xFFFF7B7B : 0xFF69F0AE;
            }
            row4W = font.width(terrLabel) + 14 + font.width(pvpLabel);
        }

        int boxW = Math.max(Math.max(row1W, row2W), Math.max(row3W, row4W)) + 16;
        lastTopCardWidth = boxW;
        int boxH = showTerr ? 67 : 51;
        int x = computeHudX(g.guiWidth(), boxW);
        int y = 6;

        drawCardFrame(g, x, y, boxW, boxH, COL_GOLD);

        // Row 1: XYZ + Coords + Facing + Biome + Optional Dimension tag
        int r1Y = y + 6;
        int cx = x + 8;
        g.text(font, "XYZ ", cx, r1Y, COL_GOLD, true);
        cx += font.width("XYZ ");
        g.text(font, coordNumbers, cx, r1Y, 0xFFF5F6FA, true);
        cx += font.width(coordNumbers);
        g.text(font, dirPart, cx, r1Y, 0xFF80DEEA, true);
        cx += font.width(dirPart);
        g.text(font, biomeName, cx, r1Y, 0xFFC5E1A5, true);
        cx += font.width(biomeName);
        if (!dimBadge.isEmpty()) {
            int dimCol = dimTag.equals("Nether") ? 0xFFFF8A80 : 0xFFCE93D8;
            g.text(font, dimBadge, cx + 2, r1Y, dimCol, true);
        }

        // Row 2: Real-world clock + FPS + Ping (ms) + Day + Optional NV badge
        int r2Y = y + 18;
        cx = x + 8;
        g.text(font, clockGlyph, cx, r2Y, clockGlyphColor, true);
        cx += font.width(clockGlyph);
        g.text(font, clockLabel, cx, r2Y, 0xFFE0E6F0, true);
        cx += font.width(clockLabel);
        g.text(font, " • ", cx, r2Y, 0xFF606C84, false);
        cx += font.width(" • ");
        g.text(font, fpsStr, cx, r2Y, fpsCol, true);
        cx += font.width(fpsStr);
        if (!pingStr.isEmpty()) {
            g.text(font, " • ", cx, r2Y, 0xFF606C84, false);
            cx += font.width(" • ");
            g.text(font, pingStr, cx, r2Y, pingColor(pingMs), true);
            cx += font.width(pingStr);
        }
        if (showTerr) {
            g.text(font, " • ", cx, r2Y, 0xFF606C84, false);
            cx += font.width(" • ");
            g.text(font, dayStr, cx, r2Y, 0xFFCBD5E1, false);
            cx += font.width(dayStr);
        }
        if (nvOn) {
            g.text(font, " NV", cx, r2Y, 0xFFB388FF, true);
        }

        // Subtle divider before Row 3
        g.fill(x + 7, y + 29, x + boxW - 7, y + 30, COL_DIVIDER);

        // Row 3: Pixel Coins + Backpack slots + M/F/R/C live indicators
        int r3Y = y + 34;
        g.item(new ItemStack(ModRegistry.GOLD_COIN), x + 6, r3Y - 2);
        g.text(font, coinText, x + 24, r3Y + 2, 0xFFFFD54F, true);

        if (hasPack) {
            int px = x + 24 + font.width(coinText) + 10;
            g.item(eqPack, px, r3Y - 2);
            g.text(font, packText, px + 18, r3Y + 2, 0xFFB2DFDB, true);

            int bx = px + 18 + font.width(packText) + 8;
            bx = drawUpgradeLetter(g, font, "M", bx, r3Y + 2, up.magnet());
            bx = drawUpgradeLetter(g, font, "F", bx, r3Y + 2, up.autoFeed());
            bx = drawUpgradeLetter(g, font, "R", bx, r3Y + 2, up.autoRefill());
            drawUpgradeLetter(g, font, "C", bx, r3Y + 2, up.autoCompact());
        }

        // Row 4: Territory Owner & Live PvP Status Strip
        if (showTerr) {
            g.fill(x + 7, y + 50, x + boxW - 7, y + 51, COL_DIVIDER);
            int r4Y = y + 54;
            g.text(font, terrLabel, x + 8, r4Y, terrCol, true);
            int pvpX = x + boxW - font.width(pvpLabel) - 8;
            g.text(font, pvpLabel, pvpX, r4Y, pvpCol, true);
        }

        return y + boxH;
    }

    private static int renderCompact(GuiGraphicsExtractor g, Font font, BlockPos pos, String dirTag,
                                     String clockGlyph, int clockGlyphColor, String realClockStr,
                                     String fpsStr, int fpsCol, int pingMs, String coinText, boolean nvOn) {
        String coords = pos.getX() + "," + pos.getY() + "," + pos.getZ() + " [" + dirTag + "]";
        String sep = " • ";
        String pingStr = pingMs > 0 ? (pingMs + "ms") : "";
        int w = font.width(coords) + font.width(sep)
                + font.width(clockGlyph) + font.width(" " + realClockStr) + font.width(sep)
                + font.width(fpsStr)
                + (pingStr.isEmpty() ? 0 : font.width(sep) + font.width(pingStr))
                + font.width(sep) + font.width(coinText)
                + (nvOn ? font.width(" NV") : 0)
                + 14;
        int h = 19;
        lastTopCardWidth = w;
        int x = computeHudX(g.guiWidth(), w);
        int y = 6;

        drawCardFrame(g, x, y, w, h, COL_GOLD);

        int cx = x + 7;
        int ty = y + 6;
        g.text(font, coords, cx, ty, 0xFFF5F6FA, true);
        cx += font.width(coords);
        g.text(font, sep, cx, ty, 0xFF606C84, false);
        cx += font.width(sep);
        g.text(font, clockGlyph, cx, ty, clockGlyphColor, true);
        cx += font.width(clockGlyph);
        g.text(font, " " + realClockStr, cx, ty, 0xFFE0E6F0, true);
        cx += font.width(" " + realClockStr);
        g.text(font, sep, cx, ty, 0xFF606C84, false);
        cx += font.width(sep);
        g.text(font, fpsStr, cx, ty, fpsCol, true);
        cx += font.width(fpsStr);
        if (!pingStr.isEmpty()) {
            g.text(font, sep, cx, ty, 0xFF606C84, false);
            cx += font.width(sep);
            g.text(font, pingStr, cx, ty, pingColor(pingMs), true);
            cx += font.width(pingStr);
        }
        g.text(font, sep, cx, ty, 0xFF606C84, false);
        cx += font.width(sep);
        g.text(font, coinText, cx, ty, 0xFFFFD54F, true);
        cx += font.width(coinText);
        if (nvOn) {
            g.text(font, " NV", cx, ty, 0xFFB388FF, true);
        }
        return y + h;
    }

    private static int readPlayerPing(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) return 0;
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? 0 : Math.max(0, info.getLatency());
    }

    public static int pingColor(int pingMs) {
        if (pingMs <= 80) return 0xFF69F0AE;
        if (pingMs <= 160) return 0xFFFFD54F;
        return 0xFFFF6E6E;
    }

    private record EffectChip(MobEffectInstance inst, String roman, String timeStr, int width) {}

    /**
     * Renders active status effects as sleek dark-glass chips matching the Pixel HUD theme,
     * right-aligned directly below the Top-Right HUD card with automatic multi-row wrapping.
     */
    private static int renderStatusEffectsStrip(GuiGraphicsExtractor g, Minecraft mc, Font font,
                                                int startY, int maxRowWidth) {
        Collection<MobEffectInstance> raw = mc.player.getActiveEffects();
        if (raw.isEmpty()) return startY - 4;

        List<MobEffectInstance> visible = new ArrayList<>();
        for (MobEffectInstance inst : raw) {
            if (inst != null && inst.showIcon()) {
                visible.add(inst);
            }
        }
        if (visible.isEmpty()) return startY - 4;

        // Beneficial effects first, then deterministic by description id so chips stay calm & ordered
        visible.sort(Comparator
                .comparing((MobEffectInstance e) -> !e.getEffect().value().isBeneficial())
                .thenComparing(e -> e.getEffect().value().getDescriptionId()));

        List<EffectChip> chips = new ArrayList<>(visible.size());
        for (MobEffectInstance inst : visible) {
            String roman = formatAmplifier(inst.getAmplifier());
            String timeStr = inst.isInfiniteDuration() ? "∞" : formatEffectDuration(inst.getDuration());
            int w = 5 + 14 + 3 + (roman.isEmpty() ? 0 : font.width(roman) + 3) + font.width(timeStr) + 5;
            chips.add(new EffectChip(inst, roman, timeStr, Math.max(44, w)));
        }

        int rightEdge = g.guiWidth() - 6;
        int wrapLimit = Math.max(maxRowWidth, 184);
        int chipH = 19;
        int gapX = 3;
        int gapY = 3;

        List<List<EffectChip>> rows = new ArrayList<>();
        List<EffectChip> curRow = new ArrayList<>();
        int curW = 0;
        for (EffectChip chip : chips) {
            int addW = curRow.isEmpty() ? chip.width() : (gapX + chip.width());
            if (!curRow.isEmpty() && curW + addW > wrapLimit) {
                rows.add(curRow);
                curRow = new ArrayList<>();
                curW = 0;
            }
            curRow.add(chip);
            curW += curRow.size() == 1 ? chip.width() : (gapX + chip.width());
        }
        if (!curRow.isEmpty()) rows.add(curRow);

        int cy = startY;
        for (List<EffectChip> row : rows) {
            int rowW = 0;
            for (int i = 0; i < row.size(); i++) {
                rowW += row.get(i).width();
                if (i > 0) rowW += gapX;
            }
            int cx = Math.max(6, rightEdge - rowW);
            for (EffectChip chip : row) {
                drawEffectChip(g, font, chip, cx, cy, chipH);
                cx += chip.width() + gapX;
            }
            cy += chipH + gapY;
        }
        return cy - gapY;
    }

    private static void drawEffectChip(GuiGraphicsExtractor g, Font font, EffectChip chip,
                                       int cx, int cy, int chipH) {
        MobEffectInstance inst = chip.inst();
        Holder<MobEffect> holder = inst.getEffect();
        MobEffect effect = holder.value();
        boolean beneficial = effect.isBeneficial();
        int accentCol = 0xFF000000 | (effect.getColor() & 0xFFFFFF);
        int borderCol = beneficial ? COL_BORDER : 0xFF8C323B;

        int cw = chip.width();
        // Matching dark-glass body + crisp 1px border + 2px left effect color bar
        g.fill(cx, cy, cx + cw, cy + chipH, COL_BG);
        g.fill(cx, cy, cx + cw, cy + 1, borderCol);
        g.fill(cx, cy + chipH - 1, cx + cw, cy + chipH, borderCol);
        g.fill(cx + cw - 1, cy + 1, cx + cw, cy + chipH - 1, borderCol);
        g.fill(cx, cy, cx + 2, cy + chipH, accentCol);

        // Smooth pulse ONLY for non-ambient potions about to expire (<= 5s); Spawn ambient buffs stay rock steady!
        boolean expiringSoon = !inst.isAmbient() && !inst.isInfiniteDuration() && inst.getDuration() <= 100;
        int iconArgb = 0xFFFFFFFF;
        if (expiringSoon) {
            float pulse = 0.55f + 0.45f * Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0f * Mth.TWO_PI);
            int alpha = Mth.clamp((int) (pulse * 255f), 90, 255);
            iconArgb = (alpha << 24) | 0xFFFFFF;
        }

        Identifier sprite = Hud.getMobEffectSprite(holder);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, cx + 5, cy + 2, 14, 14, iconArgb);

        int tx = cx + 22;
        int ty = cy + 6;
        if (!chip.roman().isEmpty()) {
            g.text(font, chip.roman(), tx, ty, 0xFFFFD54F, true);
            tx += font.width(chip.roman()) + 3;
        }
        int timeCol = expiringSoon ? 0xFFFF8A80 : 0xFFE2E8F0;
        g.text(font, chip.timeStr(), tx, ty, timeCol, true);
    }

    public static String formatAmplifier(int amplifier) {
        if (amplifier <= 0) return "";
        return switch (amplifier) {
            case 1 -> "II";
            case 2 -> "III";
            case 3 -> "IV";
            case 4 -> "V";
            default -> String.valueOf(amplifier + 1);
        };
    }

    public static String formatEffectDuration(int ticks) {
        int totalSec = Math.max(0, (ticks + 19) / 20);
        int mins = totalSec / 60;
        int secs = totalSec % 60;
        return mins + ":" + (secs < 10 ? "0" + secs : String.valueOf(secs));
    }

    private static void renderBottomRightGearHud(GuiGraphicsExtractor g, Minecraft mc, Font font) {
        int screenW = g.guiWidth();
        int screenH = g.guiHeight();

        int armorX = computeArmorColumnX(screenW);
        int handX = computeHandColumnX(armorX);
        int baseY = computeGearBaseY(screenH);
        int stepY = 18;

        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.HEAD), TEX_EMPTY_HELMET, armorX, baseY);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.CHEST), TEX_EMPTY_CHESTPLATE, armorX, baseY + stepY);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.LEGS), TEX_EMPTY_LEGGINGS, armorX, baseY + stepY * 2);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.FEET), TEX_EMPTY_BOOTS, armorX, baseY + stepY * 3);

        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.MAINHAND), TEX_EMPTY_SWORD, handX, baseY + 4);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.OFFHAND), TEX_EMPTY_SHIELD, handX, baseY + 40);
    }

    private static void drawFloatingGearSlot(GuiGraphicsExtractor g, Font font, ItemStack stack,
                                             Identifier emptySilhouette, int iconX, int iconY) {
        if (stack.isEmpty()) {
            g.blit(RenderPipelines.GUI_TEXTURED, emptySilhouette, iconX, iconY, 0f, 0f, 16, 16, 16, 16);
            return;
        }

        g.item(stack, iconX, iconY);

        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            int max = stack.getMaxDamage();
            int remaining = Math.max(0, max - stack.getDamageValue());
            float ratio = Math.max(0f, Math.min(1f, (float) remaining / (float) max));
            String label = String.valueOf(remaining);
            int textX = iconX - font.width(label) - 4;
            int textY = iconY + 4;
            g.text(font, label, textX, textY, durabilityTextColor(ratio), true);
        } else if (stack.getCount() > 1) {
            String countLabel = String.valueOf(stack.getCount());
            int textX = iconX - font.width(countLabel) - 4;
            int textY = iconY + 4;
            g.text(font, countLabel, textX, textY, 0xFFFFFFFF, true);
        }
    }

    private static void drawCardFrame(GuiGraphicsExtractor g, int x, int y, int w, int h, int topAccent) {
        g.fill(x, y, x + w, y + h, COL_BG);
        g.fill(x, y, x + w, y + 2, topAccent);
        g.fill(x, y + h - 1, x + w, y + h, COL_BORDER);
        g.fill(x, y + 2, x + 1, y + h, COL_BORDER);
        g.fill(x + w - 1, y + 2, x + w, y + h, COL_BORDER);
    }

    private static int drawUpgradeLetter(GuiGraphicsExtractor g, Font font, String letter, int x, int y, boolean on) {
        g.text(font, letter, x, y, on ? 0xFF69F0AE : 0xFF545E73, on);
        return x + font.width(letter) + 3;
    }

    public static int computeHudX(int screenWidth, int boxWidth) {
        return Math.max(6, screenWidth - boxWidth - 6);
    }

    public static int computeArmorColumnX(int screenWidth) {
        return Math.max(64, screenWidth - 24);
    }

    public static int computeHandColumnX(int armorColumnX) {
        return Math.max(16, armorColumnX - 56);
    }

    public static int computeGearBaseY(int screenHeight) {
        return Math.max(8, screenHeight - 78);
    }

    public static String formatRealWorldTime(LocalTime time) {
        if (time == null) return "12:00 PM";
        return time.format(REAL_CLOCK_FMT);
    }

    public static boolean isRealWorldDaytime(LocalTime time) {
        if (time == null) return true;
        int h = time.getHour();
        return h >= 6 && h < 18;
    }

    public static int fpsColor(int fps) {
        if (fps >= 60) return 0xFF69F0AE;
        if (fps >= 30) return 0xFFFFD54F;
        return 0xFFFF6E6E;
    }

    public static int durabilityTextColor(float ratio) {
        if (ratio > 0.30f) return 0xFFFFFFFF;
        if (ratio > 0.15f) return 0xFFFFD54F;
        return 0xFFFF5252;
    }

    public static String formatBiomeName(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) return "Overworld";
        String[] parts = rawPath.split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) sb.append(part.substring(1));
        }
        return sb.toString();
    }

    public static String formatDimensionTag(String dimPath) {
        if (dimPath == null || dimPath.isBlank() || dimPath.equals("overworld")) return "";
        if (dimPath.equals("the_nether")) return "Nether";
        if (dimPath.equals("the_end")) return "The End";
        return formatBiomeName(dimPath);
    }

    private PixelHudOverlay() {}
}
