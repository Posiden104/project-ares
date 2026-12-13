# Mars mod: first build milestones

Dec 12, 2026 · @Joel

## The plan at a glance

Red Planet 0.2.10 already covers the survival loop, so what's left before a first rocket home is five milestones: close out 0.2.x, then fuel, parts and pad, the rocket itself, and the trip home and back. The mod is NeoForge 21.1.267 on Minecraft 1.21.1, not Fabric, so this version replaces the earlier Fabric plan.

1. **R1 Close out 0.2.x:** test the quest book in a real client, test the CurseForge import, settle the uncommitted work.
2. **R2 Rocket fuel:** turn the existing electrolyzer and Sabatier chain into methane and liquid oxygen a rocket can carry.
3. **R3 Parts and pad:** titanium rocket parts from the fabricator, and a launch pad prefab.
4. **R4 Rocket and launch:** the rocket entity, a server-checked launch and the flight.
5. **R5 Home and back:** where the rocket lands, the return trip, and a quest chapter and advancements for it.

What the mod has comes from your Claude Code sessions of Dec 1 to 9, not from the code itself, so check the table below against the repo before you lean on it.

## Where 0.2.10 stands

No rocket, launch pad or travel to another dimension shows up in the quest book or in any recent session, so that is the gap this plan fills. Everything else the earlier plan listed is already in.

| Area | What 0.2.10 has | Seen in |
| --- | --- | --- |
| Platform | NeoForge 21.1.267, Minecraft 1.21.1, Java 21, `redplanet-0.2.10.jar` | Server setup session, Dec 9 |
| Crash site | Its own quest chapter: arrival, patching the helmet, sealing the hull, waking the RTG | Modpack session, Dec 8 |
| Air and habitats | Space suit with an O2 tank slot and bar; ducts, supply vents, airlocks, pneumatic doors, air monitor, storage tank | Sessions of Nov 29 and Dec 8 |
| Power | RTG at 10 FE a tick, solar panels and tracker, capacitor bank, charge controller | Sessions of Dec 4 to 8 |
| Chemistry | Ice melting, fluid pipes, electrolyzer, hydrogen and methane tanks, Sabatier reaction, algae bioreactor | Modpack session, Dec 8 |
| Materials | Fabricator, recycler, scrap recipes; titanium from ilmenite veins, rock piles and meteors | Sessions of Dec 4 and 9 |
| Buildings and vehicles | Prefab system with a Survey Hut; rover parts, charging pad, hangar and remote | Sessions of Dec 6 and 8 |
| Weather and farming | Storms, meteors, repair kits; bio dome soil | Modpack session, Dec 8 |
| Progression | 8-chapter, 64-quest FTB Quests book; survival manual; an advancements tab still waiting on a commit | Sessions of Dec 1 and 8 |
| Mekanism | A chemical bridge in `compat/mekanism` | Modpack session, Dec 8 |
| Modpack | CurseForge-format zip with FTB Quests and its three libraries, JEI and Jade | Modpack session, Dec 8 |

## R1: Close out 0.2.x

Finish what 0.2.10 left open, so rocket work starts from a clean, tested base.

- **Quest book in a client:** a dev server loaded all 8 chapters and 64 quests without errors on Dec 8, but nobody has opened the book in a game client yet.
- **CurseForge import:** build the modpack zip and import it through Create Custom Profile in the CurseForge app; that path is still untested.
- **Uncommitted work:** two sessions were waiting on a commit decision: the advancements (Dec 8) and the display panel changes (Dec 9).
- **Backup:** several sessions note that nothing was pushed; a private remote protects the work before a big feature.
- **Two-player baseline:** run the AMP server with two clients through the crash-site chapter, so later rocket bugs aren't mixed up with old ones.

**Done when:** a fresh CurseForge profile from the zip opens the quest book, two players finish the crash-site chapter together on the AMP server, and the working tree is committed and pushed.

## R2: Rocket fuel

