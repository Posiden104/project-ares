package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A player asking for something with no more to it than which thing: switching their light with the
 * light key, or opening the supply locker linked to the fabricator screen they have open.
 */
public record PlayerActionPayload(int action, int containerId) implements CustomPacketPayload {
    public static final int TOGGLE_LIGHT = 0;
    public static final int OPEN_LINKED_LOCKER = 1;
    public static final int TOGGLE_GRAVITY = 2;
    public static final int JUMP_JET = 3;
    public static final int HANGAR_REMOTE = 4;

    public static final CustomPacketPayload.Type<PlayerActionPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("player_action"));

    public static final StreamCodec<ByteBuf, PlayerActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlayerActionPayload::action,
            ByteBufCodecs.VAR_INT, PlayerActionPayload::containerId,
            PlayerActionPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
