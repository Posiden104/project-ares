package com.redplanet.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A meteor that came down long ago and was buried: the same ball of dense rock as one in a crater
 * ({@link Meteor#body}), set deep in the rock of the meteor fields. Most carry ore, since they were
 * never picked over. Placed by {@code placed_feature/buried_meteor.json}; only in solid rock, so it
 * does not hang in a cave.
 */
public class BuriedMeteorFeature extends Feature<NoneFeatureConfiguration> {
    /** The share of buried meteors that carry ore. */
    private static final float ORE_CHANCE = 0.6F;

    public BuriedMeteorFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource rng = context.random();
        BlockPos core = context.origin();
        // Only where the rock around it is solid: no air within its reach.
        for (BlockPos at : BlockPos.betweenClosed(core.offset(-3, -3, -3), core.offset(3, 3, 3))) {
            if (level.getBlockState(at).isAir() || !level.getFluidState(at).isEmpty()) {
                return false;
            }
        }
        Meteor.body(level, core, rng.nextFloat() < ORE_CHANCE, rng);
        return true;
    }
}
