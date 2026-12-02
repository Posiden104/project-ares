package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import com.redplanet.RedPlanetSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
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
 * <p>A vanilla {@link DoorBlock} underneath, so air treats it like any door: shut it holds air, open it
 * lets air through.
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

    public PneumaticDoorBlock(BlockBehaviour.Properties properties) {
        super(PNEUMATIC, properties);
    }

    @Override
    public MapCodec<? extends DoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(OPEN)) {
            return super.getShape(state, level, pos, context);
        }
        // Open: only the edge against the hinge-side wall, in the plane of the shut door.
        float[] b = box(state.getValue(FACING), state.getValue(HINGE) == DoorHingeSide.RIGHT, true);
        return Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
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
