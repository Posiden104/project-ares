package com.redplanet.environment;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Low gravity on the Red Planet and its moons, each world its own share.
 *
 * <p>Done with vanilla's gravity attribute rather than by nudging velocity each tick. The attribute
 * is syncable, so the client predicts movement with the same number the server uses and there is no
 * rubber-banding — which is exactly what a hand-rolled velocity hack would cause in multiplayer.
 *
 * <p>The modifiers are <b>transient</b>: never written to the player's save data. A player who logs
 * out on the Red Planet and in somewhere else cannot end up permanently floaty, and the state is
 * rebuilt from the current world on login.
 *
 * <p>Fall damage needs its own correction. Minecraft charges fall damage by distance fallen, not
 * impact speed, so lower gravity alone would make this world <i>more</i> dangerous to jump around
 * in: you would clear 2-3x the height and then be billed for the whole descent.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class PlanetGravity {
    private PlanetGravity() {}

    private static final ResourceLocation GRAVITY_ID = RedPlanet.id("low_gravity");
    private static final ResourceLocation FALL_DAMAGE_ID = RedPlanet.id("low_gravity_fall_damage");
    private static final ResourceLocation SAFE_FALL_ID = RedPlanet.id("low_gravity_safe_fall_distance");

    /**
     * Brings a player's (or a rover's) gravity modifiers in line with the world they are in. Idempotent and cheap
     * — safe to call every tick.
     */
    public static void refresh(LivingEntity player) {
        // Gravity boots hold their wearer down to full gravity, fall damage and all.
        double factor = RedPlanetDimensions.gravityFactor(player.level().dimension());
        boolean lowGravity = factor < 1.0
                && !com.redplanet.item.SuitUpgrade.gravityOn(
                        player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET));

        set(player, Attributes.GRAVITY, GRAVITY_ID,
                factor - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, lowGravity);

        // Vermillion's fall damage share is its own tuning value; a moon's is its gravity.
        double fall = RedPlanetDimensions.RED_PLANET.equals(player.level().dimension()) ? Tuning.FALL_DAMAGE_FACTOR : factor;
        set(player, Attributes.FALL_DAMAGE_MULTIPLIER, FALL_DAMAGE_ID,
                fall - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, lowGravity);

        set(player, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_ID,
                Tuning.EXTRA_SAFE_FALL_DISTANCE, AttributeModifier.Operation.ADD_VALUE, lowGravity);
    }

    /** Adds the modifier when {@code wanted} and it is missing, removes it when not wanted. */
    private static void set(
            LivingEntity entity,
            Holder<Attribute> attribute,
            ResourceLocation id,
            double amount,
            AttributeModifier.Operation operation,
            boolean wanted) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (wanted) {
            AttributeModifier current = instance.getModifier(id);
            if (current == null || current.amount() != amount) {
                instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
            }
        } else if (instance.hasModifier(id)) {
            instance.removeModifier(id);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refresh(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refresh(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refresh(player);
        }
    }
}
