package com.redplanet.network;

import com.redplanet.RedPlanet;
import com.redplanet.mainframe.Route;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The pilot's flight plan: with no route, a request for the list of choices; with one, the choice. The server
 * takes it only from the player seated in a rocket on the ground, and only if it is on that rocket's list.
 */
public record FlightPlanChoicePayload(Optional<Route> route, Optional<BlockPos> beacon) implements CustomPacketPayload {
    public static final FlightPlanChoicePayload ASK = new FlightPlanChoicePayload(Optional.empty(), Optional.empty());

    public static final CustomPacketPayload.Type<FlightPlanChoicePayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("flight_plan_choice"));

    public static final StreamCodec<ByteBuf, FlightPlanChoicePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Route.STREAM_CODEC), FlightPlanChoicePayload::route,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), FlightPlanChoicePayload::beacon,
            FlightPlanChoicePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
