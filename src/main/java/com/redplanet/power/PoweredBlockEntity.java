package com.redplanet.power;

import com.redplanet.item.RedPlanetDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block entity with a power buffer that goes with the block when it is picked up: mined or taken
 * with the wrench, the stored power rides on the item and comes back when it is placed. So do its face
 * settings, if it has any ({@link MachineSides}).
 *
 * <p>The block's loot table has to copy the component too (see {@code RedPlanetBlockLoot}). The
 * battery does the same for itself, along with its health.
 */
public abstract class PoweredBlockEntity extends BlockEntity {
    protected PoweredBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** The store that is kept. */
    public abstract MachineEnergy buffer();

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        buffer().setStored(components.getOrDefault(RedPlanetDataComponents.STORED_ENERGY.get(), 0));
        if (this instanceof MachineSides.Holder holder) {
            holder.sides().apply(components.get(com.redplanet.item.RedPlanetDataComponents.MACHINE_SIDES.get()));
        }
    }

    /** An empty buffer adds nothing, so an empty block comes back as a plain item and stacks. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (buffer().getEnergyStored() > 0) {
            components.set(RedPlanetDataComponents.STORED_ENERGY.get(), buffer().getEnergyStored());
        }
        if (this instanceof MachineSides.Holder holder) {
            holder.sides().collect(components);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
        MachineSides.removeFrom(tag);
    }
}
