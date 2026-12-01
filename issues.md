# Issues

This is just a list of issues that I've noted as I'm playtesting. If you happen to be close to the issues, you can fix them, but don't go out of your way to fix them

## Start

- **[Leonidas_Rex]** ship doors should be something new to game, not regular Minecraft iron door.

## Red Planet


## Items

- the wrench should be able to switch power output/input sides with a right click — this currently just rotates the block. it should actually cycle the face between input/output/disconnected. disconnected faces should not connect to cables at all. — **Fixed** ([MODLOG.md:1304](MODLOG.md#L1304))
- the suit taking damage sound isnt good. make it more like a single "plink" noise. right now it almost sounds like radiation. actually save that sound for raditaion, i may do rads at some point — **Fixed** ([MODLOG.md:1316](MODLOG.md#L1316))

- holding a glowstick in the offhand should provide light — **Fixed** ([MODLOG.md:1416](MODLOG.md#L1416))
- **[Leonidas_Rex]** holding glowsticks in off hand should produce ambient light. — **Already fixed** ([MODLOG.md:1416](MODLOG.md#L1416))
- **[Leonidas_Rex]** guide book does not mention where Ilmenite ore spawns best.
  - Note for the fix: ilmenite currently spawns in rust stone, spread evenly from bedrock (y -64) up to y 40, so no depth in that range is better than another.

## Tooltips


## Blocks

- titanium should be in significantly larger veins. like at least 10-20 blocks. — **Fixed** ([MODLOG.md:1429](MODLOG.md#L1429))
- permafrost needs to be bumped up a bit as well so it's a bit less rare. it should also rarely spawn on the surface. — **Fixed** ([MODLOG.md:1432](MODLOG.md#L1432))
- **[Leonidas_Rex]** battery should be renamed to capacitor bank.
  - Note for the fix: the repair item is called **Battery Cell**, and the tooltips, messages and Survival Manual all say "battery". Decide what the repair item should be called after the rename.

## Machines


- after the recycler iron powder bar fills up, it should take 0.5 seconds to compact into a raw iron — **Fixed** ([MODLOG.md:1437](MODLOG.md#L1437))
- the fabricator should automatically smelt ores — **Fixed** ([MODLOG.md:1440](MODLOG.md#L1440))
- **[Leonidas_Rex]** Recycler and Fabricator "collect" power while not actively in use, as long as lever is off for oxygen generator. While oxygen generator is powered, the other blocks will still draw from their collected charge to work, as long as they have not been broken. When blocks are being used, the power it collected will go down if it consumes more than it is drawing from the grid. Logically if it has a way to collect power, I think it should be able to keep that power even if you break the block and place it elsewhere. This offers the player the initial strategy of "filling" the recycler with power and then breaking it and replacing it somewhere else to be used while you power the fabricator. It will then only run until its power bank is depleted. — **Fixed** ([MODLOG.md:1522](MODLOG.md#L1522))
  - Done: both machines store power while idle (fabricator 8,000 FE, recycler 4,000 FE) whenever power reaches them and they have room.
  - Done: both work from that stored power, and it goes down when they use more than is coming in.
  - Was not done: breaking the block, or picking it up with the wrench, loses the stored power. Only the battery keeps its charge.
  - **Your decision (2026-11-30):** every internal buffer keeps its power on pickup. Done for the recycler, fabricator, oxygen generator, RTG, solar panel, charge controller and lamp (the battery already did).
- **[Leonidas_Rex]** Meanwhile, the oxygen generator will "collect" up to 2k power, then after switching it off, it does not appear to actually drain the power or do anything with it. It will not empty over time, will not use the stored power to generate oxygen, nothing. It should either lose the power over time, or use it to depletion, or both. — **Fixed** ([MODLOG.md:1583](MODLOG.md#L1583))
  - How it works now (he's right): switched off, the generator uses no power and keeps its 2,000 FE indefinitely. It draws nothing new, so other machines can get the power. Air it already made (up to one tank) still fills tanks while it's off. Switched on with its supply cut, it does run on the stored power, for about 10 seconds.
  - **Conflict:** he wants the recycler and fabricator to keep stored power even after being broken (the note above), but the generator to lose or use up its stored power. His note also leaves three choices open.
  - Questions asked: (a) drain over time, use it up making air, or both? (b) If it keeps making air from stored power, switching it off takes about 10 seconds to take effect. Is that OK? (c) Should only the generator work this way, while the other machines hold their charge?
  - **Decided so far (2026-11-30):** (c) every machine, the generator included, keeps its stored power on pickup. Done ([MODLOG.md:1522](MODLOG.md#L1522)).
  - **Still needs your decision:** (a) and (b). Switched off, the generator still holds its power and does nothing with it.
  - **Your decision (2026-12-01):** switched off, it does nothing except fill O2 tanks from its stored air. Its power stays unused and undrained, and it makes no more air. That is how it already works, so no code changed.

# Visuals

# Tuning
