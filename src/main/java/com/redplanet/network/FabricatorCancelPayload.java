package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player at a fabricator screen taking {@code amount} crafts off queue line {@code index} (0 = the whole line). */
public record FabricatorCancelPayload(int containerId, int index, int amount) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<FabricatorCancelPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("fabricator_cancel"));

    public static final StreamCodec<ByteBuf, FabricatorCancelPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FabricatorCancelPayload::containerId,
            ByteBufCodecs.VAR_INT, FabricatorCancelPayload::index,
            ByteBufCodecs.VAR_INT, FabricatorCancelPayload::amount,
            FabricatorCancelPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
