package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The ship's supply locker: 27 slots, opened like a barrel.
 *
 * <p>Its other job is to start full. A locker placed by the crash site carries a loot table, which is
 * rolled the first time anyone opens it — so each player's wreck has its own kit, and a locker a
 * player places themselves is just storage.
 *
 * <p>A locker beside a fabricator or a recycler also works with it ({@link LockerLinks}). Set with a
 * wrench, it is one of:
 * <ul>
 *   <li><b>Input</b> (as placed): the machine uses what is in it as if it were in its own input slots.</li>
 *   <li><b>Output</b>: what the machine makes goes into it once the machine's own output is full.</li>
 *   <li><b>Off</b>: just a locker.</li>
 * </ul>
 * A small light on its door shows which: blue input, orange output, dark off.
 */
public class SupplyLockerBlock extends BaseEntityBlock {
    public static final MapCodec<SupplyLockerBlock> CODEC = simpleCodec(SupplyLockerBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Link> LINK =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("link", Link.class);

    /** What a locker does for the machines beside it. */
    public enum Link implements net.minecraft.util.StringRepresentable {
        INPUT("input"),
        OUTPUT("output"),
        OFF("off");

        private final String name;

        Link(String name) {
            this.name = name;
        }

        public Link next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public SupplyLockerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LINK, Link.INPUT));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LINK);
    }

    /** Door toward the player who placed it, like a furnace. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** BaseEntityBlock defaults to invisible, expecting a block entity renderer; this has a model. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SupplyLockerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SupplyLockerBlockEntity locker) {
            player.openMenu(locker);
        }
        return InteractionResult.CONSUME;
    }

    /** Breaking it spills what is inside, rather than deleting a player's stash. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
