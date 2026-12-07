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
 * A fabricator recipe: up to six ingredients, each with a count, anywhere in the inputs, turned into
 * one result over {@code time} ticks of powered work. The player chooses which recipe to run.
 *
 * <p>Data-driven ({@code data/<ns>/recipe/*.json}, type {@code redplanet:fabricating}), so a pack
 * author can add or change recipes without code:
 *
 * <pre>{@code
 * {
 *   "type": "redplanet:fabricating",
 *   "ingredients": [ { "item": "minecraft:raw_iron", "count": 1 } ],
 *   "result": { "id": "minecraft:iron_ingot" },
 *   "time": 100,
 *   "experience": 0.7
 * }
 * }</pre>
 *
 * <p>{@code experience} is optional, for the recipes that are smelting by another name.
 * {@code tier} (optional, default 1): 2 makes it on the precision assembler only.
 * {@code automatic} (optional, default false) marks a recipe the fabricator queues by itself whenever
 * its materials are in the inputs: smelting ores, so raw ore dropped in (by hand or hopper) comes out
 * as ingots with no clicking.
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
    private final float experience;
    private final boolean automatic;
    private final int tier;

    public FabricatingRecipe(List<SizedIngredient> ingredients, ItemStack result, int time, float experience,
            boolean automatic) {
        this(ingredients, result, time, experience, automatic, 1);
    }

    public FabricatingRecipe(List<SizedIngredient> ingredients, ItemStack result, int time, float experience,
            boolean automatic, int tier) {
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.time = time;
        this.experience = experience;
        this.automatic = automatic;
        this.tier = tier;
    }

    /**
     * The machine tier it needs: 1 (the default) makes it on a fabricator or a precision assembler, 2 on
     * a precision assembler only. For the precise work: electronics, suit upgrades, tier 2 machines.
     */
    public int tier() {
        return tier;
    }

    /** Whether the fabricator queues this by itself when the inputs can pay for it (ore smelting). */
    public boolean automatic() {
        return automatic;
    }

    /**
     * Experience one craft gives, as a furnace gives it for smelting: banked in the machine and paid
     * out when a player takes from its output. 0 for anything that is not smelting.
     */
    public float experience() {
        return experience;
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

    /**
     * Whether the inputs hold enough for one craft, counting across slots. The fabricator does not use
     * this to choose what to make — the player picks from a list — but other mods may ask.
     */
    @Override
    public boolean matches(FabricatorInput input, Level level) {
        return FabricatorPlanner.take(input.stacks(), this) != null;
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
                        Codec.intRange(1, 72000).optionalFieldOf("time", DEFAULT_TIME).forGetter(FabricatingRecipe::time),
                        Codec.floatRange(0.0F, 1000.0F).optionalFieldOf("experience", 0.0F).forGetter(FabricatingRecipe::experience),
                        Codec.BOOL.optionalFieldOf("automatic", false).forGetter(FabricatingRecipe::automatic),
                        Codec.intRange(1, 2).optionalFieldOf("tier", 1).forGetter(FabricatingRecipe::tier))
                .apply(instance, FabricatingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> STREAM_CODEC = StreamCodec.composite(
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), FabricatingRecipe::ingredients,
                ItemStack.STREAM_CODEC, FabricatingRecipe::result,
                ByteBufCodecs.VAR_INT, FabricatingRecipe::time,
                ByteBufCodecs.FLOAT, FabricatingRecipe::experience,
                ByteBufCodecs.BOOL, FabricatingRecipe::automatic,
                ByteBufCodecs.VAR_INT, FabricatingRecipe::tier,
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
