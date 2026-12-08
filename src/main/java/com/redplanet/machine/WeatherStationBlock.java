package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import com.redplanet.weather.DustStorm;
import com.redplanet.weather.MeteorShower;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The weather station: reads the sky and warns before a dust storm or a meteor shower.
 *
 * <p>While it has power it watches both. {@link Tuning#WEATHER_STATION_LEAD} ticks before either starts
 * its screen turns amber, it gives a redstone signal of 8, and everyone within
 * {@link Tuning#WEATHER_STATION_RANGE} blocks is told what is coming. While a storm blows or a shower
 * falls the screen is red and the signal is 15. Use it for the forecast: how long until the next of
 * each. Without power, or anywhere but the planet, it reads nothing.
 */
public class WeatherStationBlock extends BaseEntityBlock {
    public static final MapCodec<WeatherStationBlock> CODEC = simpleCodec(WeatherStationBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Alert> ALERT = EnumProperty.create("alert", Alert.class);

    /** What the station is showing. */
    public enum Alert implements StringRepresentable {
        /** Dark: no power, or no weather here. */
        OFF("off", 0),
        CLEAR("clear", 0),
        WARNING("warning", 8),
        ACTIVE("active", 15);

        private final String name;
        final int signal;

        Alert(String name, int signal) {
            this.name = name;
            this.signal = signal;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public WeatherStationBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ALERT, Alert.OFF));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ALERT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // --- Redstone ---

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(ALERT).signal;
    }

    // --- The forecast ---

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof Entity station) {
            for (Component line : station.forecast(server)) {
                player.sendSystemMessage(line);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, RedPlanetBlockEntities.WEATHER_STATION.get(), Entity::serverTick);
    }

    /** Every loaded station, by dimension, for the panel sweepers that listen for storms ending. Server only. */
    private static final java.util.Map<net.minecraft.resources.ResourceKey<Level>, java.util.Set<BlockPos>> STATIONS =
            new java.util.HashMap<>();

    /**
     * Whether a working station (powered, reading the planet's sky) stands within
     * {@link Tuning#WEATHER_STATION_RANGE} blocks of {@code pos}.
     */
    public static boolean workingNear(Level level, BlockPos pos) {
        java.util.Set<BlockPos> here = STATIONS.get(level.dimension());
        if (here == null) {
            return false;
        }
        double range = Tuning.WEATHER_STATION_RANGE;
        for (BlockPos station : here) {
            if (station.distSqr(pos) <= range * range && level.isLoaded(station)) {
                BlockState state = level.getBlockState(station);
                if (state.getBlock() instanceof WeatherStationBlock && state.getValue(ALERT) != Alert.OFF) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The station's buffer and the alert it last showed. */
    public static class Entity extends PoweredBlockEntity implements MachineSides.Holder {
        private final MachineEnergy energy = new MachineEnergy(
                Tuning.WEATHER_STATION_BUFFER, Tuning.WEATHER_STATION_MAX_INPUT, 0, this::setChanged);
        private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER);

        public Entity(BlockPos pos, BlockState state) {
            super(RedPlanetBlockEntities.WEATHER_STATION.get(), pos, state);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level != null && !level.isClientSide) {
                STATIONS.computeIfAbsent(level.dimension(), key -> new java.util.HashSet<>()).add(worldPosition.immutable());
            }
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null && !level.isClientSide) {
                java.util.Set<BlockPos> here = STATIONS.get(level.dimension());
                if (here != null) {
                    here.remove(worldPosition);
                }
            }
        }

        @Override
        public MachineSides sides() {
            return sides;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return sides.updateTag();
        }

        @Override
        public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
            return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
        }

        public @Nullable IEnergyStorage energy(@Nullable Direction side) {
            return sides.connected(side) ? energy : null;
        }

        @Override
        public MachineEnergy buffer() {
            return energy;
        }

        static void serverTick(Level level, BlockPos pos, BlockState state, Entity station) {
            boolean powered = station.energy.consume(Tuning.WEATHER_STATION_COST_PER_TICK);
            if (level.getGameTime() % 20 != Math.floorMod(pos.asLong(), 20) || !(level instanceof ServerLevel server)) {
                return;
            }
            Alert alert = !powered || server.dimension() != RedPlanetDimensions.RED_PLANET ? Alert.OFF : alert(server);
            Alert was = state.getValue(ALERT);
            if (alert == was) {
                return;
            }
            level.setBlock(pos, state.setValue(ALERT, alert), Block.UPDATE_ALL);
            if (alert == Alert.WARNING) {
                warn(server, pos);
            }
        }

        /** The worse of the two: a storm or shower here, one on its way, or neither. */
        private static Alert alert(ServerLevel level) {
            DustStorm storm = DustStorm.get(level);
            MeteorShower shower = MeteorShower.get(level);
            if (storm.phase() != DustStorm.Phase.CALM || shower.active()) {
                return Alert.ACTIVE;
            }
            if (storm.remaining() <= Tuning.WEATHER_STATION_LEAD || shower.remaining() <= Tuning.WEATHER_STATION_LEAD) {
                return Alert.WARNING;
            }
            return Alert.CLEAR;
        }

        /** Tells everyone in range what is coming, with a chime. */
        private static void warn(ServerLevel level, BlockPos pos) {
            DustStorm storm = DustStorm.get(level);
            MeteorShower shower = MeteorShower.get(level);
            Component what;
            if (storm.remaining() <= Tuning.WEATHER_STATION_LEAD) {
                what = Component.translatable("message.redplanet.weather_station.storm_warning", minutes(storm.remaining()));
            } else {
                what = Component.translatable("message.redplanet.weather_station.meteor_warning", minutes(shower.remaining()));
            }
            Component message = what.copy().withStyle(ChatFormatting.GOLD);
            double range = Tuning.WEATHER_STATION_RANGE;
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(pos.getCenter()) <= range * range) {
                    player.sendSystemMessage(message);
                }
            }
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 0.7F);
        }

        /** The forecast shown on use. */
        java.util.List<Component> forecast(ServerLevel level) {
            if (level.dimension() != RedPlanetDimensions.RED_PLANET) {
                return java.util.List.of(Component.translatable("message.redplanet.weather_station.no_weather"));
            }
            if (energy.getEnergyStored() <= 0) {
                return java.util.List.of(Component.translatable("message.redplanet.weather_station.no_power"));
            }
            DustStorm storm = DustStorm.get(level);
            MeteorShower shower = MeteorShower.get(level);
            Component stormLine = switch (storm.phase()) {
                case CALM -> Component.translatable("message.redplanet.weather_station.storm_in", minutes(storm.remaining()));
                case RISING -> Component.translatable("message.redplanet.weather_station.storm_rising");
                case RAGING -> Component.translatable("message.redplanet.weather_station.storm_raging", minutes(storm.remaining()));
                case FADING -> Component.translatable("message.redplanet.weather_station.storm_fading");
            };
            Component showerLine = shower.active()
                    ? Component.translatable("message.redplanet.weather_station.meteors_now", minutes(shower.remaining()))
                    : Component.translatable("message.redplanet.weather_station.meteors_in", minutes(shower.remaining()));
            return java.util.List.of(
                    Component.translatable("message.redplanet.weather_station.title").withStyle(ChatFormatting.AQUA),
                    stormLine, showerLine);
        }

        /** Ticks as whole minutes, at least one. */
        private static int minutes(int ticks) {
            return Math.max(1, (ticks + 600) / 1200);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            sides.save(tag);
            tag.putInt("energy", energy.getEnergyStored());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            sides.load(tag);
            energy.setStored(tag.getInt("energy"));
        }
    }
}
