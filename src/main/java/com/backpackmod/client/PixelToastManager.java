package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import com.backpackmod.PixelHudPayloads;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Sleek Slide-In Pixel Toast Notification cards (anchored neatly below the Top-Right HUD card):
 * Triggered for Clan invites, TPA requests, 1v1 Duels, Market sales, and Territory transitions!
 */
public final class PixelToastManager {
    private static final long DURATION_MS = 4600L;
    private static final long SLIDE_MS = 240L;
    private static final int MAX_VISIBLE = 4;

    private static final class Toast {
        final int kind;
        final String title;
        final String body;
        final ItemStack icon;
        final long startMs;

        Toast(int kind, String title, String body, ItemStack icon, long startMs) {
            this.kind = kind;
            this.title = title;
            this.body = body;
            this.icon = icon;
            this.startMs = startMs;
        }
    }

    private static final List<Toast> ACTIVE = new ArrayList<>();

    public static void clear() {
        ACTIVE.clear();
    }

    public static void pushFromPayload(PixelHudPayloads.PixelToastPayload p) {
        if (!PixelHudPrefs.get().showToasts) return;
        String title = resolveText(p.titleKey(), p.arg1(), p.arg2());
        String body = resolveText(p.bodyKey(), p.arg1(), p.arg2());
        ItemStack icon = resolveIcon(p.iconItemId());
        push(p.kind(), title, body, icon, true);
    }

    public static void pushTerritoryTransition(int kind, String name) {
        if (!PixelHudPrefs.get().showToasts) return;
        String title;
        String body;
        ItemStack icon = new ItemStack(ModRegistry.PIXEL_LAND_CLAIM);
        if (kind == PixelHudPayloads.TERR_SPAWN) {
            title = Component.translatable("gui.backpackmod.toast_terr_spawn_title").getString();
            body = Component.translatable("gui.backpackmod.toast_terr_spawn_body").getString();
            icon = new ItemStack(ModRegistry.PIXEL_SPAWN_CORE);
        } else if (kind == PixelHudPayloads.TERR_OWN) {
            title = Component.translatable("gui.backpackmod.toast_terr_own_title").getString();
            body = Component.translatable("gui.backpackmod.toast_terr_own_body").getString();
        } else if (kind == PixelHudPayloads.TERR_TRUSTED) {
            title = Component.translatable("gui.backpackmod.toast_terr_clan_title").getString();
            body = Component.translatable("gui.backpackmod.toast_terr_clan_body", name).getString();
        } else if (kind == PixelHudPayloads.TERR_OTHER) {
            title = Component.translatable("gui.backpackmod.toast_terr_other_title").getString();
            body = Component.translatable("gui.backpackmod.toast_terr_other_body", name).getString();
        } else {
            title = Component.translatable("gui.backpackmod.toast_terr_wild_title").getString();
            body = Component.translatable("gui.backpackmod.toast_terr_wild_body").getString();
            icon = new ItemStack(Items.GRASS_BLOCK);
        }
        // Replace any existing territory toast so walking along a border stays clean & spam-free
        ACTIVE.removeIf(t -> t.kind == PixelHudPayloads.TOAST_CLAIM || t.kind == -100);
        push(kind == PixelHudPayloads.TERR_SPAWN ? -100 : PixelHudPayloads.TOAST_CLAIM, title, body, icon, false);
    }

