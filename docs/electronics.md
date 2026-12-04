# Electronics (design proposal)

**Built 2026-12-02** ([MODLOG.md:2325](../MODLOG.md#L2325)). Where the build differs from this design, the MODLOG says so (silica from 64 loose regolith, not 256 regolith). This expands the "Electronics" batch in
[content-ideas.md](../content-ideas.md) (O1, O2, R1 to R5, R13). Every number is a starting value to
tune in playtesting, in the same spirit as
[Tuning.java](../src/main/java/com/redplanet/Tuning.java).

## Decisions (2026-12-01)

1. **Real names:** Chalcopyrite Ore, and so on.
2. **Gate existing recipes** behind the circuit board (see [Gated recipes](#gated-recipes)).
3. **Copper safety net: option (c).** Copper comes only from ore, common enough to rely on, plus a
   small starting stock of copper in the supply locker.
4. **The first circuit board is a craft,** not a find.
5. **New: the Machine Block.** Every machine is built around one (see [below](#the-machine-block)).

## Built (2026-12-02)

The whole tier is built ([MODLOG.md:2325](../MODLOG.md#L2325)), including the gated recipes and the starting copper in the locker. What was already in the mod when this was designed:

- **Copper Ore** exists (`copper_ore`): rust stone, 16 veins of 8 a chunk, y -16 to 96, drops vanilla
  raw copper, and the fabricator smelts it. Keep it; only its display name changes to
  **Chalcopyrite Ore** (decision 1). The id stays `copper_ore` so worlds are unaffected.
- **Signal Wire** (1 copper ingot for 8) carries redstone signals, but **redstone dust is still
  unobtainable**, so the redstone recipe is still needed.
- The battery is now called **Capacitor Bank** and its repair item the **Capacitor Cell** (ids
  `battery`, `battery_cell` unchanged). The battery recipe below uses capacitor cells.

Since built: silica, wafer, copper wire, circuit board, motor, redstone recipe, Machine Block,
the gated recipes, locker copper.

## Why

- The planet makes only iron, titanium and ice. There is **no way to get redstone dust** (checked in
  the data files, not in game), although air monitors, vents and the oxygen generator all use
  redstone.
- Every machine is built from iron, titanium, glass and hull plating. A second material tier gives
  progression something to climb, and gives later machines (advanced solar, drill rig, weather
  station, ore scanner) something to be made of.
- Copper and silicon are what the real thing is made of, so they read as right.

## The chain at a glance

```
Chalcopyrite Ore ──► raw copper ──► copper ingot ──► copper wire ─┬─► redstone dust
Silica Deposit  ──► silica ──┬────────────────────────────────────┤
                             └─► silicon wafer ──► circuit board ─┴─► motor, machines
```

Iron ingot ×4 ──► Machine Block ──► every machine (see [below](#the-machine-block))

Everything is made in the **fabricator**, like today's recipes. Raw copper smelts automatically, as
raw iron and raw titanium do.

## New blocks

| Block | Looks like | Hardness / tool | Drops |
|---|---|---|---|
| **Chalcopyrite Ore** | rust stone with green-gold flecks | like hematite, stone pickaxe | raw copper (vanilla item) |
| **Silica Deposit** | pale cream-white seams, slightly glassy | softer than rust stone, any pickaxe | 2 to 4 silica |

Chalcopyrite also **stains mesa cliffs green** where a vein reaches the surface (a patch of
oxidised copper), so a careful player can spot it from far off. That is a texture variant plus a
small surface feature, and can wait for a second pass. — **Built** ([MODLOG.md:2538](../MODLOG.md#L2538))

## World generation (rough)

Both appear in the existing `the_red_planet` biome's underground ore step, next to hematite and
ilmenite.

| Ore | Replaces | Vein size | Veins per chunk | Height | Notes |
|---|---|---|---|---|---|
| Chalcopyrite | rust stone | about 10 | about 10 | wide, middle depths, peaking around the middle of the range | a bit rarer than iron, so iron stays the staple |
| Silica Deposit | rust stone and regolith | about 14 | about 6 | near the surface to mid depth, also exposed in canyon walls | common; found by walking the canyons |

Compare today: hematite is size 9, 28 per chunk, trapezoid from -24 to 104; ilmenite is size 13,
2 per chunk, from the bottom to 40. These numbers should make copper findable in the first
hour of exploring without making iron irrelevant.

**Meteors:** leave the 65/35 hematite/ilmenite split as it is for now. Copper and silica are not
scarce enough to need a meteor.

## Items and recipes

All recipes are fabricator recipes (`redplanet:fabricating`). Time is in ticks, as in the existing
files; the fabricator draws 15 FE a tick while working.

| Item | Recipe | Time | Notes |
|---|---|---|---|
| **Copper Ingot** (vanilla) | 1 raw copper | 100 | automatic, like iron. Uses the shared `c:ingots/copper` and `c:raw_materials/copper` tags so other mods accept it |
| **Copper Wire** | 1 copper ingot → 6 wire | 40 | the cheap part |
| **Silica** | dropped by the deposit | | also see "Safety net" below |
| **Silicon Wafer** | 2 silica → 1 wafer | 160 | slow on purpose: this is the bottleneck for circuits |
| **Redstone Dust** (vanilla) | 1 copper wire + 1 silica → 2 dust | 60 | replaces the missing vanilla source. Real use is small, so it does not need to be expensive |
| **Circuit Board** | 3 copper wire + 1 wafer + 1 iron ingot | 160 | the gate for tier 2 |
| **Motor** | 3 copper wire + 2 iron ingots + 1 titanium ingot | 200 | pumps, drills, sweepers, doors |

All of these should work with the fabricator's crafting queue and JEI page with no extra code. Per
the ideas.md rule, none of this is built until you say so.

## What they unlock

New things made from them (proposed in content-ideas.md): the **Ore Scanner** (R12), **Weather
Station** (M14), **Panel Sweeper** (M15), **Advanced Solar Panel** (M8), **Drill Rig** (M5), the
**Ice Melter** (M1) and others. The copper and silica tier is what they all cost.

## The Machine Block

A plain casing of iron: the shell every machine is built around.

| | |
|---|---|
| **Recipe** | 4 iron ingots → 1 Machine Block (fabricator, 80 ticks) |
| **Looks like** | a dark iron box with corner bolts and a recessed panel; no machine face, so it reads as unfinished |
| **As a block** | places and holds air like hull plating; hardness like a machine (pickaxe, stone tier or better), drops itself. Fine as a decorative block too |
| **Tags** | worth a `redplanet:machine_block` item tag so other mods' recipes can accept it |

**Rule: every machine's recipe includes one Machine Block.** Where a recipe already used 4 or more
iron ingots, the block *replaces* those ingots, so the iron cost barely moves. Where it used less,
the machine gets a little dearer.

### Gated recipes

Decision 2: tier 1 is felt, not just available. Circuit boards go into the machines that think.

| Recipe | Today | New |
|---|---|---|
| Oxygen Generator | 4 iron, 2 titanium, 2 glass | Machine Block, 2 titanium, 2 glass, **1 circuit board** |
| Charge Controller | 2 iron, 1 titanium, 2 cable | Machine Block, 1 titanium, 2 cable, **1 circuit board** |
| Battery | 4 iron, 2 titanium, 2 hull plating | Machine Block, 2 titanium, 2 hull plating, **4 battery cells** |
| CO₂ Scrubber | 3 iron, 1 titanium, 1 cable | Machine Block, 1 titanium, 1 cable |
| Resistor Bank | 2 iron, 2 cable | Machine Block, 2 cable |
| Fabricator | 6 iron, 2 titanium, 4 hull plating | Machine Block, 2 iron, 2 titanium, 4 hull plating |
| Recycler | 4 iron, 2 hull plating | Machine Block, 2 hull plating |
| Air Monitor | 1 iron, 1 glass, 1 cable | add **1 circuit board** (not a machine: no block) |
| Handheld Air Monitor | 2 iron, 1 glass, 1 cable | add **1 circuit board** (not a machine: no block) |

The Fabricator and Recycler come in the locker, so they cost the player nothing to start; these
recipes only matter for a replacement or a second one, and neither needs a circuit board, so nothing
can lock the player out. The Fabricator itself makes circuit boards, which is why it must never
need one.

**Battery cells:** the Battery Cell (today the repair item: 1 titanium + 1 iron makes 4) becomes an
ingredient of the Battery too, so the battery is built from the same part that mends it. 4 cells is
a placeholder: it costs about 1 titanium and 1 iron more than today, which is small. If the battery
is renamed to Capacitor Bank (issues.md), the cell's name needs deciding then.

**Not machines, so no block:** cables, ducts, vents, supply vents, lamps, glow sticks, the wrench
and the suit pieces.

**The Basic Solar Panel is left alone (decided 2026-12-01).** It is the first power after the RTG
(2 glass + 1 iron), and a Machine Block would slow the early game. The Advanced Solar Panel (M8)
takes a block.

Every future machine in content-ideas.md (ice melter, electrolyzer, drill rig, weather station and
so on) follows the same rule.

The Survival Manual's pages on iron, solar, batteries and the bio dome would need a line each, and
a new page for copper and silica.

## Safety net, so nothing is ever a dead end

Iron cannot run out because the recycler grinds rock into it. Silicon and copper need the same
promise, or a bad world (or a drained area) could stop all progress.

- **Silica:** a new recycler recipe grinds a lot of regolith or dune sand into silica (for example
  256 regolith → 1 silica). Slow and wasteful, but it always works.
- **Copper (decided, option c):** no fake source. Copper depends on finding ore, so the ore has to
  be common enough to rely on, and the supply locker holds a small starting stock: about **4 copper
  ingots**, enough for a few circuit boards while the player finds a vein.

## Things to change in code (done)

These were the notes for building it. All done:

- `Meteor.isNatural` lists the planet's own blocks that a crater may dig into. The two new ore
  blocks must be added or craters will refuse any site that has one under it.
- `RedPlanetBlocks`, `RedPlanetItems`, the creative tab, `en_us.json`, and the generated loot,
  tags (`mineable/pickaxe`, `needs_stone_tool`, `c:ores/copper`, `c:ores/silica`), block states
  and models, via `./gradlew runData`.
- Textures: `tools/gen_textures.py` (ore variants, wire, wafer, board, motor).
- Worldgen JSON: configured and placed features, and the biome's ore step list.
- The recycler recipe for silica, a JEI check, and Jade/WTHIT need nothing new.
- The Machine Block (block, item, loot, texture, tag) and the changed recipes in the table above.
  Machines already in play keep working; only the recipes change.
- `crash_locker.json`: add about 4 copper ingots.
- Survival Manual pages (the book has 30 now) and the README block tables.

## Open questions

1. Should wire also appear as a placeable block (a copper cable tier that carries more power than
   iron cable)? Cable has no throughput limit today, so this would first need a design for one.
   — **Built** ([MODLOG.md:2604](../MODLOG.md#L2604)): Copper Cable, 4000 FE/t against iron's new 400 FE/t limit.
2. Machine Block recipe time and look: 80 ticks and a bolted casing are my guesses.

Answered (see Decisions): names, gating, copper, first circuit board, battery cells in the battery,
and **the Basic Solar Panel stays as it is, with no Machine Block** (2026-12-01).
