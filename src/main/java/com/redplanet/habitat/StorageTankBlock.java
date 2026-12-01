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
                .setValue(ACTION, Action.IDLE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL, ACTION);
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
            com.redplanet.client.StorageTankScreen.open(pos);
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
        return level.getBlockEntity(pos) instanceof StorageTankBlockEntity tank ? tank.comparatorSignal() : 0;
    }

    // --- Block entity ---

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageTankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.STORAGE_TANK.get(), StorageTankBlockEntity::serverTick);
    }
}
