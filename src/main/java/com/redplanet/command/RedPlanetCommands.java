package com.redplanet.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.redplanet.RedPlanet;
import com.redplanet.RedPlanetDimensions;
import com.redplanet.Tuning;
import com.redplanet.environment.Landing;
import com.redplanet.habitat.AirReading;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import com.redplanet.habitat.SealedRoomCheck;
import com.redplanet.oxygen.PlayerOxygen;
import com.redplanet.oxygen.RedPlanetAttachments;
import com.redplanet.weather.DustStorm;
import com.redplanet.weather.MeteorShower;
import com.redplanet.worldgen.CrashSite;
import com.redplanet.worldgen.CrashSiteData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator commands for moving between worlds and inspecting survival state.
 *
 * <p>These are development and server-admin tools, not the intended way to travel — M5 replaces that
 * with a built rocket. They are permission level 2 so they are not a survival shortcut on a public
 * server.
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
                                .then(Commands.literal("planet")
                                        .executes(ctx -> travel(ctx, RedPlanetDimensions.RED_PLANET)))
                                .then(Commands.literal("overworld")
                                        .executes(ctx -> travel(ctx, Level.OVERWORLD))))
                        .then(Commands.literal("oxygen")
                                .then(Commands.literal("get").executes(RedPlanetCommands::getOxygen))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(0, Tuning.PLAYER_MAX_OXYGEN))
                                                .executes(RedPlanetCommands::setOxygen))))
                        .then(Commands.literal("sealed").executes(RedPlanetCommands::checkSealed))
                        .then(Commands.literal("rooms").executes(RedPlanetCommands::listRooms))
                        .then(Commands.literal("pressure").then(Commands.argument("percent",
                                        com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0, 110.0))
                                .executes(RedPlanetCommands::setPressure)))
                        .then(Commands.literal("co2").then(Commands.argument("percent",
                                        com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0, 100.0))
                                .executes(RedPlanetCommands::setCo2)))
                        .then(Commands.literal("crashsite")
                                .then(Commands.literal("build").executes(RedPlanetCommands::buildCrashSite))
                                .then(Commands.literal("locker").executes(RedPlanetCommands::addLocker)))
                        .then(Commands.literal("storm")
                                .then(Commands.literal("status").executes(RedPlanetCommands::stormStatus))
                                .then(Commands.literal("start")
                                        .executes(ctx -> setStorm(ctx, DustStorm.Phase.RISING)))
                                .then(Commands.literal("full")
                                        .executes(ctx -> setStorm(ctx, DustStorm.Phase.RAGING)))
                                .then(Commands.literal("end")
                                        .executes(ctx -> setStorm(ctx, DustStorm.Phase.FADING)))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> setStorm(ctx, DustStorm.Phase.CALM)))
                                .then(Commands.literal("in").then(Commands.argument("seconds",
                                                com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                        .executes(ctx -> calmFor(ctx, false)))))
                        .then(Commands.literal("meteors")
                                .then(Commands.literal("status").executes(RedPlanetCommands::meteorStatus))
                                .then(Commands.literal("start").executes(ctx -> setMeteors(ctx, true)))
                                .then(Commands.literal("end").executes(ctx -> setMeteors(ctx, false)))
                                .then(Commands.literal("in").then(Commands.argument("seconds",
                                                com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                        .executes(ctx -> calmFor(ctx, true))))
                                .then(Commands.literal("strike")
                                        .executes(RedPlanetCommands::meteorStrike)
                                        .then(Commands.literal("at")
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(RedPlanetCommands::meteorStrikeAt)))))
                        .then(Commands.literal("mainframe").then(Commands.literal("check").then(Commands.argument("pos",
                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .executes(RedPlanetCommands::checkMainframe))))
                        .then(com.redplanet.prefab.PrefabCommands.node()));
    }

    private static ServerLevel planet(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getServer().getLevel(RedPlanetDimensions.RED_PLANET);
    }

    private static int stormStatus(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = planet(ctx);
        if (level == null) {
            ctx.getSource().sendFailure(Component.literal("This world has no Vermillion."));
            return 0;
        }
        DustStorm storm = DustStorm.get(level);
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "Dust storm: %s, intensity %.2f, %d ticks left in this phase.",
                storm.phase(), storm.intensity(), storm.remaining())), false);
        return Math.round(storm.intensity() * 100);
    }

    private static int setStorm(CommandContext<CommandSourceStack> ctx, DustStorm.Phase phase) {
        ServerLevel level = planet(ctx);
        if (level == null) {
            ctx.getSource().sendFailure(Component.literal("This world has no Vermillion."));
            return 0;
        }
        DustStorm.get(level).enter(level, phase, level.getRandom());
        ctx.getSource().sendSuccess(() -> Component.literal("Dust storm set to " + phase + "."), true);
        return 1;
    }

    /** Calm now, with the next storm (or meteor shower) due in so many seconds. */
    private static int calmFor(CommandContext<CommandSourceStack> ctx, boolean meteors) {
        ServerLevel level = planet(ctx);
        if (level == null) {
            ctx.getSource().sendFailure(Component.literal("This world has no Vermillion."));
            return 0;
        }
        int seconds = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "seconds");
        if (meteors) {
            MeteorShower.get(level).calmFor(seconds * 20);
        } else {
            DustStorm.get(level).calmFor(level, seconds * 20);
        }
        ctx.getSource().sendSuccess(() -> Component.literal((meteors ? "Next meteor shower" : "Next dust storm")
                + " in " + seconds + " s."), true);
        return 1;
    }

    private static int meteorStatus(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = planet(ctx);
        if (level == null) {
            ctx.getSource().sendFailure(Component.literal("This world has no Vermillion."));
            return 0;
        }
        MeteorShower shower = MeteorShower.get(level);
        ctx.getSource().sendSuccess(() -> Component.literal(String.format("Meteor shower: %s, %d ticks left.",
                shower.active() ? "falling" : "calm", shower.remaining())), false);
        return shower.active() ? 1 : 0;
    }

    private static int setMeteors(CommandContext<CommandSourceStack> ctx, boolean shower) {
        ServerLevel level = planet(ctx);
        if (level == null) {
            ctx.getSource().sendFailure(Component.literal("This world has no Vermillion."));
            return 0;
        }
        MeteorShower.get(level).set(level, shower);
        ctx.getSource().sendSuccess(() -> Component.literal(shower ? "Meteor shower started." : "Meteor shower ended."), true);
        return 1;
    }

    /** Sends one ore-carrying meteor down on clear ground near the player running it. */
    private static int meteorStrike(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != RedPlanetDimensions.RED_PLANET) {
            ctx.getSource().sendFailure(Component.literal("Only on Vermillion."));
            return 0;
        }
        if (!MeteorShower.impactClear(level, player, level.getRandom(), true)) {
            ctx.getSource().sendFailure(Component.literal("No clear ground nearby for a meteor to land on."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Meteor incoming."), true);
        return 1;
    }

    /** Sends one down on exactly the column given, to try out what a hit does. */
    private static int meteorStrikeAt(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != RedPlanetDimensions.RED_PLANET) {
            ctx.getSource().sendFailure(Component.literal("Only on Vermillion."));
            return 0;
        }
        BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");
        if (!MeteorShower.aimAt(level, player, pos.getX(), pos.getZ(), true)) {
            ctx.getSource().sendFailure(Component.literal("That spot is not loaded."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Meteor incoming."), true);
        return 1;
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

        BlockPos landing = Landing.find(target, player.getBlockX(), player.getBlockZ());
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

    private static int getOxygen(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        PlayerOxygen oxygen = player.getData(RedPlanetAttachments.OXYGEN);
        int seconds = oxygen.getOxygen() / 20;
        ctx.getSource()
                .sendSuccess(
                        () -> Component.literal(String.format(
                                "Oxygen %d/%d (%.0f%%, about %dm %02ds of air)",
                                oxygen.getOxygen(), Tuning.PLAYER_MAX_OXYGEN, oxygen.fraction() * 100.0F,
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

    /**
     * Builds the wreck at the command's position, replacing this world's record of where it is.
     * For an existing world that predates the crash site, or for testing.
     */
    private static int buildCrashSite(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos at = BlockPos.containing(ctx.getSource().getPosition());
        BlockPos origin = CrashSite.build(level, at.getX(), at.getZ(), CrashSiteData.get(level));
        ctx.getSource().sendSuccess(() -> Component.literal("Crash site built at " + origin.toShortString() + "."), true);
        return 1;
    }

    /** Hands out another crew locker in this world's wreck. */
    private static int addLocker(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        CrashSiteData site = CrashSiteData.get(level);
        if (!site.isBuilt()) {
            ctx.getSource().sendFailure(Component.literal("There is no crash site in this world yet."));
            return 0;
        }
        boolean placed = CrashSite.placeLocker(level, site);
        if (!placed) {
            ctx.getSource().sendFailure(Component.literal("Every locker slot in the wreck is taken."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Locker placed."), true);
        return 1;
    }

    /** Reports the air where the player stands, for checking a build by hand. */
    private static int checkSealed(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        AirReading air = SealedRoomCheck.player(player);
        AirSpace room = AirSpaces.trackedAt(player.serverLevel(), BlockPos.containing(player.getEyePosition()));
        if (room == null) {
            room = AirSpaces.trackedAt(player.serverLevel(), player.blockPosition());
        }
        String message;
        if (air == AirReading.ATMOSPHERE) {
            message = "This world has an atmosphere.";
        } else if (!air.enclosed()) {
            message = "Not sealed: open to the sky, more than " + Tuning.SEAL_MAX_VOLUME
                    + " blocks, or you are not in a room.";
        } else {
            message = String.format(java.util.Locale.ROOT,
                    "Sealed: %d blocks, %s. Pressure %.1f%%, O2 %.1f%%, CO2 %.2f%%. %s.",
                    air.volume(), room == null ? "no air yet (not tracked)" : String.format(java.util.Locale.ROOT, "%.1f blocks of air", room.air()),
                    air.pressure() * 100.0, air.o2Pressure() * 100.0, air.co2Fraction() * 100.0,
                    air.breathable() ? "Breathable" : air.thin() ? "Thin" : "Not breathable");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return air.enclosed() ? (int) Math.round(air.pressure() * 100.0) : -1;
    }

    /** Lists the rooms holding air within 64 blocks of the command, nearest first. */
    private static int listRooms(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 at = ctx.getSource().getPosition();
        java.util.List<AirSpace> near = new java.util.ArrayList<>();
        for (AirSpace room : com.redplanet.habitat.AirData.get(level).spaces()) {
            if (BlockPos.of(room.anyCell()).getCenter().distanceTo(at) <= 64.0) {
                near.add(room);
            }
        }
        near.sort(java.util.Comparator.comparingDouble(room -> BlockPos.of(room.anyCell()).getCenter().distanceTo(at)));
        StringBuilder text = new StringBuilder(near.size() + " room(s) within 64 blocks.");
        for (AirSpace room : near) {
            text.append(String.format(java.util.Locale.ROOT, "%n %s: %d blocks, %.2f air, %.1f%%, CO2 %.4f (%.2f%%)",
                    BlockPos.of(room.anyCell()).toShortString(), room.volume(), room.air(), room.pressure() * 100.0,
                    room.co2(), room.co2Fraction() * 100.0));
            if (room.leaking()) {
                text.append(" LEAKING (").append(room.holes().size()).append(" hole cells)");
            }
        }
        ctx.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
        return near.size();
    }

    /** Sets the pressure of the room at the command's position (a player's eyes, if a player), for testing. */
    private static int setPressure(CommandContext<CommandSourceStack> ctx) {
        double percent = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "percent");
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 at = ctx.getSource().getEntity() != null
                ? ctx.getSource().getEntity().getEyePosition() : ctx.getSource().getPosition();
        AirSpace room = AirSpaces.roomAt(level, BlockPos.containing(at));
        if (room == null) {
            room = AirSpaces.roomAt(level, BlockPos.containing(at).below());
        }
        if (room == null) {
            ctx.getSource().sendFailure(Component.literal("Not in a sealed room."));
            return 0;
        }
        AirSpaces.setPressure(level, room, percent / 100.0);
        ctx.getSource().sendSuccess(() -> Component.literal("Room pressure set to " + percent + "%."), true);
        return 1;
    }

    /** Sets the CO2 share of the room at the source, keeping its total air. For testing. */
    private static int setCo2(CommandContext<CommandSourceStack> ctx) {
        double percent = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "percent");
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 at = ctx.getSource().getEntity() != null
                ? ctx.getSource().getEntity().getEyePosition() : ctx.getSource().getPosition();
        AirSpace room = AirSpaces.roomAt(level, BlockPos.containing(at));
        if (room == null) {
            room = AirSpaces.roomAt(level, BlockPos.containing(at).below());
        }
        if (room == null) {
            ctx.getSource().sendFailure(Component.literal("Not in a sealed room."));
            return 0;
        }
        AirSpaces.setCo2(level, room, percent / 100.0);
        ctx.getSource().sendSuccess(() -> Component.literal("Room CO2 set to " + percent + "%."), true);
        return 1;
    }

    /** Checks the mainframe whose terminal is at {@code pos}, as a wrench on it would. */
    private static int checkMainframe(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.core.BlockPos pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos");
        net.minecraft.server.level.ServerLevel level = ctx.getSource().getLevel();
        if (!(level.getBlockEntity(pos) instanceof com.redplanet.mainframe.MainframeTerminalBlockEntity terminal)) {
            ctx.getSource().sendFailure(net.minecraft.network.chat.Component.literal("No mainframe terminal there."));
            return 0;
        }
        net.minecraft.network.chat.Component message = terminal.assemble(level, null);
        ctx.getSource().sendSuccess(() -> message, false);
        return terminal.formed() ? 1 : 0;
    }
}
