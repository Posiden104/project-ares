package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.rover.TrailerEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the trailer, turned to face its hitch, wheels rolling. */
public class TrailerRenderer extends EntityRenderer<TrailerEntity> {
    private static final ResourceLocation TEXTURE = RedPlanet.id("textures/entity/trailer.png");

    private final TrailerModel model;

    public TrailerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new TrailerModel(context.bakeLayer(TrailerModel.LAYER));
        this.shadowRadius = 1.0F;
    }

    @Override
    public void render(TrailerEntity trailer, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTick, trailer.yRotO, trailer.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        if (trailer.deathTime > 0) {
            float slump = Math.min(1.0F, (trailer.deathTime + partialTick) / 10.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(slump * 25.0F));
        }
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        model.setWheelSpin(Mth.lerp(partialTick, trailer.wheelSpinO, trailer.wheelSpin));
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(trailer.hurtTime > 0 || trailer.deathTime > 0));
        model.renderToBuffer(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), packedLight, overlay, -1);
        poseStack.popPose();
        super.render(trailer, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(TrailerEntity trailer) {
        return TEXTURE;
    }
}
