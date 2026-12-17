package com.redplanet.rocket;

import com.redplanet.RedPlanetSounds;
import com.redplanet.Tuning;
import com.redplanet.advancement.Milestones;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.SpaceSuit;
import com.redplanet.item.WrenchItem;
import com.redplanet.mainframe.CoursePlotItem;
import com.redplanet.mainframe.Route;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.jetbrains.annotations.Nullable;

/**
 * A rocket standing on a launch pad, or on bare ground on a moon. One seat, two propellant tanks the fuel
 * loader fills, and a flight computer slot for a course plot. Tier 1 reaches Vanguard, tier 2 Sentinel,
 * tier 3 the Overworld.
 *
 * <p>Tier 3 is the ship, the same entity grown bigger: it stands on a heavy pad, and its nuclear engine takes
 * methane alone, so it has no oxygen tank.
 *
 * <p>The server owns the whole flight. The pilot's client sends one launch request
 * ({@link com.redplanet.network.RocketLaunchPayload}), which {@link #requestLaunch} checks: the sender is
 * seated, the rocket is on a finished pad with open sky, a course plot for a route from this world is in
 * it or in its pad and its tier reaches the far end, and the tanks hold a launch. Then a 10 second countdown, which the
 * pilot can stop by pressing the key again or leaving the seat, ignition, and a climb to orbit.
 *
 * <p>At orbit height the rocket and its rider move to the far world together, arrive high above it and
 * come down slowly to the spot {@link RocketLandings} picks: the landing beacon chosen in the flight plan, the pad
 * it last left from there, a moon's last landing site, or a flat spot. Landing costs no fuel. A launch from a moon needs no pad and burns
 * {@link Tuning#MOON_LAUNCH_SHARE} of a launch from Vermillion, so a full tank gets there and back. If the far
 * world is missing the rocket comes back down to its pad. The ship comes into the Overworld's thick air on its
 * heat shield, glowing ({@link #reentry}); a launch from there needs a pad and burns as much as one from
 * Vermillion.
 *
 * <p>A rocket saved mid-flight (a restart, its chunk unloading, the pilot logging out) loads back on its
 * pad, landed, and puts its rider down beside it.
 */
public class RocketEntity extends Entity implements PropellantHandler, IEntityWithComplexSpawn {
    public static final int IDLE = 0;
    public static final int COUNTDOWN = 1;
    public static final int CLIMBING = 2;
    public static final int LANDING = 3;

