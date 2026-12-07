# New blocks and items (brainstorm)

A running list of **possible** content. Nothing here is agreed or built, and nothing here changes the
mod. Names, recipes and numbers are placeholders.

Each entry has a code (O1, M3, D7...) so you can say "yes to O1 and M4, drop D9". Codes are never
reused.

**Not repeated here** because they are already written down elsewhere:

- Wreck blocks still unbuilt in [crashed-ship-blocks.md](docs/crashed-ship-blocks.md): consoles, cable
  bundle, sparking wire, ship debris, salvage panel, emergency light, wrecked seat, black box,
  damaged airlock door, oxygen leak vent, emergency oxygen tank, scrap metal, circuit scrap.
- [oxygen-rework.md](docs/oxygen-rework.md): air storage tanks (stage 5), pressure door, return
  ducts, plants that turn CO₂ into oxygen.
- [rover.md](docs/rover.md): the rover (design draft).
- [prefabs.md](docs/prefabs.md): prefab buildings, blueprints and kits (first version built).
- [ideas.md](ideas.md): surface rock clumps, overhang caves.
- [issues.md](issues.md): a custom ship door to replace the iron door.

## A gap worth fixing first

The planet generates only iron ore, titanium ore and permafrost, and no fabricator recipe, recycler
recipe or supply locker gives redstone, copper, gold or coal. So in survival there seems to be **no
way to get redstone dust**, although air monitors give a redstone signal and vents and the oxygen
generator respond to one. (Checked in the data files, not in game.) O1 and R3 fix this.

## Progression sketch

| Tier | You have | It unlocks |
|---|---|---|
| 0 (today) | iron, titanium, regolith, ice | survival: air, power, farm |
| 1 | copper, silica | electronics, redstone, better solar |
| 2 | perchlorate, sulfur, lithium, water | chemistry, backup air, better storage |
| 3 | meteor metals, uranium, dry ice | endgame power and defence |
| 4 | aluminum, methane, oxidizer | the rocket (M5) |

Rule of thumb: an ore only goes in if at least two things need it.

## Ores and deposits

