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
     * <p>What it costs: patching a hull breach with regolith works, where an allowlist would have
     * forced proper plating. That is a fair trade, and arguably the better game: shovelling dirt
     * over a hole is exactly what someone would really do, and hull plating stays the permanent fix.
     * Progression gets gated by tools and recipes instead, which the player can actually see.
     */
    public static final TagKey<Block> LEAKS_AIR = tag("leaks_air");

    /** Everything that is part of the ship, for structure-wide checks and the future salvage tool. */
    public static final TagKey<Block> SHIP_HULL = tag("ship_hull");

    /**
     * Machines and power blocks a wrench picks up whole with a sneak-use: no mining, nothing lost, a
     * battery keeps its charge. Decorative and structural blocks are left out on purpose.
     */
    public static final TagKey<Block> WRENCH_PICKUP = tag("wrench_pickup");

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

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, RedPlanet.id(path));
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }
}
