# Ideas

These are just ideas I've had while playtesting. Do not implement them unless you ask me first, and only ask about an idea if you are working around stuff that the idea will interact with and you also think it's a good idea.

## Start

- add some glass blocks amongst the crater, it should imply that burned regolith turns into glass — **Implemented** ([MODLOG.md:1447](MODLOG.md#L1447))

## Items

- torn hull plaiting should be recyclable — **Implemented** ([MODLOG.md:1449](MODLOG.md#L1449))
- **[Leonidas_Rex]** right clicking on a full oxygen tank in your hotbar should swap it with currently equipped tank, saves time from having to open inventory.
- **[Leonidas_Rex]** ability to create a rover, or maybe to start with one in a back compartment of the ship you landed in, but will need to have power generation figured out to use sustainably.
  - **Conflict, set aside:** the ship's back compartment is now the utility room (oxygen generator, RTG and the rear breach), added in the second playtest round ([MODLOG.md:1295](MODLOG.md#L1295)). This only matters if you want the "start with one" version.
  - Question asked: craft it or start with it? If you start with it, should the ship get another compartment, or should the rover go somewhere else?
  - **Your decision (2026-11-30):** skip the rover for now. It comes much later.

## Blocks

- open air vents should close automatically if one side becomes depressurized to keep the pressurized side still pressurized. they should not open automatically — **Implemented** ([MODLOG.md:1450](MODLOG.md#L1450))
- **[Leonidas_Rex]** rust stone should be airtight, regolith and cobblestone should not be, Allows option for player to build airtight bases in stone caverns. — **Implemented** ([MODLOG.md:1531](MODLOG.md#L1531))
  - Done: rust stone is already airtight, so a base can be built in a stone cavern. A sealed space can be at most 4,096 blocks of air; anything bigger counts as unsealed.
  - Was not done: regolith and cobblestone (both rust cobblestone and regular cobblestone) were also airtight at the time.
  - **Conflict, now decided:** the current design says every block holds air unless it's on a short "leaks" list, and it specifically says patching a breach with regolith is meant to work ([crashed-ship-blocks.md](docs/crashed-ship-blocks.md), "One deliberate change from this spec").
  - Question asked: keep regolith patching, or make regolith and cobblestone leak? They could be added to the leaks list, so blocks from other mods would still seal by default.
  - **Your decision (2026-11-30):** regolith and cobblestone leak air. Done, including scorched regolith, rust cobblestone and the vanilla cobblestones with their stairs, slabs and walls.

## Environment/survival

- caves need to generate — **Implemented** ([MODLOG.md:1455](MODLOG.md#L1455))
- meteors on surface with ore inside — **Implemented** ([MODLOG.md:1460](MODLOG.md#L1460))
- meteor shower weather event, leaves scorched regolith and impact slag in a crater. spawns a small meteor with a chance for 2-3 ore blocks inside — **Implemented** ([MODLOG.md:1465](MODLOG.md#L1465))
- water should evaporate instantly if not pressurized — **Implemented** ([MODLOG.md:1478](MODLOG.md#L1478))
- **[Leonidas_Rex]** more stars, milky way streaks, etc, to night sky for atmospheric ambiance.
  - For reference: the sky is set up to show only the regular Minecraft stars at night (checked in the code, not in game). Nothing extra has been added.
- **[Leonidas_Rex]** new weather event, meteor shower. Small 4-10 block sized meteors fall out of the sky impacting the regolith, creating medium sized craters, leaving the meteor in the bottom and changing surrounding regolith to either scorched regolith or impact slag (probably 80-20 relatively). If it hits the player it will kill them. If it hits a player made construction it will damage it. for example, breaking hab glass, changing hull plates to torn hull plating. Maybe 30% chance for any block hit to change states. — **Implemented** ([MODLOG.md:1537](MODLOG.md#L1537))
  - Done: meteor showers happen every 5–8 days (the first after 7) and last 2–3 minutes, with chat warnings. Meteors fall from the sky, and most burn up before landing.
  - Done: a landing meteor makes a crater (radius 3–4) and leaves a glowing impact slag meteor in the bottom. 35% of them carry 2–3 ore blocks.
  - Done in part: the crater is mostly scorched regolith with some impact slag.
  - Done in part: the blast hurts and knocks back whatever is close.
  - Was not done: damage to player-built blocks.
  - **Conflict, now decided (damage to builds):** at the time, meteors only landed on level, untouched ground and were meant never to damage blocks you've placed. The Survival Manual (page 24) and README say so. Claude chose this rule; your meteor notes didn't ask for it. Question asked: should meteors damage builds, with about a 30% chance per block hit to change it (broken glass, torn hull plating)?
  - **Conflict, now decided (killing the player):** a hit isn't a guaranteed kill. A point-blank blast could probably kill a player without armour, but that hasn't been tested. Meteors are also aimed 24–72 blocks away from a player. Question asked: should a direct hit always kill, even in a suit? Should meteors be able to come down on top of a player?
  - **Conflict, now decided (crater blocks):** the crater floor was about 78% scorched regolith, 14% impact slag and 8% glass. The rim mixed scorched and plain regolith. He suggests about 80-20 scorched to slag, with no glass. Your glass note was about the crash crater; Claude added glass to meteor craters too. Question asked: keep the glass in meteor craters, or switch to 80-20?
  - **Conflict, now decided (meteor size):** the meteor is now about 5 blocks across, roughly 35 blocks in total. He suggests "4-10 block sized". Question asked: does that mean 4–10 blocks in total, or 4–10 blocks across?
  - **Your decisions (2026-11-30), all done:** meteors damage builds (30% per block hit). A direct hit kills a player in the open, even in armour; a roof protects from the instant kill. Craters got a bit more scorched regolith around the rim and beyond, and kept their glass. The meteor stays mostly impact slag at its current size.
- **[Leonidas_Rex]** water needs to be in pressurized rooms/environments to remain outside containers. otherwise it will "boil" away to nothing. — **Partially implemented** ([MODLOG.md:1478](MODLOG.md#L1478))
  - Done: on the Red Planet, new water outside a pressurised room boils away at once, with a hiss and steam. This includes water from buckets, melted ice and flowing water.
  - Not done: water already standing in a room that loses pressure stays until something disturbs it. Waterlogged blocks are left alone.
- **[Leonidas_Rex]** if room becomes unsealed, any crops/trees should be killed. — **Partially implemented** ([MODLOG.md:811](MODLOG.md#L811))
  - Done: plants only grow in a pressurised room. In an unsealed room they stop growing, and bone meal does nothing.
  - Not done: the plants don't die. They stay as they are and start growing again once the room is pressurised. Grown trees aren't affected.
- **[Leonidas_Rex]** Also should implement caves into worldbuilding. — **Already implemented** ([MODLOG.md:1455](MODLOG.md#L1455)) (caves and canyons, in newly generated chunks)
- **[Leonidas_Rex]** Rare chance for an above ground "cave" (Area with random dimensions of roughly 10-40 block length and widths, and 2-10 block heights, variable per block in each individual cave, made from rust stone, but covered in regolith, open on one side with opening of random dimensions roughly 2-6 high, 1-3 wide).
- **[Leonidas_Rex]** "Rocks" scattered around terrain on surface, 10-50 block conglomerations of random shape, made of rust stone, maybe with rare chance to have minerals inside or part of the conglomeration.

## Power

