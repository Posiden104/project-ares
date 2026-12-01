package com.redplanet.block;

import com.redplanet.RedPlanet;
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

    /** A full block of cable: airtight, carries power through its sides, each side switchable with a wrench. */
    public static final DeferredBlock<com.redplanet.power.SealedCableBlock> SEALED_CABLE = registerBlock(
            "sealed_cable",
            com.redplanet.power.SealedCableBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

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
                    .lightLevel(state -> com.redplanet.Tuning.GLOW_STICK_LIGHT)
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
