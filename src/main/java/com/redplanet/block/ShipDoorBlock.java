package com.redplanet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/**
 * The ship's pressure door: a steel door that opens by hand, with a hatch's clunk rather than a
 * house door's creak. It is a vanilla {@link DoorBlock} underneath, so air treats it as one: shut it
 * holds the room's air in, open it lets the air through (see {@code SealedRoomCheck}). Two of them in
 * a row make an airlock.
 */
public class ShipDoorBlock extends DoorBlock {
    public static final BlockSetType SHIP = BlockSetType.register(new BlockSetType(
            "redplanet_ship",
            true,
            true,
            false,
            BlockSetType.PressurePlateSensitivity.EVERYTHING,
            SoundType.METAL,
            SoundEvents.IRON_DOOR_CLOSE,
            SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE,
            SoundEvents.IRON_TRAPDOOR_OPEN,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
            SoundEvents.STONE_BUTTON_CLICK_OFF,
            SoundEvents.STONE_BUTTON_CLICK_ON));

    public static final MapCodec<ShipDoorBlock> CODEC = simpleCodec(ShipDoorBlock::new);

    public ShipDoorBlock(BlockBehaviour.Properties properties) {
        super(SHIP, properties);
    }

    @Override
    public MapCodec<ShipDoorBlock> codec() {
        return CODEC;
    }
}
