package com.redplanet.machine.water;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The ice melter: heats ice, snow and permafrost into water, a bucket's worth for each block of ice.
 * It holds {@link Tuning#ICE_MELTER_TANK} mB and pushes water out of its fluid faces into pipes and
 * tanks. Its own tank is heated, so it works out in the open; the pipes it feeds may not.
 *
 * <p>Use it with ice to load it (a hopper can too), with an empty bucket to take water out.
 */
public class IceMelterBlockEntity extends WaterMachineBlockEntity {
    /** Water still to come out of what is melting now, in mB. */
    private int melting;

    public IceMelterBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.ICE_MELTER.get(), pos, state,
                Tuning.ICE_MELTER_COST_PER_TICK * 200, Tuning.ICE_MELTER_COST_PER_TICK * 4, Tuning.ICE_MELTER_TANK, 1);
        sides.items(MachineSides.INPUT_ONLY).fluids(java.util.List.of(MachineSides.Mode.OUTPUT, MachineSides.Mode.DISABLED));
    }

    /** Water in one of this item, in mB; 0 if it is not ice. */
    public static int waterIn(ItemStack stack) {
        if (stack.is(Items.ICE)) return 1000;
        if (stack.is(Items.PACKED_ICE)) return 9000;
        if (stack.is(Items.BLUE_ICE)) return 81000;
        if (stack.is(Items.SNOW_BLOCK)) return 500;
        if (stack.is(Items.SNOWBALL)) return 125;
        if (stack.is(RedPlanetBlocks.PERMAFROST.asItem())) return 1000;
        if (stack.is(RedPlanetBlocks.HYDRATED_CLAY.asItem())) return com.redplanet.Tuning.HYDRATED_CLAY_WATER;
        return 0;
    }

    @Override
    protected String name() {
        return "ice_melter";
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return waterIn(stack) > 0;
    }

    @Override
    protected String work(ServerLevel level) {
        if (melting <= 0) {
            ItemStack ice = slots.getStackInSlot(0);
            if (ice.isEmpty()) {
                return "no_ice";
            }
            melting = waterIn(ice);
            slots.extractItem(0, 1, false);
        }
        int step = Math.min(Tuning.ICE_MELTER_RATE, melting);
        if (water.getCapacity() - water.getFluidAmount() < step) {
            return "full";
        }
        if (!energy.consume(Tuning.ICE_MELTER_COST_PER_TICK)) {
            return "no_power";
        }
        melting -= addWater(step);
        setChanged();
        return "working";
    }

    @Override
    protected ItemInteractionResult useItem(ItemStack stack, Player player, InteractionHand hand) {
        if (waterIn(stack) <= 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level != null && !level.isClientSide) {
            ItemStack left = slots.insertItem(0, stack.copy(), false);
            if (left.getCount() == stack.getCount()) {
                return ItemInteractionResult.CONSUME;
            }
            stack.setCount(left.getCount());
            level.playSound(null, worldPosition, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
        }
        return ItemInteractionResult.sidedSuccess(level != null && level.isClientSide);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("melting", melting);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        melting = tag.getInt("melting");
    }
}
