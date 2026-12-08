package com.redplanet.rover;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * One box of a hand-built rover's shape, so players bump into and click on the blocks it is made of
 * rather than one big box round all of it ({@link BuiltRoverEntity#PARTS}). A rover has a fixed number
 * of these; the ones its shape doesn't need sit idle, solid to nothing.
 *
 * <p>The rover's own movement over the ground still uses its one main box. Turning the parts off
 * ({@link BuiltRoverEntity#USE_PARTS}) makes that main box the solid, clickable one again.
 */
public class RoverPart extends PartEntity<BuiltRoverEntity> {
    /** The box, relative to this part's position. Empty while idle. */
    private AABB relative = new AABB(0, 0, 0, 0, 0, 0);
    private boolean active;

    public RoverPart(BuiltRoverEntity parent) {
        super(parent);
        noPhysics = true;
    }

    /** Sets the part to a box in the world, or idles it with null. */
    void place(@Nullable AABB box) {
        if (box == null) {
            active = false;
            setPosRaw(getParent().getX(), getParent().getY(), getParent().getZ());
            relative = new AABB(0, 0, 0, 0, 0, 0);
        } else {
            active = true;
            double x = (box.minX + box.maxX) / 2.0;
            double z = (box.minZ + box.maxZ) / 2.0;
            setPosRaw(x, box.minY, z);
            relative = box.move(-x, -box.minY, -z);
        }
        xo = xOld = getX();
        yo = yOld = getY();
        zo = zOld = getZ();
        setBoundingBox(makeBoundingBox());
    }

    @Override
    protected AABB makeBoundingBox() {
        return relative == null ? super.makeBoundingBox() : relative.move(getX(), getY(), getZ());
    }

    public boolean active() {
        return active;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isPickable() {
        return active && getParent().isAlive();
    }

    @Override
    public boolean canBeCollidedWith() {
        return active && getParent().isAlive();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && getParent().hurt(source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return getParent().interact(player, hand);
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return null;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
