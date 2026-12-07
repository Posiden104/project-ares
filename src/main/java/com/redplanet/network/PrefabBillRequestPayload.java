package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A client asking what a blueprint's kit needs, the first time it shows the kit's tooltip. */
public record PrefabBillRequestPayload(ResourceLocation blueprint) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PrefabBillRequestPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("prefab_bill_request"));

    public static final StreamCodec<ByteBuf, PrefabBillRequestPayload> STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.map(PrefabBillRequestPayload::new, PrefabBillRequestPayload::blueprint);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
