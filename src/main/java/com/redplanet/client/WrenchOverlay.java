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
    private record Aim(BlockPos pos, Direction face, MachineSides.Resource mode, Component setting) {}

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
        Integer rgb = WrenchItem.colour(aim.mode()).getColor();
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
        Component line = WrenchItem.faceLine(aim.face(), aim.mode(), aim.setting());
        int x = graphics.guiWidth() / 2 - mc.font.width(line) / 2;
        int y = graphics.guiHeight() / 2 + 12;
        graphics.drawString(mc.font, line, x, y, 0xFFFFFF, true);
    }
}
