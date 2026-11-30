package com.redplanet.machine;

import com.redplanet.RedPlanet;
import com.redplanet.machine.fabricator.FabricatingRecipe;
import com.redplanet.machine.recycler.RecyclingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Recipe types and their serializers. */
public final class RedPlanetRecipes {
    private RedPlanetRecipes() {}

    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, RedPlanet.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, RedPlanet.MOD_ID);

    public static final Supplier<RecipeType<FabricatingRecipe>> FABRICATING =
            TYPES.register("fabricating", () -> RecipeType.simple(RedPlanet.id("fabricating")));

    public static final Supplier<RecipeSerializer<FabricatingRecipe>> FABRICATING_SERIALIZER =
            SERIALIZERS.register("fabricating", FabricatingRecipe.Serializer::new);

    public static final Supplier<RecipeType<RecyclingRecipe>> RECYCLING =
            TYPES.register("recycling", () -> RecipeType.simple(RedPlanet.id("recycling")));

    public static final Supplier<RecipeSerializer<RecyclingRecipe>> RECYCLING_SERIALIZER =
            SERIALIZERS.register("recycling", RecyclingRecipe.Serializer::new);

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        SERIALIZERS.register(modBus);
    }
}
