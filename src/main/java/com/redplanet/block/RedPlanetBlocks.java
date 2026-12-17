package com.redplanet.block;

import com.redplanet.RedPlanet;
import com.redplanet.crash.BlackBoxRecorderBlock;
import com.redplanet.crash.CrashDecorBlock;
import com.redplanet.crash.DamagedAirlockDoorBlock;
import com.redplanet.crash.EmergencyOxygenTankBlock;
import com.redplanet.crash.FloorDebrisBlock;
import com.redplanet.crash.OxygenLeakVentBlock;
import com.redplanet.crash.SparkingWireBlock;
import com.redplanet.habitat.VentBlock;
import com.redplanet.machine.BrokenRtgBlock;
import com.redplanet.machine.ChargeControllerBlock;
import com.redplanet.machine.ResistorBlock;
import com.redplanet.machine.LampBlock;
import com.redplanet.machine.OxygenGeneratorBlock;
import com.redplanet.machine.RtgBlock;
import com.redplanet.machine.SolarPanelBlock;
import com.redplanet.machine.battery.BatteryBlock;
import com.redplanet.machine.battery.BatteryItem;
import com.redplanet.machine.fabricator.FabricatorBlock;
import com.redplanet.machine.recycler.RecyclerBlock;
import com.redplanet.power.CableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Function;

/**
 * The blocks of the crashed ship and the ground it came down on.
 *
 * <p>Two grades of hull, so a player can read a wall at a glance: intact plating that holds air, and
 * damaged pieces that do not. Everything damaged goes in {@link com.redplanet.RedPlanetTags#LEAKS_AIR},
 * which is what turns "find the breach" into gameplay rather than decoration.
 */
