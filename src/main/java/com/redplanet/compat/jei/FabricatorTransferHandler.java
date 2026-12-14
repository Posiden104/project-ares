package com.redplanet.compat.jei;

import com.redplanet.machine.RedPlanetMenus;
import com.redplanet.machine.fabricator.FabricatingRecipe;
import com.redplanet.machine.fabricator.FabricatorBlockEntity;
import com.redplanet.machine.fabricator.FabricatorMenu;
import com.redplanet.machine.fabricator.FabricatorPlanner;
import com.redplanet.network.FabricatorQueuePayload;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JEI's "+" on a fabricating recipe, with a fabricator or precision assembler open: it queues the craft
 * rather than moving items, since the machine pays for queued crafts out of its slots and lockers. A
 * click queues one, shift-click as many as the materials cover. The button is greyed out, with the
 * reason, when the materials are short or the recipe needs the assembler.
 */
final class FabricatorTransferHandler implements IRecipeTransferHandler<FabricatorMenu, RecipeHolder<FabricatingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    FabricatorTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends FabricatorMenu> getContainerClass() {
        return FabricatorMenu.class;
    }

    @Override
    public Optional<MenuType<FabricatorMenu>> getMenuType() {
        return Optional.of(RedPlanetMenus.FABRICATOR.get());
    }

    @Override
    public RecipeType<RecipeHolder<FabricatingRecipe>> getRecipeType() {
        return RedPlanetJeiPlugin.FABRICATING;
    }

    /** Still the method JEI 19 calls (abstract there), though marked for removal. */
    @SuppressWarnings("removal")
    @Override
    public @Nullable IRecipeTransferError transferRecipe(FabricatorMenu menu, RecipeHolder<FabricatingRecipe> recipe,
            IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
        if (recipe.value().tier() > menu.tier()) {
            return helper.createUserErrorWithTooltip(Component.translatable("jei.redplanet.fabricating.needs_assembler"));
        }
        // What is free: the machine's slots (queued crafts are already paid for) and its input lockers.
        List<ItemStack> free = new ArrayList<>(menu.materials());
        free.addAll(FabricatorPlanner.copy(menu.linked()));
        if (FabricatorPlanner.maxCrafts(free, recipe.value(), FabricatorBlockEntity.MAX_PER_ENTRY) <= 0) {
            return helper.createUserErrorWithTooltip(Component.translatable("jei.redplanet.fabricating.missing"));
        }
        if (doTransfer) {
            PacketDistributor.sendToServer(new FabricatorQueuePayload(menu.containerId, recipe.id(), maxTransfer ? 0 : 1));
        }
        return null;
    }
}
