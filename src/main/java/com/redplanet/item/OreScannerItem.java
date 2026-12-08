package com.redplanet.item;

import com.redplanet.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The ore scanner: points the way to the nearest ore.
 *
 * <ul>
 *   <li>Use: scans {@link Tuning#ORE_SCANNER_RANGE} blocks around, says how far the nearest find is and
 *       which way (on the action bar), and draws a short line of sparks toward it. Each scan spends one
 *       of the cell's {@link Tuning#ORE_SCANNER_SCANS_PER_CELL}.
 *   <li>Sneak and use in the air: opens its one slot ({@link OreScannerMenu}). With a raw ore (or any
 *       item) there, it looks only for ores that drop that item; empty, for any ore.
 *   <li>A spent cell is swapped for a fresh capacitor cell from the inventory on the next use, as a
 *       flashlight's is. Creative players need none.
 * </ul>
 */
public class OreScannerItem extends Item {
    private static final DustParticleOptions SPARK = new DustParticleOptions(new Vector3f(0.4F, 1.0F, 0.9F), 0.8F);

    /** What each ore drops, as broken by a pickaxe, worked out once per block. */
    private static final Map<Block, Set<Item>> DROPS = new ConcurrentHashMap<>();

    public OreScannerItem(Properties properties) {
        super(properties);
    }

    /** Scans left in the cell. */
    public static int charge(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.SCANNER_CHARGE.get(), Tuning.ORE_SCANNER_SCANS_PER_CELL);
    }

    /** What is in its slot: the item whose ores it looks for, or empty for any ore. */
    public static ItemStack target(ItemStack stack) {
        ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
        contents.copyInto(items);
        return items.get(0);
    }

    /** Puts an item in its slot (a copy of one), or empties it. */
    public static void setTarget(ItemStack stack, ItemStack target) {
        if (target.isEmpty()) {
            stack.remove(DataComponents.CONTAINER);
        } else {
            stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(target.copyWithCount(1))));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(new SimpleMenuProvider(
                        (id, inventory, opener) -> new OreScannerMenu(id, inventory, hand),
                        stack.getHoverName()), buf -> buf.writeEnum(hand));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            if (charge(stack) <= 0 && !recharge(stack, serverPlayer)) {
                return InteractionResultHolder.fail(stack);
            }
            scan(server, serverPlayer, stack);
            if (!player.getAbilities().instabuild) {
                stack.set(RedPlanetDataComponents.SCANNER_CHARGE.get(), charge(stack) - 1);
            }
        }
        player.getCooldowns().addCooldown(this, Tuning.ORE_SCANNER_COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Swaps the spent cell for a fresh one from the inventory. Returns whether there was one. */
    private static boolean recharge(ItemStack scanner, ServerPlayer player) {
        if (!player.getAbilities().instabuild) {
            int slot = Flashlights.findCell(player);
            if (slot < 0) {
                player.displayClientMessage(Component.translatable("message.redplanet.ore_scanner.no_cell")
                        .withStyle(ChatFormatting.RED), true);
                return false;
            }
            player.getInventory().getItem(slot).shrink(1);
        }
        scanner.set(RedPlanetDataComponents.SCANNER_CHARGE.get(), Tuning.ORE_SCANNER_SCANS_PER_CELL);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
        return true;
    }

    /** What an ore block drops when mined with a pickaxe: the items, not how many. */
    private static Set<Item> drops(ServerLevel level, BlockState state, BlockPos at) {
        return DROPS.computeIfAbsent(state.getBlock(), block -> Block.getDrops(block.defaultBlockState(), level, at, null,
                        null, new ItemStack(Items.NETHERITE_PICKAXE)).stream()
                .map(ItemStack::getItem).collect(Collectors.toUnmodifiableSet()));
    }

    private static void scan(ServerLevel level, ServerPlayer player, ItemStack stack) {
        ItemStack target = target(stack);
        BlockPos centre = player.blockPosition();
        Predicate<BlockState> wanted = target.isEmpty()
                ? state -> state.is(Tags.Blocks.ORES)
                : state -> state.is(Tags.Blocks.ORES) && drops(level, state, centre).contains(target.getItem());
        BlockPos found = nearest(level, centre, Tuning.ORE_SCANNER_RANGE, wanted);
        int left = charge(stack) - (player.getAbilities().instabuild ? 0 : 1);
        if (found == null) {
            Component what = target.isEmpty()
                    ? Component.translatable("message.redplanet.ore_scanner.any_ore")
                    : Component.translatable("message.redplanet.ore_scanner.ore_of", target.getHoverName());
            player.displayClientMessage(Component.translatable("message.redplanet.ore_scanner.none", what,
                    Tuning.ORE_SCANNER_RANGE, left).withStyle(ChatFormatting.GRAY), true);
            level.playSound(null, centre, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.5F, 0.6F);
            return;
        }
        Component name = level.getBlockState(found).getBlock().getName();
        int dx = found.getX() - centre.getX();
        int dy = found.getY() - centre.getY();
        int dz = found.getZ() - centre.getZ();
        int distance = (int) Math.round(Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz));
        Component message;
        if (dx == 0 && dz == 0) {
            // Straight up or down: no compass point to give.
            message = Component.translatable(dy > 0 ? "message.redplanet.ore_scanner.found_above"
                    : "message.redplanet.ore_scanner.found_below", name, Math.abs(dy), left);
        } else {
            Component height = dy == 0 ? Component.translatable("message.redplanet.ore_scanner.level")
                    : Component.translatable(dy > 0 ? "message.redplanet.ore_scanner.above" : "message.redplanet.ore_scanner.below", Math.abs(dy));
            message = Component.translatable("message.redplanet.ore_scanner.found", name, distance,
                    Component.translatable("message.redplanet.ore_scanner.dir." + compass(dx, dz)), height, left);
        }
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.AQUA), true);
        level.playSound(null, centre, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6F,
                0.6F + 1.4F * (1.0F - (float) distance / Tuning.ORE_SCANNER_RANGE));
        // A line of sparks from the chest toward the find, seen by the scanning player only.
        Vec3 from = player.getEyePosition().add(0, -0.4, 0);
        Vec3 way = Vec3.atCenterOf(found).subtract(from).normalize();
        for (int i = 1; i <= 8; i++) {
            Vec3 at = from.add(way.scale(0.4 * i));
            level.sendParticles(player, SPARK, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** The compass point for a heading, one of eight. */
    static String compass(int dx, int dz) {
        // Minecraft north is -z.
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        int octant = Math.floorMod((int) Math.round(angle / 45.0), 8);
        return List.of("north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west").get(octant);
    }

    /** The nearest matching block within {@code range}, skipping chunk sections that cannot hold one. */
    static @Nullable BlockPos nearest(ServerLevel level, BlockPos centre, int range, Predicate<BlockState> wanted) {
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        int minX = centre.getX() - range, maxX = centre.getX() + range;
        int minY = Math.max(level.getMinBuildHeight(), centre.getY() - range);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, centre.getY() + range);
        int minZ = centre.getZ() - range, maxZ = centre.getZ() + range;
        for (int sx = SectionPos.blockToSectionCoord(minX); sx <= SectionPos.blockToSectionCoord(maxX); sx++) {
            for (int sz = SectionPos.blockToSectionCoord(minZ); sz <= SectionPos.blockToSectionCoord(maxZ); sz++) {
                if (!level.hasChunk(sx, sz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(sx, sz);
                for (int sy = SectionPos.blockToSectionCoord(minY); sy <= SectionPos.blockToSectionCoord(maxY); sy++) {
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir() || !section.maybeHas(wanted)) {
                        continue;
                    }
                    int x0 = Math.max(minX, sx << 4), x1 = Math.min(maxX, (sx << 4) + 15);
                    int y0 = Math.max(minY, sy << 4), y1 = Math.min(maxY, (sy << 4) + 15);
                    int z0 = Math.max(minZ, sz << 4), z1 = Math.min(maxZ, (sz << 4) + 15);
                    for (int x = x0; x <= x1; x++) {
                        for (int y = y0; y <= y1; y++) {
                            for (int z = z0; z <= z1; z++) {
                                if (!wanted.test(section.getBlockState(x & 15, y & 15, z & 15))) {
                                    continue;
                                }
                                long dx = x - centre.getX(), dy = y - centre.getY(), dz = z - centre.getZ();
                                long d = dx * dx + dy * dy + dz * dz;
                                if (d < bestDistance) {
                                    bestDistance = d;
                                    best = new BlockPos(x, y, z);
                                }
                            }
                        }
                    }
                }
            }
        }
        return best;
    }

    // --- The charge, shown as a bar like durability ---

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return charge(stack) < Tuning.ORE_SCANNER_SCANS_PER_CELL;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * charge(stack) / Tuning.ORE_SCANNER_SCANS_PER_CELL);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.5F, 0.7F, 1.0F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ItemStack target = target(stack);
        tooltip.add(Component.translatable("tooltip.redplanet.ore_scanner.target",
                target.isEmpty() ? Component.translatable("message.redplanet.ore_scanner.any_ore")
                        : Component.translatable("message.redplanet.ore_scanner.ore_of", target.getHoverName()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.ore_scanner.charge", charge(stack),
                Tuning.ORE_SCANNER_SCANS_PER_CELL).withStyle(ChatFormatting.GRAY));
    }
}