    /** The tier from which a rocket is the big ship: heavy pad, nuclear engine, methane only. */
    public static final int SHIP_TIER = 3;
    private static final EntityDimensions SHIP_DIMENSIONS = EntityDimensions.fixed(2.4F, 8.0F);

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNTDOWN_LEFT =
            SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> METHANE =
            SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> OXYGEN =
            SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.FLOAT);
    /** The route it is set to fly as an ordinal, or -1 with no course plot in it or its pad. */
    private static final EntityDataAccessor<Integer> ROUTE =
            SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);

    /** The beacon it will land by at the far end, by name; empty for the usual spot. */
    private static final EntityDataAccessor<Component> LANDING_SITE =
            SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.COMPONENT);

    private double methane;
    private double oxygen;
    private int tier = 1;
    /** The middle block of the pad it stands on or left from, or null before it is first placed. */
    private @Nullable BlockPos pad;
    private ItemStack plot = ItemStack.EMPTY;
    private @Nullable UUID pilot;
    private int climbTicks;
    /** Loaded mid-flight: put the rider down beside the pad on the first tick. */
    private boolean setDownRider;
    /** The pad it last launched from in each world, by dimension id, so it lands back on it. */
    private final java.util.Map<String, BlockPos> lastPads = new java.util.HashMap<>();
    /** The course the pilot picked, used while a plot for it is at hand; null before anyone has picked. */
    private @Nullable Route chosen;
    /** The landing beacon the pilot picked in each world, by dimension id; none means the usual spot. */
    private final java.util.Map<String, BlockPos> beacons = new java.util.HashMap<>();
    /** Set for the moment it is copied into another world, so the copy keeps flying. */
    private boolean travelling;

    // Client: smoothing between the server's position updates, as boats do.
    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private float lerpYRot;
    private boolean engineSoundPlaying;
    private boolean reentrySoundPlaying;

    public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, IDLE);
        builder.define(COUNTDOWN_LEFT, 0);
        builder.define(METHANE, 0.0F);
        builder.define(OXYGEN, 0.0F);
        builder.define(ROUTE, -1);
        builder.define(LANDING_SITE, Component.empty());
    }

    // --- State ---

    public int state() {
        return entityData.get(STATE);
    }

    private void setState(int state) {
        entityData.set(STATE, state);
    }

    public boolean idle() {
        return state() == IDLE;
    }

    public boolean flying() {
        return state() == CLIMBING || state() == LANDING;
    }

    /**
     * How hard the air of the Overworld is heating the ship as it comes down: 1 high up, fading to 0 as it slows,
     * and 0 for anything else. Worked out from what both sides know, so nothing is sent for it.
     */
    public float reentry(double y) {
        if (state() != LANDING || !isShip() || !Level.OVERWORLD.equals(level().dimension())) {
            return 0.0F;
        }
        return (float) Mth.clamp((y - Tuning.REENTRY_END_Y) / (Tuning.REENTRY_FULL_Y - Tuning.REENTRY_END_Y), 0.0, 1.0);
    }

    public float reentry() {
        return reentry(getY());
    }

    /** Ticks left before ignition, during the countdown. */
    public int countdownLeft() {
        return entityData.get(COUNTDOWN_LEFT);
    }

    public int tier() {
        return tier;
    }

    public void setTier(int tier) {
        this.tier = Math.max(1, tier);
        refreshDimensions();
    }

    /** Whether it is the tier 3 ship rather than a small rocket. */
    public boolean isShip() {
        return tier >= SHIP_TIER;
    }

    @Override
    public EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return isShip() ? SHIP_DIMENSIONS : super.getDimensions(pose);
    }

    /** Whether it is being carried into another world this tick: its rider must not be held in the seat. */
    public boolean travelling() {
        return travelling;
    }

    public @Nullable BlockPos pad() {
        return pad;
    }

    public void setPad(@Nullable BlockPos pad) {
        this.pad = pad == null ? null : pad.immutable();
    }

    /** The route it is set to fly, from a plot aboard or in its pad. On either side. */
    public @Nullable Route route() {
        int ordinal = entityData.get(ROUTE);
        return ordinal < 0 ? null : Route.byOrdinal(ordinal);
    }

    public ItemStack plot() {
        return plot;
    }

    private void setPlot(ItemStack stack) {
        plot = stack;
        setRoute(CoursePlotItem.route(stack));
    }

    private void setRoute(@Nullable Route route) {
        entityData.set(ROUTE, route == null ? -1 : route.ordinal());
    }

    /** The landing beacon it is heading for, or empty text for the usual spot. On either side. */
    public Component landingSite() {
        return entityData.get(LANDING_SITE);
    }

    // --- The flight plan ---

    /**
     * The courses it can be set to from here: the plot aboard, then those in the pad under it. Courses its tier
     * can fly come first. Empty if none of them starts in this world.
     */
    private List<Route> courses() {
        Route.World here = Route.World.of(level().dimension());
        if (here == null) {
            return List.of();
        }
        java.util.Set<Route> found = new java.util.LinkedHashSet<>();
        if (CoursePlotItem.route(plot) != null) {
            found.add(CoursePlotItem.route(plot));
        }
        BlockPos below = BlockPos.containing(getX(), getY() - 0.5, getZ());
        if (LaunchPads.isPad(level(), below)) {
            LaunchPads.Found under = LaunchPads.findToPlace(level(), below, tier);
            if (under.finished()) {
                found.addAll(LaunchPadBlock.routes(level(), under.centre(), under.size()));
            }
        }
        return found.stream().filter(route -> route.touches(here))
                .sorted(java.util.Comparator.comparing(route -> route.tier() > tier)).toList();
    }

    /**
     * Sets the route and landing site to what would be flown now: the course picked, if there is still a plot for it,
     * else the first there is. A plot aboard that doesn't start here is shown too, so a refusal can name it.
     */
    private void refreshCourse() {
        List<Route> courses = courses();
        Route use = chosen != null && courses.contains(chosen) ? chosen
                : courses.isEmpty() ? CoursePlotItem.route(plot) : courses.getFirst();
        setRoute(use);
        LandingBeacons.Entry site = courses.isEmpty() ? null : pickedBeacon(use);
        entityData.set(LANDING_SITE, site == null ? Component.empty() : site.title());
    }

    /** The beacon picked at the far end of {@code route}, if there is one and it is on. */
    private @Nullable LandingBeacons.Entry pickedBeacon(Route route) {
        Route.World here = Route.World.of(level().dimension());
        ServerLevel far = here == null ? null : destination(route, here);
        BlockPos at = far == null ? null : beacons.get(far.dimension().location().toString());
        LandingBeacons.Entry entry = at == null ? null : LandingBeacons.get(far).at(at);
        return entry != null && entry.on() ? entry : null;
    }

    /** The flight plan key, or a choice made in its screen. Every check is made here, on the server. */
    public static void chooseFlightPlan(ServerPlayer player, com.redplanet.network.FlightPlanChoicePayload payload) {
        if (!(player.getVehicle() instanceof RocketEntity rocket) || rocket.pilot() != player || !rocket.idle()) {
            return;
        }
        if (payload.route().isEmpty()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, rocket.flightPlan());
            return;
        }
        Route route = payload.route().get();
        Route.World here = Route.World.of(rocket.level().dimension());
        ServerLevel far = rocket.courses().contains(route) ? rocket.destination(route, here) : null;
        if (far == null) {
            return;
        }
        String world = far.dimension().location().toString();
        LandingBeacons.Entry beacon = payload.beacon().map(LandingBeacons.get(far)::at).orElse(null);
        rocket.chosen = route;
        if (beacon != null && beacon.on()) {
            rocket.beacons.put(world, beacon.pos());
        } else {
            rocket.beacons.remove(world);
        }
        rocket.refreshCourse();
    }

    private com.redplanet.network.FlightPlanPayload flightPlan() {
        refreshCourse();
        Route.World here = Route.World.of(level().dimension());
        List<com.redplanet.network.FlightPlanPayload.Option> options = new ArrayList<>();
        for (Route route : courses()) {
            ServerLevel far = destination(route, here);
            if (far == null) {
                continue;
            }
            boolean flyable = route.tier() <= tier;
            boolean set = route == route();
            LandingBeacons.Entry picked = pickedBeacon(route);
            options.add(new com.redplanet.network.FlightPlanPayload.Option(route, java.util.Optional.empty(), "", flyable,
                    set && picked == null));
            for (LandingBeacons.Entry beacon : LandingBeacons.get(far).on()) {
                options.add(new com.redplanet.network.FlightPlanPayload.Option(route, java.util.Optional.of(beacon.pos()),
                        beacon.name(), flyable, set && picked != null && picked.pos().equals(beacon.pos())));
            }
        }
        return new com.redplanet.network.FlightPlanPayload(
                options.subList(0, Math.min(options.size(), com.redplanet.network.FlightPlanPayload.MAX)));
    }

    /** What one launch from here burns, as a share of a launch from Vermillion: less from a moon. */
    public double launchShare() {
        return com.redplanet.RedPlanetDimensions.isMoon(level().dimension()) ? Tuning.MOON_LAUNCH_SHARE : 1.0;
    }

    public double methaneForLaunch() {
        return (isShip() ? Tuning.NUCLEAR_LAUNCH_METHANE : Tuning.LAUNCH_METHANE) * launchShare();
    }

    public double oxygenForLaunch() {
        return isShip() ? 0.0 : Tuning.LAUNCH_OXYGEN * launchShare();
    }

    public @Nullable Player pilot() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    // --- Propellant ---

    @Override
    public double methane() {
        return level().isClientSide ? entityData.get(METHANE) : methane;
    }

    @Override
    public double oxygen() {
        return level().isClientSide ? entityData.get(OXYGEN) : oxygen;
    }

    @Override
    public double methaneCapacity() {
        return isShip() ? Tuning.SHIP_METHANE_CAPACITY : Tuning.ROCKET_METHANE_CAPACITY;
    }

    @Override
    public double oxygenCapacity() {
        return isShip() ? 0.0 : Tuning.ROCKET_OXYGEN_CAPACITY;
    }

    /** Only a rocket standing still takes fuel. */
    @Override
    public double methaneSpace() {
        return idle() ? PropellantHandler.super.methaneSpace() : 0.0;
    }

    @Override
    public double oxygenSpace() {
        return idle() ? PropellantHandler.super.oxygenSpace() : 0.0;
    }

    @Override
    public void fill(double addMethane, double addOxygen) {
        setPropellant(methane + addMethane, oxygen + addOxygen);
    }

    public void setPropellant(double methane, double oxygen) {
        this.methane = Mth.clamp(methane, 0.0, methaneCapacity());
        this.oxygen = Mth.clamp(oxygen, 0.0, oxygenCapacity());
        entityData.set(METHANE, (float) this.methane);
        entityData.set(OXYGEN, (float) this.oxygen);
    }

    // --- The launch request ---

    /**
     * The pilot's launch key. Starts the countdown if everything is ready, stops it if it is running, and
     * otherwise tells the player why not. Every check is made here, on the server.
     */
    public static void requestLaunch(ServerPlayer player) {
        if (!(player.getVehicle() instanceof RocketEntity rocket)) {
            refuse(player, Component.translatable("message.redplanet.launch.not_seated"));
            return;
        }
        rocket.launchPressed(player);
    }

    private void launchPressed(ServerPlayer player) {
        if (pilot() != player) {
            refuse(player, Component.translatable("message.redplanet.launch.not_seated"));
            return;
        }
        if (state() == COUNTDOWN) {
            abort(Component.translatable("message.redplanet.launch.aborted"));
            return;
        }
        if (!idle()) {
            refuse(player, Component.translatable("message.redplanet.launch.flying"));
            return;
        }
        Component problem = launchProblem();
        if (problem != null) {
            refuse(player, problem);
            return;
        }
        pilot = player.getUUID();
        entityData.set(COUNTDOWN_LEFT, Tuning.ROCKET_COUNTDOWN_TICKS);
        setState(COUNTDOWN);
        Route route = route();
        Route.World here = Route.World.of(level().dimension());
        player.sendSystemMessage(Component.translatable("message.redplanet.launch.countdown",
                route.other(here).title()).withStyle(ChatFormatting.GOLD));
        if (!hasWayBack(player, route.other(here))) {
            player.sendSystemMessage(Component.translatable("message.redplanet.launch.no_way_back",
                    route.other(here).title()).withStyle(ChatFormatting.YELLOW));
        }
        if (!player.isCreative() && !SpaceSuit.isComplete(player)) {
            player.sendSystemMessage(Component.translatable("message.redplanet.launch.no_suit")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    /** Whether a plot that starts at the far end goes along, aboard or on the pilot. A pad's plot stays behind. */
    private boolean hasWayBack(Player player, Route.World far) {
        Route aboard = CoursePlotItem.route(plot);
        return aboard != null && aboard.touches(far) || player.getInventory().contains(stack -> {
            Route carried = stack.getItem() instanceof CoursePlotItem ? CoursePlotItem.route(stack) : null;
            return carried != null && carried.touches(far);
        });
    }

    /** Why this rocket can't launch now, or null if it can. */
    public @Nullable Component launchProblem() {
        Level level = level();
        BlockPos below = BlockPos.containing(getX(), getY() - 0.5, getZ());
        BlockPos centre;
        if (LaunchPads.isPad(level, below)) {
            LaunchPads.Found found = LaunchPads.find(level, below, LaunchPads.sizeFor(tier));
            if (!found.finished()) {
                return Component.translatable(isShip() ? "message.redplanet.rocket.heavy_pad_unfinished"
                        : "message.redplanet.rocket.pad_unfinished", found.best(), found.needed());
            }
            centre = found.centre();
        } else if (com.redplanet.RedPlanetDimensions.isMoon(level.dimension())) {
            // A moon's low gravity needs no pad: bare, solid ground will do.
            if (!onGround() || level.getBlockState(below).isAir()) {
                return Component.translatable("message.redplanet.launch.no_ground");
            }
            centre = below;
        } else {
            return Component.translatable("message.redplanet.launch.no_pad");
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX() + dx, centre.getZ() + dz);
                if (top > centre.getY() + 1) {
                    return Component.translatable("message.redplanet.launch.sky_blocked", top - 1);
                }
            }
        }
        refreshCourse();
        Route route = route();
        if (route == null) {
            return Component.translatable("message.redplanet.launch.no_plot");
        }
        Route.World here = Route.World.of(level.dimension());
        if (here == null || !route.touches(here)) {
            return Component.translatable("message.redplanet.launch.wrong_plot", route.title());
        }
        if (route.tier() > tier) {
            return Component.translatable("message.redplanet.launch.tier", route.other(here).title(), route.tier(), tier);
        }
        if (destination(route, here) == null) {
            return Component.translatable("message.redplanet.launch.unreachable", route.other(here).title());
        }
        if (methane < methaneForLaunch() - 1.0E-6 || oxygen < oxygenForLaunch() - 1.0E-6) {
            if (isShip()) {
                return Component.translatable("message.redplanet.launch.fuel_methane",
                        String.format("%.0f", methaneForLaunch()), String.format("%.0f", methane));
            }
            return Component.translatable("message.redplanet.launch.fuel",
                    String.format("%.0f", methaneForLaunch()), String.format("%.0f", oxygenForLaunch()),
                    String.format("%.0f", methane), String.format("%.0f", oxygen));
        }
        setPad(LaunchPads.isPad(level, centre) ? centre : null);
        return null;
    }

    /** The level at the far end of a route from here, or null if that world isn't loaded. */
    private @Nullable ServerLevel destination(Route route, Route.World here) {
        if (!(level() instanceof ServerLevel server)) {
            return null;
        }
        return server.getServer().getLevel(route.other(here).level());
    }

    private static void refuse(Player player, Component why) {
        player.sendSystemMessage(why.copy().withStyle(ChatFormatting.RED));
    }

    private void abort(Component why) {
        setState(IDLE);
        entityData.set(COUNTDOWN_LEFT, 0);
        Player told = pilotPlayer();
        if (told != null) {
            told.sendSystemMessage(why.copy().withStyle(ChatFormatting.YELLOW));
        }
        pilot = null;
    }

    private @Nullable Player pilotPlayer() {
        Player seated = pilot();
        if (seated != null) {
            return seated;
        }
        return pilot == null ? null : level().getPlayerByUUID(pilot);
    }

    // --- Ticking ---

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            tickLerp();
            clientEffects();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (setDownRider) {
            setDownRider = false;
            if (pad == null) {
                // Saved in the air over bare ground: put it down on the ground before its rider.
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(getX()), Mth.floor(getZ()));
                setPos(getX(), Math.max(top, level.getMinBuildHeight() + 1), getZ());
            }
            setDownPassengers(Component.translatable("message.redplanet.launch.restored"));
        }
        switch (state()) {
            case COUNTDOWN -> tickCountdown(level);
            case CLIMBING -> tickClimb(level);
            case LANDING -> tickLanding(level);
            default -> tickIdle();
        }
        if (flying()) {
            resetFallDistance();
            for (Entity passenger : getPassengers()) {
                passenger.resetFallDistance();
            }
        }
    }

    private void tickIdle() {
        noPhysics = false;
        if (tickCount % 10 == 0) {
            refreshCourse();
        }
        if (afloat()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 motion = getDeltaMovement();
        // Gravity on the ground too: a move that doesn't push down clears onGround, and launching from a moon's bare
        // ground asks for it.
        setDeltaMovement(0.0, Math.max(motion.y - 0.04, -2.0), 0.0);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Standing on water, with no land to come down on: it floats rather than sinks with its rider. */
    private boolean afloat() {
        return !level().getFluidState(BlockPos.containing(getX(), getY() - 0.1, getZ())).isEmpty();
    }

    private void tickCountdown(ServerLevel level) {
        if (pilot() == null) {
            abort(Component.translatable("message.redplanet.launch.pilot_left"));
            return;
        }
        int left = countdownLeft() - 1;
        entityData.set(COUNTDOWN_LEFT, left);
        if (left > 0 && left % 20 == 0) {
            level.playSound(null, getX(), getY(), getZ(), RedPlanetSounds.ROCKET_COUNTDOWN.get(), SoundSource.NEUTRAL,
                    2.0F, left <= 60 ? 1.3F : 1.0F);
        }
        if (left <= 0) {
            ignite(level);
        }
    }

    private void ignite(ServerLevel level) {
        // Checked again at ignition: the pad or the tanks could have changed during the countdown.
        Route course = route();
        Component problem = launchProblem();
        if (problem == null && route() != course) {
            // The plot came out of the pad and another one is left: don't fly the pilot somewhere else.
            problem = Component.translatable("message.redplanet.launch.no_plot");
        }
        if (problem != null) {
            abort(problem);
            return;
        }
        setPropellant(methane - methaneForLaunch(), oxygen - oxygenForLaunch());
        BlockPos centre = pad;
        if (centre != null) {
            setPos(centre.getX() + 0.5, centre.getY() + 1.0, centre.getZ() + 0.5);
            lastPads.put(level.dimension().location().toString(), centre.immutable());
        }
        climbTicks = 0;
        noPhysics = true;
        setState(CLIMBING);
        level.playSound(null, getX(), getY(), getZ(), RedPlanetSounds.ROCKET_IGNITION.get(), SoundSource.NEUTRAL,
                6.0F, 1.0F);
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player player) {
                Milestones.award(player, Milestones.LIFTOFF);
            }
        }
    }

    private void tickClimb(ServerLevel level) {
        noPhysics = true;
        climbTicks++;
        double speed = Math.min(Tuning.ROCKET_CLIMB_MAX_SPEED, Tuning.ROCKET_CLIMB_ACCELERATION * climbTicks);
        setDeltaMovement(0.0, speed, 0.0);
        setPos(getX(), getY() + speed, getZ());
        if (getY() >= orbitHeight()) {
            reachOrbit();
        }
    }

    private double orbitHeight() {
        return level().getMaxBuildHeight() + Tuning.ROCKET_ORBIT_ABOVE_BUILD;
    }

    private void reachOrbit() {
        Route route = route();
        Route.World here = Route.World.of(level().dimension());
        ServerLevel far = route != null && here != null ? destination(route, here) : null;
        if (far == null) {
            // Nowhere to go (the far world went away during the climb): back down to the pad.
            tellRiders(Component.translatable("message.redplanet.launch.orbit_return").withStyle(ChatFormatting.YELLOW));
            noPhysics = false;
            setDeltaMovement(Vec3.ZERO);
            setState(LANDING);
            return;
        }
        tellRiders(Component.translatable("message.redplanet.launch.orbit", route.other(here).title())
                .withStyle(ChatFormatting.AQUA));
        travelTo(far);
    }

    /**
     * Carries the rocket and its rider into another world, high above the landing spot, still flying. Vanilla's
     * {@link Entity#changeDimension} moves the riders first and seats them again in the copy it makes.
     */
    private void travelTo(ServerLevel far) {
        BlockPos bed = pilot() instanceof ServerPlayer player && player.getRespawnDimension() == far.dimension()
                ? player.getRespawnPosition() : null;
        String world = far.dimension().location().toString();
        BlockPos picked = beacons.get(world);
        RocketLandings.Target target = RocketLandings.pick(far, lastPads.get(world), tier, bed, picked);
        if (picked != null && (target.beacon() == null || !target.beacon().pos().equals(picked))) {
            beacons.remove(world);
            tellRiders(Component.translatable("message.redplanet.launch.beacon_lost").withStyle(ChatFormatting.YELLOW));
        }
        BlockPos ground = target.ground();
        int above = Level.OVERWORLD.equals(far.dimension()) ? Tuning.REENTRY_ARRIVAL_ABOVE_BUILD
                : Tuning.ROCKET_ARRIVAL_ABOVE_BUILD;
        double arriveY = Math.max(far.getMaxBuildHeight() + above, ground.getY() + 40.0);
        travelling = true;
        Entity moved = changeDimension(new net.minecraft.world.level.portal.DimensionTransition(far,
                new Vec3(ground.getX() + 0.5, arriveY, ground.getZ() + 0.5), Vec3.ZERO, getYRot(), 0.0F,
                net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        travelling = false;
        if (moved instanceof RocketEntity copy) {
            copy.arrive(target);
        }
    }

    /** Just arrived in this world: coming down onto {@code target}. */
    private void arrive(RocketLandings.Target target) {
        travelling = false;
        setDownRider = false;
        climbTicks = 0;
        setPad(target.pad());
        landingGround = target.ground().immutable();
        noPhysics = false;
        setDeltaMovement(Vec3.ZERO);
        setState(LANDING);
        tellRiders(Component.translatable("message.redplanet.launch.arriving",
                Route.World.of(level().dimension()) == null ? Component.literal("?")
                        : Route.World.of(level().dimension()).title()).withStyle(ChatFormatting.AQUA));
        entityData.set(LANDING_SITE, target.beacon() == null ? Component.empty() : target.beacon().title());
        if (target.beacon() != null) {
            tellRiders(Component.translatable("message.redplanet.launch.by_beacon", target.beacon().title())
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private void tellRiders(Component message) {
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player player) {
                player.sendSystemMessage(message);
            }
        }
    }

    /** Where an arriving rocket is coming down, when it isn't a pad. */
    private @Nullable BlockPos landingGround;

    private void tickLanding(ServerLevel level) {
        noPhysics = false;
        double ground = pad != null ? pad.getY() + 1.0 : landingGround != null ? landingGround.getY() + 1.0
                : level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(getX()), Mth.floor(getZ()));
        double height = Math.max(0.0, getY() - ground);
        double speed = Mth.clamp(height / 30.0, Tuning.ROCKET_LANDING_MIN_SPEED, Tuning.ROCKET_LANDING_MAX_SPEED);
        setDeltaMovement(0.0, -speed, 0.0);
        move(MoverType.SELF, getDeltaMovement());
        if (height < 6.0) {
            clearBelow(level, height);
        }
        if (onGround() || afloat() || getY() <= level.getMinBuildHeight()) {
            land(level);
        }
    }

    /**
     * Blows anyone standing on the landing spot out from under it, so nobody ends up inside the rocket. Whoever is
     * still there as it touches down (boxed in by a wall, say) is put beside it.
     */
    private void clearBelow(ServerLevel level, double height) {
        net.minecraft.world.phys.AABB under = getBoundingBox().inflate(0.4, 0.0, 0.4).expandTowards(0.0, -height - 0.5, 0.0);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, under,
                e -> e.isAlive() && !e.isSpectator() && !hasPassenger(e))) {
            if (height < 0.4) {
                Vec3 spot = getDismountLocationForPassenger(living);
                living.teleportTo(spot.x, spot.y, spot.z);
                continue;
            }
            Vec3 out = living.position().subtract(position()).multiply(1.0, 0.0, 1.0);
            out = out.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : out.normalize();
            living.setDeltaMovement(out.x * 0.5, Math.max(living.getDeltaMovement().y, 0.15), out.z * 0.5);
            living.hurtMarked = true;
        }
    }

    private void land(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        setState(IDLE);
        pilot = null;
        landingGround = null;
        RocketLandings.landed(level, blockPosition().below());
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof ServerPlayer player) {
                awardLanding(level, player);
            }
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 1.0F, 0.5F);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 30, 1.0, 0.1, 1.0, 0.05);
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player player) {
                Route.World world = Route.World.of(level.dimension());
                player.sendSystemMessage(Component.translatable("message.redplanet.launch.landed",
                                world == null ? level.dimension().location().toString() : world.title())
                        .withStyle(ChatFormatting.GREEN));
                if (player instanceof ServerPlayer server && Level.OVERWORLD.equals(level.dimension())
                        && server.getRespawnDimension() != level.dimension()) {
                    player.sendSystemMessage(Component.translatable("message.redplanet.launch.sleep_here")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
    }

    private static void awardLanding(ServerLevel level, ServerPlayer player) {
        Route.World world = Route.World.of(level.dimension());
        if (world == null) {
            return;
        }
        switch (world) {
            case VANGUARD -> Milestones.award(player, Milestones.VANGUARD_LANDING);
            case SENTINEL -> Milestones.award(player, Milestones.SENTINEL_LANDING);
            case OVERWORLD -> Milestones.award(player, Milestones.HOME_LANDING);
            case VERMILLION -> {
                // By way of a moon counts too: what matters is having been home.
                if (Milestones.has(player, "home_landing")) {
                    Milestones.award(player, Milestones.ROUND_TRIP);
                }
            }
        }
    }

    /** Puts every rider down beside the rocket, safe, and tells them why. */
    private void setDownPassengers(Component why) {
        List<Entity> riders = new ArrayList<>(getPassengers());
        ejectPassengers();
        for (Entity rider : riders) {
            Vec3 spot = rider instanceof LivingEntity living ? getDismountLocationForPassenger(living)
                    : position().add(2.0, 0.0, 0.0);
            rider.resetFallDistance();
            rider.setDeltaMovement(Vec3.ZERO);
            rider.teleportTo(spot.x, spot.y, spot.z);
            if (rider instanceof Player player) {
                player.sendSystemMessage(why.copy().withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    // --- Client ---

    private void tickLerp() {
        if (lerpSteps > 0) {
            double x = getX() + (lerpX - getX()) / lerpSteps;
            double y = getY() + (lerpY - getY()) / lerpSteps;
            double z = getZ() + (lerpZ - getZ()) / lerpSteps;
            setYRot(getYRot() + Mth.wrapDegrees(lerpYRot - getYRot()) / lerpSteps);
            lerpSteps--;
            setPos(x, y, z);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpSteps = Math.max(1, steps);
    }

    @Override
    public double lerpTargetX() {
        return lerpSteps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerpSteps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerpSteps > 0 ? lerpZ : getZ();
    }

    private void clientEffects() {
        Level level = level();
        int state = state();
        double x = getX();
        double y = getY();
        double z = getZ();
        if (state == COUNTDOWN && countdownLeft() < 60) {
            // Venting before ignition.
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.CLOUD, x + (random.nextDouble() - 0.5) * 1.2, y + 0.3,
                        z + (random.nextDouble() - 0.5) * 1.2, (random.nextDouble() - 0.5) * 0.2, 0.02,
                        (random.nextDouble() - 0.5) * 0.2);
            }
        } else if (state == CLIMBING) {
            for (int i = 0; i < 6; i++) {
                double ox = (random.nextDouble() - 0.5) * (isShip() ? 1.2 : 0.6);
                double oz = (random.nextDouble() - 0.5) * (isShip() ? 1.2 : 0.6);
                level.addParticle(engineFlame(), x + ox, y - 0.1, z + oz, ox * 0.2, -0.6 - random.nextDouble() * 0.4,
                        oz * 0.2);
                level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, x + ox * 2.0, y - 0.6,
                        z + oz * 2.0, ox * 0.05, -0.05, oz * 0.05);
            }
            // Smoke spreading over the pad in the first seconds.
            if (climbTicksClient++ < 60) {
                for (int i = 0; i < 4; i++) {
                    double angle = random.nextDouble() * Math.PI * 2.0;
                    level.addParticle(ParticleTypes.LARGE_SMOKE, x, getPadTopClient(y), z, Math.cos(angle) * 0.4,
                            0.02, Math.sin(angle) * 0.4);
                }
            }
        } else if (state == LANDING && com.redplanet.RedPlanetDimensions.isMoon(level.dimension())) {
            // No air for parachutes: a gentle burn all the way down.
            for (int i = 0; i < 2; i++) {
                double ox = (random.nextDouble() - 0.5) * 0.5;
                double oz = (random.nextDouble() - 0.5) * 0.5;
                level.addParticle(engineFlame(), x + ox, y - 0.1, z + oz, ox * 0.1, -0.4, oz * 0.1);
            }
        } else if (reentry() > 0.0F) {
            // Fire round the heat shield, streaming up past the hull and trailing smoke.
            int count = Math.round(10 * reentry());
            for (int i = 0; i < count; i++) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                level.addAlwaysVisibleParticle(ParticleTypes.FLAME, true, x + cos * 1.4, y + 0.4 + random.nextDouble(),
                        z + sin * 1.4, cos * 0.05, 0.3 + random.nextDouble() * 0.3, sin * 0.05);
                if (i % 3 == 0) {
                    level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x + cos * 1.2,
                            y + 7.0 + random.nextDouble() * 2.0, z + sin * 1.2, 0.0, 0.1, 0.0);
                }
            }
        } else if (state == LANDING && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.WHITE_ASH, x, y + 4.5, z, 0.0, 0.0, 0.0);
        }
        if (state != CLIMBING) {
            climbTicksClient = 0;
        }
        boolean engine = state == CLIMBING;
        if (engine && !engineSoundPlaying) {
            com.redplanet.client.RocketSounds.playEngine(this);
        }
        engineSoundPlaying = engine;
        boolean burning = reentry() > 0.0F;
        if (burning && !reentrySoundPlaying) {
            com.redplanet.client.RocketSounds.playReentry(this);
        }
        reentrySoundPlaying = burning;
    }

    /** Burning methane is orange; methane heated by uranium comes out blue-white. */
    private net.minecraft.core.particles.SimpleParticleType engineFlame() {
        return isShip() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
    }

    private int climbTicksClient;

    private double getPadTopClient(double fallback) {
        return pad != null ? pad.getY() + 1.1 : fallback;
    }

    // --- Riding ---

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        // Nobody steers: the server flies it, so the client never takes over its movement.
        return null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        return new Vec3(0.0, isShip() ? 4.4 : 2.2, 0.0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // Off the pad, on the side the window faces.
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double out = isShip() ? 3.5 : 2.5;
        double dx = -Mth.sin(yaw) * out;
        double dz = Mth.cos(yaw) * out;
        BlockPos base = pad != null ? pad.above() : blockPosition();
        Vec3 spot = new Vec3(base.getX() + 0.5 + dx, base.getY(), base.getZ() + 0.5 + dz);
        if (level().noCollision(passenger, passenger.getBoundingBox().move(spot.subtract(passenger.position())))) {
            return spot;
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    // --- Using it ---

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (held.getItem() instanceof WrenchItem && player.isShiftKeyDown()) {
            if (!client) {
                if (!idle() || isVehicle()) {
                    player.displayClientMessage(Component.translatable("message.redplanet.rocket.busy")
                            .withStyle(ChatFormatting.RED), true);
                } else {
                    pickUp(player);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof CoursePlotItem && CoursePlotItem.route(held) != null) {
            if (!client) {
                if (!idle()) {
                    return InteractionResult.FAIL;
                }
                ItemStack old = plot;
                setPlot(held.split(1));
                // Putting a plot aboard is picking its course.
                chosen = CoursePlotItem.route(plot);
                refreshCourse();
                if (!old.isEmpty() && !player.getInventory().add(old)) {
                    player.drop(old, false);
                }
                player.displayClientMessage(Component.translatable("message.redplanet.rocket.plot_in",
                        chosen.title()).withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (player.isShiftKeyDown()) {
            if (!client && idle() && !plot.isEmpty()) {
                ItemStack out = plot;
                setPlot(ItemStack.EMPTY);
                refreshCourse();
                if (!player.getInventory().add(out)) {
                    player.drop(out, false);
                }
                player.displayClientMessage(Component.translatable("message.redplanet.rocket.plot_out"), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (!client) {
            if (!idle()) {
                return InteractionResult.FAIL;
            }
            if (player.startRiding(this)) {
                player.displayClientMessage(Component.translatable("message.redplanet.rocket.boarded",
                        Component.keybind("key.redplanet.launch")), true);
            }
        }
        return InteractionResult.sidedSuccess(client);
    }

    private void pickUp(Player player) {
        ItemStack item = new ItemStack(RedPlanetItems.rocket(tier));
        if (methane > 1.0E-6 || oxygen > 1.0E-6) {
            item.set(RedPlanetDataComponents.ROCKET_PROPELLANT.get(), new Propellant(methane, oxygen));
        }
        if (!player.getInventory().add(item)) {
            player.drop(item, false);
        }
        if (!plot.isEmpty()) {
            ItemStack out = plot;
            plot = ItemStack.EMPTY;
            if (!player.getInventory().add(out)) {
                player.drop(out, false);
            }
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    /**
     * No fall damage, to it or (as vanilla passes a vehicle's fall on) to its rider: it comes down under
     * parachutes.
     */
    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    /** Named for its tier, as its item is. */
    @Override
    protected Component getTypeName() {
        return RedPlanetItems.rocket(tier).getDescription();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(RedPlanetItems.rocket(tier));
    }

    // --- Saving ---

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("State", state());
        tag.putDouble("Methane", methane);
        tag.putDouble("Oxygen", oxygen);
        tag.putInt("Tier", tier);
        if (pad != null) {
            tag.put("Pad", NbtUtils.writeBlockPos(pad));
        }
        if (!plot.isEmpty()) {
            tag.put("Plot", plot.save(registryAccess()));
        }
        if (!lastPads.isEmpty()) {
            CompoundTag pads = new CompoundTag();
            lastPads.forEach((world, at) -> pads.put(world, NbtUtils.writeBlockPos(at)));
            tag.put("LastPads", pads);
        }
        if (chosen != null) {
            tag.putString("Course", chosen.getSerializedName());
        }
        if (!beacons.isEmpty()) {
            CompoundTag picked = new CompoundTag();
            beacons.forEach((world, at) -> picked.put(world, NbtUtils.writeBlockPos(at)));
            tag.put("Beacons", picked);
        }
        if (travelling) {
            tag.putBoolean("Travelling", true);
            // Its pad's plot stayed behind: the copy still shows the course it is on.
            tag.putInt("Route", entityData.get(ROUTE));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        // The tier first: it decides how much the tanks hold.
        setTier(tag.contains("Tier") ? tag.getInt("Tier") : 1);
        setPropellant(tag.getDouble("Methane"), tag.getDouble("Oxygen"));
        pad = NbtUtils.readBlockPos(tag, "Pad").orElse(null);
        setPlot(tag.contains("Plot") ? ItemStack.parseOptional(registryAccess(), tag.getCompound("Plot")) : ItemStack.EMPTY);
        lastPads.clear();
        CompoundTag pads = tag.getCompound("LastPads");
        for (String world : pads.getAllKeys()) {
            NbtUtils.readBlockPos(pads, world).ifPresent(at -> lastPads.put(world, at));
        }
        chosen = Route.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, net.minecraft.nbt.StringTag.valueOf(tag.getString("Course")))
                .result().orElse(null);
        beacons.clear();
        CompoundTag picked = tag.getCompound("Beacons");
        for (String world : picked.getAllKeys()) {
            NbtUtils.readBlockPos(picked, world).ifPresent(at -> beacons.put(world, at));
        }
        int saved = tag.getInt("State");
        if (tag.getBoolean("Travelling")) {
            if (tag.contains("Route")) {
                entityData.set(ROUTE, tag.getInt("Route"));
            }
            // The copy made in another world: it keeps flying, and arrive() sets it up.
            setState(saved);
            return;
        }
        if (saved != IDLE) {
            // Saved mid-flight: it comes back landed on its pad, and its rider is put down safely.
            if (pad != null) {
                setPos(pad.getX() + 0.5, pad.getY() + 1.0, pad.getZ() + 0.5);
            }
            setDownRider = true;
        }
        setState(IDLE);
        entityData.set(COUNTDOWN_LEFT, 0);
        setDeltaMovement(Vec3.ZERO);
        noPhysics = false;
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(tier);
        buffer.writeBoolean(pad != null);
        if (pad != null) {
            buffer.writeBlockPos(pad);
        }
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        setTier(buffer.readVarInt());
        pad = buffer.readBoolean() ? buffer.readBlockPos() : null;
    }

    /** A rocket item's propellant, so picking a rocket up keeps its fuel. */
    public record Propellant(double methane, double oxygen) {
        public static final com.mojang.serialization.Codec<Propellant> CODEC =
                com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                        com.mojang.serialization.Codec.DOUBLE.fieldOf("methane").forGetter(Propellant::methane),
                        com.mojang.serialization.Codec.DOUBLE.fieldOf("oxygen").forGetter(Propellant::oxygen))
                        .apply(i, Propellant::new));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Propellant> STREAM_CODEC =
                net.minecraft.network.codec.StreamCodec.composite(
                        net.minecraft.network.codec.ByteBufCodecs.DOUBLE, Propellant::methane,
                        net.minecraft.network.codec.ByteBufCodecs.DOUBLE, Propellant::oxygen,
                        Propellant::new);
    }
}
