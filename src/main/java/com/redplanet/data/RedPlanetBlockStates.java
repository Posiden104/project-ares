package com.redplanet.data;

import com.redplanet.RedPlanet;
import com.redplanet.block.CryoBunkBlock;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.Tuning;
import com.redplanet.block.GlowStickBlock;
import com.redplanet.habitat.VentBlock;
import com.redplanet.machine.ChargeControllerBlock;
import com.redplanet.machine.ResistorBlock;
import com.redplanet.machine.LampBlock;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.battery.BatteryBlock;
import com.redplanet.power.CableBlock;
import com.redplanet.machine.fabricator.FabricatorBlock;
import com.redplanet.machine.recycler.RecyclerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Block states, block models and item models.
 *
 * <p>Generated rather than hand-written: the two hull sets alone are stairs, slabs and walls, which
 * is about forty JSON files between them, and every one is a place to typo a texture path.
 */
public class RedPlanetBlockStates extends BlockStateProvider {

    public RedPlanetBlockStates(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, RedPlanet.MOD_ID, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        hullSet(
                RedPlanetBlocks.HULL_PLATING,
                RedPlanetBlocks.HULL_PLATING_STAIRS,
                RedPlanetBlocks.HULL_PLATING_SLAB,
                RedPlanetBlocks.HULL_PLATING_WALL,
                "hull_plating");

        hullSet(
                RedPlanetBlocks.SCORCHED_HULL_PLATING,
                RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS,
                RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB,
                RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL,
                "scorched_hull_plating");

        // Building pack. Rust stone's and rust cobblestone's shapes come after their cubes, further
        // down: a slab's double model is the cube, which must already exist.
        hullSet(RedPlanetBlocks.RUST_STONE_BRICKS, RedPlanetBlocks.RUST_STONE_BRICK_STAIRS,
                RedPlanetBlocks.RUST_STONE_BRICK_SLAB, RedPlanetBlocks.RUST_STONE_BRICK_WALL, "rust_stone_bricks");
        hullSet(RedPlanetBlocks.RUST_STONE_TILES, RedPlanetBlocks.RUST_STONE_TILE_STAIRS,
                RedPlanetBlocks.RUST_STONE_TILE_SLAB, RedPlanetBlocks.RUST_STONE_TILE_WALL, "rust_stone_tiles");
        axisBlock(RedPlanetBlocks.RUST_STONE_PILLAR.get(), modBlock("rust_stone_pillar_side"), modBlock("rust_stone_pillar_top"));
        itemFromBlockModel(RedPlanetBlocks.RUST_STONE_PILLAR.get());
        solidCube(RedPlanetBlocks.CHISELED_RUST_STONE);
        hullSet(RedPlanetBlocks.SINTERED_REGOLITH_BRICKS, RedPlanetBlocks.SINTERED_REGOLITH_BRICK_STAIRS,
                RedPlanetBlocks.SINTERED_REGOLITH_BRICK_SLAB, RedPlanetBlocks.SINTERED_REGOLITH_BRICK_WALL,
                "sintered_regolith_bricks");
        hullSet(RedPlanetBlocks.RIBBED_HULL_PLATING, RedPlanetBlocks.RIBBED_HULL_PLATING_STAIRS,
                RedPlanetBlocks.RIBBED_HULL_PLATING_SLAB, RedPlanetBlocks.RIBBED_HULL_PLATING_WALL, "ribbed_hull_plating");
        hullSet(RedPlanetBlocks.RIVETED_HULL_PLATING, RedPlanetBlocks.RIVETED_HULL_PLATING_STAIRS,
                RedPlanetBlocks.RIVETED_HULL_PLATING_SLAB, RedPlanetBlocks.RIVETED_HULL_PLATING_WALL, "riveted_hull_plating");
        solidCube(RedPlanetBlocks.HABITAT_WALL_PANEL);
        solidCube(RedPlanetBlocks.HABITAT_WALL_PANEL_SEAM);
        trimPanel();

        solidCube(RedPlanetBlocks.REINFORCED_BULKHEAD);
        solidCube(RedPlanetBlocks.REGOLITH);
        solidCube(RedPlanetBlocks.HABITAT_SOIL);
        solidCube(RedPlanetBlocks.HEMATITE_ORE);
        solidCube(RedPlanetBlocks.ILMENITE_ORE);
        solidCube(RedPlanetBlocks.PERMAFROST);
        // Vanguard (R5).
        solidCube(RedPlanetBlocks.VANGUARD_REGOLITH);
        solidCube(RedPlanetBlocks.VANGUARD_ROCK);
        solidCube(RedPlanetBlocks.PENTLANDITE_ORE);
        solidCube(RedPlanetBlocks.URANINITE_ORE);
        solidCube(RedPlanetBlocks.VANGUARD_HEMATITE_ORE);
        solidCube(RedPlanetBlocks.HYDRATED_CLAY);
        solidCube(RedPlanetBlocks.DRY_ICE);
        // Sentinel (R6).
        solidCube(RedPlanetBlocks.SENTINEL_DUST);
        solidCube(RedPlanetBlocks.SENTINEL_ROCK);
        solidCube(RedPlanetBlocks.WOLFRAMITE_ORE);
        simpleBlockWithItem(
                RedPlanetBlocks.URANIUM_RTG.get(),
                models().cubeBottomTop("uranium_rtg", modBlock("uranium_rtg_side"), modBlock("uranium_rtg_top"),
                        modBlock("uranium_rtg_top")));
        for (net.minecraft.world.item.Item item : new net.minecraft.world.item.Item[] {
                RedPlanetItems.RAW_NICKEL.get(), RedPlanetItems.NICKEL_INGOT.get(), RedPlanetItems.RAW_URANIUM.get(),
                RedPlanetItems.URANIUM_PELLET.get(), RedPlanetItems.NITINOL_INGOT.get(), RedPlanetItems.RTG_CASING.get(),
                RedPlanetItems.NITINOL_NOSE_CONE.get(), RedPlanetItems.NITINOL_FUEL_TANK.get(),
                RedPlanetItems.NITINOL_ROCKET_ENGINE.get(), RedPlanetItems.NITINOL_FINS.get(),
                RedPlanetItems.ADVANCED_FLIGHT_COMPUTER.get(), RedPlanetItems.TIER_2_ROCKET.get(),
                RedPlanetItems.RAW_TUNGSTEN.get(), RedPlanetItems.TUNGSTEN_INGOT.get(),
                RedPlanetItems.TRIAD_ALLOY_INGOT.get(), RedPlanetItems.TRIAD_NOSE_CONE.get(),
                RedPlanetItems.TRIAD_FUEL_TANK.get(), RedPlanetItems.TRIAD_FINS.get(), RedPlanetItems.HEAT_SHIELD.get(),
                RedPlanetItems.NUCLEAR_METHANE_ENGINE.get(), RedPlanetItems.INTERPLANETARY_FLIGHT_COMPUTER.get(),
                RedPlanetItems.TIER_3_ROCKET.get()}) {
            itemModels().basicItem(item);
        }
        itemModels().basicItem(RedPlanetItems.RAW_TITANIUM.get());
        itemModels().basicItem(RedPlanetItems.TITANIUM_INGOT.get());
        lcdItem(RedPlanetItems.OXYGEN_TANK.get());
        lcdItem(RedPlanetItems.HANDHELD_AIR_MONITOR.get());
        itemModels().basicItem(RedPlanetItems.SUIT_REPAIR_KIT.get());
        itemModels().basicItem(RedPlanetItems.CO2_FILTER.get());
        suitPiece(RedPlanetItems.SPACE_SUIT_HELMET.get());
        suitPiece(RedPlanetItems.SPACE_SUIT_CHESTPLATE.get());
        suitPiece(RedPlanetItems.SPACE_SUIT_LEGGINGS.get());
        suitPiece(RedPlanetItems.SPACE_SUIT_BOOTS.get());
        solidCube(RedPlanetBlocks.RUST_STONE);
        solidCube(RedPlanetBlocks.RUST_COBBLESTONE);
        shapes(RedPlanetBlocks.RUST_STONE_STAIRS, RedPlanetBlocks.RUST_STONE_SLAB, RedPlanetBlocks.RUST_STONE_WALL, "rust_stone");
        shapes(RedPlanetBlocks.RUST_COBBLESTONE_STAIRS, RedPlanetBlocks.RUST_COBBLESTONE_SLAB,
                RedPlanetBlocks.RUST_COBBLESTONE_WALL, "rust_cobblestone");
        solidCube(RedPlanetBlocks.SCORCHED_REGOLITH);
        solidCube(RedPlanetBlocks.IMPACT_SLAG);

        // Both of these are see-through, which is the whole point of them, so they need a render
        // type that is not the default solid one or the holes render black.
        //
        // The tear additionally gets inward-facing geometry: looking through a hole in a plain cube
        // shows nothing at all, because every face of a cube points outwards and the back of a
        // quad is culled.
        simpleBlockWithItem(
                RedPlanetBlocks.TORN_HULL_PLATING.get(),
                hollowCube(RedPlanetBlocks.TORN_HULL_PLATING.get(), "cutout"));
        seeThroughCube(RedPlanetBlocks.CRACKED_VIEWPORT, "translucent");

        hullFrame();
        cryoBunk();

        // The locker's door carries a small light for what it does for a machine beside it.
        ModelFile lockerOff = models().orientable("supply_locker",
                modBlock("supply_locker_side"), modBlock("supply_locker_front"), modBlock("supply_locker_top"));
        ModelFile lockerInput = models().orientable("supply_locker_input",
                modBlock("supply_locker_side"), modBlock("supply_locker_front_input"), modBlock("supply_locker_top"));
        ModelFile lockerOutput = models().orientable("supply_locker_output",
                modBlock("supply_locker_side"), modBlock("supply_locker_front_output"), modBlock("supply_locker_top"));
        horizontalBlock(RedPlanetBlocks.SUPPLY_LOCKER.get(), state -> switch (state.getValue(
                com.redplanet.block.SupplyLockerBlock.LINK)) {
            case INPUT -> lockerInput;
            case OUTPUT -> lockerOutput;
            case OFF -> lockerOff;
        });
        itemFromBlockModel(RedPlanetBlocks.SUPPLY_LOCKER.get());

        simpleBlockWithItem(
                RedPlanetBlocks.RTG.get(),
                models().cubeBottomTop("rtg", modBlock("rtg_side"), modBlock("rtg_top"), modBlock("rtg_top")));

        // Two front faces: dark when idle, lit while running, chosen by the ACTIVE state.
        ModelFile generatorOff = models().orientable(
                "oxygen_generator",
                modBlock("oxygen_generator_side"),
                modBlock("oxygen_generator_front"),
                modBlock("oxygen_generator_top"));
        ModelFile generatorOn = models().orientable(
                "oxygen_generator_on",
                modBlock("oxygen_generator_side"),
                modBlock("oxygen_generator_front_on"),
                modBlock("oxygen_generator_top"));
        ModelFile generatorLeaking = models().orientable(
                "oxygen_generator_leaking",
                modBlock("oxygen_generator_side"),
                modBlock("oxygen_generator_front_leaking"),
                modBlock("oxygen_generator_top"));
        ModelFile generatorUnpowered = models().orientable(
                "oxygen_generator_unpowered",
                modBlock("oxygen_generator_side"),
                modBlock("oxygen_generator_front_unpowered"),
                modBlock("oxygen_generator_top"));
        // Switched off: dark. Switched on but not running: it has no power, so red. Running: blue,
        // or yellow when there is no sealed room for the air to go into.
        horizontalBlock(
                RedPlanetBlocks.OXYGEN_GENERATOR.get(),
                state -> !state.getValue(OxygenGeneratorBlock.ENABLED) ? generatorOff
                        : !state.getValue(OxygenGeneratorBlock.ACTIVE) ? generatorUnpowered
                        : state.getValue(OxygenGeneratorBlock.LEAKING) ? generatorLeaking : generatorOn);
        itemFromBlockModel(RedPlanetBlocks.OXYGEN_GENERATOR.get());

        // The bottle filler: the generator's casing, with its rack of six tanks on the front.
        ModelFile bottleFiller = models().orientable(
                "bottle_filler",
                modBlock("oxygen_generator_side"),
                modBlock("bottle_filler_front"),
                modBlock("oxygen_generator_top"));
        horizontalBlock(RedPlanetBlocks.BOTTLE_FILLER.get(), state -> bottleFiller);
        itemFromBlockModel(RedPlanetBlocks.BOTTLE_FILLER.get());

        // Red with an empty bay, dim green with a filter and nothing to scrub, bright green scrubbing.
        ModelFile scrubberEmpty = models().orientable("co2_scrubber_empty", modBlock("co2_scrubber_side"),
                modBlock("co2_scrubber_front_empty"), modBlock("co2_scrubber_top"));
        ModelFile scrubberIdle = models().orientable("co2_scrubber", modBlock("co2_scrubber_side"),
                modBlock("co2_scrubber_front"), modBlock("co2_scrubber_top"));
        ModelFile scrubberOn = models().orientable("co2_scrubber_on", modBlock("co2_scrubber_side"),
                modBlock("co2_scrubber_front_on"), modBlock("co2_scrubber_top"));
        horizontalBlock(RedPlanetBlocks.CO2_SCRUBBER.get(),
                state -> !state.getValue(com.redplanet.habitat.Co2ScrubberBlock.FILTER) ? scrubberEmpty
                        : state.getValue(com.redplanet.habitat.Co2ScrubberBlock.WORKING) ? scrubberOn : scrubberIdle);
        itemFromBlockModel(RedPlanetBlocks.CO2_SCRUBBER.get());

        duct();
        simpleBlockWithItem(RedPlanetBlocks.SEALED_DUCT.get(), models().cubeAll("sealed_duct", modBlock("sealed_duct")));
        solidCube(RedPlanetBlocks.SEALED_ACCESS_PANEL);

        // Water: a thinner pipe, its sealed block, and the three water machines (lit when working).
        pipe("fluid_pipe", RedPlanetBlocks.FLUID_PIPE.get(), 5);
        simpleBlockWithItem(RedPlanetBlocks.SEALED_FLUID_PIPE.get(),
                models().cubeAll("sealed_fluid_pipe", modBlock("sealed_fluid_pipe")));
        for (var machine : java.util.List.of(RedPlanetBlocks.ICE_MELTER, RedPlanetBlocks.ELECTROLYZER, RedPlanetBlocks.ALGAE_BIOREACTOR,
                RedPlanetBlocks.SABATIER_REACTOR)) {
            String name = machine.getId().getPath();
            ModelFile idle = models().orientable(name, modBlock(name + "_side"), modBlock(name + "_front"), modBlock(name + "_top"));
            ModelFile on = models().orientable(name + "_on", modBlock(name + "_side"), modBlock(name + "_front_on"), modBlock(name + "_top"));
            horizontalBlock(machine.get(), state -> state.getValue(com.redplanet.machine.water.WaterMachineBlock.WORKING) ? on : idle);
            itemFromBlockModel(machine.get());
        }

        // A grille facing out, its light dark when idle, cyan while air flows, red when it faces no
        // closed room.
        java.util.Map<com.redplanet.habitat.SupplyVentBlock.Status, ModelFile> supply = new java.util.EnumMap<>(
                com.redplanet.habitat.SupplyVentBlock.Status.class);
        for (com.redplanet.habitat.SupplyVentBlock.Status status : com.redplanet.habitat.SupplyVentBlock.Status.values()) {
            String suffix = status == com.redplanet.habitat.SupplyVentBlock.Status.IDLE ? "" : "_" + status.getSerializedName();
            // Grille on top: directionalBlock turns a model's top to face the block's way.
            supply.put(status, models().cubeBottomTop("supply_vent" + suffix, modBlock("supply_vent_side"),
                    modBlock("supply_vent_side"), modBlock("supply_vent_front" + suffix)));
        }
        directionalBlock(RedPlanetBlocks.SUPPLY_VENT.get(),
                state -> supply.get(state.getValue(com.redplanet.habitat.SupplyVentBlock.STATUS)));
        itemFromBlockModel(RedPlanetBlocks.SUPPLY_VENT.get());

        // A gauge on the front showing how full it is, in quarters, and a light on top: dark holding,
        // cyan letting air out, amber pumping.
        java.util.Map<String, ModelFile> tank = new java.util.HashMap<>();
        for (com.redplanet.habitat.StorageTankBlock.Action action : com.redplanet.habitat.StorageTankBlock.Action.values()) {
            String light = action == com.redplanet.habitat.StorageTankBlock.Action.IDLE ? "" : "_" + action.getSerializedName();
            for (int fill = 0; fill <= 4; fill++) {
                String name = "storage_tank_" + fill + light;
                tank.put(fill + light, models().orientable(name, modBlock("storage_tank_side"),
                        modBlock("storage_tank_front_" + fill), modBlock("storage_tank_top" + light)));
            }
        }
        // The upper half: plain shell all round, the light on its top.
        for (com.redplanet.habitat.StorageTankBlock.Action action : com.redplanet.habitat.StorageTankBlock.Action.values()) {
            String light = action == com.redplanet.habitat.StorageTankBlock.Action.IDLE ? "" : "_" + action.getSerializedName();
            tank.put("upper" + light, models().orientableWithBottom("storage_tank_upper" + light,
                    modBlock("storage_tank_upper_side"), modBlock("storage_tank_upper_side"),
                    modBlock("storage_tank_upper_side"), modBlock("storage_tank_top" + light)));
        }
        horizontalBlock(RedPlanetBlocks.STORAGE_TANK.get(), state -> {
            com.redplanet.habitat.StorageTankBlock.Action action = state.getValue(com.redplanet.habitat.StorageTankBlock.ACTION);
            String light = action == com.redplanet.habitat.StorageTankBlock.Action.IDLE ? "" : "_" + action.getSerializedName();
            if (com.redplanet.habitat.StorageTankBlock.isUpper(state)) {
                return tank.get("upper" + light);
            }
            return tank.get(state.getValue(com.redplanet.habitat.StorageTankBlock.FILL) + light);
        });
        simpleBlockItem(RedPlanetBlocks.STORAGE_TANK.get(), tank.get("0"));

        ModelFile fabricatorOff = models().orientable(
                "fabricator",
                modBlock("fabricator_side"),
                modBlock("fabricator_front"),
                modBlock("fabricator_top"));
        ModelFile fabricatorOn = models().orientable(
                "fabricator_on",
                modBlock("fabricator_side"),
                modBlock("fabricator_front_on"),
                modBlock("fabricator_top"));
        horizontalBlock(
                RedPlanetBlocks.FABRICATOR.get(),
                state -> state.getValue(FabricatorBlock.ACTIVE) ? fabricatorOn : fabricatorOff);
        itemFromBlockModel(RedPlanetBlocks.FABRICATOR.get());

        ModelFile recyclerOff = models().orientable(
                "recycler",
                modBlock("recycler_side"),
                modBlock("recycler_front"),
                modBlock("recycler_top"));
        ModelFile recyclerOn = models().orientable(
                "recycler_on",
                modBlock("recycler_side"),
                modBlock("recycler_front_on"),
                modBlock("recycler_top"));
        horizontalBlock(
                RedPlanetBlocks.RECYCLER.get(),
                state -> state.getValue(RecyclerBlock.ACTIVE) ? recyclerOn : recyclerOff);
        itemFromBlockModel(RedPlanetBlocks.RECYCLER.get());
        // The motor drive (tools/gen_recycler_drive.py): its lamp lights while it drives the recycler.
        ModelFile motorOff = models().getExistingFile(modLoc("block/motor_drive"));
        ModelFile motorOn = models().getExistingFile(modLoc("block/motor_drive_on"));
        horizontalBlock(RedPlanetBlocks.MOTOR_DRIVE.get(),
                state -> state.getValue(com.redplanet.machine.recycler.MotorDriveBlock.RUNNING) ? motorOn : motorOff);
        itemModels().withExistingParent("motor_drive", modLoc("block/motor_drive"));

        // Tier 2: hand-built models (tools/gen_tier2.py), a head and a tail, facing north. Their item
        // models are hand-built too, showing both halves.
        longMachine(RedPlanetBlocks.ASSEMBLER.get(), "assembler");
        longMachine(RedPlanetBlocks.RECLAMATION_MILL.get(), "reclamation_mill");
        longMachine(RedPlanetBlocks.SUIT_WORKBENCH.get(), "suit_workbench");
        // The drill rig's derrick (tools/gen_tier2.py); its drive head and drill string are drawn by
        // DrillRigRenderer. Its item model is hand-built too.
        ModelFile hangar = models().orientable("hangar_controller",
                modBlock("hull_plating"), modBlock("hangar_controller_front"), modBlock("hull_plating"));
        horizontalBlock(RedPlanetBlocks.HANGAR_CONTROLLER.get(), state -> hangar);
        itemModels().withExistingParent("hangar_controller", modLoc("block/hangar_controller"));

        ModelFile drill = models().getExistingFile(modLoc("block/drill_rig"));
        horizontalBlock(RedPlanetBlocks.DRILL_RIG.get(), state -> drill);

        // A 4-pixel slab of cells on a casing. Generating or not looks the same; dust shows on the cells.
        solarPanel(RedPlanetBlocks.SOLAR_PANEL.get(), "solar_panel");
        advancedSolarPanel();

        cable();
        battery();

        ModelFile controllerOff = models().orientable("charge_controller",
                modBlock("charge_controller_side"), modBlock("charge_controller_front"), modBlock("charge_controller_top"));
        ModelFile controllerOn = models().orientable("charge_controller_on",
                modBlock("charge_controller_side"), modBlock("charge_controller_front_on"), modBlock("charge_controller_top"));
        horizontalBlock(RedPlanetBlocks.CHARGE_CONTROLLER.get(),
                state -> state.getValue(ChargeControllerBlock.ACTIVE) ? controllerOn : controllerOff);
        itemFromBlockModel(RedPlanetBlocks.CHARGE_CONTROLLER.get());

        ModelFile lampOff = models().cubeAll("lamp", modBlock("lamp"));
        ModelFile lampOn = models().cubeAll("lamp_on", modBlock("lamp_on"));
        getVariantBuilder(RedPlanetBlocks.LAMP.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(LampBlock.LIT) ? lampOn : lampOff).build());
        itemFromBlockModel(RedPlanetBlocks.LAMP.get());

