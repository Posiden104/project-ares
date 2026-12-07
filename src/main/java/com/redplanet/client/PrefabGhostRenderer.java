package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.redplanet.prefab.PrefabKitBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * The ghost of a prefab kit's building: every block still to place drawn see-through and tinted blue,
 * an orange outline round each block in the way that the builder will dig out, and a red one round
 * each it can't (bedrock and the like). Blocks already in place aren't drawn.
 */
public class PrefabGhostRenderer implements BlockEntityRenderer<PrefabKitBlockEntity> {
    private static final float ALPHA = 0.45F;

    private final BlockRenderDispatcher blocks;

    public PrefabGhostRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(PrefabKitBlockEntity kit, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        Level level = kit.getLevel();
        if (level == null || kit.plan().isEmpty()) {
            return;
        }
        BlockPos origin = kit.getBlockPos();
        VertexConsumer ghost = new Faded(buffers.getBuffer(Sheets.translucentCullBlockSheet()), ALPHA);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (PrefabKitBlockEntity.Step step : kit.plan()) {
            at.setWithOffset(origin, step.offset());
            BlockState current = level.getBlockState(at);
            BlockState target = step.state();
            boolean inTheWay = !current.isAir() && (target.isAir() || !current.canBeReplaced())
                    && !com.redplanet.prefab.Prefabs.matches(current, target.getBlock());
            if (inTheWay) {
                boolean stuck = current.getDestroySpeed(level, at) < 0.0F;
                AABB box = new AABB(step.offset()).inflate(0.002);
                LevelRenderer.renderLineBox(pose, lines, box, 1.0F, stuck ? 0.15F : 0.55F, stuck ? 0.15F : 0.1F, 0.9F);
                continue;
            }
            if (target.isAir() || com.redplanet.prefab.Prefabs.matches(current, target.getBlock()) || target.getRenderShape() != RenderShape.MODEL) {
                continue;
            }
            pose.pushPose();
            pose.translate(step.offset().getX(), step.offset().getY(), step.offset().getZ());
            blocks.getModelRenderer().renderModel(pose.last(), ghost, target, blocks.getBlockModel(target),
                    0.6F, 0.85F, 1.0F, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(PrefabKitBlockEntity kit) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public AABB getRenderBoundingBox(PrefabKitBlockEntity kit) {
        return kit.bounds().inflate(1.0);
    }

    @Override
    public boolean shouldRender(PrefabKitBlockEntity kit, Vec3 camera) {
        return Minecraft.getInstance().player != null && kit.bounds().getCenter().closerThan(camera, getViewDistance());
    }

    /** Passes vertices through with their alpha scaled down. */
    private record Faded(VertexConsumer inner, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            inner.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int a) {
            inner.setColor(red, green, blue, Math.round(a * alpha));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            inner.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            inner.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            inner.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            inner.setNormal(x, y, z);
            return this;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int packedOverlay, int packedLight,
                float normalX, float normalY, float normalZ) {
            int faded = FastColor.ARGB32.color(Math.round(FastColor.ARGB32.alpha(color) * alpha), color);
            inner.addVertex(x, y, z, faded, u, v, packedOverlay, packedLight, normalX, normalY, normalZ);
        }
    }
}
