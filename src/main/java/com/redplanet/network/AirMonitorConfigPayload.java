package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player setting a wall air monitor's redstone signal from its screen. */
public record AirMonitorConfigPayload(BlockPos pos, int signal, int threshold, boolean above)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<AirMonitorConfigPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("air_monitor_config"));

    public static final StreamCodec<ByteBuf, AirMonitorConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AirMonitorConfigPayload::pos,
            ByteBufCodecs.VAR_INT, AirMonitorConfigPayload::signal,
            ByteBufCodecs.VAR_INT, AirMonitorConfigPayload::threshold,
            ByteBufCodecs.BOOL, AirMonitorConfigPayload::above,
            AirMonitorConfigPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
