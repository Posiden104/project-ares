# Rover

**Status:** the open rover's first version is built and tested
([MODLOG.md:2908](../MODLOG.md#L2908)): driving, battery, the suit air line, headlights, cargo,
damage and repair, the wrench pickup, the driving display and the charging pad. It has **no
recipe** yet (decision 3, craft or find, is still open), so it is in the creative tab only. The
pressurised rover is for later. Numbers marked *(starting value)* are placeholders for playtesting.

**Changed while building** (see the MODLOG entry for all of it):

- The cargo bay opens by sneak-using the rover; there is no suit tank slot pair in it.
- A battery cell adds 9,000 FE (about 300 blocks).
- The headlights shine, and draw power, only while someone is driving.
- The pad's air comes from storage tanks: one block of air is 20 suit-tank units, so a full storage
  tank fills under half the rover's tank.
- The pad is a single block; any part of the rover over it counts. Its readout is the driving
  display, not an LCD on the pad.

## Decisions (2026-12-05)

1. **A vehicle you ride** (an entity), not a block-built one.
2. **Open frame first.** The pressurised version is **left for later**; its proposal is kept below
   (see [Pressurised rover](#pressurised-rover-later)).
3. **Craft or find: left for later.** Idea to keep: the player **starts with a rover that crashed
   separately, with a beacon on it**, so the first expedition is going out to find it.
4. **About 4,000 blocks per full charge** to start.
5. **No driving the open rover without a suit**: it is open to the air. You can't get on without a
   helmet and suit.
6. **Two seats:** driver and passenger.
7. **It climbs 2-block heights** without jumping (decided after the first round).

## What the rover is for

On foot, a full suit tank lasts **4 minutes** (4,800 ticks) plus 30 s of breath. That puts anything
further than about 2 minutes' walk out of reach for a round trip. Today that limits players to the
area around the wreck, while meteors, copper deposits, caves and other players' signal beacons can be
much further away.

The rover is a **range extender**. It moves you faster, and more importantly it carries **air, power
and cargo** with you, so an expedition is limited by how well you planned it rather than by one suit
tank. It should feel like the base on wheels: the same power and air systems, just mobile.

It should **not** remove the danger of the surface. It runs out of charge, it breaks, storms and
meteors still matter, and you still need your suit.

## Core design (proposal)

### Form: a rideable entity

A vehicle you place, ride and pick back up, like a boat or minecart, not a structure built out of
blocks.

- About **2 blocks wide, 3 long, 1.5 tall**, with two seats: driver and passenger.
- W/S drive, A/D steer, mouse looks around. Climbs **2-block heights** without jumping (decision 7); low gravity
  makes it bounce a little over bumps and fall slowly off ledges.
- Top speed about **2.5× walking** *(starting value)*. Faster on flat regolith; slower on loose
  regolith and dense regolith.
- It is the mod's first entity, so it needs a model and renderer (see [Art](#art)).

A block-built vehicle (place wheels, a chassis and a console, then "start" it, as some tech mods do) was
considered: more freedom, but a lot more work, and it fights Minecraft's movement and collision. Not
recommended for the first version.

### Air: an open frame with a suit umbilical

The first rover is **open**: you sit outside in your suit. It carries an **air tank**, and while you
are seated your suit **breathes from the rover** instead of from your own tank, which also tops your
tank back up slowly.

- Rover air tank: **4 suit tanks' worth** (19,200) *(starting value)*. Both seats share it.
- Getting off means you are back on your own tank, so a stop to mine has the same 4-minute limit as
  walking, but you come back to a full tank.
- Filled at the [charging pad](#the-charging-pad) from the base's air ducts, or by hand with oxygen
  tanks.
- A **pressurised** version comes later (see [Pressurised rover](#pressurised-rover-later)).

### Power: a battery pack

The rover runs on the mod's power units (FE). It is charged at the base, and every block driven costs
power.

| | Value *(starting value)* | For comparison |
|---|---|---|
| Battery pack | 120,000 FE | 3 battery blocks |
| Driving | 30 FE per block moved | about 4,000 blocks per full charge |
| Headlights | 2 FE/tick while on | same as a lamp |
| Umbilical air | no power cost | air comes from the tank |
| Charging rate | 100 FE/tick | about 20 minutes from empty |

One RTG (10 FE/tick) takes half a day to fill it, so a rover used every day needs real power
generation, which is Leonidas_Rex's point: you need power figured out first.

When the battery runs flat the rover stops. It can be **pushed** slowly by hand, or recharged on the
spot from battery cells carried as cargo. Out of power and out of air far from base is the failure
case the player should be planning around.

### The charging pad

A 3×3 floor block (or one block the rover parks over) that connects to cables and air ducts. Park on
it and the rover charges and refills its air tank. The pad shows the rover's charge and air on a small
LCD, like the air monitor.

### Cargo

**18 slots** *(starting value)*, opened from the passenger seat or by sneaking and using the rover. A
suit tank slot pair lets you swap your tank without opening your inventory.

### Damage and repair

The rover has **health** like the battery does.

- Hitting things at speed, falling off cliffs and dust storms wear it down. A **direct meteor hit
  wrecks it** (it drops a broken rover and part of its cargo), consistent with meteors killing players.
- Repaired with hull plating and the wrench. The wrench (sneak-use) also **picks it up**, keeping its
  charge, air and cargo, the same as stored power staying with machines today.

### Getting one

**Not decided** (decision 3). Two routes, which could both exist:

- **Find it:** a rover that came down apart from the ship, with a signal beacon on it, somewhere
  within reach of the crash. Going to get it is the first expedition; it may need repairs or a
  charge before it drives.
- **Craft it:** from parts, as below.

Crafting, if used: four parts made in the fabricator, then assembled:

| Part | Made from *(starting value)* |
|---|---|
| Chassis | hull frames, titanium ingots |
| Wheel (×4) | titanium ingot, iron, a motor each |
| Battery pack | battery cells, copper wire |
| Control console | circuit boards, glass, a lamp |

Assembly: combine the four parts in the fabricator into a **rover kit** item; use it on the ground to
place the rover. This puts the rover after titanium, copper and steady power: mid-game.

### While driving

A HUD in the corner shows charge, air, speed and the direction to the nearest
[signal beacon](../src/main/java/com/redplanet/beacon/SignalBeacons.java), so the way home can be
found at night or in a storm. Headlights on the light key.

## Later (not in the first version)

- **Roof solar panel**: a slow trickle charge that gets dusty, like the ground panels.
- **Fuel-cell power** from the hydrogen and methane tanks the gas system already has, for long range.
- **Trailer** for more cargo, or a towed mining drill.
- **Aluminum** parts once bauxite exists (content-ideas O7 and R8): a lighter, faster rover.

## Pressurised rover (later)

**Left for later** (2026-12-05). The proposal below is kept for when it comes back.

The open rover is for **day trips**: fast, cheap, nimble, but you are outside the whole time. The
pressurised rover is for **expeditions**: when you are out through a storm or a night, or far enough
that you can't get home in one go. What it gives that the open one can't:

- **Storm shelter.** In a storm a player in the open uses air 1.5× as fast and every suit piece wears
  down (a whole storm costs about two thirds of a helmet). Inside the cabin: no extra drain, no wear.
  In the open rover you take both.
- **A bunk.** A cryo bunk in the back: sleep through the night and set your respawn there, far from
  base. That makes a multi-day trip possible.
- **Suit off.** Take the helmet off inside, fix a broken suit with a repair kit, swap tanks. It can
  also carry someone whose suit is broken back to base, which the open rover can't (decision 5).
- **Its air is a room.** The cabin uses the same air rules as a base: getting in and out through the
  door vents some air, like an airlock, two people breathing build up CO₂, and it needs a CO₂ filter.

The price, so the open rover stays worth having:

| | Open | Pressurised *(starting value)* |
|---|---|---|
| Speed | 2.5× walking | 2× walking |
| Cost per block | 30 FE | 45 FE |
| Battery | 120,000 FE | 240,000 FE |
| Range | ~4,000 blocks | ~5,300 blocks |
| Size | 2×3 | 3×4, needs a wider path |
| Climbs | 2-block heights | 2-block heights, slowly |
| Recipe | mid-game | after the open rover; needs hab glass, an airlock door, a bunk |

## Art

**Built as a dune buggy** (owner's request, [MODLOG.md:2980](../MODLOG.md#L2980)): a low orange
tub with a sloped nose, knobbly tyres (bigger at the back) under orange fenders, an exposed tube roll
cage with a light bar, bucket seats, a bull bar with the headlights, the battery and air tank on the
rear deck, and a whip antenna with a chequered flag. Still to come: a broken variant, and item icons
for the kit and parts if crafting is chosen.

## Open questions

1. **Craft or find** (left for later, decision 3).
2. **Pressurised rover** (left for later): is storm shelter plus a bunk the point of it?