The chemistry chapter already makes the two things a methane rocket burns: the electrolyzer splits ice water into hydrogen and oxygen, and the Sabatier reactor turns hydrogen and carbon dioxide into methane. R2 adds the last step, storing enough of both for a launch, and a way to load it.

| Piece | Kind | Notes |
| --- | --- | --- |
| Propellant tank | Block, block entity | Bigger tank for methane or oxygen; reuse the existing tank code and fluid capabilities so pipes and the Mekanism bridge connect for free |
| Fuel loader | Block, block entity | Sits at the pad's edge, pulls methane and oxygen from adjacent tanks in a fixed ratio, fills the rocket |
| Carbon dioxide source | Existing or new block | The Sabatier step needs it; check whether the CO2 filter or an atmosphere collector already supplies enough |
| Fuel numbers | `Tuning.java` | Tank sizes, loader rate and one launch's cost, tuned so a first launch takes a few in-game days of production |

**Done when:** a solar or RTG-powered electrolyzer and Sabatier setup fills one methane and one oxygen propellant tank, and the loader moves both into a test block at the right ratio, on a dedicated server, across a restart.

## R3: Rocket parts and launch pad

Build the rocket the way rovers are built: parts from the fabricator, assembled into one placeable item, with the pad as a prefab so players get the same ghost-and-build flow they already know.

| Piece | Kind | Notes |
| --- | --- | --- |
| Nose cone, fuel tank section, engine, fins | Items, fabricator recipes | Titanium-heavy, so ilmenite mining matters late game; the engine is the gate item |
| Flight computer | Item | Uses the existing circuit parts; later it can hold the destination list |
| Assembled rocket | Item | Combines the parts; placing it on a finished pad spawns the rocket entity |
| Launch pad | Prefab | 3 by 3 pad blocks plus the fuel loader slot; uses the prefab ghost, bedrock check and wrench turn |
| Pad blocks | Block | Blast-proof, flat; the pad only counts as finished when every block is in place |

**Done when:** a player can fabricate every part in survival from Mars resources, build the pad prefab, and place the assembled rocket only on a finished pad.

## R4: Rocket entity, launch and flight

The server owns the whole flight. The client sends one request to launch and otherwise only draws what the entity's synced data tells it.

| Piece | Kind | Notes |
| --- | --- | --- |
| Rocket | Entity, model, renderer | One seat; fuel, state (idle, countdown, climbing, landing) and countdown in `SynchedEntityData` |
| Spawn data | `IEntityWithComplexSpawn` | Values the client needs once, such as the rocket's tier and the pad it stands on |
| Launch request | Payload, client to server | Registered with `playToServer`; the handler checks the sender is the seated pilot, the rocket is fueled and on a finished pad |
| Countdown and climb | Server logic | 10 seconds of countdown, then a server-driven climb with particles and sound; cancel if the pilot dismounts |
| Suit check | Server logic | Reuse the oxygen system: a pilot without a sealed suit gets a warning before launch |
| Saving | Entity data | A rocket saved mid-flight comes back landed and safe, with its rider dismounted nearby |

**Done when:** a seated, suited player launches a fueled rocket, a second player watches the countdown and climb, a launch request from an unseated or unfueled state is refused, and a restart mid-flight leaves rocket and player safe.

## R5: Home and back

Where the rocket lands depends on how Mars is built today, which the sessions don't say. If Mars is its own dimension, the rocket carries the player to the vanilla Overworld. If Mars replaced the Overworld's terrain, "home" needs a new Earth dimension, which is a much bigger milestone.

| Piece | Kind | Notes |
| --- | --- | --- |
| Destination | Server logic | Mars to Earth and back to start; the list lives on the flight computer so the Moon can join later |
| Dimension change | Server logic | Move rocket and rider together with vanilla's `DimensionTransition` in 1.21.1; if the rider doesn't follow, dismount, move both, then remount |
| Landing spot | Server logic | Earth: world spawn or the player's last Earth position; Mars: the crash site or a landing beacon |
| Landing | Server logic | Arrive high, descend slowly, settle on the ground; the rocket stays as an entity for the return |
| Return fuel | Design | Methane and oxygen on Earth come from the same machines, or the trip back costs a full Mars refuel before leaving |
| Quest chapter | FTB Quests generator | A ninth chapter in `tools/gen_quests.py`: fuel, parts, pad, first launch, landing, return |
| Advancements | Data | "Liftoff", "Home" and "Round trip", added to the existing tab |

