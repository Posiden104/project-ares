package com.redplanet.mixin;

import com.redplanet.habitat.AirSpaces;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the room tracker about every block change in a server world.
 *
 * <p>{@code onBlockStateChange} runs once for every change made through {@code setBlock}, whatever made
 * it: a player, a door swinging, a piston, an explosion, another mod. No NeoForge event covers all of
 * those (doors, for one, change without notifying their neighbours), and saved rooms that missed a
 * change would hold air through a hole.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "onBlockStateChange", at = @At("HEAD"))
    private void redplanet$onBlockStateChange(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        AirSpaces.onBlockChanged((ServerLevel) (Object) this, pos, oldState, newState);
    }
}
