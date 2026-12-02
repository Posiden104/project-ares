# Ideas

These are just ideas I've had while playtesting. Do not implement them unless you ask me first, and only ask about an idea if you are working around stuff that the idea will interact with and you also think it's a good idea.

## Start


## Items

- **[Leonidas_Rex]** **Note from Leonidas: all crafting recipes below are fabricator recipes unless specifically listed as a crafting block recipe.**
- **[Leonidas_Rex]** nutrient bar: food that restores a quarter of hunger but fully satiates. Recipe: 2 bread, 1 apple. — **Implemented** ([MODLOG.md:2187](MODLOG.md#L2187))
- **[Leonidas_Rex]** knife: handheld tool. Recipe: 1 iron ingot or 1 titanium ingot (titanium only doubles durability). Used to collect leaves unbroken from trees, or to collect apples from leaves still on the tree. — **Implemented** ([MODLOG.md:2189](MODLOG.md#L2189))
- **[Leonidas_Rex]** flashlight: handheld tool. Crafting recipe: 1 glass, 1 iron ingot, 1 battery cell. Uses a battery cell over time; when it dies, right click with the flashlight and it automatically consumes a battery cell from your inventory (it just resets the timer, even if used early; no partial cells returned). Medium width beam (maybe 5 blocks wide?), light falls from full to 0 over 10 blocks of length. Toggle with L or right click. — **Implemented** ([MODLOG.md:2195](MODLOG.md#L2195))
- **[Leonidas_Rex]** flashlight space suit helmet: wearable. Recipe: 1 space suit helmet and 2 flashlights. Toggle with L. Same battery timer mechanics, recharged by right clicking with a battery cell in hand while wearing it. Light goes 2x farther in a wider arc (maybe 4 blocks wide from 0-4 blocks from the player, 8 wide from 4-10, 12 wide from 10-20). Upgrade, similar to the o2 bottle on the chestplate. — **Implemented** ([MODLOG.md:2201](MODLOG.md#L2201))
- **[Leonidas_Rex]** raw copper: resource item. Fabricator turns it into 1 copper ingot. — **Implemented** ([MODLOG.md:2250](MODLOG.md#L2250))
- **[Leonidas_Rex]** signal wire: placeable item. Like power cable but carries redstone signal, no length limit. Recipe: 1 copper ingot yields 8 wire in the fabricator. — **Implemented** ([MODLOG.md:2252](MODLOG.md#L2252))
- **[Leonidas_Rex]** bonemeal recipe: any sapling, crop, seed or food item placed in the recycler combines at rates of 4, 8, 12, 6 respectively into bonemeal. — **Implemented** ([MODLOG.md:2261](MODLOG.md#L2261))
- **[Leonidas_Rex]** maybe a titanium pick (needed for dense stone) and a titanium shovel (for dense regolith, which would wear down an iron shovel faster; titanium would just last longer). — **Implemented** ([MODLOG.md:2193](MODLOG.md#L2193), [MODLOG.md:2310](MODLOG.md#L2310))
- **[Leonidas_Rex]** apples: tree leaves have a 10% chance to bear apples on initial tree growth, taking 3 in-game day/night cycles to grow, yielding 2 apples per leaf block. **Won't do** per owner: regular apple mechanics are fine for now.

- **[Leonidas_Rex]** ability to create a rover, or maybe to start with one in a back compartment of the ship you landed in, but will need to have power generation figured out to use sustainably. **Your decision (2026-11-30):** skip the rover for now. It comes much later.

## Blocks

- **[Leonidas_Rex]** Pneumatic Door: door. On use or redstone signal, slides left into the 2 blocks it is placed next to. Recipe: 2 hull frames, 1 power cable. Operation makes an electrical but smooth whoosh. — **Implemented** ([MODLOG.md:2238](MODLOG.md#L2238))
- **[Leonidas_Rex]** Pneumatic Viewport: door. Same as the Pneumatic Door, with a little viewing window in the center of the top half. Recipe: 2 hull frames, 1 power cable, 1 glass. Same whoosh sound. — **Implemented** ([MODLOG.md:2238](MODLOG.md#L2238))
- **[Leonidas_Rex]** palm reader: placeable. Like the air monitor, but right click gives a temporary redstone signal (a sci-fi reskinned button). Recipe: 1 glass, 1 iron ingot, 1 power cable. — **Implemented** ([MODLOG.md:2248](MODLOG.md#L2248))
- **[Leonidas_Rex]** copper ore: resource block, like hematite and ilenium ore but with copper colored nodules. Any pickaxe yields 1 raw copper. — **Implemented** ([MODLOG.md:2250](MODLOG.md#L2250))
- **[Leonidas_Rex]** sealed signal wire: placeable. Like sealed power cable but carries redstone signal; prevents depressurization. Recipe: 1 signal wire + 1 hull plating, makes 2x the block. — **Implemented** ([MODLOG.md:2256](MODLOG.md#L2256))
- **[Leonidas_Rex]** loose regolith: placeable, behaves exactly like vanilla sand but looks like a slightly lighter, looser regolith. Single blocks have a 5% chance to replace regolith at initial world gen; also generates in "chunks" of 8-128 blocks within the surface level (2% chance?). — **Implemented** ([MODLOG.md:2258](MODLOG.md#L2258))
- **[Leonidas_Rex]** supply locker recipe (currently has none). — **Implemented** ([MODLOG.md:2247](MODLOG.md#L2247))
- **[Leonidas_Rex]** maybe dense stone for block variety, requiring a titanium pick to mine; maybe dense regolith as well (see Items). — **Implemented** ([MODLOG.md:2310](MODLOG.md#L2310))
- **[Leonidas_Rex]** solar panel scaffold block. Placing solar panels directly on regolith should increase how fast they get dusty; the scaffold avoids that. — **Implemented** ([MODLOG.md:2212](MODLOG.md#L2212))
- **[Leonidas_Rex]** airlock light panel controller: pressing it switches the airlock's control area between pressurized and non pressurized over a few seconds. Players need one on either side of the airlock room. — **Implemented** ([MODLOG.md:2217](MODLOG.md#L2217))
- **[Leonidas_Rex]** supply lockers on the "input" side of a fabricator or recycler should let the machine see and use their items directly (a fabricator shows all recipes whose ingredients are in the connected locker even if the fabricator itself is empty). Fabricator output should overflow into a supply locker connected to an output configured side. Allow interacting with the supply locker from inside the fabricator. — **Implemented** ([MODLOG.md:2225](MODLOG.md#L2225))


## Environment/survival

- **[Leonidas_Rex]** night and dust storms should reduce light level. Night very dark, dust storm less so but still dark. Venturing out safely would need glowsticks, a flashlight, or the flashlight helmet. — **Implemented** ([MODLOG.md:2209](MODLOG.md#L2209))
- **[Leonidas_Rex]** solar panels in a sealed room under a glass roof: slightly reduced effectiveness but no dust factor. Depressurizing the room immediately changes the state to full dust coverage. — **Implemented** ([MODLOG.md:2212](MODLOG.md#L2212))
- **[Leonidas_Rex]** if a room becomes unsealed, any crops/trees inside should be killed. (Related to the 40% o2 idea below.) — **Implemented** ([MODLOG.md:2233](MODLOG.md#L2233))
- **[Leonidas_Rex]** opening the air vent should create an "air stream" particle effect, and maybe a small one block knockback if the player is directly in front of it, when opened from a pressurized room into a non-pressurized one. — **Implemented** ([MODLOG.md:2163](MODLOG.md#L2163))
- **[Leonidas_Rex]** sand/pebbles hitting glass sound effect while outside in a dust storm (constant while outside; keep the tink noise on each suit damage). Also play it in a sealed room within 3 blocks of a glass block on the room's external barrier, at half volume or muffled. — **Implemented** ([MODLOG.md:2244](MODLOG.md#L2244))
- **[Leonidas_Rex]** "Rocks" scattered around the surface: 10-50 block conglomerations of random shape made of rust stone, maybe with a rare chance of minerals inside or part of it. — **Implemented** ([MODLOG.md:2086](MODLOG.md#L2086))
- **[Leonidas_Rex]** more stars, milky way streaks, stellar gas clouds, an asteroid belt etc. in the night sky for ambiance. **On hold:** he hasn't seen the new stars yet.

- plants should die instantly below 40% o2 pressure. logs are untouched, but leaves die. root veg (potato, carrot) get harvested instantly and are placed on the ground, you better go collect them before they despawn! — **Implemented** ([MODLOG.md:2233](MODLOG.md#L2233))

## Power
