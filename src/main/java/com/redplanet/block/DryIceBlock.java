package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Dry ice: frozen CO2 from the shadowed floors of Vanguard's craters, where it keeps for ever. In a sealed
 * room it turns to gas a little at a time ({@link Tuning#DRY_ICE_CO2_PER_STEP} on each random tick, up to
 * {@link Tuning#DRY_ICE_ROOM_PRESSURE}), shrinking through four stages until it is gone. A Sabatier reactor
 * touching that room takes the CO2 in, so a moon outpost can make methane with no air to draw from.
 *
 * <p>Too much in a small room is CO2 poisoning, the same as a room nobody scrubs.
 */
public class DryIceBlock extends Block {
    public static final MapCodec<DryIceBlock> CODEC = simpleCodec(DryIceBlock::new);
    public static final IntegerProperty STAGE = BlockStateProperties.AGE_3;

    public DryIceBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        AirSpace room = null;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.getBlockState(next).isAir()) {
                continue;
            }
            // roomAt, not trackedAt: a sealed room nobody has filled yet still takes the gas.
            AirSpace found = AirSpaces.roomAt(level, next);
            if (found != null && !found.isDead() && !found.leaking()) {
                room = found;
                break;
            }
        }
        if (room == null) {
            return;
        }
        double added = AirSpaces.addAir(level, room, Tuning.DRY_ICE_CO2_PER_STEP, Tuning.DRY_ICE_ROOM_PRESSURE, 1.0);
        if (added <= 0.0) {
            return;
        }
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.3, 0.1,
                0.3, 0.01);
        int stage = state.getValue(STAGE);
        if (stage >= 3) {
            level.removeBlock(pos, false);
        } else {
            level.setBlock(pos, state.setValue(STAGE, stage + 1), Block.UPDATE_ALL);
        }
    }
}
