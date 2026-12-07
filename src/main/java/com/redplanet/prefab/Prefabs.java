package com.redplanet.prefab;

import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Blueprints for prefab kits: vanilla structure files under {@code data/<ns>/structure/prefab/}, saved
 * with their front on the north side (template z = 0) and their floor as the bottom layer.
 *
 * <p>A kit facing F lays the building out in front of it: the front row one block along F, the
 * blueprint's middle column in line with the kit, and the floor one block down, replacing the ground
 * the kit stands on. Template +z runs along F, template +x to the kit's left (F turned
 * counter-clockwise), so a kit facing south places the blueprint unturned.
 */
public final class Prefabs {
    private Prefabs() {}

    /** The blueprints that ship, for the creative tab. Each also needs a recipe and a name. */
    public static final List<ResourceLocation> SHIPPED = List.of(
            RedPlanet.id("survey_hut"));

    /** One block of a blueprint, in template coordinates. Air is a "dig this out" step. */
    public record Entry(BlockPos pos, BlockState state) {}

    /** A blueprint read from its structure file: its size and its blocks, bottom layer first. */
    public record Blueprint(int width, int height, int depth, List<Entry> entries) {}

    /** The structure file a blueprint name refers to: {@code redplanet:survey_hut} → {@code redplanet:prefab/survey_hut}. */
    public static ResourceLocation templateId(ResourceLocation blueprint) {
        return ResourceLocation.fromNamespaceAndPath(blueprint.getNamespace(), "prefab/" + blueprint.getPath());
    }

    /** A blueprint's display name, from {@code prefab.<namespace>.<name>} in the lang file. */
    public static Component name(ResourceLocation blueprint) {
        return Component.translatableWithFallback("prefab." + blueprint.getNamespace() + "." + blueprint.getPath(),
                blueprint.getPath());
    }

