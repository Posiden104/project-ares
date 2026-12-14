package com.redplanet.data;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetTags;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

/**
 * Item tags. Ore items get their tags by copying the block tags, so an ore block and its item can
 * never disagree about what they are.
 */
public class RedPlanetItemTags extends ItemTagsProvider {

    public RedPlanetItemTags(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            CompletableFuture<TagsProvider.TagLookup<Block>> blockTags,
            ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, blockTags, RedPlanet.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        copy(Tags.Blocks.ORES, Tags.Items.ORES);
        copy(Tags.Blocks.ORES_IRON, Tags.Items.ORES_IRON);
        copy(Tags.Blocks.ORES_COPPER, Tags.Items.ORES_COPPER);
        copy(RedPlanetTags.ORES_TITANIUM_BLOCK, RedPlanetTags.ORES_TITANIUM);
        copy(RedPlanetTags.ORES_SILICA_BLOCK, RedPlanetTags.ORES_SILICA);
        tag(RedPlanetTags.GEMS_SILICA).add(RedPlanetItems.SILICA.get());
        tag(RedPlanetTags.SILICON).add(RedPlanetItems.SILICON_WAFER.get());

        tag(RedPlanetTags.RAW_TITANIUM).add(RedPlanetItems.RAW_TITANIUM.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(RedPlanetTags.RAW_TITANIUM);
        tag(RedPlanetTags.INGOTS_TITANIUM).add(RedPlanetItems.TITANIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(RedPlanetTags.INGOTS_TITANIUM);

        // Aluminium goes by the shared tags' American spelling.
        var rawAluminum = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "raw_materials/aluminum"));
        var ingotsAluminum = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ingots/aluminum"));
        tag(rawAluminum).add(RedPlanetItems.RAW_BAUXITE.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(rawAluminum);
        tag(ingotsAluminum).add(RedPlanetItems.ALUMINIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(ingotsAluminum);
        copy(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ores/aluminum")),
                net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ores/aluminum")));

        // The tag every tech mod's wrench carries, so wrenches are interchangeable across mods.
        tag(Tags.Items.TOOLS_WRENCH).add(RedPlanetItems.WRENCH.get());
        tag(Tags.Items.TOOLS).addTag(Tags.Items.TOOLS_WRENCH);

        tag(net.minecraft.tags.ItemTags.PICKAXES).add(RedPlanetItems.TITANIUM_PICKAXE.get());
        tag(net.minecraft.tags.ItemTags.SHOVELS).add(RedPlanetItems.TITANIUM_SHOVEL.get());
        tag(Tags.Items.TOOLS).add(RedPlanetItems.KNIFE.get(), RedPlanetItems.TITANIUM_KNIFE.get(),
                RedPlanetItems.FLASHLIGHT.get());
        tag(net.minecraft.tags.ItemTags.HEAD_ARMOR).add(RedPlanetItems.FLASHLIGHT_HELMET.get());
        tag(Tags.Items.FOODS).add(RedPlanetItems.NUTRIENT_BAR.get(), RedPlanetItems.NUTRIENT_PASTE.get(),
                RedPlanetItems.ALGAE.get());
        tag(RedPlanetTags.CABLES).add(com.redplanet.block.RedPlanetBlocks.CABLE.asItem(),
                com.redplanet.block.RedPlanetBlocks.COPPER_CABLE.asItem());
        tag(RedPlanetTags.FOOD_SCRAPS).add(RedPlanetItems.ALGAE.get(), net.minecraft.world.item.Items.ROTTEN_FLESH,
                net.minecraft.world.item.Items.SPIDER_EYE, net.minecraft.world.item.Items.POISONOUS_POTATO);
        tag(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE).add(RedPlanetItems.KNIFE.get(),
                RedPlanetItems.TITANIUM_KNIFE.get());
    }
}
