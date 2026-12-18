# Project Ares — MODLOG

Working journal for the Red Planet mod. Anything not written here is lost at the next context
compaction. Keep paths, IDs, exact versions, what failed and why, and the next step.

## What this is

A standalone Minecraft **NeoForge 1.21.1** mod. The player **starts on the Red Planet**: its own
dimension, with oxygen and environmental effects outside sealed habitats. Medium pressure — hazards
push the player to build, not kill them quickly. Server-authoritative and multiplayer-safe
throughout.

**It is not Mars.** Mars is the inspiration — colour, dust, thin air, somewhere that would rather you
weren't there — but the world is called the Red Planet and its rules are whatever makes the game
good. This is a deliberate decision by the project owner: naming it Mars invites an argument about
planetary science that the design should not have to win. Keep the inspiration, drop the obligation.
No player-facing string says "Mars"; the only remaining mentions in the code are comments that say
what the inspiration is and that it is not binding.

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

- **M1** — Red Planet dimension, gravity, sky, oxygen outside sealed rooms, player starts there. ✅
- **M2** — Crew bed, oxygen generator, airlocks and proper airtightness. (Sealed-room detection
  already done — pulled forward in M1, see below.)
- **M3** — Bio dome farm, fabricator, ore recipes.
- **M4** — Dust storms (power + visibility penalties), solar power, night penalties.
- **M5** — Rocket build and launch, the Moon.
- **M6** — Return trips, full progression loop.

### M1 sequencing (deliberate de-risking)

- **M1a — systems first, zero assets.** ✅ The world runs on a `minecraft:flat` generator made of
  *vanilla* blocks (red sand / terracotta), so there are no textures, models or block registrations
  in the way. This proved the whole vertical slice: dimension loads, travel works, low gravity
  applies, oxygen drains and debuffs, and it all holds on a dedicated server with a real client.
- **M1b — real terrain.** Swap the flat generator for a noise generator with an **authored** noise
  router (rolling cratered plains, no water: `default_fluid` is air, `sea_level` below the world) plus
  custom stone / regolith blocks and textures.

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

### 2026-11-28 — renamed off "Mars", and the player now starts on the planet

Two owner decisions, and one consequence of them that had to be built.

**1. No more "Mars".** Renames, all verified in game afterwards:

| Was | Now |
|---|---|
| `redplanet:mars` (dimension + type) | `redplanet:the_red_planet` (vanilla's `the_nether` / `the_end` pattern) |
| `redplanet:mars_plains` (biome) | `redplanet:red_plains` — "Red Plains" |
| `MarsGravity` | `PlanetGravity`, modifier ids `redplanet:low_gravity*` |
| `MarsSpecialEffects` | `RedPlanetSkyEffects` |
| `Tuning.MARS_*` | `Tuning.GRAVITY_FACTOR` etc. |
| `/redplanet travel mars` | `/redplanet travel planet` |

The attribute modifier ids changed, which is free: they are transient and rebuilt from the current
dimension every tick.

**2. The player starts on the Red Planet.** `environment/StartingWorld.java`.

Vanilla hard-codes the overworld for a new player, and moving that properly means patching player
placement. Instead: a persisted `arrived` attachment (`copyOnDeath`, so dying is not read as a fresh
arrival), and on the first **tick** the player is moved and given a forced respawn point there.

- On a *tick*, not `PlayerLoggedInEvent`: changing dimension while the player is still being added to
  the world is fragile. One tick later the join has finished.
- The `arrived` flag is set **before** the teleport, so a failure mid-teleport cannot become a loop
  that re-teleports every tick.
- `PlayerRespawnEvent` has a safety net that returns anyone who has arrived but woke up elsewhere.
  Vanilla clears a forced respawn point and falls back to the overworld spawn if the spot is blocked,
  and does it *before* that event fires, so trusting the respawn config alone is not enough (gotcha
  from the Forge 26.3 KB note; the same trap exists here).
- A world created without this mod has no Red Planet to send anyone to. That case marks the player
  arrived anyway and logs a warning, rather than re-checking every tick forever.

**3. The consequence: sealed-room detection had to come forward from M2.** Starting on the planet
with the M1 stub (`isSealed` → always false) would have been a suffocation loop with no counterplay.
So `habitat/SealedRoomCheck` is now real: a flood fill from the player through air, failing if it
reaches open sky or outgrows `SEAL_MAX_VOLUME` (4096). Cached on the oxygen attachment and re-run
once a second, not per tick.

Two rules chosen to be predictable rather than physical:

- **Only air carries the leak.** Any block at all stops it, including slabs and fences. A player
  should be able to see whether their shelter is closed; "is there a hole in it" is a rule anyone can
  reason about. Proper airtightness, closed doors sealing and airlocks belong with M2.
- **"Open sky" is tested against the motion-blocking heightmap, not sky light.** This is the
  important one: sky light passes through glass, so a light-based test would call every glass-roofed
  build leaky — and the M3 bio dome *is* a glass roof. Verified in game: a glass roof seals.

Sealed currently means breathable; the room holds the air you brought. The M2 generator becomes what
*sustains* a habitat rather than what makes it breathable at all.

**Verified in a real multiplayer session** (`runServer` + the new `runClientAutoJoin`, driven over
RCON) — a genuine two-process test, not a single-player approximation:

- `Dev[/127.0.0.1] logged in ... at (5.5, -60.0, -8.5)` in the overworld, then
  `Dev starts on the Red Planet at BlockPos{x=0, y=64, z=0}` on the next tick.
- `data get entity Dev Dimension` → `"redplanet:the_red_planet"`.
- Oxygen drained on a real player: `4366/4800 (91%, about 3m 38s of air)`.
- Standing outside → not sealed. `fill ~-2 ~-1 ~-2 ~2 ~3 ~2 stone hollow` → **sealed**. Oxygen
  refilled to `4800/4800`. Roof block removed → **not sealed**. Replaced with **glass** → **sealed**.
- No payload or codec errors on either side across several minutes of oxygen packets, which is the
  evidence that the lazily-loaded client handler and the `StreamCodec` are both right.

New gotchas:

6. **`--quickPlayMultiplayer` does nothing while any initial screen is pending.** `Minecraft`
   `buildInitialScreens` only runs the quick-play connect after every screen from
   `addInitialScreens` is dismissed, and `options.onboardAccessibility` (the default for a *fresh*
   `options.txt`) adds the accessibility onboarding screen. A client with its own `gameDirectory`
   therefore sits on that screen forever and never connects, with nothing in the log to say so. Fix:
   write `onboardAccessibility:false` before first launch — `tools/setup-dev-env.ps1` does it.
7. **Do not use Gradle's `--args` to add client arguments.** It *replaces* a run config's program
   arguments, and the dev client needs the asset paths the config supplies. Add a run config with
   `programArgument` instead (`clientAutoJoin` in `build.gradle`).
8. `level-type=minecraft:flat` without `generator-settings` logs `No key layers in MapLike[{}]` at
   ERROR on every start. Harmless, but removed from the generated `server.properties`.
9. Killing a dev client or server by PID makes Gradle report `BUILD FAILED` for that run task. That
   is Gradle noticing its child died, not a mod problem.

### 2026-11-28 — the crashed ship's first blocks

Built from `docs/crashed-ship-blocks.md` (the owner's spec), build order step 1. Fourteen block
registrations: `hull_plating` and `scorched_hull_plating` each with stairs/slab/wall, plus
`torn_hull_plating`, `hull_frame`, `reinforced_bulkhead`, `cracked_viewport`, `scorched_regolith`
and `impact_slag`. One creative tab.

**The one deliberate departure from the spec: airtight is a blocklist, not an allowlist.** The spec
wanted `redplanet:airtight` listing everything that holds air, with everything else open. Built as
`redplanet:leaks_air` instead — a block holds air unless explicitly tagged leaky. An allowlist means
every block any other mod ever adds leaks until someone tags it, which for a modpack anchor is a
player suffocating in a habitat made of someone else's bricks with nothing on screen to explain it.
Inverted, it fails safe. Full reasoning in `RedPlanetTags.LEAKS_AIR` and in the spec doc.

**Datagen rather than hand-written JSON.** Two hull sets with stairs, slabs and walls is about 77
files; every one is a chance to typo a texture path. `./gradlew runData` writes them into
`src/generated/resources`, which `build.gradle` already folds into the mod's resources.

**Textures are drawn in code** (`tools/gen_textures.py`, Pillow), seeded per texture so re-running
is byte-identical and never shows up as a spurious diff. No AI art spend, nothing copied from the
game.

Gotchas found:

10. **`BlockStateProvider.key(Block)` is private.** Use `BuiltInRegistries.BLOCK.getKey(block)`.
11. **`itemModels().wallInventory(name, ...)` writes `models/item/<name>.json`.** Passing
    `"<block>_wall_inventory"` puts the model at a path the item never looks for, and the wall is
    a missing-model cube in the hand with no error anywhere. Pass the block's own name.
12. **A pane block's item cannot use `basicItem`** — that wants `item/<name>` to exist as a texture.
    Build a flat icon from the block texture instead (`item/generated` + `layer0`), the way vanilla
    does for glass panes.
13. **A bare `/tp <player> <x> <y> <z>` over RCON resolves the coordinates in the *console's*
    dimension**, which silently drags the player out of the Red Planet and into the overworld. I ran
    a whole seal test in the wrong dimension before noticing the sky was blue in a screenshot. Always
    `execute in <dim> run tp ...`, and assert with `data get entity <player> Dimension`.
14. **Do not screen-capture the desktop to see the game.** `SetForegroundWindow` is not reliable, and
    a region capture grabs whatever is actually on top — here it caught the user's unrelated Blender
    project. Deleted it. For a real in-game picture, build the scripted client harness that uses
    Minecraft's own screenshot path instead of the desktop.

**Verified** on `runServer` + `runClientAutoJoin` over RCON:

- All 14 blocks place. Client joins with **no missing model or texture warnings**, which is the check
  that catches a wrong blockstate, model or texture path.
- No tag or loot-table errors at server start.
- The leak tag does its job, tested inside `redplanet:the_red_planet` (dimension asserted first,
  after gotcha 13): a hollow `hull_plating` box → sealed; roof swapped for `torn_hull_plating` → not
  sealed; `cracked_viewport` → not sealed; back to `hull_plating` → sealed. Oxygen read 4799/4800
  while sealed, so the tag really is feeding the oxygen system and not just the test command.

**Not verified:** how the textures read in 3D under game lighting. See gotcha 14 — that needs the
scripted client harness, not a desktop grab.

### 2026-11-28 — fixes from the owner's first look at the blocks in game

Five pieces of feedback after seeing them rendered. Four fixed; the fifth needs a decision.

**1. Walls connected to hull plating but not to each other.** `WallBlock.connectsTo` joins to a
neighbour only when it `is(BlockTags.WALLS)` or presents a **sturdy face**. A wall's own side is a
thin post, not sturdy — so without the tag, walls happily attached to full plating and ignored the
wall beside them. Added both walls to `minecraft:walls`.

**2. The tear had no inside.** Looking through the hole showed nothing, because every face of a
cube element points outward and a quad's back is culled. The model is now six thin plates
(`SHELL = 0.2` units), each carrying an outer face with its usual `cullface` plus an inner face with
none. Built in datagen via the element API rather than hand-written JSON.

**3. A lone hull frame was nearly invisible.** A pane's "post" model — the no-connections state —
samples only the middle two columns of the texture (`uv [7,0,9,16]`). The old lattice left the
centre open, so the post was drawn almost entirely out of transparent pixels. The texture now has a
solid vertical rib at x=7,8 on purpose; that is a constraint on the art, not a detail to re-discover.

**4. Hull frame face culling.** `IronBarsBlock.skipRendering` *unconditionally* drops the faces
between two vertically stacked panes. On solid glass those caps are buried in the join and nobody
sees them; on an open lattice you look straight through the gap and the missing caps read as a hole.
`HullFrameBlock` overrides it to keep the vertical caps while keeping vanilla's horizontal
de-duplication, which is still correct where two frames actually join side to side.

**5. Connected textures for `reinforced_bulkhead` and `cracked_viewport` — not done, needs a call.**
The bulkhead texture was reworked so the hazard marks frame the face instead of banding across it,
which was the cheap half of the request and looks right on a single block. Real CTM — the border
tracing the outside of a *group* — is not something vanilla does. It needs a dynamic baked model
that inspects neighbours per face and swaps between 16 border tiles, roughly a session of work, or a
dependency like Athena, which cuts against standing alone. Options written up for the owner.

Gotchas:

15. **`/forceload add <a> <b>` takes block coordinates, not chunk coordinates.** `forceload add 3 3`
    loads the chunk containing block (3,3) — chunk 0,0 — so faraway test positions silently answer
    "That position is not loaded".
16. **`/data get block` only works on block entities.** To assert a blockstate property use
    `execute if block <pos> <block>[prop=value]`, which answers "Test passed" / "Test failed".

**Verified** on `runServer` + `runClientAutoJoin`: client loads with no missing-model or
missing-texture warnings (so the six-plate tear model and the frame models are all valid); a middle
wall in a run of three reads `[east=low,west=low]` and an end wall `[west=none]`; the scorched walls
connect to each other; `HullFrameBlock` still connects like iron bars (`[east=true,west=false]` with
one neighbour) and an isolated one is the all-false post state.

A showcase is built in the dev world at roughly `x 40-60, z 45-48` on the Red Planet: one of each
block in a row at z=45, then a 3x3 bulkhead wall, a stack of three frames, a lone frame, a wall run,
a tear and a viewport at z=48.

### 2026-11-28 — connected textures via CTMLib

Owner picked CTMLib. It is on `reinforced_bulkhead` and `cracked_viewport`.

| | |
|---|---|
| Mod id | `ctm` ("CTM" by Cricket), Modrinth project `QWVAzrUc` |
| Version used | `1.21.1.2`, Modrinth version id `DYwgO7HL` (that id is the Maven version) |
| Requires | NeoForge `[21.1.264,)`, Minecraft `[1.21.1]` — fine against our 21.1.267 |
| License | jar's `neoforge.mods.toml` says **GPL-3.0**; Modrinth metadata says LGPL-3.0-only. Treat as GPL. We link against it at runtime and ship none of it, which is the normal arrangement — but do not ever bundle it |
| Source | https://github.com/ChiselTeam/CTM |

**I nearly got this wrong twice, both times by trusting documentation over the artifact.**

17. **A web search said CTMLib was "designed for NeoForge 26.x" and I repeated that as a doubt.**
    The Modrinth API says otherwise: `game_versions` includes 1.21.1, `loaders` is `["neoforge"]`,
    and there are two 1.21.1 builds. Check the API, not a summary of a store page.
18. **The repo's `docs/MODELS.md` describes the 26.1.2 format and it is WRONG for 1.21.1.** It uses
    `"neoforge:definition_type": "ctm:connected_texture_model"`, which is a newer-NeoForge
    blockstate concept that 21.1.x does not have. The 1.21.1 jar uses the ordinary NeoForge model
    `"loader"` field. The only reliable source was the shipped assets inside the jar itself, which
    include working examples because the mod retextures vanilla glass and obsidian.

**The format, taken from the 1.21.1 jar's own `assets/minecraft/models/block/ctm/glass.json`.**
Three files per block:

1. blockstate → `{"variants": {"": {"model": "<ns>:block/ctm/<block>"}}}`
2. `models/block/ctm/<block>.json` → `model_location`, `connected_faces: ["all"]`,
   `variant: {block, kind}`, `"loader": "ctm:connected_texture_model"`
3. the model `model_location` points at, holding only texture slots.

For `kind: "standard"` the slots are `standard_none` (the lone-block texture), plus
`standard_cornerless`, `standard_vertical`, `standard_horizontal`, `standard_corner`.

**Tiles are full 16x16 face images, not quadrants**, and the library samples a quadrant of the
appropriate tile per quadrant of a face. Read straight off CTMLib's reference tiles: `cornerless`
is blank, `vertical` has lines top and bottom, `horizontal` has lines left and right, `corner` has
single pixels in the corners. The `glass_16x_test` model supplies four separate PNGs directly, so
**no `atlases/blocks.json` unstitching is needed** — that is only for packing tiles into one sheet.

Our tiles are generated by `tools/gen_textures.py`, and every tile of a material is **seeded from
the base name rather than its own**. The library mixes quadrants from different tiles on one face,
so per-tile noise would draw a visible seam down the middle of a block.

**Kept optional, which took a little design.** A model naming an unregistered loader does not
degrade — it fails, and the block becomes the missing-model cube. So the connected models live in a
resource pack bundled inside the jar at `resources/resourcepacks/ctm`, and
`compat/ctm/CtmResourcePack` adds it from `AddPackFindersEvent` **only when
`ModList.get().isLoaded("ctm")`**, `alwaysActive` so nobody has to tick a pack by hand. The mod's
own assets keep the plain cube models, so without CTMLib everything still works.

Gradle: `localRuntime "maven.modrinth:ctmlib:${ctm_version}"` against
`https://api.modrinth.com/maven`, wrapped in `exclusiveContent` so only `maven.modrinth` resolves
there. Deliberately **not** `compileOnly` — we use none of its Java API, only its model loader from
JSON, and `localRuntime` keeps it out of our published dependencies.

**Verified** on `runServer` + `runClientAutoJoin`: `CTM 1.21.1.2 (ctm)` loads in the dev runtime;
the client logs `CTMLib found — connected textures enabled.`; and there are **no** unknown-loader,
model-parse or missing-texture errors, which is what says the loader accepted our models. The built
jar keeps the plain `blockstates/` and `models/block/` for both blocks and quarantines the connected
versions under `resourcepacks/ctm/`, so the no-CTMLib path is intact by construction.

**Not verified:** how the borders actually look across a group. Needs eyes — the 3x3 bulkhead wall
and the 2x2 viewport in the showcase at `z=48` are there for exactly that.

### 2026-11-28 — seamless connected textures, a 3D hull frame

Owner feedback after seeing CTM in game: walls perfect; bulkhead better but still read as separate
blocks; viewport did not tile; the frame went flat once connected.

**Connected textures need everything block-shaped in the border, nothing in the interior.** The
first CTM tiles only dropped the hazard dashes; the lip, recessed panel and rivets stayed in every
tile, so a wall still read as a grid. Now the bulkhead is a plain grained plate, and the lip,
hazard dashes, groove and rivets all live in one edge band that a tile drops wherever the block
continues. Result: a group is one plate framed once around its outside. Rule for any future CTM
block: if it marks a block boundary, it belongs to the band.

**The viewport problem was the art, not the wiring.** Each tile carried the same centred impact web,
so a wall repeated one crack per block — a grid of separately broken windows. The cracks are now two
sparse fractures that wrap around the tile edges, so they join the same line in the next block and
run across the whole window. Also added `render_type: translucent` to the CTM viewport model; the
loader-level JSON is where NeoForge reads it, and without it the connected viewport would render
solid.

**Checked the tiles before going in game** with a scratchpad script that assembles a 3x3 group the
way CTM does (per quadrant: both orthogonals + diagonal → cornerless, both without diagonal →
corner, one → vertical/horizontal, neither → the lone texture). That is what caught the repeated
crack stamp.

**The hull frame is now real geometry.** A vanilla pane is a 2px-thick plane with the lattice
painted on, so cross-bars have no top and a connected run looks flat; only the centre post was
genuinely 3D. Built in datagen from boxes instead: centre post, an outer rib at each quarter
(z 2-4, 12-14), two cross-bars (y 3-5, 11-13), every box with all six faces. Still the pane
multipart blockstate, so connections are vanilla's; the "noside" parts are empty because a solid
post needs no filler. `HullFrameBlock`'s vertical-cap override stays — a rib top over a lone post
above is exposed, and vanilla would cull it.

Gotcha:

19. **`op list` is not a listing command** — it made a player named "list" an operator. Undone
    with `deop list`. To see operators, read `run/ops.json`.

**Verified:** client loads with no model, texture or loader errors; CTMLib active. `Dev` is an
operator: the UUID in `ops.json` matches the one in `usercache.json` and `playerdata`.

**Not verified:** how any of this looks — needs eyes on the showcase.

### 2026-11-28 — M1b: real terrain ✅ (M1 complete)

**Blocks:** `regolith` (surface; shovel; does **not** fall — a sand-like block would drop on you when
you seal a pit with it), `rust_stone` (pickaxe; drops `rust_cobblestone`, Silk Touch keeps it),
`rust_cobblestone`.

**Worldgen, all authored — nothing copied from vanilla's noise settings:**

- `worldgen/noise/{hills,mesas,roughness}.json` — our own noise parameters.
- `worldgen/density_function/surface_offset.json` — the surface height, as a `flat_cache` of:
  `0.35 * hills` (rolling, about ±11 blocks) + `clamp(5 * (mesas - 0.25), 0, 0.55)` (flat-topped
  plateaus up to ~17 blocks, with sheer sides where the clamp kicks in) + `0.05 * roughness`.
- `worldgen/noise_settings/the_red_planet.json` — `y_clamped_gradient` from 4 at y=-64 to -8 at
  y=320, which is zero at y=64 and falls 1/32 per block, so an offset of 1.0 is 32 blocks; plus
  `surface_offset`. `final_density` wraps it in `interpolated`. Every router field not needed is
  `0.0`. `default_fluid` is air and `sea_level` -64: no oceans, no water anywhere.
- Surface rule: bedrock gradient at the floor, then `stone_depth` floor offset 2 → regolith three
  deep. Rule applies only to upward faces, so mesa cliffs show bare rust stone strata.
- Dimension generator switched from `flat` to `noise` with a fixed `red_plains` biome source.

Codec facts confirmed from source first: `NoiseGeneratorSettings` requires `spawn_target` (an empty
list is fine); `NoiseRouter` has exactly 15 fields; `clamp` is `{input, min, max}`; noise parameters
use camelCase `firstOctave` while everything else is snake_case.

**Old dev world moved, not deleted:** `run/world` → `run/world-flat-backup`. Existing chunks never
regenerate, so the flat Red Planet would have stayed flat. The previous showcase is in the backup.

**Verified** on a fresh world over RCON:

- No worldgen or registry errors at world creation.
- Surface heights on a 5x5 grid spaced 64 blocks: 59 to 90, so rolling ground with mesas, not flat.
- At (0,0): regolith y77-79, rust stone from 76 down, bedrock at -64, air above. No water in a
  16x31x16 sample.
- The player starts at (0, 80, 0) on a mesa top: regolith underfoot, air at feet and head.
- The opening move works on real terrain: an open pit is not sealed; capping it with regolith seals
  it, and the regolith stays where it was placed.
- Client loads the new blocks with no model or texture errors.

**Progression gap to settle in M2:** the planet has no wood, so there is no way to make a pickaxe for
rust stone. Regolith digs by hand, which is enough to survive the opening, but tools have to come
from the wreck — the spec's `supply_locker` loot is the natural place.

**Not done:** craters (would need a density term beyond add/clamp — a good later pass), ores (M3).

### 2026-11-28 — M2 slices 1 and 2: crew quarters, supply locker, door airtightness

**`cryo_bunk`** is a `BedBlock` subclass, on purpose: vanilla recognises beds by type when setting
the respawn point, finding a stand-up spot on respawn, and skipping the night, and subclassing keeps
all of it. Two overrides: `getRenderShape` → `MODEL` (a vanilla bed has no block model — it is drawn
by a block entity renderer) and `newBlockEntity` → `null` (that block entity only exists to feed the
renderer). Registered with a `BedItem` so it stacks to one. Loot drops only from the head half.
Model is boxes (frame, padding through both halves, console headboard) built facing north and
rotated by `(facing.toYRot() + 180) % 360`. Note `BedBlock.codec()` is typed `MapCodec<BedBlock>`,
so a subclass cannot narrow it — inherited as is.

**`supply_locker`** is a `BaseEntityBlock` with its own `SupplyLockerBlockEntity`
(`RandomizableContainerBlockEntity`, 27 slots, `ChestMenu.threeRows`), mirroring vanilla's barrel.
It cannot reuse the barrel's block entity type: a type only accepts the blocks it was registered
for. `BaseEntityBlock` defaults to `RenderShape.INVISIBLE` and must be overridden to `MODEL`.
Starter kit in `loot_table/chests/crash_locker.json`: iron pickaxe, iron shovel, 6-10 bread,
16 torches, 16-24 hull plating — this closes the no-wood gap from M1b.

**Airtightness:** an open door counted as a wall, because every block seals. `SealedRoomCheck` now
treats an open `DoorBlock`, `TrapDoorBlock` or `FenceGateBlock` as carrying air. Matched by type, not
by the bare `open` property, since barrels have that property too. A pair of doors is now an
airlock in practice.

Gotchas:

20. **A door's two halves copy each other's state.** Setting `open=true` on one half by command is
    reverted by the other on the shape update and reports "Could not set the block" — so a test that
    flips a door that way silently tests nothing. Clear both halves, then place the upper half first.
21. Breaking a block by command needs `setblock ... air destroy` to run drops; plain `setblock` to
    air does not spill a container's contents.

**Verified** on `runServer` + `runClientAutoJoin`:

- Locker with a `LootTable` keeps it unrolled (read back with `data get block`); `loot insert`
  fills it with the full kit; breaking it spills all six stacks.
- Bunk places as two halves; breaking the head takes the foot with it; it drops exactly one bunk.
- Inside a sealed hull box, with the state asserted each time: door closed → sealed, open → not
  sealed; fence gate the same; trapdoor the same.
- Client loads both blocks with no model or texture errors.

**Not verified:** sleeping in the bunk and respawning at it — there is no way to right-click a block
over RCON. It relies on vanilla's own `BedBlock` code paths, but it wants a real test by hand.

### 2026-11-28 — M2 slice 3: oxygen generator, RTG, and the power system

Owner decisions: a sealed room with no oxygen source **leaks slowly** (rather than holding or
staying breathable), and the generator runs on **FE with a starter power source**.

**Three room states** (`habitat/RoomState`): OPEN drains 1/tick; SEALED leaks 1 per
`SEALED_LEAK_INTERVAL` (4) ticks, so a full tank lasts 16 minutes instead of 4; PRESSURISED refills
4/tick. `SealedRoomCheck.check` returns the state. It notices a generator for free: the fill already
reads every wall block, and a wall block that `OxygenGeneratorBlock.isRunning` marks the room
supplied. The generator carries `active` on its block state precisely so this needs no block entity
lookup — and it doubles as the light source and the lit front texture.

**Starter source is a salvaged RTG, not a fuel cell** — a deviation from the option text, explained
to the owner: a finite fuel cell with nothing to refuel it until M4 is a dead end. An RTG gives
`RTG_OUTPUT_PER_TICK` (10) forever, sized to exactly one generator's draw (10), so it keeps one room
alive and no more. That gives M4 solar a clear job, and an RTG is also what survives a dust storm.

**Power is NeoForge's `Capabilities.EnergyStorage`**, registered for both block entities in
`power/RedPlanetCapabilities`. That registration *is* the Mekanism/Powah/Thermal integration.
`power/MachineEnergy` extends `EnergyStorage` with a change callback (a foreign cable calls
`receiveEnergy` directly, and without the hook the block entity is never marked dirty), plus
`generate`/`consume` for a machine's own production and use, which must ignore the
`maxReceive`/`maxExtract` limits that apply to other blocks. The RTG pushes to any neighbour that
answers the capability; it takes nothing in.

Payload now carries the room state; `PROTOCOL_VERSION` bumped to 2 so a mismatched client is
refused at login. HUD shows "O₂ N% · Sealed, leaking" / "· Pressurised". `/redplanet sealed` reports
all three. Starter kit gains one generator and one RTG; there are no recipes until the M3 fabricator.

**Verified** on `runServer` + `runClientAutoJoin`, inside a sealed hull box:

- No generator → SEALED. Unpowered generator in the wall → still SEALED, `active=false`.
- RTG placed against it → generator `active=true`, room PRESSURISED; oxygen rose 1000 → 1201 →
  1601 over ~8 s (≈4/tick). Stored energy: RTG 0, generator 10 — one RTG exactly feeds one generator.
- RTG removed → generator `active=false`, back to SEALED. Over ~10 s: sealed lost 50 (the designed
  1 per 4 ticks); with the door open, 187 (≈1/tick, a little under because the room state is cached
  for a second).
- Client loads both machines with no model or texture errors.

**Not verified:** Mekanism actually trading power with these blocks — it is not in the dev runtime.
The capability is the standard one, but it is untested against a real foreign cable.

**Still owed from earlier promises:** Jade/WTHIT tooltips (power, active, room supplied) and JEI
pages were promised "as each machine ships". These are the first machines. Next.

### 2026-11-28 — Jade and WTHIT tooltips

APIs read with `javap` from the real 1.21.1 NeoForge jars (Jade 15.10.6, WTHIT neo-12.10.3), not
from docs — after CTMLib's docs turned out to describe a different version.

**Both mods already draw our power bar.** Jade ships `snownee.jade.addon.universal.EnergyStorageProvider`
and WTHIT `mcp.mobius.waila.plugin.neo.provider.EnergyCapabilityProvider`, each reading NeoForge's
energy capability on any block. Ours expose it, so power needs no code. The plugins add only what the
bar cannot say — generator running/idle, RTG output — read from block state, so there is no server
data channel at all.

- Text lives in `compat/MachineTooltips` with no foreign imports; each plugin is a thin adapter.
- **Jade:** `compat/jade/RedPlanetJadePlugin`, `@WailaPlugin`, `registerClient` →
  `registerBlockComponent`. Discovered by Jade scanning mods for the annotation.
- **WTHIT:** `compat/wthit/RedPlanetWthitPlugin implements IWailaClientPlugin`, `registrar.body(...)`.
  Discovered via `waila_plugins.json` at the jar root, format
  `{"<id>": {"entrypoints": {"client": "<class>"}, "side": "*", "required": [...]}}` — a client-only
  entrypoint with no `common` is accepted.
- Gradle: both `compileOnly` against Modrinth Maven; one at a time in `localRuntime`, chosen by
  `tooltipMod` in `gradle.properties` (`jade` default, `wthit`, `none`; override with
  `-PtooltipMod=wthit`). One at a time because a player has one or the other, and both would print
  every line twice. WTHIT needs Bad Packets (`ftdbN0KK`) at runtime.

**Verified**, three runs:

- Jade: `Loaded plugin from com.redplanet.compat.jade.RedPlanetJadePlugin`, no errors.
- WTHIT: `[WTHIT] Initializing client plugin redplanet:machines at com.redplanet.compat.wthit.RedPlanetWthitPlugin`, no errors.
- Neither: client joins with no `NoClassDefFoundError` or any error; the plugin classes are never
  loaded. This is the check that makes "optional" true.
- The jar contains our plugins and `waila_plugins.json` and no Jade or WTHIT code.

**Not verified:** the tooltip text as rendered — needs eyes. A powered generator, an idle one and an
RTG are placed next to spawn at around (3-7, 81, 3) for that.

### 2026-11-28 — the crash site

`worldgen/CrashSite` builds the wreck in code, not from a structure NBT: readable, tunable, no
binary asset, and it fits itself to the terrain. `worldgen/CrashSiteData` (SavedData on the Red
Planet dimension, `redplanet_crash_site`) records where it is and how many lockers have gone out.

**One wreck per world, one locker per crew member.** The first arrival builds it at (0, surface, 0);
every arrival, including the first, gets a fresh supply locker in the next of eight slots along the
cabin wall, with the loot table rolled on first open. A single shared locker would let the first
player take everyone's kit.

Layout (origin at floor level, fore +X): shell x -6..6, y 0..5, z -3..3; cabin x -5..5, y 1..4,
z -2..2, ~220 air. Reinforced bulkhead ring amidships, scorch heavier aft. **Breaches:** a 2x2 patch
of torn plating aft and one cracked pane in a glass viewport fore. Iron door in the +Z wall with a
polished-blackstone button either side, both on the wall block beside the door. Two cryo bunks aft.
Outside: a scorched elliptical crater, a skid trail aft with slag and debris (kept 10+ blocks off the
hull so nothing plugs the aft breach), regolith fill under the hull on uneven ground, and the
columns outside both breaches cleared to the sky — on a slope a buried breach would leak into rock
and seal itself.

`StartingWorld` now lands arrivals at the cabin floor (-1, 1, 0) and forces the respawn point there;
its respawn safety net returns people to the wreck if it exists. Admin commands:
`/redplanet crashsite build` (at the command position, replacing the record) and
`/redplanet crashsite locker`.

Two placement details: blocks are set with `UPDATE_CLIENTS` only, so the half-built hull does not
ripple updates; and the door's upper half is placed before the lower, so the lower's placement does
not make the upper re-check a partner that is not there yet.

**Verified** in a fresh world, first arrival over `runClientAutoJoin`:

- `Crash site built at (0, 66, 0)`, `Dev wakes in the wreck at (-1, 67, 0)`; no tick-lag warning.
- Locker present with its loot table unrolled; both bunks, the door (closed) and both buttons in
  place; both breaches in place.
- The opening loop, step by step: cabin starts OPEN; patching the aft breach alone leaves it OPEN
  (the viewport still leaks); replacing the cracked pane makes it SEALED; generator in the wall with
  the RTG behind makes it PRESSURISED.
- Respawn point: `SpawnDimension` the Red Planet, (-1, 67, 0), `SpawnForced` true.
- `/redplanet crashsite locker` places a second locker in the next slot with its own loot table.

That test world had its breaches patched, so it was moved to `run/world-crashsite-test`; the next
`runServer` starts a fresh world with the opening intact.

**Not verified by hand:** waking at night in the cabin, the buttons opening the door, sleeping in a
bunk. All vanilla behaviour, but worth a playthrough.

### 2026-11-29 — M3 decisions, ores, and a real-session bug in the crash site

**M3 owner decisions.** Power: the fabricator draws a little *more* than the oxygen generator, so
the first craft means switching the generator off to bank power in the RTG's or fabricator's buffer;
cheap basic solar panels come forward from M4 so that phase is short (M4 keeps storms and night
penalties). Wood: grow trees in the bio dome from a sapling in the kit.

M3 slices: (1) ores and titanium, (2) generator on/off + fabricator with GUI, recipe type and JEI,
(3) basic solar panel, (4) bio dome.

**Slice 1 — ores.** `hematite_ore` (drops vanilla raw iron; `c:ores/iron`), `ilmenite_ore` (drops
`raw_titanium`; `c:ores/titanium`; iron tool), `permafrost` (drops ice — water, since ice melts on
breaking anywhere not ultrawarm). Items `raw_titanium`, `titanium_ingot` (new `item/RedPlanetItems`)
with `c:raw_materials/titanium` and `c:ingots/titanium` — the shared namespace, so other mods'
titanium recipes and ore processing accept ours. Item tags copy block tags (`RedPlanetItemTags`).
Vanilla smelting/blasting recipes for raw titanium. Worldgen: configured + placed `minecraft:ore`
features targeting rust stone; the biome's `features` list now has the three in step 6
(underground ores). Ore textures redrawn once: dark red on red rock was invisible; hematite is now
steel-grey nodules with a red streak (how real hematite looks), ilmenite black with silver.

Measured over four freshly generated chunks: hematite 284, ilmenite 58, permafrost 328.

**Gotcha 22 — a player can be "arrived" in a world with no wreck.** Found in the owner's own
`run/world`: a dedicated session where they joined, the wreck was built, they disconnected after
~4.5 minutes, and the server process was then killed (closing the terminal — the Gradle window does
not take console input, so `stop` could not be typed). The log just ends: no "Stopping the server",
and it never reached the first 5-minute autosave. **Player data is written at logout; the world is
not.** So the player came back flagged as arrived, onto terrain where the wreck never reached disk,
with no locker and nothing that would ever build one. Fixed twice over:

- `CrashSite.build` now calls `level.save(null, false, false)` straight away. Verified: the
  `redplanet_crash_site.dat` record is on disk before any stop.
- `StartingWorld` marks each player on login and, on their first tick, if they have arrived but the
  world has no wreck, rebuilds it, gives them a locker and moves them into the cabin. Verified on a
  **copy** of the owner's broken world: "Dev had arrived but this world has no wreck ... Rebuilt it",
  Dev in the cabin, cabin breached, locker present. The owner's own `run/world` was not touched and
  will heal itself on their next login.

Lesson for dev sessions: stop the server with `./tools/console.ps1` → `stop`, not by closing it.

**Not verified yet:** the ore textures in game; mining them and the drops; Fortune. Next slice will
exercise the drops through the fabricator anyway.

### 2026-11-29 — M3 slice 2: the fabricator, and the generator's off switch

**Oxygen generator switch.** New `enabled` block state (default true, so generators in existing
worlds load switched on). Empty-handed use flips it, with a click sound and an action-bar line. Off,
it draws nothing — so an RTG beside it banks power — and `active` drops at once, so the room starts
leaking on the next seal check. Tooltip says "Switched off".

**Fabricator** (`machine/fabricator/`). 4 input slots (order-free), 1 output, 8000 FE buffer, draws
15 FE/t while working — more than an RTG's 10, as the owner asked, so the first craft means
switching the generator off. Work only advances on ticks it can pay for; out of power, progress is
held. Recipe type `redplanet:fabricating` (data-driven JSON, NeoForge `SizedIngredient` so tags and
counts work, optional `time`). Exposes FE and items (`Capabilities.ItemHandler.BLOCK`: inputs in,
output out) to other mods. Screen drawn from fills in the ship palette, no texture yet. Starter kit
now includes one.

Recipes (fabricator replaces the furnace — no fuel on this world): raw iron → iron ingot; raw
titanium → titanium ingot; 2 regolith → glass; rust cobblestone → rust stone; iron + 2 rust
cobblestone → 4 hull plating; fabricator; oxygen generator. The RTG stays salvage-only on purpose:
more power has to come from solar (slice 3).

**JEI** (`compat/jei`, `@JeiPlugin`): "Fabricating" category with the 2x2 inputs, an arrow timed to
the craft, the time and total FE; the fabricator as catalyst; a click area on the screen's progress
bar. JEI 19.76.1.484 from maven.blamejared.com, `compileOnly` API + `localRuntime` mod
(`-PwithJei=false` to drop it). **Gotcha 23:** JEI's runtime pulls `net.mezzdev.config` from the same
Maven; with an `exclusiveContent` filter that group must be listed too or `runData`/runs fail to
resolve.

**Verified** in a throwaway world (`world-fab-test`, deleted after), by RCON:

- Smelting: 3 raw iron with 8000 FE → ingots at exactly 15 FE/tick.
- Stall: 1000 FE on a 2400 FE craft stopped at progress 66 with 10 FE left; given power, it finished
  spending 1410 FE = the 94 ticks remaining. Progress held, not reset.
- Multi-ingredient, items scattered across slots 0/1/3: built a fabricator, consumed exactly 6 iron,
  2 titanium, 4 plating and 6000 FE.
- Hopper above: 4 regolith → 2 glass (item capability works).
- Generator off beside an RTG: banked a full 2000 FE, stayed inactive; the switched-on one runs.
- Kit loot rolls 8 stacks; JEI logs "7 fabricator recipes"; category, catalyst and click area
  registered with no errors; Jade plugin loads.

**Not verified (owner to look):** the screen itself — layout, slot alignment, progress and power
bars, tooltips; JEI's page for a recipe; the generator's switch by hand; fabricator textures.

### 2026-11-29 — M3 slice 3: basic solar panel; two fixes from the owner's issues.md

**Basic solar panel** (`machine/SolarPanelBlock`, `SolarPanelBlockEntity`). A 4-pixel-high slab of
cells. Peak 8 FE/t, 1000 FE buffer, pushes to neighbours like the RTG (that loop is now shared,
`power/EnergyPush`). Output = peak × (11 − sky darkness) / 11, read from the level's sky darkness,
which vanilla recomputes on the server each tick from time of day and weather — so M4's storms can
darken panels by darkening the sky. Needs open sky above (`canSeeSky`), re-checked once a second
per panel, staggered by position. `generating` block state for the Jade/WTHIT line. Fabricator recipe:
2 glass + 1 iron, 80 ticks — so a first panel from raw materials (4 regolith, 1 raw iron) is ~5400
FE of fabricator work, which a full fabricator buffer covers with the generator off. Two panels
beside the RTG cover the generator and the fabricator together at midday.

Measured: 8.00 FE/t at noon (480 FE / 60 ticks), 5.60 at time 12300, 0 at midnight; 0 and
`generating=false` with a block two above it; a fabricator fed by one panel alone smelted iron.

**From `issues.md`:**

- *Sleeping does not advance to day.* **Gotcha 24:** every non-overworld dimension reads the
  overworld's clock through `DerivedLevelData`, whose `setDayTime` is a no-op. Vanilla's sleep skip
  runs on the Red Planet, wakes everyone, and silently fails to move time. `environment/PlanetClock`
  listens to `SleepFinishedTimeEvent` (lowest priority, so other mods' wake time is kept) and applies
  it to the overworld clock. Not verified by hand yet — needs a player in a bed.
- *Cracked viewport shows internal faces.* Now a `TransparentBlock` (vanilla glass's class), which
  skips the face between two of the same block. Not verified visually yet.
- Left for later: the generator glowing yellow when powered but its room is not sealed (needs the
  generator to run its own room check), and a better-looking ship.

Also: JEI's `addAnimatedRecipeArrow(int)` is marked for removal; using `addAnimatedRecipeArrowWidget`.

### 2026-11-29 — M3 slice 4: the bio dome

**Growth gate** (`farming/DomeGrowth`). On the Red Planet, plants grow only in a pressurised room.
Three hooks, all server-side: `CropGrowEvent.Pre` (crops, stems, cactus, cane… on random ticks →
`DO_NOT_GROW`), `BlockGrowFeatureEvent` (sapling → tree, huge mushrooms/fungi → cancelled), and
`BonemealEvent` (bone meal skips both; `setSuccessful(false)`, so none is used up). Other mods'
crops that fire the standard events are gated for free. Answers are cached per position for 100
ticks (cleared on server stop, since game time restarts with the next world in the same JVM).
A sapling still advances its own stage 0→1 outside (vanilla does that without an event); it just
never becomes a tree.

**Room check from a block** (`SealedRoomCheck.checkAround`). The flood fill now takes any set of
start cells; a block seeds all six neighbours as one fill, so a plant touching two spaces counts as
open if either is. The player check is the same fill from eye and feet.

**Habitat soil** (`block/HabitatSoilBlock`). In `minecraft:dirt` (saplings and most plants accept
it); a hoe tills it to vanilla farmland. Regolith is not dirt, so the planet's own ground stays
barren. Fabricator: 2 regolith + 1 ice → 2 soil. Water comes from permafrost's ice: break ice placed
on a solid block and it melts into a source (the dimension is not ultrawarm). Also a fabricator
iron hoe (2 iron — the vanilla recipe needs sticks).

**Kit** now: + iron hoe, 2 oak saplings, 6–10 wheat seeds, 6–8 bone meal (12 stacks). Trees are the
route to wood, and wood unlocks vanilla crafting (table, composter → sustainable bone meal).

**Gotcha 25 — random ticks need a nearby non-spectator player.** `ServerChunkCache.tickChunks`
random-ticks a chunk only if a player is close enough for spawning (spectators excluded) or the
chunk has a NeoForge *ticking* forced ticket. Vanilla `/forceload` does not count. The first two
test runs (forceload only, then Dev in spectator) showed nothing growing anywhere, including the
ungated sapling stage — that was the tell.

**Verified** (throwaway `world-dome-test`, deleted after; Dev in survival beside the plots,
`randomTickSpeed 400`): inside a hull room with a running generator, wheat reached age 7 and the
oak sapling became a tree; the identical open-sky plot stayed at wheat age 0 and sapling stage 1.
A dispenser of bone meal at the outdoor wheat: no growth, nothing consumed; inside the dome: age
0→2, one consumed. Kit rolls 12 stacks; 1302 recipes load (+3), no parse errors.

**Not verified (owner):** tilling soil with the hoe by hand, the soil texture, and a real dome build
from the kit start to a first harvest.

**M3 status:** all four slices in. Remaining from issues.md: generator yellow when powered but its
room is not sealed; a better-looking ship.

### 2026-11-29 — Generator glows yellow when it has no sealed room (issues.md)

New `leaking` block state on the oxygen generator, with an amber-vent front model and a Jade/WTHIT
line ("Running, but no sealed room — the air is venting out"). While running, the generator re-asks
every 40 ticks (staggered by position; immediately when it starts) whether any space it touches is
a sealed room, via a new `SealedRoomCheck.checkFrom(level, cell)`. Each side is filled separately:
a generator set into a wall touches the room and the outdoors, and one combined fill would always
escape outside. An outdoor side stops at its first cell, so this is cheap. It still draws power
while leaking — the yellow is the warning that the power is being wasted.

Verified over RCON: a generator in the open → `leaking=true`; one set into a sealed hull box's wall
→ `leaking=false`; a hole punched in the roof → `true` within 4 s; patched → `false` again.
Colour not checked by eye.

### 2026-11-29 — M4: dust storms

**Cycle** (`weather/DustStorm`, SavedData `redplanet_dust_storm` on the planet). Calm → rising →
raging → fading → calm, counted down in `LevelTickEvent` on the planet only. A new world's first
calm is 4 in-game days; then 2–4 days calm, 1 min rise, 3–5 min raging, 1 min fade (all in
`Tuning`). `intensity()` 0→1→0 over the ramps; everything reads that one number. Not vanilla rain:
non-overworld dimensions share the overworld's weather, so the planet would storm whenever it
rained at home. Chat warning to everyone on the planet when one rolls in and when it passes.
`/redplanet storm status|start|full|end|clear`.

**Effects.**
- Solar: × (1 − 0.75·intensity), on top of the sun curve. The RTG is untouched — its whole point.
- Oxygen: in an OPEN room, eyes under open sky (`canSeeSky`, sky-light based), storm ≥ 0.5 → one
  extra unit every 2 ticks = 1.5× drain. A pressurised dome under glass is unaffected.
- Client (`client/StormEffects`, `ClientStormState`): fog closes in to ~22 blocks and tints toward
  the ground's colour, lit by the sky (dark brown at night); wind-blown dust particles only where
  the sky is open; all at 30% inside a sealed room. Intensity synced by `StormSyncPayload` (protocol
  "3") once a second while ramping, on each phase change, and on login/respawn/arrival; the client
  eases toward it so the fog never steps. Respects the particle setting.

**Verified** (throwaway `world-storm-test`, deleted after; Dev joined): new world CALM with 95k
ticks left; calm at noon 8.00 FE/t and 80 oxygen over 80 ticks; full storm 2.00 FE/t and 120 over 80
ticks (1.5×); `start` → RISING at 0.08 after 100 of 1200 ticks; the client printed the "rolling in"
message with no errors; stopped mid-storm, restarted: RAGING, 5015 ticks left.

**Not verified (owner, by eye):** the fog, its colour by day and night, the dust particles, and
how it all feels from inside a habitat. Tuning knobs are `STORM_*` in `Tuning` and the constants
at the top of `StormEffects`.

**Night** needed nothing new: solar already falls to 0, and sleeping skips it. Candidates if night
should bite harder: colder nights costing extra oxygen outside, or darker ambient light.

### 2026-11-29 — Generator red without power; hematite more common; a pickaxe without sticks (issues.md)

**Generator, no power → red.** No new property: switched on (`ENABLED`) but not running (`ACTIVE`)
can only mean it is short of power, so the blockstate maps that to a new
`oxygen_generator_unpowered` model with red vents. The face now reads: dark = off, red = no power,
blue = running, yellow = running with no sealed room. Note a freshly placed generator shows red until
something feeds it, which is true.

**Hematite.** Was 14 veins/chunk, uniform from the world bottom (−64) to y 100, so ~0.6 ore blocks per
layer per chunk at best, and a 240-block strip mine at y≈46 found none. Now 28 veins, trapezoid
(triangle) −24..104 peaking at y 40. Measured in a fresh world: ~158 hematite per chunk in −24..103,
~70 per chunk in y 30–62 (≈2 per layer, ~3× before).

**Iron pickaxe in the fabricator (3 iron ingots, no sticks).** There is no wood on the planet until a
dome grows a tree, so when the kit's iron pickaxe wore out there was no way to make another: a soft
lock. Same reasoning as the hoe recipe.

**Verified** (throwaway `world-ore-test`, deleted after) over RCON: a generator alone →
`enabled=true,active=false` (the red state); RTG beside it → `active=true`; ore counts above;
1303 recipes load (+1), no parse errors. **Not verified by eye:** the red texture in game.

**Not fixed: cracked viewport internal faces.** Looked at CTMLib 1.21.1.2's baked model: its quads
keep a cullface (computed from the element bounds, full cube by default) and `TransparentBlock`
skips the face between two viewports, so viewport-to-viewport faces should be culled. Needs a look in
game to see which faces show — e.g. against vanilla glass, which only culls against itself.

### 2026-11-29 — The pickaxe soft lock, properly (issues.md)

Second playtest (`New World (3)`, built with the denser hematite): a full pickaxe at y≈40, still no
iron. Measured in a copy of that world: hematite is ~1.2% of the stone at y 36–44, as designed — but a
125-block tunnel only passes 2–3 veins, so finding none happens about 1 time in 10. The ore texture
reads fine against rust stone. More ore cannot make this impossible; it only makes it rarer. And the
real lock is a loop: iron only comes from ore, ore needs a pickaxe, a pickaxe needs iron.

**Fix: iron without a pickaxe.** Fabricator recipes (owner's ratio, a stack per iron):
- 64 regolith → 1 raw iron. Regolith drops by **hand**, so this can never run dry: the guaranteed way
  out. Also true to the planet — the dust is iron oxide, and magnetic.
- 64 rust cobblestone → 1 raw iron. A worn-out pickaxe leaves ~250 cobble = 3 raw iron = a new pick.
- With the 3-ingot pickaxe recipe from earlier, the chain is closed.

Deterministic rather than the 1-in-64 sifting chance from issues.md, on purpose: at 1/64, the ~250
cobble from a broken pick gives fewer than the 3 iron a pickaxe needs about a quarter of the time.

**Fabricator recipe choice.** A full stack now matches two recipes (regolith → glass and → raw iron;
cobble → rust stone and → raw iron), and `getRecipeFor` returns whichever it meets first. The
fabricator now takes the matching recipe that consumes the most items (`totalItems()`). So a full
stack is sifted, anything less is made into glass/stone. Gotcha: a hopper feeding one item at a time
will always make the small recipe.

**Verified** (throwaway `world-sift-test`, deleted after; slots set with `data merge block`, since
`item replace` cannot reach an ItemStackHandler): 64 regolith → 1 raw iron; 64 cobble → 1 raw iron;
10 regolith → 3 glass, 4 left; 63 cobble → rust stone one at a time; 3 iron ingots → iron pickaxe.
1305 recipes, no parse errors.

### 2026-11-29 — The recycler (replaces the fabricator "sifting" recipes above)

Owner: the stack-to-iron fabricator recipes collided with regolith → glass and cobble → rust stone;
make it its own machine, and price regolith at 4x rust cobblestone. Those recipes and the "largest
recipe wins" selection are gone; the fabricator is back to `getRecipeFor`. The 3-ingot iron pickaxe
stays.

**Recycler** (`machine/recycler`). One input, one output, FE, a fill meter. Grinds one item every
`RECYCLER_TICKS_PER_ITEM` (8) ticks at `RECYCLER_COST_PER_TICK` (4 FE/t) — cheap enough for one RTG.
Each item adds `1/count` of its recipe's result to the meter; a full meter emits one result. The
batch never sits in a slot, so a recipe can ask for more than a stack:
- 128 regolith → 1 raw iron (~51 s, 4096 FE). Regolith drops by hand: the guaranteed way out.
- 32 rust cobblestone → 1 raw iron (~13 s, 1024 FE).

Meter resolution is `PARTS_PER_OUTPUT = 40320` (8!), so 1/128 and 1/32 are exact and inputs with the
same result mix freely. An input with a *different* result waits until the meter is empty. Breaking
the machine loses a partial meter. New recipe type `redplanet:recycling` {ingredient, count (1–40320),
result}; JEI category (shows the full batch, e.g. "128"), catalyst and click area; Jade/WTHIT line;
screen with the meter under the arrow (tooltip "Next output: N%").

**Getting one:** in the crash locker kit (13 stacks now) — it has to be, or it cannot rescue a player
whose pick broke before they found iron. More from the fabricator: 4 iron + 2 hull plating.

**Verified** (throwaway `world-recycler-test`, deleted after; inputs via `data merge block`):
64 regolith → meter 20160 (exactly half), +64 → 1 raw iron, meter 0; 32 cobble → 1 raw iron; 32
regolith (10080) + 24 cobble → 1 raw iron, meter 0; 32 cobble fed by a hopper → 1 raw iron; fabricator
with 64 regolith now only makes glass; kit loot rolls the recycler; 1306 recipes, no parse errors.
**Not verified:** the screen, JEI page and textures by eye.

### 2026-11-29 — The space suit

Owner's design: a suit with iron armor's durability; the chest piece holds one O2 tank that keeps
your own air topped up; the HUD bar shows your own air; ~30 s of air without a suit, the old 4 min
with a suit and a full tank; pieces never break, they become broken (Tinkers-style); a broken piece
doubles the suit's consumption; the tank needs the whole suit; you wake in the full suit with a full
tank and a broken helmet (so 2 min), and the locker has a suit repair kit.

**Air.** `PLAYER_MAX_OXYGEN = 600` (30 s, the bar). `SUIT_TANK_CAPACITY = 4800` (4 min). Each tick
the room sets a cost (open 1, +1 in a storm; sealed 1 every 4 ticks; pressurised 0). With all four
pieces worn and air in the tank, the tank pays the cost — x2 if any piece is broken — and also tops
your own air up at the refill rate; otherwise your own air pays at the plain rate (a broken piece
does not double the no-suit rate). In a pressurised room your air refills and a worn tank refills at
4/tick (a minute), suit complete or not. Overworld/creative never touch the tank.

**Tank storage.** The fill lives on the chest piece (`redplanet:installed_tank`; the tank item has
`redplanet:tank_oxygen`). Changing a worn item resends equipment to every nearby player, so tank use
accumulates in `PlayerOxygen.tankDebt` and is written once a second. Fitting/removing works like a
bundle: right-click the chest piece with a tank / with an empty cursor.

**Never breaks.** `SpaceSuitItem.damageItem` caps damage at max-1 = broken. Broken: no armor
(`getDefaultAttributeModifiers(stack)` returns empty), red tooltip, cracked icon via the
`redplanet:broken` item predicate. The repair kit, used while wearing the suit, fully repairs one piece
(broken first, else most worn); it is also the material's anvil repair ingredient.

**Recipes** (fabricator): helmet 5 iron + 2 glass, chest 8 iron, legs 7, boots 4, O2 tank 4 iron +
1 glass (made empty), repair kit 1 iron + 2 hull plating. Kit: + suit repair kit (14 stacks).
Oxygen packet carries tank, tank max and suit flags (protocol "4"). HUD: a thin tank strip under the
bar, label "· Tank N%", grey if the suit is incomplete, red "· suit breached".

**Verified** (throwaway `world-suit-test`, deleted after; `runServer` + `runClientAutoJoin`): Dev wakes
wearing all four pieces, helmet at damage 164/165, tank fitted; armor 13 (iron's 15 minus the broken
helmet); breached suit in the open cabin: tank −2/tick, own air held at 600; helmet repaired: tank
−1.02/tick, armor 15; boots off: tank stops, own air −1/tick. 1312 recipes, no parse errors.

**Not verified:** the test client was closed mid-run, so not yet seen: a tank running dry handing
over to your own air; a tank refilling in a pressurised room; fitting/removing a tank by clicking;
using the repair kit by hand; the HUD, icons and worn suit by eye.

### 2026-11-29 — Fabricator rework: 2x3 materials, a recipe list, and a queue

Owner: "really hard to tell what it's gonna make". The fabricator no longer picks a recipe on its
own. It holds materials in a **2x3 input grid** and has **3 output slots** (stacking first). The
screen lists every recipe the materials can pay for (a 4x3 grid of result icons with a scrollbar and
mouse wheel; tooltip shows ingredients, time/FE and how many the materials cover). Click queues one,
shift-click queues as many as the materials allow. The **queue** (8 lines, up to 64 each, same recipe
merges into the last line) runs head first; click a queue entry to cancel one, shift-click the line.

- `FabricatorPlanner`: shared client/server arithmetic on copies of the inputs. Ingredients count
  **across slots** now (2+2 iron in two slots pays for 4). The list subtracts what the queue already
  needs, so it only offers what can really be made; the server re-checks on every request.
- Materials stay in the inputs until a craft finishes. If the player pulls them out, the head waits
  (status "Missing materials", head cell red) rather than skipping ahead.
- Status in `ContainerData` slot 4: idle / working / missing / output full / no power, shown
  top-right of the screen.
- Client → server: `FabricatorQueuePayload`, `FabricatorCancelPayload` (protocol "5"), checked
  against the open menu's containerId and `stillValid`. Server → client: the queue rides the block
  entity update packet (`getUpdateTag` = queue only; `loadAdditional` reads each key only if present).
- Old saves: a 5-slot inventory (4 inputs + output) is moved into the new layout on load instead of
  letting `ItemStackHandler.deserializeNBT` shrink the handler.
- JEI category is 2x3; its click area is the progress bar under the queue.
- **Behaviour change:** hoppers can still fill the inputs and empty the outputs, but nothing is made
  without a queue — the old "hopper in, glass out" automation no longer crafts by itself.

**Verified** (throwaway `world-fabq-test`, deleted after; `runServer` + `runClientAutoJoin`, inputs set
with `data merge block`, checked with `data get block` and screenshots via `DevControl` below):

- Old save: a 5-slot `{raw iron@0, glass@3, iron ingot@4}` loads as Size 9 with the ingot in output 6.
- Screen opens; 2 raw iron, 3+3 ingots, 3 glass, 4 rust cobble, 4 regolith list exactly the 10
  affordable recipes, sorted by name. 15 recipes scroll by one row on the wheel.
- Clicked ingot ×2 + hull plating: queue `[ingot 2, plating 1]`, ingot leaves the list (raw iron
  reserved). Result: 2 ingots in output 6, 4 plating in output 7, one ingot and 2 cobble taken from
  the inputs, 8000 → 3800 FE = 280 ticks × 15.
- Helmet queued then plating clicked 50 ms later: server refused the plating (helmet had reserved all
  the iron). Clicking the queued helmet cancelled it; nothing consumed, progress 0.
- Glass removed mid-craft → "Missing materials", progress held at 35; outputs filled with dirt →
  "Output full", held at 35; both cleared → helmet finished from 5 iron + 2 glass.
- After the first look: the stalled head's tint was too faint (now a red frame) and "Add materials"
  ran over empty wells (now one recessed panel). Both re-checked by screenshot.

**Not verified:** tooltips (they follow the real mouse, which the harness does not move), shift-click
(reads the real keyboard), hoppers against the new slot layout.

**Dev harness: `client/DevControl`.** The `clientAutoJoin` run sets `-Dredplanet.devcontrol=true`.
The client then reads `run-client-autojoin/devcontrol.txt` twice a second, deletes it and runs one
line per tick: `use` (block under crosshair), `click x y [button]` / `scroll x y amount`
(panel-relative), `shot name` (Minecraft's own screenshot path → `screenshots/`), `close`,
`wait ticks`. Results go to the client log as `[devcontrol]`. This is the scripted harness gotcha 14
asked for; no desktop capture or real input. Aim the player with `tp Dev x y z yaw pitch` — a `facing`
target left the camera level.

### 2026-11-29 — Everything in issues.md and ideas.md

Owner: "take a look at issues and ideas. implement everything". Done, all in one pass.

**Issues.**
- *Ship looks bad.* `CrashSite.exterior()` reshapes the outside without touching the cabin: edge and
  corner cells chamfered with stairs (octagonal section; these cells never border cabin air, since the
  flood fill moves through faces only), a chin and cheeks under the windscreen (nothing above y=1 in
  front of the viewport), two engine nacelles aft with glowing slag nozzles (either side of the aft
  breach, whose columns stay clear), swept slab wings (starboard torn short), a raked tail fin,
  portholes at y=3 both sides, a bent antenna. Stairs, walls and frames are settled with
  `Block.updateFromNeighbourShapes` after placing, since a block placed in one pass never updates
  itself. Only new worlds get it: the wreck is built once.
- *Torn plating drops full size.* Its generated model had no parent, so no display transforms. Parent
  is now `block/block` (same fix for the cryo bunk models, which the bunk item uses).
- *Slag to iron.* Recycler: 4 impact slag → 1 raw iron (`recycling/raw_iron_from_impact_slag.json`).
  Read "iron clump" as raw iron, vanilla's clump of iron; no new item.
- *O2 slot when the suit is worn.* `client/SuitTankSlotOverlay`: with a suit chest piece on, the
  inventory screen grows a tab beside the armor slots (right side while the recipe book is open) with
  the tank slot. Not a real menu slot (the tank is a component on the chest piece), so clicks go to the
  server as `SuitTankSlotPayload` (protocol "6"), handled by `item/SuitTankSlot`: an empty cursor takes
  the tank, a tank on the cursor goes in (swapping), shift-click sends it to the inventory. The tank's
  pending use is flushed first (`OxygenSystem.flushTankNow`). The release after our press is swallowed
  too, so the screen never sees half a click.

**Ideas.**
- *Wrench* (`item/WrenchItem`, 3 iron, 128 durability), tagged `c:tools/wrench` (and that tag in
  `c:tools`). The battery checks the tag, so any mod's wrench repairs it.
- *Glow sticks* (`block/GlowStickBlock` + `.Wall`, on vanilla's torch classes): light 12, glow motes
  instead of flame and smoke, vanilla torch templates for the models. 8 from 1 glass + 1 regolith. The
  kit's 16 torches are now 16 glow sticks. *Powered light:* `machine/LampBlock`, light 15 while it has
  power, 2 FE/t; 1 iron + 2 glass + 2 glow sticks.
- *Cables, and panels sharing power:* `power/PowerNetworks`. Cables and solar panels are conduits;
  touching conduits form one network, cached per level (flood fill, ≤4096), dropped on any neighbour
  change and on every chunk load/unload, and never loading a chunk. Anything else touching it with the
  energy capability is an endpoint. Cables hold nothing: power pushed into one is shared out to the
  endpoints at once, minus the pusher. Panels pool their buffers and the network's first panel
  delivers once a tick. Cable: `power/CableBlock` (a `PipeBlock`; capability registered per block, no
  block entity), 8 from 1 iron.
- *Battery* (`machine/battery`): 40k FE, 100 in/out; the front gives out, the other faces take in.
  Health 100, capacity scales with it, dead at 0. **Overcharge:** unregulated (solar) power offered to
  it while full costs 1 health per 100 such ticks (smoke, a hiss, a red front). Charge and health ride
  on the item (`stored_energy`, `battery_health` components; loot `copy_components`). Wrench: +25
  health per use. Empty-handed use prints its status. 4 iron + 2 titanium + 2 plating.
- *Solar charge controller* (`machine/ChargeController*`): in on five faces, out of the front, a
  regulated push (only what the battery has room for). Solar → controller → battery never overcharges.
  2 iron + 1 titanium + 2 cable.
- *Dusty panels:* `dust` 0–3 on the panel; a level per 2 in-game days under open sky, x27 in a full
  storm (one storm ≈ fully dusty); each level −25% output; use empty-handed or with a brush to clean.
- *Storms wear the suit:* outside, exposed, storm ≥ 0.5: every worn piece takes 1 wear per 120 ticks
  (stops at broken, never destroys it).
- Jade/WTHIT lines for battery condition and overcharge, the controller, the lamp, and panel dust.

**Verified** (throwaway `world-batch-test`, deleted after; `runServer` + `runClientAutoJoin`, RCON and
`DevControl` screenshots):
- New wreck built. Still OPEN, still OPEN with only the aft breach patched, SEALED with both patched.
  Screenshots from fore, aft and side read as a ship.
- RTG → 5 cables → switched-off generator: 1550 FE in ~155 ticks = 10/t. Cable arms connect.
- 3 touching panels → battery 3704 FE, against 1240 from a single panel (3.0x).
- Full battery under 3 panels: health 99 and `overcharging=true` after ~155 ticks; capacity fell to
  39600 with it. Behind a controller: health 100, controller buffer full.
- Battery front → 2 cables → lamp: lamp lit.
- Recycler: 8 slag → 2 raw iron.
- Dust 0→1→2 at the progress threshold; drawn on the panel; empty-hand use cleaned it to 0.
- Wrench on a 50-health battery → 75, wrench damage 1. A broken battery drops with
  `{battery_health:75, stored_energy:30000}`.
- Dropped torn plating is item-sized next to normal plating; standing and wall glow sticks light the
  test platform at midnight.
- Full storm, survival, ~14 s outside: every suit piece's damage 0 → 3.
- Inventory tab shows the fitted tank with its bar; click → tank on the cursor, slot ghosted, chest has
  no tank; click again → fitted, fill 3793 kept. JEI: 24 fabricator recipes. No model, texture or
  parse errors in either log.

**Not verified:** shift-click on the tank slot and the tab's right-hand position with the recipe book
open (DevControl cannot hold shift or open the book); the tank slot tooltip (it follows the real mouse);
cables with another mod's machines; dust levels 1 and 3 by eye (level 2 was seen).

**DevControl** gained `inventory` (open your own inventory) and `respawn`, and clicks now go through
NeoForge's `ClientHooks.onScreenMouse*` hooks like a real mouse, so screen event listeners see them.

Gotcha 26: an RCON `tp` off the edge of a test platform drops a survival test player onto the planet
to suffocate. Set `keepInventory` and use creative except for the tests that need survival.

Textures: run `C:\Python311\python.exe tools/gen_textures.py`. The miniconda Python's Pillow is broken
(`cannot import name '_imaging'`). Regenerating left every existing texture pixel-identical.

### 2026-11-30 — Everything in issues.md, plus four ideas.md items the owner approved

Owner: "read the issues and ideas files and implement the changes". ideas.md says ask first, so I
asked about the four ideas these issues touch; the owner said yes to all of them (vent block,
redstone-only generator switch, tanks stop refilling in rooms + generator tank slots, resistor).

**Start.**
- *Utility room* (`CrashSite.utilityRoom`): bulkhead closet `x 3..4, z -2..-1` fore-port. Iron door
  in its west wall at `(2,1..2,-1)` with buttons on `(2,2,-2)` both sides, an open **vent** above it
  at `(2,3,-1)`. The **oxygen generator** is in the hull wall `(4,2,-3)` facing in, a **broken RTG**
  under it `(4,1,-3)`, a lever on the wall above `(4,3,-2)` (thrown, it powers `(4,3,-3)` and the
  generator switches off). Walls stop at `z 0` short of the fore wall, so the cracked viewport still
  opens into the main cabin. The locker's O2 generator and RTG are gone; it has a **wrench** instead
  (needed: the RTG must be fixed before the fabricator has any power to make one).
- *Skid trench* (`CrashSite.skidTrench`): carved `x -32..-7`, half-width 1.2 → 3.5, centre depth
  1 → 3.2 (deepest two thirds along), easing up over the last 5 blocks to the hull's belly
  (`origin.y - 1`); floor scorched with 16% slag; spoil ridges 1–2 high either side; debris on the
  floor from `x <= -12`. Crater slag 6% → 10%. Only new worlds get it.

**Red Planet.**
- *Suffocation knockback*: `data/minecraft/tags/damage_type/no_knockback.json` takes
  `redplanet:oxygen_deprivation`. Vanilla's knockback(0.4) launched low-gravity players.
- *Storm wind*: `client/StormWindSound`, a looping tickable sound in the Weather category, volume =
  intensity² × 0.6 × config, ×0.35 indoors, eased. Client config `config/redplanet-client.toml`
  (`stormWindVolume` 0–1, default 0.5; `suitAlarms`), editable from the Mods list (NeoForge
  `ConfigurationScreen`, registered by the new `@Mod(dist = CLIENT)` class `RedPlanetClientMod`).

**Items.**
- *Suit breathing from its tank in bed*: a sleeper lies inside the bed block, so the fill from eye
  and feet found no air → OPEN. `SealedRoomCheck.check` now fills around the bed for a sleeper.
- *Wrench*: `WrenchItem.onItemUseFirst` (runs before the block's own use, so it turns a fabricator
  instead of opening it). Sneak-use on anything in `redplanet:wrench_pickup` picks it up into the
  inventory (its loot table drops, so a battery keeps charge and health; stored items still spill).
  Plain use turns any machine with a horizontal facing toward the clicked face (top/bottom: quarter
  turn) and invalidates capabilities. Batteries handle a wrench themselves: a side moves the output
  there, the front (or top/bottom) repairs.
- *Battery stacking*: stacks to 16 only while empty and undamaged (`BatteryItem.getMaxStackSize`);
  the block entity now leaves default health/charge off the item, so a broken empty one stacks
  with new ones.
- *Shift-click a tank into the suit*: the inventory overlay catches a shift-click on a tank while
  the worn chest piece has no tank and sends `SuitTankSlotPayload(containerId, true, slot)`
  (protocol "7"); `SuitTankSlot.fitFrom` fits it.
- *Storm grit sound* (`suit.grit`, heard by the wearer alone, on each storm wear tick) and *tank
  alarms* (`client/SuitAlarms`: soft double tone at 25%, louder triple beeps at 10%, each once on
  the way down, re-armed 2% above). Sounds are drawn by `tools/gen_sounds.py` (numpy, encoded with
  ffmpeg/libvorbis; the wind is circular FFT-filtered noise so it loops seamlessly).
- *Brush*: cleans the 3x3 of panels around the one used, same level.

**Tooltips.** Solar panel: "Full sun" (≥95% of clear midday) / "Partial sun" / "No sun", with
"Dusty - " in front if dusty; crouching adds "Generating N FE/t" and the dust loss. The panel's
block entity syncs `output` and `sun` (percent) in its update tag when they change.

**Blocks / power.**
- *Battery not wearing while it has a load*: overcharge used to need the battery full *before* the
  push, and a load drains a few FE every tick. Now `Input.receiveUnregulated` wears it when solar
  power is refused and the battery is full after taking what it could.
- *Panels share as one buffer*: `PowerNetworks.pushSolar` pools all panels' stored power and spreads
  what is left evenly across them after delivery.
- *Cable look at panels*: `CableBlock` is no longer a `PipeBlock`: each side is
  `none|cable|panel`. Toward a panel alongside, the arm drops to the ground and runs in at the
  panel's height (`cable_arm_panel`); onto a panel below, it reaches down to its surface
  (`cable_arm_panel_down`, element to y=-12). Hitboxes are built per state. Old saved cables load
  with default (unconnected) look until a neighbour updates them; power is unaffected.

**Machines.**
- *Fabricator pays up front*: queueing takes each craft's ingredients out of the inputs at once and
  keeps them per craft (`paid`, saved with the queue, never sent to clients). Cancelling refunds
  into the inputs, then the cancelling player's inventory, then at their feet. Breaking it spills
  queued materials too. A queue saved before this is paid for on the first tick (crafts the inputs
  cannot cover are dropped). `STATUS_MISSING` is no longer set; `FabricatorPlanner.reserve` removed.
- *Smelting XP*: optional `experience` on fabricating recipes (iron ingot 0.7, titanium 0.7, glass
  0.1, rust stone 0.1), banked and paid out as orbs when a player takes from an output slot (or let
  out when the machine is broken).

**Ideas (approved).**
- *Vent* (`habitat/VentBlock`): open = air passes (`SealedRoomCheck.carriesAir`); use toggles;
  redstone shuts it and holds it shut, signal gone opens it. 2 from 1 iron + 2 hull plating.
- *Generator switch is redstone*: no empty-hand toggle; `ENABLED = !hasNeighborSignal`, set on
  placement and neighbour change, re-read every 20 ticks so old hand-switched-off generators recover.
- *Tank slots*: empty-hand use opens `OxygenGeneratorMenu` (2x2, tanks only, one each). Running, it
  fills each tank 40 every 10 ticks (4/t, a minute for a full tank). Hoppers insert tanks and take
  only full ones. Worn tanks no longer refill in a pressurised room.
- *Resistor bank* (`machine/Resistor*`): takes up to its setting per tick from anything and burns it.
  Screen: slider + number box bound together (0–2000 FE/t, default 10), sent with vanilla's
  container-button packet (button id = value); the open-menu data carries the current setting.
  2 iron + 2 cable.

**Verified** (throwaway `world-issues-test`, deleted after; `runServer` + `runClientAutoJoin`
with `-PwithInventoryMods=false`, RCON and DevControl screenshots):
- New wreck: every utility-room block where planned; screenshots show the door with the vent over
  it, the red (unpowered) generator, and the trench with ridges and slag from the air.
- Breaches patched → "sealed, leaking". Wrench used on the broken RTG → `redplanet:rtg`, wrench
  damage 1, generator `active=true, leaking=false`, and the main cabin (utility door shut) reads
  **Pressurised** through the vent. Vent shut by hand → cabin "sealed, leaking"; reopened →
  pressurised; redstone block on it → `open=false, powered=true`; removed → open again.
- Lever thrown → generator `enabled=false`; back → running.
- Asleep in a bunk at night: "Pressurised", worn tank unchanged (180 before and after). In a
  pressurised cabin the worn tank no longer rises.
- Generator GUI: tank clicked into slot 0 → O2 280 → 680 in 5 s (4/t). Screenshot reads
  "Running · fills tanks".
- 9 panels → full battery whose front feeds an O2 generator: health 100 → 98 in ~10 s,
  `overcharging=true` (before: no wear at all with a load). Panel buffers all 99–100.
- Sneak-wrench on a fresh empty battery with one in hand → one stack of 2; on the worn one → a
  separate item `{battery_health:91, stored_energy:36390}`. Wrench on a charge controller's south
  face → `facing=south`.
- Resistor GUI: one slider click → `resistance: 1760`, box shows 1760, "Burning 72 FE/t" (9 panels).
- Fabricator: 3 raw iron, 3 queue clicks → inputs empty, 3 paid crafts; cancel 1 → 1 raw iron back
  in the inputs. 2 ingots made, `experience: 1.4f`; taking them → player XpTotal 2, bank 0. Queued
  again, inputs filled with 6×64 cobble, cancel → raw iron in the player's inventory.
- Jade on a dust-2 panel at noon: "Dusty - Full sun"; crouching adds "Generating 4 FE/t" and
  "Dust: −50% output". Brush on the near middle panel of a dust-3 3x3 field → the 3x3 around it
  (rows z 1–2) clean, the far row (z 0) still dusty.
- Suffocating in the open with regen off: three damage ticks, height never left 100.0.
- Full storm outdoors in a suit: helmet damage 0 → 2. No missing-sound or model warnings from our
  namespace in either log; `redplanet-client.toml` written with both settings.

**Not verified:** anything heard — the wind loop, the grit, both alarms (I cannot listen; they load
with no errors). Shift-clicking a tank into the suit (DevControl cannot hold the real shift key that
`Screen.hasShiftDown` reads). The config screen from the Mods list. Refund dropping at the player's
feet with both inventories full. Old saves' fabricator queues being paid on load.

Gotcha 27: **`runData` and dev runs crash with Mouse Tweaks present** (`yalter.mousetweaks.Main.mc`
is null outside a real client). Run datagen and the server with `-PwithInventoryMods=false`.

Gotcha 28: **Python's text mode on Windows writes CRLF.** A scripted find-and-replace silently
missed in the CRLF files (`FabricatingRecipe`, `RedPlanetPayloads`, ...) and turned an LF file
into CRLF. Use `newline=''` and assert each replacement matched, or use the Edit tool.

DevControl gained `sneak on|off` (holds the sneak key, for sneak-use).

### 2026-11-30 — Second playtest round (issues.md), and the sealed cable (ideas.md)

Owner asked first (ideas.md rule): build the **sealed cable** now — yes; where battery repair goes
once the wrench right-click cycles faces — a **separate repair item**. New rule from the owner, now in
`CLAUDE.md`: never delete items from issues/ideas; mark them Fixed/Implemented with a MODLOG link.

**Start.**
- *Utility room at the back, ship extended* (`CrashSite`): the hull now runs `x -10..6` (`STERN`,
  `BOW` constants; was `-6..6`). The cabin is unchanged at `x -5..5`; a bulkhead at `x -6`
  (`AFT_BULKHEAD`) closes off the utility room `x -9..-7, z -2..2`. Iron door in the bulkhead at
  `(-6,1..2,0)`, buttons on `(-6,2,-1)` both sides, vent above the door `(-6,3,0)`. Generator in the
  port wall `(-8,2,-3)` facing in, broken RTG under it, lever above at `(-8,3,-2)`. The stern breach
  is now the utility room's outer wall `(-10,1..2,-1..0)`; engines, tail fin, stern chamfer, the
  clear-to-sky columns and the skid trench (`STERN-26 .. STERN-1`) all moved 4 aft; crater re-centred;
  a porthole in the room's starboard wall. New worlds only.

**Items.**
- *Wrench cycles faces* (`power/PowerSides`): every powered block entity holds a mode per face —
  input, output or disconnected — and a wrench use steps the clicked face through what that block
  allows: batteries and charge controllers `input → output → disconnected` (placed: output on the
  front, input elsewhere, as before; several outputs share the one output limit), RTG
  `output ↔ disconnected`, generator/fabricator/recycler/lamp/resistor `input ↔ disconnected`. A
  disconnected face answers no energy capability, so cables do not connect to it and networks do
  not reach it. After a change the wrench invalidates capabilities and the network cache and
  re-shapes the cable on that face (`WrenchItem.refreshFace`). No more turning blocks. Saved as a
  6-byte array `sides`; old saves keep the defaults. Sneak-use pickup unchanged.
- *Battery repair item*: **Battery Cell** (`item/BatteryCellItem`), +25 health per cell
  (`Tuning.BATTERY_CELL_REPAIR`), consumed; 4 from 1 titanium + 1 iron ingot. The wrench no longer
  repairs.
- *Storm wear sound*: `suit.grit` is now one "plink" — four short inharmonic partials over a 1 ms
  click (`gen_sounds.suit_grit`). The old crackle is kept as `radiation.ogg`, sound event
  `redplanet:environment.radiation` (registered, not used yet).

**Tooltips.** *Battery stuck on "overcharging"*: `lastOvercharge` started at `Long.MIN_VALUE`, and
`gameTime - Long.MIN_VALUE` overflows negative, so once anything refreshed the look (a repair, a
placed worn battery) the battery read as just-overcharged forever. Now -1 means never, checked by
`recentlyOvercharged()`.

**Blocks.** *Cables on a panel's face*: `PowerNetworks.opens(state, face)` — a solar panel's top never
connects (cable link, network flood fill, and the panel's own capability on `UP` all refuse it). The
cable-down-onto-panel arm model is gone.

**Machines.**
- *Generator air store*: `oxygen`, up to one full tank (`OXYGEN_GENERATOR_O2_BUFFER` = 4800), +4/t
  while running; it pours into the tank slots at 40/t (6 s for an empty tank), power or not.
  Gauge in the screen; saved.
- *Armor and suit tank in the generator screen*: 4 armor slots (vanilla behaviour: equip check,
  binding curse, empty-slot icons) and the suit tank as a real slot via `item/SuitTankContainer`,
  which reads and writes the chest piece's `installed_tank` component (flushing pending tank use
  first). Shift-click: generator tank → suit (else inventory), suit tank → generator, inventory tank
  → generator. Panel is 176x184 now.
- *Resistor only burning 50 FE/t*: `PowerNetworks.deliver` offered each endpoint one even share in a
  single pass, so anything a small load did not take was never offered to the big one (a resistor
  beside a lamp got half). Now shared out in rounds until nobody takes more. The other ceiling is
  real: a battery gives out at most 100 FE/t (`BATTERY_MAX_OUTPUT`), an RTG 10.
- *Recycler*: the meter is shown as a labelled "Iron powder" bar (tooltip: a raw iron drops out
  when it is full); no percentage.

**Sealed cable (idea)** (`power/SealedCableBlock`): full block, airtight like any wall, a conduit in
`PowerNetworks` like cable. Six boolean properties, all connected when placed; the wrench toggles the
clicked face (a closed face has no capability and does not join conduits or endpoints). Model: a
capped casing plus a copper port plate (cutout) over each connected face. 2 from 1 iron + 1 hull
plating + 2 cable.

**Verified** (throwaway `world-issues-test2`, deleted after):
- New wreck: every stern block where planned; screenshots show the longer hull with engines and fin
  at the new stern, the door and vent from the cabin, and the room with the torn stern wall, red
  generator and lever. Stern + viewport patched, RTG wrenched → generator running, not leaking,
  cabin (door shut) **Pressurised** through the vent.
- Full battery → cable → resistor at 2000 with a lamp on the run: battery 35970 → 25970 in 5 s,
  i.e. its full 100 FE/t delivered.
- Cable on top of a panel: `down=none`; cable beside it: `west=panel`.
- Wrench on a battery's south face (cable there): sides `[0,0,0,0,0,1]` → south 1 (output, cable
  arm kept) → 2 (disconnected, cable `north=none`) → input (cable `north=cable` again).
- Sealed cable between a full battery and a resistor: drained 6100 in 3 s; wrench on its top →
  `up=false, east=true`; with `east=false` the drain stopped (25900 → 25900).
- Battery Cell on a health-50 battery → 75, one cell used, `overcharging=false` 3 s later.
- Generator screen: suit tank (2700) clicked into a generator slot → chest has no tank → filled to
  4800 from the store (4800 → 2932) → clicked back → chest `installed_tank: 4800`. Screenshot shows
  armor, suit tank slot, tank grid, "Running", air and power gauges.
- Recycler screenshot: "Iron powder" label over the bar.

**Not verified:** the plink by ear; shift-click paths in the generator screen (real shift key);
the sealed cable's port overlay by eye; RTG and consumer faces cycled in game (same code as the
battery's, untested on those blocks).

### 2026-11-30 — The Survival Manual: an in-game guide to the first hours

Owner: "write a book in game that describes what to do in the first few hours of gameplay".

**Survival Manual** (`loot_table/books/survival_manual.json`): a vanilla written book ("Survival
Manual" by "Chief Engineer"), 29 pages, built by `set_book_cover` + `set_written_book_pages`. Each
page is a `translate` component, so the text lives in `en_us.json` as
`book.redplanet.survival_manual.page1..29` and can be edited or translated there without touching
the loot table. A page fits 14 lines of about 19 characters; headings use `§l`, the generator's vent
colours their own colour. The crash locker pulls the book in as its first pool (15 stacks now), so
every crew member gets one. Anyone with operator rights can hand out more:
`/loot give @s loot redplanet:books/survival_manual`. Gotcha 29: in 1.21.1 the page list's `mode`
is a plain string (`"mode": "replace_all"`), not an object; the object form fails to parse and takes
the locker table down with it.

Chapters, in the order a new player needs them: air (HUD, the cracked helmet, the repair kit),
sealing the two breaches, the utility room and fixing the RTG with the wrench, generator vent
colours, refilling the suit tank at the generator, power (RTG = exactly one generator; the lever;
fabricator in front of the RTG), the fabricator, iron (hematite; recycler: 4 slag / 32 cobble / 128
regolith), titanium, solar and dust, batteries and the charge controller, the wrench's faces, dust
storms, the bio dome (soil, ice from permafrost, saplings → wood → crafting table → bread), and
tips (airlocks, vents, running out of air, bunks, low gravity, glow sticks).

**DevControl** gained `useitem` (use the main-hand item, e.g. open a book) and `key <glfw code>` (a
key press sent to the open screen; 267 = page down).

**Verified** (throwaway `world-book-test`, deleted after; `runServer` + `runClientAutoJoin`):
- The locker table rolled into a chest holds the book (title, author, translated pages).
- All 29 pages screenshotted in the book screen: every page fits (the longest, the vent colours,
  fills all 14 lines), bold headings and colours render.
- The advice on page 11 holds in the real wreck: the floor in front of the RTG is free; fabricator
  placed there, RTG fixed, lever thrown → generator `enabled=false`, fabricator +1000 FE in 5 s
  (10 FE/t). It gets nothing for the first few seconds while the switched-off generator fills its
  own 2000 FE buffer.

**Not verified:** a locker opened by hand in a new world (the roll was checked through `/loot`).
Existing worlds' lockers that were already opened do not get the book; use the `/loot` command.

### 2026-11-30 — Third playtest round: every open issue, and every idea (owner: "just do them all")

Owner: implement the unfixed issues and ideas, without asking about ideas this time.

**Items.**
- *Glow stick lights the space around you while held* (`block/HeldLight`, `block/HeldLightBlock`), in
  either hand. An invisible `redplanet:held_light` block (light 12, no shape, replaceable) sits in the
  air at the holder's head (feet if the head is in a block) and moves with them every other tick.
  Placed and removed with `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE`, so walking past cables, vents and
  doors does not make them update. The room fill lets air through it. Every light schedules a
  re-check a second after it is placed and turns back into air if no holder is listed (logout,
  restart, a `/setblock`). Deliberately **not** `Properties.air()`: a section holding only
  air-flagged blocks reads back as plain air, so the light would give no light and never tick away.
  Gotcha 30: a player who died in an earlier session sits dead on rejoin, and a dead player's
  `tickCount` stops counting, so a `tickCount % 2` check never passed. It cost two restarts to see
  that the test player was dead. The light now uses the level's game time and skips dead players.

**Blocks.**
- *Titanium in veins of 10–20*: ilmenite ore size 6 → 13, veins per chunk 4 → 2. Measured over 144
  fresh chunks: 25 ilmenite per chunk (was ~14.5), about 12–13 per vein. Size 20 overshot, to about
  31 per vein.
- *More permafrost, and rare surface patches*: underground veins per chunk 3 → 5 (122 per chunk, up
  from 82). New `permafrost_surface` (ore size 14, replacing regolith or rust stone at the surface,
  1 chunk in 12). Seen with `/place feature`.

**Machines.**
- *Recycler compacts for half a second* (`Tuning.RECYCLER_COMPACT_TICKS` = 10): a full powder bar
  stops grinding for 10 ticks before the raw iron drops out. The screen squeezes the bar toward the
  output end in a darker colour and labels it "Compacting...". Saved; no power used.
- *Fabricator smelts ore by itself*: new optional `"automatic": true` on fabricating recipes, set on
  raw iron and raw titanium → ingot. When the inputs change (by hand, hopper or load), the fabricator
  queues every automatic recipe the inputs can pay for. Other materials still wait for a click.
  Cancelling an automatic craft refunds it without immediately requeueing it; it is queued again the
  next time the inputs change.

**Ideas.**
- *Glass in the crash crater*: 5% of the scorched crater cells and 4% of the skid trench floor are
  glass ("the heat fused the dust"). Meteor craters get it too. New worlds only.
- *Torn hull plating recyclable*: recycler, 4 torn plating → 1 raw iron (the iron in 4 hull plating).
- *Vents close themselves* (`VentBlock`): an open vent checks each side once a second
  (`Tuning.VENT_CHECK_INTERVAL`) as if it were shut (`SealedRoomCheck.checkFromWithout`). If one side
  now reaches open sky and another still holds air, it shuts with a clang. It never opens by itself.
  A vent with open air on every side stays open. Vents in existing worlds start checking once they
  are next opened, shut or placed.
- *Caves* (`worldgen/configured_carver/`): vanilla-shaped cave, deep cave and canyon carvers on the
  biome, cutting the planet's own rock (`redplanet:carver_replaceables`: rust stone, regolith,
  scorched regolith, the ores, permafrost). No lava. Measured about 740 carved blocks per chunk below
  y 40. Gotcha 31: in a carver config, float ranges use `max_exclusive`; height ranges keep
  `max_inclusive`. Get it wrong and the whole registry fails to load and the server stops.
- *Meteors on the surface with ore inside* (`worldgen/Meteor`, `MeteorFeature`, feature `redplanet:meteor`):
  a scorched bowl (radius 3–4) with slag and glass fused into the floor, a rim of thrown-out dust, and
  in the middle a rough ball of glowing impact slag half buried, with 2–3 hematite or ilmenite blocks
  at its heart. 1 chunk in 16, only where the ground is level and solid planet rock several blocks
  down.
- *Meteor showers* (`weather/MeteorShower`, `MeteorEntity`, `client/MeteorRenderer`): a saved
  calm/shower cycle like the dust storms. The first comes after 7 days, then every 5–8 days, and
  lasts 2–3 minutes. Chat says when it starts and ends. During one, each player sees a streak burn up
  about every 1.25 s and a meteor land within 24–72 blocks about every 20 s. A landing meteor makes a
  crater as above and carries ore 35% of the time. Its blast (power 2.5) hurts what is close and
  breaks nothing. Meteors land only where `Meteor.siteIsClear` holds: level ground, nothing standing
  on it, and nothing but natural planet rock and dust under every column down to radius+3. A meteor
  therefore never lands on a build, a dug-in shelter or over a cave. A meteor falls in a straight
  slant at 2.2 blocks a tick from 110 up. It is drawn as a tumbling slag block with a tail of
  shrinking glowing copies, plus flame, lava and smoke particles. It starts on the player's side of
  its target, so the whole flight stays inside the simulation distance. The first version started
  anywhere and left meteors frozen in the sky out of range. Meteors are never saved, and a summoned
  one fizzles out after 5 s. Commands: `/redplanet meteors status|start|end|strike`.
- *Water evaporates unless pressurised* (`habitat/Evaporation`): on the planet, any new water block
  (bucket, melted ice, each step of a flow) that is not in a pressurised room boils away at once with
  a hiss and steam. The room check counts water as room for the air
  (`SealedRoomCheck.checkWater`), so a deep pool still belongs to its dome. Waterlogged blocks are
  left alone. Water already standing when a room later loses its air stays until disturbed.

**Survival Manual**: now 30 pages. New meteor shower page. The soil page says ice melts only in a
pressurised room, and the glow stick line says it works held in a hand.

**Verified** (throwaway `world-r4-test`, deleted after; `runServer` + `runClientAutoJoin`):
- Worldgen census over 144 fresh chunks each time, counted with `fill ... replace` to sponge and back.
  Numbers are above. Caves: 106,501 blocks of air between y −50 and 40. Meteors: frequency tuned from
  the slag count.
- Recycler: a full meter read `compacting 4` after 0.2 s with the output empty, and a raw iron at
  1.2 s. 4 torn hull plating → 1 raw iron.
- Fabricator: a hopper dropped in 2 raw iron, 1 raw titanium and 2 glass. Within 3 s the queue was
  `iron_ingot ×2, titanium_ingot ×1`, all paid. 2 ingots were out at 17 s. The glass stayed in the
  inputs.
- Vent: two hull rooms sharing a wall, generator and RTG in room A, vent between. Generator running
  and not leaking, vent open. A hole in room B's roof shut the vent within 3 s and room A stayed
  pressurised. A lone vent in the open stayed open.
- Water: water placed in the pressurised room stayed; water placed outside, and in room B once it was
  open to the sky, boiled away.
- Held light: the glow stick in the off hand put `held_light` at head height. Moving moved it and
  cleared the old one. Taking the stick away cleared it. In a closed rust-stone box at midnight the
  screenshot with the stick is clearly lit and the one without is dark.
- `/redplanet meteors strike`: a meteor came down and the screenshot from above shows the scorched
  crater with the glowing slag meteor in it. One summoned at eye level shows the slag core with its
  ember tail and flames. During a shower, screenshots show distant streaks as fiery dotted lines.
  None were left in the sky 35 s after the shower ended.
- Crash crater: 7 glass in the crater floor and 3 in the trench of a newly built wreck.
- Manual pages 24, 25, 26 and 30 screenshotted: all fit.

**Not verified:** a meteor landing on a player (the blast) and a natural shower over a whole cycle;
ice melting by hand in a dome (the water hook is the same path); vent auto-close with a real
player-built airlock; how the held light looks to a second player.

### 2026-11-30 — Decisions on Leonidas_Rex's playtest notes

Owner, after the conflicts were written into issues.md and ideas.md: every internal buffer keeps its
power on pickup; regolith and cobblestone leak air; meteor showers damage player builds and a direct
hit kills; add a bit of scorched regolith to the crater blocks, the meteor stays mostly impact slag
and stays its current size; the rover is skipped until much later.

**Stored power stays with the block** (`power/PoweredBlockEntity`): RTG, oxygen generator,
fabricator, recycler, solar panel, charge controller and lamp now extend it (the battery already did
this itself). Mined, wrenched or knocked loose by a meteor, the item carries
`redplanet:stored_energy`, and placing it puts the charge back. Loot tables copy the component
(`RedPlanetBlockLoot.keepsPower`). Any such item shows "Stored power: N FE" in its tooltip. An empty
block drops a plain item. Items holding different charges do not stack, which will show most with
solar panels (buffer 100) and lamps (400). The oxygen generator's stored *air* is not power and is
still lost.

**Loose ground leaks** (`leaks_air`): regolith, scorched regolith, rust cobblestone, the vanilla
cobblestones (plain, mossy, deepslate, with stairs, slabs and walls) and anything in
`c:cobblestones`. A habitat on open ground now needs a floor, and old regolith patches and cobble
walls stop sealing. Rust stone, impact slag and habitat soil still hold air. Manual page 5, README
and the block spec say so.

**Meteors damage and kill** (`weather/MeteorImpact`):
- *Where they land*: anywhere within 72 blocks of a player, spread evenly over that circle (was: only
  on clear ground 24–72 away). `METEOR_MIN_DISTANCE` is gone. At about 7.5 landings per player per
  shower, a base 16 blocks across next to the player takes a hit in roughly 1 shower in 6, and a
  player left standing in the open dies in roughly 1 in 100.
- *Direct hit*: a player within 2.5 blocks across, at the surface or just above, with nothing over
  their head, takes 1000 damage of `redplanet:meteor_strike` (bypasses armour, enchantments and
  resistance; creative is immune, a totem works). Under any roof they get the blast at most.
- *Blast*: unchanged strength, now `redplanet:meteor_blast` (`is_explosion`), same death message. It
  runs before the kill and the block damage, so it cannot destroy their dropped items.
- *Clear ground*: a crater as before. *Anything else*: no crater and no slag lump; every block within
  3 of the hit has a 30% chance of damage. Glass and cracked viewports shatter; intact ship blocks
  (hull plating and its shapes, reinforced bulkhead) become torn hull plating; the RTG becomes the
  broken RTG; everything else drops as an item, containers spilling. Torn plating and hull frames are
  unchanged. Natural rock is left alone (rust stone builds too, since they cannot be told from
  terrain), except that surface regolith scorches.
- A second landing on the same spot can destroy the items the first one dropped.
- *Crater*: rim blocks are 80% scorched (was 60%), scorch marks beyond it cover 50% (was 35%). Floor
  and meteor unchanged, size unchanged.
- *Bug fixed*: those outer scorch marks reached one block past what `siteIsClear` checks and could
  replace the top block of a build. They now touch only natural ground, so the last entry's "never
  lands on a build" was not quite true before this.
- Commands: `/redplanet meteors strike` still picks clear ground; new `strike at <pos>` hits exactly
  that spot, whatever is there.

**Verified** (throwaway `world-leo-test`, deleted after; `runServer` + `runClientAutoJoin`):
- New wreck: patched with hull plating and glass it sealed, and with the RTG restored both the cabin
  and utility room read pressurised.
- A hull box read sealed; swapping one wall block for regolith, scorched regolith, rust cobblestone,
  cobblestone, mossy cobblestone or cobbled deepslate opened it, as did a regolith floor. Rust stone,
  impact slag and stone kept it sealed.
- All seven blocks broke into items carrying exactly the energy set on them; an empty fabricator
  dropped a plain item. A fabricator item with 4321 FE placed by the client held 4321, and a wrench
  pickup returned it with 4321.
- Three hits on a hull and glass deck: 12 plates torn, 12 glass gone, no slag. Two on a deck of RTGs
  and barrels: 7 broken RTGs, bulkhead torn, barrels dropped with contents. One hit on filled barrels:
  5 destroyed, 5 barrels and 5 diamonds on the ground.
- Under a hull roof: 19 of 20 health. Unarmoured 4 blocks away: 14.8. Direct hit in full netherite
  with Resistance V: dead ("Dev was hit by a meteor"), netherite still on the ground.
- Open ground: two strikes each added about 40 slag plus the scorched crater; a third on uneven ground
  only scorched regolith. A 75 s shower raised no errors and left nothing in the sky.
- Manual pages 5, 21 and 24 screenshotted: all fit.

**Not verified:** the new stored-power tooltip on screen; how the crater's extra scorch looks; a
meteor hitting a real built habitat or a door; modded cobblestones; multiplayer.

### 2026-12-01 — Oxygen generator switched off: decided, no change

Owner's decision on Leonidas_Rex's note about the generator's stored power: switched off, the
generator does nothing except fill O2 tanks in its slots from its internal air store. Its stored power
stays unused and is never drained, and it makes no more air. This is how it already works
(`OxygenGeneratorBlockEntity.serverTick`: power is only drawn and air only made while `ENABLED`; tank
filling runs whenever the store has air), so no code changed. The oxygen rework plan records it too.

### 2026-12-01 — Oxygen rework, stage 1: rooms that hold air

Owner: "start building stage 1" of `docs/oxygen-rework.md`. Built to that plan; where I had to choose
something it did not say, it is listed under **My choices** below.

**Rooms hold air** (`habitat/AirSpaces`, `AirSpace`, `AirData`, `AirReading`). A room is saved with the
world (`redplanet_air`) as its cells, its air (in blocks of air at full pressure) and its CO₂ (always 0
until stage 2). Pressure = air ÷ volume. Rooms are kept up to date as blocks change instead of being
searched for on every question:
- A mixin on `ServerLevel.onBlockStateChange` (`mixin/ServerLevelMixin`, the mod's first mixin) queues
  every cell whose air-carrying changes, whatever changed it; the queue is dealt with at the end of the
  level tick. No NeoForge event covers doors, which change without notifying neighbours.
- Opening a cell next to a room pools the air of everything it now joins; reaching the sky or more
  than 32,000 blocks (was 4096) loses it. Closing a cell squeezes its air into the rest (up to 110%)
  and splits the room by size if it was the only link, so a door can close and reopen without losing
  air.
- A space nobody fed is not saved: it is vacuum, answered by a flood fill cached for 2 s. A generator
  touching one makes it a room.
- A partly unloaded room is left as it is; a change that reaches unloaded ground is retried every second.
- Safety net: one room is searched again every 5 s in turn (big rooms wait longer: one near the limit
  every ~45 s, ~8 ms), venting or correcting it if the world disagrees.
- `SealedRoomCheck` keeps only the rules (`carriesAir`, sky test) and the player/water readers.
  `RoomState` is gone.

**Breathing** (`OxygenSystem`): O₂ pressure 70%+ refills lungs and leaves the tank alone; 40–70% costs
half; below 40% is as outside. Off the planet, and in creative, nothing changed.

**Vents** (`VentBlock`): the once-a-second check is gone. Before any air moves, every room that would
lose more than 12% of full pressure, or half its remaining air, or meet the sky, has the open vents
around its leaking part shut (`AirSpaces.closeVents`, a fill that treats open vents as walls), then the
leak takes only that part. A vent that shut itself gets a new `tripped` state: a small red light in
the corner of each face, emissive (`vent_light.png`, `vent_tripped` model). Opening it by hand or by
redstone puts it out. A vent being opened ignores its own drop, but shuts again if it opens onto sky.

**Generator** (`OxygenGeneratorBlockEntity`): puts air into the rooms its faces touch, shared between
them. Starts when a room drops below 90%, stops at 100% and then draws no power. Order: rooms below
70%, then tanks in its slots (via its store), then rooms to 100%, then its own store. New block state
`working`; `active` now means switched on with power to run, so an idle generator stays blue. New
status "Standby" in its screen and Jade/WTHIT.

**Air monitors**: `air_monitor` (block: a 14-pixel panel 2 deep on a wall, air passes through its cell,
no power; screen drawn by `AirMonitorRenderer`; use it to set its redstone signal in
`AirMonitorScreen` → `AirMonitorConfigPayload`) and `handheld_air_monitor` (item; its screen drawn by
`LcdItemRenderer` while held, from the air reading the server now sends with the oxygen packet). One
of each fabricates from iron, glass and cable. The wreck's cabin gets a wall monitor on the aft
bulkhead beside the utility room's door.

**O₂ tank screen**: the tank's art has a 4×2 screen; held, it shows the exact percentage
(`LcdItemRenderer`). In slots, a five-segment gauge replaces the durability bar (`TankGaugeDecorator`).

**HUD** (`OxygenHud`): two vertical bars on the left, filling from the bottom: the wide one the suit
tank (shown when the chest piece has a tank; grey if the suit is incomplete; a red crack mark above it
if a piece is broken), the thin one the lungs (only when not full). Amber at 35%, red at 15%. No text,
no room readings. The oxygen packet (protocol 8) carries the room's air instead of a room state.

**Elsewhere**: crops and new water need 70% O₂ pressure (`DomeGrowth`, `Evaporation`); storm effects go
by being indoors, not pressure; `/redplanet sealed` reports size, air and pressure; new
`/redplanet rooms` and `/redplanet pressure <percent>` (testing). Manual pages 2, 5, 7, 11, 28 and
the README rewritten.

**My choices** (not in the plan; say if any are wrong):
- **Generator rate: 4 blocks of air a second** (`OXYGEN_GENERATOR_ROOM_AIR_PER_TICK = 0.2`). At first 2 a
  second; the repaired wreck holds 272 blocks, which then took ~95 s to reach 70% against a new
  player's ~150 s of air. Now under a minute.
- **The yellow light** means the generator touches air but no closed room at all (as before), not
  "one side is open": a generator in an outside wall always has an open side.
- **The redstone signal follows O₂ pressure or total pressure** (CO₂ joins in stage 2); threshold
  0–110% in steps of 1 or 10, on above or below it.
- **The generator also tops up rooms after filling its own store**, as the plan says it does after
  filling tanks.
- Monitors read "NO SEAL" outdoors, "ATMOS" off the planet, and flash "SIZE LIMIT" at 90% of the size
  limit.

**Verified** (throwaway `world-air-test`, deleted after; `runServer` + `runClientAutoJoin`, RCON and
DevControl screenshots):
- A 75-block box with a powered generator filled at the set rate, reached 100% and the generator
  stopped feeding it.
- The plan's airlock numbers: opening into an empty airlock gave 91.5% (75 air over 82 blocks), and a
  second trip 92.6% (it had topped up in between).
- Two rooms joined by an open vent; the far one's roof broken: the vent tripped (red light seen) and the
  near room kept its air. Breaking into a 75-block sealed empty box from a full room: vent tripped,
  near room 100%, far side 50%. A low room (10%) breaking into a 325-block empty space (small drop,
  over half the air): vent tripped, near side kept 10%. A tripped vent reopened into the empty side:
  no slam, air pooled. A vent opened onto the sky shut itself. A 4.4% airlock drop tripped nothing.
- Total air through two trapdoor close/open cycles: 151.00 before and after.
- Lungs over 5 s without a suit: 100% none, 50% half rate.
- Rooms and their air survived a save and restart.
- The wreck: patched, 272 blocks; RTG fixed, generator running, cabin monitor reading 9% in red.
- A 29,791-block room: created in 23 ms once; re-checked every ~45 s at ~8 ms.
- Screenshots: wall monitor (green at 100%, amber at 55%), red vent lights in the dark, handheld
  monitor and tank text in hand, tank gauges in the hotbar, HUD tank bar, grey bar plus lungs bar with
  the boots off, crack mark with a broken helmet, the monitor's settings screen, the generator's
  "Standby". No model, texture or log errors.
- Monitor redstone: on (O₂ below 70%) at 50%, off at 100%.

**Not verified:** changing the monitor's settings by clicking its buttons (DevControl only clicks
container screens); the tank's percentage up close in hand; the "SIZE LIMIT" warning on screen;
pistons, explosions and other mods' blocks changing rooms (they go through the same `setBlock` path);
a room partly in unloaded chunks; a real door opened by a player (only trapdoors and vents were
switched by command); multiplayer with two players.

### 2026-12-01 — Oxygen rework, stage 2: CO₂, scrubbers and filters

Owner: "commit stage 1 and work on stage 2" of `docs/oxygen-rework.md`. Stage 1 committed first
(`0d87d92`). Built to the plan; my own choices are listed under **My choices** below.

**Breathing makes CO₂** (`OxygenSystem`). Breathing room air turns `CO2_PER_TICK` (4 blocks of air a
day, 1/6000 a tick) of the room's air into CO₂, so total pressure does not change. Thin air (40–70%) adds
half that, and suit air adds none. The room is found by `SealedRoomCheck.playerRoom` (eye cell, then
feet, then around the bed) and changed by `AirSpaces.breathe`. CO₂ already moved with the air when rooms
merged, split and vented (stage 1 carried it), so none of that changed.

**Effects** (breathing room air, not on suit air): from 4% nausea; from 8% also slowness and 1 damage
every 4 s (new damage type `redplanet:co2_poisoning`, bypasses armour, no knockback, death message
"breathed too much CO₂"). The effects are short and refreshed, so they lift soon after.

**Suit takeover**: at 4% and up, a complete suit with air in its tank takes over (`PlayerOxygen.co2Takeover`):
the tank pays the full breathing cost and the room gets no CO₂. It hands back below 3%, or when the tank
runs dry, the suit is incomplete, or the room drops below 40%. A new suit flag in the oxygen packet
tells the client, and `SuitAlarms` plays `suit.co2` (a short double chirp, drawn by `gen_sounds.py`)
once when it turns on. It respects the suit alarms setting and is heard only by the wearer.

**CO₂ scrubber** (`habitat/Co2ScrubberBlock`, `Co2ScrubberBlockEntity`): a machine block, no power.
Once a second it takes 1/90 of the CO₂ of each room touching one of its faces, capped at eight
players' worth (`SCRUBBER_SHARE_PER_TICK`, `SCRUBBER_MAX_PER_TICK`). The CO₂ leaves with the air it was
part of (`AirSpaces.scrub`), so pressure falls and the generator makes it up. With one player in a
100-block room, CO₂ settles near 0.3%. One filter slot: use it holding a filter to fit or swap one;
sneak-use empty-handed to take it out; use it empty-handed for "Filter N% left · room CO₂ x%" on the
action bar. A hopper can insert a filter only when the slot is empty and can take nothing out. A
comparator reads filter left (0–15). Face: red light with an empty bay, dim green with a filter and
nothing to scrub, bright green while scrubbing. Jade and WTHIT say the same. Breaking it drops the
filter. It fabricates from 3 iron, 1 titanium and 1 cable.

**CO₂ filter** (`co2_filter`): 1000 durability; one point is 0.02 blocks of CO₂, so a filter holds 20
(about five days for one player). It wears by how much it removes and breaks with the item-break sound
when spent. It fabricates from 2 regolith and 1 iron.

**Elsewhere**: the wall monitor's signal can follow CO₂ (threshold in whole percent of CO₂). The wreck's
utility room has a scrubber with a filter in the starboard wall, facing the generator, and each locker
gets 2 spare filters. New `/redplanet co2 <percent>` (testing); `/redplanet rooms` shows CO₂. New
Survival Manual pages "CO₂" (after page 9) and the README.

**My choices** (not in the plan; say if any are wrong):
- **Scrubbing is proportional, not a fixed rate**: it takes a share of the CO₂, so a room settles at a
  small visible CO₂ level instead of exactly zero, and a dirty room cleans quickly (5% → under 1% in a
  few minutes in a small room).
- **No scrubber screen.** It has one slot, so it is used directly; the action bar, the face light,
  Jade and a comparator show its state.
- **Filter life about five days for one player**, and the recipes above. Both are open balance
  questions in the plan.
- **Breathing CO₂ with an incomplete or empty suit** gives the effects; the thin-air band with a
  complete suit still adds half CO₂ (the suit only takes over fully at 4%).

**Verified** (throwaway `co2test` world, deleted after; `runServer` + `runClientAutoJoin`, RCON and
DevControl screenshots):
- Breathing: 601 ticks in a 30-block room added 0.1002 blocks of CO₂; total air unchanged.
- Scrubber: 5.00% → 4.90% in its first seconds, pressure 100.0% → 99.9%; the filter's damage matched the
  CO₂ removed. A hopper with two filters fitted only one. A filter set nearly spent broke, and the
  hopper fitted the spare.
- A room split by a closing trapdoor gave both halves the same CO₂ share (4.20%).
- Suit takeover by its tank: no drain at 0%; draining at 5%; still on at 3.5%; off at 2.9%.
- Without a suit: nausea at 5%; nausea and slowness at 9% with damage (health fell with natural
  healing stopped); both gone at 1%.
- Wall monitor on CO₂, above 4%: on at 5%, off at 3%.
- Screenshots: empty scrubber (red light, Jade "No filter"); working scrubber (bright green, Jade
  "Scrubbing" and its filter); wall monitor red at 4.9% CO₂.
- The wreck: scrubber in place, facing north, filter fitted.
- Fixed during testing: breaking a scrubber with a filter put the scrubber straight back (taking the
  filter out refreshed its face from the cached state). It now reads the world's state.

**Not verified:** the beep heard in game (the flag and alarm code are in place; the dev client has no
ear); the death message; the action-bar status and fitting a filter by hand (needs a real player's
click); the comparator output; a full day's buildup in real time (the rate was measured over 30 s and
scaled); two players at once.

### 2026-12-01 — Oxygen rework, stage 3: decompression

Owner: "Commit it and build stage 3". Stage 2 committed first (`30a8fe3`). Built to the plan's
Decompression section; my own choices are listed under **My choices** below.

**Leaks** (`AirSpaces`). A room that opens to the sky (or grows past the size limit) no longer loses its
air at once. It becomes a *leaking* room (`AirSpace.leaking`, saved): it keeps its cells, the cell that
opened joins it, and each tick it loses `LEAK_RATE × hole faces ÷ √volume` of its air and CO₂, at most a
quarter a tick. Hole faces are its cells' faces onto air outside it, so a 2×2 hole is four times a
1×1. Below 0.5% it is gone and its cells are outside again. Every 10 ticks, and at once whenever one of
its own cells closes, a fresh fill from the room decides whether it is still open: if it is now
bounded, the hole was patched, so it is a sealed room again with the air it has left (any pocket
between it and the patch joins it empty). Opening into a leaking room counts as opening to the sky:
vents trip, and the rooms join the leak. A generator does not feed a leaking room (`roomAt` and
`addAir` refuse it, so its light goes yellow). The safety-net re-check now starts a leak rather than
emptying a room it finds open, and leaves leaking rooms to their own re-check. Vents still decide
before any air moves, as in stage 1.

**The pull** (`Decompression`, `DecompressionPayload`, `ClientDecompression`, protocol 9). Every 2 ticks
each player in a leaking room is sent the nearest hole (from up to 64 sampled outside cells) and a
strength: √pressure × (0.5 + 0.5√faces), capped at 1.5. The pull itself runs on the player's own
client, which moves its own player: each tick it adds `DECOMPRESSION_PULL` (0.14) × strength ÷
√distance (at most 0.15) toward the hole, so it stays smooth and works for any number of players. Not
while flying or spectating. With no word for 10 ticks it stops.

**Wind, sound and fog** (client): cloud wisps streaming toward the hole (kept 2.5 blocks from the
camera); a looping roar (`environment.air_rush`, drawn by `gen_sounds.py`) at volume and pitch
following the strength; a pale grey fog closing in to 7 blocks at full strength, thinning as the air
goes. At the hole, for everyone nearby: a bang and roar (`environment.decompression`) and a cloud puff
when a leak starts with more than 5% in the room.

**Water** (`Decompression.boil`): a room below 70% O₂ pressure (the line `Evaporation` already uses for
new water) boils off the water touching it, up to 48 blocks a second, with steam and a hiss. Each
layer removed opens its cells to the room, so the next round finds the layer under it.

**Monitor**: the wall monitor flashes BREACH in red while its room is leaking. `/redplanet rooms` marks
leaking rooms. Survival Manual page 28 and the README explain it.

**My choices** (not in the plan; say if any are wrong):
- **Rooms joined to each other still even out at once** (opening a door into an empty room). Only air
  lost to the outside takes time.
- **The leak formula and its numbers** above: 75-block room 4 s, 3600-block room 30 s.
- **The pull follows √pressure and falls off with √distance.** Five blocks away on the ground it drags
  you about a block and a half a second, which you can walk against; beside the hole it carries you
  in. A 1-block-high hole stops a player at the wall (they don't fit); a 2-high one takes them.
- **A leaking room gets no air from a generator**, rather than the generator running forever into a
  hole.
- **Water boils at the existing 70% line**, not at a separate lower pressure.

**Verified** (throwaway `leaktest` world, deleted after; `runServer` + `runClientAutoJoin`, RCON and
DevControl screenshots):
- A 75-block room at 100% with a 1-block hole: 56% after 11 ticks, 1.9% after 84 (4.2 s), gone at ~110.
- Patching the hole 1 s in: the room stopped leaking and kept 39%.
- A 2×2 hole: about four times faster (1.5% after ~1.1 s).
- A 3600-block room with a 1-block hole: 50% after 5 s, 1.8% after 30 s.
- Two halves joined by an open vent, one breached: the vent shut at once with its red light, and the far
  half kept its air while the breached half leaked away.
- The pull: a player 4 blocks from a 2-high hole was dragged into the hole in about 2.5 s; across a
  3600-block room they were dragged 5 blocks toward a far hole. Screenshot: wisps streaming into the
  hole, fog.
- Two water blocks on the floor boiled off during the leak.
- The wall monitor showed BREACH (blinking) during a leak.
- No errors in the server log; the slowest fill during these tests was 5.6 ms.
- Fixed during testing: the wisps spawned at the camera and filled the screen; the first pull was too
  weak to move a player on the ground.

**Not verified:** two players pulled at once (one client); sounds heard in game; a leaking room saved
and reloaded; a breach into a cave bigger than the size limit; the generator's yellow light beside a
leaking room; pistons or explosions making the hole.

### 2026-12-01 — Oxygen rework, stage 4: ducts and supply vents

Owner: "Commit and keep working on stage 4". Stage 3 committed first (`6f7a1a0`). Built to the plan's
Ducts and Supply vent sections; my own choices are listed under **My choices** below.

**Air duct** (`habitat/DuctBlock`, `duct`): a pipe with an 8-pixel core and an arm toward each thing it
joins: other ducts, sealed ducts, oxygen generators, and supply vents on any face but their grille.
Like every block that is not open it holds air back. It holds no air of its own. Touching ducts form a
network (`DuctNetworks`, cached per level and dropped on any change next to a duct or chunk load, like
`PowerNetworks`, up to 4096 ducts). Fabricates 6 from 1 iron and 1 glass.

**Sealed duct** (`SealedDuctBlock`, `sealed_duct`): a full block of hull with a duct through it, joining
on every face, for taking a duct run through a wall. A bare pipe in a wall holds air too, but leaves
visible gaps, so the wall looks open. Fabricates from 1 duct and 1 hull plating.

**Supply vent** (`SupplyVentBlock`, `SupplyVentBlockEntity`, `supply_vent`): faces any of six ways, grille
toward the player who places it; solid, so it seals like a wall. It lets air from its duct into the
room its grille faces, up to `SUPPLY_VENT_MAX_PER_TICK` (0.4 blocks of air a tick, two generators'
worth; several vents into one room add up). Its light: dark idle, cyan while air flows, red when its
grille faces no sealed room (outdoors, a wall, or a leaking room). A closed space nobody has fed yet is
not "blocked": a generator makes a room of it. Jade and WTHIT show the status. Fabricates from 2 iron
and 1 duct.

**Generator** (`OxygenGeneratorBlockEntity`): every couple of seconds it now also follows each duct
touching it to the supply vents on that network, and makes a room of what each vent faces. It feeds
all of them and the rooms beside it as one list, with the same priority and start/stop rules as
before, splitting its 4 blocks of air a second between the rooms that want air. Air through a vent
counts against that vent's limit for the tick, shared by every generator on the network, so several
generators add up to the vents' limits. A leaking room gets nothing, so its vent goes red while the
others carry on, and it resumes once the room is sealed. The yellow light now means it reaches no
sealed room at all, beside it or through ducts.

**Elsewhere**: two Survival Manual pages "Ducts" before "More tips", and the README.

**My choices** (not in the plan; say if any are wrong):
- **A sealed duct block** for wall crossings, as the sealed cable is for power.
- **Supply vent limit 0.4 a tick** (8 blocks of air a second).
- **A generator does not pass air between duct runs** that only meet at it; each run is its own
  network.
- **No power or wrench settings for ducts**: they always connect.

**Verified** (throwaway `ducttest` world, deleted after; `runServer` + `runClientAutoJoin`, RCON and
DevControl screenshots):
- One generator and RTG, ducts to a supply vent in the roof of each of two separate 75-block rooms:
  both filled at 0.1 a tick each (half the generator's output each), vents cyan.
- Breaching room B: its vent turned red, and room A then filled at 0.2 a tick, the whole output.
- Patching room B: it became a room again and filled; its vent went back to flowing.
- Three generators on one duct run into one vent: 0.39 a tick, the vent's limit (they could make 0.6).
- A room fed only through a sealed duct in its wall and a supply vent on the wall: filled at 0.2 a
  tick and never leaked. A plain duct in a wall: the room kept its air too.
- Screenshots: supply vents on a wall (grilles facing in) and in a ceiling. The first vent model put
  the grille on the wrong face for any direction but north; fixed (the grille is the model's top).
- Seen once, not reproduced: a floor block of a test room went missing under where the test player
  was teleported in creative mode. Nothing in the mod removes any block but water; putting the
  player back in the same spot did not repeat it.

**Not verified:** a duct network crossing into unloaded chunks; two generators on separate networks
feeding one room; the ducts' look outdoors (the test boxes were buried); breaking a duct mid-run
(network cache invalidation is the same as the power cables').

### 2026-12-01 — Oxygen rework, stage 5: storage tanks

Owner: "Commit and work on stage 5". Stage 4 committed first (`45f7239`). Built to the plan's Storage
tanks section; my own choices are listed under **My choices** below.

**Storage tank** (`habitat/StorageTankBlock`, `StorageTankBlockEntity`, `storage_tank`): a full block
that holds up to `STORAGE_TANK_CAPACITY` (400 blocks of air) and the CO₂ that went in with it. Using it
opens a screen (`client/StorageTankScreen`, sent with `StorageTankConfigPayload`, protocol 10) showing
how full it is, its CO₂, its power and three settings:
- **Mode**: Hold, Release or Pump.
  - Release lets air out, free, at up to 1 block of air a tick into every sealed room it touches and
    every room its ducts' supply vents face (sharing the vents' limit with generators), never above
    100%.
  - Pump takes the room in front of its gauge into the tank at 0.5 a tick for 20 FE a tick, down to
    empty. It takes power like other machines (buffer 2000 FE, wrench-configurable faces).
- **Redstone**: ignored, releases while powered, or pumps while powered. Unpowered, the mode applies.
- **Emergency release**: while holding, if a room it can release into drops below 70% O₂ it releases
  until those rooms are full.

Its gauge face shows the fill in quarters; the ring on top is dark holding, cyan releasing, amber
pumping (light level 3 while active). A comparator reads the fill. Broken or wrenched, the item keeps
its air and CO₂ (`StoredAir` component) and its power, and the tooltip shows them. Jade and WTHIT show
the gauge and what it is doing. Fabricates from 4 iron, 2 titanium and 1 duct.

**Air**: `AirSpaces.addAir` can now add air carrying CO₂, and `AirSpaces.takeAir` takes air out with
its CO₂ in proportion. Taking air never trips a vent (only a breach does), so pumping can be as fast as
it likes. A room pumped below 70% O₂ boils off its water like any other.

**Generator**: rooms are fed through a shared `AirRoute` (moved out of the generator so tanks use the
same vent limits). It fills storage tanks it touches, or that touch its ducts, last: only when no room
wants air, the tanks in its slots are full and its own store is full. Ducts now join storage tanks.

**Elsewhere**: two Survival Manual pages "Storage tanks" before "More tips"; README, with the pumped
airlock; the rework plan.

**My choices** (not in the plan; say if any are wrong):
- **Capacity 400** blocks of air; **release 1.0 a tick**; **pump 0.5 a tick for 20 FE a tick**.
- **Pumping only from the room in front of the gauge**, so a tank in an airlock wall pumps the airlock
  and not the base behind it. Release goes into every room it reaches.
- **Pumping only from rooms it touches**, not through ducts (there are no return ducts yet). — **Replaced**: tanks now
  pump through a duct on the gauge side ([MODLOG.md:1969](MODLOG.md#L1969)).
- **Redstone overrides the mode while powered**, and only to release or pump.
- **Emergency release only while holding**, triggered below 70% O₂, running until the rooms are full.
- **Generators fill tanks in any mode.**
- **The tank keeps its air when picked up.**

**Verified** (throwaway `tanktest` world, deleted after; `runServer` + `runClientAutoJoin`, RCON and
DevControl):
- A 75-block room and an 8-block airlock sharing a wall, tank in the wall, gauge facing the airlock.
  Airlock at 100% with 5% CO₂ (8.00 air, 0.40 CO₂).
- **Pump without power**: nothing moved. **With power**: the airlock went to 0; the tank held 8.00 air
  and 0.40 CO₂; the room behind the tank kept its 75.00. 320 FE used (16 ticks at 20).
- **Release**: the airlock came back to exactly 8.00 air and 0.40 CO₂, the tank to 0; no power used.
  The full room behind the tank took nothing.
- **Speed**: releasing into the empty 75-block room gave 40 air in 2 s and a full room in under 4 s,
  stopping at exactly 100% (tank 325 + room 75 = 400). A generator takes about 19 s.
- **Redstone** set to pump: a redstone block beside the tank pumped the airlock to 0.
- **Emergency release**: nothing at 80%; at 60% it released until the room was full (30 air), then
  switched itself off. The released air carried the tank's CO₂ share (0.036 into the room).
- **Generator fills tanks last**: a generator in the room's roof with a tank on top and the room at
  80%. The room reached 100% while the tank stayed at 0, then the tank filled at 0.2 a tick.
- **Through a duct**: a tank on a duct to a supply vent into a 27-block room released at 0.4 a tick,
  the vent's limit.
- **Screenshots**: five tanks from empty to full show the gauge filling from the bottom; the screen
  reads "50% full (200 of 400 blocks of air), CO₂ 0.0%"; Jade shows "Gauge: half full / Holding".
  Pressing the screen's buttons with the keyboard changed the tank's mode and emergency setting on
  the server.
- **Found while testing**: the crash site is built at spawn when the first player joins, and it
  overwrote my test boxes near 0,0 (all the numbers above were taken before the client joined). That
  is very likely the stage 4 "missing floor block": the test boxes were near spawn too. Not a bug.

**Not verified:** the top ring's colours in game (only the dark one was seen); a tank keeping its air
when broken and placed again; the comparator output; the tank's light level.

### 2026-12-01 — Storage tanks pump through ducts

Owner: "ducts should just move air no matter what, they're just pipes for air. So if a storage tank has
a duct connected to its input, it can pull air from the other end of that duct." This replaces my
stage 5 choice of pumping only from rooms the tank touches.

A tank's input is its gauge side, the side it already pumped from. With a duct there, pumping draws
every room that duct run's supply vents face, sharing out its 0.5 a tick; each vent lets through no
more than its usual limit (0.4 a tick, shared with anything else using it that tick) and lights up as
flowing. The air keeps its CO₂. Ducts on the tank's other faces still only release, so a tank can
pump one place and release into another. Pumping through a vent never trips it.

A tank turned in place now looks again for its rooms and vents at once, instead of at its next check
up to 2 s later (found while testing: turned away from the duct it kept pumping for 4 ticks).

**Verified** (throwaway `tanktest` world, deleted after; `runServer` and RCON):
- Two 27-block rooms, one at 5% CO₂, each with a supply vent in its roof on one duct run; a tank on
  the duct with its gauge facing it. Pumping took 0.25 a tick from each room (0.5 shared), and both
  fell evenly to 2.00 air in 5 s. The tank held 50.00 air and 1.25 CO₂, and the totals matched (54
  air, 1.35 CO₂). It used 20 FE a tick and stopped when its 2000 FE ran out.
- Turned so the duct was on its back: pumping took nothing and used no power. Releasing still went
  through that duct and filled both rooms to 100%.
- Turned back to face the duct: it pumped again straight away.

**Not verified:** a supply vent's light while pumped through; pumping through a vent that a generator
is feeding in the same tick.

### 2026-12-01 — Central scrubbing through ducts

Owner: "Commit and keep working". Stage 5 committed first (`dfb1800`). Took the next item from the
rework plan's Later list, return ducts for central scrubbing, built on the owner's rule that ducts are
just pipes for air and carry it both ways.

A **CO₂ scrubber** with a duct touching it now cleans every room that duct run's supply vents face, as
well as the rooms touching its own faces. Its usual limit (enough for eight players) and filter wear
are shared between all of them, so a central scrubber is a convenience, not extra capacity. Ducts now
join scrubbers. There is no separate return duct block.

**My choices:** scrubbing through a vent does not count against the vent's 0.4-a-tick flow limit (it
moves only a little air: the CO₂ taken, about 0.01 a second per room) and does not light the vent.

**Verified** (throwaway `tanktest` world, deleted after; `runServer` and RCON):
- Two 27-block rooms on one duct run with supply vents, and a third room with no duct; all at 4% CO₂.
  A scrubber with a new filter on the duct took both ducted rooms to 3.59% in 10 s, evenly, and left
  the third at 4.00%. The filter lost 11 points for the 0.23 CO₂ taken, as it should.
- **Stage 5 leftovers:** a comparator reading a storage tank gave 7 at half full, 15 full and 1 at
  10 of 400. A tank broken with 200 air, 5 CO₂ and 1500 FE dropped an item carrying all three.

**Not verified:** placing that item back (needs a player); the tank's ring colours and light level;
the duct's look joining a scrubber.

### 2026-12-01 — Builds bump the patch number

Owner: "when gradle builds, can you have it auto increment the patch number? major.minor.patch?"

`build.gradle` now adds one to the patch number of `mod_version` in `gradle.properties` whenever the
`build`, `assemble` or `jar` task is run (0.2.0 → 0.2.1), before anything reads the version, so the
jar's name and its `neoforge.mods.toml` get the new number. Run tasks (`runClient`, `runServer`) and
plain compiles leave it alone, and `-PnoBump` builds without bumping. Major and minor are changed by
hand.

**Verified:** two builds in a row gave `redplanet-0.2.1.jar` then `redplanet-0.2.2.jar` (the
configuration cache does not skip the bump, since `gradle.properties` changes each time), and the
0.2.2 jar's `neoforge.mods.toml` says `version="0.2.2"`. `build -PnoBump` and `compileJava` left it at
0.2.2. I set it back to 0.2.0 afterwards, so the next build is 0.2.1.

### 2026-12-01 — Builds write the manual out

Owner: "In the build, can it run the manual to md file and make sure the new build number is at the
top?"

A `manualToMarkdown` Gradle task runs `tools/manual_to_md.py`, and `build` depends on it, so every build
rewrites `docs/survival-manual.md`. The script now reads `mod_version` from `gradle.properties` and puts
"Red Planet <version>" under the title; it runs after the bump, so the file shows the new number. It
needs Python 3: the `py` launcher on Windows, `python3` elsewhere, or `-Ppython=<path>`. When nothing it
reads has changed, Gradle skips it.

**Verified:** a build bumped 0.2.0 to 0.2.1 and the file's top read "Red Planet 0.2.1"; a `-PnoBump`
build with nothing changed skipped the task. Version set back to 0.2.0 after, and the file rewritten
to match.

### 2026-12-01 — Everything left in issues.md and ideas.md

Owner: "look at the issues and ideas files and implement or fix everything in them. if anything
conflicts with the new o2 system, bring it up with me." The rover stays skipped (decided earlier).
Crops and trees dying is held for a decision (see the end).

- *Ship door* (`block/ShipDoorBlock`, `ship_door`): a pressure door of its own instead of the iron door
  in the wreck. A vanilla `DoorBlock` underneath with its own `BlockSetType`, so it opens by hand (no
  more buttons beside the wreck's doors) and still works with a button or redstone. Drawn with a porthole
  and hazard bands; 2 iron and 2 hull plating in the fabricator. Air treats it as it does any door:
  shut it holds air, open it lets air through (`SealedRoomCheck`, unchanged), so two make an airlock.
  The wreck's two doors are ship doors. Manual page 6 says so.
- *Ilmenite in the manual*: the titanium page now says it sits in rust stone anywhere from bedrock up to
  y 40, so dig down.
- *Capacitor Bank*: every player-facing "battery" is now "Capacitor Bank" (tooltips, messages, the Jade
  option, manual pages 21 and 22), and the repair item is the **Capacitor Cell**. Ids are unchanged
  (`redplanet:battery`, `battery_cell`), so saved worlds and recipes are unaffected.
- *Scorched regolith recycles at 64 to a raw iron*, twice regolith's 128
  (`recipe/recycling/raw_iron_from_scorched_regolith.json`). Manual page 17 lists it.
- *Cables leak air*: plain cable is in `leaks_air`. A cable is a strip of conduit, not a wall, so running
  one through a gap leaves the gap; the Sealed Cable is the way through a wall. README and the block spec
  say so.
- *Tank and lung icons* on the oxygen gauge (`client/OxygenHud`): a gas cylinder above the wide bar and a
  pair of lungs above the thin one, drawn pixel by pixel in the bar's colour, so still no art files. The
  suit-crack mark moved above the cylinder.
- *Swap tanks from the hotbar* (`OxygenTankItem.use`): using a tank held in a hand puts it into the suit's
  tank slot and puts the fitted one in the hand, after settling the fitted tank's running use. Needs a
  suit chest piece; otherwise does nothing.
- *More stars and a Milky Way* (`client/StarField`): about 2,600 extra stars and 3,600 more crowded along
  a tilted band, with 150 soft patches of bluish and dusty glow for the band itself. Drawn after the
  vanilla sky, fading with it at dawn and in rain and dust storms. Fixed layout, so the same every time.
- *Waterlogged blocks boil too* (`Evaporation`, `Decompression`): water poured into a waterlogged block
  (slab, fence) outside a pressurised room boils away at once, and one touching a room that loses its
  air boils off with the standing water. The block stays. Standing water in a depressurised room already
  boiled a layer at a time (the oxygen rework); the note about it was out of date.
- *Rock heaps* (`worldgen/RockPileFeature`, `rock_pile`): 10 to 50 rust stone blocks of no fixed shape,
  grown block by block from a seed, with a one-in-five chance of hematite or ilmenite showing in them.
  About one per five chunks, never within 64 blocks of the origin.
- *Hollow mounds* (`worldgen/MoundCaveFeature`, `mound_cave`): a rust stone dome 10 to 40 long and wide,
  peak 4 to 10, built around the middle of its chunk, with a regolith skin and one doorway 1 to 3 wide
  and 2 to 6 high in a side. Inside is a chamber whose walls, roof and floor are rust stone, so it holds
  air once the doorway is closed. Only on level, untouched ground; about one in 220 chunks.
  `Mound cave at ...` is logged at debug.
- **Found while testing: a thread bug in the room tracker.** `AirSpaces.onBlockChanged` ran for blocks
  set by world generation, on its own threads, while the server thread was working through the same
  queue. With the new features generating thousands of blocks it crashed the server (`Index -1 out of
  bounds for length 65` in a `LongLinkedOpenHashSet`). It now ignores changes made off the server
  thread: a room cannot exist in ground that is still being generated. The meteor feature had the same
  hazard, just rarely.

**Verified** (throwaway `world-r5-test`, deleted after; `runServer` + `runClientAutoJoin`):
- Test room of hull plating with a ship door: door shut sealed (100 blocks), open not sealed. A plain
  cable in the wall: not sealed; a sealed cable: sealed. A waterlogged slab and a water block in the
  unpressurised room both boiled at once.
- Opening the wreck's ship door by hand worked. The door's screenshot shows the porthole and hazard bands.
- A tank held in the hand with the suit's holding 1,000: after using it the hand held the 1,000 tank
  (856 once used) and the suit 4,680.
- HUD: the cylinder shows above the tank bar with the crack above it; with the chest piece removed the
  lungs icon showed above the thin bar.
- Night sky screenshot: a thick star field and a Milky Way band.
- 1,350 chunks generated after the thread fix with no errors: 5 to 6 mounds, and the rock heaps.
  Screenshots show the dome with its doorway, lintel and regolith skin. Plugging a mound's doorway with
  hull plating gave "Sealed: 442 blocks". Before that, a flood fill of dumped chambers found three leaks
  (a roof cell skinned in regolith, a doorway end taller than the dome beside it, a regolith floor), all
  fixed; the only openings left were the doorways.
- Manual pages 6, 9, 17, 18, 21 and 22 screenshotted. Page 18 first ran over a line, so its last sentence
  was dropped.

**Not verified:** the recycler actually turning scorched regolith into iron (the recipe loads; 64 is one of
the divisors the recycler's meter supports); mounds on steep ground (they refuse to generate there); how
the rock heaps look from close up; a meteor landing on a ship door; multiplayer.

**For the owner, where this touches the oxygen rework:**
1. *Cables now leak.* Anyone who ran a plain cable through a hab wall now has a hole there; the Sealed
   Cable is the fix. Cables inside a room are fine.
2. *Crops and trees dying (held).* Today plants in a room that is not pressurised stop growing and resume
   when it is pressurised again. Leonidas wants them killed. With the new rooms any leak, or the generator
   being off, would wipe a farm, so this wants a decision on how fast: at once, after a delay, or only
   what is still unpressurised after a few minutes. Grown trees would need separate handling.
3. *The room tracker was unsafe against world generation* (fixed above). Anything else that sets blocks
   from a worldgen thread is now ignored by it, which is right for generation but means a structure
   placed by worldgen next to an existing, tracked room would not update that room until its next check.

### 2026-12-01 — Leonidas's second playtest: issues and ideas

Owner: "cool, get started on those 2 documents now" (the issues and ideas just sorted from Leonidas_Rex's
second playtest). Everything in both lists is done except: the night-sky additions (on hold, he has not
seen the new stars), the tree-apple growth (owner: won't do), and dense stone that needs a *titanium*
pickaxe (see the end).

**Issues**

- *Locker food*: the crash locker holds 5 nutrient bars instead of 6–10 bread
  (`loot_table/chests/crash_locker.json`).
- *Wreck doors*: the outer door is the ship door, now named **Bulkhead Door** and drawn solid (no
  porthole). The inner door (cabin to utility room) is the new **Bulkhead Viewport**: the same door with
  a real see-through window, translucent (`CrashSite.utilityRoom`). Manual page 6 says "viewport door".
- *Fewer meteors at world generation*: the meteor feature's rarity went from 1 in 16 chunks to 1 in 40
  (`placed_feature/meteor.json`).
- *Meteor make-up* (`worldgen/Meteor`): the meteor itself is now **Dense Rock** (new block: iron pickaxe
  or better, hardness 15, so about 4 s a block with an iron pick) veined a quarter with rust stone, so
  there is a quicker way in to the ore at its heart, which is unchanged. Impact slag now shows in the rim
  (18%) and in the scorch marks beyond it (12%) as well as in the floor. Shower meteors land the same.
- *Lone meteors*: between showers, each player has a 1 in 96,000 chance a tick of one coming down near
  them, about one every four in-game days (`Tuning.METEOR_STRAY_EVERY`).
- *Showers come from one side*: each shower picks a compass heading when it starts (saved with it), and
  every streak and impact in it comes in from that side, give or take a few degrees. A meteor whose
  start would be beyond the entity-ticking range starts further along its own path at the same slant
  (`MeteorEntity.aimed`).
- *Generator yellow on unsealed rooms*: it already does this (`noRoom` in `OxygenGeneratorBlockEntity`):
  yellow when switched on, powered, and every side it touches is unsealed air or a leaking room. It shows
  red instead when it has no power, which takes precedence. Checked in the code, not changed.
- *Pressure release through a door* (`Decompression.equalise`, called from `AirSpaces.opening`): when a
  door or vent opens between closed rooms whose pressures differ by 15 points or more, the air rushes
  through with a hiss and a gust of cloud particles blowing toward the emptier side, and anyone within
  about a block and a half is pushed that way (0.6 blocks/tick at a full difference). The rooms' air
  evens out at once, as it already did, so an airlock with its vent shut is filled from the habitat
  when the inner door opens. With the vent open the pressures are already level, so nothing happens.
  This is also the vent's "air stream" idea.
- *Breathing in a doorway*: a player standing in the block of a shut door (both eye and feet in
  non-air cells) now breathes the air of the side they stand on: the neighbouring cell in the direction
  they are off the block's middle (`SealedRoomCheck.besideDoorway`, used by both the oxygen check and
  the CO2 bookkeeping).
- *Vent equalising*: already works, instantly: opening a vent or door between two closed rooms pools
  their air and both read the average at once, then a generator brings both up together. The monitors
  jump rather than slide.
- *Storage tank capacity*: already works as Leonidas describes: one tank holds 400 blocks of air;
  several tanks touching a room (or on one duct run) each pump or release on their own, so more tanks
  fill or empty a room faster and hold more.
- *Held glow sticks light half as far*: light level 6 held (was 12), 12 when set down
  (`Tuning.HELD_GLOW_STICK_LIGHT`).
- *Suits wear twice as fast in storms*: one point per piece every 60 ticks outside in a storm (was 120).
- *Hull plating*: 2 iron ingots for 4 (was 1 iron and 2 rust cobblestone). Manual page 13 says so.

**Ideas**

- *Nutrient bar*: 2 bread and an apple. A quarter of the hunger bar (5) and as much saturation as the
  game allows.
- *Knife* and *titanium knife* (`item/KnifeItem`): 1 iron or 1 titanium ingot; 250 and 500 uses. Cuts
  leaves off whole (it can do the shears' cutting, which vanilla's leaf loot checks for) and fast. Used
  on oak or dark oak leaves it picks at them for an apple: 8% a try, a point of wear, half a second
  between tries, leaves left on the tree.
- *Titanium pickaxe* (3 ingots) and *titanium shovel* (1): 750 uses, speed 7, mines anything diamond
  can.
- *Flashlight* (`item/FlashlightItem`, `item/Flashlights`): glass, iron ingot, capacitor cell; comes
  with a full cell. Use (or the light key, **L**) switches it; switched on with the cell spent, it takes
  a fresh capacitor cell from the inventory; sneak-use puts a fresh one in at any time. A cell is spent
  whole and lasts 10 minutes of light (12,000 ticks), shown by a charge bar. The beam is three invisible
  lights down the line you look along (brightness 8, 7, 5 at 2, 5 and 8 blocks), stopping at the first
  wall: about five wide, fading out around ten blocks.
- *Flashlight space suit helmet* (`item/FlashlightHelmetItem`): a suit helmet and 2 flashlights. Still a
  suit helmet in every way. The L key switches it; use a capacitor cell while wearing it to put the cell
  in. Its beam is five lights out to 19 blocks, brighter, so it lights about twice as far and wider.
- *Held lights reworked for this* (`block/HeldLight`, `HeldLightBlock`): a player can now carry several
  light points at different levels, and the invisible light block takes its level from a state property.
- *L key* (`client/LightKey`): bound to L by default, as asked. L is also vanilla's advancements key;
  while both are on L, L switches the light and does not open advancements. Rebinding either in Controls
  separates them.
- *Darker nights and dust storms* (`RedPlanetSkyEffects.adjustLightmapColors`): the sky's share of the
  light is cut by up to 85% at midnight and 55% in a full storm (combined, they stack). Block light is
  untouched, so lamps, glow sticks and the flashlights light the dark normally. Caves are as before.
- *Solar panels* (`SolarPanelBlockEntity`): a panel standing straight on regolith (or loose or scorched
  regolith) gathers dust twice as fast. The new **Solar Scaffold** (2 hull frames; an open truss with a
  grating deck) lifts it off the ground. A panel under a glass roof (sky light still reaching it) makes
  85% of its open-sky output; if the room it is in holds air (40% O2 or more) no dust settles at all, and
  the moment that room loses its air the panel is fully dusted.
- *Airlock Controller* (`habitat/AirlockControllerBlock`, `...BlockEntity`): an air monitor, a cable and
  an iron ingot. A wall panel; press it (or give it a redstone pulse) and its airlock is pumped down or
  filled over 3 seconds. It works on the room on the far side of the wall it is mounted on, or if there
  is no closed room there, the room it is in; only rooms of up to 256 blocks, so it can never empty a
  habitat. Pumping down puts the air into storage tanks touching the airlock, then into the room the
  panel is in up to full, and vents the rest. Filling takes air from those tanks, then from the panel's
  room while it stays above 75% O2. Its lamp: green full, red empty, amber cycling, dark when it finds
  no airlock. One on each side of the airlock, as asked.
- *Supply lockers with machines* (`block/LockerLinks`, `SupplyLockerBlock.LINK`): a wrench steps a locker
  through *input* (as placed), *output* and *off*, shown by a small blue, orange or no light on its door.
  An input locker touching a fabricator counts as more input: its contents show in the recipe list and
  pay for crafts after the input slots. A fabricator's finished items go into an output locker once its
  own outputs are full. The fabricator screen has a **Locker** button that opens its input locker. A
  recycler tops its input slot up from an input locker once a second (one kind of item at a time) and
  puts results into an output locker when its output slot is full. Locker sides are set on the locker,
  not the machine, because a machine's face hidden behind a locker cannot be clicked.
- *Plants die in thin air* (`farming/PlantDeath`): this is also the owner's own idea about 40% O2. Below
  40% O2 they die at once: leaves wither, logs stay, potatoes, carrots and beetroot pop out as their
  harvest, everything else that grows is gone. Inside a room it happens in the same round that boils
  off its water (`Decompression.boil`), a layer at a time; a plant placed where there is no air dies
  as it is placed; one missed dies the next time it tries to grow.
- *Pneumatic Door* and *Pneumatic Viewport* (`block/PneumaticDoorBlock`): 2 hull frames and a cable (and
  a glass for the viewport, which has a small window in its upper half). A door underneath, so it holds
  air shut and lets air through open, and works by hand or redstone. Open, it slides into the wall on its
  hinge side: only a one-pixel edge is left in the doorway. It snaps open rather than animating the slide.
  Its sound is a new electric whoosh.
- *Hull frames are craftable*: 1 iron ingot for 4, since the pneumatic doors and the scaffold need them.
- *Grit on glass* (`client/GritSound`): a looped patter of sand on glass while a storm blows: at full
  volume outside, half volume indoors within 3 blocks of glass with open sky on one side. The visor's
  "tink" on each point of suit wear still plays on top.
- *Supply locker recipe*: 4 hull plating.
- *Palm Reader*: glass, iron ingot, cable. A hand-sized scanner plate on a wall, floor or ceiling: a
  button underneath (one second of signal), with a chime.
- *Copper*: **Copper Ore** in rust stone (16 veins of 8 a chunk, y -16 to 96), any pickaxe, drops vanilla
  raw copper and is tagged as copper ore. The fabricator smelts raw copper to a copper ingot.
- *Signal Wire* (`power/SignalWireBlock`, `SignalNetworks`): 1 copper ingot for 8. Thin copper line that
  joins into networks; the whole network carries the strongest signal fed into any part of it, at full
  strength, however long. It gives its signal to the blocks it touches (not through them). Glows red
  while carrying a signal. Air passes it, like the cable.
- *Sealed Signal Wire*: a signal wire and a hull plating for 2. A full, airtight block in the same
  network, carrying the signal through every face.
- *Loose Regolith*: paler regolith that falls like sand. About 13 single blocks a chunk replace regolith
  in the top three layers, and one chunk in 50 has a drift (a disk 2–6 blocks across and up to 5 deep,
  roughly 10–200 blocks).
- *Bone meal from the recycler*: 4 saplings, 8 crops, 12 seeds or 6 of any other food make one.
- *Rock heaps*: done earlier the same day (the rock pile feature).

**New sounds** (`tools/gen_sounds.py`): pneumatic door, pressure equalising, airlock cycle, grit on glass.
**New textures** (`tools/gen_textures.py`): all of the above. The ship door's item and upper half lost
their porthole.

**Not done:**
1. *Dense stone needing a titanium pickaxe, and dense regolith that wears iron shovels* ("maybe"
   ideas). The titanium pickaxe and shovel exist now, but meteor rock is iron-pickaxe rock as the issue
   asked, and there is no titanium-only stone or dense regolith in the world yet. Where should they
   generate?
2. *The pneumatic doors' slide is not animated*: they snap open. A smooth slide needs a block entity
   renderer.

**Verified** (throwaway `world-r6-test`, deleted after; `runServer` + `runClientAutoJoin`, with
`-PwithInventoryMods=false`, because Mouse Tweaks crashes datagen and the test runs):
- All 1356 recipes load, the new ones included; datagen and the logs show no missing models, textures or
  errors.
- Signal wire: a lever lit a redstone lamp 35 blocks of wire away; every piece read power 15; a sealed
  signal wire in the line carried it; breaking the line put the far end and the lamp out.
- A 75-block hull-plating room at 100% with a 45-block empty airlock behind a shut door: standing in the
  door's block on the room's side read "Breathable" and the oxygen stayed at 600/600; on the airlock side,
  "Not breathable".
- Opening that door by hand: the rooms evened out at 61.5% and the player beside it was pushed 0.7 blocks
  toward the airlock; the screenshot shows the gust of cloud.
- Airlock controller on the room's side of the wall: with both at 62.5% it pumped the airlock to 0 and the
  room to 99.5%; pressed again, it filled the airlock from the room until the room reached 74.5% (airlock
  41.7%) and stopped. Lamp red ("vacuum") throughout, as both were under 70%.
- Pumping down an airlock with potatoes (ripe), oak leaves, an oak log and a poppy in it: 4 potatoes on
  the floor, leaves and poppy gone, the log still there.
- A fabricator with empty inputs and an input locker of iron, glass and capacitor cells listed the
  flashlight among others; queueing one took its materials out of the locker; the Locker button opened the
  locker. **Found while testing:** queueing first checked only the fabricator's own slots and refused;
  fixed (`FabricatorBlockEntity.enqueue`).
- Midnight outdoors: near black under the stars; with the flashlight on, the ground ahead lit (screenshots).
  The flashlight's charge ran down while on (12000 → 11640).
- A meteor on flat ground: crater, 25 dense rock, 3 hematite at the heart, 8 impact slag in the rim and
  scorch.

**Not verified:** the flashlight helmet and the L key; the grit sound and the darkness in a storm; the
pneumatic doors' models and slide; the palm reader; the recycler with lockers and output overflow; solar
panels under glass and on regolith; loose regolith and copper ore in new terrain; a shower's meteors all
from one side; the bone-meal recipes in the recycler (they load); multiplayer.

### 2026-12-02 — Dense stone and dense regolith, deep underground

Owner, on where titanium-only dense stone and dense regolith should generate: "Deep underground".

- **Dense Stone** (`dense_stone`): dark, layered deep rock, hardness 6. Tagged as needing a diamond-grade
  tool, which on this planet means the titanium pickaxe (an iron pickaxe gets nothing from it). Blobs of up
  to 48 in the rust stone from bedrock up to y -8, about 10% of the rock there. It only replaces rust
  stone, and ilmenite still generates up to y 40, so titanium is always reachable with an iron pickaxe.
- **Dense Regolith** (`dense_regolith`): packed, dark regolith with pale grit, hardness 1.5. Any shovel
  digs it, but anything but a titanium shovel takes 2 extra points of wear a block (`block/DenseRegolith`,
  `Tuning.DENSE_REGOLITH_EXTRA_WEAR`). Pockets of up to 32 in the rust stone from y -48 to 16.
- Both drop themselves, are in the creative tab, and caves and canyons cut through them.

**Verified** (throwaway `world-r7-test`, deleted after): a 32×32 area generated 5,971 dense stone below
y -8 at the first setting (about 21%, so its count was halved) and 789 dense regolith between y -48 and 14,
with ilmenite still present above y -8.

**Not verified:** mining either in game (an iron pickaxe failing on dense stone, the extra shovel wear).

### 2026-12-02 — Electronics: silica, circuit boards and the Machine Block

Owner: "Let's start building!", after designing the electronics tier in `docs/electronics.md`
(decisions there: real names, gate existing machines, copper only from ore plus a starting stock, the
first circuit board is crafted, every machine needs a Machine Block, battery cells in the battery, the
basic solar panel left alone).

- *Chalcopyrite Ore*: the existing Copper Ore is renamed on screen only. Its id stays `copper_ore`, so
  worlds and its generation are unchanged.
- *Silica Deposit* (`silica_deposit`): pale banded seams. Replaces rust stone **and** regolith, veins of
  14, 6 a chunk, y 0 to 128 peaking at 64. Any pickaxe; drops 2–4 silica (Fortune adds more, Silk Touch
  gives the block). Tagged `c:ores` and `c:ores/silica`; meteors may dig through it; caves cut it.
- *Items* (all fabricator recipes): **Copper Wire** (1 copper ingot for 6), **Silicon Wafer** (2 silica,
  160 ticks), **Circuit Board** (3 wire, a wafer, 1 iron), **Motor** (3 wire, 2 iron, 1 titanium; nothing
  uses it yet, it is for the machines to come), and vanilla **Redstone** (1 wire and 1 silica for 2), so
  redstone can be had at last. Silica is tagged `c:gems/silica`, the wafer `c:silicon`.
- *Silica from the recycler*: 64 loose regolith for 1 silica (`recycling/silica_from_loose_regolith.json`).
  64, not the 256 the design suggested, because the recycler's meter only splits evenly by divisors of
  40,320.
- *Machine Block* (`machine_block`): 4 iron. A plain casing that holds air, so it builds walls too. Every
  machine recipe takes one; where the recipe had 4 or more iron the block replaces it:
  oxygen generator (block, 2 titanium, 2 glass, **circuit board**), charge controller (block, titanium,
  2 cable, **circuit board**), capacitor bank (block, 2 titanium, 2 hull plating, **4 capacitor cells**),
  CO₂ scrubber (block, titanium, cable), resistor bank (block, 2 cable), fabricator (block, 2 iron,
  2 titanium, 4 hull plating), recycler (block, 2 hull plating), storage tank (block, 2 titanium, duct).
  The wall and handheld air monitors gain a circuit board, but no block. The basic solar panel is
  unchanged. Neither the fabricator nor the recycler needs a circuit board, and both come in the locker,
  so nothing can lock a player out.
- *Supply locker*: 4 copper ingots.
- *Survival Manual*: three new pages after titanium (copper and silica, the recipes, machine blocks);
  the capacitor bank and charge controller pages give the new recipes, and the bio dome page no longer
  quotes the generator's.
- *Textures* (`tools/gen_textures.py`): silica deposit, machine block, and the five items.

**Verified** (throwaway `world-elec-test`, deleted after; `runServer` + `runClientAutoJoin`,
`-PwithInventoryMods=false`):
- All 1363 recipes load (1356 + 7 new), no errors; datagen clean.
- 16 fresh chunks: 39 to 107 silica deposits a chunk between y 0 and 127 (about 66); in four of them
  70–87 copper ore and 136–177 hematite.
- Mining a deposit with a pickaxe (`/loot ... mine`): 3, 2, 2 and 4 silica.
- Fabricator with an input locker: crafted copper wire (×2, 12 wire), a silicon wafer, 2 redstone, a
  motor, a machine block and a circuit board, each taking exactly its ingredients from the locker. With
  4 iron, 2 titanium and 2 glass but no circuit board, the oxygen generator was **not** offered. With 2
  machine blocks, a circuit board, 4 titanium, 2 glass, 4 capacitor cells and 2 hull plating it made an
  oxygen generator and a capacitor bank and left the locker empty.
- Recycler fed 64 loose regolith: one silica in its output.
- Screenshots: the three blocks side by side; manual pages 19, 20, 21, 24, 25 and 30 all fit.

**Not verified:** silica deposits as seen in canyon walls and on the surface in new terrain; JEI pages
for the new recipes; multiplayer with two players' lockers.

**Noticed, not changed:** the recycler's meter is labelled "Iron powder" whatever it grinds, so it says
iron powder while making silica (and bone meal, from before). Changed in the next entry
([MODLOG.md:2380](MODLOG.md#L2380)).

### 2026-12-02 — Recycler: says what it is making, holds one result, Clean button

Owner: "change the recycler to say what it's making. If there's some iron powder in the recycler, it
should not process other things that don't give iron. There should be a "clean" button that discards
the buffer so the player can start recycling something else".

**Changed.**
- *The meter's label* names its result: "Making: Raw Iron", "Making: Silica", "Pressing: …" while
  compacting, "Empty" when there is nothing in it. The result is synced as a seventh ContainerData slot
  (`DATA_PENDING`, the item's registry id, -1 when empty). The tooltip explains the bar, and when the
  input holds something with a different result the label turns orange and the tooltip says it waits
  until that result is done or Clean is pressed. Lang keys `powder` and `powder_hint` are replaced by
  `empty`, `empty_hint`, `making`, `making_hint`, `blocked_hint`, `clean`, `clean_hint`; `compacting`
  now takes the item name.
- *One result at a time.* `tickWork` already refused to grind an input whose result differs from a
  part-full meter. New: hoppers, pipes and input lockers will not feed such an input in at all
  (`RecyclerBlockEntity.accepts`, used by the automation handler and `feedFromLockers`), so they no
  longer clog the input slot with something that cannot run. The player's own hand is not stopped; the
  screen says why it waits.
- *Clean button* left of the meter (inactive when the meter is empty). It uses vanilla's menu-button
  packet (`RecyclerMenu.clickMenuButton`, as the resistor does), so no new payload or protocol bump.
  It throws away the meter, its result, the compacting time and the current item's progress; the input
  and output slots are untouched. What the meter held is lost.

**Verified** (throwaway `recyclertest`, deleted after; `runServer` + `runClientAutoJoin`,
`-PwithInventoryMods=false`), with the meter seeded half full of raw iron by `/data merge`:
- A hopper of 8 loose regolith (silica) on top: nothing entered; the meter stayed at 20160.
- A hopper of 8 regolith (raw iron): all 8 went in and were ground, meter +2520 (8 × 315).
- 16 loose regolith put in by hand: not ground; label "Making: Raw Iron" in orange (screenshot).
- Clean pressed: the 16 were then ground, meter 10080 (16 × 630) toward silica, label "Making: Silica"
  (screenshot).

**Not verified:** input lockers (they use the same `accepts` check as the hopper); the tooltips (the
harness does not move the mouse); the Clean button's inactive look on an empty meter.

### 2026-12-02 — Building pack: stone shapes, bricks, sintered regolith, hull variants, wall panels

Owner: "Let's do the building pack" (content-ideas.md batch 1: D1, D2, D4, D7, D13). 31 blocks, all
decorative; no new systems.

**Blocks** (`RedPlanetBlocks`, "Building pack" section):
- *D1:* stairs, slab and wall for rust stone and for rust cobblestone.
- *D2:* rust stone bricks and rust stone tiles, each with stairs, slab and wall; rust stone pillar
  (rotates like a log); chiseled rust stone (a framed, ringed planet).
- *D4:* sintered regolith bricks with stairs, slab and wall. **Holds air**, where the regolith it is
  baked from leaks: the first sealing block that costs no metal.
- *D7:* ribbed and riveted hull plating, each with stairs, slab and wall. Not in `ship_hull` (they are
  made, not salvage).
- *D13:* habitat wall panel, seamed panel and trimmed panel (blue skirting band). White, metal, stone
  pickaxe like hull plating.

**Air:** everything seals except the rust cobblestone shapes, which join `leaks_air` like vanilla's
cobblestone shapes.

**Recipes** (fabricator, 37 files). Shapes at stonecutter rates: 1 block → 1 stairs, 2 slabs or 1 wall,
20 ticks. This also adds the **missing recipes for hull plating and scorched hull plating stairs, slabs
and walls**, which existed as blocks but could not be made. Bricks, tiles, pillar and chiseled: 1 rust
stone each. Sintered bricks: 1 regolith, 100 ticks. Ribbed and riveted: 1 hull plating each. Wall panel:
2 hull plating + 1 silica → 2 panels, 60 ticks (content-ideas.md said gypsum, which does not exist yet;
silica is the white stand-in). Seamed and trimmed: 1 panel each.

**Also:** tags (pickaxe; stone tool for the metal ones; `walls`, `stairs`, `slabs`), slab loot drops
two from a double, 11 textures in `tools/gen_textures.py` (the unrelated `cryo_panel.png` drift was
reverted again), lang names, creative tab. `RedPlanetBlockStates.shapes()` makes the shapes for a block
whose cube is made elsewhere; it must run after that cube, since a slab's double model is the cube.

**Verified** (throwaway `buildtest`, deleted after; `runServer` + `runClientAutoJoin`):
- 1400 recipes load (1363 + 37), no errors; no missing models or textures in the client log.
- Screenshots of every block, shape and the horizontal pillar; walls join their neighbours.
- On the planet, a hollow 5×5×5 box of sintered bricks with one face of trimmed panels and one of
  ribbed hull: sealed (27 blocks). One wall block swapped: rust cobblestone slab and rust cobblestone
  wall leak; rust stone brick slab, rust stone wall and riveted hull stairs seal; plain regolith leaks.
- `/loot ... mine`: double sintered slab drops 2; pillar, ribbed wall, seamed panel, cobblestone
  stairs and tiles drop themselves.

**Not verified:** crafting each recipe in the fabricator (they load, in the same format as working
ones); the stone-pickaxe requirement on the metal blocks (`/loot mine` ignores tool tier); JEI pages.
The Survival Manual does not mention sintered bricks yet.

### 2026-12-02 — Wrench modes and machine sides; gas stacks

Owner: "commit and start on the gas system and wrench & sides". Built from
[docs/wrench-and-sides.md](docs/wrench-and-sides.md) (all of it but the client face highlight and Jade)
and the first part of [docs/gas-system.md](docs/gas-system.md) (decision 1: stored air becomes a stack).

**Face settings.** `PowerSides` is now `power/MachineSides`: one setting per face for each resource a
machine has (items, power, gas; fluids reserved). Settings: input, output, disconnected and the new
**input/output**, added last so saved numbers keep their meaning. Power still saves under `sides`;
items and gas under `item_sides` and `gas_sides`. A missing tag means the defaults, so old machines
behave as before.

| Machine | Power | Items | Gas |
|---|---|---|---|
| Battery, charge controller | in, out, both, off | — | — |
| Fabricator, recycler | in, off | both (default), in, out, off | — |
| Oxygen generator | in, off | both (default), in, out, off | out (default), off |
| CO2 scrubber | — | in, off | — (still uses any duct it touches) |
| Storage tank | in, off | — | both (default), in, out, off |
| Duct, sealed duct | — | — | joined / cut, per face |

- **Items:** each face sees all of the handler, only its insert side, only its extract side, or nothing
  (`MachineSides.items`, used by every item capability in `RedPlanetCapabilities`).
- **Power both ways** (batteries and charge controllers only, decision 5): a face that takes and gives.
  Between two such faces power only evens out, from the fuller to the emptier, never back and forth:
  `EnergyPush.toSideBalanced` directly, and `PowerNetworks.deliver` caps what it hands both-ways storage
  when the push came from one (`EnergyPush.limitFor`). Solar can still overcharge a both-ways battery
  face.
- **Gas:** `DuctNetworks.gasFace` / `joined` decide every duct join, and both ends must agree. A
  generator sends nothing down a disconnected face; a tank is filled only through a face that takes in,
  lets air out down a duct only through a face that gives out, and pumps through its gauge-side duct
  only if that face takes in. Duct faces cut with the wrench are block state (`cut_north` …), so the
  arm and the network follow. Supply vents have no setting of their own: cut the duct behind one.
- **Kept on the item** (decision 3): a `redplanet:machine_sides` component, set only when a setting
  differs from a new machine's, so plain items still stack. Copied by every machine's loot table
  (scrubber and resistor now copy it too).

**Wrench.** Mode on the stack (`redplanet:wrench_mode`, absent = power, decision 1). Sneak-use in the
air (or at a block it does nothing to) steps items → power → gas; fluids is skipped (decision 2).
Action bar "Wrench mode: Gas", tooltip line, and a coloured band under the jaw (blue, yellow, green;
item property `redplanet:mode`, three models, three textures from `tools/gen_textures.py`). Use on a
face: "North face · Gas: Disconnected"; on something without that kind of connection: "Recycler has no
gas connection", and nothing changes. On a pipe duct, a click on an arm means that arm, whichever of
its sides was hit (`DuctBlock.armAt`); otherwise cutting the link to a tank needed a click on the far
end of the arm. Sneak-use still picks machines up in any mode. Manual page 21 rewritten.

**Gas stacks.** `gas/Gas` (o2, co2, h2, ch4) and `gas/GasStack` (an amount of each) replace `StoredAir`
on the storage tank item. The component is still `redplanet:stored_air`; it now writes
`{gases:{o2, co2}}` and still reads the old `{air, co2}`. Nothing makes hydrogen or methane yet.

**Verified** (throwaway world, deleted after; `runServer` + `runClientAutoJoin`):
- Generator + RTG + duct to three tanks: the default tank filled (70.8 in a minute); one with every gas
  face disconnected and one with only its duct face on output stayed at 0.
- Wrench through the client: mode cycles items → power → gas → items (survival and creative, aiming at
  air or a machine). On the generator's north face: power → disconnected, items → input, gas →
  disconnected, each saved in its own tag. Screenshots: blue band and "North face · Items: Input"; green
  band and "South face · Gas: Disconnected"; "Recycler has no gas connection".
- Picked up with the wrench and placed again, the generator kept all three settings (and its power).
- Hoppers over two fabricators: the default top face took 5 iron; a top face set to output refused it.
- Two batteries touching through both-ways faces, 40000 and 0 FE: evened out to 20100 / 19900 and
  stopped there.
- A click on a duct's south arm cut that face (`cut_south=true`, arm gone); the tank behind it, emptied,
  stayed empty with the generator running.
- A storage tank item in the old `{air:100, co2:10}` form placed as 100 air, 10 CO2, and was written
  back as `{gases:{o2:90, co2:10}}`.

**Not verified:** a charge controller face on both ways (same code as the battery's); both-ways storage
evening out across a cable network (only tested face to face); the tank pumping through a duct with its
gauge face set to output only; an unexplained oddity in the first client run, where the mode ended on
items after two cycles, which did not happen again in three repeat runs.

**Not built from the designs yet:**
- Wrench: the outline of the aimed face in the mode's colour, and Jade/WTHIT face readouts.
- Gas system: networks typed by gas, one gas per tank, the hydrogen and methane tanks (1 block tall)
  and the 2-block-tall air tank, the 1-bucket fluid buffer, a gas capability for other mods. With no
  hydrogen or methane source in the game these would do nothing yet; they come with the electrolyzer.
  **Conflict to settle:** decision 5 makes air tanks 2 blocks tall, decision 6 says existing worlds see
  no change; the storage tank is 1 block today.

### 2026-12-02 — Gas tanks and typed duct runs; wrench readouts; copper stains

Owner: "Commit everything uncommitted. Keep going on the rest of the gas system, wrench extras, and
green stains". Committed the earlier work as 5cf85dd, then built the next parts of
[docs/gas-system.md](docs/gas-system.md), the rest of [docs/wrench-and-sides.md](docs/wrench-and-sides.md)
and the green stains from [docs/electronics.md](docs/electronics.md).

**Hydrogen and methane tanks** (decisions 2, 4 and 5 of the gas design). `habitat/GasTankBlock` and
`GasTankBlockEntity`: one block tall, hold `Tuning.GAS_TANK_CAPACITY` (100, placeholder) of their own gas
and nothing else. Gas faces like the storage tank (both by default, in, out, off). Every 10 ticks a tank
fills, through each face that gives out to a duct, every tank of its gas on that run that takes in and
is emptier: half the difference, at most `Tuning.GAS_FLOW_PER_TICK` (1.0, one limit for every gas) a
tick, so tanks on a run end up equally full. They keep their gas and face settings when mined or picked
up (`redplanet:stored_air` now holds any gas). Comparator output by fill. Fabricator recipes: hydrogen
tank from 3 titanium and a duct, methane tank from 4 iron and a duct. Textures: the storage tank's shell
with red bands (hydrogen) or yellow-orange bands (methane), and a valve top. Nothing makes these gases
yet, so for now they only matter once the electrolyzer and the Sabatier reactor exist.

**Typed duct runs.** `DuctNetworks.Network` records the kind of gas each thing it joins holds
(`kindOf`: air for vents, scrubbers, generators and storage tanks; its own gas for a gas tank). A run
that joins two kinds carries nothing at all: it reports no vents, air tanks or gas tanks, so generators,
storage tanks and scrubbers on it stop too, until the run is cut apart with the wrench. A gas tank on
such a run says so (block state `blocked`, a red line in Jade and WTHIT). Air-only runs are unchanged
(decision 6).

**Gas capability.** `gas/GasHandler`, registered as `redplanet:gas` (sided) for storage tanks and gas
tanks, each face as its gas setting says (`GasHandler.onFace`). Insert takes a gas stack and refuses any
gas of another kind; extract gives the tank's mixture. Nothing in Red Planet calls it yet; it is there
for the electrolyzer and Sabatier, and for any mod that looks for it.

**Wrench readouts.** Holding a wrench, the face you aim at is outlined in the mode's colour and its
setting is written under the crosshair, "North face · Gas: Input" (`client/WrenchOverlay`), on any block
the wrench does something to in that mode (machines, ducts in gas mode, sealed cables in power mode).
Jade and WTHIT add the block's faces grouped by setting ("Faces · Gas", "Input/Output: Bottom, Top…").
To make this work on the client, every machine with face settings now sends them to clients
(`MachineSides.updateTag`, and a block update whenever a face changes); before, most machines sent
nothing.

**Copper stains** (electronics design, "second pass"). `Copper-Stained Rust Stone`, rust stone with
green streaks running down it. `worldgen/CopperStainFeature`, in every other chunk of the planet: looks
at up to 64 surface columns for a cliff edge (a drop of 4 or more to one side), streaks the exposed face
below it green, 1 to 3 wide, and buries a vein of 6 to 12 chalcopyrite ore 3 to 6 blocks into the cliff
behind and below the stain. The stain also covers exposed regolith on the face: on this planet's
slopes the surface rule caps the top 2 to 3 blocks of every cliff with regolith, and a stain on rust
stone alone almost never had anything to land on. Drops itself; pickaxe.

**Verified** (throwaway world, deleted after; `runServer`, RCON, `runClientAutoJoin`):
- Two hydrogen tanks on a duct, 80 and 0: 40 and 40 within a share.
- An air storage tank added to that duct: 90 and 10 stayed put, tank `blocked=true`. Removed: 50 and
  50, `blocked=false`. A methane tank under the duct: blocked again, both tanks unchanged.
- A methane tank holding 50, mined by `/loot`: the item carries `{gases:{ch4:50.0}}`.
- Stains: 256 × 256 blocks of fresh planet terrain had 13 cliff edges found, 7 stained (1 to 5 blocks
  each), with copper ore behind them. The first two tries found none: the feature then needed a drop of
  5 under one random column, and only stained rust stone.
- Client, wrench in gas mode at a hydrogen tank: green outline on the aimed face, "North face · Gas:
  Input/Output" under the crosshair, Jade listing the faces, the fill and the mixed-run line. After a
  wrench click, both showed "Input" for the north face at once.

**Not verified:** WTHIT (built against, not run; the dev client runs Jade); the gas capability from
outside (nothing calls it yet); the outline on duct arms and sealed cables; tanks set to output only
refusing gas from the run; how stains look from a distance in normal play (they are small on gentle
slopes). The Survival Manual does not mention the new tanks yet.

**Not built:** air tanks 2 blocks tall (decision 5 conflicts with decision 6, waiting on the owner);
fluids (reserved; nothing uses water from pipes yet); a Mekanism chemical bridge.

### 2026-12-02 — Water: pipes, ice melter, electrolyzer, algae bioreactor; 2-tall air tanks; copper cable; Mekanism bridge

Owner: "Break existing worlds, air tanks should be 2 tall. Finish gas, including the mechanism bridge.
Do the copper cable. And start working on m1-m4". That settles the decision 5 / 6 conflict in
[docs/gas-system.md](docs/gas-system.md) in favour of 5, finishes that design (fluids, the Mekanism
bridge), answers open question 1 of [docs/electronics.md](docs/electronics.md), and builds M1 to M4 of
[content-ideas.md](content-ideas.md). The water decisions are in
[docs/water-and-air.md](docs/water-and-air.md).

**Air storage tanks are 2 blocks tall** (breaks existing worlds on purpose). `StorageTankBlock` has a
`half` (lower, upper), like a door: placing it needs room above and puts the upper half there; breaking
or picking up either half takes the whole tank, which drops once (from the lower half, which holds the
air, power and faces). An old 1-block tank grows its upper half by itself when there is room above it,
so a loaded old world keeps its tanks; one with something on top stays 1 tall until that is moved. Both
halves work with rooms, ducts, cables, comparators and the wrench, all for the lower half. New textures:
the shell has its bottom band on the lower half and its top band on the upper.

**Copper cable.** A second cable tier, `Copper Cable`, from 2 copper wire and a silica (4 at a time).
Cables now have a throughput: iron 400 FE/t (`Tuning.CABLE_THROUGHPUT`), copper 4000 FE/t
(`Tuning.COPPER_CABLE_THROUGHPUT`). A network carries in a tick what its weakest cable carries, shared by
everything it delivers to that tick (`PowerNetworks.Network.limit`); sealed cables count as iron. Before
this, cable had no limit, so existing iron-cable bases above 400 FE/t now need copper. The item tooltip
gives the number.

**Fluid pipes** (M2, gas decision 3). `fluid/FluidPipeBlock` (thin, 6 px) and `SealedFluidPipeBlock`
(a full block of lagged wall), one `FluidNetworks` network per touching run. A run holds one bucket
(`Tuning.FLUID_PIPE_BUFFER`, 1000 mB) of one fluid, whatever its length; anything pushing into a pipe
fills that, and each tick it is shared out evenly to the run's endpoints that take fluid in (NeoForge's
fluid capability, so other mods' tanks and pipes join too). **Water boils:** on the planet, a run with
any open pipe outside a pressurised room (`SealedRoomCheck.water`) is exposed, checked every 2 seconds
over up to 64 of its pipes; water put into an exposed run boils off at once, with a hiss and steam.
Sealed pipes never boil. The wrench has a **fluids mode** now (aqua band; items → power → gas → fluids):
it cuts and joins pipe faces as gas mode does ducts, and steps machines' fluid faces. Recipes: 4 pipes
from 2 iron; sealed pipe from a pipe and hull plating.

**Ice melter** (M1). Melts ice into water at 10 mB/t for 20 FE/t into an 8000 mB tank: ice 1000 mB,
packed ice 9000, blue ice 81000, snow block 500, snowball 125, permafrost 1000. Pushes water out of its
fluid faces (output by default). Use it with ice to load it (hoppers too), with an empty bucket to take
water. Its own tank is heated, so it works outside; open pipes from it outside will not. Machine block,
titanium, 2 iron, a pipe.

**Electrolyzer** (M3). Splits 5 mB of water a tick for 30 FE/t. A bucket makes 10 blocks of oxygen and 20
of hydrogen. Water comes in through its fluid faces or a bucket. **Hydrogen goes out of its back, oxygen
out of every other face** (`gas/GasPorts.offer`): into a duct (oxygen feeds the run's rooms through
supply vents first, then its air tanks; hydrogen fills the run's hydrogen tanks), into anything with our
gas capability, or into Mekanism. A duct on its back carries hydrogen and one elsewhere carries air
(`DuctNetworks.kindOf(state, face)`), so the two never meet in one run. It holds 10 blocks of oxygen and
20 of hydrogen, and stops ("Nowhere to put its gas") when either is full. Machine block, 2 titanium, 2
copper wire, a circuit board.

**Algae bioreactor** (M4). A glowing green tank (light 7 while growing) that must touch a room. It turns
the room's CO₂ back into usable air at about three people's breath (`Tuning.BIOREACTOR_CO2_PER_TICK`,
via the new `AirSpaces.photosynthesise`; pressure stays the same), uses 1 mB of water a tick from a
2000 mB tank, and needs light: daylight on its top, or 10 FE/t for grow lights. Grows one **Algae** a
minute (food 2, eaten fast, compostable 50%), taken by using it empty-handed or by a hopper. Machine
block, 2 glass, a pipe, copper wire.

All three water machines: face settings for power, items, fluids (and gas on the electrolyzer) that ride
on the item; a status and the water held in Jade, WTHIT and when used empty-handed; comparator output by
water held.

**Mekanism bridge.** `compat/mekanism/MekanismGas`, loaded only with Mekanism present: our storage
tanks, hydrogen tanks and the electrolyzer answer Mekanism's chemical capability (oxygen and hydrogen;
Mekanism has no methane or CO₂), and our machines push into Mekanism's tanks and tubes. 1 block of our
gas is 1000 mB of chemical (`Tuning.MEKANISM_MB_PER_BLOCK`). Mekanism drawing from an air tank gets the
oxygen and leaves the CO₂ behind. Built against Mekanism's API only (`compileOnly`); run it in dev with
`-PwithMekanism=true`.

**Verified** (throwaway world on `runServer`, RCON, then `runClientAutoJoin`; world deleted after):
- Ice melter with 16 ice and an RTG → 2 sealed pipes (outside, in vacuum) → electrolyzer with an RTG:
  the electrolyzer filled to 2150 mB within 20 s; a hydrogen tank on its back held 21.3 and an air
  tank on its side 10.65, exactly 2:1.
- One sealed pipe swapped for an open pipe, still outside: no more water arrived; the electrolyzer's
  tank fell from 3410 to 2540 mB as it used what it had, and the melter's tank stayed empty.
- A sealed hull room at 100 % pressure and 10 % CO₂, with a melter → open pipe → bioreactor inside:
  the pipe carried water (bioreactor full at 2000 mB), and the room's CO₂ fell from 7.00 to 6.74 blocks
  in 25 s, as tuned.
- With Mekanism 10.7.19 loaded: hydrogen from the electrolyzer went into a Mekanism basic chemical tank
  (27 000 mB); set to eject, that tank emptied 59 000 mB into our hydrogen tank (59 blocks).
- 2-tall tank: a `setblock` lower half grew its upper half by itself; removing either half removed the
  other; sneak-wrench on the upper half (survival) gave one tank item carrying its 50 blocks of air.
- Client: the five new blocks and the algae item render; the electrolyzer's top shows its blue and
  orange outlets. Wrench in fluids mode at a pipe: aqua outline, "South face · Fluids: Joined", then
  "Disconnected" after a click, and Jade's face list updated.

**Not verified:** copper cable throughput in game (compiled; no load big enough was set up); placing a
storage tank by hand where the space above is blocked; WTHIT; the grow lights' power path and daylight
on the bioreactor separately (it ran, with an RTG on top and no sky); boiling of a long run (more than
64 open pipes) where only some pipes are outside; Mekanism's own tubes (only its tank was tried; a
Mekanism tank placed by command has every side off until set). The Survival Manual and README block
tables do not mention the new blocks yet.

### 2026-12-02 — Survival Manual: the new water, gas and cable pages

The Survival Manual (`survival_manual.json`, text in `en_us.json`, regenerated to
[docs/survival-manual.md](docs/survival-manual.md) by the build) now covers what this batch adds: the
2-tall storage tank, hydrogen and methane tanks and mixed runs, the ice melter and water, the electrolyzer,
the algae bioreactor, copper cable, and the wrench's fluids mode. The manual is 45 pages. The README's
block tables still do not list the new blocks.

### 2026-12-02 — Playtest issues: sealed gas caves, sliding doors, gauges, tilted panels · v0.2.4

The batch from `issues.md`:

- *Sealed, pressurised caves* (`worldgen/SealedCaveFeature`, `habitat/CavePockets`): about one chunk in
  six has a hollow of 3–6 blocks radius somewhere between y −48 and 48, at least 6 blocks under the
  surface, walled all round in rust stone (a shell is laid wherever the rock was not solid or leaks). It
  is filled with `trapped_gas`, an invisible air block with no item. The moment a cell beside it opens,
  the cave becomes a room at 60–120 % pressure (fixed per cave), 95 % CO₂, and the trapped gas turns to
  cave air, so it bursts once. Mined into from outside: bang, gust, a shove away from the hole, and it
  empties in seconds. Mined into from a sealed habitat: the two pool, CO₂ and all.
- *Silica gives experience*: the fabricator's silicon wafer recipe now gives 0.35 per wafer.
- *Copper from stained rust stone*: recycler recipe, 48 stained rust stone to 1 raw copper.
- *Side settings out of Jade/WTHIT*: the "Faces · …" lines shown with a wrench in hand are gone (and
  their lang keys). The wrench's aimed-face readout still shows the face it points at.
- *Doors always blew you back*: when a door opened, its own other half (a new air cell) counted as an
  empty room at 0 pressure beside the doorway, so every opening looked like a full pressure difference.
  The rest of the same opening is now ignored (`AirSpaces.opening`); only real rooms on either side count.
- *Sealed cable*: it already joined on every face; the wrench called an open face "Input". It now says
  "Input/Output".
- *Capacitor bank*: placed with every face Input/Output (was: front Output, the rest Input). The wrench
  cycle starts on Input/Output. Manual page 19 updated. Banks already placed keep their faces.
- *Solar panel on a frame*: a panel on a solar scaffold is tilted 45° on a post, cells toward the player
  who placed it (`FACING`, `FRAMED`); on the ground it lies flat. Putting a frame under a panel, or taking
  it away, tilts or flattens it. Output is unchanged; the shape is four steps.
- *Pneumatic door*: slides over 5 steps of 4 ticks (about a second) instead of snapping (`SLIDE`). Its
  picture rides with the panel. Air gets through from the moment it starts opening until it has slid
  fully shut.
- *Palm reader*: a flat touch screen that no longer presses in. The hand outline is a separate, softly
  lit overlay: red while waiting, green while it gives its signal.
- *Air monitor*: the signal can follow "Nothing (no signal)".
- *Airlock controller*: its face is now a gauge, a lit column as high as the airlock is full (8 steps),
  green when the airlock's pressure is within 5 points of the air on the panel's own side of the wall,
  red when it is not, dark with no airlock. It updates every 4 ticks while cycling. The amber
  "cycling" light is gone. Controllers in old worlds update within a second.

**Verified** (throwaway world on `runServer`, RCON, then `runClientAutoJoin`; world deleted after):
- Datagen clean. A 5×5×5 box of trapped gas in rust stone, high in the air: `redplanet rooms` saw no
  room; after one wall was set to air: one room, 126 blocks, 84.3 %, 95 % CO₂, LEAKING, and the gas was
  cave air; 4 s later it was at 4.6 %.
- Pneumatic door set open: `slide` reached 5 in about a second, upper half matching; set shut: slide 3
  after half a second, 0 after one and a half, both halves.
- Airlock controller against a 36-block room at 50 % with vacuum on its side: `status=unmatched,gauge=4`.
- Client: framed panels facing north, south and east tilt the right way; a panel on the ground is flat;
  idle palm reader red, powered one green; the gauge shows a red column half up.

**Not verified:** a sealed cave found by world generation (only a hand-built one was breached); the
door-knockback fix with a player standing in the doorway (the cause was found in the code, and pressures
on both sides now come only from rooms); the Jade tooltip with a wrench in hand; recipes in game.

### 2026-12-03 — Crashed ship: the remaining blocks (built without an in-game check) · v0.2.6

The unbuilt rows of [docs/crashed-ship-blocks.md](docs/crashed-ship-blocks.md), built to its spec with the
deviations below. Compiles and datagen runs clean; **not run in game** (the owner asked not to).

- *Dead console, flickering console* (`CrashDecorBlock`): a facing box, 10/16 high. The flickering one gives
  light 6. Not the angled screen, and no flicker animation yet.
- *Cable bundle, sparking wire, ship debris, oxygen leak vent* (`FloorDebrisBlock`): thin floor layers, no
  collision, on the leak list. The bundle is plain, not multiface. Sparking wire shocks whatever is in it
  once a second (`redplanet:electric_shock`, 1 damage; cooldown is per world second, not per entity).
  The vent is replaceable, and puffs steam. Ship debris drops 1–3 scrap metal and is one layer, not 1–3.
- *Emergency light* (`CrashDecorBlock`): wall-mounted, light 5.
- *Wrecked seat*: a box. No tilt, no sitting.
- *Emergency oxygen tank* (`EmergencyOxygenTankBlock`): every second, if an adjacent room is short of air it
  tops it up to full and spends one second of its 24000-tick store (about 20 minutes). Not refillable. No
  gauge yet, and no oxygen-source API (none exists).
- *Damaged airlock door* (`DamagedAirlockDoorBlock`, a ship door): starts jammed. Neither hand nor redstone
  opens it. Right-click with 4 scrap metal (held in hand) repairs both halves. Otherwise it says it is jammed.
- *Salvage panel*: 1–3 scrap metal, and a 25% chance of 1 circuit scrap.
- *Black box recorder*: first use grants `redplanet:crash_log` (an advancement with an impossible trigger, so
  it only remembers that it was read) and prints three lines of log in chat. The lore book is not made.
- *Items*: `scrap_metal`, `circuit_scrap` (placeholder art: silica's texture).

Deviation worth knowing: the spec says consoles, the seat, the light and the black box are "Airtight: No". I
made them seal the room instead (they are solid boxes, not thin layers), and only the thin pieces are on
the leak list.

Placeholder textures: every new block borrows an existing texture (hull plating, scorched hull plating, lamp,
gas tank, vent, cable, signal wire). The black-box log lines are placeholder text, written for the mod.

Fix (same day): the damaged airlock door had no item, so the creative tab added an empty stack and crashed
the game the first time the tabs were built (Inventory Tweaks' sort button triggers that). It now has a
two-tall door item like the ship door. Also added the three missing Jade config names (water machine,
storage tank, gas tank).
### 2026-12-03 — Playtest list: solar stands, low cables, access panels, two moons · v0.2.6

Everything on issues.md and ideas.md at the time.

- *Trimmed habitat panel* (`TrimPanelBlock`): named "Trimmed Habitat Panel". The band is on the four sides
  only; top and bottom are plain panel, so no stripe shows on a floor or ceiling. Placed like a slab
  (`half`): against a ceiling, or high on a block's side, the panel is flipped and the band runs along the top.
- *Pneumatic door*: 2 ticks a step instead of 4, about half a second from shut to open.
- *Resistor bank*: no recipe, and hidden in JEI. Still in the creative tab for testing.
- *Cables beside solar panels lie on the ground* (`CableBlock.LOW`): a cable next to a ground panel has its
  core and arms on the ground at the panel's height, and so does a run of cable away from it (`low` counts
  cables from the panel, like leaves count from a log; 7 is a normal cable). A cable rises only toward a
  machine or a solar post, or when anything joins it from above (then it is a normal cable, dropping to the
  ground to meet its low neighbours). Cables in old worlds keep their look until something next to them changes.
- *Solar stand becomes the panel's post* (`SolarScaffoldBlock.MOUNTED`): with a panel on top (or a mounted
  stand), the stand is drawn as a cable-thick post on a foot plate and is a power conduit open on every face,
  so cables plug into it at their usual height. The tilted panel's own post was widened to match. Stacked
  stands under a panel all become post.
- *Broken textures on the crashed-ship blocks*: the dead console, flickering console, emergency light, wrecked
  seat and black box recorder had no item models (horizontalBlock makes none), so they were the missing
  texture in the hand and the inventory. Added.
- *Fabricator side window*: the first input supply locker touching the fabricator is shown as a window to the
  right of the screen (3 × 9 slots, real slots: take, put, shift-click). Shift-click from the inventory fills the
  inputs first, then the locker. The window follows the locker live (`LinkedLockerView` looks it up on every
  access) and hides when there is none. With more than one input locker it shows the first and is titled
  "Locker 1". JEI keeps clear of it. The "Locker" button is gone.
- *Flashlight helmet charge bar*: a third bar right of the oxygen bars, with a bulb, while a flashlight helmet is
  worn: pale yellow on, grey off, amber then red when low.
- *Phobos and Deimos* (`client/Moons`, `mixin/LevelRendererMixin`, `tools/gen_moons.py`): vanilla's moon is
  drawn with a blank texture in the Red Planet's sky only. Phobos, a dark lump with a big crater, crosses
  backwards (west to east) about 2.2 times a day; Deimos, small and pale, drifts the normal way, one lap in
  about five days. Both on slightly tilted paths, additive like vanilla's moon, hidden by rain and storms.
  No phases.
- *Starter chest*: 6 potatoes.
- *Nutrient bar from potatoes and wheat*: 2 potatoes + 2 wheat in the fabricator (`nutrient_bar_from_potato`).
- *Sealed access panel* (`SealedAccessPanelBlock`, `AccessPanels`): an airtight block (iron + hull plating →
  2). Use a cable, copper cable, duct, fluid pipe or signal wire on it and it takes one and becomes the sealed
  block for it; sneak-use with an empty hand takes it back out. Broken or wrenched up, a filled panel drops
  the panel and the conduit. The four sealed blocks still exist (old worlds keep theirs) but are only made
  this way: their recipes are gone, they are out of the creative tab and hidden in JEI, and they are named
  "Sealed Access Panel (Cable)" and so on. Pick-block gives the panel. Copper cable in a panel carries
  copper's throughput (`SealedCableBlock.COPPER`). Manual pages on ducts and water updated.

**Verified** (throwaway world on `runServer` via RCON, deleted after): datagen clean, 1406 recipes load. Cables
beside a panel: low 0, 1, 2 along the run, `panel` arms; a cable placed above the middle one makes it low 7
with an `up` arm, and removing it brings low 1 back; removing the panel decays the whole run to 7. A stand under
a panel is `mounted`, a cable beside it joins with a normal arm, the panel is `framed`; taking the panel off
unmounts the stand and the cable lets go. Copper sealed cable and the flipped trim panel place. Client: starts
and the moon mixin applies with no errors.

**Not verified in game:** the look of any of it (low cables, posts, trim panel, moons, HUD bar, fabricator
window), power actually flowing through a post, filling and emptying a panel by hand, the JEI hiding.

### 2026-12-04 — Playtest list: cables on the ground, solar junctions, crash pieces, signal beacon, solar tracker · v0.2.6

Everything on issues.md and ideas.md at the time.

- *Trimmed habitat panel turns with a wrench* (`TrimPanelBlock.FACING`, new `Wrenchable`): the `half` property
  is now `facing`, the edge the band runs along. Placed as before (bottom, or top when placed high or against a
  ceiling); a wrench steps it bottom → top → upright on the north, east, south and west edges. Old trimmed
  panels reset to the bottom band. `Wrenchable` is a small interface the wrench checks first on a plain use, for
  blocks with a setting of their own.
- *Consoles look like consoles*: a cabinet, a keyboard deck along the front, and a screen housing behind with
  the screen set into it. The flickering console's screen is animated (`console_screen`, 12 frames); the dead
  one is scorched with a cracked dark screen. Hitbox 0,0,2 to 16,16,16.
- *"Took out the air"*: taking a conduit out of a sealed access panel read the item's name after it went into
  the inventory, which empties the stack. The name is read first now.
- *Cables always lie on the ground* (`CableBlock`): every cable has its core and arms on the floor of the block
  (`low=0`). An arm rises to mid height only toward a machine. A cable with anything joined above it is a
  vertical run (`low=7`) and stands at mid height, dropping to the ground to meet the cables beside it. The
  old count from a panel is gone; cables saved with 1 to 6 still draw as low and settle to 0 on the next update.
- *Cables plug into the solar post* (`SolarScaffoldBlock` `north/east/south/west`): the post now stands on a
  junction box (`solar_junction` texture), and a cable on the ground beside a mounted stand plugs into the
  box through a short sleeve on that side. The cable meets it with a ground arm. Same for the solar tracker.
- *Sparking wire hurts*: 2 damage (was 1) and `redplanet:electric_shock` bypasses armour, so the suit no
  longer soaks it. A sting sound and a burst of sparks on each shock.
- *Wrecked seat*: a pedestal, a cushioned seat (`seat_cushion`), one armrest, and a backrest knocked askew.
- *Crash debris on walls and ceilings* (`FloorDebrisBlock.FACING`): oxygen leak, cable bundle, sparking wire and
  ship debris go flat against whatever face they are put on. The leak's gas and the wire's sparks come off that
  face.
- *Emergency light* (`EmergencyLightBlock`): goes on a wall, floor or ceiling, as a casing with a lens. A wrench
  steps it through white, red, slow pulse white and slow pulse red (the pulses are 2-frame interpolated
  textures, 3 seconds a cycle). It gives light level 5 in every mode.
- *Salvage panel*: its own texture, and a tooltip saying what it is for: break it for 1 to 3 scrap metal and a
  1-in-4 chance of circuit scrap.
- *Scrap metal and circuit scrap* get uses and tooltips: 3 scrap metal → 2 hull plating, and 3 circuit scrap +
  copper wire → circuit board in the fabricator; in the recycler, 1 scrap metal → 3 iron nuggets and
  2 circuit scrap → copper wire. Scrap metal still patches a jammed airlock door. Both items have their own
  textures (they borrowed silica's).
- *Reinforced bulkhead recipe*: 4 hull plating + a titanium ingot → 4, in the fabricator.
- *Signal beacon* (`beacon/SignalBeaconBlock`, `SignalBeacons`, `BeaconMarkersPayload`, `client/BeaconHud`;
  idea): stack 3 or more hull frames straight up on it as a mast, and it shows on the HUD of anyone within 128
  blocks (8 chunks). Cap the mast with an *antenna dish* (`AntennaDishBlock`) and it reaches 1024 (64 chunks).
  The marker is an amber diamond along the top of the screen at the beacon's bearing, with the distance under
  it; a beacon behind you is an arrow at the edge you should turn toward. Beacons are saved per dimension so
  they show from far away, where their chunks are unloaded. Each loaded beacon re-reads its mast every 2 seconds
  while players are in the dimension. Use it with an empty hand to read its state. Recipes (fabricator): beacon =
  2 circuit boards + 2 copper wire + 2 hull plating; dish = 3 hull plating + 2 copper wire + a circuit board.
  Network protocol 12.
- *Solar tracker* (`SolarTrackerBlock`; idea): solar scaffold + motor + glass in the fabricator. Put it directly
  under a panel, on the ground or on top of a scaffold tower (the stands under it become post). The panel turns
  through the day: cells east in the morning third, flat at midday, west in the afternoon, and east again
  overnight, waiting for the sunrise. It makes +2 FE/t whenever it is making any power, and nothing extra in
  the dark. It is a conduit with cable sleeves like the solar post.

New textures from `tools/gen_textures_extra.py`.

**Verified** (throwaway world on `runServer` via RCON, deleted after): compile and datagen clean, server starts.
Two cables on stone are `low=0` with `panel` arms; a cable placed on top makes the lower one `low=7, up=cable`
and the top one `low=0, down=cable`. A stand under a panel with a cable to the north is
`mounted=true, north=true`, the cable `south=panel`, the panel `framed`. Scaffold → tracker → panel: the stand
and tracker are both mounted, and the tracker takes a sleeve to the cable beside it. At time 1000 the panel is
`framed, facing=east`; at 6000 it is flat and generating; at 9500 it is `framed, facing=west`. The beacon,
mast and dish place, and the beacon's record is saved in the dimension's data. The trim panel, emergency light
and wall debris states place.

**Not verified in game:** the look of any of the new models (consoles, seat, light, junction, tracker, dish,
wall debris, trim turns), the HUD marker and its bearing, the +2 FE/t in a reading, the wrench cycling by hand,
the shock damage through the suit, and power flowing through a sleeve.

### 2026-12-05 — The open rover, first build · v0.2.7

Owner: "let's start building" the rover designed in [docs/rover.md](docs/rover.md) (decisions there:
a vehicle you ride, open frame, about 4,000 blocks a charge, no riding without a suit, two seats,
climbs 2-block heights). How you get one is left for later, so the rover has **no recipe yet**: it
is in the creative tab and can be given or summoned.

- *Rover* (`rover/RoverEntity`, entity `redplanet:rover`): a `LivingEntity` ridden like a horse, so
  health, step height, gravity and fall damage come with it. 2 blocks wide, 1 tall. The driver's
  client moves it and the server charges power from the distance it moved. W/S throttle (it speeds
  up over about a second; reverse is 40% of top speed), A/D steer (skid steering, turns on the spot
  at half rate), mouse looks about (riders can turn 120° either way in their seat). Top speed
  `ROVER_SPEED` 0.25, 2.5x walking, 10.8 m/s measured; 70% on loose and dense regolith. Step height
  2. Planet gravity applies to it (`PlanetGravity.refresh` now takes any `LivingEntity`). The first
  passenger drives, on the left seat; the second sits on the right. Riders face forward on boarding.
- *Battery*: 120,000 FE, 30 FE a block moved (`ROVER_COST_PER_BLOCK`), so about 4,000 blocks. Flat
  battery: the throttle does nothing. A battery cell used on it adds 9,000 FE (`ROVER_CELL_CHARGE`),
  enough to limp about 300 blocks home.
- *Air and the suit umbilical* (`OxygenSystem`): an air tank of 19,200 (four suit tanks). While a
  rider in a complete suit is seated, the rover pays for their breathing, tops their own air up, and
  refills the worn suit tank by 4 a tick (`ROVER_SUIT_REFILL_PER_TICK`, a minute for an empty tank).
  A full oxygen tank used on the rover pours into its tank. Storms still wear the suit: it is open.
- *Suit required*: you can't get in without a complete suit (creative exempt), and a rider whose suit
  stops being complete is put off with a message.
- *Headlights* (`RoverLights`, `HeldLight`): the light key (L) while driving switches them. A beam
  26 blocks down the rover's heading, dipped 8°, from the same invisible light blocks as the
  flashlight. They shine only while someone drives, and only then draw 2 FE/t.
- *Cargo*: 18 slots, opened by sneak-using the rover (whatever is in hand, bar the wrench).
- *Damage and repair*: 40 health, armour 4. Hull plating repairs 10. Falls hurt it (a 38-block drop:
  40 → 29); hitting a wall faster than 0.3 blocks/tick does too (`ROVER_CRASH_SPEED`). A meteor's
  direct hit wrecks it, as it kills a player (`MeteorImpact.killUnder`). It takes no damage from
  being in a wall or drowning. Players can't hurt it by hitting it (a message says to use the
  wrench); a creative player's hit removes it. Wrecked, it spills its cargo and leaves 4-7 scrap
  metal and 1-2 motors.
- *Rover item* (`rover/RoverItem`, `redplanet:rover`): sneak-use the rover with the wrench to pick it
  up, riders put off first. The item keeps charge (`stored_energy`), air (`rover_air`, new), health
  (`rover_health`, new) and cargo (`minecraft:container`), shown in its tooltip; use it on the ground
  to set it down facing your way. Stacks to 1.
- *Driving display* (`client/RoverHud`): on the right while riding: power, air and hull bars, speed,
  headlights. The way home is the existing signal beacon marker.
- *Charging pad* (`rover/ChargingPadBlock`, `charging_pad`): a 3-pixel plate. Any rover over it
  charges at up to 100 FE/t from the pad's 4,000 FE buffer (cables feed it at up to 200 FE/t; any
  face, the wrench can cut them), and takes on air at 1 block of air a tick from a storage tank
  beside the pad or any storage tank on a duct run touching it. One block of air is 20 suit-tank
  units (`TANK_UNITS_PER_AIR`, from the oxygen generator's two outputs), so a full storage tank (400)
  fills 8,000, under half the rover's tank. Only the oxygen counts; CO2 drawn with it is vented. The
  contact strips light (level 6) while it works. Recipe (fabricator): 4 hull plating, 4 copper wire,
  a circuit board, a duct. Keeps its power when picked up; the wrench picks it up whole.
- Model (`client/RoverModel`, `RoverRenderer`): chassis, four wheels that turn with the ground covered,
  two seats, orange roll bar, console with its screen facing the riders, battery box with the air
  tank across it, headlights, bumper, antenna. It slumps sideways as it is wrecked. Textures from the
  new `tools/gen_rover_texture.py` (entity 256x128, item icon, pad).
- `DevControl`: new `hold forward|back|left|right on|off`, `useentity` and `light` commands, for
  driving in the test client.

**Verified** (throwaway world on `runServer` + `runClientAutoJoin`, deleted after; screenshots in
`run-client-autojoin/screenshots/`): compile and datagen clean. The rover renders as designed
(side, front and seated views). Boarding by using it; riders face forward. Driving forward reaches
10.8 m/s on the HUD and turning works. 30 FE a block: about 60 blocks cost 1,823 FE. The suit tank
went back to 4,800 from the rover's air while seated, then the rover paid only the breathing (about
1 a tick). It drove straight up a 2-block ledge without stopping. Headlights at midnight light the
ground ahead, and the HUD shows them on. Taking the helmet off put the rider off with the message.
Sneak-use opens the 18-slot bay, also with plating in hand. Plating repaired 29 → 40. The wrench
picked it up with charge 18,922, air 5,656 and health 34, and setting it down restored all three.
A full oxygen tank added 4,800 air and a battery cell 9,000 FE. On the pad beside an RTG and a full
storage tank, an empty rover charged and drew 206 blocks of air as 4,120 units in 5 seconds.

**Not verified:** a crash into a wall at speed, a meteor hit, a second player in the passenger seat
and where riders are put off, the headlights draining power, putting items in the cargo bay and
keeping them through a pickup, the pad fed through a duct run (only a tank right beside it), the
cable connection to the pad (only an RTG pushing into it), and how the speed feels to drive.

### 2026-12-05 — The rover restyled as a dune buggy · v0.2.7

Owner: "make it a bit more like a dune buggy kinda look". Only the look changed (`client/RoverModel`,
`tools/gen_rover_texture.py`, the item icon); the rover behaves as before.

- A low orange tub (20x6x36) with a black stripe along each side, and a nose sloping down to the
  front with twin racing stripes.
- Knobbly off-road tyres with five-bolt hubs, standing out from the body: 12-pixel fronts, 14-pixel
  backs. Each pair turns at its own rate for the ground covered (`RoverEntity.wheelSpin` is now
  distance in blocks; the model divides by each radius). Orange fenders over all four, the back
  ones on a side plate down to the tub.
- An exposed gunmetal tube roll cage: a main hoop behind the seats, A-pillars leaning back, roof
  bars, a front and back cross bar, and braces from the hoop to the rear deck. A light bar of four
  lamps on the front of the roof (looks only: the headlights are still the ones that light).
- Black bucket seats with orange piping, backs leaning back; a dash with its screen toward the
  riders and a steering wheel on the driver's side.
- A bull bar across the front carrying the two headlights.
- Battery pack (cooling fins, gold foil top) with the air tank across it on the rear deck.
- A whip antenna with an orange-and-black chequered flag, back corner on the passenger side.
- Seats moved in and down to sit on the new deck (riders at ±0.32, 0.9 up).
- `DevControl`: new `camera first|back|front` command.

**Verified** (throwaway world, deleted after; `run-client-autojoin/screenshots/c_*.png` and
`d_third_*.png`): compile clean; side, front-quarter and rear-quarter views and the seated view all
draw as described; in third person the rider sits inside the cage with the helmet clear of the roof
bars; the suit tank still refills while seated (1,440 → 2,240).

**Not verified:** the look while driving fast or at night, and with two riders.

### 2026-12-06 — Prefab buildings: blueprints, kits, ghosts, one block per tick · v0.2.7

Owner: "I'll build buildings, then blueprint them. Then players can build a prefab block, place it
and they see a ghost of what it'll look like. Then they place all the blocks in the prefab block and
it builds the building, placing 1 block per tick". Design: [docs/prefabs.md](docs/prefabs.md).

- **Blueprints** are vanilla structure files in `data/<ns>/structure/prefab/<name>.nbt`, saved with
  `/redplanet prefab save <name> <from> <to> [north|south|east|west]` (`prefab/PrefabCommands`).
  The front is the side of the box nearest the player unless named; the blueprint is turned so its
  front is north. Every block in the box is kept, air included (air = dig this out), without block
  entity data. Written into the world's generated structures (usable at once) and, from the dev
  checkout, into `src/main/resources`; the player gets a kit for it. Up to 48 blocks a side.
  `/redplanet prefab give <name>` gives a kit.
- **Prefab Kit** (`prefab/PrefabKitBlock`, `PrefabKitBlockEntity`, `PrefabKitItem`): one block for
  every blueprint; the item carries `redplanet:blueprint` and is named "Prefab Kit: <building>".
  The building goes in front of the kit the way the player faced, centred on it, its floor layer
  replacing the ground the kit stands on. A wrench turns it a quarter turn until building starts;
  sneak-wrench picks it up (keeps the blueprint, spills what was loaded).
- **Loading:** use it holding a block it needs (takes as many as it still needs), or empty-handed
  (takes everything it needs from the inventory; in creative, fills it free). One item per block, two
  for a double slab, none for a door's or bed's top half; blocks with no item are left out. Blocks
  already standing where the blueprint wants them cost nothing, so a kit picked up and put back in
  the same place carries on.
- **Building:** starts by itself once loaded; one block a tick, bottom layer first; blocks already
  right are stepped past without spending a tick (up to 256 a tick). Blocks in the way are dug out
  and drop at the kit; unbreakable ones stop it from starting. It waits while someone stands where a
  solid block goes. A last check after the final block; then leftovers drop and the kit is used up.
- **Ghost** (`client/PrefabGhostRenderer`): blocks still to place drawn see-through and blue-tinted,
  blocks to dig out outlined orange, ones it can't dig out red. Drawn up to 96 blocks away.
- **Panel** (`client/PrefabHud`): looking at a kit shows the building's name, what it is doing, and
  each block it needs with how many are loaded, shortest first.
- **Sample blueprint:** Survey Hut (7×5×7: plating floor, habitat wall panels, slab roof, a
  pneumatic door at the front, two glass windows, a lamp). A placeholder until the owner's own
  buildings ship. Fabricator recipe: 4 hull plating + 1 circuit board, 100 ticks. Creative tab lists
  one kit per `Prefabs.SHIPPED` entry.
- Kit texture from `tools/gen_prefab_texture.py`. New Tuning section "Prefab buildings".

**Verified** (throwaway world, deleted after; `run-client-autojoin/screenshots/prefab_*.png`):
compile and datagen clean; the save command picked the front from where the player stood, wrote both
files and gave a kit; a kit facing east showed the ghost, orange outlines on rust stone in the way,
and the materials panel; a bedrock block in the footprint showed "can't be dug out" and kept it from
starting; in survival, using it with 117 wall panels in hand took 64, then empty-handed took the
other 155 items and it started; it built the hut, dug out the rust stone (drops came out at the
kit), and was used up; door, windows, lamp, floor and roof checked block by block, door turned to
face the kit. Facing west then wrench-turned north: built north. Picked up mid-build, materials
spilled; re-placed and turned, it asked only for what wasn't built (36 of 68 walls, no floor, no
door). A server stopped mid-build (34 steps in) finished the building after restarting.

**Not verified:** the panel showing "Building..." on a kit reloaded mid-build (fixed after that
test: it showed the loading text); kits in survival picked up with the wrench (creative gets no
item back, as for other machines); a player standing in the footprint; the fabricator recipe; very
large blueprints (frame rate with hundreds of ghost blocks); a blueprint saved facing east or west.

### 2026-12-06 — Builds tag the MODLOG with their version, and copy it into the manual · v0.2.7

Owner: "edit the gradle build so it puts the version number in the mod log, and copies the mod log
entries to the end of the survival manual markdown file, after its been generated"

A new `stampModlogVersion` task runs on bumped builds (before `manualToMarkdown`). It adds
` · v<version>` to the heading of every dated log entry written after the last tagged one. It edits
headings in place and adds no lines, so the `MODLOG.md#L…` links in issues.md and ideas.md stay right.
Existing entries were tagged by hand from the git tags: one v0.2.4 and three v0.2.6. Everything older
than v0.2.3 has no tag, because v0.2.2 is the first tag and holds 49 entries from earlier builds.
`-PnoBump` builds tag nothing.

When `manualToMarkdown` has written `docs/survival-manual.md`, it appends a "Changes in Red Planet
<version>" section holding the entries tagged with that version. A "Not yet in a numbered build"
section follows it, holding any untagged entries after the last tagged one. Relative links are rewritten
for `docs/`, and the version tag is dropped from the copied headings. `MODLOG.md` is now one of the
task's inputs, so the manual is rewritten whenever the log changes.

**Verified:** `manualToMarkdown` on its own appended the three v0.2.6 entries and listed the rover and
prefab entries as not yet built. Rover links came out as `../docs/rover.md`. Running with
`-PversionBumped=true` on a copy tagged those three as v0.2.6 and left the line count at 3060. The
manual then listed six entries for 0.2.6. A second run said nothing was left to tag. Both files were
restored afterwards. **Not verified:** a real bumped `build`, because that commits and tags a release.

### 2026-12-06 — The version commit holds the MODLOG and the manual · v0.2.8

Owner: "the mod log and survival manual updates need to be part of the version commit that gets tagged"

The 0.2.7 build showed the problem. The commit and tag ran in `jar`'s `doLast` and held only
`gradle.properties`, so the version tags and the regenerated manual were left behind. They went in by
hand as a later commit, `980f1fb`. The commit and tag now live in their own `commitVersion` task. It
exists only on bumped builds, finalizes `jar`, and depends on `jar` and `manualToMarkdown`, so it runs
after the MODLOG has been tagged and the manual written. It commits `gradle.properties`, `MODLOG.md` and
`docs/survival-manual.md` with `git commit --only`, then tags. These files go in exactly as they are in
the working copy, so MODLOG edits not yet committed go in with them. Every other file is left as it was.
The warning about uncommitted changes leaves out all three files.

**Verified:** a `--dry-run` of a bumped `jar` ordered `jar`, `stampModlogVersion`, `manualToMarkdown` and
then `commitVersion`. A `-PnoBump` `build` had no `commitVersion`. In a scratch repo,
`git commit --only -- <three files>` committed the two that had changed, accepted the unchanged third,
and left an unrelated change uncommitted. **Not verified:** a real bumped build, which makes a release
commit and tag.

### 2026-12-06 — Playtest list: 2x2 charging pad, rover gravity and lights, solar wires, seat variants, flow tooltips, prefab alternatives · v0.2.8

Owner: "Look at the issues file and fix those things": the ten open items in issues.md.

- *Solar posts wired together* (`SolarScaffoldBlock.connect`): a mounted stand at the foot of its post
  gets a sleeve toward another mounted stand beside it that is also a foot. The two sleeves meet as a
  wire between the junction boxes. Stands higher up a tower get none. The sleeve is the same piece a cable
  plugs into.
- *Wrecked seat variations* (`crash/WreckedSeatBlock`, `damage` 0-3): 0 is the seat as it was. 1 is the
  same mirrored: the other armrest, and the back knocked the other way. 2 has the back torn off and lying
  on the ground behind, reaching about 10 pixels past the block, with a stub of its frame left on the seat.
  3 has both armrests gone, the cushion split with one half slumped, and the back folded 45° forward over
  it. Placed at random; a wrench steps through them with a message. The piece that reaches past the block
  needs explicit UVs on every face; worked out from its position, they ran off the texture and drew a
  neighbour's pixels from the atlas.
- *Cables meet the charging pad on the ground* (`CableBlock.link`): toward a pad, a cable's arm is the
  ground arm, as toward a panel.
- *Charging pad is 2x2* (`ChargingPadBlock.CORNER`): four blocks, laid forward and to the right of the
  block clicked (all four must be free). The north-west block is the heart. It holds the block entity
  (power, air, wrench sides) and the ticker, and it alone drops the pad, with its charge. Every block
  takes power into the heart's store: the capability is now registered on the block, not the block
  entity. Breaking any block takes the whole pad. In creative, nothing drops. The wrench works on any
  block (`WrenchItem.owner`, shared with the storage tank). A rover over any of the four charges, all four
  light up, and air is drawn from tanks and ducts beside any of them. Each block draws one quarter, turned
  to its corner (`charging_pad_corner(_on)`, made by `tools/gen_rover_texture.py`). Together the quarters
  show a hazard edge, a contact ring and the plug in the middle. The item keeps the old one-block look.
  A single pad placed before this loads as a lone heart and still works.
- *Rover shows it is charging* (`RoverEntity.CHARGING`, `RoverHud`): a pad that gave it power or air
  marks it for 10 ticks. While marked, the driving display has a blinking blue "Charging" line.
- *Sneak tooltip on the charge controller and capacitor bank* (`power/FlowMeter`, `MachineTooltips`,
  Jade and WTHIT plugins): "In: N FE/t" and "Out: N FE/t", averaged over the last second. The store counts
  every real receive, extract, push out (`consume`) and generate (`MachineEnergy.meter`). The block
  entity sends a block update when the averages change, at most once a second. The averages are not
  saved.
- *Rover at normal gravity*: `PlanetGravity.refresh` is no longer called on it. The modifiers are
  transient, so rovers in saved worlds lose them on load.
- *Rover lights twice as strong* (`RoverLights`): light levels stop at 15, so it can't be twice as bright
  at a point. Instead: level 15 for the first 11 blocks (the old beam was 12 at most), a reach of 40 blocks (was 26),
  and two shorter side beams 16° either side for a wider patch.
- *Rover lamps glow* (`RoverModel.renderLamps`, `RoverRenderer`): while the headlights shine, the two
  headlights and the four light bar lamps are drawn full bright in a warm white.
- *Prefab kits take alternatives* (`Prefabs.alternatives`): pneumatic door or pneumatic viewport, and ship
  door or bulkhead viewport. A kit counts a group under its first item and takes any of the group. It
  builds the blueprint's own block if loaded, else whichever alternative is, with the same state
  (facing, half, hinge). A door's top half follows the half under it. A built alternative counts as
  done, also in the ghost. The materials panel names a group by
  `prefab.redplanet.either.<first item>` ("Pneumatic Door/Viewport"); the long "X or Y" didn't fit.

`docs/rover.md` updated for the 2x2 pad and normal gravity.

**Verified** (throwaway world `claude_test` on `runServer` + `runClientAutoJoin`, deleted after;
`run/server.properties` pointed at it for the test and put back; screenshots in
`run-client-autojoin/screenshots/`): compile and datagen clean.
- Pad: four corners set; a cable between an RTG and the pad is `low=0, east=panel, west=cable`, and a
  copper cable on another corner is `west=panel`. The heart filled from the RTG. A rover over it went
  0 → 6,600 FE in 3 seconds, and all four blocks were `active=true`. Breaking a non-heart corner cleared
  all four and dropped one pad item with its charge.
- Rover: gravity 0.08. Pad picture `pad_e.png`. Riding on the pad, the display shows "Charging"
  (`rover_hud2.png`). Lamps lit against unlit, from the front without night vision (`lamps_on.png`,
  `lamps_off.png`).
- Solar: side-by-side stands `east=true`/`west=true`. In two 2-tall towers, the foot stands are
  joined and the upper ones are not. Taking a panel away removes the sleeve. Picture `solar_wires.png`.
- Seats: all four from front and back (`seats_a.png`, `seats_b.png`). The torn-off back's UVs were
  fixed after `seats_b` and checked in `seat2_fixed.png`.
- Tooltips (Jade), sneaking: capacitor bank between an RTG and a lamp read In 10, Out 2
  (`tip_battery.png`); charge controller In 2, Out 2. Without sneaking, the lines are not there.
- Prefab: a Survey Hut kit loaded with one pneumatic viewport showed the door row at 1 / 1. Filled and
  built, it put a viewport (lower and upper) where the blueprint has the door, and the kit was used up.

**Not verified:** the shortened group name on the materials panel (added after that test; the long
name was seen cut off), the headlights' own glow (hidden behind the hotbar in the shot; drawn the same way
as the light bar's), how far the brighter beam reaches on the ground, placing the pad by hand (only `setblock`
was used, so the forward-and-right layout and a blocked placement are untested), the wrench on a
non-heart pad block, WTHIT, and a ship door/bulkhead viewport swap.

### 2026-12-07 — Tier 2 machines: Precision Assembler and Reclamation Mill · v0.2.8

Owner: "Design and build tier 2 machines: the fabricator and recycler first. They should be larger
machines, maybe 2 blocks long. They should have different names, and only work in a pressurized
environment. I think they should require both power and "coolant" (piped water) their models should
not be blocks, but something pretty cool looking". The design is in `docs/tier2-machines.md`.

- *Precision Assembler* (`redplanet:assembler`, `machine/tier2/AssemblerBlockEntity`): the fabricator's
  recipes, queue, screen and automation. It works 3× as fast at 30 FE/t (against 15), so a craft costs
  ⅔ the power. Buffer 20,000 FE, 300 FE/t in.
- *Reclamation Mill* (`redplanet:reclamation_mill`, `MillBlockEntity`): the recycler's recipes and
  screen. It takes 2 ticks an item (against 8) at 10 FE/t, and gets 150% of the metal out: a raw iron
  from about 85 regolith instead of 128. Buffer 10,000 FE, 200 FE/t in.
- *Two blocks long* (`LongMachineBlock`): a head (the block placed, with the block entity) and a tail to
  the placing player's right. Placing fails if the tail has no room. Power, items and fluid pipes connect
  to either block, using either opens the screen, and a bucket on either fills the coolant. Breaking
  either takes both, and only the head drops the item, with its charge and face settings. The wrench
  works on the head from either block.
- *Needs a pressurized room and coolant* (`Tier2Support`):
  - Air: every open space touching the machine must be a sealed, non-leaking room at 50% pressure or
    more, checked once a second. Walls against it don't count. Off the planet there is always air.
  - Coolant: a 4,000 mB water tank, filled by fluid pipe or bucket. Work boils off 1 mB every
    4 working ticks, so a full tank lasts about 40 minutes of work.
  - Without either, the machine holds where it is, as it does without power. The screens say "Needs a
    pressurized room" or "Out of coolant". The look-at tooltips (Jade, WTHIT) show that reason, whether
    the room is pressurized, and the coolant level, from either block.
- *Changes to the tier 1 machines* (`FabricatorBlockEntity`, `RecyclerBlockEntity`): hooks for speed,
  cost per tick, a held-up reason and per-tick work. Their menus now sync the speed and cost, so the
  screens' time, FE and power-draw figures are right for either tier. Tier 1 plays the same as before.
- *Models* (`tools/gen_tier2.py`): hand-built multi-part models and 11 new `t2_*` textures. Neither
  machine is a cube.
  - Assembler: a long work bed on legs, a console spine along the back with a gantry rail, a coolant
    tank and lines underneath.
  - Mill: a crusher housing with a hopper on top, an output chute, and a drive motor and a flywheel on
    a pedestal.
  - Moving parts (`client/Tier2MachineRenderer`): the assembler's gantry sweeps the bed while it works,
    with a flickering laser to the item being made, which sits on the bed. The mill's crusher rollers
    turn against each other and its flywheel spins, both speeding up and slowing down.
  - Particles: sparks off the bed, and grit out of the hopper.
  - Item models show both halves.
- *Recipes* (fabricator, 40 s each):
  - Assembler: fabricator, 4 circuit boards, 2 motors, 6 titanium ingots, 4 fluid pipes, 4 hull plating.
  - Mill: recycler, 3 motors, 2 circuit boards, 4 titanium ingots, 4 fluid pipes, 4 hull plating.
- Both machines are JEI catalysts for their tier 1 recipe categories, and are in the creative tab, the
  pickaxe and wrench-pickup tags, and two new Survival Manual pages after the algae bioreactor.

**Verified** in a throwaway world (`claude_test`, deleted afterwards; `run/server.properties` was
pointed at it and put back). Compile and datagen were clean. Screenshots `t2_*.png` are in
`run-client-autojoin/screenshots/`.
- A sealed hull room with both machines placed by `setblock`.
- In vacuum, the Jade tooltip read "Needs a pressurized room", "Room not pressurized", "Coolant: 0 /
  4000 mB". The raw iron fed by a hopper had queued, and the ingot showed on the bed.
- With coolant and the room at 100%, both ran. The assembler smelted 10 ingots in about 20 seconds,
  and its coolant went 4000 → 3913. The mill ground 64 regolith to a meter of 30,208 parts (64 × 472,
  the 150% share). The assembler stopped when its 20,000 FE test charge ran out.
- Shots taken a second apart show the gantry in different places with the beam on, and the flywheel
  turned.
- Screens: "Precision Assembler" and "Reclamation Mill" titles. With the mill's coolant removed, its
  screen and tooltip said "Out of coolant". A fluid pipe from an ice melter into the mill's tail filled
  it to 4000 mB.
- At 30% room pressure, the assembler went back to "Needs a pressurized room".
- `setblock … destroy` on the assembler's tail removed both blocks. It dropped one assembler with
  `stored_energy: 12345`, plus its outputs and the refunded queue.
- Placed by hand facing south: head where clicked, tail to the east (the player's right).
- Both item icons draw. Their GUI scale went from 0.34 to 0.4 after the shot, and that change is not
  checked.

**Not verified:** the wrench on either block (face settings, sneak pickup), WTHIT, the JEI catalyst
icons, a blocked placement (no room for the tail), placing facing east or west, and a bucket on the
machine.

### 2026-12-07 — Suit upgrades and the suit workbench, recipes by tier, multi-junction solar, drill rig · v0.2.8

From the owner's ideas list: the suit rework, the recipe rework, a tier 2 solar panel and a drill rig.

**Suit upgrades** (`SuitUpgrade`, `SuitUpgradeItem`, component `redplanet:suit_upgrades`): each suit piece holds up to 3 upgrades. They do nothing while the piece is broken.
- Helmet:
  - *Helmet Lamps*: the old flashlight helmet's light, on any helmet. It uses the same light key and capacitor cell. The flashlight helmet item stays for old saves but is out of the creative tab, and its recipe is gone.
  - *Air Analyzer Visor*: reads out air pressure, O₂ and CO₂ under the oxygen bars, from the same air model the monitors use. Out in the open that model reads 0%.
- Chest:
  - *Twin Tank Harness*: a second tank slot (component `redplanet:spare_tank`). When the main tank runs out, the spare swaps in. The oxygen generator and the inventory tank tab both show a second slot. Using a tank fills the first empty slot; if both are full, it swaps with the emptier one.
  - *Rebreather*: with the whole suit on, every 4th tick of breathing costs no air (about 25% longer per tank).
- Legs: *Servo Joints* give +20% walking speed and +0.5 step height.
- Boots:
  - *Gravity Boots*: normal gravity (`PlanetGravity`), so the player walks and jumps as on Earth.
  - *Shock Absorbers*: 75% less fall damage.
- Any piece:
  - *Armor Plating*: +2 armor and +1 toughness.
  - *Grit Seals*: the piece no longer wears from dust.

**Suit workbench** (`machine/workbench/`, tier 2, two blocks long like the assembler): needs power only, with no air and no coolant. Put a suit piece on the rack, then put upgrades in the three slots. Each fitting costs 4,000 FE; taking an upgrade out is free. Removing Twin Tanks gives back the spare tank. Buffer 20,000 FE, 200 FE/t in. Hovering an empty slot lists what fits that piece.

**Recipes by tier** (`FabricatingRecipe` has an optional `"tier"`, 1 or 2). The fabricator hides tier 2 recipes and refuses to queue them, even through automation. The precision assembler shows them all. JEI labels them "Precision Assembler only".
- *By hand* (2x2 grid, no crafting table needed): supply locker, solar scaffold, pneumatic door and viewport, suit repair kit, lamp, nutrient bars, habitat soil, rust stone bricks and pillar, airlock controller, solar tracker.
- *Changed in the fabricator*:
  - The solar panel takes a silica.
  - The flashlight takes a copper wire.
  - The fabricator and the palm reader each take a circuit board.
  - The suit pieces take parts by what each piece does: wire for the helmet, a duct and a circuit board for the chest, a duct for the legs, plain iron for the boots.
  - Capacitor cells are titanium, iron and silica, making 4.
- *Assembler only*: fixing scrap circuit boards, the new *Microprocessor* (circuit board, 2 wafers, 2 copper wire), the workbench, the drill rig, the multi-junction panel and all nine upgrades. The motor and circuit board stay tier 1 because the assembler's own recipe needs them. The microprocessor is the one new component, used by the workbench, the drill, servo joints, gravity boots and the analyzer.

**Multi-junction solar panel** (`AdvancedSolarPanelBlock`, `redplanet:advanced_solar_panel`): 24 FE/t at peak against 8, and dust settles at 35% of the rate. Recipe: solar panel, 2 silicon wafers, a copper wire, a titanium ingot. It uses the solar panel's block entity, trackers and wiring.

**Drill rig** (`machine/drill/`, tier 2): digs a 3x3 shaft below itself, one layer at a time, middle first.
- Each block takes 6 ticks per point of hardness (at least 4) at 40 FE/t. Drops are what a titanium pickaxe would get.
- By default it keeps ores (`c:ores`) and the `redplanet:drill_keeps` tag (permafrost, stained rust stone, impact slag) and destroys the rest. A button switches it to keep everything.
- It passes over air, fluids, unbreakable blocks, blocks with a block entity, and `redplanet:drill_cannot_dig`.
- It has nine output slots, which it pushes into containers on any side except below. Automation can only take out.
- The screen shows depth, blocks dug and status ("Drilling", "No power", "Output full", "Bottom reached").
- A drill string spins down the shaft, drawn to 96 blocks.
- Buffer 40,000 FE, 400 FE/t in.
- No air or coolant needed. The shaft is left open.

Art is in `tools/gen_t2_more.py` (workbench, drill and pipe/bit models, advanced panel top and dust, nine upgrade icons). The Survival Manual has new pages for hand crafting, tier 2 recipes, suit upgrades, the advanced panel and the drill, and pages 3, 12 and 17 are updated.

**Verified** in a throwaway world (`claude_test`; `run/server.properties` pointed at it, then put back). Compile and datagen were clean, and no recipe errors appeared in the log. Screenshots are `wb_*`, `hud_analyzer`, `drill_*`, `fab_t1` and `asm_t2` in `run-client-autojoin/screenshots/`.
- Workbench: the model draws. A helmet on the rack took Helmet Lamps and the Air Analyzer through the GUI. The helmet saved `suit_upgrades: [helmet_lights, air_analyzer]` and energy went 20,000 → 12,000.
- Worn upgrades (attribute readings one tick after equipping):
  - Gravity boots: gravity 0.08, against 0.0303 without them.
  - Servo joints: speed 0.12 and step height 1.1.
  - Shock absorbers: fall multiplier 0.25.
  - Plating: armor 15.
- Twin tanks: a chest piece with 3 in the main tank and 1,200 in the spare had swapped to the spare 6 seconds later.
- The analyzer readout draws under the bars. The lamp key without a cell said "No capacitor cell to put in".
- Drill: it dug through the platform and air down to the ground. It kept one ore and 6 permafrost, and stopped with "No power" after 91 blocks when its 40,000 FE ran out. The drill string draws.
- Solar, side by side for 10 seconds into batteries: the multi-junction panel put out 2.99× the basic one. Its dust counter stood at 46 against the basic panel's 148.
- Tiers: with circuit boards, wafers, wire and iron loaded, the fabricator's list had no microprocessor, and the assembler's had it.
- Found and fixed in the test: the drill screen's text ran under its output grid (grid moved to x 96). Workbench and drill status lines were too long for their panels, so they were shortened. These two fixes are compiled but not seen in game.

**Not verified:** the rebreather's saving, servo speed and gravity boots felt in play, grit seals, removing upgrades (and getting the spare tank back), the spare-tank slots in the generator and inventory tab, lamps with a cell, the drill's ejecting and keep-all button, the hand recipes in the 2x2 grid, the JEI label, the manual pages, and placing the new blocks by hand.

### 2026-12-07 — Playtest list cleared: vehicle hangar, airlock door links, plating tiers, mill and assembler rework, electrolyzer screen · v0.2.8

Every item in `issues.md` and the owner's `## Mine` in `ideas.md`, done in one pass.

**Start**
- *Crash site* (`CrashSite`): the mast is a column of hull frames on the roof with the signal beacon at its foot. The cockpit gets two wrecked seats (random damage), a dead console and a flickering one, two pulsing red emergency lights, a cable bundle and ship debris.

**Items**
- *Gravity boots key* (G, `LightKey.GRAVITY`, `PlayerActionPayload.TOGGLE_GRAVITY`): switches worn gravity boots on and off. `SuitUpgrade.gravityOn` is what `PlanetGravity` now asks.
- *Tech fabric* (2 silica + 1 copper wire → 2): the suit pieces now take it (helmet 1, chestplate 3, leggings 2, boots 1).
- *Plating tiers* (both tier 2, fit any piece, one plating per piece):
  - *Ablative Plating* (6 titanium, 2 obsidian, 2 diamonds, 2 tech fabric): +2 armor, +3 toughness, +0.1 knockback. A full set is 23 armor and 12 toughness; netherite is 20 and 12.
  - *Lattice Plating* (ablative + 2 netherite scrap, a microprocessor, 2 tech fabric): +3 armor, +4 toughness, +0.15 knockback, a step past netherite.
  - Art in `tools/gen_suit_extras.py`.

**Blocks**
- *Trimmed hab wall* (`TrimPanelItem`, component `redplanet:trim_mode`): sneak-use in the air steps the placing mode through auto and each band; the tooltip shows it. Auto copies the trim it was placed against, then any trim beside it, then the old slab rule.
- *Airlock gauge*: the fill is blue for O₂ and narrower, and a light top right is green when both sides read the same pressure and red when they don't. Models `airlock_controller_<matched|unmatched>_<0-8>`.
- *Leak tracer* (`LeakTracer`): using an air monitor, or the handheld monitor in the air, when there is no seal sends a light (end rod particles) along the shortest path through air to the first cell open to the sky, with a burst at the leak. It searches up to twice the largest sealable volume, and says so if the room is bigger.
- *Airlocks fill from storage*: the controller's tanks include storage tanks on the duct network behind any supply vent that faces into the airlock.
- *Airlock door links* (`AirlockLinks`; config is a new stop in the wrench's mode cycle, after fluids): use the controller, then a door, to link or unlink it (within 16 blocks); use the controller again to stop. When a cycle finishes, each linked door whose two sides are within the matched band opens. While a config-mode wrench is held, cyan lines run from each controller to its doors, with a box round each door (`WrenchOverlay.onRenderLevel`).
- *Multi-junction panel is 2x2* (`AdvancedSolarPanelBlock.CORNER`): placed forward and to the right like the charging pad, each corner with its quarter of the top and dust. Breaking any corner takes the whole panel and drops one. Recipe now 4 solar panels, 4 wafers, 2 wire, 2 titanium.

**Machines**
- *Rover*:
  - Driving off a ledge, it drops straight onto ground up to 3 blocks below (`ROVER_SNAP_DOWN`) instead of floating down.
  - It is twice as long, with a second battery pack on the deck. Overlapping tubes are grown or shrunk a little so the roll cage and grill no longer z-fight. The headlights moved to the new front.
  - A new rover comes fully charged.
- *Prefab kit*: the tooltip lists what it builds with ("N × Item", up to 10 lines). Sneak-use with an empty hand opens `PrefabKitScreen`: each block, the alternatives it accepts as icons, and loaded/total. The bill comes from the server (`PrefabBillPayload`, `PrefabBillRequestPayload`; protocol 13).
- *Reclamation mill* (`MillBlockEntity`, new `MillScreen`):
  - 9 inputs and 3 outputs.
  - It grinds in 40-tick cycles, the same rate as before but slow enough to follow on the bar.
  - Each result has its own buffer, so mixed rubble grinds together.
  - Yield is 150%, or 200% while it has water. Water is optional.
  - The screen has a water gauge.
- *Precision assembler* (`FabricatorLayout.TIER2`): 4x4 inputs, 2x3 outputs and a coolant gauge. On a queue line of two or more it makes two at once at twice the power, shown as "x2".
- *Resistor bank*: the slider follows the mouse while the button is held.
- *Ice melter*: no longer gives off light.
- *Electrolyzer* (new `ElectrolyzerScreen`):
  - It has its own water, oxygen and hydrogen tanks, shown on the screen. The O₂ buffer grew to 50.
  - Each gas has a dump mode: keep, dump excess (over 90%), or dump all.
  - A config-mode wrench steps a face through oxygen, hydrogen and nothing.
- *Power to the drill and suit workbench*: cables lay down to them as a ground run like the charging pad, and the workbench has a floor cable trunk.
- *Vehicle hangar* (`machine/hangar/`, tier 2, recipe 4 hull plating, 4 titanium, 2 circuit boards, a microprocessor):
  - The controller faces into a 5 wide × 8 deep × 3 high bay in front of it. The bay needs a floor under every cell and a roof within 4 blocks.
  - The screen shows the status (ready, no floor, no roof, blocked, building, no power), 12 part slots and a rover slot.
  - *Build Rover* takes 8 titanium, 6 hull frames, 4 motors, 4 battery cells, 6 copper wire, 2 circuit boards and 2 glass, plus 60,000 FE over 20 seconds. The rover rises through the floor inside a scanning box with sparks (`HangarRenderer`), and comes out charged and facing the door.
  - *Store* picks up a rover parked in the bay into the slot; *Deploy* sets it back out.
  - Solar panels on the roof over the bay feed it directly. It also takes cable power (100,000 FE buffer, 400 FE/t in), and charges rovers in the bay and in the slot.

**Visuals**
- The mill's flywheel no longer z-fights: rotated box ends are inset (`tools/gen_tier2.py`).
- The charging pad held in hand sits higher in view.
- The signal beacon's top is four small solar cells.
- With twin tanks, the HUD shows a bar for each tank and moves the lungs and light bars over.

**Verified** in `claude_test2` (`run/server.properties` pointed at it, then put back), compile and datagen clean. Screenshots `wreck_out*`, `cabin*`, `hangar_*`, `build*`, `solar2x2`, `prefab_screen` and `leak_trace` are in `run-client-autojoin/screenshots/`.
- Wreck: the mast and beacon stand on the roof and the HUD marker shows. The seats, consoles and debris are in the cockpit.
- Hangar:
  - It formed "Bay ready" with 10 roof panels giving +80 FE/t.
  - Parts loaded and every count turned green.
  - The build animation played and the rover came out facing the door.
  - Store and Deploy both worked.
- 2x2 panel: placed as one panel. Breaking a corner removed all four and dropped one.
- Prefab screen: Survey Hut listed six blocks with counts, and the door's alternative showed.
- Leak tracer: the handheld monitor in an open room said "Not sealed: follow the light to the leak", and the light set off.

**Not verified in game:** the trim modes, the airlock gauge and light, door links and their lines, airlock filling from storage, the plating and tech fabric recipes, the gravity key, rover snap-down and its new length, the mill and assembler rework, the resistor slider, the electrolyzer screen and faces, the cable looks at the drill and workbench, the charging pad in hand, the beacon top and the twin HUD bars.

### 2026-12-07 — Powered scrubber, airlock tank and inside links, rover cage, moons over stars; Sabatier reactor and methane generator · v0.2.8

The owner's newest items in `issues.md` and `ideas.md`, then a batch from `## Claude` (the owner said to go ahead with those too).

**Owner's items**
- *CO₂ scrubber needs power* (`Co2ScrubberBlockEntity` is now a `PoweredBlockEntity`):
  - It draws 2 FE/t (`SCRUBBER_COST_PER_TICK`), charged only for intervals in which it actually took CO₂ out. Buffer 4,000 FE, 20 FE/t in.
  - New state `powered`. The tooltips and status message say "No power".
  - Loot now keeps power and faces (`keepsPower`).
  - Scrubbers already placed in old worlds start empty and stop until they get power.
  - *Wreck*: its scrubber moved down a block to `(-8,1,3)` and starts with a full store. A cable runs across the utility-room floor from the RTG to it.
  - The RTG now gives 12 FE/t, up from 10, so it runs the generator and the scrubber together.
- *Rover*: the roll cage runs from over the front wheels to behind the seats (`CAGE_FRONT` −22.5 to `CAGE_BACK` 12 in model pixels). The roof bars are three lengths of one texture box, so the rover texture is unchanged. The seats, dash and steering wheel moved forward to the middle of the cage (`SEAT_Z` −6), and the rider's seat position moved with them (0.375 blocks forward).
- *Moons in front of stars* (`Moons`): each moon is first drawn as a mask that darkens the sky behind its disc, by as much as the stars are showing, then drawn as light on top. By day the stars are gone and the mask does nothing.
- *Airlock links* (`AirlockLinks`, `AirlockControllerBlockEntity`). Pick a controller with the wrench in config mode, then:
  - *Use the wrench on a storage tank* to link it or unlink it. A controller with linked tanks fills and empties the airlock from those tanks only, and only while air has a way to them: touching the airlock, or on a duct run to a supply vent facing in. Linking says whether it has that way right now.
  - *Use it on the top of any other block* to make the space above it the airlock's inside; use it there again to clear it. The controller then cycles the room around that spot instead of looking behind its wall. Its "other side" for the status light is its own side, or the far side of the wall when it sits inside the airlock.
  - The config-wrench lines now show tanks in amber and the inside as a green square.
  - Saved as `tanks` and `inside`, and synced to clients for the lines.
- *Airlock controllers come in pairs*: the hand recipe makes 2.

**From `## Claude`**
- *Drill rig tooltips* (Jade and WTHIT, `MachineTooltips.drillRig`): status, the bit's depth and blocks dug. The block entity now syncs its status and count when they change.
- *Suit workbench draws its piece* (`SuitWorkbenchRenderer`): the piece on the rack lies on the head end's mat, under the tool arm. The rack is synced to clients.
- *Hangar bay outline* (`HangarRenderer.outline`): while the player holds a wrench, a box shows the bay, green when it is ready or building and red otherwise. The status is synced when it changes.
- *Air analyzer outdoors*: with no room around it, it reads the planet's own air: 1% pressure, 0% O₂, 95% CO₂ (`PLANET_AIR_PRESSURE`, `PLANET_AIR_CO2`; display only).
- *Sabatier reactor* (`machine/water/SabatierReactorBlock(Entity)`, a water machine; recipe: machine block, 2 titanium, 2 ducts, 2 copper wire, a circuit board):
  - It runs CO₂ + 4 H₂ → CH₄ + 2 H₂O, at most 0.01 CO₂ a tick, for 10 FE/t.
  - *Hydrogen* comes in at the back: from an electrolyzer or hydrogen tank against it, or from the hydrogen tanks on a duct run there.
  - *CO₂* comes from the rooms touching its other faces, and, on the Red Planet with its front open to the sky, from the planet's air at the same rate.
  - *Methane* leaves by the top: into a methane tank or generator against it, or the methane tanks on a duct run there.
  - *Water* goes into its own 4,000 mB tank, 100 mB per CO₂ (half of what the electrolyzer split to make the hydrogen). Pipes and buckets take it out.
  - Its faces are fixed, with no wrench config. `DuctNetworks.gasFace`/`kindOf` know its hydrogen back and methane top.
- *Methane generator* (`machine/MethaneGenerator*`; recipe: machine block, 2 titanium, a motor, 4 copper wire, a duct):
  - It burns methane from any face (tanks, ducts, or a reactor against it) for 40 FE/t. Each block of methane gives 1,500 FE, about two thirds of the ~2,200 FE it took to make. Methane is a fuel to store, not free power.
  - It pushes power out of every face like the RTG. It only burns while its 20,000 FE store has room.
  - It lights up while burning.
- Both machines are in the creative tab and have Survival Manual pages after the electrolyzer. Their art is in the new `tools/gen_gas_machines.py`, which reuses `gen_textures.py`'s pieces and writes only its own eight files.

**Verified** in `claude_test2` (server properties put back afterwards). Compile and datagen were clean. Screenshots: `gas_chain`, `bench_rack`, `rover_cage`, `hangar_outline`, `analyzer_out`.
- Gas chain: a reactor facing open sky was given 40 hydrogen and 2,000 FE, with a generator on top. 8 seconds later it had used 6.4 hydrogen, made 160 mB of water, and passed its methane up. The generator held 640 FE and was pushing power back down into the reactor. The look-at tooltip showed "Making methane", the water, and H₂/CH₄.
- The workbench drew a helmet flat on its mat. The rover's cage reaches the front wheels with the seats mid-deck. The hangar outline showed green around a ready bay while a wrench was held.
- The analyzer outdoors read "Air 1%, O₂ 0%, CO₂ 95%".

**Not verified in game:** the scrubber's power draw and "No power" state, the wreck's new cable (needs a fresh crash site), the moon mask at night, airlock tank links and the inside marker, the pair recipe, the drill tooltips, the methane generator drawing from ducts and tanks, and the reactor's CO₂ from rooms.

### 2026-12-07 — Airlock controllers shut their doors before cycling, and come in threes · v0.2.9

Owner: "The new airlock controllers should close all doors before attempting to cycle, also they should be made in sets of 3".

- *Shut doors first* (`AirlockControllerBlockEntity.closeDoors`):
  - When pressed by hand or by redstone, the controller shuts every linked door that stands open. It says "Shutting airlock doors" and waits `AIRLOCK_CLOSE_TICKS` (10 ticks, half a second) in a new cycle state 3, so the rooms split before it picks a direction.
  - Then it starts as before, pumping down or filling, and tells the player who pressed it. With no linked door open it starts at once, as it did before.
  - Pressing during the wait says it is busy. The wait is saved (`closing`). Doors that were removed are forgotten here too.
  - Only *linked* doors are shut. Doors the wrench never linked aren't known to the controller.
  - The tooltip now says it shuts its linked doors first.
- *Sets of 3*: the hand recipe (air monitor, cable, iron ingot) makes 3, up from 2.

**Verified** on a dedicated server in `claude_test3` (deleted afterwards; server properties put back). The test was a 74-block habitat at 100% and a 12-block airlock beside it, with its inner and outer doors both linked.
- With the inner door open (habitat and airlock one 89-block room), a redstone press put it in state 3 and shut the door in the same tick. It then pumped down only the airlock, into the habitat, and opened the outer door. Before this change, that press pumped down the whole 89-block room. That happened in this test's first run, when the links hadn't loaded.
- With the outer door open, a press shut it, filled the airlock to 100% from the habitat, and left the inner door shut. The habitat was at 87% with no generator, so the two sides didn't match.

**Not verified in game:** the messages in a client and the new recipe count in the crafting grid.

### 2026-12-07 — Recycler crank and motor drive, pressure door, and the decided ideas · v0.2.9

Owner: "Do the recycler crank and motor, the. Pressure door, then keep working down the list". The list is the
ideas the owner decided on the same day (each one marked **Decided** in `ideas.md`).

- *Recycler crank* (`RecyclerBlock`, `RecyclerBlockEntity`, `client/RecyclerCrankRenderer`, `tools/gen_recycler_drive.py`):
  - The recycler no longer takes power. A crank on its top turns when right-clicked: each turn stores
    `RECYCLER_CRANK_TICKS` (16) ticks of work, up to `RECYCLER_CRANK_MAX` (48). Each turn costs a little hunger
    (`RECYCLER_CRANK_EXHAUSTION`). When it's already wound, it says so.
  - Right-clicking the other faces opens the screen as before. A block held against the top face is placed instead.
  - The screen's gauge shows the crank's wind (grey), or the motor's power when one is fitted.
  - The crank spins while the machine works. It is drawn by a block entity renderer, which hides it when a motor
    sits on top.
  - Item sides only now (no power sides). A recycler broken with a wrench keeps its sides. Saves `crank` instead
    of `energy`.
- *Motor Drive* (new block, `machine/recycler/MotorDriveBlock`; recipe: motor, 2 iron ingots, 2 copper wire):
  - Set on a recycler's top, it replaces the crank. It takes power by cable (`MOTOR_DRIVE_BUFFER` 4,000 FE,
    `MOTOR_DRIVE_MAX_INPUT` 100 FE/t) and pays the recycler's old per-tick cost, so a powered recycler runs as it
    did before.
  - Its lamp lights while it drives. It keeps its charge when picked up with a wrench.
- *Pressure Door* (new block, `block/PressureDoorBlock`, `tools/gen_pressure_door.py`; recipe: ship door, air
  monitor, circuit board):
  - A ship door that won't open while the air on its two sides differs by more than
    `PRESSURE_DOOR_MAX_DIFFERENCE` (10%). Clicking it then says the pressure doesn't match, with both sides' readings, and clunks.
    Redstone won't open it either. It always closes.
  - Linked airlock doors are unchanged, as decided.
- *Drill rig coolant* (`DrillRigBlockEntity`, menu, screen, tooltips):
  - The drill never needed air, and still doesn't. It now has a 4,000 mB coolant tank (water only), filled by
    bucket, pipe or any fluid handler on any face but the bottom.
  - With coolant it digs twice as fast (`DRILL_COOLED_SPEED`), using 1 mB every 2 ticks. Without coolant it runs
    at the old speed.
  - The screen has a coolant gauge beside the power gauge. The look-at tooltip says cooled or uncooled.
- *Suit workbench needs air* (`SuitWorkbenchBlockEntity`, menu, screen): an upgrade can only be fitted in a
  pressurised room, checked every second with the same test the tier 2 machines use (now public in
  `Tier2Support.pressurized`). Without air the upgrade slots won't take items and the screen says "Needs a pressurized room".
- *Bioreactor scales with light* (`AlgaeBioreactorBlockEntity`, `WaterMachineBlockEntity`):
  - Daylight on the reactor cleans one person's CO₂. Its grow lights can add up to two more people
    (`BIOREACTOR_MAX_PEOPLE` 3), each costing `BIOREACTOR_LIGHT_COST_PER_TICK` of power. Algae grows faster
    the more people it serves.
  - The look-at tooltip says how many people's CO₂ it is cleaning. The manual's algae page says so.
- *Algae uses* (`item/AlgaeItem`, `MethaneGeneratorBlock(Entity)`, `tools/gen_bioplastic.py`):
  - Fertiliser: algae used on a crop or sapling works like bone meal. It goes through the bone meal event, so
    the indoor growing rule still applies. It can still be eaten.
  - Fuel: a methane generator takes algae by hand or by hopper. Each one adds `ALGAE_METHANE` (0.2) methane.
  - Bioplastic (new item): 4 algae make 2 in the fabricator. Bioplastic and copper wire make 2 tech fabric.
  - A new manual page, "Using Algae", follows the algae page.
- *Rover parts for the hangar* (`HangarBlockEntity.PARTS`, `tools/gen_rover_parts.py`):
  - Four new items, each made in a tier 2 fabricator:
    - Rover Chassis: 4 hull frames, 4 titanium.
    - Rover Wheel: titanium, 2 iron, a motor.
    - Rover Battery Pack: 4 battery cells, 4 copper wire.
    - Rover Control Console: 2 circuit boards, 2 glass, a lamp.
  - The hangar now builds a rover from a chassis, 4 wheels, a battery pack and a console. It no longer takes raw
    materials. In total this costs about what it did before, plus 8 iron and a lamp.
  - There is no crashed rover to find, as decided.
- Datagen output was added for the motor drive, the pressure door and the five new items.

**Verified** on a dedicated server in `claude_test3` (deleted afterwards; server properties put back). Compile and
datagen were clean, with no recipe errors in the log.
- A recycler with a powered motor drive and a hopper of 32 wheat turned all of it into 4 bone meal in 12
  seconds, using about 1,000 FE. A recycler with no motor and nothing cranked didn't move.
- Two drill rigs on regolith with 40,000 FE each: the one with 4,000 mB of water mined 119 blocks in 10
  seconds and used 119 mB. The dry one mined 59.
- A methane generator took 5 algae from a hopper and made 1,480 FE from them.

**Not verified in game** (each needs a player): turning the crank and how its spin looks, placing a motor on top,
the pressure door's refusal and opening, the workbench's "No air", the bioreactor's 1/2/3 levels, algae as
fertiliser, the fabricator recipes in a screen, building a rover from the new parts, and the new item icons.

### 2026-12-07 — Shorter front on the open rover · v0.2.9

Owner: "shorten the open rover slightly. I like the space from the seats to the back, but now the front is
too long. Maybe just move the front to be just a bit in front of where the seats and steering wheel are now."

- The tub now starts 22 pixels ahead of the middle (it was 36), just ahead of the dash. Everything from the
  seats back is unchanged.
- The front wheels, their fenders, the bull bar and the headlights moved back 14 pixels. The roll cage's
  front moved back 6, so its pillars stand on the tub. These are named constants now: `FRONT`,
  `FRONT_AXLE`, `BULL_BAR`.
- The headlight beam starts 2.1 blocks ahead instead of 3, where the headlights now are.

**Verified** on `runServer` plus `runClientAutoJoin` (screenshot `open_side` in `run-client-autojoin/screenshots`):
seen from the side, the front now ends just ahead of the seats and the cage's pillars.

**Not verified in game:** where the headlight beam now lands.

### 2026-12-07 — The pressurised rover · v0.2.10

Owner: "Then start building the pressure rover. It would be cool if there was a standard rover and one that
the player could build themselves however they want, as long as it had a seat, steering wheel, 4 wheels,
motor, etc."

- *Pressurised Rover* (new entity and item: `rover/PressurisedRoverEntity`, `client/PressurisedRoverModel`,
  `client/PressurisedRoverRenderer`, `tools/gen_pressurised_rover.py`):
  - A closed cabin on a bigger chassis: 3 blocks wide, 4 long and 2.5 high. It has a white hull with the
    open rover's orange trim, a glass band all round, a hatch at the back, a light bar and a dish.
  - Inside are two rows of seats (four riders, the first drives), a dash with the steering wheel, and a bunk
    across the back. The body is drawn from both sides so the cabin has an inside. The glass is drawn
    translucent in its own pass.
  - It drives like the open rover (same keys, lights, cargo, wrench pickup, hull repair, battery cells and air
    tanks). Its numbers follow the design:
    - Top speed `PRESSURISED_ROVER_SPEED` 0.2, twice walking (the open rover is 0.25).
    - 45 FE a block.
    - A 240,000 FE battery.
    - 80 health and 8 armour.
    - Air for 12 suit tanks.
  - *The cabin is a room* (`oxygen/OxygenSystem`):
    - While the rover's tank has air, a rider breathes the cabin (a full, clean, sealed reading), so no suit
      is needed. The cabin is a place to take the helmet off, and it can carry someone whose suit is broken.
    - It counts as sheltered, so storms don't wear suits or cost extra air.
    - Each rider breathes the rover's tank down by 1 a tick. A worn suit's tank is topped up from it, as in
      the open rover.
    - When the tank is empty, riders are back on their suits.
  - *The bunk* (`rover/RoverBunk`):
    - Getting in makes the rover's bunk your respawn point ("Your respawn point is now this rover's bunk").
      The point follows the rover while you ride it.
    - On respawning you are sent to where the rover was and put in a seat once it loads.
    - If no rover with that bunk turns up within 3 seconds (it was wrecked, folded into an item, or stored in
      a hangar), the bunk is forgotten. You go back to your usual respawn point and are told so.
    - Setting another point (a bed, a cryo bunk) forgets the rover's bunk. Vanilla copying the old point onto
      the respawned player doesn't count.
    - The bunk's id lives on the rover and on its item, so picking it up and setting it down keeps it.
  - Riders get out by the hatch at the back.
- *Rover Cabin* (new item; tier 2 fabricator recipe: a pressure door, 4 tech fabric for the bunk, a rover
  battery pack, 6 hull plating and 4 glass, 30 seconds):
  - Loaded into a hangar with the four rover parts, it makes the hangar build the Pressurised Rover instead of
    the open one. The hangar screen lists it after the parts, blue when loaded, with a tooltip saying it's
    optional.
  - The hangar keeps which kind it is building (`pressurised`, saved and synced), and its build animation
    raises the right model.
  - The rover slot takes either rover. Charging uses each rover's own battery size.
  - The design asked for a bunk in the recipe, but the Cryo Bunk has no recipe (it only comes from the crash
    site), so the bunk is made of tech fabric.
- *Rover code shared* (`RoverEntity`, `RoverItem`, `RoverHud`, `ChargingPadBlock`):
  - The open rover's fixed numbers are now methods that the pressurised rover overrides: `batteryCapacity`,
    `airCapacity`, `costPerBlock`, `seats`, `needsSuit`, `itemType`, and a `tickCabin` hook.
  - `RoverItem` knows its entity type and its battery, air and hull sizes (`RoverItem.open` and
    `RoverItem.pressurised`).
- *Build-your-own rover*: the owner's idea is written up in `ideas.md` under Rover. It is not built.

**Verified** on `runServer` plus `runClientAutoJoin` in `claude_test4` (deleted afterwards; server properties put
back). Compile and datagen were clean. Screenshots in `run-client-autojoin/screenshots`: `pr_front`,
`pr_back`, `pr_inside`, `hangar_screen`, `hangar_building`, `hangar_built`.
- The pressurised rover draws whole from the front and the back, and from inside you look out through the
  windscreen.
- In survival with no suit, seated in the pressurised rover: full health. Over about 12 seconds its tank fell
  from 57,600 to 57,365, 1 a tick.
- The bunk:
  - Got in, got out, went 20 blocks away and was killed. On respawn the player was put straight back in the
    rover's seat.
  - Then the rover was destroyed and the player killed again. The player woke at the usual spawn, with the
    "not where you left it" message, and the bunk was cleared.
  - The first try failed: the bunk was wiped on death by vanilla re-setting the old spawn. Fixed (see above).
- A hangar loaded by hopper with the four parts and a cabin showed "1/1" for each and "Bay ready". Build raised
  the pressurised rover in the bay, and 20 seconds later there was one pressurised rover there with 240,000 FE.
- Driving: with forward held for 3 seconds it went about 17 blocks, then off the edge of the test platform. It
  was wrecked by the 115-block fall, which is the test layout, not a bug.

**Not verified in game:** riders in the back seats, the hatch
exit, storm shelter during an actual storm, a suit being topped up from the cabin, the cabin recipe in a
fabricator screen, and the new item icons.

### 2026-12-08 — Build-your-own rover · v0.2.10

The owner's idea from ideas.md, with the three open questions decided (2026-12-08): a sealed shape is a
cabin, wheel size sets step height, and the shape gets multi-part hitboxes.

- *Building blocks*:
  - **Rover Wheel**: the hangar part, now placeable as well. The item is unchanged, so hangar recipes and slots still take it.
  - **Rover Control Console**: also the hangar part, now placeable. It has a dash and a steering wheel, and faces the way the player looked.
  - **Large Rover Wheel**: new; tier 2 recipe of 2 titanium, 2 iron and a motor.
  - **Rover Seat**: new; recipe of a hull plating and 2 tech fabric.
  - Power and drive come from the existing Battery and Motor Drive blocks.
  - Wheel axles are turned across the rover when it's assembled, so how a wheel was placed never matters.
  - New textures: `rover_tire` and `rover_hub`. Models are in the datagen.
- *Assembly* (`RoverAssembly`): use a wrench on the console. It walks every block joined to it, up to 405 blocks and 9 across × 9 long × 5 high.
  - Ground isn't counted: the planet's rock and regolith, dirt, sand, stone, ores, gravel, ice and snow. Liquids, loose plants, unbreakable blocks and hangar blocks aren't either.
  - It needs a seat right behind the console (the driver's), 4 wheels on the bottom layer, a motor drive and a battery. If something is missing, the player is told what.
  - The blocks are lifted out with no drops or neighbour pops, block entity data and all, into a `BuiltRoverEntity` standing where they were.
- *What the blocks make it* (`RoverFrame.analyse`):
  - **Battery**: the batteries' capacity, which follows each battery's health. It starts with their charge.
  - **Air**: each Storage Tank adds what a tank holds (400 air = 8,000 units). It starts with the tanks' clean air.
  - **Speed**: the open rover's 0.25 when there are motors enough, 24 blocks per motor. A heavier rover is slower, down to 0.05.
  - **Power per block**: 10 + 0.5 a block.
  - **Health**: 1 a block, from 20 to 120.
  - **Step height**: 2 if every bottom wheel is large, otherwise 1.
  - **Headlights**: the front-most lamp (ours or a redstone lamp). It lights up while the lights are on.
  - **Cargo**: chests and barrels keep their contents.
  - Tuning constants are under `BUILT_ROVER_*`.
- *Cabin*: a seat is sealed when the air above it, spreading by the room rules (`SealedRoomCheck.carriesAir`), can't get outside the rover's bounds.
  - Riders in sealed seats breathe the rover's air, with no suit and out of the storm, as in the pressurised rover. Riders in open seats need a suit.
  - A cryo bunk on board, with a sealed seat and a tank, makes it a respawn point (`RoverBunk` now works for any rover with a `bunkId`).
- *Using it*:
  - Clicking a seat sits in that seat; otherwise you get the first free seat, cabin seats first. The rider behind the console drives.
  - Clicking a chest or barrel opens it.
  - Sneaking with a wrench takes it apart. The blocks go back where it stands, turned to the nearest quarter, with the remaining charge and air written back into its batteries and tanks. If anything is in the way, it says there's no room.
  - Hitting it does nothing, in creative too; it tells you to use the wrench.
  - When it's wrecked, its blocks drop as broken blocks would, and its inventories spill.
- *Hitboxes* (`RoverPart`, NeoForge multipart, like the ender dragon's): 32 part entities per rover, with ids reserved after the rover's own.
  - The shape is split into columns, each from its lowest block to its highest, and same-height runs are joined into boxes. Each box is turned with the rover.
  - The parts are what players bump into and click. The rover's main box (its widest extent, square) is only for driving over the ground.
  - `BuiltRoverEntity.USE_PARTS = false` switches back to one solid main box.
  - Because each column fills from bottom to top, the inside of a cabin is solid to players walking. Riders are seated, so it only matters for walking in.
- *Factory rovers*: the open rover now climbs 1-block steps, and the pressurised rover keeps 2 (owner's call).
  - `RoverEntity` gained hooks: `needsSuitFor`, `needsSuitToBoard`, `cabinAir(rider)`, `bunkId`, `headlightOrigin`.
  - `OxygenSystem` asks `cabinAir(player)` of any rover.
  - The rover HUD hides the air row for a rover with no tank.

**Verified** on `runServer` and `runClientAutoJoin` in `claude_test5` (deleted afterwards; server properties put
back). Compile and datagen were clean. Screenshots in `run-client-autojoin/screenshots`, `byo_*`.
- **Open build** (3×5, 25 blocks; small wheels, motor, battery, seat, console, lamp, chest of 7 apples):
  - The wrench assembled it, and it drew as built.
  - Ridden and driven, it went 17.8 blocks in 2 seconds, using 674 FE. The lights toggled on.
  - Clicking the chest through its part opened the chest with the 7 apples. Clicking the floor seated the player.
  - Sneak-wrench took it apart 18 blocks further on. The chest still held its apples, the battery held the 38,248 FE left, and the console and wheels were in their places.
- **Sealed build** (5×7×5, 121 blocks; large wheels, hull walls, glass roof, a Storage Tank of 400 air, 2 seats):
  - It assembled with 8,000 air, at 0.5× walking speed (one motor for 121 blocks).
  - In survival with no suit in the driver's seat: full health, and the rover's air fell 1 a tick. Seen from outside through the glass roof, the rider sat in the cabin.
  - It survived a server restart with its air, charge, health and shape.
  - Sneak-wrench took it apart. The two-block tank was back with the 368.5 air left, and the glass roof and console were in place.
- A lone console said "It needs a Rover Seat right behind the control console".

**Not verified in game:**
- driving the large-wheel rover up a 2-block step, or the small-wheel rover failing to
- the cabin bunk respawn
- a second rider, and getting out from back seats
- a rover turned to a diagonal when taken apart
- a wreck dropping its blocks
- the new item icons and recipes in a fabricator screen

### 2026-12-08 — Weather station, panel sweeper, ore scanner, suit upgrades, plants that clean the air · v0.2.10

The owner asked for the three unbuilt copper-and-silica machines (Ore Scanner R12, Weather Station M14,
Panel Sweeper M15), more suit upgrades, and crops that clean CO₂ (ideas.md). The numbers below are first
guesses; all are in `Tuning`.

- *Weather Station* (`WeatherStationBlock`): faces the player and draws 1 FE a tick.
  - 3 minutes (`WEATHER_STATION_LEAD`) before a dust storm or a meteor shower, its screen turns amber, it gives a redstone signal of 8, and everyone within 64 blocks hears a chime and is told which is coming and in how many minutes.
  - While a storm blows (any phase but calm) or a shower falls, the screen is red and the signal is 15. Clear is green with 0; no power, or off the planet, is dark with 0.
  - Using it prints the forecast: the storm's phase and minutes to the next (or left), and the same for meteors.
  - Recipe: machine block, circuit board, 2 copper wire, glass, 2 iron. It keeps its charge when picked up, and the wrench picks it up whole.
  - New commands for testing: `/redplanet storm in <seconds>` and `/redplanet meteors in <seconds>` set the next one's countdown.
- *Panel Sweeper* (`PanelSweeperBlock`): every 5 seconds it wipes each dusty solar panel (either kind) within 4 blocks each way, from 1 below to 2 above it, for 200 FE a panel, as far as its 4,000 FE buffer goes.
  - Using it says how many panels it reaches and how many are dusty. Its side lamp shows whether it has power for a sweep.
  - Recipe: machine block, motor, 2 iron, tech fabric (the brush). `SolarPanelBlock.wipe` is now public for it.
- *Ore Scanner* (`OreScannerItem`, handheld, no power): use it to find the nearest ore (`c:ores`) within 24 blocks.
  - It says on the action bar what it found, how far, the compass point and how far up or down, chimes higher the closer it is, and draws a short line of sparks toward it for the scanning player only.
  - Sneak-use on any block sets that block as the target (kept on the item as `redplanet:scanner_target`, shown in the tooltip). Sneak-use in the air goes back to any ore.
  - Two-second cooldown. The search skips chunk sections that can't hold the target, so it's cheap.
  - Recipe: circuit board, 2 titanium, 2 copper wire, glass.
- *Suit upgrades*, all tier 2 recipes, fitted at the suit workbench like the others:
  - **Jump Jet** (boots): press jump again in mid-air for an upward kick of 0.55, once per jump, for 60 units of suit tank air. The client gives the kick (movement is the client's) and sends `PlayerActionPayload.JUMP_JET`; the server (`SuitPerks.jumpJet`) charges the tank through the new `OxygenSystem.spendTankAir`, resets the fall, and puffs a cloud. Without the air it doesn't fire. Recipe: 2 ducts, an oxygen tank, a motor, a circuit board.
  - **Visor Compass** (helmet, `CompassHud`): a compass strip across the top of the screen with the 8 points, a tick every 15°, and the heading in degrees and block coordinates under it. Signal beacon markers move down below it while it shows. Recipe: a compass, glass, a circuit board, 2 copper wire.
  - **Magnetic Pickup** (chest, `SuitPerks`): every other tick, loose items within 6 blocks drift to the wearer at 0.35 blocks a tick. Sneaking stops it. Recipe: 8 copper wire, 2 iron, a battery cell, a circuit board.
  - The suit heater wasn't built: nothing on the planet is cold yet, so it would have nothing to do. It stays in ideas.md.
  - The survival manual's upgrade page lists the new three.
- *Plants clean the air* (`PlantAir`): every 10 seconds each room on the planet counts the plants touching its air (anything `PlantDeath.isPlant` takes: crops, saplings, flowers, leaves, cane, cactus, vines) with light 9 or more beside them, and turns `count × PLANT_CO2_PER_TICK × 200` of its CO₂ back into air.
  - One plant cleans a 32nd of one person's breath, so a person needs a field of 32.
  - Every block seals air here, plants too, so a plant is never one of the room's cells: it's counted from the cells beside it, once however many cells it touches.
  - Rooms take turns across the 10 seconds instead of all on one tick. `AirSpace.cells()` is now public (read only).
- Art: `tools/gen_planet_tools.py` draws the station's four screens, side and anemometer top, the sweeper's brush-arm top and sides, and the four item icons.

**Verified** on `runServer` and `runClientAutoJoin` in `claude_test6` (deleted afterwards; server properties put
back). Compile and datagen were clean. Screenshots in `run-client-autojoin/screenshots`, `scan_*`.
- **Plants**: two sealed 7×7 glass rooms, glowstone ceilings, both at 100% pressure and 5% CO₂. One had 49 wheat on farmland, the other nothing. Over about two minutes the wheat room's CO₂ fell from 4.90 to 4.29 blocks, 0.61, which is what 49 plants should clean. The empty room stayed at 7.35.
- **Weather station**, powered by an RTG with a redstone lamp beside it: `storm in 120` turned it to warning at once and lit the lamp. When the storm rose it went to active.
- **Panel sweeper**, powered by an RTG among 80 panels at full dust: all 80 within reach were clean within a minute, and a dusty panel 6 blocks away was left alone.
- **Ore scanner**: with an ilmenite ore placed 5 east and 2 up, it said "Ilmenite Ore: 5 blocks east, 2 up". Sneak-used on the stone floor and used again, it found the stone under the player.
- **Jump jet**: a plain jump peaked 2.6 blocks up; jump, then jump again in the air, peaked 7.1 blocks up, and landing did no harm.
- **Magnetic pickup**: 8 apples dropped 4 and 6 blocks away were pulled into the inventory; bread 8.5 blocks away was left.
- **Visor compass**: it drew the strip with S under the centre, 180°, and the coordinates, with the player facing south.

**Not verified in game:**
- the scanner's new "straight down" wording (changed after the test; it compiles)
- the station's chat warning text and chime, and the forecast printed on use
- the meteor-shower side of the station
- the station and sweeper models in the world, and any recipe in a fabricator screen
- fitting the new upgrades at the suit workbench (they were given ready-fitted)

**Known:** Jade's (and WTHIT's) look-at box sits at the top centre by default, so it covers the visor compass while
you look at a block. Jade's own settings can move it.

### 2026-12-08 — Sweeper schedule, scanner cells and slot, HUD markers moved down · v0.2.10

Owner's changes to the entry above, before playtesting.

- *Panel Sweeper* now sweeps on a schedule instead of every 5 seconds:
  - Every morning: when the planet's day count ticks over at dawn (`dayTime / 24000`). Placing it doesn't count as a morning. `/time set` to an earlier time counts as a new day too.
  - After a dust storm, if a working weather station (powered, on the planet) stands within 64 blocks: when the storm goes from any phase back to calm. Stations keep a list of themselves per dimension for this (`WeatherStationBlock.workingNear`).
  - A sweep that runs short of power carries on as power comes in, until every panel in reach is clean. The day, the storm it last saw and an unfinished sweep are saved.
  - It checks once a second (`SWEEPER_INTERVAL` is now 20). Using it now also says whether it sweeps after storms.
- *Ore Scanner*:
  - **Capacitor cells**: 25 scans a cell (`ORE_SCANNER_SCANS_PER_CELL`), kept on the item as `redplanet:scanner_charge` and shown as a cyan bar and in the tooltip. A new scanner comes charged. When the cell is spent, the next use swaps in a capacitor cell from the inventory, as flashlights do, or says one is needed. Creative players spend nothing. Each scan's message says how many scans are left.
  - **A slot** (`OreScannerMenu`, `OreScannerScreen`): sneak-use in the air opens it. Put a raw ore (or any item; one at a time) there and it looks only for ores (`c:ores`) that drop that item when mined with a pickaxe, worked out once per ore block from its loot table. Empty, it looks for any ore. The slot is kept on the scanner as the vanilla `minecraft:container` component. The scanner in hand is locked while the screen is open. The screen shows the target and the cell's scans as text and a bar.
  - Sneak-using on a block to pick the target is gone (the slot replaces it), and so is the `scanner_target` component.
- *Visor compass and beacon markers* moved from the top of the screen to just above where action-bar messages appear, over the health and hunger bars. The compass sits 2 pixels above the action bar; the beacon markers sit above the compass, or in its place without one. This also takes them out from under Jade's look-at box.

**Verified** on `runServer` and `runClientAutoJoin` in `claude_test7` (deleted afterwards; server properties put
back). Screenshots `s_*` and `ui_*` in `run-client-autojoin/screenshots`.
- Two powered sweepers among 8 dusty panels each, one 20 blocks from a powered weather station and one 160 blocks away:
  - Neither swept on being placed.
  - During a storm both fields stayed dusty. When the storm ended, the one near the station swept all 8 and the far one swept none.
  - At dawn (time moved to 23,905 and allowed to run past 24,000) both swept all 8.
- The scanner with 1 scan left found the nearest ore and was empty. The next use took the capacitor cell from the hotbar, refilled to 25 and scanned (24). Sneak-use opened the screen; clicking raw iron then the slot put 1 raw iron in (2 left in the stack), and the screen said so with "Cell: 24/25". Closed and used again, it skipped a copper ore 4 blocks away and reported "Hematite Ore: 7 blocks away, west, level with you (23 scans left)". The item then held charge 23 and raw iron in its container.
- The compass sat just above that action-bar message, with a signal beacon's marker and distance just above the compass.

**Not verified in game:**
- the screen's shortened target line ("Finds ore for Raw Iron"; the first wording ran past the panel's edges)
- a spent scanner with no cell in the inventory
- a sweep that runs out of power partway through and picks up again
- shift-clicking into and out of the scanner's slot

### 2026-12-08 — Rover roof panel, fuel cell, trailer, wrecks, aluminium and alloy, bigger hangar and its door · v0.2.10

Owner: "Build the rover stuff Rover: roof solar panel, fuel cells, trailer, wreck drops, aluminium parts, bigger
hangar bay and door."

- *Upgrades* (`RoverUpgrade`, `RoverUpgradeItem`): items you use on a factory rover (open or pressurised) to fit them. They are kept on the entity as a bitmask (`upgrades` in NBT, `redplanet:rover_upgrades` on the item) and listed in the rover's tooltip.
  - **Rover Solar Roof** (2 solar panels, 2 copper wire, a titanium ingot): charges up to 4 FE a tick at noon (`ROVER_SOLAR_PEAK_PER_TICK`), using the same sun curve as ground panels. Dust settles on it in storms like ground panels (`dust`, 0 to 3, each step losing a quarter). A brush used on the rover wipes it, and a Panel Sweeper in reach wipes rovers too. A built rover's solar panels already charge it (`RoverFrame.solarPeak`), so it takes no upgrades.
  - **Rover Fuel Cell** (a hydrogen tank, 2 circuit boards, 4 copper wire, 2 titanium; tier 2): a 40-unit gas tank (`ROVER_FUEL_CAPACITY`) that turns methane (1800 FE a unit) or hydrogen (300 FE) into up to 12 FE a tick whenever the battery isn't full. A charging pad fills it from gas tanks next to the pad's dock or on ducts joined to it, methane first (`ChargingPadBlock.fillFuel`, 0.5 a tick). `tanks()` now finds plain gas tanks and duct runs' tanks too.
  - Both draw on the rover: the roof panel block on top (with its dust) and a small hydrogen tank at the back (`RoverExtras`). The HUD has a fuel bar and a panel dust line when they're fitted.
- *Aluminium*: **Bauxite Ore** in the red plains' rust stone, y 100 to 200, 10 veins a chunk (`bauxite_ore` feature). It drops **Raw Bauxite**, which smelts, blasts or fabricates into an **Aluminium Ingot**. 3 aluminium and a titanium fabricate into 4 **Alloy Ingots**. Tagged `c:ores/aluminum`, `c:raw_materials/aluminum`, `c:ingots/aluminum`.
  - **Alloy Rover Chassis** (2 hull frames, 6 alloy ingots): the hangar takes it in place of a rover chassis. The rover it builds is 1.3× as fast and spends 0.8× the power a block (`ROVER_ALLOY_SPEED`, `ROVER_ALLOY_COST`, kept as the `ALLOY` upgrade bit).
  - **Alloy Plating** (block, 4 from the fabricator): a ship-hull block that counts half weight in a built rover's frame (`BUILT_ROVER_ALLOY_WEIGHT`).
- *Wrecks*: a rover broken by damage now drops a **Wrecked Rover** or **Wrecked Pressurised Rover** (keeping its name, upgrades and custom data) and 2 to 4 scrap metal, instead of the rover item. Put a wreck in the hangar's rover slot with 8 hull plating and 2 motors (`ROVER_REPAIR_PLATING`, `ROVER_REPAIR_MOTORS`) and Build repairs it: a rover with its name and upgrades back, and a flat battery. The screen's parts list shows the repair parts instead.
- *Trailer* (`TrailerEntity`, `TrailerItem`; 2 rover wheels, 2 hull frames, a chest, 2 titanium): a 27-slot cart.
  - Use it with a rover within 3.5 blocks to hitch it; use again to let go.
  - Hitched, it follows 2.2 blocks behind the hitch at the rover's back, and every block towed costs the rover 6 FE.
  - If it gets more than 4 blocks from where it should be, the hitch lets go. A rover doesn't bump into its own trailer.
  - Sneak-use opens it; sneak-use with a wrench picks it up (it drops its load). Hull plating mends it. It has 30 health.
- *Hangar bay*: the bay is now at least 5 wide, 8 deep and 3 high, and grows to fill the room up to 11×16×6 (`checkBay`, one row, side or layer at a time while every cell is clear). The screen's ready line shows the size. The pressurised rover fits a bigger bay better; the old 5×8×3 bay still works.
  - **Hangar Door** (4 hull plating, 2 iron, a motor make 8): a block wall at the far end of the bay. All joined door blocks open together, by hand, by redstone, or when a driven rover comes within 8 blocks. Deploy opens it too. An open door has no shape and isn't drawn; it closes 3 seconds after nothing needs it, never on an entity. A closed door is sealed, an open one lets air through (`SealedRoomCheck`), so the bay can be a pressurised garage. The bay doesn't count door blocks as clear.
- Survival manual: three new pages after the drill rig (rovers and the hangar, upgrades, trailers, wrecks and bauxite).
- Textures from `tools/gen_rover_extras.py`.

**Verified** on `runServer` and `runClientAutoJoin` in `rovertest` (deleted afterwards; server properties put back).
- An open rover with the solar roof at noon gained about 4.4 FE a tick. With the fuel cell, standing on a charging pad beside a methane tank, it filled to 40 methane; driven off the pad with a part-empty battery it gained about 12 FE a tick and burned fuel.
- Both rovers drew the roof panel (a dusty one showed dust) and the fuel cell.
- A wrecked rover dropped a Wrecked Rover with upgrades 3 and its name.
- A 9×13×5 room built round a hangar controller read "Bay ready: 9×12×4" with the door at the far end. With "Phoenix"'s wreck, 8 hull plating and 2 motors loaded, Build made "Phoenix" again with upgrades 3, and the parts and slot were empty.
- A trailer hitched to a driven rover followed it, about 4 blocks behind its centre, through a drive and a turn. The first try drove off a platform edge: the rover was wrecked and the trailer let go, as it should.
- The door: a redstone block behind it opened all 36 door blocks, and they closed when it was taken away. A rover with a driver moved 6 blocks from the door opened it; moved away, it closed.

**Not verified in game:**
- bauxite generating in a new world, and the alloy chassis build and its speed
- wiping a roof with a brush, and the sweeper wiping a rover
- a hydrogen-only fuel fill
- the trailer's chest screen, wrench pick-up and plating repair
- the shortened HUD line ("Panel clean") and hangar line ("Repairs wreck"); the first wording ran past the panels

### 2026-12-08 — Hangar remote: pump the bay down and open the door, or shut it and fill the bay · v0.2.10

Owner: "build a hangar remote. It's an item you can hold, or a block that can be placed in the byo rover maybe,
connecting it to a hangar door, and the hangar connected to an air tank should be able to use the remote to
depressurize the hangar and open the door, and then also close the hangar door and pressurize the hangar"

- **Hangar Remote** (`HangarRemoteItem`; a circuit board, 2 copper wire, a battery cell, a titanium ingot; tier 2): use it on a Hangar Controller, or on its Hangar Door (the controller whose bay that door closes is found, within 2 chunks), to link it. The link is a dimension and position (`redplanet:hangar_link`, shown in the tooltip). Use it anywhere else to press it. It reaches 128 blocks (`HANGAR_REMOTE_RANGE`), in the same dimension, while the hangar is loaded.
- **Hangar Remote Panel** (`HangarRemotePanelBlock`, its block entity and item; a circuit board, 2 copper wire, a hull plating): the same as a small wall plate. Link the item the same way, then place it; the panel keeps the link and is pressed by hand or by a redstone signal. Built into a rover made of blocks, the driver presses it by using it or with the hangar key.
- **Hangar key** (H by default, `LightKey.HANGAR`, `PlayerActionPayload.HANGAR_REMOTE`): presses a remote in either hand, or else the first linked panel built into the rover you ride (`BuiltRoverEntity.hangarLink`).
- What a press does (`HangarBlockEntity.remote`), decided by the bay's air rather than by the door, since the door shuts itself a few seconds after it was last needed:
  - **The bay holds air** (sealed, above 0.05 pressure): its air is pumped into the storage tanks that touch the bay or feed it through a supply vent (the airlock's `reachableTanks`, now public), in about 8 seconds (`HANGAR_CYCLE_TICKS`). What the tanks can't hold is vented. Then the door opens.
  - **Otherwise**: the door shuts if it was open (not if anything stands in the doorway), and half a second later (`HANGAR_SHUT_TICKS`) the bay fills from the same tanks to full pressure. If no tank reaches the bay, or they run dry, it says so and stops.
  - Messages in the action bar say what it is doing and how it ended; a second press while it cycles says it is busy.
- The hangar no longer vents its bay by opening the door itself: a driven rover coming near doesn't open the door while the bay holds air or a cycle runs, and Deploy pumps a bay full of air down first and opens the door after. Opening the door by hand or by redstone still opens it at once.
- Using a remote or remote panel on the controller or the door no longer opens the hangar screen or the door (`useItemOn` lets the item link instead).
- Survival manual: a Hangar Remote page after the rover pages. Textures from `tools/gen_hangar_remote.py`.

**Verified** on `runServer` and `runClientAutoJoin` in `remotetest` (deleted afterwards; server properties put
back). A 9×12×4 bay (432 cells of air) behind a hangar door, with two storage tanks of 400 set into its side wall.
Screenshots `remote_*`, `rover_remote` and `built_*` in `run-client-autojoin/screenshots`.
- A remote panel on the outside wall, linked by NBT and pressed with a redstone block: the empty bay filled (the tanks gave up 432). Pressed again, the bay pumped down into the tanks (797 of 800 back) and the door opened, then shut itself 3 seconds later.
- A Hangar Remote used on the door linked to the controller at 6, 150, 30. Used in the air it said "Filling the hangar…" and filled the bay. The H key then said "Pumping the hangar down…", then "Hangar door open", with the door open.
- A rover built from blocks with a linked panel on its side: with no remote in hand, H while riding it filled the bay.
- With the bay full, that rover with its driver moved 5 blocks from the door: the door stayed shut. H then pumped the bay down and opened it.
- The first try at linking on the door opened the door instead; fixed with `useItemOn` on the door and controller, then linked as above.

**Not verified in game:**
- the "Something is in the doorway" refusal, the out-of-range and lost-link messages, and running out of tank air partway
- Deploy from a pressurised bay
- linking by using the remote on the controller itself, and placing a linked panel from its item
- pressing a panel built into a rover by using it, rather than with H

### 2026-12-08 — Display panel: readings from linked blocks, joined into big screens · v0.2.10

Owner: "make a display panel? It should look like the pressure gauge, but it's configurable. Link it to other
blocks and then in its ui you can select what information is displayed from the blocks, kinda like how the mod
integrated dynamics works. Also, this block should form a multi block with other panels in a rectangle so you can
have a large screen"

- **Display Panel** (`display/DisplayPanelBlock`, its block entity; 2 glass panes, a circuit board, 2 copper wire, a hull plating make 2): a wall plate like the Air Monitor (the "pressure gauge"), but full-size and two pixels deep, with a dark glass screen (`tools/gen_display_panel.py`) and a raised frame. Lit text, as on the monitor. Gives off a little light.
- **Big screens** (`DisplayScreens`): panels touching edge to edge on a wall, facing the same way, that fill their bounding rectangle exactly (up to 12×12, `DISPLAY_MAX_SIZE`) are one screen. Any other shape: each panel stands alone. Worked out a tick after any panel is placed or broken. The frame runs round the outside only (block-state properties `up`, `down`, `left`, `right` say which edges join; 16 models made in datagen). The top-left panel as seen from in front is the master: it holds the setup and draws across the whole screen. When screens join, the master keeps its setup, or takes the first one it finds among the others.
- **Linking** (`DisplayLinks`): with the wrench in config mode, use it on a display (any panel of a screen) to pick it, then on any block within 32 blocks (`DISPLAY_LINK_RANGE`) to link it, or unlink it if it was. Up to 16 blocks (`DISPLAY_MAX_LINKS`). Use it on the display again to put it down.
- **Readings** (`DisplayReadings`), offered by what the block is, found through NeoForge capabilities (inside, else any face), so they work on any mod's blocks:
  - always: name, redstone (the strongest signal into the block, 0 to 15)
  - energy storage: energy (stored / capacity FE), charge (%)
  - items: items (total count), slots used, most of (the biggest stack)
  - fluids: fluid (mB and the fluid), fluid level (%)
  - Red Planet gas: gas (amount / capacity and kind), gas level (%)
  - air (on airless worlds; the block's own cell, or the worst room touching it): O₂, CO₂, pressure, coloured like the monitor's, "NO SEAL" outdoors, "BREACH" when leaking
  Values are read on the server once a second (`DISPLAY_INTERVAL`) and sent with the master's block-entity update; "—" when the block is gone or not loaded.
- **The setup screen** (`client/DisplayPanelScreen`; use any panel): a title; the linked blocks (click to pick, × to unlink and drop its lines); what the picked block can show ("+" adds a line); and the lines, each with a label box (empty: the reading's name), B/T for bar or text, ↑ to move up, × to take off. Up to 16 lines. Every change is sent at once (`DisplayConfigPayload`); the lists are laid out again from the server's answer. "Screen: 3 × 2" shows the size; with nothing linked it explains how to link.
- **Drawing** (`client/DisplayPanelRenderer`): the title centred, then each line with its label on the left and value on the right, or with a bar under them. Rows share the screen's height, up to three quarters of a block each, and text shrinks to fit the width. With no lines, "No data: use to set up".
- `DevControl`: `click x y` now works on any screen (window pixels), and `type <text>` types into the focused box.
- Survival manual: a Display Panel page after the hangar remote's.

**Verified** on `runServer` and `runClientAutoJoin` in `displaytest` (deleted afterwards; server properties put
back). Screenshots `display*` and `link*` in `run-client-autojoin/screenshots`.
- Six panels placed as a 3×2 wall formed one screen: the master at the top-left, 3 × 2, with the frame edges set to match (a middle bottom panel joined up, left and right; the top-left joined down and right).
- With a battery, a storage tank of 300 air and a chest of 40 apples and 12 iron linked, the screen read "Base status", Battery 75% with a bar, Energy 30,000 / 40,000 FE, Air tank 300 / 400 with a bar, Pantry 52, Most of 40 Apple. A redstone block by the battery made a "Signal" bar read 15, full.
- The setup screen listed the three blocks; the battery offered name, energy, charge, O₂, CO₂, pressure and redstone. Clicking "+ Redstone" added a line; B/T made it a bar; typing in its label box named it "Signal". All three changes reached the server.
- A config-mode wrench on a lone panel said "Display picked (0 linked)…"; then on the battery "Linked Capacitor Bank to the display", and the link was saved. The lone panel showed its full frame and the "No data" hint.
- Breaking the middle bottom panel split the screen: every panel stood alone with a full frame, and the top-left kept the setup. Putting it back re-formed the 3×2 screen with its setup.
- The bars first drew only their dark background: the fill was at the same depth and lost. Fixed by drawing the fill a little further out.

**Not verified in game:**
- fluid and gas-handler readings on blocks other than the storage tank; air readings on a monitored room
- screens joining with two setups (only the master's is kept; the other panel's is left unused)
- the ▲ ▼ pages of a long list, ↑ and × on lines, unlinking from the screen
- a 12×12 screen, and readings from a block more than 32 blocks off or in an unloaded chunk

### 2026-12-08 — Advancements: a Red Planet tab that follows the survival manual · v0.2.11

Owner: "will it be better to make our own quest book? or use something like the standard FTB quest system?"
Decided: neither; vanilla advancements, with the survival manual kept for the reading. They come with a
tree screen, saved progress, multiplayer sync and toasts, and an FTB Quests pack can use them as tasks.

- **A Red Planet tab** (`data/RedPlanetAdvancements`, made by datagen into `data/redplanet/advancement/`), 33 advancements on a rust stone background, in the manual's order:
  - **Air**: Red Planet (arrive) → Patch Job (mend a suit piece with a kit) → Spark of Life (wrench the broken RTG) → Breathing Room (breathe a sealed, pressurised room's air; goal). From there: Fresh Filter (a CO₂ filter into a scrubber), Spare Air (an oxygen tank), Cycle Through (cycle an airlock) → Bottled Air (storage tank), Weathered (see out a dust storm; goal) → Shooting Stars (live through a meteor shower; goal), Groundwork (habitat soil) → Daily Bread (goal). Last Words (read the black box) hangs off the root.
  - **Workshop and power**, from Spark of Life: Workshop (place the fabricator) → Rust to Iron → Harder Stuff (titanium) and Printed Circuit → Foundations (machine block) → Mission Control (display panel); Sunward (solar panel) → Night Shift (capacitor bank) → Multi-Junction (goal).
  - **Chemistry**, from Foundations: Split Water (electrolyzer) → Making Methane (Sabatier) → Gas Power (methane generator), and Pond Life (algae bioreactor).
  - **Tier 2**, from Foundations: Precision Work (assembler) → Tailored (fit a suit upgrade; goal), Deep Core (drill rig).
  - **Rovers**, from Foundations: Wheels Down (ride any rover) → Built It Yourself (assemble one from blocks; goal), Hangar Bay (place a hangar controller) → Shirtsleeves (ride in a pressurised rover; challenge).
- **Milestones** (`advancement/Milestones`): one criterion trigger, `redplanet:milestone`, with a name, for what vanilla triggers can't see. Fired from the repair kit, the broken RTG, the oxygen system (once a second while breathing breathable room air, not a rover cabin), the dust storm going from fading to calm and a meteor shower ending (every living player on the planet), an airlock cycle started by a player, rover assembly and fitting a suit upgrade. The rest use vanilla triggers: items in the inventory, blocks placed, riding an entity, a filter used on the scrubber.
- `crash_log` keeps its name, so reading the black box is still remembered, but it is now made by datagen with a title and icon; the hand-written JSON is gone.
- No rewards on any of them yet.
- `DevControl`: `advancements` opens the advancements screen.
- Datagen has to run with `-PwithInventoryMods=false`: Mouse Tweaks crashes the data run.

**Verified** on `runServer` and `runClientAutoJoin` in `advtest` (deleted afterwards; server properties put back).
The server loaded all advancements with no errors. Each of these was checked with `@a[advancements={…}]`:
- Red Planet on arriving; Rust to Iron from a given iron ingot.
- Weathered from `storm end` then `storm clear`; Shooting Stars from `meteors start` then `meteors end`.
- Spark of Life from the wrench used on the broken RTG of a crash site built by command; the RTG became a working one.
- Breathing Room inside a sealed hull-plating box set to full pressure, in survival.
- Workshop from placing a fabricator; Patch Job from a repair kit on a worn helmet.
- Wheels Down and Shirtsleeves together from `ride` onto a pressurised rover.
- Screenshot `adv_tab` in `run-client-autojoin/screenshots`: the Red Planet tab first, with the Patch Job toast.

**Not verified in game:** Cycle Through, Built It Yourself, Tailored and Fresh Filter (their code paths only), the
item and placement advancements other than the two above, and how the tree's layout reads once it is all unlocked.

### 2026-12-08 — Modpack: a CurseForge pack with an FTB Quests book built on the advancements · v0.2.11

Owner: "Can we start building a mod pack around red planet? I'd like it to have the ftb quest mod too to guide
the player through the complex systems were making". Builds on the advancement tab above: most quests tick
when an advancement does, so the mod's milestones drive the book and the book needs no code.

- **`modpack/`** holds the pack. FTB Quests is on CurseForge only (not on Modrinth), so it is a CurseForge pack:
  - `modpack/mods.json`: the mods by CurseForge project and file id. FTB Quests 2101.1.41 (289412/10134835), FTB Library 2101.1.41 (404465/10116940), FTB Teams 2101.1.12 (404468/9434081), Architectury API 13.0.12 (419699/9608861), JEI 19.76.1.484 (238222/9882346), Jade 15.10.6 (324717/8591319). JEI and Jade are the versions the dev runs use. Ids looked up through api.cfwidget.com. Name and author are placeholders.
  - `modpack/config/`: copied into the pack's overrides. So far only the quest book.
- **`./gradlew modpackZip`** builds `build/modpack/RedPlanet-<version>.zip`: `manifest.json` (NeoForge 21.1.267, the mods above), `overrides/config`, and this build's jar in `overrides/mods`. It doesn't bump the version. Import it in the CurseForge app with Create Custom Profile, then Import.
- **Dev runs load FTB Quests** (`withFtbQuests=true` in gradle.properties; off with `-PwithFtbQuests=false`): the four jars from FTB's Maven (`maven.ftb.dev/releases`) and Architectury's, `localRuntime` and not transitive, so nothing is compiled against or published. FTB Quests 2101.1.41 asks for Architectury 13.0.11 in its pom; 13.0.12 is used to match the pack.
- **`syncQuests`** (a `Sync` task, run before `runClient`, `runServer` and `runGameTestServer`) replaces `run/config/ftbquests/quests` with the pack's. In-game quest edits in `run/` are lost on the next run.
- **`tools/gen_quests.py` writes the book** and is its source. Quests are data in the script. Each object's id is a SHA-1 of its key (`quest/<chapter>/<name>`, `task/...`, `chapter/...`), so ids stay put when quests are reworded or moved, and progress keeps. Text goes in `lang/en_us.snbt` as `quest.<id>.title` / `quest_subtitle` / `quest_desc` and `chapter.<id>.title` / `chapter_subtitle`: FTB Quests 2101 reads quest text from there, not from the chapter files. Format read from the FTB Quests `1.21.1/main` source (`BaseQuestFile`, `TranslationManager`, quest file version 13). The script stops on an unknown dependency or an item missing from the mod's lang file.
- **The book**: 8 chapters, 64 quests, in the manual's order: Crash Site (9), Workshop (11), Power (7), Weather (4), Habitat (8), Chemistry (8), Precision Work (8), Rovers (9). Quests can depend on ones in earlier chapters (Multi-Junction needs the assembler; Rover Parts needs tech fabric for the seat).
  - Tasks: 33 advancement tasks (one for every advancement in the tab), item tasks that only check the inventory (`default_consume_items: false`), and checkmarks for 3 things nothing can see yet (pulling the generator lever, filling the suit tank, wrench modes).
  - Text is taken from the survival manual and item tooltips. The weather station, panel sweeper, ore scanner and charging pad quests were checked against their tooltips and MODLOG entries.
  - Rewards on 3 quests only: a CO₂ filter for Breathing Room, a repair kit for Weathered, 100 XP for Shirtsleeves. Rewards are claimed by hand (`default_autoclaim_rewards: "disabled"`), per player. 13 quests are optional side quests.

**Verified** on `runServer` in a throwaway world `questtest` (deleted afterwards, `level-name` put back to `world`):
- FTB Quests logged `Loaded 1 chapter groups, 8 chapters, 64 quests, 0 reward tables` and its translation table, with no FTB warnings or errors.
- `ftbquests reload` over RCON reloaded the book cleanly.
- Every advancement a quest names has a datagen JSON.
- FTB Quests rewrote the files in `run/` on shutdown in its own layout (sorted keys, CRLF). The two copies have the same number of tasks, advancements, dependencies, positions and descriptions: only the formatting changed.
- `modpackZip` built a 2 MB zip with the manifest, quest book and jar.
- `runGameTestServer` can't be used to check this: with no game tests registered it stops with "No test functions were given!". The FTB jars did resolve and load in that run.

**Not verified:** the book in a client (layout, how quests and icons look, the text wrapping), any quest ticking in play, importing the zip into the CurseForge app, and a fresh pack install outside the dev setup.

### 2026-12-08 — Display panel: machine readings, totals, alerts with redstone, big and graph lines · v0.2.11

Owner: "Keep adding to the panel". Built the five display follow-ups in `ideas.md`.

- **Machine readings** (`display/MachineReadings`), offered only by Red Planet's own machines:
  - Fabricator and Precision Assembler: Status (the fabricator screen's words), Progress, Queue (crafts waiting and the next one, "3 Circuit Board +5").
  - Hangar: Status, Progress (building a rover), Bay air (the bay's pressure, "Not sealed" when it isn't a room), Bay door (open, shut, no door). New `HangarBlockEntity.bayPressure` and `doorState`.
  - Drill rig: Status, Drill depth (the y being dug), Blocks mined.
  - Reclamation Mill and Recycler: Progress.
  - Solar panels: Output (FE/t), Sunlight (%).
  - Weather station: Dust storm ("In 12 min", Rising, "Raging · 5 min left", Fading) and Meteors, as its own forecast says them; "No reading" without power or off the planet.
- **Every reading has a number now** (`DisplayReadings.Value.number`): the amount, or the percent for the percent readings. Alerts compare with it, and graphs of readings without a fraction draw it.
- **All linked, added up**: with two or more blocks linked, "Σ All linked" heads the linked-blocks list. It offers energy, charge, items, fluid, fluid level, gas and gas level of every linked block together (`DisplayReadings.total`; blocks without that store are left out). Saved as a line whose link is -1. Unlinking down to one block drops those lines.
- **Alerts**: each line's alert button goes no alert (·), below (<), above (>). A box beside it takes the number, in the line's own units. While a line's alert is lit, it shows red and blinks twice a second. Every panel of the screen gives a weak redstone signal of 15 (`DisplayPanelBlock.getSignal`). The panels around it are told when it changes, and when a panel joins another screen.
- **Line styles**: the style button goes text (T), bar (B), big (A), graph (G).
  - Big: the label small along the top, the value as large as fits under it.
  - Graph: columns for the last five minutes, one sample every 5 seconds (`DISPLAY_GRAPH_SAMPLES` 60, `DISPLAY_GRAPH_EVERY` 5), newest on the right. Fractions are drawn against the full height; plain numbers between their lowest and highest. Samples live on the master only and are not saved, so a graph starts again after a restart.
  - Big and graph lines take three rows' height.
  - Saved lines with the old `bar` flag load as bar or text.
- **Breaking a screen's top-left panel keeps its setup**: it goes to the panel beside it on the screen, or below, before the screen is worked out again. That panel shows it (alone, if what is left isn't a rectangle), and a new top-left panel takes it back when the screen re-forms.
- **Link lines**: holding a config-mode wrench draws a blue line from the middle of each screen within 64 blocks to each block it reads, with a box round the block, as the airlock controller's are drawn (`WrenchOverlay`).
- The setup screen's columns are narrower to fit the new buttons.
- The manual page and the panel's tooltip mention styles and alerts.

**Verified** on `runServer` and `runClientAutoJoin` in `displaytest2` (deleted afterwards; `level-name` put back). Screenshots `disp2*` in `run-client-autojoin/screenshots`.
- A 4×3 screen with two batteries (30,000 and 10,000 FE), a fabricator, a powered weather station and a solar panel showed:
  - an "All batteries" bar: total charge
  - Battery A at 75% as a graph, with an alert below 80: blinking red, and a redstone lamp beside the screen lit
  - Status Idle, Queue Empty
  - Dust storm "In 77 min"
  - Solar big, "8 FE/t" (29 earlier in the day)
- In the setup screen:
  - The links list started with "Σ All linked"; picked, it offered Energy, Charge and Items.
  - "+ Charge" there added a total line, which drew as "Charge 46%".
  - The style button turned Queue from T to B.
  - The alert button turned Status to "<" and showed its number box.
  - Typing 50 into Battery A's alert box saved 50; the alert went out and the lamp went dark.
- Breaking the top-left panel: the panel to its right took the title and lines, and every panel stood alone. Putting it back re-formed the 4×3 screen, its master holding the setup again (all seven lines), the other panel empty.
- With a config wrench held, blue lines ran from the screen to all five blocks, each boxed.

**Not verified in game:**
- the hangar, drill, mill and recycler readings, the meteor forecast, and Sunlight
- the storm reading while a storm blows
- an alert "above", a graph of a plain number (min to max), and graphs over a restart
- totals of fluid and gas
- the setup screen after moving its columns 6 pixels right (only compiled)

### 2026-12-14 — Quest book checked in a game client; DevControl can hover and scroll any screen · v0.2.11

Owner: "Yes, test quest book" (R1 in `ideas.md`: nobody had opened the book in a client yet).

- **`DevControl`** (dev only) gains two commands, so an agent can work screens that aren't containers, like
  the FTB Quests book:
  - `mouse <x> <y>` moves the game's own cursor to window pixels, for hover tooltips. It calls
    `MouseHandler.onMove` by reflection and leaves the system cursor alone.
  - `scroll <x> <y> <amount>` now also works on other screens, in window pixels, as `click` already did.
  - FTB Library's buttons only take a click where the game thinks the cursor is, so `mouse` must come
    before `click` there.

**Verified** on `runServer` and `runClientAutoJoin` (854×480 window) in `questtest3` (deleted afterwards;
`level-name` put back). Screenshots `qb_*` in `run-client-autojoin/screenshots`.
- The server logged `Loaded 1 chapter groups, 8 chapters, 64 quests, 0 reward tables` with no FTB errors.
- The Quest Book item opens the book on Crash Site, with Alive already done.
- Hovering the left edge opens the chapter list: all 8 chapters in order with their icons, and the hovered
  chapter's subtitle as a tooltip (Rovers).
- All 8 chapters draw their quests with icons, shapes (gear, hexagon) and dependency lines; quests whose
  dependencies aren't done show locked.
- A quest's window shows its title, task, rewards, subtitle and description; the text wraps cleanly (Patch
  Job, Breathing Room).
- Quests tick in play:
  - `advancement grant … redplanet:suit_repaired` completed Patch Job (advancement task) and unlocked Wake
    the RTG.
  - Giving 2 Hull Plating completed Seal the Ship at once (item task).
  - Spark of Life and Breathing Room granted: Breathing Room completed, its reward showed as claimable, and
    clicking it put a CO₂ filter in the inventory.

**Found:** at this window size the Crash Site chapter doesn't fit. It opens on Alive, and Breathing Room's
right half and the three quests after it (Topping Up, Spare Air, Fresh Filter) are off the right edge until
the player drags the view. The other 7 chapters fit.

**Not verified:** the book at other window sizes or GUI scales, the optional and checkmark quests, quests
across chapters ticking in a real playthrough, two players sharing progress (FTB Teams), and the CurseForge
import.

### 2026-12-14 — Quest book: the Crash Site chapter fits the screen · v0.2.11

Owner: "Yes, fix the layout", for the Crash Site chapter running off the right edge (entry above).

- The book first opens on Crash Site looking at 0, 0, where Alive stood at the chapter's left end. The other
  chapters are centred on their own quests when picked, so only this one ran off.
- `tools/gen_quests.py`: every Crash Site quest moves 3 columns left, so the chapter (columns -5 to 5) is
  centred on 0, 0. Only the x positions in `crash_site.snbt` change; quest ids are hashes of their keys, so
  progress keeps.

**Verified** on `runServer` and `runClientAutoJoin` (854×480 window) in `questtest4` (deleted afterwards;
`level-name` put back): the book opened on Crash Site with all 9 quests on screen, Last Words on the left and
Topping Up, Spare Air and Fresh Filter on the right. Screenshot `qb_fit` in `run-client-autojoin/screenshots`.

**Not verified:** other window sizes and GUI scales; a world where the player had already scrolled the
chapter (FTB Quests may keep the old view).

### 2026-12-14 — Every playtest issue in `issues.md` · v0.2.11

Owner: "take a look at the issues file and implement everything". One line per issue, in the file's order.

**Start**
- CO₂ scrubber beside the RTG: `CrashSite` puts it at (-7, 1, -3) facing south, next to the RTG, so no cable
  crosses the floor. Survival manual and Fresh Filter quest say "beside the RTG".
- Signal beacon set into the roof: `CrashSite` puts it at `origin.offset(2, 5, -1)` with a hull-frame mast, and
  charges its battery when it places it.

**Red Planet**
- Phantoms: new `environment/PlanetPhantoms` runs a vanilla `PhantomSpawner` on the planet. Vanilla gives one only
  to the overworld. All the vanilla rules hold: `doInsomnia`, night, open sky, three nights without sleep.

**Items**
- No eating with a helmet on: new `SuitMeals` cancels eating any food while a space suit helmet is worn.
- Auto-feeder: new suit upgrade `suit_upgrade_auto_feeder` (helmet). While the helmet is on and hunger is at or below
  `Tuning.AUTO_FEEDER_BELOW` (14), it feeds the wearer Nutrient Paste from their inventory. It is fabricated at
  tier 2 from 2 bioplastic, 4 copper wire, a motor and a circuit board.
- Nutrient Paste: new item with the nutrient bar's food values (5 nutrition, saturation modifier 2.0). The
  recycler presses 4 food scraps (new tag `redplanet:food_scraps`: algae, rotten flesh, spider eye, poisonous
  potato) into 1. Textures from new `tools/gen_food_extras.py`. Manual page "Eating" added.

**Recipes**
- Either cable in recipes: new item tag `redplanet:cables` (cable, copper cable); every recipe that took a cable
  takes the tag.
- Iron shovel: new fabricating recipe `iron_shovel`.
- Dense stone in the mill: new recycling recipe `raw_titanium_from_dense_stone`, mill only. `RecyclingRecipe`
  gains `mill_only`, `byproduct` and `byproduct_share`, and `find(level, stack, mill)` skips mill-only recipes in
  the recycler.
- Reclamation mill recipe: a motor drive and 1 motor instead of 3 motors.

**Achievements**
- "WOOSH!" (`room_depressurised`): granted to players near a pressurised room when it is breached
  (`Milestones.awardNear` from `AirSpaces` and `Decompression`).
- "I Hope You Have a Backup Pantry" (`crops_lost`): granted to players near crops that die from losing their
  room's air. Both have optional quests in the Habitat chapter.

**Tooltips**
- Airlock controller and open doors: `AirlockControllerBlockEntity.reaches()` no longer warns that air can't
  reach a linked tank just because the airlock doors are open. When the room check fails it falls back to
  `cellsDoorsShut`: a flood fill from inside the airlock that treats doors, trapdoors, fence gates, pneumatic
  and hangar doors as walls, capped at `AIRLOCK_MAX_VOLUME` and abandoned at open sky. If that can't decide,
  it gives no warning rather than a false one.

**Blocks**
- Supply vents suck: a storage tank in Pump mode now draws through every duct face set to take in gas, not
  only its gauge side, so supply vents on that run pull air back into it (an airlock's vents, say).
  Supply vent and storage tank tooltips say so.

**Machines**
- Prefab kit doors: `Prefabs.ALTERNATIVES` is one group (pneumatic door, pneumatic viewport, bulkhead door,
  bulkhead viewport), so any of the four stands in for another. The tooltip lists only each part's default
  item; the "either" lang keys are gone.
- Drill rig is two blocks tall: `DrillRigBlock` has a `half` property. The invisible upper half
  (`UPPER_SHAPE`) holds the space above, so a chest can't go there. Placement needs that space. Breaking
  either half breaks the rig, and only the lower half drops it, with its energy and sides. Clicks, buckets
  and capabilities on the upper half go to the lower half. Rigs already in a world grow an upper half when
  there's room (checked every 40 ticks). The wrench picks the rig up by either half.
- Fabricators craft from their output slots: `FabricatorBlockEntity.materials()` is inputs plus outputs, for
  queueing, crafting and the screen's "can make" list.
- Assembler and supply lockers: `inputLockers()` covers lockers touching any of the machine's blocks (the
  assembler's head and tail) through faces whose item mode takes in. `outputLockers()` uses faces that give
  out. New `LockerLinks.lockers(level, parts, link, through)`. This applies to the fabricator too.
- Signal beacon needs power: new `SignalBeaconBlockEntity` with an 18,000 FE battery. It draws
  `SIGNAL_BEACON_DRAW` (3 FE a tick) while it has range. Its own panels make up to `SIGNAL_BEACON_SOLAR_PEAK`
  (8 FE a tick) in full sun, scaled like a solar panel at the mast top, so at peak it runs and charges, and
  in low sun it drains. A full battery runs it 6,000 ticks, about to midnight. It also takes cable power.
  Unpowered, its range is 0. Message `signal_beacon.no_power` on use; loot keeps the charge.
- Recycler crank: no more winding up. A turn only takes when the crank is nearly run down (≤
  `RECYCLER_CRANK_RETURN`, 4) and sets it to 16 ticks; without a motor it runs down a tick at a time, so you
  keep cranking.
- Mill byproducts: impact slag gives raw titanium at a quarter share; stained rust stone gives iron at a
  quarter. JEI's recycling category shows the byproduct slot.
- Drill rig pushes to storage: `eject()` every 10 ticks pushes into any item handler beside either half or on
  top.
- Mill and supply lockers: `MillBlockEntity` no longer pulls from supply lockers.
- JEI "+" on fabricators: new `compat/jei/FabricatorTransferHandler`. In a fabricator or assembler screen, the
  "+" on a fabricating recipe queues one craft (shift: as many as the materials allow). Linked locker stock
  counts toward the materials. It is greyed out with a reason when materials are missing or the recipe needs
  the assembler.
- Drill rig depth: a stop depth set on its screen (− and +, shift for 10). After it digs out that layer it
  stops with "Done: reached its stop". Saved as `stop_y`; `NO_STOP` is `Short.MIN_VALUE`, because menu data
  goes over the network as shorts.
- Suit bench armor: `SuitWorkbenchMenu` shows the four armor slots across the top, as the O₂ generator does
  (`OxygenGeneratorMenu.armorSlot`). The piece and upgrade row moved down to y 40.
- Hangar and solar stands: `HangarBlockEntity.panelOver` looks up through solar scaffolds and trackers (at most
  `MAX_STANDS`, 8) for the panel on top.

**Visuals**
- Cracked helmet: new `client/VisorCrackHud` draws `textures/gui/visor_crack.png` over the whole screen in first
  person while the worn helmet is broken. The texture is from new `tools/gen_visor_crack.py`.

**Verified** on `runServer` and `runClientAutoJoin` in `claude_issues_test2` (deleted afterwards; `level-name`
put back). Screenshots `bf_after`, `suit_bench` and `drill_stop` are in `run-client-autojoin/screenshots`.
- Drill rig:
  - A rig placed by `setblock` grew its upper half within 4 seconds.
  - Removing the upper half removed the rig.
  - On its screen, + then − twice set the stop to y 117 (screen: "Stop: y 117").
  - With power it dug layers 119 to 117 (9 blocks), then stopped and stayed stopped with power left.
  - The first screenshot showed the stop label running under the − button. Both buttons moved beside the
    keep button at y 58, and the second screenshot is clean.
- Signal beacon: charged 640 FE in 80 ticks of full sun (8 FE a tick) and stayed unpowered with no mast.
- Suit bench: the worn helmet, chest, legs and boots show in the new top row.
- Cracked helmet: the crack draws across the view.

**Not verified in game:**
- The crash site layout in a fresh world.
- Phantoms.
- Eating and the auto-feeder.
- The cable, shovel, mill and byproduct recipes.
- The two achievements.
- The airlock warning, and supply vents sucking.
- Prefab door swaps.
- Fabricators using their outputs.
- Assembler lockers, and the JEI "+".
- The crank.
- Drill pushing.
- The hangar on stands.
- A beacon with a mast, at night.

All of these compile, and datagen ran clean.

### 2026-12-14 — Bottle filler · v0.2.11

Owner's idea (`ideas.md`, Mine → Blocks): six O₂ tanks kept full, from the room in front or by duct, with a
sneak-click or a redstone pulse swapping all of a player's tanks for full ones.

- New block `bottle_filler` (`machine/BottleFillerBlock`, `BottleFillerBlockEntity`, `BottleFillerMenu`,
  `client/BottleFillerScreen`, `BottleFillerEvents`). It faces like a generator; the front texture is six tanks
  in two rows (new `tools/gen_bottle_filler.py`).
- **Store:** `BOTTLE_FILLER_CAPACITY` = 6 tanks' worth (28,800 units). It fills racked tanks from the store
  at once.
- **Where the oxygen comes from**, up to `BOTTLE_FILLER_DRAW_PER_TICK` (40) a tick:
  - On any face but the front: an oxygen generator or storage tank it touches, or the generators and
    giving-out storage tanks on a duct run joined there (new `DuctNetworks.Network.sources()`). Only the O₂
    share of a tank's air counts.
  - The room it faces, at most `BOTTLE_FILLER_ROOM_AIR_PER_TICK` (0.2 air a tick). It never takes the room
    below `BOTTLE_FILLER_ROOM_FLOOR` (85%) full.
  - The filler joins duct runs as an O₂ block on every face but its front.
- **Swap** (`swap(ServerPlayer)`): sneak-use, or a rising redstone edge for every player standing in the block
  in front of it (a pressure plate or palm reader). It does the suit's main and spare tanks first, then the
  inventory's O₂ tanks. Each is swapped for the fullest racked tank that is fuller.
  - Message: "Swapped N tanks for full ones" or "No full tanks to swap".
  - Comparator: full tanks × 15 / 6.
  - Hoppers can put in any tank and take out only full ones.
- **Using it:** a plain use opens a screen with the six slots and an O₂ gauge.
- **Recipe** (fabricating): machine block, 2 titanium, 2 ducts, circuit board. Wrench pickup, pickaxe, creative
  tab, manual page "Bottle Filler", Habitat quest "Tank Rack".

**Verified** on `runServer` and `runClientAutoJoin` in `claude_issues_test2`:
- Beside a storage tank holding 400 air, the filler drew 4,040 units while the tank lost 202 air (20 units an
  air).
- Two empty tanks in the rack filled.
- Sneak-use with an empty tank in the inventory and a 4,240 suit tank swapped both for full ones: "Swapped 2
  tanks for full ones", the suit at 4,800 and the inventory tank at 4,800. The rack refilled itself.
- Stepping on a stone pressure plate in front swapped a new empty tank for a full one.
- The front texture and Jade readout render (screenshot `bf_after`).

**Not verified:** drawing from a room and from a duct run, the 85% floor, the comparator, hopper
automation, the screen.

### 2026-12-14 — Meteor Fields biome · v0.2.11

Owner's idea (`ideas.md`, Mine → Environment): like the plains, but more meteors, some underground, more
meteor storms, and three times the titanium ore.

- **The planet has two biomes.** `dimension/the_red_planet.json` switches from a fixed `red_plains` source to
  `minecraft:multi_noise`.
  - The router's `temperature` was a constant 0. It is now `shifted_noise` of `minecraft:temperature`
    (`xz_scale` 1.0).
  - Meteor Fields take temperature 0.3 to 1, red plains −1 to 0.3. The other parameters cover everything.
  - Terrain doesn't read temperature, so the ground is the same; only features differ.
  - Existing worlds keep their old chunks; new chunks get both biomes.
- **`biome/meteor_fields.json`** is the plains' biome with three changes:
  - `meteor_field`: surface meteors at rarity 6 instead of 40, about 7 times as many.
  - `ilmenite_ore_rich`: ilmenite at count 6 instead of 2.
  - `buried_meteor`: new feature, 1 in 3 chunks, at y from 8 above the bottom to 50. It is new
    `worldgen/BuriedMeteorFeature`, placed only where everything within 3 blocks is solid. It uses the
    crater meteor's ball, now pulled out of `Meteor.strike` as `Meteor.body`, and 60% carry ore.
- **Meteor storms** (`MeteorShower`): while anyone is in the fields, the calm runs out
  `METEOR_FIELDS_CALM_SPEED` (3) times as fast. During a shower, a player there gets impacts
  `METEOR_FIELDS_IMPACT_FACTOR` (2) times as often.
- Lang `biome.redplanet.meteor_fields`. The manual's meteor page and the Falling Sky quest say "In the Meteor
  Fields they come more often".

**Verified** on `runServer` in `claude_issues_test` and `claude_issues_test2` (deleted afterwards):
- At the first noise scale (0.25, threshold 0.4) the nearest field was 1,450 to 3,400 blocks from most sample
  points. The scale was changed to 1.0 with threshold 0.3: from six sample points the nearest field was 0 to
  850 blocks away (spawn: 852).
- In a 3 × 3-chunk area inside a field, fill-counting found 568 ilmenite and 59 meteor-rock blocks below y 50.
  The same area in the plains had 198 ilmenite and none, so 2.9 times the ilmenite.

**Not verified:** surface meteor density, the storm changes, how a player sees the border between the
biomes.

### 2026-12-14 — Fabricator search · v0.2.11

Owner: "can you also add a search to the fabricators?"

- `FabricatorScreen` has a search box in a new row under the title, over the recipe grid, as wide as the grid
  and its scrollbar. It narrows the list to results whose name or item id holds every word typed. Matching
  ignores case and word order.
  - "No match" shows in place of "Add materials" when the search hides everything.
  - Right-click clears the box, as in the creative search.
  - While the box has focus, keys go to it, so E and the number keys don't close the screen or swap
    items. Escape still closes it.
  - Clicking anywhere else lets go of the box. The text is kept when the window is resized, not between
    openings.
  - It searches only what the materials can make now, as the list always has. JEI covers everything else.
- `FabricatorLayout`: both machines' panels are 14 px taller (198 → 212). Everything below the title moved
  down 14 (`SEARCH_Y` 17, `GAUGE_Y` 32, slots, grid, queue, progress, inventory). Both the fabricator and the
  precision assembler get the box.

**Verified** on `runServer` and `runClientAutoJoin` in `claude_search_test` (deleted afterwards; `level-name`
put back). Screenshots `fab_search_0`–`5` and `asm_search` in `run-client-autojoin/screenshots`. With the
fabricator stocked with iron, wire, wafers, glass, regolith and copper:
- The full list showed.
- "door" showed "No match".
- E pressed in the box left the screen open.
- Right-click emptied the box and the full list came back.
- "pick" left only the iron pickaxe, and clicking it queued one, taking 3 iron.
- The assembler's screen draws the box over its grid and its panels line up.

**Not verified:** JEI's "+" and click areas on the taller screens; GUI scales other than the one tested.

### 2026-12-14 — R2 Rocket fuel: propellant tanks, fuel loader, launch numbers · v0.2.11

Owner: "lets build r2 from ideas.md." R2 (`ideas.md`, Milestones) turns the electrolyzer and Sabatier chain
into methane and oxygen a rocket can carry, and a way to load it. The rocket itself is R4, so a creative-only
test stand stands in for its tanks.

- **Burn ratio and launch cost** (`Tuning`): CH4 + 2 O2, so `PROPELLANT_OXYGEN_PER_METHANE` is 2 (gases are
  counted by volume). `LAUNCH_METHANE` 600 and `LAUNCH_OXYGEN` 1,200 for a launch from the planet;
  `MOON_LAUNCH_SHARE` 0.25. A tier 1 or 2 rocket holds one planet launch plus one moon launch
  (`ROCKET_METHANE_CAPACITY` 750, `ROCKET_OXYGEN_CAPACITY` 1,500), as the tier design says.
  - One Sabatier reactor at its full 0.01 a tick makes 240 methane a day, so a launch is 2.5 days of one
    reactor. Its oxygen is one day of the electrolyzer that feeds that reactor its hydrogen.
- **Propellant tanks** are `GasTankBlock`s with a capacity, on the existing `GAS_TANK` block entity, so ducts,
  sharing, comparators, the wrench and Jade work as for the hydrogen and methane tanks.
  - `GasTankBlock` takes an optional `capacity` (codec field too); `GasTankBlockEntity` reads it everywhere
    it read `GAS_TANK_CAPACITY`.
  - **Methane Propellant Tank**: 800 methane.
  - **Oxygen Propellant Tank**: 1,600 oxygen, so one of each fills a rocket. A gas tank of `O2` joins air
    duct runs, and holds pure oxygen only: `insert` refuses any stack with CO2 in it. Labels say "Oxygen",
    not "Air" (`GasTankBlock.gasLabel`, new lang `gas.redplanet.o2`).
  - `GasPorts.intoRun`: oxygen sent down an air run goes to rooms, then air storage tanks, then (if it has no
    CO2) oxygen propellant tanks on the run. The gas-tank share was pulled out as `intoTanks`.
  - Mekanism: the oxygen propellant tank is registered for Mekanism's chemical capability, so a Mekanism
    base can fill it (owner's decision of 2026-12-13). Methane has no Mekanism chemical.
- **Fuel Loader** (`rocket/FuelLoaderBlock`, `FuelLoaderBlockEntity`): the nozzle faces the way the player
  looked when placing it. It fills whatever is in front with the new `PropellantHandler` capability, and
  draws from what touches its other five faces through `GasPorts.neighbour` (so Mekanism oxygen counts).
  - Every 5 ticks it moves up to 0.5 methane a tick (`FUEL_LOADER_METHANE_PER_TICK`) and exactly twice that
    oxygen, never more of either than the other and the rocket's room allow. A full load takes 75 s.
  - Oxygen can come from an electrolyzer, an oxygen propellant tank or an air storage tank. Out of air it takes
    enough of the mixture to get the oxygen and puts the CO2 back, as the Mekanism bridge already does.
  - It holds no gas: what leaves a tank enters the rocket in the same server tick, so two players using it
    can't duplicate anything. If a source comes up short, the surplus gas goes back.
  - A redstone signal holds it. The comparator reads the rocket's fill (the emptier tank; 15 only when both
    are full). Use shows a status line; Jade and WTHIT show status and both amounts.
  - No power: the design didn't ask for any, and the electrolyzer and reactor already cost power.
- **Propellant Test Stand** (creative tab only, no recipe): a `PropellantHandler` holding 750 / 1,500. Use
  reads it and the O2-per-CH4 ratio; sneak-use empties it. R4's rocket will expose the same interface as an
  entity capability, and the loader has a marked spot for it.
- **Carbon dioxide source:** no new block. The reactor's sky intake (0.01 a tick on the planet) was enough in
  the test.
- **Recipes** (fabricating): methane propellant tank = 2 methane tanks, 4 titanium, a duct; oxygen propellant
  tank = a storage tank, 4 titanium, a duct; fuel loader = machine block, 4 titanium, 2 ducts, circuit board.
- Wrench pickup and pickaxe tags, loot (tanks keep their gas and face settings), item tooltips, manual pages
  "Rocket Fuel" and "Fuel Loader" after the methane generator. Art: `tools/gen_rocket_fuel.py` (eight
  textures from `gen_textures.py`'s shell, cap, side and window pieces).

**Verified** on `runServer` in `claude_r2_test` (deleted afterwards; `level-name` put back), in
`redplanet:the_red_planet` at y 200 with the sky open. Rig: an electrolyzer on 3 RTGs, its back on a duct run
with a hydrogen tank, a Sabatier reactor on 1 RTG at the run's other end; an oxygen propellant tank on the
electrolyzer's top, a methane propellant tank on the reactor's top, the loader between them facing a test
stand.
- 12 buckets of water made 120 oxygen and 240 hydrogen. The stand ended at 36.6 methane and 73.2 oxygen,
  exactly 2:1, with 46.8 oxygen left in the tank. Hydrogen added up too (tank, reactor and 4 per methane).
- An air storage tank on the loader's top holding 300 air (30 CO2), with the oxygen tank empty: the stand
  took all 270 oxygen and 135 methane; the storage tank kept its 30 CO2. Status "No oxygen".
- A redstone block beside the loader: status "Held", nothing moved in 100 ticks. Without it: the stand
  filled to 750 / 1,500 and stopped, status "Fuelled", signal 15. The tanks lost exactly what it gained.
- After a server restart every amount was the same; topping the stand from 700 / 1,400 took exactly 50 and
  100 from the tanks.
- A duct run with no hydrogen tank on it carries no hydrogen to a Sabatier reactor (already how ducts work:
  they fill tanks, not machines). Noted because it cost a test run.

**Not verified:** the textures in a client, Jade lines, item tooltips, the manual pages, the Mekanism
path (Mekanism isn't in the dev run), an oxygen propellant tank refusing air with CO2 through a duct, the
fabricator recipes, and two players at one loader (the multiplayer checks in `ideas.md`).

### 2026-12-14 — Planet and moons named: Vermillion, Vanguard, Sentinel · v0.2.12

Owner: the planet is **Vermillion** (their spelling, two l's), the big fast moon **Vanguard** (was Phobos)
and the small slow one **Sentinel** (was Deimos).

- Players see "Vermillion" as the dimension name, in the `/redplanet` "no planet here" failures, and in the
  mod description. README too.
- Moon textures renamed to `vanguard.png` / `sentinel.png`, along with `Moons.java` and `tools/gen_moons.py`.
  No in-game text names the moons yet.
- Unchanged on purpose: the mod's display name "Red Planet" (tab, config, advancement tab) and the IDs
  `redplanet` / `the_red_planet`, so existing worlds still load. "Ares Frontier" is the mod-name candidate,
  not applied.
- `compileJava processResources` passes. Not checked in a client.

### 2026-12-14 — Mod renamed: Project Ares · v0.2.12

Owner: the mod is **Project Ares** (was Red Planet). This replaces the "Ares Frontier" candidate and the
"unchanged on purpose" note about the display name in the entry above.

- Renamed: `mod_name`, the creative tab, config screen, key category, advancement tab, connected-textures
  pack, mod description, README, survival manual title, modpack name and zip (`ProjectAres-<version>.zip`),
  and the version commit message build.gradle writes ("Project Ares x.y.z").
- Unchanged: mod id `redplanet`, the jar name, Java packages and class names. Older entries and `ideas.md`
  still say Red Planet.
- A CurseForge modpack is already called "Project: Ares"; the owner was told.
- `compileJava processResources manualToMarkdown -PnoBump` passes. Not checked in a client.

### 2026-12-14 — Repository converted to SHA-256 · v0.2.12

The GitHub remote (`Posiden104/project-ares`) is a SHA-256 repository. Converted with `git fast-export` into
a new `--object-format=sha256` repo: 78 commits and 10 tags, and the export streams of old and new were
identical. Every commit id changed, so older short ids written down anywhere refer to the SHA-1 repo, kept
at `E:\Git\mc_mod-sha1-backup.git`.

### 2026-12-14 — Player wiki on GitHub Pages · v0.2.12

Owner: "can you make a github pages wiki so its easy to figure out how to use the mod?"

- `wiki/` holds 16 Markdown pages, organised by topic: installing, the first hour, air (rooms, CO₂, ducts and
  tanks, airlocks), suit, power, materials, gas and water, farming, advanced machines, rovers, building,
  hazards, other mods and commands. `mkdocs.yml` at the root builds them with MkDocs Material. It's not in
  `docs/`, which holds only the generated survival manual.
- The text is written by hand from the Survival Manual, README and MODLOG, so it does **not** update
  itself. When a feature changes, its wiki page needs editing too.
- `.github/workflows/wiki.yml` builds with `mkdocs build --strict` and deploys to Pages on any push to
  `main` that touches the wiki. It clones with plain `git clone` instead of `actions/checkout`, because the
  repo is SHA-256. MkDocs is pinned below 2.0, which Material doesn't support.
- Site: https://posiden104.github.io/project-ares/ once the repo's Pages source is set to "GitHub Actions".
- A strict local build passes. The workflow hasn't run yet, since nothing is pushed.

### 2026-12-14 — CI build: clone without actions/checkout · v0.2.12

The Build workflow had failed on every push since the repository went SHA-256: `actions/checkout` can't
fetch a SHA-256 repository. `.github/workflows/build.yml` now clones with plain `git clone` (as `wiki.yml`
already does) and checks out the pushed or pull-request commit. It builds with `-PnoBump`, so CI never bumps
the version or commits and tags. Not run yet; it runs on the next push.

### 2026-12-14 — R3: Astrogation Mainframe, course plots, tier 1 rocket parts, launch pad · v0.2.12

Owner: "nice, keep going!" after R2, so R3 (`ideas.md`, Milestones): the Astrogation Mainframe first, then
the tier 1 parts and the launch pad. The rocket entity is R4, so the assembled rocket only checks the pad.

- **Mainframe blocks** (`mainframe/`): Mainframe Casing, Mainframe Glass (translucent), Mainframe Terminal
  (faces the player who placed it; `FORMED` and `WORKING` states pick its screen texture) and Mainframe Power
  Port (`FORMED` lights it).
- **The frame** (`MainframeStructure`): a 6×6×6 hollow cube. Edges and corners must be casing; the 96 face
  positions take casing, glass, ports or the terminal; exactly one terminal; the inside isn't checked. The
  terminal's face is known from its facing, so all 16 places it could sit on that face are tried and the
  closest to complete is reported: how many blocks are wrong and the nearest one's position.
  - A wrench on the terminal (it is `Wrenchable`) checks it. Complete: "Astrogation Mainframe online · N
    power ports", the "Mainframe Online" milestone, and each port is linked to the terminal. A working frame
    re-checks itself every 40 ticks (`MAINFRAME_RECHECK_TICKS`) and goes offline if a block is gone.
  - `/redplanet mainframe check <pos>` (op) runs the same check, for admins and for testing without a player.
- **Power in:** a port is an `IEnergyStorage` that hands everything to its terminal, so each port is an
  endpoint of whatever cable network touches it, with no limit of its own.
  - Not built: the wrench separating ordinary cables. Cable state is drawn from its neighbours with three
    link values per face; a "cut" value per face would take each cable block from 5,832 to 32,768 states.
    Sealed cables already disconnect per face, so side-by-side copper runs into ports work today. Left in
    `ideas.md`.
- **Terminal** (`MainframeTerminalBlockEntity`): progress is kept per route (all six), never lost on
  switching, and rides on the item when the terminal is broken (`redplanet:course_progress`, copied by the
  loot table). It takes all power offered, up to the limit and what the route still needs.
  - Limit steps (`LIMIT_STEPS`): paused, 100, 250, 500, 1,000, 2,000, 4,000, 8,000, 16,000, 32,000, 64,000
    FE/t, or none (the default). A redstone signal on the terminal pauses it.
  - When the route has all its power and a Blank Data Chip is in the chip slot, it prints a Course Plot of
    that route into the plot slot and starts the route again from zero. With no chip, or the plot slot full,
    it waits at 100% and takes nothing.
  - Status: not assembled, plotting, no power, paused (redstone), paused (limit 0), needs a chip, take the
    plot. Shown on the screen, in the look-at line (Jade, WTHIT), and as display panel readings (status,
    progress, time left). A comparator reads progress.
- **Screen** (`MainframeMenu`, `client/MainframeScreen`): route between ‹ › arrows, progress bar, power in
  (averaged, `MAINFRAME_INPUT_SMOOTHING`), time left, status, the limit slider, chip and plot slots,
  inventory. Route and limit go to the server as vanilla menu-button clicks (0–5 routes, 100+ limit steps).
  Big numbers are synced as two shorts each.
- **Routes** (`Route`): Vermillion, Vanguard, Sentinel and the Overworld, six routes. Costs are the owner's
  (10, 25, 15 and 3 × 100 million FE) and live in a new server config, `RedPlanetServerConfig`. NeoForge 21.1
  writes it to `config/redplanet-server.toml`, not per world under `serverconfig/` as `ideas.md` assumed.
- **Items:** Blank Data Chip (circuit board + silicon wafer); Course Plot (holds a `redplanet:route`, named
  "Course Plot: Vermillion – Vanguard", foil, never used up); Nose Cone, Fuel Tank Section, Rocket Engine,
  Rocket Fins, Flight Computer; Tier 1 Rocket. Every part and the rocket say a course plot is needed.
- **Launch Pad** block: hardness 5, blast resistance 1,200. `LaunchPads` finds a finished 3×3 around any pad
  block. The rocket, used on a pad: "The pad is ready…" on a finished one (it stays in the hand until R4),
  "isn't finished: N of 9 pad blocks" otherwise, "stands only on a launch pad" off one.
- **Prefabs:** `launch_pad` (3×3 pad, a hull plating apron, a fuel loader on the apron facing the pad, front
  on the loader side) and `astrogation_mainframe` (152 blocks: terminal at eye level on the front, a row of
  glass round three sides, four power ports low on the back). Both are in `Prefabs.SHIPPED` with kit recipes.
- **Recipes** (fabricating): casing ×8 = 4 hull plating, titanium, copper wire; glass ×4 = 4 glass,
  titanium; terminal = machine block, 2 microprocessors, display panel, 2 circuit boards; port = casing,
  2 copper cable, circuit board; nose cone = 6 alloy plating, 2 titanium; fuel tank section = 8 alloy
  plating, 4 titanium, 2 ducts; engine = 12 titanium, 4 alloy ingots, 2 motors, microprocessor; fins =
  4 alloy plating, 2 titanium; flight computer = 2 microprocessors, 2 circuit boards, display panel, battery
  cell; rocket = nose cone, 2 fuel tank sections, engine, fins, flight computer; launch pad ×4 = 4 hull
  plating, titanium; kits = hull plating and circuit boards.
- **Advancements:** Mainframe Online (off Machine Block) → Plotted (have a course plot) → Clear the Pad and
  Main Engine → Ready for Liftoff (have a rocket). The rocket branch hangs off Plotted, as designed.
- **Manual:** four mainframe pages before Rocket Fuel, then Rocket and Launch Pad pages after the fuel
  loader. Art: `tools/gen_mainframe.py` (9 block and 8 item textures).
- **Wiki:** new Rockets page; Gas, water and fuel, Building tools and Commands updated. A strict MkDocs
  build passes.

**Verified** on `runServer` in `claude_r3_test`, with the route cost lowered to 30,000 FE in the config:
- The check found a missing corner, glass on an edge, and a second terminal, each with the right count and
  position, ignored a block inside, and passed the finished frame.
- Three ports: two RTGs touching ports and one through a 3-block cable run gave exactly 36 FE/t (3 × 12); a
  fourth RTG touching only casing gave nothing.
- Limit 0 and, separately, a redstone block held progress still for 100 ticks.
- At 30,000 it used one of two chips, printed a plot with `redplanet:route` `vermillion_vanguard`, and
  restarted that route from 0. Done again with the plot slot full, it stopped at 30,000 and kept the chip.
- Taking a corner away turned the terminal and ports dark within 40 ticks; the check then named that corner.
- Switching routes kept Vanguard at 30,000 while Sentinel climbed. Breaking the terminal dropped it with both
  routes' progress on the item, plus the plot and the spare chip.
- After a restart: formed, the port list, the ports' links and lit state, the limit and the progress were
  all kept, and plotting resumed.
- Both blueprints saved with every block unlit.

**Verified** in `runClientAutoJoin` (854×480) against `runServer` in `claude_r3_client` (both test worlds
deleted afterwards; `level-name` put back):
- Wrench on the terminal: "online · 4 power ports" and the "Mainframe Online" toast. The screen, glass and
  port textures render; Jade shows "Plotting" and "Vermillion – Vanguard: 0.0%".
- The screen: 48 FE/t from four RTGs and "Time left: 2h 52m" for 10 million FE. The › arrow switched the
  server to Vermillion – Sentinel and a click on the slider set 500 FE/t.
- Placing a terminal item holding 5,000,000 FE of progress gave the placed terminal that progress.
- The rocket on a finished pad gave the "ready" line and the Ready for Liftoff toast; with one pad block
  swapped out, "8 of 9 pad blocks".

**Not verified:** the prefab kits building either blueprint, the "stands only on a launch pad" line,
display panel readings, WTHIT, shift-clicking chips, the fabricator recipes in survival, and power from
solar or batteries through a port (only RTGs). The terminal item's tooltip shows progress against the
default costs, since the client doesn't have the server config.

### 2026-12-14 — R4: the rocket entity, a server-checked launch, countdown and climb · v0.2.13

Owner: "keep going with r4". R4 (`ideas.md`, Milestones) puts the rocket on the pad and flies it. Travel to
another world is R5, so for now a flight climbs to orbit, says the way on isn't open yet, and comes back down
to its pad.

- **Rocket entity** (`rocket/RocketEntity`): a plain `Entity`, 1.4 × 5 blocks, one seat. `SynchedEntityData`
  carries the state (idle, countdown, climbing, landing), the countdown, both tanks and the plot's route.
  Tier and pad go once in the spawn packet (`IEntityWithComplexSpawn`), as the design asked.
  - It has no controlling passenger, so the server always moves it and the pilot's client never takes over.
    The client smooths the server's per-tick updates as boats do.
  - It can't be hurt, pushed or set alight. `/kill` still removes it.
- **Placing:** the Tier 1 Rocket item, used on a finished pad, stands a rocket in the middle with its window
  toward the player. One rocket per pad. Sneak-using a wrench on an empty, idle rocket picks it up; the item
  keeps its fuel (`redplanet:rocket_propellant`) and the plot comes out.
- **Fuel:** the rocket is a `PropellantHandler` entity capability (`PropellantHandler.ENTITY`). The fuel loader
  now fills any entity with that capability within half a block of the cell in front of its nozzle, so the
  launch pad prefab's loader reaches a rocket standing on the pad. It takes fuel only while idle.
- **Course plot:** use a plot on the rocket to load it (one at a time, the old one comes back); sneak-use
  with an empty hand takes it out. The pad's own course slot from the design isn't built: the rocket's slot
  does the job.
- **Launch request** (`network/RocketLaunchPayload`, protocol 14, `playToServer`): carries nothing. The server
  finds the rocket from what the sender is riding and checks, in order:
  - the sender is its seated pilot;
  - it stands on a finished pad;
  - the sky above all nine pad blocks is open (motion-blocking heightmap);
  - a plot is loaded, its route touches this world, and the rocket's tier reaches the far end
    (`Route.tier()`: Vanguard 1, Sentinel 2, the Overworld 3);
  - the tanks hold one launch (600 methane, 1,200 oxygen from Vermillion).
  Each refusal names its reason. Pressing the key during the countdown stops it.
- **Launch key:** R by default (`key.redplanet.launch`). Sent only while riding a rocket; DevControl's
  `launch` sends it regardless, to test refusals.
- **Countdown:** 10 seconds (`ROCKET_COUNTDOWN_TICKS`), a beep each second, the last three higher. Leaving
  the seat stops it. The checks run again at ignition, so a pad broken during the countdown stops it too.
  Without a whole suit the pilot is warned, as the design asked, but not stopped: the rocket has no cabin air.
- **Climb:** fuel is taken at ignition. Speed grows by 0.012 a tick to 1.6 blocks a tick, straight up and
  through anything (the sky was checked), to 64 blocks over the build height. Then the orbit message, and a
  parachute descent onto the pad (0.9 down to 0.12 blocks a tick). Landing costs no fuel on Vermillion, as
  the tier design says.
  - Sneaking doesn't dismount in flight (`RocketEvents`, cancelling `EntityMountEvent`). Only a sneaking
    rider is held, so death, `/tp` and removing the rocket still take them out.
  - Vanilla passes a vehicle's fall damage to its riders; the rocket opts out (`causeFallDamage`).
- **Saving mid-flight:** a rocket loaded in any state but idle is put back on its pad, idle, and its rider
  is put down beside it with a message. This covers a restart, the chunk unloading, and the pilot logging
  out (vanilla saves the vehicle with the player and brings it back at login).
- **Liftoff:** the milestone and a challenge advancement under Ready for Liftoff, for every rider at
  ignition.
- **Client:** model and renderer (`RocketModel`, `RocketRenderer`, texture from `tools/gen_rocket.py`), with a
  full-bright plume while climbing and a shudder in the last two seconds. The countdown floats over the
  rocket for anyone near. The pilot in first person sees no hull, which would otherwise show the insides of
  the fins and nose, only the plume. The pilot's panel (`RocketHud`) shows the tanks with a mark at one
  launch, the course, the next key, and the countdown large. Flame, smoke and venting particles; a looping
  engine sound follows the rocket up (`RocketSounds`). Three new sounds from `tools/gen_sounds.py`.
- **Manual:** two "Launching" pages after the launch pad. **Wiki:** a Launching section on the Rockets page.

**Verified** on `runServer` in `claude_r4_test`, with `runClientAutoJoin` for the player parts (the test
world deleted afterwards; `level-name` put back):
- The pad prefab's layout, with full propellant tanks: the loader filled a rocket on the pad to exactly 750
  and 1,500, and the tanks lost exactly that.
- A rocket summoned at y 330 in the climbing state loaded on its pad, idle.
- Refusals, each with its message: not seated, no plot, a Vermillion – Sentinel plot (tier 2), a block over
  the pad at y 315, and too little fuel.
- Countdown with the panel and "T-7"; pressing the key again stopped it; leaving the seat stopped it.
- A full flight: ignition, the Liftoff challenge, climb, the orbit message at y 384, the descent, touchdown on
  the pad with 150 / 300 left. Sneaking in flight showed "You can't leave the rocket in flight" and kept the
  pilot seated.
- The server stopped while the rocket climbed past y 318: after restart and relog the rocket was on its pad,
  idle, with the burn spent, and the pilot was beside it at full health with the "cut short" message.
- The suit warning appeared without a suit and not with one.
- Wrench pick-up gave the rocket item with 150 / 300 and the plot; placing that item on the pad gave a
  rocket with 150 methane; using it on the floor said it needs a pad; a plot used on the rocket loaded.
- First found and fixed: the pilot died of fall damage on touchdown (vanilla hands a vehicle's fall to its
  riders), and the first-person view from inside the hull was blocked by the fins and nose.

**Not verified:** a second player watching (the countdown over the rocket, particles, the engine sound
for a listener), a player arriving mid-countdown, the multiplayer launch checks in `ideas.md`, the plume
seen from below, and the landing message when the pad is gone.

### 2026-12-15 — R5: rocket travel, the moon Vanguard, nickel and uranium, the uranium RTG, tier 2 parts · v0.2.14

Owner: "keep going with r5". R5 (`ideas.md`, Milestones) is the first trip to another world. The plan calls
the moon Phobos. The game has called it Vanguard since the rename (Vermillion's two moons are Vanguard and
Sentinel), so code, lang and quests say Vanguard. The advancement is "Moonfall", not "Fear".

- **Travel** (`rocket/RocketEntity`, new `rocket/RocketLandings`):
  - At orbit, a rocket whose plot leads somewhere it can go moves to the other world of the route
    (`Route.World.level()`). It uses vanilla's `changeDimension(DimensionTransition)`, which in 1.21.1 carries
    the riders across and remounts them. While `travelling` is set, the rule that keeps the pilot seated in
    flight lets that move's dismount through; the flag is saved, so a save taken mid-move loads cleanly.
  - It arrives high (at least 16 above the build limit's top ground, and 40 above the ground) and comes down
    in the landing state. Sentinel and the Overworld have no `level()` yet, so a plot there is refused with
    "unreachable".
  - Where it lands (`RocketLandings.pick`): the pad it last launched from in that world, if still finished
    and free; else, on a moon, the last landing site there (`redplanet_rocket_landings` saved data), else
    near 0, 0; on Vermillion, 24 blocks east of the crash site. From that point a square spiral (step 4, out
    to 64) looks for a flat, solid, free spot: the 3 by 3 level, the 5 by 5 within one block.
  - Each rocket remembers its last pad per world (`LastPads`), so a rocket flown home lands on the pad it left.
  - On a moon a rocket stands and launches on any solid ground, with no pad (`no_ground` if it is in the air).
    Its launch costs `MOON_LAUNCH_SHARE` of the fuel, so one tank does a round trip: 750 → 150 → 0.
  - Landing on a moon is a retro-burn: flame below the rocket instead of the parachute, and the panel says
    "Landing burn".
  - Messages name the world: "Orbit reached. Course set for Vanguard.", "Arriving at Vanguard. Coming
    down.", "Touchdown on Vanguard.". A flight with nowhere to go still returns to its pad (`orbit_return`).
- **The moon** (`redplanet:vanguard`, data like the Red Planet):
  - Terrain from a new density function, `worldgen/VanguardTerrain`: a gently rolling plain with two sizes of
    craters (rims and bowls), long parallel grooves, and one great crater 150 blocks across at 700, -520. Two
    blocks of Vanguard regolith over Vanguard rock. Fixed biome `vanguard_plains`, no caves.
  - No air (`isAirless` now covers the moon), so water boils, plants need domes, and the rooms work as at
    home. Gravity 0.2 of the Overworld's (`VANGUARD_GRAVITY_FACTOR`; `RedPlanetDimensions.gravityFactor`), and
    fall damage scaled the same. No storms, meteors or dust there (still Vermillion only).
  - A player who dies on the moon respawns at their bunk there, if they set one (`StartingWorld.onRespawn`
    no longer pulls them back to Vermillion).
  - Sky (`client/VanguardSky`, `VanguardSkyEffects`): black, with the Red Planet's star field brighter,
    Sentinel, and Vermillion as a large disc 25° from the zenith, lit by phase. Vanilla's moon is hidden.
  - **Eclipses** (`environment/Eclipse`): once a day, a little before noon, the sun passes behind Vermillion. It
    fades over a few minutes and is fully hidden for close to a minute. Solar panels on the moon lose the
    covered share of their output, and the land goes dark.
- **Ores and blocks** (textures from `tools/gen_vanguard.py`): pentlandite (raw nickel, iron tool),
  uraninite (raw uranium, iron tool, faint glow), Vanguard hematite (raw iron, stone tool), hydrated clay
  (250 mB of water in the ice melter), and dry ice on the floors of deep craters (`worldgen/DryIceFeature`).
- **Dry ice** (`block/DryIceBlock`): placed in a sealed room, it sublimates over four stages and adds pure CO2
  to the room each time (`DRY_ICE_CO2_PER_STEP`), which the Sabatier reactor takes as it does any room's CO2.
- **Uranium RTG:** 200 FE a tick (`URANIUM_RTG_OUTPUT_PER_TICK`) against the salvaged RTG's 12, and
  `RTG_PUSH_PER_TICK` raised from 100 to 400 so it doesn't fill up. Made from a machine block, an RTG casing,
  copper wire, silicon wafers and a uranium pellet, or from a salvaged RTG, a pellet and a casing. The wrench
  picks it up with its charge.
- **Items:** raw nickel and nickel ingot (smelted), raw uranium and the uranium pellet, nitinol ingot
  (titanium + nickel, tier 2 fabricator), RTG casing, and the tier 2 parts: nitinol nose cone, fuel tank, engine
  and fins, and the advanced flight computer.
- **Tier 2 rocket:** the R4 rocket item now carries a tier. The Tier 2 Rocket is assembled from the nitinol
  parts only, so its tier is its weakest part's by construction. It is drawn in a steel-and-blue livery
  (`rocket_tier_2.png`, from `tools/gen_rocket.py`), and it keeps its tier when the wrench picks it up.
- **Advancements:** Moonfall (land on Vanguard), Moon Metal (nickel), Shape Memory (nitinol), Further Out
  (a tier 2 rocket), Hot Rock (uranium) and Power for Decades (place a uranium RTG). Liftoff is now their
  parent.
- **Quests** (`tools/gen_quests.py`): the "Liftoff" chapter (7 quests: mainframe, plot, propellant, pad, engine,
  rocket, launch), written at last, and a "Vanguard" chapter (8 quests).
- **Manual:** pages on Vanguard, its ores, water and CO2, and the uranium RTG. **Wiki:** a Vanguard page.

**Verified** on `runServer` in `claude_r5_test`, with `runClientAutoJoin` for the flight (test world deleted
afterwards; `level-name` put back):
- A tier 1 rocket with a Vermillion–Vanguard plot launched from a pad. Orbit, the move to Vanguard with the
  pilot still seated, the descent, touchdown near 0, 0 and the Moonfall challenge. Fuel 750 → 150.
- On the moon, a launch with no pad, the move back with the pilot, and touchdown on the very pad it left on
  Vermillion. Fuel 150 → 0.
- The server stopped while the rocket was coming down on Vanguard: after restart the rocket was landed
  there and the pilot beside it, unharmed, with the "cut short" message.
- Gravity attribute 0.016 and fall damage multiplier 0.2 on the moon.
- Terrain from above: craters with rims, grooves, flat ground between. Pentlandite, uraninite, hematite and
  hydrated clay all generate (about 60–90, 7–11, 95–126 and 12–27 blocks a chunk).
- Dry ice in a sealed 3 by 3 by 3 box turned it into a room full of CO2.
- The uranium RTG stored 4,000 FE in the time the salvaged one stored 2,052 (its buffer fills at once).
- The eclipse: at day time 3,757 the sun was hidden behind Vermillion and the land dark.
- First found and fixed: Vermillion's disc had a green cast from its shading; dry ice did nothing in a sealed
  room nobody had filled yet (it looked only for tracked rooms); the regolith texture was too contrasty.

**Not verified:** two players (one travelling while the other stays; a player joining mid-flight), the
uranium RTG's 200 FE a tick under load, solar output during an eclipse in numbers, dry ice found by
worldgen in a crater (none in the four chunks counted), the recipes in survival, and the tier 2 rocket
flying (it reaches nothing a tier 1 can't until R6).

### 2026-12-16 — R6: the moon Sentinel, tungsten, triad alloy, the tier 3 ship and its heavy pad · v0.2.15

Built from `ideas.md` "R6: Deimos". The game calls that moon Sentinel; the advancement is "On Watch", not "Dread".

- **Travel:** `Route.World.SENTINEL` has a level now, so a tier 2 rocket flies there and back. The Overworld's
  `level()` is null until R7, so a plot there is refused as unreachable even for a tier 3 ship.
- **The moon** (`redplanet:sentinel`, data like Vanguard's):
  - Terrain from `worldgen/SentinelTerrain`, which uses Vanguard's crater maths: long low swells, wide craters
    filled until only a dip is left, and a few young deep ones. Biome `sentinel_plains`.
  - `sentinel_dust`, 3 to 13 blocks of it over `sentinel_rock`. Walking on it keeps 70% of the speed
    (`SENTINEL_DUST_SPEED`), it is in the leaky-block tag, and a rover treats it as loose ground.
  - Gravity 0.1 of the Overworld's (`SENTINEL_GRAVITY_FACTOR`). No air, storms or meteors.
  - Sky (`client/SentinelSky`): Vermillion a third of its size from Vanguard, 35° off the sun's path, so there are
    no eclipses and solar works every day. Vanguard swings past it, in front and then behind.
- **Ores:** wolframite below y 0 (about 29 blocks a chunk; raw tungsten; iron tool), permafrost pockets under the
  dust (about 46 a chunk), and dry ice in the young craters. No nickel, uranium, titanium or iron.
- **Dry ice rule:** Sentinel has its own (3 blocks deep at 11 away, against Vanguard's 5 at 9), because its young
  craters are wider for their depth. With Vanguard's rule none generated at all.
- **Items:** tungsten ingot (fabricator only: no furnace recipe), triad alloy (titanium + nickel + tungsten on the
  precision assembler, makes 2), triad nose cone, fuel tank and fins, heat shield, nuclear methane engine,
  interplanetary flight computer. Textures from `tools/gen_sentinel.py`.
- **Tier 3 ship** (`tier_3_rocket`): the same `RocketEntity` at `SHIP_TIER`, with its own size (2.4 by 8), model
  layer (`RocketModel.createShipLayer`) and texture. Needs three tank sections.
  - It burns methane alone: 2,000 a launch from Vermillion, 500 from a moon, tank 2,500, so one tank does a
    round trip to a moon. The panel says "Nuclear engine" where the oxygen bar would be, and the flame is blue.
  - The tier is read before the fuel when loading a save: it decides how much the tanks hold.
- **Heavy launch pad:** 5 by 5 of the same pad blocks (`LaunchPads.HEAVY_SIZE`). The ship is placed only on a
  finished one, in any world; a landed ship launches from a moon's bare ground as the others do. The smaller
  rockets stand in the middle of a heavy pad. Prefab kit `heavy_launch_pad`, with a fuel loader at its edge.
- **Fuel loader:** a target with no oxygen tank gets methane alone. Over a pad, the nozzle reaches one block
  further, since the ship stands further in.
- **Advancements:** On Watch, Heavy Stone, Three Worlds One Metal, Hot Core, The Ship. **Quests:** a "Sentinel"
  chapter (8). **Manual:** four pages. **Wiki:** a Sentinel page.

**Fixed on the way, both shipped in R5:**
- **A launch from a moon's bare ground was refused about half the time** ("isn't standing on solid ground"). An
  idle rocket skipped gravity while on the ground, and a move that doesn't push down clears `onGround`, so the
  flag flipped every tick. It now always applies gravity.
- **Vanguard's chunks took about 0.6 seconds each to generate.** `cache_2d` remembers one column, and the game
  fills a chunk layer by layer, so the height was worked out for every block. `worldgen/ColumnCache` keeps it per
  column: the same 64-chunk command went from 41 s to 1.0–1.4 s on Vanguard, and 14–20 s to about 1 s on
  Sentinel. The height function itself is unchanged.
- Also: a rocket entity was named "Tier 1 Rocket" whatever its tier.

**Verified** on `runServer` in `claude_r6_test`, with `runClientAutoJoin` (test world deleted afterwards;
`level-name` put back):
- A tier 2 rocket from Vermillion to Sentinel (fuel 750 → 150), and one from Sentinel's bare ground back to its pad
  on Vermillion (150 → 0). On Watch was awarded.
- The ship: refused on a 3 by 3 pad (9 of 25), on a heavy pad missing one block (24 of 25) and on Sentinel's bare
  ground; placed on a finished heavy pad. Launch refused with a block missing, with too little methane, and for
  the Overworld. Flown to Sentinel (2,500 → 500), kept through a server restart, and flown home to its own pad.
- The loader at the heavy pad's edge filled it with methane alone.
- A tier 1 rocket stands in the middle of a heavy pad, and its launch to Sentinel is refused for its tier.
- Over 1,850 chunks of Sentinel: ore, permafrost and dry ice counts as above, dust 3 to 13 deep.
- Walking for 3 seconds: 9.8 blocks on dust, 13.4 on hull plating. Gravity attribute 0.008.
- The heavy pad kit shows its outline and asks for 25 pad blocks and a loader.

**Not verified:** two players; the Vanguard – Sentinel route; the kit filled and built in game (its blueprint was
placed with `/place template`); mining and the recipes played through in survival; the drill rig on wolframite; a
room leaking through dust; the quest chapter on screen.

### 2026-12-16 — R7: the flight home to the Overworld and back · v0.2.16

Built from `ideas.md` "R7: Home and back".

- **Travel:** `Route.World.OVERWORLD` has a level now, so the tier 3 ship flies there from any world. The tier check
  that was already there keeps tiers 1 and 2 out. A launch from the Overworld needs a heavy pad and 2,000 methane.
- **Landing spot** (`RocketLandings.openLand`), in order: the pad the ship last left there, near the pilot's bed if
  their spawn point is in the Overworld, the last landing site, world spawn.
  - Only on natural ground (dirt, sand, stone and so on), so never a roof or a treetop.
  - At sea or in a forest it looks outward up to 1,280 blocks, asking the terrain generator for heights, which makes
    no chunks, and generates at most ten places to search. With no land at all the ship floats instead of sinking.
- **Re-entry:** the ship arrives 96 blocks above the build limit. Its heat shield glows, with flames, a smoke trail
  and a deep roar, in full above y 260 and gone by y 180. `RocketEntity.reentry` works it out on each side from the
  height, so nothing is sent. The glow uses the beacon's render type: an entity one darkens faces that point down.
- **Anyone on the landing spot** is blown out from under a rocket as it comes down, in every world, and put beside it
  if they are still there at touchdown. A player would have ended up inside its hull.
- **Respawn rule, decided:** dying in the Overworld sends you to Vermillion unless you have slept in a bed there.
  `StartingWorld.onRespawn` tells the two apart by the respawn point, which vanilla drops when the bed is gone. On
  landing, a player with no spawn point there is told to sleep.
- **Sabatier reactor:** its sky intake works in the Overworld too, at the same rate (owner's decision, 2026-12-13).
- **Advancements:** Home, Round Trip (a landing on Vermillion after having been home, by way of a moon or not).
  **Quests:** a "Home" chapter (5). **Manual:** two pages. **Wiki:** a Going home page.
- Also: routes read "Vermillion – Overworld", since "the Overworld" ran off the rocket's panel. The mainframe quest
  said the frame was 7x7x4; it is a 6x6x6 cube.

**Verified** on `runServer` in `claude_r7_test`, with `runClientAutoJoin` (test world deleted afterwards;
`level-name` put back):
- The ship from Vermillion to the Overworld (2,500 → 500) and back from a heavy pad there; Home and Round Trip awarded.
- Vanguard to the Overworld on exactly 500 methane.
- Launch refused from bare Overworld ground and with 1,999 methane.
- Landing on the pad it left in the Overworld, with a villager and an armour stand on it: both pushed clear, unhurt.
- With no pad known, beside the bed, on the ground rather than on the platform the bed stood on.
- Spawn point set in deep ocean, twice: landed on grass 270 and 180 blocks away. Finding land stalled the server for
  2.8 s on the second, the worst case measured.
- A ship set down on water floats.
- Deaths in the Overworld: no bed → Vermillion; a bed → beside it; the bed broken → Vermillion.
- Three Sabatier reactors with 8 hydrogen: open to the Overworld's sky made 2 methane; roofed over there, and on
  Sentinel, made none.
- Re-entry seen from the pilot's seat and from outside.

**Not verified:** two players, so a second player watching the ship come down; a real player under it (a villager
stood in); Sentinel – Overworld; a whole refuel in survival; the quest chapter on screen.

### 2026-12-17 — Rocket leftovers: course plots in the pad, landing beacons, the flight plan · v0.2.17

Built from the "left open" lists in `ideas.md`.

- **A launch pad block holds a course plot** (`LaunchPadBlock`): use a plot on any pad block, take it back with an empty
  hand. Every rocket standing on that pad can fly it, and several plots make several destinations. Only a block with a
  plot in it has a block entity. The old pads need no change. Pistons can no longer push pad blocks.
- **A pad's plot stays behind.** The rocket's own plot is used first. If no plot that starts at the far end is aboard or
  on the pilot, the countdown warns them; it doesn't refuse, since a pad there may hold one.
- **Landing beacon** (new block, `LandingBeaconBlock`): rockets come down on a finished, free, open pad within 3 blocks
  of it, else on flat ground beside it, at about the beacon's own height first, so not on a roof. It needs no power and
  a redstone signal switches it off. Named in an anvil or with a name tag.
  - Beacons are kept in saved data for each world (`LandingBeacons`), so a pilot can pick one whose chunk isn't loaded.
    The block itself is checked before a rocket lands by it.
- **Flight plan** (V, `FlightPlanScreen`): the pilot picks a course and where to land: the usual spot or a beacon. The
  server makes the list and checks the choice. The choice is kept for each world and shown on the rocket's panel.
- **Landing order** (`RocketLandings.pick`): the picked beacon, the last pad, the nearest beacon, then as before.
- If the plot is taken out of the pad during the countdown, the launch stops, even if another plot is left in the pad.
- Payload protocol 15. **Advancement:** Right This Way. **Quest:** one, optional, in "Vanguard". **Manual:** two pages.

**Verified** on `runServer` in `claude_r8_test` (test world deleted afterwards; `level-name` put back). There was no
screen to run the client on, so rockets were started in mid-climb without a pilot, and a stand-in player written for the
test (not in the code) did the rest:
- Landings on Vanguard: on the pad beside the picked beacon; on ground beside it with that pad taken; the ship on a
  heavy pad and, with only a small pad there, on ground; a tier 1 rocket on the heavy pad; on ground when the pad had a
  roof; on its last pad with no beacon picked; by the nearest beacon with neither. A beacon switched off or broken was
  passed over.
- Plots into, out of and swapped in pad blocks; a rocket item used on a block with a plot stands the rocket up; a broken
  block drops its plot.
- Beacons named with a tag and from a named item, and the name on the dropped item.
- The flight plan's list and choices. A made-up beacon, a course with no plot and a player who isn't the pilot were
  refused, and a tier 2 rocket was refused the Overworld.
- The warning about the way back; the plot pulled during the countdown stopped the launch.

Then in the client, with a player in the seat: the beacon block and the lit chip on the three pad blocks holding plots;
naming the beacon with a tag (its message under the crosshair); the rocket's panel with the R and V rows, "To Beacon at
310, 310" in blue once picked, and "No course plot" after landing; the flight plan screen listing each plotted course
and the beacon (first by its coordinates, then as "North Base"), the chosen row marked, courses the tier can't fly
greyed with a "Needs a tier N rocket" tooltip, and the empty screen's line on Vanguard with no plot; the countdown with
the way-back warning; a flight from the pad that came down 4 blocks from the picked beacon on Vanguard. The dev
control's click no longer fails when the click closes the screen.

**Not verified:** the V and R keys pressed on a keyboard (the dev control sends the same requests). Two players. A
landing by a beacon in the Overworld or on Vermillion.
