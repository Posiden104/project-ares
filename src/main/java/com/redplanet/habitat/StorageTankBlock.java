package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A storage tank: holds spare air, lets it out into a room quickly, or pumps a room out into itself.
 *
 * <p>Two blocks tall. The lower half holds the air and does the work ({@link StorageTankBlockEntity});
 * the upper half is shell and light, and passes power, gas and clicks down to it. Breaking either half
 * takes the whole tank. A tank from before tanks were tall (one block, no upper half) grows its upper
 * half as soon as the space above it is free.
 *
 * <p>It works with the rooms touching its faces, and through any {@link DuctBlock ducts} touching it,
 * with the rooms their {@link SupplyVentBlock supply vents} face (letting air out only; it pumps only
 * the rooms it touches). Oxygen generators fill it when they have nothing else to do. Use it to set what
 * it does. See {@link StorageTankBlockEntity}.
 *
 * <p>It is a solid block, so it holds air like a wall and can be built into one: an airlock wall, say,
 * with the airlock on one side.
 */
public class StorageTankBlock extends BaseEntityBlock {
    public static final MapCodec<StorageTankBlock> CODEC = simpleCodec(StorageTankBlock::new);
    /** The way its gauge faces. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** How full its gauge reads, in quarters: 0 is empty, 4 is full. */
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 4);
    public static final EnumProperty<Action> ACTION = EnumProperty.create("action", Action.class);
    /** Which half this is. The lower half has the block entity. */
    public static final EnumProperty<net.minecraft.world.level.block.state.properties.DoubleBlockHalf> HALF =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;

    /** What it is doing right now: its light. */
    public enum Action implements StringRepresentable {
        IDLE("idle"),
        RELEASING("releasing"),
        PUMPING("pumping");

        private final String name;

        Action(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public StorageTankBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILL, 0)
                .setValue(ACTION, Action.IDLE)
                .setValue(HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL, ACTION, HALF);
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

    /** The upper half to go over this lower half. */
    public static BlockState upper(BlockState lower) {
        return lower.setValue(HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
    }

    public static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
    }

    /** Where the tank's lower half is, from either half. */
    public static BlockPos lowerPos(BlockPos pos, BlockState state) {
        return isUpper(state) ? pos.below() : pos;
    }

    /** The tank at {@code pos}, from either half, or null if there is none. */
    public static @Nullable StorageTankBlockEntity tankAt(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof StorageTankBlock)) {
            return null;
        }
        return level.getBlockEntity(lowerPos(pos, state)) instanceof StorageTankBlockEntity tank ? tank : null;
    }

    /** An upper half with no lower half under it goes. (A lower half alone is an old tank, and stays.) */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (side == Direction.DOWN && isUpper(state)
                && !(neighbour.getBlock() instanceof StorageTankBlock && !isUpper(neighbour))) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbour, level, pos, neighbourPos);
    }

    /** Breaking the upper half in creative takes the lower half without dropping it, as a door does. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && isUpper(state)) {
            BlockPos below = pos.below();
            if (level.getBlockState(below).getBlock() instanceof StorageTankBlock) {
                level.setBlock(below, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The upper half gone any other way (mined, blown up) takes the lower half, which drops the tank. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide && isUpper(state) && !newState.is(this)) {
            BlockState below = level.getBlockState(pos.below());
            if (below.getBlock() instanceof StorageTankBlock && !isUpper(below)) {
                level.destroyBlock(pos.below(), true);
            }
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Use it to set what it does. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide) {
            // Named only here, so a dedicated server never loads the client class.
            com.redplanet.client.StorageTankScreen.open(lowerPos(pos, state));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How full it is, 0 for empty to 15 for full. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        StorageTankBlockEntity tank = tankAt(level, pos);
        return tank != null ? tank.comparatorSignal() : 0;
    }

    // --- Block entity ---

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new StorageTankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || isUpper(state)
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.STORAGE_TANK.get(), StorageTankBlockEntity::serverTick);
    }
}
