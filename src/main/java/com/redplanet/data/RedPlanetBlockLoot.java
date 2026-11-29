package com.redplanet.data;

import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Set;
import java.util.stream.Collectors;

/** What each block drops. */
public class RedPlanetBlockLoot extends BlockLootSubProvider {

    public RedPlanetBlockLoot(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        dropSelf(RedPlanetBlocks.HULL_PLATING.get());
        dropSelf(RedPlanetBlocks.HULL_PLATING_STAIRS.get());
        dropSelf(RedPlanetBlocks.HULL_PLATING_WALL.get());
        dropSelf(RedPlanetBlocks.SCORCHED_HULL_PLATING.get());
        dropSelf(RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS.get());
        dropSelf(RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL.get());
        dropSelf(RedPlanetBlocks.TORN_HULL_PLATING.get());
        dropSelf(RedPlanetBlocks.HULL_FRAME.get());
        dropSelf(RedPlanetBlocks.REINFORCED_BULKHEAD.get());
        dropSelf(RedPlanetBlocks.SCORCHED_REGOLITH.get());
        dropSelf(RedPlanetBlocks.REGOLITH.get());
        dropSelf(RedPlanetBlocks.HABITAT_SOIL.get());
        // Ores drop their raw material, with Fortune, and themselves with Silk Touch — like vanilla's.
        add(RedPlanetBlocks.HEMATITE_ORE.get(), block -> createOreDrop(block, Items.RAW_IRON));
        add(RedPlanetBlocks.ILMENITE_ORE.get(), block -> createOreDrop(block, RedPlanetItems.RAW_TITANIUM.get()));
        add(RedPlanetBlocks.PERMAFROST.get(), block -> createSingleItemTableWithSilkTouch(block, Items.ICE));
        // Contents are spilled by the block itself when broken; the table only drops the locker.
        dropSelf(RedPlanetBlocks.SUPPLY_LOCKER.get());
        dropSelf(RedPlanetBlocks.RTG.get());
        dropSelf(RedPlanetBlocks.OXYGEN_GENERATOR.get());
        dropSelf(RedPlanetBlocks.FABRICATOR.get());
        dropSelf(RedPlanetBlocks.SOLAR_PANEL.get());
        // A bed is two blocks and one item: only the head half drops, or you would get two back.
        add(RedPlanetBlocks.CRYO_BUNK.get(),
                block -> createSinglePropConditionTable(block, BedBlock.PART, BedPart.HEAD));
        dropSelf(RedPlanetBlocks.RUST_COBBLESTONE.get());
        // Like stone: breaks to cobble, and Silk Touch keeps it whole.
        add(RedPlanetBlocks.RUST_STONE.get(),
                block -> createSingleItemTableWithSilkTouch(block, RedPlanetBlocks.RUST_COBBLESTONE.get()));
        dropSelf(RedPlanetBlocks.IMPACT_SLAG.get());

        // A double slab has to drop two, which the plain self-drop table does not know to do.
        add(RedPlanetBlocks.HULL_PLATING_SLAB.get(), this::createSlabItemTable);
        add(RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB.get(), this::createSlabItemTable);

        // Already cracked; breaking it finishes the job. Silk Touch recovers the pane intact.
        dropWhenSilkTouch(RedPlanetBlocks.CRACKED_VIEWPORT.get());
    }

    /**
     * The blocks this provider is responsible for. Datagen fails the build if one of our blocks has
     * no loot table, which is the check that catches a block added without one.
     */
    @Override
    protected Iterable<Block> getKnownBlocks() {
        return RedPlanetBlocks.BLOCKS.getEntries().stream()
                .map(DeferredBlock.class::cast)
                .map(entry -> (Block) entry.get())
                .collect(Collectors.toList());
    }
}
