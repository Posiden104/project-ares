package com.redplanet.machine.hangar;

import com.redplanet.Tuning;
import com.redplanet.rover.RoverEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A hangar door: one panel of a roll-up door, built as big as the opening from as many blocks as it
 * takes. All the door blocks touching each other open and close together. Shut, it is a solid wall that
 * holds air, so a hangar with its doors shut can be a pressurised garage; open, it rolls away and the
 * gap is clear.
 *
 * <p>It opens for: a hand on any of its blocks; a redstone signal; and a hangar controller, whose bay
 * it closes off, for Deploy and when a rover with a driver comes near ({@link HangarBlockEntity}). It
 * closes itself {@link Tuning#HANGAR_DOOR_CLOSE_DELAY} ticks after it was last needed: no signal, no
 * driven rover within {@link Tuning#HANGAR_DOOR_OPEN_REACH} blocks, and nothing standing in the gap.
 */
public class HangarDoorBlock extends Block {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public HangarDoorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Joins a door that is open, so a new panel does not stand alone in the gap.
        for (Direction side : Direction.values()) {
            BlockState next = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (next.getBlock() instanceof HangarDoorBlock && next.getValue(OPEN)) {
                return defaultBlockState().setValue(OPEN, true);
            }
        }
        return defaultBlockState();
    }

    // --- Shapes: a solid block shut, nothing at all open ---

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    // --- Opening ---

    /** A hangar remote (or remote panel) clicked on it links to the hangar instead. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof HangarRemoteItem || stack.getItem() instanceof HangarRemotePanelItem) {
            return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            setOpen(level, pos, !state.getValue(OPEN));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide && level.hasNeighborSignal(pos) && !state.getValue(OPEN)) {
            setOpen(level, pos, true);
        }
    }

    /** The door blocks joined to the one at {@code pos}, it included. */
    public static List<BlockPos> door(BlockGetter level, BlockPos pos) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(pos.immutable());
        seen.add(pos.immutable());
        while (!open.isEmpty() && found.size() < Tuning.HANGAR_DOOR_MAX_BLOCKS) {
            BlockPos at = open.poll();
            if (!(level.getBlockState(at).getBlock() instanceof HangarDoorBlock)) {
                continue;
            }
            found.add(at);
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.add(next)) {
                    open.add(next);
                }
            }
        }
        return found;
    }

    /** Opens or shuts the whole door that {@code pos} is part of. Opening it also sets it to close itself. */
    public static void setOpen(Level level, BlockPos pos, boolean open) {
        List<BlockPos> door = door(level, pos);
        boolean changed = false;
        for (BlockPos at : door) {
            BlockState state = level.getBlockState(at);
            if (state.getValue(OPEN) != open) {
                level.setBlock(at, state.setValue(OPEN, open), Block.UPDATE_ALL);
                changed = true;
            }
        }
        if (!door.isEmpty() && open) {
            level.scheduleTick(door.get(0), level.getBlockState(door.get(0)).getBlock(), Tuning.HANGAR_DOOR_CLOSE_DELAY);
        }
        if (changed) {
            level.playSound(null, pos, open ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT,
                    SoundSource.BLOCKS, 0.8F, 0.6F);
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6F, 0.7F);
        }
    }

    /** Whether anything stands in the door's gap, so it must not shut. */
    public static boolean blocked(Level level, List<BlockPos> door) {
        AABB space = null;
        for (BlockPos at : door) {
            space = space == null ? new AABB(at) : space.minmax(new AABB(at));
        }
        return space != null
                && !level.getEntitiesOfClass(Entity.class, space, e -> e.isAlive() && !e.isSpectator()).isEmpty();
    }

    /** Whether the door the given blocks make is still needed open. */
    public static boolean needed(Level level, List<BlockPos> door) {
        AABB space = null;
        for (BlockPos at : door) {
            if (level.hasNeighborSignal(at)) {
                return true;
            }
            space = space == null ? new AABB(at) : space.minmax(new AABB(at));
        }
        if (space == null) {
            return false;
        }
        if (!level.getEntitiesOfClass(Entity.class, space, e -> e.isAlive() && !e.isSpectator()).isEmpty()) {
            return true;
        }
        return !level.getEntitiesOfClass(RoverEntity.class, space.inflate(Tuning.HANGAR_DOOR_OPEN_REACH),
                rover -> rover.isAlive() && rover.getControllingPassenger() != null).isEmpty();
    }

    /** Time to close: unless it is still needed, in which case it looks again later. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) {
            return;
        }
        List<BlockPos> door = door(level, pos);
        if (needed(level, door)) {
            level.scheduleTick(pos, this, Tuning.HANGAR_DOOR_CLOSE_DELAY);
        } else {
            setOpen(level, pos, false);
        }
    }
}
