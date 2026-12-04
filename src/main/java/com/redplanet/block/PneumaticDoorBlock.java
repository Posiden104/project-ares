package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import com.redplanet.RedPlanetSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pneumatic door: a panel that slides sideways into the wall beside it instead of swinging, with a
 * smooth electric whoosh. Opens by hand or on a redstone signal, like any door.
 *
 * <p>It slides toward its hinge side, so the hinge (set as you place it, as for any door) says which
 * wall it disappears into. Open, all that is left in the doorway is the panel's leading edge against
 * that wall; the rest is clear to walk and for air to pass.
 *
 * <p>The panel slides over {@link #SLIDE_STEPS} steps of {@link #TICKS_PER_STEP} ticks rather than
 * jumping: {@link #OPEN} is where it is headed, {@link #SLIDE} where the panel is (0 shut). The lower
 * half runs the slide and the upper half copies it, as door halves copy each other.
 *
 * <p>A vanilla {@link DoorBlock} underneath, so air treats it like any door: it lets air through from
 * the moment it starts to open until it has slid fully shut again.
 */
public class PneumaticDoorBlock extends DoorBlock {
    public static final BlockSetType PNEUMATIC = BlockSetType.register(new BlockSetType(
            "redplanet_pneumatic",
            true,
            true,
            false,
            BlockSetType.PressurePlateSensitivity.EVERYTHING,
            SoundType.METAL,
            RedPlanetSounds.PNEUMATIC_DOOR_EVENT,
            RedPlanetSounds.PNEUMATIC_DOOR_EVENT,
            RedPlanetSounds.PNEUMATIC_DOOR_EVENT,
            RedPlanetSounds.PNEUMATIC_DOOR_EVENT,
            net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
            net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_OFF,
            net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON));

    public static final MapCodec<PneumaticDoorBlock> CODEC = simpleCodec(PneumaticDoorBlock::new);

    /** Steps from shut to open. */
    public static final int SLIDE_STEPS = 5;
    /** Ticks per step: about half a second from shut to fully open. */
    public static final int TICKS_PER_STEP = 2;
    /** How far the panel has slid: 0 shut, {@link #SLIDE_STEPS} open. */
    public static final IntegerProperty SLIDE = IntegerProperty.create("slide", 0, SLIDE_STEPS);

    public PneumaticDoorBlock(BlockBehaviour.Properties properties) {
        super(PNEUMATIC, properties);
        registerDefaultState(defaultBlockState().setValue(SLIDE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SLIDE);
    }

    /** Whether the panel is anywhere but fully shut: air gets past it. */
    public static boolean ajar(BlockState state) {
        return state.getValue(OPEN) || state.getValue(SLIDE) > 0;
    }

    /** Told to open or shut (by hand, redstone, anything): the lower half starts the panel moving. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.LOWER
                && state.getValue(SLIDE) != target(state) && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, TICKS_PER_STEP);
        }
    }

    /** One step toward where it is headed; the upper half follows through the shape update. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int slide = state.getValue(SLIDE);
        int target = target(state);
        if (slide == target) {
            return;
        }
        int next = slide + Integer.signum(target - slide);
        level.setBlock(pos, state.setValue(SLIDE, next), Block.UPDATE_ALL);
        if (next != target) {
            level.scheduleTick(pos, this, TICKS_PER_STEP);
        }
    }

    private static int target(BlockState state) {
        return state.getValue(OPEN) ? SLIDE_STEPS : 0;
    }

    @Override
    public MapCodec<? extends DoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Where the panel is now: open, only the edge against the hinge-side wall is left.
        float[] b = box(state.getValue(FACING), state.getValue(HINGE) == DoorHingeSide.RIGHT, state.getValue(SLIDE));
        return Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /**
     * The panel's box part way through its slide, in pixels: {@code slide} steps of
     * {@link #SLIDE_STEPS} toward the hinge-side wall. Its width shrinks from the full 16 to the open
     * edge's 1, keeping to the hinge side.
     */
    public static float[] box(net.minecraft.core.Direction facing, boolean right, int slide) {
        float[] shut = box(facing, right, false);
        if (slide <= 0) {
            return shut;
        }
        float[] open = box(facing, right, true);
        if (slide >= SLIDE_STEPS) {
            return open;
        }
        float width = 16.0F - 15.0F * slide / SLIDE_STEPS;
        float[] b = shut.clone();
        int lo = facing.getAxis() == net.minecraft.core.Direction.Axis.Z ? 0 : 2;
        if (open[lo] == 0.0F) {
            b[lo] = 0.0F;
            b[lo + 3] = width;
        } else {
            b[lo] = 16.0F - width;
            b[lo + 3] = 16.0F;
        }
        return b;
    }

    /**
     * The panel's box when shut or open, in pixels, for this facing and hinge. The models are built
     * from the same boxes, so what you see is what you bump into.
     */
    public static float[] box(net.minecraft.core.Direction facing, boolean right, boolean open) {
        float t = 3.0F;
        if (!open) {
            return switch (facing) {
                case NORTH -> new float[] {0, 0, 16 - t, 16, 16, 16};
                case SOUTH -> new float[] {0, 0, 0, 16, 16, t};
                case WEST -> new float[] {16 - t, 0, 0, 16, 16, 16};
                default -> new float[] {0, 0, 0, t, 16, 16};
            };
        }
        return switch (facing) {
            case NORTH -> right ? new float[] {15, 0, 16 - t, 16, 16, 16} : new float[] {0, 0, 16 - t, 1, 16, 16};
            case SOUTH -> right ? new float[] {0, 0, 0, 1, 16, t} : new float[] {15, 0, 0, 16, 16, t};
            case WEST -> right ? new float[] {16 - t, 0, 0, 16, 16, 1} : new float[] {16 - t, 0, 15, 16, 16, 16};
            default -> right ? new float[] {0, 0, 15, t, 16, 16} : new float[] {0, 0, 0, t, 16, 1};
        };
    }
}
