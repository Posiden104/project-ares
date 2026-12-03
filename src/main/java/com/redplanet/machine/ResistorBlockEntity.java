package com.redplanet.machine;

import net.minecraft.core.Direction;
import com.redplanet.power.MachineSides;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A load bank: burns up to its set resistance in FE every tick and turns it into nothing. For testing
 * power setups — drain a battery, load down a solar field, see what a network really delivers.
 *
 * <p>It takes whatever is pushed into it, from any side, up to the setting per tick; what it took last
 * tick is what it shows as its draw.
 */
public class ResistorBlockEntity extends BlockEntity implements MenuProvider, MachineSides.Holder {
    public static final int DATA_RESISTANCE = 0;
    public static final int DATA_DRAW = 1;
    public static final int DATA_COUNT = 2;

    /** FE per tick it will burn. */
    private int resistance = Tuning.RESISTOR_DEFAULT;
    /** Taken so far this tick, and in the whole of the last one. */
    private int takenThisTick;
    private int drawLastTick;

    private final IEnergyStorage energy = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int taken = Math.max(0, Math.min(amount, resistance - takenThisTick));
            if (!simulate) {
                takenThisTick += taken;
            }
            return taken;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return resistance;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return resistance > 0;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_RESISTANCE -> resistance;
                case DATA_DRAW -> drawLastTick;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public ResistorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.RESISTOR.get(), pos, state);
    }

    /** Which faces take power in; a wrench can disconnect any of them. */
    private final MachineSides sides = new MachineSides(this, MachineSides.CONSUMER);

    @Override
    public MachineSides sides() {
        return sides;
    }

    /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return sides.updateTag();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** The power store on a face, or nothing on a disconnected one. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public ContainerData data() {
        return data;
    }

    public int resistance() {
        return resistance;
    }

    public int drawLastTick() {
        return drawLastTick;
    }

    public void setResistance(int value) {
        int next = Mth.clamp(value, 0, Tuning.RESISTOR_MAX);
        if (next != resistance) {
            resistance = next;
            setChanged();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ResistorBlockEntity resistor) {
        resistor.drawLastTick = resistor.takenThisTick;
        resistor.takenThisTick = 0;
        boolean active = resistor.drawLastTick > 0;
        if (state.getValue(ResistorBlock.ACTIVE) != active) {
            level.setBlock(pos, state.setValue(ResistorBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.resistor");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ResistorMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.putInt("resistance", resistance);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        if (tag.contains("resistance")) {
            resistance = Mth.clamp(tag.getInt("resistance"), 0, Tuning.RESISTOR_MAX);
        }
    }

    // --- Face settings ride on the item ---

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        sides.apply(components.get(com.redplanet.item.RedPlanetDataComponents.MACHINE_SIDES.get()));
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        sides.collect(components);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(net.minecraft.nbt.CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        MachineSides.removeFrom(tag);
    }
}
