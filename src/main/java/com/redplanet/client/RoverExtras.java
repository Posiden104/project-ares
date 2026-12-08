package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.rover.RoverEntity;
import com.redplanet.rover.RoverUpgrade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The upgrades a factory rover wears, drawn on top of its model: the roof panel (as a solar panel block,
 * with the rover's dust on it) and the fuel cell (a small hydrogen tank). Positions are in blocks, in
 * the rover's own frame after it is turned to its heading: y up from the ground, the front toward -z.
 */
public final class RoverExtras {
    private RoverExtras() {}

    /** Where a rover's roof panel and fuel cell sit, in blocks. */
    public record Layout(float roofY, float roofHalfWidth, float roofFront, float roofBack,
            float cellX, float cellY, float cellZ) {}

    public static final Layout OPEN = new Layout(2.32F, 0.62F, -0.9F, 0.7F, -0.43F, 1.125F, 1.4F);
    public static final Layout PRESSURISED = new Layout(2.44F, 1.0F, -1.1F, 0.8F, 0.55F, 2.44F, 1.05F);

    /** Draws what the rover is fitted with; {@code pose} is turned to its heading, not yet flipped. */
    public static void render(RoverEntity rover, Layout at, PoseStack pose, MultiBufferSource buffers, int light) {
        var blocks = Minecraft.getInstance().getBlockRenderer();
        if (rover.has(RoverUpgrade.SOLAR)) {
            BlockState panel = RedPlanetBlocks.SOLAR_PANEL.get().defaultBlockState()
                    .setValue(SolarPanelBlock.DUST, Math.min(rover.dust(), 3));
            pose.pushPose();
            pose.translate(-at.roofHalfWidth(), at.roofY(), at.roofFront());
            pose.scale(at.roofHalfWidth() * 2.0F, 0.5F, at.roofBack() - at.roofFront());
            blocks.renderSingleBlock(panel, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if (rover.has(RoverUpgrade.FUEL_CELL)) {
            pose.pushPose();
            pose.translate(at.cellX(), at.cellY(), at.cellZ());
            pose.scale(0.45F, 0.45F, 0.45F);
            blocks.renderSingleBlock(RedPlanetBlocks.HYDROGEN_TANK.get().defaultBlockState(), pose, buffers, light,
                    OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
