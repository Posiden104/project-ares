package com.redplanet.habitat;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * On the Red Planet, water only stays liquid under pressure: 70% O2 pressure or more. Water that
 * appears anywhere that is not a pressurised room — poured from a bucket, melted out of ice, or flowing out of a dome through a gap —
 * boils away at once with a hiss and a puff of steam.
 *
 * <p>Hooked on NeoForge's neighbour-notify event, which fires for every block change that updates its
 * neighbours: a bucket emptying, ice melting, and each step of a flow. A waterlogged block (a slab,
 * a fence) loses its water the same way and stays itself.
 *
 * <p>Only new water is checked here. Water already standing in a room that later loses its air boils
 * off a layer at a time ({@link Decompression}), waterlogged blocks included.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class Evaporation {
    private Evaporation() {}

    @SubscribeEvent
    public static void onBlockChanged(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !RedPlanetDimensions.RED_PLANET.equals(level.dimension())) {
            return;
        }
        BlockState state = event.getState();
        boolean waterlogged = Decompression.isWaterlogged(state);
        if (!state.is(Blocks.WATER) && !waterlogged) {
            return;
        }
        BlockPos pos = event.getPos();
        if (SealedRoomCheck.water(level, pos).breathable()) {
            return;
        }
        level.setBlock(pos, waterlogged
                ? state.setValue(BlockStateProperties.WATERLOGGED, false)
                : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F,
                2.6F + (level.random.nextFloat() - level.random.nextFloat()) * 0.8F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                6, 0.3, 0.2, 0.3, 0.01);
    }
}
