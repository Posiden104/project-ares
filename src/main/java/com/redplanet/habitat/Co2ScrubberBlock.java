package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
 * Removes CO2 from the rooms it touches, wearing down its filter. Needs no power.
 *
 * <p>Use it with a filter to fit one (or swap it for the one inside); sneak-use empty-handed to take
 * the filter out; use it empty-handed to read its filter and the room's CO2. A hopper can feed it a
 * new filter once the old one has broken. A comparator reads how much filter is left.
 *
 * <p>Its face shows three states: a red light with an empty bay ({@link #FILTER} off), a dim green
 * light with nothing to scrub, and a bright green light while removing CO2 ({@link #WORKING}).
 */
public class Co2ScrubberBlock extends BaseEntityBlock {
    public static final MapCodec<Co2ScrubberBlock> CODEC = simpleCodec(Co2ScrubberBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** A filter is fitted. */
    public static final BooleanProperty FILTER = BooleanProperty.create("filter");
    /** Removing CO2 right now. */
    public static final BooleanProperty WORKING = BooleanProperty.create("working");
    /** It had the power for its last interval. */
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");

    public Co2ScrubberBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILTER, false)
                .setValue(WORKING, false).setValue(POWERED, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILTER, WORKING, POWERED);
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
        return new Co2ScrubberBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.CO2_SCRUBBER.get(), Co2ScrubberBlockEntity::serverTick);
    }

    /** A filter in hand goes in, swapping out whatever filter was there. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!stack.is(RedPlanetItems.CO2_FILTER.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof Co2ScrubberBlockEntity scrubber) {
            ItemStack old = scrubber.takeFilter();
            scrubber.fitFilter(stack.split(1));
            if (!old.isEmpty()) {
                if (stack.isEmpty()) {
                    player.setItemInHand(hand, old);
                } else if (!player.getInventory().add(old)) {
                    player.drop(old, false);
                }
            }
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.8F, 1.2F);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Empty-handed: sneak to take the filter out, otherwise read the filter and the room's CO2. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof Co2ScrubberBlockEntity scrubber) {
            if (player.isShiftKeyDown() && scrubber.hasFilter()) {
                ItemStack old = scrubber.takeFilter();
                if (!player.getInventory().add(old)) {
                    player.drop(old, false);
                }
                level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.8F, 0.9F);
            } else {
                player.displayClientMessage(scrubber.statusMessage(), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How much filter is left, 0 for none or nearly spent to 15 for new. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Co2ScrubberBlockEntity scrubber ? scrubber.comparatorSignal() : 0;
    }

    /** Breaking it drops its filter. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof Co2ScrubberBlockEntity scrubber) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), scrubber.takeFilter());
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
