# Red Planet — notes for Claude

## Where ideas go

Every unbuilt idea, plan or open question goes in `ideas.md`, under `## Claude`, in a `### <Topic>`
section (one per topic, e.g. `### Electronics`). This includes a design's "later", "not built yet"
and "open questions" lists. A design doc in `docs/` keeps the decisions and the reasoning for what
gets built, and points to its ideas.md section for the rest. When designing something new, add its
unbuilt parts to ideas.md, not to the doc. The owner's own ideas are under `## Mine`; leave them as
they are.

## issues.md and ideas.md

When you fix an item in `issues.md` or implement one from `ideas.md`, **do not delete it**. Leave the
item exactly as written and append a marker with a link to the MODLOG.md line where the change is
recorded:

- `— **Fixed** ([MODLOG.md:1164](MODLOG.md#L1164))` for issues
- `— **Implemented** ([MODLOG.md:1232](MODLOG.md#L1232))` for ideas

Write the MODLOG entry first, then look up the exact line numbers. The owner deletes items
themselves after playtesting them; items that disappear can't be tested.
