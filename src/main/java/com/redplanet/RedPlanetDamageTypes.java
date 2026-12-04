package com.redplanet;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

/**
 * Damage types this mod adds. The definitions are datapack JSON under
 * {@code data/redplanet/damage_type/}; these are the keys code uses to look them up.
 */
public final class RedPlanetDamageTypes {
    private RedPlanetDamageTypes() {}

    /** Running out of oxygen outside a sealed habitat. */
    public static final ResourceKey<DamageType> OXYGEN_DEPRIVATION =
            ResourceKey.create(Registries.DAMAGE_TYPE, RedPlanet.id("oxygen_deprivation"));

    /** Breathing air with 8% CO2 or more. */
    public static final ResourceKey<DamageType> CO2_POISONING =
            ResourceKey.create(Registries.DAMAGE_TYPE, RedPlanet.id("co2_poisoning"));

    /** Caught near a landing meteor. An explosion in every way. */
    /** A spark from live wire in a wrecked ship. */
    public static final ResourceKey<DamageType> ELECTRIC_SHOCK =
            ResourceKey.create(Registries.DAMAGE_TYPE, RedPlanet.id("electric_shock"));

    public static final ResourceKey<DamageType> METEOR_BLAST =
            ResourceKey.create(Registries.DAMAGE_TYPE, RedPlanet.id("meteor_blast"));

    /** Landed on by a meteor. Armour, enchantments and resistance do nothing. */
    public static final ResourceKey<DamageType> METEOR_STRIKE =
            ResourceKey.create(Registries.DAMAGE_TYPE, RedPlanet.id("meteor_strike"));

    /**
     * Builds a {@link DamageSource} for one of our damage types.
     *
     * <p>Looked up from the level's registry rather than cached in a static: datapack registries are
     * rebuilt per world load, so a cached holder from a previous world would be stale.
     */
    public static DamageSource source(Level level, ResourceKey<DamageType> type) {
        Holder<DamageType> holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type);
        return new DamageSource(holder);
    }
}
