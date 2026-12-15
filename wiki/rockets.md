# Rockets

The way off Vermillion is a rocket. A rocket needs three things:

1. a **course plot** from the Astrogation Mainframe,
2. **fuel**: methane and oxygen,
3. **parts**, and a **launch pad** to stand on.

Plot your course first, because it takes the longest.

!!! info "Still being built"
    You can build the mainframe, plot courses, make the fuel, the parts and the pad. The rocket can't stand
    on the pad or fly yet. That's the next update. A tier 1 rocket will reach **Vanguard**, the big moon.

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

## For server owners

Course costs are in `config/redplanet-server.toml`, so a pack or server can make them cheaper or dearer.
`/redplanet mainframe check <pos>` checks a mainframe the way a wrench on its terminal does.
