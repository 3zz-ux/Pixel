package com.backpackmod.client;

import com.backpackmod.BackpackMod;
import com.backpackmod.BackpackTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/**
 * Draws the upgraded per-tier 3D adventurer backpack on the player's back
 * with subtle live stride bounce & pendulum tilt via Blaze3D SubmitNodeCollector.
 */
public class BackpackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier[] TEXTURES = new Identifier[BackpackTier.values().length];
    static {
        for (BackpackTier t : BackpackTier.values()) {
            TEXTURES[t.ordinal()] = BackpackMod.id("textures/entity/backpack_" + t.id + ".png");
        }
    }

    private final BackpackModel model;

    public BackpackLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, BackpackModel model) {
        super(parent);
        this.model = model;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        int tier = ((BackpackStateAccess) state).backpackmod$getTier();
        if (tier < 0 || state.isInvisible) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose); // follows sneaking / body rotation

        // Subtle live walking/sprinting bounce & sway (skippable via Pixel Performance settings)
        if (PixelClientPerfConfig.get().backpackPhysicsAnimation) {
            float bobY = PixelToolAnimation.computeBackpackBobY(state.walkAnimationPos, state.walkAnimationSpeed);
            float tiltZ = PixelToolAnimation.computeBackpackTiltDeg(state.walkAnimationPos, state.walkAnimationSpeed);
            float pitchX = PixelToolAnimation.computeBackpackPitchDeg(state.walkAnimationSpeed);
            pose.translate(0.0f, -bobY, 0.0f);
            pose.mulPose(Axis.XP.rotationDegrees(pitchX));
            pose.mulPose(Axis.ZP.rotationDegrees(tiltZ));
        }

        collector.submitModel(model, Unit.INSTANCE, pose, model.renderType(TEXTURES[tier]), light,
                OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        pose.popPose();
    }
}
