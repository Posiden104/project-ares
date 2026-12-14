# Airlocks and doors

An airlock is a small room between two doors. Close one door before opening the other and you keep
most of your base's air.

!!! danger "The golden rule"
    Shut the outer door before you open the inner one. Open both and you vent the whole base.

## Doors

| Door | Notes |
|---|---|
| **Ship Door** | A steel door you open by hand. Shut, it holds air. Open, it lets air through |
| **Pneumatic Door** | Slides into the wall on its hinge side. Made by hand |
| **Pressure Door** | Won't open while the air on its two sides differs by more than 10%. It always closes. Stops you venting a room by accident |

## How air moves through an airlock

Step into an empty airlock and open the inner door: the air in the airlock and the room behind it evens
out. Open the outer door and the airlock's air is lost to the sky.

## Pumped airlock

To lose almost no air, build a **storage tank** into the airlock wall with its gauge facing into the
airlock:

1. Close the inner door.
2. Set the tank to **Pump** to pull the airlock's air into the tank.
3. Open the outer door and go through, then close it.
4. Set the tank to **Release** to refill the airlock.

## Airlock controller

An **airlock controller** does the pumping for you. Mount it on the airlock's wall, inside or outside,
and link it to the airlock's doors. Press it to shut the linked doors, then pump the airlock down or fill
it.

Its gauge shows the airlock's pressure: **green** when it matches your side, **red** when it does not.

You can also automate an airlock yourself with doors, an air monitor's redstone output and the storage
tank's redstone setting.
