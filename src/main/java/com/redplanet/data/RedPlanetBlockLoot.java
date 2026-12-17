package com.redplanet.data;

import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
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
        add(RedPlanetBlocks.BAUXITE_ORE.get(), block -> createOreDrop(block, RedPlanetItems.RAW_BAUXITE.get()));
        // Vanguard (R5).
        add(RedPlanetBlocks.PENTLANDITE_ORE.get(), block -> createOreDrop(block, RedPlanetItems.RAW_NICKEL.get()));
        add(RedPlanetBlocks.URANINITE_ORE.get(), block -> createOreDrop(block, RedPlanetItems.RAW_URANIUM.get()));
        add(RedPlanetBlocks.VANGUARD_HEMATITE_ORE.get(), block -> createOreDrop(block, Items.RAW_IRON));
        dropSelf(RedPlanetBlocks.VANGUARD_REGOLITH.get());
        dropSelf(RedPlanetBlocks.VANGUARD_ROCK.get());
        dropSelf(RedPlanetBlocks.HYDRATED_CLAY.get());
        dropSelf(RedPlanetBlocks.DRY_ICE.get());
        // Sentinel (R6).
        add(RedPlanetBlocks.WOLFRAMITE_ORE.get(), block -> createOreDrop(block, RedPlanetItems.RAW_TUNGSTEN.get()));
        dropSelf(RedPlanetBlocks.SENTINEL_DUST.get());
        dropSelf(RedPlanetBlocks.SENTINEL_ROCK.get());
        dropSelf(RedPlanetBlocks.ALLOY_PLATING.get());
        dropSelf(RedPlanetBlocks.HANGAR_DOOR.get());
        dropSelf(RedPlanetBlocks.HANGAR_REMOTE_PANEL.get());
        dropSelf(RedPlanetBlocks.DISPLAY_PANEL.get());
        add(RedPlanetBlocks.PERMAFROST.get(), block -> createSingleItemTableWithSilkTouch(block, Items.ICE));
        // Contents are spilled by the block itself when broken; the table only drops the locker.
        dropSelf(RedPlanetBlocks.SUPPLY_LOCKER.get());
        dropSelf(RedPlanetBlocks.ROVER_WHEEL.get());
        dropSelf(RedPlanetBlocks.LARGE_ROVER_WHEEL.get());
        dropSelf(RedPlanetBlocks.ROVER_CONSOLE.get());
        dropSelf(RedPlanetBlocks.ROVER_SEAT.get());
        keepsPower(RedPlanetBlocks.RTG.get());
        keepsPower(RedPlanetBlocks.URANIUM_RTG.get());
        keepsPower(RedPlanetBlocks.OXYGEN_GENERATOR.get());
        keepsPower(RedPlanetBlocks.FABRICATOR.get());
        keepsSides(RedPlanetBlocks.RECYCLER.get());
        keepsPower(RedPlanetBlocks.MOTOR_DRIVE.get());
        keepsPower(RedPlanetBlocks.SOLAR_PANEL.get());
        // Only the 2x2 panel's heart drops it; the other three blocks go with it.
        add(RedPlanetBlocks.ADVANCED_SOLAR_PANEL.get(), dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(dropped)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(com.redplanet.machine.AdvancedSolarPanelBlock.CORNER,
                                                com.redplanet.machine.AdvancedSolarPanelBlock.Corner.NORTH_WEST)))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
        // Only the lower half drops: it is the rig.
        add(RedPlanetBlocks.DRILL_RIG.get(), dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(dropped)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(com.redplanet.machine.drill.DrillRigBlock.HALF,
                                                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
        keepsPower(RedPlanetBlocks.HANGAR_CONTROLLER.get());
        dropSelf(RedPlanetBlocks.CABLE.get());
        dropSelf(RedPlanetBlocks.COPPER_CABLE.get());
        keepsPower(RedPlanetBlocks.CHARGE_CONTROLLER.get());
        keepsPower(RedPlanetBlocks.LAMP.get());
        keepsPower(RedPlanetBlocks.WEATHER_STATION.get());
        keepsPower(RedPlanetBlocks.PANEL_SWEEPER.get());
        // Only the charging pad's heart drops it, with its charge; the other three blocks go with it.
        add(RedPlanetBlocks.CHARGING_PAD.get(), dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(dropped)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(com.redplanet.rover.ChargingPadBlock.CORNER,
                                                com.redplanet.rover.ChargingPadBlock.Corner.NORTH_WEST)))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
        // Only the head of a tier 2 machine drops it; the tail goes with it.
        headKeepsPower(RedPlanetBlocks.ASSEMBLER.get());
        headKeepsPower(RedPlanetBlocks.RECLAMATION_MILL.get());
        headKeepsPower(RedPlanetBlocks.SUIT_WORKBENCH.get());
        // The kit keeps its blueprint; what was loaded into it spills out.
        add(RedPlanetBlocks.PREFAB_KIT.get(), dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.BLUEPRINT.get()))))));
        add(RedPlanetBlocks.SHIP_DOOR.get(), createDoorTable(RedPlanetBlocks.SHIP_DOOR.get()));
        add(RedPlanetBlocks.PRESSURE_DOOR.get(), createDoorTable(RedPlanetBlocks.PRESSURE_DOOR.get()));
        add(RedPlanetBlocks.BULKHEAD_VIEWPORT.get(), createDoorTable(RedPlanetBlocks.BULKHEAD_VIEWPORT.get()));
        add(RedPlanetBlocks.PNEUMATIC_DOOR.get(), createDoorTable(RedPlanetBlocks.PNEUMATIC_DOOR.get()));
        add(RedPlanetBlocks.PNEUMATIC_VIEWPORT.get(), createDoorTable(RedPlanetBlocks.PNEUMATIC_VIEWPORT.get()));
        dropSelf(RedPlanetBlocks.AIRLOCK_CONTROLLER.get());
        dropSelf(RedPlanetBlocks.PALM_READER.get());
        dropSelf(RedPlanetBlocks.SIGNAL_WIRE.get());
        filledPanel(RedPlanetBlocks.SEALED_SIGNAL_WIRE.get(), RedPlanetBlocks.SIGNAL_WIRE.asItem());
        dropSelf(RedPlanetBlocks.SOLAR_SCAFFOLD.get());
        dropSelf(RedPlanetBlocks.SOLAR_TRACKER.get());
        keepsPower(RedPlanetBlocks.SIGNAL_BEACON.get());
        dropSelf(RedPlanetBlocks.BOTTLE_FILLER.get());
        dropSelf(RedPlanetBlocks.ANTENNA_DISH.get());
        dropSelf(RedPlanetBlocks.DENSE_ROCK.get());
        dropSelf(RedPlanetBlocks.DENSE_STONE.get());
        dropSelf(RedPlanetBlocks.STAINED_RUST_STONE.get());
        dropSelf(RedPlanetBlocks.DENSE_REGOLITH.get());
        dropSelf(RedPlanetBlocks.LOOSE_REGOLITH.get());
        add(RedPlanetBlocks.COPPER_ORE.get(), block -> createOreDrop(block, Items.RAW_COPPER));
        // 2 to 4 silica, more with Fortune, like vanilla's multi-drop ores (redstone, lapis).
        add(RedPlanetBlocks.SILICA_DEPOSIT.get(), block -> createSilkTouchDispatchTable(block,
                applyExplosionDecay(block, LootItem.lootTableItem(RedPlanetItems.SILICA.get())
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(2.0F, 4.0F)))
                        .apply(ApplyBonusCount.addUniformBonusCount(
                                registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE))))));
        dropSelf(RedPlanetBlocks.MACHINE_BLOCK.get());
        dropSelf(RedPlanetBlocks.VENT.get());
        dropSelf(RedPlanetBlocks.AIR_MONITOR.get());
        keepsPower(RedPlanetBlocks.CO2_SCRUBBER.get());
        dropSelf(RedPlanetBlocks.DUCT.get());
        filledPanel(RedPlanetBlocks.SEALED_DUCT.get(), RedPlanetBlocks.DUCT.asItem());
        dropSelf(RedPlanetBlocks.FLUID_PIPE.get());
        filledPanel(RedPlanetBlocks.SEALED_FLUID_PIPE.get(), RedPlanetBlocks.FLUID_PIPE.asItem());
        // The water machines keep their face settings; their water stays behind.
        keepsSides(RedPlanetBlocks.ICE_MELTER.get());
        keepsSides(RedPlanetBlocks.ELECTROLYZER.get());
        keepsSides(RedPlanetBlocks.ALGAE_BIOREACTOR.get());
        keepsSides(RedPlanetBlocks.SABATIER_REACTOR.get());
        keepsPower(RedPlanetBlocks.METHANE_GENERATOR.get());
        dropSelf(RedPlanetBlocks.SUPPLY_VENT.get());
        dropSelf(RedPlanetBlocks.FUEL_LOADER.get());
        dropSelf(RedPlanetBlocks.PROPELLANT_TEST_STAND.get());
        dropSelf(RedPlanetBlocks.MAINFRAME_CASING.get());
        dropSelf(RedPlanetBlocks.MAINFRAME_GLASS.get());
        dropSelf(RedPlanetBlocks.MAINFRAME_POWER_PORT.get());
        dropSelf(RedPlanetBlocks.LAUNCH_PAD.get());
        // Keeps the name it was given.
        add(RedPlanetBlocks.LANDING_BEACON.get(), this::createNameableBlockEntityTable);
        // The terminal keeps every route's progress.
        add(RedPlanetBlocks.MAINFRAME_TERMINAL.get(), dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.COURSE_PROGRESS.get()))))));
        // Hydrogen and methane tanks keep their gas and their face settings.
        for (net.minecraft.world.level.block.Block tank : java.util.List.of(RedPlanetBlocks.HYDROGEN_TANK.get(), RedPlanetBlocks.METHANE_TANK.get(),
                RedPlanetBlocks.METHANE_PROPELLANT_TANK.get(), RedPlanetBlocks.OXYGEN_PROPELLANT_TANK.get())) {
            add(tank, dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                    LootPool.lootPool()
                            .setRolls(ConstantValue.exactly(1.0F))
                            .add(LootItem.lootTableItem(dropped)
                                    .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                            .include(RedPlanetDataComponents.STORED_AIR.get())
                                            .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
        }
        // A storage tank keeps its air as well as its power.
        add(RedPlanetBlocks.STORAGE_TANK.get(), dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        // Only the lower half drops: it is the tank.
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(dropped)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(com.redplanet.habitat.StorageTankBlock.HALF,
                                                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.STORED_AIR.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
        dropSelf(RedPlanetBlocks.BROKEN_RTG.get());
        keepsSides(RedPlanetBlocks.RESISTOR.get());
        dropSelf(RedPlanetBlocks.SEALED_ACCESS_PANEL.get());
        // A filled panel gives back the panel and what was in it; copper cable if the cable was copper.
        add(RedPlanetBlocks.SEALED_CABLE.get(), LootTable.lootTable()
                .withPool(applyExplosionCondition(RedPlanetBlocks.SEALED_CABLE.get(), LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(RedPlanetBlocks.SEALED_ACCESS_PANEL.get()))))
                .withPool(applyExplosionCondition(RedPlanetBlocks.SEALED_CABLE.get(), LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(RedPlanetBlocks.COPPER_CABLE.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                        .hasBlockStateProperties(RedPlanetBlocks.SEALED_CABLE.get())
                                        .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder
                                                .properties().hasProperty(com.redplanet.power.SealedCableBlock.COPPER, true)))
                                .otherwise(LootItem.lootTableItem(RedPlanetBlocks.CABLE.get()))))));
        // The wall glow stick drops like the standing one (dropsLike), so it shares this table.
        dropSelf(RedPlanetBlocks.GLOW_STICK.get());
        // A battery keeps its charge and its wear: breaking one must not be a free repair.
        add(RedPlanetBlocks.BATTERY.get(), block -> LootTable.lootTable().withPool(applyExplosionCondition(block,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(block)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.BATTERY_HEALTH.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
        // A bed is two blocks and one item: only the head half drops, or you would get two back.
        add(RedPlanetBlocks.CRYO_BUNK.get(),
                block -> createSinglePropConditionTable(block, BedBlock.PART, BedPart.HEAD));
        dropSelf(RedPlanetBlocks.RUST_COBBLESTONE.get());
        // Like stone: breaks to cobble, and Silk Touch keeps it whole.
        add(RedPlanetBlocks.RUST_STONE.get(),
                block -> createSingleItemTableWithSilkTouch(block, RedPlanetBlocks.RUST_COBBLESTONE.get()));
        dropSelf(RedPlanetBlocks.IMPACT_SLAG.get());
        // The crashed ship. Breaking the vent leaves nothing; the debris and the salvage panel are the
        // scrap sources; the jammed door drops like any ship door.
        dropSelf(RedPlanetBlocks.DEAD_CONSOLE.get());
        dropSelf(RedPlanetBlocks.FLICKERING_CONSOLE.get());
        dropSelf(RedPlanetBlocks.CABLE_BUNDLE.get());
        dropSelf(RedPlanetBlocks.EMERGENCY_LIGHT.get());
        dropSelf(RedPlanetBlocks.WRECKED_SEAT.get());
        dropSelf(RedPlanetBlocks.SPARKING_WIRE.get());
        dropSelf(RedPlanetBlocks.EMERGENCY_OXYGEN_TANK.get());
        dropSelf(RedPlanetBlocks.BLACK_BOX_RECORDER.get());
        add(RedPlanetBlocks.OXYGEN_LEAK_VENT.get(), LootTable.lootTable());
        add(RedPlanetBlocks.SHIP_DEBRIS.get(), LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .add(LootItem.lootTableItem(RedPlanetItems.SCRAP_METAL.get())
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1.0F, 3.0F))))));
        add(RedPlanetBlocks.SALVAGE_PANEL.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(RedPlanetItems.SCRAP_METAL.get())
                                .apply(SetItemCountFunction.setCount(UniformGenerator.between(1.0F, 3.0F)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.25F))
                        .add(LootItem.lootTableItem(RedPlanetItems.CIRCUIT_SCRAP.get()))));
        add(RedPlanetBlocks.DAMAGED_AIRLOCK_DOOR.get(), createDoorTable(RedPlanetBlocks.DAMAGED_AIRLOCK_DOOR.get()));

        // A double slab has to drop two, which the plain self-drop table does not know to do.
        add(RedPlanetBlocks.HULL_PLATING_SLAB.get(), this::createSlabItemTable);
        add(RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB.get(), this::createSlabItemTable);

        // Building pack: everything drops itself, rust stone shapes included (they are dressed
        // stone, not living rock, so they do not break to cobble).
        for (var block : java.util.List.of(
                RedPlanetBlocks.RUST_STONE_STAIRS, RedPlanetBlocks.RUST_STONE_WALL,
                RedPlanetBlocks.RUST_COBBLESTONE_STAIRS, RedPlanetBlocks.RUST_COBBLESTONE_WALL,
                RedPlanetBlocks.RUST_STONE_BRICKS, RedPlanetBlocks.RUST_STONE_BRICK_STAIRS, RedPlanetBlocks.RUST_STONE_BRICK_WALL,
                RedPlanetBlocks.RUST_STONE_TILES, RedPlanetBlocks.RUST_STONE_TILE_STAIRS, RedPlanetBlocks.RUST_STONE_TILE_WALL,
                RedPlanetBlocks.RUST_STONE_PILLAR, RedPlanetBlocks.CHISELED_RUST_STONE,
                RedPlanetBlocks.SINTERED_REGOLITH_BRICKS, RedPlanetBlocks.SINTERED_REGOLITH_BRICK_STAIRS,
                RedPlanetBlocks.SINTERED_REGOLITH_BRICK_WALL,
                RedPlanetBlocks.RIBBED_HULL_PLATING, RedPlanetBlocks.RIBBED_HULL_PLATING_STAIRS, RedPlanetBlocks.RIBBED_HULL_PLATING_WALL,
                RedPlanetBlocks.RIVETED_HULL_PLATING, RedPlanetBlocks.RIVETED_HULL_PLATING_STAIRS,
                RedPlanetBlocks.RIVETED_HULL_PLATING_WALL,
                RedPlanetBlocks.HABITAT_WALL_PANEL, RedPlanetBlocks.HABITAT_WALL_PANEL_SEAM, RedPlanetBlocks.HABITAT_WALL_PANEL_TRIM)) {
            dropSelf(block.get());
        }
        for (var slab : java.util.List.of(
                RedPlanetBlocks.RUST_STONE_SLAB, RedPlanetBlocks.RUST_COBBLESTONE_SLAB, RedPlanetBlocks.RUST_STONE_BRICK_SLAB,
                RedPlanetBlocks.RUST_STONE_TILE_SLAB, RedPlanetBlocks.SINTERED_REGOLITH_BRICK_SLAB,
                RedPlanetBlocks.RIBBED_HULL_PLATING_SLAB, RedPlanetBlocks.RIVETED_HULL_PLATING_SLAB)) {
            add(slab.get(), this::createSlabItemTable);
        }

        // Already cracked; breaking it finishes the job. Silk Touch recovers the pane intact.
        dropWhenSilkTouch(RedPlanetBlocks.CRACKED_VIEWPORT.get());
    }

    /**
     * Drops itself with its stored power and its face settings on the item (see
     * {@code PoweredBlockEntity}).
     */
    /** A sealed block made by filling an access panel: drops the panel and the conduit it holds. */
    private void filledPanel(Block block, net.minecraft.world.item.Item conduit) {
        add(block, LootTable.lootTable()
                .withPool(applyExplosionCondition(block, LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(RedPlanetBlocks.SEALED_ACCESS_PANEL.get()))))
                .withPool(applyExplosionCondition(block, LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(conduit)))));
    }

    private void keepsPower(Block block) {
        add(block, dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
    }

    /** A two-block machine: only its head drops it, with its charge and face settings. */
    private void headKeepsPower(Block block) {
        add(block, dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
                                .hasBlockStateProperties(dropped)
                                .setProperties(net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(com.redplanet.machine.tier2.LongMachineBlock.PART,
                                                com.redplanet.machine.tier2.LongMachineBlock.Part.HEAD)))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.STORED_ENERGY.get())
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
    }

    /** Drops itself with its face settings on the item. */
    private void keepsSides(Block block) {
        add(block, dropped -> LootTable.lootTable().withPool(applyExplosionCondition(dropped,
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(dropped)
                                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(RedPlanetDataComponents.MACHINE_SIDES.get()))))));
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
