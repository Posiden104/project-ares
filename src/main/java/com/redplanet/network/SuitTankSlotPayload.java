package com.redplanet.network;

import com.redplanet.RedPlanet;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A click on the suit's O2 tank slot in the inventory screen. {@code quickMove} is a shift-click: send
 * the fitted tank straight to the inventory.
 *
 * <p>With {@code fromSlot} 0 or more it is instead a shift-click on a tank in that inventory-menu slot,
 * which fits it into the empty tank slot, the way shift-clicking armor puts it on.
 */
public record SuitTankSlotPayload(int containerId, boolean quickMove, int fromSlot) implements CustomPacketPayload {
    /** {@link #fromSlot} for a click on the tank slot itself. */
    public static final int TANK_SLOT = -1;
    /** {@link #fromSlot} for a click on the spare tank slot (twin tanks). */
    public static final int SPARE_SLOT = -2;


    public static final CustomPacketPayload.Type<SuitTankSlotPayload> TYPE =
            new CustomPacketPayload.Type<>(RedPlanet.id("suit_tank_slot"));

    public static final StreamCodec<ByteBuf, SuitTankSlotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SuitTankSlotPayload::containerId,
            ByteBufCodecs.BOOL, SuitTankSlotPayload::quickMove,
            ByteBufCodecs.VAR_INT, SuitTankSlotPayload::fromSlot,
            SuitTankSlotPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
