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
    /** How far the rover rises: its height with the roll cage, or the pressurised rover's with its roof. */
    private static final double RISE = 1.8;
    private static final double RISE_PRESSURISED = 2.5;

    private final Map<HangarBlockEntity, RoverEntity> dummies = new WeakHashMap<>();
    private final Map<HangarBlockEntity, RoverEntity> pressurisedDummies = new WeakHashMap<>();

    public HangarRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HangarBlockEntity hangar, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        if (hangar.getLevel() == null) {
            return;
        }
        outline(hangar, pose, buffers);
        if (!hangar.building()) {
            return;
        }
        boolean closed = hangar.pressurised();
        RoverEntity rover = closed
                ? pressurisedDummies.computeIfAbsent(hangar, h -> RedPlanetEntities.PRESSURISED_ROVER.get().create(h.getLevel()))
                : dummies.computeIfAbsent(hangar, h -> RedPlanetEntities.ROVER.get().create(h.getLevel()));
        if (rover == null) {
            return;
        }
        double rise = closed ? RISE_PRESSURISED : RISE;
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
        rover.setPos(centre.x, centre.y - rise * (1.0 - done), centre.z);

        int bayLight = LevelRenderer.getLightColor(hangar.getLevel(), BlockPos.containing(centre).above());
        Minecraft.getInstance().getEntityRenderDispatcher().render(rover, x, y - rise * (1.0 - done), z, yaw,
                partialTick, pose, buffers, bayLight);

        // The scan line across the bay at the height reached.
        AABB bay = hangar.bay().move(-pos.getX(), -pos.getY(), -pos.getZ());
        double h = bay.minY + rise * done;
        AABB plane = new AABB(bay.minX + 0.3, h, bay.minZ + 0.3, bay.maxX - 0.3, h + 0.02, bay.maxZ - 0.3);
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), plane, 0.3F, 0.9F, 1.0F, 0.9F);

        if (hangar.getLevel().random.nextFloat() < 0.3F) {
            double sx = centre.x + (hangar.getLevel().random.nextDouble() - 0.5) * 2.0;
            double sz = centre.z + (hangar.getLevel().random.nextDouble() - 0.5) * 2.0;
            hangar.getLevel().addParticle(ParticleTypes.ELECTRIC_SPARK, sx, centre.y + rise * done, sz,
                    0.0, 0.05, 0.0);
        }
    }

    /**
     * The bay's outline while the player holds a wrench: green when it is ready (or building), red when
     * something is wrong with it, so a hangar can be laid out before anything is loaded into it.
     */
    private static void outline(HangarBlockEntity hangar, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof com.redplanet.item.WrenchItem)) {
            return;
        }
        BlockPos pos = hangar.getBlockPos();
        AABB bay = hangar.bay().move(-pos.getX(), -pos.getY(), -pos.getZ()).deflate(0.02);
        boolean ok = hangar.status() == HangarBlockEntity.STATUS_READY || hangar.status() == HangarBlockEntity.STATUS_BUILDING;
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), bay,
                ok ? 0.3F : 1.0F, ok ? 1.0F : 0.3F, ok ? 0.4F : 0.3F, 1.0F);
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
