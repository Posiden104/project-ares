package com.redplanet.compat.jei;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.recycler.RecyclingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Arrays;

/** A recycler recipe in JEI: the whole batch (it can be more than a stack), the result, and the time and power per result. */
final class RecyclingCategory implements IRecipeCategory<RecipeHolder<RecyclingRecipe>> {
    private static final int WIDTH = 116;
    private static final int HEIGHT = 40;

    private final IDrawable icon;

    RecyclingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(RedPlanetBlocks.RECYCLER.get());
    }

    @Override
    public RecipeType<RecipeHolder<RecyclingRecipe>> getRecipeType() {
        return RedPlanetJeiPlugin.RECYCLING;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.redplanet.recycling");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RecyclingRecipe> holder, IFocusGroup focuses) {
        RecyclingRecipe recipe = holder.value();
        builder.addSlot(RecipeIngredientRole.INPUT, 10, 5)
                .setStandardSlotBackground()
                .addItemStacks(Arrays.stream(recipe.ingredient().getItems())
                        .map(stack -> stack.copyWithCount(recipe.count()))
                        .toList());
        builder.addSlot(RecipeIngredientRole.OUTPUT, 81, 5)
                .setOutputSlotBackground()
                .addItemStack(recipe.result());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<RecyclingRecipe> holder, IFocusGroup focuses) {
        int ticks = holder.value().count() * Tuning.RECYCLER_TICKS_PER_ITEM;
        builder.addAnimatedRecipeArrowWidget(ticks).setPosition(42, 5);
        String seconds = String.format("%.0f", ticks / 20.0);
        builder.addText(Component.translatable("jei.redplanet.recycling.time",
                        seconds, ticks * Tuning.RECYCLER_COST_PER_TICK), WIDTH, 10)
                .setPosition(0, 28)
                .setColor(0xFF808080);
    }
}
