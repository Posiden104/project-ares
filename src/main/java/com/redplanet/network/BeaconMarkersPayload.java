package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** The signal beacons whose range reaches this player, for the HUD markers. Replaces the last list. */
public record BeaconMarkersPayload(List<BlockPos> beacons) implements CustomPacketPayload {
    /** The most markers one packet carries. */
    public static final int MAX = 256;

    public static final CustomPacketPayload.Type<BeaconMarkersPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("beacon_markers"));

    public static final StreamCodec<ByteBuf, BeaconMarkersPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), BeaconMarkersPayload::beacons,
            BeaconMarkersPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
