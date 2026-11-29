package com.redplanet.machine.fabricator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.redplanet.machine.RedPlanetRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;

/**
 * A fabricator recipe: up to four ingredients, each with a count, in any slot order, turned into one
 * result over {@code time} ticks of powered work.
 *
 * <p>Data-driven ({@code data/<ns>/recipe/*.json}, type {@code redplanet:fabricating}), so a pack
 * author can add or change recipes without code:
 *
 * <pre>{@code
 * {
 *   "type": "redplanet:fabricating",
 *   "ingredients": [ { "item": "minecraft:raw_iron", "count": 1 } ],
 *   "result": { "id": "minecraft:iron_ingot" },
 *   "time": 100
 * }
 * }</pre>
 *
 * <p>Ingredients use NeoForge's {@link SizedIngredient}, so {@code "tag": "c:ingots/iron"} works as
 * well as a single item — which is what lets another mod's iron count.
 */
public class FabricatingRecipe implements Recipe<FabricatorInput> {
    public static final int MAX_INGREDIENTS = FabricatorBlockEntity.INPUT_SLOTS;
    public static final int DEFAULT_TIME = 100;

    private final List<SizedIngredient> ingredients;
    private final ItemStack result;
    private final int time;

    public FabricatingRecipe(List<SizedIngredient> ingredients, ItemStack result, int time) {
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.time = time;
    }

    public List<SizedIngredient> ingredients() {
        return ingredients;
    }

    public ItemStack result() {
        return result;
    }

    /** Ticks of powered work one craft takes. */
    public int time() {
        return time;
    }

    @Override
    public boolean matches(FabricatorInput input, Level level) {
        return assignSlots(input) != null;
    }

    /**
     * Which input slot satisfies each ingredient, or null if the inputs do not satisfy this recipe.
     *
     * <p>Order-free: each ingredient takes the first unused slot holding enough of a matching item.
     * Greedy rather than a full matching, which is only wrong if two ingredients of one recipe could
     * both be satisfied by the same item — none of ours can, and a recipe that did would only ever
     * fail to match, never consume the wrong things.
     */
    int[] assignSlots(FabricatorInput input) {
        int[] assignment = new int[ingredients.size()];
        boolean[] used = new boolean[input.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            SizedIngredient wanted = ingredients.get(i);
            int found = -1;
            for (int slot = 0; slot < input.size(); slot++) {
                ItemStack stack = input.getItem(slot);
                if (!used[slot] && !stack.isEmpty() && wanted.ingredient().test(stack) && stack.getCount() >= wanted.count()) {
                    found = slot;
                    break;
                }
            }
            if (found < 0) {
                return null;
            }
            used[found] = true;
            assignment[i] = found;
        }
        return assignment;
    }

    @Override
    public ItemStack assemble(FabricatorInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RedPlanetRecipes.FABRICATING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return RedPlanetRecipes.FABRICATING.get();
    }

    /** Not a vanilla crafting recipe; keeps the recipe book from trying to show it. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    public static class Serializer implements RecipeSerializer<FabricatingRecipe> {
        private static final MapCodec<FabricatingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                        SizedIngredient.FLAT_CODEC.listOf(1, MAX_INGREDIENTS).fieldOf("ingredients")
                                .forGetter(FabricatingRecipe::ingredients),
                        ItemStack.STRICT_CODEC.fieldOf("result").forGetter(FabricatingRecipe::result),
                        Codec.intRange(1, 72000).optionalFieldOf("time", DEFAULT_TIME).forGetter(FabricatingRecipe::time))
                .apply(instance, FabricatingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> STREAM_CODEC = StreamCodec.composite(
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), FabricatingRecipe::ingredients,
                ItemStack.STREAM_CODEC, FabricatingRecipe::result,
                ByteBufCodecs.VAR_INT, FabricatingRecipe::time,
                FabricatingRecipe::new);

        @Override
        public MapCodec<FabricatingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
