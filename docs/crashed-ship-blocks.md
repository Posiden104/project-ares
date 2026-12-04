# Crashed Ship: Block Spec (Red Planet, NeoForge 1.21.1)

Design spec for the blocks used in the player's crash-site spawn structure. Numbers are starting values to tune in playtesting.

## Build status

Namespace settled: the mod id **is** `redplanet`, so the placeholder ids in this document are the real ones. The loader is **NeoForge**, not Fabric (Mekanism has no Fabric build), so "Fabric Data Attachments" below means NeoForge data attachments — which is what the oxygen system already uses.

| Step | Status |
|---|---|
| 1. Hull set (plating, scorched, torn) with stairs, slabs, walls | **done** — plus `hull_frame`, `reinforced_bulkhead`, `cracked_viewport`, `scorched_regolith`, `impact_slag` |
| 2. `cryo_bunk`, `supply_locker`, `dead_console` | **done** (`dead_console` and `flickering_console` built as boxes) |
| 3. `oxygen_leak_vent`, `emergency_oxygen_tank` | **built** (2026-12-03, unverified in game). The tank has no gauge and does not yet use an oxygen-source API; see [MODLOG](../MODLOG.md) |
| Crash-site structure | **done** — built in code at first arrival, one locker per crew member |
| 4. `damaged_airlock_door`, `salvage_panel`, items | **built** (2026-12-03, unverified in game); `scrap_metal`, `circuit_scrap` |
| 5. Remaining decoration, `sparking_wire`, `black_box_recorder` | **built** (2026-12-03, unverified in game). Placeholder art and simple shapes; see [MODLOG](../MODLOG.md) |

Already settled elsewhere, from the open questions at the end of this document:

- **Flood-fill limit:** 4096 air blocks (`Tuning.SEAL_MAX_VOLUME`), re-run once a second per player and cached in between. Roughly a 16x16x16 interior.
- **`bed_works: true`** is already set on the dimension type, so `cryo_bunk` will not explode.

## One deliberate change from this spec: airtight is a blocklist, not an allowlist

The spec below says the flood fill treats blocks tagged `redplanet:airtight` as walls and **everything else** as open. Built the other way round, as `redplanet:leaks_air`: a block holds air unless it is explicitly tagged leaky.

**Why.** An allowlist means every block anyone else ever adds leaks until somebody remembers to tag it. For a mod meant to anchor a modpack that is a trap — a player builds a habitat out of another mod's bricks, suffocates, and nothing on screen explains why. Inverting it fails safe: unknown and modded blocks seal, and we only name the things we deliberately made broken.

**Loose ground leaks (changed 2026-11-30).** Patching a breach with regolith used to work. After playtest feedback, regolith, scorched regolith and cobblestone of every kind are on the leak list too, so patches and floors need a solid material. It is still a blocklist: unknown and modded blocks seal, apart from anything in the shared `c:cobblestones` tag. Rust stone holds air.

Currently tagged `redplanet:leaks_air`: `torn_hull_plating`, `hull_frame`, `cracked_viewport`, `regolith`, `scorched_regolith`, `rust_cobblestone`, `cable` (a thin strip, not a wall; the sealed cable is the pass-through), and the vanilla cobblestones with their stairs, slabs and walls. `oxygen_leak_vent` joins them when it exists.

## Conventions

- **Strength** is `hardness / blast resistance`, as passed to `Settings.strength(h, r)`.
- **Tool** is the mineable tag (`minecraft:mineable/pickaxe`, etc.) plus a tier tag (`needs_stone_tool`, `needs_iron_tool`). "Requires tool" means `requiresTool()` is set.
- **Airtight** in the tables below means "holds air". In code that is the *absence* of `redplanet:leaks_air` — see the section above for why it is inverted. An "Airtight: No" row is one that belongs in that tag. Leaks are intentional: damaged blocks do not hold air, so repairing the ship is the first gameplay loop.
- **Multiplayer rules:** all logic runs on the server. Per-player state (lore read, tutorial progress) uses advancements or NeoForge data attachments, never block state. Block entities sync only what the client renders.
- **Light** is the `luminance` value, 0-15. Vanilla has no colored light, so color comes from the texture and particles only.

## Tags to create