    /** Reads a blueprint, or empty if there is no such file or it is too big. */
    public static Optional<Blueprint> load(ServerLevel level, ResourceLocation blueprint) {
        Optional<StructureTemplate> template = level.getStructureManager().get(templateId(blueprint));
        if (template.isEmpty()) {
            return Optional.empty();
        }
        CompoundTag tag = template.get().save(new CompoundTag());
        HolderGetter<Block> blocks = level.holderLookup(Registries.BLOCK);
        ListTag size = tag.getList("size", Tag.TAG_INT);
        int width = size.getInt(0);
        int height = size.getInt(1);
        int depth = size.getInt(2);
        if (width <= 0 || height <= 0 || depth <= 0 || width > Tuning.PREFAB_MAX_SIZE
                || height > Tuning.PREFAB_MAX_SIZE || depth > Tuning.PREFAB_MAX_SIZE) {
            return Optional.empty();
        }
        ListTag paletteTag = tag.getList("palette", Tag.TAG_COMPOUND);
        List<BlockState> palette = new ArrayList<>(paletteTag.size());
        for (int i = 0; i < paletteTag.size(); i++) {
            palette.add(NbtUtils.readBlockState(blocks, paletteTag.getCompound(i)));
        }
        ListTag blockList = tag.getList("blocks", Tag.TAG_COMPOUND);
        List<Entry> entries = new ArrayList<>(blockList.size());
        for (int i = 0; i < blockList.size(); i++) {
            CompoundTag block = blockList.getCompound(i);
            int index = block.getInt("state");
            if (index < 0 || index >= palette.size()) {
                continue;
            }
            BlockState state = palette.get(index);
            if (state.is(Blocks.STRUCTURE_VOID)) {
                continue;
            }
            if (state.isAir()) {
                state = Blocks.AIR.defaultBlockState();
            } else if (cost(state) == null && !costsNothing(state)) {
                continue; // no item to build it from (a light block, a fluid): left out
            }
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            entries.add(new Entry(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), state));
        }
        entries.sort(Comparator.<Entry>comparingInt(e -> e.pos().getY())
                .thenComparingInt(e -> e.pos().getZ())
                .thenComparingInt(e -> e.pos().getX()));
        return Optional.of(new Blueprint(width, height, depth, entries));
    }

    /** Where a blueprint block goes for a kit at {@code kit} facing {@code facing}, as an offset from the kit. */
    public static BlockPos offset(Blueprint blueprint, Direction facing, BlockPos templatePos) {
        Direction left = facing.getCounterClockWise();
        int across = templatePos.getX() - (blueprint.width() - 1) / 2;
        int along = 1 + templatePos.getZ();
        return new BlockPos(
                facing.getStepX() * along + left.getStepX() * across,
                templatePos.getY() - 1,
                facing.getStepZ() * along + left.getStepZ() * across);
    }

    /** The turn that takes a blueprint's blocks (built facing south) to a kit facing {@code facing}. */
    public static Rotation placing(Direction facing) {
        return switch (facing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** The turn that takes blocks built looking into the building along {@code into} to the blueprint's frame. */
    public static Rotation saving(Direction into) {
        return switch (into) {
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.CLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /**
     * Blocks a kit takes in place of each other: a blueprint asking for one is built with whichever of
     * its group is loaded. Each group is of one block class, so a placed state carries straight over.
     * The first of each group names it in what a kit needs.
     */
    private static final List<List<java.util.function.Supplier<? extends Block>>> ALTERNATIVES = List.of(
            List.of(com.redplanet.block.RedPlanetBlocks.PNEUMATIC_DOOR, com.redplanet.block.RedPlanetBlocks.PNEUMATIC_VIEWPORT),
            List.of(com.redplanet.block.RedPlanetBlocks.SHIP_DOOR, com.redplanet.block.RedPlanetBlocks.BULKHEAD_VIEWPORT));

    /** The blocks {@code block} can be built from: its group, or just itself. */
    public static List<Block> alternatives(Block block) {
        for (List<java.util.function.Supplier<? extends Block>> group : ALTERNATIVES) {
            for (java.util.function.Supplier<? extends Block> one : group) {
                if (one.get() == block) {
                    return group.stream().<Block>map(java.util.function.Supplier::get).toList();
                }
            }
        }
        return List.of(block);
    }

    /** The items that count toward what a kit needs of {@code item} (its group's, or just itself). */
    public static List<Item> alternatives(Item item) {
        Block block = Block.byItem(item);
        if (block == Blocks.AIR) {
            return List.of(item);
        }
        return alternatives(block).stream().map(Block::asItem).toList();
    }

    /** Whether {@code placed} stands for {@code wanted}: the same block, or one of its alternatives. */
    public static boolean matches(BlockState placed, Block wanted) {
        return placed.is(wanted) || alternatives(wanted).contains(placed.getBlock());
    }

    /**
     * What a row of the kit's materials panel is called: the item's name, or for a group its short
     * name from the lang file ({@code prefab.redplanet.either.<first item>}, "Pneumatic Door/Viewport"),
     * falling back to "Pneumatic Door or Pneumatic Viewport", which is too long for the panel.
     */
    public static Component label(Item item) {
        List<Item> group = alternatives(item);
        Component name = new net.minecraft.world.item.ItemStack(group.get(0)).getHoverName();
        if (group.size() == 1) {
            return name;
        }
        String joined = name.getString();
        for (int i = 1; i < group.size(); i++) {
            joined += " or " + new net.minecraft.world.item.ItemStack(group.get(i)).getHoverName().getString();
        }
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(group.get(0));
        return Component.translatableWithFallback("prefab." + id.getNamespace() + ".either." + id.getPath(), joined);
    }

    /** What one block costs to place, or null if it has no item. Alternatives are counted under their group's first item. */
    public static @Nullable Cost cost(BlockState state) {
        if (state.isAir() || costsNothing(state)) {
            return null;
        }
        Item item = alternatives(state.getBlock()).get(0).asItem();
        if (item == Items.AIR) {
            return null;
        }
        int count = state.hasProperty(BlockStateProperties.SLAB_TYPE)
                && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
        return new Cost(item, count);
    }

    /** The second half of a two-block thing (a door's top, a bed's head): paid for with the first. */
    public static boolean costsNothing(BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return state.getBlock().asItem() != Items.AIR;
        }
        if (state.hasProperty(BlockStateProperties.BED_PART)
                && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) {
            return state.getBlock().asItem() != Items.AIR;
        }
        return false;
    }

    public record Cost(Item item, int count) {}
}
