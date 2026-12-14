package com.redplanet.rocket;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The propellant test stand's methane and oxygen: a tier 1 rocket's tanks, with nothing to burn them. */
public class PropellantTestStandBlockEntity extends BlockEntity implements PropellantHandler {
    private double methane;
    private double oxygen;

    public PropellantTestStandBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.PROPELLANT_TEST_STAND.get(), pos, state);
    }

    @Override
    public double methane() {
        return methane;
    }

    @Override
    public double oxygen() {
        return oxygen;
    }

    @Override
    public double methaneCapacity() {
        return Tuning.ROCKET_METHANE_CAPACITY;
    }

    @Override
    public double oxygenCapacity() {
        return Tuning.ROCKET_OXYGEN_CAPACITY;
    }

    @Override
    public void fill(double addMethane, double addOxygen) {
        int before = FuelLoaderBlockEntity.signal(this);
        methane = Mth.clamp(methane + addMethane, 0.0, methaneCapacity());
        oxygen = Mth.clamp(oxygen + addOxygen, 0.0, oxygenCapacity());
        changed(before);
    }

    public void empty() {
        int before = FuelLoaderBlockEntity.signal(this);
        methane = 0.0;
        oxygen = 0.0;
        changed(before);
    }

    private void changed(int signalBefore) {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            if (FuelLoaderBlockEntity.signal(this) != signalBefore) {
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    /** "Methane 300 / 750 · Oxygen 600 / 1,500 · 2.00 O2 per CH4" */
    public Component readout() {
        return Component.translatable("message.redplanet.propellant_test_stand.readout",
                Math.round(methane), Math.round(methaneCapacity()), Math.round(oxygen), Math.round(oxygenCapacity()),
                methane <= 1.0E-6 ? "-" : String.format("%.2f", oxygen / methane));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("methane", methane);
        tag.putDouble("oxygen", oxygen);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        methane = Mth.clamp(tag.getDouble("methane"), 0.0, methaneCapacity());
        oxygen = Mth.clamp(tag.getDouble("oxygen"), 0.0, oxygenCapacity());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("methane", methane);
        tag.putDouble("oxygen", oxygen);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
