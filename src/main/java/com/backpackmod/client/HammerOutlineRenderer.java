package com.backpackmod.client;

import com.backpackmod.BreakActions;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Renders color-coded block outlines for Hammer AOE (white), Vein Miner (aqua), and Tree Capitator (green).
 */
public final class HammerOutlineRenderer {
    private record OutlineBlock(BlockPos pos, VoxelShape shape) {}
    private record OutlinePayload(int colorArgb, List<OutlineBlock> blocks) {}

    private static final RenderStateDataKey<OutlinePayload> HAMMER_OUTLINE_KEY =
            RenderStateDataKey.create(() -> "backpackmod:hammer_outline");

    private static final int COLOR_HAMMER_ARGB = 0xFFFFFFFF;
    private static final int COLOR_VEIN_ARGB = 0xFF55FFFF;
    private static final int COLOR_TREE_ARGB = 0xFF55FF55;

    public static void register() {
        LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hitResult) -> {
            BlockOutlineRenderState outlineState = context.levelState().blockOutlineRenderState;
            if (outlineState == null) return;
            if (!(hitResult instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) return;

            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            ItemStack tool = player.getMainHandItem();
            if (tool.isEmpty()) return;

            ClientLevel level = context.level();

            // Live Pixel Area Flattener selection box preview
            if (tool.getItem() instanceof com.backpackmod.PixelFlattenerItem) {
                BlockPos pos1 = tool.get(com.backpackmod.ModRegistry.FLATTENER_POS);
                BlockPos target = blockHit.getBlockPos();
                if (pos1 != null) {
                    var box = com.backpackmod.PixelFlattenerItem.computeBox(pos1, target, level.getMaxY() - 1);
                    int dx = box.maxX() - box.minX() + 1;
                    int dy = box.maxY() - box.minY() + 1;
                    int dz = box.maxZ() - box.minZ() + 1;
                    VoxelShape regionShape = net.minecraft.world.phys.shapes.Shapes.box(0, 0, 0, dx, dy, dz);
                    BlockPos minCorner = new BlockPos(box.minX(), box.minY(), box.minZ());
                    outlineState.setData(HAMMER_OUTLINE_KEY, new OutlinePayload(
                            0xFFFFD54F, List.of(new OutlineBlock(minCorner, regionShape))));
                } else {
                    VoxelShape single = net.minecraft.world.phys.shapes.Shapes.block();
                    outlineState.setData(HAMMER_OUTLINE_KEY, new OutlinePayload(
                            0xFF55FFFF, List.of(new OutlineBlock(target.immutable(), single))));
                }
                return;
            }

            BreakActions.PreviewResult preview = BreakActions.previewTargets(
                    level, player, blockHit.getBlockPos(), blockHit.getDirection(), tool);
            if (preview.mode() == BreakActions.PreviewMode.NONE || preview.targets().isEmpty()) return;

            CollisionContext collisionContext = CollisionContext.of(context.camera().entity());
            List<OutlineBlock> entries = new ArrayList<>(preview.targets().size());
            for (BlockPos targetPos : preview.targets()) {
                VoxelShape shape = level.getBlockState(targetPos).getShape(level, targetPos, collisionContext);
                if (!shape.isEmpty()) {
                    entries.add(new OutlineBlock(targetPos.immutable(), shape));
                }
            }
            if (!entries.isEmpty()) {
                int color = switch (preview.mode()) {
                    case VEIN_MINER -> COLOR_VEIN_ARGB;
                    case TREE_CAPITATOR -> COLOR_TREE_ARGB;
                    default -> COLOR_HAMMER_ARGB;
                };
                outlineState.setData(HAMMER_OUTLINE_KEY, new OutlinePayload(color, List.copyOf(entries)));
            }
        });

        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) -> {
            if (outlineRenderState == null) return true;
            OutlinePayload payload = outlineRenderState.getData(HAMMER_OUTLINE_KEY);
            if (payload == null || payload.blocks().isEmpty()) return true;

            PoseStack poseStack = context.poseStack();
            SubmitNodeCollector collector = context.submitNodeCollector();
            Vec3 camPos = context.levelState().cameraRenderState.pos;
            float lineWidth = Math.max(2.5F,
                    context.gameRenderer().gameRenderState().windowRenderState.appropriateLineWidth);
            RenderType renderType = RenderTypes.lines();
            boolean isTranslucent = outlineRenderState.isTranslucent();

            for (OutlineBlock block : payload.blocks()) {
                poseStack.pushPose();
                poseStack.translate(
                        block.pos().getX() - camPos.x,
                        block.pos().getY() - camPos.y,
                        block.pos().getZ() - camPos.z
                );
                collector.submitShapeOutline(poseStack, block.shape(), renderType, payload.colorArgb(), lineWidth, isTranslucent);
                poseStack.popPose();
            }
            return false;
        });
    }

    private HammerOutlineRenderer() {}
}
