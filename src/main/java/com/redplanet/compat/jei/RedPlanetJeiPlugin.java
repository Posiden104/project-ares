package com.redplanet.compat.jei;

import com.redplanet.RedPlanet;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.client.FabricatorScreen;
import com.redplanet.client.RecyclerScreen;
import com.redplanet.machine.RedPlanetRecipes;
import com.redplanet.machine.fabricator.FabricatingRecipe;
import com.redplanet.machine.recycler.RecyclingRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

/**
 * JEI integration: a "Fabricating" category listing every fabricator recipe, the fabricator as its
 * catalyst, and a click area on the fabricator screen's progress bar that opens it.
 *
 * <p>Found by JEI, which scans for the {@link JeiPlugin} annotation. Nothing in Red Planet references
 * this class, so without JEI it is never loaded and its imports never resolve.
 */
@JeiPlugin
public class RedPlanetJeiPlugin implements IModPlugin {
    public static final RecipeType<RecipeHolder<FabricatingRecipe>> FABRICATING =
            RecipeType.createRecipeHolderType(RedPlanet.id("fabricating"));
    public static final RecipeType<RecipeHolder<RecyclingRecipe>> RECYCLING =
            RecipeType.createRecipeHolderType(RedPlanet.id("recycling"));

    private static final ResourceLocation UID = RedPlanet.id("jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new FabricatingCategory(registration.getJeiHelpers().getGuiHelper()),
                new RecyclingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // JEI runs on the client, which has the server's recipes once it has joined; this reads those,
        // so a pack's added or removed fabricator recipes show up as they really are.
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        List<RecipeHolder<FabricatingRecipe>> recipes =
                level.getRecipeManager().getAllRecipesFor(RedPlanetRecipes.FABRICATING.get());
        registration.addRecipes(FABRICATING, recipes);
        RedPlanet.LOGGER.info("JEI: {} fabricator recipes", recipes.size());
        registration.addRecipes(RECYCLING, level.getRecipeManager().getAllRecipesFor(RedPlanetRecipes.RECYCLING.get()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(RedPlanetBlocks.FABRICATOR.get(), FABRICATING);
        registration.addRecipeCatalyst(RedPlanetBlocks.RECYCLER.get(), RECYCLING);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(FabricatorScreen.class,
                FabricatorScreen.PROGRESS_X, FabricatorScreen.PROGRESS_Y - 1,
                FabricatorScreen.PROGRESS_W, FabricatorScreen.PROGRESS_H + 2,
                FABRICATING);
        registration.addRecipeClickArea(RecyclerScreen.class,
                RecyclerScreen.ARROW_X, RecyclerScreen.ARROW_Y - 4,
                RecyclerScreen.ARROW_W, RecyclerScreen.ARROW_H + 8,
                RECYCLING);
    }
}
