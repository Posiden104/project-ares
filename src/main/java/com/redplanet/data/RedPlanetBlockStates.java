package com.redplanet.data;

import com.redplanet.RedPlanet;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Block states, block models and item models.
 *
 * <p>Generated rather than hand-written: the two hull sets alone are stairs, slabs and walls, which
 * is about forty JSON files between them, and every one is a place to typo a texture path.
 */
public class RedPlanetBlockStates extends BlockStateProvider {

    public RedPlanetBlockStates(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, RedPlanet.MOD_ID, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        hullSet(
                RedPlanetBlocks.HULL_PLATING,
                RedPlanetBlocks.HULL_PLATING_STAIRS,
                RedPlanetBlocks.HULL_PLATING_SLAB,
                RedPlanetBlocks.HULL_PLATING_WALL,
                "hull_plating");

        hullSet(
                RedPlanetBlocks.SCORCHED_HULL_PLATING,
                RedPlanetBlocks.SCORCHED_HULL_PLATING_STAIRS,
                RedPlanetBlocks.SCORCHED_HULL_PLATING_SLAB,
                RedPlanetBlocks.SCORCHED_HULL_PLATING_WALL,
                "scorched_hull_plating");

        solidCube(RedPlanetBlocks.REINFORCED_BULKHEAD);
        solidCube(RedPlanetBlocks.SCORCHED_REGOLITH);
        solidCube(RedPlanetBlocks.IMPACT_SLAG);

        // Both of these are see-through, which is the whole point of them, so they need a render
        // type that is not the default solid one or the holes render black.
        seeThroughCube(RedPlanetBlocks.TORN_HULL_PLATING, "cutout");
        seeThroughCube(RedPlanetBlocks.CRACKED_VIEWPORT, "translucent");

        paneBlockWithRenderType(
                RedPlanetBlocks.HULL_FRAME.get(),
                modBlock("hull_frame"),
                modBlock("hull_frame_edge"),
                "cutout");
        // A pane's in-world model is posts and arms, so its item is a flat icon cut from the block
        // texture — the same trick vanilla uses for glass panes and iron bars.
        itemModels()
                .withExistingParent("hull_frame", mcLoc("item/generated"))
                .texture("layer0", modBlock("hull_frame"));
    }

    /** A base block plus its stairs, slab and wall, all cut from one texture. */
    private void hullSet(
            DeferredBlock<Block> base,
            DeferredBlock<StairBlock> stairs,
            DeferredBlock<SlabBlock> slab,
            DeferredBlock<WallBlock> wall,
            String textureName) {
        ResourceLocation texture = modBlock(textureName);

        solidCube(base);

        stairsBlock(stairs.get(), texture);
        itemFromBlockModel(stairs.get());

        slabBlock(slab.get(), modBlock(textureName), texture);
        itemFromBlockModel(slab.get());

        wallBlock(wall.get(), texture);
        // A wall's in-world model is posts and arms, so the item gets the stubby inventory model
        // instead. The name must be the block's own: it is written to models/item/<name>.json, and
        // that is the exact path the item looks for.
        itemModels().wallInventory(name(wall.get()), texture);
    }

    private void solidCube(DeferredBlock<Block> block) {
        simpleBlockWithItem(block.get(), cubeAll(block.get()));
    }

    private void seeThroughCube(DeferredBlock<Block> block, String renderType) {
        ModelFile model = models()
                .cubeAll(name(block.get()), blockTexture(block.get()))
                .renderType(renderType);
        simpleBlockWithItem(block.get(), model);
    }

    private void itemFromBlockModel(Block block) {
        itemModels().withExistingParent(name(block), modLoc("block/" + name(block)));
    }

    private ResourceLocation modBlock(String textureName) {
        return modLoc("block/" + textureName);
    }

    /** The block's registry path. BlockStateProvider has its own {@code key}, but it is private. */
    private String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}
