package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.rover.PressurisedRoverEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the pressurised rover like the open one (turned to its heading, wheels rolling, red-tinged
 * when hit), with the body drawn both sides so the cabin has an inside, and the glass in a
 * translucent pass after it.
 */
public class PressurisedRoverRenderer extends EntityRenderer<PressurisedRoverEntity> {
    private static final ResourceLocation TEXTURE = RedPlanet.id("textures/entity/pressurised_rover.png");

    private final PressurisedRoverModel model;

    public PressurisedRoverRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new PressurisedRoverModel(context.bakeLayer(PressurisedRoverModel.LAYER));
        this.shadowRadius = 2.2F;
    }

    @Override
    public void render(PressurisedRoverEntity rover, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTick, rover.yRotO, rover.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        if (rover.deathTime > 0) {
            float slump = Math.min(1.0F, (rover.deathTime + partialTick) / 10.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(slump * 20.0F));
        }
        RoverExtras.render(rover, RoverExtras.PRESSURISED, poseStack, buffers, packedLight);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        model.setWheelSpin(Mth.lerp(partialTick, rover.wheelSpinO, rover.wheelSpin));
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(rover.hurtTime > 0 || rover.deathTime > 0));
        boolean lit = rover.lightsShining();
        model.setLampsVisible(!lit);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        model.renderToBuffer(poseStack, buffer, packedLight, overlay, -1);
        if (lit) {
            model.renderLamps(poseStack, buffer, LightTexture.FULL_BRIGHT, overlay, 0xFFFFF4D6);
        }
        model.renderGlass(poseStack, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), packedLight, overlay);
        poseStack.popPose();
        super.render(rover, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(PressurisedRoverEntity rover) {
        return TEXTURE;
    }
}
