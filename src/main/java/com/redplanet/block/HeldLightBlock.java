package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The light a held glow stick casts: an invisible block of air that glows, kept at the holder's head
 * by {@link HeldLight} and moved as they walk.
 *
 * <p>It has no shape and no collision, can be built into like air (replaceable), and the sealed-room
 * fill lets air through it. Deliberately not flagged as air ({@code Properties.air()}): a chunk section
 * holding nothing but air-flagged blocks reads back as plain air, so a light in an otherwise empty
 * section would give no light and could never be ticked away.
 *
 * <p>It cleans up after itself. Each one re-checks a second after it is placed; if no player is still
 * holding a glow stick there (they moved, logged out, the server restarted), it turns back into air.
 */
public class HeldLightBlock extends Block {
    public static final MapCodec<HeldLightBlock> CODEC = simpleCodec(HeldLightBlock::new);

    /** How long one stands before it checks whether its holder is still there. */
    public static final int RECHECK_TICKS = 20;

    /** How bright it glows: a held glow stick, or one point of a flashlight's beam. */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty LEVEL =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.LEVEL;

    public HeldLightBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, com.redplanet.Tuning.HELD_GLOW_STICK_LIGHT));
    }

    @Override
    protected void createBlockStateDefinition(
            net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState oldState,
            boolean movedByPiston) {
        // However it got here, it checks for its holder and clears itself if there is none.
        if (!level.isClientSide && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, RECHECK_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (HeldLight.isLit(level, pos)) {
            level.scheduleTick(pos, this, RECHECK_TICKS);
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), HeldLight.FLAGS);
        }
    }
}
