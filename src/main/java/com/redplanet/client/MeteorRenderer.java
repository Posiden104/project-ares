package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.weather.MeteorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** A meteor in flight: a tumbling block of impact slag, drawn at full brightness. */
public class MeteorRenderer extends EntityRenderer<MeteorEntity> {
    public MeteorRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(MeteorEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light) {
        // A tail of smaller, fading copies back along its path: what makes it read as a streak from far off.
        net.minecraft.world.phys.Vec3 motion = entity.getDeltaMovement();
        if (motion.lengthSqr() > 1.0E-4) {
            net.minecraft.world.phys.Vec3 back = motion.normalize().scale(-0.9);
            for (int i = 1; i <= 5; i++) {
                float scale = (float) Math.pow(0.78, i);
                pose.pushPose();
                pose.translate(back.x * i, back.y * i + 0.5, back.z * i);
                pose.scale(scale, scale, scale);
                pose.translate(-0.5, -0.5, -0.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                        net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState(), pose, buffers,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
        pose.pushPose();
        float spin = (entity.tickCount + partialTick) * 18.0F;
        pose.translate(0.0, 0.5, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(spin * 0.7F));
        pose.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                RedPlanetBlocks.IMPACT_SLAG.get().defaultBlockState(), pose, buffers,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(MeteorEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
