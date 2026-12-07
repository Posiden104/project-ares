package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.power.PowerNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * A basic solar panel: a low, flat block that makes a little power in daylight under open sky.
 * Cheap on purpose — the step after the RTG, not a replacement for it, since it does nothing at night.
 *
 * <p>Touching panels share their power as one network, and pass it on through cables
 * ({@link PowerNetworks}). Dust settles on a panel under open sky, faster in a storm, and each level
 * of it costs a quarter of the output; use the panel with an empty hand to wipe it clean, or a brush to
 * sweep the panels around it too.
 *
 * <p>Stood on a {@link RedPlanetBlocks#SOLAR_SCAFFOLD solar frame}, a panel is tilted 45° on a post, its
 * cells facing the way the player faced when placing it ({@link #FACING}, {@link #FRAMED}). On the
 * ground it lies flat. The tilt is the look only: output is the same either way. On a
 * {@link SolarTrackerBlock solar tracker} it is turned through the day to follow the sun, and makes a
 * little more.
 */
public class SolarPanelBlock extends BaseEntityBlock {
    public static final MapCodec<SolarPanelBlock> CODEC = simpleCodec(SolarPanelBlock::new);
    /** Making power right now. Lets the tooltip mods say so from the block state alone. */
    public static final BooleanProperty GENERATING = BooleanProperty.create("generating");
    /** How dusty the cells are, 0 to 3. Drawn on the panel and read by the tooltips. */
    public static final IntegerProperty DUST = IntegerProperty.create("dust", 0, Tuning.SOLAR_DUST_MAX);
    /** The way a tilted panel's cells face. Kept on a flat panel too, for when a frame goes in under it. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Standing on a solar frame, so tilted. */
    public static final BooleanProperty FRAMED = BooleanProperty.create("framed");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);
    /** A tilted panel, as four steps rising away from the way it faces. */
    private static final Map<Direction, VoxelShape> TILTED = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (int step = 0; step < 4; step++) {
                // Step 0 is the low edge, at the side the cells face.
                int near = step * 4;
                int far = near + 4;
                int height = far;
                shape = Shapes.or(shape, switch (facing) {
                    case NORTH -> Block.box(0, 0, near, 16, height, far);
                    case SOUTH -> Block.box(0, 0, 16 - far, 16, height, 16 - near);
                    case WEST -> Block.box(near, 0, 0, far, height, 16);
                    default -> Block.box(16 - far, 0, 0, 16 - near, height, 16);
                });
            }
            TILTED.put(facing, shape);
        }
    }

    public SolarPanelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GENERATING, false).setValue(DUST, 0)
                .setValue(FACING, Direction.SOUTH).setValue(FRAMED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /** Its output at clear midday, before dust, in FE a tick. */
    public int peak() {
        return Tuning.SOLAR_PEAK_PER_TICK;
    }

    /** How fast dust settles on it, against a basic panel's 1. */
    public float dustRate() {
        return 1.0F;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GENERATING, DUST, FACING, FRAMED);
    }

    /** Cells toward the player; tilted if it goes onto a frame. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(FRAMED, onFrame(context.getLevel(), context.getClickedPos()));
    }

    /** A frame put in under it, or taken away, tilts it or lays it flat. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.DOWN) {
            if (neighbour.getBlock() instanceof SolarTrackerBlock) {
                // On a tracker the panel's tilt is the tracker's to set, as the sun moves.
                return state;
            }
            return state.setValue(FRAMED, neighbour.getBlock() instanceof SolarScaffoldBlock);
        }
        return state;
    }

    private static boolean onFrame(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof SolarScaffoldBlock;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FRAMED) ? TILTED.get(state.getValue(FACING)) : SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.SOLAR_PANEL.get(), SolarPanelBlockEntity::serverTick);
    }

    // --- Cleaning ---

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        return clean(state, level, pos, player) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    /**
     * A brush sweeps a 3x3 patch of panels at once — the one used and every panel around it on the
     * same level — without spending durability.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_BRUSH)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int cleaned = 0;
        for (BlockPos each : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            BlockState there = level.getBlockState(each);
            if (there.getBlock() instanceof SolarPanelBlock && wipe(there, level, each.immutable())) {
                cleaned++;
            }
        }
        if (cleaned == 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.BRUSH_SAND, SoundSource.BLOCKS, 0.8F, 1.0F);
            player.displayClientMessage(cleaned == 1
                    ? Component.translatable("message.redplanet.solar_panel.cleaned")
                    : Component.translatable("message.redplanet.solar_panel.cleaned_many", cleaned), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean clean(BlockState state, Level level, BlockPos pos, Player player) {
        if (!wipe(state, level, pos)) {
            return false;
        }
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.BRUSH_SAND, SoundSource.BLOCKS, 0.8F, 1.0F);
            player.displayClientMessage(Component.translatable("message.redplanet.solar_panel.cleaned"), true);
        }
        return true;
    }

    /** Clears one panel's dust, with a puff of it. Returns false if it was already clean. */
    private static boolean wipe(BlockState state, Level level, BlockPos pos) {
        if (state.getValue(DUST) == 0) {
            return false;
        }
        if (level instanceof ServerLevel server) {
            server.setBlock(pos, state.setValue(DUST, 0), Block.UPDATE_CLIENTS);
            if (server.getBlockEntity(pos) instanceof SolarPanelBlockEntity panel) {
                panel.clean();
            }
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, RedPlanetBlocks.REGOLITH.get().defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 12, 0.3, 0.05, 0.3, 0.02);
        }
        return true;
    }

    // --- Keep the power network cache honest ---

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            PowerNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            PowerNetworks.invalidate(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        PowerNetworks.invalidate(level, pos);
    }
}
