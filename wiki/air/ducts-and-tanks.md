# Ducts, vents and tanks

A generator only fills rooms it touches. Ducts carry its air to the rest of your base, and storage
tanks keep spare air for emergencies.

## Air ducts and supply vents

- An **air duct** is a pipe. Ducts that touch form one network.
- A generator touching any duct sends its air to every **supply vent** on the network.
- Put a supply vent in a wall, floor or ceiling with a duct behind it and its grille facing into the
  room. Each vent lets through up to 8 blocks of air a second.

Air arrives instantly and none is lost on the way. Each room fills as if the generator touched it,
sharing the generator's output. More generators on the same ducts fill faster.

| Vent light | Meaning |
|---|---|
| Cyan | Air flowing |
| Red | Its room is open to the sky, so it stopped. It starts again once the room is sealed |

### Taking a duct through a wall

A bare duct in a wall counts as a hole. Use a **Sealed Access Panel** instead: use the duct on the panel
and it becomes a full wall block with the duct running through it. The same works for fluid pipes.

!!! note
    A generator does not pass air between two duct runs that only meet at the generator.

## Storage tanks

A **storage tank** is two blocks tall and holds 400 blocks of spare air, about five small rooms' worth.
Generators fill it once their rooms are full. Use it to choose a mode:

| Mode | What it does |
|---|---|
| **Hold** | Keeps the air |
| **Release** | Lets air out, free, into every sealed room it touches or reaches through ducts, up to 20 blocks a second, never past 100% |
| **Pump** | Draws in the air of the room in front of its gauge (or the rooms a duct there reaches), 10 blocks a second, using power |

Other settings:

- **Redstone:** a signal can make it release or pump while the signal lasts.
- **Emergency release:** a holding tank releases by itself when a room it reaches drops below 70% O₂.

The tank keeps CO₂ with the air: pump out a stale room and you get stale air back. A comparator reads
how full it is. It keeps its air when broken or picked up with the wrench.

## Bottle filler

A **bottle filler** keeps six O₂ tanks full, from the room it faces or from a generator or storage tank
by duct. **Sneak-use** it to swap all your tanks, the one in your suit included, for full ones. Put a
pressure plate in front and it swaps them as you walk up.
