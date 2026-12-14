package com.redplanet.machine.drill;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The drill rig: a derrick that bores a 3x3 shaft straight down under itself, a block at a time, and
 * keeps what it digs. See {@link DrillRigBlockEntity}.
 *
 * <p>It stands two blocks tall: the lower half is the rig (model, block entity, drops), the upper half
 * an invisible block round the top of the tower, so nothing can be placed inside the derrick. Clicks on
 * the upper half go to the lower. A rig from before it had an upper half grows one once there is room.
 */
public class DrillRigBlock extends BaseEntityBlock {
    public static final MapCodec<DrillRigBlock> CODEC = simpleCodec(DrillRigBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<
            net.minecraft.world.level.block.state.properties.DoubleBlockHalf> HALF =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;

    /** The lower half: a base deck and the tower up to the top of the block. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 6, 16), Block.box(3, 6, 3, 13, 16, 13));
    /** The upper half: the rest of the tower, which the model draws from the lower half. */
    private static final VoxelShape UPPER_SHAPE = Block.box(3, 0, 3, 13, 8, 13);

    public DrillRigBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false)
                .setValue(HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
    }

    public static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
    }

    /** Where the rig's lower half is, from either half. */
    public static BlockPos lowerPos(BlockPos pos, BlockState state) {
        return isUpper(state) ? pos.below() : pos;
    }

    /** The rig at {@code pos}, from either half, or null if there is none. */
    public static @Nullable DrillRigBlockEntity drillAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DrillRigBlock)) {
            return null;
        }
        return level.getBlockEntity(lowerPos(pos, state)) instanceof DrillRigBlockEntity drill ? drill : null;
    }

    /** The upper half to go over this lower half. */
    public static BlockState upper(BlockState lower) {
        return lower.setValue(HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)
                .setValue(ACTIVE, false);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, HALF);
    }

    /** Needs the block above free too, for its upper half. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        if (above.getY() >= context.getLevel().getMaxBuildHeight()
                || !context.getLevel().getBlockState(above).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            @Nullable net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(pos.above(), upper(state), Block.UPDATE_ALL);
    }

    /** An upper half with no rig under it goes. (A lower half alone is an old rig, and stays.) */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (side == Direction.DOWN && isUpper(state)
                && !(neighbour.getBlock() instanceof DrillRigBlock && !isUpper(neighbour))) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbour, level, pos, neighbourPos);
    }

    /** Breaking the upper half in creative takes the rig without dropping it, as a door does. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && isUpper(state)) {
            BlockPos below = pos.below();
            if (level.getBlockState(below).getBlock() instanceof DrillRigBlock) {
                level.setBlock(below, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new DrillRigBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || isUpper(state) ? null
                : createTickerHelper(type, RedPlanetBlockEntities.DRILL_RIG.get(), DrillRigBlockEntity::serverTick);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand,
            BlockHitResult hitResult) {
        // A bucket fills or empties the coolant tank; anything else opens the rig.
        if (net.neoforged.neoforge.fluids.FluidUtil.getFluidHandler(stack).isPresent()
                && level.getBlockEntity(lowerPos(pos, state)) instanceof DrillRigBlockEntity drill) {
            if (level.isClientSide) {
                return net.minecraft.world.ItemInteractionResult.SUCCESS;
            }
            return net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, drill.coolant())
                    ? net.minecraft.world.ItemInteractionResult.CONSUME
                    : net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockPos lower = lowerPos(pos, state);
        if (level.getBlockEntity(lower) instanceof DrillRigBlockEntity drill) {
            player.openMenu(drill, lower);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DrillRigBlockEntity drill) {
            for (int i = 0; i < drill.output().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), drill.output().getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        // The upper half gone any other way (mined, blown up) takes the rig, which drops itself.
        if (!level.isClientSide && isUpper(state) && !newState.is(this)) {
            BlockState below = level.getBlockState(pos.below());
            if (below.getBlock() instanceof DrillRigBlock && !isUpper(below)) {
                level.destroyBlock(pos.below(), true);
            }
        }
    }

    /** Grit thrown up from the shaft while it bores. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!state.getValue(ACTIVE) || isUpper(state)) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.4, pos.getZ() + 0.3 + random.nextDouble() * 0.4,
                    (random.nextDouble() - 0.5) * 0.04, 0.04, (random.nextDouble() - 0.5) * 0.04);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isUpper(state) ? UPPER_SHAPE : SHAPE;
    }

    /** The lower half draws the whole derrick; the upper half is only there to take up the space. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return isUpper(state) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
