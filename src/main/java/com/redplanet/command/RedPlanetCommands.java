package com.redplanet.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.oxygen.PlayerOxygen;
import com.redplanet.oxygen.RedPlanetAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator commands for reaching and inspecting Mars before the rocket exists.
 *
 * <p>These are development and server-admin tools, not the intended way in — M5 replaces travel with
 * a built rocket. They are permission level 2 so they are not a survival shortcut on a public server.
 */
@EventBusSubscriber(modid = RedPlanet.MOD_ID)
public final class RedPlanetCommands {
    private RedPlanetCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("redplanet")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("travel")
                                .then(Commands.literal("mars")
                                        .executes(ctx -> travel(ctx, RedPlanetDimensions.MARS)))
                                .then(Commands.literal("overworld")
                                        .executes(ctx -> travel(ctx, Level.OVERWORLD))))
                        .then(Commands.literal("oxygen")
                                .then(Commands.literal("get").executes(RedPlanetCommands::getOxygen))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(0, Tuning.MAX_OXYGEN))
                                                .executes(RedPlanetCommands::setOxygen)))));
    }

    private static int travel(CommandContext<CommandSourceStack> ctx, ResourceKey<Level> destination)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel target = ctx.getSource().getServer().getLevel(destination);

        if (target == null) {
            ctx.getSource()
                    .sendFailure(Component.literal(
                            "Dimension " + destination.location() + " is not loaded. A datapack dimension only exists "
                                    + "in a world created with this mod installed."));
            return 0;
        }

        if (player.level().dimension().equals(destination)) {
            ctx.getSource().sendFailure(Component.literal("Already in " + destination.location() + "."));
            return 0;
        }

        BlockPos landing = findLanding(target, player.getBlockX(), player.getBlockZ());
        player.changeDimension(new DimensionTransition(
                target,
                landing.getBottomCenter(),
                Vec3.ZERO,
                player.getYRot(),
                player.getXRot(),
                DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET)));

        ctx.getSource().sendSuccess(() -> Component.literal("Travelled to " + destination.location() + "."), true);
        return 1;
    }

    /**
     * Picks somewhere to stand, and makes sure it is actually standable.
     *
     * <p>Reads the height off the chunk rather than the level: {@code Level.getHeight} returns the
     * minimum build height when the chunk is not loaded yet, which reads as "no ground here" and
     * drops the player inside the terrain. {@code getChunk} generates the chunk first, which is fine
     * for a one-off teleport.
     */
    private static BlockPos findLanding(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
        BlockPos feet = new BlockPos(x, Mth.clamp(y, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2), z);

        // A pad, so an empty column cannot drop the player out of the world.
        if (level.getBlockState(feet.below()).isAir()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pad = feet.below().offset(dx, 0, dz);
                    if (level.getBlockState(pad).isAir()) {
                        level.setBlockAndUpdate(pad, Blocks.RED_SANDSTONE.defaultBlockState());
                    }
                }
            }
        }

        // Room for feet and head.
        for (int dy = 0; dy < 2; dy++) {
            BlockPos clear = feet.above(dy);
            if (!level.getBlockState(clear).isAir()) {
                level.setBlockAndUpdate(clear, Blocks.AIR.defaultBlockState());
            }
        }

        return feet;
    }

    private static int getOxygen(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
        int seconds = oxygen.getOxygen() / 20;
        ctx.getSource()
                .sendSuccess(
                        () -> Component.literal(String.format(
                                "Oxygen %d/%d (%.0f%%, about %dm %02ds of air)",
                                oxygen.getOxygen(), Tuning.MAX_OXYGEN, oxygen.fraction() * 100.0F,
                                seconds / 60, seconds % 60)),
                        false);
        return oxygen.getOxygen();
    }

    private static int setOxygen(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int ticks = IntegerArgumentType.getInteger(ctx, "ticks");
        PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
        oxygen.setOxygen(ticks);
        oxygen.invalidateSync();
        ctx.getSource().sendSuccess(() -> Component.literal("Oxygen set to " + ticks + "."), true);
        return ticks;
    }
}
