package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.redplanet.RedPlanet;
import com.redplanet.rover.PressurisedRoverEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The pressurised rover: a white cabin on a low orange chassis, a glass band all round, four big
 * wheels outboard, air tanks along the sides between the wheels, and a hatch at the back. Inside: two
 * rows of seats, a dash with the steering wheel, and a bunk across the back.
 *
 * <p>Model space as vanilla's: 16 units a block, y down, the ground at y = 24, the front toward -z.
 * The driver sits on +x. The glass is kept apart from the rest so the renderer can draw it
 * translucent. Texture offsets must match {@code tools/gen_pressurised_rover.py}.
 */
public class PressurisedRoverModel extends EntityModel<PressurisedRoverEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(RedPlanet.id("pressurised_rover"), "main");

    /** Wheel radius in blocks, for turning distance into roll. */
    private static final float WHEEL_RADIUS = 8.0F / 16.0F;

    /** The seat rows, along the cabin (pixels; front is -z): for the riders' places too. */
    static final float FRONT_ROW_Z = -12.0F;
    static final float BACK_ROW_Z = 6.0F;
    /** How far out from the middle each seat is (pixels). */
    static final float SEAT_X = 9.0F;
    /** The top of the seat cushions (pixels, y down from the top; the ground is 24). */
    static final float SEAT_TOP = 9.0F;

    private static final CubeDeformation FAT = new CubeDeformation(0.05F);

    private final ModelPart body;
    private final ModelPart glass;
    private final ModelPart[] wheels;
    private final ModelPart[] lamps;

    public PressurisedRoverModel(ModelPart root) {
        this.body = root.getChild("body");
        this.glass = root.getChild("glass");
        this.wheels = new ModelPart[] {body.getChild("wheel_front_left"), body.getChild("wheel_front_right"),
                body.getChild("wheel_back_left"), body.getChild("wheel_back_right")};
        this.lamps = new ModelPart[] {body.getChild("headlight_left"), body.getChild("headlight_right"),
                body.getChild("roof_lamp_0"), body.getChild("roof_lamp_1"), body.getChild("roof_lamp_2"),
                body.getChild("roof_lamp_3")};
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition glass = root.addOrReplaceChild("glass", CubeListBuilder.create(), PartPose.ZERO);

        // The chassis: its top is the cabin floor.
        body.addOrReplaceChild("chassis", CubeListBuilder.create().texOffs(0, 69)
                .addBox(-20.0F, 14.0F, -32.0F, 40.0F, 4.0F, 64.0F), PartPose.ZERO);
        // The cabin's lower walls, front and sides; the back wall goes full height, with the hatch on it.
        body.addOrReplaceChild("wall_front", CubeListBuilder.create().texOffs(78, 283)
                .addBox(-19.0F, 2.0F, -27.0F, 38.0F, 12.0F, 1.0F), PartPose.ZERO);
        body.addOrReplaceChild("wall_back", CubeListBuilder.create().texOffs(0, 265)
                .addBox(-19.0F, -12.0F, 27.0F, 38.0F, 26.0F, 1.0F), PartPose.ZERO);
        body.addOrReplaceChild("hatch", CubeListBuilder.create().texOffs(200, 165)
                .addBox(-6.0F, -10.0F, 28.0F, 12.0F, 22.0F, 1.0F), PartPose.ZERO);
        body.addOrReplaceChild("roof", CubeListBuilder.create().texOffs(0, 204)
                .addBox(-21.0F, -15.0F, -29.0F, 42.0F, 3.0F, 58.0F), PartPose.ZERO);
        // The glass: a windscreen and a band down each side.
        glass.addOrReplaceChild("windshield", CubeListBuilder.create().texOffs(170, 265)
                .addBox(-19.0F, -12.0F, -27.0F, 38.0F, 14.0F, 1.0F), PartPose.ZERO);

        for (int side : new int[] {-1, 1}) {
            String name = side < 0 ? "right" : "left";
            float wallX = side < 0 ? -20.0F : 19.0F;
            body.addOrReplaceChild("wall_" + name, CubeListBuilder.create().texOffs(0, 137)
                    .addBox(wallX, 2.0F, -27.0F, 1.0F, 12.0F, 55.0F), PartPose.ZERO);
            glass.addOrReplaceChild("window_" + name, CubeListBuilder.create().texOffs(0, 0)
                    .addBox(wallX, -12.0F, -27.0F, 1.0F, 14.0F, 55.0F), PartPose.ZERO);
            // Window posts: the corners and the middle.
            for (int i = 0; i < 3; i++) {
                float z = new float[] {-27.0F, 0.0F, 26.0F}[i];
                body.addOrReplaceChild("post_" + name + "_" + i, CubeListBuilder.create().texOffs(224, 207)
                        .addBox(wallX - 0.5F, -12.0F, z, 2.0F, 14.0F, 2.0F, FAT), PartPose.ZERO);
            }

            // Wheels outboard of the chassis, with fenders over them.
            body.addOrReplaceChild("wheel_front_" + name, CubeListBuilder.create().texOffs(208, 0)
                    .addBox(-3.0F, -8.0F, -8.0F, 6.0F, 16.0F, 16.0F), PartPose.offset(23.0F * side, 16.0F, -21.0F));
            body.addOrReplaceChild("wheel_back_" + name, CubeListBuilder.create().texOffs(208, 0)
                    .addBox(-3.0F, -8.0F, -8.0F, 6.0F, 16.0F, 16.0F), PartPose.offset(23.0F * side, 16.0F, 21.0F));
            for (String end : new String[] {"front", "back"}) {
                body.addOrReplaceChild("fender_" + end + "_" + name, CubeListBuilder.create().texOffs(200, 188)
                        .addBox(-4.0F, -0.5F, -9.0F, 8.0F, 1.0F, 18.0F),
                        PartPose.offset(23.0F * side, 7.5F, end.equals("front") ? -21.0F : 21.0F));
            }
            // An air tank along each side, between the wheels.
            body.addOrReplaceChild("tank_" + name, CubeListBuilder.create().texOffs(200, 137)
                    .addBox(-1.5F, -2.0F, -12.0F, 3.0F, 4.0F, 24.0F), PartPose.offset(21.5F * side, 11.0F, 0.0F));

            // Two rows of seats.
            for (String row : new String[] {"front", "back"}) {
                float z = row.equals("front") ? FRONT_ROW_Z : BACK_ROW_Z;
                body.addOrReplaceChild("seat_" + row + "_" + name, CubeListBuilder.create().texOffs(170, 280)
                        .addBox(-5.0F, 0.0F, -5.0F, 10.0F, 5.0F, 10.0F), PartPose.offset(SEAT_X * side, SEAT_TOP, z));
                body.addOrReplaceChild("seat_back_" + row + "_" + name, CubeListBuilder.create().texOffs(200, 207)
                        .addBox(-5.0F, -14.0F, 0.0F, 10.0F, 14.0F, 2.0F),
                        PartPose.offsetAndRotation(SEAT_X * side, SEAT_TOP, z + 5.0F, -0.12F, 0.0F, 0.0F));
            }

            body.addOrReplaceChild("headlight_" + name, CubeListBuilder.create().texOffs(238, 294)
                    .addBox(-2.0F, -1.0F, -0.5F, 4.0F, 2.0F, 1.0F), PartPose.offset(12.0F * side, 15.5F, -34.5F));
        }

        // Inside: the dash and steering wheel ahead of the driver, the bunk across the back.
        body.addOrReplaceChild("dash", CubeListBuilder.create().texOffs(156, 295)
                .addBox(-18.0F, 2.0F, -26.0F, 36.0F, 6.0F, 5.0F), PartPose.ZERO);
        body.addOrReplaceChild("steering_wheel", CubeListBuilder.create().texOffs(238, 280)
                .addBox(-3.0F, -3.0F, -0.5F, 6.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(SEAT_X, 3.0F, -20.0F, -0.5F, 0.0F, 0.0F));
        body.addOrReplaceChild("bunk", CubeListBuilder.create().texOffs(78, 265)
                .addBox(-18.0F, 6.0F, 16.0F, 36.0F, 8.0F, 10.0F), PartPose.ZERO);

        // Outside: the bumper with the headlights, the light bar on the roof, the dish at the back.
        body.addOrReplaceChild("bumper", CubeListBuilder.create().texOffs(0, 292)
                .addBox(-18.0F, 14.0F, -34.0F, 36.0F, 3.0F, 2.0F), PartPose.ZERO);
        body.addOrReplaceChild("light_bar", CubeListBuilder.create().texOffs(76, 296)
                .addBox(-8.0F, -17.0F, -27.0F, 16.0F, 2.0F, 2.0F), PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            body.addOrReplaceChild("roof_lamp_" + i, CubeListBuilder.create().texOffs(248, 294)
                    .addBox(-1.5F, -1.0F, -0.5F, 3.0F, 2.0F, 1.0F), PartPose.offset(-6.0F + 4.0F * i, -16.0F, -27.5F));
        }
        body.addOrReplaceChild("mast", CubeListBuilder.create().texOffs(252, 165)
                .addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offset(-12.0F, -15.0F, 20.0F));
        body.addOrReplaceChild("dish", CubeListBuilder.create().texOffs(238, 287)
                .addBox(-3.0F, -3.0F, -0.5F, 6.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(-12.0F, -22.0F, 20.0F, 0.6F, 0.4F, 0.0F));
        return LayerDefinition.create(mesh, 256, 320);
    }

    /** Hides the lamps from the main pass, so {@link #renderLamps} can draw them lit instead. */
    public void setLampsVisible(boolean visible) {
        for (ModelPart lamp : lamps) {
            lamp.visible = visible;
        }
    }

    /** Just the lamps, with whatever light and colour the caller gives (full bright, when lit). */
    public void renderLamps(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        poseStack.pushPose();
        body.translateAndRotate(poseStack);
        for (ModelPart lamp : lamps) {
            lamp.visible = true;
            lamp.render(poseStack, buffer, packedLight, packedOverlay, color);
        }
        poseStack.popPose();
    }

    /** The glass, for the translucent pass. */
    public void renderGlass(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay) {
        glass.render(poseStack, buffer, packedLight, packedOverlay, -1);
    }

    /** Only the wheels move: {@code distance} is how far the rover has rolled, in blocks. */
    public void setWheelSpin(float distance) {
        for (ModelPart wheel : wheels) {
            wheel.xRot = distance / WHEEL_RADIUS;
        }
    }

    @Override
    public void setupAnim(PressurisedRoverEntity rover, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
    }

    /** The body, without the glass. */
    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        body.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
