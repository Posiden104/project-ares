package com.redplanet.habitat;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.gas.Gas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A one-block pressure tank for one gas that is not air: the hydrogen tank and the methane tank.
 *
 * <p>It holds {@link com.redplanet.Tuning#GAS_TANK_CAPACITY} of its gas and nothing else. Joined to a
 * duct run of its gas, it shares with the other tanks of that gas on the run, each face as the wrench's
 * gas setting says: a face that gives out fills the tanks that take in, until they are equally full. A
 * run that joins two kinds of gas (a hydrogen tank and an oxygen generator, say) carries nothing at all
 * until it is cut apart, and the tank says so. See {@link GasTankBlockEntity}.
 */
public class GasTankBlock extends BaseEntityBlock {
    public static final MapCodec<GasTankBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Gas.CODEC.fieldOf("gas").forGetter(GasTankBlock::gas),
            com.mojang.serialization.Codec.DOUBLE.optionalFieldOf("capacity", com.redplanet.Tuning.GAS_TANK_CAPACITY)
                    .forGetter(GasTankBlock::capacity),
            propertiesCodec()).apply(instance, GasTankBlock::new));

    /** On a duct run that joins two kinds of gas, so it can share nothing. */
    public static final BooleanProperty BLOCKED = BooleanProperty.create("blocked");

    private final Gas gas;
    private final double capacity;

    /** A hydrogen or methane tank, holding {@link com.redplanet.Tuning#GAS_TANK_CAPACITY}. */
    public GasTankBlock(Gas gas, BlockBehaviour.Properties properties) {
        this(gas, com.redplanet.Tuning.GAS_TANK_CAPACITY, properties);
    }

    /**
     * A tank of {@code gas} holding {@code capacity}: the propellant tanks are these, bigger. A tank of
     * {@link Gas#O2} is the oxygen propellant tank, which holds pure oxygen: it joins air ducts, but
     * refuses any gas with CO2 in it.
     */
    public GasTankBlock(Gas gas, double capacity, BlockBehaviour.Properties properties) {
        super(properties);
        this.gas = gas;
        this.capacity = capacity;
        registerDefaultState(stateDefinition.any().setValue(BLOCKED, false));
    }

    /** The gas it holds. */
    public Gas gas() {
        return gas;
    }

    /** The most it holds, in blocks at full pressure. */
    public double capacity() {
        return capacity;
    }

    /** Its gas's name for players: "Oxygen" for the oxygen propellant tank, not "Air". */
    public net.minecraft.network.chat.Component gasLabel() {
        return gas == Gas.O2 ? net.minecraft.network.chat.Component.translatable("gas.redplanet.o2") : gas.kindLabel();
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BLOCKED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How full it is, 0 for empty to 15 for full. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GasTankBlockEntity tank ? tank.comparatorSignal() : 0;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GasTankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.GAS_TANK.get(), GasTankBlockEntity::serverTick);
    }
}
