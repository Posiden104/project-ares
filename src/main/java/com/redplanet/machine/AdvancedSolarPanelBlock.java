package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/**
 * The tier 2 solar panel: multi-junction cells, as real spacecraft fly, behind an electrostatic dust
 * shield. Each of its blocks makes {@link Tuning#ADVANCED_SOLAR_PEAK_PER_TICK} FE a tick at clear
 * midday, three times a basic panel, and dust settles on it at {@link Tuning#ADVANCED_SOLAR_DUST_RATE}
 * of the rate.
 *
 * <p>It is two blocks by two ({@link #CORNER}), laid out like the charging pad: forward and to the right
 * of the block clicked, all four places free. The north-west block is its heart and drops the item;
 * breaking any block takes the whole panel. Each block is otherwise a solar panel of its own: it joins
 * panel fields and cable networks, stands on solar frames and trackers, and is wiped clean the same way.
 */
public class AdvancedSolarPanelBlock extends SolarPanelBlock {
    public static final MapCodec<AdvancedSolarPanelBlock> CODEC = simpleCodec(AdvancedSolarPanelBlock::new);
    public static final EnumProperty<Corner> CORNER = EnumProperty.create("corner", Corner.class);

    /** A quarter of the panel, by its offset from the north-west one. */
    public enum Corner implements StringRepresentable {
        NORTH_WEST("north_west", 0, 0),
        NORTH_EAST("north_east", 1, 0),
        SOUTH_WEST("south_west", 0, 1),
        SOUTH_EAST("south_east", 1, 1);

        private final String name;
        public final int dx;
        public final int dz;

        Corner(String name, int dx, int dz) {
            this.name = name;
            this.dx = dx;
            this.dz = dz;
        }

        public static Corner of(int dx, int dz) {
            return dz == 0 ? (dx == 0 ? NORTH_WEST : NORTH_EAST) : (dx == 0 ? SOUTH_WEST : SOUTH_EAST);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public AdvancedSolarPanelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CORNER, Corner.NORTH_WEST));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CORNER);
    }

    @Override
    public int peak() {
        return Tuning.ADVANCED_SOLAR_PEAK_PER_TICK;
    }

    @Override
    public float dustRate() {
        return Tuning.ADVANCED_SOLAR_DUST_RATE;
    }

    /** The north-west block, from any of the four. */
    public static BlockPos heart(BlockPos pos, BlockState state) {
        Corner corner = state.getValue(CORNER);
        return pos.offset(-corner.dx, 0, -corner.dz);
    }

    /** The four blocks, from the heart. */
    public static List<BlockPos> parts(BlockPos heart) {
        return List.of(heart, heart.east(), heart.south(), heart.south().east());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Direction forward = context.getHorizontalDirection();
        BlockPos far = pos.relative(forward).relative(forward.getClockWise());
        BlockPos heart = new BlockPos(Math.min(pos.getX(), far.getX()), pos.getY(), Math.min(pos.getZ(), far.getZ()));
        for (BlockPos part : parts(heart)) {
            if (!part.equals(pos) && !context.getLevel().getBlockState(part).canBeReplaced(context)) {
                return null;
            }
        }
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null
                : state.setValue(CORNER, Corner.of(pos.getX() - heart.getX(), pos.getZ() - heart.getZ()));
    }

    /** Lays the other three, each tilted or flat by what it stands on. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        BlockPos heart = heart(pos, state);
        for (BlockPos part : parts(heart)) {
            if (!part.equals(pos)) {
                level.setBlock(part, state
                        .setValue(CORNER, Corner.of(part.getX() - heart.getX(), part.getZ() - heart.getZ()))
                        .setValue(FRAMED, level.getBlockState(part.below()).getBlock() instanceof SolarScaffoldBlock),
                        Block.UPDATE_ALL);
            }
        }
        if (!heart.equals(pos) && level.getBlockEntity(heart) != null) {
            level.getBlockEntity(heart).applyComponentsFromItemStack(stack);
        }
    }

    /** Breaking any block in creative takes the whole panel without dropping it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos heart = heart(pos, state);
            if (!heart.equals(pos) && level.getBlockState(heart).is(this)) {
                level.setBlock(heart, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** One block gone takes the rest: the heart breaks (dropping the panel) if it is still there. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level.isClientSide || newState.is(this)) {
            return;
        }
        BlockPos heart = heart(pos, state);
        for (BlockPos part : parts(heart)) {
            if (part.equals(pos) || !level.getBlockState(part).is(this)) {
                continue;
            }
            if (part.equals(heart)) {
                level.destroyBlock(part, true);
            } else {
                level.setBlock(part, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
