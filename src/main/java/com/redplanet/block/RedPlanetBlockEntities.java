package com.redplanet.block;

import com.redplanet.RedPlanet;
import com.redplanet.machine.OxygenGeneratorBlockEntity;
import com.redplanet.machine.RtgBlockEntity;
import com.redplanet.machine.SolarPanelBlockEntity;
import com.redplanet.machine.fabricator.FabricatorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Block entity types. */
public final class RedPlanetBlockEntities {
    private RedPlanetBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RedPlanet.MOD_ID);

    public static final Supplier<BlockEntityType<SupplyLockerBlockEntity>> SUPPLY_LOCKER = BLOCK_ENTITY_TYPES.register(
            "supply_locker",
            // null: no data fixer type. Mods have none, and this is what every modded type passes.
            () -> BlockEntityType.Builder.of(SupplyLockerBlockEntity::new, RedPlanetBlocks.SUPPLY_LOCKER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<RtgBlockEntity>> RTG = BLOCK_ENTITY_TYPES.register(
            "rtg",
            () -> BlockEntityType.Builder.of(RtgBlockEntity::new, RedPlanetBlocks.RTG.get()).build(null));

    public static final Supplier<BlockEntityType<OxygenGeneratorBlockEntity>> OXYGEN_GENERATOR = BLOCK_ENTITY_TYPES.register(
            "oxygen_generator",
            () -> BlockEntityType.Builder.of(OxygenGeneratorBlockEntity::new, RedPlanetBlocks.OXYGEN_GENERATOR.get())
                    .build(null));

    public static final Supplier<BlockEntityType<FabricatorBlockEntity>> FABRICATOR = BLOCK_ENTITY_TYPES.register(
            "fabricator",
            () -> BlockEntityType.Builder.of(FabricatorBlockEntity::new, RedPlanetBlocks.FABRICATOR.get()).build(null));

    public static final Supplier<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL = BLOCK_ENTITY_TYPES.register(
            "solar_panel",
            () -> BlockEntityType.Builder.of(SolarPanelBlockEntity::new, RedPlanetBlocks.SOLAR_PANEL.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCK_ENTITY_TYPES.register(modBus);
    }
}