**Done when:** a player flies Mars to Earth, refuels, and flies back, a second player sees each launch and landing, and the new quest chapter tracks every step.

## Multiplayer checks to run early

Run each on the AMP server with two clients, starting at the milestone named. Single-player hides most of these bugs because client and server share one process.

- [ ] **R1, baseline:** two players share a habitat, one breaks a wall, and both lose air at the same moment; HUD oxygen matches after relog and death.
- [ ] **R1, quest sync:** quest progress from FTB Teams shows the same for both players, solo and in a team.
- [ ] **R2, shared machines:** two players open the same fuel loader or tank at once without duplicating fluid or items.
- [ ] **R2, unloaded chunks:** a fuel setup keeps its stored amounts after both players leave the area and come back.
- [ ] **R4, launch validation:** a launch request from a player who isn't seated, or from an unfueled rocket or unfinished pad, is refused by the server.
- [ ] **R4, viewers:** a second player near the pad sees the countdown, climb and particles, and a player who arrives mid-countdown sees the right state.
- [ ] **R5, dimension travel:** the rider arrives with the rocket, both players can travel separately, and oxygen state is right on each side.
- [ ] **R5, join during flight:** a player who logs in while someone else is mid-flight sees nothing broken, and a disconnect mid-flight lands the pilot safely.
- [ ] **Every milestone, server-side truth:** fuel, seals, oxygen and launches are decided only on the server; no payload carries a value the server trusts.

## Open questions

1. **Is Mars its own dimension, or did it replace the Overworld's terrain?** This decides whether R5 is a trip to the vanilla Overworld or a new Earth dimension.
2. **Is a rocket already started anywhere, in `ideas.md` or a branch?** The plan assumes nothing exists yet.
3. **Should rocket fuel be methane and oxygen?** It reuses the Sabatier chain and matches real Mars plans; a simpler single fuel would cut R2 down.
4. **Should Mekanism's chemicals be able to fuel the rocket through the existing bridge?** It's optional either way, since the base chain works without it.

## NeoForge 1.21.1 notes and sources

These are the NeoForge 1.21.1 APIs the rocket work leans on. Many doc pages now default to later versions, so open the 1.21.1 pages.

| Topic | What to use in 1.21.1 | Source |
| --- | --- | --- |
| Payloads | Register in `RegisterPayloadHandlersEvent` with `event.registrar("1")`; `playToServer` for the launch request; handlers run on the main thread by default; client sends with `PacketDistributor.sendToServer`, and payloads to the server must stay under 32 KiB | [Registering Payloads 1.21.1](https://docs.neoforged.net/docs/1.21.1/networking/payload) |
| Entity sync | `SynchedEntityData` with `EntityDataAccessor` for fuel and state; `IEntityWithComplexSpawn` for data sent once at spawn | [Entities networking 1.21.1](https://docs.neoforged.net/docs/1.21.1/networking/entities) |
| Player data | Data attachments registered through `NeoForgeRegistries.ATTACHMENT_TYPES`; in 1.21.1 there is no automatic sync, so send a payload yourself | [Data Attachments 1.21.1](https://docs.neoforged.net/docs/1.21.1/datastorage/attachments) |
| Mekanism | 1.21.1 releases target NeoForge, so the existing bridge stays usable | [Mekanism on Modrinth](https://modrinth.com/mod/mekanism/version/5KzzycBT) |

Not checked against a source here: the 1.21.1 name and behavior of the dimension-change helper (`DimensionTransition` in Mojang names) and whether it carries a vehicle's riders across dimensions. Test it early in R5.
