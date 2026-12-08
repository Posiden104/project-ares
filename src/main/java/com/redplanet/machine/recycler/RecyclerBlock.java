package com.redplanet.machine.recycler;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The recycler: grinds regolith and rust cobblestone down for the trace of iron in them. Slow and
 * wasteful next to mining hematite, but it needs no pickaxe — the way back from a broken one.
 *
 * <p>It is driven by hand: using its top turns the crank there (see {@link RecyclerBlockEntity#crank}).
 * A {@link MotorDriveBlock motor drive} placed on top takes the crank's place and runs it from power.
 * Using any other face opens its screen.
 */
public class RecyclerBlock extends BaseEntityBlock {
    public static final MapCodec<RecyclerBlock> CODEC = simpleCodec(RecyclerBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Working right now: lights the front, and lets the tooltip mods say so without server data. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public RecyclerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RecyclerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.RECYCLER.get(), RecyclerBlockEntity::serverTick);
    }

    /** A block held against its top is placed there (a motor drive, say) rather than turning the crank. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() == Direction.UP && stack.getItem() instanceof net.minecraft.world.item.BlockItem) {
            return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        boolean crankSide = hitResult.getDirection() == Direction.UP
                && !(level.getBlockState(pos.above()).getBlock() instanceof MotorDriveBlock);
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (crankSide && level.getBlockEntity(pos) instanceof RecyclerBlockEntity recycler) {
            if (recycler.crank()) {
                player.causeFoodExhaustion(com.redplanet.Tuning.RECYCLER_CRANK_EXHAUSTION);
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ROTATE_ITEM,
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.6F + level.random.nextFloat() * 0.2F);
            } else {
                player.displayClientMessage(net.minecraft.network.chat.Component
                        .translatable("message.redplanet.recycler.wound"), true);
            }
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof RecyclerBlockEntity recycler) {
            // The position goes to the client so its menu can find the same machine.
            player.openMenu(recycler, pos);
        }
        return InteractionResult.CONSUME;
    }

    /** Breaking it spills its contents. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RecyclerBlockEntity recycler) {
            for (ItemStack stack : recycler.contents()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
