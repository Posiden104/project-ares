package com.redplanet.data;

import com.redplanet.RedPlanet;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Wires up data generation. Run it with {@code ./gradlew runData}; output lands in
 * {@code src/generated/resources}, which {@code build.gradle} adds to the mod's resources.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class RedPlanetDataGen {
    private RedPlanetDataGen() {}

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper existingFileHelper = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();

        generator.addProvider(
                event.includeClient(), new RedPlanetBlockStates(output, existingFileHelper));

        RedPlanetBlockTags blockTags = generator.addProvider(
                event.includeServer(), new RedPlanetBlockTags(output, lookupProvider, existingFileHelper));
        generator.addProvider(
                event.includeServer(),
                new RedPlanetItemTags(output, lookupProvider, blockTags.contentsGetter(), existingFileHelper));

        generator.addProvider(
                event.includeServer(),
                new LootTableProvider(
                        output,
                        Set.of(),
                        List.of(new LootTableProvider.SubProviderEntry(
                                RedPlanetBlockLoot::new, LootContextParamSets.BLOCK)),
                        lookupProvider));

        generator.addProvider(
                event.includeServer(),
                new net.neoforged.neoforge.common.data.AdvancementProvider(
                        output, lookupProvider, existingFileHelper, List.of(new RedPlanetAdvancements())));
    }
}
