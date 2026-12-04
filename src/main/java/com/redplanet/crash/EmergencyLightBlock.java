package com.redplanet.crash;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.Wrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A caged emergency light, on a wall, a floor or a ceiling ({@link #FACING} is the way it shines). A
 * wrench steps it through its {@link Mode modes}: white, red, slow-pulsing white, slow-pulsing red. The
 * pulse is in the lens texture; the light it gives is the same in every mode.
 */
public class EmergencyLightBlock extends Block implements Wrenchable {
    public static final MapCodec<EmergencyLightBlock> CODEC = simpleCodec(EmergencyLightBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);

    public enum Mode implements StringRepresentable {
        WHITE("white"), RED("red"), PULSE_WHITE("pulse_white"), PULSE_RED("pulse_red");

        private final String name;

        Mode(String name) {
            this.name = name;
        }

        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(4, 4, 13, 12, 12, 16),
            Direction.SOUTH, Block.box(4, 4, 0, 12, 12, 3),
            Direction.WEST, Block.box(13, 4, 4, 16, 12, 12),
            Direction.EAST, Block.box(0, 4, 4, 3, 12, 12),
            Direction.UP, Block.box(4, 0, 4, 12, 3, 12),
            Direction.DOWN, Block.box(4, 13, 4, 12, 16, 12)));

    public EmergencyLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MODE, Mode.WHITE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE);
    }

    /** Against the face it was placed on, shining away from it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public void wrench(Level level, BlockPos pos, BlockState state, Player player, Direction face) {
        Mode mode = state.getValue(MODE).next();
        level.setBlock(pos, state.setValue(MODE, mode), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5F, 1.4F);
        player.displayClientMessage(Component.translatable("message.redplanet.emergency_light.mode",
                Component.translatable("emergency_light.redplanet.mode." + mode.getSerializedName())), true);
    }
}
