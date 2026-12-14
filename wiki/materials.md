# Materials and the fabricator

## The fabricator

The **Fabricator** is your furnace and workshop in one. Place it touching a power source (the RTG at
first), put materials in its grid, and it lists what they can make. It uses 15 FE a tick while working.

- **Click** a recipe to make one.
- **Shift-click** to queue as many as you can afford.
- Use the search box to find a recipe.

Good first recipes:

| Make | From |
|---|---|
| Iron ingot | Raw iron |
| Glass | 2 regolith |
| 4 Hull plating | 2 iron |
| Pickaxe | 3 iron (no sticks) |

Every machine starts as a **Machine Block** (4 iron). Generators, charge controllers and air monitors
also need a circuit board.

### Crafting by hand

Simple things need no machine. Use the crafting grid in your inventory for lockers, repair kits,
lamps, pneumatic doors, solar frames and trackers, airlock controllers, habitat soil and ration bars.

With JEI installed you can look up every recipe in game.

## Ores

| Ore | Looks like | Where | Gives |
|---|---|---|---|
| **Hematite** | Grey nodules with a red streak | In rust stone, most common around y 40 | Raw iron |
| **Ilmenite** | Black with silver flecks | Rust stone from bedrock up to y 40. Needs an iron pickaxe | Raw titanium |
| **Chalcopyrite** | Orange-brown nodules | Rust stone | Copper |
| **Silica** | Pale seams | Near the surface and in canyon walls | Silica |
| **Bauxite** | | | Aluminium, for rover alloy |
| **Permafrost** | | Underground | Ice |

Meteors sometimes bring ore down with them, and the Meteor Fields have three times as much titanium.

## Copper and electronics

| Make | From |
|---|---|
| 6 Copper wire | 1 copper ingot |
| Silicon wafer | 2 silica |
| Circuit board | 3 wire, a wafer, 1 iron |
| Copper wire or silica | 2 redstone |

## The recycler

No luck finding ore? The **Recycler** grinds rock into raw iron. Turn the crank on top, or put a
**Motor Drive** there to turn it for you.

| One raw iron from | |
|---|---|
| Impact slag (glowing, around the crater) | 4 |
| Rust cobblestone | 32 |
| Scorched regolith | 64 |
| Regolith | 128 |

Regolith digs by hand, so you can never run out of iron. 64 loose regolith also grinds into a silica.

## Drill rig

The **Drill Rig** bores a 3×3 shaft straight down under itself for 40 FE a tick, to the bottom of the
world or to a depth set on its screen.

- It keeps ore, ice, stained rock and slag and throws the rest away. Its screen can switch it to keep
  everything.
- It pushes what it digs into a locker or machine beside it or on top, and pipes can pull from it. It
  stops when full.

!!! danger
    Nothing stops you falling into the hole.

The drill rig is made in the [precision assembler](advanced-machines.md).
