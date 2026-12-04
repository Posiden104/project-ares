# Oxygen rework

**Status:** stage 1 (pressure) is built and in testing — see [MODLOG.md:1591](../MODLOG.md#L1591),
including the choices made while building it. Stages 2–5 are built too, each noted under its stage
(stage 2 CO₂, stage 3 decompression, stage 4 ducts, stage 5 storage tanks). The design is built.

**Goal:** make life support more realistic. Rooms hold real air that takes time to build up, so
breaches and sloppy airlock use have consequences, and a well laid out base is worth building.

Numbers marked *(starting value)* are expected to change in playtesting. Everything under
[Open questions](#open-questions) is **not yet agreed**.

**Old saves:** there are none to keep, so no conversion is needed. Test in new worlds.

## What changes from today

| Today | After the rework |
|---|---|
| A room is open, sealed or pressurised | A room holds an amount of air, and some of it can be CO₂ |
| A running generator pressurises a room instantly, whatever its size | The generator adds air over time, so big rooms take longer |
| A hole makes the whole space open at the next check | Air rushes out over a few seconds or longer |
| Airlocks cost nothing | Air is lost or shared every time spaces connect |
| Breathing has no effect on a room | Breathing turns usable air into CO₂ |
| The generator runs whenever it is switched on and powered | The generator stops when nothing needs air |
| A sealed room without a generator drains you at a quarter rate | Your drain depends on the room's O₂ pressure |

## Air model

**Air is never created or lost by accident.** Generators make it, rooms and tanks hold it,
scrubbers remove CO₂, and opening to the outside loses it.

**Pressure = air in the room ÷ room size.** A full room is at 100%.

| Event | Result |
|---|---|
| Two spaces connect (door, vent, broken wall) | Their air combines and the pressure evens out |
| A room is split | Each side gets its share by size |
| A room opens to the sky | Its air escapes |
| A generator runs | It adds air |

Connected rooms even out instantly when a door opens. Only air lost to the outside takes time (stage
3).

CO₂ goes wherever the air goes. It mixes when spaces connect, splits when they are divided, escapes
in a breach, and stays in air that is pumped into a storage tank.

### Airlock example

A 100-block base has a 10-block airlock, and the base starts at 100%.

1. You come in while the airlock is empty. Opening the inner door spreads the base's air over 110
   blocks, leaving both at about **91%**. The generator stays off.
2. A second trip with an empty airlock brings the base to about **83%**. The generator starts.

Opening both doors at once starts venting the base. Breaking into a cave also takes air: a sealed
cave takes it until the pressures match.

### O₂ pressure

**O₂ pressure = total pressure − the CO₂ share.** A room at 100% total pressure with 8% CO₂ has
**92% O₂ pressure**. This leaves out the other gases in real air to keep it easy to follow.

- Breathing limits use **O₂ pressure**.
- The generator uses **total pressure**, so dirty air does not make it over-pressurise a room.

## Breathing and the suit

| O₂ pressure | Effect | Suit tank use |
|---|---|---|
| 70% and up | Breathing is fine | None |
| 40–70% | Your air drains at 50% of the normal rate | 50% of normal |
| Below 40% | Same as outside | Normal |

The suit otherwise works much as it does now: a complete suit with air in its tank keeps your lungs
topped up, and a broken piece doubles tank use. Today's values are 30 seconds of lung air and 4
minutes of tank air.

From 40–70%, you also add **50% less CO₂** to the room. The other half of your consumption comes from
your own supply: the suit tank, or your lungs without a working suit. A broken piece still doubles
tank use.

## CO₂

Breathing room air turns some of it into CO₂. That does not change total pressure by itself. Small
rooms and more players mean faster buildup.

| How you are breathing | CO₂ added to the room |
|---|---|
| Room air at 70% O₂ pressure and up | Normal |
| Room air at 40–70% | Half of normal |
| Fully on suit air, including a CO₂ takeover | None |
| Below 40%, the same as outside | None |

At 2% CO₂, only the air monitors change to their warning color. There is no HUD warning.

| Room CO₂ *(starting values)* | Effect without suit air |
|---|---|
| 2% | Warning only |
| 4% | Nausea |
| 8% | Nausea, slowness and slow damage |

**Suit takeover:** at 4% and up, a complete suit with air in its tank switches to suit air
automatically and protects the wearer.

- It beeps **once**, heard only by the wearer.
- It stays on suit air until room CO₂ drops **below 3%**, so it does not beep repeatedly around 4%.

**Targets** *(starting values)*, for one player in a 100-block room with no other air loss:

- With no scrubber, nausea starts after about **20 minutes**, one Minecraft day.
- With scrubbing, the player uses enough air to restart the generator about **50 minutes** after the
  room is full.

**Ways to deal with CO₂:** scrub it, dilute it with cleaner air, or vent the room and refill it,
which wastes air.

### CO₂ scrubber and filters

- Removes CO₂, so pressure slowly drops and the generator eventually replaces the lost air.
- Needs **no power**. Its running cost is filters.
- Makes no O₂ and does not fill tanks.
- Cleans only the air space it touches, including rooms joined by open doors or pass-through vents.
  A closed-off room needs its own scrubber, or a duct from a scrubber to a supply vent in it.
- A filter wears in proportion to the CO₂ removed. When it breaks, scrubbing stops until it is
  replaced.
- A hopper can insert a replacement once the old filter breaks.

## Decompression

- A small room empties in about **3–5 seconds**, a big one in **20 or more** *(starting values)*.
- Bigger holes empty a room faster.
- The rush of air pulls you toward the hole and can drag you through it.
- Wind, sound and fog make it obvious.
- Decompression does **no direct damage**. Losing air and being pulled around are the danger, and a
  hard landing still hurts as usual.
- Standing water boils off when pressure drops.

**Doors:** normal doors always open, whatever the pressure difference, so mistakes have consequences.
A later **pressure door** could refuse to open until both sides are close to equal, as a reward for
building better airlocks.

## Vents

There are two separate blocks.

### Pass-through vent (today's vent)

Joins the spaces on its sides while open. **Any sudden drop in total pressure on any side** slams it
shut. This covers breaches to the sky and into caves, including from rooms that are already low on
air.

A drop is judged **as soon as an opening appears**, by how much the connected air space will lose once
pressure evens out. It does not matter how long the air takes to leave. The vents close right away
if:

- the loss will be more than **12% of full pressure**, or
- the opening will take **half or more of the space's remaining air**, which covers spaces already
  low on air, or
- the opening is to the **sky**, which always closes them.

Other rules:

- **Which vents close:** only those bordering the leaking section, found by treating every vent as
  shut. With rooms A, B and C in a row, a leak in C closes the B–C vent, and A and B stay connected.
- It must react as soon as the breach happens, not on today's once-a-second check.
- It does not reopen on its own. You can reopen it by hand, including to share air with an empty room.
  It ignores the drop caused by its own opening and protects as normal once pressure settles. It
  still shuts if a side is open to the sky.
- Today's redstone control stays: a signal shuts it, and removing the signal opens it.
- **Red light:** a small red dot in the corner, on any side you can see, that glows in the dark. Only
  an automatic closure turns it on. Reopening the vent turns it off.

Well placed vents keep a breach in one area from draining the whole base.

### Supply vent (new)

Releases air from a duct into a room.

- It stops feeding a room that is open to the sky. Other supply vents keep working.
- It resumes once that room is sealed again.

## Ducts

- Carry air from generators to supply vents, and to and from storage tanks.
- Hold **no air**. Delivery is instant, up to a flow limit.
- Carry air both ways: a storage tank pumping through a duct, or a scrubber on one, reaches every
  room the duct run's supply vents face.
- Need a way to pass through walls without leaking.
- The power cable network (`PowerNetworks`, `SealedCableBlock`) is a useful model for connecting
  them.

## Oxygen generator

- Adds air to rooms over time. It can still feed an adjoining room without ducts.
- Starts for a room below **90%** and keeps going until it reaches **100%**.
- Also runs when suit tanks or storage tanks need filling. While running, it also tops up rooms at
  90–99%.
- Draws **no power** when rooms and tanks are full.
- Several generators add their output together.
- Keeps its built-in O₂ store, which can still fill tanks with the power off.
- **Switched off**, it does nothing except fill tanks in its slots from that store. Its stored power
  stays unused and undrained, and it makes no air.
- Its **leak light** means it is next to a space open to the sky and is not sending air there.

**What gets air first:**

1. Rooms below 70%
2. Suit tanks in the generator's slots
3. Rooms, up to 100%
4. Storage tanks

The generator replaces air lost to breaches and airlocks, and air removed by scrubbers. Proper
airlocks save power that can run other things.

## Storage tanks

Placeable blocks that:

- **store** spare air,
- **release** it to fill a room quickly (free), and
- **pump out** a room (costs power).

They release only when the player or redstone tells them to, with an optional automatic emergency
setting. Stored air keeps its CO₂.

- A tank cannot push a room above **100%**. It stops releasing there.
- Pumping into a tank **never closes vents**, however fast. It is deliberate and makes no new opening.

**Airlock pump:** pumping the airlock into a tank before opening the outer door recovers its air.
With tanks, doors and the wall monitor's redstone output, players can build their own automatic
pumped airlocks. There is no single ready-made airlock block.

## Monitors and screens

There are two air monitor items. There is no separate pressure sensor. Neither monitor needs power.

### Wall monitor (block)

- A thin panel mounted on a wall, with an LCD facing out.
- Reads the air in front of it and does not affect the room's seal.
- Shows **O₂ pressure**, **CO₂ level** and a color-coded status (safe, warning, danger) based on the
  worse of the two.
- Shows **total pressure** as a smaller third reading, so it is clear why the generator is off.
- Sends a redstone signal. Right-click to choose the reading (O₂ pressure, total pressure or CO₂),
  a threshold, and whether the signal is on above or below it.
- Warns when a space is getting close to the room size limit.

Put one on each side of an airlock door to see both sides.

**Status colors.** The worse reading wins.

| Status | O₂ pressure | CO₂ |
|---|---|---|
| Safe | 70% and up | Under 2% |
| Warning | 40% to under 70% | 2% to under 4% |
| Danger | Under 40% | 4% and up |

### Handheld monitor (item)

- Hold it to see live readings for the air around you on its own LCD. No menu to open.
- Shows total pressure as a smaller reading, like the wall monitor.
- No redstone output.

### Screens on tanks

- **Suit O₂ tank:** exact percentage when held, and a simple segmented gauge on the inventory icon.
  The screen replaces today's bar under the icon.
- **Storage tank:** how full it is, its current mode and its CO₂ level.

## HUD

- Shows **no room readings**. Those come from the wall and handheld monitors.
- The **big bar is the suit tank** and the **small bar is your lungs**, swapped from today.
- The lung bar **only shows when it is not full**.
- The bars are **vertical, on the left side of the screen**. The tank bar fills from the bottom, with
  the thin lung bar just to its right.
- The tank bar shows whenever the worn chest piece has a tank fitted.
- No numbers or text.
- The bars turn amber, then red, as air runs low.
- An incomplete suit makes the tank bar gray. A broken suit adds a small cracked icon.

The client still needs to know whether you are sheltered, for storm visuals and wind sound, but the
HUD does not show it.

## Starting ship

The owner is building a new starter ship **by hand**. The rework should not depend on the layout of
today's generated wreck (`CrashSite`).

The plan needs the ship to have:

- an **oxygen generator** and a power source for it (today, the salvaged RTG that the player repairs),
- a **supply locker**,
- a **wall monitor** in the starting cabin, so a new player can check the air. The Survival Manual
  explains it.
- a **CO₂ scrubber** with a filter, and a few spare filters in the locker (stage 2).

Both blocks exist now. Today's wreck has the scrubber in the utility room's starboard wall, and two
spare filters in each locker.

**Airlock:** the ship has a small two-door airlock. Today's wreck has a single outside door, which
after the rework would vent everything connected to it.

To keep an ordinary airlock trip from closing vents, the space connected to the inner door needs to be
at least about **7.4 times** the airlock's size. A 2-block airlock needs about 15 blocks.

**Getting it into the game:** the owner saves the ship with a structure block (up to 48 blocks in
each direction), and the mod places that file in place of today's generated wreck. Check how supply
lockers work with it in multiplayer, where each player currently gets their own.

- After the player patches it, the cabin must fill before their lung and suit air run out. The
  starting helmet is cracked, so the suit tank drains at double rate. This is the most important
  balance number.

## Technical notes and risks

### Saved rooms

Today `SealedRoomCheck` searches the room from scratch each time and remembers nothing about the air.
The rework needs rooms that are saved with their air and CO₂ and updated as blocks change. This is the
biggest piece of work, and everything else depends on it.

- **Change detection:** doors, vents, placing and breaking, explosions, pistons and other mods can
  all change a room. Some changes may not notify us, so an occasional recheck is needed.
- **Conservation:** merging, splitting, saving and loading must not create or delete air.
- **CO₂ from the start:** stage 1 should save room air in a form that is ready for CO₂, so the save
  format does not need to change in stage 2.
- **Partly unloaded rooms** freeze. They do not count as breached.
- **Size limit:** raise it from 4096 to around **32,000** blocks, if performance testing allows.
  Anything bigger counts as outside, which suits huge caves. The wall monitor warns first, so
  expanding a base does not vent it by surprise.
- **Vent timing:** the shut-or-stay decision must be made before any air moves.

### Other risks

- The decompression pull must feel right and stay in sync in multiplayer.
- Clients only need readings they can see, sent when they change.
- The live LCDs on blocks and held items need custom rendering. Try this early in stage 1, since the
  monitors and suit tank screens depend on it.

### Existing features to update

| Feature | Change |
|---|---|
| Crop growth (`DomeGrowth`) | Need 70% O₂ pressure or more |
| Water (`Evaporation`) | Needs 70% O₂ pressure or more; boil off standing water when it drops (stage 3) |
| Player oxygen (`OxygenSystem`, `PlayerOxygen`) | Use O₂ pressure bands and CO₂ effects |
| HUD and its network packet | New vertical layout with no room readings (see [HUD](#hud)) |
| Storm visuals and wind sound | Depend on being sheltered, not on pressure |
| Vents (`VentBlock`) | New closing rules |
| Generator and its status lights | New start and stop behaviour |
| Jade and WTHIT tooltips (`MachineTooltips`) | Show the new readings |
| `/redplanet sealed` | Report room size, air, pressure and CO₂ |
| Survival Manual and README | Explain the new rules |

## Build stages

Each stage should be playable and tested before the next one starts. Making `/redplanet sealed`
report room size and air in stage 1 will make these tests much easier.

### Stage 1: Pressure — built

Choices made while building, beyond what is above: the generator fills rooms at **4 blocks of air a
second** (2 was too slow for the starting cabin); its yellow light means it touches no closed room at
all; the wall monitor's signal can follow O₂ or total pressure; a closed door squeezes its cells' air
into the room, up to 110%, so closing and reopening it loses nothing.

Saved rooms, doors, breathing bands, generator start/stop and priority (without storage tanks), both
monitors (pressure only), wall monitor redstone output, suit tank screens, the new HUD, the vent's
red light and updates to existing features. Venting and vent closing start simple.

**Test:**

- A room with twice the space takes about twice as long to fill.
- The airlock example gives about 91%, then 83%, with the generator off after the first trip and on
  after the second.
- Closing a door splits air by size. Reopening it neither adds nor loses air.
- The generator starts below 90%, stops at 100% and then draws no power.
- Room air survives saving, reloading and unloading part of a room.
- A breach closes a pass-through vent, its red light comes on, and the room behind it keeps its air.
- Breathing and suit tank use match each of the three bands.
- The starting ship can be survived from a new world.
- A new opening that will take over 12% closes only the vents bordering the leak. A smaller loss
  closes none, unless it takes half the remaining air or opens to the sky.
- The starting cabin's wall monitor shows the cabin filling.
- A vent can be reopened by hand into an empty room.
- The HUD shows a vertical tank bar on the left, hides full lungs and shows no room readings.
- Performance holds with a large base near the size limit.

### Stage 2: CO₂ — built

Choices made while building: scrubbing takes a share of the room's CO₂ each second (1/90, capped at
eight players' worth), so a room settles near 0.3% with one player rather than at zero; the scrubber
has no screen (fit or swap a filter by using it with one, sneak-use to take it out, a comparator reads
filter left); a filter holds 20 blocks of CO₂, about five days for one player. Recipes: scrubber 3
iron, 1 titanium, 1 cable; filter 2 regolith, 1 iron. See [MODLOG](../MODLOG.md) for what was tested.

Breathing, scrubbers, filters, CO₂ effects, suit takeover and beep, CO₂ monitor readings and
redstone output, and the starting ship's scrubber and spares.

**Test:**

- CO₂ builds up faster in a small room and with two players, and meets the 20-minute target.
- Merging, splitting and venting move CO₂ correctly.
- Each CO₂ level gives its effect.
- From 40–70% O₂ pressure, both your consumption and the CO₂ you add are half of normal.
- The suit beeps once, only for the wearer, and switches back below 3%.
- Filters wear only while removing CO₂. A broken filter stops scrubbing, and a hopper replaces it.
- Scrubbing lowers pressure until the generator restarts.

### Stage 3: Decompression — built

Choices made while building: a room with a hole loses a share of its air each tick, 0.4 × the hole's
size (faces open to the outside) ÷ √volume, so a 75-block room is nearly empty in about 4 seconds and a
3600-block one in about 30; patching the hole in time keeps the rest. Rooms joined to each other still
even out at once; only air lost to the outside takes time. The pull is worked out on each player's
own client from where the nearest hole is and how hard the air rushes (√pressure); it falls off with
the square root of distance, so you can walk against it from across a room but not beside the hole.
A generator does not feed a leaking room. Standing water boils off below 70% O₂ pressure, the same
line new water already used. See [MODLOG](../MODLOG.md) for what was tested.

Gradual air loss, immediate vent response, the pull, wind, sound, fog and standing water boiling off.

**Test:**

- Small and big rooms meet their target times, and bigger holes are faster.
- Vents shut on sudden drops, including sky and cave breaches, even from rooms already low on air.
- A vented area does not drain the rooms behind closed vents.
- The pull works for two players at once.

### Stage 4: Ducts — built

Choices made while building: an air duct is a thin pipe and holds air back like any block, and a
**sealed duct** (a full block of wall with a duct through it) is the way through a wall that also looks
sealed; a supply vent lets through at most 0.4 blocks of air a tick (two generators' worth); a
generator splits its air between all the rooms it reaches, directly or through vents, with the same
priority as before; a generator does not relay air between two duct runs that meet only at it. See
[MODLOG](../MODLOG.md) for what was tested.

Ducts, supply vents, flow limits and passing ducts through walls.

**Test:**

- One generator supplies several separate rooms.
- Breaching one room stops its supply vent while the others keep filling. It resumes after repair.
- Duct passages through walls do not leak.

### Stage 5: Storage tanks — built

Choices made while building: a tank holds 400 blocks of air; it releases up to 1 block of air a tick
(5 generators' worth), through a supply vent no faster than the vent allows; it pumps only the room in
front of its gauge (or, with a duct on its gauge side, the rooms that duct run's supply vents face,
within the vents' limit), at 0.5 a tick for 20 FE a tick, down to empty; the redstone setting makes it
release or pump while powered; emergency release starts below 70% O₂ and runs until the rooms are
full; a tank keeps its air when broken. Settings are on a screen opened by using the tank. See
[MODLOG](../MODLOG.md) for what was tested.

Storing, releasing and pumping, controls, redstone, the emergency setting and storage tank screens.

**Test:**

- Pumping and releasing keeps the same total air and CO₂.
- Releasing fills a room faster than a generator alone.
- Pumping needs power and releasing does not.
- A player-built pumped airlock recovers its air.
- The generator fills storage tanks last.

### Later

- **Plants:** growing crops slowly turn CO₂ back into breathable air, making the bio dome part of
  life support. A dome would need many plants to support a player.
- **Pressure door.**
- **Return ducts** for central scrubbing. — **Built**: ducts carry air both ways, so a scrubber with a
  duct on it cleans every room that duct run's supply vents face, sharing its usual limit between them.
  No separate return duct block. See [MODLOG](../MODLOG.md#L1997).

## Open questions

The main rules are settled. These details are **not yet agreed**, and can be worked out in their
stage.

- **Balance:** generator output, duct flow, tank capacity, pumping power, pull strength, filter life
  and how room air compares with suit tank air.
- **Controls:** setting a storage tank's mode.
- **Recipes and progression:** when scrubbers, filters, monitors, ducts, tanks and pressure doors
  become craftable.
