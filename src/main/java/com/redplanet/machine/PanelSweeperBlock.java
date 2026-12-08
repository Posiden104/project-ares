package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The panel sweeper: a motor-driven brush arm that keeps the solar panels around it clean.
 *
 * <p>It sweeps once every morning, and, with a working weather station within
 * {@link Tuning#WEATHER_STATION_RANGE} blocks, also as soon as a dust storm has ended. A sweep wipes each
 * dusty panel within {@link Tuning#SWEEPER_REACH} blocks each way (from {@link Tuning#SWEEPER_REACH_DOWN}
 * below it to {@link Tuning#SWEEPER_REACH_UP} above) for {@link Tuning#SWEEPER_COST_PER_PANEL} FE a panel.
 * Short of power it carries on as power comes in, until every panel in reach is clean. Use it to hear how
 * many panels it reaches and when it sweeps.
 */
public class PanelSweeperBlock extends BaseEntityBlock {
    public static final MapCodec<PanelSweeperBlock> CODEC = simpleCodec(PanelSweeperBlock::new);
    /** Has power to sweep with. */
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");

    public PanelSweeperBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!level.isClientSide) {
            int panels = 0;
            int dusty = 0;
            for (BlockPos each : reach(pos)) {
                BlockState there = level.getBlockState(each);
                if (there.getBlock() instanceof SolarPanelBlock) {
                    panels++;
                    if (there.getValue(SolarPanelBlock.DUST) > 0) {
                        dusty++;
                    }
                }
            }
            player.displayClientMessage(Component.translatable("message.redplanet.panel_sweeper.reach",
                    panels, dusty, Component.translatable(WeatherStationBlock.workingNear(level, pos)
                            ? "message.redplanet.panel_sweeper.with_station"
                            : "message.redplanet.panel_sweeper.mornings")), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Every block its arm reaches. */
    static Iterable<BlockPos> reach(BlockPos pos) {
        int r = Tuning.SWEEPER_REACH;
        return BlockPos.betweenClosed(pos.offset(-r, -Tuning.SWEEPER_REACH_DOWN, -r),
                pos.offset(r, Tuning.SWEEPER_REACH_UP, r));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, RedPlanetBlockEntities.PANEL_SWEEPER.get(), Entity::serverTick);
    }

    /** The sweeper's buffer. */
    public static class Entity extends PoweredBlockEntity implements MachineSides.Holder {
        private final MachineEnergy energy = new MachineEnergy(
                Tuning.SWEEPER_BUFFER, Tuning.SWEEPER_MAX_INPUT, 0, this::setChanged);
        private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER);

        public Entity(BlockPos pos, BlockState state) {
            super(RedPlanetBlockEntities.PANEL_SWEEPER.get(), pos, state);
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

        /** The planet day it last started a sweep on: a new day is a new morning. -1 until it first looks. */
        private long day = -1;
        /** Whether the storm was blowing at its last look, to see it end. */
        private boolean stormWas;
        /** A sweep under way: carried on as power comes in until every panel in reach is clean. */
        private boolean sweeping;

        static void serverTick(Level level, BlockPos pos, BlockState state, Entity sweeper) {
            if (Math.floorMod(level.getGameTime() + pos.asLong(), Tuning.SWEEPER_INTERVAL) != 0) {
                return;
            }
            boolean powered = sweeper.energy.getEnergyStored() >= Tuning.SWEEPER_COST_PER_PANEL;
            if (state.getValue(POWERED) != powered) {
                level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
            }
            // Morning: the day count ticks over at dawn. Placing it is not a morning.
            long today = Math.floorDiv(level.getDayTime(), 24000L);
            if (sweeper.day < 0) {
                sweeper.day = today;
                sweeper.setChanged();
            } else if (today != sweeper.day) {
                sweeper.day = today;
                sweeper.sweeping = true;
                sweeper.setChanged();
            }
            // A storm that just ended, heard of through a weather station in range.
            boolean storm = level instanceof net.minecraft.server.level.ServerLevel server
                    && server.dimension() == com.redplanet.RedPlanetDimensions.RED_PLANET
                    && com.redplanet.weather.DustStorm.get(server).phase() != com.redplanet.weather.DustStorm.Phase.CALM;
            if (sweeper.stormWas && !storm && WeatherStationBlock.workingNear(level, pos)) {
                sweeper.sweeping = true;
                sweeper.setChanged();
            }
            sweeper.stormWas = storm;
            if (sweeper.sweeping && sweeper.sweep(level, pos)) {
                sweeper.sweeping = false;
                sweeper.setChanged();
            }
        }

        /** Wipes the dusty panels in reach as far as its power goes. Returns whether they are all clean now. */
        private boolean sweep(Level level, BlockPos pos) {
            int swept = 0;
            boolean done = true;
            for (BlockPos each : reach(pos)) {
                BlockState there = level.getBlockState(each);
                if (!(there.getBlock() instanceof SolarPanelBlock) || there.getValue(SolarPanelBlock.DUST) == 0) {
                    continue;
                }
                if (energy.getEnergyStored() < Tuning.SWEEPER_COST_PER_PANEL) {
                    done = false;
                    break;
                }
                if (SolarPanelBlock.wipe(there, level, each.immutable())) {
                    energy.consume(Tuning.SWEEPER_COST_PER_PANEL);
                    swept++;
                }
            }
            // Rovers parked in reach with a panel on the roof get wiped too.
            int r = Tuning.SWEEPER_REACH;
            net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                    pos.offset(-r, -Tuning.SWEEPER_REACH_DOWN, -r).getCenter(),
                    pos.offset(r, Tuning.SWEEPER_REACH_UP, r).getCenter()).inflate(0.5);
            for (com.redplanet.rover.RoverEntity rover : level.getEntitiesOfClass(com.redplanet.rover.RoverEntity.class, area,
                    rover -> rover.isAlive() && rover.dust() > 0)) {
                if (energy.getEnergyStored() < Tuning.SWEEPER_COST_PER_PANEL) {
                    done = false;
                    break;
                }
                if (rover.wipe()) {
                    energy.consume(Tuning.SWEEPER_COST_PER_PANEL);
                    swept++;
                }
            }
            if (swept > 0) {
                level.playSound(null, pos, SoundEvents.BRUSH_SAND, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
            return done;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            sides.save(tag);
            tag.putInt("energy", energy.getEnergyStored());
            tag.putLong("day", day);
            tag.putBoolean("storm", stormWas);
            tag.putBoolean("sweeping", sweeping);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            sides.load(tag);
            energy.setStored(tag.getInt("energy"));
            day = tag.contains("day") ? tag.getLong("day") : -1;
            stormWas = tag.getBoolean("storm");
            sweeping = tag.getBoolean("sweeping");
        }
    }
}
