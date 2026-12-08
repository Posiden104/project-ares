package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * An airlock's control panel: press it and the airlock is pumped down to vacuum, or filled back to
 * full, over a few seconds. Mount one on each side of the airlock: on its outer wall, facing outside,
 * and on its inner wall, facing into the habitat.
 *
 * <p>It works on the room on the far side of the wall it is mounted on; if there is no closed room there
 * (it is mounted inside the airlock itself, say), on the room it is in. Either way only a room of up to
 * {@link com.redplanet.Tuning#AIRLOCK_MAX_VOLUME} blocks: an airlock, never the whole habitat.
 *
 * <p>Its face is a pressure gauge: a blue column of light as high as the airlock is full of air
 * ({@link #GAUGE}), and a light in the top corner, green when that matches the air on the panel's own
 * side of the wall (safe to open the door beside it), red when it does not; both dark when it finds no
 * airlock. Doors linked to it with a config-mode wrench ({@link AirlockLinks}) open by themselves at the
 * end of a cycle if their two sides match, and are shut first when it is pressed. A redstone pulse
 * presses it too. See {@link AirlockControllerBlockEntity} for where
 * the air goes.
 */
public class AirlockControllerBlock extends BaseEntityBlock {
    public static final MapCodec<AirlockControllerBlock> CODEC = simpleCodec(AirlockControllerBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final EnumProperty<Status> STATUS = EnumProperty.create("status", Status.class);
    /** Steps on the gauge, from empty to full. */
    public static final int GAUGE_STEPS = 8;
    /** How full of air the airlock is, in gauge steps. */
    public static final IntegerProperty GAUGE = IntegerProperty.create("gauge", 0, GAUGE_STEPS);

    /** The gauge's colour. */
    public enum Status implements StringRepresentable {
        /** No airlock found: dark. */
        NONE("none"),
        /** The airlock's pressure matches the panel's side: green. */
        MATCHED("matched"),
        /** It does not: red. */
        UNMATCHED("unmatched");

        private final String name;

        Status(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
            Direction.NORTH, Block.box(4, 3, 15, 12, 13, 16),
            Direction.SOUTH, Block.box(4, 3, 0, 12, 13, 1),
            Direction.WEST, Block.box(15, 3, 4, 16, 13, 12),
            Direction.EAST, Block.box(0, 3, 4, 1, 13, 12));

    public AirlockControllerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false)
                .setValue(STATUS, Status.NONE).setValue(GAUGE, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, STATUS, GAUGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isHorizontal() ? clicked : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing)
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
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

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AirlockControllerBlockEntity controller) {
            controller.press(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A redstone signal arriving presses it. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
            BlockPos neighbourPos, boolean movedByPiston) {
        if (level.isClientSide) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
            if (powered && level.getBlockEntity(pos) instanceof AirlockControllerBlockEntity controller) {
                controller.press(null);
            }
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirlockControllerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.AIRLOCK_CONTROLLER.get(),
                        AirlockControllerBlockEntity::serverTick);
    }
}
