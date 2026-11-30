package com.redplanet.network;

import com.redplanet.RedPlanet;
import com.redplanet.habitat.RoomState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells one player their own oxygen state, so the client can draw the gauge.
 *
 * <p>Purely informational — the server has already decided everything this describes. A client that
 * never receives one simply draws no gauge.
 *
 * <p>{@code oxygen}/{@code max} are the player's own air (what the bar shows); {@code tank} is the
 * worn suit tank, or -1 for none.
 *
 * <p>{@code max} travels with the value rather than being read from a client-side constant, so a
 * server that changes the tank size cannot desync the bar. The room state travels as its ordinal.
 */
public record OxygenSyncPayload(int oxygen, int max, int roomId, int tank, int tankMax, int suitFlags)
        implements CustomPacketPayload {

    /** {@link #suitFlags} bit: all four suit pieces are worn. */
    public static final int SUIT_COMPLETE = 1;
    /** {@link #suitFlags} bit: a worn piece is broken, so the tank drains faster. */
    public static final int SUIT_BREACHED = 2;

    public static final CustomPacketPayload.Type<OxygenSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("oxygen_sync"));

    public static final StreamCodec<ByteBuf, OxygenSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OxygenSyncPayload::oxygen,
            ByteBufCodecs.VAR_INT, OxygenSyncPayload::max,
            ByteBufCodecs.VAR_INT, OxygenSyncPayload::roomId,
            // Fixed-width: -1 (no tank) would cost five bytes as a VAR_INT.
            ByteBufCodecs.INT, OxygenSyncPayload::tank,
            ByteBufCodecs.VAR_INT, OxygenSyncPayload::tankMax,
            ByteBufCodecs.VAR_INT, OxygenSyncPayload::suitFlags,
            OxygenSyncPayload::new);

    public OxygenSyncPayload(int oxygen, int max, RoomState room, int tank, int tankMax, int suitFlags) {
        this(oxygen, max, room.ordinal(), tank, tankMax, suitFlags);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public RoomState room() {
        return RoomState.byId(roomId);
    }

    public float fraction() {
        return this.max <= 0 ? 0.0F : (float) this.oxygen / this.max;
    }
}
