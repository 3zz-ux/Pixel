package com.backpackmod.mixin;

import com.backpackmod.client.PixelToolAnimation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds punchy, weighty custom first-person swing animations for Pixel mod tools
 * (Hammers: overhead slam, Excavators: earth-scoop sweep, Area Flattener: horizontal laser sweep).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(
            method = "submitArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
            )
    )
    private void backpackmod$animatePixelTools(
            AbstractClientPlayer player,
            float partialTick,
            float xRot,
            InteractionHand hand,
            float attackAnim,
            ItemStack item,
            float equipProgress,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!com.backpackmod.client.PixelClientPerfConfig.get().toolSwingAnimations) return;
        if (attackAnim <= 0.001f || attackAnim >= 0.999f) return;
        PixelToolAnimation.ToolAnimKind kind = PixelToolAnimation.classify(item);
        if (kind == PixelToolAnimation.ToolAnimKind.NONE) return;

        HumanoidArm arm = (hand == InteractionHand.MAIN_HAND)
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        boolean isRight = (arm == HumanoidArm.RIGHT);

        PixelToolAnimation.SwingPose sp = PixelToolAnimation.computeSwingPose(kind, attackAnim, isRight);
        poseStack.translate(sp.translateX(), sp.translateY(), sp.translateZ());
        if (sp.rotYDeg() != 0f) poseStack.mulPose(Axis.YP.rotationDegrees(sp.rotYDeg()));
        if (sp.rotXDeg() != 0f) poseStack.mulPose(Axis.XP.rotationDegrees(sp.rotXDeg()));
        if (sp.rotZDeg() != 0f) poseStack.mulPose(Axis.ZP.rotationDegrees(sp.rotZDeg()));
    }
}
