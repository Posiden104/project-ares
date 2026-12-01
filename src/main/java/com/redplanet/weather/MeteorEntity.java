package com.redplanet.weather;

import com.redplanet.Tuning;
import com.redplanet.worldgen.Meteor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A meteor on its way down: a glowing lump of slag trailing fire and smoke, falling in a straight
 * line at a slant. Some burn up high and never land; the rest strike where they were aimed, with a
 * blast (hurts what is close, breaks no blocks) and a {@link Meteor} crater.
 *
 * <p>Never saved: one in flight when its chunk unloads or the server stops is simply gone.
 */
public class MeteorEntity extends Entity {
    /** Where it lands, or for one that burns up, the height it vanishes at. */
    private int targetX;
    private int targetZ;
    private int endY;
    private boolean burnsUp;
    private boolean ore;
    /** False for one made any other way (a summon command): it never lands, and fizzles out. */
    private boolean aimed;

    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /**
     * A meteor that will come down on the given column (its surface at {@code surfaceY}), or burn up at
     * that height if {@code burnsUp}. It starts high up and off to one side, so it falls at a slant.
     *
     * <p>The side it starts on is the {@code viewer}'s, give or take: it comes in over their head and
     * away from them. That keeps the whole flight inside the distance where the server still runs
     * entities; one that started further out would hang frozen in the sky until its chunk unloaded.
     */
    public static MeteorEntity aimed(ServerLevel level, int x, int surfaceY, int z, boolean burnsUp, boolean ore,
            Vec3 viewer) {
        MeteorEntity meteor = new MeteorEntity(RedPlanetEntities.METEOR.get(), level);
        RandomSource rng = level.getRandom();
        double towardViewer = Math.atan2(viewer.z - (z + 0.5), viewer.x - (x + 0.5));
        double angle = towardViewer + (rng.nextDouble() - 0.5) * 2.0;
        double rise = Tuning.METEOR_START_HEIGHT;
        double across = rise * 0.45;
        Vec3 end = new Vec3(x + 0.5, surfaceY + 0.5, z + 0.5);
        Vec3 start = end.add(Math.cos(angle) * across, rise, Math.sin(angle) * across);
        meteor.setPos(start);
        meteor.setDeltaMovement(end.subtract(start).normalize().scale(Tuning.METEOR_SPEED));
        meteor.targetX = x;
        meteor.targetZ = z;
        meteor.endY = surfaceY;
        meteor.burnsUp = burnsUp;
        meteor.ore = ore;
        meteor.aimed = true;
        return meteor;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);

        if (level().isClientSide) {
            // Fire along the path covered this tick, so the trail has no gaps at this speed, and a
            // thicker smoke behind it that lingers.
            RandomSource rng = random;
            for (int i = 0; i < 6; i++) {
                double back = rng.nextDouble();
                level().addAlwaysVisibleParticle(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.LAVA, true,
                        getX() - motion.x * back + rng.nextGaussian() * 0.3,
                        getY() + 0.5 - motion.y * back + rng.nextGaussian() * 0.3,
                        getZ() - motion.z * back + rng.nextGaussian() * 0.3, 0.0, 0.0, 0.0);
            }
            for (int i = 0; i < 2; i++) {
                double back = rng.nextDouble();
                level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                        getX() - motion.x * back, getY() + 0.5 - motion.y * back, getZ() - motion.z * back,
                        0.0, 0.01, 0.0);
            }
            return;
        }

        if (tickCount > 600 || !aimed && tickCount > 100) {
            discard();
            return;
        }
        if (!aimed) {
            return;
        }
        if (getY() > endY + 0.5) {
            return;
        }
        if (burnsUp) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.FLASH, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            discard();
            return;
        }
        land((ServerLevel) level());
    }

    private void land(ServerLevel level) {
        discard();
        int radius = 3 + random.nextInt(2);
        // The ground may have changed while it fell; land only where a crater still belongs.
        if (level.hasChunkAt(new net.minecraft.core.BlockPos(targetX, endY, targetZ))
                && Meteor.siteIsClear(level, Heightmap.Types.MOTION_BLOCKING, targetX, targetZ, radius)) {
            Meteor.strike(level, Heightmap.Types.MOTION_BLOCKING, targetX, targetZ, radius, ore, random);
        }
        // Hurts and knocks back what is near, breaks nothing: the crater is the damage.
        level.explode(this, targetX + 0.5, endY + 1.0, targetZ + 0.5, Tuning.METEOR_BLAST, Level.ExplosionInteraction.NONE);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
