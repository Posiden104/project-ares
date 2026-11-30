# Issues

This is just a list of issues that I've noted as I'm playtesting. If you happen to be close to the issues, you can fix them, but don't go out of your way to fix them

## Start

- the ship should have the o2 gen in its walls already. make a small "utility room" in the ship with an iron door that has an o2 gen and a broken rtg generator. using the wrench on the rtg fixes it to salvaged. it needs a vent above the door — **Fixed** ([MODLOG.md:1164](MODLOG.md#L1164))
- instead of having just a rectangle of burned regolith and slag directly behind the crashed ship, can we actually have an area of the regolith and stone carved out? that would make it look much more like it crashed and slid. also add a bit more slag — **Fixed** ([MODLOG.md:1171](MODLOG.md#L1171))

## Red Planet

- the knockback when taking suffocation damage is pretty severe with the low gravity. it makes it very annoying to hit the button to open the door to get inside. it should be reduced, or removed — **Fixed** ([MODLOG.md:1177](MODLOG.md#L1177))
- there should be a quiet wind noise when a storm is happening, it should not be annoying. there should be a setting to change its volume. and it should be quieter during start and end, loudest during full — **Fixed** ([MODLOG.md:1179](MODLOG.md#L1179))

## Items

- the suit uses its oxygen when sleeping in the bed instead of using the room's o2 — **Fixed** ([MODLOG.md:1185](MODLOG.md#L1185))
- the wrench should be able to shift+right click on any red planet machine (solar panel, o2 gen, fab, etc. not decorative block) and pick it up instantly — **Fixed** ([MODLOG.md:1187](MODLOG.md#L1187))
- the wrench should be able to switch power output/input sides with a right click — **Fixed** ([MODLOG.md:1187](MODLOG.md#L1187))
- empty batteries with no durability damage should stack — **Fixed** ([MODLOG.md:1193](MODLOG.md#L1193))
- shift+click does not auto-move o2 tank to it's slot — **Fixed** ([MODLOG.md:1196](MODLOG.md#L1196))
- i think there should be a sound effect when the suit takes damage in a storm, like little pebbles hitting the visor? — **Fixed** ([MODLOG.md:1199](MODLOG.md#L1199))
- there should be an audible warning when the suit's o2 gets to 25% and a louder one when it hits 10% — **Fixed** ([MODLOG.md:1199](MODLOG.md#L1199))
- a brush should clear a 3x3 area of solar panels — **Fixed** ([MODLOG.md:1203](MODLOG.md#L1203))

## Tooltips

- the solar panel tooltip (tooltip.redplanet.solar_panel.generating) should just show "full sun", "partial sun", "no sun", then have it say "Dusty - " before the full/partial/no bit if its dusty at all then when crouching the tooltip should expand to show exactly how much fe/tick its generating. Crouching should also so the % loss from being dusty — **Fixed** ([MODLOG.md:1205](MODLOG.md#L1205))

## Blocks

- the cabling needs to look better when attaching to solar panels — **Fixed** ([MODLOG.md:1215](MODLOG.md#L1215))
- when the battery is hooked to any machine, it doesnt take durability damage when hooked directly to solar panels, or through a cable, only when it has no consumers hooked up. I had 30 solar panels connected to battery without a controller and the only thing the battery was powering was an o2 gen. the battery didnt take any damage until i disconnected the gen. — **Fixed** ([MODLOG.md:1210](MODLOG.md#L1210))
- solar panel power sharing is weird, when connected they should act basically as a giant battery, all discharging at the same rate — **Fixed** ([MODLOG.md:1213](MODLOG.md#L1213))


## Machines

- queueing a craft in the fabricator should immediately remove the materials from the inventory. removing the queued job returns the materials to the inventory of the fabricator, or the players inventory if the fab inventory is full, or it drops the item in the world if the fab and player inventory are both full. — **Fixed** ([MODLOG.md:1222](MODLOG.md#L1222))
- smelting iron in fabricator should reward exp like smelting in a furnace — **Fixed** ([MODLOG.md:1227](MODLOG.md#L1227))

# Visuals

# Tuning
