package com.redplanet.machine.water;

import com.redplanet.block.RedPlanetBlocks;
import com.redplanet.machine.RedPlanetMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The electrolyzer's screen: its three tanks, its power, and the two dump-mode buttons. No slots. */
public class ElectrolyzerMenu extends AbstractContainerMenu {
    public static final int BUTTON_O2 = 0;
    public static final int BUTTON_H2 = 1;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final @Nullable ElectrolyzerBlockEntity machine;

    public ElectrolyzerMenu(int id, ElectrolyzerBlockEntity machine) {
        this(id, machine.data(), ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos()), machine);
    }

    public static ElectrolyzerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new ElectrolyzerMenu(id, new SimpleContainerData(ElectrolyzerBlockEntity.DATA_COUNT),
                ContainerLevelAccess.NULL, null);
    }

    private ElectrolyzerMenu(int id, ContainerData data, ContainerLevelAccess access, @Nullable ElectrolyzerBlockEntity machine) {
        super(RedPlanetMenus.ELECTROLYZER.get(), id);
        this.data = data;
        this.access = access;
        this.machine = machine;
        addDataSlots(data);
    }

    public int get(int index) {
        return data.get(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (machine != null && (id == BUTTON_O2 || id == BUTTON_H2)) {
            machine.cycleMode(id);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, RedPlanetBlocks.ELECTROLYZER.get());
    }
}
