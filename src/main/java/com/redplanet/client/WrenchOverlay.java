package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.redplanet.RedPlanet;
import com.redplanet.habitat.DuctBlock;
import com.redplanet.item.WrenchItem;
import com.redplanet.power.MachineSides;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.Nullable;

/**
 * Holding a wrench: the face you aim at is outlined in the wrench mode's colour, and its setting for
 * that mode is written under the crosshair ("North face · Gas: Input"). Only on blocks the wrench
 * does something to in that mode. Read from the client's copy of the block, which machines keep up to
 * date with their face settings.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID, value = Dist.CLIENT)
public final class WrenchOverlay {
    private WrenchOverlay() {}

    /** What the wrench is aimed at, if it shows anything there. */
    /** {@code mode} is null for a wrench in config mode. */
    private record Aim(BlockPos pos, Direction face, @Nullable MachineSides.Resource mode, Component setting) {}

    private static @Nullable Aim aim() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof WrenchItem)) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        Direction face = hit.getDirection();
        if (state.getBlock() instanceof DuctBlock) {
            // As the wrench does: aiming at an arm means that arm.
            face = DuctBlock.armAt(hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()), face);
        } else if (state.getBlock() instanceof com.redplanet.fluid.FluidPipeBlock) {
            face = DuctBlock.armAt(hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()), face, 5.0 / 16.0);
        }
        if (WrenchItem.config(held)) {
            Component setting = WrenchItem.configSetting(mc.level, pos, state, face);
            return setting == null ? null : new Aim(pos, face, null, setting);
        }
        MachineSides.Resource mode = WrenchItem.mode(held);
        Component setting = WrenchItem.faceSetting(mc.level, pos, state, face, mode);
        return setting == null ? null : new Aim(pos, face, mode, setting);
    }

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        Aim aim = aim();
        if (aim == null) {
            return;
        }
        Integer rgb = aim.mode() == null ? net.minecraft.ChatFormatting.LIGHT_PURPLE.getColor()
                : WrenchItem.colour(aim.mode()).getColor();
        int colour = rgb == null ? 0xFFFFFF : rgb;
        // The face as a thin slab just proud of the block, so it is not lost in the block's own outline.
        double e = 0.004;
        Direction f = aim.face();
        AABB box = new AABB(
                f == Direction.EAST ? 1 : 0, f == Direction.UP ? 1 : 0, f == Direction.SOUTH ? 1 : 0,
                f == Direction.WEST ? 0 : 1, f == Direction.DOWN ? 0 : 1, f == Direction.NORTH ? 0 : 1)
                .inflate(e).move(aim.pos());
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderLineBox(pose, event.getMultiBufferSource().getBuffer(RenderType.lines()), box,
                ((colour >> 16) & 0xFF) / 255F, ((colour >> 8) & 0xFF) / 255F, (colour & 0xFF) / 255F, 1.0F);
        pose.popPose();
    }

    /** Prefab bills are the server's: forget them on leaving it. */
    @SubscribeEvent
    public static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        com.redplanet.prefab.PrefabBills.forget();
    }

    /** With the wrench in config mode: a line from each airlock controller to each door linked to it, and from each display screen to each block it reads. */
    @SubscribeEvent
    public static void onRenderLevel(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof WrenchItem) || !WrenchItem.config(held)) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        com.mojang.blaze3d.vertex.VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose last = pose.last();
        for (com.redplanet.habitat.AirlockControllerBlockEntity controller
                : java.util.List.copyOf(com.redplanet.habitat.AirlockControllerBlockEntity.CLIENT_LOADED)) {
            if (controller.isRemoved() || controller.getLevel() != mc.level
                    || controller.getBlockPos().distSqr(mc.player.blockPosition()) > 64 * 64) {
                continue;
            }
            Vec3 from = Vec3.atCenterOf(controller.getBlockPos());
            // Tanks in amber, the airlock's inside as a green square on the block under it.
            for (BlockPos tank : controller.linkedTanks()) {
                line(lines, last, from, new Vec3(tank.getX() + 0.5, tank.getY() + 1.0, tank.getZ() + 0.5), 1.0F, 0.75F, 0.2F);
                LevelRenderer.renderLineBox(pose, lines, new AABB(tank).expandTowards(0, 1, 0).inflate(0.02),
                        1.0F, 0.75F, 0.2F, 1.0F);
            }
            BlockPos inside = controller.inside();
            if (inside != null) {
                line(lines, last, from, new Vec3(inside.getX() + 0.5, inside.getY() + 0.05, inside.getZ() + 0.5), 0.4F, 1.0F, 0.4F);
                LevelRenderer.renderLineBox(pose, lines, new AABB(inside.getX() + 0.1, inside.getY() + 0.01, inside.getZ() + 0.1,
                        inside.getX() + 0.9, inside.getY() + 0.1, inside.getZ() + 0.9), 0.4F, 1.0F, 0.4F, 1.0F);
            }
            for (BlockPos door : controller.doors()) {
                Vec3 to = new Vec3(door.getX() + 0.5, door.getY() + 1.0, door.getZ() + 0.5);
                Vec3 n = to.subtract(from).normalize();
                lines.addVertex(last, (float) from.x, (float) from.y, (float) from.z)
                        .setColor(0.3F, 1.0F, 0.9F, 1.0F).setNormal(last, (float) n.x, (float) n.y, (float) n.z);
                lines.addVertex(last, (float) to.x, (float) to.y, (float) to.z)
                        .setColor(0.3F, 1.0F, 0.9F, 1.0F).setNormal(last, (float) n.x, (float) n.y, (float) n.z);
                LevelRenderer.renderLineBox(pose, lines, new AABB(door).expandTowards(0, 1, 0).inflate(0.01),
                        0.3F, 1.0F, 0.9F, 1.0F);
            }
        }
        // Display screens in blue, from the middle of the screen to each block it reads.
        for (com.redplanet.display.DisplayPanelBlockEntity panel
                : java.util.List.copyOf(com.redplanet.display.DisplayPanelBlockEntity.CLIENT_LOADED)) {
            if (panel.isRemoved() || panel.getLevel() != mc.level || !panel.isMaster() || panel.linkInfo().isEmpty()
                    || panel.getBlockPos().distSqr(mc.player.blockPosition()) > 64 * 64) {
                continue;
            }
            Direction facing = panel.getBlockState().getValue(com.redplanet.display.DisplayPanelBlock.FACING);
            Direction right = com.redplanet.display.DisplayPanelBlock.right(facing);
            Vec3 from = Vec3.atCenterOf(panel.getBlockPos())
                    .add(right.getStepX() * (panel.width() - 1) / 2.0, -(panel.height() - 1) / 2.0, right.getStepZ() * (panel.width() - 1) / 2.0)
                    .add(facing.getStepX() * -0.3, 0.0, facing.getStepZ() * -0.3);
            for (com.redplanet.display.DisplayPanelBlockEntity.LinkInfo link : panel.linkInfo()) {
                line(lines, last, from, Vec3.atCenterOf(link.pos()), 0.35F, 0.6F, 1.0F);
                LevelRenderer.renderLineBox(pose, lines, new AABB(link.pos()).inflate(0.02), 0.35F, 0.6F, 1.0F, 1.0F);
            }
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void line(com.mojang.blaze3d.vertex.VertexConsumer lines, PoseStack.Pose last, Vec3 from, Vec3 to,
            float r, float g, float b) {
        Vec3 n = to.subtract(from).normalize();
        lines.addVertex(last, (float) from.x, (float) from.y, (float) from.z)
                .setColor(r, g, b, 1.0F).setNormal(last, (float) n.x, (float) n.y, (float) n.z);
        lines.addVertex(last, (float) to.x, (float) to.y, (float) to.z)
                .setColor(r, g, b, 1.0F).setNormal(last, (float) n.x, (float) n.y, (float) n.z);
    }

    @SubscribeEvent
    public static void onGui(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null) {
            return;
        }
        Aim aim = aim();
        if (aim == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        Component line = aim.mode() == null ? WrenchItem.configLine(aim.face(), aim.setting())
                : WrenchItem.faceLine(aim.face(), aim.mode(), aim.setting());
        int x = graphics.guiWidth() / 2 - mc.font.width(line) / 2;
        int y = graphics.guiHeight() / 2 + 12;
        graphics.drawString(mc.font, line, x, y, 0xFFFFFF, true);
    }
}
