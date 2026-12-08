package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.rover.BuiltRoverEntity;
import com.redplanet.rover.RoverFrame;
import com.redplanet.rover.RoverWheelBlock;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a hand-built rover as the blocks it was built from, turned with it. Its wheels roll as it
 * moves, its lamps light with its headlights, and it reddens when hurt, as a mob does.
 */
public class BuiltRoverRenderer extends EntityRenderer<BuiltRoverEntity> {
    private final BlockRenderDispatcher blocks;

    public BuiltRoverRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.shadowRadius = 1.5F;
    }

    @Override
    public void render(BuiltRoverEntity rover, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight) {
        RoverFrame frame = rover.frame();
        if (frame == null) {
            return;
        }
        float yaw = Mth.rotLerp(partialTick, rover.yRotO, rover.getYRot());
        float spin = Mth.lerp(partialTick, rover.wheelSpinO, rover.wheelSpin);
        boolean lit = rover.lightsShining();
        int overlay = OverlayTexture.pack(0.0F, rover.hurtTime > 0 || rover.deathTime > 0);
        Vec3 here = rover.getPosition(partialTick);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        for (RoverFrame.Piece piece : frame.pieces) {
            BlockPos pos = piece.pos();
            BlockState state = piece.state();
            Vec3 offset = frame.offset(pos);
            int light;
            if (RoverFrame.isLamp(state)) {
                state = RoverFrame.lit(state, lit);
                light = lit ? LightTexture.FULL_BRIGHT : packedLight;
            } else {
                // Each block lit by the light where it is now, so a cabin under a roof is dimmer.
                Vec3 world = here.add(offset.yRot(-yaw * Mth.DEG_TO_RAD)).add(0.0, 0.5, 0.0);
                light = LevelRenderer.getLightColor(rover.level(), BlockPos.containing(world));
            }
            poseStack.pushPose();
            poseStack.translate(offset.x - 0.5, offset.y, offset.z - 0.5);
            if (state.getBlock() instanceof RoverWheelBlock wheel) {
                // Roll about the axle, through the wheel's middle.
                float centre = wheel.radius();
                poseStack.translate(0.5, centre, 0.5);
                poseStack.mulPose(Axis.XP.rotation(spin / wheel.radius()));
                poseStack.translate(-0.5, -centre, -0.5);
            }
            blocks.renderSingleBlock(state, poseStack, buffers, light, overlay);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(rover, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BuiltRoverEntity rover) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    /** Never the name tag a living entity would show when looked at. */
    @Override
    protected boolean shouldShowName(BuiltRoverEntity rover) {
        return false;
    }
}
