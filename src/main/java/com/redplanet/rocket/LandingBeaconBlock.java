package com.redplanet.rocket;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A landing beacon: rockets arriving from another world come down by it ({@link RocketLandings}). Beside a finished
 * launch pad they land on the pad, otherwise on flat ground next to the beacon. The pilot picks one in the flight
 * plan before launch ({@link RocketEntity#chooseFlightPlan}).
 *
 * <p>It runs on its own small radio cell, so it needs no power. A redstone signal switches it off. Name it with a
 * name tag, or in an anvil before placing it, to tell several apart.
 */
public class LandingBeaconBlock extends Block implements EntityBlock {
    public static final MapCodec<LandingBeaconBlock> CODEC = simpleCodec(LandingBeaconBlock::new);
    /** Held off by redstone. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final VoxelShape SHAPE = Shapes.or(box(2, 0, 2, 14, 4, 14), box(6, 4, 6, 10, 11, 10));

    public LandingBeaconBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LandingBeaconBlockEntity(pos, state);
    }

    /** Tells the world's list about it: where it is, its name and whether it is on. */
    private static void announce(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            LandingBeacons.get(server).read(server, pos);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        announce(level, pos);
    }

    /** After the item's name has reached the block entity. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        announce(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level instanceof ServerLevel server && !newState.is(this)) {
            LandingBeacons.get(server).remove(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos from, boolean moving) {
        boolean powered = level.hasNeighborSignal(pos);
        if (!level.isClientSide && powered != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
            announce(level, pos);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        Component name = stack.is(Items.NAME_TAG) ? stack.get(DataComponents.CUSTOM_NAME) : null;
        if (name == null || !(level.getBlockEntity(pos) instanceof LandingBeaconBlockEntity beacon)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            beacon.setName(name);
            announce(level, pos);
            stack.consume(1, player);
            player.displayClientMessage(readout(level, pos, state), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Empty-handed, so a block can be placed against it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            announce(level, pos);
            player.displayClientMessage(readout(level, pos, state), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** "North Base · Rockets land on the pad beside it" */
    private static Component readout(Level level, BlockPos pos, BlockState state) {
        boolean off = state.getValue(POWERED);
        String what = off ? "off"
                : RocketLandings.padBy(level, pos, RocketEntity.SHIP_TIER) != null ? "heavy_pad"
                : RocketLandings.padBy(level, pos, 1) != null ? "pad" : "ground";
        return Component.translatable("message.redplanet.landing_beacon.readout", LandingBeaconBlockEntity.nameAt(level, pos),
                Component.translatable("message.redplanet.landing_beacon." + what))
                .withStyle(off ? ChatFormatting.YELLOW : ChatFormatting.AQUA);
    }
}
