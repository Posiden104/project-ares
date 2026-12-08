package com.redplanet.rover;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.item.WrenchItem;
import java.util.Collections;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A two-wheeled cargo trailer for any rover: a chest's worth of room ({@link Tuning#TRAILER_SLOTS}),
 * towed on a tow bar.
 *
 * <p>Use it with an empty hand near the back of a rover to hitch it, and again to let it go. Hitched, it
 * follows the rover's tow hitch at the tow bar's length, swinging round behind it on turns and climbing
 * steps as the rover does; the rover pays {@link Tuning#TRAILER_COST_PER_BLOCK} FE more for each block
 * it tows it. Caught on something and left {@link Tuning#TRAILER_BREAK_DISTANCE} blocks behind, the
 * hitch lets go. Sneak-use opens its cargo; a sneaking wrench folds it into its item, cargo and all.
 *
 * <p>Always moved by the server: the driver's client moves the rover, the server follows it with the
 * trailer, and every client is sent where the trailer went.
 */
public class TrailerEntity extends LivingEntity {
    /** The entity id of the rover it is hitched to, or -1: for drawing the tow bar to it. */
    private static final EntityDataAccessor<Integer> HITCHED =
            SynchedEntityData.defineId(TrailerEntity.class, EntityDataSerializers.INT);

    private final SimpleContainer cargo = new SimpleContainer(Tuning.TRAILER_SLOTS) {
        @Override
        public boolean stillValid(Player player) {
            return isAlive() && player.distanceToSqr(TrailerEntity.this) < 64.0;
        }
    };
    /** The rover it is hitched to (server, and saved). */
    private @Nullable UUID roverId;
    /** How far it has rolled, in blocks (client, for turning the wheels). */
    public float wheelSpin;
    public float wheelSpinO;

    public TrailerEntity(EntityType<? extends TrailerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.TRAILER_MAX_HEALTH)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HITCHED, -1);
    }

    public SimpleContainer cargo() {
        return cargo;
    }

    /** The rover it is hitched to, on either side, or null. */
    public @Nullable RoverEntity rover() {
        int id = entityData.get(HITCHED);
        return id >= 0 && level().getEntity(id) instanceof RoverEntity rover && rover.isAlive() ? rover : null;
    }

    /** Where the tow bar meets a rover: the middle of its back. */
    public static Vec3 hitchPoint(RoverEntity rover) {
        return rover.position().subtract(Vec3.directionFromRotation(0.0F, rover.getYRot()).scale(rover.hitchBack()));
    }

    /** The tip of its own tow bar, where it meets the hitch. */
    public Vec3 tongueTip() {
        return position().add(Vec3.directionFromRotation(0.0F, getYRot()).scale(Tuning.TRAILER_TOW_BAR));
    }

    // --- Hitching ---

    private void hitch(RoverEntity rover) {
        roverId = rover.getUUID();
        entityData.set(HITCHED, rover.getId());
    }

    private void unhitch() {
        roverId = null;
        entityData.set(HITCHED, -1);
    }

    /** The rover nearest the tow bar's tip with its hitch in reach, or null. */
    private @Nullable RoverEntity roverInReach() {
        RoverEntity best = null;
        double bestDistance = Tuning.TRAILER_HITCH_REACH * Tuning.TRAILER_HITCH_REACH;
        for (RoverEntity rover : level().getEntitiesOfClass(RoverEntity.class, getBoundingBox().inflate(8.0), Entity::isAlive)) {
            double distance = hitchPoint(rover).distanceToSqr(tongueTip());
            double fromBody = hitchPoint(rover).distanceToSqr(position());
            if (Math.min(distance, fromBody) < bestDistance) {
                bestDistance = Math.min(distance, fromBody);
                best = rover;
            }
        }
        return best;
    }

    // --- Ticking ---

    @Override
    public void tick() {
        if (!level().isClientSide) {
            follow((ServerLevel) level());
        }
        super.tick();
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        if (level().isClientSide) {
            wheelSpinO = wheelSpin;
            double moved = Math.sqrt(Mth.square(getX() - xo) + Mth.square(getZ() - zo));
            Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
            double sign = Math.signum((getX() - xo) * forward.x + (getZ() - zo) * forward.z);
            wheelSpin += (float) (sign * moved);
        }
    }

    /**
     * Sets this tick's movement toward where the tow bar holds it: at the tow bar's length behind the
     * hitch, along the line from the hitch to where it is now. The move itself, with steps and gravity,
     * is vanilla's ({@link #travel}).
     */
    private void follow(ServerLevel level) {
        if (roverId == null) {
            setDeltaMovement(getDeltaMovement().multiply(0.0, 1.0, 0.0));
            return;
        }
        Entity found = level.getEntity(roverId);
        if (!(found instanceof RoverEntity rover) || !rover.isAlive()) {
            // Not loaded yet after a reload: keep the hitch, and wait (ids are found again by UUID).
            if (found != null) {
                unhitch();
            }
            setDeltaMovement(getDeltaMovement().multiply(0.0, 1.0, 0.0));
            return;
        }
        if (entityData.get(HITCHED) != rover.getId()) {
            entityData.set(HITCHED, rover.getId());
        }
        Vec3 hitch = hitchPoint(rover);
        Vec3 from = new Vec3(getX() - hitch.x, 0.0, getZ() - hitch.z);
        if (from.lengthSqr() < 1.0E-4) {
            from = Vec3.directionFromRotation(0.0F, rover.getYRot()).scale(-1.0);
        }
        Vec3 target = hitch.add(from.normalize().scale(Tuning.TRAILER_TOW_BAR));
        double dx = target.x - getX();
        double dz = target.z - getZ();
        double off = Math.sqrt(dx * dx + dz * dz);
        if (off > Tuning.TRAILER_BREAK_DISTANCE || Math.abs(hitch.y - getY()) > Tuning.TRAILER_BREAK_DISTANCE) {
            unhitch();
            level.playSound(null, blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.NEUTRAL, 1.0F, 0.8F);
            if (rover.getControllingPassenger() instanceof Player driver) {
                driver.displayClientMessage(Component.translatable("message.redplanet.trailer.came_loose"), true);
            }
            return;
        }
        setDeltaMovement(dx, getDeltaMovement().y, dz);
        // Facing the hitch.
        float yaw = (float) (Mth.atan2(hitch.z - getZ(), hitch.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        if (rover.getControllingPassenger() != null) {
            rover.addTowCost(off * Tuning.TRAILER_COST_PER_BLOCK);
        }
    }

    /** The wheels roll, nothing steers: a trailer moves only as it is pulled. */
    @Override
    public void travel(Vec3 input) {
        super.travel(Vec3.ZERO);
    }

    @Override
    public boolean isEffectiveAi() {
        return !level().isClientSide;
    }

    // --- Using it ---

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (held.getItem() instanceof WrenchItem && player.isShiftKeyDown()) {
            if (!client) {
                ItemStack item = toItem();
                if (!player.getInventory().add(item)) {
                    spawnAtLocation(item);
                }
                level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.6F, 0.8F);
                cargo.clearContent();
                discard();
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (player.isShiftKeyDown()) {
            if (!client) {
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, who) -> ChestMenu.threeRows(id, inventory, cargo), getDisplayName()));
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
        if (!client) {
            if (roverId != null) {
                unhitch();
                player.displayClientMessage(Component.translatable("message.redplanet.trailer.unhitched"), true);
                level().playSound(null, blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.NEUTRAL, 0.8F, 1.0F);
            } else {
                RoverEntity rover = roverInReach();
                if (rover == null) {
                    player.displayClientMessage(Component.translatable("message.redplanet.trailer.no_rover"), true);
                } else {
                    hitch(rover);
                    player.displayClientMessage(Component.translatable("message.redplanet.trailer.hitched"), true);
                    level().playSound(null, blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                }
            }
        }
        return InteractionResult.sidedSuccess(client);
    }

    public ItemStack toItem() {
        ItemStack item = new ItemStack(RedPlanetItems.TRAILER.get());
        if (!cargo.isEmpty()) {
            item.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(cargo.getItems()));
        }
        if (getHealth() < getMaxHealth()) {
            item.set(com.redplanet.item.RedPlanetDataComponents.ROVER_HEALTH.get(), getHealth());
        }
        if (hasCustomName()) {
            item.set(DataComponents.CUSTOM_NAME, getCustomName());
        }
        return item;
    }

    public void fromItem(ItemStack item) {
        ItemContainerContents contents = item.get(DataComponents.CONTAINER);
        if (contents != null) {
            NonNullList<ItemStack> items = NonNullList.withSize(Tuning.TRAILER_SLOTS, ItemStack.EMPTY);
            contents.copyInto(items);
            for (int i = 0; i < Tuning.TRAILER_SLOTS; i++) {
                cargo.setItem(i, items.get(i));
            }
        }
        setHealth(item.getOrDefault(com.redplanet.item.RedPlanetDataComponents.ROVER_HEALTH.get(), getMaxHealth()));
        if (item.has(DataComponents.CUSTOM_NAME)) {
            setCustomName(item.getHoverName());
        }
    }

    // --- Damage: as the rover's ---

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || isRemoved()) {
            return false;
        }
        if (source.getDirectEntity() instanceof Player player && source.getEntity() == player) {
            if (player.getAbilities().instabuild) {
                if (!level().isClientSide) {
                    discard();
                }
                return true;
            }
            if (!level().isClientSide) {
                player.displayClientMessage(Component.translatable("message.redplanet.rover.use_wrench"), true);
            }
            return false;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)
                || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        Containers.dropContents(level, this, cargo);
        spawnAtLocation(new ItemStack(RedPlanetItems.SCRAP_METAL.get(), 2 + random.nextInt(3)));
        spawnAtLocation(new ItemStack(RedPlanetItems.ROVER_WHEEL.get()));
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

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    /** It does not bump into the rover it is hitched to. */
    @Override
    public boolean canCollideWith(Entity other) {
        return !(other instanceof RoverEntity rover && rover.getUUID().equals(roverId)) && super.canCollideWith(other);
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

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
        tag.put("cargo", ContainerHelper.saveAllItems(new CompoundTag(), cargo.getItems(), registryAccess()));
        if (roverId != null) {
            tag.putUUID("rover", roverId);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ContainerHelper.loadAllItems(tag.getCompound("cargo"), cargo.getItems(), registryAccess());
        roverId = tag.hasUUID("rover") ? tag.getUUID("rover") : null;
    }

    /** Placing the trailer item: behind the player, facing the way they face. */
    public static boolean place(ServerLevel level, BlockPos pos, float yaw, ItemStack stack) {
        TrailerEntity trailer = com.redplanet.weather.RedPlanetEntities.TRAILER.get().create(level);
        if (trailer == null) {
            return false;
        }
        trailer.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        trailer.setYBodyRot(yaw);
        if (!level.noCollision(trailer, trailer.getBoundingBox())) {
            return false;
        }
        trailer.fromItem(stack);
        level.addFreshEntity(trailer);
        return true;
    }

    /** Nobody rides it: it is cargo only. */
    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }
}
