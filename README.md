# Red Planet

A standalone Minecraft mod that makes Mars a place you have to survive. Build sealed habitats,
generate your own oxygen, farm under a bio dome, and keep the lights on through the dust storms.

- **Minecraft** 1.21.1
- **Loader** NeoForge 21.1.267
- **Java** 21

Red Planet is not an addon. It stands on its own, and it is built to sit at the centre of a modpack:
everything it adds works with no other mods installed, and it speaks the standard interfaces that let
the rest of a tech pack plug into it.

## Status

| Milestone | What it covers | State |
|---|---|---|
| M1 | Mars dimension, low gravity, Martian sky, oxygen drain outside sealed rooms | in progress |
| M2 | Habitat sealed-room detection, crew bed, basic oxygen generator | not started |
| M3 | Bio dome farm, fabricator, Mars ore recipes | not started |
| M4 | Dust storms (power and visibility penalties), solar power, night penalties | not started |
| M5 | Rocket build and launch, Moon dimension | not started |
| M6 | Return trips, full progression loop | not started |

M1 currently runs on a deliberately simple flat Mars built from vanilla blocks, so the systems could
be proven before the terrain. Real Martian terrain and custom blocks are the next step.

## Power, and playing with other mods

Red Planet has a complete power system of its own — you never need another mod to run a habitat.

Every block of ours that stores or moves power exposes NeoForge's built-in
`Capabilities.EnergyStorage`, the same FE-style interface Mekanism, Powah, Thermal and most other
NeoForge tech mods implement. So if one of those is installed, their cables and generators can power
Red Planet machines and vice versa, with no compatibility patch and no configuration.

Optional integrations, each inert when the mod is absent:

| Mod | What it adds |
|---|---|
| Mekanism | Chemical/gas interop and ore processing recipes, beyond the power that already works |
| JEI | Recipe pages for Red Planet machines |
| Jade | Block tooltips: machine power, oxygen output, progress |
| WTHIT | The same tooltips, through WTHIT's plugin system |

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. First build takes a few minutes while NeoForge is downloaded and
Minecraft is decompiled; later builds take seconds.

## Running and verifying

```
./gradlew runClient     # dev client
./gradlew runServer     # dedicated dev server, RCON on port 25599
```

Operator commands, for reaching Mars before the rocket exists (M5 replaces these):

```
/redplanet travel mars
/redplanet travel overworld
/redplanet oxygen get
/redplanet oxygen set <ticks>
```

`tools/rcon.ps1` drives a running dev server headlessly, which is how Mars gets tested — a
datapack dimension does not exist on the GameTest server, so anything involving Mars has to run
against a real one:

```powershell
./tools/rcon.ps1 -Commands "execute in redplanet:mars if block 0 63 0 minecraft:red_sand"
```

## Credits

- Built on [NeoForge](https://neoforged.net/) from the official
  [MDK-1.21.1-ModDevGradle](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle) template.
- Parameter names from [Parchment](https://parchmentmc.org/).
- Ad Astra and Space Dimensions were read as reference for how others have approached space
  progression. No code or assets from either are used here.
- Written with AI assistance (Claude Code).

No Minecraft game files, assets or decompiled code are included in this repository.