| Code | Block | Where it forms | Gives | Used for |
|---|---|---|---|---|
| O1 | **Chalcopyrite Ore** (green-gold flecks) | rust stone, middle depths; green stains on mesa cliffs as a clue | vanilla raw copper (so other mods accept it) | wire, motors, circuits, redstone — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)); cliff stains **Built** ([MODLOG.md:2538](MODLOG.md#L2538)) |
| O2 | **Silica Deposit** (pale bands) | near the surface and in canyon walls | silica | silicon wafers, strong glass, advanced solar — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |
| O3 | **Perchlorate Crust** (white salt patches) | flat open ground, one block deep | perchlorate salts | oxygen candles, rocket oxidizer |
| O4 | **Sulfur Vent Rock** (yellow crust) | cave floors and walls, in clusters | sulfur | batteries, fertilizer, chemistry |
| O5 | **Gypsum Vein** (white crystal seams) | canyon strata | gypsum | interior wall panels, white pigment, fertilizer |
| O6 | **Lithium Clay** (grey-green) | old lake beds: rare flat patches under regolith | lithium | high-capacity power storage |
| O7 | **Bauxite Ore** (rusty pebbled) | inside mesas, high up | aluminum | rocket hull, light alloys, rover |
| O8 | **Pitchblende Ore** (black, faint green) | very deep, small veins | uranium | new RTGs, reactor. Fits your radiation idea |
| O9 | **Meteoric Iron** (crosshatched metal) | only inside meteors | iron plus nickel | alloys, drill heads, armoured hull |
| O10 | **Iridium Inclusion** | very rare, only in the cores of shower meteors | iridium | endgame parts. A reason to go out after a shower |
| O11 | **Dry Ice** (smoky white) | shadowed canyon floors, deep cold pockets | CO₂ ice | gas feedstock, coolant. Indoors it turns into CO₂ in the room |

## Natural blocks and loose resources

| Code | Block or resource | What it does |
|---|---|---|
| N1 | **Basalt Bedrock Layers** (dark) | breaks up the all-red underground; building stone |
| N2 | **Banded Strata** (3 or 4 colours) | striped layers in canyons and mesas; free decor, and marks where O2 and O5 form |
| N3 | **Dune Sand** (rippled, falls like sand) | dune fields; richer in silica than regolith; leaks air |
| N4 | **Iron Spherules** ("blueberries") | small pebbles on the surface, picked up by hand; a first trickle of iron |
| N5 | **Crystal Cluster** (grows in geodes) | glowing cave decor; occasional rare reason to explore caves |
| N6 | **Dense Ice** | deep, larger ice bodies than permafrost, worth building a pipeline to |
| N7 | **Salt Pan** | cracked flat crust that marks O3 and O6 below |

## Crafted materials and items

| Code | Item | Made from (rough) | Used for |
|---|---|---|---|
| R1 | **Copper Wire** | copper | coils, circuits — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |
| R2 | **Silicon Wafer** | silica | circuits, solar — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |
| R3 | **Redstone Dust** (vanilla, new recipe) | copper + silica | all vanilla redstone — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |
| R4 | **Circuit Board** | wire + wafer | the gate for tier 2 machines — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |
| R5 | **Motor** | wire + iron | pumps, drills, sweepers, doors — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |
| R6 | **Polymer Sheet** | crops or algae | seals, soft furnishings, suit upgrades |
| R7 | **Pressure Seal** | polymer + titanium | pressure door, tanks, fluid pipes |
| R8 | **Aluminum Alloy** | aluminum + titanium | rocket and rover parts |
| R9 | **Oxygen Candle** | perchlorate + iron | one-use: burns for a burst of room air in an emergency |
| R10 | **Methane Canister** | from the Sabatier Reactor (M10) | backup fuel, rocket fuel |
| R11 | **Fertilizer** | sulfur + gypsum + plant waste | faster dome crops |
| R12 | **Ore Scanner** (handheld) | circuit board + titanium | pings the direction of a chosen ore |
| R13 | **Machine Block** (placeable) | 4 iron ingots | the shell every machine is built around. Decided 2026-12-01; see [docs/electronics.md](docs/electronics.md) — **Built** ([MODLOG.md:2325](MODLOG.md#L2325)) |

## Machines

### Water and air

| Code | Machine | What it does | Needs |
|---|---|---|---|
| M1 | **Ice Melter** | turns permafrost or ice into stored water, anywhere, even outside | iron, titanium — **Implemented** ([MODLOG.md:2604](MODLOG.md#L2604)) |
| M2 | **Fluid Pipe** (+ sealed version) | moves water between machines, like ducts and cables do | iron, R7 — **Implemented** ([MODLOG.md:2604](MODLOG.md#L2604)) |
| M3 | **Electrolyzer** | water to oxygen and hydrogen; a second way to make air | R4, M1 — **Implemented** ([MODLOG.md:2604](MODLOG.md#L2604)) |
| M4 | **Algae Bioreactor** (glowing green tank) | eats a room's CO₂, returns a little O₂, grows algae; needs water and light or power | glass, M1 — **Implemented** ([MODLOG.md:2604](MODLOG.md#L2604)) |

### Resources

| Code | Machine | What it does | Needs |
|---|---|---|---|
| M5 | **Mining Drill Rig** | slowly pulls ore from deep under it; hungry for power, wears out drill heads | R5, O9 |
| M6 | **Ore Washer** | raw ore in, extra yield plus a chance of silica or perchlorate; uses water | R5, M1 |
| M7 | **Regolith Washer** | regolith to clean soil, with salts as a by-product | M1 |

### Power

| Code | Machine | What it does | Needs |
|---|---|---|---|
| M8 | **Advanced Solar Panel** (tilts with the sun) | more power, longer day | R2, R5 |
| M9 | **Wind Turbine** | weak in calm weather, strong in dust storms: the opposite of solar | R5, R8 or titanium |
| M10 | **Sabatier Reactor** | CO₂ + hydrogen to methane and water; closes the loop with M3 | R4, M3 |
| M11 | **Methane Generator** | big on-demand power; burns room oxygen if run indoors | R10 |
| M12 | **Lithium Capacitor Bank** | the next tier of today's battery (see the rename in issues.md) | O6, R4 |
| M13 | **Fission Reactor** | huge steady power; needs cooling and shielding | O8, O11 |

### Safety and comfort

| Code | Machine | What it does | Needs |
|---|---|---|---|
| M14 | **Weather Station** | warns before storms and meteor showers; redstone output | R4 |
| M15 | **Panel Sweeper** | clears dust off nearby solar panels | R5 |
| M16 | **Meteor Defence Turret** | shoots down meteors in range; big power spikes, so it wants stored power | R4, O10 |
| M17 | **Suit Locker** | stores a suit, refills the tank and slowly repairs it | R4, R7 |
| M18 | **Homing Beacon** | shows the way home through a storm | R4 |

## Decorative blocks

Shape sets mean block, stairs, slab and (for solids) wall.

### Planet stone (cheapest to add: textures and recipes only)

| Code | Block | Notes |
|---|---|---|
| D1 | **Rust Stone shapes** | stairs, slabs, walls for rust stone and rust cobblestone — **Built** ([MODLOG.md:2415](MODLOG.md#L2415)) |
| D2 | **Rust Stone Bricks, Tiles, Pillar, Chiseled** | with shape sets — **Built** ([MODLOG.md:2415](MODLOG.md#L2415)) |
| D3 | **Polished Rust Stone** | smooth, clean |
| D4 | **Sintered Regolith Brick** | heated regolith that **holds air**, an early building block. Loose regolith still leaks — **Built** ([MODLOG.md:2415](MODLOG.md#L2415)) |
| D5 | **Basalt Brick and Polished Basalt** | dark contrast set (from N1) |
| D6 | **Fused Glass** (amber, bubbled) | tinted glass from scorched regolith; matches the crater lore |

### Hull and habitat exterior

| Code | Block | Notes |
|---|---|---|
| D7 | **Ribbed / Riveted Hull Plating** | texture variants with shape sets — **Built** ([MODLOG.md:2415](MODLOG.md#L2415)) |
| D8 | **Painted Hull Panels** (white, grey, orange, blue) | pigments from gypsum, copper, iron |
| D9 | **Hazard Stripe Block and Trim** | airlocks and machine bays |
| D10 | **Reinforced Window** | resists meteor damage better than glass |
| D11 | **Porthole** | round window set in hull plating |
| D12 | **Armoured Hull** | meteor-resistant roofing, from O9 |

### Interior

| Code | Block | Notes |
|---|---|---|
| D13 | **Habitat Wall Panel** (white, from gypsum) | plain, seam and trim versions — **Built** ([MODLOG.md:2415](MODLOG.md#L2415)) |
| D14 | **Deck Plate and Diamond-Tread Floor** | solid floors |
| D15 | **Catwalk Grating and Handrail** | see-through; grating leaks air |
| D16 | **Ceiling Light Panel and Light Strip** | powered, flush-mounted cousins of the habitat lamp |
| D17 | **Decorative Pipes and Conduit** | straight, bend, valve wheel, pressure gauge |
| D18 | **Vent Grille** | thin cosmetic grille |
| D19 | **Furniture** | mess table, stool, bunk, shelf |
| D20 | **Storage Crate and Gas Cylinder Rack** | crate can hold items; rack is decor |
| D21 | **Planter Box and Hydroponic Trough** | for the bio dome |
| D22 | **Wall Signs / Decals** | AIRLOCK, DANGER, O₂, arrows, deck numbers |

### Outdoors

| Code | Block | Notes |
|---|---|---|
| D23 | **Floodlight** | wide, bright, powered |
| D24 | **Path Marker Light** | short post, helps you walk home in a storm |
| D25 | **Antenna Mast and Dish** | base silhouette; could be the body of M18 |
| D26 | **Mission Flag** | claim your crash site |

## Wrench and machine sides

Wrench modes (items, power, gas) and an input/output option for faces: see
[docs/wrench-and-sides.md](docs/wrench-and-sides.md). It needs a gas type that does not exist yet,
which M3, M4, M10 and M11 would also use. — **Built** ([MODLOG.md:2459](MODLOG.md#L2459))

## Suggested first batches

1. **Building pack:** D1, D2, D4, D7, D13. No new systems, big change in how bases look.
2. **Electronics:** O1, O2, R1 to R5. Fixes the redstone gap and gives later machines a gate. Worked out in [docs/electronics.md](docs/electronics.md).
3. **Water and air:** M1, M2, M3, M4. Gives ice a bigger job and builds on the air system.
4. **Reasons to go outside:** O9, O10, O3, M14, R9.

## Open questions

- Real minerals and names (chalcopyrite, pitchblende) or plain ones (copper ore, uranium ore)?
- Use vanilla items where they exist (copper, redstone), or all Red Planet versions?
- Is fluid handling (M2) worth it, or should water machines simply touch each other?
- Should the drill rig (M5) make ore endlessly, or should an area run dry?
