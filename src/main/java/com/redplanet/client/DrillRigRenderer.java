package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.machine.drill.DrillRigBlock;
import com.redplanet.machine.drill.DrillRigBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The drill rig's moving parts: the drive head turning on top of the derrick, and the drill string —
 * a pipe down the middle of the shaft to the layer being dug, with the bit on the end — turning with
 * it while it works and running down when it stops.
 */
public final class DrillRigRenderer implements BlockEntityRenderer<DrillRigBlockEntity> {
    public static final ModelResourceLocation PIPE = ModelResourceLocation.standalone(RedPlanet.id("block/drill_rig_pipe"));
    public static final ModelResourceLocation BIT = ModelResourceLocation.standalone(RedPlanet.id("block/drill_rig_bit"));
    public static final ModelResourceLocation HEAD = ModelResourceLocation.standalone(RedPlanet.id("block/drill_rig_head"));

    /** The longest drill string drawn, in blocks; past that the shaft is too far down to see anyway. */
    private static final int MAX_DRAWN = 96;

    private final Map<DrillRigBlockEntity, Tier2MachineRenderer.Motion> motions = new WeakHashMap<>();

    public DrillRigRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(DrillRigBlockEntity drill, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        BlockState state = drill.getBlockState();
        if (!(state.getBlock() instanceof DrillRigBlock) || drill.getLevel() == null) {
            return;
        }
        Tier2MachineRenderer.Motion motion = motions.computeIfAbsent(drill, d -> new Tier2MachineRenderer.Motion());
        double turns = motion.advance(state.getValue(DrillRigBlock.ACTIVE), 1.5, 2.0);
        float angle = (float) (turns * 360.0 % 360.0);

        // The drive head, on top of the tower.
        pose.pushPose();
        spin(pose, angle);
        Tier2MachineRenderer.draw(pose, buffers, state, HEAD, light, overlay);
        pose.popPose();

        // The string, through the deck and down the shaft, stopping at the first thing in the way.
        BlockPos pos = drill.getBlockPos();
        int bottom = Math.max(drill.drillY(), pos.getY() - MAX_DRAWN);
        int y = pos.getY() - 1;
        for (; y > bottom; y--) {
            BlockPos at = new BlockPos(pos.getX(), y, pos.getZ());
            if (!drill.getLevel().getBlockState(at).isAir()) {
                break;
            }
            pose.pushPose();
            pose.translate(0, y - pos.getY(), 0);
            spin(pose, angle);
            Tier2MachineRenderer.draw(pose, buffers, state, PIPE, LevelRenderer.getLightColor(drill.getLevel(), at), overlay);
            pose.popPose();
        }
        BlockPos tip = new BlockPos(pos.getX(), y + 1, pos.getZ());
        if (y + 1 < pos.getY()) {
            pose.pushPose();
            pose.translate(0, y + 1 - pos.getY(), 0);
            spin(pose, angle);
            Tier2MachineRenderer.draw(pose, buffers, state, BIT, LevelRenderer.getLightColor(drill.getLevel(), tip), overlay);
            pose.popPose();
        }
    }

    private static void spin(PoseStack pose, float degrees) {
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
        pose.translate(-0.5, 0.0, -0.5);
    }

    @Override
    public AABB getRenderBoundingBox(DrillRigBlockEntity drill) {
        BlockPos pos = drill.getBlockPos();
        return new AABB(pos.getX(), Math.max(drill.drillY(), pos.getY() - MAX_DRAWN), pos.getZ(),
                pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1);
    }

    @Override
    public boolean shouldRenderOffScreen(DrillRigBlockEntity drill) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
