package com.backpackmod.client;

import com.backpackmod.BackpackItem;
import com.backpackmod.BackpackLogic;
import com.backpackmod.BackpackMod;
import com.backpackmod.BackpackUpgrades;
import com.backpackmod.ModRegistry;
import com.backpackmod.PixelShopCatalog;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Pixel HUD Overlay (cycle modes with 'H': FULL -> COMPACT -> OFF):
 *
 * 1. Top-Right Info Card:
 *    - Row 1: Coordinates, Cardinal Direction, Biome & Dimension badge
 *    - Row 2: Real-World Local Clock (12h AM/PM), Live Color-Coded FPS & Night Vision indicator
 *    - Row 3: Pixel Coin balance, Equipped Backpack slots & live upgrade badges (M / F / R / C)
 *
 * 2. Bottom-Right Floating Armor & Tools HUD (transparent, no background box):
 *    - Right vertical stack: Helmet, Chestplate, Leggings, Boots (grey pixel-art outline when empty,
 *      actual item icon + durability number to the left when equipped)
 *    - Left vertical stack: Main-Hand & Off-Hand (sword / shield outline when empty, dynamically swaps
 *      to the exact held tool/weapon/item icon + durability number to the left when held!)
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
        if (mode == HudMode.OFF) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.gui.hud.isHidden()) return;
        if (mc.gui.hud.getDebugOverlay().showDebugScreen()) return;
        if (mc.gui.screen() != null) return;

        Font font = mc.font;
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

        int coins = PixelShopCatalog.countInInventory(mc.player.getInventory(), ModRegistry.GOLD_COIN);
        String coinText = coins + " P";
        boolean nvOn = BackpackClient.isNightVisionActive();

        // 1. Render Top-Right Info Card (FULL or COMPACT)
        if (mode == HudMode.COMPACT) {
            renderCompact(g, font, pos, dirTag, clockGlyph, clockGlyphColor, realClockStr, fpsStr, fpsCol, coinText, nvOn);
        } else {
            renderFullTopRight(g, mc, font, pos, dirTag, biomeName, dimTag, clockGlyph, clockGlyphColor,
                    realClockStr, fpsStr, fpsCol, coinText, nvOn);
        }

        // 2. Render Bottom-Right Floating Armor & Tools HUD (transparent, no box)
        renderBottomRightGearHud(g, mc, font);
    }

    private static void renderFullTopRight(GuiGraphicsExtractor g, Minecraft mc, Font font,
                                           BlockPos pos, String dirTag, String biomeName, String dimTag,
                                           String clockGlyph, int clockGlyphColor, String realClockStr,
                                           String fpsStr, int fpsCol, String coinText, boolean nvOn) {
        String coordNumbers = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        String dirPart = " [" + dirTag + "] ";
        String dimBadge = dimTag.isEmpty() ? "" : (" [" + dimTag + "]");

        int row1W = font.width("XYZ ") + font.width(coordNumbers) + font.width(dirPart)
                + font.width(biomeName) + (dimBadge.isEmpty() ? 0 : font.width(dimBadge) + 2);

        String clockLabel = " " + realClockStr;
        int row2W = font.width(clockGlyph) + font.width(clockLabel) + font.width("  •  ")
                + font.width(fpsStr) + (nvOn ? font.width("  NV") : 0);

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

        int boxW = Math.max(Math.max(row1W, row2W), row3W) + 16;
        int boxH = 51;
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

        // Row 2: Real-world clock + FPS + Optional NV badge
        int r2Y = y + 18;
        cx = x + 8;
        g.text(font, clockGlyph, cx, r2Y, clockGlyphColor, true);
        cx += font.width(clockGlyph);
        g.text(font, clockLabel, cx, r2Y, 0xFFE0E6F0, true);
        cx += font.width(clockLabel);
        g.text(font, "  •  ", cx, r2Y, 0xFF606C84, false);
        cx += font.width("  •  ");
        g.text(font, fpsStr, cx, r2Y, fpsCol, true);
        cx += font.width(fpsStr);
        if (nvOn) {
            g.text(font, "  NV", cx, r2Y, 0xFFB388FF, true);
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
    }

    private static void renderCompact(GuiGraphicsExtractor g, Font font, BlockPos pos, String dirTag,
                                      String clockGlyph, int clockGlyphColor, String realClockStr,
                                      String fpsStr, int fpsCol, String coinText, boolean nvOn) {
        String coords = pos.getX() + "," + pos.getY() + "," + pos.getZ() + " [" + dirTag + "]";
        String sep = " • ";
        int w = font.width(coords) + font.width(sep)
                + font.width(clockGlyph) + font.width(" " + realClockStr) + font.width(sep)
                + font.width(fpsStr) + font.width(sep)
                + font.width(coinText)
                + (nvOn ? font.width(" NV") : 0)
                + 14;
        int h = 19;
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
        g.text(font, sep, cx, ty, 0xFF606C84, false);
        cx += font.width(sep);
        g.text(font, coinText, cx, ty, 0xFFFFD54F, true);
        cx += font.width(coinText);
        if (nvOn) {
            g.text(font, " NV", cx, ty, 0xFFB388FF, true);
        }
    }

    /**
     * Renders the clean floating Bottom-Right Armor & Tools HUD (no background box):
     * - Right column: Helmet, Chestplate, Leggings, Boots (stacked vertically)
     * - Left column: Main-Hand (upper) & Off-Hand (lower) — dynamically displays the exact equipped tool/item,
     *   or a clean grey pixel-art outline silhouette when empty, with remaining durability rendered to the left!
     */
    private static void renderBottomRightGearHud(GuiGraphicsExtractor g, Minecraft mc, Font font) {
        int screenW = g.guiWidth();
        int screenH = g.guiHeight();

        int armorX = computeArmorColumnX(screenW);
        int handX = computeHandColumnX(armorX);
        int baseY = computeGearBaseY(screenH);
        int stepY = 18;

        // Right column: 4 Armor slots (Helmet -> Chestplate -> Leggings -> Boots)
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.HEAD), TEX_EMPTY_HELMET, armorX, baseY);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.CHEST), TEX_EMPTY_CHESTPLATE, armorX, baseY + stepY);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.LEGS), TEX_EMPTY_LEGGINGS, armorX, baseY + stepY * 2);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.FEET), TEX_EMPTY_BOOTS, armorX, baseY + stepY * 3);

        // Left column: Main-Hand (aligned upper) & Off-Hand (aligned lower)
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.MAINHAND), TEX_EMPTY_SWORD, handX, baseY + 4);
        drawFloatingGearSlot(g, font, mc.player.getItemBySlot(EquipmentSlot.OFFHAND), TEX_EMPTY_SHIELD, handX, baseY + 40);
    }

    private static void drawFloatingGearSlot(GuiGraphicsExtractor g, Font font, ItemStack stack,
                                             Identifier emptySilhouette, int iconX, int iconY) {
        if (stack.isEmpty()) {
            g.blit(RenderPipelines.GUI_TEXTURED, emptySilhouette, iconX, iconY, 0f, 0f, 16, 16, 16, 16);
            return;
        }

        // Render the exact equipped item (sword, pickaxe, axe, shovel, hammer, shield, armor, etc.)
        g.item(stack, iconX, iconY);

        // Show remaining durability to the LEFT of the icon (or stack count if non-damageable > 1)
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

    // === Pure, unit-testable layout, formatting & color helpers ===

    /** Anchors the top-right HUD card cleanly with a 6px margin. */
    public static int computeHudX(int screenWidth, int boxWidth) {
        return Math.max(6, screenWidth - boxWidth - 6);
    }

    /** Bottom-right armor column X coordinate (16px icon + 8px right margin). */
    public static int computeArmorColumnX(int screenWidth) {
        return Math.max(64, screenWidth - 24);
    }

    /** Hand column X coordinate (positioned cleanly left of armor durability numbers). */
    public static int computeHandColumnX(int armorColumnX) {
        return Math.max(16, armorColumnX - 56);
    }

    /** Bottom-right armor stack top Y coordinate (4 slots * 18px + 8px bottom margin). */
    public static int computeGearBaseY(int screenHeight) {
        return Math.max(8, screenHeight - 78);
    }

    /** Formats real-world LocalTime into crisp 12-hour clock string (e.g., "08:45 PM"). */
    public static String formatRealWorldTime(LocalTime time) {
        if (time == null) return "12:00 PM";
        return time.format(REAL_CLOCK_FMT);
    }

    /** True between 06:00 and 17:59 real-world local time (used for Sun vs Moon glyph). */
    public static boolean isRealWorldDaytime(LocalTime time) {
        if (time == null) return true;
        int h = time.getHour();
        return h >= 6 && h < 18;
    }

    /** Color-codes FPS: green >= 60, gold >= 30, coral-red < 30. */
    public static int fpsColor(int fps) {
        if (fps >= 60) return 0xFF69F0AE;
        if (fps >= 30) return 0xFFFFD54F;
        return 0xFFFF6E6E;
    }

    /** Clean white for healthy gear (>30%), amber for 15–30%, bright red warning for <=15%. */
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
