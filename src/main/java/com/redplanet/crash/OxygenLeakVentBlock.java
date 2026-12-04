package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A breach in a ship's wall: oxygen hissing out as steam. Any block placed over it replaces it, and a
 * solid one seals the room again, so the patch has to be hull plating and not dirt.
 */
public class OxygenLeakVentBlock extends FloorDebrisBlock {
    public static final MapCodec<OxygenLeakVentBlock> CODEC = simpleCodec(OxygenLeakVentBlock::new);

    public OxygenLeakVentBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends FloorDebrisBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5 + random.nextGaussian() * 0.1,
                    pos.getY() + 0.2, pos.getZ() + 0.5 + random.nextGaussian() * 0.1, 0.0, 0.05, 0.0);
        }
    }
}
