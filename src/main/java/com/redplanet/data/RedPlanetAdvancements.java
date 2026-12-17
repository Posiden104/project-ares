package com.redplanet.data;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.advancement.Milestones;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.weather.RedPlanetEntities;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.BlockPredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.ItemUsedOnLocationTrigger;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.advancements.critereon.PlayerTrigger;
import net.minecraft.advancements.critereon.StartRidingTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.function.Consumer;

/**
 * The Red Planet advancement tab: the order the survival manual teaches, as a tree. Air first (mend the
 * suit, wake the RTG, breathe a sealed room), then the workshop and power, then chemistry, tier 2 and
 * rovers. Things only this mod can see are {@link Milestones}; the rest are vanilla triggers (picking
 * an item up, placing a block, riding an entity).
 *
 * <p>Titles and descriptions are {@code advancements.redplanet.<name>.title} / {@code .description}
 * in {@code en_us.json}.
 */
public final class RedPlanetAdvancements implements AdvancementProvider.AdvancementGenerator {
    private static final ResourceLocation BACKGROUND = RedPlanet.id("textures/block/rust_stone.png");

    @Override
    public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver, ExistingFileHelper files) {
        Saver s = new Saver(saver);

        // --- Air ---
        AdvancementHolder root = s.add("root", null, RedPlanetItems.SPACE_SUIT_HELMET.get(), AdvancementType.TASK,
                "arrived", PlayerTrigger.TriggerInstance.located(
                        LocationPredicate.Builder.inDimension(RedPlanetDimensions.RED_PLANET)));
        // Kept at its old name: reading the black box is remembered by this advancement, granted in code.
        s.add("crash_log", root, RedPlanetBlocks.BLACK_BOX_RECORDER.get(), AdvancementType.TASK,
                "read", CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()));
        AdvancementHolder repaired = s.milestone("suit_repaired", root, RedPlanetItems.SUIT_REPAIR_KIT.get(),
                AdvancementType.TASK, Milestones.SUIT_REPAIRED);
        AdvancementHolder rtg = s.milestone("rtg_repaired", repaired, RedPlanetBlocks.RTG.get(),
                AdvancementType.TASK, Milestones.RTG_REPAIRED);
        AdvancementHolder roomAir = s.milestone("room_air", rtg, RedPlanetBlocks.OXYGEN_GENERATOR.get(),
                AdvancementType.GOAL, Milestones.ROOM_AIR);
        s.add("fresh_filter", roomAir, RedPlanetItems.CO2_FILTER.get(), AdvancementType.TASK,
                "fitted", ItemUsedOnLocationTrigger.TriggerInstance.itemUsedOnBlock(
                        LocationPredicate.Builder.location().setBlock(
                                BlockPredicate.Builder.block().of(RedPlanetBlocks.CO2_SCRUBBER.get())),
                        ItemPredicate.Builder.item().of(RedPlanetItems.CO2_FILTER.get())));
        s.has("spare_tank", roomAir, RedPlanetItems.OXYGEN_TANK.get(), AdvancementType.TASK);
        AdvancementHolder airlock = s.milestone("airlock_cycled", roomAir, RedPlanetBlocks.AIRLOCK_CONTROLLER.get(),
                AdvancementType.TASK, Milestones.AIRLOCK_CYCLED);
        s.placed("storage_tank", airlock, RedPlanetBlocks.STORAGE_TANK.get(), AdvancementType.TASK);
        AdvancementHolder storm = s.milestone("storm_weathered", roomAir, RedPlanetBlocks.SCORCHED_REGOLITH.get(),
                AdvancementType.GOAL, Milestones.STORM_WEATHERED);
        s.milestone("meteors_weathered", storm, RedPlanetBlocks.IMPACT_SLAG.get(),
                AdvancementType.GOAL, Milestones.METEORS_WEATHERED);
        AdvancementHolder soil = s.placed("habitat_soil", roomAir, RedPlanetBlocks.HABITAT_SOIL.get(), AdvancementType.TASK);
        s.has("bread", soil, Items.BREAD, AdvancementType.GOAL);
        s.milestone("room_depressurised", roomAir, RedPlanetBlocks.TORN_HULL_PLATING.get(), AdvancementType.TASK,
                Milestones.ROOM_DEPRESSURISED);
        s.milestone("crops_lost", soil, Items.DEAD_BUSH, AdvancementType.TASK, Milestones.CROPS_LOST);

        // --- Workshop and power ---
        AdvancementHolder fabricator = s.placed("fabricator", rtg, RedPlanetBlocks.FABRICATOR.get(), AdvancementType.TASK);
        AdvancementHolder iron = s.has("iron", fabricator, Items.IRON_INGOT, AdvancementType.TASK);
        s.has("titanium", iron, RedPlanetItems.TITANIUM_INGOT.get(), AdvancementType.TASK);
        AdvancementHolder circuit = s.has("circuit_board", iron, RedPlanetItems.CIRCUIT_BOARD.get(), AdvancementType.TASK);
        AdvancementHolder machine = s.has("machine_block", circuit, RedPlanetBlocks.MACHINE_BLOCK.get(), AdvancementType.TASK);
        s.placed("display_panel", machine, RedPlanetBlocks.DISPLAY_PANEL.get(), AdvancementType.TASK);
        AdvancementHolder solar = s.placed("solar_panel", fabricator, RedPlanetBlocks.SOLAR_PANEL.get(), AdvancementType.TASK);
        AdvancementHolder battery = s.placed("battery", solar, RedPlanetBlocks.BATTERY.get(), AdvancementType.TASK);
        s.placed("advanced_solar_panel", battery, RedPlanetBlocks.ADVANCED_SOLAR_PANEL.get(), AdvancementType.GOAL);

        // --- Chemistry ---
        AdvancementHolder electrolyzer = s.placed("electrolyzer", machine, RedPlanetBlocks.ELECTROLYZER.get(), AdvancementType.TASK);
        AdvancementHolder sabatier = s.placed("sabatier_reactor", electrolyzer, RedPlanetBlocks.SABATIER_REACTOR.get(), AdvancementType.TASK);
        s.placed("methane_generator", sabatier, RedPlanetBlocks.METHANE_GENERATOR.get(), AdvancementType.TASK);
        s.placed("algae_bioreactor", electrolyzer, RedPlanetBlocks.ALGAE_BIOREACTOR.get(), AdvancementType.TASK);

        // --- Rocket (R3): the mainframe comes first; the rocket branch hangs off the first plot ---
        AdvancementHolder mainframe = s.milestone("mainframe_online", machine, RedPlanetBlocks.MAINFRAME_TERMINAL.get(),
                AdvancementType.GOAL, Milestones.MAINFRAME_ONLINE);
        AdvancementHolder plotted = s.has("plotted", mainframe, RedPlanetItems.COURSE_PLOT.get(), AdvancementType.GOAL);
        s.placed("launch_pad", plotted, RedPlanetBlocks.LAUNCH_PAD.get(), AdvancementType.TASK);
        AdvancementHolder engine = s.has("rocket_engine", plotted, RedPlanetItems.ROCKET_ENGINE.get(), AdvancementType.TASK);
        AdvancementHolder rocket = s.has("rocket", engine, RedPlanetItems.ROCKET.get(), AdvancementType.CHALLENGE);
        AdvancementHolder liftoff = s.milestone("liftoff", rocket, RedPlanetItems.ROCKET.get(), AdvancementType.CHALLENGE,
                Milestones.LIFTOFF);
        s.placed("landing_beacon", liftoff, RedPlanetBlocks.LANDING_BEACON.get(), AdvancementType.TASK);

        // --- Vanguard (R5): the landing, then what the moon gives ---
        AdvancementHolder vanguard = s.milestone("vanguard_landing", liftoff, RedPlanetBlocks.VANGUARD_REGOLITH.get(),
                AdvancementType.CHALLENGE, Milestones.VANGUARD_LANDING);
        AdvancementHolder nickel = s.has("nickel", vanguard, RedPlanetItems.NICKEL_INGOT.get(), AdvancementType.TASK);
        s.has("nitinol", nickel, RedPlanetItems.NITINOL_INGOT.get(), AdvancementType.TASK);
        AdvancementHolder uranium = s.has("uranium", vanguard, RedPlanetItems.URANIUM_PELLET.get(), AdvancementType.TASK);
        s.placed("uranium_rtg", uranium, RedPlanetBlocks.URANIUM_RTG.get(), AdvancementType.GOAL);
        AdvancementHolder tier2 = s.has("tier_2_rocket", nickel, RedPlanetItems.TIER_2_ROCKET.get(), AdvancementType.CHALLENGE);

        // --- Sentinel (R6): the second moon, its tungsten, and the ship that goes home ---
        AdvancementHolder sentinel = s.milestone("sentinel_landing", tier2, RedPlanetBlocks.SENTINEL_DUST.get(),
                AdvancementType.CHALLENGE, Milestones.SENTINEL_LANDING);
        AdvancementHolder tungsten = s.has("tungsten", sentinel, RedPlanetItems.TUNGSTEN_INGOT.get(), AdvancementType.TASK);
        AdvancementHolder triad = s.has("triad_alloy", tungsten, RedPlanetItems.TRIAD_ALLOY_INGOT.get(), AdvancementType.GOAL);
        AdvancementHolder nuclear = s.has("nuclear_engine", triad, RedPlanetItems.NUCLEAR_METHANE_ENGINE.get(),
                AdvancementType.GOAL);
        AdvancementHolder ship = s.has("tier_3_rocket", nuclear, RedPlanetItems.TIER_3_ROCKET.get(), AdvancementType.CHALLENGE);

        // --- Home (R7) ---
        AdvancementHolder home = s.milestone("home_landing", ship, Items.GRASS_BLOCK, AdvancementType.CHALLENGE,
                Milestones.HOME_LANDING);
        s.milestone("round_trip", home, RedPlanetItems.TIER_3_ROCKET.get(), AdvancementType.CHALLENGE, Milestones.ROUND_TRIP);

        // --- Tier 2 ---
        AdvancementHolder assembler = s.placed("assembler", machine, RedPlanetBlocks.ASSEMBLER.get(), AdvancementType.TASK);
        s.milestone("suit_upgraded", assembler, RedPlanetBlocks.SUIT_WORKBENCH.get(), AdvancementType.GOAL, Milestones.SUIT_UPGRADED);
        s.placed("drill_rig", assembler, RedPlanetBlocks.DRILL_RIG.get(), AdvancementType.TASK);

        // --- Rovers ---
        AdvancementHolder rover = s.add("rover", machine, RedPlanetItems.ROVER_WHEEL.get(), AdvancementType.TASK,
                AdvancementRequirements.Strategy.OR,
                "rover", riding(RedPlanetEntities.ROVER.get()),
                "built_rover", riding(RedPlanetEntities.BUILT_ROVER.get()),
                "pressurised_rover", riding(RedPlanetEntities.PRESSURISED_ROVER.get()));
        s.milestone("rover_assembled", rover, RedPlanetItems.ROVER_CONSOLE.get(), AdvancementType.GOAL, Milestones.ROVER_ASSEMBLED);
        AdvancementHolder hangar = s.placed("hangar", rover, RedPlanetBlocks.HANGAR_CONTROLLER.get(), AdvancementType.TASK);
        s.add("pressurised_rover", hangar, RedPlanetItems.ROVER_CABIN.get(), AdvancementType.CHALLENGE,
                "riding", riding(RedPlanetEntities.PRESSURISED_ROVER.get()));
    }

    private static Criterion<StartRidingTrigger.TriggerInstance> riding(EntityType<?> vehicle) {
        return StartRidingTrigger.TriggerInstance.playerStartsRiding(
                EntityPredicate.Builder.entity().vehicle(EntityPredicate.Builder.entity().of(vehicle)));
    }

    /** Builds and saves advancements with the tab's display conventions. */
    private record Saver(Consumer<AdvancementHolder> saver) {
        AdvancementHolder milestone(String name, AdvancementHolder parent, ItemLike icon, AdvancementType type, String milestone) {
            return add(name, parent, icon, type, milestone, Milestones.criterion(milestone));
        }

        AdvancementHolder has(String name, AdvancementHolder parent, ItemLike item, AdvancementType type) {
            return add(name, parent, item, type, "has", InventoryChangeTrigger.TriggerInstance.hasItems(item));
        }

        AdvancementHolder placed(String name, AdvancementHolder parent, Block block, AdvancementType type) {
            return add(name, parent, block, type, "placed", ItemUsedOnLocationTrigger.TriggerInstance.placedBlock(block));
        }

        AdvancementHolder add(String name, AdvancementHolder parent, ItemLike icon, AdvancementType type,
                String criterion, Criterion<?> trigger) {
            return add(name, parent, icon, type, AdvancementRequirements.Strategy.AND, criterion, trigger);
        }

        AdvancementHolder add(String name, AdvancementHolder parent, ItemLike icon, AdvancementType type,
                AdvancementRequirements.Strategy strategy, Object... criteria) {
            net.minecraft.advancements.Advancement.Builder builder = net.minecraft.advancements.Advancement.Builder.advancement();
            if (parent != null) {
                builder.parent(parent);
            }
            builder.display(icon,
                    Component.translatable("advancements.redplanet." + name + ".title"),
                    Component.translatable("advancements.redplanet." + name + ".description"),
                    parent == null ? BACKGROUND : null, type, true, parent != null, false);
            for (int i = 0; i < criteria.length; i += 2) {
                builder.addCriterion((String) criteria[i], (Criterion<?>) criteria[i + 1]);
            }
            builder.requirements(strategy);
            return builder.save(saver, RedPlanet.id(name).toString());
        }
    }
}
