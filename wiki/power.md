# Power

Machines run on **FE** (Forge Energy), the same power most NeoForge tech mods use. Project Ares has a
complete power system of its own, so you never need another mod.

## The RTG

The **salvaged RTG** from your ship makes **10 FE a tick forever**, exactly what one oxygen generator
uses. It doesn't care about weather or night. It is the one room you can always retreat to.

The **lever** above the generator switches the generator off, so the RTG's power goes to your other
machines instead.

A **Uranium RTG** makes **200 FE a tick**. It needs uranium from the moon: see
[Vanguard](vanguard.md#the-uranium-rtg).

## Solar panels

| Panel | Output at midday | Recipe |
|---|---|---|
| **Solar Panel** | up to 8 FE a tick | 2 glass, 1 iron, 1 silica |
| **Multi-Junction Panel** | up to 24 FE a tick | made in the precision assembler |

- Panels need open sky and make nothing at night.
- Panels that touch share their power, so they make one field.
- **Dust** builds up and cuts their output. Clean one with an empty hand, or a 3×3 patch with a brush.
  A dust shield on a multi-junction panel turns most of it away.
- In a [dust storm](hazards.md#dust-storms) solar drops to a quarter.
- On [Vanguard](vanguard.md#eclipses) the sun goes behind Vermillion once a day, and panels stop for a minute.
- Panels can stand on **solar frames** and **trackers**.

Two basic panels beside the RTG run the generator and the fabricator together by day.

## Storing power for the night

A **Capacitor Bank** (machine block, 2 titanium, 2 hull plating, 4 capacitor cells) stores power. Every
face takes power in and gives it out.

!!! warning "Use a charge controller"
    Solar power going straight into a full capacitor bank overcharges it and wears it down. Put a
    **Charge Controller** (machine block, titanium, 2 cable, circuit board) between the panels and the
    bank. Capacitor cells repair a worn bank.

Methane is the other way to store power. See [Gas, water and fuel](gas-and-water.md#methane-generator).

## Cables

| Cable | Carries | Recipe |
|---|---|---|
| Iron cable | 400 FE a tick | 1 iron makes 8 |
| Copper cable | 4,000 FE a tick | 2 copper wire and a silica make 4 |
| Sealed cable | | goes through a wall without leaking air |

A network carries only what its weakest cable does, so one iron cable limits the whole run. Plain cables
leak air, so use a sealed cable where a cable passes through a wall.

## The wrench

The wrench sets up machines and their connections.

- **Pick a mode:** sneak-use it in the air. Items (blue), power (yellow), gas (green) or fluids (aqua).
- **Set a face:** use it on a machine's face to make it input, output, both or disconnected.
- **Ducts and pipes:** use it to cut or join them.
- **Pick up a machine:** sneak-use it. The machine keeps its power and settings.

Every block that stores power keeps its charge when picked up.
