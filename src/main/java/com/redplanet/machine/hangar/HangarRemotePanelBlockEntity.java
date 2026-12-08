package com.redplanet.machine.hangar;

import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A Hangar Remote Panel's link, kept from the item that placed it and given back when it is broken. */
public class HangarRemotePanelBlockEntity extends BlockEntity {
    private @Nullable GlobalPos link;

    public HangarRemotePanelBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.HANGAR_REMOTE_PANEL.get(), pos, state);
    }

    public @Nullable GlobalPos link() {
        return link;
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        link = input.get(RedPlanetDataComponents.HANGAR_LINK.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (link != null) {
            builder.set(RedPlanetDataComponents.HANGAR_LINK.get(), link);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("link");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        HangarRemote.writeLink(tag, link);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        link = HangarRemote.linkIn(tag);
    }
}
