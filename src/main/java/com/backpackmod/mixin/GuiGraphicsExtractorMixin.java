package com.backpackmod.mixin;

import com.backpackmod.PixelStackHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Compact crisp rendering for large item stacks (>= 100 up to 64,000) so counts like 723, 1.2k, and 64k
 * fit neatly inside the bottom-right corner of inventory slots without overlapping neighboring items.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
    @Shadow @Final private Matrix3x2fStack pose;

    @Shadow
    public abstract void text(Font font, String text, int x, int y, int color, boolean shadow);

    @Inject(method = "itemCount", at = @At("HEAD"), cancellable = true)
    private void backpackmod$renderCompactStackCount(Font font, ItemStack stack, int x, int y, String countOverride, CallbackInfo ci) {
        if (countOverride != null) return;
        int count = stack.getCount();
        if (count < 100) return;

        String label = PixelStackHelper.formatCompactCount(count);
        int textW = font.width(label);
        float scale = (textW > 18) ? 0.65f : 0.74f;

        this.pose.pushMatrix();
        this.pose.translate(x + 17.0f, y + 16.5f);
        this.pose.scale(scale, scale);
        this.text(font, label, -textW, -8, 0xFFFFFFFF, true);
        this.pose.popMatrix();
        ci.cancel();
    }
}
