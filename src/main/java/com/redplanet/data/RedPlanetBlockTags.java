package com.redplanet.data;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetTags;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class RedPlanetBlockTags extends BlockTagsProvider {

    public RedPlanetBlockTags(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, RedPlanet.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // The damaged pieces. Solid enough to stand on, too full of holes to hold an atmosphere —
        // this tag is what makes a breach something the player has to find and fix.
        tag(RedPlanetTags.LEAKS_AIR)
                .add(
                        RedPlanetBlocks.TORN_HULL_PLATING.get(),
                        RedPlanetBlocks.HULL_FRAME.get(),
                        RedPlanetBlocks.CRACKED_VIEWPORT.get(),
                        // Loose dust and stacked rubble: full of gaps.
                        RedPlanetBlocks.REGOLITH.get(),
                        RedPlanetBlocks.SCORCHED_REGOLITH.get(),
                        RedPlanetBlocks.RUST_COBBLESTONE.get(),
                        Blocks.COBBLESTONE,
                        Blocks.COBBLESTONE_STAIRS,
                        Blocks.COBBLESTONE_SLAB,
                        Blocks.COBBLESTONE_WALL,
                        Blocks.MOSSY_COBBLESTONE,
                        Blocks.MOSSY_COBBLESTONE_STAIRS,
                        Blocks.MOSSY_COBBLESTONE_SLAB,
                        Blocks.MOSSY_COBBLESTONE_WALL,
                        Blocks.COBBLED_DEEPSLATE,
                        Blocks.COBBLED_DEEPSLATE_STAIRS,
                        Blocks.COBBLED_DEEPSLATE_SLAB,
                        Blocks.COBBLED_DEEPSLATE_WALL)
                // Other mods' cobblestones, by the shared tag.
                .addOptionalTag(ResourceLocation.fromNamespaceAndPath("c", "cobblestones"));

        tag(RedPlanetTags.SHIP_HULL)
                .add(
                        RedPlanetBlocks.HULL_PLATING.get(),
                        RedPlanetBlocks.HULL_PLATING_STAIRS.get(),
                        RedPlanetBlocks.HULL_PLATING_SLAB.get(),
                        RedPlanetBlocks.HULL_PLATING_WALL.get(),
                        RedPlanetBlocks.SCORCHED_HULL_PLATING.get(),
                        RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS.get(),
                        RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB.get(),
                        RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL.get(),
                        RedPlanetBlocks.TORN_HULL_PLATING.get(),
                        RedPlanetBlocks.HULL_FRAME.get(),
                        RedPlanetBlocks.REINFORCED_BULKHEAD.get());

        // What a wrench picks up whole: the machines and power blocks, never the structure.
        tag(RedPlanetTags.WRENCH_PICKUP)
                .add(
                        RedPlanetBlocks.RTG.get(),
                        RedPlanetBlocks.OXYGEN_GENERATOR.get(),
                        RedPlanetBlocks.FABRICATOR.get(),
                        RedPlanetBlocks.RECYCLER.get(),
                        RedPlanetBlocks.SOLAR_PANEL.get(),
                        RedPlanetBlocks.CABLE.get(),
                        RedPlanetBlocks.SEALED_CABLE.get(),
                        RedPlanetBlocks.BATTERY.get(),
                        RedPlanetBlocks.CHARGE_CONTROLLER.get(),
                        RedPlanetBlocks.LAMP.get(),
                        RedPlanetBlocks.RESISTOR.get(),
                        RedPlanetBlocks.VENT.get(),
                        RedPlanetBlocks.AIR_MONITOR.get(),
                        RedPlanetBlocks.CO2_SCRUBBER.get(),
                        RedPlanetBlocks.DUCT.get(),
                        RedPlanetBlocks.SEALED_DUCT.get(),
                        RedPlanetBlocks.SUPPLY_VENT.get(),
                        RedPlanetBlocks.STORAGE_TANK.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.VENT.get(), RedPlanetBlocks.AIR_MONITOR.get(), RedPlanetBlocks.CO2_SCRUBBER.get(), RedPlanetBlocks.DUCT.get(), RedPlanetBlocks.SEALED_DUCT.get(), RedPlanetBlocks.SUPPLY_VENT.get(), RedPlanetBlocks.STORAGE_TANK.get(), RedPlanetBlocks.BROKEN_RTG.get(), RedPlanetBlocks.RESISTOR.get(),
                        RedPlanetBlocks.SEALED_CABLE.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(pickaxeBlocks());
        tag(BlockTags.NEEDS_STONE_TOOL).add(stoneTierBlocks());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.REINFORCED_BULKHEAD.get());

        tag(BlockTags.MINEABLE_WITH_SHOVEL)
                .add(RedPlanetBlocks.SCORCHED_REGOLITH.get(), RedPlanetBlocks.REGOLITH.get())
                .add(RedPlanetBlocks.HABITAT_SOIL.get());

        // What saplings, flowers and most plants check for "can I stand here". Habitat soil is in it;
        // regolith is not, so the planet's own surface stays barren.
        tag(BlockTags.DIRT).add(RedPlanetBlocks.HABITAT_SOIL.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.HEMATITE_ORE.get(), RedPlanetBlocks.ILMENITE_ORE.get(), RedPlanetBlocks.PERMAFROST.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(RedPlanetBlocks.HEMATITE_ORE.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.ILMENITE_ORE.get());

        // Shared tags, so ore-processing mods (Mekanism's enrichment, any grinder) know what these are.
        tag(Tags.Blocks.ORES).add(RedPlanetBlocks.HEMATITE_ORE.get(), RedPlanetBlocks.ILMENITE_ORE.get());
        tag(Tags.Blocks.ORES_IRON).add(RedPlanetBlocks.HEMATITE_ORE.get());
        tag(RedPlanetTags.ORES_TITANIUM_BLOCK).add(RedPlanetBlocks.ILMENITE_ORE.get());

        tag(RedPlanetTags.CARVER_REPLACEABLES)
                .add(
                        RedPlanetBlocks.RUST_STONE.get(),
                        RedPlanetBlocks.REGOLITH.get(),
                        RedPlanetBlocks.SCORCHED_REGOLITH.get(),
                        RedPlanetBlocks.HEMATITE_ORE.get(),
                        RedPlanetBlocks.ILMENITE_ORE.get(),
                        RedPlanetBlocks.PERMAFROST.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.RUST_STONE.get(), RedPlanetBlocks.RUST_COBBLESTONE.get())
                .add(RedPlanetBlocks.CRYO_BUNK.get(), RedPlanetBlocks.SUPPLY_LOCKER.get())
                .add(RedPlanetBlocks.RTG.get(), RedPlanetBlocks.OXYGEN_GENERATOR.get(), RedPlanetBlocks.FABRICATOR.get(), RedPlanetBlocks.RECYCLER.get(), RedPlanetBlocks.SOLAR_PANEL.get())
                .add(RedPlanetBlocks.CABLE.get(), RedPlanetBlocks.BATTERY.get(), RedPlanetBlocks.CHARGE_CONTROLLER.get(), RedPlanetBlocks.LAMP.get());

        // Without this, walls do not connect to each other. WallBlock.connectsTo only joins to a
        // neighbour that is in this tag or presents a sturdy face, and a wall's own side is a thin
        // post, not sturdy — which is why these happily connected to full hull plating while
        // ignoring the wall right next to them.
        tag(BlockTags.WALLS)
                .add(RedPlanetBlocks.HULL_PLATING_WALL.get(), RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL.get());

        // Exposed ribs are something to climb out of the wreck on.
        tag(BlockTags.CLIMBABLE).add(RedPlanetBlocks.HULL_FRAME.get());
    }

    private Block[] stoneTierBlocks() {
        return new Block[] {
            RedPlanetBlocks.HULL_PLATING.get(),
            RedPlanetBlocks.HULL_PLATING_STAIRS.get(),
            RedPlanetBlocks.HULL_PLATING_SLAB.get(),
            RedPlanetBlocks.HULL_PLATING_WALL.get(),
            RedPlanetBlocks.SCORCHED_HULL_PLATING.get(),
            RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS.get(),
            RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB.get(),
            RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL.get(),
        };
    }

    private Block[] pickaxeBlocks() {
        Block[] stoneTier = stoneTierBlocks();
        Block[] all = new Block[stoneTier.length + 4];
        System.arraycopy(stoneTier, 0, all, 0, stoneTier.length);
        all[stoneTier.length] = RedPlanetBlocks.TORN_HULL_PLATING.get();
        all[stoneTier.length + 1] = RedPlanetBlocks.HULL_FRAME.get();
        all[stoneTier.length + 2] = RedPlanetBlocks.REINFORCED_BULKHEAD.get();
        all[stoneTier.length + 3] = RedPlanetBlocks.IMPACT_SLAG.get();
        return all;
    }
}
