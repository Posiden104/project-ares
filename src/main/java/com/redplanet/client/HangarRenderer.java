package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.redplanet.Tuning;
import com.redplanet.machine.hangar.HangarBlockEntity;
import com.redplanet.rover.RoverEntity;
import com.redplanet.weather.RedPlanetEntities;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The hangar building a rover: the rover rises out of the bay floor, as if printed up through it, and
 * a glowing scan line crosses the bay at the height it has reached, throwing sparks. The floor hides
 * the part not yet built. Progress is the server's, synced every half second, and run on smoothly
 * between.
 */
public final class HangarRenderer implements BlockEntityRenderer<HangarBlockEntity> {
    /** How far the rover rises: its height with the roll cage. */
    private static final double RISE = 1.8;

    private final Map<HangarBlockEntity, RoverEntity> dummies = new WeakHashMap<>();

    public HangarRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HangarBlockEntity hangar, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        if (!hangar.building() || hangar.getLevel() == null) {
            return;
        }
        RoverEntity rover = dummies.computeIfAbsent(hangar, h -> RedPlanetEntities.ROVER.get().create(h.getLevel()));
        if (rover == null) {
            return;
        }
        double done = Math.min(1.0, (hangar.progress() + partialTick * 0.5) / Tuning.HANGAR_BUILD_TICKS);
        BlockPos pos = hangar.getBlockPos();
        Vec3 centre = hangar.bayCentre();
        double x = centre.x - pos.getX();
        double y = centre.y - pos.getY();
        double z = centre.z - pos.getZ();
        float yaw = hangar.roverYaw();
        rover.setYRot(yaw);
        rover.yRotO = yaw;
        rover.setYBodyRot(yaw);
        rover.yBodyRotO = yaw;
        rover.setPos(centre.x, centre.y - RISE * (1.0 - done), centre.z);

        int bayLight = LevelRenderer.getLightColor(hangar.getLevel(), BlockPos.containing(centre).above());
        Minecraft.getInstance().getEntityRenderDispatcher().render(rover, x, y - RISE * (1.0 - done), z, yaw,
                partialTick, pose, buffers, bayLight);

        // The scan line across the bay at the height reached.
        AABB bay = hangar.bay().move(-pos.getX(), -pos.getY(), -pos.getZ());
        double h = bay.minY + RISE * done;
        AABB plane = new AABB(bay.minX + 0.3, h, bay.minZ + 0.3, bay.maxX - 0.3, h + 0.02, bay.maxZ - 0.3);
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), plane, 0.3F, 0.9F, 1.0F, 0.9F);

        if (hangar.getLevel().random.nextFloat() < 0.3F) {
            double sx = centre.x + (hangar.getLevel().random.nextDouble() - 0.5) * 2.0;
            double sz = centre.z + (hangar.getLevel().random.nextDouble() - 0.5) * 2.0;
            hangar.getLevel().addParticle(ParticleTypes.ELECTRIC_SPARK, sx, centre.y + RISE * done, sz,
                    0.0, 0.05, 0.0);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(HangarBlockEntity hangar) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(HangarBlockEntity hangar) {
        return hangar.bay().minmax(new AABB(hangar.getBlockPos())).inflate(1.0);
    }
}
