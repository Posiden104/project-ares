package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The pilot pressed the launch key. It carries nothing: the server works out which rocket from what the
 * sender is riding, and checks everything else itself, so a modified client can't claim anything.
 */
public record RocketLaunchPayload() implements CustomPacketPayload {
    public static final RocketLaunchPayload INSTANCE = new RocketLaunchPayload();

    public static final CustomPacketPayload.Type<RocketLaunchPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("rocket_launch"));

    public static final StreamCodec<ByteBuf, RocketLaunchPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
