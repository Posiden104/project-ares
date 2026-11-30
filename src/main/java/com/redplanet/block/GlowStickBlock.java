package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A glow stick: placed and broken exactly like a torch, but there is no flame, no smoke, and the light
 * is a soft blue. Fire has no business in a habitat, and nothing on this planet burns anyway.
 *
 * <p>Vanilla's torch classes do all the placing, supporting and breaking; these only swap the
 * flame-and-smoke particles for the odd faint glow mote.
 */
public class GlowStickBlock extends TorchBlock {
    public static final MapCodec<GlowStickBlock> CODEC = simpleCodec(GlowStickBlock::new);

    public GlowStickBlock(BlockBehaviour.Properties properties) {
        super(ParticleTypes.GLOW, properties);
    }

    @Override
    public MapCodec<GlowStickBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    0.0, 0.01, 0.0);
        }
    }

    /** The same glow stick, propped against a wall. */
    public static class Wall extends WallTorchBlock {
        public static final MapCodec<Wall> CODEC = simpleCodec(Wall::new);

        public Wall(BlockBehaviour.Properties properties) {
            super(ParticleTypes.GLOW, properties);
        }

        /** Vanilla types this as exactly {@code MapCodec<WallTorchBlock>}; ours makes the subclass. */
        @Override
        @SuppressWarnings("unchecked")
        public MapCodec<WallTorchBlock> codec() {
            return (MapCodec<WallTorchBlock>) (MapCodec<?>) CODEC;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(6) == 0) {
                Direction away = state.getValue(FACING).getOpposite();
                level.addParticle(ParticleTypes.GLOW,
                        pos.getX() + 0.5 + 0.27 * away.getStepX(), pos.getY() + 0.85, pos.getZ() + 0.5 + 0.27 * away.getStepZ(),
                        0.0, 0.01, 0.0);
            }
        }
    }
}
