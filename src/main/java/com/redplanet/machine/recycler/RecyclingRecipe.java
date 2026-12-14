package com.redplanet.machine.recycler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.redplanet.machine.RedPlanetRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * A recycler recipe: {@code count} of an item, ground one at a time, make one {@code result}.
 *
 * <pre>{@code
 * { "type": "redplanet:recycling",
 *   "ingredient": { "item": "redplanet:regolith" },
 *   "count": 128,
 *   "result": { "id": "minecraft:raw_iron" } }
 * }</pre>
 *
 * <p>The count can be more than a stack: the recycler never holds the whole batch, it eats one item
 * at a time into a meter (see {@link RecyclerBlockEntity}). Each item is worth {@code 1/count} of the
 * result, so different inputs with the same result can be mixed freely.
 *
 * <p>Two optional fields are for the reclamation mill only:
 * <ul>
 *   <li>{@code "mill_only": true}: the plain recycler can't grind it.
 *   <li>{@code "byproduct": {"id": ...}} with {@code "byproduct_share"} (default 0.25): the mill also
 *       gets that much of the byproduct for every one of the result, as a second, smaller output.
 * </ul>
 */
public class RecyclingRecipe implements Recipe<SingleRecipeInput> {
    private final Ingredient ingredient;
    private final int count;
    private final ItemStack result;
    private final boolean millOnly;
    private final ItemStack byproduct;
    private final float byproductShare;

    public RecyclingRecipe(Ingredient ingredient, int count, ItemStack result) {
        this(ingredient, count, result, false, ItemStack.EMPTY, 0.25F);
    }

    public RecyclingRecipe(Ingredient ingredient, int count, ItemStack result, boolean millOnly, ItemStack byproduct,
            float byproductShare) {
        this.ingredient = ingredient;
        this.count = count;
        this.result = result;
        this.millOnly = millOnly;
        this.byproduct = byproduct;
        this.byproductShare = byproductShare;
    }

    /** Whether only the reclamation mill grinds it. */
    public boolean millOnly() {
        return millOnly;
    }

    /** What the reclamation mill gets out of it besides the result; empty for none. */
    public ItemStack byproduct() {
        return byproduct;
    }

    /** How much byproduct the mill gets for each one of the result. */
    public float byproductShare() {
        return byproductShare;
    }

    /**
     * The recipe for this item in a plain recycler ({@code mill} false) or the reclamation mill: a
     * mill-only recipe is skipped by the recycler, and preferred by the mill.
     */
    public static java.util.Optional<net.minecraft.world.item.crafting.RecipeHolder<RecyclingRecipe>> find(
            Level level, ItemStack stack, boolean mill) {
        if (stack.isEmpty()) {
            return java.util.Optional.empty();
        }
        var all = level.getRecipeManager().getRecipesFor(RedPlanetRecipes.RECYCLING.get(), new SingleRecipeInput(stack), level);
        net.minecraft.world.item.crafting.RecipeHolder<RecyclingRecipe> plain = null;
        for (var holder : all) {
            if (holder.value().millOnly()) {
                if (mill) {
                    return java.util.Optional.of(holder);
                }
            } else if (plain == null) {
                plain = holder;
            }
        }
        return java.util.Optional.ofNullable(plain);
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    /** How many of the ingredient make one result. */
    public int count() {
        return count;
    }

    public ItemStack result() {
        return result;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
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
        return RedPlanetRecipes.RECYCLING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return RedPlanetRecipes.RECYCLING.get();
    }

    @Override
    public boolean isSpecial() {
        // Keeps it out of the vanilla recipe book, which has no idea what to do with it.
        return true;
    }

    public static class Serializer implements RecipeSerializer<RecyclingRecipe> {
        private static final MapCodec<RecyclingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                        Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(RecyclingRecipe::ingredient),
                        Codec.intRange(1, RecyclerBlockEntity.PARTS_PER_OUTPUT).fieldOf("count").forGetter(RecyclingRecipe::count),
                        ItemStack.STRICT_CODEC.fieldOf("result").forGetter(RecyclingRecipe::result),
                        Codec.BOOL.optionalFieldOf("mill_only", false).forGetter(RecyclingRecipe::millOnly),
                        ItemStack.STRICT_CODEC.optionalFieldOf("byproduct", ItemStack.EMPTY).forGetter(RecyclingRecipe::byproduct),
                        Codec.floatRange(0.0F, 1.0F).optionalFieldOf("byproduct_share", 0.25F)
                                .forGetter(RecyclingRecipe::byproductShare))
                .apply(instance, RecyclingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, RecyclingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, RecyclingRecipe::ingredient,
                ByteBufCodecs.VAR_INT, RecyclingRecipe::count,
                ItemStack.STREAM_CODEC, RecyclingRecipe::result,
                ByteBufCodecs.BOOL, RecyclingRecipe::millOnly,
                ItemStack.OPTIONAL_STREAM_CODEC, RecyclingRecipe::byproduct,
                ByteBufCodecs.FLOAT, RecyclingRecipe::byproductShare,
                RecyclingRecipe::new);

        @Override
        public MapCodec<RecyclingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RecyclingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
