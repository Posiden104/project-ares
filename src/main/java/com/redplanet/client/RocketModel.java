package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.redplanet.RedPlanet;
import com.redplanet.rocket.RocketEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The tier 1 rocket: a white body with a stepped nose and a spike on top, four fins at the base, and an
 * engine bell under it. Five blocks tall.
 *
 * <p>Model space as vanilla's: 16 units a block, y down, the ground at y = 24, the window toward -z. The
 * texture offsets must match {@code tools/gen_rocket.py}, which paints each box.
 */
public class RocketModel extends EntityModel<RocketEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(RedPlanet.id("rocket"), "main");

    private final ModelPart root;
    private final ModelPart flame;

    public RocketModel(ModelPart root) {
        this.root = root;
        this.flame = root.getChild("flame");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-10, -30, -10, 20, 48, 20), PartPose.ZERO);
        root.addOrReplaceChild("nose_1", CubeListBuilder.create().texOffs(0, 68).addBox(-8, -38, -8, 16, 8, 16), PartPose.ZERO);
        root.addOrReplaceChild("nose_2", CubeListBuilder.create().texOffs(64, 68).addBox(-6, -45, -6, 12, 7, 12), PartPose.ZERO);
        root.addOrReplaceChild("nose_3", CubeListBuilder.create().texOffs(0, 92).addBox(-4, -51, -4, 8, 6, 8), PartPose.ZERO);
        root.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(32, 92).addBox(-1, -56, -1, 2, 5, 2), PartPose.ZERO);
        root.addOrReplaceChild("bell", CubeListBuilder.create().texOffs(40, 92).addBox(-5, 18, -5, 10, 4, 10), PartPose.ZERO);
        root.addOrReplaceChild("nozzle", CubeListBuilder.create().texOffs(0, 106).addBox(-7, 22, -7, 14, 2, 14), PartPose.ZERO);
        root.addOrReplaceChild("fin_north", CubeListBuilder.create().texOffs(80, 0).addBox(-1, -2, -20, 2, 24, 10), PartPose.ZERO);
        root.addOrReplaceChild("fin_south", CubeListBuilder.create().texOffs(80, 0).addBox(-1, -2, 10, 2, 24, 10), PartPose.ZERO);
        root.addOrReplaceChild("fin_east", CubeListBuilder.create().texOffs(104, 0).addBox(10, -2, -1, 10, 24, 2), PartPose.ZERO);
        root.addOrReplaceChild("fin_west", CubeListBuilder.create().texOffs(104, 0).addBox(-20, -2, -1, 10, 24, 2), PartPose.ZERO);
        // The exhaust plume, drawn full bright under the nozzle while the engine burns.
        root.addOrReplaceChild("flame", CubeListBuilder.create().texOffs(80, 34).addBox(-5, 24, -5, 10, 22, 10), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** The plume: hidden from the lit pass, drawn on its own when the engine is on. */
    public void setFlameVisible(boolean visible) {
        flame.visible = visible;
    }

    public void renderFlame(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float stretch) {
        flame.visible = true;
        poseStack.pushPose();
        poseStack.translate(0.0F, 1.5F, 0.0F);
        poseStack.scale(1.0F, stretch, 1.0F);
        poseStack.translate(0.0F, -1.5F, 0.0F);
        flame.render(poseStack, buffer, packedLight, packedOverlay, 0xFFFFFFFF);
        poseStack.popPose();
    }

    @Override
    public void setupAnim(RocketEntity rocket, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
            float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
