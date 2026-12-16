# Project Ares

A standalone Minecraft mod where you start on Vermillion, and it does not want you there. Build
sealed habitats, generate your own oxygen, farm under a bio dome, and keep the lights on through the
dust storms.

- **Minecraft** 1.21.1
- **Loader** NeoForge 21.1.267
- **Java** 21

Mars is the inspiration — the colour, the dust, the thin air, the feeling of being somewhere that
would rather you weren't. It is not Mars, and it is not trying to be. The rules here are whatever
makes the game good.

Project Ares is not an addon. It stands on its own, and it is built to sit at the centre of a modpack:
everything it adds works with no other mods installed, and it speaks the standard interfaces that let
the rest of a tech pack plug into it.

## Status

| Milestone | What it covers | State |
|---|---|---|
| M1 | Vermillion as your starting world: terrain, low gravity, its own sky, oxygen outside a sealed room | done |
| M2 | Crew bed, supply locker, oxygen generator, airlocks and proper airtightness | bunk, locker, doors, oxygen generator and RTG done; tooltips and the crash site next |
| M3 | Bio dome farm, fabricator, ore recipes | not started |
| M4 | Dust storms (power and visibility penalties), solar power, night penalties | not started |
| M5 | Rocket build and launch, the Moon | built, two-player tests open: rocket fuel (R2) in 0.2.11; Astrogation Mainframe, rocket parts and launch pad (R3) in 0.2.12; rocket entity and launch (R4) in 0.2.13; travel, the moon Vanguard, uranium RTG and tier 2 parts (R5) in 0.2.14; the moon Sentinel, triad alloy, the tier 3 ship and the heavy pad (R6) in 0.2.15; the flight home to the Overworld and back (R7) in 0.2.16 |
| M6 | Return trips, full progression loop | not started |

The terrain is rolling red plains broken by flat-topped mesas whose cliffs show bare rust stone,
with a few blocks of regolith dust over everything, caves and canyons under it, old meteor craters
and heaps of rust stone (sometimes with ore showing) scattered across it, a rare hollow mound with a
doorway in its side that can be sealed and lived in, and no water anywhere: water boils away unless it
is inside a pressurised room. The night sky is thick with stars and a Milky Way.
Every week or so a meteor shower streaks the sky. What lands can come down on anything: it damages
builds, kills a player caught in the open, and on clear ground leaves a crater, sometimes with ore.

### The opening minutes

You wake in the cabin of your crashed ship. It is breached — a torn-out patch in the stern and one
cracked viewport pane — so your air is draining. Your supply locker has a pickaxe, hull plating, a
wrench, and the **Survival Manual**, a book that walks you through the first few hours. Replace the torn plates and the cracked pane and the cabin seals, though it holds no air yet.
The ship's oxygen generator is built into the wall of the utility room at the stern, but the RTG under it was
knocked dead in the crash: put it right with the wrench, the generator starts filling the room, and
through the air vent over the utility room's door the whole cabin fills too, in under a minute. An
air monitor on the bulkhead beside that door shows the cabin's air. A lever beside the generator switches
it off when you need the RTG's power for something else. Across the utility room is a CO₂ scrubber with
a filter fitted, and the locker holds two spare filters. In multiplayer the crew shares one wreck,
and each player finds their own locker waiting.

Your suit's O₂ tank does not refill by itself, even indoors: put it in one of the oxygen generator's
four tank slots and a running generator fills it in about a minute.

Running out of air is a slow decline — slowness, nausea, then half a heart every three seconds — not
a death timer, so being caught outside is a problem you can still solve.

### Air and pressure

Rooms hold real air. A room is a space closed off from the sky, and the game remembers how much air
is in it; its **pressure** is that air divided by the room's size. It changes only when something
moves air: an **oxygen generator** in one of its walls fills it (four blocks of air a second, so a
bigger room takes longer), a hole to the sky lets the air out, and opening it to another space
shares the air between them. Walk into an empty airlock and the air in the airlock and the room
behind it evens out; open the outer door with the inner one open and you vent the lot.

**Decompression.** A room opened to the sky does not empty at once: the air rushes out through the
hole over a few seconds, about 4 for a small room and 20 to 30 for a big one, and faster through a
bigger hole. A bang and roar marks the breach. Inside, the rushing air pulls you toward the hole, hard
enough near it to drag you through, while wisps stream past, a roar fills your ears and a fog of
condensation thins as the air goes. Patch the hole before the room is empty and it keeps what is
left. The wall monitor flashes BREACH. A generator does not feed a leaking room. Standing water boils
off once a room drops below 70%. Decompression itself does no damage; losing the air does. The test for
open sky reads terrain height rather than sky light, so a glass roof seals, as the bio dome needs.

