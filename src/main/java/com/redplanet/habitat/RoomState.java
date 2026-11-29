package com.redplanet.habitat;

/** What kind of space a player is in, as far as breathing goes. */
public enum RoomState {
    /** Open to the outside, too big to hold air, or not in a room at all. Oxygen drains. */
    OPEN,
    /** Closed in, but nothing is supplying air. Oxygen leaks away slowly. */
    SEALED,
    /** Closed in with a running oxygen generator. Oxygen refills. */
    PRESSURISED;

    private static final RoomState[] VALUES = values();

    /** For the network, where this travels as its ordinal. Out-of-range values read as OPEN. */
    public static RoomState byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : OPEN;
    }
}
