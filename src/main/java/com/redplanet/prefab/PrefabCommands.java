package com.redplanet.prefab;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.redplanet.RedPlanet;
import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlocks;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /redplanet prefab save <name> <from> <to> [front]}: saves a building as a blueprint.
 * {@code /redplanet prefab give <name>}: a kit for a blueprint.
 *
 * <p>The blueprint is turned so its front is on the north side, and keeps every block in the box, air
 * included (air is "dig this out"), but no block entity data. It goes into the world's generated
 * structures, which the game reads at once, and, run from the dev checkout, into the mod's resources.
 */
public final class PrefabCommands {
    private PrefabCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        LiteralArgumentBuilder<CommandSourceStack> save = Commands.literal("save");
        var to = Commands.argument("to", BlockPosArgument.blockPos())
                .executes(ctx -> save(ctx, null));
        for (Direction front : Direction.Plane.HORIZONTAL) {
            to.then(Commands.literal(front.getName()).executes(ctx -> save(ctx, front)));
        }
        save.then(Commands.argument("name", StringArgumentType.word())
                .then(Commands.argument("from", BlockPosArgument.blockPos()).then(to)));
        return Commands.literal("prefab")
                .then(save)
                .then(Commands.literal("give").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                Prefabs.SHIPPED.stream().map(ResourceLocation::getPath), builder))
                        .executes(PrefabCommands::give)));
    }

    private static int save(CommandContext<CommandSourceStack> ctx, @Nullable Direction front) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "name");
        if (!name.matches("[a-z0-9_]+")) {
            source.sendFailure(Component.literal("Blueprint names are lower case letters, digits and _."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        BoundingBox box = BoundingBox.fromCorners(BlockPosArgument.getLoadedBlockPos(ctx, "from"),
                BlockPosArgument.getLoadedBlockPos(ctx, "to"));
        int max = Tuning.PREFAB_MAX_SIZE;
        if (box.getXSpan() > max || box.getYSpan() > max || box.getZSpan() > max) {
            source.sendFailure(Component.literal("A blueprint can be at most " + max + " blocks along each side."));
            return 0;
        }
        if (front == null) {
            front = nearestSide(box, source.getPosition());
        }
        Direction into = front.getOpposite();
        Direction left = into.getCounterClockWise();
        boolean alongX = into.getAxis() == Direction.Axis.X;
        int width = alongX ? box.getZSpan() : box.getXSpan();
        int depth = alongX ? box.getXSpan() : box.getZSpan();
        int height = box.getYSpan();
        // The corner the blueprint starts from: the front, on the right as you look in.
        int originX = into.getStepX() < 0 || left.getStepX() < 0 ? box.maxX() : box.minX();
        int originZ = into.getStepZ() < 0 || left.getStepZ() < 0 ? box.maxZ() : box.minZ();

        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        ListTag blocks = new ListTag();
        int solid = 0;
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < width; x++) {
                    BlockPos at = new BlockPos(
                            originX + into.getStepX() * z + left.getStepX() * x,
                            box.minY() + y,
                            originZ + into.getStepZ() * z + left.getStepZ() * x);
                    BlockState state = level.getBlockState(at);
                    if (state.is(Blocks.STRUCTURE_VOID)) {
                        continue;
                    }
                    state = state.isAir() ? Blocks.AIR.defaultBlockState() : state.rotate(Prefabs.saving(into));
                    if (!state.isAir()) {
                        solid++;
                    }
                    int index = palette.computeIfAbsent(state, s -> palette.size());
                    CompoundTag block = new CompoundTag();
                    ListTag pos = new ListTag();
                    pos.add(IntTag.valueOf(x));
                    pos.add(IntTag.valueOf(y));
                    pos.add(IntTag.valueOf(z));
                    block.put("pos", pos);
                    block.putInt("state", index);
                    blocks.add(block);
                }
            }
        }
        CompoundTag tag = new CompoundTag();
        ListTag size = new ListTag();
        size.add(IntTag.valueOf(width));
        size.add(IntTag.valueOf(height));
        size.add(IntTag.valueOf(depth));
        tag.put("size", size);
        ListTag paletteTag = new ListTag();
        palette.keySet().forEach(state -> paletteTag.add(NbtUtils.writeBlockState(state)));
        tag.put("palette", paletteTag);
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        NbtUtils.addCurrentDataVersion(tag);

        ResourceLocation blueprint = RedPlanet.id(name);
        ResourceLocation templateId = Prefabs.templateId(blueprint);
        StructureTemplateManager templates = level.getStructureManager();
        templates.getOrCreate(templateId).load(level.holderLookup(Registries.BLOCK), tag);
        if (!templates.save(templateId)) {
            source.sendFailure(Component.literal("Could not write the blueprint into the world."));
            return 0;
        }
        String shipped = writeToSource(source, blueprint, tag);
        int count = solid;
        Direction saidFront = front;
        source.sendSuccess(() -> Component.literal(String.format(
                "Saved blueprint %s: %d×%d×%d (wide × high × deep), %d blocks, front %s.%s",
                name, width, height, depth, count, saidFront.getName(), shipped)), true);
        if (source.getEntity() instanceof ServerPlayer player) {
            giveKit(player, blueprint);
        }
        return count;
    }

    /** The side of the box the source is furthest out past (the nearest one, if inside). */
    private static Direction nearestSide(BoundingBox box, Vec3 from) {
        Direction best = Direction.NORTH;
        double bestOut = Double.NEGATIVE_INFINITY;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double out = switch (side) {
                case NORTH -> box.minZ() - from.z;
                case SOUTH -> from.z - (box.maxZ() + 1);
                case WEST -> box.minX() - from.x;
                default -> from.x - (box.maxX() + 1);
            };
            if (out > bestOut) {
                bestOut = out;
                best = side;
            }
        }
        return best;
    }

    /** In the dev checkout (the game run from {@code run/}), also writes the blueprint into the mod's resources. */
    private static String writeToSource(CommandSourceStack source, ResourceLocation blueprint, CompoundTag tag) {
        Path resources = source.getServer().getServerDirectory().toAbsolutePath().normalize().getParent();
        if (resources == null) {
            return "";
        }
        resources = resources.resolve("src/main/resources");
        if (!Files.isDirectory(resources)) {
            return "";
        }
        Path file = resources.resolve("data/" + blueprint.getNamespace() + "/structure/prefab/" + blueprint.getPath() + ".nbt");
        try {
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(tag, file);
            return " Also written to " + resources.getParent().getParent().getParent().relativize(file) + ".";
        } catch (IOException e) {
            RedPlanet.LOGGER.warn("Could not write blueprint {} to {}", blueprint, file, e);
            return " (Could not write it into the mod's resources.)";
        }
    }

    private static int give(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation blueprint = RedPlanet.id(StringArgumentType.getString(ctx, "name"));
        if (Prefabs.load(ctx.getSource().getLevel(), blueprint).isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("There is no blueprint called " + blueprint.getPath() + "."));
            return 0;
        }
        giveKit(player, blueprint);
        return 1;
    }

    private static void giveKit(ServerPlayer player, ResourceLocation blueprint) {
        ItemStack kit = PrefabKitItem.of(RedPlanetBlocks.PREFAB_KIT.asItem(), blueprint);
        if (!player.getInventory().add(kit)) {
            player.drop(kit, false);
        }
    }
}
