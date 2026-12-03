# Water and air machines (design notes)

**Built 2026-12-02** ([MODLOG.md:2604](../MODLOG.md#L2604)): M1 Ice Melter, M2 Fluid Pipe and Sealed Fluid
Pipe, M3 Electrolyzer, M4 Algae Bioreactor, from [content-ideas.md](../content-ideas.md). Pipes follow
decision 3 of [gas-system.md](gas-system.md) (one bucket per run). Numbers are first guesses, all in
`Tuning`, to settle in playtesting.

## The chain

Ice or permafrost → **ice melter** → water in pipes → **electrolyzer** → oxygen into a duct (rooms and
air tanks) and hydrogen into hydrogen tanks. Water also feeds the **algae bioreactor**, which cleans a
room's CO₂ and grows food. Hydrogen waits for the Sabatier reactor (M10).

## Decisions

1. **Pipes hold one bucket per run**, shared out every tick to whatever on the run takes fluid in. One
   fluid per run.
2. **Water boils in open pipes outside a pressurised room.** A run with any open pipe outside carries no
   water at all: what goes in boils off at once. Sealed pipes are lagged and never boil, so a run that
   must cross the outside is built of sealed pipe. Machines' own tanks are heated and never boil.
3. **The ice melter works anywhere,** including outside; it is the pipes from it that must be sealed.
   Water per item: ice 1000 mB, packed ice 9000, blue ice 81 000, snow block 500, snowball 125,
   permafrost 1000. 10 mB/t for 20 FE/t; 8000 mB tank; pushes out of its fluid faces.
4. **The electrolyzer** splits 5 mB/t for 30 FE/t; a bucket gives 10 blocks of O₂ and 20 of H₂.
   **Hydrogen leaves by the back face, oxygen by every other face**, so a duct on the back is a hydrogen
   run and any other is an air run. It holds 10 O₂ and 20 H₂ and stops when either is full.
5. **The algae bioreactor** must touch a room. It turns CO₂ back into usable air (pressure unchanged) at
   three people's breath, uses 1 mB/t of water (2000 mB tank), and needs daylight on its top or 10 FE/t
   for grow lights. One algae a minute; algae is food 2 and compostable.
6. **Mekanism:** oxygen and hydrogen cross both ways at 1 block = 1000 mB. Methane and CO₂ do not (Mekanism
   has neither).

## Open questions

1. Should the bioreactor's algae ever be needed for something besides food (a fertiliser, a bio-fuel)?
2. Is three people's worth of CO₂ the right size, or should a base need several bioreactors?
3. The electrolyzer makes air with no CO₂. Should it be slower than the oxygen generator so the
   generator keeps a reason to exist, or is a water supply cost enough?
