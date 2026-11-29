package com.redplanet.network;

import com.redplanet.habitat.RoomState;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** This mod's network channel. */
public final class RedPlanetPayloads {
    private RedPlanetPayloads() {}

    /**
     * Bumping this refuses a client running a mismatched Red Planet at login, instead of letting it
     * connect and then misbehave on a packet it cannot read.
     */
    // 2: the oxygen packet carries a room state instead of a sealed flag.
    // 3: dust storm sync.
    private static final String PROTOCOL_VERSION = "3";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(
                OxygenSyncPayload.TYPE, OxygenSyncPayload.STREAM_CODEC, RedPlanetPayloads::receiveOxygenOnClient);
        registrar.playToClient(
                StormSyncPayload.TYPE, StormSyncPayload.STREAM_CODEC, RedPlanetPayloads::receiveStormOnClient);
    }

    private static void receiveStormOnClient(StormSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.redplanet.client.ClientStormState.accept(payload));
    }

    /** Sends a player on the Red Planet the dust storm's intensity. */
    public static void sendStorm(ServerPlayer player, float intensity) {
        PacketDistributor.sendToPlayer(player, new StormSyncPayload(intensity));
    }

    /**
     * Client-bound handler.
     *
     * <p>Deliberately a method on this common class rather than a direct reference to the client
     * class: the client class is named only inside the body, so it is not loaded until a packet
     * actually arrives — which never happens on a dedicated server.
     */
    private static void receiveOxygenOnClient(OxygenSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.redplanet.client.ClientOxygenState.accept(payload));
    }

    /** Sends a player their own oxygen state. */
    public static void sendOxygen(ServerPlayer player, int oxygen, int max, RoomState room) {
        PacketDistributor.sendToPlayer(player, new OxygenSyncPayload(oxygen, max, room));
    }
}
