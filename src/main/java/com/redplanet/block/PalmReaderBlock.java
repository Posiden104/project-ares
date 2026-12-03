package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A palm reader: a hand-sized touch scanner that gives a redstone signal for a second when a hand is
 * put to it. A button underneath, the size of the wall air monitor's screen, but a screen does not
 * press in: its glowing hand outline turns from red to green instead.
 */
public class PalmReaderBlock extends ButtonBlock {
    public static final BlockSetType PALM = BlockSetType.register(new BlockSetType(
            "redplanet_palm_reader",
            true,
            true,
            false,
            BlockSetType.PressurePlateSensitivity.MOBS,
            SoundType.METAL,
            SoundEvents.IRON_DOOR_CLOSE,
            SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE,
            SoundEvents.IRON_TRAPDOOR_OPEN,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
            SoundEvents.NOTE_BLOCK_BIT.value(),
            SoundEvents.NOTE_BLOCK_CHIME.value()));

    /** How long the signal lasts, in ticks: a stone button's. */
    private static final int PRESS_TICKS = 20;

    private static final Map<Direction, VoxelShape> WALL = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(3, 3, 15, 13, 13, 16),
            Direction.SOUTH, Block.box(3, 3, 0, 13, 13, 1),
            Direction.WEST, Block.box(15, 3, 3, 16, 13, 13),
            Direction.EAST, Block.box(0, 3, 3, 1, 13, 13)));
    private static final VoxelShape FLOOR_NS = Block.box(3, 0, 3, 13, 1, 13);
    private static final VoxelShape CEILING = Block.box(3, 15, 3, 13, 16, 13);

    public PalmReaderBlock(BlockBehaviour.Properties properties) {
        super(PALM, PRESS_TICKS, properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        AttachFace face = state.getValue(FACE);
        return switch (face) {
            case FLOOR -> FLOOR_NS;
            case CEILING -> CEILING;
            case WALL -> WALL.get(state.getValue(FACING));
        };
    }
}
