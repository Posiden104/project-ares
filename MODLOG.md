# Red Planet — MODLOG

Working journal for the Red Planet mod. Anything not written here is lost at the next context
compaction. Keep paths, IDs, exact versions, what failed and why, and the next step.

## What this is

A standalone Minecraft **NeoForge 1.21.1** mod. Mars is the first planet: its own dimension, with
oxygen and environmental effects outside sealed habitats. Medium pressure — hazards push the player
to build, not kill them quickly. Server-authoritative and multiplayer-safe throughout.

Not an addon to Ad Astra. Ad Astra and Space Dimensions are **reference material only** — no code or
assets taken from either.

## Confirmed environment (verified 2026-11-28)

| Thing | Value | How confirmed |
|---|---|---|
| Minecraft | 1.21.1 | — |
| NeoForge | `21.1.267` | pinned by the official MDK template's `gradle.properties` |
| MDK template | `NeoForgeMDKs/MDK-1.21.1-ModDevGradle` (cloned, then renamed) | official NeoForge MDK mirror org |
| ModDevGradle plugin | `2.0.148` | MDK `build.gradle` |
| Parchment mappings | `2024.11.17` for MC 1.21.1 | MDK default; matches the KB's NeoForge 1.21.1 note |
| Build + runtime JDK | 21 (Temurin 21.0.6 installed on this machine) | `java -version` |
| Mekanism (optional) | `10.7.19.85` for 1.21.1 NeoForge (Apr 10 2026) | Modrinth |

Loader history: the brief originally said Fabric, but **Mekanism has no Fabric build for any
Minecraft version** (Forge/NeoForge only — confirmed on Modrinth and CurseForge). The user chose to
switch to NeoForge rather than drop Mekanism interop. Then the target moved 1.20.1 → 1.21.1.

## Route and why

**Loader API + datapack JSON**, no mixins unless something forces them.

- Mars is a **static datapack-defined dimension** (`data/redplanet/dimension/`,
  `dimension_type/`, `worldgen/`). Rejected runtime dimension creation: Mars is known at build time,
  so the reflection-into-the-server's-level-map approach buys nothing and costs stability.
- Power uses NeoForge's **built-in `Capabilities.EnergyStorage`** (the FE-style `IEnergyStorage`
  standard). Red Planet ships a complete power loop of its own; because Mekanism, Powah, Thermal
  etc. speak that same capability, cross-mod power flow needs *no* mod-specific code.
- Optional integrations (JEI, Jade, WTHIT, Mekanism-beyond-power) live in isolated `compat/*`
  classes, declared `type="optional"` in `neoforge.mods.toml`, referenced only through each host
  mod's own safe plugin entrypoint so the classes are never loaded when the mod is absent.

## Milestones

- **M1** — Mars dimension, gravity, sky, oxygen drain outside sealed rooms. ← in progress
- **M2** — Habitat sealed-room detection, crew bed, basic oxygen generator.
- **M3** — Bio dome farm, fabricator, Mars ore recipes.
- **M4** — Dust storms (power + visibility penalties), solar power, night penalties.
- **M5** — Rocket build and launch, Moon dimension.
- **M6** — Return trips, full progression loop.

### M1 sequencing (deliberate de-risking)

- **M1a — systems first, zero assets.** Mars runs on a `minecraft:flat` generator made of *vanilla*
  blocks (red sand / terracotta), so there are no textures, models or block registrations in the way.
  This proves the whole vertical slice: dimension loads, teleport works, low gravity applies, oxygen
  drains and debuffs, HUD shows it, and it all holds on a dedicated server.
- **M1b — real terrain.** Swap the flat generator for a noise generator with an **authored** noise
  router (rolling cratered plains, no water: `default_fluid` is air, `sea_level` below the world) plus
  custom `mars_stone` / `mars_regolith` blocks and textures.

Reason for the split: the worldgen JSON is the highest-risk part of M1 (many exact field names, fails
as a unit, slow to debug). Everything else is verifiable without it.

## Key facts learned (carry these forward)

