package com.redplanet.network;

import com.redplanet.RedPlanet;
import com.redplanet.mainframe.Route;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Where the rocket the player sits in could go, for the flight plan screen. Sent when the pilot asks for it. */
public record FlightPlanPayload(List<Option> options) implements CustomPacketPayload {
    /** The most choices one list carries. */
    public static final int MAX = 256;

    /**
     * One course and one place to land at its far end. No {@code beacon} is the usual landing spot.
     *
     * @param name    the beacon's name, or "" if it has none
     * @param flyable false if the rocket's tier can't fly the course
     * @param chosen  whether it is what the rocket is set to now
     */
    public record Option(Route route, Optional<BlockPos> beacon, String name, boolean flyable, boolean chosen) {
        static final StreamCodec<ByteBuf, Option> STREAM_CODEC = StreamCodec.composite(
                Route.STREAM_CODEC, Option::route,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Option::beacon,
                ByteBufCodecs.STRING_UTF8, Option::name,
                ByteBufCodecs.BOOL, Option::flyable,
                ByteBufCodecs.BOOL, Option::chosen,
                Option::new);
    }

    public static final CustomPacketPayload.Type<FlightPlanPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("flight_plan"));

    public static final StreamCodec<ByteBuf, FlightPlanPayload> STREAM_CODEC =
            Option.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)).map(FlightPlanPayload::new, FlightPlanPayload::options);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
