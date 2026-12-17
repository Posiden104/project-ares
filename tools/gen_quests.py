"""Writes the Project Ares modpack's FTB Quests book into modpack/config/ftbquests/quests.

The quests live here as data, and this script is their source: run it after changing them, and the
Gradle dev runs copy the result into run/ (the syncQuests task). Edits made in the in-game quest editor
are overwritten on the next run, so copy anything worth keeping back into this file.

Format: FTB Quests 2101.x (quest file version 13). Each quest object gets a 16-digit hex id, here a hash
of its key, so ids stay put when quests are added, moved or reworded and players keep their progress.
Text goes in lang/en_us.snbt under "<type>.<id>.<field>", where FTB Quests 2101 looks for it.

Most quests are tied to the mod's advancements (data/RedPlanetAdvancements.java), so a quest ticks the
moment its advancement does. The rest ask for an item (detected, never taken) or a checkmark.

Usage: python tools/gen_quests.py
"""

import hashlib
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "modpack" / "config" / "ftbquests" / "quests"


# --- ids ------------------------------------------------------------------------------------------

def qid(key):
    """A stable id for a quest object: the first 8 bytes of a SHA-1 of its key, top bit clear, never 0 or 1."""
    n = int.from_bytes(hashlib.sha1(key.encode("utf-8")).digest()[:8], "big") & 0x7FFF_FFFF_FFFF_FFFF
    return f"{max(n, 2):016X}"


# --- quest data -----------------------------------------------------------------------------------

def adv(name):
    """Done when the player has the advancement redplanet:<name>."""
    return {"type": "advancement", "advancement": f"redplanet:{name}", "criterion": ""}


def item(item_id, count=1):
    """Done when the player carries the item. Not taken: the pack sets default_consume_items false."""
    if ":" not in item_id:
        item_id = "redplanet:" + item_id
    return {"type": "item", "item": item_id, "count": count}


def check():
    """Ticked by the player, for things no advancement or item can see."""
    return {"type": "checkmark"}


def give(item_id, count=1):
    if ":" not in item_id:
        item_id = "redplanet:" + item_id
    return {"type": "item", "item": item_id, "count": count}


def xp(amount):
    return {"type": "xp", "xp": amount}


def quest(key, x, y, title, subtitle, desc, tasks, deps=(), icon=None, rewards=(), shape=None, size=None,
          optional=False):
    return dict(key=key, x=x, y=y, title=title, subtitle=subtitle, desc=desc, tasks=tasks, deps=list(deps),
                icon=icon, rewards=list(rewards), shape=shape, size=size, optional=optional)