What you breathe goes by **O₂ pressure** (the room's pressure, less the CO₂ in it):

| O₂ pressure | Breathing | Suit tank |
|---|---|---|
| 70% and up | your own air refills | untouched |
| 40–70% | your air drains at half rate | half rate |
| below 40% | as outside | full rate |

Plants grow and water stays liquid only at 70% or more. A generator starts when a room it feeds drops
below 90% and stops at 100%, drawing no power while it waits. It runs on FE power; the wreck gives
you a **salvaged RTG**, which makes enough power for one generator forever — one room you can always
retreat to. Growing beyond that is what solar power is for. A space larger than 32,000 blocks counts
as outside.

Breathing room air turns some of it into **CO₂**: alone in a 100-block room, about 4% in one
Minecraft day (half that in thin air, none on suit air). From 4% CO₂ you feel sick, and from 8% you
are also slowed and slowly hurt. A complete suit with air in its tank takes over at 4% with a single
beep, and hands back to room air once the CO₂ is below 3%. The air monitors turn to their warning
colour at 2%.

A **CO₂ scrubber** cleans every room touching one of its faces. Connect a duct to it and it also
cleans every room that duct run's supply vents face, so one scrubber can serve a whole base. Its limit
is shared between all the rooms it cleans. It needs no power; it takes a share of
the CO₂ each second, and with it that much air, so pressure slowly falls and the generator makes it
up. Its **filter** wears by how much CO₂ it removes and breaks when spent; use the scrubber with a new
filter to swap it, sneak-use empty-handed to take it out, or let a hopper feed in a replacement once
the old one breaks. Its light is bright green while scrubbing, dim with nothing to scrub, and red with
no filter, and a comparator reads how much filter is left. Without one, the other cures are diluting
the air or venting the room and refilling it.

**Ducts** take a generator's air to rooms it does not touch. An **air duct** is a pipe; touching
ducts form one network, and a generator touching any of them sends its air down it to every **supply
vent** the network reaches. A supply vent goes in a wall, floor or ceiling with a duct behind it and its
grille facing the room, and lets through up to 8 blocks of air a second. Ducts hold no air and lose
none; air arrives at once. Each room is filled as if the generator touched it, sharing the generator's
output with the rest, and several generators on one network add up. A supply vent facing a room that
is open to the sky stops (red light) and starts again once that room is sealed; the others carry on.
Its light is cyan while air flows. A duct, like any block, holds air back, but a thin pipe through a
wall looks like a hole, so a **sealed duct** (a duct and a hull plate) is a full block of wall with a
duct through it. A generator does not pass air between two duct runs that meet only at it.

A **storage tank** holds 400 blocks of spare air, about five small rooms' worth. Use it to set what it
does. **Hold** keeps the air. **Release** lets it out, free, into every sealed room it touches or
reaches through ducts and supply vents, at up to 20 blocks of air a second (a supply vent's own limit
still applies), never past 100%. **Pump** draws the room in front of its gauge into the tank at 10
blocks of air a second for 20 FE a tick, all the way to empty. Ducts carry air both ways: with a duct
on its gauge side instead, it pumps every room that duct run's supply vents face, as fast as the vents
allow. Pumping never trips a vent. Air keeps
its CO₂ in the tank: pump out a stale room and you get stale air back. A redstone signal can make it
release or pump while the signal lasts, and **emergency release** lets a holding tank release on its
own when a room it reaches drops below 70% O₂, until the rooms are full. Generators fill storage
tanks only once their rooms, the tanks in their slots and their own store are full. The gauge on its
front shows how full it is; the ring on top is cyan while releasing and amber while pumping, and a
comparator reads how full it is. Broken or wrenched, it keeps its air.

**Pumped airlock:** build the tank into the airlock wall with its gauge facing the airlock. Pump the
airlock out before opening the outer door, and release back into it after closing the door. Little
air is lost. With doors, a wall monitor's redstone output and the tank's redstone setting you can
automate it.

An **air vent** joins two rooms while it is open. If a breach would take a sudden drop of pressure
from one side (decided the moment the hole opens, before any air has moved) — more than 12% of full, or half of what is left — every open vent around the leaking
part slams shut first, and shows a small red light, so the rest of the base keeps its air. It never
opens by itself. The **air monitor** is a thin panel for a wall: its screen shows O₂ pressure, CO₂
and total pressure, coloured safe, warning or danger, and it gives a redstone signal on a reading you
choose (use it to set that): O₂ pressure, total pressure or CO₂. The **handheld air monitor** shows the same for the air around you while
you hold it. The HUD shows no room readings: on the left are your suit tank (the wide bar) and your
own air (the thin bar, only when it is not full).

Air escapes through two things: open space, and anything tagged `redplanet:leaks_air` — the damaged
ship parts, regolith (scorched too) and cobblestone, all solid enough to stand on and still full of
gaps. So a habitat built on open ground needs a floor. A plain cable leaks too, being a strip of conduit rather than a wall: bring power through a wall with a Sealed Cable. Everything else holds air, rust stone
included, so a cave in solid rock can be sealed.
That is deliberately a blocklist rather than a list of approved airtight blocks: a habitat built
from any other mod's blocks seals correctly instead of suffocating you for a reason nothing on
screen explains. Finding and patching a breach is the gameplay; guessing which blocks count is not.

### Blocks

The wreck you start beside:

| Block | Notes |
|---|---|
| Hull Plating (+ stairs, slab, wall) | The intact ship. Holds air |
| Scorched Hull Plating (+ stairs, slab, wall) | Same material, came through the fire |
| Reinforced Bulkhead | Structural grade, iron tools and up |
| Ship Door | A steel pressure door that opens by hand. Shut it holds air, open it lets it through; two make an airlock |
| Torn Hull Plating | A gash you can see through. **Leaks** |
| Hull Frame | Exposed ribs, climbable. **Leaks** |
| Cracked Viewport | Spiderwebbed glass. **Leaks**, and only Silk Touch recovers it |
| Scorched Regolith | Burnt ground around the impact |
| Impact Slag | Still cooling, lights itself |

Textures are drawn procedurally by `tools/gen_textures.py`, and block models, loot tables and tags
are generated by `./gradlew runData` rather than written by hand.

## Power, and playing with other mods

Every block with a power store keeps its charge when it is mined or picked up with the wrench.

Project Ares has a complete power system of its own — you never need another mod to run a habitat.

Every block of ours that stores or moves power exposes NeoForge's built-in
`Capabilities.EnergyStorage`, the same FE-style interface Mekanism, Powah, Thermal and most other
NeoForge tech mods implement. So if one of those is installed, their cables and generators can power
Project Ares machines and vice versa, with no compatibility patch and no configuration.

Optional integrations, each inert when the mod is absent:

| Mod | What it adds |
|---|---|
| Mekanism | Oxygen and hydrogen cross into and out of Mekanism's chemical tanks and tubes, on top of the power that already works |
| [CTMLib](https://modrinth.com/mod/ctmlib) | Connected textures: hull borders trace the outside of a group instead of boxing in every block |
| JEI | Recipe pages for Project Ares machines |
| Jade | Look at a machine: whether it is running, what it outputs. Power bars come from Jade itself |
| WTHIT | The same, through WTHIT's plugin system |

For development, the dev runs load one tooltip mod at a time: `./gradlew runClient -PtooltipMod=wthit`
(or `jade`, the default, or `none` to check the mod runs without either).

CTMLib needs a word on how it is wired, because a model that names a missing model loader does not
degrade gracefully — it fails, and the block turns into the missing-model cube. So the connected
models are not in the mod's own assets. They sit in a resource pack bundled inside the jar, and that
pack is only added when CTMLib is actually loaded. Install it and the hull connects itself up; leave
it out and you get plain cube textures and nothing else changes.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. First build takes a few minutes while NeoForge is downloaded and
Minecraft is decompiled; later builds take seconds.

## Running and verifying

```
./tools/setup-dev-env.ps1    # once per clone: RCON on, client onboarding screen off
./gradlew runClient          # dev client
./gradlew runServer          # dedicated dev server, RCON on port 25599
./gradlew runClientAutoJoin  # dev client that joins the local dev server on launch
```

`runServer` plus `runClientAutoJoin` is the multiplayer smoke test: once the client is in, the whole
of a real player's state can be inspected and manipulated from the server side over RCON, with no
window-driving. That matters because a datapack dimension does not exist on the GameTest server, so
anything involving Vermillion has to be checked against a real one.

```powershell
./tools/rcon.ps1 -Commands "execute as Dev run redplanet sealed"
./tools/rcon.ps1 -Commands "execute as Dev at @s run fill ~-2 ~-1 ~-2 ~2 ~3 ~2 minecraft:stone hollow"
```

Operator commands (permission level 2). Travel is a development tool — M5 replaces it with a rocket:

```
/redplanet travel planet
/redplanet travel overworld
/redplanet oxygen get
/redplanet oxygen set <ticks>
/redplanet sealed            # report the air where you stand: size, air, pressure
/redplanet rooms             # list the rooms holding air within 64 blocks
/redplanet pressure <percent>  # set the pressure of the room here (testing)
/redplanet co2 <percent>       # set the CO₂ share of the room here (testing)
/redplanet crashsite build   # build the wreck here (for a world that predates it)
/redplanet crashsite locker  # hand out another crew locker
/redplanet storm status|start|full|end|clear
/redplanet meteors status|start|end   # the meteor shower cycle
/redplanet meteors strike    # one ore-carrying meteor onto clear ground near you
/redplanet meteors strike at <x y z>  # one onto exactly that spot, whatever is there
/redplanet mainframe check <x y z>    # check the Astrogation Mainframe whose terminal is there, as a wrench would
/loot give @s loot redplanet:books/survival_manual  # another copy of the Survival Manual
```

The manual's text is in `assets/redplanet/lang/en_us.json` under `book.redplanet.survival_manual.*`,
one key per page; a page holds 14 lines of about 19 characters.

## Credits

- Built on [NeoForge](https://neoforged.net/) from the official
  [MDK-1.21.1-ModDevGradle](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle) template.
- Parameter names from [Parchment](https://parchmentmc.org/).
- Ad Astra and Space Dimensions were read as reference for how others have approached space
  progression. No code or assets from either are used here.
- Connected textures are provided by [CTMLib](https://modrinth.com/mod/ctmlib) (GPL-3.0) when it is
  installed. It is an optional runtime dependency, linked against and never bundled.
- Written with AI assistance (Claude Code).

No Minecraft game files, assets or decompiled code are included in this repository.
