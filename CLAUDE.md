# Project Ares — notes for Claude

## Where ideas go

Every unbuilt idea, design, plan or open question goes in `ideas.md`, under `## Claude`, in a
`### <Topic>` section (one per topic, e.g. `### Electronics`). **Don't write design docs in `docs/`.**
That folder holds only the generated `survival-manual.md`. What was built, the choices made while
building it, and why go in the MODLOG entry. The owner's own ideas are under `## Mine`; leave them as
they are.

## Shipping a prefab blueprint

The owner saves a building with `/redplanet prefab save <name> <from> <to>`, which also writes
`src/main/resources/data/redplanet/structure/prefab/<name>.nbt` in the dev checkout. To ship it, add:
a fabricating recipe whose result is `redplanet:prefab_kit` with
`"components": {"redplanet:blueprint": "redplanet:<name>"}`, a lang name `prefab.redplanet.<name>`, and
the name in `Prefabs.SHIPPED` for the creative tab.

## issues.md and ideas.md

When you fix an item in `issues.md` or implement one from `ideas.md`, **do not delete it**. Leave the
item exactly as written and append a marker with a link to the MODLOG.md line where the change is
recorded:

- `— **Fixed** ([MODLOG.md:1164](MODLOG.md#L1164))` for issues
- `— **Implemented** ([MODLOG.md:1232](MODLOG.md#L1232))` for ideas

Write the MODLOG entry first, then look up the exact line numbers. The owner deletes items
themselves after playtesting them; items that disappear can't be tested.