public final class RedPlanetBlocks {
    private RedPlanetBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RedPlanet.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RedPlanet.MOD_ID);

    // --- Property presets, so the set stays coherent ---

    /** Intact ship structure: slow to break by hand, needs a real tool, rings like metal. */
    private static BlockBehaviour.Properties hull() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
    }

    /** Wreckage: the same material, already half destroyed, so it gives up faster. */
    private static BlockBehaviour.Properties damagedHull() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(2.0F, 4.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .noOcclusion();
    }

    // --- Hull ---

    public static final DeferredBlock<Block> HULL_PLATING = registerBlock("hull_plating", Block::new, hull());
    public static final DeferredBlock<StairBlock> HULL_PLATING_STAIRS = registerStairs("hull_plating_stairs", HULL_PLATING, hull());
    public static final DeferredBlock<SlabBlock> HULL_PLATING_SLAB = registerBlock("hull_plating_slab", SlabBlock::new, hull());
    public static final DeferredBlock<WallBlock> HULL_PLATING_WALL = registerBlock("hull_plating_wall", WallBlock::new, hull().forceSolidOn());

    public static final DeferredBlock<Block> SCORCHED_HULL_PLATING =
            registerBlock("scorched_hull_plating", Block::new, hull().mapColor(MapColor.COLOR_GRAY));
    public static final DeferredBlock<StairBlock> SCORCHED_HULL_PLATING_STAIRS =
            registerStairs("scorched_hull_plating_stairs", SCORCHED_HULL_PLATING, hull().mapColor(MapColor.COLOR_GRAY));
    public static final DeferredBlock<SlabBlock> SCORCHED_HULL_PLATING_SLAB =
            registerBlock("scorched_hull_plating_slab", SlabBlock::new, hull().mapColor(MapColor.COLOR_GRAY));
    public static final DeferredBlock<WallBlock> SCORCHED_HULL_PLATING_WALL =
            registerBlock("scorched_hull_plating_wall", WallBlock::new, hull().mapColor(MapColor.COLOR_GRAY).forceSolidOn());

    /** A plate ripped clean through. Still a block you can stand on; it just will not hold air. */
    public static final DeferredBlock<Block> TORN_HULL_PLATING =
            registerBlock("torn_hull_plating", Block::new, damagedHull());

    /** Exposed structural ribs. Open to the void, and climbable — a ladder out of the wreck. */
    public static final DeferredBlock<HullFrameBlock> HULL_FRAME =
            registerBlock("hull_frame", HullFrameBlock::new, damagedHull());

    /** The structural grade: interior dividers and the airlock surround. Iron tools and up. */
    public static final DeferredBlock<Block> REINFORCED_BULKHEAD = registerBlock(
            "reinforced_bulkhead",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(5.0F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK));

    /** Spiderwebbed glass. Breaks easily, and lets the atmosphere straight out. */
    public static final DeferredBlock<TransparentBlock> CRACKED_VIEWPORT = registerBlock(
            "cracked_viewport",
            // Glass's own class: it skips the face between two viewports, so a wall of them reads
            // as one pane rather than showing every internal face through the translucency.
            TransparentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE)
                    .strength(0.5F, 0.5F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn(RedPlanetBlocks::never)
                    .isRedstoneConductor(RedPlanetBlocks::never)
                    .isSuffocating(RedPlanetBlocks::never)
                    .isViewBlocking(RedPlanetBlocks::never));

    /**
     * A grille that lets air through while open, so one generator can feed rooms either side of a
     * closed door. Use it, or give it a redstone signal, to shut it.
     */
    public static final DeferredBlock<VentBlock> VENT = registerBlock(
            "vent",
            VentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /**
     * The ship's pressure door. Opens by hand; shut, it holds air like a wall, and open it lets air
     * through, so two in a row are an airlock.
     */
    public static final DeferredBlock<ShipDoorBlock> SHIP_DOOR = BLOCKS.registerBlock(
            "ship_door",
            ShipDoorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(4.0F, 9.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    static {
        ITEMS.register("ship_door", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                SHIP_DOOR.get(), new Item.Properties()));
    }

    /** A ship door that will not open while the air on its two sides differs: for proper airlocks. */
    public static final DeferredBlock<PressureDoorBlock> PRESSURE_DOOR = BLOCKS.registerBlock(
            "pressure_door",
            PressureDoorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(4.0F, 9.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    static {
        ITEMS.register("pressure_door", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                PRESSURE_DOOR.get(), new Item.Properties()));
    }

    /**
     * The bulkhead viewport: the ship door with a real window in its upper half, so you can see who is
     * in the airlock before you open it. Holds air like any door.
     */
    public static final DeferredBlock<ShipDoorBlock> BULKHEAD_VIEWPORT = BLOCKS.registerBlock(
            "bulkhead_viewport",
            ShipDoorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(4.0F, 9.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    /** A door that slides sideways into the wall with a whoosh. See {@link PneumaticDoorBlock}. */
    public static final DeferredBlock<PneumaticDoorBlock> PNEUMATIC_DOOR = BLOCKS.registerBlock(
            "pneumatic_door", PneumaticDoorBlock::new, pneumaticDoor());

    /** The pneumatic door with a small window in its upper half. */
    public static final DeferredBlock<PneumaticDoorBlock> PNEUMATIC_VIEWPORT = BLOCKS.registerBlock(
            "pneumatic_viewport", PneumaticDoorBlock::new, pneumaticDoor());

    static {
        ITEMS.register("bulkhead_viewport", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                BULKHEAD_VIEWPORT.get(), new Item.Properties()));
        ITEMS.register("pneumatic_door", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                PNEUMATIC_DOOR.get(), new Item.Properties()));
        ITEMS.register("pneumatic_viewport", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                PNEUMATIC_VIEWPORT.get(), new Item.Properties()));
    }

    private static BlockBehaviour.Properties pneumaticDoor() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    /** Pumps an airlock down or fills it at the press of a panel. See {@link com.redplanet.habitat.AirlockControllerBlock}. */
    public static final DeferredBlock<com.redplanet.habitat.AirlockControllerBlock> AIRLOCK_CONTROLLER = registerBlock(
            "airlock_controller",
            com.redplanet.habitat.AirlockControllerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5F, 6.0F)
                    .noOcclusion()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.redplanet.habitat.AirlockControllerBlock.STATUS)
                            == com.redplanet.habitat.AirlockControllerBlock.Status.NONE ? 0 : 4));

    /** A hand-sized scanner that gives a redstone pulse when touched: a button, in this ship's style. */
    public static final DeferredBlock<PalmReaderBlock> PALM_READER = registerBlock(
            "palm_reader",
            PalmReaderBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5F, 6.0F)
                    .noCollission()
                    .sound(SoundType.METAL)
                    .pushReaction(PushReaction.DESTROY));

    /**
     * The wall air monitor: a thin panel with a screen showing the air in front of it, and a redstone
     * signal on a reading. Air passes through it, so it never seals a gap.
     */
    public static final DeferredBlock<com.redplanet.habitat.AirMonitorBlock> AIR_MONITOR = registerBlock(
            "air_monitor",
            com.redplanet.habitat.AirMonitorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5F, 6.0F)
                    .noOcclusion()
                    .sound(SoundType.METAL));

    /** Scrubs CO2 from the rooms it touches, wearing down a filter. Needs no power. */
    public static final DeferredBlock<com.redplanet.habitat.Co2ScrubberBlock> CO2_SCRUBBER = registerBlock(
            "co2_scrubber",
            com.redplanet.habitat.Co2ScrubberBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Carries air from oxygen generators to supply vents. Holds air back like a wall, so it can pass through one. */
    public static final DeferredBlock<com.redplanet.habitat.DuctBlock> DUCT = registerBlock(
            "duct",
            com.redplanet.habitat.DuctBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5F, 6.0F)
                    .noOcclusion()
                    .sound(SoundType.METAL));

    /** A full block of wall with a duct through it, for bringing a duct run through a habitat wall. */
    public static final DeferredBlock<com.redplanet.habitat.SealedDuctBlock> SEALED_DUCT = registerBlock(
            "sealed_duct",
            com.redplanet.habitat.SealedDuctBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Lets air from a duct out into the room its grille faces. */
    public static final DeferredBlock<com.redplanet.habitat.SupplyVentBlock> SUPPLY_VENT = registerBlock(
            "supply_vent",
            com.redplanet.habitat.SupplyVentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.redplanet.habitat.SupplyVentBlock.STATUS)
                            == com.redplanet.habitat.SupplyVentBlock.Status.IDLE ? 0 : 3));

    /** Stores spare air, lets it out into a room quickly, or pumps a room out into itself. */
    public static final DeferredBlock<com.redplanet.habitat.StorageTankBlock> STORAGE_TANK = registerBlock(
            "storage_tank",
            com.redplanet.habitat.StorageTankBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.redplanet.habitat.StorageTankBlock.ACTION)
                            == com.redplanet.habitat.StorageTankBlock.Action.IDLE ? 0 : 3));

    /** A one-block pressure tank for hydrogen, and nothing else. See {@link com.redplanet.habitat.GasTankBlock}. */
    public static final DeferredBlock<com.redplanet.habitat.GasTankBlock> HYDROGEN_TANK = registerBlock(
            "hydrogen_tank",
            properties -> new com.redplanet.habitat.GasTankBlock(com.redplanet.gas.Gas.H2, properties),
            gasTank());

    /** A one-block pressure tank for methane, and nothing else. */
    public static final DeferredBlock<com.redplanet.habitat.GasTankBlock> METHANE_TANK = registerBlock(
            "methane_tank",
            properties -> new com.redplanet.habitat.GasTankBlock(com.redplanet.gas.Gas.CH4, properties),
            gasTank());

    // --- Rocket fuel ---

    /** A big tank of methane for a rocket: one full tier 1 load. See {@link com.redplanet.habitat.GasTankBlock}. */
    public static final DeferredBlock<com.redplanet.habitat.GasTankBlock> METHANE_PROPELLANT_TANK = registerBlock(
            "methane_propellant_tank",
            properties -> new com.redplanet.habitat.GasTankBlock(com.redplanet.gas.Gas.CH4,
                    com.redplanet.Tuning.METHANE_PROPELLANT_TANK_CAPACITY, properties),
            gasTank());

    /** A big tank of pure oxygen for a rocket. It joins air ducts but takes no CO2. */
    public static final DeferredBlock<com.redplanet.habitat.GasTankBlock> OXYGEN_PROPELLANT_TANK = registerBlock(
            "oxygen_propellant_tank",
            properties -> new com.redplanet.habitat.GasTankBlock(com.redplanet.gas.Gas.O2,
                    com.redplanet.Tuning.OXYGEN_PROPELLANT_TANK_CAPACITY, properties),
            gasTank());

    /** Moves methane and oxygen from the tanks beside it into a rocket, in the burn ratio. */
    public static final DeferredBlock<com.redplanet.rocket.FuelLoaderBlock> FUEL_LOADER = registerBlock(
            "fuel_loader",
            com.redplanet.rocket.FuelLoaderBlock::new,
            gasTank().lightLevel(state -> state.getValue(com.redplanet.rocket.FuelLoaderBlock.LOADING) ? 5 : 0));

    /** Creative only: a rocket's tanks with no rocket, to test a fuel loader on. */
    public static final DeferredBlock<com.redplanet.rocket.PropellantTestStandBlock> PROPELLANT_TEST_STAND = registerBlock(
            "propellant_test_stand",
            com.redplanet.rocket.PropellantTestStandBlock::new,
            gasTank());

    // --- Astrogation Mainframe (R3) ---

    /** The mainframe's shell: every edge and corner of the 6x6x6 frame, and any face position. */
    public static final DeferredBlock<Block> MAINFRAME_CASING = registerBlock("mainframe_casing", Block::new, gasTank());

    /** A face position you can see the racks through. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> MAINFRAME_GLASS = registerBlock(
            "mainframe_glass",
            net.minecraft.world.level.block.TransparentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    /** The mainframe's screen and controls: exactly one per frame. */
    public static final DeferredBlock<com.redplanet.mainframe.MainframeTerminalBlock> MAINFRAME_TERMINAL = registerBlock(
            "mainframe_terminal",
            com.redplanet.mainframe.MainframeTerminalBlock::new,
            gasTank().lightLevel(state -> state.getValue(com.redplanet.mainframe.MainframeTerminalBlock.FORMED) ? 7 : 0));

    /** Takes FE from cables on any side for the mainframe. */
    public static final DeferredBlock<com.redplanet.mainframe.MainframePortBlock> MAINFRAME_POWER_PORT = registerBlock(
            "mainframe_power_port",
            com.redplanet.mainframe.MainframePortBlock::new,
            gasTank().lightLevel(state -> state.getValue(com.redplanet.mainframe.MainframePortBlock.FORMED) ? 4 : 0));

    // --- Launch pad (R3) ---

    /** Blast-proof pad block: a 3x3 of them is a launch pad. Any one can hold a course plot. */
    public static final DeferredBlock<com.redplanet.rocket.LaunchPadBlock> LAUNCH_PAD = registerBlock("launch_pad",
            com.redplanet.rocket.LaunchPadBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(5.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Rockets from other worlds come down by it, on the pad beside it or on flat ground. */
    public static final DeferredBlock<com.redplanet.rocket.LandingBeaconBlock> LANDING_BEACON = registerBlock(
            "landing_beacon",
            com.redplanet.rocket.LandingBeaconBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(2.0F, 1200.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(com.redplanet.rocket.LandingBeaconBlock.POWERED) ? 0 : 9));

    // --- Water ---

    /** Carries water between tanks and machines. Its water boils away where it runs outside a pressurised room. */
    public static final DeferredBlock<com.redplanet.fluid.FluidPipeBlock> FLUID_PIPE = registerBlock(
            "fluid_pipe",
            com.redplanet.fluid.FluidPipeBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5F, 6.0F)
                    .noOcclusion()
                    .sound(SoundType.COPPER));

    /** A full block of lagged wall with a fluid pipe through it: its water never boils. */
    public static final DeferredBlock<com.redplanet.fluid.SealedFluidPipeBlock> SEALED_FLUID_PIPE = registerBlock(
            "sealed_fluid_pipe",
            com.redplanet.fluid.SealedFluidPipeBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Melts ice, snow and permafrost into water. */
    public static final DeferredBlock<com.redplanet.machine.water.IceMelterBlock> ICE_MELTER = registerBlock(
            "ice_melter",
            com.redplanet.machine.water.IceMelterBlock::new,
            waterMachine(0));

    /** Splits water into oxygen and hydrogen. */
    public static final DeferredBlock<com.redplanet.machine.water.ElectrolyzerBlock> ELECTROLYZER = registerBlock(
            "electrolyzer",
            com.redplanet.machine.water.ElectrolyzerBlock::new,
            waterMachine(5));

    /** Hydrogen and CO2 into methane and water. */
    public static final DeferredBlock<com.redplanet.machine.water.SabatierReactorBlock> SABATIER_REACTOR = registerBlock(
            "sabatier_reactor",
            com.redplanet.machine.water.SabatierReactorBlock::new,
            waterMachine(4));

    /** Burns methane for power. */
    public static final DeferredBlock<com.redplanet.machine.MethaneGeneratorBlock> METHANE_GENERATOR = registerBlock(
            "methane_generator",
            com.redplanet.machine.MethaneGeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.redplanet.machine.MethaneGeneratorBlock.LIT) ? 7 : 0));

    /** A glowing tank of algae: eats a room's CO2, gives back air, grows food. */
    public static final DeferredBlock<com.redplanet.machine.water.AlgaeBioreactorBlock> ALGAE_BIOREACTOR = registerBlock(
            "algae_bioreactor",
            com.redplanet.machine.water.AlgaeBioreactorBlock::new,
            waterMachine(7));

    private static BlockBehaviour.Properties waterMachine(int light) {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .lightLevel(state -> state.getValue(com.redplanet.machine.water.WaterMachineBlock.WORKING) ? light : 0);
    }

    private static BlockBehaviour.Properties gasTank() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
    }

    /**
     * Gas trapped in a sealed cave: an air block that marks the cave as pressurised until something
     * breaks in. No item. See {@link com.redplanet.worldgen.SealedCaveFeature} and
     * {@code habitat.CavePockets}.
     */
    public static final DeferredBlock<net.minecraft.world.level.block.AirBlock> TRAPPED_GAS = BLOCKS.registerBlock(
            "trapped_gas",
            net.minecraft.world.level.block.AirBlock::new,
            BlockBehaviour.Properties.of().replaceable().noCollission().noLootTable().air());

    // --- Interior ---

    /** Crew quarters: sleep here to set your respawn point. Holds two blocks, like a bed. */
    public static final DeferredBlock<CryoBunkBlock> CRYO_BUNK = BLOCKS.registerBlock(
            "cryo_bunk",
            CryoBunkBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(2.0F, 2.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    // Beds break rather than get shoved by pistons; half a bed would be nonsense.
                    .pushReaction(PushReaction.DESTROY));

    static {
        // A BedItem, not the generic block item: it stacks to one, like a bed.
        ITEMS.register("cryo_bunk", () -> new BedItem(CRYO_BUNK.get(), new Item.Properties().stacksTo(1)));
    }

    /** The ship's storage. Starts the game holding your kit; after that it is just a locker. */
    public static final DeferredBlock<SupplyLockerBlock> SUPPLY_LOCKER = registerBlock(
            "supply_locker",
            SupplyLockerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(2.5F, 2.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    // --- Machines ---

    /** Salvaged from the wreck: a small trickle of power, forever. */
    public static final DeferredBlock<RtgBlock> RTG = registerBlock(
            "rtg",
            RtgBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    // A faint glow, so it reads as live even in the dark.
                    .lightLevel(state -> 3));

    /**
     * A full RTG (R5): built new, or a salvaged one refurbished, with a uranium pellet from Vanguard.
     * {@link com.redplanet.Tuning#URANIUM_RTG_OUTPUT_PER_TICK} forever.
     */
    public static final DeferredBlock<RtgBlock> URANIUM_RTG = registerBlock(
            "uranium_rtg",
            RtgBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 6));

    /** The ship's RTG as the crash left it: dead until a wrench puts it right. */
    public static final DeferredBlock<BrokenRtgBlock> BROKEN_RTG = registerBlock(
            "broken_rtg",
            BrokenRtgBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Pressurises a sealed room while powered. Lights up when running. */
    public static final DeferredBlock<OxygenGeneratorBlock> OXYGEN_GENERATOR = registerBlock(
            "oxygen_generator",
            OxygenGeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(OxygenGeneratorBlock.ACTIVE) ? 7 : 0));

    /** Six O2 tanks kept full from a room, a generator or a storage tank; swaps a player's tanks for full ones. */
    public static final DeferredBlock<com.redplanet.machine.BottleFillerBlock> BOTTLE_FILLER = registerBlock(
            "bottle_filler",
            com.redplanet.machine.BottleFillerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** A little power in daylight under open sky. Thin, so it sits on a roof or the ground. */
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = registerBlock(
            "solar_panel",
            SolarPanelBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(1.5F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    /** The vehicle hangar's controller: builds, stores and charges rovers in the bay in front of it. */
    public static final DeferredBlock<com.redplanet.machine.hangar.HangarBlock> HANGAR_CONTROLLER = registerBlock(
            "hangar_controller",
            com.redplanet.machine.hangar.HangarBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 4));

    /** Bores a 3x3 shaft straight down under itself and keeps the ore. */
    public static final DeferredBlock<com.redplanet.machine.drill.DrillRigBlock> DRILL_RIG = registerBlock(
            "drill_rig",
            com.redplanet.machine.drill.DrillRigBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(com.redplanet.machine.drill.DrillRigBlock.ACTIVE) ? 6 : 2));

    /** The tier 2 solar panel: three times the output, and a dust shield. */
    public static final DeferredBlock<com.redplanet.machine.AdvancedSolarPanelBlock> ADVANCED_SOLAR_PANEL = registerBlock(
            "advanced_solar_panel",
            com.redplanet.machine.AdvancedSolarPanelBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    /** Smelts, presses and assembles on FE: the crafting table and furnace of a world with no wood. */
    public static final DeferredBlock<FabricatorBlock> FABRICATOR = registerBlock(
            "fabricator",
            FabricatorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(FabricatorBlock.ACTIVE) ? 5 : 0));

    /** Grinds regolith and rust cobblestone for their trace of iron: iron without a pickaxe. */
    public static final DeferredBlock<RecyclerBlock> RECYCLER = registerBlock(
            "recycler",
            RecyclerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(RecyclerBlock.ACTIVE) ? 3 : 0));

    /** An electric motor set on top of a recycler in place of its crank, so it runs from power. */
    public static final DeferredBlock<com.redplanet.machine.recycler.MotorDriveBlock> MOTOR_DRIVE = registerBlock(
            "motor_drive",
            com.redplanet.machine.recycler.MotorDriveBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    /**
     * The fabricator's tier 2: two blocks long, three times as fast, and only in a pressurized room
     * with coolant piped in.
     */
    public static final DeferredBlock<com.redplanet.machine.tier2.AssemblerBlock> ASSEMBLER = registerBlock(
            "assembler",
            com.redplanet.machine.tier2.AssemblerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(com.redplanet.machine.tier2.AssemblerBlock.ACTIVE) ? 7 : 2));

    /** A two-block bench where suit upgrades are fitted into space suit pieces. Needs power only. */
    public static final DeferredBlock<com.redplanet.machine.workbench.SuitWorkbenchBlock> SUIT_WORKBENCH = registerBlock(
            "suit_workbench",
            com.redplanet.machine.workbench.SuitWorkbenchBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 3));

    /** The recycler's tier 2: two blocks long, faster, and gets more metal out. */
    public static final DeferredBlock<com.redplanet.machine.tier2.MillBlock> RECLAMATION_MILL = registerBlock(
            "reclamation_mill",
            com.redplanet.machine.tier2.MillBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(com.redplanet.machine.tier2.MillBlock.ACTIVE) ? 6 : 2));

    /**
     * The bare iron casing every machine is built around. On its own
     * it is a plain block that holds air, so it builds walls as well as machines.
     */
    public static final DeferredBlock<Block> MACHINE_BLOCK = registerBlock(
            "machine_block",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    // --- Power ---

    /** Carries power between machines, batteries and solar panels. */
    public static final DeferredBlock<CableBlock> CABLE = registerBlock(
            "cable",
            CableBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(0.5F, 1.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    /** Carries ten times what iron cable does. Joins iron cable; a network carries what its weakest cable does. */
    public static final DeferredBlock<com.redplanet.power.CopperCableBlock> COPPER_CABLE = registerBlock(
            "copper_cable",
            com.redplanet.power.CopperCableBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(0.5F, 1.0F)
                    .sound(SoundType.COPPER)
                    .noOcclusion());

    /**
     * The sealed access panel: an airtight block with a socket through it. A cable, duct, fluid pipe or
     * signal wire used on it goes in, and the panel becomes the sealed block that carries it.
     */
    public static final DeferredBlock<SealedAccessPanelBlock> SEALED_ACCESS_PANEL = registerBlock(
            "sealed_access_panel",
            SealedAccessPanelBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /**
     * A sealed access panel with cable in it: airtight, carries power through its sides, each side
     * switchable with a wrench. Like the other sealed blocks it is only made by filling a panel.
     */
    public static final DeferredBlock<com.redplanet.power.SealedCableBlock> SEALED_CABLE = registerBlock(
            "sealed_cable",
            com.redplanet.power.SealedCableBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Redstone that never fades, however long the run. See {@link com.redplanet.power.SignalNetworks}. */
    public static final DeferredBlock<com.redplanet.power.SignalWireBlock> SIGNAL_WIRE = registerBlock(
            "signal_wire",
            com.redplanet.power.SignalWireBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(0.3F, 1.0F)
                    .sound(SoundType.COPPER)
                    .noOcclusion()
                    .isRedstoneConductor(RedPlanetBlocks::never));

    /** A full block of wall with signal wire through it: airtight, carries a signal through every face. */
    public static final DeferredBlock<com.redplanet.power.SealedSignalWireBlock> SEALED_SIGNAL_WIRE = registerBlock(
            "sealed_signal_wire",
            com.redplanet.power.SealedSignalWireBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .isRedstoneConductor(RedPlanetBlocks::never));

    /**
     * A frame to stand solar panels on, a block off the ground. A panel straight on regolith gathers
     * dust twice as fast; one on a scaffold does not. Under a panel it becomes the panel's post and
     * carries its power.
     */
    public static final DeferredBlock<com.redplanet.machine.SolarScaffoldBlock> SOLAR_SCAFFOLD = registerBlock(
            "solar_scaffold",
            com.redplanet.machine.SolarScaffoldBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(2.0F, 4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .isViewBlocking(RedPlanetBlocks::never)
                    .isSuffocating(RedPlanetBlocks::never));

    /**
     * A motor housing that goes under a solar panel and turns it to follow the sun, for a little more
     * power whenever it makes any.
     */
    public static final DeferredBlock<com.redplanet.machine.SolarTrackerBlock> SOLAR_TRACKER = registerBlock(
            "solar_tracker",
            com.redplanet.machine.SolarTrackerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(2.0F, 4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .isViewBlocking(RedPlanetBlocks::never)
                    .isSuffocating(RedPlanetBlocks::never));

    /**
     * Marks where it stands on the HUD of everyone in range, once it has a mast of hull frames; an
     * antenna dish on the mast reaches much further.
     */
    public static final DeferredBlock<com.redplanet.beacon.SignalBeaconBlock> SIGNAL_BEACON = registerBlock(
            "signal_beacon",
            com.redplanet.beacon.SignalBeaconBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 4)
                    .sound(SoundType.METAL));

    /** Caps a signal beacon's mast. */
    public static final DeferredBlock<com.redplanet.beacon.AntennaDishBlock> ANTENNA_DISH = registerBlock(
            "antenna_dish",
            com.redplanet.beacon.AntennaDishBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(2.0F, 4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    /** A load bank for testing: burns as many FE per tick as it is set to. */
    public static final DeferredBlock<ResistorBlock> RESISTOR = registerBlock(
            "resistor",
            ResistorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ResistorBlock.ACTIVE) ? 6 : 0));

    /** Stores power. Wears if solar panels overcharge it; a wrench repairs it. */
    public static final DeferredBlock<BatteryBlock> BATTERY = BLOCKS.registerBlock(
            "battery",
            BatteryBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    static {
        // Its own item: one to a stack, and it carries the battery's charge and health.
        ITEMS.register("battery", () -> new BatteryItem(BATTERY.get(), new Item.Properties()));
    }

    /** Between solar panels and a battery: passes on only what the battery has room for. */
    public static final DeferredBlock<ChargeControllerBlock> CHARGE_CONTROLLER = registerBlock(
            "charge_controller",
            ChargeControllerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ChargeControllerBlock.ACTIVE) ? 3 : 0));

    // --- A rover built by hand (RoverAssembly) ---

    /** A rover wheel; its item is the hangar's Rover Wheel too (RedPlanetItems.ROVER_WHEEL). */
    public static final DeferredBlock<com.redplanet.rover.RoverWheelBlock> ROVER_WHEEL = BLOCKS.registerBlock(
            "rover_wheel", com.redplanet.rover.RoverWheelBlock::small, roverPart());
    /** The large wheel: it climbs 2-block steps, if every wheel on the rover is one. */
    public static final DeferredBlock<com.redplanet.rover.RoverWheelBlock> LARGE_ROVER_WHEEL = registerBlock(
            "large_rover_wheel", com.redplanet.rover.RoverWheelBlock::large, roverPart());
    /** The control console, with the steering wheel; its item is the hangar's console too. */
    public static final DeferredBlock<com.redplanet.rover.RoverConsoleBlock> ROVER_CONSOLE = BLOCKS.registerBlock(
            "rover_console", com.redplanet.rover.RoverConsoleBlock::new, roverPart());
    public static final DeferredBlock<com.redplanet.rover.RoverSeatBlock> ROVER_SEAT = registerBlock(
            "rover_seat", com.redplanet.rover.RoverSeatBlock::new, roverPart().sound(SoundType.WOOL));

    private static BlockBehaviour.Properties roverPart() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .strength(1.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion();
    }

    /** The rover parks over it to charge and take on air. */
    public static final DeferredBlock<com.redplanet.rover.ChargingPadBlock> CHARGING_PAD = registerBlock(
            "charging_pad",
            com.redplanet.rover.ChargingPadBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.redplanet.rover.ChargingPadBlock.ACTIVE) ? 6 : 0));

    /** A prefab building kit: shows a blueprint's ghost and builds it from the blocks loaded into it. */
    public static final DeferredBlock<com.redplanet.prefab.PrefabKitBlock> PREFAB_KIT = BLOCKS.registerBlock(
            "prefab_kit",
            com.redplanet.prefab.PrefabKitBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK));

    static {
        ITEMS.register("prefab_kit", () -> new com.redplanet.prefab.PrefabKitItem(PREFAB_KIT.get(),
                new Item.Properties().stacksTo(16)));
    }

    /** Full light on a trickle of power. */
    public static final DeferredBlock<LampBlock> LAMP = registerBlock(
            "lamp",
            LampBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(LampBlock.LIT) ? 15 : 0));

    /** Warns before dust storms and meteor showers, and gives a redstone signal. */
    public static final DeferredBlock<com.redplanet.machine.WeatherStationBlock> WEATHER_STATION = registerBlock(
            "weather_station",
            com.redplanet.machine.WeatherStationBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Keeps the solar panels around it free of dust. */
    public static final DeferredBlock<com.redplanet.machine.PanelSweeperBlock> PANEL_SWEEPER = registerBlock(
            "panel_sweeper",
            com.redplanet.machine.PanelSweeperBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    // --- Light ---

    /** A torch with no fire: soft blue light, placed on floors and walls. */
    public static final DeferredBlock<GlowStickBlock> GLOW_STICK = BLOCKS.registerBlock(
            "glow_stick", GlowStickBlock::new, glowStick());

    /** The glow stick against a wall. Drops a glow stick; has no item of its own. */
    public static final DeferredBlock<GlowStickBlock.Wall> WALL_GLOW_STICK = BLOCKS.registerBlock(
            "wall_glow_stick", props -> new GlowStickBlock.Wall(props.dropsLike(GLOW_STICK.get())), glowStick());

    /** The light of a glow stick held in a hand: invisible, follows the holder. No item. */
    public static final DeferredBlock<HeldLightBlock> HELD_LIGHT = BLOCKS.registerBlock(
            "held_light", HeldLightBlock::new, BlockBehaviour.Properties.of()
                    .noCollission()
                    .noOcclusion()
                    .noLootTable()
                    .replaceable()
                    .instabreak()
                    .lightLevel(state -> state.getValue(HeldLightBlock.LEVEL))
                    .pushReaction(PushReaction.DESTROY));

    static {
        ITEMS.register("glow_stick", () -> new StandingAndWallBlockItem(
                GLOW_STICK.get(), WALL_GLOW_STICK.get(), new Item.Properties(), Direction.DOWN));
    }

    private static BlockBehaviour.Properties glowStick() {
        return BlockBehaviour.Properties.of()
                .noCollission()
                .instabreak()
                .lightLevel(state -> com.redplanet.Tuning.GLOW_STICK_LIGHT)
                .sound(SoundType.CANDLE)
                .pushReaction(PushReaction.DESTROY);
    }

    // --- Ground ---

    /**
     * The surface of the planet: fine, dry dust a few blocks deep.
     *
     * <p>Deliberately does not fall. The opening teaches you to dig in and seal a hole over your head
     * with what you dug out, and a sand-like block would drop straight back down on you.
     */
    public static final DeferredBlock<Block> REGOLITH = registerBlock(
            "regolith",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(0.5F, 0.5F)
                    .sound(SoundType.SAND));

    /**
     * Regolith rinsed with meltwater: the only ground on the planet that anything grows in. Made in
     * the fabricator; tilled with a hoe into farmland. See {@link HabitatSoilBlock}.
     */
    public static final DeferredBlock<HabitatSoilBlock> HABITAT_SOIL = registerBlock(
            "habitat_soil",
            HabitatSoilBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.5F)
                    .sound(SoundType.ROOTED_DIRT));

    /** The rock everything else sits on. Needs a pickaxe, like stone. */
    public static final DeferredBlock<Block> RUST_STONE = registerBlock(
            "rust_stone",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    // --- Vanguard (R5) ---

    /** Vanguard's dust: dark grey, fine, a couple of blocks deep over its rock. */
    public static final DeferredBlock<Block> VANGUARD_REGOLITH = registerBlock(
            "vanguard_regolith",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(0.5F, 0.5F)
                    .sound(SoundType.SAND));

    /** The moon's rock, all the way down. */
    public static final DeferredBlock<Block> VANGUARD_ROCK = registerBlock(
            "vanguard_rock",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    // --- Sentinel (R6) ---

    /**
     * Sentinel's dust: pale, deep and as fine as flour. Walking through it is slow
     * ({@link com.redplanet.Tuning#SENTINEL_DUST_SPEED}), and it holds no air.
     */
    public static final DeferredBlock<Block> SENTINEL_DUST = registerBlock(
            "sentinel_dust",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(0.4F, 0.4F)
                    .speedFactor(com.redplanet.Tuning.SENTINEL_DUST_SPEED)
                    .sound(SoundType.SAND));

    /** The rock under Sentinel's dust. */
    public static final DeferredBlock<Block> SENTINEL_ROCK = registerBlock(
            "sentinel_rock",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /** Tungsten ore, Sentinel's only, far down. Hard: needs an iron pickaxe, or the drill rig. */
    public static final DeferredBlock<Block> WOLFRAMITE_ORE = registerBlock(
            "wolframite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(5.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /** Nickel ore, Vanguard's only. Needs an iron pickaxe. */
    public static final DeferredBlock<Block> PENTLANDITE_ORE = registerBlock(
            "pentlandite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    /** Uranium ore: rare and deep, faintly green. Needs an iron pickaxe. */
    public static final DeferredBlock<Block> URANINITE_ORE = registerBlock(
            "uraninite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(3.5F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE)
                    .lightLevel(state -> 2));

    /** Hematite in Vanguard's rock, so ordinary iron work goes on there. Drops raw iron. */
    public static final DeferredBlock<Block> VANGUARD_HEMATITE_ORE = registerBlock(
            "vanguard_hematite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    /** Clay with a little water locked in it, just under Vanguard's dust: the ice melter gets some out. */
    public static final DeferredBlock<Block> HYDRATED_CLAY = registerBlock(
            "hydrated_clay",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.CLAY)
                    .strength(0.6F, 0.6F)
                    .sound(SoundType.GRAVEL));

    /**
     * Frozen CO2 from the floors of craters the sun never reaches. Placed in a sealed room it turns to
     * gas, a little at a time, which a Sabatier reactor touching that room takes in.
     */
    public static final DeferredBlock<com.redplanet.block.DryIceBlock> DRY_ICE = registerBlock(
            "dry_ice",
            com.redplanet.block.DryIceBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.5F, 0.5F)
                    .sound(SoundType.GLASS)
                    .randomTicks());

    // --- Ores ---

    /**
     * Iron, as the planet has it: hematite, which is what makes the ground red. Drops vanilla raw iron
     * and is tagged {@code c:ores/iron}, so other mods' ore processing treats it as iron ore.
     */
    public static final DeferredBlock<Block> HEMATITE_ORE = registerBlock(
            "hematite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /** Titanium ore. Rarer and deeper than hematite, and needs an iron pickaxe. */
    /** Bauxite: aluminium ore, found high up inside the mesas. */
    public static final DeferredBlock<Block> BAUXITE_ORE = registerBlock(
            "bauxite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /**
     * Alloy plating: a light hull block of aluminium alloy. Built into a rover by hand, it weighs half
     * what other blocks do ({@link com.redplanet.Tuning#BUILT_ROVER_ALLOY_WEIGHT}).
     */
    public static final DeferredBlock<Block> ALLOY_PLATING = registerBlock("alloy_plating", Block::new,
            hull().mapColor(MapColor.METAL));

    /** A screen showing readings from linked blocks; joins others into big screens. See {@link com.redplanet.display.DisplayPanelBlock}. */
    public static final DeferredBlock<com.redplanet.display.DisplayPanelBlock> DISPLAY_PANEL = registerBlock(
            "display_panel",
            com.redplanet.display.DisplayPanelBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(1.5F, 6.0F)
                    .noOcclusion()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 4)
                    .pushReaction(PushReaction.DESTROY));

    /** A hangar remote as a wall panel ({@link com.redplanet.machine.hangar.HangarRemotePanelBlock}). */
    public static final DeferredBlock<com.redplanet.machine.hangar.HangarRemotePanelBlock> HANGAR_REMOTE_PANEL =
            BLOCKS.registerBlock(
                    "hangar_remote_panel",
                    com.redplanet.machine.hangar.HangarRemotePanelBlock::new,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_LIGHT_GRAY)
                            .strength(1.5F, 6.0F)
                            .noOcclusion()
                            .sound(SoundType.METAL)
                            .pushReaction(PushReaction.DESTROY));

    static {
        ITEMS.register("hangar_remote_panel", () -> new com.redplanet.machine.hangar.HangarRemotePanelItem(
                HANGAR_REMOTE_PANEL.get(), new Item.Properties()));
    }

    /** A panel of a roll-up hangar door ({@link com.redplanet.machine.hangar.HangarDoorBlock}). */
    public static final DeferredBlock<com.redplanet.machine.hangar.HangarDoorBlock> HANGAR_DOOR = registerBlock(
            "hangar_door",
            com.redplanet.machine.hangar.HangarDoorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(5.0F, 9.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .isRedstoneConductor(RedPlanetBlocks::never)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<Block> ILMENITE_ORE = registerBlock(
            "ilmenite_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /**
     * Ice locked in the rock: where the planet keeps its water. Drops ice, which melts to a water
     * source when broken in a place that is not too hot — so carrying it into a dome is how a farm gets
     * watered.
     */
    public static final DeferredBlock<Block> PERMAFROST = registerBlock(
            "permafrost",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.ICE)
                    .strength(1.0F, 1.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS));

    /**
     * Copper, which the signal wire is drawn from. Green-brown nodules in rust stone; any pickaxe takes
     * it, and it drops vanilla raw copper, so it is tagged {@code c:ores/copper} like any copper ore.
     */
    public static final DeferredBlock<Block> COPPER_ORE = registerBlock(
            "copper_ore",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /**
     * Rust stone streaked green where copper in the rock has weathered and washed down a cliff face.
     * Found only on mesa cliffs, with a vein of copper ore a few blocks in behind it.
     */
    public static final DeferredBlock<Block> STAINED_RUST_STONE = registerBlock(
            "stained_rust_stone",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WARPED_STEM)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /**
     * Silica: pale, glassy seams in the rust stone and the dust over it, near the surface and in canyon
     * walls. Any pickaxe; drops a few silica, the stuff of silicon wafers and redstone.
     */
    public static final DeferredBlock<Block> SILICA_DEPOSIT = registerBlock(
            "silica_deposit",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(2.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /**
     * What meteors are made of: rock fused dense by the heat of its fall. An iron pickaxe or better, and
     * slow even then; rust stone in it is the quicker way in to the ore at its heart.
     */
    public static final DeferredBlock<Block> DENSE_ROCK = registerBlock(
            "dense_rock",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(15.0F, 30.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    /**
     * The planet's deep rock: compacted under the weight of everything above it, deep underground. Only
     * a titanium pickaxe (or anything that can mine what diamond can) breaks it.
     */
    public static final DeferredBlock<Block> DENSE_STONE = registerBlock(
            "dense_stone",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(6.0F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    /**
     * Regolith packed hard in pockets deep underground. Any shovel digs it, but it wears anything but a
     * titanium shovel {@link com.redplanet.Tuning#DENSE_REGOLITH_EXTRA_WEAR} points more a block (see
     * {@link DenseRegolith}).
     */
    public static final DeferredBlock<Block> DENSE_REGOLITH = registerBlock(
            "dense_regolith",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.GRAVEL));

    /**
     * Regolith the wind has heaped up loose: paler, and it falls like sand. Unlike the packed regolith
     * around it, it will not stay up over your head.
     */
    public static final DeferredBlock<net.minecraft.world.level.block.ColoredFallingBlock> LOOSE_REGOLITH = registerBlock(
            "loose_regolith",
            props -> new net.minecraft.world.level.block.ColoredFallingBlock(
                    new net.minecraft.util.ColorRGBA(0xA8684A), props),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(0.5F, 0.5F)
                    .sound(SoundType.SAND));

    /** What rust stone breaks into: the first building material that is not salvage. */
    public static final DeferredBlock<Block> RUST_COBBLESTONE = registerBlock(
            "rust_cobblestone",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .strength(2.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /** Where the ship came down and burned. Loose, dark, and unlike the plains around it. */
    public static final DeferredBlock<Block> SCORCHED_REGOLITH = registerBlock(
            "scorched_regolith",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(0.6F, 0.6F)
                    .sound(SoundType.GRAVEL));

    /** Still cooling. Lights the crash site on its own, which is most of its job. */
    public static final DeferredBlock<Block> IMPACT_SLAG = registerBlock(
            "impact_slag",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 8)
                    .sound(SoundType.BASALT));

    // --- Building pack (content-ideas.md D1, D2, D4, D7, D13) ---
    //
    // Shapes are cut in the fabricator at stonecutter rates: one block makes one stair, two slabs or
    // one wall. Everything here holds air except the rust cobblestone shapes, which leak like the
    // cobblestone they are cut from.

    public static final DeferredBlock<StairBlock> RUST_STONE_STAIRS = registerStairs("rust_stone_stairs", RUST_STONE, rustStone());
    public static final DeferredBlock<SlabBlock> RUST_STONE_SLAB = registerBlock("rust_stone_slab", SlabBlock::new, rustStone());
    public static final DeferredBlock<WallBlock> RUST_STONE_WALL = registerBlock("rust_stone_wall", WallBlock::new, rustStone().forceSolidOn());

    public static final DeferredBlock<StairBlock> RUST_COBBLESTONE_STAIRS =
            registerStairs("rust_cobblestone_stairs", RUST_COBBLESTONE, rustCobblestone());
    public static final DeferredBlock<SlabBlock> RUST_COBBLESTONE_SLAB =
            registerBlock("rust_cobblestone_slab", SlabBlock::new, rustCobblestone());
    public static final DeferredBlock<WallBlock> RUST_COBBLESTONE_WALL =
            registerBlock("rust_cobblestone_wall", WallBlock::new, rustCobblestone().forceSolidOn());

    /** Dressed rust stone, the planet's own masonry. */
    public static final DeferredBlock<Block> RUST_STONE_BRICKS = registerBlock("rust_stone_bricks", Block::new, rustStone());
    public static final DeferredBlock<StairBlock> RUST_STONE_BRICK_STAIRS =
            registerStairs("rust_stone_brick_stairs", RUST_STONE_BRICKS, rustStone());
    public static final DeferredBlock<SlabBlock> RUST_STONE_BRICK_SLAB =
            registerBlock("rust_stone_brick_slab", SlabBlock::new, rustStone());
    public static final DeferredBlock<WallBlock> RUST_STONE_BRICK_WALL =
            registerBlock("rust_stone_brick_wall", WallBlock::new, rustStone().forceSolidOn());

    /** Square-cut floor tiles. */
    public static final DeferredBlock<Block> RUST_STONE_TILES = registerBlock("rust_stone_tiles", Block::new, rustStone());
    public static final DeferredBlock<StairBlock> RUST_STONE_TILE_STAIRS =
            registerStairs("rust_stone_tile_stairs", RUST_STONE_TILES, rustStone());
    public static final DeferredBlock<SlabBlock> RUST_STONE_TILE_SLAB =
            registerBlock("rust_stone_tile_slab", SlabBlock::new, rustStone());
    public static final DeferredBlock<WallBlock> RUST_STONE_TILE_WALL =
            registerBlock("rust_stone_tile_wall", WallBlock::new, rustStone().forceSolidOn());

    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> RUST_STONE_PILLAR =
            registerBlock("rust_stone_pillar", net.minecraft.world.level.block.RotatedPillarBlock::new, rustStone());
    public static final DeferredBlock<Block> CHISELED_RUST_STONE = registerBlock("chiseled_rust_stone", Block::new, rustStone());

    /**
     * Regolith baked hard in the fabricator. Unlike the loose dust it is made from, it holds air: the
     * first proper building block that does not cost metal.
     */
    public static final DeferredBlock<Block> SINTERED_REGOLITH_BRICKS =
            registerBlock("sintered_regolith_bricks", Block::new, sintered());
    public static final DeferredBlock<StairBlock> SINTERED_REGOLITH_BRICK_STAIRS =
            registerStairs("sintered_regolith_brick_stairs", SINTERED_REGOLITH_BRICKS, sintered());
    public static final DeferredBlock<SlabBlock> SINTERED_REGOLITH_BRICK_SLAB =
            registerBlock("sintered_regolith_brick_slab", SlabBlock::new, sintered());
    public static final DeferredBlock<WallBlock> SINTERED_REGOLITH_BRICK_WALL =
            registerBlock("sintered_regolith_brick_wall", WallBlock::new, sintered().forceSolidOn());

    /** Hull plating pressed with ribs: the same steel, a different face. */
    public static final DeferredBlock<Block> RIBBED_HULL_PLATING = registerBlock("ribbed_hull_plating", Block::new, hull());
    public static final DeferredBlock<StairBlock> RIBBED_HULL_PLATING_STAIRS =
            registerStairs("ribbed_hull_plating_stairs", RIBBED_HULL_PLATING, hull());
    public static final DeferredBlock<SlabBlock> RIBBED_HULL_PLATING_SLAB =
            registerBlock("ribbed_hull_plating_slab", SlabBlock::new, hull());
    public static final DeferredBlock<WallBlock> RIBBED_HULL_PLATING_WALL =
            registerBlock("ribbed_hull_plating_wall", WallBlock::new, hull().forceSolidOn());

    /** One whole plate held by a ring of rivets. */
    public static final DeferredBlock<Block> RIVETED_HULL_PLATING = registerBlock("riveted_hull_plating", Block::new, hull());
    public static final DeferredBlock<StairBlock> RIVETED_HULL_PLATING_STAIRS =
            registerStairs("riveted_hull_plating_stairs", RIVETED_HULL_PLATING, hull());
    public static final DeferredBlock<SlabBlock> RIVETED_HULL_PLATING_SLAB =
            registerBlock("riveted_hull_plating_slab", SlabBlock::new, hull());
    public static final DeferredBlock<WallBlock> RIVETED_HULL_PLATING_WALL =
            registerBlock("riveted_hull_plating_wall", WallBlock::new, hull().forceSolidOn());

    /** White interior panels: plain, with a seam, and with a trim band along the bottom. */
    public static final DeferredBlock<Block> HABITAT_WALL_PANEL = registerBlock("habitat_wall_panel", Block::new, panel());
    public static final DeferredBlock<Block> HABITAT_WALL_PANEL_SEAM = registerBlock("habitat_wall_panel_seam", Block::new, panel());
    public static final DeferredBlock<TrimPanelBlock> HABITAT_WALL_PANEL_TRIM =
            BLOCKS.registerBlock("habitat_wall_panel_trim", TrimPanelBlock::new, panel());

    static {
        ITEMS.register("habitat_wall_panel_trim", () -> new TrimPanelItem(HABITAT_WALL_PANEL_TRIM.get(),
                new Item.Properties()));
    }

    private static BlockBehaviour.Properties rustStone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(1.5F, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties rustCobblestone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(2.0F, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties sintered() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.MUD_BRICKS);
    }

    private static BlockBehaviour.Properties panel() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(2.0F, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    // --- Crashed ship ---

    public static final DeferredBlock<CrashDecorBlock> DEAD_CONSOLE = registerBlock(
            "dead_console",
            p -> new CrashDecorBlock(p, 0, 0, 2, 16, 16, 16),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final DeferredBlock<CrashDecorBlock> FLICKERING_CONSOLE = registerBlock(
            "flickering_console",
            p -> new CrashDecorBlock(p, 0, 0, 2, 16, 16, 16),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 6)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final DeferredBlock<FloorDebrisBlock> CABLE_BUNDLE = registerBlock(
            "cable_bundle",
            FloorDebrisBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(0.2F, 0.2F)
                    .sound(SoundType.METAL)
                    .noCollission()
                    .noOcclusion()
                    .replaceable());

    /** On a wall, floor or ceiling; the wrench steps it through white, red and the two slow pulses. */
    public static final DeferredBlock<com.redplanet.crash.EmergencyLightBlock> EMERGENCY_LIGHT = registerBlock(
            "emergency_light",
            com.redplanet.crash.EmergencyLightBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.5F, 0.5F)
                    .lightLevel(state -> 5)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final DeferredBlock<com.redplanet.crash.WreckedSeatBlock> WRECKED_SEAT = registerBlock(
            "wrecked_seat",
            p -> new com.redplanet.crash.WreckedSeatBlock(p, 2, 0, 2, 14, 15, 14),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(2.0F, 2.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final DeferredBlock<SparkingWireBlock> SPARKING_WIRE = registerBlock(
            "sparking_wire",
            SparkingWireBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(0.2F, 0.2F)
                    .sound(SoundType.METAL)
                    .noCollission()
                    .noOcclusion());

    public static final DeferredBlock<FloorDebrisBlock> SHIP_DEBRIS = registerBlock(
            "ship_debris",
            FloorDebrisBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(0.5F, 0.5F)
                    .sound(SoundType.METAL)
                    .noCollission()
                    .noOcclusion()
                    .replaceable());

    public static final DeferredBlock<OxygenLeakVentBlock> OXYGEN_LEAK_VENT = registerBlock(
            "oxygen_leak_vent",
            OxygenLeakVentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.0F, 0.0F)
                    .sound(SoundType.METAL)
                    .noCollission()
                    .noOcclusion()
                    .replaceable());

    public static final DeferredBlock<EmergencyOxygenTankBlock> EMERGENCY_OXYGEN_TANK = registerBlock(
            "emergency_oxygen_tank",
            EmergencyOxygenTankBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    public static final DeferredBlock<DamagedAirlockDoorBlock> DAMAGED_AIRLOCK_DOOR = BLOCKS.registerBlock(
            "damaged_airlock_door",
            DamagedAirlockDoorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(5.0F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    static {
        ITEMS.register("damaged_airlock_door", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                DAMAGED_AIRLOCK_DOOR.get(), new Item.Properties()));
    }

    public static final DeferredBlock<Block> SALVAGE_PANEL = registerBlock(
            "salvage_panel",
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(2.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    public static final DeferredBlock<BlackBoxRecorderBlock> BLACK_BOX_RECORDER = registerBlock(
            "black_box_recorder",
            p -> new BlackBoxRecorderBlock(p, 3, 0, 3, 13, 8, 13),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(6.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    // --- Plumbing ---

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos, EntityType<?> entityType) {
        return false;
    }

    /** Registers a block and the item that places it, which always go together here. */
    private static <B extends Block> DeferredBlock<B> registerBlock(
            String name,
            Function<BlockBehaviour.Properties, ? extends B> factory,
            BlockBehaviour.Properties properties) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory, properties);
        ITEMS.registerSimpleBlockItem(name, block);
        return block;
    }

    /**
     * Stairs need the state of the block they are cut from, which is only available once that block
     * is registered — hence the supplier rather than a direct reference.
     */
    private static DeferredBlock<StairBlock> registerStairs(
            String name, DeferredBlock<Block> base, BlockBehaviour.Properties properties) {
        return registerBlock(name, props -> new StairBlock(base.get().defaultBlockState(), props), properties);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
