package com.redplanet.machine.workbench;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.SpaceSuitItem;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The suit workbench's head: a rack holding one space suit piece, and a power store. Fitting an upgrade
 * into the piece on the rack costs {@link Tuning#SUIT_UPGRADE_FIT_COST} FE; taking one out is free. The
 * work is done by the menu ({@link SuitWorkbenchMenu}); this only keeps the piece and the power.
 */
public class SuitWorkbenchBlockEntity extends PoweredBlockEntity implements MenuProvider {
    public static final int DATA_ENERGY = 0;
    public static final int DATA_CAPACITY = 1;
    public static final int DATA_COUNT = 2;

    private final MachineEnergy energy = new MachineEnergy(Tuning.SUIT_WORKBENCH_BUFFER,
            Tuning.SUIT_WORKBENCH_MAX_INPUT, 0, this::setChanged);

    private final ItemStackHandler rack = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof SpaceSuitItem;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            // Clients draw the piece on the bench.
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_ENERGY -> energy.getEnergyStored();
                case DATA_CAPACITY -> energy.getMaxEnergyStored();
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

    public SuitWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.SUIT_WORKBENCH.get(), pos, state);
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    /** Takes power in from any face of either block. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return energy;
    }

    public ItemStackHandler rack() {
        return rack;
    }

    public ContainerData data() {
        return data;
    }

    /** Spends the cost of fitting one upgrade, if there is that much power. */
    boolean payForFitting() {
        return energy.consume(Tuning.SUIT_UPGRADE_FIT_COST);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.redplanet.suit_workbench");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SuitWorkbenchMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.put("rack", rack.serializeNBT(registries));
    }

    /** Clients get the rack, so the renderer can draw the piece on the bench. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("rack", rack.serializeNBT(registries));
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) {
            energy.setStored(tag.getInt("energy"));
        }
        if (tag.contains("rack")) {
            rack.deserializeNBT(registries, tag.getCompound("rack"));
        }
    }
}
