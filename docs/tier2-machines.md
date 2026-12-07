# Tier 2 machines

The fabricator and recycler get a better version each, for the player whose base has grown past its
first room. They are bigger, faster and better, but they only work indoors: a sealed, pressurized room
with water piped in to cool them. They are the reason to build a real workshop.

| Tier 1 | Tier 2 | What tier 2 changes |
|---|---|---|
| Fabricator | **Precision Assembler** (`redplanet:assembler`) | 3× as fast; 30 FE/t against 15, so a craft costs ⅔ the power |
| Recycler | **Reclamation Mill** (`redplanet:reclamation_mill`) | 4× as fast (2 ticks an item against 8); 150% yield; 10 FE/t, so an item costs 20 FE against 32 |

Both use the tier 1 recipes, queue, screen and automation. Their block entities extend the tier 1
classes: `FabricatorBlockEntity` and `RecyclerBlockEntity` have hooks for speed, cost per tick, a
"held up" reason and a per-tick callback. There are no tier 2-only recipes yet (see "Not built yet").

## Two blocks long

`LongMachineBlock` is the shared base. The block placed is the **head**, which holds the block entity.
The **tail** goes to the placing player's right as they face the front, and must have room or placing
fails. Power, items and coolant pipes connect to either block, because the capabilities are registered
on the block and look up the head. Using either block opens the machine, and a bucket on either fills
the coolant tank. Breaking either block takes both. Only the head drops the item, keeping its charge
and face settings. The wrench's face settings and pickup work on the head from either block.

## Needs

`Tier2Support` holds both needs. Each machine's tick checks them before it pays for work:

- **Pressurized room.** Every open space touching either block must be a sealed, non-leaking room at
  `TIER2_MIN_PRESSURE` (0.5) or more, and at least one space must touch it. Solid faces (walls, the
  floor) do not count, so the machine can stand against an outer wall. This is checked once a second.
  Off the Red Planet there is always air.
- **Coolant.** The tank holds 4000 mB of water, filled by fluid pipe (any face; the wrench can switch
  faces off) or by bucket. Work boils off 1 mB every 4 working ticks, 5 mB a second, so a full tank
  lasts 40 minutes of work. Nothing is used while it is idle.

When either need is missing, the machine holds where it is, as it does with no power. The screens
say why: a red "Needs a pressurized room" or "Out of coolant". The look-at tooltips (Jade and WTHIT)
show the reason, the room state and the coolant level from either block.

## Looks

Neither machine is a cube. Each is a multi-part model over both blocks, with moving parts drawn by a
block entity renderer:

- **Precision Assembler:** a long glass-lidded work bed on legs, with a control spine along the back
  and coolant lines. A gantry carries a print head that sweeps the length of the bed while it works,
  with a laser beam down to the item being made. The item at the head of the queue sits on the bed.
- **Reclamation Mill:** a hopper over a crusher on the head end, and a heavy flywheel and drive belt
  housing on the tail end. While it works, the crusher rollers counter-rotate and the flywheel spins.

## Recipes (fabricator)

- Precision Assembler: fabricator, 4 circuit boards, 2 motors, 6 titanium ingots, 4 fluid pipes,
  4 hull plating. 40 s.
- Reclamation Mill: recycler, 3 motors, 2 circuit boards, 4 titanium ingots, 4 fluid pipes,
  4 hull plating. 40 s.

## Not built yet

Unbuilt ideas and open questions from this doc are now tracked in [ideas.md](../ideas.md#tier-2-machines), under Claude.
