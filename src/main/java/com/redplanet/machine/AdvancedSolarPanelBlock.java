package com.redplanet.machine;

import com.mojang.serialization.MapCodec;
import com.redplanet.Tuning;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * The tier 2 solar panel: multi-junction cells, as real spacecraft fly, behind an electrostatic dust
 * shield. It makes {@link Tuning#ADVANCED_SOLAR_PEAK_PER_TICK} FE a tick at clear midday, three times a
 * basic panel, and dust settles on it at {@link Tuning#ADVANCED_SOLAR_DUST_RATE} of the rate.
 *
 * <p>In every other way it is a solar panel: it joins panel fields and cable networks, stands on solar
 * frames and trackers, and is wiped clean the same way.
 */
public class AdvancedSolarPanelBlock extends SolarPanelBlock {
    public static final MapCodec<AdvancedSolarPanelBlock> CODEC = simpleCodec(AdvancedSolarPanelBlock::new);

    public AdvancedSolarPanelBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public int peak() {
        return Tuning.ADVANCED_SOLAR_PEAK_PER_TICK;
    }

    @Override
    public float dustRate() {
        return Tuning.ADVANCED_SOLAR_DUST_RATE;
    }
}
