package com.redplanet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Tags this mod defines. */
public final class RedPlanetTags {
    private RedPlanetTags() {}

    /**
     * Blocks that do <b>not</b> hold air, even though they are solid enough to stand on.
     *
     * <p>This is deliberately a <i>blocklist</i>, not an allowlist of airtight blocks.
     *
     * <p>An allowlist is the obvious design and it is a trap for a mod meant to anchor a modpack:
     * every block anyone else ever adds would leak until somebody remembered to tag it. A player
     * builds a habitat out of some other mod's bricks, suffocates, and nothing on screen explains
     * why. Inverting it fails safe — an unknown block seals — and we only have to name the things we
     * deliberately made broken.
     *
     * <p>Besides the damaged ship parts, loose ground is on the list too: regolith, scorched
     * regolith and cobblestone of any kind. A habitat needs a real floor and real patches. Rust
     * stone holds air, so a cave in solid rock can be sealed and lived in.
     */
    public static final TagKey<Block> LEAKS_AIR = tag("leaks_air");

    /** Everything that is part of the ship, for structure-wide checks and the future salvage tool. */
    public static final TagKey<Block> SHIP_HULL = tag("ship_hull");

    /**
     * Machines and power blocks a wrench picks up whole with a sneak-use: no mining, nothing lost, a
     * battery keeps its charge. Decorative and structural blocks are left out on purpose.
     */
    public static final TagKey<Block> WRENCH_PICKUP = tag("wrench_pickup");

    /** What a drill rig keeps besides ore ({@code c:ores}) when set to keep ore only: ice, stained rock, slag. */
    public static final TagKey<Block> DRILL_KEEPS = tag("drill_keeps");

    /** What a drill rig passes over without digging, on top of anything unbreakable or with a block entity. */
    public static final TagKey<Block> DRILL_CANNOT_DIG = tag("drill_cannot_dig");

    /** The planet's natural rock and dust: what cave and canyon carvers may cut through. */
    public static final TagKey<Block> CARVER_REPLACEABLES = tag("carver_replaceables");

    // --- Shared "c" tags for titanium ---
    //
    // NeoForge's Tags class covers vanilla materials but not titanium. These use the same "c"
    // namespace every NeoForge mod reads, so another mod that smelts, grinds or crafts with titanium
    // accepts ours without either side knowing the other.

    public static final TagKey<Block> ORES_TITANIUM_BLOCK = TagKey.create(Registries.BLOCK, common("ores/titanium"));
    public static final TagKey<Item> ORES_TITANIUM = TagKey.create(Registries.ITEM, common("ores/titanium"));
    public static final TagKey<Item> RAW_TITANIUM = TagKey.create(Registries.ITEM, common("raw_materials/titanium"));
    public static final TagKey<Item> INGOTS_TITANIUM = TagKey.create(Registries.ITEM, common("ingots/titanium"));

    /** Silica, under the shared names other mods (Mekanism, silicon makers) look for. */
    public static final TagKey<Block> ORES_SILICA_BLOCK = TagKey.create(Registries.BLOCK, common("ores/silica"));
    public static final TagKey<Item> ORES_SILICA = TagKey.create(Registries.ITEM, common("ores/silica"));
    public static final TagKey<Item> GEMS_SILICA = TagKey.create(Registries.ITEM, common("gems/silica"));
    public static final TagKey<Item> SILICON = TagKey.create(Registries.ITEM, common("silicon"));
    /** Power cable and copper cable: either one does in a recipe. */
    public static final TagKey<Item> CABLES = TagKey.create(Registries.ITEM, RedPlanet.id("cables"));
    /** What the recycler grinds into nutrient paste: food scraps and algae. */
    public static final TagKey<Item> FOOD_SCRAPS = TagKey.create(Registries.ITEM, RedPlanet.id("food_scraps"));

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, RedPlanet.id(path));
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }
}
