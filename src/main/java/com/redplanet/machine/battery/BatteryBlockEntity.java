package com.redplanet.machine.battery;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.power.EnergyPush;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A battery: a big buffer that takes power in on five faces and gives it out of its front.
 *
 * <p><b>It wears.</b> Health runs from {@link Tuning#BATTERY_MAX_HEALTH} down to 0, and capacity
 * shrinks with it; a dead battery holds nothing. What wears it is overcharging: solar power pushed into
 * it that it has no room for ({@link Input#receiveUnregulated}). A charge controller in between
 * stops that, and a wrench repairs the damage. Health and charge stay with the item when it is broken.
 */
public class BatteryBlockEntity extends BlockEntity implements MachineSides.Holder, com.redplanet.power.FlowMeter.Holder {
    /** How long the "overcharging" look stays on after the last overcharge. */
    private static final int OVERCHARGE_SHOW_TICKS = 40;

    /** Power in and out over the last second, for the sneaking look-at tooltip. Before the store, which counts on it. */
    private final com.redplanet.power.FlowMeter flow = new com.redplanet.power.FlowMeter();

    @Override
    public com.redplanet.power.FlowMeter flow() {
        return flow;
    }

    private final Storage energy = new Storage();
    private final Input input = new Input();
    private final Output output = new Output();
    private final Both both = new Both();

    private int health = Tuning.BATTERY_MAX_HEALTH;
    private int overchargeTicks;
    /** Game time of the last overcharge, or -1 for never (not saved: a reload starts clean). */
    private long lastOvercharge = -1;

    /**
     * Which faces take power in, give it out, or are disconnected. Placed: both ways on every face, so
     * it fills from and feeds whatever touches it, and only evens out with other storage set both ways.
     */
    private final MachineSides sides = new MachineSides(this, MachineSides.ALL);

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.BATTERY.get(), pos, state);
    }

    @Override
    public MachineSides sides() {
        return sides;
    }

    /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return flow.write(sides.updateTag());
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Each face answers as its mode says: input, output, or nothing at all when disconnected. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        if (side == null) {
            return energy;
        }
        return switch (sides.get(side)) {
            case INPUT -> input;
            case OUTPUT -> output;
            case INPUT_OUTPUT -> both;
            case DISABLED -> null;
        };
    }

    public int health() {
        return health;
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    public int capacity() {
        return energy.getMaxEnergyStored();
    }

    public static int capacityFor(int health) {
        return (int) ((long) Tuning.BATTERY_CAPACITY * Math.max(0, health) / Tuning.BATTERY_MAX_HEALTH);
    }

    /** Wrench repair. Returns false if there was nothing to repair. */
    public boolean repair(int amount) {
        if (health >= Tuning.BATTERY_MAX_HEALTH) {
            return false;
        }
        setHealth(Math.min(Tuning.BATTERY_MAX_HEALTH, health + amount));
        overchargeTicks = 0;
        return true;
    }

    private void setHealth(int value) {
        health = Math.max(0, Math.min(Tuning.BATTERY_MAX_HEALTH, value));
        energy.setCapacity(capacityFor(health));
        setChanged();
        updateLook();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BatteryBlockEntity battery) {
        // Out of every output face, sharing the battery's one output limit between them.
        int budget = Tuning.BATTERY_MAX_OUTPUT;
        for (Direction side : Direction.values()) {
            if (budget <= 0) {
                break;
            }
            MachineSides.Mode mode = battery.sides.get(side);
            if (mode.givesOut()) {
                int before = battery.energy.getEnergyStored();
                if (mode == MachineSides.Mode.INPUT_OUTPUT) {
                    // Both ways: it only evens out with other storage, so two such faces never trade
                    // the same power back and forth.
                    EnergyPush.toSideBalanced(level, pos, battery.energy, side, budget);
                } else {
                    EnergyPush.toSide(level, pos, battery.energy, side, budget);
                }
                budget -= before - battery.energy.getEnergyStored();
            }
        }

        if (state.getValue(BatteryBlock.OVERCHARGING) && !battery.recentlyOvercharged()) {
            battery.updateLook();
        }
        if (battery.flow.tick()) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Solar power was refused because the battery is full: wear, smoke, and a warning look on the front. */
    private void overcharge() {
        if (level == null || health <= 0) {
            return;
        }
        long now = level.getGameTime();
        if (now == lastOvercharge) {
            return; // once per tick, however many panels pushed
        }
        lastOvercharge = now;
        overchargeTicks++;
        if (overchargeTicks % 20 == 1 && level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                    worldPosition.getZ() + 0.5, 3, 0.25, 0.05, 0.25, 0.01);
            server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.15F, 1.8F);
        }
        if (overchargeTicks >= Tuning.BATTERY_OVERCHARGE_TICKS_PER_DAMAGE) {
            overchargeTicks = 0;
            setHealth(health - 1);
        }
        updateLook();
    }

    /** Overcharged within the last couple of seconds. */
    private boolean recentlyOvercharged() {
        return level != null && lastOvercharge >= 0 && level.getGameTime() - lastOvercharge <= OVERCHARGE_SHOW_TICKS;
    }

    /** Puts the condition and the overcharge warning on the block state, where the model and tooltips read them. */
    private void updateLook() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        boolean overcharging = recentlyOvercharged();
        BlockState next = state.setValue(BatteryBlock.CONDITION, BatteryBlock.conditionFor(health))
                .setValue(BatteryBlock.OVERCHARGING, overcharging);
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        }
    }

    // --- Saving, and keeping charge and health on the item ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("health", health);
        tag.putInt("overcharge", overchargeTicks);
        sides.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        health = tag.contains("health") ? tag.getInt("health") : Tuning.BATTERY_MAX_HEALTH;
        energy.setCapacity(capacityFor(health));
        energy.setStored(tag.getInt("energy"));
        overchargeTicks = tag.getInt("overcharge");
        sides.load(tag);
        flow.read(tag);
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        health = components.getOrDefault(RedPlanetDataComponents.BATTERY_HEALTH.get(), Tuning.BATTERY_MAX_HEALTH);
        energy.setCapacity(capacityFor(health));
        energy.setStored(components.getOrDefault(RedPlanetDataComponents.STORED_ENERGY.get(), 0));
        sides.apply(components.get(com.redplanet.item.RedPlanetDataComponents.MACHINE_SIDES.get()));
    }

    /**
     * Only what differs from a new battery goes on the item, so an empty, undamaged battery comes
     * back as a plain one and stacks with the rest.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (health != Tuning.BATTERY_MAX_HEALTH) {
            components.set(RedPlanetDataComponents.BATTERY_HEALTH.get(), health);
        }
        if (energy.getEnergyStored() > 0) {
            components.set(RedPlanetDataComponents.STORED_ENERGY.get(), energy.getEnergyStored());
        }
        sides.collect(components);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
        tag.remove("health");
        MachineSides.removeFrom(tag);
    }

    // --- The three views of the store ---

    /** The store itself; its capacity follows health. */
    private final class Storage extends MachineEnergy {
        Storage() {
            super(Tuning.BATTERY_CAPACITY, Tuning.BATTERY_MAX_INPUT, Tuning.BATTERY_MAX_OUTPUT,
                    BatteryBlockEntity.this::setChanged);
            meter(flow);
        }

        void setCapacity(int value) {
            capacity = Math.max(0, value);
            energy = Math.min(energy, capacity);
        }
    }

    /** The five input faces: take power in, give none out. */
    public class Input implements IEnergyStorage {
        /**
         * Unregulated (solar) power pushed in. Whatever the battery takes, it takes; if that leaves it
         * full with power still being offered, the surplus is an overcharge.
         *
         * <p>Judged on what was refused, not on whether the battery was full beforehand. A battery
         * feeding a machine is never quite full at the start of a tick — the machine just drew a few FE
         * — so a "full beforehand" test let any battery with a load on it soak up an array's surplus
         * forever without wearing.
         */
        public int receiveUnregulated(int amount) {
            int received = energy.receiveEnergy(amount, false);
            if (received < amount && energy.getEnergyStored() >= energy.getMaxEnergyStored()) {
                overcharge();
            }
            return received;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return energy.receiveEnergy(amount, simulate);
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return energy.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    /**
     * A face set both ways: takes power in like an input (solar can still overcharge it) and gives it
     * out. Pushes from it only even out with other storage ({@link EnergyPush#toSideBalanced}).
     */
    public final class Both extends Input implements EnergyPush.StorageFace {
        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return energy.extractEnergy(amount, simulate);
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public double fill() {
            return energy.getMaxEnergyStored() <= 0 ? 1.0 : (double) energy.getEnergyStored() / energy.getMaxEnergyStored();
        }
    }

    /** The front: gives power out, takes none in. */
    private final class Output implements IEnergyStorage {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return energy.extractEnergy(amount, simulate);
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return energy.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    }
}
