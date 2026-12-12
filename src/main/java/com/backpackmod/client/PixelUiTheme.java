package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Unified Signature Visual Theme for all Pixel Mod GUIs:
 * Deep obsidian-slate surfaces, warm Pixel Gold trim, crisp cyan pixel corner pips,
 * elevated cards, recessed slot wells, and branded headers so every Pixel screen shares
 * one unmistakable modern visual identity.
 */
public final class PixelUiTheme {
    public static final int COL_BACKDROP = 0x7706080E;
    public static final int COL_OUTER_FRAME = 0xFF07090E;
    public static final int COL_BG = 0xFF141822;
    public static final int COL_HEADER = 0xFF1B2130;
    public static final int COL_FOOTER = 0xFF11151E;

    public static final int COL_GOLD = 0xFFF2C14E;
    public static final int COL_GOLD_DIM = 0xFF6E5624;
    public static final int COL_CYAN = 0xFF38BDF8;
    public static final int COL_CYAN_DIM = 0xFF1E4E68;
    public static final int COL_EMERALD = 0xFF34D399;
    public static final int COL_EMERALD_BG = 0xFF122B22;
    public static final int COL_CRIMSON = 0xFFEF4444;
    public static final int COL_CRIMSON_BG = 0xFF2D161A;
    public static final int COL_AMETHYST = 0xFFC084FC;

    public static final int COL_BORDER = 0xFF2D364C;
    public static final int COL_CARD = 0xFF1C2233;
    public static final int COL_CARD_ALT = 0xFF22293D;
    public static final int COL_CARD_BORDER = 0xFF323C56;
    public static final int COL_SLOT_BG = 0xFF0E1118;
    public static final int COL_SLOT_BORDER = 0xFF2B344B;
    public static final int COL_SLOT_HOVER = 0x44F2C14E;

    public static final int COL_TEXT_PRIMARY = 0xFFF1F5F9;
    public static final int COL_TEXT_GOLD = 0xFFFFE082;
    public static final int COL_TEXT_CYAN = 0xFF7DD3FC;
    public static final int COL_TEXT_MUTED = 0xFF94A3B8;
    public static final int COL_TEXT_SUCCESS = 0xFF6EE7B7;
    public static final int COL_TEXT_DANGER = 0xFFFCA5A5;

    /** Draws the signature Pixel framed window with top gold accent, cyan corner pips, and header band. */
    public static void drawWindow(GuiGraphicsExtractor g, int x, int y, int w, int h, int headerH) {
        // Soft drop shadow
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0x55000000);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, COL_OUTER_FRAME);
        // Main obsidian panel
        g.fill(x, y, x + w, y + h, COL_BG);
        // Subtle 1px inner border
        g.fill(x, y, x + w, y + 1, COL_BORDER);
        g.fill(x, y + h - 1, x + w, y + h, COL_BORDER);
        g.fill(x, y, x + 1, y + h, COL_BORDER);
        g.fill(x + w - 1, y, x + w, y + h, COL_BORDER);

        if (headerH > 0) {
            g.fill(x + 1, y + 1, x + w - 1, y + headerH, COL_HEADER);
            // Gold top accent stripe + cyan Pixel corner pips
            g.fill(x, y, x + w, y + 2, COL_GOLD);
            g.fill(x, y, x + 4, y + 2, COL_CYAN);
            g.fill(x + w - 4, y, x + w, y + 2, COL_CYAN);
            // Bottom header divider
            g.fill(x + 1, y + headerH, x + w - 1, y + headerH + 1, COL_GOLD_DIM);
        }

        // Bottom subtle corner pips
        g.fill(x, y + h - 2, x + 3, y + h, COL_GOLD_DIM);
        g.fill(x + w - 3, y + h - 2, x + w, y + h, COL_GOLD_DIM);
    }

    /** Draws a smaller docked side/bottom Pixel sub-panel (for toolbars, filters, action bars). */
    public static void drawSubPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, COL_OUTER_FRAME);
        g.fill(x, y, x + w, y + h, COL_BG);
        g.fill(x, y, x + w, y + 1, COL_GOLD_DIM);
        g.fill(x, y + h - 1, x + w, y + h, COL_BORDER);
        g.fill(x, y, x + 1, y + h, COL_BORDER);
        g.fill(x + w - 1, y, x + w, y + h, COL_BORDER);
    }

    /** Draws the branded header icon + title inside a Pixel window. */
    public static void drawHeaderTitle(GuiGraphicsExtractor g, Font font, ItemStack icon, Component title, int x, int y) {
        if (icon != null && !icon.isEmpty()) {
            g.item(icon, x + 8, y + 6);
            g.text(font, title, x + 28, y + 10, COL_TEXT_GOLD, true);
        } else {
            g.text(font, title, x + 10, y + 10, COL_TEXT_GOLD, true);
        }
    }

    /** Draws a crisp elevated card with 1px colored border. */
    public static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    /** Draws a recessed dark inventory slot tile. */
    public static void drawSlot(GuiGraphicsExtractor g, int sx, int sy) {
        g.fill(sx, sy, sx + 18, sy + 18, COL_SLOT_BORDER);
        g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT_BG);
    }

    /** Draws a recessed slot tile with optional gold hover highlight. */
    public static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int mouseX, int mouseY) {
        drawSlot(g, sx, sy);
        if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT_HOVER);
        }
    }

    /** Draws a sleek Pixel Coin balance badge at (pillRight - width, y). */
    public static void drawCoinPill(GuiGraphicsExtractor g, Font font, int balance, int rightEdgeX, int y) {
        String coinStr = balance + " P";
        int pillW = Math.max(46, font.width(coinStr) + 24);
        int pillX = rightEdgeX - pillW;
        g.fill(pillX, y, pillX + pillW, y + 16, COL_SLOT_BG);
        g.fill(pillX, y, pillX + pillW, y + 1, COL_GOLD_DIM);
        g.fill(pillX, y + 15, pillX + pillW, y + 16, COL_BORDER);
        g.fill(pillX, y, pillX + 1, y + 16, COL_BORDER);
        g.fill(pillX + pillW - 1, y, pillX + pillW, y + 16, COL_BORDER);
        g.item(new ItemStack(ModRegistry.GOLD_COIN), pillX + 2, y);
        g.text(font, coinStr, pillX + 20, y + 4, COL_GOLD, true);
    }

    /** Draws a glowing bottom accent underline under the active tab button. */
    public static void drawActiveTabAccent(GuiGraphicsExtractor g, int tabX, int tabY, int tabW, int tabH, int accentColor) {
        g.fill(tabX + 2, tabY + tabH, tabX + tabW - 2, tabY + tabH + 2, accentColor);
    }

    /** Draws a subtle horizontal divider line. */
    public static void drawDivider(GuiGraphicsExtractor g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, COL_BORDER);
    }

    private PixelUiTheme() {}
}
