package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
 * Makes a sealed room breathable.
 *
 * <p>A generator touching a sealed room's air pressurises it while it runs: anyone inside refills
 * instead of slowly leaking. It runs while it has power and no redstone signal is switching it off.
 * Use it to open its four tank slots: while running, it fills any O2 tanks put there.
 *
 * <p>{@link #ACTIVE} carries "running right now" on the block state, which is what lets the
 * sealed-room flood fill — already reading every wall block it touches — notice a working generator
 * without opening a block entity. It also lights the generator up, so the player can see it too.
 *
 * <p>Its face shows four states: dark when switched off, red when switched on but without power
 * ({@link #ENABLED} and not {@link #ACTIVE} — no extra property needed), blue when running, and
 * yellow when running with no sealed room to feed ({@link #LEAKING}).
 */
public class OxygenGeneratorBlock extends BaseEntityBlock {
    public static final MapCodec<OxygenGeneratorBlock> CODEC = simpleCodec(OxygenGeneratorBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    /**
     * On unless a redstone signal (a lever beside it, say) holds it off. Off, it draws nothing and
     * leaves its RTG's power to bank up for something else — how a survivor with one RTG gets the
     * fabricator through its first craft.
     */
    public static final BooleanProperty ENABLED = BooleanProperty.create("enabled");
    /**
     * Running, but none of the spaces it touches is a sealed room: the air it makes is venting
     * straight out. Glows yellow instead of blue, so a player can see a leak from the generator
     * itself rather than only from their oxygen bar.
     */
    public static final BooleanProperty LEAKING = BooleanProperty.create("leaking");

    public OxygenGeneratorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false).setValue(ENABLED, true).setValue(LEAKING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, ENABLED, LEAKING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ENABLED, !context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OxygenGeneratorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.OXYGEN_GENERATOR.get(), OxygenGeneratorBlockEntity::serverTick);
    }

    /** Empty-handed use opens its tank slots. */
    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof OxygenGeneratorBlockEntity generator) {
            player.openMenu(generator, pos);
        }
        return InteractionResult.CONSUME;
    }

    /** A redstone signal switches it off; losing the signal switches it back on. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        boolean enabled = !level.hasNeighborSignal(pos);
        if (enabled != state.getValue(ENABLED)) {
            level.setBlock(pos, switched(state, enabled), Block.UPDATE_ALL);
            level.playSound(null, pos, enabled ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.BLOCKS, 0.3F, 1.8F);
        }
    }

    /**
     * The state switched on or off. Switching off stops it at once, not on its next tick, so the room's
     * state follows the lever.
     */
    static BlockState switched(BlockState state, boolean enabled) {
        return state.setValue(ENABLED, enabled)
                .setValue(ACTIVE, enabled && state.getValue(ACTIVE))
                .setValue(LEAKING, enabled && state.getValue(LEAKING));
    }

    /** Breaking it spills its tanks. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof OxygenGeneratorBlockEntity generator) {
            for (net.minecraft.world.item.ItemStack stack : generator.contents()) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** Whether this state is a generator that is currently running. */
    public static boolean isRunning(BlockState state) {
        return state.getBlock() instanceof OxygenGeneratorBlock && state.getValue(ACTIVE);
    }
}
