package com.redplanet.network;

import com.redplanet.RedPlanet;
import com.redplanet.habitat.AirReading;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells one player their own oxygen state, and the air where they stand.
 *
 * <p>Purely informational: the server has already decided everything this describes. A client that
 * never receives one simply draws no gauge.
 *
 * <p>{@code oxygen}/{@code max} are the player's own air (their lungs); {@code tank} is the worn suit
 * tank, or -1 for none. The room's air travels too, for the handheld air monitor and for whether the
 * storm is drawn as if indoors. The HUD shows none of it.
 *
 * @param pressure total pressure where the player stands, in tenths of a percent
 * @param o2       O2 pressure, in tenths of a percent
 * @param co2      how much of the air is CO2, in hundredths of a percent
 */
public record OxygenSyncPayload(int oxygen, int max, int tank, int tankMax, int suitFlags,
        int airFlags, int pressure, int o2, int co2) implements CustomPacketPayload {

    /** {@link #suitFlags} bit: all four suit pieces are worn. */
    public static final int SUIT_COMPLETE = 1;
    /** {@link #suitFlags} bit: a worn piece is broken, so the tank drains faster. */
    public static final int SUIT_BREACHED = 2;
    /** {@link #suitFlags} bit: the suit has taken over from room air because of the CO2. */
    public static final int SUIT_CO2 = 4;

    /** {@link #airFlags} bit: in a closed space rather than outdoors. */
    public static final int AIR_ENCLOSED = 1;
    /** {@link #airFlags} bit: somewhere with a real atmosphere. */
    public static final int AIR_ATMOSPHERE = 2;

    public static final CustomPacketPayload.Type<OxygenSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("oxygen_sync"));

    public static final StreamCodec<ByteBuf, OxygenSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                VarInt.write(buf, p.oxygen);
                VarInt.write(buf, p.max);
                // Fixed-width: -1 (no tank) would cost five bytes as a VAR_INT.
                buf.writeInt(p.tank);
                VarInt.write(buf, p.tankMax);
                VarInt.write(buf, p.suitFlags);
                VarInt.write(buf, p.airFlags);
                VarInt.write(buf, p.pressure);
                VarInt.write(buf, p.o2);
                VarInt.write(buf, p.co2);
            },
            buf -> new OxygenSyncPayload(VarInt.read(buf), VarInt.read(buf), buf.readInt(), VarInt.read(buf),
                    VarInt.read(buf), VarInt.read(buf), VarInt.read(buf), VarInt.read(buf), VarInt.read(buf)));

    public static OxygenSyncPayload of(int oxygen, int max, int tank, int tankMax, int suitFlags, AirReading air) {
        int flags = (air.enclosed() ? AIR_ENCLOSED : 0) | (air == AirReading.ATMOSPHERE ? AIR_ATMOSPHERE : 0);
        return new OxygenSyncPayload(oxygen, max, tank, tankMax, suitFlags, flags,
                permille(air.pressure()), permille(air.o2Pressure()),
                (int) Math.round(Math.max(0.0, air.co2Fraction()) * 10000.0));
    }

    private static int permille(double fraction) {
        return (int) Math.round(Math.max(0.0, fraction) * 1000.0);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
