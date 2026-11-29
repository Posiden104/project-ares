package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The dust storm's current intensity, 0 to 1, for a client on the Red Planet to draw. */
public record StormSyncPayload(float intensity) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StormSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("storm_sync"));

    public static final StreamCodec<ByteBuf, StormSyncPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, StormSyncPayload::intensity, StormSyncPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
