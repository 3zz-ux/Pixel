package com.backpackmod.client;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Unit;

/**
 * Overhauled high-detail 3D wearable Adventurer Backpack model (64x64 zero-overlap UV atlas):
 * - Contoured main body with overhanging rain-hood & beveled crown ridge
 * - Reinforced bottom skid plate + top stitched carry handle
 * - Padded shoulder harness straps wrapping over the shoulders with a front chest sternum buckle
 * - Deep 3D front zippered cargo pocket with overhanging flap, twin compression straps,
 *   metallic pocket clasp & raised tier crest gem emblem
 * - Left canteen holster (with peeking cap) & right side utility pouch
 * - Bottom rolled adventurer sleeping bag / bedroll cinched with twin straps
 */
public class BackpackModel extends Model<Unit> {
    public BackpackModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Pack body anchored cleanly on the back (offset Z = 2.45 sits nicely over chestplates without clipping)
        root.addOrReplaceChild("bag", CubeListBuilder.create()
                        // 1. Main sculpted rucksack core (8 x 10 x 5)
                        .texOffs(0, 0).addBox(-4.0f, 0.4f, 0.0f, 8.0f, 9.6f, 4.6f)
                        // 2. Overhanging top protective dome rain-hood (9 x 2 x 5)
                        .texOffs(0, 15).addBox(-4.35f, -0.8f, -0.2f, 8.7f, 2.0f, 5.0f)
                        // 3. Rounded crown ridge atop the hood (7 x 1 x 4)
                        .texOffs(0, 22).addBox(-3.4f, -1.55f, 0.4f, 6.8f, 0.85f, 3.8f)
                        // 4. Chunky stitched top grab handle (3 x 1 x 1)
                        .texOffs(44, 18).addBox(-1.5f, -2.5f, 1.8f, 3.0f, 1.0f, 0.9f)
                        // 5. Reinforced bottom skid trim plate (8 x 1 x 4)
                        .texOffs(0, 40).addBox(-3.9f, 9.5f, 0.2f, 7.8f, 0.9f, 4.2f)
                        // 6. Deep 3D front cargo pocket (6 x 5 x 2)
                        .texOffs(28, 0).addBox(-3.0f, 4.4f, 4.55f, 6.0f, 5.0f, 1.75f)
                        // 7. Beveled front pocket overhanging lip (7 x 1 x 2)
                        .texOffs(28, 7).addBox(-3.2f, 4.0f, 4.5f, 6.4f, 0.7f, 1.95f)
                        // 8. Twin vertical front compression straps (1 x 4 x 1)
                        .texOffs(28, 28).addBox(-2.65f, 1.15f, 4.45f, 1.0f, 3.4f, 0.55f)
                        .texOffs(28, 28).addBox(1.65f, 1.15f, 4.45f, 1.0f, 3.4f, 0.55f)
                        // 9. Center raised tier emblem / crest badge (3 x 2 x 1)
                        .texOffs(32, 28).addBox(-1.35f, 1.8f, 4.55f, 2.7f, 1.9f, 0.5f)
                        // 10. Front pocket metallic latch / clasp (2 x 2 x 1)
                        .texOffs(40, 28).addBox(-0.9f, 5.3f, 6.1f, 1.8f, 1.4f, 0.45f)
                        // 11. Left side canteen / bottle holster (1 x 5 x 3) + peeking cap (1 x 1 x 1)
                        .texOffs(28, 16).addBox(-5.15f, 4.2f, 0.8f, 1.2f, 4.9f, 2.9f)
                        .texOffs(44, 16).addBox(-4.95f, 3.2f, 1.7f, 0.95f, 1.05f, 1.1f)
                        // 12. Right side utility pouch (1 x 5 x 3)
                        .texOffs(36, 16).addBox(3.95f, 4.2f, 0.8f, 1.2f, 4.9f, 2.9f)
                        // 13. Rolled sleeping bag / adventurer bedroll underneath (9 x 3 x 3)
                        .texOffs(28, 10).addBox(-4.5f, 10.1f, 0.65f, 9.0f, 2.5f, 3.1f)
                        // 14. Twin leather cinch straps around the bedroll (1 x 3 x 4)
                        .texOffs(46, 28).addBox(-3.0f, 9.9f, 0.45f, 0.95f, 2.9f, 3.5f)
                        .texOffs(46, 28).addBox(2.05f, 9.9f, 0.45f, 0.95f, 2.9f, 3.5f),
                PartPose.offset(0.0f, 0.4f, 2.45f));

        // Padded shoulder harness straps wrapping smoothly over shoulders & across chest
        root.addOrReplaceChild("harness", CubeListBuilder.create()
                        // Left & right over-shoulder strap bridges
                        .texOffs(4, 28).addBox(-3.65f, -0.35f, -2.35f, 1.25f, 0.65f, 5.0f)
                        .texOffs(4, 28).addBox(2.40f, -0.35f, -2.35f, 1.25f, 0.65f, 5.0f)
                        // Left & right front chest harness straps
                        .texOffs(0, 28).addBox(-3.65f, 0.0f, -2.45f, 1.25f, 9.8f, 0.55f)
                        .texOffs(0, 28).addBox(2.40f, 0.0f, -2.45f, 1.25f, 9.8f, 0.55f)
                        // Horizontal chest sternum clip & buckle
                        .texOffs(16, 28).addBox(-2.45f, 3.2f, -2.55f, 4.9f, 0.95f, 0.5f),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }
}