From the knowledge base (`um kb` / plugin cache `knowledge/`), confirmed relevant:

1. **The GameTest server never loads datapack dimensions.** `TestServer` builds only the overworld,
   so a test that teleports into Mars fails with "dimension is not loaded". Test dimension-independent
   logic in the overworld; verify the dimension itself on a real `runServer` (over RCON) or a dev
   client. Hit by both the NeoForge 1.21.1 and Fabric 1.20.1 reference projects.
2. **`has_skylight: false` + dark stone makes a dimension nearly unreadable on video.** Mars uses
   `has_skylight: true` with a real day/night cycle (M4 needs night penalties and solar output anyway).
3. **`Level.getHeight()` returns `getMinBuildHeight()` when the chunk isn't loaded**, which makes
   "no ground here" look true and drops players inside terrain. Use
   `level.getChunk(x >> 4, z >> 4).getHeight(type, x & 15, z & 15) + 1`, and assert air at feet *and*
   head, not just "not standing on air".
4. **1.21 data folders are singular**: `loot_table/`, `recipe/`, `advancement/`, `tags/block/`,
   `tags/item/`. Recipe results use `{"id": ...}`.
5. **Dev runs use Mojang names, a shipped jar uses SRG/obfuscated names.** Anything that matches
   methods *by name* passes in dev and fails in the real game. The release jar must be checked in a
   real instance, not only in `runClient`.
6. **Beds explode where `bed_works: false`.** Crew quarters are a core M2 feature, so the Mars
   dimension type sets `bed_works: true` deliberately.

## Log

### 2026-11-28 — scaffold

- Confirmed every version in the table above from official sources before writing any code.
- Cloned `MDK-1.21.1-ModDevGradle` into `E:\Git\mc_mod`, dropped `com.example.examplemod` and
  `assets/examplemod`, dropped the template's own `TEMPLATE_LICENSE.txt` / `README.md`.
- `gradle.properties`: `mod_id=redplanet`, `mod_name=Red Planet`, `mod_group_id=com.redplanet`,
  `mod_version=0.1.0`. Raised `org.gradle.jvmargs` 1G → 3G (the MDK default is tight for datagen and
  dev runs; the KB records runs being killed for low memory).
- License left at the template default `All Rights Reserved` — one-line change in `gradle.properties`
  if a permissive license is wanted before publishing.

- Extracted the Parchment-mapped NeoForge sources to `E:\redplanet-ref\neoforge-21.1.267-sources`
  (**outside the repo**, never committed) and read the real signatures before writing against them
  rather than guessing. What that settled:
  - `Attributes.GRAVITY` exists in 1.21.1 — `RangedAttribute("generic.gravity", 0.08, -1.0, 1.0)`,
    and **syncable**. So low gravity needs no packets of our own: client and server predict movement
    from the same number, which a hand-rolled per-tick velocity hack would not.
  - `AttributeModifier` is a record keyed by `ResourceLocation` (not the pre-1.21 UUID), applied via
    `AttributeInstance.addOrUpdateTransientModifier` / `hasModifier` / `removeModifier`.
  - `DimensionTransition` is a record; the 6-arg convenience constructor is what `changeDimension`
    wants.
  - `DimensionSpecialEffects` is looked up by `DimensionType.effectsLocation()`, i.e. the `effects`
    field in the dimension type JSON — **not** the dimension id. An unregistered effects id silently
    falls back to the overworld sky.
  - Biome JSON: `spawners`, `spawn_costs`, `carvers` and `features` are all **required** fields
    (`fieldOf`, not optional). `carvers: {}` and `features: []` are valid. All 8 `MobCategory` keys
    are listed explicitly rather than relying on the map codec tolerating absent keys.
  - `monster_spawn_light_level` takes a bare int (ConstantInt shorthand), avoiding the nested
    `{"type": "minecraft:uniform", "value": {...}}` IntProvider form and its chance of a typo.

### 2026-11-28 — M1a verified on a real dedicated server

Two compile errors worth remembering:

