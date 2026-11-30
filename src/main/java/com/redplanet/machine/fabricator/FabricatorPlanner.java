package com.redplanet.machine.fabricator;

import com.redplanet.machine.RedPlanetRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The arithmetic behind the fabricator's recipe list and queue, shared by the server (which crafts)
 * and the client (which shows what can be queued).
 *
 * <p>Everything works on copies of the input stacks — a "pool" — so asking "could I make this?" never
 * touches the machine. Ingredients are counted across all input slots, so 2 iron in one slot and 2 in
 * another satisfy a recipe that wants 4.
 */
public final class FabricatorPlanner {
    private FabricatorPlanner() {}

    /** One line of the queue: make {@code count} of a recipe. */
    public record QueueEntry(ResourceLocation recipe, int count) {}

    public static List<ItemStack> copy(List<ItemStack> stacks) {
        List<ItemStack> out = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            out.add(stack.copy());
        }
        return out;
    }

    /**
     * The pool left after taking one craft's ingredients, or null if the pool cannot pay for it. The
     * pool passed in is not modified.
     *
     * <p>Greedy: each ingredient takes from the first matching stacks. That is only wrong if one item
     * could satisfy two ingredients of the same recipe — none of ours can, and such a recipe would
     * only ever be refused, never consume the wrong things.
     */
    public static @Nullable List<ItemStack> take(List<ItemStack> pool, FabricatingRecipe recipe) {
        List<ItemStack> left = copy(pool);
        for (SizedIngredient wanted : recipe.ingredients()) {
            int need = wanted.count();
            for (ItemStack stack : left) {
                if (need == 0) {
                    break;
                }
                if (!stack.isEmpty() && wanted.ingredient().test(stack)) {
                    int taken = Math.min(need, stack.getCount());
                    stack.shrink(taken);
                    need -= taken;
                }
            }
            if (need > 0) {
                return null;
            }
        }
        return left;
    }

    /** How many times the pool can pay for the recipe, up to {@code limit}. */
    public static int maxCrafts(List<ItemStack> pool, FabricatingRecipe recipe, int limit) {
        int n = 0;
        List<ItemStack> left = pool;
        while (n < limit) {
            left = take(left, recipe);
            if (left == null) {
                break;
            }
            n++;
        }
        return n;
    }

    /** A fabricator recipe by id, or null if there is none (a pack removed it, say). */
    public static @Nullable FabricatingRecipe lookup(RecipeManager recipes, ResourceLocation id) {
        return recipes.byKey(id)
                .map(RecipeHolder::value)
                .filter(FabricatingRecipe.class::isInstance)
                .map(FabricatingRecipe.class::cast)
                .orElse(null);
    }

    public static List<RecipeHolder<FabricatingRecipe>> all(RecipeManager recipes) {
        return recipes.getAllRecipesFor(RedPlanetRecipes.FABRICATING.get());
    }
}
