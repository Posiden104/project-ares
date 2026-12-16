package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.rocket.RocketEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the rocket, its plume while the engine burns, and the countdown over it, so everyone near the pad
 * can see how long is left.
 */
public class RocketRenderer extends EntityRenderer<RocketEntity> {
    private static final ResourceLocation TEXTURE = RedPlanet.id("textures/entity/rocket.png");
    /** Tier 2: the same rocket in nitinol, pale gold-grey with blue bands. */
    private static final ResourceLocation TEXTURE_TIER_2 = RedPlanet.id("textures/entity/rocket_tier_2.png");

    /** The tier 3 ship, in dark triad alloy over a black heat shield. */
    private static final ResourceLocation TEXTURE_SHIP = RedPlanet.id("textures/entity/rocket_tier_3.png");

    private final RocketModel small;
    private final RocketModel ship;

    public RocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.small = new RocketModel(context.bakeLayer(RocketModel.LAYER));
        this.ship = new RocketModel(context.bakeLayer(RocketModel.SHIP_LAYER));
        this.shadowRadius = 1.0F;
    }

    @Override
    public void render(RocketEntity rocket, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - rocket.getYRot()));
        RocketModel model = rocket.isShip() ? ship : small;
        int state = rocket.state();
        if (state == RocketEntity.COUNTDOWN && rocket.countdownLeft() < 40) {
            // The engine spooling up: a slight shudder.
            float shake = (rocket.tickCount + partialTick) * 2.3F;
            poseStack.translate(Mth.sin(shake) * 0.015F, 0.0F, Mth.cos(shake * 1.3F) * 0.015F);
        }
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        model.hideGlows();
        // The pilot in first person sits inside the hull and would see the insides of the fins and nose:
        // for them only the plume is drawn, and they look out freely.
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        boolean inside = minecraft.options.getCameraType().isFirstPerson() && minecraft.getCameraEntity() != null
                && rocket.hasPassenger(minecraft.getCameraEntity());
        if (!inside) {
            model.renderToBuffer(poseStack, buffers.getBuffer(RenderType.entitySolid(getTextureLocation(rocket))), packedLight,
                    OverlayTexture.NO_OVERLAY, -1);
        }
        if (state == RocketEntity.CLIMBING) {
            float flicker = 0.85F + 0.3F * Mth.sin((rocket.tickCount + partialTick) * 1.7F);
            model.renderFlame(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(getTextureLocation(rocket))),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, flicker);
        }
        float reentry = rocket.reentry(Mth.lerp(partialTick, rocket.yOld, rocket.getY()));
        if (reentry > 0.0F) {
            float flicker = 0.85F + 0.15F * Mth.sin((rocket.tickCount + partialTick) * 1.3F);
            // The beacon's render type has no shading: an entity one darkens the underside, the part that glows most.
            model.renderPlasma(poseStack, buffers.getBuffer(RenderType.beaconBeam(getTextureLocation(rocket), true)),
                    reentry * flicker);
        }
        poseStack.popPose();
        if (state == RocketEntity.COUNTDOWN) {
            int seconds = (rocket.countdownLeft() + 19) / 20;
            renderNameTag(rocket, Component.translatable("entity.redplanet.rocket.countdown", seconds)
                    .withStyle(seconds <= 3 ? ChatFormatting.RED : ChatFormatting.GOLD), poseStack, buffers, packedLight,
                    partialTick);
        }
        super.render(rocket, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(RocketEntity rocket) {
        if (rocket.isShip()) {
            return TEXTURE_SHIP;
        }
        return rocket.tier() >= 2 ? TEXTURE_TIER_2 : TEXTURE;
    }
}
