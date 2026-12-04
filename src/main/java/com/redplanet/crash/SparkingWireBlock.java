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
 * Live wire from a wrecked ship: crackles now and then, and shocks whatever is in it once a second, a
 * heart through any armour. On a floor, a wall or a ceiling.
 */
public class SparkingWireBlock extends FloorDebrisBlock {
    public static final MapCodec<SparkingWireBlock> CODEC = simpleCodec(SparkingWireBlock::new);
    /** Ticks between shocks to anything in the wire. */
    private static final int SHOCK_INTERVAL = 20;
    /** A heart a shock, through armour. */
    private static final float SHOCK_DAMAGE = 2.0F;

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
            // Through armour (the damage type is tagged so): a suit is no insulation against live wire.
            if (living.hurt(RedPlanetDamageTypes.source(level, RedPlanetDamageTypes.ELECTRIC_SHOCK), SHOCK_DAMAGE)) {
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BEE_STING,
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 2.0F);
                if (level instanceof net.minecraft.server.level.ServerLevel server) {
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY() + 0.3, entity.getZ(),
                            8, 0.2, 0.2, 0.2, 0.2);
                }
            }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            net.minecraft.world.phys.Vec3 at = onLayer(state, pos, random, 0.5);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0.0, 0.02, 0.0);
        }
    }
}
