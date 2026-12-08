package com.redplanet.rover;

import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The rover's headlights: a beam down the rover's heading, tipped a little toward the ground, lit
 * with the same invisible light blocks as a flashlight ({@link com.redplanet.block.HeldLight}).
 */
public final class RoverLights {
    private RoverLights() {}

    /**
     * Distance along the main beam and brightness there. Twice the old lights (owner, issues.md):
     * light levels stop at 15, so it is full brightness close in, 40 blocks of reach instead of 26, and
     * two side beams that widen the lit patch.
     */
    private static final int[][] BEAM = {{3, 15}, {7, 15}, {11, 15}, {16, 14}, {21, 13}, {27, 12}, {33, 11}, {40, 10}};
    /** The side beams, either side of the main one: shorter, for the spread. */
    private static final int[][] SIDE_BEAM = {{4, 14}, {9, 13}, {14, 12}, {20, 11}};
    /** How far either side of straight ahead the side beams point, in degrees. */
    private static final float SPREAD = 16.0F;

    /** How far below level the beam points, in degrees. */
    private static final float DIP = 8.0F;

    public static void beam(RoverEntity rover, BiConsumer<BlockPos, Integer> light) {
        if (!rover.lightsShining()) {
            return;
        }
        Vec3 flat = Vec3.directionFromRotation(0.0F, rover.getYRot());
        Vec3 from = rover.position().add(0.0, 0.9, 0.0).add(flat.scale(2.1)); // the headlights, on the bull bar
        cast(rover, from, rover.getYRot(), BEAM, light);
        cast(rover, from, rover.getYRot() - SPREAD, SIDE_BEAM, light);
        cast(rover, from, rover.getYRot() + SPREAD, SIDE_BEAM, light);
    }

    private static void cast(RoverEntity rover, Vec3 from, float yaw, int[][] beam, BiConsumer<BlockPos, Integer> light) {
        Vec3 heading = Vec3.directionFromRotation(DIP, yaw);
        double reach = beam[beam.length - 1][0] + 0.5;
        BlockHitResult hit = rover.level().clip(new ClipContext(from, from.add(heading.scale(reach)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, rover));
        double stop = hit.getType() == HitResult.Type.MISS ? reach : hit.getLocation().distanceTo(from) - 0.6;
        for (int[] point : beam) {
            double distance = Math.max(0.5, Math.min(point[0], stop));
            light.accept(BlockPos.containing(from.add(heading.scale(distance))), point[1]);
            if (point[0] >= stop) {
                break;
            }
        }
    }
}