# Chapters in book order. Each quest's key is "<chapter>/<name>"; deps name quests by that key, so a
# quest can depend on one in an earlier chapter. Keep keys unchanged once shipped: they are the ids.
CHAPTERS = [
    # The book first opens on this chapter looking at 0, 0, so its quests are centred there to fit a small
    # window; the other chapters are centred on their own quests whenever they are picked.
    dict(name="crash_site", title="Crash Site", subtitle="Air first, then power, then everything else.",
         icon="space_suit_helmet", quests=[
        quest("alive", -3, 0, "Alive", "The ship came down hard, and you lived.",
              ["The Survival Manual in the supply locker covers all of this in more detail. Read it.",
               "",
               "The wide bar left of your screen is your suit tank. It is draining."],
              [adv("root")], icon="space_suit_helmet", shape="gear", size=1.5),
        quest("black_box", -5, -1.5, "Last Words", "Read the ship's black box.",
              ["The Black Box Recorder on the bridge says what happened to the ship."],
              [adv("crash_log")], deps=["alive"], optional=True),
        quest("helmet", -1, 0, "Patch Job", "Fix the cracked helmet.",
              ["A cracked helmet drains the tank twice as fast: about two minutes of air.",
               "",
               "Hold the Suit Repair Kit from the locker and use it while wearing the suit."],
              [adv("suit_repaired")], deps=["alive"], icon="suit_repair_kit"),
        quest("seal", 1, -1.5, "Seal the Ship", "Two holes let the air out.",
              ["The cracked viewport pane at the front, and the torn plating in the utility room's back wall.",
               "",
               "Mine them out and put Hull Plating in their place. Regolith and cobble leak, so lay a floor too."],
              [item("hull_plating", 2)], deps=["helmet"]),
        quest("rtg", 1, 1.5, "Wake the RTG", "The generator has no power.",
              ["Through the viewport door at the back is the utility room. The oxygen generator is in its wall,"
               " but the RTG under it died in the crash.",
               "",
               "Use the Wrench on it."],
              [adv("rtg_repaired")], deps=["helmet"], icon="rtg"),
        quest("room_air", 3, 0, "Breathing Room", "Fill a sealed room with air.",
              ["A sealed room holds no air until a running Oxygen Generator in its wall fills it."
               " Bigger rooms fill slower.",
               "",
               "Below 70% the air is thin; below 40% it is like outside. The Air Monitor by the door shows it."],
              [adv("room_air")], deps=["seal", "rtg"], icon="oxygen_generator", shape="hexagon", size=1.5,
              rewards=[give("co2_filter")]),
        quest("refill", 5, -1.5, "Topping Up", "The suit tank never refills by itself.",
              ["Use the generator with an empty hand. Move your suit tank into one of its four tank slots,"
               " let it fill, then put it back in the suit slot.",
               "",
               "Tick this off once you've done it."],
              [check()], deps=["room_air"], icon="oxygen_generator"),
        quest("spare_tank", 5, 0, "Spare Air", "Carry a second tank.",
              ["Spare O₂ Tanks (4 iron, 1 glass) come out empty. Fill them at the generator before a long trip"
               " outside. Use one in your hand to swap it into your suit."],
              [adv("spare_tank")], deps=["room_air"], icon="oxygen_tank"),
        quest("filter", 5, 1.5, "Fresh Filter", "Breathing fills a room with CO₂.",
              ["Alone in the cabin it takes about a day to matter. The CO₂ Scrubber beside the RTG"
               " cleans it with filters and a little of the RTG's power.",
               "",
               "Use the scrubber with a new filter to fit it. From 4% CO₂ you feel sick; at 8% it hurts."],
              [adv("fresh_filter")], deps=["room_air"], icon="co2_filter"),
    ]),
    dict(name="workshop", title="Workshop", subtitle="A furnace, a workbench and a source of iron.",
         icon="fabricator", quests=[
        quest("lever", 0, 0, "Spare Power", "The RTG makes exactly what the generator uses.",
              ["10 FE a tick, forever. To run anything else, pull the lever above the generator: it stops,"
               " and the RTG's power goes to your machines.",
               "",
               "Rooms keep their air with the generator off, but nothing tops them up. Watch the monitor."],
              [check()], deps=["crash_site/room_air"], icon="minecraft:lever"),
        quest("fabricator", 2, 0, "The Fabricator", "Your furnace and workshop.",
              ["Place it on the floor in front of the RTG, touching it, so it can draw power.",
               "",
               "Put materials in its grid and it lists what they can make. Click a recipe to queue one;"
               " shift-click queues as many as you can pay for."],
              [adv("fabricator")], deps=["lever"], icon="fabricator", shape="gear", size=1.5),
        quest("iron", 4, -1, "Iron", "Raw iron into ingots.",
              ["Hematite ore: grey nodules with a red streak, in the rust stone. Most common around y 40.",
               "",
               "The glowing impact slag around the crater gives raw iron quickest."],
              [adv("iron")], deps=["fabricator"], icon="minecraft:iron_ingot"),
        quest("recycler", 4, 1, "Never Run Out", "Grind rock into iron.",
              ["The Recycler grinds rock into raw iron: 4 impact slag, 32 rust cobblestone, 64 scorched regolith"
               " or 128 regolith a raw iron.",
               "",
               "Turn the crank on its top, or set a Motor Drive there."],
              [item("recycler")], deps=["fabricator"], optional=True),
        quest("by_hand", 2, 2, "By Hand", "Simple assemblies need no machine.",
              ["Lockers, repair kits, lamps, pneumatic doors, solar frames, airlock controllers, soil and ration"
               " bars come from the crafting grid in your inventory.",
               "",
               "Make a Glow Stick (1 glass, 1 regolith): the nights are dark."],
              [item("glow_stick")], deps=["fabricator"], optional=True),
        quest("titanium", 6, -2, "Titanium", "Black ore with silver flecks.",
              ["Ilmenite ore needs an iron pickaxe. It sits in rust stone anywhere from bedrock up to y 40,"
               " so dig down. The fabricator turns raw titanium into ingots."],
              [adv("titanium")], deps=["iron"], icon="titanium_ingot"),
        quest("copper", 6, 0, "Copper and Silica", "Wire and wafers.",
              ["Chalcopyrite ore: orange-brown nodules in rust stone. Silica: pale seams near the surface and in"
               " canyon walls. Any pickaxe takes both.",
               "",
               "A copper ingot makes 6 copper wire; 2 silica make a silicon wafer."],
              [item("copper_wire"), item("silicon_wafer")], deps=["iron"], icon="copper_wire"),
        quest("circuit", 8, 0, "Circuit Board", "3 wire, a wafer and 1 iron.",
              ["Generators, charge controllers and air monitors all need one."],
              [adv("circuit_board")], deps=["copper"], icon="circuit_board"),
        quest("machine_block", 10, 0, "Machine Block", "Every machine starts as one.",
              ["4 iron in the fabricator."],
              [adv("machine_block")], deps=["circuit"], icon="machine_block", shape="hexagon", size=1.25),
        quest("wrench", 10, 2, "The Wrench", "Four modes and three uses.",
              ["Sneak-use in the air to pick a mode: items (blue), power (yellow), gas (green) or fluids (aqua).",
               "",
               "Use it on a machine's face to set that face: input, output, both or disconnected. On a duct or"
               " pipe it cuts or joins. Sneak-use a machine to pick it up, power and settings kept."],
              [check()], deps=["machine_block"], icon="wrench"),
        quest("display", 12, 1, "Display Panel", "Readings from your blocks.",
              ["Energy, items, fluid, gas, air, redstone. Put the wrench in config mode, use it on the panel, then"
               " on each block. Panels filling a rectangle join into one big screen."],
              [adv("display_panel")], deps=["machine_block"], icon="display_panel", optional=True),
    ]),
    dict(name="power", title="Power", subtitle="Sunlight by day, stored charge by night.",
         icon="solar_panel", quests=[
        quest("solar", 0, 0, "Solar", "Up to 8 FE a tick at midday.",
              ["A Basic Solar Panel (2 glass, 1 iron, 1 silica) needs open sky, and makes nothing at night."
               " Panels that touch share their power.",
               "",
               "Two beside the RTG run the generator and the fabricator together by day."],
              [adv("solar_panel")], deps=["workshop/fabricator"], icon="solar_panel", shape="gear", size=1.5),
        quest("cable", 2, -1.5, "Copper Cable", "4000 FE a tick.",
              ["2 copper wire and a silica make 4. Iron cable carries 400, and a network carries what its weakest"
               " cable does: one iron cable caps the run."],
              [item("copper_cable", 4)], deps=["solar", "workshop/copper"], icon="copper_cable"),
        quest("dust", 2, 1.5, "Dusty Panels", "Dust cuts their output.",
              ["Clean a panel with an empty hand, or a 3x3 with a brush. A Panel Sweeper does it for you."],
              [item("minecraft:brush")], deps=["solar"], optional=True),
        quest("battery", 4, 0, "Night", "Store daytime power.",
              ["A Capacitor Bank: machine block, 2 titanium, 2 hull plating, 4 capacitor cells. Every face takes"
               " power in and gives it out; a wrench sets a face to input, output or off."],
              [adv("battery")], deps=["solar", "workshop/titanium", "workshop/machine_block"], icon="battery",
              shape="hexagon", size=1.25),
        quest("controller", 6, 0, "Charge Controller", "Don't cook the bank.",
              ["Solar straight into a full capacitor bank overcharges it and wears it down. Put a Solar Charge"
               " Controller between them. Capacitor Cells repair a worn bank."],
              [item("charge_controller")], deps=["battery", "workshop/circuit"], icon="charge_controller"),
        quest("sweeper", 4, 2.5, "Panel Sweeper", "Keep a field clean.",
              ["Brushes the dust off every panel within 4 blocks each morning, for 200 FE a panel. With a working"
               " weather station nearby it also sweeps after each dust storm."],
              [item("panel_sweeper")], deps=["dust"], optional=True),
        quest("multi_junction", 8, 0, "Multi-Junction", "Three times a basic panel.",
              ["24 FE a tick at midday, and a dust shield turns most of the dust away. Only the Precision"
               " Assembler makes them. They join a field of basic panels and stand on frames and trackers."],
              [adv("advanced_solar_panel")], deps=["controller", "precision/assembler"],
              icon="advanced_solar_panel", shape="gear", size=1.5),
    ]),
    dict(name="weather", title="Weather", subtitle="The planet will try to kill you.",
         icon="scorched_regolith", quests=[
        quest("station", 0, 0, "Weather Station", "Know what's coming.",
              ["Warns everyone within 64 blocks 3 minutes before a dust storm or meteor shower, and gives a"
               " redstone signal while one is coming. Use it for the forecast. It needs a little power."],
              [item("weather_station")], deps=["workshop/machine_block"], optional=True),
        quest("kits", 0, 2, "Spares", "Grit wears the suit.",
              ["Keep a repair kit or two for the suit pieces a storm breaks. Kits: 1 iron, 2 hull plating, by hand."],
              [item("suit_repair_kit", 2)], deps=["crash_site/helmet"], icon="suit_repair_kit"),
        quest("storm", 2, 1, "Weathered", "Live through a dust storm.",
              ["The first comes after about four days. Solar falls to a quarter, air runs out faster outside,"
               " and the grit wears your suit.",
               "",
               "Stay inside until it passes. The RTG does not care about the weather."],
              [adv("storm_weathered")], deps=["kits"], icon="scorched_regolith", shape="hexagon", size=1.25,
              rewards=[give("suit_repair_kit")]),
        quest("meteors", 4, 1, "Falling Sky", "Live through a meteor shower.",
              ["Every week or so the sky streaks with fire. What lands wrecks builds and kills anyone in the open.",
               "",
               "Get under cover. Some carry ore. In the Meteor Fields they come more often."],
              [adv("meteors_weathered")], deps=["storm"], icon="impact_slag", shape="hexagon", size=1.25),
    ]),
    dict(name="habitat", title="Habitat", subtitle="More rooms, more air, a way in and out.",
         icon="duct", quests=[
        quest("ducts", 0, 0, "Ducts", "One generator, many rooms.",
              ["A generator only fills rooms it touches. Run Air Ducts from it to a Supply Vent set into each"
               " room, grille facing in. More generators on the same ducts fill faster."],
              [item("duct", 4), item("supply_vent")], deps=["crash_site/room_air", "workshop/fabricator"],
              icon="supply_vent"),
        quest("panel", 2, -1.5, "Through the Wall", "A bare pipe in a wall is a hole.",
              ["Put the duct in a Sealed Access Panel: use the duct on the panel. Cable, fluid pipe and signal"
               " wire go through walls the same way."],
              [item("sealed_access_panel")], deps=["ducts"]),
        quest("monitor", 2, 1.5, "Air Monitor", "Know your air.",
              ["Shows a room's oxygen and CO₂. The Handheld Air Monitor reads wherever you stand."],
              [item("air_monitor")], deps=["ducts", "workshop/circuit"], optional=True),
        quest("tank", 4, 0, "Storage Tank", "Spare air, two blocks tall.",
              ["Generators fill it once rooms are full. Use it to set it: Hold, Release (fills rooms fast, free) or"
               " Pump (draws in the room in front of its gauge, using power).",
               "",
               "Emergency release lets it out by itself if a room falls below 70% O₂."],
              [adv("storage_tank")], deps=["ducts"], icon="storage_tank"),
        quest("airlock", 6, 0, "Airlock", "In and out without losing the room.",
              ["Set a storage tank in the airlock wall, gauge facing in. Pump the airlock out before opening the"
               " outer door; release after closing it. An Airlock Controller does the cycle for you.",
               "",
               "Shut the outer door before you open the inner."],
              [adv("airlock_cycled")], deps=["tank"], icon="airlock_controller", shape="hexagon", size=1.25),
        quest("bottle_filler", 4, -1.5, "Tank Rack", "Six full tanks, always.",
              ["A Bottle Filler keeps six O₂ tanks full from the room it faces, or from a generator or storage"
               " tank by duct.",
               "",
               "Use it while sneaking to swap all your tanks, suit included, for full ones. A pressure plate in"
               " front does it as you walk up."],
              [item("bottle_filler")], deps=["tank"], icon="bottle_filler"),
        quest("woosh", 8, 0, "WOOSH!", "Be there when a pressurised room is breached.",
              ["A hole in a full room blows its air out at once, and anything loose with it."],
              [adv("room_depressurised")], deps=["airlock"], icon="torn_hull_plating", optional=True),
        quest("soil", 0, 3, "Habitat Soil", "Nothing grows outside.",
              ["Plants grow only in a pressurised room. A glass roof still seals.",
               "",
               "Habitat Soil: 2 regolith and 1 ice. Till it with your hoe."],
              [adv("habitat_soil")], deps=["crash_site/room_air"], icon="habitat_soil"),
        quest("water", 2, 3, "Ice to Water", "Outside, water boils away.",
              ["Ice comes from permafrost. Break ice on a solid block in a pressurised room and it melts."],
              [item("permafrost")], deps=["soil"]),
        quest("bread", 4, 3, "Bread", "From a sapling.",
              ["Plant the saplings and seeds from your locker. Bone meal only works inside, too.",
               "",
               "Trees give wood, wood gives a crafting table, and that turns your wheat into bread."],
              [adv("bread")], deps=["water"], icon="minecraft:bread", shape="hexagon", size=1.25),
        quest("pantry", 6, 3, "I Hope You Have a Backup Pantry", "Lose crops to the vacuum.",
              ["Plants die when their room loses its air. Keep the farm behind its own door."],
              [adv("crops_lost")], deps=["bread"], icon="minecraft:dead_bush", optional=True),
    ]),
    dict(name="chemistry", title="Chemistry", subtitle="Water, oxygen, hydrogen, methane.",
         icon="electrolyzer", quests=[
        quest("melter", 0, 0, "Ice Melter", "10 mB of water a tick.",
              ["Turns ice, snow or permafrost into water for 20 FE a tick, into its own tank. An empty bucket on it"
               " takes water out."],
              [item("ice_melter")], deps=["workshop/machine_block", "habitat/water"]),
        quest("pipe", 2, -1.5, "Fluid Pipe", "4 from 2 iron.",
              ["Carries water between tanks and machines. A whole run holds one bucket. Water boils away in an open"
               " pipe outside a sealed room."],
              [item("fluid_pipe", 4)], deps=["melter"]),
        quest("electrolyzer", 2, 0, "Electrolyzer", "Water into oxygen and hydrogen.",
              ["30 FE a tick. One bucket makes 10 blocks of oxygen and 20 of hydrogen. Hydrogen leaves the back;"
               " oxygen leaves the other faces."],
              [adv("electrolyzer")], deps=["melter"], icon="electrolyzer", shape="gear", size=1.5),
        quest("hydrogen", 4, -1.5, "Hydrogen Tank", "One gas only.",
              ["A run that joins two kinds of gas carries nothing. Cut it apart with the wrench in gas mode."],
              [item("hydrogen_tank")], deps=["electrolyzer"]),
        quest("sabatier", 4, 0, "Sabatier Reactor", "Hydrogen and CO₂ into methane.",
              ["Hydrogen in at the back, CO₂ from the rooms it touches, and 10 FE a tick make methane (out of the"
               " top) and water. With its front open to the sky it draws in the planet's thin CO₂ air."],
              [adv("sabatier_reactor")], deps=["electrolyzer"], icon="sabatier_reactor"),
        quest("methane", 6, 0, "Methane Generator", "Fuel for the night.",
              ["40 FE a tick. A block of methane gives 1,500 FE: about two thirds of what it took to make."
               " Store it, don't count on it."],
              [adv("methane_generator")], deps=["sabatier"], icon="methane_generator"),
        quest("algae", 4, 1.5, "Algae Bioreactor", "CO₂ back into air.",
              ["A glowing green tank that must touch a room. It needs water. Daylight on top cleans one person's"
               " CO₂; each 10 FE a tick of grow lights adds one more, up to three. It grows Algae."],
              [adv("algae_bioreactor")], deps=["electrolyzer"], icon="algae_bioreactor"),
        quest("bioplastic", 6, 2.5, "Bioplastic", "Algae has uses.",
              ["Eat it, use it like bone meal indoors, or burn it in a methane generator. Pressed 4 at a time in"
               " the fabricator, it makes 2 Bioplastic, and that makes Tech Fabric."],
              [item("tech_fabric")], deps=["algae"], icon="tech_fabric"),
    ]),
    dict(name="precision", title="Precision Work", subtitle="Fine tolerances, sealed rooms and coolant.",
         icon="assembler", quests=[
        quest("assembler", 0, 0, "Precision Assembler", "Three times as fast as a fabricator.",
              ["Two blocks long. It only works in a sealed room at half pressure or better, and it needs coolant:"
               " water, piped in or poured from a bucket. A tank lasts about 40 minutes of work.",
               "",
               "Only it makes Microprocessors, suit upgrades, the Suit Workbench, the Drill Rig and Multi-Junction"
               " panels."],
              [adv("assembler")], deps=["workshop/machine_block", "chemistry/melter"], icon="assembler",
              shape="gear", size=1.5),
        quest("mill", 0, 2, "Reclamation Mill", "Four times a recycler.",
              ["Grinds four times as fast and gets half again as much metal out. Same rules: sealed room, coolant."],
              [item("reclamation_mill")], deps=["assembler"], optional=True),
        quest("microprocessor", 2, 0, "Microprocessor", "Too fine for a fabricator.",
              ["The assembler also rebuilds circuit scrap into boards."],
              [item("microprocessor")], deps=["assembler"]),
        quest("workbench", 4, -1.5, "Suit Workbench", "Fit upgrades into suit pieces.",
              ["Two blocks long, power only. Put a piece on its rack and upgrades in its three slots. Fitting one"
               " costs 4000 FE; taking one out is free."],
              [item("suit_workbench")], deps=["microprocessor"]),
        quest("upgraded", 6, -1.5, "Upgraded", "Fit a suit upgrade.",
              ["Helmet: lamps, air analyzer, visor compass, auto-feeder. Chest: twin tanks, rebreather, magnetic pickup."
               " Legs: servo joints. Boots: gravity boots, shock absorbers, jump jet. Any piece: armor plating,"
               " grit seals.",
               "",
               "Each upgrade's tooltip says what it does."],
              [adv("suit_upgraded")], deps=["workbench"], icon="suit_workbench", shape="hexagon", size=1.25),
        quest("feeder", 8, -1.5, "Auto-Feeder", "No eating with your helmet on.",
              ["A helmet Auto-Feeder feeds you Nutrient Paste from your inventory through it when you get hungry.",
               "",
               "The recycler presses paste out of food scraps: algae, rotten flesh, spider eyes."],
              [item("suit_upgrade_auto_feeder")], deps=["upgraded"], icon="suit_upgrade_auto_feeder", optional=True),
        quest("drill", 4, 1.5, "Drill Rig", "A 3x3 shaft, as deep as you like.",
              ["40 FE a tick while it digs. It keeps ore, ice, stained rock and slag and pushes them into a locker"
               " or machine beside it. When it is full, it stops. Set a depth on its screen and it stops there.",
               "",
               "Mind the hole."],
              [adv("drill_rig")], deps=["microprocessor"], icon="drill_rig"),
        quest("scanner", 6, 1.5, "Ore Scanner", "Know where to dig.",
              ["Use it to find the nearest ore within 24 blocks. Put a raw ore in its slot (sneak-use in the air)"
               " to look for just that one. 25 scans a capacitor cell."],
              [item("ore_scanner")], deps=["drill"], optional=True),
        quest("aluminium", 2, 3, "Aluminium", "Bauxite smelts into aluminium.",
              ["Aluminium and titanium make alloy: lighter and stronger, for better rovers."],
              [item("aluminium_ingot")], deps=["assembler"], icon="aluminium_ingot"),
    ]),
    dict(name="rovers", title="Rovers", subtitle="Go further than one tank of air.",
         icon="rover_wheel", quests=[
        quest("parts", 0, 0, "Rover Parts", "Wheels, a console, a seat.",
              ["A rover needs a Rover Control Console, a seat right behind it, 4 wheels on the bottom, a Motor Drive"
               " and a Capacitor Bank."],
              [item("rover_console"), item("rover_wheel", 4), item("rover_seat")],
              deps=["workshop/machine_block", "chemistry/bioplastic"], icon="rover_console"),
        quest("drive", 2, -1.5, "Drive", "Ride a rover.",
              ["Any rover will do: one from the hangar or one you built."],
              [adv("rover")], deps=["parts"], icon="rover_wheel"),
        quest("built", 2, 1.5, "Built to Last", "Assemble your own rover.",
              ["Build it out of blocks, then use the wrench on the console. It takes every block joined to it, up"
               " to 9 across, 9 long and 5 high. Storage tanks give it air; more motors, more speed.",
               "",
               "If something is missing, the console tells you what."],
              [adv("rover_assembled")], deps=["parts"], icon="rover_console", shape="gear", size=1.5),
        quest("hangar", 4, -1.5, "Hangar", "A bay to build rovers in.",
              ["A Hangar Controller builds rovers in a hull bay with a door at the far end. The bay can be 5 to 11"
               " wide, 8 to 16 deep and 3 to 6 high. Hangar Doors open for a rover you drive up to them."],
              [adv("hangar")], deps=["drive"], icon="hangar_controller"),
        quest("remote", 6, -2.5, "Hangar Remote", "Pump down, open up.",
              ["Use it on a hangar controller or its door to link it, then press it (or H) within 128 blocks."
               " A bay full of air is pumped into its storage tanks, then the door opens."],
              [item("hangar_remote")], deps=["hangar"], optional=True),
        quest("charging", 4, 0, "Charging Pad", "Top the rover up.",
              ["A 2x2 pad. A rover over it charges from the pad, which cables feed, and takes on air from a storage"
               " tank beside it or on a duct run touching it."],
              [item("charging_pad")], deps=["drive"]),
        quest("upgrades", 6, 0, "Rover Upgrades", "Use them on a rover.",
              ["Roof solar panel: charges in daylight. Fuel cell: burns methane or hydrogen. An alloy chassis makes"
               " the rover faster and cheaper to run."],
              [item("rover_solar_roof")], deps=["charging"], icon="rover_solar_roof", optional=True),
        quest("trailer", 6, 1.5, "Trailer", "27 stacks behind you.",
              ["Use it beside a rover to hitch it on. Towing costs power."],
              [item("trailer")], deps=["charging"], optional=True),
        quest("pressurised", 8, -1.5, "Shirtsleeves", "Ride a pressurised rover.",
              ["A sealed cabin you can breathe in. The hangar builds one with a Rover Cabin."],
              [adv("pressurised_rover")], deps=["hangar"], icon="rover_cabin", shape="gear", size=1.5,
              rewards=[xp(100)]),
    ]),
    dict(name="liftoff", title="Liftoff", subtitle="A course, a rocket, fuel and a pad.",
         icon="rocket", quests=[
        quest("mainframe", 0, 0, "Astrogation Mainframe", "Plotting a course takes a lot of power.",
              ["A hollow 6x6x6 cube of Mainframe Casing and Glass with a terminal and power ports in its walls. Build it,"
               " or fabricate its prefab kit, then use the wrench on the terminal.",
               "",
               "Vermillion – Vanguard takes 10 million FE."],
              [adv("mainframe_online")], deps=["precision/microprocessor"], icon="mainframe_terminal",
              shape="gear", size=1.5),
        quest("plotted", 2, 0, "Plotted", "Print a course plot.",
              ["Pick a route on the terminal and put in a Blank Data Chip. When the route is done the terminal prints"
               " a Course Plot. It is never used up."],
              [adv("plotted")], deps=["mainframe"], icon="course_plot"),
        quest("fuel", 2, -2, "Propellant", "Methane and oxygen, 1 to 2.",
              ["A Sabatier reactor makes methane; an electrolyzer makes oxygen. Pipe them into a Methane and an"
               " Oxygen Propellant Tank. A launch from Vermillion burns 600 methane and 1,200 oxygen."],
              [item("methane_propellant_tank"), item("oxygen_propellant_tank")],
              deps=["chemistry/sabatier"], icon="methane_propellant_tank"),
        quest("pad", 4, -2, "Launch Pad", "A 3x3 of pad blocks.",
              ["The prefab kit lays one out with a Fuel Loader at its edge. The loader fills a rocket on the pad from"
               " the propellant tanks beside it."],
              [adv("launch_pad")], deps=["fuel"], icon="launch_pad"),
        quest("engine", 4, 0, "Main Engine", "The hardest part.",
              ["A nose cone, two fuel tank sections, an engine, fins and a flight computer make a Tier 1 Rocket."],
              [adv("rocket_engine")], deps=["plotted"], icon="rocket_engine"),
        quest("rocket", 6, 0, "Ready for Liftoff", "Assemble a tier 1 rocket.",
              ["Use it on a finished pad. Fill it from the loader and use the course plot on it. A pad block holds a"
               " plot too, for every rocket on that pad."],
              [adv("rocket")], deps=["engine", "pad"], icon="rocket", shape="hexagon", size=1.25),
        quest("liftoff", 8, 0, "Liftoff", "Ride a rocket off its pad.",
              ["Sit in it and press the launch key (R). Ten seconds to go. Wear your suit: the rocket has no cabin"
               " air."],
              [adv("liftoff")], deps=["rocket"], icon="rocket", shape="gear", size=1.5, rewards=[xp(200)]),
    ]),
    dict(name="vanguard", title="Vanguard", subtitle="The inner moon: nickel, uranium, eclipses.",
         icon="vanguard_regolith", quests=[
        quest("landing", 0, 0, "Moonfall", "Land on Vanguard.",
              ["No air, very low gravity, no storms. The rocket lands on bare ground, and launches from it again"
               " without a pad, for a quarter of the fuel. A tank filled at home gets you back.",
               "",
               "Once a day Vermillion hides the sun for a few minutes. Solar panels stop."],
              [adv("vanguard_landing")], deps=["liftoff/liftoff"], icon="vanguard_regolith", shape="gear",
              size=1.5, rewards=[xp(200)]),
        quest("beacon", 0, 1.5, "Right This Way", "Choose where rockets come down.",
              ["Rockets land by a Landing Beacon: on a pad within 3 blocks of it, or on flat ground beside it. Name it"
               " in an anvil, then press V in the rocket's seat to pick it."],
              [adv("landing_beacon")], deps=["landing"], icon="landing_beacon", optional=True),
        quest("nickel", 2, -1.5, "Moon Metal", "Pentlandite smelts into nickel.",
              ["Pentlandite needs an iron pickaxe. It is found only here."],
              [adv("nickel")], deps=["landing"], icon="nickel_ingot"),
        quest("nitinol", 4, -1.5, "Nitinol", "Titanium and nickel.",
              ["Made on the precision assembler, as alloy is. The tier 2 rocket's metal."],
              [adv("nitinol")], deps=["nickel"], icon="nitinol_ingot"),
        quest("tier_2", 6, -1.5, "Further Out", "Assemble a tier 2 rocket.",
              ["Nitinol parts and an Advanced Flight Computer. It reaches Sentinel."],
              [adv("tier_2_rocket")], deps=["nitinol"], icon="tier_2_rocket", shape="hexagon", size=1.25),
        quest("uranium", 2, 1.5, "Hot Rock", "Uraninite, deep down.",
              ["Raw uranium presses into pellets in the fabricator; a furnace can't do it."],
              [adv("uranium")], deps=["landing"], icon="uranium_pellet"),
        quest("rtg", 4, 1.5, "Uranium RTG", "200 FE a tick, for ever.",
              ["Build one from a machine block, an RTG casing, copper wire, wafers and a pellet. Or refurbish a"
               " Salvaged RTG with a pellet and a casing."],
              [adv("uranium_rtg")], deps=["uranium"], icon="uranium_rtg", shape="gear", size=1.5),
        quest("water", 2, 3, "Moon Water", "Hydrated clay, just under the dust.",
              ["The ice melter gets a quarter of a bucket out of each block."],
              [item("hydrated_clay", 8)], deps=["landing"], optional=True),
        quest("dry_ice", 4, 3, "Dry Ice", "CO₂ from the dark.",
              ["It lies on the floors of deep craters. Put it in a sealed room: it turns to CO₂, which a Sabatier"
               " reactor touching the room takes in. Mind the CO₂."],
              [item("dry_ice", 4)], deps=["landing"], optional=True),
    ]),
    dict(name="sentinel", title="Sentinel", subtitle="The outer moon: tungsten, and the ship.",
         icon="sentinel_dust", quests=[
        quest("landing", 0, 0, "On Watch", "Land on Sentinel.",
              ["It takes a tier 2 rocket and a plot to Sentinel, from Vermillion or from Vanguard. The round trip"
               " fits in one tank.",
               "",
               "Deep, pale dust that slows you down and holds no air. No storms and no eclipses, so solar panels do"
               " well."],
              [adv("sentinel_landing")], deps=["vanguard/tier_2"], icon="sentinel_dust", shape="gear",
              size=1.5, rewards=[xp(200)]),
        quest("permafrost", 2, 1.5, "Under the Dust", "Permafrost, a few blocks down.",
              ["The ice melter turns it into water, as at home."],
              [item("permafrost", 4)], deps=["landing"], optional=True),
        quest("tungsten", 2, -1.5, "Heavy Stone", "Wolframite, below y 0.",
              ["It is far down, so a drill rig earns its place. Raw tungsten won't melt in a furnace: the"
               " fabricator sinters it."],
              [adv("tungsten")], deps=["landing"], icon="tungsten_ingot"),
        quest("triad", 4, -1.5, "Triad Alloy", "Titanium, nickel and tungsten.",
              ["One metal from each world. Made on the precision assembler."],
              [adv("triad_alloy")], deps=["tungsten", "vanguard/nickel"], icon="triad_alloy_ingot"),
        quest("engine", 6, -2.5, "Hot Core", "The nuclear methane engine.",
              ["Uranium pellets heat methane and a tungsten nozzle throws it out. It burns no oxygen."],
              [adv("nuclear_engine")], deps=["triad", "vanguard/uranium"], icon="nuclear_methane_engine"),
        quest("shield", 6, -0.5, "Heat Shield", "Tungsten tiles.",
              ["The Overworld has thick air, and you'll be coming in fast."],
              [item("heat_shield")], deps=["triad"], icon="heat_shield"),
        quest("heavy_pad", 6, 1.5, "Heavy Launch Pad", "A 5x5 of pad blocks.",
              ["The ship stands only on a heavy pad. A prefab kit lays one out with a fuel loader at its edge. The"
               " smaller rockets can use it too."],
              [item("launch_pad", 25)], deps=["landing"], icon="launch_pad"),
        quest("ship", 8, -1.5, "The Ship", "Assemble the tier 3 ship.",
              ["Triad nose cone, fins and three tank sections, the heat shield, the nuclear engine and an"
               " Interplanetary Flight Computer. It takes methane alone, 2,000 for a launch from Vermillion."],
              [adv("tier_3_rocket")], deps=["engine", "shield", "heavy_pad"], icon="tier_3_rocket", shape="gear",
              size=1.75, rewards=[xp(300)]),
    ]),
    dict(name="home", title="Home", subtitle="Down through the air, and back again.",
         icon="tier_3_rocket", quests=[
        quest("course", 0, 0, "The Long Way Home", "Plot a course to the Overworld.",
              ["100 million FE, from any of the three worlds. It keeps its progress, so it can run in the background"
               " while you build the ship."],
              [item("course_plot")], deps=["sentinel/ship"], icon="course_plot"),
        quest("pack", 2, 1.5, "Pack for the Return", "What the flight back needs.",
              ["The ship launches from the Overworld only off a heavy pad, with 2,000 methane. Fly the pad, the"
               " loader and the fuel machines out with you, or the metal to make them."],
              [item("launch_pad", 25), item("fuel_loader"), item("sabatier_reactor"), item("electrolyzer"),
               item("methane_propellant_tank")], deps=["course"], icon="launch_pad", optional=True),
        quest("landing", 2, 0, "Home", "Land the ship in the Overworld.",
              ["The heat shield glows as you come in, then the parachutes open. The ship sets down near your bed if"
               " you have one there, or near where the world began.",
               "",
               "Sleep in a bed there. Without one, you wake on Vermillion if you die."],
              [adv("home_landing")], deps=["course"], icon="minecraft:grass_block", shape="gear", size=1.75,
              rewards=[xp(500)]),
        quest("refuel", 4, 0, "Thin Pickings", "Methane from the Overworld's air.",
              ["With its front open to the sky, a Sabatier reactor finds its CO₂ here as it does on Vermillion."
               " Feed it hydrogen from an electrolyzer. Water, at least, is no trouble."],
              [item("methane_propellant_tank")], deps=["landing"], icon="sabatier_reactor"),
        quest("round_trip", 6, 0, "Round Trip", "Fly back to Vermillion.",
              ["Pick the ship up with a wrench, stand it on a heavy pad, fill it and go. It lands on the pad it left."],
              [adv("round_trip")], deps=["refuel"], icon="tier_3_rocket", shape="gear", size=1.75,
              rewards=[xp(500)]),
    ]),
]


