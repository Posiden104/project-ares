# Ideas

These are just ideas I've had while playtesting. Do not implement them unless you ask me first, and only ask about an idea if you are working around stuff that the idea will interact with and you also think it's a good idea.

## Mine 

### Start

### Items

- rework the whole space suit system. each piece of the suit has multiple upgrades that can be installed. the upgrades are installed at a suit workbench, a new T2 "workbench" type block. it should be 2x1 like the fab. it needs power, but no water. upgrades should be the lights for the helmet, double slots for o2 tanks for the chest piece, gravity boots for the boots (makes gravity normal). and any other upgrades you think would be cool or useful.
- look at all the items and re-work their recipies. some should be craftable normally, some only in the t1 fab, and some in the t2 precision assembler. consider how each item might be composed in real life when thinking about the recipies. You can create a few intermediate crafting "components" (like the motor) if they either are used in multiple crafts, or if they are completely integral to how the item would work (for example: a solar tracker cant work without a motor)


### Blocks

- T2 solar
- drill rig

### Environment/survival

### Power


## Claude

Unbuilt ideas and open questions from Claude's design docs in `docs/`. The docs still hold the decisions and what was built; new ideas go here, not in the docs. Same rule as above: nothing here gets built without asking first.

### Electronics

From [docs/electronics.md](docs/electronics.md).

- Machines the copper and silica tier was meant to unlock, still unbuilt: **Ore Scanner** (R12), **Weather Station** (M14) and **Panel Sweeper** (M15). The Advanced Solar Panel (M8) and Drill Rig (M5) are already in the owner's Blocks list above. Each one would take a Machine Block, like every machine.
- Machine Block: the 80-tick recipe time and the bolted-casing look were guesses and haven't been reviewed.

### Tier 2 machines

From [docs/tier2-machines.md](docs/tier2-machines.md).

- Recipes only tier 2 can make. Fabricating recipes would need a `tier` field, and only the Precision Assembler would make tier 2 items. This ties in with the owner's recipe-rework idea above.
- Coolants other than water.
- A heat model, where a machine without coolant runs slower instead of stopping.
- A coolant gauge in the Assembler and Mill screens. Right now the level only shows in the Jade and WTHIT tooltips.

### Water and air machines

From [docs/water-and-air.md](docs/water-and-air.md).

- Should the bioreactor's algae be used for anything besides food, such as a fertiliser or a bio-fuel?
- Is three people's worth of CO₂ the right size for one bioreactor, or should a base need several?
- The electrolyzer makes air with no CO₂. Should it be slower than the oxygen generator so the generator still has a reason to exist, or is needing a water supply enough?

### Gas and fluids

From [docs/gas-system.md](docs/gas-system.md). The gas system is built, but nothing makes methane yet, and hydrogen has no use yet.

- **Sabatier reactor** (M10): hydrogen and CO₂ in, methane and water out.
- **Methane generator** (M11): burns methane for power.
- More fluid types, such as brine. Only water exists today.
- The capacity of hydrogen and methane tanks (100, a quarter of air's 400) is a placeholder until those two machines show how much a base needs.

### Oxygen and rooms

From [docs/oxygen-rework.md](docs/oxygen-rework.md).

- **Pressure door:** a door that won't open until the air pressure on both sides is close to equal, as a reward for building proper airlocks. The Ship Door is called a pressure door, but it opens like any door.
- **Plants:** crops slowly turn CO₂ back into breathable air, so the bio dome becomes part of life support. A dome would need many plants to support one player. The algae bioreactor already does this, but crops don't.
- Balance still to settle: generator output, duct flow, tank capacity, pumping power, the decompression pull, filter life, and how room air compares with suit tank air.
- Progression: when scrubbers, filters, monitors, ducts and tanks become craftable, relative to each other.

### Crashed ship

From [docs/crashed-ship-blocks.md](docs/crashed-ship-blocks.md).

- **Emergency oxygen tank:** it has no gauge and doesn't use a shared oxygen-source API. The spec wanted a synced countdown shown on the block.
- Should one emergency tank serve several rooms, or only its own room?
- **Wrecked seat:** it's a plain box. The spec had a tilted model with an angled hitbox, and sitting on it with right-click.
- **Torn hull plating:** it's a full cube with a see-through texture. The spec had a jagged shape and a `facing` state. This is polish only.
- What an airlock is mechanically, beyond closed doors sealing and open ones not.

### Rover

From [docs/rover.md](docs/rover.md).

- **Craft or find** (decision 3, still open):
  - Find it: the player starts with a rover that crashed apart from the ship, with a beacon on it. Fetching it is the first expedition.
  - Craft it: chassis, four wheels, battery pack and control console made in the fabricator, combined into a rover kit.
  - Both routes could exist. Until one is chosen the rover has no recipe.
- A broken-rover variant, dropped when a meteor wrecks it. Item icons for the kit and parts, if crafting is chosen.
- A pushable rover when the battery is flat, and recharging in the field from battery cells carried as cargo.
- Roof solar panel: a slow trickle charge that gets dusty, like ground panels.
- Fuel-cell power from hydrogen or methane tanks, for long range.
- A trailer for more cargo, or a towed mining drill.
- Aluminum parts, once bauxite exists (content-ideas O7, R8): a lighter, faster rover.
- **Pressurised rover:**
  - Its cabin is a real room: storm shelter, a bunk you can respawn at, and a place to take your suit off. It can carry someone with a broken suit.
  - Against the open rover: 2× walking speed, 45 FE a block, a 240,000 FE battery, a 3×4 body.
  - Recipe after the open rover, needing hab glass, an airlock door and a bunk.
  - Open question: are storm shelter and the bunk enough reason to have it?

### Prefabs

From [docs/prefabs.md](docs/prefabs.md).

- Show the building's ghost while the kit is still in hand, before placing it.
- Load the kit from hoppers or conveyors. Today it's loaded by hand only.
- The kit could draw power for each block it places, or need a fabricator nearby.
- The owner's own buildings, to replace the placeholder Survey Hut, and a Survival Manual page once real buildings ship.