# Issues

This is just a list of issues that I've noted as I'm playtesting. If you happen to be close to the issues, you can fix them, but don't go out of your way to fix them

## Start

- **[Leonidas_Rex]** initial locker inventory should have 5 nutrient bars, not any bread. (needs the nutrient bar item, see ideas.md) — **Fixed** ([MODLOG.md:2143](MODLOG.md#L2143))
- **[Leonidas_Rex]** outer ship door should initially spawn as a bulkhead door, inner ship door should initially spawn as a bulkhead viewport (new door type with glass and transparency to see through). — **Fixed** ([MODLOG.md:2145](MODLOG.md#L2145))


## Red Planet

- **[Leonidas_Rex]** might have been the world gen, not sure how the statistics are created, but there seemed to be too many meteors already on the ground. Maybe lower the initial spawn amount. — **Fixed** ([MODLOG.md:2148](MODLOG.md#L2148))
- **[Leonidas_Rex]** change meteor composition to mostly dense rock (iron pick, takes a while to mine), with some regular rust stone as well (so players can still mine towards ores held within). Add the impact slag mixed in around the crater. Leave the interior of meteors alone (either all dense rock or some ores). (needs dense stone, see ideas.md) — **Fixed** ([MODLOG.md:2150](MODLOG.md#L2150))
- **[Leonidas_Rex]** meteors should have a very small chance to fall randomly. — **Fixed** ([MODLOG.md:2154](MODLOG.md#L2154))
- **[Leonidas_Rex]** meteor shower events should all fall in the same orientation and just spread out the spawn area. Should look like they all came at the planet from the same direction. — **Fixed** ([MODLOG.md:2156](MODLOG.md#L2156))


## Items


## Tooltips


## Blocks


## Machines

- **[Leonidas_Rex]** if the o2 gen is only touching unsealed rooms, it should show yellow. — **Already works, checked** ([MODLOG.md:2160](MODLOG.md#L2160))
- **[Leonidas_Rex]** when the outer room is depressurized and the air vent is closed, add a "pressure release" mechanic to the inner door: it knocks the player back slightly and repressurizes the outer room if it is still sealed. (Opening a door gives the same knockback and noise while the room pressurizes. No effect if the vent is open, just noise.) — **Fixed** ([MODLOG.md:2163](MODLOG.md#L2163))
- **[Leonidas_Rex]** standing within the bounds of a door block on the inside of a pressurized room still does not allow oxygen usage by the player. This needs to change. — **Fixed** ([MODLOG.md:2170](MODLOG.md#L2170))
- **[Leonidas_Rex]** oxygen levels should equalize when sealed rooms with different oxygen levels are connected via an open vent, e.g. 100% on one side and 0% on the other should show on each monitor as falling and rising to 50%, then rising together to 100% if a powered oxygen generator is also present. (Leonidas is pretty sure this happens already; verify.) — **Already works, checked** ([MODLOG.md:2174](MODLOG.md#L2174))
- **[Leonidas_Rex]** storage tanks should have a maximum capacity. Larger rooms should need more than one storage tank chained together to completely pressurize or depressurize safely, and chaining more would speed up the process as well. (Leonidas is pretty sure this is how it works already; verify.) — **Already works, checked** ([MODLOG.md:2177](MODLOG.md#L2177))


# Visuals


# Tuning

- **[Leonidas_Rex]** reduce glowstick light range by half when held. — **Fixed** ([MODLOG.md:2180](MODLOG.md#L2180))
- **[Leonidas_Rex]** suit parts should take damage 2 times faster in a storm. — **Fixed** ([MODLOG.md:2182](MODLOG.md#L2182))
- **[Leonidas_Rex]** change the hull plating recipe to 2 iron ingots. — **Fixed** ([MODLOG.md:2183](MODLOG.md#L2183))