# --- SNBT writing ---------------------------------------------------------------------------------

def s(text):
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


def num(x):
    return f"{float(x)}d"


def item_tag(item_id, count=1):
    return "{ count: %d, id: %s }" % (count, s(item_id))


def full_id(item_id):
    return item_id if ":" in item_id else "redplanet:" + item_id


def block(lines, indent):
    pad = "\t" * indent
    return "\n".join(pad + line for line in lines)


def task_snbt(task, tid):
    lines = [f"id: {s(tid)}", f"type: {s(task['type'])}"]
    if task["type"] == "item":
        lines.append("item: " + item_tag(task["item"]))
        if task["count"] > 1:
            lines.append(f"count: {task['count']}L")
    elif task["type"] == "advancement":
        lines.append(f"advancement: {s(task['advancement'])}")
        lines.append(f"criterion: {s(task['criterion'])}")
    return lines


def reward_snbt(reward, rid):
    lines = [f"id: {s(rid)}", f"type: {s(reward['type'])}"]
    if reward["type"] == "item":
        lines.append("item: " + item_tag(reward["item"]))
        if reward["count"] > 1:
            lines.append(f"count: {reward['count']}")
    elif reward["type"] == "xp":
        lines.append(f"xp: {reward['xp']}")
    return lines


def compound_list(name, entries, indent):
    """name: [ {..} {..} ] with each compound's lines at indent+2."""
    out = [f"{name}: ["]
    for entry in entries:
        out.append("\t{")
        out.extend("\t\t" + line for line in entry)
        out.append("\t}")
    out.append("]")
    return out


