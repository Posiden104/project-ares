package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A player changing what a display screen shows, from its screen: one {@code action} on line or link
 * {@code index}, with {@code text} where it needs one (a reading id, a label, the title, an alert's number).
 */
public record DisplayConfigPayload(BlockPos pos, int action, int index, String text) implements CustomPacketPayload {
    public static final int ADD_LINE = 0;
    public static final int REMOVE_LINE = 1;
    public static final int MOVE_UP = 2;
    /** Text, bar, big, graph, and round again. */
    public static final int CYCLE_STYLE = 3;
    public static final int SET_LABEL = 4;
    public static final int SET_TITLE = 5;
    public static final int UNLINK = 6;
    /** No alert, alert below the number, alert above it. */
    public static final int CYCLE_ALERT = 7;
    /** The number an alert compares with, as typed. */
    public static final int SET_ALERT_AT = 8;

    public static final CustomPacketPayload.Type<DisplayConfigPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("display_config"));

    public static final StreamCodec<ByteBuf, DisplayConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DisplayConfigPayload::pos,
            ByteBufCodecs.VAR_INT, DisplayConfigPayload::action,
            ByteBufCodecs.VAR_INT, DisplayConfigPayload::index,
            ByteBufCodecs.stringUtf8(64), DisplayConfigPayload::text,
            DisplayConfigPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
