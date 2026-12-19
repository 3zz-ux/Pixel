package com.backpackmod;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Pure helper for Pixel Mod's built-in 64,000 Stack Limit system:
 * - Scales all naturally stackable items (vanilla max > 1) up to ModConfig.maxStackSize (default 64,000).
 * - Strictly preserves unstackable items (tools, weapons, armor, backpacks, shulkers, enchanted books, etc. == 1).
 * - Formats large counts cleanly for inventory slot overlays (e.g. 723, 1.2k, 64k) and exact tooltips.
 */
public final class PixelStackHelper {
    public static final int HARD_MAX_STACK = 64_000;

    public static int computeMaxStack(int vanillaMax) {
        if (vanillaMax <= 1) return 1;
        int cfg = ModConfig.get().maxStackSize;
        if (cfg <= 64) return vanillaMax;
        return Math.min(HARD_MAX_STACK, Math.max(vanillaMax, cfg));
    }

    public static int containerMaxStack() {
        int cfg = ModConfig.get().maxStackSize;
        return Math.min(HARD_MAX_STACK, Math.max(99, cfg));
    }

    public static String formatCompactCount(int count) {
        if (count < 1_000) return String.valueOf(count);
        if (count < 10_000) {
            int tenths = count / 100; // floor to 0.1k so displayed count never exceeds real count
            int whole = tenths / 10;
            int frac = tenths % 10;
            return frac == 0 ? (whole + "k") : (whole + "." + frac + "k");
        }
        return (count / 1_000) + "k";
    }

    public static String formatExactCount(int count) {
        return NumberFormat.getIntegerInstance(Locale.US).format(count);
    }

    private PixelStackHelper() {}
}
