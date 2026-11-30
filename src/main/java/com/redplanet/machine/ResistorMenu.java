package com.redplanet.machine;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The resistor's screen: no slots, just its setting and what it is drawing.
 *
 * <p>The client sets the resistance with vanilla's menu-button packet, the button id being the new
 * value — no packet of our own needed. The setting it opened with comes in the open-menu data, so the
 * slider starts in the right place.
 */
public class ResistorMenu extends AbstractContainerMenu {
    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final @Nullable ResistorBlockEntity resistor;
    private final int initialResistance;

    /** Server side: the real block. */
    public ResistorMenu(int id, Inventory inventory, ResistorBlockEntity resistor) {
        this(id, resistor.data(), ContainerLevelAccess.create(resistor.getLevel(), resistor.getBlockPos()),
                resistor, resistor.resistance());
    }

    /** Client side, from the open-menu packet. */
    public static ResistorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        int resistance = buf.readVarInt();
        return new ResistorMenu(id, new SimpleContainerData(ResistorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL,
                null, resistance);
    }

    private ResistorMenu(int id, ContainerData data, ContainerLevelAccess access, @Nullable ResistorBlockEntity resistor,
            int initialResistance) {
        super(RedPlanetMenus.RESISTOR.get(), id);
        this.data = data;
        this.access = access;
        this.resistor = resistor;
        this.initialResistance = initialResistance;
        addDataSlots(data);
    }

    /** The setting the screen opened with. */
    public int initialResistance() {
        return initialResistance;
    }

    public int resistance() {
        return data.get(ResistorBlockEntity.DATA_RESISTANCE);
    }

    /** What it actually burned last tick, which is less than the setting if less is on offer. */
    public int draw() {
        return data.get(ResistorBlockEntity.DATA_DRAW);
    }

    /** Server side: the button id is the new resistance. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (resistor == null || id < 0 || id > Tuning.RESISTOR_MAX) {
            return false;
        }
        resistor.setResistance(id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, RedPlanetBlocks.RESISTOR.get());
    }
}
