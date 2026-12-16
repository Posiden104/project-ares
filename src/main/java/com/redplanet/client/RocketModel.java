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
 * The rockets. Tiers 1 and 2: a body with a stepped nose and a spike on top, four fins at the base, and an
 * engine bell under it, five blocks tall. Tier 3, the ship, has its own layer ({@link #createShipLayer}): eight
 * blocks tall and over two wide, on a black heat shield, with a ring of radiators round its nuclear engine.
 *
 * <p>Model space as vanilla's: 16 units a block, y down, the ground at y = 24, the window toward -z. The
 * texture offsets must match {@code tools/gen_rocket.py}, which paints each box.
 */
public class RocketModel extends EntityModel<RocketEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(RedPlanet.id("rocket"), "main");
    public static final ModelLayerLocation SHIP_LAYER = new ModelLayerLocation(RedPlanet.id("rocket_ship"), "main");

    private final ModelPart root;
    private final ModelPart flame;
    /** The fire round the ship's heat shield; only the ship has one. */
    private final @org.jetbrains.annotations.Nullable ModelPart plasma;

    public RocketModel(ModelPart root) {
        this.root = root;
        this.flame = root.getChild("flame");
        this.plasma = root.hasChild("plasma") ? root.getChild("plasma") : null;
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

    /** The tier 3 ship. Its boxes are painted by {@code ship()} in {@code tools/gen_rocket.py}. */
    public static LayerDefinition createShipLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-16, -58, -16, 32, 64, 32), PartPose.ZERO);
        root.addOrReplaceChild("nose_1", CubeListBuilder.create().texOffs(128, 0).addBox(-13, -70, -13, 26, 12, 26), PartPose.ZERO);
        root.addOrReplaceChild("nose_2", CubeListBuilder.create().texOffs(128, 40).addBox(-9, -82, -9, 18, 12, 18), PartPose.ZERO);
        root.addOrReplaceChild("nose_3", CubeListBuilder.create().texOffs(128, 72).addBox(-5, -92, -5, 10, 10, 10), PartPose.ZERO);
        root.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(168, 72).addBox(-1, -104, -1, 2, 12, 2), PartPose.ZERO);
        root.addOrReplaceChild("shield", CubeListBuilder.create().texOffs(0, 98).addBox(-18, 6, -18, 36, 4, 36), PartPose.ZERO);
        root.addOrReplaceChild("reactor", CubeListBuilder.create().texOffs(0, 140).addBox(-8, 10, -8, 16, 8, 16), PartPose.ZERO);
        root.addOrReplaceChild("nozzle", CubeListBuilder.create().texOffs(64, 140).addBox(-11, 18, -11, 22, 6, 22), PartPose.ZERO);
        root.addOrReplaceChild("fin_north", CubeListBuilder.create().texOffs(160, 100).addBox(-1.5F, -16, -32, 3, 40, 16), PartPose.ZERO);
        root.addOrReplaceChild("fin_south", CubeListBuilder.create().texOffs(160, 100).addBox(-1.5F, -16, 16, 3, 40, 16), PartPose.ZERO);
        root.addOrReplaceChild("fin_east", CubeListBuilder.create().texOffs(200, 100).addBox(16, -16, -1.5F, 16, 40, 3), PartPose.ZERO);
        root.addOrReplaceChild("fin_west", CubeListBuilder.create().texOffs(200, 100).addBox(-32, -16, -1.5F, 16, 40, 3), PartPose.ZERO);
        root.addOrReplaceChild("flame", CubeListBuilder.create().texOffs(0, 176).addBox(-8, 24, -8, 16, 40, 16), PartPose.ZERO);
        // The glow of re-entry: closed underneath, fading out up the hull.
        root.addOrReplaceChild("plasma", CubeListBuilder.create().texOffs(64, 176).addBox(-19, -8, -19, 38, 33, 38), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    /** The plume and the re-entry glow: hidden from the lit pass, drawn on their own. */
    public void hideGlows() {
        flame.visible = false;
        if (plasma != null) {
            plasma.visible = false;
        }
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

    /** The re-entry glow, at {@code strength} from 0 to 1. */
    public void renderPlasma(PoseStack poseStack, VertexConsumer buffer, float strength) {
        if (plasma == null) {
            return;
        }
        plasma.visible = true;
        plasma.render(poseStack, buffer, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                net.minecraft.util.FastColor.ARGB32.color(Math.round(255 * strength), 255, 255, 255));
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
