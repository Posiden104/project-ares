package com.redplanet.machine;

import org.jetbrains.annotations.Nullable;
import net.minecraft.core.Direction;
import com.redplanet.power.MachineSides;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.power.EnergyPush;
import com.redplanet.power.MachineEnergy;
import com.redplanet.power.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The RTG's buffer and its push to neighbours. One block entity for both RTGs: the salvaged one makes
 * {@link Tuning#RTG_OUTPUT_PER_TICK}, a uranium RTG {@link Tuning#URANIUM_RTG_OUTPUT_PER_TICK}.
 *
 * <p>It pushes rather than waiting to be pulled ({@link EnergyPush}), so a plain oxygen generator
 * placed against it just works.
 */
public class RtgBlockEntity extends PoweredBlockEntity implements MachineSides.Holder {
    /** Takes nothing in; lets anything pull out, so another mod's cable can draw from it too. */
    private final MachineEnergy energy =
            new MachineEnergy(Tuning.RTG_BUFFER, 0, Tuning.RTG_PUSH_PER_TICK, this::setChanged);

    public RtgBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.RTG.get(), pos, state);
    }

    /** Which faces give power out; a wrench can disconnect any of them. */
    private final MachineSides sides = new MachineSides(this, MachineSides.GENERATOR);

    @Override
    public MachineSides sides() {
        return sides;
    }

    /** Clients are sent the face settings, for the wrench's aimed-face readout and the look-at tooltips. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return sides.updateTag();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** The power store on a face, or nothing on a disconnected one. */
    public @Nullable IEnergyStorage energy(@Nullable Direction side) {
        return sides.connected(side) ? energy : null;
    }

    @Override
    public MachineEnergy buffer() {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RtgBlockEntity rtg) {
        rtg.energy.generate(state.is(com.redplanet.block.RedPlanetBlocks.URANIUM_RTG.get())
                ? Tuning.URANIUM_RTG_OUTPUT_PER_TICK : Tuning.RTG_OUTPUT_PER_TICK);

        for (Direction side : Direction.values()) {
            if (rtg.sides.get(side) == MachineSides.Mode.OUTPUT) {
                EnergyPush.toSide(level, pos, rtg.energy, side, Tuning.RTG_PUSH_PER_TICK);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        sides.save(tag);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sides.load(tag);
        energy.setStored(tag.getInt("energy"));
    }
}
