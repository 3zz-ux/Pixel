package com.backpackmod.client;

import com.backpackmod.ExcavatorItem;
import com.backpackmod.HammerItem;
import com.backpackmod.PixelFlattenerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Pure animation math for:
 * 1. Dynamic 3D wearable backpack bounce & gentle pendulum sway while walking/sprinting.
 * 2. Weighty custom first-person swing animations for Pixel tools (Hammers, Excavators, Area Flattener).
 */
public final class PixelToolAnimation {
    public enum ToolAnimKind {
        NONE,
        HAMMER,
        EXCAVATOR,
        FLATTENER
    }

    /** First-person PoseStack offsets (in blocks) and rotations (in degrees). */
    public record SwingPose(
            float translateX,
            float translateY,
            float translateZ,
            float rotXDeg,
            float rotYDeg,
            float rotZDeg
    ) {
        public static final SwingPose ZERO = new SwingPose(0f, 0f, 0f, 0f, 0f, 0f);
    }

    public static ToolAnimKind classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return ToolAnimKind.NONE;
        Item item = stack.getItem();
        if (item instanceof HammerItem) return ToolAnimKind.HAMMER;
        if (item instanceof ExcavatorItem) return ToolAnimKind.EXCAVATOR;
        if (item instanceof PixelFlattenerItem) return ToolAnimKind.FLATTENER;
        return ToolAnimKind.NONE;
    }

    /** Computes extra first-person swing pose for Pixel tools; returns ZERO at idle (attackAnim <= 0 or >= 1). */
    public static SwingPose computeSwingPose(ToolAnimKind kind, float attackAnim, boolean rightHand) {
        if (kind == ToolAnimKind.NONE || attackAnim <= 0.001f || attackAnim >= 0.999f) {
            return SwingPose.ZERO;
        }
        float t = Math.max(0f, Math.min(1f, attackAnim));
        float side = rightHand ? 1.0f : -1.0f;

        return switch (kind) {
            case HAMMER -> computeHammerSwing(t, side);
            case EXCAVATOR -> computeExcavatorSwing(t, side);
            case FLATTENER -> computeFlattenerSwing(t, side);
            default -> SwingPose.ZERO;
        };
    }

    /**
     * Heavy overhead wind-up -> decisive downward slam -> crisp elastic settle.
     */
    private static SwingPose computeHammerSwing(float t, float side) {
        if (t < 0.25f) {
            // Brief weighty wind-up: lift back & slightly up
            float k = (float) Math.sin((t / 0.25f) * (Math.PI / 2.0));
            return new SwingPose(
                    0.02f * side * k,
                    0.07f * k,
                    0.04f * k,
                    20.0f * k,
                    -6.0f * side * k,
                    -10.0f * side * k
            );
        } else if (t < 0.62f) {
            // Heavy diagonal smash forward & down
            float u = (t - 0.25f) / 0.37f;
            float smash = (float) Math.sin(u * Math.PI);
            float ease = 1.0f - (1.0f - u) * (1.0f - u);
            float pitch = 20.0f * (1.0f - ease) - 52.0f * smash;
            return new SwingPose(
                    -0.06f * side * smash,
                    -0.09f * smash,
                    -0.13f * smash,
                    pitch,
                    12.0f * side * smash,
                    18.0f * side * smash
            );
        } else {
            // Smooth recoil settle back to neutral
            float u = (t - 0.62f) / 0.38f;
            float rem = (1.0f - u) * (1.0f - u);
            return new SwingPose(
                    -0.02f * side * rem,
                    -0.03f * rem,
                    -0.04f * rem,
                    -14.0f * rem,
                    4.0f * side * rem,
                    6.0f * side * rem
            );
        }
    }

    /**
     * Crisp diagonal earth-scooping arc for Pixel Excavators.
     */
    private static SwingPose computeExcavatorSwing(float t, float side) {
        float arc = (float) Math.sin(t * Math.PI);
        float scoop = (float) Math.sin(Math.sqrt(t) * Math.PI);
        return new SwingPose(
                -0.07f * side * scoop,
                -0.06f * arc + 0.04f * (float) Math.sin(t * Math.PI * 2.0),
                -0.10f * arc,
                -34.0f * scoop,
                22.0f * side * arc,
                -20.0f * side * arc
        );
    }

    /**
     * Smooth horizontal leveling sweep for the Pixel Area Flattener.
     */
    private static SwingPose computeFlattenerSwing(float t, float side) {
        float sweep = (float) Math.sin(t * Math.PI);
        return new SwingPose(
                -0.11f * side * sweep,
                -0.02f * sweep,
                -0.08f * sweep,
                -10.0f * sweep,
                42.0f * side * sweep,
                -16.0f * side * sweep
        );
    }

    // === Dynamic 3D Wearable Backpack Motion Helpers ===

    /** Subtle vertical bounce (in blocks) synced to player stride. */
    public static float computeBackpackBobY(float walkPos, float walkSpeed) {
        float clamped = Math.max(0f, Math.min(1.2f, walkSpeed));
        return (float) (Math.abs(Math.sin(walkPos * 0.6662f)) * 0.024f * clamped);
    }

    /** Subtle side-to-side roll tilt (in degrees) while walking/sprinting. */
    public static float computeBackpackTiltDeg(float walkPos, float walkSpeed) {
        float clamped = Math.max(0f, Math.min(1.2f, walkSpeed));
        return (float) (Math.sin(walkPos * 0.6662f) * 2.6f * clamped);
    }

    /** Subtle forward-back pitch inertia (in degrees) when sprinting/moving fast. */
    public static float computeBackpackPitchDeg(float walkSpeed) {
        float clamped = Math.max(0f, Math.min(1.2f, walkSpeed));
        return clamped * 4.5f;
    }

    private PixelToolAnimation() {}
}
