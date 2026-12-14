# Rooms and pressure

Air on Vermillion is real: rooms hold a set amount of it, and it only changes when something moves it.

## What counts as a room

A **room** is any space closed off from the sky. The game remembers how much air is in it. Its
**pressure** is that air divided by the room's size, so a big room needs more air to reach the same
pressure.

A space larger than 32,000 blocks counts as outside.

### Blocks that leak

Almost every block holds air, including blocks from other mods, glass and rust stone. Only these leak:

- regolith (and scorched regolith) and cobblestone, which are full of gaps,
- the damaged ship parts: torn hull plating, hull frames and cracked viewports,
- plain cables. Use a **Sealed Cable** to bring power through a wall.

So **a base built on open ground needs a floor**. A cave dug into solid rust stone can be sealed.

A glass roof still seals. That is how bio domes work.

## Filling a room

An **oxygen generator** built into a room's wall fills it at four blocks of air a second, so bigger
rooms take longer. It starts when the room drops below 90% and stops at 100%, using no power while it
waits.

To fill rooms that don't touch the generator, use [ducts and supply vents](ducts-and-tanks.md).

## Breathing

What matters for breathing is **O₂ pressure**: the room's pressure, minus the CO₂ in it.

| O₂ pressure | Your breath | Your suit tank |
|---|---|---|
| 70% and up | refills | not used |
| 40–70% | drains at half speed | used at half speed |
| below 40% | like being outside | used at full speed |

Plants grow and water stays liquid only at **70% or more**.

## Breaches and decompression

Open a room to the sky and its air rushes out over a few seconds: about 4 seconds for a small room, 20 to
30 for a big one, and faster through a bigger hole. You'll hear a bang and a roar, and the rushing air
pulls you toward the hole. Close to it, it can drag you out.

**Patch the hole before the room empties** and it keeps the air that's left. The wall monitor flashes
BREACH. A generator won't feed a room that is leaking.

Decompression itself does no damage. Losing the air does.

## Air vents

An **air vent** joins two rooms while it is open, so they share their air. If a breach would suddenly
drop the pressure on one side, every open vent around the leak slams shut and shows a small red light,
so the rest of your base keeps its air. It never reopens by itself.

## Reading the air

- The **air monitor** is a thin panel for a wall. Its screen shows O₂ pressure, CO₂ and total pressure,
  coloured safe, warning or danger. Use it to choose which reading gives a redstone signal.
- The **handheld air monitor** shows the same for the air around you while you hold it.

The HUD does not show room readings, only your own air and suit tank.
