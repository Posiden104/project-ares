package com.redplanet.data;

import com.redplanet.RedPlanet;
import com.redplanet.block.RedPlanetBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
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
        //
        // The tear additionally gets inward-facing geometry: looking through a hole in a plain cube
        // shows nothing at all, because every face of a cube points outwards and the back of a
        // quad is culled.
        simpleBlockWithItem(
                RedPlanetBlocks.TORN_HULL_PLATING.get(),
                hollowCube(RedPlanetBlocks.TORN_HULL_PLATING.get(), "cutout"));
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

    /** How thick each shell plate is, in model units (1/16 of a block). */
    private static final float SHELL = 0.2F;

    /**
     * A cube you can see the inside of.
     *
     * <p>Built as six thin plates rather than one cube. A cube element's six faces all point
     * outwards, and a quad's back is culled, so looking through a hole in a cutout texture shows
     * nothing — you see straight past the block. Each plate here carries two faces: the outer one,
     * culled against its neighbour as usual, and an inner one with no cullface, which is what you
     * actually see through the tear.
     */
    private ModelFile hollowCube(Block block, String renderType) {
        ResourceLocation texture = blockTexture(block);
        BlockModelBuilder model = models()
                .getBuilder(name(block))
                .renderType(renderType)
                .texture("all", texture)
                .texture("particle", texture);

        for (Direction face : Direction.values()) {
            addShellPlate(model, face);
        }
        return model;
    }

    /** One wall of the shell: a thin slab against {@code outward}, faced on both sides. */
    private void addShellPlate(BlockModelBuilder model, Direction outward) {
        float lo = 0.0F;
        float hi = 16.0F;

        // The plate hugs the face it belongs to; the other two axes span the whole block.
        float[] from = {lo, lo, lo};
        float[] to = {hi, hi, hi};
        int axis = outward.getAxis().ordinal();
        if (outward.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            from[axis] = hi - SHELL;
        } else {
            to[axis] = lo + SHELL;
        }

        model.element()
                .from(from[0], from[1], from[2])
                .to(to[0], to[1], to[2])
                // Outer skin: culled against a neighbouring solid block, like any normal face.
                .face(outward)
                .texture("#all")
                .uvs(0, 0, 16, 16)
                .cullface(outward)
                .end()
                // Inner skin: never culled, or there is nothing to see from inside.
                .face(outward.getOpposite())
                .texture("#all")
                .uvs(0, 0, 16, 16)
                .end()
                .end();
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
