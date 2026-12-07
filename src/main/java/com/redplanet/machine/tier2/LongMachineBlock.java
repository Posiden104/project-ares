package com.redplanet.machine.tier2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * A machine two blocks long: the tier 2 machines (see {@code docs/tier2-machines.md}).
 *
 * <p>The {@link Part#HEAD} is where it was placed and holds the block entity; the {@link Part#TAIL}
 * runs off to the placing player's right, as they face the machine's front. The tail hands everything
 * to the head: power, items and coolant pipes connect to either block, and using either opens the
 * machine. Breaking either takes both, and only the head drops the item.
 */
public abstract class LongMachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    /** Which end of the machine a block is. */
    public enum Part implements StringRepresentable {
        HEAD("head"),
        TAIL("tail");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** A low body with a raised back: not a full cube, so neighbours still show around it. */
    private static final VoxelShape SHAPE_NORTH = Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(0, 10, 7, 16, 16, 16));
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(0, 10, 0, 16, 16, 9));
    private static final VoxelShape SHAPE_WEST = Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(7, 10, 0, 16, 16, 16));
    private static final VoxelShape SHAPE_EAST = Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(0, 10, 0, 9, 16, 16));

    protected LongMachineBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** The other block's direction from the head: to the right of someone facing the front. */
    public static Direction tailDirection(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** Where the head is, from either block. */
    public static BlockPos head(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.HEAD ? pos : pos.relative(tailDirection(state.getValue(FACING)).getOpposite());
    }

    /** Where the other block of the pair is. */
    public static BlockPos partner(BlockPos pos, BlockState state) {
        Direction tail = tailDirection(state.getValue(FACING));
        return state.getValue(PART) == Part.HEAD ? pos.relative(tail) : pos.relative(tail.getOpposite());
    }

    /** The head's block entity, from either block, or null. */
    public static @Nullable BlockEntity headEntity(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LongMachineBlock)) {
            return null;
        }
        return level.getBlockEntity(head(pos, state));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** The front faces the player; the tail's place must be free. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos tail = context.getClickedPos().relative(tailDirection(facing));
        Level level = context.getLevel();
        if (!level.getWorldBorder().isWithinBounds(tail) || !level.getBlockState(tail).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, Part.HEAD);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlock(partner(pos, state), state.setValue(PART, Part.TAIL), Block.UPDATE_ALL);
        }
    }

    /** Breaking the tail in creative takes the head too, without dropping it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.TAIL) {
            BlockPos head = partner(pos, state);
            if (level.getBlockState(head).getBlock() == this) {
                level.setBlock(head, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** One block gone takes the other: the head is broken (so it drops) if it is the one left. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (state.getValue(PART) == Part.HEAD && !state.is(newState.getBlock())) {
            spill(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level.isClientSide || newState.is(this)) {
            return;
        }
        BlockPos other = partner(pos, state);
        BlockState there = level.getBlockState(other);
        if (there.getBlock() != this) {
            return;
        }
        if (there.getValue(PART) == Part.HEAD) {
            level.destroyBlock(other, true);
        } else {
            level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Drops what the machine holds; the head is going. */
    protected abstract void spill(Level level, BlockPos head);

    /** Opens the machine's screen. */
    protected abstract void open(Level level, BlockPos head, Player player);

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        open(level, head(pos, state), player);
        return InteractionResult.CONSUME;
    }

    /** A bucket fills or empties the coolant tank; anything else opens the machine. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (FluidUtil.getFluidHandler(stack).isPresent()
                && level.getBlockEntity(head(pos, state)) instanceof Tier2Support.Holder machine) {
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            return FluidUtil.interactWithFluidHandler(player, hand, machine.support().coolant())
                    ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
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
        // Mirroring would swap which side the tail is on; keep it a rotation instead.
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Only the head has a block entity. */
    protected static boolean isHead(BlockState state) {
        return state.getValue(PART) == Part.HEAD;
    }
}
