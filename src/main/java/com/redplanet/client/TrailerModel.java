package com.redplanet.client;

import com.redplanet.RedPlanet;
import com.redplanet.rover.TrailerEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The cargo trailer: an open tub on one axle, two wheels under fenders, a tow bar out front ending in a
 * hitch eye. Model space as vanilla's: 16 units a block, y down, the ground at y = 24, the front (the
 * tow bar) toward -z. The texture offsets match {@code tools/gen_rover_extras.py}.
 */
public class TrailerModel extends EntityModel<TrailerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(RedPlanet.id("trailer"), "main");
    private static final float WHEEL_RADIUS = 6.0F / 16.0F;

    private final ModelPart root;
    private final ModelPart[] wheels;

    public TrailerModel(ModelPart root) {
        this.root = root;
        this.wheels = new ModelPart[] {root.getChild("wheel_left"), root.getChild("wheel_right")};
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("bed", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-12.0F, 12.0F, -14.0F, 24.0F, 4.0F, 28.0F), PartPose.ZERO);
        root.addOrReplaceChild("side_left", CubeListBuilder.create().texOffs(0, 32)
                .addBox(10.0F, 6.0F, -14.0F, 2.0F, 6.0F, 28.0F), PartPose.ZERO);
        root.addOrReplaceChild("side_right", CubeListBuilder.create().texOffs(0, 32)
                .addBox(-12.0F, 6.0F, -14.0F, 2.0F, 6.0F, 28.0F), PartPose.ZERO);
        root.addOrReplaceChild("wall_front", CubeListBuilder.create().texOffs(60, 32)
                .addBox(-10.0F, 6.0F, -14.0F, 20.0F, 6.0F, 2.0F), PartPose.ZERO);
        root.addOrReplaceChild("wall_back", CubeListBuilder.create().texOffs(60, 32)
                .addBox(-10.0F, 6.0F, 12.0F, 20.0F, 6.0F, 2.0F), PartPose.ZERO);
        root.addOrReplaceChild("tow_bar", CubeListBuilder.create().texOffs(104, 0)
                .addBox(-1.0F, 13.0F, -36.0F, 2.0F, 2.0F, 22.0F), PartPose.ZERO);
        root.addOrReplaceChild("hitch", CubeListBuilder.create().texOffs(60, 42)
                .addBox(-1.5F, 12.5F, -37.5F, 3.0F, 3.0F, 3.0F), PartPose.ZERO);
        root.addOrReplaceChild("tail_bar", CubeListBuilder.create().texOffs(0, 66)
                .addBox(-12.0F, 14.0F, 14.0F, 24.0F, 1.0F, 2.0F), PartPose.ZERO);
        for (int side : new int[] {-1, 1}) {
            String name = side > 0 ? "left" : "right";
            root.addOrReplaceChild("wheel_" + name, CubeListBuilder.create().texOffs(112, 32)
                    .addBox(-2.0F, -6.0F, -6.0F, 4.0F, 12.0F, 12.0F), PartPose.offset(14.0F * side, 18.0F, 2.0F));
            root.addOrReplaceChild("fender_" + name, CubeListBuilder.create().texOffs(112, 56)
                    .addBox(-3.0F, -1.0F, -7.0F, 6.0F, 2.0F, 14.0F), PartPose.offset(14.0F * side, 11.0F, 2.0F));
        }
        return LayerDefinition.create(mesh, 160, 80);
    }

    /** Only the wheels move: {@code distance} is how far it has rolled, in blocks. */
    public void setWheelSpin(float distance) {
        for (ModelPart wheel : wheels) {
            wheel.xRot = distance / WHEEL_RADIUS;
        }
    }

    @Override
    public void setupAnim(TrailerEntity trailer, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack poseStack, com.mojang.blaze3d.vertex.VertexConsumer buffer,
            int packedLight, int packedOverlay, int color) {
        root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
