package com.redplanet.power;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Copper cable: the second tier of power cable. It joins iron cable and everything iron cable joins,
 * and carries {@link Tuning#COPPER_CABLE_THROUGHPUT} a tick where iron carries
 * {@link Tuning#CABLE_THROUGHPUT}. A network carries as much as its weakest cable, so a big base needs
 * copper all the way.
 */
public class CopperCableBlock extends CableBlock {
    public static final MapCodec<CopperCableBlock> CODEC = simpleCodec(CopperCableBlock::new);

    public CopperCableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public int throughput() {
        return Tuning.COPPER_CABLE_THROUGHPUT;
    }
}
