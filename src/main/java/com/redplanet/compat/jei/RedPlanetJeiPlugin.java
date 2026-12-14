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
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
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
        registration.addRecipeCatalyst(RedPlanetBlocks.ASSEMBLER.get(), FABRICATING);
        registration.addRecipeCatalyst(RedPlanetBlocks.RECLAMATION_MILL.get(), RECYCLING);
    }

    /** The "+" on a fabricating recipe queues it in the open fabricator or assembler. */
    @Override
    public void registerRecipeTransferHandlers(mezz.jei.api.registration.IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new FabricatorTransferHandler(registration.getTransferHelper()), FABRICATING);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // Keep JEI's item list off the fabricator's locker side window.
        registration.addGuiContainerHandler(FabricatorScreen.class, new IGuiContainerHandler<FabricatorScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(FabricatorScreen screen) {
                if (!screen.getMenu().hasLocker()) {
                    return List.of();
                }
                int[] area = screen.lockerWindowArea();
                return List.of(new Rect2i(area[0], area[1], area[2], area[3]));
            }

            /** The progress bar shows the recipes; where it is depends on the machine's layout. */
            @Override
            public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(
                    FabricatorScreen screen, double guiMouseX, double guiMouseY) {
                int[] area = screen.progressArea();
                return List.of(mezz.jei.api.gui.handlers.IGuiClickableArea.createBasic(
                        area[0], area[1], area[2], area[3], FABRICATING));
            }
        });
        registration.addRecipeClickArea(com.redplanet.client.MillScreen.class, 66, 37, 48, 16, RECYCLING);
        registration.addRecipeClickArea(RecyclerScreen.class,
                RecyclerScreen.ARROW_X, RecyclerScreen.ARROW_Y - 4,
                RecyclerScreen.ARROW_W, RecyclerScreen.ARROW_H + 8,
                RECYCLING);
    }

    /**
     * Takes the resistor bank out of JEI's list (a test load for power networks: no recipe, creative
     * tab only), and the four sealed blocks, which are now only made by filling a sealed access panel.
     */
    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                List.of(new ItemStack(RedPlanetBlocks.RESISTOR.get()),
                        // The sealed blocks are made by filling a sealed access panel, not on their own.
                        new ItemStack(RedPlanetBlocks.SEALED_CABLE.get()),
                        new ItemStack(RedPlanetBlocks.SEALED_DUCT.get()),
                        new ItemStack(RedPlanetBlocks.SEALED_FLUID_PIPE.get()),
                        new ItemStack(RedPlanetBlocks.SEALED_SIGNAL_WIRE.get())));
    }
}
