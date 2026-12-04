# Gas system and fluids (design notes)

**Partly built 2026-12-02** ([MODLOG.md:2459](../MODLOG.md#L2459)): gas faces on ducts and machines, and gas stacks (decision 1). **Then** ([MODLOG.md:2538](../MODLOG.md#L2538)): typed duct runs (a run joining two kinds carries nothing), one gas per tank, 1-block hydrogen and methane tanks, and the `redplanet:gas` capability. **Then** ([MODLOG.md:2604](../MODLOG.md#L2604)): air tanks 2 blocks tall (the owner chose decision 5 and broke existing worlds), fluids (pipes, one bucket a run, water boiling outside), and the Mekanism bridge. The design is built. Written 2026-12-02.

## Decisions (2026-12-02)

1. **Stored air becomes a stack** with `o2` and `co2` as its first two gases. Air keeps its current
   behaviour exactly.
2. **One gas per tank:** a tank holds one gas at a time.
3. **Fluid buffer: 1 bucket per fluid network** (the whole run, not per pipe).
4. **One flow limit for every gas.**
5. **Tank size, by height:** air tanks are **2 blocks tall**. Hydrogen and methane tanks are **1 block
   tall**. This is the physical height of each tank block (confirmed). Their capacity is still a
   placeholder: 100 for hydrogen and methane (a quarter of air's 400), to tune in playtesting.
6. **Existing worlds convert over** with no visible change: old air ducts and tanks become the
   `o2`/`co2` network.

**Confirmed:** tank sizes are physical height (air 2 blocks, hydrogen and methane 1 block). Capacities
are still placeholders. It follows the
decisions in [wrench-and-sides.md](wrench-and-sides.md): an own gas system (decision 4), a reserved
fluids mode (decision 2), and machines keeping their face settings when picked up (decision 3).

## What exists today

Read from the code, so this is a starting point, not a plan from scratch:

- **There is already one gas network, and it carries air.**
  [DuctNetworks.java](../src/main/java/com/redplanet/habitat/DuctNetworks.java) flood-fills touching
  ducts into a network and finds the supply vents and storage tanks it reaches. Oxygen generators feed
  it, supply vents draw from it, tanks pump through it, and scrubbers on it clean the rooms.
- **Air is stored as a record** of two numbers, O₂ and CO₂ in blocks of air
  ([StoredAir.java](../src/main/java/com/redplanet/item/StoredAir.java)). Storage tanks hold up to
  `STORAGE_TANK_CAPACITY` (400) of it, and keep the CO₂ that went in with it.
- **Ducts hold nothing.** Delivery is instant up to a flow limit, so only tanks and generators store.
- **No types, no wrench mode.** Every duct carries the same air, and the wrench does nothing on ducts
  yet.

So "own gas system" mostly means **generalising this network**, not adding a second one. The air
behaviour people already have must come out the same.

## Model

### Gases and mixtures

Keep a **gas** as a named kind of gas, and a **stack** as an amount of a mixture.

| Gas | Meaning | First use |
|---|---|---|
| `o2` | oxygen | generators, tanks, suits |
| `co2` | carbon dioxide | scrubbers, the CO₂ effects |
| `h2` | hydrogen | electrolyzer (M3), Sabatier (M10) |
| `ch4` | methane | Sabatier output (M10), methane generator (M11), fuel |

A **stack** is `amount` (blocks, as now) plus a mixture: a map from gas to fraction, summing to 1.
The current model does not store a mixture in that sense. It stores O₂ and CO₂ as two separate
amounts, and the rooms work in percentages of pressure. The stack keeps that behaviour by reading
`o2` and `co2` as the two amounts the rooms already use, so nothing changes for air.

Concretely, the stored air becomes a stack with the gases `o2` and `co2`, and the existing
`StoredAir(air, co2)` maps onto it with no change to what a player sees. A new gas is just one more
key in the map.

**Why a map, not a fixed pair:** hydrogen and methane come in with the electrolyzer and Sabatier,
and a pipe run carrying methane must not be read as air.

### One network per gas

Pipes carry one gas, and a network is one connected run of one gas. Two different gases in touching
pipes do **not** mix; a pipe whose gas differs from its neighbour's is not joined.

- The network remembers its gas, and it is set by the first source that joins it.
- A network with no source is **empty** and carries nothing. A machine that needs a gas it does not
  have says so on the action bar.
- Air is the same network type as today, so the current duct network becomes the `o2`/`co2` network
  with no change to behaviour.

### Capacity and pressure

Each gas network has no pressure of its own. Its **storage** is the sum of its tanks, and its
**flow** is limited per duct (as today, so a duct run has a throughput cap).

This keeps storage the only place gas sits, as now: ducts and pipes hold nothing, and a network is
as full as its tanks.

## How a network joins

The join rules are where the wrench's **Gas** mode meets the network.

| Face setting (Gas mode) | Pipe or duct | Tank | Machine |
|---|---|---|---|
| Input | can receive | accepts gas in | takes the gas it uses |
| Output | can give | gives gas out | gives the gas it makes |
| Input/Output | both | both | both |
| Disconnected | not joined | not joined | not joined |

- A **duct** is a pipe for gas. Each side of a duct joins a neighbour that has a gas face on that
  side, and any side with no gas face simply does not join. That keeps the rule the cable uses.
- A machine's gas face counts as joined only if it is not Disconnected and the machine allows gas on
  that face.
- **Rule for joins:** a face joins the network only if both ends agree. A tank facing a duct with the
  duct side set to disconnected is not joined. This is the same as the existing `DuctBlock.joins`.

### Which machines can join

From [wrench-and-sides.md](wrench-and-sides.md):

- Oxygen generator: gas output (on all faces at first, so a touching duct works as it does now).
- Storage tank: all four values, the only storage block with gas (decision 5 is about power).
- Supply vent: a gas face on its duct side, input only, which turns piped `o2` into room air.
- CO₂ scrubber: input, later. It joins a duct when return ducts exist (rework stage 4 "later").

## Interaction with room air

This is the boundary the design must keep clear. **Room air is per-room pressure; piped gas is a
network.** They meet in exactly two places:

1. **Supply vent:** takes piped `o2` and `co2` out of the network and into the room it faces, up to
   its flow limit. Today's rule (stop while the room is open to the sky) stays.
2. **Scrubber or pump:** takes room air out of a room and into a tank (pumping), or cleans a room in
   place. These remain as they are.

Nothing else moves air between the two, so a sealed room never silently gains gas from a network it
is not connected to by a vent.

## Storage tanks

- Hold one stack, with the gases it was filled with. A tank can hold only one gas at a time, so a
  tank of `o2` cannot be filled with `h2`. This is one of the rules that stops mixed-gas accidents.
- A tank's `STORAGE_TANK_CAPACITY` (400) is per gas; the number is the same for each gas for now.
- Tanks are the only gas storage, as now.
- Stored gas keeps its composition, so a tank holding CO₂-rich air still says so (as now).
- Items: a portable tank (today's O₂ tank) becomes a stack-bearing item. Its data is already a
  component, so the change is in the stored type, not in the item.

## Fluids (reserved mode)

Fluids are **a separate network type** with the same shape as gas: one network per fluid, joined the
same way, held in tanks. It is not built, and only the mode is reserved now.

- **Pipes hold a small buffer** (a fixed number of blocks each), so water moves smoothly through a
  run. This is the only storage pipes have, and it is the one thing fluids need that gas does not.
- **Water boils** outside a room that is at or above the breathable line (70% O₂ pressure), as
  already implemented for new water. A pipe run outside a room therefore cannot carry water: its
  buffer boils away. A pipe run inside a sealed room carries water normally. This is the behaviour
  the ideas list already asks for.
- **Fluid types** start with `water` only. Brine and other fluids are for later.
- The wrench's fluids mode changes the same join rules as gas, on a separate network.

## What would change in the code (done)

Notes from design time; all of it is built:

- `DuctNetworks` becomes a per-gas network keyed by gas type, with `build` taking the gas. The
  existing air network is one instance of it.
- `StoredAir` generalises to a stack of gases; the codec gets a gas map with `o2` and `co2` as the
  first two keys, so old saves read the same.
- `SupplyVentBlockEntity` and `StorageTankBlockEntity` read the network's gas, not only air.
- The gas face on `PowerSides` (or its successor) decides the join; `DuctBlock.joins` takes the gas.
- A fluid network is the same code path with a different gas type and a pipe buffer.
- Capabilities: a gas capability of our own, registered per block, as decided. Other mods' pipes do
  not see it; a bridge to Mekanism chemicals can come later (the README already promises it).

## Open questions

None left open. Decisions 1 to 6 above answer the earlier questions; the two flagged readings are the
only things to confirm.
