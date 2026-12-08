package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.machine.tier2.LongMachineBlock;
import com.redplanet.machine.workbench.SuitWorkbenchBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The suit piece on the workbench's rack, lying on the work mat of the head block under the tool arm.
 * The rack is synced to clients for this ({@link SuitWorkbenchBlockEntity#getUpdateTag}).
 */
public class SuitWorkbenchRenderer implements BlockEntityRenderer<SuitWorkbenchBlockEntity> {
    public SuitWorkbenchRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(SuitWorkbenchBlockEntity bench, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int packedLight, int packedOverlay) {
        ItemStack piece = bench.rack().getStackInSlot(0);
        if (piece.isEmpty()) {
            return;
        }
        Direction facing = bench.getBlockState().getValue(LongMachineBlock.FACING);
        pose.pushPose();
        // Into the model's own frame (built facing north), as the block state turns it.
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180.0F)));
        pose.translate(-0.5, 0.0, -0.5);
        // On the mat, under the tool arm's lamp, lying flat with its top toward the pegboard.
        pose.translate(7.5 / 16.0, 12.15 / 16.0, 7.0 / 16.0);
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(0.55F, 0.55F, 0.55F);
        Minecraft.getInstance().getItemRenderer().renderStatic(piece, ItemDisplayContext.FIXED, packedLight,
                packedOverlay, pose, buffers, bench.getLevel(), (int) bench.getBlockPos().asLong());
        pose.popPose();
    }
}
