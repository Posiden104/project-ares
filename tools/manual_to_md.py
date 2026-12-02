"""Writes the in-game Survival Manual out as docs/survival-manual.md, for reading while playtesting.

The book's page order comes from its loot table and the text from en_us.json, so the file matches what
the game shows, and the top says which version of the mod it is from. Every Gradle build runs it (the
manualToMarkdown task), after bumping the version. To run it by hand:

    python tools/manual_to_md.py
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOOT = ROOT / "src/main/resources/data/redplanet/loot_table/books/survival_manual.json"
LANG = ROOT / "src/main/resources/assets/redplanet/lang/en_us.json"
OUT = ROOT / "docs/survival-manual.md"
PROPS = ROOT / "gradle.properties"


def mod_version():
    """The mod's version from gradle.properties: by the time a build runs this, the bumped one."""
    m = re.search(r"(?m)^mod_version=(\S+)", PROPS.read_text(encoding="utf-8"))
    return m.group(1) if m else "unknown"


def book(loot):
    """The book's cover function and its page list."""
    for pool in loot["pools"]:
        for entry in pool["entries"]:
            funcs = {f["function"].split(":")[-1]: f for f in entry.get("functions", [])}
            if "set_written_book_pages" in funcs:
                return funcs.get("set_book_cover", {}), funcs["set_written_book_pages"]["pages"]
    raise SystemExit("No written book pages in " + str(LOOT))


def component_text(comp, lang):
    """The plain text of a text component, with § formatting codes still in it."""
    if isinstance(comp, str):
        return comp
    if isinstance(comp, list):
        return "".join(component_text(c, lang) for c in comp)
    text = comp.get("text", "")
    if "translate" in comp:
        text = lang.get(comp["translate"], comp.get("fallback", comp["translate"]))
        args = [component_text(a, lang) for a in comp.get("with", [])]
        if args:
            text = text.replace("%%", "\0")
            for i, arg in enumerate(args):
                text = text.replace(f"%{i + 1}$s", arg)
            for arg in args:
                text = text.replace("%s", arg, 1)
            text = text.replace("\0", "%")
    return text + "".join(component_text(c, lang) for c in comp.get("extra", []))


def to_markdown(text):
    """Turns § bold and italic into Markdown and drops colours and other codes."""
    out = []
    bold = italic = False
    i = 0
    while i < len(text):
        if text[i] == "§" and i + 1 < len(text):
            code = text[i + 1].lower()
            i += 2
            if code == "l" and not bold:
                out.append("**")
                bold = True
            elif code == "o" and not italic:
                out.append("*")
                italic = True
            elif code == "r":
                if italic:
                    out.append("*")
                    italic = False
                if bold:
                    out.append("**")
                    bold = False
            continue
        out.append(text[i])
        i += 1
    if italic:
        out.append("*")
    if bold:
        out.append("**")
    # Markdown wants the markers hugging the words: move spaces out of them.
    s = "".join(out)
    s = re.sub(r"\*\*(\s+)", r"\1**", s)
    s = re.sub(r"(\s+)\*\*", r"**\1", s)
    return s


def sentence_case(title):
    """'2. SEAL THE SHIP' -> '2. Seal the ship'. Words with digits or symbols in them, like CO₂, stay."""
    words = title.split(" ")
    out = []
    first = True
    for word in words:
        if word.isalpha():
            word = word.capitalize() if first else word.lower()
        if any(c.isalpha() for c in word):
            first = False
        out.append(word)
    return " ".join(out)


def page_markdown(n, raw):
    text = to_markdown(raw).strip()
    lines = text.split("\n")
    # A page that opens with a bold line uses it as its title.
    m = re.fullmatch(r"\*\*(.+?)\*\*", lines[0].strip()) if lines else None
    if m:
        title = m.group(1).strip()
        if title.isupper():
            title = sentence_case(title)
        body = "\n".join(lines[1:]).strip()
        head = f"## {title}\n\n<sub>Page {n}</sub>"
    else:
        body = text
        head = f"<sub>Page {n}</sub>"
    # A line like "  - Chief Engineer" is a signature, not a list item.
    body = re.sub(r"(?m)^\s*- ", r"\\- ", body)
    # Single line breaks in the book are real breaks; keep them in Markdown.
    body = re.sub(r"(?<!\n)\n(?!\n)", "  \n", body)
    return f"{head}\n\n{body}\n"


def main():
    loot = json.loads(LOOT.read_text(encoding="utf-8"))
    lang = json.loads(LANG.read_text(encoding="utf-8"))
    cover, pages = book(loot)
    title = cover.get("title", "Survival Manual")
    if isinstance(title, dict):
        title = component_text(title, lang)
    author = cover.get("author", "")
    parts = [
        f"# {title}\n",
        f"**Red Planet {mod_version()}**\n",
        (f"*by {author}.* " if author else "")
        + "The in-game book, page by page. Generated by `tools/manual_to_md.py` from the loot table and "
        "`en_us.json` on every Gradle build, or run it by hand.\n",
    ]
    for n, page in enumerate(pages, 1):
        parts.append("---\n")
        parts.append(page_markdown(n, component_text(page, lang)))
    OUT.write_text("\n".join(parts), encoding="utf-8", newline="\n")
    print(f"{len(pages)} pages -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
