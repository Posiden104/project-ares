package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.redplanet.RedPlanet;
import com.redplanet.rover.RoverEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The open rover, as a dune buggy: a low tub with a sloped nose, big knobbly tyres standing out from
 * the body (bigger at the back), an exposed tube roll cage with a light bar, two bucket seats, a
 * bull bar with the headlights, the battery and air tank on the rear deck, and a whip antenna with a
 * flag.
 *
 * <p>Model space as vanilla's: 16 units a block, y down, the ground at y = 24, the front toward -z.
 * The driver sits on +x. The texture offsets must match {@code tools/gen_rover_texture.py}, which
 * paints each box.
 */
public class RoverModel extends EntityModel<RoverEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(RedPlanet.id("rover"), "main");

    /** Wheel radii in blocks, for turning distance into roll. */
    private static final float FRONT_RADIUS = 6.0F / 16.0F;
    private static final float REAR_RADIUS = 7.0F / 16.0F;

    private final ModelPart root;
    private final ModelPart[] frontWheels;
    private final ModelPart[] rearWheels;
    /** The headlights and the light bar's lamps: drawn full bright while the lights are on. */
    private final ModelPart[] lamps;

    public RoverModel(ModelPart root) {
        this.root = root;
        this.frontWheels = new ModelPart[] {root.getChild("wheel_front_left"), root.getChild("wheel_front_right")};
        this.rearWheels = new ModelPart[] {root.getChild("wheel_back_left"), root.getChild("wheel_back_right")};
        this.lamps = new ModelPart[] {root.getChild("headlight_left"), root.getChild("headlight_right"),
                root.getChild("roof_lamp_0"), root.getChild("roof_lamp_1"), root.getChild("roof_lamp_2"),
                root.getChild("roof_lamp_3")};
    }

    /** Hides the lamps from the main pass, so {@link #renderLamps} can draw them lit instead. */
    public void setLampsVisible(boolean visible) {
        for (ModelPart lamp : lamps) {
            lamp.visible = visible;
        }
    }

    /** Just the lamps, with whatever light and colour the caller gives (full bright, when lit). */
    public void renderLamps(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        for (ModelPart lamp : lamps) {
            lamp.visible = true;
            lamp.render(poseStack, buffer, packedLight, packedOverlay, color);
        }
    }

    /** Grown and shrunk boxes, so overlapping tubes never share a face (no z-fighting). */
    private static final net.minecraft.client.model.geom.builders.CubeDeformation FAT =
            new net.minecraft.client.model.geom.builders.CubeDeformation(0.04F);
    private static final net.minecraft.client.model.geom.builders.CubeDeformation THIN =
            new net.minecraft.client.model.geom.builders.CubeDeformation(-0.06F);

    /** Where the roll cage's roof starts and ends along the deck, and where the seats sit (pixels; front is -z). */
    private static final float CAGE_FRONT = -16.5F;
    /** The front of the tub, the front axle and the bull bar (pixels; front is -z). */
    private static final float FRONT = -22.0F;
    private static final float FRONT_AXLE = -16.0F;
    private static final float BULL_BAR = -32.0F;
    private static final float CAGE_BACK = 12.0F;
    static final float SEAT_Z = -6.0F;

    private static PartPose tilt(float x, float y, float z, float xRot) {
        return PartPose.offsetAndRotation(x, y, z, xRot, 0.0F, 0.0F);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Body: the tub, and the nose sloping down to the front.
        // Long behind the seats (owner's call, issues.md), two tub halves sharing one texture box; the
        // front stops just ahead of the dash (owner, 2026-12-07: the front was too long).
        root.addOrReplaceChild("tub", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-10.0F, 12.0F, FRONT, 20.0F, 6.0F, -FRONT)
                .texOffs(0, 0).addBox(-10.0F, 12.0F, 0.0F, 20.0F, 6.0F, 36.0F), PartPose.ZERO);
        root.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(182, 0)
                .addBox(-8.0F, 0.0F, -10.0F, 16.0F, 2.0F, 10.0F), tilt(0.0F, 12.0F, FRONT, 0.35F));
        // The cockpit sits mid-deck, under the middle of the roll cage (owner's call, issues.md).
        root.addOrReplaceChild("dash", CubeListBuilder.create().texOffs(116, 64)
                .addBox(-9.0F, -4.0F, 0.0F, 18.0F, 4.0F, 3.0F), PartPose.offset(0.0F, 12.0F, -17.0F));
        root.addOrReplaceChild("steering_wheel", CubeListBuilder.create().texOffs(100, 64)
                .addBox(-3.0F, -3.0F, -0.5F, 6.0F, 6.0F, 1.0F), tilt(5.0F, 5.0F, -13.0F, -0.5F));

        for (int side : new int[] {-1, 1}) {
            String name = side < 0 ? "right" : "left";
            // Knobbly tyres, outboard of the tub; the back pair bigger.
            root.addOrReplaceChild("wheel_front_" + name, CubeListBuilder.create().texOffs(150, 0)
                    .addBox(-2.0F, -6.0F, -6.0F, 4.0F, 12.0F, 12.0F), PartPose.offset(15.0F * side, 18.0F, FRONT_AXLE));
            root.addOrReplaceChild("wheel_back_" + name, CubeListBuilder.create().texOffs(112, 0)
                    .addBox(-2.5F, -7.0F, -7.0F, 5.0F, 14.0F, 14.0F), PartPose.offset(15.5F * side, 17.0F, 29.0F));

            // Fenders over the wheels, reaching in to the tub; the back ones on a side plate.
            root.addOrReplaceChild("fender_front_" + name, CubeListBuilder.create().texOffs(50, 80)
                    .addBox(-4.0F, -0.5F, -6.5F, 8.0F, 1.0F, 13.0F), PartPose.offset(14.0F * side, 11.5F, FRONT_AXLE));
            root.addOrReplaceChild("fender_back_" + name, CubeListBuilder.create().texOffs(0, 80)
                    .addBox(-4.5F, -0.5F, -7.5F, 9.0F, 1.0F, 15.0F)
                    .texOffs(100, 80).addBox(-4.5F * side - 0.5F, 0.5F, -7.5F, 1.0F, 3.0F, 15.0F),
                    PartPose.offset(14.5F * side, 9.0F, 29.0F));

            // Bucket seats, backs leaning back.
            root.addOrReplaceChild("seat_" + name, CubeListBuilder.create().texOffs(182, 12)
                    .addBox(-4.0F, 0.0F, -4.0F, 8.0F, 3.0F, 8.0F), PartPose.offset(5.0F * side, 9.0F, SEAT_Z));
            root.addOrReplaceChild("seat_back_" + name, CubeListBuilder.create().texOffs(214, 12)
                    .addBox(-4.0F, -10.0F, 0.0F, 8.0F, 10.0F, 2.0F), tilt(5.0F * side, 10.0F, SEAT_Z + 3.5F, -0.2F));

            // The roll cage, from over the front wheels to behind the seats (owner's call, issues.md):
            // A-pillars at the front, the main hoop behind the seats, a bar along each side of the roof
            // in three lengths (one texture box), and braces from the hoop down to the rear deck.
            root.addOrReplaceChild("hoop_" + name, CubeListBuilder.create().texOffs(234, 0)
                    .addBox(-1.0F, -26.0F, -1.0F, 2.0F, 26.0F, 2.0F), PartPose.offset(10.0F * side, 13.0F, CAGE_BACK));
            root.addOrReplaceChild("pillar_" + name, CubeListBuilder.create().texOffs(242, 0)
                    .addBox(-1.0F, -25.0F, -1.0F, 2.0F, 25.0F, 2.0F), tilt(10.0F * side, 13.0F, CAGE_FRONT - 3.5F, -0.15F));
            root.addOrReplaceChild("roof_bar_" + name, CubeListBuilder.create().texOffs(0, 44)
                    .addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 14.0F, FAT)
                    .texOffs(0, 44).addBox(-1.0F, -1.0F, 14.0F, 2.0F, 2.0F, 14.0F, FAT)
                    .texOffs(0, 44).addBox(-1.0F, -1.0F, 28.0F, 2.0F, 2.0F, CAGE_BACK - CAGE_FRONT - 27.5F, FAT),
                    PartPose.offset(10.0F * side, -12.0F, CAGE_FRONT - 0.5F));
            root.addOrReplaceChild("brace_" + name, CubeListBuilder.create().texOffs(234, 0)
                    .addBox(-1.0F, 0.0F, -1.0F, 2.0F, 26.0F, 2.0F), tilt(9.0F * side, -12.0F, CAGE_BACK, 0.43F));

            // Bull bar uprights, and the headlights on it.
            root.addOrReplaceChild("bull_post_" + name, CubeListBuilder.create().texOffs(206, 40)
                    .addBox(-1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F, THIN), PartPose.offset(8.0F * side, 10.0F, BULL_BAR));
            root.addOrReplaceChild("headlight_" + name, CubeListBuilder.create().texOffs(90, 64)
                    .addBox(-1.5F, -1.0F, -0.5F, 3.0F, 2.0F, 1.0F), PartPose.offset(5.0F * side, 13.0F, BULL_BAR - 1.5F));
        }
        root.addOrReplaceChild("bull_bar", CubeListBuilder.create().texOffs(44, 64)
                .addBox(-10.0F, 0.0F, -1.0F, 20.0F, 2.0F, 2.0F), PartPose.offset(0.0F, 10.0F, BULL_BAR));
        root.addOrReplaceChild("roof_front", CubeListBuilder.create().texOffs(40, 44)
                .addBox(-11.0F, -1.0F, -1.0F, 22.0F, 2.0F, 2.0F, THIN), PartPose.offset(0.0F, -12.0F, CAGE_FRONT));
        root.addOrReplaceChild("roof_back", CubeListBuilder.create().texOffs(40, 44)
                .addBox(-11.0F, -1.0F, -1.0F, 22.0F, 2.0F, 2.0F, THIN), PartPose.offset(0.0F, -12.0F, CAGE_BACK));

        // Light bar on the front of the roof, with four lamps.
        root.addOrReplaceChild("light_bar", CubeListBuilder.create().texOffs(0, 64)
                .addBox(-8.0F, -2.0F, -1.0F, 16.0F, 2.0F, 2.0F), PartPose.offset(0.0F, -13.0F, CAGE_FRONT));
        for (int i = 0; i < 4; i++) {
            root.addOrReplaceChild("roof_lamp_" + i, CubeListBuilder.create().texOffs(90, 64)
                    .addBox(-1.5F, -1.0F, -0.5F, 3.0F, 2.0F, 1.0F), PartPose.offset(-6.0F + 4.0F * i, -14.0F, CAGE_FRONT - 1.5F));
        }

        // Rear deck: the battery pack, the air tank across it.
        root.addOrReplaceChild("battery", CubeListBuilder.create().texOffs(120, 40)
                .addBox(-8.0F, -6.0F, 0.0F, 16.0F, 6.0F, 8.0F), PartPose.offset(0.0F, 12.0F, 10.0F));
        // A second pack further back on the long deck.
        root.addOrReplaceChild("battery_rear", CubeListBuilder.create().texOffs(120, 40)
                .addBox(-8.0F, -6.0F, 0.0F, 16.0F, 6.0F, 8.0F), PartPose.offset(0.0F, 12.0F, 22.0F));
        root.addOrReplaceChild("air_tank", CubeListBuilder.create().texOffs(168, 40)
                .addBox(-7.0F, -5.0F, 0.0F, 14.0F, 5.0F, 5.0F), PartPose.offset(0.0F, 6.0F, 11.5F));

        // Whip antenna with a flag, at the back on the passenger side.
        root.addOrReplaceChild("antenna", CubeListBuilder.create().texOffs(160, 64)
                .addBox(-0.5F, -24.0F, -0.5F, 1.0F, 24.0F, 1.0F), PartPose.offset(-9.0F, 6.0F, 32.0F));
        root.addOrReplaceChild("flag", CubeListBuilder.create().texOffs(166, 64)
                .addBox(0.5F, 0.0F, -0.5F, 5.0F, 3.0F, 1.0F), PartPose.offset(-9.0F, -18.0F, 32.0F));
        return LayerDefinition.create(mesh, 256, 128);
    }

    /** Only the wheels move: {@code distance} is how far the rover has rolled, in blocks. */
    public void setWheelSpin(float distance) {
        for (ModelPart wheel : frontWheels) {
            wheel.xRot = distance / FRONT_RADIUS;
        }
        for (ModelPart wheel : rearWheels) {
            wheel.xRot = distance / REAR_RADIUS;
        }
    }

    @Override
    public void setupAnim(RoverEntity rover, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
