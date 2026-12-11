package com.backpackmod.client;

import com.backpackmod.BackpackItem;
import com.backpackmod.BackpackLogic;
import com.backpackmod.BackpackMod;
import com.backpackmod.ModRegistry;
import com.backpackmod.PixelShopCatalog;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Clean, toggleable Pixel HUD overlay (toggled with 'H' keybind):
 * Shows live Coordinates, Facing Direction, Biome name, Pixel Coin balance, and Equipped Backpack status.
 */
public final class PixelHudOverlay {
    private static boolean enabled = true;

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean toggle() {
        enabled = !enabled;
        return enabled;
    }

    public static void register() {
        HudElementRegistry.addLast(BackpackMod.id("pixel_hud"), (g, deltaTracker) -> render(g));
    }

    private static void render(GuiGraphicsExtractor g) {
        if (!enabled) return;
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

        String line1 = String.format("XYZ %d, %d, %d  [%s]  %s",
                pos.getX(), pos.getY(), pos.getZ(), dirTag, biomeName);

        int coins = PixelShopCatalog.countInInventory(mc.player.getInventory(), ModRegistry.GOLD_COIN);
        String coinText = coins + " P";

        ItemStack eqPack = BackpackLogic.equipped(mc.player);
        boolean hasPack = eqPack.getItem() instanceof BackpackItem;
        String packText = "";
        boolean magnetOn = false;
        if (hasPack) {
            BackpackItem bi = (BackpackItem) eqPack.getItem();
            int used = BackpackLogic.countFilledSlots(eqPack);
            packText = used + "/" + bi.tier().slots();
            magnetOn = BackpackLogic.upgrades(eqPack).magnet();
        }

        int line1W = font.width(line1);
        int line2W = 18 + font.width(coinText) + (hasPack ? (14 + 18 + font.width(packText) + 16) : 0);
        int boxW = Math.max(line1W, line2W) + 14;
        int boxH = 34;
        int x = computeHudX(g.guiWidth(), boxW);
        int y = 6;

        // Crisp dark beveled HUD card with subtle warm gold accent border
        g.fill(x, y, x + boxW, y + boxH, 0xCC15151B);
        g.fill(x, y, x + boxW, y + 1, 0xFF9C7B49);
        g.fill(x, y + boxH - 1, x + boxW, y + boxH, 0xFF3A342B);
        g.fill(x, y, x + 1, y + boxH, 0xFF6B5737);
        g.fill(x + boxW - 1, y, x + boxW, y + boxH, 0xFF3A342B);

        // Line 1: Coordinates, Cardinal Direction, Biome
        g.text(font, line1, x + 7, y + 5, 0xFFF2EFE9, true);

        // Line 2: Pixel Coins + Optional Backpack Summary
        int row2Y = y + 17;
        g.item(new ItemStack(ModRegistry.GOLD_COIN), x + 5, row2Y - 2);
        g.text(font, coinText, x + 23, row2Y + 2, 0xFFFFD54F, true);

        if (hasPack) {
            int px = x + 23 + font.width(coinText) + 10;
            g.item(eqPack, px, row2Y - 2);
            g.text(font, packText, px + 18, row2Y + 2, 0xFFB2DFDB, true);
            int mx = px + 18 + font.width(packText) + 6;
            g.text(font, Component.literal("M"), mx, row2Y + 2, magnetOn ? 0xFF69F0AE : 0xFFFF8A80, true);
        }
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

    /** Anchors the HUD card cleanly to the top-right corner with a 6px margin. */
    public static int computeHudX(int screenWidth, int boxWidth) {
        return Math.max(6, screenWidth - boxWidth - 6);
    }

    private PixelHudOverlay() {}
}