    private static void push(int kind, String title, String body, ItemStack icon, boolean playSound) {
        ACTIVE.add(0, new Toast(kind, title, body, icon, System.currentTimeMillis()));
        while (ACTIVE.size() > MAX_VISIBLE) {
            ACTIVE.remove(ACTIVE.size() - 1);
        }
        if (playSound) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25f, 0.35f));
            }
        }
    }

    public static void render(GuiGraphicsExtractor g, Font font, int startY) {
        if (!PixelHudPrefs.get().showToasts || ACTIVE.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Toast> it = ACTIVE.iterator();
        while (it.hasNext()) {
            if (now - it.next().startMs >= DURATION_MS) it.remove();
        }
        if (ACTIVE.isEmpty()) return;

        int screenW = g.guiWidth();
        int cardH = 34;
        for (int i = 0; i < ACTIVE.size(); i++) {
            Toast t = ACTIVE.get(i);
            long elapsed = now - t.startMs;

            float slide;
            if (elapsed < SLIDE_MS) {
                float u = elapsed / (float) SLIDE_MS;
                slide = 1f - (1f - u) * (1f - u) * (1f - u);
            } else if (elapsed > DURATION_MS - SLIDE_MS) {
                float u = Math.max(0f, (DURATION_MS - elapsed) / (float) SLIDE_MS);
                slide = u * u;
            } else {
                slide = 1f;
            }

            int titleW = font.width(t.title);
            int bodyW = font.width(t.body);
            int w = Math.max(150, Math.min(250, 32 + Math.max(titleW, bodyW) + 12));
            int targetX = screenW - w - 6;
            int x = Math.round(screenW + 6 - (screenW + 6 - targetX) * slide);
            int y = startY + i * (cardH + 5);
            int accent = accentForKind(t.kind);

            // Sleek dark glass card + accent bar
            g.fill(x, y, x + w, y + cardH, 0xDC121620);
            g.fill(x, y, x + 3, y + cardH, accent);
            g.fill(x, y, x + w, y + 1, 0xFF343B4E);
            g.fill(x, y + cardH - 1, x + w, y + cardH, 0xFF343B4E);
            g.fill(x + w - 1, y, x + w, y + cardH, 0xFF343B4E);

            // Smooth bottom countdown progress bar
            float rem = Math.max(0f, 1f - (elapsed / (float) DURATION_MS));
            int progW = Math.round((w - 3) * rem);
            if (progW > 0) {
                g.fill(x + 3, y + cardH - 2, x + 3 + progW, y + cardH - 1, accent);
            }

            // Icon + Title + Subtitle
            if (!t.icon.isEmpty()) {
                g.item(t.icon, x + 8, y + 8);
            }
            String trimmedTitle = trimToWidth(font, t.title, w - 38);
            String trimmedBody = trimToWidth(font, t.body, w - 38);
            g.text(font, trimmedTitle, x + 29, y + 6, accent, true);
            g.text(font, trimmedBody, x + 29, y + 18, 0xFFE2E8F0, false);
        }
    }

    private static int accentForKind(int kind) {
        return switch (kind) {
            case PixelHudPayloads.TOAST_CLAN -> 0xFF38BDF8;
            case PixelHudPayloads.TOAST_TPA -> 0xFF2DD4BF;
            case PixelHudPayloads.TOAST_DUEL -> 0xFFFF6B6B;
            case PixelHudPayloads.TOAST_MARKET, -100 -> 0xFFFFD54F;
            case PixelHudPayloads.TOAST_CLAIM -> 0xFF69F0AE;
            default -> 0xFFD4A54A;
        };
    }

    private static String resolveText(String keyOrText, String arg1, String arg2) {
        if (keyOrText == null || keyOrText.isEmpty()) return "";
        if (keyOrText.contains(".backpackmod.")) {
            if (!arg1.isEmpty() && !arg2.isEmpty()) {
                return Component.translatable(keyOrText, arg1, arg2).getString();
            } else if (!arg1.isEmpty()) {
                return Component.translatable(keyOrText, arg1).getString();
            }
            return Component.translatable(keyOrText).getString();
        }
        return keyOrText;
    }

    private static ItemStack resolveIcon(String itemId) {
        if (itemId == null || itemId.isEmpty()) return new ItemStack(ModRegistry.GOLD_COIN);
        try {
            Identifier id = Identifier.parse(itemId);
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item != null && item != Items.AIR) return new ItemStack(item);
        } catch (Exception ignored) {
        }
        return new ItemStack(ModRegistry.GOLD_COIN);
    }

    private static String trimToWidth(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        String cut = font.plainSubstrByWidth(s, Math.max(12, maxW - font.width("...")));
        return cut + "...";
    }

    private PixelToastManager() {}
}
