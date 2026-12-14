package com.redplanet.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Supply lockers working with the machine they touch (see {@link SupplyLockerBlock#LINK}): what a
 * fabricator or recycler finds in its input lockers, and where its overflow goes.
 */
public final class LockerLinks {
    private LockerLinks() {}

    /** The lockers touching a machine that are set to {@code link}, nearest face first. */
    public static List<SupplyLockerBlockEntity> lockers(Level level, BlockPos machine, SupplyLockerBlock.Link link) {
        return lockers(level, List.of(machine), link, side -> true);
    }

    /**
     * The lockers set to {@code link} touching any of a machine's blocks, through the faces
     * {@code through} allows (a machine's item settings: a face set to take nothing in has no input
     * locker). Each locker once.
     */
    public static List<SupplyLockerBlockEntity> lockers(Level level, List<BlockPos> machine, SupplyLockerBlock.Link link,
            java.util.function.Predicate<Direction> through) {
        List<SupplyLockerBlockEntity> found = new ArrayList<>(2);
        for (BlockPos part : machine) {
            for (Direction side : Direction.values()) {
                BlockPos pos = part.relative(side);
                if (!through.test(side) || !level.isLoaded(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof SupplyLockerBlock && state.getValue(SupplyLockerBlock.LINK) == link
                        && level.getBlockEntity(pos) instanceof SupplyLockerBlockEntity locker && !found.contains(locker)) {
                    found.add(locker);
                }
            }
        }
        return found;
    }

    /** Copies of everything in the input lockers, for counting what a craft could be paid with. */
    public static List<ItemStack> stock(List<SupplyLockerBlockEntity> lockers) {
        List<ItemStack> stock = new ArrayList<>();
        for (Container locker : lockers) {
            for (int i = 0; i < locker.getContainerSize(); i++) {
                ItemStack stack = locker.getItem(i);
                if (!stack.isEmpty()) {
                    merge(stock, stack);
                }
            }
        }
        return stock;
    }

    /** Adds a copy of {@code stack} to a list of totals, onto a matching entry if there is one. */
    private static void merge(List<ItemStack> totals, ItemStack stack) {
        for (ItemStack total : totals) {
            if (ItemStack.isSameItemSameComponents(total, stack)) {
                total.grow(stack.getCount());
                return;
            }
        }
        totals.add(stack.copy());
    }

    /**
     * Puts as much of {@code stack} as fits into the lockers, stacking onto matching stacks first.
     * Returns what is left. With {@code simulate}, changes nothing.
     */
    public static ItemStack insert(List<SupplyLockerBlockEntity> lockers, ItemStack stack, boolean simulate) {
        ItemStack left = stack.copy();
        for (int pass = 0; pass < 2 && !left.isEmpty(); pass++) {
            for (SupplyLockerBlockEntity locker : lockers) {
                for (int i = 0; i < locker.getContainerSize() && !left.isEmpty(); i++) {
                    ItemStack there = locker.getItem(i);
                    boolean fits = pass == 0
                            ? !there.isEmpty() && ItemStack.isSameItemSameComponents(there, left)
                            : there.isEmpty();
                    if (!fits) {
                        continue;
                    }
                    int limit = Math.min(locker.getMaxStackSize(), left.getMaxStackSize());
                    int moved = Math.min(left.getCount(), limit - there.getCount());
                    if (moved <= 0) {
                        continue;
                    }
                    if (!simulate) {
                        if (there.isEmpty()) {
                            locker.setItem(i, left.copyWithCount(moved));
                        } else {
                            there.grow(moved);
                            locker.setChanged();
                        }
                    }
                    left.shrink(moved);
                }
            }
        }
        return left;
    }

    /**
     * Takes up to {@code count} items matching {@code test} out of the lockers. Returns what was taken
     * (possibly several stacks, if they differ in components).
     */
    public static List<ItemStack> take(List<SupplyLockerBlockEntity> lockers,
            java.util.function.Predicate<ItemStack> test, int count) {
        List<ItemStack> taken = new ArrayList<>();
        int need = count;
        for (SupplyLockerBlockEntity locker : lockers) {
            for (int i = 0; i < locker.getContainerSize() && need > 0; i++) {
                ItemStack there = locker.getItem(i);
                if (!there.isEmpty() && test.test(there)) {
                    ItemStack out = locker.removeItem(i, need);
                    need -= out.getCount();
                    taken.add(out);
                }
            }
        }
        return taken;
    }

    /** The first input locker of a machine, for opening it from the machine's screen. */
    public static @Nullable SupplyLockerBlockEntity firstInput(Level level, BlockPos machine) {
        List<SupplyLockerBlockEntity> inputs = lockers(level, machine, SupplyLockerBlock.Link.INPUT);
        return inputs.isEmpty() ? null : inputs.get(0);
    }
}
