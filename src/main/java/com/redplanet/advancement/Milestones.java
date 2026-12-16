package com.redplanet.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.redplanet.RedPlanet;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

/**
 * Things a player does on the Red Planet that no vanilla trigger can see: sealing a room and breathing
 * its air, seeing out a dust storm, building a rover. One criterion trigger, {@code redplanet:milestone},
 * carries a name; the advancements in {@code RedPlanetAdvancements} each listen for one name, and the
 * code where the thing happens calls {@link #award}.
 */
public final class Milestones {
    private Milestones() {}

    /** Mended a worn suit piece with a repair kit. */
    public static final String SUIT_REPAIRED = "suit_repaired";
    /** Put the ship's broken RTG right with a wrench. */
    public static final String RTG_REPAIRED = "rtg_repaired";
    /** Breathed the air of a sealed, pressurised room (not a rover cabin). */
    public static final String ROOM_AIR = "room_air";
    /** Was on the planet when a dust storm died down. */
    public static final String STORM_WEATHERED = "storm_weathered";
    /** Was on the planet when a meteor shower ended. */
    public static final String METEORS_WEATHERED = "meteors_weathered";
    /** Started an airlock cycle by hand. */
    public static final String AIRLOCK_CYCLED = "airlock_cycled";
    /** Assembled a rover from blocks at its console. */
    public static final String ROVER_ASSEMBLED = "rover_assembled";
    /** Brought an Astrogation Mainframe online with a wrench. */
    public static final String MAINFRAME_ONLINE = "mainframe_online";
    /** Rode a rocket off its pad. */
    public static final String LIFTOFF = "liftoff";
    /** Rode a rocket down onto Vanguard. */
    public static final String VANGUARD_LANDING = "vanguard_landing";
    /** Riding a rocket down onto Sentinel. */
    public static final String SENTINEL_LANDING = "sentinel_landing";
    /** Rode the ship down onto the Overworld. */
    public static final String HOME_LANDING = "home_landing";
    /** Rode a rocket down onto Vermillion after having landed at home. */
    public static final String ROUND_TRIP = "round_trip";
    /** Fitted an upgrade into a suit piece at the suit workbench. */
    public static final String SUIT_UPGRADED = "suit_upgraded";
    /** Was near a pressurised room when it was breached and its air started rushing out. */
    public static final String ROOM_DEPRESSURISED = "room_depressurised";
    /** Was near when crops died because their room lost its air. */
    public static final String CROPS_LOST = "crops_lost";

    /** Fires a milestone for every player within {@code range} blocks of a spot. */
    public static void awardNear(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at,
            double range, String milestone) {
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(at, range)) {
                award(player, milestone);
            }
        }
    }

    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, RedPlanet.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, Trigger> TRIGGER = TRIGGERS.register("milestone", Trigger::new);

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }

    /** Fires the milestone for a player. Safe from either side and with any player: only server players count. */
    public static void award(Player player, String milestone) {
        if (player instanceof ServerPlayer server) {
            TRIGGER.get().trigger(server, milestone);
        }
    }

    /** Whether the player has this mod's advancement of that name. */
    public static boolean has(ServerPlayer player, String advancement) {
        net.minecraft.advancements.AdvancementHolder holder = player.server.getAdvancements().get(RedPlanet.id(advancement));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** The criterion an advancement uses to wait for a milestone. */
    public static Criterion<Instance> criterion(String milestone) {
        return TRIGGER.get().createCriterion(new Instance(Optional.empty(), milestone));
    }

    public static final class Trigger extends SimpleCriterionTrigger<Instance> {
        @Override
        public Codec<Instance> codec() {
            return Instance.CODEC;
        }

        void trigger(ServerPlayer player, String milestone) {
            trigger(player, instance -> instance.milestone().equals(milestone));
        }
    }

    public record Instance(Optional<ContextAwarePredicate> player, String milestone)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.fieldOf("milestone").forGetter(Instance::milestone)
        ).apply(i, Instance::new));
    }
}