| Tag | Contents | Status |
|---|---|---|
| `redplanet:leaks_air` | torn hull plating, hull frame, cracked viewport, regolith, cobblestone, cable; later the oxygen leak vent, cable bundle, sparking wire, ship debris | **done** (first three) |
| `redplanet:ship_hull` | all hull plating variants, torn hull plating, hull frame, reinforced bulkhead (used for structure-wide checks and the salvage tool) | **done** |
| `minecraft:climbable` | hull_frame | **done** |
| `minecraft:mineable/pickaxe`, `needs_stone_tool`, `needs_iron_tool`, `mineable/shovel` | per the tool column below | **done** |

There is no `redplanet:airtight` tag. Nothing needs to be listed as airtight, because holding air is the default.

## Hull

| Id | Strength | Tool | Light | Shape and state | Airtight | Drops and notes |
|---|---|---|---|---|---|---|
| `hull_plating` | 3.0 / 6.0 | Pickaxe, needs stone, requires tool | 0 | Full cube. Variants: `_stairs`, `_slab`, `_wall` | Yes | Drops itself. Sound: METAL |
| `scorched_hull_plating` | 3.0 / 6.0 | Pickaxe, needs stone, requires tool | 0 | Full cube. Same variants as above | Yes | Drops itself. Visual only: soot streaks |
| `torn_hull_plating` | 2.0 / 4.0 | Pickaxe, requires tool | 0 | Custom VoxelShape (jagged edge). `facing` (horizontal). Non-opaque | **No** | Drops itself. Counts as a breach |
| `hull_frame` | 2.0 / 4.0 | Pickaxe, requires tool | 0 | Pane-style, connects to neighbors. Non-opaque. Waterloggable | **No** | Drops itself. Climbable via tag |
| `reinforced_bulkhead` | 5.0 / 12.0 | Pickaxe, needs iron, requires tool | 0 | Full cube | Yes | Drops itself. Interior dividers and airlock frame |
| `cracked_viewport` | 0.5 / 0.5 | Any | 0 | Full cube, non-opaque (glass-like, spiderweb texture) | **No** | Drops nothing, or itself with Silk Touch. Replaced by vanilla glass to seal |

## Interior

| Id | Strength | Tool | Light | Shape and state | Airtight | Drops and notes |
|---|---|---|---|---|---|---|
| `cable_bundle` | 0.2 / 0.2 | Any, shears fastest | 0 | Multiface (like glow lichen). No collision. Non-opaque | No | Drops itself. Occasional spark particle on the client only |
| `dead_console` | 3.0 / 6.0 | Pickaxe, requires tool | 0 | `facing`. Non-full shape (angled screen) | No | Drops itself. Decorative |
| `flickering_console` | 3.0 / 6.0 | Pickaxe, requires tool | 6 | Same shape as `dead_console` | No | Flicker is an animated emissive texture (`.mcmeta`). Do not toggle block state each tick, which costs server load and lag |
| `cryo_bunk` | 2.0 / 2.0 | Pickaxe | 0 | Two blocks long, `facing` and `part` (head and foot), like a bed | Yes | Right-click sets the player's respawn point. The Mars dimension type needs `bed_works: true` so it does not explode. Drops itself |
| `supply_locker` | 2.5 / 2.5 | Pickaxe, requires tool | 0 | `facing`. Block entity with a 27-slot inventory | Yes | Drops itself and spills its contents. The structure NBT sets a `LootTable` such as `redplanet:chests/crash_locker` |
| `emergency_light` | 0.5 / 0.5 | Any | 5 | Wall-mounted, `facing`. Non-opaque | No | Drops itself. Pulse is an animated texture |
| `wrecked_seat` | 2.0 / 2.0 | Pickaxe | 0 | `facing`. Tilted custom model with an angled hitbox | No | Drops itself. Optional later: right-click to sit |

## Damage and environment

