package com.redplanet.oxygen;

import com.mojang.serialization.Codec;
import com.redplanet.RedPlanet;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Data attached to vanilla objects by this mod. */
public final class RedPlanetAttachments {
    private RedPlanetAttachments() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RedPlanet.MOD_ID);

    /**
     * A player's oxygen supply.
     *
     * <p>No {@code copyOnDeath}: dying should hand you a fresh full tank rather than drop you back
     * into the world already suffocating.
     */
    public static final Supplier<AttachmentType<PlayerOxygen>> OXYGEN = ATTACHMENT_TYPES.register(
            "oxygen",
            // An explicit lambda, not PlayerOxygen::new: a constructor reference is ambiguous between
            // builder(Supplier) and builder(Function<IAttachmentHolder, T>).
            () -> AttachmentType.builder(() -> new PlayerOxygen()).serialize(PlayerOxygen.CODEC).build());

    /**
     * Whether this player has already been put down on the Red Planet.
     *
     * <p>Persisted, and {@code copyOnDeath} so dying does not read as a fresh arrival and teleport
     * them off their respawn point.
     */
    public static final Supplier<AttachmentType<Boolean>> ARRIVED = ATTACHMENT_TYPES.register(
            "arrived",
            () -> AttachmentType.builder(() -> Boolean.FALSE)
                    .serialize(Codec.BOOL)
                    .copyOnDeath()
                    .build());
}
