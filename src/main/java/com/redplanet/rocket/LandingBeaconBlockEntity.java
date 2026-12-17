package com.redplanet.rocket;

import com.redplanet.block.RedPlanetBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A landing beacon's name, if it has been given one. */
public class LandingBeaconBlockEntity extends BlockEntity {
    private @Nullable Component name;

    public LandingBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.LANDING_BEACON.get(), pos, state);
    }

    void setName(Component name) {
        this.name = name;
        setChanged();
    }

    /** The name of the beacon at {@code pos}, or where it is if it has none. */
    static Component nameAt(BlockGetter level, BlockPos pos) {
        return LandingBeacons.Entry.title(pos, rawName(level, pos));
    }

    /** The name as plain text, or "" if it has none. */
    static String rawName(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof LandingBeaconBlockEntity beacon && beacon.name != null
                ? beacon.name.getString(LandingBeacons.MAX_NAME) : "";
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        name = input.get(DataComponents.CUSTOM_NAME);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CUSTOM_NAME, name);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("CustomName");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (name != null) {
            tag.putString("CustomName", Component.Serializer.toJson(name, registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        name = tag.contains("CustomName") ? parseCustomNameSafe(tag.getString("CustomName"), registries) : null;
    }
}
