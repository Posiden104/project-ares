package com.redplanet.machine.water;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.habitat.AirSpace;
import com.redplanet.habitat.AirSpaces;
import com.redplanet.item.RedPlanetItems;
import com.redplanet.power.MachineSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The algae bioreactor: a glowing green tank of algae that breathes in a room's CO2 and gives back
 * usable air. How much depends on its light: daylight alone cleans one person's breath
 * ({@link Tuning#BIOREACTOR_CO2_PER_PERSON}), and each {@link Tuning#BIOREACTOR_LIGHT_COST_PER_TICK} FE a
 * tick of grow lights adds another person, up to {@link Tuning#BIOREACTOR_MAX_PEOPLE}. It grows
 * {@link RedPlanetItems#ALGAE algae} as it goes, faster the more light it has (one a minute at full).
 *
 * <p>It must touch a room, and needs water ({@link Tuning#BIOREACTOR_WATER_PER_TICK} mB a tick).
 */
public class AlgaeBioreactorBlockEntity extends WaterMachineBlockEntity {
    /** How often it works on the room's air, in ticks; each time is this many ticks' worth. */
    private static final int AIR_INTERVAL = 20;

    /** Ticks grown toward the next algae. */
    private int growth;

    public AlgaeBioreactorBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.ALGAE_BIOREACTOR.get(), pos, state,
                Tuning.BIOREACTOR_LIGHT_COST_PER_TICK * 200, Tuning.BIOREACTOR_LIGHT_COST_PER_TICK * 4, Tuning.BIOREACTOR_TANK, 1);
        sides.items(java.util.List.of(MachineSides.Mode.OUTPUT, MachineSides.Mode.DISABLED)).fluids(MachineSides.INPUT_ONLY);
    }

    @Override
    protected String name() {
        return "algae_bioreactor";
    }

    /** Only algae, and only it puts algae there: hoppers take it out. */
    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return stack.is(RedPlanetItems.ALGAE.get());
    }

    @Override
    protected String work(ServerLevel level) {
        List<AirSpace> rooms = rooms(level);
        if (rooms.isEmpty()) {
            return "no_room";
        }
        if (water.getFluidAmount() < Tuning.BIOREACTOR_WATER_PER_TICK) {
            return "no_water";
        }
        // Daylight is one person's worth; grow lights add a person each, while there is power for them.
        int people = daylight(level) ? 1 : 0;
        while (people < Tuning.BIOREACTOR_MAX_PEOPLE && energy.consume(Tuning.BIOREACTOR_LIGHT_COST_PER_TICK)) {
            people++;
        }
        if (people == 0) {
            return "no_light";
        }
        useWater(Tuning.BIOREACTOR_WATER_PER_TICK);
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), AIR_INTERVAL) == 0) {
            double left = Tuning.BIOREACTOR_CO2_PER_PERSON * people * AIR_INTERVAL;
            for (AirSpace room : rooms) {
                left -= AirSpaces.photosynthesise(level, room, left / rooms.size());
            }
        }
        growth += people;
        if (growth >= Tuning.BIOREACTOR_ALGAE_TICKS * Tuning.BIOREACTOR_MAX_PEOPLE) {
            ItemStack left = slots.insertItem(0, new ItemStack(RedPlanetItems.ALGAE.get()), false);
            growth = left.isEmpty() ? 0 : Tuning.BIOREACTOR_ALGAE_TICKS * Tuning.BIOREACTOR_MAX_PEOPLE;
        }
        setChanged();
        return "working_" + people;
    }

    /** Daylight on its top: the sky above it, by day. */
    private boolean daylight(ServerLevel level) {
        return level.isDay() && level.getBrightness(LightLayer.SKY, worldPosition.above()) >= 12;
    }

    /** The rooms touching its faces, each once. */
    private List<AirSpace> rooms(ServerLevel level) {
        List<AirSpace> rooms = new ArrayList<>(2);
        for (Direction side : Direction.values()) {
            AirSpace room = AirSpaces.trackedAt(level, worldPosition.relative(side));
            if (room != null && !room.isDead() && !rooms.contains(room)) {
                rooms.add(room);
            }
        }
        return rooms;
    }

    /** Hands over the algae it has grown. */
    @Override
    public boolean takeOutput(Player player) {
        ItemStack algae = slots.extractItem(0, 64, false);
        if (algae.isEmpty()) {
            return false;
        }
        if (!player.getInventory().add(algae)) {
            player.drop(algae, false);
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("growth", growth);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        growth = tag.getInt("growth");
    }
}
