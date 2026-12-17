# Ideas

These are just ideas I've had while playtesting. Do not implement them unless you ask me first, and only ask about an idea if you are working around stuff that the idea will interact with and you also think it's a good idea.

## Mine 

### Start

### Items


### Blocks

- make a "bottle filler" block. it has space for 6 o2 tanks and enough o2 storage to fill them right away. it should pull o2 from the room its facing, or directly from an o2 generator or storage tank if its connected via ducts. shift right click should swap out all the tanks in your inventory & suit for the same number of full o2 tanks. a redstone pulse should do the same thing, so a palm reader or a pressure plate would swap with someone standing in front of it. — **Implemented** ([MODLOG.md:4148](MODLOG.md#L4148))

### Environment/survivall

- new biome: Meteor fields. all the same stuff as the plains biome, but there are more meteors that spawn, plus they can spawn underground. meteor storms are more common there, and the amount of titanium ore is tripled — **Implemented** ([MODLOG.md:4187](MODLOG.md#L4187))

### Power

## Milestones

The build plan for the first rocket home (Joel, 2026-12-12). This is what the README and MODLOG call M5 and M6. Same rule as above: nothing here gets built without asking first. "Repo check" notes are Claude's, from reading the code on 2026-12-12.

The moons, the metals and the rocket tiers (R5, R6 and the section before them) are Claude's design from Joel's brief of 2026-12-12: go to the two moons first, because the rocket built on the Red Planet can't reach the Overworld; better metals make better alloys, which make stronger parts; uranium isn't on the Red Planet, only on a moon, and a fully working RTG needs it; and the final ship is an alloy of three metals, each found on only one of the three bodies.

### The plan at a glance

Red Planet 0.2.10 already covers the survival loop, so seven milestones are left before a first rocket home. The mod is NeoForge 21.1.267 on Minecraft 1.21.1, not Fabric, so this plan replaces the earlier Fabric one.

1. **R1 Close out 0.2.x:** test the quest book in a real client, test the CurseForge import, settle the uncommitted work.
2. **R2 Rocket fuel:** turn the existing electrolyzer and Sabatier chain into methane and liquid oxygen a rocket can carry.
3. **R3 Mainframe, parts and pad:** the Astrogation Mainframe first, then tier 1 rocket parts from the fabricator and a launch pad prefab.
4. **R4 Rocket and launch:** the rocket entity, a server-checked launch that needs a course plot, and the flight.
5. **R5 Phobos:** travel to another world, the first moon, nickel and uranium, a real RTG, tier 2 parts.
6. **R6 Deimos:** the second moon, tungsten, the three-metal alloy, the tier 3 ship.
7. **R7 Home and back:** the tier 3 ship flies to the Overworld and back. — **Implemented** ([MODLOG.md:4690](MODLOG.md#L4690))

### Where 0.2.10 stands

No rocket, launch pad or travel by rocket exists yet, which is the gap this plan fills. Everything else the earlier plan listed is in.

| Area | What 0.2.10 has |
| --- | --- |
| Platform | NeoForge 21.1.267, Minecraft 1.21.1, Java 21, `redplanet-0.2.10.jar` |
| Crash site | Its own quest chapter: arrival, patching the helmet, sealing the hull, waking the RTG |
| Air and habitats | Space suit with an O2 tank slot and bar; ducts, supply vents, airlocks, pneumatic doors, air monitor, storage tank |
| Power | RTG at 10 FE a tick, solar panels and tracker, capacitor bank, charge controller |
| Chemistry | Ice melting, fluid pipes, electrolyzer, hydrogen and methane tanks, Sabatier reaction, algae bioreactor |
| Materials | Fabricator, recycler, scrap recipes; titanium from ilmenite veins, rock piles and meteors |
| Buildings and vehicles | Prefab system with a Survey Hut; rover parts, charging pad, hangar and remote |
| Weather and farming | Storms, meteors, repair kits; bio dome soil |
| Progression | 8-chapter, 64-quest FTB Quests book; survival manual; an advancements tab |
| Mekanism | A chemical bridge in `compat/mekanism` |
| Modpack | CurseForge-format zip with FTB Quests and its three libraries, JEI and Jade |

### R1: Close out 0.2.x

Finish what 0.2.10 left open, so rocket work starts from a clean, tested base.

- **Quest book in a client:** a dev server loaded all 8 chapters and 64 quests without errors on 2026-12-08, but nobody has opened the book in a game client yet. — **Implemented** ([MODLOG.md:3971](MODLOG.md#L3971)): opened and checked in a dev client on 2026-12-14. The Crash Site chapter ran off the right edge at an 854×480 window; it now fits ([MODLOG.md:4008](MODLOG.md#L4008)).
- **CurseForge import:** build the modpack zip and import it through Create Custom Profile in the CurseForge app; that path is still untested. — **Done** (owner, 2026-12-14): imported through the CurseForge app and it works.
- **Uncommitted work:** the advancements (2026-12-08) and the display panel changes (2026-12-09) are waiting on a commit decision. Repo check: both are still uncommitted. — **Done** (2026-12-13): committed as 688c9ea (advancements), b148a56 (display panel) and dabcd09 (modpack).
- **Backup:** nothing is pushed; a private remote protects the work before a big feature. Repo check: no remote is set up. — Owner (2026-12-14): in progress; waiting until the mod, planet and moon names are settled.
- **Two-player baseline:** run the AMP server with two clients through the crash-site chapter, so later rocket bugs aren't mixed up with old ones. — **Done** (owner, 2026-12-14): two players played the crash-site chapter on the AMP server.

**Done when:** a fresh CurseForge profile from the zip opens the quest book, two players finish the crash-site chapter together on the AMP server, and the working tree is committed and pushed.

### R2: Rocket fuel

The chemistry chapter already makes the two things a methane rocket burns: the electrolyzer splits ice water into hydrogen and oxygen, and the Sabatier reactor turns hydrogen and carbon dioxide into methane. R2 adds the last step, storing enough of both for a launch, and a way to load it.

- **Propellant tank** (block, block entity): a bigger tank for methane or oxygen. Reuse the existing tank code and capabilities so pipes and the Mekanism bridge connect for free. — **Implemented** ([MODLOG.md:4263](MODLOG.md#L4263)): a methane and an oxygen propellant tank.
  - Repo check: oxygen and methane are gases in this mod, not fluids. The tank would use the gas system and ducts, not fluid pipes. The Mekanism bridge carries oxygen and hydrogen only, not methane.
  - Decided (owner, 2026-12-13): the fuel loader takes Mekanism oxygen through the bridge, so a Mekanism base can fill the oxygen side. Methane always comes from the Sabatier reactor.
- **Fuel loader** (block, block entity): sits at the pad's edge, pulls methane and oxygen from adjacent tanks in a fixed ratio, and fills the rocket. — **Implemented** ([MODLOG.md:4275](MODLOG.md#L4275))
- **Carbon dioxide source** (existing or new block): the Sabatier step needs it; check whether the CO2 filter or an atmosphere collector already supplies enough. — **Implemented** ([MODLOG.md:4290](MODLOG.md#L4290)): no new block needed.
  - Repo check: the Sabatier reactor already takes CO2 from the rooms it touches, and on Mars from the planet's air when its front faces open sky (0.01 a tick). No new block is needed unless that rate is too slow.
- **Fuel numbers** (`Tuning.java`): tank sizes, loader rate and one launch's cost, tuned so a first launch takes a few in-game days of production. — **Implemented** ([MODLOG.md:4257](MODLOG.md#L4257))

**Done when:** a solar or RTG-powered electrolyzer and Sabatier setup fills one methane and one oxygen propellant tank, and the loader moves both into a test block at the right ratio, on a dedicated server, across a restart.

### The Astrogation Mainframe (built before the rocket)

Joel's idea (2026-12-13), filled out by Claude. No rocket leaves without a course, and plotting one takes a huge amount of power. That is a gate against leaving too early: it rewards a good power setup and punishes a poor one. It works like Mekanism's Supercritical Phase Shifter, a big multiblock that eats power, but it only takes power.

The game leads players to build it before any rocket part or launch pad (see "Mainframe first" below). On the build side it belongs with R3: the pad, the parts and the launch check all assume it exists.

Decided name: **Astrogation Mainframe**.

**The multiblock:**

- A 6×6×6 hollow cube: 152 blocks of shell around an empty 4×4×4 inside. — **Implemented** ([MODLOG.md:4383](MODLOG.md#L4383))
- Edges and corners are always **mainframe casing**. Every other block is a face position: the 4×4 middle of each face, 16 per face and 96 in all. Each face position takes casing or any of the blocks below. — **Implemented** ([MODLOG.md:4383](MODLOG.md#L4383))
- **Mainframe glass:** lets the blinking racks inside be seen. The inside is just for show. — **Implemented** ([MODLOG.md:4380](MODLOG.md#L4380)): the glass; the racks inside aren't drawn.
- **Mainframe terminal:** exactly one. The screen and controls. — **Implemented** ([MODLOG.md:4380](MODLOG.md#L4380))
- **Power ports:** they take FE from cables on any side. A whole face of them is allowed. — **Implemented** ([MODLOG.md:4391](MODLOG.md#L4391))
- **Network ports:** they link this frame to another frame or to an antenna (see "Linked frames" below).
- **Chunk loaders:** they keep the mainframe's chunks running with nobody nearby (see "Chunk loader" below).
- Assembly works like the build-your-own rover: use the wrench on the terminal. It checks the cube and says what is missing and where. — **Implemented** ([MODLOG.md:4383](MODLOG.md#L4383))
- Ship it as a prefab blueprint as well, so players can build it with the ghost and a kit instead of placing 152 blocks by hand. — **Implemented** ([MODLOG.md:4421](MODLOG.md#L4421))

**Getting power in:**

- Each power port is an endpoint of whatever cable network touches it. Today cables that touch each other always join into one network, and a network carries only as much as its weakest cable: 400 FE a tick for iron (`CABLE_THROUGHPUT`) and 4,000 for copper. So a face of ports fed by cables laid side by side would still get only 4,000 FE a tick.
- **The wrench separates cables:** used on a face of an ordinary cable, it disconnects that face (and connects it again), as it already does for sealed cables (`SealedCableBlock`). Side-by-side runs stay separate networks, and each carries its full amount to its own port. — Not built yet: see `### Rockets` under Claude and ([MODLOG.md:4393](MODLOG.md#L4393)).
- A full face of 16 ports, each on its own copper run, takes 64,000 FE a tick: 100 million FE in 78 seconds. That's the reward for a big power setup.
- Repo check: solar panels are conduits with no throughput limit, so a solar field touching a power port is not capped by any cable. That is fine, but it is the one way around the cable limits.

**How a calculation runs:**

- Pick a route on the terminal: two worlds, from a list of all four. A course works both ways, so there are six routes: Red Planet–Phobos, Red Planet–Deimos, Red Planet–Overworld, Phobos–Deimos, Phobos–Overworld, Deimos–Overworld. The last three are optional: they let a rocket fly between them without stopping at the Red Planet. — **Implemented** ([MODLOG.md:4412](MODLOG.md#L4412)): a list of the six routes rather than two picks.
- It takes any power that reaches it, with no upper limit of its own, and never loses progress. Progress is kept for each route, so switching routes halfway doesn't throw anything away. Breaking the terminal keeps the progress in the block's item, like a filled tank. — **Implemented** ([MODLOG.md:4397](MODLOG.md#L4397))
- **Power limit:** a slider in the screen sets the most FE a tick it may take, from 0 (paused) up to unlimited, so it doesn't drain the base's air supply. — **Implemented** ([MODLOG.md:4397](MODLOG.md#L4397))
- **Redstone pause:** a redstone signal pauses it. A display panel line can already give a redstone signal when a reading drops below a number, so watching the batteries can stop the mainframe before the oxygen generators go short. — **Implemented** ([MODLOG.md:4397](MODLOG.md#L4397))
- The screen shows the route, its progress, the power coming in, and the time left at that rate. It is also a display panel reading (progress and time left), like the other machines. — **Implemented** ([MODLOG.md:4408](MODLOG.md#L4408))
- When a route finishes, the terminal prints a **course plot** into a blank data chip in its output slot. A blank chip is a circuit board and a silicon wafer. The mainframe doesn't remember finished routes. — **Implemented** ([MODLOG.md:4397](MODLOG.md#L4397))

**Route costs** — **Decided** (owner, 2026-12-13): scaled by route, with these values, and set in a config file so pack makers can change them.

| Route | Cost | With 50 solar panels | With 5 full RTGs | With a face of 16 copper-fed ports |
| --- | --- | --- | --- | --- |
| Red Planet–Phobos | 10 million FE | 22 minutes | — (none yet) | 8 seconds |
| Red Planet–Deimos | 25 million FE | 55 minutes | 21 minutes | 20 seconds |
| Phobos–Deimos | 15 million FE | 33 minutes | 13 minutes | 12 seconds |
| Any world–Overworld | 100 million FE | 3.7 hours | 83 minutes | 78 seconds |

- Repo check: the mod has only a client config today (`RedPlanetClientConfig`). Route costs need a server config (NeoForge `ModConfigSpec`, type SERVER). It is saved per world under `serverconfig/`, and a pack ships its own values in `defaultconfigs/`. The copier's share, the chunk loader's upkeep and its limit belong in the same file. — Done ([MODLOG.md:4412](MODLOG.md#L4412)): the server config exists, but NeoForge 21.1 keeps it in `config/`, not per world.

**What 100 million FE looks like:**

A Minecraft day is 24,000 ticks (20 minutes). Machines only run while their chunks are loaded, which usually means while a player is nearby, unless a chunk loader keeps them running. Solar figures are averages over a whole day, night included, with no dust.

| Power supply | Average FE a tick | Real time | In-game days |
| --- | --- | --- | --- |
| The salvaged RTG alone (12) | 12 | 116 hours | 347 |
| 10 multi-junction solar panels | about 76 | 18 hours | 55 |
| 50 multi-junction solar panels | about 380 | 3.7 hours | 11 |
| 1 full RTG (200, R5) | 200 | 6.9 hours | 21 |
| 5 full RTGs | 1,000 | 83 minutes | 4.2 |
| 20 full RTGs, one copper cable's limit | 4,000 | 21 minutes | 1 |

The first course (Red Planet–Phobos) comes before any full RTG, because uranium is on Phobos. That is why it is the cheapest.

**The course plot:**

- An item that names its route. It goes in the rocket's flight computer slots, or in the launch pad's course slot. A pad's plot works for any rocket that launches from that pad. A rocket's plot travels with it, for the flight back. — **Implemented** ([MODLOG.md:4415](MODLOG.md#L4415)): the item; the rocket and pad slots are R4. — The pad slot: **Implemented** ([MODLOG.md:4737](MODLOG.md#L4737))
- It is never used up. Losing it means plotting the route again, or copying a plot you still have. — **Implemented** ([MODLOG.md:4415](MODLOG.md#L4415))
- The rocket's flight computer lists only the routes it has a plot for that its tier can fly. — **Implemented** ([MODLOG.md:4747](MODLOG.md#L4747))

**Route copier** (Joel's idea, 2026-12-13): a single-block machine. Put in a course plot and a blank chip, and it makes a second plot of the same route for 1/100 of that route's power: 100,000 FE for Red Planet–Phobos, 1 million for the Overworld. That's enough for a second rocket or a spare chip for a pad. It takes power at up to 2,000 FE a tick, like an ordinary machine, so an Overworld copy takes about 25 seconds at that rate, or 4 minutes on one full RTG. The 1/100 share is in the config.

**Chunk loader** (Joel's idea, 2026-12-13): a block that keeps the chunk it stands in loaded and running, whether or not anyone is near.

- It can fill any face position of the mainframe (not edges or corners), and it works on its own anywhere else too: by a solar field, a drill rig, a moon outpost.
- It loads only its own chunk. A 6×6×6 mainframe can straddle up to 4 chunks, and its power supply may be in others, so a big setup needs a loader in each.
- A small upkeep, about 20 FE a tick, so a forgotten loader shows up on the power bill. With no power it stops loading.
- The config sets whether loaders work at all and how many one player or team may run, since loaded chunks cost the server.
- Recipe: titanium, a circuit board and a silicon wafer.
- Repo check: nothing in the mod keeps chunks loaded today. NeoForge 1.21.1 does it through a ticket controller registered in `RegisterTicketControllersEvent`, forcing the chunk with `ticking` on so block entities run. This is from memory and not checked against the docs.

**Linked frames** (Joel's idea, 2026-12-13):

- **Network port:** a face block of a mainframe or thinframe. Link it to another frame's network port, or to an antenna, with the config wrench, as display panels and airlock controllers are linked today. Repo check: those links already store the world along with the position (`DisplayLinks.Pick`, `AirlockLinks.Pick`), so a link can reach another world.
- **Two mainframes linked** share their progress: every route has one pool, and both add their power to it. Two bases' power setups can work on one course.
- **Antenna:** the dish on a mast of hull frames that the signal beacon already uses (`AntennaDishBlock`). A network port linked to an antenna can talk to any other antenna linked to a frame, on any world.
- **Thinframe:** a small 3×3×3 frame for a moon outpost or the Overworld. Thinframe casing, a thinframe terminal and a network port linked to an antenna. It does no calculating of its own. Its terminal shows the linked mainframe's routes and progress, starts or switches a calculation, and prints a finished plot into its own blank chip. That means a lost chip on Phobos doesn't mean flying home, and a Phobos–Deimos course can be started from Phobos.
- **Thinframe power ports** (owner, 2026-12-13): a thinframe takes power ports too. The power they take goes over the link into the mainframe's shared pool for the route being calculated, so a moon base's RTGs can help plot the way home. A 3×3×3 frame has only 6 face positions (the middle of each face): one terminal, one network port, and up to 4 power ports. The thinframe has its own FE/t limit slider, like the mainframe's.
- It only works while the mainframe and its antenna are loaded: a player there, or chunk loaders. The thinframe screen says "No link" otherwise, and its power ports take nothing while there's no link, so no power is lost.

**Mainframe first** (Joel, 2026-12-13): the advancements, quests and manual lead players to build the mainframe before any rocket part or launch pad.

- **Advancements:** "Mainframe Online" (assembled) → "Plotted" (first course plot) → the launch pad and every rocket part advancement → "Liftoff". In the advancement tab the rocket branch hangs off "Plotted", so it stays hidden until there is a plot. — **Implemented** ([MODLOG.md:4431](MODLOG.md#L4431))
- **Quests:** the "Liftoff" chapter opens with the mainframe: casing, terminal, ports, assembly, first plot. The launch pad and rocket part quests depend on the first-plot quest, so they stay locked until it is done.
- **Survival manual:** a page on the mainframe comes before the rocket pages, and says plainly: plot your course first, it takes the longest. — **Implemented** ([MODLOG.md:4431](MODLOG.md#L4431))
- **Tooltips:** the launch pad kit, every rocket part and the flight computer say that a rocket needs a course plot from an Astrogation Mainframe to launch. — **Implemented** ([MODLOG.md:4415](MODLOG.md#L4415)): the parts, rocket and pad block; the kits have no tooltip of their own.
- **Recipes:** nothing is locked by recipe. A player who builds a rocket first only finds that it won't launch, and the launch refusal says why. — **Implemented** ([MODLOG.md:4431](MODLOG.md#L4431))

### R3: Rocket parts and launch pad

The Astrogation Mainframe above is built first in R3. Then build the rocket the way rovers are built: parts from the fabricator, assembled into one placeable item, with the pad as a prefab so players get the same ghost-and-build flow they already know.

- **Nose cone, fuel tank section, engine, fins** (items, fabricator recipes): titanium-heavy, so ilmenite mining matters late game. The engine is the gate item. — **Implemented** ([MODLOG.md:4415](MODLOG.md#L4415))
- **Flight computer** (item): uses the existing circuit parts; later it can hold the destination list. — **Implemented** ([MODLOG.md:4415](MODLOG.md#L4415))
- **Assembled rocket** (item): combines the parts. Placing it on a finished pad spawns the rocket entity. — **Implemented** ([MODLOG.md:4418](MODLOG.md#L4418)): checks the pad; spawning the entity is R4.
- **Launch pad** (prefab): 3 by 3 pad blocks plus the fuel loader slot; uses the prefab ghost, bedrock check and wrench turn. — **Implemented** ([MODLOG.md:4421](MODLOG.md#L4421))
- **Pad blocks** (block): blast-proof and flat. The pad only counts as finished when every block is in place. — **Implemented** ([MODLOG.md:4418](MODLOG.md#L4418))

These are the tier 1 parts, made of aluminium alloy and titanium. A tier 1 rocket reaches Phobos and no further (see the rocket tiers below).

**Done when:** a player builds and assembles the Astrogation Mainframe, plots Red Planet–Phobos on real power, fabricates every part in survival from Mars resources, builds the pad prefab, and places the assembled rocket only on a finished pad.

### R4: Rocket entity, launch and flight

The server owns the whole flight. The client sends one request to launch and otherwise only draws what the entity's synced data tells it.

- **Rocket** (entity, model, renderer): one seat; fuel, state (idle, countdown, climbing, landing) and countdown in `SynchedEntityData`. — **Implemented** ([MODLOG.md:4474](MODLOG.md#L4474))
- **Spawn data** (`IEntityWithComplexSpawn`): values the client needs once, such as the rocket's tier and the pad it stands on. — **Implemented** ([MODLOG.md:4474](MODLOG.md#L4474))
- **Launch request** (payload, client to server): registered with `playToServer`. The handler checks that the sender is the seated pilot, the rocket is fueled and on a finished pad, and a course plot for the chosen route is in the rocket or the pad (see the Astrogation Mainframe above). A refused launch says why. — **Implemented** ([MODLOG.md:4489](MODLOG.md#L4489)): the plot goes in the rocket; the pad has no course slot. — The pad slot: **Implemented** ([MODLOG.md:4737](MODLOG.md#L4737))
- **Countdown and climb** (server logic): 10 seconds of countdown, then a server-driven climb with particles and sound. Cancel if the pilot dismounts. — **Implemented** ([MODLOG.md:4503](MODLOG.md#L4503)): the climb reaches orbit and comes back down to the pad until R5 adds travel.
- **Suit check** (server logic): reuse the oxygen system, so a pilot without a sealed suit gets a warning before launch. — **Implemented** ([MODLOG.md:4500](MODLOG.md#L4500))
- **Saving** (entity data): a rocket saved mid-flight comes back landed and safe, with its rider dismounted nearby. — **Implemented** ([MODLOG.md:4510](MODLOG.md#L4510))

**Done when:** a seated, suited player launches a fueled rocket, a second player watches the countdown and climb, a launch request from an unseated or unfueled state, or without a course plot, is refused, and a restart mid-flight leaves rocket and player safe.

### The road home: metals and rocket tiers

Each rocket tier is built from a stronger alloy and reaches one world further. Each new alloy adds a metal from the world the last tier reached, so no step can be skipped.

| Tier | Alloy | Made from | Reaches |
| --- | --- | --- | --- |
| 1 | Aluminium alloy (exists) | aluminium + titanium, both from the Red Planet | Phobos |
| 2 | Nitinol | titanium + nickel (Phobos) | Deimos |
| 3 | Triad alloy | titanium + nickel + tungsten (Deimos) | the Overworld |

The final ship's three metals, and uranium, are each found on one world only. The mod already uses real mineral names (ilmenite, chalcopyrite, hematite, bauxite), so the new ores do too.

| Material | Found only on | Ore | Used for |
| --- | --- | --- | --- |
| Titanium | the Red Planet | ilmenite (exists) | every alloy and most machines |
| Nickel | Phobos | pentlandite | nitinol, triad alloy |
| Uranium | Phobos | uraninite | the real RTG, the tier 3 nuclear methane engine |
| Tungsten | Deimos | wolframite | triad alloy, the heat shield, the engine nozzle |

Every new ore has at least two uses, as content-ideas.md asks. Uranium makes power, not hulls, so it stays out of the alloys.

**Keeping the worlds apart:**

- Ilmenite never generates on the moons, pentlandite and wolframite never on the Red Planet, and neither moon has the other's metal. Meteors carry the ores of the world they land on.
- Recipes ask for Red Planet's own ingots, not shared tags like `c:ingots/nickel`, so another mod's Overworld nickel or tungsten can't stand in for a trip to a moon.
- Two entries in content-ideas.md clashed with this. O8 put uranium (pitchblende) deep under the Red Planet, and O9's meteoric iron gave nickel there. — **Decided** (owner, 2026-12-13): no uranium and no nickel on the Red Planet. Both entries in content-ideas.md are marked.

**Rocket tiers:**

- A rocket's tier is the tier of its weakest part, so mixing parts doesn't stretch its range. The flight computer lists only the worlds its tier reaches, and the server checks the tier again when the launch request arrives.
- Tiers 1 and 2 burn methane and oxygen (R2). Their tank holds one Red Planet launch plus one moon launch, so a rocket fuelled at home can get back. A launch from a moon costs a fraction of one from the planet, and landing on the Red Planet costs nothing: parachutes in the thin air.
- Rockets can also refuel on a moon, so an outpost can top up a tank or send a rocket on further. Both moons have water (hydrated clay on Phobos, permafrost on Deimos) for oxygen and hydrogen, and **dry ice** for the CO2 that methane needs (see R5).
- Tier 3 has a **nuclear methane engine**: a uranium core heats methane and throws it out of a tungsten nozzle. It needs no oxygen, so the tier 3 ship loads methane alone, but much more of it. Methane is made the same way everywhere: the Sabatier reactor, fed hydrogen from the electrolyzer.

### R5: Phobos

The first trip off the planet: getting a rocket and its rider to another world, then the first moon. Phobos and Deimos are the names the Red Planet's sky already uses (`client/Moons.java`).

Travel (moved here from Home and back, since this is the first flight to another world):

- **Destination** (server logic): the flight computer's list of worlds, filled by the rocket's tier. — **Implemented** ([MODLOG.md:4552](MODLOG.md#L4552)): the plot's route is the destination, and the tier is checked at launch, as R3 and R4 built it.
- **Dimension change** (server logic): move rocket and rider together with vanilla's `DimensionTransition`. If the rider doesn't follow, dismount, move both, then remount. — **Implemented** ([MODLOG.md:4552](MODLOG.md#L4552)): vanilla carries the rider; no manual remount was needed.
- **Landing spot** (server logic): on a moon, the first landing picks a flat spot near the world's centre, and later landings go to the last landing site or a landing beacon. On the Red Planet: the crash site or a landing beacon. — **Implemented** ([MODLOG.md:4560](MODLOG.md#L4560)): the last pad first; no landing beacons yet. — Beacons: **Implemented** ([MODLOG.md:4742](MODLOG.md#L4742))
- **Landing** (server logic): arrive high, descend slowly, settle on the ground. The rocket stays as an entity for the return. — **Implemented** ([MODLOG.md:4552](MODLOG.md#L4552)): on a moon it burns down rather than gliding.

The moon:

- **World** (`redplanet:phobos`, data like `the_red_planet`): no air, and much lower gravity than the Red Planet. Dark grey regolith cut by long, parallel grooves, and one huge crater, matching its sky texture. The Red Planet fills a big part of its sky. — **Implemented** ([MODLOG.md:4571](MODLOG.md#L4571)): as `redplanet:vanguard`, gravity 0.2.
- **Power:** no weather, so no dust storms, but Phobos passes through the planet's shadow several times a day. Each short eclipse cuts solar power, so steady power there means an RTG. This is the job that makes the real RTG matter. — **Implemented** ([MODLOG.md:4582](MODLOG.md#L4582)): one eclipse a day, not several.
- **Water:** no ice. **Hydrated clay**, a new Phobos block, gives a little water in the ice melter. Otherwise water comes from home in tanks. — **Implemented** ([MODLOG.md:4585](MODLOG.md#L4585))
- **CO2:** there is no air to draw it from, so the Sabatier reactor's sky intake does nothing here. **Dry ice**, a new block found on the floors of always-shadowed craters on both moons, turns into CO2 in the room it is placed in. The Sabatier reactor already takes CO2 from the rooms it touches, so a room with dry ice in it feeds the reactor with no new machine. — **Implemented** ([MODLOG.md:4588](MODLOG.md#L4588)): dry ice generates on Vanguard only until R6 adds the other moon.
- **Refuelling:** with an electrolyzer, a Sabatier reactor, dry ice and water, an outpost can make methane and oxygen. On Phobos it is slow, because hydrated clay gives little water. — **Implemented** ([MODLOG.md:4588](MODLOG.md#L4588)): the pieces are all there; not played through.
- **Ores:** pentlandite (nickel), uraninite (uranium) and hematite (iron), so ordinary building works. No titanium, copper or silica, so an outpost depends on supplies from home. — **Implemented** ([MODLOG.md:4585](MODLOG.md#L4585))

New items and blocks:

- **Nickel ingot:** pentlandite → raw nickel → smelted. — **Implemented** ([MODLOG.md:4594](MODLOG.md#L4594))
- **Uranium pellet:** uraninite → raw uranium → pellet in the fabricator. — **Implemented** ([MODLOG.md:4594](MODLOG.md#L4594))
- **RTG casing** (item): titanium and nickel plating, in the fabricator. — **Implemented** ([MODLOG.md:4594](MODLOG.md#L4594))
- **RTG**, craftable at last: a machine block, an RTG casing, thermocouples (copper wire and silicon wafers) and a uranium pellet. It makes 200 FE a tick, forever, against the salvaged RTG's 12. — **Implemented** ([MODLOG.md:4590](MODLOG.md#L4590))
- **Refurbished RTG:** a salvaged RTG, a uranium pellet and an RTG casing, in the fabricator, make a full RTG. That is cheaper than building one, because the salvaged RTG already has its machine block and thermocouples. The casing could be left out to make it cheaper still. — **Implemented** ([MODLOG.md:4590](MODLOG.md#L4590)): the casing is in.
- Repo check: at 200 FE a tick, `RTG_PUSH_PER_TICK` (100) has to rise to at least 200, or the RTG fills up and wastes the rest. A basic cable network carries 400 FE a tick (`CABLE_THROUGHPUT`), so two RTGs fill one; a copper cable carries 4,000. One RTG runs about 20 oxygen generators or 13 fabricators, so it is a big jump in power, which is the reward for reaching Phobos. — **Implemented** ([MODLOG.md:4590](MODLOG.md#L4590)): raised to 400.
- **Nitinol ingot:** titanium + nickel, in the fabricator, as aluminium alloy is made today. — **Implemented** ([MODLOG.md:4594](MODLOG.md#L4594))
- **Tier 2 rocket parts:** the R3 set (nose cone, fuel tank section, engine, fins) in nitinol, and a flight computer that lists Deimos. — **Implemented** ([MODLOG.md:4597](MODLOG.md#L4597))
- **Quest chapter** "Phobos" in `tools/gen_quests.py`, and an advancement, "Fear" (what Phobos means), for the first landing. — **Implemented** ([MODLOG.md:4600](MODLOG.md#L4600)): named "Moonfall", and the chapter "Vanguard".
- Repo check: several places hard-code the Red Planet and need a decision for each moon. `isAirless` and `hasLowGravity` in `RedPlanetDimensions` (their comment already expects a moon), the sky (`StarField`, `Moons`, `LevelRendererMixin`), water boiling away (`Evaporation`), fluid pipes (`FluidNetworks`), the Sabatier sky intake, and `StartingWorld.onRespawn`, which sends a player who dies on a moon back to the Red Planet. A bunk on a moon could be a respawn point. — **Implemented** ([MODLOG.md:4571](MODLOG.md#L4571))

**Done when:** a tier 1 rocket flies to Phobos and back on one tank, a player builds a sealed outpost there powered by a crafted RTG, and they make nitinol and a full set of tier 2 parts from Phobos nickel.

### R6: Deimos

The second moon, and the last metal.

- **World** (`redplanet:deimos`): smaller and paler than Phobos, with gravity lower still, so a hard jump carries you a long way (capped, so nobody floats off). Smooth, because a thick layer of loose dust fills its craters. The dust slows walking and leaks air, like loose regolith. — **Implemented** ([MODLOG.md:4635](MODLOG.md#L4635)): as `redplanet:sentinel`, gravity 0.1.
- **Power:** Deimos is far out and rarely eclipsed, so solar works well. This is the opposite of Phobos. — **Implemented** ([MODLOG.md:4641](MODLOG.md#L4641)): never eclipsed, not just rarely.
- **Water:** pockets of permafrost under the dust. — **Implemented** ([MODLOG.md:4643](MODLOG.md#L4643))
- **Ores:** wolframite (tungsten), deep under the dust, so the drill rig earns its place. No nickel, uranium or titanium. — **Implemented** ([MODLOG.md:4643](MODLOG.md#L4643))

New items and blocks:

- **Tungsten ingot:** wolframite → raw tungsten. A furnace can't melt it, so it is made in the fabricator on power. — **Implemented** ([MODLOG.md:4647](MODLOG.md#L4647))
- **Triad alloy ingot:** titanium + nickel + tungsten, in the fabricator. The final ship's metal. — **Implemented** ([MODLOG.md:4647](MODLOG.md#L4647)): on the precision assembler, as nitinol is.
- **Heat shield** (item): tungsten tiles. They let the ship enter the Overworld's thick air, which the Red Planet and the moons don't have. — **Implemented** ([MODLOG.md:4647](MODLOG.md#L4647)): the item; the re-entry it is for comes with R7.
- **Nuclear methane engine** (item): a uranium core, a tungsten nozzle and a triad alloy casing. The core heats methane, with no oxygen burned. The tier 3 gate item. — **Implemented** ([MODLOG.md:4647](MODLOG.md#L4647))
- **Tier 3 ship parts:** nose cone, fuel tank section and fins in triad alloy, plus the heat shield, the nuclear methane engine and a flight computer that lists the Overworld. — **Implemented** ([MODLOG.md:4650](MODLOG.md#L4650))
- **Heavy launch pad** (prefab): 5 by 5 pad blocks with a fuel loader slot. The tier 3 ship only stands on this pad. Tier 1 and 2 rockets fit on it as well. — **Implemented** ([MODLOG.md:4655](MODLOG.md#L4655))
- **Fuel loader:** for a tier 3 ship it loads methane only, with no oxygen. — **Implemented** ([MODLOG.md:4658](MODLOG.md#L4658))
- **Quest chapter** "Deimos", and an advancement, "Dread" (what Deimos means), for the first landing. — **Implemented** ([MODLOG.md:4660](MODLOG.md#L4660)): named "Sentinel" and "On Watch".

**Done when:** a tier 2 rocket reaches Deimos and returns, a player mines tungsten from under the dust, builds a complete tier 3 ship from triad alloy, and can place it only on a finished heavy launch pad.

### R7: Home and back

Mars is its own dimension (`redplanet:the_red_planet`), so "home" is the vanilla Overworld and no new Earth dimension is needed. The travel itself was built in R5. This step adds the Overworld as a destination.

- **Destination:** only a tier 3 flight computer lists the Overworld. — **Implemented** ([MODLOG.md:4694](MODLOG.md#L4694)): every mainframe lists it, and only a tier 3 ship is let off the pad for it.
- **Landing spot:** world spawn, or the player's last Overworld position. — **Implemented** ([MODLOG.md:4696](MODLOG.md#L4696))
- **Re-entry:** the heat shield glows and smokes on the way down through the Overworld's air. It is part of every tier 3 ship, so it is not a way to fail. — **Implemented** ([MODLOG.md:4701](MODLOG.md#L4701))
- **Return fuel:** methane from a Sabatier reactor, with hydrogen from an electrolyzer and Overworld water. The tier 3 tank holds one Overworld launch, so the trip back starts with a full refuel at home. A heavy launch pad has to be built in the Overworld too. — **Implemented** ([MODLOG.md:4694](MODLOG.md#L4694))
- **Quest chapters:** "Liftoff" covers R2 to R4: the mainframe and first plot, then fuel, parts, pad and first launch. "Home" covers triad alloy, the ship, the first landing at home, and the return. — **Implemented** ([MODLOG.md:4711](MODLOG.md#L4711)): "Home" starts after the ship; the triad alloy and the ship are in "Sentinel".
- **Advancements** (data): "Mainframe Online" and "Plotted" (R3), "Liftoff" (R4), "Fear" (R5), "Dread" (R6), "Home" and "Round trip", added to the existing tab. — **Implemented** ([MODLOG.md:4710](MODLOG.md#L4710))
- Repo check: `StartingWorld.onRespawn` sends a player who has arrived on Mars back there if they respawn anywhere else. Dying on Earth would do that, so R7 has to decide whether it should. — **Implemented** ([MODLOG.md:4706](MODLOG.md#L4706))
- **Sabatier in the Overworld:** the reactor's sky intake works in the Overworld too, so methane for the trip back is as easy to make as on the Red Planet. Repo check: today `SabatierReactorBlockEntity.breathesOutside` allows the Red Planet only. — **Implemented** ([MODLOG.md:4709](MODLOG.md#L4709))

**Done when:** a player flies Mars to Earth, refuels, and flies back, a second player sees each launch and landing, and the new quest chapters track every step.

### Multiplayer checks to run early

Run each on the AMP server with two clients, starting at the milestone named. Single-player hides most of these bugs because client and server share one process.

- [ ] **R1, baseline:** two players share a habitat, one breaks a wall, and both lose air at the same moment; HUD oxygen matches after relog and death.
- [ ] **R1, quest sync:** quest progress from FTB Teams shows the same for both players, solo and in a team.
- [ ] **R2, shared machines:** two players open the same fuel loader or tank at once without duplicating fluid or items.
- [ ] **R2, unloaded chunks:** a fuel setup keeps its stored amounts after both players leave the area and come back.
- [ ] **R4, launch validation:** a launch request from a player who isn't seated, or from an unfueled rocket or unfinished pad, is refused by the server.
- [ ] **R3, mainframe:** two players at the terminal at once see the same progress, a power limit set by one shows for the other, and progress survives a restart and the chunk unloading.
- [ ] **R3, chunk loader:** with both players far away, a loaded mainframe keeps calculating and its power supply keeps running; breaking the loader, or its power running out, lets the chunk unload.
- [ ] **R3, linked frames:** two linked mainframes add to one pool with no double counting, and a thinframe on a moon shows "No link" while the mainframe is unloaded and the right progress once it is loaded. A thinframe's power ports add to the pool only while linked, and take no power while unlinked.
- [ ] **R3, copier:** two players can't get two plots out of one copy, and a copy is refused without a blank chip.
- [ ] **R4, course plot:** a launch without a plot for the route is refused by the server, whether the plot is missing from the rocket or the pad.
- [ ] **R4, viewers:** a second player near the pad sees the countdown, climb and particles, and a player who arrives mid-countdown sees the right state.
- [ ] **R5, dimension travel:** the rider arrives with the rocket, both players can travel separately, and oxygen state is right on each side.
- [ ] **R5, join during flight:** a player who logs in while someone else is mid-flight sees nothing broken, and a disconnect mid-flight lands the pilot safely.
- [ ] **R5, empty moon:** an outpost on a moon with nobody there keeps its air, water and power, and comes back as it was when a player returns.
- [ ] **R5, split crew:** one player on Phobos and one on the Red Planet each see their own world's sky, gravity and air, and storms on the planet don't reach the moon.
- [ ] **R6, tier check:** a launch request for a world beyond the rocket's tier is refused by the server, even if a modified client lists it.
- [ ] **R7, re-entry:** a second player in the Overworld watches the ship come down, and a player standing on the landing spot isn't crushed.
- [ ] **Every milestone, server-side truth:** fuel, seals, oxygen and launches are decided only on the server; no payload carries a value the server trusts.

### Open questions

1. Is Mars its own dimension, or did it replace the Overworld's terrain? — **Answered** (repo check, 2026-12-12): its own dimension.
2. Is a rocket already started anywhere, in `ideas.md` or a branch? — **Answered** (repo check, 2026-12-12): no. There is only the `master` branch and no rocket code. The README and MODLOG list M5 as not started, and `content-ideas.md` names materials meant for it (perchlorate oxidizer, aluminium hull, alloy parts, methane canister).
3. Should rocket fuel be methane and oxygen? It reuses the Sabatier chain and matches real Mars plans; a simpler single fuel would cut R2 down. In the tier design, only tiers 1 and 2 burn it. — **Decided** (owner, 2026-12-13): methane and oxygen for tiers 1 and 2, made by the Sabatier reactor and electrolyzer chain.
4. Should Mekanism's chemicals be able to fuel the rocket through the existing bridge? It's optional either way, since the base chain works without it. Repo check: the bridge could supply oxygen but not methane, which Mekanism doesn't have. It does carry hydrogen, which could feed the Sabatier reactors. — **Decided** (owner, 2026-12-13): yes for oxygen. The fuel loader accepts Mekanism oxygen through the bridge; methane comes only from the Sabatier reactor. R2 now says this.
5. **The salvaged RTG:** should a uranium pellet bring it up to full output, or should only a newly crafted RTG run at full? And is 48 FE a tick (4 times today's) the right full output? — **Decided** (owner, 2026-12-12): a salvaged RTG, a fuel pellet and maybe an RTG casing craft into a full RTG, cheaper than building one from scratch. Full output is about 200 FE a tick. The design under R5 now says this.
6. **Radiation:** content-ideas.md mentions a radiation idea of yours next to uranium. Should uraninite, pellets or RTGs give off radiation that the suit or shielding has to block? — **Decided** (owner, 2026-12-12): hold off on radiation for now.
7. **Fuel for the round trip:** should a tier 1 or 2 rocket carry enough fuel to get back (the design above), or should players have to refuel on the moon? Refuelling there would need methane production on a moon, which has no air for the Sabatier reactor's intake. — **Decided** (owner, 2026-12-12): both. Rockets carry enough fuel to get back, and can also refuel on the moons. Dry ice on the moons supplies the CO2 (see R5).
8. **Tier 3 engine:** a nuclear engine on hydrogen (the design above), or a bigger methane rocket? The nuclear engine gives uranium and hydrogen a second use and makes refuelling in the Overworld simple; the methane rocket is less new work. — **Decided** (owner, 2026-12-12): a nuclear methane engine, where the uranium core heats methane. The design under R6 now says this.
9. **content-ideas.md:** move O8 (uranium) to Phobos, and make O9 (meteoric iron) give iron only, to keep the worlds apart? O8 is a brainstormed, unbuilt **Pitchblende Ore** that gives uranium, deep under the Red Planet. O9 is a brainstormed, unbuilt **Meteoric Iron** found inside Red Planet meteors, giving iron and nickel. Each would put one of the moons' materials on the Red Planet. — **Decided** (owner, 2026-12-13): no uranium and no nickel on the Red Planet.
10. **Launch pad size:** does the tier 3 ship need a bigger pad (5 by 5) than tiers 1 and 2? — **Decided** (owner, 2026-12-12): yes. The heavy launch pad is under R6.
11. **Sabatier in the Overworld:** should the reactor's sky intake work in the Overworld, so methane for the trip back is as easy to make as on the Red Planet? The alternatives are dry ice brought from a moon, or a room's CO2. — **Decided** (owner, 2026-12-13): yes, it draws CO2 from the Overworld's sky. R7 now says this.
12. **Mainframe name:** Astrogation Mainframe, Trajectory Computer, Navigation Mainframe, Course Plotter, or another? — **Decided** (owner, 2026-12-13): Astrogation Mainframe.
13. **Route costs:** 100 million FE for every route, or the scaled costs under the course computer (10 million for the first course, 100 million for the Overworld)? — **Decided** (owner, 2026-12-13): the scaled costs, as suggested, in a config file for pack makers.
14. **Copying a plot:** should a crew be able to copy a plot they hold for a second rocket, cheaply? Or does every copy cost a full calculation? — **Decided** (owner, 2026-12-13): a route copier machine, at 1/100 of the route's power.
15. **Keeping chunks loaded:** should the mainframe keep its own chunks loaded while it computes? It would not keep the power supply's chunks loaded, so it only helps if the power is close by. — **Decided** (owner, 2026-12-13): a chunk loader block, which can fill any face position of the mainframe and works anywhere else too.
16. **Thinframe power:** should a thinframe take power ports too, and send that power over the link into the shared calculation? A moon base's RTGs could then help, but power would cross worlds through an antenna. — **Decided** (owner, 2026-12-13): yes. "Thinframe power ports" under the mainframe now says this.
17. **Chunk loader upkeep and limit:** is about 20 FE a tick right, and how many loaders should one player or team get by default? — **Decided** (owner, 2026-12-13): the chunk loader as designed, with about 20 FE a tick upkeep and a config limit. The default number gets picked when it's built.
18. **Route copier speed:** is up to 2,000 FE a tick right? A faster copier makes a lost chip matter less. — **Decided** (owner, 2026-12-13): yes, 2,000 FE a tick.

### NeoForge 1.21.1 notes and sources

The APIs the rocket work leans on. Many doc pages now default to later versions, so open the 1.21.1 pages.

| Topic | What to use in 1.21.1 | Source |
| --- | --- | --- |
| Payloads | Register in `RegisterPayloadHandlersEvent` with `event.registrar("1")`; `playToServer` for the launch request; handlers run on the main thread by default; client sends with `PacketDistributor.sendToServer`, and payloads to the server must stay under 32 KiB | [Registering Payloads 1.21.1](https://docs.neoforged.net/docs/1.21.1/networking/payload) |
| Entity sync | `SynchedEntityData` with `EntityDataAccessor` for fuel and state; `IEntityWithComplexSpawn` for data sent once at spawn | [Entities networking 1.21.1](https://docs.neoforged.net/docs/1.21.1/networking/entities) |
| Player data | Data attachments registered through `NeoForgeRegistries.ATTACHMENT_TYPES`; in 1.21.1 there is no automatic sync, so send a payload yourself | [Data Attachments 1.21.1](https://docs.neoforged.net/docs/1.21.1/datastorage/attachments) |
| Mekanism | 1.21.1 releases target NeoForge, so the existing bridge stays usable | [Mekanism on Modrinth](https://modrinth.com/mod/mekanism/version/5KzzycBT) |

`DimensionTransition` is the right name in 1.21.1: `StartingWorld` and `RedPlanetCommands` already use it to move players. Whether it carries a vehicle's riders across dimensions is not checked, so test that early in R5. — **Done** ([MODLOG.md:4552](MODLOG.md#L4552)): it does carry them.

The moons can be data packs like the Red Planet: a `dimension`, `dimension_type`, `worldgen/noise_settings` and `worldgen/biome` file each, under `data/redplanet/`.

## Claude

Unbuilt ideas and open questions from Claude's designs, one section per topic. What was built, and why, is in MODLOG.md. Same rule as above: nothing here gets built without asking first.

### Electronics


### Tier 2 machines

- Coolants other than water.
- A heat model, where a machine without coolant runs slower instead of stopping.

### Suit upgrades

- Upgrade balance hasn't been played: the 4,000 FE fitting cost, the rebreather's 25%, servo +20% speed, plating +2 armor.

### Water and air machines

- The electrolyzer makes air with no CO₂. Should it be slower than the oxygen generator so the generator still has a reason to exist, or is needing a water supply enough? — **Decided** (owner, 2026-12-07): leave both as they are. Needing a water supply is enough of a difference.

### Gas and fluids

The gas system is built, but nothing makes methane yet, and hydrogen has no use yet.

- More fluid types, such as brine. Only water exists today.
- The capacity of hydrogen and methane tanks (100, a quarter of air's 400) is a placeholder until those two machines show how much a base needs.
- Sabatier and methane balance is unplayed: 0.01 CO₂ a tick, the sky intake at the same rate as rooms, 1,500 FE per methane against about 2,200 to make it. A methane generator touching the reactor also powers it, which is fine but may surprise.
- The Sabatier reactor's faces are fixed (hydrogen back, methane top). The electrolyzer has wrench-set faces; the reactor could too.
- Methane as rover fuel (the fuel-cell idea under Rover) would give it a use beyond the generator. — **Implemented** ([MODLOG.md:3764](MODLOG.md#L3764))

### Rockets

Left open by R2 (2026-12-14). What was built is in MODLOG.md.

- The numbers are unplayed: 600 methane a launch (2.5 days of one reactor), 750 / 1,500 in a tier 1 rocket, 800 and 1,600 in the propellant tanks, 0.5 methane a tick through the loader.
- The fuel loader uses no power. It could cost a little FE a tick, as the storage tank's pump does.
- The oxygen propellant tank refuses air with any CO2 in it. It could take the oxygen and leave the CO2, as the loader does from air tanks.
- The "Liftoff" quest chapter and its fuel quests, and a fuel advancement, aren't written yet; the plan puts them with R3 and R4. — **Implemented** ([MODLOG.md:4603](MODLOG.md#L4603)): the chapter and its fuel quest; no fuel advancement.
- A duct run carries hydrogen to a Sabatier reactor only through a hydrogen tank on the run. A new player building the fuel chain may expect a bare duct to work.

- **R3 left open** (2026-12-14):
  - The wrench separating ordinary cables isn't built: a cut value per face would take each cable block from 5,832 to 32,768 states. Options: a block entity per cut cable, or a separate "isolated cable" block. Sealed cables already do it per face.
  - Route copier, chunk loader, network ports, linked frames, the antenna link and the thinframe aren't built.
  - The quests (Liftoff chapter) aren't written. — **Implemented** ([MODLOG.md:4603](MODLOG.md#L4603))
  - The prefab kits weren't run in a game: check that both build, and that the mainframe one's terminal comes out unlit.
  - The mainframe's 152 blocks cost about 76 hull plating in casing: unplayed, may be too dear or too cheap.
  - The terminal item's tooltip shows progress against the default costs (the client has no server config).

- **R4 left open** (2026-12-14):
  - Not tested with two players: the countdown over the rocket, the climb and particles seen by a second player, a player arriving mid-countdown, and the engine sound for a listener. The multiplayer checks for R4 above are still open.
  - The pad has no course slot; the plot goes in the rocket. A pad slot would let one plot serve every rocket launched from that pad. — **Implemented** ([MODLOG.md:4737](MODLOG.md#L4737))
  - The rocket has no cabin air, so the pilot breathes from their suit in flight. A pressurised capsule could come with a later tier.
  - The rocket's tier is fixed at 1. It should come from its parts (the weakest one) once tier 2 parts exist in R5. — **Implemented** ([MODLOG.md:4597](MODLOG.md#L4597))
  - In first person the pilot sees no hull at all. A cockpit frame drawn around the view would feel more like sitting in a rocket.
  - The "Liftoff" quest chapter still isn't written. — **Implemented** ([MODLOG.md:4603](MODLOG.md#L4603))

- **R5 left open** (2026-12-15):
  - Landing beacons: the plan had a beacon to land by, on the moon and at home. Today a rocket lands on its last pad, else the moon's last landing site, else near the crash site. — **Implemented** ([MODLOG.md:4742](MODLOG.md#L4742))
  - One eclipse a day, about a minute dark, against the plan's "several times a day". More would need the sun's path, the disc and the light to agree on a faster orbit.
  - Vanguard has no caves, carvers or structures; dry ice is rare (only in deep crater floors) and wasn't seen in the chunks counted. It may need more.
  - Two players untried: one flying while the other stays, a join mid-flight, and the four R5 multiplayer checks above.
  - The uranium RTG's 200 FE a tick wasn't measured under load, nor solar output through an eclipse.
  - The tier 2 rocket flies nowhere a tier 1 can't until Sentinel exists (R6); routes to Sentinel or the Overworld are refused as unreachable. — **Implemented** ([MODLOG.md:4633](MODLOG.md#L4633))
  - No rover or other vehicle goes with the rocket; an outpost's first blocks come in the player's inventory.

- **R6 left open** (2026-12-16):
  - The tier 3 ship has nowhere of its own to go until R7; it flies to the moons, but an Overworld course is refused. — **Implemented** ([MODLOG.md:4694](MODLOG.md#L4694))
  - The numbers are unplayed: 2,000 methane a launch is over three tier 1 launches, so a full ship (2,500) is about ten days of one Sabatier reactor. It takes four loads of the 800 propellant tank, and the loader needs over four minutes. A bigger tank or a second loader might be wanted.
  - In first person there is still no cockpit to see, and the ship has no cabin air.
  - Sentinel has no structures or caves. Dry ice is rare (about one patch in a hundred chunks).
  - Vanguard's regolith holds air while Vermillion's regolith and Sentinel's dust don't. It could leak too.
  - Two players untried on Sentinel, and the R6 tier check only from the normal client, not a modified one. The server checks the tier itself (`launchProblem`).
  - The Vanguard – Sentinel route wasn't flown.

- **R7 left open** (2026-12-16):
  - Two players untried: one watching the ship come in over the Overworld, and a player (not a villager) standing on the landing spot.
  - A death in the Overworld with no bed sends you to Vermillion and leaves the ship behind. It is warned about on landing; if it feels too harsh, the landing could set the spawn point itself.
  - The return is a lot to carry and unplayed: 25 pad blocks, a loader and the fuel machines, then about eight days of one Sabatier reactor for 2,000 methane.
  - Sentinel – Overworld wasn't flown.
  - Finding land from far out at sea can stall the server for about three seconds, once a landing.
  - Two "Home" quests (a course plot, a propellant tank) ask for items the player already has, so they complete at once. A quest can't yet tell which route a plot is for.
  - The story has no ending beyond the Home and Round Trip advancements.

- **Pad plots and landing beacons left open** (2026-12-17):
  - Not seen on screen yet: the flight plan screen and its key, the rocket's panel, the beacon and pad slot models.
  - Every player sees every beacon in the flight plan. On a busy server they may want teams or private ones.
  - A beacon is named in an anvil. A text box on the beacon itself would save the trip.
  - Two players untried: one changing the pad's plots while another is in the seat.

### Oxygen and rooms

- Balance still to settle: generator output, duct flow, tank capacity, pumping power, the decompression pull, filter life, and how room air compares with suit tank air.
- Progression: when scrubbers, filters, monitors, ducts and tanks become craftable, relative to each other.
- **Leak tracer:** it finds the nearest opening to the sky only. A room open into a big cave, which isn't sky, reads as "too big to trace".

### Crashed ship

- **Emergency oxygen tank:** it has no gauge and doesn't use a shared oxygen-source API. The spec wanted a synced countdown shown on the block.
- Should one emergency tank serve several rooms, or only its own room? — **Decided** (owner, 2026-12-07): its own room only. Ducts and supply vents carry air further.
- **Wrecked seat:** it's a plain box. The spec had a tilted model with an angled hitbox, and sitting on it with right-click.
- **Torn hull plating:** it's a full cube with a see-through texture. The spec had a jagged shape and a `facing` state. This is polish only.
- What an airlock is mechanically, beyond closed doors sealing and open ones not.

### Rover

- **Craft or find** (decision 3, still open):
  - Find it: the player starts with a rover that crashed apart from the ship, with a beacon on it. Fetching it is the first expedition.
  - Craft it: four parts made in the fabricator and combined into a rover kit: a chassis (hull frames, titanium ingots), four wheels (a titanium ingot, iron and a motor each), a battery pack (battery cells, copper wire) and a control console (circuit boards, glass, a lamp).
  - Both routes could exist. Until one is chosen the rover has no recipe. — **Decided** (owner, 2026-12-07): no crashed rover to find. The hangar is the only way to get one, and it takes the four made parts (chassis, wheels, battery pack, control console) instead of raw materials. — **Implemented** ([MODLOG.md:3491](MODLOG.md#L3491))
  - The vehicle hangar now builds rovers from raw materials (titanium, hull frames, motors, battery cells, wire, circuit boards, glass). The four part items above could become what the hangar takes instead. — **Implemented** ([MODLOG.md:3491](MODLOG.md#L3491))
- A broken-rover variant, dropped when a meteor wrecks it. Item icons for the kit and parts, if crafting is chosen. — **Implemented** ([MODLOG.md:3769](MODLOG.md#L3769))
- A pushable rover when the battery is flat, and recharging in the field from battery cells carried as cargo.
- Roof solar panel: a slow trickle charge that gets dusty, like ground panels. — **Implemented** ([MODLOG.md:3763](MODLOG.md#L3763))
- Fuel-cell power from hydrogen or methane tanks, for long range. — **Implemented** ([MODLOG.md:3764](MODLOG.md#L3764))
- A trailer for more cargo, or a towed mining drill. — **Implemented** ([MODLOG.md:3770](MODLOG.md#L3770))
- Aluminum parts, once bauxite exists (content-ideas O7, R8): a lighter, faster rover. — **Implemented** ([MODLOG.md:3766](MODLOG.md#L3766))
- **Pressurised rover:** — **Implemented** ([MODLOG.md:3537](MODLOG.md#L3537))
  - Its cabin is a real room: storm shelter, a bunk you can respawn at, and a place to take your suit off. It can carry someone with a broken suit. — **Implemented** ([MODLOG.md:3537](MODLOG.md#L3537))
  - Against the open rover: 2× walking speed, 45 FE a block, a 240,000 FE battery, a 3×4 body. — **Implemented** ([MODLOG.md:3537](MODLOG.md#L3537))
  - Recipe after the open rover, needing hab glass, an airlock door and a bunk. — **Implemented** ([MODLOG.md:3568](MODLOG.md#L3568))
  - Open question: are storm shelter and the bunk enough reason to have it? — **Decided** (owner, 2026-12-07): yes, build it as designed.
- **Build-your-own rover** (owner, 2026-12-07): "a standard rover and one that the player could build themselves however they want, as long as it had a seat, steering wheel, 4 wheels, motor, etc." — **Implemented** ([MODLOG.md:3607](MODLOG.md#L3607))
  - Blocks: a Rover Seat, a Steering Wheel, a Rover Wheel block (one per corner), and the motor and battery as blocks (or the Motor Drive and Battery). The frame is any ordinary blocks: hull plating, glass, lamps, chests. — **Implemented** ([MODLOG.md:3612](MODLOG.md#L3612))
  - Building: place the blocks on the ground in any shape. Use a wrench on the steering wheel to assemble. It walks the connected blocks (a size cap, about 9×9×5), checks for at least one seat with a steering wheel in front of it, 4 wheels on the bottom layer, a motor and a battery, and says what's missing if not. — **Implemented** ([MODLOG.md:3620](MODLOG.md#L3620))
  - Assembled, the blocks become one vehicle entity that draws them as they were built (like a moving structure) and drives like the rover. Its speed comes from the motors against the weight (block count). Its range comes from the batteries. Chests become its cargo and lamps its headlights. — **Implemented** ([MODLOG.md:3624](MODLOG.md#L3624))
  - Wrench the steering wheel again while it's parked to turn it back into blocks where it stands, so it can be changed. — **Implemented** ([MODLOG.md:3637](MODLOG.md#L3637))
  - Open questions: whether a closed shape made of sealed blocks counts as a pressurised cabin, like a room; whether it can climb 2-block steps like the rover; and how collisions work, since an entity's hitbox is one box. It could use its widest extent, or get multi-part hitboxes. — **Decided** (owner, 2026-12-08):
    - Cabin: a sealed shape counts as a pressurised cabin, checked with the room seal test at assembly. It needs an air tank inside; a bunk inside makes it a respawn point. — **Implemented** ([MODLOG.md:3634](MODLOG.md#L3634))
    - Steps: wheel size sets step height. Small Rover Wheels climb 1 block, large ones 2. The factory open rover drops to 1-block steps; the pressurised rover keeps 2. — **Implemented** ([MODLOG.md:3648](MODLOG.md#L3648))
    - Collisions: multi-part hitboxes, one per block, layered over a single movement box, so it can switch back to one box easily. — **Implemented** ([MODLOG.md:3643](MODLOG.md#L3643))
  - This is a large piece of work (the moving-structure renderer and assembly), so it should be a separate step after the pressurised rover.
- **Hangar:**
  - The bay is a fixed 5×8×3 in front of the controller, and nothing shows it in the world. Show its outline while the hangar's screen is open, or with a config-mode wrench. — **Implemented** ([MODLOG.md:3405](MODLOG.md#L3405)) (the outline, while a wrench is held)
  - Bigger bays, or a bay that sizes itself to the room, for the pressurised rover or a trailer. — **Implemented** ([MODLOG.md:3775](MODLOG.md#L3775))
  - A hangar door block the controller opens for Deploy would let the bay be a sealed, pressurised garage. — **Implemented** ([MODLOG.md:3776](MODLOG.md#L3776))
- **After the rover upgrades** (2026-12-08):
  - A towed mining drill for the trailer hitch. Only the cargo trailer was built.
  - Built rovers take no upgrades: a fuel-cell block for the frame would give them the long-range option too.
  - The hangar can store rovers but not trailers. A trailer could go in its own slot, or be picked up with the rover.
  - Repair is instant. It could take time and power like a build, or need more parts the worse the wreck.
  - The trailer steers by aiming at a point behind the hitch. Reversing and tight turns were not tested; a proper pivot model at the hitch may be needed.
  - Bauxite generates only in the red plains' rust stone. Check how common it feels before adding it to other biomes.
- **Hangar remote follow-ups** (2026-12-08):
  - The hangar screen could show the bay's pressure and the tanks' air, and have its own pump-down and fill buttons.
  - A factory rover (open or pressurised) has nowhere to put a remote panel; it relies on a remote in hand. A dash slot or an upgrade could carry one.
  - The door shuts itself 3 seconds after it was last needed, so leaving the bay full of air needs a second press once you're inside. A "fill when shut" setting on the controller could do it by itself.
  - A pressurised rover could dock in a full bay and let its crew out without suits.
- **Display panel follow-ups** (2026-12-08):
  - More readings from Red Planet's own machines: a machine's progress, the fabricator's queue, the hangar bay's pressure, a drill rig's depth, the weather station's forecast. — **Implemented** ([MODLOG.md:3924](MODLOG.md#L3924))
  - Sums across blocks (all batteries' charge together), and a line that compares a reading with a number and lights a colour, or gives a redstone signal like the air monitor. — **Implemented** ([MODLOG.md:3924](MODLOG.md#L3924))
  - Breaking a screen's top-left panel loses its setup: the next master starts empty. It could hand the setup on instead. — **Implemented** ([MODLOG.md:3924](MODLOG.md#L3924))
  - Draw the links while a config wrench is held, as the airlock controller's are. — **Implemented** ([MODLOG.md:3924](MODLOG.md#L3924))
  - Big text for a single line on a big screen, and a graph of a reading over time. — **Implemented** ([MODLOG.md:3924](MODLOG.md#L3924))
- **Display panel, next** (2026-12-08):
  - Keep graph samples over a restart (they are not saved now), and a choice of how long a graph covers.
  - Alerts on a status rather than a number ("alert when the fabricator says No power"), and a different signal strength per line so one screen can drive several machines.
  - Totals of any number reading (blocks mined across drill rigs), not just stores.

### Prefabs

- Show the building's ghost while the kit is still in hand, before placing it.
- Load the kit from hoppers or conveyors. Today it's loaded by hand only.
- The kit could draw power for each block it places, or need a fabricator nearby. — **Decided** (owner, 2026-12-07): keep it free: the blocks are the cost.
- The owner's own buildings, to replace the placeholder Survey Hut, and a Survival Manual page once real buildings ship.
- The client forgets prefab bills on logout from `WrenchOverlay`'s logout handler. Move it to a client event class of its own if more client caches appear.
### Advancements

- Rewards: none of the advancements give anything yet. Small useful ones could fit, such as a spare CO₂ filter for Breathing Room, or a repair kit for Weathered.
- More milestones: the first hangar build, filling a spare tank at the generator, a pressurised bay pumped down with the remote, a room's CO₂ cleaned by plants.
- A page in the survival manual pointing at the advancement tab (L) as the "what next" list.
### Modpack

- Which other mods go in. The pack has FTB Quests (and its FTB Library, FTB Teams and Architectury), JEI and Jade so far. Mekanism is the obvious candidate: the chemical bridge in `compat/mekanism` already exists. Anything else should fit a sealed-habitat survival game and not undercut the oxygen and power systems.
- CTMLib is on Modrinth only, so a CurseForge pack can't list it. Ship it in overrides if its licence allows, or leave connected textures out of the pack.
- Pack name, author and icon in `modpack/mods.json`: they're placeholders ("Red Planet", "Chief Engineer").
- A server pack (the same mods and config, without client-only ones) once the pack is played on a server.
- Quest rewards: three quests give something (a CO₂ filter for Breathing Room, a repair kit for Weathered, 100 XP for Shirtsleeves). Whether the rest should, and what.
- Quests the advancements can't see yet, now checkmarks: Spare Power (pull the lever), Topping Up (fill the suit tank at the generator), The Wrench. Milestones for these would tick them on their own.
- The quest book's layout: positions in `tools/gen_quests.py` are a first guess and haven't been looked at in game.