def write(path, lines):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("{\n" + block(lines, 1) + "\n}\n", encoding="utf-8", newline="\n")


def check_items():
    """Every redplanet item a quest names must be in the mod's lang file, so a renamed item fails here."""
    import json
    names = json.loads((ROOT / "src/main/resources/assets/redplanet/lang/en_us.json").read_text(encoding="utf-8"))
    known = {k.split(".")[2] for k in names if k.count(".") == 2 and k.split(".")[0] in ("item", "block")}
    used = [c["icon"] for c in CHAPTERS]
    for c in CHAPTERS:
        for q in c["quests"]:
            used += [q["icon"]] if q["icon"] else []
            used += [t["item"] for t in q["tasks"] if t["type"] == "item"]
            used += [r["item"] for r in q["rewards"] if r["type"] == "item"]
    missing = sorted({full_id(u) for u in used if full_id(u).startswith("redplanet:")
                      and full_id(u).split(":")[1] not in known})
    if missing:
        raise SystemExit("unknown items: " + ", ".join(missing))


def main():
    check_items()
    if OUT.exists():
        shutil.rmtree(OUT)

    lang = {}
    all_keys = {f"{c['name']}/{q['key']}" for c in CHAPTERS for q in c["quests"]}

    write(OUT / "data.snbt", [
        "version: 13",
        "default_reward_team: false",
        "default_consume_items: false",
        'default_autoclaim_rewards: "disabled"',
        'default_quest_shape: "circle"',
        "default_quest_disable_jei: false",
        "emergency_items_cooldown: 300",
        "drop_loot_crates: false",
        "disable_gui: false",
        "grid_scale: 0.5d",
        "pause_game: false",
        'lock_message: ""',
        'progression_mode: "linear"',
        "detection_delay: 20",
        "show_lock_icons: true",
        "drop_book_on_death: false",
        "hide_excluded_quests: false",
        'fallback_locale: "en_us"',
        "verify_on_load: true",
        "loot_crate_no_drop: { boss: 0, monster: 600, passive: 4000 }",
    ])
    write(OUT / "chapter_groups.snbt", ["chapter_groups: [ ]"])

    for order, chapter in enumerate(CHAPTERS):
        cid = qid("chapter/" + chapter["name"])
        lang[f"chapter.{cid}.title"] = chapter["title"]
        lang[f"chapter.{cid}.chapter_subtitle"] = [chapter["subtitle"]]
        quests = []
        for q in chapter["quests"]:
            key = f"{chapter['name']}/{q['key']}"
            pid = qid("quest/" + key)
            lines = [f"id: {s(pid)}", f"x: {num(q['x'])}", f"y: {num(q['y'])}"]
            if q["shape"]:
                lines.append(f"shape: {s(q['shape'])}")
            if q["size"]:
                lines.append(f"size: {num(q['size'])}")
            if q["optional"]:
                lines.append("optional: true")
            if q["icon"]:
                lines.append("icon: " + item_tag(full_id(q["icon"])))
            if q["deps"]:
                dep_ids = []
                for dep in q["deps"]:
                    dep_key = dep if "/" in dep else f"{chapter['name']}/{dep}"
                    if dep_key not in all_keys:
                        raise SystemExit(f"{key}: unknown dependency {dep_key}")
                    dep_ids.append(s(qid("quest/" + dep_key)))
                lines.append("dependencies: [ " + " ".join(dep_ids) + " ]")
            lines.extend(compound_list("tasks", [task_snbt(t, qid(f"task/{key}/{i}"))
                                                 for i, t in enumerate(q["tasks"])], 0))
            if q["rewards"]:
                lines.extend(compound_list("rewards", [reward_snbt(r, qid(f"reward/{key}/{i}"))
                                                       for i, r in enumerate(q["rewards"])], 0))
            quests.append(lines)
            lang[f"quest.{pid}.title"] = q["title"]
            lang[f"quest.{pid}.quest_subtitle"] = q["subtitle"]
            lang[f"quest.{pid}.quest_desc"] = q["desc"]

        write(OUT / "chapters" / f"{chapter['name']}.snbt", [
            f"id: {s(cid)}",
            'group: ""',
            f"order_index: {order}",
            f"filename: {s(chapter['name'])}",
            "icon: " + item_tag(full_id(chapter["icon"])),
            'default_quest_shape: ""',
            "default_hide_dependency_lines: false",
            *compound_list("quests", quests, 0),
            "quest_links: [ ]",
            "images: [ ]",
        ])

    lang_lines = []
    for key in sorted(lang):
        value = lang[key]
        if isinstance(value, list):
            lang_lines.append(f"{s(key)}: [")
            lang_lines.extend("\t" + s(v) for v in value)
            lang_lines.append("]")
        else:
            lang_lines.append(f"{s(key)}: {s(value)}")
    write(OUT / "lang" / "en_us.snbt", lang_lines)

    count = sum(len(c["quests"]) for c in CHAPTERS)
    print(f"Wrote {len(CHAPTERS)} chapters, {count} quests to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
