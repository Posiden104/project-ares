package com.redplanet.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The air in a storage tank item, in blocks of air, and the CO2 in it. */
public record StoredAir(double air, double co2) {
    public static final Codec<StoredAir> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("air").forGetter(StoredAir::air),
            Codec.DOUBLE.fieldOf("co2").forGetter(StoredAir::co2)).apply(instance, StoredAir::new));

    public static final StreamCodec<ByteBuf, StoredAir> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, StoredAir::air,
            ByteBufCodecs.DOUBLE, StoredAir::co2,
            StoredAir::new);
}
