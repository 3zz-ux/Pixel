package com.backpackmod.client;

import com.backpackmod.BackpackItem;
import com.backpackmod.BackpackLogic;
import com.backpackmod.BackpackMod;
import com.backpackmod.BackpackUpgrades;
import com.backpackmod.ModRegistry;
import com.backpackmod.PixelShopCatalog;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Upgraded Top-Right Pixel HUD Overlay (cycle modes with 'H': FULL -> COMPACT -> OFF):
 * - Primary Info Card:
 *     Row 1: Coordinates, Cardinal Direction, Biome & Dimension badge
 *     Row 2: In-game 24h Clock, Day counter, Weather/Sun-Moon icon, Live FPS & Night Vision indicator
 *     Row 3: Pixel Coin balance, Equipped Backpack slots & live upgrade badges (M / F / R / C)
 * - Docked Equipment & Armor Durability Strip (auto-hides when no damageable gear is equipped):
 *     Shows Main-Hand, Off-Hand, Helmet, Chestplate, Leggings & Boots with micro durability bars
 *     and crimson low-durability warning borders (< 15% remaining).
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
    private static final int COL_CELL_BG = 0xBB1B202C;
    private static final int COL_BAR_TRACK = 0xFF262B38;

    private static final EquipmentSlot[] GEAR_SLOTS = {
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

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

        long clockTicks = mc.level.getOverworldClockTime();
        String clockStr = formatClockTime(clockTicks);
        int dayNum = computeDayNumber(clockTicks);
        boolean daytime = isDaytime(clockTicks);
        boolean thunder = mc.level.isThundering();
        boolean rain = mc.level.isRaining();

        String skyGlyph;
        int skyColor;
        if (thunder) {
            skyGlyph = "⚡";
            skyColor = 0xFFFFCA28;
        } else if (rain) {
            skyGlyph = "🌧";
            skyColor = 0xFF64B5F6;
        } else if (daytime) {
            skyGlyph = "☀";
            skyColor = 0xFFFFD54F;
        } else {
            skyGlyph = "☾";
            skyColor = 0xFFB39DDB;
        }

        int fps = mc.getFps();
        String fpsStr = fps + " FPS";
        int fpsCol = fpsColor(fps);

        int coins = PixelShopCatalog.countInInventory(mc.player.getInventory(), ModRegistry.GOLD_COIN);
        String coinText = coins + " P";
        boolean nvOn = BackpackClient.isNightVisionActive();

        // Collect equipped damageable gear (tools + armor)
        List<ItemStack> gear = new ArrayList<>(6);
        boolean anyCritical = false;
        for (EquipmentSlot slot : GEAR_SLOTS) {
            ItemStack st = mc.player.getItemBySlot(slot);
            if (!st.isEmpty() && st.isDamageableItem() && st.getMaxDamage() > 0) {
                gear.add(st);
                float ratio = (float) (st.getMaxDamage() - st.getDamageValue()) / (float) st.getMaxDamage();
                if (ratio <= 0.15f) anyCritical = true;
            }
        }

        if (mode == HudMode.COMPACT) {
            renderCompact(g, font, pos, dirTag, skyGlyph, skyColor, clockStr, fpsStr, fpsCol, coinText, nvOn, anyCritical);
            return;
        }

        // === FULL MODE ===
        String coordNumbers = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        String dirPart = " [" + dirTag + "] ";
        String dimBadge = dimTag.isEmpty() ? "" : (" [" + dimTag + "]");

        int row1W = font.width("XYZ ") + font.width(coordNumbers) + font.width(dirPart)
                + font.width(biomeName) + (dimBadge.isEmpty() ? 0 : font.width(dimBadge) + 2);

        String dayClockText = " " + clockStr + " • Day " + dayNum;
        int row2W = font.width(skyGlyph) + font.width(dayClockText) + font.width("  •  ")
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

        // Row 2: Sky/Weather icon + Clock + Day + FPS + Optional NV badge
        int r2Y = y + 18;
        cx = x + 8;
        g.text(font, skyGlyph, cx, r2Y, skyColor, true);
        cx += font.width(skyGlyph);
        g.text(font, dayClockText, cx, r2Y, 0xFFE0E6F0, true);
        cx += font.width(dayClockText);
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

        // Docked Equipment & Armor Durability Strip right below the main card
        if (!gear.isEmpty()) {
            renderDurabilityStrip(g, font, gear, y + boxH + 4, mc.level.getGameTime());
        }
    }

    private static void renderCompact(GuiGraphicsExtractor g, Font font, BlockPos pos, String dirTag,
                                      String skyGlyph, int skyColor, String clockStr,
                                      String fpsStr, int fpsCol, String coinText,
                                      boolean nvOn, boolean anyCritical) {
        String coords = pos.getX() + "," + pos.getY() + "," + pos.getZ() + " [" + dirTag + "]";
        String sep = " • ";
        int w = font.width(coords) + font.width(sep)
                + font.width(skyGlyph) + font.width(" " + clockStr) + font.width(sep)
                + font.width(fpsStr) + font.width(sep)
                + font.width(coinText)
                + (nvOn ? font.width(" NV") : 0)
                + (anyCritical ? font.width(" ⚠") : 0)
                + 14;
        int h = 19;
        int x = computeHudX(g.guiWidth(), w);
        int y = 6;

        drawCardFrame(g, x, y, w, h, anyCritical ? 0xFFFF5252 : COL_GOLD);

        int cx = x + 7;
        int ty = y + 6;
        g.text(font, coords, cx, ty, 0xFFF5F6FA, true);
        cx += font.width(coords);
        g.text(font, sep, cx, ty, 0xFF606C84, false);
        cx += font.width(sep);
        g.text(font, skyGlyph, cx, ty, skyColor, true);
        cx += font.width(skyGlyph);
        g.text(font, " " + clockStr, cx, ty, 0xFFE0E6F0, true);
        cx += font.width(" " + clockStr);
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
            cx += font.width(" NV");
        }
        if (anyCritical) {
            g.text(font, " ⚠", cx, ty, 0xFFFF5252, true);
        }
    }

    private static void renderDurabilityStrip(GuiGraphicsExtractor g, Font font, List<ItemStack> gear,
                                              int y, long gameTime) {
        int cellW = 30;
        int cellH = 31;
        int gap = 3;
        int pad = 5;
        int stripW = pad * 2 + gear.size() * cellW + Math.max(0, gear.size() - 1) * gap;
        int stripH = cellH + pad * 2;
        int x = computeHudX(g.guiWidth(), stripW);

        drawCardFrame(g, x, y, stripW, stripH, COL_BORDER);

        boolean pulse = ((gameTime / 8) % 2) == 0;
        for (int i = 0; i < gear.size(); i++) {
            ItemStack st = gear.get(i);
            int max = st.getMaxDamage();
            int remaining = Math.max(0, max - st.getDamageValue());
            float ratio = max > 0 ? Math.max(0f, Math.min(1f, (float) remaining / (float) max)) : 1f;
            int col = durabilityColor(ratio);
            boolean low = ratio <= 0.15f;

            int cx = x + pad + i * (cellW + gap);
            int cy = y + pad;

            int cellBorder = (low && pulse) ? 0xFFFF5252 : 0xFF2C3344;
            g.fill(cx, cy, cx + cellW, cy + cellH, cellBorder);
            g.fill(cx + 1, cy + 1, cx + cellW - 1, cy + cellH - 1, COL_CELL_BG);

            // 16x16 Item Icon centered near top
            g.item(st, cx + 7, cy + 2);

            // Micro durability progress bar (22px wide x 2px tall)
            int barX = cx + 4;
            int barY = cy + 19;
            int barW = 22;
            int filled = Math.max(remaining > 0 ? 1 : 0, Math.round(barW * ratio));
            g.fill(barX, barY, barX + barW, barY + 2, COL_BAR_TRACK);
            if (filled > 0) {
                g.fill(barX, barY, barX + filled, barY + 2, col);
            }

            // Remaining durability number centered below bar
            String durLabel = formatDurabilityText(remaining, max);
            int textX = cx + (cellW - font.width(durLabel)) / 2;
            g.text(font, durLabel, textX, cy + 22, col, false);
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

    // === Pure, unit-testable formatting & color helpers ===

    /** Anchors any HUD card cleanly to the top-right corner with a 6px margin. */
    public static int computeHudX(int screenWidth, int boxWidth) {
        return Math.max(6, screenWidth - boxWidth - 6);
    }

    /** Converts Minecraft Overworld clock ticks (0 = 06:00, 6000 = 12:00, 18000 = 00:00) to 24h HH:MM. */
    public static String formatClockTime(long clockTicks) {
        long shifted = Math.floorMod(clockTicks + 6000L, 24000L);
        int hours = (int) (shifted / 1000L);
        int minutes = (int) (((shifted % 1000L) * 60L) / 1000L);
        return String.format("%02d:%02d", hours, minutes);
    }

    /** Returns 1-indexed Minecraft day number from Overworld clock ticks. */
    public static int computeDayNumber(long clockTicks) {
        if (clockTicks < 0) return 1;
        return (int) (clockTicks / 24000L) + 1;
    }

    /** True during daylight ticks in the standard Overworld 24,000-tick cycle. */
    public static boolean isDaytime(long clockTicks) {
        long tod = Math.floorMod(clockTicks, 24000L);
        return tod < 12542L || tod > 23460L;
    }

    /** Color-codes FPS: green >= 60, gold >= 30, coral-red < 30. */
    public static int fpsColor(int fps) {
        if (fps >= 60) return 0xFF69F0AE;
        if (fps >= 30) return 0xFFFFD54F;
        return 0xFFFF6E6E;
    }

    /** Color-codes remaining durability ratio (0..1). */
    public static int durabilityColor(float ratio) {
        if (ratio > 0.60f) return 0xFF69F0AE;
        if (ratio > 0.30f) return 0xFFFFD54F;
        if (ratio > 0.15f) return 0xFFFFAB40;
        return 0xFFFF5252;
    }

    /** Formats remaining durability cleanly to always fit in a 30px micro-card. */
    public static String formatDurabilityText(int remaining, int max) {
        if (remaining >= 10000) {
            return (remaining / 1000) + "k";
        }
        return String.valueOf(Math.max(0, remaining));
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
