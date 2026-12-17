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
                        // A cable is a thin strip of conduit, not a wall: running one through a hole leaves the
                        // hole. The sealed cable is the one that goes through a wall.
                        RedPlanetBlocks.CABLE.get(),
                        RedPlanetBlocks.COPPER_CABLE.get(),
                        // Signal wire is a strip like the cable; the panels and the scaffold are no
                        // walls either.
                        RedPlanetBlocks.SIGNAL_WIRE.get(),
                        RedPlanetBlocks.PALM_READER.get(),
                        RedPlanetBlocks.AIRLOCK_CONTROLLER.get(),
                        RedPlanetBlocks.SOLAR_SCAFFOLD.get(),
                        RedPlanetBlocks.SOLAR_TRACKER.get(),
                        RedPlanetBlocks.ANTENNA_DISH.get(),
                        RedPlanetBlocks.LOOSE_REGOLITH.get(),
                        // Loose dust and stacked rubble: full of gaps.
                        RedPlanetBlocks.SENTINEL_DUST.get(),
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
                        RedPlanetBlocks.ALLOY_PLATING.get(),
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
                        RedPlanetBlocks.URANIUM_RTG.get(),
                        RedPlanetBlocks.OXYGEN_GENERATOR.get(),
                        RedPlanetBlocks.BOTTLE_FILLER.get(),
                        RedPlanetBlocks.FABRICATOR.get(),
                        RedPlanetBlocks.RECYCLER.get(),
                        RedPlanetBlocks.MOTOR_DRIVE.get(),
                        RedPlanetBlocks.ASSEMBLER.get(),
                        RedPlanetBlocks.RECLAMATION_MILL.get(),
                        RedPlanetBlocks.SUIT_WORKBENCH.get(),
                        RedPlanetBlocks.DRILL_RIG.get(),
                        RedPlanetBlocks.HANGAR_CONTROLLER.get(),
                        RedPlanetBlocks.SOLAR_PANEL.get(),
                        RedPlanetBlocks.ADVANCED_SOLAR_PANEL.get(),
                        RedPlanetBlocks.CABLE.get(),
                        RedPlanetBlocks.COPPER_CABLE.get(),
                        RedPlanetBlocks.SEALED_CABLE.get(),
                        RedPlanetBlocks.SEALED_ACCESS_PANEL.get(),
                        RedPlanetBlocks.SEALED_SIGNAL_WIRE.get(),
                        RedPlanetBlocks.BATTERY.get(),
                        RedPlanetBlocks.CHARGE_CONTROLLER.get(),
                        RedPlanetBlocks.LAMP.get(),
                        RedPlanetBlocks.CHARGING_PAD.get(),
                        RedPlanetBlocks.PREFAB_KIT.get(),
                        RedPlanetBlocks.RESISTOR.get(),
                        RedPlanetBlocks.VENT.get(),
                        RedPlanetBlocks.AIR_MONITOR.get(),
                        RedPlanetBlocks.CO2_SCRUBBER.get(),
                        RedPlanetBlocks.DUCT.get(),
                        RedPlanetBlocks.SEALED_DUCT.get(),
                        RedPlanetBlocks.SUPPLY_VENT.get(),
                        RedPlanetBlocks.STORAGE_TANK.get(),
                        RedPlanetBlocks.HYDROGEN_TANK.get(),
                        RedPlanetBlocks.METHANE_TANK.get(),
                        RedPlanetBlocks.METHANE_PROPELLANT_TANK.get(),
                        RedPlanetBlocks.OXYGEN_PROPELLANT_TANK.get(),
                        RedPlanetBlocks.FUEL_LOADER.get(),
                        RedPlanetBlocks.MAINFRAME_TERMINAL.get(),
                        RedPlanetBlocks.MAINFRAME_POWER_PORT.get(),
                        RedPlanetBlocks.SEALED_FLUID_PIPE.get(),
                        RedPlanetBlocks.ICE_MELTER.get(),
                        RedPlanetBlocks.ELECTROLYZER.get(),
                        RedPlanetBlocks.ALGAE_BIOREACTOR.get(),
                        RedPlanetBlocks.SABATIER_REACTOR.get(),
                        RedPlanetBlocks.METHANE_GENERATOR.get(),
                        RedPlanetBlocks.WEATHER_STATION.get(),
                        RedPlanetBlocks.PANEL_SWEEPER.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.FLUID_PIPE.get(), RedPlanetBlocks.SEALED_FLUID_PIPE.get(), RedPlanetBlocks.ICE_MELTER.get(),
                        RedPlanetBlocks.ELECTROLYZER.get(), RedPlanetBlocks.ALGAE_BIOREACTOR.get(),
                        RedPlanetBlocks.SABATIER_REACTOR.get(), RedPlanetBlocks.METHANE_GENERATOR.get(),
                        RedPlanetBlocks.METHANE_PROPELLANT_TANK.get(), RedPlanetBlocks.OXYGEN_PROPELLANT_TANK.get(),
                        RedPlanetBlocks.FUEL_LOADER.get(), RedPlanetBlocks.PROPELLANT_TEST_STAND.get(),
                        RedPlanetBlocks.MAINFRAME_CASING.get(), RedPlanetBlocks.MAINFRAME_GLASS.get(),
                        RedPlanetBlocks.MAINFRAME_TERMINAL.get(), RedPlanetBlocks.MAINFRAME_POWER_PORT.get(),
                        RedPlanetBlocks.LAUNCH_PAD.get(), RedPlanetBlocks.LANDING_BEACON.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.VENT.get(), RedPlanetBlocks.AIR_MONITOR.get(), RedPlanetBlocks.CO2_SCRUBBER.get(), RedPlanetBlocks.DUCT.get(), RedPlanetBlocks.SEALED_DUCT.get(), RedPlanetBlocks.SUPPLY_VENT.get(), RedPlanetBlocks.STORAGE_TANK.get(), RedPlanetBlocks.HYDROGEN_TANK.get(), RedPlanetBlocks.METHANE_TANK.get(), RedPlanetBlocks.BROKEN_RTG.get(), RedPlanetBlocks.RESISTOR.get(),
                        RedPlanetBlocks.SEALED_CABLE.get(), RedPlanetBlocks.SEALED_ACCESS_PANEL.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(pickaxeBlocks());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RedPlanetBlocks.DEAD_CONSOLE.get(), RedPlanetBlocks.FLICKERING_CONSOLE.get(),
                RedPlanetBlocks.WRECKED_SEAT.get(), RedPlanetBlocks.EMERGENCY_OXYGEN_TANK.get(),
                RedPlanetBlocks.DAMAGED_AIRLOCK_DOOR.get(), RedPlanetBlocks.SALVAGE_PANEL.get(),
                RedPlanetBlocks.BLACK_BOX_RECORDER.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.DAMAGED_AIRLOCK_DOOR.get(), RedPlanetBlocks.BLACK_BOX_RECORDER.get());
        // Thin ground pieces with no seal: a room with one on its floor leaks through that cell.
        tag(RedPlanetTags.LEAKS_AIR).add(RedPlanetBlocks.CABLE_BUNDLE.get(), RedPlanetBlocks.SPARKING_WIRE.get(),
                RedPlanetBlocks.SHIP_DEBRIS.get(), RedPlanetBlocks.OXYGEN_LEAK_VENT.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RedPlanetBlocks.SHIP_DOOR.get(), RedPlanetBlocks.PRESSURE_DOOR.get(),
                RedPlanetBlocks.BULKHEAD_VIEWPORT.get(),
                RedPlanetBlocks.PNEUMATIC_DOOR.get(), RedPlanetBlocks.PNEUMATIC_VIEWPORT.get(),
                RedPlanetBlocks.AIRLOCK_CONTROLLER.get(), RedPlanetBlocks.PALM_READER.get(),
                RedPlanetBlocks.SIGNAL_WIRE.get(), RedPlanetBlocks.SEALED_SIGNAL_WIRE.get(),
                RedPlanetBlocks.SOLAR_SCAFFOLD.get(), RedPlanetBlocks.SOLAR_TRACKER.get(),
                RedPlanetBlocks.SIGNAL_BEACON.get(), RedPlanetBlocks.ANTENNA_DISH.get(), RedPlanetBlocks.COPPER_ORE.get(), RedPlanetBlocks.DENSE_ROCK.get(),
                RedPlanetBlocks.SILICA_DEPOSIT.get(), RedPlanetBlocks.MACHINE_BLOCK.get());
        tag(Tags.Blocks.ORES).add(RedPlanetBlocks.SILICA_DEPOSIT.get());
        tag(RedPlanetTags.ORES_SILICA_BLOCK).add(RedPlanetBlocks.SILICA_DEPOSIT.get());
        tag(BlockTags.DOORS).add(RedPlanetBlocks.SHIP_DOOR.get(), RedPlanetBlocks.PRESSURE_DOOR.get(),
                RedPlanetBlocks.BULKHEAD_VIEWPORT.get(),
                RedPlanetBlocks.PNEUMATIC_DOOR.get(), RedPlanetBlocks.PNEUMATIC_VIEWPORT.get());
        tag(BlockTags.BUTTONS).add(RedPlanetBlocks.PALM_READER.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(RedPlanetBlocks.SHIP_DOOR.get(), RedPlanetBlocks.PRESSURE_DOOR.get(),
                RedPlanetBlocks.BULKHEAD_VIEWPORT.get());
        // Meteor rock: an iron pickaxe or better, and slow even then.
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.DENSE_ROCK.get());
        // Deep stone: what diamond tools can mine, which on this planet means titanium.
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RedPlanetBlocks.DENSE_STONE.get(), RedPlanetBlocks.STAINED_RUST_STONE.get());
        tag(BlockTags.NEEDS_DIAMOND_TOOL).add(RedPlanetBlocks.DENSE_STONE.get());
        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(RedPlanetBlocks.DENSE_REGOLITH.get());
        tag(Tags.Blocks.ORES).add(RedPlanetBlocks.COPPER_ORE.get());
        tag(Tags.Blocks.ORES_COPPER).add(RedPlanetBlocks.COPPER_ORE.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(stoneTierBlocks());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.REINFORCED_BULKHEAD.get());

        tag(BlockTags.MINEABLE_WITH_SHOVEL)
                .add(RedPlanetBlocks.SCORCHED_REGOLITH.get(), RedPlanetBlocks.REGOLITH.get())
                .add(RedPlanetBlocks.HABITAT_SOIL.get(), RedPlanetBlocks.LOOSE_REGOLITH.get());

        // What saplings, flowers and most plants check for "can I stand here". Habitat soil is in it;
        // regolith is not, so the planet's own surface stays barren.
        tag(BlockTags.DIRT).add(RedPlanetBlocks.HABITAT_SOIL.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.HEMATITE_ORE.get(), RedPlanetBlocks.ILMENITE_ORE.get(), RedPlanetBlocks.PERMAFROST.get())
                .add(RedPlanetBlocks.BAUXITE_ORE.get(), RedPlanetBlocks.ALLOY_PLATING.get(), RedPlanetBlocks.HANGAR_DOOR.get(),
                        RedPlanetBlocks.HANGAR_REMOTE_PANEL.get(), RedPlanetBlocks.DISPLAY_PANEL.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(RedPlanetBlocks.HEMATITE_ORE.get(), RedPlanetBlocks.BAUXITE_ORE.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.ILMENITE_ORE.get());

        // Sentinel (R6).
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RedPlanetBlocks.SENTINEL_ROCK.get(), RedPlanetBlocks.WOLFRAMITE_ORE.get());
        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(RedPlanetBlocks.SENTINEL_DUST.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.WOLFRAMITE_ORE.get());
        tag(Tags.Blocks.ORES).add(RedPlanetBlocks.WOLFRAMITE_ORE.get());

        // Vanguard (R5).
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RedPlanetBlocks.VANGUARD_ROCK.get(), RedPlanetBlocks.PENTLANDITE_ORE.get(),
                RedPlanetBlocks.URANINITE_ORE.get(), RedPlanetBlocks.VANGUARD_HEMATITE_ORE.get(),
                RedPlanetBlocks.DRY_ICE.get(), RedPlanetBlocks.URANIUM_RTG.get());
        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(RedPlanetBlocks.VANGUARD_REGOLITH.get(), RedPlanetBlocks.HYDRATED_CLAY.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(RedPlanetBlocks.VANGUARD_HEMATITE_ORE.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(RedPlanetBlocks.PENTLANDITE_ORE.get(), RedPlanetBlocks.URANINITE_ORE.get());
        tag(Tags.Blocks.ORES).add(RedPlanetBlocks.PENTLANDITE_ORE.get(), RedPlanetBlocks.URANINITE_ORE.get(),
                RedPlanetBlocks.VANGUARD_HEMATITE_ORE.get());
        tag(Tags.Blocks.ORES_IRON).add(RedPlanetBlocks.VANGUARD_HEMATITE_ORE.get());

        // Shared tags, so ore-processing mods (Mekanism's enrichment, any grinder) know what these are.
        tag(Tags.Blocks.ORES).add(RedPlanetBlocks.HEMATITE_ORE.get(), RedPlanetBlocks.ILMENITE_ORE.get(),
                RedPlanetBlocks.BAUXITE_ORE.get());
        tag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ores/aluminum")))
                .add(RedPlanetBlocks.BAUXITE_ORE.get());
        tag(Tags.Blocks.ORES_IRON).add(RedPlanetBlocks.HEMATITE_ORE.get());
        tag(RedPlanetTags.ORES_TITANIUM_BLOCK).add(RedPlanetBlocks.ILMENITE_ORE.get());

        tag(RedPlanetTags.CARVER_REPLACEABLES)
                .add(
                        RedPlanetBlocks.RUST_STONE.get(),
                        RedPlanetBlocks.REGOLITH.get(),
                        RedPlanetBlocks.SCORCHED_REGOLITH.get(),
                        RedPlanetBlocks.HEMATITE_ORE.get(),
                        RedPlanetBlocks.ILMENITE_ORE.get(),
                        RedPlanetBlocks.BAUXITE_ORE.get(),
                        RedPlanetBlocks.COPPER_ORE.get(),
                        RedPlanetBlocks.STAINED_RUST_STONE.get(),
                        RedPlanetBlocks.SILICA_DEPOSIT.get(),
                        RedPlanetBlocks.LOOSE_REGOLITH.get(),
                        RedPlanetBlocks.DENSE_STONE.get(),
                        RedPlanetBlocks.DENSE_REGOLITH.get(),
                        RedPlanetBlocks.PERMAFROST.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(RedPlanetBlocks.RUST_STONE.get(), RedPlanetBlocks.RUST_COBBLESTONE.get())
                .add(RedPlanetBlocks.CRYO_BUNK.get(), RedPlanetBlocks.SUPPLY_LOCKER.get())
                .add(RedPlanetBlocks.RTG.get(), RedPlanetBlocks.OXYGEN_GENERATOR.get(), RedPlanetBlocks.FABRICATOR.get(), RedPlanetBlocks.RECYCLER.get(), RedPlanetBlocks.MOTOR_DRIVE.get(), RedPlanetBlocks.SOLAR_PANEL.get(), RedPlanetBlocks.ADVANCED_SOLAR_PANEL.get())
                .add(RedPlanetBlocks.CABLE.get(), RedPlanetBlocks.COPPER_CABLE.get(), RedPlanetBlocks.BATTERY.get(), RedPlanetBlocks.CHARGE_CONTROLLER.get(), RedPlanetBlocks.LAMP.get(),
                        RedPlanetBlocks.CHARGING_PAD.get(), RedPlanetBlocks.PREFAB_KIT.get())
                .add(RedPlanetBlocks.WEATHER_STATION.get(), RedPlanetBlocks.PANEL_SWEEPER.get(), RedPlanetBlocks.BOTTLE_FILLER.get())
                .add(RedPlanetBlocks.ASSEMBLER.get(), RedPlanetBlocks.RECLAMATION_MILL.get(), RedPlanetBlocks.SUIT_WORKBENCH.get(),
                        RedPlanetBlocks.DRILL_RIG.get(), RedPlanetBlocks.HANGAR_CONTROLLER.get())
                .add(RedPlanetBlocks.ROVER_WHEEL.get(), RedPlanetBlocks.LARGE_ROVER_WHEEL.get(),
                        RedPlanetBlocks.ROVER_CONSOLE.get(), RedPlanetBlocks.ROVER_SEAT.get());

        // What a drill rig keeps on "ore only", besides c:ores: ice for water, copper-stained rock and
        // impact slag for the recycler.
        tag(RedPlanetTags.DRILL_KEEPS).add(RedPlanetBlocks.PERMAFROST.get(), RedPlanetBlocks.STAINED_RUST_STONE.get(),
                RedPlanetBlocks.IMPACT_SLAG.get());
        tag(RedPlanetTags.DRILL_CANNOT_DIG);

        // Without this, walls do not connect to each other. WallBlock.connectsTo only joins to a
        // neighbour that is in this tag or presents a sturdy face, and a wall's own side is a thin
        // post, not sturdy — which is why these happily connected to full hull plating while
        // ignoring the wall right next to them.
        tag(BlockTags.WALLS)
                .add(RedPlanetBlocks.HULL_PLATING_WALL.get(), RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL.get());

        // Building pack. Cobblestone shapes leak like cobblestone; every other shape seals.
        tag(RedPlanetTags.LEAKS_AIR).add(RedPlanetBlocks.RUST_COBBLESTONE_STAIRS.get(),
                RedPlanetBlocks.RUST_COBBLESTONE_SLAB.get(), RedPlanetBlocks.RUST_COBBLESTONE_WALL.get());
        Block[] stone = {
            RedPlanetBlocks.RUST_STONE_STAIRS.get(), RedPlanetBlocks.RUST_STONE_SLAB.get(), RedPlanetBlocks.RUST_STONE_WALL.get(),
            RedPlanetBlocks.RUST_COBBLESTONE_STAIRS.get(), RedPlanetBlocks.RUST_COBBLESTONE_SLAB.get(),
            RedPlanetBlocks.RUST_COBBLESTONE_WALL.get(),
            RedPlanetBlocks.RUST_STONE_BRICKS.get(), RedPlanetBlocks.RUST_STONE_BRICK_STAIRS.get(),
            RedPlanetBlocks.RUST_STONE_BRICK_SLAB.get(), RedPlanetBlocks.RUST_STONE_BRICK_WALL.get(),
            RedPlanetBlocks.RUST_STONE_TILES.get(), RedPlanetBlocks.RUST_STONE_TILE_STAIRS.get(),
            RedPlanetBlocks.RUST_STONE_TILE_SLAB.get(), RedPlanetBlocks.RUST_STONE_TILE_WALL.get(),
            RedPlanetBlocks.RUST_STONE_PILLAR.get(), RedPlanetBlocks.CHISELED_RUST_STONE.get(),
            RedPlanetBlocks.SINTERED_REGOLITH_BRICKS.get(), RedPlanetBlocks.SINTERED_REGOLITH_BRICK_STAIRS.get(),
            RedPlanetBlocks.SINTERED_REGOLITH_BRICK_SLAB.get(), RedPlanetBlocks.SINTERED_REGOLITH_BRICK_WALL.get(),
        };
        // Metal: a stone pickaxe or better, like hull plating.
        Block[] metal = {
            RedPlanetBlocks.RIBBED_HULL_PLATING.get(), RedPlanetBlocks.RIBBED_HULL_PLATING_STAIRS.get(),
            RedPlanetBlocks.RIBBED_HULL_PLATING_SLAB.get(), RedPlanetBlocks.RIBBED_HULL_PLATING_WALL.get(),
            RedPlanetBlocks.RIVETED_HULL_PLATING.get(), RedPlanetBlocks.RIVETED_HULL_PLATING_STAIRS.get(),
            RedPlanetBlocks.RIVETED_HULL_PLATING_SLAB.get(), RedPlanetBlocks.RIVETED_HULL_PLATING_WALL.get(),
            RedPlanetBlocks.HABITAT_WALL_PANEL.get(), RedPlanetBlocks.HABITAT_WALL_PANEL_SEAM.get(),
            RedPlanetBlocks.HABITAT_WALL_PANEL_TRIM.get(),
        };
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(stone).add(metal);
        tag(BlockTags.NEEDS_STONE_TOOL).add(metal);
        tag(BlockTags.WALLS).add(RedPlanetBlocks.RUST_STONE_WALL.get(), RedPlanetBlocks.RUST_COBBLESTONE_WALL.get(),
                RedPlanetBlocks.RUST_STONE_BRICK_WALL.get(), RedPlanetBlocks.RUST_STONE_TILE_WALL.get(),
                RedPlanetBlocks.SINTERED_REGOLITH_BRICK_WALL.get(), RedPlanetBlocks.RIBBED_HULL_PLATING_WALL.get(),
                RedPlanetBlocks.RIVETED_HULL_PLATING_WALL.get());
        tag(BlockTags.STAIRS).add(RedPlanetBlocks.RUST_STONE_STAIRS.get(), RedPlanetBlocks.RUST_COBBLESTONE_STAIRS.get(),
                RedPlanetBlocks.RUST_STONE_BRICK_STAIRS.get(), RedPlanetBlocks.RUST_STONE_TILE_STAIRS.get(),
                RedPlanetBlocks.SINTERED_REGOLITH_BRICK_STAIRS.get(), RedPlanetBlocks.RIBBED_HULL_PLATING_STAIRS.get(),
                RedPlanetBlocks.RIVETED_HULL_PLATING_STAIRS.get());
        tag(BlockTags.SLABS).add(RedPlanetBlocks.RUST_STONE_SLAB.get(), RedPlanetBlocks.RUST_COBBLESTONE_SLAB.get(),
                RedPlanetBlocks.RUST_STONE_BRICK_SLAB.get(), RedPlanetBlocks.RUST_STONE_TILE_SLAB.get(),
                RedPlanetBlocks.SINTERED_REGOLITH_BRICK_SLAB.get(), RedPlanetBlocks.RIBBED_HULL_PLATING_SLAB.get(),
                RedPlanetBlocks.RIVETED_HULL_PLATING_SLAB.get());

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
