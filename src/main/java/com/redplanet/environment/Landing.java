package com.redplanet.environment;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Finding somewhere safe to put a player down in another world. */
public final class Landing {
    private Landing() {}

    /**
     * Picks somewhere to stand at the given column, and makes sure it is actually standable.
     *
     * <p>Reads the height off the chunk rather than the level: {@code Level.getHeight} returns the
     * minimum build height when the chunk is not loaded yet, which reads as "no ground here" and
     * drops the player inside the terrain. {@code getChunk} generates the chunk first, which is fine
     * for a one-off arrival.
     *
     * <p>Clears the two blocks the player occupies and lays a small pad under them if the column is
     * empty, so an arrival can never drop out of the world.
     */
    public static BlockPos find(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        int surface = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
        BlockPos feet = new BlockPos(x, Mth.clamp(surface, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2), z);

        if (level.getBlockState(feet.below()).isAir()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pad = feet.below().offset(dx, 0, dz);
                    if (level.getBlockState(pad).isAir()) {
                        level.setBlockAndUpdate(pad, Blocks.RED_SANDSTONE.defaultBlockState());
                    }
                }
            }
        }

        for (int dy = 0; dy < 2; dy++) {
            BlockPos clear = feet.above(dy);
            if (!level.getBlockState(clear).isAir()) {
                level.setBlockAndUpdate(clear, Blocks.AIR.defaultBlockState());
            }
        }

        return feet;
    }
}
