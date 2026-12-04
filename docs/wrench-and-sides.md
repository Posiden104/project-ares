# Wrench modes and machine sides (design notes)

**Built 2026-12-02** ([MODLOG.md:2459](../MODLOG.md#L2459)); the aimed-face outline and the Jade and WTHIT readouts followed ([MODLOG.md:2538](../MODLOG.md#L2538)); the fluids mode is live since the water machines ([MODLOG.md:2604](../MODLOG.md#L2604)). Written 2026-12-01 from this request:

## Decisions (2026-12-02)

1. **Default:** the wrench starts in Power mode, and every face of an item-capable machine starts on
   Input/Output for items.
2. **Fluids mode reserved now.** The wrench cycles items → power → gas → fluids. Fluids is saved in
   the data and skipped by the cycle until fluids exist, so water machines (M1, M2, M3 in
   content-ideas.md) can use it later with no format change.
3. **Machines keep their face settings when picked up**, as they keep their charge, so a moved base
   needs no reconfiguring.
4. **Gas is our own system,** not fluids dressed as gas. See [Gas](#gas-the-big-missing-piece).
5. **Input/Output for power is for storage only:** batteries and charge controllers. Consumers stay
   on input or disconnected.
6. **The basic wrench does all four modes.** No circuit board or upgrade is needed, and the recipe
   stays 3 iron.

Open questions 1 to 6 below are answered by this list.

- Shift right-clicking the air with the wrench changes its mode: **items → power → gas**.
- The mode decides which kind of connection a click on a machine's face sets.
- Faces get an **input/output** option, so one face can both take and give, for gas, power or items.

## What exists today

(Read from the code, [WrenchItem.java](../src/main/java/com/redplanet/item/WrenchItem.java) and
[PowerSides.java](../src/main/java/com/redplanet/power/PowerSides.java).)

- Using the wrench on a machine face cycles that face through **input → output → disconnected**, but
  only the modes the machine allows: batteries and charge controllers get all three, anything that
  only uses power gets input and disconnected, generators (RTG) get output and disconnected.
- Face settings are **power only**. They are saved as one byte per face under the tag `sides`.
- A disconnected face answers no energy capability, so cables and other mods' cables do not join it.
- Sneak-using the wrench **on** a machine picks it up. The wrench is tagged `c:tools/wrench`.
- **Items have no side settings.** The item handler of the fabricator, recycler, oxygen generator and
  CO₂ scrubber is the same on every face; each handler's own rules decide what goes in or out (for
  example, only full tanks can be taken from the generator).
- **Gas is not a connection type at all.** Air moves through rooms and supply ducts only. There is
  no gas capability yet.
- The storage tank (oxygen rework stage 5, in progress) already has power sides.

## Wrench modes

| Mode | Used on a face to set | Colour (proposed) |
|---|---|---|
| **Items** | how hoppers, pipes and other mods' item logistics reach it | blue |
| **Power** | the input / output / disconnected setting it has today | yellow |
| **Gas** | how ducts, gas pipes and tanks reach it | green |

- **Change mode:** sneak + right-click **in the air**. Order items → power → gas → items. An action
  bar line says which, with a click sound.
- **Default is Power**, so a wrench found or crafted behaves exactly as it does now until you change
  it.
- The mode lives on the wrench item stack (a data component, next to the project's others in
  `RedPlanetDataComponents`), so each wrench remembers its own, and it survives a death or a
  multiplayer relog.
- Show the mode three ways: an action bar line, a tooltip line, and a coloured tip on the wrench
  itself (three item models chosen by an item property).
- **Sneak on a machine still picks it up**, in any mode. Nothing changes there, and it does not
  clash with changing mode in the air.
- Right-clicking in the air while sneaking also fires if you aim at a block the wrench does nothing
  to. That is harmless: it only changes the mode.

## Face settings

Each machine face has up to **three settings**, one per resource (power, items, gas). Each setting
takes one of four values:

| Value | Power | Items | Gas |
|---|---|---|---|
| **Input** | takes power in | accepts items (hoppers push in) | takes gas in |
| **Output** | gives power out | gives items (hoppers pull out) | gives gas out |
| **Input/Output** (new) | both on this face | both | both |
| **Disconnected** | no connection at all | no inventory shown to the face | no connection |

Each machine lists which values it allows per resource, exactly as `PowerSides` does with its
`STORAGE`, `CONSUMER` and `GENERATOR` lists, and a resource it does not have is simply absent.
Clicking a face in a mode the machine does not have says so on the action bar ("Recycler has no gas
connection") and changes nothing.

### Proposed allowed values

| Machine | Power | Items | Gas |
|---|---|---|---|
| RTG, Solar Panel | Output, Disconnected | none | none |
| Battery, Charge Controller | all four | none | none |
| Resistor Bank, Lamp | Input, Disconnected | none | none |
| Fabricator, Recycler | Input, Disconnected | all four | none |
| Oxygen Generator | Input, Disconnected | all four (tank slots) | Output, Disconnected |
| CO₂ Scrubber | none (needs none) | Input, Disconnected (filter slot) | later: Input, for return ducts |
| Storage Tank | Input, Disconnected | none | all four |
| Duct, Supply Vent, Sealed Duct | none | none | connect / disconnect |
| Sealed Cable | connect / disconnect | none | none |

**Power Input/Output** is meant for storage (battery, charge controller): one face that charges and
discharges lets a battery bank be daisy-chained. The consumer machines stay on Input.

### Defaults

Settings must not change how existing worlds and machines behave.

- **Power:** unchanged, the first value in each machine's list.
- **Items:** every face starts on **Input/Output**, because today every face shares one handler. Each
  handler's own limits still apply (the generator still only gives up full tanks).
- **Gas:** new, so a new machine decides. The generator's output starts on all faces so a duct
  touching it works, as a duct touching it does now.

## What would change in the code (done)

- `PowerSides` becomes a general **face configuration** with three arrays of modes. It keeps the
  `sides` tag for power and adds `item_sides` and `gas_sides`. A missing tag means "defaults", so old
  saves load fine.
- `Mode` gets `INPUT_OUTPUT`, **added at the end** so the saved ordinals (input 0, output 1,
  disconnected 2) keep their meaning. It becomes ordinal 3.
- `WrenchItem` gains a `use()` for the sneak-in-air mode change and routes `onItemUseFirst` by the
  current mode. Sealed cables follow the Power mode; ducts follow the Gas mode.
- `RedPlanetCapabilities`: the item handler lookups stop ignoring the side. They return nothing for a
  disconnected face, an insert-only or extract-only view for Input or Output, and the full handler for
  Input/Output. Registration needs a side-aware wrapper per machine.
- Energy: a face set to Input/Output must accept and offer. Check `EnergyPush` and `PowerNetworks`
  so two Input/Output faces beside each other do not pass the same power back and forth. A simple
  rule is to push only from Output or Input/Output faces to a neighbour that can still receive.
- Refresh after a change: the same invalidation `refreshFace` already does (capability caches, the
  network cache, the neighbouring cable or duct arm).
- Client: the face tint, the tooltip, and new `en_us.json` text for the modes.

## Gas: built (2026-12-02)

Built; see [gas-system.md](gas-system.md). The text below is the design-time reasoning.

The gas mode only means something once there is a gas to move. Nothing in the mod carries a typed
gas today. Needed first:

- **A way to hold and pass a gas.** My lean is a small **Red Planet gas capability** of our own: a
  gas type (O₂, CO₂, hydrogen, methane, matching content-ideas M3, M4, M10, M11) and an amount. The
  alternative is NeoForge's fluid capability with gases dressed as fluids, which other mods' pipes
  would already understand but which makes air behave like water. The README promises Mekanism
  chemical interop; either route can bridge to that later.
- **Ducts** carry air to rooms now. They would become members of a gas network that also joins
  storage tanks and machines with a gas face. A face set to Disconnected on Gas stops a duct arm
  forming there, the same trick cables use.
- **Room air versus piped gas.** Room air stays what it is (pressure per room). Piped gas is the
  separate thing in tanks and pipes. A supply vent is where piped O₂ turns into room air, and a
  scrubber or return duct is where it comes back.

## Showing the settings to the player

- **Action bar on click:** "North face · Items: Input/Output".
- **Holding the wrench:** the face you aim at is outlined in the mode's colour, with its current
  value shown. A client-side highlight, no new blocks.
- **Jade and WTHIT:** with a wrench in hand, show that block's faces in the wrench's mode.
- **Survival Manual:** the wrench page (21) needs a short rewrite.

## Open questions

None left open. Decisions 1 to 6 above answer the earlier questions. Items still to design:

- The gas system's data model and how a duct joins a gas network (see Gas, below).
- The exact fluids mode behaviour, when water machines are designed.
