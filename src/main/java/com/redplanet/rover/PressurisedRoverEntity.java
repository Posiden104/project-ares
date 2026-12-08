package com.redplanet.rover;

import com.redplanet.Tuning;
import com.redplanet.item.RedPlanetItems;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The pressurised rover: a closed cabin on a bigger chassis. Inside is air, so its four riders need no
 * suit: the cabin is a storm shelter, a place to take the helmet off, and a way to carry someone whose
 * suit is broken. Breathing in it costs the rover's air instead ({@link com.redplanet.oxygen.OxygenSystem}).
 * Its bunk is a respawn point that goes where the rover goes ({@link RoverBunk}).
 *
 * <p>Slower than the open rover, with twice the battery, and it costs more per block. Riders get in
 * by using it and get out by the hatch at the back.
 */
public class PressurisedRoverEntity extends RoverEntity {
    /** What a player's rover bunk points at: kept on the rover, and on its item, so it survives picking up. */
    private UUID bunkId = UUID.randomUUID();

    public PressurisedRoverEntity(EntityType<? extends PressurisedRoverEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createPressurisedAttributes() {
        return createAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.PRESSURISED_ROVER_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, Tuning.PRESSURISED_ROVER_SPEED)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.ARMOR, 8.0);
    }

    @Override
    public int batteryCapacity() {
        return Tuning.PRESSURISED_ROVER_BATTERY;
    }

    @Override
    public int airCapacity() {
        return Tuning.PRESSURISED_ROVER_AIR_CAPACITY;
    }

    @Override
    protected double costPerBlock() {
        return Tuning.PRESSURISED_ROVER_COST_PER_BLOCK;
    }

    @Override
    protected int seats() {
        return 4;
    }

    @Override
    public double hitchBack() {
        return 2.05;
    }

    @Override
    protected double baseSpeed() {
        return Tuning.PRESSURISED_ROVER_SPEED;
    }

    @Override
    protected Item wreckType() {
        return RedPlanetItems.WRECKED_PRESSURISED_ROVER.get();
    }

    @Override
    public boolean needsSuit() {
        return false;
    }

    @Override
    protected Item itemType() {
        return RedPlanetItems.PRESSURISED_ROVER.get();
    }

    @Override
    public UUID bunkId() {
        return bunkId;
    }

    /** Whether the cabin has air to breathe: while the tank holds any. */
    public boolean cabinAir() {
        return air() > 0;
    }

    @Override
    public boolean cabinAir(net.minecraft.world.entity.player.Player rider) {
        return cabinAir();
    }

    // --- Riding ---

    /**
     * Two rows of two: the driver at the front on the left, then the front passenger, then the back
     * row. Where the model's seats are ({@code PressurisedRoverModel}: rows at 12 pixels ahead of the
     * middle and 6 behind, 9 out from it).
     */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        int seat = Math.max(getPassengers().indexOf(entity), 0);
        double side = seat % 2 == 0 ? 0.5625 : -0.5625;
        double along = seat < 2 ? 0.75 : -0.375;
        return new Vec3(side, 0.9375, along).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    /** Getting in makes the bunk the player's respawn point. */
    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof ServerPlayer player) {
            RoverBunk.claim(player, this);
        }
    }

    /** Out by the hatch at the back, or the nearest clear spot round the rover. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 back = Vec3.directionFromRotation(0.0F, getYRot()).scale(-(getBbWidth() / 2.0 + 0.9));
        BlockPos behind = BlockPos.containing(getX() + back.x, getY(), getZ() + back.z);
        for (BlockPos pos : List.of(behind, behind.above(), behind.below())) {
            Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos, true);
            if (spot != null) {
                return spot;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    /** Keeps each rider's bunk pointing where the rover is now. */
    @Override
    protected void tickCabin(ServerLevel level) {
        if (tickCount % 20 != 0) {
            return;
        }
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof ServerPlayer player) {
                RoverBunk.follow(player, this);
            }
        }
    }

    // --- Saving ---

    @Override
    public ItemStack toItem() {
        ItemStack item = super.toItem();
        CustomData existing = item.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = existing == null ? new CompoundTag() : existing.copyTag();
        tag.putUUID("bunk_id", bunkId);
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return item;
    }

    @Override
    public void fromItem(ItemStack item) {
        super.fromItem(item);
        CustomData data = item.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.copyTag().hasUUID("bunk_id")) {
            bunkId = data.copyTag().getUUID("bunk_id");
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putUUID("bunk_id", bunkId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("bunk_id")) {
            bunkId = tag.getUUID("bunk_id");
        }
    }
}
