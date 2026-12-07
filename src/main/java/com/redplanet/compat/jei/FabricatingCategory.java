package com.redplanet.compat.jei;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.fabricator.FabricatingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.Arrays;
import java.util.List;

/** How a fabricator recipe looks in JEI: the 2x3 inputs, an arrow timed to the craft, the result, and its cost. */
final class FabricatingCategory implements IRecipeCategory<RecipeHolder<FabricatingRecipe>> {
    private static final int WIDTH = 116;
    private static final int HEIGHT = 56;
    private static final int[][] INPUTS = {{1, 1}, {19, 1}, {1, 19}, {19, 19}, {1, 37}, {19, 37}};

    private final IDrawable icon;

    FabricatingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(RedPlanetBlocks.FABRICATOR.get());
    }

    @Override
    public RecipeType<RecipeHolder<FabricatingRecipe>> getRecipeType() {
        return RedPlanetJeiPlugin.FABRICATING;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.redplanet.fabricating");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<FabricatingRecipe> holder, IFocusGroup focuses) {
        List<SizedIngredient> ingredients = holder.value().ingredients();
        for (int i = 0; i < ingredients.size(); i++) {
            // getItems() carries the count, so JEI shows "x2" where a recipe needs two.
            builder.addSlot(RecipeIngredientRole.INPUT, INPUTS[i][0], INPUTS[i][1])
                    .setStandardSlotBackground()
                    .addItemStacks(Arrays.asList(ingredients.get(i).getItems()));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 81, 19)
                .setOutputSlotBackground()
                .addItemStack(holder.value().result());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<FabricatingRecipe> holder, IFocusGroup focuses) {
        int time = holder.value().time();
        builder.addAnimatedRecipeArrowWidget(time).setPosition(46, 19);
        String seconds = String.format("%.1f", time / 20.0);
        builder.addText(Component.translatable("jei.redplanet.fabricating.time",
                        seconds, time * Tuning.FABRICATOR_COST_PER_TICK), WIDTH - 40, 10)
                .setPosition(40, 44)
                .setColor(0xFF808080);
        if (holder.value().tier() >= 2) {
            builder.addText(Component.translatable("jei.redplanet.fabricating.assembler_only"), WIDTH - 40, 10)
                    .setPosition(40, 2)
                    .setColor(0xFFB06020);
        }
    }
}
