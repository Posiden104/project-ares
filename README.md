# Red Planet

A standalone Minecraft mod where you start on the Red Planet, and it does not want you there. Build
sealed habitats, generate your own oxygen, farm under a bio dome, and keep the lights on through the
dust storms.

- **Minecraft** 1.21.1
- **Loader** NeoForge 21.1.267
- **Java** 21

Mars is the inspiration — the colour, the dust, the thin air, the feeling of being somewhere that
would rather you weren't. It is not Mars, and it is not trying to be. The rules here are whatever
makes the game good.

Red Planet is not an addon. It stands on its own, and it is built to sit at the centre of a modpack:
everything it adds works with no other mods installed, and it speaks the standard interfaces that let
the rest of a tech pack plug into it.

## Status

| Milestone | What it covers | State |
|---|---|---|
| M1 | The Red Planet as your starting world: low gravity, its own sky, oxygen outside a sealed room | working |
| M2 | Crew bed, oxygen generator, airlocks and proper airtightness | sealed-room detection done, rest not started |
| M3 | Bio dome farm, fabricator, ore recipes | not started |
| M4 | Dust storms (power and visibility penalties), solar power, night penalties | not started |
| M5 | Rocket build and launch, the Moon | not started |
| M6 | Return trips, full progression loop | not started |

The world currently generates as a deliberately simple flat terrain of vanilla blocks, so the
survival systems could be proven before the terrain and art. Real terrain and custom blocks are next.

### The opening minutes

You arrive with about four minutes of air and no shelter. The surface digs by hand and the sand it
drops is placeable, so the first thing you do is dig in and seal a hole over your head. Running out
of air is a slow decline — slowness, nausea, then half a heart every three seconds — not a death
timer, so being caught outside is a problem you can still solve.

A room counts as sealed when a flood fill from your position cannot reach open sky. Only *air*
carries the leak, so any block closes a gap, and the test reads the terrain height rather than sky
light — which means a glass roof seals, as the bio dome will need.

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
./tools/setup-dev-env.ps1    # once per clone: RCON on, client onboarding screen off
./gradlew runClient          # dev client
./gradlew runServer          # dedicated dev server, RCON on port 25599
./gradlew runClientAutoJoin  # dev client that joins the local dev server on launch
```

`runServer` plus `runClientAutoJoin` is the multiplayer smoke test: once the client is in, the whole
of a real player's state can be inspected and manipulated from the server side over RCON, with no
window-driving. That matters because a datapack dimension does not exist on the GameTest server, so
anything involving the Red Planet has to be checked against a real one.

```powershell
./tools/rcon.ps1 -Commands "execute as Dev run redplanet sealed"
./tools/rcon.ps1 -Commands "execute as Dev at @s run fill ~-2 ~-1 ~-2 ~2 ~3 ~2 minecraft:stone hollow"
```

Operator commands (permission level 2). Travel is a development tool — M5 replaces it with a rocket:

```
/redplanet travel planet
/redplanet travel overworld
/redplanet oxygen get
/redplanet oxygen set <ticks>
/redplanet sealed            # run the sealed-room test here and report it
```

## Credits

- Built on [NeoForge](https://neoforged.net/) from the official
  [MDK-1.21.1-ModDevGradle](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle) template.
- Parameter names from [Parchment](https://parchmentmc.org/).
- Ad Astra and Space Dimensions were read as reference for how others have approached space
  progression. No code or assets from either are used here.
- Written with AI assistance (Claude Code).

No Minecraft game files, assets or decompiled code are included in this repository.
