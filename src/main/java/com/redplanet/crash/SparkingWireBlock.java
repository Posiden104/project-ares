package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import com.redplanet.RedPlanetDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Live wire from a wrecked ship: crackles now and then, and hurts whatever stands in it, once a second.
 */
public class SparkingWireBlock extends FloorDebrisBlock {
    public static final MapCodec<SparkingWireBlock> CODEC = simpleCodec(SparkingWireBlock::new);
    /** Ticks between shocks to anything in the wire. */
    private static final int SHOCK_INTERVAL = 20;

    public SparkingWireBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends FloorDebrisBlock> codec() {
        return CODEC;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity living
                && level.getGameTime() % SHOCK_INTERVAL == 0) {
            living.hurt(RedPlanetDamageTypes.source(level, RedPlanetDamageTypes.ELECTRIC_SHOCK), 1.0F);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(),
                    pos.getY() + 0.1, pos.getZ() + random.nextDouble(), 0.0, 0.02, 0.0);
        }
    }
}
