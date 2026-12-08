package com.redplanet.machine.water;

import com.redplanet.power.MachineEnergy;
import com.redplanet.power.MachineSides;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the water machines share: a water tank, a power buffer, item slots, face settings for power,
 * items and fluids, and a short status for the look-at tooltips.
 *
 * <p>Each tick the machine does its {@link #work}, then pushes water out of any fluid face set to give
 * out (only the ice melter has those). A bucket used on it fills or empties the tank, whatever its
 * faces say.
 */
public abstract class WaterMachineBlockEntity extends BlockEntity implements MachineSides.Holder {
    protected final MachineSides sides;
    protected final MachineEnergy energy;
    protected final FluidTank water;
    protected final ItemStackHandler slots;
    /** What it is doing, as the end of a translation key ({@code tooltip.redplanet.<machine>.<status>}). */
    private String status = "idle";
    private boolean working;
    /** Water and status last sent to clients, so they are only sent again when they change. */
    private int sentWater = -1;
    private String sentStatus = "";

    /** Its power faces take power in; a subclass adds its items, fluids and gas faces to {@link #sides}. */
    protected WaterMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            int energyBuffer, int maxInput, int tank, int slotCount) {
        super(type, pos, state);
        this.sides = new MachineSides(this, MachineSides.CONSUMER);
        this.energy = new MachineEnergy(energyBuffer, maxInput, 0, this::setChanged);
        this.water = new FluidTank(tank, stack -> stack.is(Fluids.WATER)) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
        this.slots = new ItemStackHandler(slotCount) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return WaterMachineBlockEntity.this.isItemValid(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
    }

    /** The machine's name in translation keys: {@code ice_melter}, {@code electrolyzer}, {@code algae_bioreactor}. */
    protected abstract String name();

    /** One tick's work. Returns the status key; a status starting {@code "working"} lights it up. */
    protected abstract String work(ServerLevel level);

    protected boolean isItemValid(int slot, ItemStack stack) {
        return false;
    }

    /** An item used on it that is not a bucket: the ice melter takes ice. */
    protected ItemInteractionResult useItem(ItemStack stack, Player player, InteractionHand hand) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Used empty-handed: hands over anything it has made. Returns whether it gave anything. */
    public boolean takeOutput(Player player) {
        return false;
    }

    final void serverTick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        status = work(server);
        working = status.startsWith("working");
        pushWater(server);
        BlockState state = getBlockState();
        if (state.getValue(WaterMachineBlock.WORKING) != working) {
            level.setBlock(worldPosition, state.setValue(WaterMachineBlock.WORKING, working), Block.UPDATE_ALL);
        }
        if (server.getGameTime() % 10 == 0 && (water.getFluidAmount() != sentWater || !status.equals(sentStatus))) {
            sentWater = water.getFluidAmount();
            sentStatus = status;
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Pushes water out of every fluid face that gives out, into whatever takes it there. */
    private void pushWater(ServerLevel level) {
        if (water.isEmpty() || !sides.has(MachineSides.Resource.FLUIDS)) {
            return;
        }
        for (Direction side : Direction.values()) {
            if (water.isEmpty()) {
                return;
            }
            if (!sides.get(MachineSides.Resource.FLUIDS, side).givesOut()) {
                continue;
            }
            BlockPos there = worldPosition.relative(side);
            if (!level.isLoaded(there)) {
                continue;
            }
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, there, side.getOpposite());
            if (target != null) {
                FluidUtil.tryFluidTransfer(target, water, water.getFluidAmount(), true);
            }
        }
    }

    final ItemInteractionResult use(ItemStack stack, Player player, InteractionHand hand) {
        if (level == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.getFluidHandler(stack).isPresent()) {
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            return FluidUtil.interactWithFluidHandler(player, hand, water)
                    ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return useItem(stack, player, hand);
    }

    public Component statusMessage() {
        return Component.translatable("message.redplanet.water_machine.status",
                Component.translatable("tooltip.redplanet." + name() + "." + status), water.getFluidAmount(), water.getCapacity());
    }

    /** What the look-at tooltips say: the status, and the water held. Read from what clients are sent. */
    public List<Component> lookLines() {
        List<Component> lines = new ArrayList<>(2);
        lines.add(Component.translatable("tooltip.redplanet." + name() + "." + status)
                .withStyle(working ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.redplanet.water_machine.water", water.getFluidAmount(), water.getCapacity())
                .withStyle(ChatFormatting.AQUA));
        return lines;
    }

    // --- For the block, capabilities and subclasses ---

    @Override
    public MachineSides sides() {
        return sides;
    }

    public FluidTank water() {
        return water;
    }

    public IItemHandler slots() {
        return slots;
    }

    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    public @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return sides.connected(MachineSides.Resource.FLUIDS, side) ? sides.fluids(water, side) : null;
    }

    public @Nullable IItemHandler items(@Nullable Direction side) {
        return slots.getSlots() == 0 ? null : sides.items(slots, side);
    }

    /** Takes {@code amount} mB of water out of the tank if it has that much. */
    protected boolean useWater(int amount) {
        if (water.getFluidAmount() < amount) {
            return false;
        }
        water.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    /** Puts {@code amount} mB of water into the tank. Returns how much went in. */
    protected int addWater(int amount) {
        return water.fill(new FluidStack(Fluids.WATER, amount), IFluidHandler.FluidAction.EXECUTE);
    }

    // --- Saving and syncing ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.putInt("energy", energy.getEnergyStored());
        tag.put("slots", slots.serializeNBT(registries));
        tag.putString("status", status);
        sides.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water.readFromNBT(registries, tag.getCompound("water"));
        energy.setStored(tag.getInt("energy"));
        if (tag.contains("slots")) {
            slots.deserializeNBT(registries, tag.getCompound("slots"));
        }
        if (tag.contains("status")) {
            status = tag.getString("status");
            working = status.startsWith("working");
        }
        sides.load(tag);
    }

    /** Clients are sent the face settings, the water held and the status, for the look-at tooltips. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = sides.updateTag();
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.putString("status", status);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        MachineSides.removeFrom(tag);
    }
}
