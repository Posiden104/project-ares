package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A player at a fabricator screen asking for crafts: queue {@code amount} of {@code recipe}, or as many
 * as the materials allow if {@code amount} is 0. The server checks everything again.
 */
public record FabricatorQueuePayload(int containerId, ResourceLocation recipe, int amount) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<FabricatorQueuePayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("fabricator_queue"));

    public static final StreamCodec<ByteBuf, FabricatorQueuePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FabricatorQueuePayload::containerId,
            ResourceLocation.STREAM_CODEC, FabricatorQueuePayload::recipe,
            ByteBufCodecs.VAR_INT, FabricatorQueuePayload::amount,
            FabricatorQueuePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
