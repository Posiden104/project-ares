# Gas, water and fuel

Once you have steady power, you can make your own water, oxygen, hydrogen and methane. That chain ends in
rocket fuel.

```
ice ──► Ice Melter ──► water ──► Electrolyzer ──► oxygen + hydrogen
                                                       │
                          CO₂ + hydrogen ──► Sabatier Reactor ──► methane + water
```

## Water

Water only stays liquid in a pressurised room (70% or more). Outside, it boils away.

- **Ice** comes from permafrost. Break ice on a solid block in a pressurised room and it melts into water.
- An **Ice Melter** turns ice, snow or permafrost into water: 10 mB a tick for 20 FE a tick, into its own
  tank. An empty bucket takes water out of it; a water bucket fills it.
- **Fluid Pipes** (4 from 2 iron) carry water between tanks and machines. A whole run holds one bucket.
  Water in an open pipe outside a sealed room boils away, so take pipes outside through
  **Sealed Access Panels**.

## Gas tanks

A **Hydrogen Tank** or **Methane Tank** holds only its own gas and is one block tall. Tanks of the same gas
on one duct run share evenly.

A duct run that joins two different gases carries nothing. Cut it apart with the wrench in gas mode.

## Electrolyzer

Splits water into oxygen and hydrogen for 30 FE a tick. **One bucket makes 10 blocks of oxygen and 20 of
hydrogen.** Hydrogen leaves from the back; oxygen leaves from the other faces.

## Sabatier reactor

Takes hydrogen in at the back and CO₂ from the rooms it touches, and with 10 FE a tick makes **methane**
(out of the top) and water. On Vermillion, with its front open to the sky, it draws in the planet's thin
CO₂ air instead.

## Methane generator

Burns methane from any face for **40 FE a tick**. A block of methane gives 1,500 FE, about two thirds of
what it took to make. Think of it as a way to store power for the night, not free power. It also burns
algae.

## Rocket fuel

A rocket burns methane with twice as much oxygen.

- Fill a **Methane Propellant Tank** from a Sabatier reactor, and an **Oxygen Propellant Tank** from an
  electrolyzer. Each holds a full load.
- A **Fuel Loader** faces the launch pad with the propellant tanks against its sides or back. It loads
  oxygen and methane together into whatever is in front of its nozzle. A comparator reads how full the
  rocket is, and a redstone signal holds it.

!!! info "Coming later"
    Rockets themselves, the launch pad and trips to Vanguard and Sentinel are still being built.

## Mekanism

With Mekanism installed, oxygen and hydrogen move into and out of Mekanism's chemical tanks and tubes.
