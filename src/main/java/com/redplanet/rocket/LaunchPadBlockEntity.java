package com.redplanet.rocket;

import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The course plot in a launch pad block. Server side only: players see the chip by the block's state. */
public class LaunchPadBlockEntity extends BlockEntity {
    private ItemStack plot = ItemStack.EMPTY;

    public LaunchPadBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.LAUNCH_PAD.get(), pos, state);
    }

    public ItemStack plot() {
        return plot;
    }

    void setPlot(ItemStack stack) {
        plot = stack;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!plot.isEmpty()) {
            tag.put("plot", plot.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        plot = ItemStack.parseOptional(registries, tag.getCompound("plot"));
    }
}
