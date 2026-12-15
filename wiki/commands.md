# Commands

These commands need operator permission (level 2). They're mostly for testing and server admins.

## Travel

| Command | Does |
|---|---|
| `/redplanet travel planet` | Go to Vermillion |
| `/redplanet travel overworld` | Go to the overworld |

Travel is a stand-in until rockets are finished.

## Air

| Command | Does |
|---|---|
| `/redplanet oxygen get` | Show your air |
| `/redplanet oxygen set <ticks>` | Set your air |
| `/redplanet sealed` | Report the air where you stand: room size, air and pressure |
| `/redplanet rooms` | List the rooms holding air within 64 blocks |
| `/redplanet pressure <percent>` | Set the pressure of the room you're in |
| `/redplanet co2 <percent>` | Set the CO₂ share of the room you're in |

## World

| Command | Does |
|---|---|
| `/redplanet crashsite build` | Build the crashed ship here, for a world that doesn't have one |
| `/redplanet crashsite locker` | Hand out another crew locker |
| `/redplanet storm status\|start\|full\|end\|clear` | Check or control dust storms |
| `/redplanet meteors status\|start\|end` | Check or control the meteor shower cycle |
| `/redplanet meteors strike` | Drop one ore-carrying meteor on clear ground near you |
| `/redplanet meteors strike at <x y z>` | Drop one on exactly that spot |
| `/redplanet mainframe check <x y z>` | Check the Astrogation Mainframe whose terminal is there, as a wrench would |

## Items

| Command | Does |
|---|---|
| `/loot give @s loot redplanet:books/survival_manual` | Another copy of the Survival Manual |
| `/redplanet prefab give <name>` | A prefab kit for a blueprint |
| `/redplanet prefab save <name> <from> <to>` | Save a building as a prefab blueprint |
