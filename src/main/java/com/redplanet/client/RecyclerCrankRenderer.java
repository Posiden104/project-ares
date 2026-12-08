package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.machine.recycler.MotorDriveBlock;
import com.redplanet.machine.recycler.RecyclerBlock;
import com.redplanet.machine.recycler.RecyclerBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The recycler's hand crank, standing on its top (tools/gen_recycler_drive.py). It turns while the
 * recycler grinds, and is not drawn when a motor drive sits there in its place.
 */
public class RecyclerCrankRenderer implements BlockEntityRenderer<RecyclerBlockEntity> {
    public static final ModelResourceLocation CRANK = ModelResourceLocation.standalone(RedPlanet.id("block/recycler_crank"));

    /** Turns of the crank a second while it grinds. */
    private static final double TURNS_PER_SECOND = 1.2;

    private final Map<RecyclerBlockEntity, Tier2MachineRenderer.Motion> motion = new WeakHashMap<>();

    public RecyclerCrankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RecyclerBlockEntity recycler, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        if (recycler.getLevel() == null
                || recycler.getLevel().getBlockState(recycler.getBlockPos().above()).getBlock() instanceof MotorDriveBlock) {
            return;
        }
        BlockState state = recycler.getBlockState();
        double phase = motion.computeIfAbsent(recycler, r -> new Tier2MachineRenderer.Motion())
                .advance(state.getValue(RecyclerBlock.ACTIVE), TURNS_PER_SECOND, 6.0);
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-phase * 360.0)));
        pose.translate(-0.5, 0.0, -0.5);
        Tier2MachineRenderer.draw(pose, buffers, state, CRANK,
                net.minecraft.client.renderer.LevelRenderer.getLightColor(recycler.getLevel(), recycler.getBlockPos().above()),
                overlay);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(RecyclerBlockEntity recycler) {
        return new AABB(recycler.getBlockPos()).expandTowards(0, 0.5, 0);
    }
}
