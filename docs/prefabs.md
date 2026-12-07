# Prefab buildings

**Status:** first version built and tested ([MODLOG.md:3009](../MODLOG.md#L3009)). One sample
blueprint, the **Survey Hut**, ships so the system can be tried; it is a placeholder until the
owner's own buildings replace it. Numbers marked *(starting value)* are placeholders for
playtesting.

## The idea (owner, 2026-12-05)

The owner builds buildings and saves them as blueprints. Players make a **prefab kit** for one of
them, place it, and see a **ghost** of the building. They load the kit with the blocks the building
needs, and it **builds the building, one block per tick**.

## How it works

### Saving a blueprint (owner)

1. Build the building in a dev world. The **bottom layer is the floor**, built flush with the
   ground: when a kit builds it, that layer replaces the ground the kit stands on.
2. Put the entrance on the **front**, in the middle. The kit sits just outside the front wall,
   in line with its centre, so a door there is right in front of the player.
3. Stand outside the front and run
   `/redplanet prefab save <name> <from> <to>`. The front is the side of the box nearest to you
   (or add `north`/`south`/`east`/`west` to say which side it is).

The command:

- saves every block in the box, **air included**: the air inside is dug out when the kit builds,
  so a hut put into a hillside has a room in it;
- turns the building so its front is the blueprint's north side, whichever way it was built;
- leaves out block entity data (chest contents, machine settings), so a blueprint can't copy items;
- writes the file into the world (it works at once) and, in the dev checkout, also into
  `src/main/resources/data/redplanet/structure/prefab/<name>.nbt`, so it ships with the next build;
- gives you a kit for it to try.

Blueprints are plain vanilla structure files: a vanilla structure block can load one to edit it.
Then save it again with the command. Largest blueprint: 48 blocks along each side.

To ship one, add three things: a fabricating recipe whose result is
`redplanet:prefab_kit` with `"components": {"redplanet:blueprint": "redplanet:<name>"}`, a name in
the lang file (`prefab.redplanet.<name>`), and the name in `Prefabs.SHIPPED` for the creative tab.

### Placing a kit (player)

- The kit is made at the fabricator, one recipe per building. Its name says which building
  ("Prefab Kit: Survey Hut").
- Placed, the building is laid out **in front of the kit, in the direction you face**. The
  ghost shows at once: blue for blocks still to place, an orange outline for blocks in the way
  that the builder will dig out, and red for blocks it can't dig out (bedrock and the like).
- Not where you wanted it? Use a **wrench** on the kit to turn the building a quarter turn, or
  sneak-use it to pick the kit up.

### Loading it

- Use the kit **holding a block** it needs: it takes as many as it still needs.
- Use it **empty-handed**: it takes everything it needs from your inventory.
- Looking at the kit shows a list of what it needs, with what it has so far.
- What counts: one item per block placed; a double slab is two slabs; a door or bed is one item.
  Blocks that have no item (light blocks, fluids) are left out of the building.
- Blocks already standing where the blueprint wants them (from an earlier attempt) cost nothing.

### Building

- When it has everything, it starts by itself: **one block per tick** *(starting value)*,
  bottom layer first. Blocks already right are skipped without spending a tick.
- Blocks in the way are dug out; what they drop comes out at the kit.
- It waits for anyone standing where a solid block is to go.
- When the building is finished, the kit is used up.
- Breaking the kit (or picking it up) drops the materials still in it. Re-placing it in the same
  spot carries on: what is already built costs nothing.

## Decisions taken while designing (open to change)

- **One kit block, many blueprints.** The kit item carries the blueprint's name, so a new building
  needs no new block or item, only a recipe and a name.
- **The kit does not need power.** It could later draw power per block, or need a fabricator
  nearby.
- **It starts on its own** once full, with no start button.
- **The ghost appears only once the kit is placed.** A ghost while holding the kit (to line it up
  before placing) is a possible later step; the wrench turn and pickup cover it for now.

## Later

- A ghost while holding the kit, before placing.
- Hoppers and conveyor input (the kit is loaded by hand only for now).
- Survival manual entry once real buildings ship.
