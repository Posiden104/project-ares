# Rockets

The way off Vermillion is a rocket. A rocket needs three things:

1. a **course plot** from the Astrogation Mainframe,
2. **fuel**: methane and oxygen,
3. **parts**, and a **launch pad** to stand on.

Plot your course first, because it takes the longest.

!!! info "Where you can go"
    A tier 1 rocket reaches **[Vanguard](vanguard.md)**, the big moon, and back. A tier 2 rocket also reaches
    **[Sentinel](sentinel.md)**, the outer moon. The [tier 3 ship](sentinel.md#the-tier-3-ship) goes everywhere,
    the [Overworld](home.md) included.

## Astrogation Mainframe

A big 6×6×6 computer that turns power into a course plot. It takes a lot of power, so you need a
good power setup before you can leave.

### Building it

The mainframe is a hollow cube, 6 blocks on each side.

- Every **edge and corner** must be **Mainframe Casing**.
- The middle 4×4 of each face can be **Mainframe Casing**, **Mainframe Glass** (to see in),
  **Mainframe Power Ports**, and exactly one **Mainframe Terminal**, with its screen facing out.
- The inside is empty and isn't checked.

Use a **wrench** on the terminal to check the frame. If something is wrong it tells you how many blocks are
wrong and the position of the nearest one. When it's complete it says "Astrogation Mainframe online". If
a block is taken out later, the mainframe goes offline until you wrench it again.

It's 152 blocks, so there's a **Prefab Kit** for it too (see [Building tools](building.md#prefab-kits)).
Casing is made 8 at a time.

### Power

**Power ports** take power from cables on any side, with no limit of their own. A whole face can be ports.

Cables that touch join into one network, and a network only carries as much as its weakest cable: 400 FE
a tick for iron cable and 4,000 for copper. So **feed each port with its own run**. Sealed cables help
here: a wrench disconnects a sealed cable's side, so runs laid side by side stay separate. A face of 16 ports, each on
its own copper run, takes 64,000 FE a tick.

### Plotting a course

Use the terminal to open its screen.

- **Route:** step through the six routes with the arrows. A course works both ways.
- **Progress:** each route keeps its own progress, so switching routes loses nothing. Breaking the terminal
  keeps the progress on the item too.
- **Power in** and **time left** at that rate.
- **Limit:** a slider from *Paused* through 100 … 64,000 FE/t to *No limit*, so the mainframe doesn't
  drain the power your oxygen needs.
- A **redstone signal** on the terminal pauses it. A [display panel](advanced-machines.md#display-panel) can send one when your
  batteries run low.

Put a **Blank Data Chip** (a circuit board and a silicon wafer) in the chip slot. When the route is done
the terminal prints a **Course Plot** into it, then starts that route again from zero. If no chip is in,
it waits.

| Route | Power |
|---|---|
| Vermillion – Vanguard | 10 million FE |
| Vanguard – Sentinel | 15 million FE |
| Vermillion – Sentinel | 25 million FE |
| Any world – Overworld | 100 million FE |

For scale: 10 million FE is about 3.7 hours of 10 multi-junction solar panels, or 22 minutes of 50.

A course plot is never used up. It will go in a rocket's flight computer or a launch pad.

A display panel linked to the terminal can show its status, progress and time left. A comparator reads
its progress.

## Fuel

See [Gas, water and fuel](gas-and-water.md#rocket-fuel): propellant tanks and the fuel loader.

## Parts

All made in the fabricator from aluminium alloy and titanium.

| Part | Made from |
|---|---|
| Nose Cone | 6 alloy plating, 2 titanium |
| Fuel Tank Section (×2) | 8 alloy plating, 4 titanium, 2 ducts |
| Rocket Engine | 12 titanium, 4 alloy ingots, 2 motors, a microprocessor |
| Rocket Fins | 4 alloy plating, 2 titanium |
| Flight Computer | 2 microprocessors, 2 circuit boards, a display panel, a battery cell |

The five parts (with two fuel tank sections) make a **Tier 1 Rocket**. The engine needs the most titanium,
so mine plenty of ilmenite.

## Launch pad

A launch pad is a 3×3 of **Launch Pad** blocks, which are blast-proof. A rocket stands only on a finished
pad; use one on an unfinished pad and it tells you how many pad blocks are in place.

The **Launch Pad** prefab kit lays out the pad with a fuel loader at its edge, nozzle facing in. Put the
propellant tanks against the loader's sides or back.

### Heavy launch pad

A **heavy launch pad** is a 5×5 of the same blocks. The [tier 3 ship](sentinel.md#the-tier-3-ship) stands only
on a finished heavy pad; the smaller rockets can stand in the middle of one too. It has its own prefab kit, with
a fuel loader at the edge.

### Course plots in the pad

Any pad block can hold a **course plot**: use the plot on the block, and take it back with an empty hand. Every
rocket on that pad can fly it. Put in several, one to a block, and the pad offers several destinations.

A pad's plot stays in the pad. For the flight back you need one aboard the rocket, in your inventory, or in a pad at
the other end. The countdown warns you if nothing that starts at the other end is coming along.

## Landing beacons

A **Landing Beacon** (a circuit board, 2 copper wire, 2 titanium, a hull plating) tells rockets where to come down.

- With a finished launch pad within 3 blocks, rockets land on the **pad**. The ship needs a heavy one. If the pad is
  taken or roofed over, they land on the ground instead.
- With no pad, they land on **flat ground** beside the beacon. Put it in the open.
- **Name** it in an anvil, or with a name tag once it's placed. It keeps its name when broken.
- It needs no power. A **redstone** signal switches it off.
- Use it with an empty hand to see where rockets will land.

It works in any world, at home as well as on the moons.

## Flight plan

Seated in a rocket, press **V** (change it in Controls). The list shows every course the rocket can be set to, from the
plot aboard and those in the pad, with each place to land at the far end: the usual spot, or any landing beacon there.
Click one. The rocket remembers it.

Without a choice, the rocket lands on the pad it last left from in that world, else by the nearest beacon, else on flat
ground as before. If the beacon you picked is gone or switched off when you arrive, it lands as if you'd picked none.

## Launching

1. **Stand the rocket up:** use the Tier 1 Rocket item on a finished pad. It stands in the middle, its
   window toward you. One rocket per pad.
2. **Fuel it:** a fuel loader at the pad's edge fills it, as long as its nozzle faces the rocket. A full
   rocket holds 750 methane and 1,500 oxygen. One launch from Vermillion burns 600 and 1,200, so a full
   rocket has a moon launch left for the way back.
3. **Load the course:** use a course plot on the rocket, or on [its pad](#course-plots-in-the-pad). Sneak-use it with an empty hand to take the plot
   out. A tier 1 rocket takes the Vermillion – Vanguard course, a tier 2 rocket any course between Vermillion
   and the moons, and the ship any course at all.
4. **Get in and launch:** use the rocket to sit in it, and press the **launch key** (R; change it in
   Controls). The panel on the right shows both tanks, with a mark at what a launch burns, the course, and the
   [beacon](#landing-beacons) it will land by.
   A 10-second countdown starts. Press the key again, or get out, to stop it.

At zero the engine lights and the rocket climbs to orbit. You can't get out in flight. Wear your suit:
the rocket has no cabin air.

At orbit the rocket sets course for the other end of its plot, arrives high above that world, and comes
down: under a parachute on Vermillion, on its engine on a moon, and on its heat shield and then parachutes in
the [Overworld](home.md). It lands by the beacon you picked, or on the pad it last left from in
that world if it can, otherwise on flat ground nearby. On a moon a rocket needs no pad, so it can launch
from where it landed. See [Vanguard](vanguard.md) for the round trip.

If the launch is refused, the message says why: you aren't seated, the rocket isn't on a finished pad,
something blocks the sky above the pad, there's no course plot or it's for the wrong world or tier, or
there isn't enough fuel.

If the game stops or you disconnect in flight, the rocket comes back landed (on its pad, or where it was
coming down) and you're put down beside it.

To pick a rocket up, sneak-use it with a wrench while it's empty and landed. It keeps its fuel; the
course plot comes out too.

Anyone standing on the landing spot is blown clear before it sets down.

## For server owners

Course costs are in `config/redplanet-server.toml`, so a pack or server can make them cheaper or dearer.
`/redplanet mainframe check <pos>` checks a mainframe the way a wrench on its terminal does.
