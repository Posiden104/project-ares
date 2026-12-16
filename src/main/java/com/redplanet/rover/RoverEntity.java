package com.redplanet.rover;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.BatteryCellItem;
import com.redplanet.item.OxygenTankItem;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.SpaceSuit;
import com.redplanet.item.WrenchItem;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The open rover: two seats on a battery-powered chassis, with an air tank that feeds the riders'
 * suits and a cargo bay.
 *
 * <p>A {@link LivingEntity} rather than a plain entity, for what comes with one: health, the step
 * height attribute (it climbs 1-block steps; the pressurised rover, 2), gravity and fall damage, and vanilla's ridden
 * movement. Like a horse, it is driven by the driver's own client, which sends its position to the
 * server; the server works out the power spent from how far it moved.
 *
 * <p>W and S work the throttle, A and D steer, the mouse looks around. The first passenger drives.
 */
public class RoverEntity extends LivingEntity {
    public static final int CARGO_SLOTS = 18;

    private static final EntityDataAccessor<Integer> ENERGY =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AIR =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LIGHTS =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.BOOLEAN);
    /** On a charging pad that is giving it power or air, for the driving display. */
    private static final EntityDataAccessor<Boolean> CHARGING =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ticks left before {@link #CHARGING} goes off, unless a pad marks it again (server). */
    private int chargingTicks;
    /** Its upgrades, as {@link RoverUpgrade} bits. */
    private static final EntityDataAccessor<Integer> UPGRADES =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.INT);
    /** Dust on its roof panel, 0 to {@link Tuning#SOLAR_DUST_MAX}. */
    private static final EntityDataAccessor<Integer> DUST =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.INT);
    /** Gas in the fuel cell's tank, in blocks, and which gas: 0 none, 1 hydrogen, 2 methane. */
    private static final EntityDataAccessor<Float> FUEL =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FUEL_GAS =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.INT);
    /** What the roof panel made last time it looked, per tick (server). */
    private float solarRate;
    /** Ticks of dust settled toward the next level (server). */
    private int dustProgress;
    /** Power made by the panel or the fuel cell but not yet a whole FE (server). */
    private double powerMade;

    private final Cargo cargo = new Cargo();

    /** The driver's throttle, -reverse share to 1. Only meaningful on the driving client. */
    private float throttle;
    /** How far the rover turned this tick, so the riders turn with it. */
    private float deltaRotation;
    /** Power owed for distance moved but not yet a whole FE (server). */
    private double powerOwed;
    /** Where the rover was last tick, for distance and crash speed (server). */
    private @Nullable Vec3 lastPosition;
    private double lastSpeed;
    /** How far the rover has rolled, in blocks (client, for turning the wheels). */
    public float wheelSpin;
    public float wheelSpinO;

    public RoverEntity(EntityType<? extends RoverEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.ROVER_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, Tuning.ROVER_SPEED)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENERGY, 0);
        builder.define(AIR, 0);
        builder.define(LIGHTS, false);
        builder.define(CHARGING, false);
        builder.define(UPGRADES, 0);
        builder.define(DUST, 0);
        builder.define(FUEL, 0.0F);
        builder.define(FUEL_GAS, 0);
    }

    // --- Upgrades ---

    public int upgrades() {
        return entityData.get(UPGRADES);
    }

    public boolean has(RoverUpgrade upgrade) {
        return upgrade.in(upgrades());
    }

    public void setUpgrades(int bits) {
        entityData.set(UPGRADES, bits);
        applySpeed();
    }

    /** Whether upgrade items can be fitted: the factory rovers. A rover built by hand takes blocks instead. */
    protected boolean acceptsUpgrades() {
        return true;
    }

    /** Top speed before the alloy chassis. */
    protected double baseSpeed() {
        return Tuning.ROVER_SPEED;
    }

    /** Sets the speed attribute from the chassis it was built on. */
    protected void applySpeed() {
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(baseSpeed() * (has(RoverUpgrade.ALLOY) ? Tuning.ROVER_ALLOY_SPEED : 1.0));
        }
    }

    /** The roof panel's clear-midday output per tick, or 0 with none. */
    public int solarPeak() {
        return has(RoverUpgrade.SOLAR) ? Tuning.ROVER_SOLAR_PEAK_PER_TICK : 0;
    }

    public int dust() {
        return entityData.get(DUST);
    }

    /** Wipes the roof panel; returns whether there was dust to wipe. */
    public boolean wipe() {
        if (dust() == 0) {
            return false;
        }
        entityData.set(DUST, 0);
        dustProgress = 0;
        return true;
    }

    /** What the roof panel made per tick at its last look (server). */
    public float solarRate() {
        return solarRate;
    }

    public double fuel() {
        return entityData.get(FUEL);
    }

    /** The gas in the fuel tank, or null while it is empty. */
    public @Nullable com.redplanet.gas.Gas fuelGas() {
        return switch (entityData.get(FUEL_GAS)) {
            case 1 -> com.redplanet.gas.Gas.H2;
            case 2 -> com.redplanet.gas.Gas.CH4;
            default -> null;
        };
    }

    private void setFuel(@Nullable com.redplanet.gas.Gas gas, double amount) {
        if (gas == null || amount <= 1.0E-6) {
            entityData.set(FUEL, 0.0F);
            entityData.set(FUEL_GAS, 0);
        } else {
            entityData.set(FUEL, (float) Math.min(amount, Tuning.ROVER_FUEL_CAPACITY));
            entityData.set(FUEL_GAS, gas == com.redplanet.gas.Gas.H2 ? 1 : 2);
        }
    }

    /** Whether the fuel tank takes this gas now: hydrogen or methane, and not mixed with the other. */
    public boolean takesFuel(com.redplanet.gas.Gas gas) {
        return has(RoverUpgrade.FUEL_CELL) && (gas == com.redplanet.gas.Gas.H2 || gas == com.redplanet.gas.Gas.CH4)
                && (fuelGas() == null || fuelGas() == gas) && fuel() < Tuning.ROVER_FUEL_CAPACITY - 1.0E-3;
    }

    /** Puts up to {@code amount} of {@code gas} in the fuel tank; returns how much went in. */
    public double addFuel(com.redplanet.gas.Gas gas, double amount) {
        if (!takesFuel(gas)) {
            return 0.0;
        }
        double added = Math.max(0.0, Math.min(amount, Tuning.ROVER_FUEL_CAPACITY - fuel()));
        setFuel(gas, fuel() + added);
        return added;
    }

    /** From its middle to its tow hitch at the back, in blocks. */
    public double hitchBack() {
        return 1.95;
    }

    /** It does not bump into its own trailer. */
    @Override
    public boolean canCollideWith(Entity other) {
        if (other instanceof TrailerEntity trailer && trailer.rover() == this) {
            return false;
        }
        return super.canCollideWith(other);
    }

    /** Power owed for towing, added to what driving costs (the trailer pays it through here). */
    public void addTowCost(double fe) {
        powerOwed += fe;
    }

    /** Whether a charging pad is filling it right now. */
    public boolean charging() {
        return entityData.get(CHARGING);
    }

    /** A pad gave it power or air this tick. */
    public void markCharging() {
        chargingTicks = 10;
        if (!charging()) {
            entityData.set(CHARGING, true);
        }
    }

    // --- What kind of rover: the pressurised rover overrides these ---

    /** The battery, in FE. */
    public int batteryCapacity() {
        return Tuning.ROVER_BATTERY;
    }

    /** The air tank, in suit-tank units. */
    public int airCapacity() {
        return Tuning.ROVER_AIR_CAPACITY;
    }

    /** Power spent for each block moved. */
    protected double costPerBlock() {
        return Tuning.ROVER_COST_PER_BLOCK;
    }

    /** How many can ride: the first drives. */
    protected int seats() {
        return 2;
    }

    /** Whether riders need a whole suit: the open rover is outside. */
    public boolean needsSuit() {
        return true;
    }

    /** Whether this rider needs a whole suit to stay aboard: in the open rover, everyone. */
    protected boolean needsSuitFor(Entity passenger) {
        return needsSuit();
    }

    /** Whether {@code player} needs a whole suit to get in. */
    protected boolean needsSuitToBoard(Player player) {
        return needsSuit();
    }

    /** Whether {@code rider} sits in a cabin with air to breathe: never, in the open rover. */
    public boolean cabinAir(Player rider) {
        return false;
    }

    /** The id a rover bunk points at, or null for a rover with no bunk ({@link RoverBunk}). */
    public @Nullable java.util.UUID bunkId() {
        return null;
    }

    /** Where the headlight beams start, or null if it has no headlights. */
    public @Nullable Vec3 headlightOrigin() {
        // On the bull bar.
        return position().add(0.0, 0.9, 0.0).add(Vec3.directionFromRotation(0.0F, getYRot()).scale(2.1));
    }

    /** The item it folds into. */
    protected net.minecraft.world.item.Item itemType() {
        return RedPlanetItems.ROVER.get();
    }

    // --- State ---

    public int energy() {
        return entityData.get(ENERGY);
    }

    public void setEnergy(int energy) {
        entityData.set(ENERGY, Mth.clamp(energy, 0, batteryCapacity()));
    }

    /** Adds up to {@code amount} FE; returns how much went in. */
    public int charge(int amount) {
        int added = Math.max(0, Math.min(amount, batteryCapacity() - energy()));
        if (added > 0) {
            setEnergy(energy() + added);
        }
        return added;
    }

    public int air() {
        return entityData.get(AIR);
    }

    public void setAir(int air) {
        entityData.set(AIR, Mth.clamp(air, 0, airCapacity()));
    }

    /** Adds up to {@code amount} air, in suit-tank units; returns how much went in. */
    public int fillAir(int amount) {
        int added = Math.max(0, Math.min(amount, airCapacity() - air()));
        if (added > 0) {
            setAir(air() + added);
        }
        return added;
    }

    /** Takes up to {@code amount} air for a rider's suit; returns how much it gave. */
    public int drawAir(int amount) {
        int taken = Math.max(0, Math.min(amount, air()));
        if (taken > 0) {
            setAir(air() - taken);
        }
        return taken;
    }

    public boolean lightsOn() {
        return entityData.get(LIGHTS);
    }

    /** The headlights shine when switched on, someone is driving, and there is power for them. */
    public boolean lightsShining() {
        return lightsOn() && energy() > 0 && getControllingPassenger() != null && headlightOrigin() != null;
    }

    public void toggleLights(Player player) {
        boolean on = !lightsOn();
        entityData.set(LIGHTS, on);
        level().playSound(null, blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.NEUTRAL,
                0.5F, on ? 1.6F : 1.2F);
    }

    public SimpleContainer cargo() {
        return cargo;
    }

    /** The rover {@code player} is riding, in either seat, or null. */
    public static @Nullable RoverEntity ridden(Player player) {
        return player.getVehicle() instanceof RoverEntity rover ? rover : null;
    }

    // --- Riding ---

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < seats();
    }

    /** Side by side: the driver on the left, the passenger on the right. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        int seat = Math.max(getPassengers().indexOf(entity), 0);
        double side = seat == 0 ? 0.32 : -0.32;
        // Mid-deck, where the model's seats are (6 pixels forward of the middle).
        return new Vec3(side, 0.9, 0.375).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    /** Riders sit facing the way the rover faces. */
    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        passenger.setYRot(getYRot());
        passenger.yRotO = getYRot();
        passenger.setYHeadRot(getYRot());
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction callback) {
        super.positionRider(passenger, callback);
        passenger.setYRot(passenger.getYRot() + deltaRotation);
        passenger.setYHeadRot(passenger.getYHeadRot() + deltaRotation);
        clampRotation(passenger);
    }

    /** Riders can look about but not turn right round in their seats. */
    private void clampRotation(Entity passenger) {
        passenger.setYBodyRot(getYRot());
        float off = Mth.wrapDegrees(passenger.getYRot() - getYRot());
        float clamped = Mth.clamp(off, -120.0F, 120.0F);
        passenger.yRotO += clamped - off;
        passenger.setYRot(passenger.getYRot() + clamped - off);
        passenger.setYHeadRot(passenger.getYRot());
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        clampRotation(passenger);
    }

    /** Off on the rider's own side, if there is room; over the top otherwise. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        boolean left = getPassengers().indexOf(passenger) <= 0;
        Vec3 out = getCollisionHorizontalEscapeVector(getBbWidth(), passenger.getBbWidth(),
                getYRot() + (left ? -90.0F : 90.0F));
        BlockPos at = BlockPos.containing(getX() + out.x, getY(), getZ() + out.z);
        for (BlockPos pos : List.of(at, at.above(), at.below())) {
            Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos, true);
            if (spot != null) {
                return spot;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
        float target = 0.0F;
        if (energy() > 0) {
            if (player.zza > 0.0F) {
                target = 1.0F;
            } else if (player.zza < 0.0F) {
                target = -Tuning.ROVER_REVERSE_SHARE;
            }
        }
        if (target == 0.0F || Math.signum(target) != Math.signum(throttle)) {
            throttle = Mth.approach(throttle, 0.0F, Tuning.ROVER_BRAKING);
            if (throttle == 0.0F) {
                throttle = Mth.approach(throttle, target, Tuning.ROVER_ACCELERATION);
            }
        } else {
            throttle = Mth.approach(throttle, target, Tuning.ROVER_ACCELERATION);
        }
        return new Vec3(0.0, 0.0, throttle);
    }

    /** Steering, on the driving client: the rover's heading is its own, not the driver's view. */
    @Override
    protected void tickRidden(Player player, Vec3 travelVector) {
        super.tickRidden(player, travelVector);
        deltaRotation = 0.0F;
        if (isControlledByLocalInstance() && player.xxa != 0.0F) {
            // Skid steering: turns on the spot too, slower when stopped.
            float rate = Tuning.ROVER_TURN_PER_TICK * (0.5F + 0.5F * Math.min(1.0F, Math.abs(throttle) * 2.0F));
            deltaRotation = -Math.signum(player.xxa) * rate;
            setYRot(getYRot() + deltaRotation);
        }
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        float speed = (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
        BlockState ground = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        if (ground.is(RedPlanetBlocks.LOOSE_REGOLITH.get()) || ground.is(RedPlanetBlocks.DENSE_REGOLITH.get())
                || ground.is(RedPlanetBlocks.SENTINEL_DUST.get())) {
            speed *= Tuning.ROVER_LOOSE_GROUND_SHARE;
        }
        return speed;
    }

    @Override
    public void tick() {
        if (getControllingPassenger() == null) {
            throttle = 0.0F;
        }
        super.tick();
        snapDown();
        if (level().isClientSide) {
            // The ground covered, backwards when reversing; the model turns it into each wheel's roll.
            wheelSpinO = wheelSpin;
            double moved = Math.sqrt(Mth.square(getX() - xo) + Mth.square(getZ() - zo));
            Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
            double sign = Math.signum((getX() - xo) * forward.x + (getZ() - zo) * forward.z);
            wheelSpin += (float) (sign * moved);
            return;
        }
        if (level() instanceof ServerLevel server) {
            // The rover falls at normal gravity, not the planet's low gravity (owner's call, issues.md).
            serverTick(server);
        }
    }

    /** Whether the rover stood on the ground at the end of the last tick, for {@link #snapDown}. */
    private boolean groundedLastTick;

    /**
     * Driving off a ledge, the rover drops straight onto the lower ground (up to
     * {@link Tuning#ROVER_SNAP_DOWN} blocks) instead of floating down to it (owner's call, issues.md).
     * Done where the rover's movement is decided: the driver's client, or the server when no one drives.
     */
    private void snapDown() {
        boolean grounded = onGround();
        if (isControlledByLocalInstance() && !grounded && groundedLastTick && getDeltaMovement().y <= 0.0
                && !isInWater() && !isInLava()) {
            Vec3 before = position();
            move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0.0, -Tuning.ROVER_SNAP_DOWN, 0.0));
            if (onGround()) {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.0, 1.0));
                resetFallDistance();
            } else {
                // Nothing to land on within reach: a real drop, so fall as before.
                setPos(before);
            }
            grounded = onGround();
        }
        groundedLastTick = grounded;
    }

    private void serverTick(ServerLevel level) {
        if (chargingTicks > 0 && --chargingTicks == 0) {
            entityData.set(CHARGING, false);
        }
        Vec3 here = position();
        double moved = lastPosition == null ? 0.0
                : Math.sqrt(Mth.square(here.x - lastPosition.x) + Mth.square(here.z - lastPosition.z));
        lastPosition = here;
        // Teleports and chunk loading are not driving.
        if (moved > 2.0) {
            moved = 0.0;
        }

        if (getControllingPassenger() != null && moved > 0.0) {
            powerOwed += moved * costPerBlock() * (has(RoverUpgrade.ALLOY) ? Tuning.ROVER_ALLOY_COST : 1.0);
        }
        // The headlights shine only while someone drives (RoverLights), so only then do they draw.
        if (lightsOn() && getControllingPassenger() != null) {
            powerOwed += Tuning.ROVER_LIGHT_COST_PER_TICK;
        }
        int whole = (int) powerOwed;
        if (whole > 0) {
            powerOwed -= whole;
            setEnergy(energy() - whole);
        }

        // Into a wall at speed: the speed is the last tick's, before the wall stopped it.
        if (horizontalCollision && lastSpeed > Tuning.ROVER_CRASH_SPEED) {
            hurt(damageSources().flyIntoWall(), (float) (lastSpeed - Tuning.ROVER_CRASH_SPEED) * Tuning.ROVER_CRASH_DAMAGE);
        }
        lastSpeed = moved;
        tickPower(level);
        tickCabin(level);

        // The open rover is outside: nobody rides it without a whole suit.
        for (Entity passenger : List.copyOf(getPassengers())) {
            if (passenger instanceof ServerPlayer player && needsSuitFor(player) && !mayRide(player)) {
                player.stopRiding();
                player.displayClientMessage(Component.translatable("message.redplanet.rover.need_suit"), true);
            }
        }
    }

    /** The roof panel's trickle and the fuel cell, into the battery; dust settling on the panel. */
    private void tickPower(ServerLevel level) {
        int peak = solarPeak();
        if (peak > 0 && (tickCount + getId()) % 20 == 0) {
            BlockPos roof = BlockPos.containing(getX(), getBoundingBox().maxY - 0.5, getZ());
            float clean = com.redplanet.machine.SolarPanelBlockEntity.outputAt(level, roof) * peak / Tuning.SOLAR_PEAK_PER_TICK;
            solarRate = clean * (1.0F - Tuning.SOLAR_DUST_PENALTY * dust());
            if (dust() < Tuning.SOLAR_DUST_MAX && level.canSeeSky(roof.above())) {
                dustProgress += 20 * (1 + (int) (com.redplanet.weather.DustStorm.intensity(level) * Tuning.SOLAR_DUST_STORM_MULTIPLIER));
                if (dustProgress >= Tuning.SOLAR_DUST_TICKS_PER_LEVEL) {
                    dustProgress = 0;
                    entityData.set(DUST, dust() + 1);
                }
            }
        } else if (peak == 0) {
            solarRate = 0.0F;
        }
        if (energy() < batteryCapacity()) {
            powerMade += solarRate;
            com.redplanet.gas.Gas gas = fuelGas();
            if (gas != null && has(RoverUpgrade.FUEL_CELL)) {
                int perBlock = gas == com.redplanet.gas.Gas.CH4 ? Tuning.ROVER_FUEL_FE_PER_METHANE : Tuning.ROVER_FUEL_FE_PER_HYDROGEN;
                double made = Math.min(Tuning.ROVER_FUEL_CELL_PER_TICK, Math.min(batteryCapacity() - energy(), fuel() * perBlock));
                setFuel(gas, fuel() - made / perBlock);
                powerMade += made;
            }
        }
        int whole = (int) powerMade;
        if (whole > 0) {
            powerMade -= whole;
            charge(whole);
        }
    }

    /** What a closed rover does each tick on the server, on top of driving: nothing, for the open one. */
    protected void tickCabin(ServerLevel level) {
    }

    /** Whether {@code player} may sit in the open rover: a whole suit, or creative. */
    public static boolean mayRide(Player player) {
        return player.isCreative() || player.isSpectator() || SpaceSuit.isComplete(player);
    }

    // --- Using it ---

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;

        if (held.getItem() instanceof WrenchItem && player.isShiftKeyDown()) {
            if (!client) {
                pickUp(player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Sneaking opens the cargo bay, whatever is in hand (bar the wrench).
        if (player.isShiftKeyDown()) {
            if (!client) {
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, who) -> new ChestMenu(MenuType.GENERIC_9x2, id, inventory, cargo, 2),
                        getDisplayName()));
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof RoverUpgradeItem upgradeItem) {
            if (!client) {
                fit(player, held, upgradeItem.upgrade());
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(net.minecraft.world.item.Items.BRUSH) && solarPeak() > 0) {
            if (!client) {
                if (wipe()) {
                    held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                    level().playSound(null, blockPosition(), SoundEvents.BRUSH_SAND, SoundSource.NEUTRAL, 0.8F, 1.0F);
                } else {
                    player.displayClientMessage(Component.translatable("message.redplanet.rover.panel_clean"), true);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(RedPlanetBlocks.HULL_PLATING.get().asItem()) && getHealth() < getMaxHealth()) {
            if (!client) {
                heal(Tuning.ROVER_PLATING_REPAIR);
                held.consume(1, player);
                level().playSound(null, blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.5F, 1.4F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof OxygenTankItem && OxygenTankItem.oxygen(held) > 0 && air() < airCapacity()) {
            if (!client) {
                int poured = fillAir(OxygenTankItem.oxygen(held));
                OxygenTankItem.withOxygen(held, OxygenTankItem.oxygen(held) - poured);
                level().playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.4F, 1.8F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof BatteryCellItem && energy() < batteryCapacity()) {
            if (!client) {
                charge(Tuning.ROVER_CELL_CHARGE);
                held.consume(1, player);
                level().playSound(null, blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.NEUTRAL, 0.6F, 0.8F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (!canAddPassenger(player) || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (needsSuitToBoard(player) && !mayRide(player)) {
            if (!client) {
                player.displayClientMessage(Component.translatable("message.redplanet.rover.need_suit"), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (!client) {
            player.startRiding(this);
        }
        return InteractionResult.sidedSuccess(client);
    }

    /** Fits an upgrade item, if this rover takes it and does not have it yet. */
    private void fit(Player player, ItemStack held, RoverUpgrade upgrade) {
        if (!acceptsUpgrades() || upgrade == RoverUpgrade.ALLOY) {
            player.displayClientMessage(Component.translatable("message.redplanet.rover.upgrade_not_here"), true);
        } else if (has(upgrade)) {
            player.displayClientMessage(Component.translatable("message.redplanet.rover.upgrade_already"), true);
        } else {
            Component name = held.getHoverName();
            setUpgrades(upgrades() | upgrade.bit);
            held.consume(1, player);
            level().playSound(null, blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.5F, 1.6F);
            player.displayClientMessage(Component.translatable("message.redplanet.rover.upgrade_fitted", name), true);
        }
    }

    /** Into the item, with its charge, air, health and cargo; riders are put off first. */
    private void pickUp(Player player) {
        ejectPassengers();
        ItemStack item = toItem();
        if (!player.getInventory().add(item)) {
            spawnAtLocation(item);
        }
        level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.6F, 0.8F);
        cargo.clearContent();
        discard();
    }

    public ItemStack toItem() {
        ItemStack item = new ItemStack(itemType());
        // Always written, even at 0: an item without it is a new rover, which comes charged.
        item.set(RedPlanetDataComponents.STORED_ENERGY.get(), energy());
        if (air() > 0) {
            item.set(RedPlanetDataComponents.ROVER_AIR.get(), air());
        }
        if (getHealth() < getMaxHealth()) {
            item.set(RedPlanetDataComponents.ROVER_HEALTH.get(), getHealth());
        }
        if (!cargo.isEmpty()) {
            item.set(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.fromItems(cargo.getItems()));
        }
        if (upgrades() != 0) {
            item.set(RedPlanetDataComponents.ROVER_UPGRADES.get(), upgrades());
        }
        if (fuelGas() != null) {
            item.set(RedPlanetDataComponents.ROVER_FUEL.get(),
                    new com.redplanet.gas.GasStack(java.util.Map.of(fuelGas(), fuel())));
        }
        if (dust() > 0) {
            item.set(RedPlanetDataComponents.ROVER_DUST.get(), dust());
        }
        return item;
    }

    /** Takes back what {@link #toItem} put on the item. */
    public void fromItem(ItemStack item) {
        setEnergy(item.getOrDefault(RedPlanetDataComponents.STORED_ENERGY.get(), batteryCapacity()));
        setAir(item.getOrDefault(RedPlanetDataComponents.ROVER_AIR.get(), 0));
        setUpgrades(item.getOrDefault(RedPlanetDataComponents.ROVER_UPGRADES.get(), 0));
        com.redplanet.gas.GasStack fuel = item.get(RedPlanetDataComponents.ROVER_FUEL.get());
        if (fuel != null) {
            com.redplanet.gas.Gas gas = fuel.get(com.redplanet.gas.Gas.CH4) > 0 ? com.redplanet.gas.Gas.CH4 : com.redplanet.gas.Gas.H2;
            setFuel(gas, fuel.get(gas));
        }
        entityData.set(DUST, item.getOrDefault(RedPlanetDataComponents.ROVER_DUST.get(), 0));
        setHealth(item.getOrDefault(RedPlanetDataComponents.ROVER_HEALTH.get(), getMaxHealth()));
        ItemContainerContents contents = item.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (contents != null) {
            NonNullList<ItemStack> items = NonNullList.withSize(CARGO_SLOTS, ItemStack.EMPTY);
            contents.copyInto(items);
            for (int i = 0; i < CARGO_SLOTS; i++) {
                cargo.setItem(i, items.get(i));
            }
        }
    }

    // --- Damage ---

    /**
     * Players can't break it by hitting it (the wrench picks it up), except in creative, where a hit
     * removes it. Everything else hurts it as it would a mob: falls, walls, meteors, blasts.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || isRemoved()) {
            return false;
        }
        if (source.getDirectEntity() instanceof Player player && source.getEntity() == player) {
            if (player.getAbilities().instabuild) {
                if (!level().isClientSide) {
                    ejectPassengers();
                    discard();
                }
                return true;
            }
            if (!level().isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.rover.use_wrench"), true);
            }
            return false;
        }
        // A vehicle is not smothered by the ground it is parked against.
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)
                || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** What it leaves when wrecked, to be repaired in a hangar. */
    protected net.minecraft.world.item.Item wreckType() {
        return RedPlanetItems.WRECKED_ROVER.get();
    }

    /** Wrecked: the cargo spills, and the rover leaves its wreck (upgrades and all) and some scrap. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        Containers.dropContents(level, this, cargo);
        spawnAtLocation(WreckedRoverItem.of(wreckType(), this));
        spawnAtLocation(new ItemStack(RedPlanetItems.SCRAP_METAL.get(), 2 + random.nextInt(3)));
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_DAMAGE;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_EXPLODE.value();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Solid, like a boat: you walk into it, not through it. */
    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

    // --- LivingEntity's equipment: it has none ---

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return Collections.emptyList();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    // --- Saving ---

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("energy", energy());
        tag.putInt("rover_air", air());
        tag.putBoolean("lights", lightsOn());
        tag.putInt("upgrades", upgrades());
        tag.putInt("dust", dust());
        tag.putInt("dust_progress", dustProgress);
        tag.putFloat("fuel", (float) fuel());
        tag.putInt("fuel_gas", entityData.get(FUEL_GAS));
        tag.put("cargo", net.minecraft.world.ContainerHelper.saveAllItems(new CompoundTag(), cargo.getItems(), registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setEnergy(tag.getInt("energy"));
        setAir(tag.getInt("rover_air"));
        entityData.set(LIGHTS, tag.getBoolean("lights"));
        setUpgrades(tag.getInt("upgrades"));
        entityData.set(DUST, Mth.clamp(tag.getInt("dust"), 0, Tuning.SOLAR_DUST_MAX));
        dustProgress = tag.getInt("dust_progress");
        entityData.set(FUEL, tag.getFloat("fuel"));
        entityData.set(FUEL_GAS, tag.getInt("fuel_gas"));
        net.minecraft.world.ContainerHelper.loadAllItems(tag.getCompound("cargo"), cargo.getItems(), registryAccess());
    }

    /** The cargo bay: open only while the rover is there and the player is near it. */
    private final class Cargo extends SimpleContainer {
        Cargo() {
            super(CARGO_SLOTS);
        }

        @Override
        public boolean stillValid(Player player) {
            return isAlive() && player.distanceToSqr(RoverEntity.this) < 64.0;
        }
    }
}
