package com.redplanet.network;

import com.redplanet.item.SuitTankSlot;
import com.redplanet.machine.fabricator.FabricatorMenu;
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
    // 4: the oxygen packet carries the suit tank and suit state.
    // 5: fabricator queue and cancel requests.
    // 6: clicks on the suit's O2 tank slot.
    // 7: shift-clicking a tank into the suit's tank slot.
    // 8: the oxygen packet carries the room's air instead of a room state; air monitor settings.
    // 9: decompression pull.
    // 10: storage tank settings.
    // 11: player actions (the light key, opening a fabricator's locker).
    // 12: signal beacon markers.
    // 13: prefab kit bills.
    // 14: rocket launch requests.
    // 15: flight plans.
    private static final String PROTOCOL_VERSION = "15";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(
                FabricatorQueuePayload.TYPE, FabricatorQueuePayload.STREAM_CODEC, RedPlanetPayloads::receiveFabricatorQueue);
        registrar.playToServer(
                FabricatorCancelPayload.TYPE, FabricatorCancelPayload.STREAM_CODEC, RedPlanetPayloads::receiveFabricatorCancel);
        registrar.playToServer(
                SuitTankSlotPayload.TYPE, SuitTankSlotPayload.STREAM_CODEC, RedPlanetPayloads::receiveSuitTankSlot);
        registrar.playToServer(
                AirMonitorConfigPayload.TYPE, AirMonitorConfigPayload.STREAM_CODEC, RedPlanetPayloads::receiveAirMonitorConfig);
        registrar.playToServer(
                DisplayConfigPayload.TYPE, DisplayConfigPayload.STREAM_CODEC, RedPlanetPayloads::receiveDisplayConfig);
        registrar.playToServer(
                StorageTankConfigPayload.TYPE, StorageTankConfigPayload.STREAM_CODEC, RedPlanetPayloads::receiveStorageTankConfig);
        registrar.playToServer(
                PlayerActionPayload.TYPE, PlayerActionPayload.STREAM_CODEC, RedPlanetPayloads::receivePlayerAction);
        registrar.playToClient(
                OxygenSyncPayload.TYPE, OxygenSyncPayload.STREAM_CODEC, RedPlanetPayloads::receiveOxygenOnClient);
        registrar.playToClient(
                DecompressionPayload.TYPE, DecompressionPayload.STREAM_CODEC, RedPlanetPayloads::receiveDecompressionOnClient);
        registrar.playToClient(
                StormSyncPayload.TYPE, StormSyncPayload.STREAM_CODEC, RedPlanetPayloads::receiveStormOnClient);
        registrar.playToClient(
                BeaconMarkersPayload.TYPE, BeaconMarkersPayload.STREAM_CODEC, RedPlanetPayloads::receiveBeaconsOnClient);
        registrar.playToServer(
                PrefabBillRequestPayload.TYPE, PrefabBillRequestPayload.STREAM_CODEC, RedPlanetPayloads::receiveBillRequest);
        registrar.playToClient(
                PrefabBillPayload.TYPE, PrefabBillPayload.STREAM_CODEC, RedPlanetPayloads::receiveBillOnClient);
        registrar.playToServer(
                RocketLaunchPayload.TYPE, RocketLaunchPayload.STREAM_CODEC, RedPlanetPayloads::receiveLaunch);
        registrar.playToServer(FlightPlanChoicePayload.TYPE, FlightPlanChoicePayload.STREAM_CODEC,
                RedPlanetPayloads::receiveFlightPlanChoice);
        registrar.playToClient(
                FlightPlanPayload.TYPE, FlightPlanPayload.STREAM_CODEC, RedPlanetPayloads::receiveFlightPlanOnClient);
    }

    /** The flight plan key or a click in its screen: the rocket checks both, on the server. */
    private static void receiveFlightPlanChoice(FlightPlanChoicePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                com.redplanet.rocket.RocketEntity.chooseFlightPlan(player, payload);
            }
        });
    }

    private static void receiveFlightPlanOnClient(FlightPlanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.redplanet.client.FlightPlanScreen.accept(payload));
    }

    /** The launch key: everything about it is checked by the rocket, on the server. */
    private static void receiveLaunch(RocketLaunchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                com.redplanet.rocket.RocketEntity.requestLaunch(player);
            }
        });
    }

    private static void receiveBillRequest(PrefabBillRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player,
                        com.redplanet.prefab.PrefabBills.answer(player.serverLevel(), payload.blueprint()));
            }
        });
    }

    private static void receiveBillOnClient(PrefabBillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.redplanet.prefab.PrefabBills.accept(payload));
    }

    private static void receiveBeaconsOnClient(BeaconMarkersPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.redplanet.client.BeaconHud.accept(payload));
    }

    /** Only acts on a loaded monitor within reach of the sender. */
    /** Only acts on a loaded display panel within reach of the sender. */
    private static void receiveDisplayConfig(DisplayConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = context.player();
            if (player.level().isLoaded(payload.pos())
                    && player.canInteractWithBlock(payload.pos(), 4.0)
                    && player.level().getBlockEntity(payload.pos()) instanceof com.redplanet.display.DisplayPanelBlockEntity panel) {
                panel.configure(payload.action(), payload.index(), payload.text());
            }
        });
    }

    private static void receiveAirMonitorConfig(AirMonitorConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = context.player();
            if (player.level().isLoaded(payload.pos())
                    && player.canInteractWithBlock(payload.pos(), 4.0)
                    && player.level().getBlockEntity(payload.pos()) instanceof com.redplanet.habitat.AirMonitorBlockEntity monitor) {
                monitor.configure(payload.signal(), payload.threshold(), payload.above());
            }
        });
    }

    /** Only acts on a loaded storage tank within reach of the sender. */
    private static void receiveStorageTankConfig(StorageTankConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = context.player();
            if (player.level().isLoaded(payload.pos())
                    && player.canInteractWithBlock(payload.pos(), 4.0)
                    && player.level().getBlockEntity(payload.pos()) instanceof com.redplanet.habitat.StorageTankBlockEntity tank) {
                tank.configure(payload.mode(), payload.redstone(), payload.emergency());
            }
        });
    }

    private static void receivePlayerAction(PlayerActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            switch (payload.action()) {
                case PlayerActionPayload.TOGGLE_LIGHT -> com.redplanet.item.Flashlights.toggleKey(player);
                case PlayerActionPayload.TOGGLE_GRAVITY -> com.redplanet.item.SuitUpgrade.toggleGravity(player);
                case PlayerActionPayload.JUMP_JET -> com.redplanet.item.SuitPerks.jumpJet(player);
                case PlayerActionPayload.HANGAR_REMOTE -> com.redplanet.machine.hangar.HangarRemote.key(player);
                case PlayerActionPayload.OPEN_LINKED_LOCKER -> {
                    if (player.containerMenu instanceof FabricatorMenu menu
                            && menu.containerId == payload.containerId() && menu.stillValid(player)
                            && menu.machine() != null) {
                        var locker = com.redplanet.block.LockerLinks.firstInput(player.level(),
                                menu.machine().getBlockPos());
                        if (locker != null) {
                            player.openMenu(locker);
                        }
                    }
                }
                default -> { }
            }
        });
    }

    /** Only acts if the sender still has that very fabricator screen open and is in reach of the machine. */
    private static void receiveFabricatorQueue(FabricatorQueuePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof FabricatorMenu menu
                    && menu.containerId == payload.containerId() && menu.stillValid(context.player())) {
                menu.requestQueue(payload.recipe(), payload.amount());
            }
        });
    }

    private static void receiveFabricatorCancel(FabricatorCancelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof FabricatorMenu menu
                    && menu.containerId == payload.containerId() && menu.stillValid(context.player())) {
                menu.requestCancel(payload.index(), payload.amount(), context.player());
            }
        });
    }

    /** Only acts while the sender has their own inventory open — the one screen that shows the slot. */
    private static void receiveSuitTankSlot(SuitTankSlotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.containerMenu == player.inventoryMenu
                    && player.inventoryMenu.containerId == payload.containerId()) {
                if (payload.fromSlot() == SuitTankSlotPayload.TANK_SLOT) {
                    SuitTankSlot.click(player, payload.quickMove(), false);
                } else if (payload.fromSlot() == SuitTankSlotPayload.SPARE_SLOT) {
                    SuitTankSlot.click(player, payload.quickMove(), true);
                } else {
                    SuitTankSlot.fitFrom(player, payload.fromSlot());
                }
            }
        });
    }

    private static void receiveDecompressionOnClient(DecompressionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.redplanet.client.ClientDecompression.accept(payload));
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
    public static void sendOxygen(ServerPlayer player, OxygenSyncPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
