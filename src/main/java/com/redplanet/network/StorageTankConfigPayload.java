package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player setting what a storage tank does from its screen. */
public record StorageTankConfigPayload(BlockPos pos, int mode, int redstone, boolean emergency)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StorageTankConfigPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("storage_tank_config"));

    public static final StreamCodec<ByteBuf, StorageTankConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StorageTankConfigPayload::pos,
            ByteBufCodecs.VAR_INT, StorageTankConfigPayload::mode,
            ByteBufCodecs.VAR_INT, StorageTankConfigPayload::redstone,
            ByteBufCodecs.BOOL, StorageTankConfigPayload::emergency,
            StorageTankConfigPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
