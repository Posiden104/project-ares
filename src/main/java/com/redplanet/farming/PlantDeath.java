package com.redplanet.farming;

import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.habitat.AirSpaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Plants die in thin air: below {@link Tuning#THIN_O2_PRESSURE} O2, at once.
 *
 * <ul>
 *   <li>Leaves wither away; logs are left standing.</li>
 *   <li>Potatoes, carrots and beetroot are pulled up whole: whatever they would drop if harvested is
 *       left on the ground, to be collected before it despawns.</li>
 *   <li>Everything else that grows (wheat, saplings, flowers, grass, cane, cactus, vines) dies and is
 *       gone.</li>
 * </ul>
 *
 * <p>Inside a room this happens as the room loses its air: the same round that boils off its water
 * ({@code Decompression}) finds the plants touching it. A plant set down somewhere already without air
 * dies as it is placed, and one the rounds missed dies the next time it tries to grow
 * ({@link DomeGrowth}).
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class PlantDeath {
    private PlantDeath() {}

    /** Whether this is something that needs air to live. Logs and wood do not count. */
    public static boolean isPlant(BlockState state) {
        Block block = state.getBlock();
        return state.is(BlockTags.LEAVES)
                || block instanceof BushBlock
                || block instanceof SugarCaneBlock
                || block instanceof CactusBlock
                || block instanceof BambooStalkBlock
                || block instanceof VineBlock
                || block instanceof CocoaBlock;
    }

    /** Root crops: harvested rather than lost. */
    private static boolean isRootCrop(BlockState state) {
        return state.is(Blocks.POTATOES) || state.is(Blocks.CARROTS) || state.is(Blocks.BEETROOTS);
    }

    /** Kills one plant, as above. */
    public static void kill(ServerLevel level, BlockPos pos, BlockState state) {
        if (isRootCrop(state)) {
            Block.dropResources(state, level, pos);
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                3, 0.25, 0.2, 0.25, 0.01);
    }

    /** The plants touching a room in thin air go together, with one sound for them all. */
    public static void witherSound(ServerLevel level, BlockPos at) {
        level.playSound(null, at, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 0.8F, 0.6F);
    }

    /** Whether the air around this position is too thin for a plant. Off the Red Planet, never. */
    public static boolean airTooThin(ServerLevel level, BlockPos pos) {
        return level.dimension() == RedPlanetDimensions.RED_PLANET
                && AirSpaces.readAround(level, pos).o2Pressure() < Tuning.THIN_O2_PRESSURE;
    }

    /** A plant set down without air dies on the spot (seeds and saplings are not wasted on a hope). */
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isPlant(event.getPlacedBlock())
                || event.getPlacedBlock().is(BlockTags.LEAVES)) {
            return;
        }
        BlockPos pos = event.getPos();
        level.getServer().execute(() -> {
            BlockState now = level.getBlockState(pos);
            if (isPlant(now) && airTooThin(level, pos)) {
                kill(level, pos, now);
                witherSound(level, pos);
            }
        });
    }
}
