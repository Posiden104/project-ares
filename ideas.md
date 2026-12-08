# Ideas

These are just ideas I've had while playtesting. Do not implement them unless you ask me first, and only ask about an idea if you are working around stuff that the idea will interact with and you also think it's a good idea.

## Mine 

### Start

### Items

- i think there needs to be some kind of tech fabric. it would be used in creating new space suit pieces — **Implemented** ([MODLOG.md:3321](MODLOG.md#L3321))
- there needs to be multiple tiers of armor plating for the suit upgrades so it can become at least as strong as netherite armor with a single upgrade, maybe even 1 tier above that. dont call them "diamond armor plating" or "netherite armor plating" though. make it more scifi sounding — **Implemented** ([MODLOG.md:3322](MODLOG.md#L3322))

### Blocks

- there needs to be a multi-block vehicle hangar, it can be used to store the rover and its also where the rover is crafted. it needs to be pretty big, and able to walk and drive inside, it needs to have an inventory so it can hold the rover parts. it needs to have a button to "build rover" and have animations of the rover being built. Any solar panels on the roof would feed it power directly — **Implemented** ([MODLOG.md:3355](MODLOG.md#L3355))
- airlock controllers should be able to be linked to a specific airtank if theres a path for the air to enter/exit the airlock to that tank. and they should also be able to be linked to the top of any block, that is where the airlock controller should consider the inside of the airlock to be. — **Implemented** ([MODLOG.md:3395](MODLOG.md#L3395))
- Airlock controllers should be made in pairs — **Implemented** ([MODLOG.md:3400](MODLOG.md#L3400))

### Environment/survival

### Power

## Claude

Unbuilt ideas and open questions from Claude's designs, one section per topic. What was built, and why, is in MODLOG.md. Same rule as above: nothing here gets built without asking first.

### Electronics

- Machines the copper and silica tier was meant to unlock, still unbuilt: **Ore Scanner** (R12), **Weather Station** (M14) and **Panel Sweeper** (M15). The Advanced Solar Panel (M8) and Drill Rig (M5) are already in the owner's Blocks list above. Each one would take a Machine Block, like every machine. — **Implemented** ([MODLOG.md:3675](MODLOG.md#L3675))
- Machine Block: the 80-tick recipe time and the bolted-casing look were guesses and haven't been reviewed. — **Decided** (owner, 2026-12-07): keep the recipe, time and look as they are.

### Tier 2 machines

- Recipes only tier 2 can make. Fabricating recipes would need a `tier` field, and only the Precision Assembler would make tier 2 items. This ties in with the owner's recipe-rework idea above. — **Implemented** ([MODLOG.md:3272](MODLOG.md#L3272))
- Coolants other than water.
- A heat model, where a machine without coolant runs slower instead of stopping.
- A coolant gauge in the Assembler and Mill screens. Right now the level only shows in the Jade and WTHIT tooltips. — **Implemented** ([MODLOG.md:3346](MODLOG.md#L3346))
- Drill rig follow-ups: Jade and WTHIT tooltips (depth, status), and whether it should need air or coolant like the assembler and mill. Right now it needs only power. It also leaves an open shaft; a ladder or a cap block could close it. — **Implemented** ([MODLOG.md:3403](MODLOG.md#L3403)) (the tooltips; whether it needs air or coolant, and closing the shaft, are still open) — **Decided** (owner, 2026-12-07): no air needed. Coolant is optional: piped water makes it dig faster, and without it it still runs at today's speed. — **Implemented** ([MODLOG.md:3471](MODLOG.md#L3471))
- Suit workbench: the piece on the rack isn't drawn on the bench (the rack isn't synced to the client). Should fitting need a pressurized room, like the other tier 2 machines? — **Implemented** ([MODLOG.md:3404](MODLOG.md#L3404)) (the piece is drawn; whether fitting needs a pressurized room is still open) — **Decided** (owner, 2026-12-07): fitting an upgrade needs a pressurized room, like the other tier 2 machines. — **Implemented** ([MODLOG.md:3477](MODLOG.md#L3477))
- Recycler: it still has no motor in its recipe, so it stays the early way to get iron. Decide whether it should need one. — **Decided** (owner, 2026-12-07): the recycler stops needing power. It gets a crank on top that the player turns by right-clicking, and each turn makes it work. A new **motor block**, which needs power, can be placed on top in place of the crank, so it runs by itself as it does today. — **Implemented** ([MODLOG.md:3450](MODLOG.md#L3450))

### Suit upgrades

- More upgrades that could fit the three slots: a jump jet for the boots, a heads-up compass or map for the helmet, a suit heater for cold nights, a magnetic pickup for the chest. — **Implemented** ([MODLOG.md:3695](MODLOG.md#L3695)) (the jump jet, the compass and the magnetic pickup; the suit heater is still open, because nothing on the planet is cold yet)
- The air analyzer reads 0% outdoors, because the air model only covers rooms. It could read the planet's own thin CO₂ air outside. — **Implemented** ([MODLOG.md:3406](MODLOG.md#L3406))
- Upgrade balance hasn't been played: the 4,000 FE fitting cost, the rebreather's 25%, servo +20% speed, plating +2 armor.

### Water and air machines

- Should the bioreactor's algae be used for anything besides food, such as a fertiliser or a bio-fuel? — **Decided** (owner, 2026-12-07): yes, all three: a fertiliser (like bone meal, for the bio dome), a bio-fuel (burned for power or made into methane), and a crafting material (bioplastic or fabric, for example in tech fabric or seals). — **Implemented** ([MODLOG.md:3485](MODLOG.md#L3485))
- Is three people's worth of CO₂ the right size for one bioreactor, or should a base need several? — **Decided** (owner, 2026-12-07): scale it with light and power: daylight alone cleans one person's worth, and grow lights given more power raise it to three. — **Implemented** ([MODLOG.md:3480](MODLOG.md#L3480))
- The electrolyzer makes air with no CO₂. Should it be slower than the oxygen generator so the generator still has a reason to exist, or is needing a water supply enough? — **Decided** (owner, 2026-12-07): leave both as they are. Needing a water supply is enough of a difference.

### Gas and fluids

The gas system is built, but nothing makes methane yet, and hydrogen has no use yet.

- **Sabatier reactor** (M10): hydrogen and CO₂ in, methane and water out. — **Implemented** ([MODLOG.md:3407](MODLOG.md#L3407))
- **Methane generator** (M11): burns methane for power. — **Implemented** ([MODLOG.md:3414](MODLOG.md#L3414))
- More fluid types, such as brine. Only water exists today.
- The capacity of hydrogen and methane tanks (100, a quarter of air's 400) is a placeholder until those two machines show how much a base needs.
- Sabatier and methane balance is unplayed: 0.01 CO₂ a tick, the sky intake at the same rate as rooms, 1,500 FE per methane against about 2,200 to make it. A methane generator touching the reactor also powers it, which is fine but may surprise.
- The Sabatier reactor's faces are fixed (hydrogen back, methane top). The electrolyzer has wrench-set faces; the reactor could too.
- Methane as rover fuel (the fuel-cell idea under Rover) would give it a use beyond the generator. — **Implemented** ([MODLOG.md:3764](MODLOG.md#L3764))

### Oxygen and rooms

- **Pressure door:** a door that won't open until the air pressure on both sides is close to equal, as a reward for building proper airlocks. The Ship Door is called a pressure door, but it opens like any door. — **Implemented** ([MODLOG.md:3465](MODLOG.md#L3465))
- **Plants:** crops slowly turn CO₂ back into breathable air, so the bio dome becomes part of life support. A dome would need many plants to support one player. The algae bioreactor already does this, but crops don't. — **Implemented** ([MODLOG.md:3701](MODLOG.md#L3701))
- Balance still to settle: generator output, duct flow, tank capacity, pumping power, the decompression pull, filter life, and how room air compares with suit tank air.
- Progression: when scrubbers, filters, monitors, ducts and tanks become craftable, relative to each other.
- **Airlock door links:** a linked door only opens itself at the end of a cycle. It isn't held shut while the airlock cycles, and nothing on the door shows which controller it belongs to except the lines a config-mode wrench draws. Locking linked doors mid-cycle would make them the pressure door above. — **Decided** (owner, 2026-12-07): leave linked doors as they are, and build the pressure door as its own block. — **Implemented** ([MODLOG.md:3465](MODLOG.md#L3465))
- **Leak tracer:** it finds the nearest opening to the sky only. A room open into a big cave, which isn't sky, reads as "too big to trace".

### Crashed ship

- **Emergency oxygen tank:** it has no gauge and doesn't use a shared oxygen-source API. The spec wanted a synced countdown shown on the block.
- Should one emergency tank serve several rooms, or only its own room? — **Decided** (owner, 2026-12-07): its own room only. Ducts and supply vents carry air further.
- **Wrecked seat:** it's a plain box. The spec had a tilted model with an angled hitbox, and sitting on it with right-click.
- **Torn hull plating:** it's a full cube with a see-through texture. The spec had a jagged shape and a `facing` state. This is polish only.
- What an airlock is mechanically, beyond closed doors sealing and open ones not.

### Rover

- **Craft or find** (decision 3, still open):
  - Find it: the player starts with a rover that crashed apart from the ship, with a beacon on it. Fetching it is the first expedition.
  - Craft it: four parts made in the fabricator and combined into a rover kit: a chassis (hull frames, titanium ingots), four wheels (a titanium ingot, iron and a motor each), a battery pack (battery cells, copper wire) and a control console (circuit boards, glass, a lamp).
  - Both routes could exist. Until one is chosen the rover has no recipe. — **Decided** (owner, 2026-12-07): no crashed rover to find. The hangar is the only way to get one, and it takes the four made parts (chassis, wheels, battery pack, control console) instead of raw materials. — **Implemented** ([MODLOG.md:3491](MODLOG.md#L3491))
  - The vehicle hangar now builds rovers from raw materials (titanium, hull frames, motors, battery cells, wire, circuit boards, glass). The four part items above could become what the hangar takes instead. — **Implemented** ([MODLOG.md:3491](MODLOG.md#L3491))
- A broken-rover variant, dropped when a meteor wrecks it. Item icons for the kit and parts, if crafting is chosen. — **Implemented** ([MODLOG.md:3769](MODLOG.md#L3769))
- A pushable rover when the battery is flat, and recharging in the field from battery cells carried as cargo.
- Roof solar panel: a slow trickle charge that gets dusty, like ground panels. — **Implemented** ([MODLOG.md:3763](MODLOG.md#L3763))
- Fuel-cell power from hydrogen or methane tanks, for long range. — **Implemented** ([MODLOG.md:3764](MODLOG.md#L3764))
- A trailer for more cargo, or a towed mining drill. — **Implemented** ([MODLOG.md:3770](MODLOG.md#L3770))
- Aluminum parts, once bauxite exists (content-ideas O7, R8): a lighter, faster rover. — **Implemented** ([MODLOG.md:3766](MODLOG.md#L3766))
- **Pressurised rover:** — **Implemented** ([MODLOG.md:3537](MODLOG.md#L3537))
  - Its cabin is a real room: storm shelter, a bunk you can respawn at, and a place to take your suit off. It can carry someone with a broken suit. — **Implemented** ([MODLOG.md:3537](MODLOG.md#L3537))
  - Against the open rover: 2× walking speed, 45 FE a block, a 240,000 FE battery, a 3×4 body. — **Implemented** ([MODLOG.md:3537](MODLOG.md#L3537))
  - Recipe after the open rover, needing hab glass, an airlock door and a bunk. — **Implemented** ([MODLOG.md:3568](MODLOG.md#L3568))
  - Open question: are storm shelter and the bunk enough reason to have it? — **Decided** (owner, 2026-12-07): yes, build it as designed.
- **Build-your-own rover** (owner, 2026-12-07): "a standard rover and one that the player could build themselves however they want, as long as it had a seat, steering wheel, 4 wheels, motor, etc." — **Implemented** ([MODLOG.md:3607](MODLOG.md#L3607))
  - Blocks: a Rover Seat, a Steering Wheel, a Rover Wheel block (one per corner), and the motor and battery as blocks (or the Motor Drive and Battery). The frame is any ordinary blocks: hull plating, glass, lamps, chests. — **Implemented** ([MODLOG.md:3612](MODLOG.md#L3612))
  - Building: place the blocks on the ground in any shape. Use a wrench on the steering wheel to assemble. It walks the connected blocks (a size cap, about 9×9×5), checks for at least one seat with a steering wheel in front of it, 4 wheels on the bottom layer, a motor and a battery, and says what's missing if not. — **Implemented** ([MODLOG.md:3620](MODLOG.md#L3620))
  - Assembled, the blocks become one vehicle entity that draws them as they were built (like a moving structure) and drives like the rover. Its speed comes from the motors against the weight (block count). Its range comes from the batteries. Chests become its cargo and lamps its headlights. — **Implemented** ([MODLOG.md:3624](MODLOG.md#L3624))
  - Wrench the steering wheel again while it's parked to turn it back into blocks where it stands, so it can be changed. — **Implemented** ([MODLOG.md:3637](MODLOG.md#L3637))
  - Open questions: whether a closed shape made of sealed blocks counts as a pressurised cabin, like a room; whether it can climb 2-block steps like the rover; and how collisions work, since an entity's hitbox is one box. It could use its widest extent, or get multi-part hitboxes. — **Decided** (owner, 2026-12-08):
    - Cabin: a sealed shape counts as a pressurised cabin, checked with the room seal test at assembly. It needs an air tank inside; a bunk inside makes it a respawn point. — **Implemented** ([MODLOG.md:3634](MODLOG.md#L3634))
    - Steps: wheel size sets step height. Small Rover Wheels climb 1 block, large ones 2. The factory open rover drops to 1-block steps; the pressurised rover keeps 2. — **Implemented** ([MODLOG.md:3648](MODLOG.md#L3648))
    - Collisions: multi-part hitboxes, one per block, layered over a single movement box, so it can switch back to one box easily. — **Implemented** ([MODLOG.md:3643](MODLOG.md#L3643))
  - This is a large piece of work (the moving-structure renderer and assembly), so it should be a separate step after the pressurised rover.
- **Hangar:**
  - The bay is a fixed 5×8×3 in front of the controller, and nothing shows it in the world. Show its outline while the hangar's screen is open, or with a config-mode wrench. — **Implemented** ([MODLOG.md:3405](MODLOG.md#L3405)) (the outline, while a wrench is held)
  - Bigger bays, or a bay that sizes itself to the room, for the pressurised rover or a trailer. — **Implemented** ([MODLOG.md:3775](MODLOG.md#L3775))
  - A hangar door block the controller opens for Deploy would let the bay be a sealed, pressurised garage. — **Implemented** ([MODLOG.md:3776](MODLOG.md#L3776))
- **After the rover upgrades** (2026-12-08):
  - A towed mining drill for the trailer hitch. Only the cargo trailer was built.
  - Built rovers take no upgrades: a fuel-cell block for the frame would give them the long-range option too.
  - The hangar can store rovers but not trailers. A trailer could go in its own slot, or be picked up with the rover.
  - Repair is instant. It could take time and power like a build, or need more parts the worse the wreck.
  - The trailer steers by aiming at a point behind the hitch. Reversing and tight turns were not tested; a proper pivot model at the hitch may be needed.
  - Bauxite generates only in the red plains' rust stone. Check how common it feels before adding it to other biomes.
- **Hangar remote follow-ups** (2026-12-08):
  - The hangar screen could show the bay's pressure and the tanks' air, and have its own pump-down and fill buttons.
  - A factory rover (open or pressurised) has nowhere to put a remote panel; it relies on a remote in hand. A dash slot or an upgrade could carry one.
  - The door shuts itself 3 seconds after it was last needed, so leaving the bay full of air needs a second press once you're inside. A "fill when shut" setting on the controller could do it by itself.
  - A pressurised rover could dock in a full bay and let its crew out without suits.
- **Display panel follow-ups** (2026-12-08):
  - More readings from Red Planet's own machines: a machine's progress, the fabricator's queue, the hangar bay's pressure, a drill rig's depth, the weather station's forecast.
  - Sums across blocks (all batteries' charge together), and a line that compares a reading with a number and lights a colour, or gives a redstone signal like the air monitor.
  - Breaking a screen's top-left panel loses its setup: the next master starts empty. It could hand the setup on instead.
  - Draw the links while a config wrench is held, as the airlock controller's are.
  - Big text for a single line on a big screen, and a graph of a reading over time.

### Prefabs

- Show the building's ghost while the kit is still in hand, before placing it.
- Load the kit from hoppers or conveyors. Today it's loaded by hand only.
- The kit could draw power for each block it places, or need a fabricator nearby. — **Decided** (owner, 2026-12-07): keep it free: the blocks are the cost.
- The owner's own buildings, to replace the placeholder Survey Hut, and a Survival Manual page once real buildings ship.
- The client forgets prefab bills on logout from `WrenchOverlay`'s logout handler. Move it to a client event class of its own if more client caches appear.