        // Rover charging pad: a 3-pixel plate. Its contact strips light up while it charges a rover.
        ModelFile padOff = chargingPad("charging_pad", "charging_pad_top");
        ModelFile padOn = chargingPad("charging_pad_on", "charging_pad_top_on");
        // The 2x2 pad: each block is the north-west quarter's model, turned to its corner. The whole-pad
        // look stays as the item's model.
        ModelFile cornerOff = chargingPadCorner("charging_pad_corner", "charging_pad_corner_top");
        ModelFile cornerOn = chargingPadCorner("charging_pad_corner_on", "charging_pad_corner_top_on");
        getVariantBuilder(RedPlanetBlocks.CHARGING_PAD.get()).forAllStates(state -> {
            int turn = switch (state.getValue(com.redplanet.rover.ChargingPadBlock.CORNER)) {
                case NORTH_WEST -> 0;
                case NORTH_EAST -> 90;
                case SOUTH_EAST -> 180;
                case SOUTH_WEST -> 270;
            };
            return ConfiguredModel.builder()
                    .modelFile(state.getValue(com.redplanet.rover.ChargingPadBlock.ACTIVE) ? cornerOn : cornerOff)
                    .rotationY(turn).build();
        });
        // Held, the flat plate sat low at the bottom of the view (issues.md): raised and tipped toward
        // the player in hand.
        itemModels().withExistingParent("charging_pad", modLoc("block/charging_pad"))
                .transforms()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                        .rotation(25, 45, 0).translation(0, 6, 0).scale(0.5F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                        .rotation(25, 225, 0).translation(0, 6, 0).scale(0.5F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                        .rotation(75, 45, 0).translation(0, 2.5F, 3).scale(0.4F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                        .rotation(75, 225, 0).translation(0, 2.5F, 3).scale(0.4F).end()
                .end();
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ROVER.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.PRESSURISED_ROVER.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ROVER_CABIN.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ALLOY_ROVER_CHASSIS.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ROVER_SOLAR_ROOF.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ROVER_FUEL_CELL.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.TRAILER.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.WRECKED_ROVER.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.WRECKED_PRESSURISED_ROVER.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.RAW_BAUXITE.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ALUMINIUM_INGOT.get());
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.ALLOY_INGOT.get());
        solidCube(RedPlanetBlocks.BAUXITE_ORE);
        solidCube(RedPlanetBlocks.ALLOY_PLATING);
        // The hangar door: one model, shut. Open, the block draws nothing (HangarDoorBlock#getRenderShape).
        simpleBlockWithItem(RedPlanetBlocks.HANGAR_DOOR.get(), models().cubeColumn("hangar_door",
                modLoc("block/hangar_door"), modLoc("block/hangar_door_end")));
        itemModels().basicItem(com.redplanet.item.RedPlanetItems.HANGAR_REMOTE.get());
        displayPanel();
        // The hangar remote panel: a small plate on the wall, like the airlock panel.
        BlockModelBuilder remotePanel = models().withExistingParent("hangar_remote_panel", mcLoc("block/block"))
                .texture("particle", modBlock("air_monitor_side"))
                .texture("front", modBlock("hangar_remote_panel"))
                .texture("side", modBlock("air_monitor_side"));
        remotePanel.element().from(4, 4, 15).to(12, 12, 16)
                .face(Direction.NORTH).texture("#front").uvs(4, 4, 12, 12).end()
                .face(Direction.SOUTH).texture("#side").cullface(Direction.SOUTH).end()
                .face(Direction.EAST).texture("#side").end()
                .face(Direction.WEST).texture("#side").end()
                .face(Direction.UP).texture("#side").end()
                .face(Direction.DOWN).texture("#side").end()
                .end();
        horizontalBlock(RedPlanetBlocks.HANGAR_REMOTE_PANEL.get(), remotePanel);
        itemModels().withExistingParent("hangar_remote_panel", modLoc("block/hangar_remote_panel"));

        // Prefab kit: a banded crate, its stencilled face toward the player who placed it.
        ModelFile kit = models().withExistingParent("prefab_kit", mcLoc("block/block"))
                .texture("particle", modBlock("prefab_kit_side"))
                .texture("top", modBlock("prefab_kit_top"))
                .texture("side", modBlock("prefab_kit_side"))
                .texture("front", modBlock("prefab_kit_front"))
                .texture("bottom", modBlock("prefab_kit_bottom"))
                .element().from(1, 0, 1).to(15, 12, 15)
                .face(Direction.UP).texture("#top").uvs(1, 1, 15, 15).end()
                .face(Direction.DOWN).texture("#bottom").uvs(1, 1, 15, 15).cullface(Direction.DOWN).end()
                .face(Direction.NORTH).texture("#side").uvs(1, 4, 15, 16).end()
                .face(Direction.SOUTH).texture("#front").uvs(1, 4, 15, 16).end()
                .face(Direction.EAST).texture("#side").uvs(1, 4, 15, 16).end()
                .face(Direction.WEST).texture("#side").uvs(1, 4, 15, 16).end()
                .end();
        horizontalBlock(RedPlanetBlocks.PREFAB_KIT.get(), state -> kit, 180);
        itemFromBlockModel(RedPlanetBlocks.PREFAB_KIT.get());

        // Ship door (the bulkhead door): a solid steel pressure door; the item shows the whole door.
        doorBlockWithRenderType(RedPlanetBlocks.SHIP_DOOR.get(), modBlock("ship_door_bottom"), modBlock("bulkhead_door_top"),
                "cutout");
        // The pressure door: the ship door with a pressure dial above and a hazard band below.
        doorBlockWithRenderType(RedPlanetBlocks.PRESSURE_DOOR.get(), modBlock("pressure_door_bottom"),
                modBlock("pressure_door_top"), "cutout");
        itemModels().singleTexture("pressure_door", mcLoc("item/generated"), "layer0", modLoc("item/pressure_door"));
        // The bulkhead viewport: the same door with a window you can see through, so translucent.
        doorBlockWithRenderType(RedPlanetBlocks.BULKHEAD_VIEWPORT.get(), modBlock("ship_door_bottom"),
                modBlock("bulkhead_viewport_top"), "translucent");
        itemModels().singleTexture("bulkhead_viewport", mcLoc("item/generated"), "layer0", modLoc("item/bulkhead_viewport"));
        pneumaticDoor(RedPlanetBlocks.PNEUMATIC_DOOR.get(), "pneumatic_door_top", "cutout");
        pneumaticDoor(RedPlanetBlocks.PNEUMATIC_VIEWPORT.get(), "pneumatic_viewport_top", "translucent");
        airlockController();
        palmReader();
        signalWire();
        solarScaffold();
        solarTracker();
        signalBeacon();
        solidCube(RedPlanetBlocks.COPPER_ORE);
        solidCube(RedPlanetBlocks.SILICA_DEPOSIT);
        solidCube(RedPlanetBlocks.MACHINE_BLOCK);
        itemModels().basicItem(RedPlanetItems.SILICA.get());
        itemModels().basicItem(RedPlanetItems.SILICON_WAFER.get());
        itemModels().basicItem(RedPlanetItems.COPPER_WIRE.get());
        itemModels().basicItem(RedPlanetItems.CIRCUIT_BOARD.get());
        itemModels().basicItem(RedPlanetItems.MOTOR.get());
        itemModels().basicItem(RedPlanetItems.MICROPROCESSOR.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_HELMET_LIGHTS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_AIR_ANALYZER.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_TWIN_TANKS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_REBREATHER.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_SERVO_JOINTS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_GRAVITY_BOOTS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_SHOCK_ABSORBERS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_ARMOR_PLATING.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_GRIT_SEALS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_ABLATIVE_PLATING.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_LATTICE_PLATING.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_JUMP_JET.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_HUD_COMPASS.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_MAGNETIC_PICKUP.get());
        itemModels().basicItem(RedPlanetItems.UPGRADE_AUTO_FEEDER.get());
        itemModels().basicItem(RedPlanetItems.ORE_SCANNER.get());
        // The weather station: its screen shows the alert, dark without power.
        java.util.Map<com.redplanet.machine.WeatherStationBlock.Alert, ModelFile> stationModels = new java.util.EnumMap<>(
                com.redplanet.machine.WeatherStationBlock.Alert.class);
        for (var alert : com.redplanet.machine.WeatherStationBlock.Alert.values()) {
            String suffix = alert == com.redplanet.machine.WeatherStationBlock.Alert.OFF ? "" : "_" + alert.getSerializedName();
            stationModels.put(alert, models().orientable("weather_station" + suffix, modBlock("weather_station_side"),
                    modBlock("weather_station_front" + suffix), modBlock("weather_station_top")));
        }
        horizontalBlock(RedPlanetBlocks.WEATHER_STATION.get(),
                state -> stationModels.get(state.getValue(com.redplanet.machine.WeatherStationBlock.ALERT)));
        itemFromBlockModel(RedPlanetBlocks.WEATHER_STATION.get());
        // The panel sweeper: a brush arm on top, its motor light on while it has power.
        ModelFile sweeperIdle = models().cubeBottomTop("panel_sweeper", modBlock("panel_sweeper_side"),
                modBlock("machine_block"), modBlock("panel_sweeper_top"));
        ModelFile sweeperOn = models().cubeBottomTop("panel_sweeper_on", modBlock("panel_sweeper_side_on"),
                modBlock("machine_block"), modBlock("panel_sweeper_top"));
        getVariantBuilder(RedPlanetBlocks.PANEL_SWEEPER.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.redplanet.machine.PanelSweeperBlock.POWERED) ? sweeperOn : sweeperIdle).build());
        itemFromBlockModel(RedPlanetBlocks.PANEL_SWEEPER.get());
        itemModels().basicItem(RedPlanetItems.TECH_FABRIC.get());
        solidCube(RedPlanetBlocks.DENSE_ROCK);
        solidCube(RedPlanetBlocks.DENSE_STONE);
        solidCube(RedPlanetBlocks.STAINED_RUST_STONE);
        crashShipBlocks();
        // Trapped gas is an air block, never drawn: an empty model keeps the loader quiet.
        simpleBlock(RedPlanetBlocks.TRAPPED_GAS.get(), models().getBuilder("trapped_gas")
                .texture("particle", modBlock("rust_stone")));
        // The methane generator: a burner window on the front, lit while it burns.
        ModelFile methaneIdle = models().orientable("methane_generator", modBlock("methane_generator_side"),
                modBlock("methane_generator_front"), modBlock("methane_generator_top"));
        ModelFile methaneOn = models().orientable("methane_generator_on", modBlock("methane_generator_side"),
                modBlock("methane_generator_front_on"), modBlock("methane_generator_top"));
        horizontalBlock(RedPlanetBlocks.METHANE_GENERATOR.get(),
                state -> state.getValue(com.redplanet.machine.MethaneGeneratorBlock.LIT) ? methaneOn : methaneIdle);
        itemFromBlockModel(RedPlanetBlocks.METHANE_GENERATOR.get());
        for (var gasTank : java.util.List.of(RedPlanetBlocks.HYDROGEN_TANK, RedPlanetBlocks.METHANE_TANK)) {
            String name = gasTank.getId().getPath();
            simpleBlockWithItem(gasTank.get(), models().cubeColumn(name, modBlock(name + "_side"), modBlock("gas_tank_top")));
        }
        // The propellant tanks: banded shells with their own insulated caps.
        for (var propellant : java.util.List.of(RedPlanetBlocks.METHANE_PROPELLANT_TANK, RedPlanetBlocks.OXYGEN_PROPELLANT_TANK)) {
            String name = propellant.getId().getPath();
            simpleBlockWithItem(propellant.get(), models().cubeColumn(name, modBlock(name + "_side"), modBlock("propellant_tank_top")));
        }
        ModelFile loaderIdle = models().orientable("fuel_loader", modBlock("fuel_loader_side"),
                modBlock("fuel_loader_front"), modBlock("fuel_loader_top"));
        ModelFile loaderOn = models().orientable("fuel_loader_on", modBlock("fuel_loader_side"),
                modBlock("fuel_loader_front_on"), modBlock("fuel_loader_top"));
        horizontalBlock(RedPlanetBlocks.FUEL_LOADER.get(),
                state -> state.getValue(com.redplanet.rocket.FuelLoaderBlock.LOADING) ? loaderOn : loaderIdle);
        itemFromBlockModel(RedPlanetBlocks.FUEL_LOADER.get());
        simpleBlockWithItem(RedPlanetBlocks.PROPELLANT_TEST_STAND.get(), models().cubeColumn("propellant_test_stand",
                modBlock("propellant_test_stand_side"), modBlock("propellant_tank_top")));

        // The Astrogation Mainframe (R3).
        simpleBlockWithItem(RedPlanetBlocks.MAINFRAME_CASING.get(), models().cubeAll("mainframe_casing", modBlock("mainframe_casing")));
        seeThroughCube(RedPlanetBlocks.MAINFRAME_GLASS, "translucent");
        ModelFile terminalOff = models().orientable("mainframe_terminal", modBlock("mainframe_casing"),
                modBlock("mainframe_terminal_front"), modBlock("mainframe_casing"));
        ModelFile terminalIdle = models().orientable("mainframe_terminal_formed", modBlock("mainframe_casing"),
                modBlock("mainframe_terminal_front_formed"), modBlock("mainframe_casing"));
        ModelFile terminalOn = models().orientable("mainframe_terminal_on", modBlock("mainframe_casing"),
                modBlock("mainframe_terminal_front_on"), modBlock("mainframe_casing"));
        horizontalBlock(RedPlanetBlocks.MAINFRAME_TERMINAL.get(), state -> !state.getValue(
                com.redplanet.mainframe.MainframeTerminalBlock.FORMED) ? terminalOff
                : state.getValue(com.redplanet.mainframe.MainframeTerminalBlock.WORKING) ? terminalOn : terminalIdle);
        itemFromBlockModel(RedPlanetBlocks.MAINFRAME_TERMINAL.get());
        ModelFile portOff = models().cubeAll("mainframe_power_port", modBlock("mainframe_power_port"));
        ModelFile portOn = models().cubeAll("mainframe_power_port_on", modBlock("mainframe_power_port_on"));
        getVariantBuilder(RedPlanetBlocks.MAINFRAME_POWER_PORT.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.redplanet.mainframe.MainframePortBlock.FORMED) ? portOn : portOff).build());
        itemFromBlockModel(RedPlanetBlocks.MAINFRAME_POWER_PORT.get());
        ModelFile pad = models().cubeBottomTop("launch_pad",
                modBlock("launch_pad_side"), modBlock("launch_pad_side"), modBlock("launch_pad_top"));
        ModelFile padCourse = models().cubeBottomTop("launch_pad_course",
                modBlock("launch_pad_side"), modBlock("launch_pad_side"), modBlock("launch_pad_top_course"));
        getVariantBuilder(RedPlanetBlocks.LAUNCH_PAD.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.redplanet.rocket.LaunchPadBlock.COURSE) ? padCourse : pad).build());
        itemFromBlockModel(RedPlanetBlocks.LAUNCH_PAD.get());
        ModelFile beaconOn = landingBeacon("landing_beacon", "landing_beacon_lamp");
        ModelFile beaconOff = landingBeacon("landing_beacon_off", "landing_beacon_lamp_off");
        getVariantBuilder(RedPlanetBlocks.LANDING_BEACON.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.redplanet.rocket.LandingBeaconBlock.POWERED) ? beaconOff : beaconOn).build());
        itemFromBlockModel(RedPlanetBlocks.LANDING_BEACON.get());
        for (var item : java.util.List.of(com.redplanet.item.RedPlanetItems.BLANK_DATA_CHIP, com.redplanet.item.RedPlanetItems.COURSE_PLOT,
                com.redplanet.item.RedPlanetItems.NOSE_CONE, com.redplanet.item.RedPlanetItems.ROCKET_FUEL_TANK,
                com.redplanet.item.RedPlanetItems.ROCKET_ENGINE, com.redplanet.item.RedPlanetItems.ROCKET_FINS,
                com.redplanet.item.RedPlanetItems.FLIGHT_COMPUTER, com.redplanet.item.RedPlanetItems.ROCKET)) {
            itemModels().basicItem(item.get());
        }
        solidCube(RedPlanetBlocks.DENSE_REGOLITH);
        solidCube(RedPlanetBlocks.LOOSE_REGOLITH);
        itemModels().basicItem(RedPlanetItems.NUTRIENT_BAR.get());
        itemModels().basicItem(RedPlanetItems.NUTRIENT_PASTE.get());
        itemModels().basicItem(RedPlanetItems.ALGAE.get());
        itemModels().basicItem(RedPlanetItems.BIOPLASTIC.get());
        itemModels().basicItem(RedPlanetItems.ROVER_CHASSIS.get());
        itemModels().basicItem(RedPlanetItems.ROVER_WHEEL.get());
        itemModels().basicItem(RedPlanetItems.ROVER_BATTERY_PACK.get());
        itemModels().basicItem(RedPlanetItems.ROVER_CONSOLE.get());
        roverBuildingBlocks();
        itemModels().basicItem(RedPlanetItems.FLASHLIGHT.get());
        handheld(RedPlanetItems.TITANIUM_PICKAXE.get());
        handheld(RedPlanetItems.TITANIUM_SHOVEL.get());
        handheld(RedPlanetItems.KNIFE.get());
        handheld(RedPlanetItems.TITANIUM_KNIFE.get());
        suitPiece(RedPlanetItems.FLASHLIGHT_HELMET.get());
        itemModels().singleTexture("ship_door", mcLoc("item/generated"), "layer0", modLoc("item/ship_door"));

        // Vent: open slats you can see darkness through, or shut louvres.
        ModelFile ventOpen = models().cubeAll("vent", modBlock("vent"));
        ModelFile ventClosed = models().cubeAll("vent_closed", modBlock("vent_closed"));
        // Shut by itself to stop a leak: the shut vent with a small red light in the corner, lit at full
        // brightness so it shows in the dark.
        ModelFile ventTripped = models().withExistingParent("vent_tripped", mcLoc("block/block"))
                .texture("particle", modBlock("vent_closed"))
                .texture("vent", modBlock("vent_closed"))
                .texture("light", modBlock("vent_light"))
                .renderType("cutout")
                .element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, face) -> face.texture("#vent").cullface(direction)).end()
                .element().from(-0.01F, -0.01F, -0.01F).to(16.01F, 16.01F, 16.01F)
                .allFaces((direction, face) -> face.texture("#light").cullface(direction).emissivity(15, 15)
                        .ao(false)).end();
        getVariantBuilder(RedPlanetBlocks.VENT.get()).forAllStatesExcept(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(VentBlock.OPEN) ? ventOpen
                        : state.getValue(VentBlock.TRIPPED) ? ventTripped : ventClosed).build(), VentBlock.POWERED);
        itemFromBlockModel(RedPlanetBlocks.VENT.get());

        // Wall air monitor: a 14-pixel panel two pixels deep against the wall, screen to the north. Its
        // readings are drawn over the screen by AirMonitorRenderer.
        ModelFile monitor = models().withExistingParent("air_monitor", mcLoc("block/block"))
                .texture("particle", modBlock("air_monitor_side"))
                .texture("front", modBlock("air_monitor_front"))
                .texture("side", modBlock("air_monitor_side"))
                .element().from(1, 1, 14).to(15, 15, 16)
                .face(Direction.NORTH).texture("#front").end()
                .face(Direction.SOUTH).texture("#side").cullface(Direction.SOUTH).end()
                .face(Direction.EAST).texture("#side").end()
                .face(Direction.WEST).texture("#side").end()
                .face(Direction.UP).texture("#side").end()
                .face(Direction.DOWN).texture("#side").end()
                .end();
        horizontalBlock(RedPlanetBlocks.AIR_MONITOR.get(), state -> monitor);
        itemFromBlockModel(RedPlanetBlocks.AIR_MONITOR.get());

        simpleBlockWithItem(RedPlanetBlocks.BROKEN_RTG.get(), models().cubeBottomTop("broken_rtg",
                modBlock("broken_rtg_side"), modBlock("broken_rtg_top"), modBlock("broken_rtg_top")));

        ModelFile resistorOff = models().cubeBottomTop("resistor",
                modBlock("resistor_side"), modBlock("resistor_top"), modBlock("resistor_top"));
        ModelFile resistorOn = models().cubeBottomTop("resistor_on",
                modBlock("resistor_side_on"), modBlock("resistor_top"), modBlock("resistor_top"));
        getVariantBuilder(RedPlanetBlocks.RESISTOR.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(ResistorBlock.ACTIVE) ? resistorOn : resistorOff).build());
        itemFromBlockModel(RedPlanetBlocks.RESISTOR.get());

        sealedCable();
        glowStick();
        // The wrench shows its mode by the colour of the band under its jaw: the plain model (power, as
        // every wrench starts) switches to one per mode. Later overrides win, so the higher one shows.
        var wrench = itemModels().withExistingParent("wrench", mcLoc("item/generated")).texture("layer0", modLoc("item/wrench"));
        float value = 0.0F;
        for (String mode : new String[] {"items", "power", "gas", "fluids"}) {
            ModelFile model = itemModels().withExistingParent("wrench_" + mode, mcLoc("item/generated"))
                    .texture("layer0", modLoc("item/wrench_" + mode));
            wrench.override().predicate(RedPlanet.id("mode"), value).model(model).end();
            value += 1.0F;
        }
        itemModels().basicItem(RedPlanetItems.BATTERY_CELL.get());
        // A pane's in-world model is posts and arms, so its item is a flat icon cut from the block
        // texture — the same trick vanilla uses for glass panes and iron bars.
        itemModels()
                .withExistingParent("hull_frame", mcLoc("item/generated"))
                .texture("layer0", modBlock("hull_frame"));
    }

    /** One dust level's solar panel model. */
    /** A solar panel's models, one flat and one tilted per dust level, from {@code <name>_top[_dustN]}. */
    private void solarPanel(net.minecraft.world.level.block.Block block, String name) {
        ModelFile[] solar = new ModelFile[Tuning.SOLAR_DUST_MAX + 1];
        ModelFile[] tilted = new ModelFile[Tuning.SOLAR_DUST_MAX + 1];
        for (int dust = 0; dust <= Tuning.SOLAR_DUST_MAX; dust++) {
            String suffix = dust == 0 ? "" : "_dust" + dust;
            solar[dust] = solarPanelModel(name + suffix, modBlock(name + "_top" + suffix));
            tilted[dust] = tiltedSolarPanelModel(name + "_tilted" + suffix, modBlock(name + "_top" + suffix));
        }
        // Flat on the ground, whichever way it faces; on a solar frame, tilted toward its facing. The
        // tilted model faces north and is turned for the rest.
        getVariantBuilder(block).forAllStatesExcept(state -> {
            int dust = state.getValue(SolarPanelBlock.DUST);
            if (!state.getValue(SolarPanelBlock.FRAMED)) {
                return ConfiguredModel.builder().modelFile(solar[dust]).build();
            }
            int y = ((int) state.getValue(SolarPanelBlock.FACING).toYRot() + 180) % 360;
            return ConfiguredModel.builder().modelFile(tilted[dust]).rotationY(y).build();
        }, SolarPanelBlock.GENERATING);
        itemFromBlockModel(block);
    }

    /**
     * The multi-junction panel, two blocks by two: each corner has its own quarter of the cells, so the
     * four read as one panel with one border round it. The item is the whole panel shrunk to a block.
     */
    private void advancedSolarPanel() {
        var block = RedPlanetBlocks.ADVANCED_SOLAR_PANEL.get();
        var cornerProperty = com.redplanet.machine.AdvancedSolarPanelBlock.CORNER;
        java.util.Map<String, ModelFile> made = new java.util.HashMap<>();
        getVariantBuilder(block).forAllStatesExcept(state -> {
            int dust = state.getValue(SolarPanelBlock.DUST);
            String corner = state.getValue(cornerProperty).getSerializedName();
            String suffix = dust == 0 ? "" : "_dust" + dust;
            ResourceLocation top = modBlock("advanced_solar_panel_top_" + corner + suffix);
            if (!state.getValue(SolarPanelBlock.FRAMED)) {
                String name = "advanced_solar_panel_" + corner + suffix;
                return ConfiguredModel.builder().modelFile(made.computeIfAbsent(name, n -> solarPanelModel(n, top))).build();
            }
            String name = "advanced_solar_panel_tilted_" + corner + suffix;
            int y = ((int) state.getValue(SolarPanelBlock.FACING).toYRot() + 180) % 360;
            return ConfiguredModel.builder().modelFile(made.computeIfAbsent(name, n -> tiltedSolarPanelModel(n, top)))
                    .rotationY(y).build();
        }, SolarPanelBlock.GENERATING);
        solarPanelModel("advanced_solar_panel", modBlock("advanced_solar_panel_top"));
        itemFromBlockModel(block);
    }

    private ModelFile solarPanelModel(String name, ResourceLocation top) {
        return models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", top)
                .texture("top", top)
                .texture("side", modBlock("solar_panel_side"))
                .texture("bottom", modBlock("supply_locker_top"))
                .element().from(0, 0, 0).to(16, 4, 16)
                .face(Direction.UP).texture("#top").end()
                .face(Direction.DOWN).texture("#bottom").cullface(Direction.DOWN).end()
                .face(Direction.NORTH).texture("#side").uvs(0, 12, 16, 16).cullface(Direction.NORTH).end()
                .face(Direction.SOUTH).texture("#side").uvs(0, 12, 16, 16).cullface(Direction.SOUTH).end()
                .face(Direction.EAST).texture("#side").uvs(0, 12, 16, 16).cullface(Direction.EAST).end()
                .face(Direction.WEST).texture("#side").uvs(0, 12, 16, 16).cullface(Direction.WEST).end()
                .end();
    }

    /**
     * One dust level's solar panel on a frame: the panel tilted 45° on a post, its cells facing north
     * (the low edge north, the high edge south).
     */
    private ModelFile tiltedSolarPanelModel(String name, ResourceLocation top) {
        return models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", top)
                .texture("top", top)
                .texture("side", modBlock("solar_panel_side"))
                .texture("bottom", modBlock("supply_locker_top"))
                .texture("post", modBlock("supply_locker_top"))
                // The top of the post, carrying on from the solar stand below (see solarScaffold).
                .element().from(6, 0, 6).to(10, 8, 10)
                .allFaces((face, f) -> f.texture("#post").uvs(6, 8, 10, 16)).end()
                // The panel, laid level through the block's middle and then tilted about its centre.
                .element().from(0, 8, 0).to(16, 10, 16)
                .rotation().origin(8, 9, 8).axis(Direction.Axis.X).angle(-45).rescale(false).end()
                .face(Direction.UP).texture("#top").end()
                .face(Direction.DOWN).texture("#bottom").end()
                .face(Direction.NORTH).texture("#side").uvs(0, 14, 16, 16).end()
                .face(Direction.SOUTH).texture("#side").uvs(0, 14, 16, 16).end()
                .face(Direction.EAST).texture("#side").uvs(0, 14, 16, 16).end()
                .face(Direction.WEST).texture("#side").uvs(0, 14, 16, 16).end()
                .end();
    }

    /**
     * Cable: a 4-pixel core, plus an arm toward each connected side. The arm is modelled pointing north
     * and rotated for the rest — y for the sides, x for up and down (x=270 turns north to up).
     */
    private void cable() {
        cable("cable", RedPlanetBlocks.CABLE.get());
        cable("copper_cable", RedPlanetBlocks.COPPER_CABLE.get());
    }

    private void cable(String name, CableBlock block) {
        ResourceLocation texture = modBlock(name);
        ModelFile core = beams(name + "_core", texture, new float[] {6, 6, 6, 10, 10, 10});
        ModelFile arm = beams(name + "_arm", texture, new float[] {6, 6, 0, 10, 10, 6});
        // Toward a solar panel alongside: down from the core, then out along the ground at the panel's
        // own height, so the cable plugs into its edge instead of hanging over it.
        ModelFile lowArm = beams(name + "_arm_panel", texture,
                new float[] {6, 0, 6, 10, 6, 10}, new float[] {6, 0, 0, 10, 4, 6});
        // A cable lying low beside a panel: a core on the ground, arms along the ground, and a rise to
        // the usual height toward a machine or a solar post.
        ModelFile groundCore = beams(name + "_core_low", texture, new float[] {6, 0, 6, 10, 4, 10});
        ModelFile groundArm = beams(name + "_arm_low", texture, new float[] {6, 0, 0, 10, 4, 6});
        ModelFile riseArm = beams(name + "_arm_rise", texture,
                new float[] {6, 4, 6, 10, 10, 10}, new float[] {6, 6, 0, 10, 10, 6});
        Integer[] lowValues = new Integer[CableBlock.HIGH];
        for (int i = 0; i < CableBlock.HIGH; i++) {
            lowValues[i] = i;
        }
        var builder = getMultipartBuilder(block);
        builder.part().modelFile(core).addModel().condition(CableBlock.LOW, CableBlock.HIGH).end();
        builder.part().modelFile(groundCore).addModel().condition(CableBlock.LOW, lowValues).end();
        int[] turns = {0, 90, 180, 270};
        net.minecraft.world.level.block.state.properties.EnumProperty<CableBlock.Link>[] sides =
                new net.minecraft.world.level.block.state.properties.EnumProperty[] {
                        CableBlock.NORTH, CableBlock.EAST, CableBlock.SOUTH, CableBlock.WEST};
        for (int i = 0; i < 4; i++) {
            builder.part().modelFile(arm).rotationY(turns[i]).addModel()
                    .condition(sides[i], CableBlock.Link.CABLE).condition(CableBlock.LOW, CableBlock.HIGH).end();
            builder.part().modelFile(lowArm).rotationY(turns[i]).addModel()
                    .condition(sides[i], CableBlock.Link.PANEL).condition(CableBlock.LOW, CableBlock.HIGH).end();
            builder.part().modelFile(riseArm).rotationY(turns[i]).addModel()
                    .condition(sides[i], CableBlock.Link.CABLE).condition(CableBlock.LOW, lowValues).end();
            builder.part().modelFile(groundArm).rotationY(turns[i]).addModel()
                    .condition(sides[i], CableBlock.Link.PANEL).condition(CableBlock.LOW, lowValues).end();
        }
        // Up and down only on a raised cable: a low one has nothing above it, and its core is already on
        // the floor of the block, touching whatever is below.
        builder.part().modelFile(arm).rotationX(270).addModel()
                .condition(CableBlock.UP, CableBlock.Link.CABLE, CableBlock.Link.PANEL)
                .condition(CableBlock.LOW, CableBlock.HIGH).end();
        builder.part().modelFile(arm).rotationX(90).addModel()
                .condition(CableBlock.DOWN, CableBlock.Link.CABLE).condition(CableBlock.LOW, CableBlock.HIGH).end();

        // In the hand: a short straight run.
        itemModels().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("metal", texture)
                .texture("particle", texture)
                .element().from(6, 6, 0).to(10, 10, 16).allFaces((face, f) -> f.texture("#metal")).end();
    }

    /** Duct: an 8-pixel core, plus an arm toward each connected side, turned like the cable's. */
    private void duct() {
        pipe("duct", RedPlanetBlocks.DUCT.get(), 4);
    }

    /** A pipe-like block: a core {@code inset} pixels in from each face, plus an arm toward each connected side. */
    private void pipe(String name, Block block, float inset) {
        float far = 16 - inset;
        ResourceLocation texture = modBlock(name);
        ModelFile core = beams(name + "_core", texture, new float[] {inset, inset, inset, far, far, far});
        ModelFile arm = beams(name + "_arm", texture, new float[] {inset, inset, 0, far, far, inset});
        var builder = getMultipartBuilder(block);
        builder.part().modelFile(core).addModel().end();
        builder.part().modelFile(arm).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, true).end();
        builder.part().modelFile(arm).rotationY(90).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, true).end();
        builder.part().modelFile(arm).rotationY(180).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, true).end();
        builder.part().modelFile(arm).rotationY(270).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, true).end();
        builder.part().modelFile(arm).rotationX(270).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, true).end();
        builder.part().modelFile(arm).rotationX(90).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN, true).end();
        itemModels().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("metal", texture)
                .texture("particle", texture)
                .element().from(inset, inset, 0).to(far, far, 16).allFaces((face, f) -> f.texture("#metal")).end();
    }

    /**
     * Sealed cable: a casing whose faces are capped, plus a connector drawn over each face that is
     * connected. The connector is one thin plate on the north face, turned to the others.
     */
    private void sealedCable() {
        ModelFile base = models().cubeAll("sealed_cable", modBlock("sealed_cable"));
        ModelFile port = models().getBuilder("sealed_cable_port")
                .renderType("cutout")
                .texture("port", modBlock("sealed_cable_port"))
                .texture("particle", modBlock("sealed_cable"))
                .element().from(0, 0, -0.02F).to(16, 16, 0)
                .face(Direction.NORTH).texture("#port").cullface(Direction.NORTH).end()
                .end();
        var builder = getMultipartBuilder(RedPlanetBlocks.SEALED_CABLE.get());
        builder.part().modelFile(base).addModel().end();
        builder.part().modelFile(port).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, true).end();
        builder.part().modelFile(port).rotationY(90).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, true).end();
        builder.part().modelFile(port).rotationY(180).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, true).end();
        builder.part().modelFile(port).rotationY(270).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, true).end();
        builder.part().modelFile(port).rotationX(270).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, true).end();
        builder.part().modelFile(port).rotationX(90).addModel().condition(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN, true).end();
        itemModels().withExistingParent("sealed_cable", modLoc("block/sealed_cable"));
    }

    /** Battery: one front per condition (lights from green to dark), and a flashing red one when overcharged. */
    private void battery() {
        ModelFile[] fronts = new ModelFile[4];
        for (int condition = 0; condition < 4; condition++) {
            fronts[condition] = models().orientable("battery_" + condition,
                    modBlock("battery_side"), modBlock("battery_front_" + condition), modBlock("battery_top"));
        }
        ModelFile overcharging = models().orientable("battery_overcharging",
                modBlock("battery_side"), modBlock("battery_front_overcharging"), modBlock("battery_top"));
        horizontalBlock(RedPlanetBlocks.BATTERY.get(), state -> state.getValue(BatteryBlock.OVERCHARGING)
                ? overcharging : fronts[state.getValue(BatteryBlock.CONDITION)]);
        itemModels().withExistingParent("battery", modLoc("block/battery_0"));
    }

    /** Glow sticks use vanilla's torch templates, so they stand and lean exactly like torches. */
    private void glowStick() {
        ResourceLocation texture = modBlock("glow_stick");
        ModelFile standing = models().withExistingParent("glow_stick", mcLoc("block/template_torch"))
                .texture("torch", texture).renderType("cutout");
        ModelFile wall = models().withExistingParent("wall_glow_stick", mcLoc("block/template_torch_wall"))
                .texture("torch", texture).renderType("cutout");
        simpleBlock(RedPlanetBlocks.GLOW_STICK.get(), standing);
        // The wall template leans toward east; rotate it for the other facings, as vanilla's wall torch does.
        getVariantBuilder(RedPlanetBlocks.WALL_GLOW_STICK.get()).forAllStates(state -> {
            int rotation = ((int) state.getValue(GlowStickBlock.Wall.FACING).toYRot() + 90) % 360;
            return ConfiguredModel.builder().modelFile(wall).rotationY(rotation).build();
        });
        itemModels().withExistingParent("glow_stick", mcLoc("item/generated")).texture("layer0", texture);
        // The held light is invisible; the model only exists so the block has one (and a particle).
        simpleBlock(RedPlanetBlocks.HELD_LIGHT.get(), models().getBuilder("held_light").texture("particle", texture));
    }

    /** A base block plus its stairs, slab and wall, all cut from one texture. */
    private void hullSet(
            DeferredBlock<Block> base,
            DeferredBlock<StairBlock> stairs,
            DeferredBlock<SlabBlock> slab,
            DeferredBlock<WallBlock> wall,
            String textureName) {
        solidCube(base);
        shapes(stairs, slab, wall, textureName);
    }

    /** Stairs, slab and wall cut from a block whose cube model is made elsewhere. */
    private void shapes(
            DeferredBlock<StairBlock> stairs,
            DeferredBlock<SlabBlock> slab,
            DeferredBlock<WallBlock> wall,
            String textureName) {
        ResourceLocation texture = modBlock(textureName);

        stairsBlock(stairs.get(), texture);
        itemFromBlockModel(stairs.get());

        slabBlock(slab.get(), modBlock(textureName), texture);
        itemFromBlockModel(slab.get());

        wallBlock(wall.get(), texture);
        // A wall's in-world model is posts and arms, so the item gets the stubby inventory model
        // instead. The name must be the block's own: it is written to models/item/<name>.json, and
        // that is the exact path the item looks for.
        itemModels().wallInventory(name(wall.get()), texture);
    }

    /** A tool held like vanilla's: diagonal in the hand. */
    private void handheld(net.minecraft.world.item.Item item) {
        String name = BuiltInRegistries.ITEM.getKey(item).getPath();
        itemModels().withExistingParent(name, mcLoc("item/handheld")).texture("layer0", modLoc("item/" + name));
    }

    /**
     * A pneumatic door: one box per state, the same boxes its hitbox uses ({@link
     * com.redplanet.block.PneumaticDoorBlock#box}), so shut it fills the doorway and open it is a sliver
     * against the hinge-side wall. The big faces carry the door's art; the thin ones its edge.
     */
    private void pneumaticDoor(net.minecraft.world.level.block.DoorBlock block, String top, String renderType) {
        String name = name(block);
        ResourceLocation edge = modBlock("pneumatic_door_edge");
        java.util.Map<String, ModelFile> made = new java.util.HashMap<>();
        getVariantBuilder(block).forAllStatesExcept(state -> {
            Direction facing = state.getValue(net.minecraft.world.level.block.DoorBlock.FACING);
            boolean upper = state.getValue(net.minecraft.world.level.block.DoorBlock.HALF)
                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
            boolean right = state.getValue(net.minecraft.world.level.block.DoorBlock.HINGE)
                    == net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT;
            int slide = state.getValue(com.redplanet.block.PneumaticDoorBlock.SLIDE);
            String key = name + "_" + (upper ? "top" : "bottom") + "_" + facing.getSerializedName()
                    + (slide == 0 ? "" : (right ? "_right" : "_left")
                    + (slide == com.redplanet.block.PneumaticDoorBlock.SLIDE_STEPS ? "_open" : "_slide" + slide));
            ModelFile model = made.computeIfAbsent(key, k -> {
                float[] b = com.redplanet.block.PneumaticDoorBlock.box(facing, right, slide);
                // The texture rides with the panel: the faces show the part of the shut door's picture
                // that has not yet gone into the wall.
                float[] shut = com.redplanet.block.PneumaticDoorBlock.box(facing, right, 0);
                Direction.Axis thin = facing.getAxis();
                int lo = thin == Direction.Axis.Z ? 0 : 2;
                float shift = b[lo] == shut[lo] ? b[lo + 3] - shut[lo + 3] : b[lo] - shut[lo];
                float from = b[lo] - shift;
                float to = b[lo + 3] - shift;
                BlockModelBuilder builder = models().getBuilder(k)
                        .renderType(renderType)
                        .texture("front", modBlock(upper ? top : "pneumatic_door_bottom"))
                        .texture("edge", edge)
                        .texture("particle", modBlock(upper ? top : "pneumatic_door_bottom"));
                var element = builder.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5]);
                for (Direction face : Direction.values()) {
                    if (face.getAxis() != thin) {
                        element.face(face).texture("#edge").end();
                        continue;
                    }
                    // u runs along the panel as Minecraft's automatic UVs would for the shut door.
                    boolean flip = face == Direction.NORTH || face == Direction.EAST;
                    float u0 = flip ? 16.0F - to : from;
                    float u1 = flip ? 16.0F - from : to;
                    element.face(face).texture("#front").uvs(u0, 16.0F - b[4], u1, 16.0F - b[1]).end();
                }
                element.end();
                return builder;
            });
            return ConfiguredModel.builder().modelFile(model).build();
        }, net.minecraft.world.level.block.DoorBlock.POWERED, net.minecraft.world.level.block.DoorBlock.OPEN);
        itemModels().singleTexture(name, mcLoc("item/generated"), "layer0", modLoc("item/" + name));
    }

    /**
     * The airlock panel: a small plate on the wall with an upright gauge. The gauge's lit column is
     * its own element, as high as the airlock is full, green or red; dark with no airlock.
     */
    /**
     * The display panel: a full-size plate two pixels deep against the wall, its screen to the north, with
     * a raised frame strip along each edge that doesn't join another panel of the same screen. Left and
     * right are as seen from in front (looking south at a north-facing panel, left is east).
     */
    private void displayPanel() {
        java.util.Map<String, ModelFile> made = new java.util.HashMap<>();
        horizontalBlock(RedPlanetBlocks.DISPLAY_PANEL.get(), state -> {
            boolean up = state.getValue(com.redplanet.display.DisplayPanelBlock.UP);
            boolean down = state.getValue(com.redplanet.display.DisplayPanelBlock.DOWN);
            boolean left = state.getValue(com.redplanet.display.DisplayPanelBlock.LEFT);
            boolean right = state.getValue(com.redplanet.display.DisplayPanelBlock.RIGHT);
            String name = "display_panel_" + (up ? "u" : "") + (down ? "d" : "") + (left ? "l" : "") + (right ? "r" : "");
            return made.computeIfAbsent(name, k -> displayPanelModel(k, up, down, left, right));
        });
        itemModels().withExistingParent("display_panel", modLoc("block/display_panel_"));
    }

    private ModelFile displayPanelModel(String name, boolean up, boolean down, boolean left, boolean right) {
        BlockModelBuilder builder = models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlock("air_monitor_side"))
                .texture("screen", modBlock("display_screen"))
                .texture("frame", modBlock("air_monitor_side"));
        builder.element().from(0, 0, 14).to(16, 16, 16)
                .face(Direction.NORTH).texture("#screen").end()
                .face(Direction.SOUTH).texture("#frame").cullface(Direction.SOUTH).end()
                .face(Direction.EAST).texture("#frame").end()
                .face(Direction.WEST).texture("#frame").end()
                .face(Direction.UP).texture("#frame").end()
                .face(Direction.DOWN).texture("#frame").end()
                .end();
        if (!up) {
            frameStrip(builder, 0, 15, 16, 16);
        }
        if (!down) {
            frameStrip(builder, 0, 0, 16, 1);
        }
        if (!left) {
            frameStrip(builder, 15, 0, 16, 16);
        }
        if (!right) {
            frameStrip(builder, 0, 0, 1, 16);
        }
        return builder;
    }

    /** A strip of frame a pixel wide, standing half a pixel proud of the screen. */
    private static void frameStrip(BlockModelBuilder builder, float x0, float y0, float x1, float y1) {
        builder.element().from(x0, y0, 13.5F).to(x1, y1, 14)
                .face(Direction.NORTH).texture("#frame").uvs(x0, 16 - y1, x1, 16 - y0).end()
                .face(Direction.EAST).texture("#frame").end()
                .face(Direction.WEST).texture("#frame").end()
                .face(Direction.UP).texture("#frame").end()
                .face(Direction.DOWN).texture("#frame").end()
                .end();
    }

    private void airlockController() {
        var status = com.redplanet.habitat.AirlockControllerBlock.STATUS;
        var gauge = com.redplanet.habitat.AirlockControllerBlock.GAUGE;
        int steps = com.redplanet.habitat.AirlockControllerBlock.GAUGE_STEPS;
        java.util.Map<String, ModelFile> made = new java.util.HashMap<>();
        horizontalBlock(RedPlanetBlocks.AIRLOCK_CONTROLLER.get(), state -> {
            var colour = state.getValue(status);
            boolean none = colour == com.redplanet.habitat.AirlockControllerBlock.Status.NONE;
            int level = none ? 0 : state.getValue(gauge);
            String name = none ? "airlock_controller" : "airlock_controller_" + colour.getSerializedName() + "_" + level;
            return made.computeIfAbsent(name, k -> airlockPanel(k, none ? null : colour.getSerializedName(), level));
        });
        itemModels().withExistingParent("airlock_controller", modLoc("block/airlock_controller_matched_" + steps));
    }

    private ModelFile airlockPanel(String name, @org.jetbrains.annotations.Nullable String colour, int level) {
        BlockModelBuilder builder = models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlock("air_monitor_side"))
                .texture("front", modBlock("airlock_controller"))
                .texture("side", modBlock("air_monitor_side"));
        builder.element().from(4, 3, 15).to(12, 13, 16)
                .face(Direction.NORTH).texture("#front").uvs(4, 3, 12, 13).end()
                .face(Direction.SOUTH).texture("#side").cullface(Direction.SOUTH).end()
                .face(Direction.EAST).texture("#side").end()
                .face(Direction.WEST).texture("#side").end()
                .face(Direction.UP).texture("#side").end()
                .face(Direction.DOWN).texture("#side").end()
                .end();
        // The north face mirrors the texture across: texture pixel u sits at x 16 - u here, and v at y 16 - v.
        if (level > 0) {
            // The gauge, always oxygen blue: pixels 5-7 across and 4-11 down the texture.
            builder.texture("fill", modBlock("airlock_gauge_o2"))
                    .element().from(8, 4, 14.99F).to(11, 4 + level, 14.99F)
                    .face(Direction.NORTH).texture("#fill").uvs(5, 12 - level, 8, 12).emissivity(15, 15).ao(false).end()
                    .end();
        }
        if (colour != null) {
            // The status light in the top-right corner, pixels 9-10 across and 4-5 down: green when the
            // two sides match, red when they do not.
            builder.texture("light", modBlock("airlock_gauge_" + colour))
                    .element().from(5, 10, 14.98F).to(7, 12, 14.98F)
                    .face(Direction.NORTH).texture("#light").uvs(7, 0, 9, 2).emissivity(15, 15).ao(false).end()
                    .end();
        }
        return builder;
    }

    /**
     * The palm reader: a flat touch screen that does not move. Its hand outline glows, red while it
     * waits and green while it gives its signal.
     */
    private void palmReader() {
        ModelFile up = palmPlate("palm_reader", "palm_reader_hand");
        ModelFile pressed = palmPlate("palm_reader_pressed", "palm_reader_hand_on");
        buttonBlock(RedPlanetBlocks.PALM_READER.get(), up, pressed);
        itemModels().singleTexture("palm_reader", mcLoc("item/generated"), "layer0", modBlock("palm_reader"));
    }

    private ModelFile palmPlate(String name, String hand) {
        return models().withExistingParent(name, mcLoc("block/block"))
                .renderType("cutout")
                .texture("particle", modBlock("palm_reader"))
                .texture("front", modBlock("palm_reader_screen"))
                .texture("hand", modBlock(hand))
                .texture("side", modBlock("air_monitor_side"))
                .element().from(3, 0, 3).to(13, 1, 13)
                .face(Direction.UP).texture("#front").uvs(3, 3, 13, 13).end()
                .face(Direction.DOWN).texture("#side").cullface(Direction.DOWN).end()
                .face(Direction.NORTH).texture("#side").end()
                .face(Direction.SOUTH).texture("#side").end()
                .face(Direction.EAST).texture("#side").end()
                .face(Direction.WEST).texture("#side").end()
                .end()
                // The hand, a hair above the glass and lit from within: a soft glow, not a lamp.
                .element().from(3, 1.01F, 3).to(13, 1.01F, 13)
                .face(Direction.UP).texture("#hand").uvs(3, 3, 13, 13).emissivity(11, 11).ao(false).end()
                .end();
    }

    /**
     * Signal wire: a 2-pixel core and an arm toward each joined side, like the cable; glowing red while
     * it carries a signal. The sealed signal wire is a plain block, lit the same way.
     */
    private void signalWire() {
        Integer[] lit = new Integer[15];
        for (int i = 0; i < 15; i++) {
            lit[i] = i + 1;
        }
        var power = com.redplanet.power.SignalNetworks.POWER;
        ModelFile coreOff = beams("signal_wire_core", modBlock("signal_wire"), new float[] {7, 7, 7, 9, 9, 9});
        ModelFile coreOn = beams("signal_wire_core_on", modBlock("signal_wire_on"), new float[] {7, 7, 7, 9, 9, 9});
        ModelFile armOff = beams("signal_wire_arm", modBlock("signal_wire"), new float[] {7, 7, 0, 9, 9, 7});
        ModelFile armOn = beams("signal_wire_arm_on", modBlock("signal_wire_on"), new float[] {7, 7, 0, 9, 9, 7});
        var builder = getMultipartBuilder(RedPlanetBlocks.SIGNAL_WIRE.get());
        builder.part().modelFile(coreOff).addModel().condition(power, 0).end();
        builder.part().modelFile(coreOn).addModel().condition(power, lit).end();
        Object[][] sides = {
                {net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, 0, 0},
                {net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, 0, 90},
                {net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, 0, 180},
                {net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, 0, 270},
                {net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, 270, 0},
                {net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN, 90, 0}};
        for (Object[] side : sides) {
            @SuppressWarnings("unchecked")
            var property = (net.minecraft.world.level.block.state.properties.BooleanProperty) side[0];
            int x = (Integer) side[1];
            int y = (Integer) side[2];
            builder.part().modelFile(armOff).rotationX(x).rotationY(y).addModel()
                    .condition(property, true).condition(power, 0).end();
            builder.part().modelFile(armOn).rotationX(x).rotationY(y).addModel()
                    .condition(property, true).condition(power, lit).end();
        }
        itemModels().getBuilder("signal_wire")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("metal", modBlock("signal_wire"))
                .texture("particle", modBlock("signal_wire"))
                .element().from(7, 7, 0).to(9, 9, 16).allFaces((face, f) -> f.texture("#metal")).end();

        ModelFile sealedOff = models().cubeAll("sealed_signal_wire", modBlock("sealed_signal_wire"));
        ModelFile sealedOn = models().cubeAll("sealed_signal_wire_on", modBlock("sealed_signal_wire_on"));
        getVariantBuilder(RedPlanetBlocks.SEALED_SIGNAL_WIRE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(power) > 0 ? sealedOn : sealedOff).build());
        itemFromBlockModel(RedPlanetBlocks.SEALED_SIGNAL_WIRE.get());
    }

    /** The solar scaffold: open truss sides you can see through, and a grating deck. */
    private void solarScaffold() {
        ModelFile frame = models().cubeBottomTop("solar_scaffold", modBlock("solar_scaffold_side"),
                modBlock("solar_scaffold_top"), modBlock("solar_scaffold_top")).renderType("cutout");
        // Under a panel: the panel's post, cable-thick, standing on a junction box.
        ModelFile post = models().getBuilder("solar_scaffold_post")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("post", modBlock("supply_locker_top"))
                .texture("box", modBlock("solar_junction"))
                .texture("particle", modBlock("solar_scaffold_side"))
                .element().from(6, 5, 6).to(10, 16, 10)
                .allFaces((face, f) -> f.texture("#post").uvs(6, 0, 10, 11)).end()
                .element().from(4, 0, 4).to(12, 5, 12)
                .allFaces((face, f) -> f.texture("#box").uvs(4, face.getAxis().isVertical() ? 4 : 11, 12,
                        face.getAxis().isVertical() ? 12 : 16)).end();
        ModelFile sleeve = sleeve("solar_scaffold_sleeve", 4);
        var builder = getMultipartBuilder(RedPlanetBlocks.SOLAR_SCAFFOLD.get());
        builder.part().modelFile(frame).addModel().condition(com.redplanet.machine.SolarScaffoldBlock.MOUNTED, false).end();
        builder.part().modelFile(post).addModel().condition(com.redplanet.machine.SolarScaffoldBlock.MOUNTED, true).end();
        sleeves(builder, sleeve);
        simpleBlockItem(RedPlanetBlocks.SOLAR_SCAFFOLD.get(), frame);
    }

    /**
     * The solar tracker: a motor housing with a turntable and the shaft the panel sits on, and sleeves
     * out to cables on the ground like the solar post's.
     */
    private void solarTracker() {
        ModelFile body = models().getBuilder("solar_tracker")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("side", modBlock("solar_tracker_side"))
                .texture("top", modBlock("solar_tracker_top"))
                .texture("shaft", modBlock("supply_locker_top"))
                .texture("particle", modBlock("solar_tracker_side"))
                .element().from(3, 0, 3).to(13, 10, 13)
                .allFaces((face, f) -> f.texture(face.getAxis().isVertical() ? "#top" : "#side")
                        .uvs(3, face.getAxis().isVertical() ? 3 : 6, 13, face.getAxis().isVertical() ? 13 : 16)).end()
                .element().from(4, 10, 4).to(12, 11, 12)
                .allFaces((face, f) -> f.texture("#top").uvs(4, 4, 12, face.getAxis().isVertical() ? 12 : 5)).end()
                .element().from(6, 11, 6).to(10, 16, 10)
                .allFaces((face, f) -> f.texture("#shaft").uvs(6, 0, 10, 5)).end();
        ModelFile sleeve = sleeve("solar_tracker_sleeve", 3);
        var builder = getMultipartBuilder(RedPlanetBlocks.SOLAR_TRACKER.get());
        builder.part().modelFile(body).addModel().end();
        sleeves(builder, sleeve);
        simpleBlockItem(RedPlanetBlocks.SOLAR_TRACKER.get(), body);
    }

    /** The sleeve from a junction box {@code reach} pixels in from the north edge out to a cable there. */
    private ModelFile sleeve(String name, float reach) {
        return models().getBuilder(name)
                .texture("box", modBlock("solar_junction"))
                .texture("particle", modBlock("solar_junction"))
                .element().from(6, 0, 0).to(10, 4, reach)
                .allFaces((face, f) -> f.texture("#box").uvs(0, 0, 4, 4)).end();
    }

    /** A sleeve on each side a cable is plugged into, turned from north. */
    private void sleeves(net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder builder, ModelFile sleeve) {
        int[] turns = {0, 90, 180, 270};
        net.minecraft.world.level.block.state.properties.BooleanProperty[] sides = {
                com.redplanet.machine.SolarScaffoldBlock.NORTH, com.redplanet.machine.SolarScaffoldBlock.EAST,
                com.redplanet.machine.SolarScaffoldBlock.SOUTH, com.redplanet.machine.SolarScaffoldBlock.WEST};
        for (int i = 0; i < 4; i++) {
            builder.part().modelFile(sleeve).rotationY(turns[i]).addModel().condition(sides[i], true).end();
        }
    }

    /**
     * The signal beacon: a transmitter cabinet with a socket on top for the mast. The antenna dish: a
     * mount, a shallow dish and a feed horn.
     */
    private void signalBeacon() {
        simpleBlockWithItem(RedPlanetBlocks.SIGNAL_BEACON.get(), models().cubeBottomTop("signal_beacon",
                modBlock("signal_beacon_side"), modBlock("signal_beacon_side"), modBlock("signal_beacon_top")));
        ModelFile dish = models().getBuilder("antenna_dish")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("dish", modBlock("antenna_dish"))
                .texture("metal", modBlock("supply_locker_top"))
                .texture("particle", modBlock("antenna_dish"))
                .element().from(6, 0, 6).to(10, 4, 10)
                .allFaces((face, f) -> f.texture("#metal").uvs(6, 6, 10, 10)).end()
                .element().from(1, 4, 1).to(15, 6, 15)
                .allFaces((face, f) -> f.texture("#dish").uvs(1, face.getAxis().isVertical() ? 1 : 14, 15,
                        face.getAxis().isVertical() ? 15 : 16)).end()
                .element().from(3, 6, 3).to(13, 7, 13)
                .allFaces((face, f) -> f.texture("#dish").uvs(3, face.getAxis().isVertical() ? 3 : 0, 13,
                        face.getAxis().isVertical() ? 13 : 1)).end()
                .element().from(7, 7, 7).to(9, 13, 9)
                .allFaces((face, f) -> f.texture("#metal").uvs(7, 0, 9, 6)).end();
        simpleBlockWithItem(RedPlanetBlocks.ANTENNA_DISH.get(), dish);
    }

    /**
     * The crashed ship's pieces. Consoles, the seat and the emergency light are modelled; the black box
     * is still a plain box.
     */
    private void crashShipBlocks() {
        horizontalBlock(RedPlanetBlocks.DEAD_CONSOLE.get(), console("dead_console", "console_screen_dead", "scorched_hull_plating"));
        horizontalBlock(RedPlanetBlocks.FLICKERING_CONSOLE.get(), console("flickering_console", "console_screen", "console_casing"));
        wreckedSeats();
        horizontalBlock(RedPlanetBlocks.BLACK_BOX_RECORDER.get(), boxModel("black_box_recorder", 3, 0, 3, 13, 8, 13, "air_monitor_side"));
        // horizontalBlock makes no item model; without these they showed the missing texture in hand.
        itemFromBlockModel(RedPlanetBlocks.DEAD_CONSOLE.get());
        itemFromBlockModel(RedPlanetBlocks.FLICKERING_CONSOLE.get());
        itemFromBlockModel(RedPlanetBlocks.BLACK_BOX_RECORDER.get());
        emergencyLight();
        // Thin layers on whatever face they were put against: floor, wall or ceiling. The item shows the
        // flat floor piece.
        layer(RedPlanetBlocks.CABLE_BUNDLE.get(), boxModel("cable_bundle", 0, 0, 0, 16, 1, 16, "cable"));
        layer(RedPlanetBlocks.SPARKING_WIRE.get(), boxModel("sparking_wire", 0, 0, 0, 16, 1, 16, "signal_wire_on"));
        layer(RedPlanetBlocks.SHIP_DEBRIS.get(), boxModel("ship_debris", 0, 0, 0, 16, 1, 16, "scorched_regolith"));
        layer(RedPlanetBlocks.OXYGEN_LEAK_VENT.get(), boxModel("oxygen_leak_vent", 0, 0, 0, 16, 1, 16, "vent_closed"));
        simpleBlockWithItem(RedPlanetBlocks.EMERGENCY_OXYGEN_TANK.get(),
                models().cubeAll("emergency_oxygen_tank", modBlock("gas_tank_top")));
        simpleBlockWithItem(RedPlanetBlocks.SALVAGE_PANEL.get(), models().cubeAll("salvage_panel", modBlock("salvage_panel")));
        doorBlockWithRenderType(RedPlanetBlocks.DAMAGED_AIRLOCK_DOOR.get(), modBlock("ship_door_bottom"),
                modBlock("bulkhead_door_top"), "cutout");
        itemModels().singleTexture("damaged_airlock_door", mcLoc("item/generated"), "layer0", modLoc("item/ship_door"));
        itemModels().singleTexture("scrap_metal", mcLoc("item/generated"), "layer0", modLoc("item/scrap_metal"));
        itemModels().singleTexture("circuit_scrap", mcLoc("item/generated"), "layer0", modLoc("item/circuit_scrap"));
    }

    /**
     * A ship's console, facing north (toward whoever stands at it): a cabinet, a keyboard deck along its
     * front, and a screen housing rising behind with the screen set into its front.
     */
    private ModelFile console(String name, String screen, String casing) {
        return models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("casing", modBlock(casing))
                .texture("keys", modBlock("console_keys"))
                .texture("screen", modBlock(screen))
                .texture("particle", modBlock(casing))
                .element().from(0, 0, 2).to(16, 8, 16)
                .allFaces((face, f) -> f.texture("#casing")).end()
                .element().from(1, 8, 2).to(15, 9, 9)
                .allFaces((face, f) -> f.texture(face == Direction.UP ? "#keys" : "#casing")).end()
                .element().from(0, 8, 9).to(16, 16, 16)
                .allFaces((face, f) -> f.texture("#casing")).end()
                .element().from(1, 9, 8.5F).to(15, 15, 9)
                .face(Direction.NORTH).texture("#screen").uvs(1, 1, 15, 7).end()
                .end();
    }

    /**
     * A rover built by hand: wheels (small and large, axle across), the control console with its
     * steering wheel, and a seat. The console and seat face north, toward the way the rover drives. The
     * wheel and console items keep their flat hangar-part icons.
     */
    private void roverBuildingBlocks() {
        ModelFile small = wheel("rover_wheel", 6, 12);
        ModelFile large = wheel("large_rover_wheel", 8, 16);
        for (var block : java.util.List.of(RedPlanetBlocks.ROVER_WHEEL.get(), RedPlanetBlocks.LARGE_ROVER_WHEEL.get())) {
            ModelFile model = block == RedPlanetBlocks.ROVER_WHEEL.get() ? small : large;
            getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder().modelFile(model)
                    .rotationY(state.getValue(com.redplanet.rover.RoverWheelBlock.AXIS) == Direction.Axis.X ? 0 : 90).build());
        }
        itemModels().withExistingParent("large_rover_wheel", modLoc("block/large_rover_wheel"));

        ModelFile console = models().getBuilder("rover_console")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("casing", modBlock("console_casing"))
                .texture("keys", modBlock("console_keys"))
                .texture("screen", modBlock("console_screen"))
                .texture("tire", modBlock("rover_tire"))
                .texture("particle", modBlock("console_casing"))
                // The dash, along the front.
                .element().from(0, 0, 0).to(16, 12, 6)
                .allFaces((face, f) -> f.texture(face == Direction.SOUTH ? "#screen" : face == Direction.UP ? "#keys" : "#casing")).end()
                // The steering column, leaning back to the driver, and the wheel on it.
                .element().from(7, 6, 6).to(9, 11, 10)
                .allFaces((face, f) -> f.texture("#casing")).end()
                .element().from(3, 9, 10).to(13, 15, 11)
                .allFaces((face, f) -> f.texture("#tire")).end()
                .element().from(6, 11, 9.5F).to(10, 13, 10)
                .allFaces((face, f) -> f.texture("#casing")).end();
        horizontalBlock(RedPlanetBlocks.ROVER_CONSOLE.get(), console);

        ModelFile seat = models().getBuilder("rover_seat")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("frame", modBlock("hull_plating"))
                .texture("cushion", modBlock("seat_cushion"))
                .texture("particle", modBlock("seat_cushion"))
                .element().from(1, 0, 1).to(15, 3, 15)
                .allFaces((face, f) -> f.texture("#frame")).end()
                .element().from(1, 3, 1).to(15, 8, 15)
                .allFaces((face, f) -> f.texture("#cushion")).end()
                .element().from(1, 8, 12).to(15, 16, 15)
                .allFaces((face, f) -> f.texture("#cushion")).end();
        horizontalBlock(RedPlanetBlocks.ROVER_SEAT.get(), seat);
        itemModels().withExistingParent("rover_seat", modLoc("block/rover_seat"));
    }

    /**
     * A wheel with its axle across (east to west): a tyre of two crossed boxes for a rounder look, and
     * a hub standing out of both sides, {@code width} across and {@code height} tall (its diameter).
     */
    private ModelFile wheel(String name, int width, int height) {
        float x0 = 8 - width / 2.0F;
        float x1 = 8 + width / 2.0F;
        int edge = (16 - height) / 2;
        int cut = Math.max(1, height / 8);
        return models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("tire", modBlock("rover_tire"))
                .texture("hub", modBlock("rover_hub"))
                .texture("particle", modBlock("rover_tire"))
                .element().from(x0, 0, edge + cut).to(x1, height, 16 - edge - cut)
                .allFaces((face, f) -> f.texture("#tire")).end()
                .element().from(x0 + 0.01F, cut, edge).to(x1 - 0.01F, height - cut, 16 - edge)
                .allFaces((face, f) -> f.texture("#tire")).end()
                .element().from(x0 - 1, height / 2.0F - 2, 6).to(x1 + 1, height / 2.0F + 2, 10)
                .allFaces((face, f) -> f.texture("#hub")).end();
    }

    /** The wrecked seat's four ways of being wrecked ({@code WreckedSeatBlock.DAMAGE}), each turned to its facing. */
    private void wreckedSeats() {
        Block block = RedPlanetBlocks.WRECKED_SEAT.get();
        ModelFile[] models = new ModelFile[com.redplanet.crash.WreckedSeatBlock.VARIANTS];
        for (int i = 0; i < models.length; i++) {
            models[i] = wreckedSeat(i);
        }
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(models[state.getValue(com.redplanet.crash.WreckedSeatBlock.DAMAGE)])
                .rotationY(((int) state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot() + 180) % 360)
                .build());
        simpleBlockItem(block, models[0]);
    }

    /** A two-block tier 2 machine: its head or tail model, turned to face. */
    private void longMachine(net.minecraft.world.level.block.Block block, String name) {
        ModelFile head = models().getExistingFile(modLoc("block/" + name + "_head"));
        ModelFile tail = models().getExistingFile(modLoc("block/" + name + "_tail"));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.redplanet.machine.tier2.LongMachineBlock.PART)
                        == com.redplanet.machine.tier2.LongMachineBlock.Part.HEAD ? head : tail)
                .rotationY(((int) state.getValue(com.redplanet.machine.tier2.LongMachineBlock.FACING).toYRot() + 180) % 360)
                .build());
    }

    /**
     * A wrecked seat, facing north: a pedestal and a cushioned seat, then by {@code damage}: 0, one
     * armrest left and the back knocked to the side; 1, the same mirrored; 2, the back torn off and
     * lying on the ground behind (reaching past the block), a stub of its frame left; 3, both armrests
     * gone, the cushion split, and the back folded forward over it.
     */
    private ModelFile wreckedSeat(int damage) {
        var model = models().getBuilder(damage == 0 ? "wrecked_seat" : "wrecked_seat_" + damage)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("metal", modBlock("console_casing"))
                .texture("cushion", modBlock("seat_cushion"))
                .texture("particle", modBlock("seat_cushion"))
                .element().from(6, 0, 6).to(10, 4, 10)
                .allFaces((face, f) -> f.texture("#metal")).end()
                .element().from(4, 0, 4).to(12, 1, 12)
                .allFaces((face, f) -> f.texture("#metal")).end();
        if (damage == 3) {
            // The cushion split down the middle, one half slumped.
            model.element().from(2, 4, 2).to(7.5F, 7, 14)
                    .allFaces((face, f) -> f.texture(face == Direction.UP ? "#cushion" : "#metal")).end()
                    .element().from(8.5F, 3, 2).to(14, 6, 14)
                    .rotation().angle(-22.5F).axis(Direction.Axis.Z).origin(8.5F, 6, 8).end()
                    .allFaces((face, f) -> f.texture(face == Direction.UP ? "#cushion" : "#metal")).end();
        } else {
            model.element().from(2, 4, 2).to(14, 7, 14)
                    .allFaces((face, f) -> f.texture(face == Direction.UP ? "#cushion" : "#metal")).end();
        }
        switch (damage) {
            case 0, 1 -> {
                boolean mirrored = damage == 1;
                model.element().from(mirrored ? 2 : 12, 7, 3).to(mirrored ? 4 : 14, 10, 12)
                        .allFaces((face, f) -> f.texture("#metal")).end()
                        .element().from(3, 7, 12).to(13, 18, 14)
                        .rotation().angle(mirrored ? -22.5F : 22.5F).axis(Direction.Axis.Z).origin(8, 7, 13).end()
                        .allFaces((face, f) -> f.texture(face == Direction.NORTH ? "#cushion" : "#metal")).end();
            }
            case 2 -> {
                // One armrest; a stub of the back's frame; the back flat on the ground behind, cushion up.
                model.element().from(2, 7, 3).to(4, 10, 12)
                        .allFaces((face, f) -> f.texture("#metal")).end()
                        .element().from(6, 7, 12).to(10, 9, 14)
                        .allFaces((face, f) -> f.texture("#metal")).end()
                        // Past the block's edge, so every face's UVs are given: worked out from position
                        // they would run off the texture into its neighbours on the atlas.
                        .element().from(3, 0, 15).to(13, 2, 26)
                        .rotation().angle(22.5F).axis(Direction.Axis.Y).origin(8, 1, 20).end()
                        .allFaces((face, f) -> {
                            if (face.getAxis().isVertical()) {
                                f.texture(face == Direction.UP ? "#cushion" : "#metal").uvs(3, 2, 13, 13);
                            } else {
                                f.texture("#metal").uvs(2, 0, face.getAxis() == Direction.Axis.X ? 13 : 12, 2);
                            }
                        }).end();
            }
            default -> {
                // Folded forward over the seat, hinged at the base of the back.
                model.element().from(3, 7, 12).to(13, 18, 14)
                        .rotation().angle(-45.0F).axis(Direction.Axis.X).origin(8, 7, 13).end()
                        .allFaces((face, f) -> f.texture(face == Direction.NORTH ? "#cushion" : "#metal")).end();
            }
        }
        return model;
    }

    /**
     * The emergency light: a casing and a lens, one model per mode, on whichever face it was put
     * against. Modelled on a south wall facing north, turned like a piston for the others.
     */
    private void emergencyLight() {
        Block block = RedPlanetBlocks.EMERGENCY_LIGHT.get();
        java.util.Map<com.redplanet.crash.EmergencyLightBlock.Mode, ModelFile> models =
                new java.util.EnumMap<>(com.redplanet.crash.EmergencyLightBlock.Mode.class);
        for (var mode : com.redplanet.crash.EmergencyLightBlock.Mode.values()) {
            String lens = "emergency_light_" + switch (mode) {
                case WHITE -> "white";
                case RED -> "red";
                case PULSE_WHITE -> "white_pulse";
                case PULSE_RED -> "red_pulse";
            };
            models.put(mode, models().getBuilder(lens)
                    .parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("case", modBlock("console_casing"))
                    .texture("lens", modBlock(lens))
                    .texture("particle", modBlock(lens))
                    .element().from(4, 4, 14).to(12, 12, 16)
                    .allFaces((face, f) -> f.texture("#case")).end()
                    .element().from(5, 5, 13).to(11, 11, 14)
                    .allFaces((face, f) -> f.texture("#lens").uvs(5, 5, 11, face.getAxis() == Direction.Axis.Z ? 11 : 6)).end()
                    .element().from(4.5F, 7.5F, 12.5F).to(11.5F, 8.5F, 14)
                    .allFaces((face, f) -> f.texture("#case")).end());
        }
        getVariantBuilder(block).forAllStates(state -> {
            Direction facing = state.getValue(com.redplanet.crash.EmergencyLightBlock.FACING);
            int x = facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0;
            int y = switch (facing) {
                case SOUTH -> 180;
                case EAST -> 90;
                case WEST -> 270;
                default -> 0;
            };
            return ConfiguredModel.builder()
                    .modelFile(models.get(state.getValue(com.redplanet.crash.EmergencyLightBlock.MODE)))
                    .rotationX(x).rotationY(y).build();
        });
        itemModels().withExistingParent(name(block), modLoc("block/emergency_light_red"));
    }

    /** A floor layer turned onto the face it was put against: up is the floor, down the ceiling. */
    private void layer(Block block, ModelFile model) {
        getVariantBuilder(block).forAllStates(state -> {
            Direction facing = state.getValue(com.redplanet.crash.FloorDebrisBlock.FACING);
            int x = switch (facing) {
                case UP -> 0;
                case DOWN -> 180;
                default -> 90;
            };
            int y = switch (facing) {
                case SOUTH -> 180;
                case EAST -> 90;
                case WEST -> 270;
                default -> 0;
            };
            return ConfiguredModel.builder().modelFile(model).rotationX(x).rotationY(y).build();
        });
        itemFromBlockModel(block);
    }

    /** One box, all six faces the same texture, from the given pixels. */
    private ModelFile boxModel(String name, double x1, double y1, double z1, double x2, double y2, double z2, String texture) {
        return models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlock(texture))
                .texture("all", modBlock(texture))
                .element().from((float) x1, (float) y1, (float) z1).to((float) x2, (float) y2, (float) z2)
                .allFaces((face, f) -> f.texture("#all")).end();
    }

    /**
     * The trimmed panel: banded sides, plain top and bottom, with the band along the bottom edge. The
     * blockstate turns it so the band runs along whichever edge {@code facing} names: flipped end over
     * end for the ceiling line, tipped onto its side for an upright trim.
     */
    private void trimPanel() {
        Block block = RedPlanetBlocks.HABITAT_WALL_PANEL_TRIM.get();
        ResourceLocation side = modBlock("habitat_wall_panel_trim");
        ResourceLocation end = modBlock("habitat_wall_panel");
        ModelFile model = models().cube(name(block), end, end, side, side, side, side).texture("particle", side);
        getVariantBuilder(block).forAllStates(state -> {
            Direction band = state.getValue(com.redplanet.block.TrimPanelBlock.FACING);
            int x = switch (band) {
                case DOWN -> 0;
                case UP -> 180;
                default -> 90;
            };
            int y = switch (band) {
                case NORTH -> 180;
                case WEST -> 90;
                case EAST -> 270;
                default -> 0;
            };
            return ConfiguredModel.builder().modelFile(model).rotationX(x).rotationY(y).build();
        });
        itemFromBlockModel(block);
    }

    private void solidCube(DeferredBlock<? extends Block> block) {
        simpleBlockWithItem(block.get(), cubeAll(block.get()));
    }

    /**
     * A suit piece's item model, with an override to a cracked texture when it is broken. The
     * {@code redplanet:broken} predicate is registered on the client in {@code RedPlanetClient}.
     */
    private void suitPiece(net.minecraft.world.item.Item item) {
        String name = BuiltInRegistries.ITEM.getKey(item).getPath();
        ModelFile broken = itemModels().withExistingParent(name + "_broken", "item/generated")
                .texture("layer0", RedPlanet.id("item/" + name + "_broken"));
        itemModels().basicItem(item)
                .override().predicate(RedPlanet.id("broken"), 1.0F).model(broken).end();
    }

    private void seeThroughCube(DeferredBlock<? extends Block> block, String renderType) {
        ModelFile model = models()
                .cubeAll(name(block.get()), blockTexture(block.get()))
                .renderType(renderType);
        simpleBlockWithItem(block.get(), model);
    }

    /**
     * The hull frame as real beams instead of a pane.
     *
     * <p>A vanilla pane is one plane 2px thick with the lattice painted on it, so every cross-bar is
     * paint: seen from above or at an angle it has no top, and a connected run looks flat. The only
     * genuine 3D part was the centre post, which is why a lone frame looked right and a connected
     * one did not.
     *
     * <p>Here every rib and bar is a box with all six faces, laid out where the old texture drew
     * them: the centre post, an outer rib at each quarter of the block (2-4 and 12-14), and two
     * cross-bars (3-5 and 11-13 up). Same face-on look, solid from every angle.
     *
     * <p>Still driven by the pane multipart blockstate, so connection logic is vanilla's. The
     * "noside" parts — vanilla's flat filler for an unconnected side of the post — have nothing to
     * do once the post is a solid column, so they are empty models.
     */
    private void hullFrame() {
        IronBarsBlock frame = RedPlanetBlocks.HULL_FRAME.get();
        ResourceLocation metal = modBlock("hull_frame_edge");

        ModelFile post = beams("hull_frame_post", metal,
                new float[] {7, 0, 7, 9, 16, 9});

        // The arm toward north (z 0 to the post). The blockstate rotates it for east.
        ModelFile side = beams("hull_frame_side", metal,
                new float[] {7, 0, 2, 9, 16, 4},
                new float[] {7, 3, 0, 9, 5, 7},
                new float[] {7, 11, 0, 9, 13, 7});

        // The arm toward south (post to z 16). Rotated for west.
        ModelFile sideAlt = beams("hull_frame_side_alt", metal,
                new float[] {7, 0, 12, 9, 16, 14},
                new float[] {7, 3, 9, 9, 5, 16},
                new float[] {7, 11, 9, 9, 13, 16});

        ModelFile noSide = models().getBuilder("hull_frame_noside").texture("particle", metal);
        ModelFile noSideAlt = models().getBuilder("hull_frame_noside_alt").texture("particle", metal);

        paneBlock(frame, post, side, sideAlt, noSide, noSideAlt);
    }

    /**
     * The cryo bunk: a low metal frame, a padded mattress running through both halves, and a console
     * headboard at the head end.
     *
     * <p>Modelled facing north — a bed's FACING points from the foot to the head, so the head half's
     * headboard sits at its north edge — and rotated for the other directions. OCCUPIED changes
     * nothing visible, so it is ignored.
     */
    private void cryoBunk() {
        CryoBunkBlock bunk = RedPlanetBlocks.CRYO_BUNK.get();
        ResourceLocation frame = modBlock("hull_plating");
        ResourceLocation padding = modBlock("cryo_padding");
        ResourceLocation panel = modBlock("cryo_panel");

        ModelFile head = texturedBoxes("cryo_bunk_head", frame,
                new Box(new float[] {0, 0, 0, 16, 4, 16}, "frame"),
                new Box(new float[] {1, 4, 3, 15, 8, 16}, "padding"),
                new Box(new float[] {0, 4, 0, 16, 13, 3}, "panel"))
                .texture("frame", frame).texture("padding", padding).texture("panel", panel);

        ModelFile foot = texturedBoxes("cryo_bunk_foot", frame,
                new Box(new float[] {0, 0, 0, 16, 4, 16}, "frame"),
                new Box(new float[] {1, 4, 0, 15, 8, 15}, "padding"),
                new Box(new float[] {0, 4, 15, 16, 6, 16}, "frame"))
                .texture("frame", frame).texture("padding", padding).texture("panel", panel);

        getVariantBuilder(bunk).forAllStatesExcept(state -> {
            ModelFile model = state.getValue(BedBlock.PART) == BedPart.HEAD ? head : foot;
            int rotation = ((int) state.getValue(BedBlock.FACING).toYRot() + 180) % 360;
            return ConfiguredModel.builder().modelFile(model).rotationY(rotation).build();
        }, BedBlock.OCCUPIED);

        itemModels().withExistingParent("cryo_bunk", modLoc("block/cryo_bunk_head"));
    }

    /** One box of a multi-textured model: its bounds and which texture variable it uses. */
    private record Box(float[] bounds, String texture) {}

    /** Like {@link #beams}, but each box names its own texture variable. */
    private BlockModelBuilder texturedBoxes(String name, ResourceLocation particle, Box... boxes) {
        // Parent block/block for its display transforms: without them the item (the bunk uses its
        // head model) is drawn full block size when dropped or held.
        BlockModelBuilder model = models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", particle);
        for (Box box : boxes) {
            float[] b = box.bounds();
            var element = model.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5]);
            for (Direction face : Direction.values()) {
                var faceBuilder = element.face(face).texture("#" + box.texture());
                if (face == Direction.DOWN && b[1] == 0.0F) {
                    faceBuilder.cullface(Direction.DOWN);
                }
                faceBuilder.end();
            }
            element.end();
        }
        return model;
    }

    /**
     * A model made of solid boxes, each {@code {x1, y1, z1, x2, y2, z2}} in model units. Faces lying
     * on the block boundary get the matching {@code cullface}, so they are dropped against a solid
     * neighbour or against the next frame's touching beam end.
     */
    private ModelFile beams(String name, ResourceLocation texture, float[]... boxes) {
        BlockModelBuilder model = models()
                .getBuilder(name)
                .texture("metal", texture)
                .texture("particle", texture);

        for (float[] box : boxes) {
            var element = model.element().from(box[0], box[1], box[2]).to(box[3], box[4], box[5]);
            for (Direction face : Direction.values()) {
                int axis = face.getAxis().ordinal();
                boolean onBoundary = face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                        ? box[axis + 3] == 16.0F
                        : box[axis] == 0.0F;
                var faceBuilder = element.face(face).texture("#metal");
                if (onBoundary) {
                    faceBuilder.cullface(face);
                }
                faceBuilder.end();
            }
            element.end();
        }
        return model;
    }

    /** How thick each shell plate is, in model units (1/16 of a block). */
    private static final float SHELL = 0.2F;

    /**
     * A cube you can see the inside of.
     *
     * <p>Built as six thin plates rather than one cube. A cube element's six faces all point
     * outwards, and a quad's back is culled, so looking through a hole in a cutout texture shows
     * nothing — you see straight past the block. Each plate here carries two faces: the outer one,
     * culled against its neighbour as usual, and an inner one with no cullface, which is what you
     * actually see through the tear.
     */
    private ModelFile hollowCube(Block block, String renderType) {
        ResourceLocation texture = blockTexture(block);
        BlockModelBuilder model = models()
                .getBuilder(name(block))
                // block/block carries the display transforms. Without a parent the item had none, and a
                // dropped torn plate lay on the ground at full block size (issues.md).
                .parent(models().getExistingFile(mcLoc("block/block")))
                .renderType(renderType)
                .texture("all", texture)
                .texture("particle", texture);

        for (Direction face : Direction.values()) {
            addShellPlate(model, face);
        }
        return model;
    }

    /** One wall of the shell: a thin slab against {@code outward}, faced on both sides. */
    private void addShellPlate(BlockModelBuilder model, Direction outward) {
        float lo = 0.0F;
        float hi = 16.0F;

        // The plate hugs the face it belongs to; the other two axes span the whole block.
        float[] from = {lo, lo, lo};
        float[] to = {hi, hi, hi};
        int axis = outward.getAxis().ordinal();
        if (outward.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            from[axis] = hi - SHELL;
        } else {
            to[axis] = lo + SHELL;
        }

        model.element()
                .from(from[0], from[1], from[2])
                .to(to[0], to[1], to[2])
                // Outer skin: culled against a neighbouring solid block, like any normal face.
                .face(outward)
                .texture("#all")
                .uvs(0, 0, 16, 16)
                .cullface(outward)
                .end()
                // Inner skin: never culled, or there is nothing to see from inside.
                .face(outward.getOpposite())
                .texture("#all")
                .uvs(0, 0, 16, 16)
                .end()
                .end();
    }

    /** A squat base with a lamp on a short mast. */
    private ModelFile landingBeacon(String name, String lamp) {
        var base = modBlock("landing_beacon_base");
        var top = modBlock("landing_beacon_top");
        return models().withExistingParent(name, "block/block")
                .texture("particle", base).texture("base", base).texture("top", top).texture("lamp", modBlock(lamp))
                .element().from(2, 0, 2).to(14, 4, 14).allFaces((side, face) -> face
                        .texture(side == net.minecraft.core.Direction.UP ? "#top" : "#base")).end()
                .element().from(7, 4, 7).to(9, 6, 9).allFaces((side, face) -> face.texture("#base")).end()
                .element().from(6, 6, 6).to(10, 11, 10).shade(false).allFaces((side, face) -> face.uvs(0, 0, 16, 16)
                        .texture("#lamp")).end();
    }

    /**
     * An item with live text on a screen in its art: a {@code builtin/entity} model, so LcdItemRenderer
     * draws it, held like any flat item; and the flat model itself as {@code item/<name>_base}.
     */
    private void lcdItem(net.minecraft.world.item.Item item) {
        String name = BuiltInRegistries.ITEM.getKey(item).getPath();
        itemModels().withExistingParent(name + "_base", mcLoc("item/generated"))
                .texture("layer0", modLoc("item/" + name));
        itemModels().getBuilder(name)
                .parent(new ModelFile.UncheckedModelFile(mcLoc("builtin/entity")))
                .guiLight(net.minecraft.client.renderer.block.model.BlockModel.GuiLight.FRONT)
                .texture("particle", modLoc("item/" + name))
                .transforms()
                .transform(net.minecraft.world.item.ItemDisplayContext.GROUND)
                        .translation(0, 2, 0).scale(0.5F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.HEAD)
                        .rotation(0, 180, 0).translation(0, 13, 7).scale(1).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                        .translation(0, 3, 1).scale(0.55F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                        .rotation(0, -90, 25).translation(1.13F, 3.2F, 1.13F).scale(0.68F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIXED)
                        .rotation(0, 180, 0).scale(1).end()
                .end();
    }

    private void itemFromBlockModel(Block block) {
        itemModels().withExistingParent(name(block), modLoc("block/" + name(block)));
    }

    private ResourceLocation modBlock(String textureName) {
        return modLoc("block/" + textureName);
    }

    /** The block's registry path. BlockStateProvider has its own {@code key}, but it is private. */
    private String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    /**
     * A quarter of the 2x2 pad, drawn as its north-west block: the hazard edge and the side faces on the
     * north and west, the inner edges open to the next quarter.
     */
    private ModelFile chargingPadCorner(String name, String top) {
        return models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlock("charging_pad_side"))
                .texture("top", modBlock(top))
                .texture("side", modBlock("charging_pad_side"))
                .element().from(0, 0, 0).to(16, 3, 16)
                .face(Direction.UP).texture("#top").end()
                .face(Direction.DOWN).texture("#side").cullface(Direction.DOWN).end()
                .face(Direction.NORTH).texture("#side").uvs(0, 13, 16, 16).cullface(Direction.NORTH).end()
                .face(Direction.WEST).texture("#side").uvs(0, 13, 16, 16).cullface(Direction.WEST).end()
                .end();
    }

    private ModelFile chargingPad(String name, String top) {
        return models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlock("charging_pad_side"))
                .texture("top", modBlock(top))
                .texture("side", modBlock("charging_pad_side"))
                .texture("bottom", modBlock("charging_pad_side"))
                .element().from(0, 0, 0).to(16, 3, 16)
                .face(Direction.UP).texture("#top").end()
                .face(Direction.DOWN).texture("#bottom").cullface(Direction.DOWN).end()
                .face(Direction.NORTH).texture("#side").uvs(0, 13, 16, 16).cullface(Direction.NORTH).end()
                .face(Direction.SOUTH).texture("#side").uvs(0, 13, 16, 16).cullface(Direction.SOUTH).end()
                .face(Direction.EAST).texture("#side").uvs(0, 13, 16, 16).cullface(Direction.EAST).end()
                .face(Direction.WEST).texture("#side").uvs(0, 13, 16, 16).cullface(Direction.WEST).end()
                .end();
    }
}
