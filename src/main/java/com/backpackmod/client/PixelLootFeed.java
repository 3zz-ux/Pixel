package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Live Loot Pickup Feed:
 * Smoothly displays newly picked-up items (+count + icon + name) in the bottom-left corner,
 * coalescing rapid pickups (e.g. Mob Trap drops / Vein Miner ores / Pixel Coins) and fading out smoothly!
 */
public final class PixelLootFeed {
    private static final long LIFETIME_MS = 3800L;
    private static final long SLIDE_IN_MS = 180L;
    private static final long FADE_OUT_MS = 500L;
    private static final int MAX_ENTRIES = 6;

    private static final class Entry {
        final Item item;
        final ItemStack icon;
        final String name;
        int count;
        long createdMs;
        long updatedMs;

        Entry(Item item, int count, long now) {
            this.item = item;
            this.icon = new ItemStack(item);
            this.name = this.icon.getHoverName().getString();
            this.count = count;
            this.createdMs = now;
            this.updatedMs = now;
        }
    }

    private static final Map<Item, Integer> LAST_COUNTS = new HashMap<>();
    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static boolean primed = false;

    public static void clear() {
        LAST_COUNTS.clear();
        ENTRIES.clear();
        primed = false;
    }

    public static void onClientTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            clear();
            return;
        }
        Map<Item, Integer> current = snapshot(mc.player.getInventory());
        if (!primed || mc.player.tickCount < 25) {
            LAST_COUNTS.clear();
            LAST_COUNTS.putAll(current);
            primed = true;
            return;
        }

        // Only record pickups when no inventory/container screen is open (avoids UI drag noise)
        if (mc.gui.screen() == null && PixelHudPrefs.get().showLootFeed) {
            long now = System.currentTimeMillis();
            for (Map.Entry<Item, Integer> e : current.entrySet()) {
                int prev = LAST_COUNTS.getOrDefault(e.getKey(), 0);
                int delta = e.getValue() - prev;
                if (delta > 0) {
                    recordPickup(e.getKey(), delta, now);
                }
            }
        }

        LAST_COUNTS.clear();
        LAST_COUNTS.putAll(current);
    }

    private static Map<Item, Integer> snapshot(Inventory inv) {
        Map<Item, Integer> counts = new HashMap<>();
        int size = inv.getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) {
                counts.merge(s.getItem(), s.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    private static void recordPickup(Item item, int delta, long now) {
        for (Entry existing : ENTRIES) {
            if (existing.item == item) {
                existing.count += delta;
                existing.updatedMs = now;
                return;
            }
        }
        ENTRIES.add(0, new Entry(item, delta, now));
        while (ENTRIES.size() > MAX_ENTRIES) {
            ENTRIES.remove(ENTRIES.size() - 1);
        }
    }

    public static void render(GuiGraphicsExtractor g, Font font) {
        if (!PixelHudPrefs.get().showLootFeed || ENTRIES.isEmpty()) return;
        long now = System.currentTimeMillis();

        Iterator<Entry> it = ENTRIES.iterator();
        while (it.hasNext()) {
            if (now - it.next().updatedMs > LIFETIME_MS) it.remove();
        }
        if (ENTRIES.isEmpty()) return;

        int baseY = g.guiHeight() - 56;
        int rowH = 20;
        for (int i = 0; i < ENTRIES.size(); i++) {
            Entry e = ENTRIES.get(i);
            long ageSinceCreate = now - e.createdMs;
            long ageSinceUpdate = now - e.updatedMs;

            float slideT = Math.min(1f, ageSinceCreate / (float) SLIDE_IN_MS);
            float ease = 1f - (1f - slideT) * (1f - slideT) * (1f - slideT);

            float alpha = 1f;
            if (ageSinceUpdate > LIFETIME_MS - FADE_OUT_MS) {
                alpha = Math.max(0f, (LIFETIME_MS - ageSinceUpdate) / (float) FADE_OUT_MS);
            }
            if (alpha <= 0.04f) continue;

            boolean isCoin = (e.item == ModRegistry.GOLD_COIN);
            String countStr = "+" + e.count + " ";
            int w = 24 + font.width(countStr) + font.width(e.name) + 8;
            int x = (int) (-w + (w + 8) * ease);
            int y = baseY - i * (rowH + 3);

            int bgA = Math.round(0xB8 * alpha);
            int accentA = Math.round(0xFF * alpha);
            int textA = Math.round(0xFF * alpha);

            int bgCol = (bgA << 24) | 0x14171F;
            int accentCol = (accentA << 24) | (isCoin ? 0xFFD54F : 0x34D399);
            int countCol = (textA << 24) | (isCoin ? 0xFFD54F : 0x69F0AE);
            int nameCol = (textA << 24) | 0xF1F5F9;

            g.fill(x, y, x + w, y + rowH, bgCol);
            g.fill(x, y, x + 2, y + rowH, accentCol);
            g.item(e.icon, x + 5, y + 2);
            int tx = x + 24;
            g.text(font, countStr, tx, y + 6, countCol, true);
            g.text(font, e.name, tx + font.width(countStr), y + 6, nameCol, false);
        }
    }

    private PixelLootFeed() {}
}