| Id | Strength | Tool | Light | Shape and state | Airtight | Drops and notes |
|---|---|---|---|---|---|---|
| `impact_slag` | 1.5 / 6.0 | Pickaxe, requires tool | 8 | Full cube, emissive | Yes | Drops itself. Reuse vanilla MagmaBlock behavior for the optional heat damage (sneaking avoids it) |
| `ship_debris` | 0.5 / 0.5 | Any | 0 | `layers` 1-3 like snow layers. Replaceable | No | Drops `scrap_metal` x layers. Pickaxe speeds it up |
| `scorched_regolith` | 0.6 / 0.6 | Shovel | 0 | Full cube | Yes | Drops itself. Sound: GRAVEL. Does not fall |
| `sparking_wire` | 0.2 / 0.2 | Any | 0 | Multiface, no collision, non-opaque | No | Hazard: on entity contact deals 1 damage (custom damage type `redplanet:electric_shock`, defined in the data pack) with a short per-entity cooldown. Spark particles and a crackle sound at random intervals |

## Functional

| Id | Strength | Tool | Light | Shape and state | Airtight | Behavior |
|---|---|---|---|---|---|---|
| `damaged_airlock_door` | 5.0 / 12.0 | Pickaxe, needs iron, requires tool | 0 | Two blocks tall, `facing`, `half`, `jammed` (bool), `open` (bool) | Yes when closed | Starts `jammed=true` and cannot be opened. Right-click with 4 `scrap_metal` to consume them, set `jammed=false`, and make it a working door. Show a "jammed" message in chat otherwise |
| `oxygen_leak_vent` | 0.0 / 0.0 | Any | 0 | No collision, non-opaque, **replaceable** | **No** | Marks a breach: hiss sound and steam particles. Placing any block over it replaces it. Only airtight blocks seal the room, so the player must patch with hull plating, not dirt |
| `emergency_oxygen_tank` | 3.0 / 6.0 | Pickaxe, requires tool | 0 | Block entity holding `ticksRemaining` | Yes | An oxygen source node in the same API as the future oxygen generator. Starts with about 20 minutes of air (24000 ticks) for a sealed room. Not refillable in M1. Syncs remaining time to clients for a gauge |
| `salvage_panel` | 2.0 / 3.0 | Pickaxe, requires tool | 0 | Full cube, scuffed hull texture | Yes | Loot table drops 1-3 `scrap_metal`, with a 25% chance of 1 `circuit_scrap`. Seeds early crafting without ore |
| `black_box_recorder` | 6.0 / 1200 | Pickaxe, needs iron, requires tool | 0 | `facing`. Small custom shape | No | First use per player grants the advancement `redplanet:crash_log` and a lore book (tutorial prompt). Per-player state lives in the advancement, so it works with many players |

## Items needed by these blocks

- `scrap_metal`: salvage drop and the repair material for the airlock.
- `circuit_scrap`: rare salvage drop, an early-crafting ingredient.
- `crash_log` lore book: given by the black box recorder.

## Opening loop

Wake in `cryo_bunk` -> see the `oxygen_leak_vent` and `torn_hull_plating` breach -> grab starter items from `supply_locker` -> gather `scrap_metal` from `salvage_panel` / `ship_debris` -> patch the breach with `hull_plating` -> `emergency_oxygen_tank` keeps the room safe meanwhile -> repair `damaged_airlock_door` -> exit onto `scorched_regolith`.

## Build order suggestion

1. Hull set (plating, scorched, torn) with stairs, slabs, and walls.
2. `cryo_bunk`, `supply_locker`, `dead_console`.
3. `oxygen_leak_vent`, `emergency_oxygen_tank` (needs the M1 oxygen system).
4. `damaged_airlock_door`, `salvage_panel`, items.
5. Remaining decorative blocks, `sparking_wire`, `black_box_recorder`.

## Open questions

Settled:

- ~~Exact flood-fill limits for the sealed-room check.~~ 4096 air blocks, re-run once a second per player, cached in between. A room that outgrows it counts as unsealed, which also bounds the cost.
- ~~Registry namespace and mod id.~~ `redplanet`.

Still open:

- Whether the oxygen tank is shared across multiple rooms or per room. Leaning per room, since the sealed-room fill already defines what a room *is* — but that means the fill has to return the room's identity, not just a yes/no, which is the M2 refactor.
- Airtightness beyond "any block seals": closed doors sealing while open ones do not, and what an airlock actually is mechanically.
- Whether `torn_hull_plating` should get its jagged VoxelShape and `facing` state. Right now it is a full cube with a see-through texture, which reads correctly and costs nothing; the custom shape is polish.
