package com.redplanet.client;

import com.redplanet.RedPlanetDimensions;
import com.redplanet.RedPlanetSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sand and grit pattering on glass in a dust storm: a constant patter out in the open (on the visor),
 * and, half as loud, inside a habitat within a few blocks of a window onto the outside.
 *
 * <p>The patter follows the storm's strength like the wind does. The visor's single "tink" each time
 * the storm wears the suit plays on top, as before.
 */
public final class GritSound extends AbstractTickableSoundInstance {
    private static final float MAX_VOLUME = 0.5F;
    /** How much of it comes through a window, indoors. */
    private static final float THROUGH_GLASS = 0.5F;
    private static final float EASE = 0.06F;
    /** How far from the player a window is listened for. */
    private static final int WINDOW_REACH = 3;
    /** How often the windows around are looked for again. */
    private static final int WINDOW_CHECK = 10;

    private static GritSound playing;
    private static boolean nearWindow;
    private static int checkIn;

    private GritSound() {
        super(RedPlanetSounds.GRIT_ON_GLASS.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.volume = 0.0001F;
    }

    /** Called once per client tick with the storm's other effects. */
    static void tickClient() {
        if (--checkIn <= 0) {
            checkIn = WINDOW_CHECK;
            nearWindow = findWindow();
        }
        if (playing != null && !playing.isStopped()) {
            return;
        }
        playing = null;
        if (target() > 0.002F) {
            playing = new GritSound();
            Minecraft.getInstance().getSoundManager().play(playing);
        }
    }

    private static float target() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || minecraft.level.dimension() != RedPlanetDimensions.RED_PLANET) {
            return 0.0F;
        }
        float intensity = ClientStormState.intensity(1.0F);
        if (intensity <= 0.0F) {
            return 0.0F;
        }
        boolean indoors = ClientOxygenState.hasState() && ClientOxygenState.sheltered();
        float place = indoors ? (nearWindow ? THROUGH_GLASS : 0.0F) : 1.0F;
        return intensity * intensity * MAX_VOLUME * place;
    }

    /**
     * Whether there is a window near the player that the storm can reach: glass within a few blocks
     * with open sky on one of its sides.
     */
    private static boolean findWindow() {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null || minecraft.player == null || ClientStormState.intensity(1.0F) <= 0.0F) {
            return false;
        }
        BlockPos centre = BlockPos.containing(minecraft.player.getEyePosition());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -WINDOW_REACH; dx <= WINDOW_REACH; dx++) {
            for (int dy = -WINDOW_REACH; dy <= WINDOW_REACH; dy++) {
                for (int dz = -WINDOW_REACH; dz <= WINDOW_REACH; dz++) {
                    cursor.setWithOffset(centre, dx, dy, dz);
                    if (isGlass(level.getBlockState(cursor)) && facesSky(level, cursor)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isGlass(BlockState state) {
        return state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS)
                || state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)
                || state.is(com.redplanet.block.RedPlanetBlocks.CRACKED_VIEWPORT.get())
                || state.is(com.redplanet.block.RedPlanetBlocks.BULKHEAD_VIEWPORT.get());
    }

    private static boolean facesSky(Level level, BlockPos glass) {
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) {
                continue;
            }
            BlockPos next = glass.relative(side);
            if (level.getBlockState(next).isAir() && level.canSeeSky(next)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        float target = target();
        this.volume = Mth.lerp(EASE, this.volume, target);
        if (target <= 0.0F && this.volume < 0.002F) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
