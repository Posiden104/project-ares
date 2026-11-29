# Red Planet — MODLOG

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
