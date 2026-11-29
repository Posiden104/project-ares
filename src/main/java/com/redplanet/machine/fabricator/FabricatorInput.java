package com.redplanet.machine.fabricator;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

/** The fabricator's input slots, as a recipe sees them. */
public record FabricatorInput(List<ItemStack> stacks) implements RecipeInput {

    @Override
    public ItemStack getItem(int index) {
        return stacks.get(index);
    }

    @Override
    public int size() {
        return stacks.size();
    }
}
