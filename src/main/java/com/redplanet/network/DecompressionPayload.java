package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells a player they are in a leaking room: where the nearest hole is, and how hard the air is
 * rushing out (0 for not at all, about 1 at full pressure through a one-block hole). Their client
 * pulls them toward the hole and draws the wind, fog and sound.
 */
public record DecompressionPayload(double x, double y, double z, float strength) implements CustomPacketPayload {
    /** No longer in a leaking room. */
    public static final DecompressionPayload NONE = new DecompressionPayload(0.0, 0.0, 0.0, 0.0F);

    public static final CustomPacketPayload.Type<DecompressionPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("decompression"));

    public static final StreamCodec<ByteBuf, DecompressionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, DecompressionPayload::x,
            ByteBufCodecs.DOUBLE, DecompressionPayload::y,
            ByteBufCodecs.DOUBLE, DecompressionPayload::z,
            ByteBufCodecs.FLOAT, DecompressionPayload::strength,
            DecompressionPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