1. `AttachmentType.builder(PlayerOxygen::new)` does not compile — "reference to builder is
   ambiguous" between `builder(Supplier<T>)` and `builder(Function<IAttachmentHolder, T>)`. A
   constructor reference matches both. Fix: an explicit zero-arg lambda, `() -> new PlayerOxygen()`.
2. `@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD)` compiles but is **deprecated for removal**
   in 21.1.x. Naming the bus is no longer needed: NeoForge routes each handler by whether its event
   implements `IModBusEvent`. Dropped the `bus` argument.

**Verified against `runServer` + RCON** (`tools/rcon.ps1`), not just a clean compile:

- Mod loads: `Red Planet 0.1.0 (redplanet)`, all three `@EventBusSubscriber` classes registered,
  `Done (1.042s)`, no errors.
- Mars loads and generates. Every layer boundary checked, and all match the design exactly:
  bedrock `y=-64`; terracotta `y=0` and `y=36`; red_terracotta `y=37` and `y=60`; red_sand `y=61`
  and `y=63`; air at `y=64`. So the walkable surface is `y=63` and a player stands at `y=64`.
- `forceload` replied "Marked chunk [0, 0] in **Mars**", so the `dimension.redplanet.mars` lang key
  resolves too.
- Biome is correctly scoped: `if biome 0 64 0 redplanet:mars_plains` passes inside Mars and fails at
  the same coordinates in the overworld.
- The custom damage type is registered: `/damage ... redplanet:oxygen_deprivation` parses and
  resolves (it answered "Target is invulnerable", which only an armour stand's immunities explain —
  an unregistered id fails to parse instead).

Gotchas found while building the harness:

3. **`tools/rcon.ps1` must send each packet in ONE socket write.** Minecraft's `RconClient` does a
   single `read()` per packet and closes the connection unless the declared length equals exactly
   `bytesRead - 4`; it also builds a fresh `BufferedInputStream` every iteration, so it cannot
   reassemble a split packet. Writing field-by-field through a `BinaryWriter` over an unbuffered
   `NetworkStream` sends the 4-byte length on its own, which the server reads as a too-short packet
   and hangs up ("Thread RCON Client shutting down" with no error). Compose into a `MemoryStream`,
   write once, and set `NoDelay`.
4. `execute if biome` takes a **position argument**, not the `positioned` context:
   `execute in <dim> if biome <x> <y> <z> <biome>`.
5. `level-type=minecraft:flat` in `server.properties` without generator settings logs
   `No key layers in MapLike[{}]` at ERROR. Harmless — the overworld falls back — but noisy.

**Client startup verified too.** `runClient` reaches the title screen with no errors, and the log
confirms the bus routing is right after dropping the deprecated `bus` argument:

- `com.redplanet.client.RedPlanetClient` → "to the **mod** event bus of mod redplanet"
- `MarsGravity`, `OxygenSystem`, `RedPlanetCommands` → "to the **game** event bus"

That means `RegisterDimensionSpecialEffectsEvent` and `RegisterGuiLayersEvent` were both accepted
without a crash, which is the main client-side registration risk.

Killing the dev client by PID makes Gradle report `BUILD FAILED` for the `runClient` task. That is
Gradle noticing its child process died, not a mod problem.

**Still not verified** — needs a human looking at a screen: how the Martian sky actually reads, how
the low gravity feels to move in, the oxygen gauge's appearance, and the suffocation decline. Every
server-side number behind these is in place and checked; what is unverified is the presentation.

Deliberately **not** automated by driving the user's mouse and keyboard. The right tool is a scripted
client scenario behind a system property (a `ClientModInitializer`-style entrypoint that queues
`(waitTicks, action, screenshot)` steps from the client tick and saves screenshots) — see
`knowledge/techniques/a-scenario-harness-in-a-minecraft-fabric-dev-client-real-cli.md`. Worth
building at M2, when there is a habitat and machines to photograph rather than one sky.

**Next step:** M1b — swap the flat generator for authored noise terrain, add `mars_stone` /
`mars_regolith` with textures. Then M2.
