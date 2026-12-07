package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * What a blueprint's kit needs, for the kit item's tooltip: its default items and how many of each.
 * Sent to the client that asked ({@link PrefabBillRequestPayload}); empty lists if there is no such
 * blueprint.
 */
public record PrefabBillPayload(ResourceLocation blueprint, List<ResourceLocation> items, List<Integer> counts)
        implements CustomPacketPayload {
    public static final int MAX = 256;

    public static final CustomPacketPayload.Type<PrefabBillPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("prefab_bill"));

    public static final StreamCodec<ByteBuf, PrefabBillPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, PrefabBillPayload::blueprint,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), PrefabBillPayload::items,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX)), PrefabBillPayload::counts,
            PrefabBillPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
