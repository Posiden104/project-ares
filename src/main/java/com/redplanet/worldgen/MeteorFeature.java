package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * An old meteor lying on the plains: crater, rim, and a slag meteor with 2–3 ore blocks inside (see
 * {@link Meteor}). Placed by {@code placed_feature/meteor.json}; skipped where the ground is uneven or
 * has a cave close under it.
 */
public class MeteorFeature extends Feature<NoneFeatureConfiguration> {
    public MeteorFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        BlockPos origin = context.origin();
        int radius = 3 + rng.nextInt(2);
        if (!Meteor.siteIsClear(level, Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ(), radius)) {
            return false;
        }
        Meteor.strike(level, Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ(), radius, true, rng);
        return true;
    }
}
