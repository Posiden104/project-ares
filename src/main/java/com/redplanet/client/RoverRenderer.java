package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.rover.RoverEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the rover, turned to its heading, wheels rolling, red-tinged for a moment when hit. */
public class RoverRenderer extends EntityRenderer<RoverEntity> {
    private static final ResourceLocation TEXTURE = RedPlanet.id("textures/entity/rover.png");

    private final RoverModel model;

    public RoverRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new RoverModel(context.bakeLayer(RoverModel.LAYER));
        this.shadowRadius = 1.8F;
    }

    @Override
    public void render(RoverEntity rover, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTick, rover.yRotO, rover.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        if (rover.deathTime > 0) {
            // Wrecked: it slumps onto one side as it goes.
            float slump = Math.min(1.0F, (rover.deathTime + partialTick) / 10.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(slump * 25.0F));
        }
        RoverExtras.render(rover, RoverExtras.OPEN, poseStack, buffers, packedLight);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        model.setWheelSpin(Mth.lerp(partialTick, rover.wheelSpinO, rover.wheelSpin));
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(rover.hurtTime > 0 || rover.deathTime > 0));
        // Lights on: the lamps are drawn full bright, a warm white, over a body lit as usual.
        boolean lit = rover.lightsShining();
        model.setLampsVisible(!lit);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        model.renderToBuffer(poseStack, buffer, packedLight, overlay, -1);
        if (lit) {
            model.renderLamps(poseStack, buffer, LightTexture.FULL_BRIGHT, overlay, 0xFFFFF4D6);
        }
        poseStack.popPose();
        super.render(rover, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(RoverEntity rover) {
        return TEXTURE;
    }
}
