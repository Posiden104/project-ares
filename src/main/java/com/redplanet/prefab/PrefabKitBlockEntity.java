package com.redplanet.prefab;

import com.redplanet.Tuning;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.item.RedPlanetDataComponents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * The kit's state: which blueprint, the building's blocks where they go in the world, what has been
 * loaded into it, and how far the build has got.
 *
 * <p>What it needs is counted from the world: a block already standing where the blueprint wants it
 * costs nothing, so a kit picked up halfway and put back in the same place carries on.
 */
public class PrefabKitBlockEntity extends BlockEntity {
    /** What a kit is doing. The order is the sync order: don't reorder. */
    public enum Phase {
        /** Its blueprint is missing (or none was set). */
        NO_BLUEPRINT,
        /** Waiting to be loaded with blocks. */
        LOADING,
        /** Something in the way can't be dug out. */
        BLOCKED,
        BUILDING
    }

    /** One block of the building: an offset from the kit and what goes there (air: dig it out). */
    public record Step(BlockPos offset, BlockState state) {}

    private @Nullable ResourceLocation blueprint;
    /** The items loaded and not yet placed. */
    private final Map<Item, Integer> stored = new LinkedHashMap<>();
    /** How far along the steps the build is. */
    private int cursor;
    private boolean building;

    // Worked out from the blueprint, not saved.
    private @Nullable List<Step> plan;
    private @Nullable Direction planFacing;
    private final Map<Item, Integer> needed = new LinkedHashMap<>();
    private int blocked;
    private Phase phase = Phase.LOADING;
    private boolean planSynced;
    private int recountIn;
    private boolean dirty;

    // The client's copy.
    private @Nullable AABB bounds;

    public PrefabKitBlockEntity(BlockPos pos, BlockState state) {
        super(RedPlanetBlockEntities.PREFAB_KIT.get(), pos, state);
    }

    public @Nullable ResourceLocation blueprint() {
        return blueprint;
    }

    public Phase phase() {
        return phase;
    }

    public List<Step> plan() {
        return plan == null ? List.of() : plan;
    }

    public Map<Item, Integer> needed() {
        return needed;
    }

    /** How many of {@code item} are loaded, counting its alternatives (a viewport for a door). */
    public int stored(Item item) {
        int total = 0;
        for (Item one : Prefabs.alternatives(item)) {
            total += stored.getOrDefault(one, 0);
        }
        return total;
    }

    /**
     * The block to build {@code target} from: itself if it is loaded (or nothing is paid for it),
     * else whichever alternative is. A door's free top half follows the half under it.
     */
    private BlockState chooseBlock(BlockState target, @Nullable Prefabs.Cost cost, BlockPos at) {
        List<Block> group = Prefabs.alternatives(target.getBlock());
        if (group.size() == 1) {
            return target;
        }
        if (cost == null) {
            BlockState below = level.getBlockState(at.below());
            return group.contains(below.getBlock()) ? below.getBlock().withPropertiesOf(target) : target;
        }
        if (stored.getOrDefault(target.getBlock().asItem(), 0) >= cost.count()) {
            return target;
        }
        for (Block one : group) {
            if (stored.getOrDefault(one.asItem(), 0) >= cost.count()) {
                return one.withPropertiesOf(target);
            }
        }
        return target;
    }

    public int blocked() {
        return blocked;
    }

    /** True once it has started building, after which it can't be turned. */
    public boolean started() {
        return building || cursor > 0;
    }

    /** The space the building takes, for drawing the ghost (client). */
    public AABB bounds() {
        return bounds == null ? new AABB(worldPosition) : bounds;
    }

    // ------------------------------------------------------------------ the server's side

    static void serverTick(Level level, BlockPos pos, BlockState state, PrefabKitBlockEntity kit) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        Direction facing = state.getValue(PrefabKitBlock.FACING);
        if (kit.planFacing != facing) {
            kit.makePlan(server, facing);
        }
        if (kit.plan == null) {
            // No blueprint: nothing to do but tell the client so.
        } else if (kit.building) {
            kit.build(server);
        } else if (--kit.recountIn <= 0) {
            kit.recount();
            if (kit.phase == Phase.LOADING && kit.hasEverything()) {
                kit.building = true;
                kit.cursor = 0;
                kit.phase = Phase.BUILDING;
                kit.dirty = true;
                level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
        }
        if (kit.dirty && level.getGameTime() % 5 == 0) {
            kit.dirty = false;
            kit.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Works out where each block goes from the blueprint and the way the kit faces. */
    private void makePlan(ServerLevel level, Direction facing) {
        planFacing = facing;
        planSynced = false;
        dirty = true;
        recountIn = 0;
        Optional<Prefabs.Blueprint> loaded = blueprint == null ? Optional.empty() : Prefabs.load(level, blueprint);
        if (loaded.isEmpty()) {
            plan = null;
            phase = Phase.NO_BLUEPRINT;
            needed.clear();
            return;
        }
        Prefabs.Blueprint print = loaded.get();
        List<Step> steps = new ArrayList<>(print.entries().size());
        for (Prefabs.Entry entry : print.entries()) {
            steps.add(new Step(Prefabs.offset(print, facing, entry.pos()), entry.state().rotate(Prefabs.placing(facing))));
        }
        plan = steps;
        // A kit loaded from a save may already be building.
        phase = building ? Phase.BUILDING : Phase.LOADING;
        recount();
    }

    /** Counts what is still to place and what is in the way. */
    private void recount() {
        recountIn = Tuning.PREFAB_RECOUNT_INTERVAL;
        Map<Item, Integer> before = new LinkedHashMap<>(needed);
        int blockedBefore = blocked;
        needed.clear();
        blocked = 0;
        for (Step step : plan()) {
            BlockPos at = worldPosition.offset(step.offset());
            BlockState current = level.getBlockState(at);
            if (step.state().isAir()) {
                if (!current.isAir() && unbreakable(current, at)) {
                    blocked++;
                }
                continue;
            }
            if (Prefabs.matches(current, step.state().getBlock())) {
                continue;
            }
            if (!current.isAir() && !current.canBeReplaced() && unbreakable(current, at)) {
                blocked++;
            }
            Prefabs.Cost cost = Prefabs.cost(step.state());
            if (cost != null) {
                needed.merge(cost.item(), cost.count(), Integer::sum);
            }
        }
        if (!building) {
            phase = blocked > 0 ? Phase.BLOCKED : Phase.LOADING;
        }
        if (!before.equals(needed) || blockedBefore != blocked) {
            dirty = true;
        }
    }

    private boolean unbreakable(BlockState state, BlockPos at) {
        return state.getDestroySpeed(level, at) < 0.0F || state.is(com.redplanet.block.RedPlanetBlocks.PREFAB_KIT.get());
    }

    private boolean hasEverything() {
        for (Map.Entry<Item, Integer> need : needed.entrySet()) {
            if (stored(need.getKey()) < need.getValue()) {
                return false;
            }
        }
        return true;
    }

    /** One tick of building: steps past what is already right, then places (or digs out) one block. */
    private void build(ServerLevel level) {
        List<Step> steps = plan();
        int skipped = 0;
        int placed = 0;
        while (cursor < steps.size()) {
            Step step = steps.get(cursor);
            BlockPos at = worldPosition.offset(step.offset());
            BlockState current = level.getBlockState(at);
            BlockState target = step.state();
            boolean done = target.isAir() ? current.isAir() : Prefabs.matches(current, target.getBlock());
            if (done || (!current.isAir() && unbreakable(current, at))) {
                cursor++;
                if (++skipped >= Tuning.PREFAB_SKIPS_PER_TICK) {
                    return;
                }
                continue;
            }
            if (placed >= Tuning.PREFAB_BLOCKS_PER_TICK) {
                return;
            }
            if (target.isAir()) {
                digOut(level, at, current);
                cursor++;
                placed++;
                continue;
            }
            Prefabs.Cost cost = Prefabs.cost(target);
            if (cost != null && stored(cost.item()) < cost.count()) {
                // Someone took a built block away, or the count changed: wait to be loaded again.
                stopBuilding();
                return;
            }
            if (!target.getCollisionShape(level, at).isEmpty()
                    && !level.getEntitiesOfClass(LivingEntity.class, new AABB(at), LivingEntity::isAlive).isEmpty()) {
                return; // someone is standing there: wait for them to move
            }
            if (!current.isAir() && !current.canBeReplaced()) {
                digOut(level, at, current);
            }
            BlockState placing = chooseBlock(target, cost, at);
            level.setBlock(at, placing, Block.UPDATE_ALL);
            if (cost != null) {
                take(placing.getBlock().asItem(), cost.count());
                needed.computeIfPresent(cost.item(), (item, n) -> n > cost.count() ? n - cost.count() : null);
            }
            SoundType sound = target.getSoundType(level, at, null);
            level.playSound(null, at, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 4.0F,
                    sound.getPitch() * 0.8F);
            dirty = true;
            cursor++;
            placed++;
        }
        // Through the whole plan: check nothing was missed or knocked down while building.
        building = false;
        cursor = 0;
        recount();
        if (needed.isEmpty() && blocked == 0) {
            finish(level);
        } else {
            stopBuilding();
        }
    }

    private void stopBuilding() {
        building = false;
        cursor = 0;
        recount();
        dirty = true;
    }

    /** Breaks what is in the way; what it drops comes out at the kit. */
    private void digOut(ServerLevel level, BlockPos at, BlockState current) {
        BlockEntity blockEntity = level.getBlockEntity(at);
        List<ItemStack> drops = Block.getDrops(current, level, at, blockEntity);
        level.levelEvent(2001, at, Block.getId(current));
        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (ItemStack drop : drops) {
            Block.popResource(level, worldPosition, drop);
        }
    }

    /** The building is up: what is left over comes out, and the kit is used up. */
    private void finish(ServerLevel level) {
        spill();
        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.2F);
        level.levelEvent(2001, worldPosition, Block.getId(getBlockState()));
        level.removeBlock(worldPosition, false);
    }

    /** Drops whatever has been loaded and not placed. */
    void spill() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (Map.Entry<Item, Integer> entry : stored.entrySet()) {
            int left = entry.getValue();
            while (left > 0) {
                ItemStack stack = new ItemStack(entry.getKey(), Math.min(left, entry.getKey().getDefaultMaxStackSize()));
                left -= stack.getCount();
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                        worldPosition.getZ() + 0.5, stack);
            }
        }
        stored.clear();
    }

    private void take(Item item, int count) {
        stored.computeIfPresent(item, (key, n) -> n > count ? n - count : null);
    }

    /** How many of this item it would still take; an alternative fills its group's need. */
    private int room(Item item) {
        Item counted = Prefabs.alternatives(item).get(0);
        return Math.max(0, needed.getOrDefault(counted, 0) - stored(item));
    }

    /** Takes what it needs from the stack (all of it, but not from the stack, in creative). */
    int insert(ItemStack stack, boolean creative) {
        if (plan == null) {
            return 0;
        }
        int taken = Math.min(room(stack.getItem()), stack.getCount());
        if (taken <= 0) {
            return 0;
        }
        stored.merge(stack.getItem(), taken, Integer::sum);
        if (!creative) {
            stack.shrink(taken);
        }
        recountIn = 0;
        dirty = true;
        setChanged();
        return taken;
    }

    /** Empty-handed use: everything it needs from the player's inventory (or, in creative, everything). */
    void loadFrom(Player player) {
        if (phase == Phase.NO_BLUEPRINT) {
            player.displayClientMessage(Component.translatable("message.redplanet.prefab.no_blueprint"), true);
            return;
        }
        int total = 0;
        if (player.getAbilities().instabuild) {
            for (Item item : List.copyOf(needed.keySet())) {
                int room = room(item);
                if (room > 0) {
                    stored.merge(item, room, Integer::sum);
                    total += room;
                }
            }
        } else {
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.isEmpty()) {
                    total += insert(stack, false);
                }
            }
        }
        if (total > 0) {
            recountIn = 0;
            dirty = true;
            setChanged();
            reportLoaded(player, total);
        } else if (building) {
            player.displayClientMessage(Component.translatable("message.redplanet.prefab.building"), true);
        } else {
            player.displayClientMessage(Component.translatable("message.redplanet.prefab.nothing_needed"), true);
        }
    }

    void reportLoaded(Player player, int count) {
        int missing = 0;
        for (Item item : needed.keySet()) {
            missing += room(item);
        }
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 0.9F);
        player.displayClientMessage(missing > 0
                ? Component.translatable("message.redplanet.prefab.loaded", count, missing)
                : Component.translatable("message.redplanet.prefab.loaded_all", count), true);
    }

    /** The client's guess at whether a use with this stack will load it. */
    boolean wantsOnClient(ItemStack stack) {
        return room(stack.getItem()) > 0;
    }

    // ------------------------------------------------------------------ saving and syncing

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (blueprint != null) {
            tag.putString("blueprint", blueprint.toString());
        }
        tag.put("stored", writeCounts(stored));
        tag.putInt("cursor", cursor);
        tag.putBoolean("building", building);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        blueprint = tag.contains("blueprint") ? ResourceLocation.tryParse(tag.getString("blueprint")) : null;
        readCounts(tag.getList("stored", Tag.TAG_COMPOUND), stored);
        cursor = tag.getInt("cursor");
        building = tag.getBoolean("building");
        // From the server's update packets only:
        if (tag.contains("needed")) {
            readCounts(tag.getList("needed", Tag.TAG_COMPOUND), needed);
            phase = Phase.values()[Math.min(tag.getByte("phase"), Phase.values().length - 1)];
            blocked = tag.getInt("blocked");
        }
        if (tag.contains("plan_offsets")) {
            int[] offsets = tag.getIntArray("plan_offsets");
            int[] states = tag.getIntArray("plan_states");
            List<Step> steps = new ArrayList<>(offsets.length);
            AABB box = new AABB(worldPosition);
            for (int i = 0; i < offsets.length && i < states.length; i++) {
                BlockPos offset = unpack(offsets[i]);
                steps.add(new Step(offset, Block.stateById(states[i])));
                box = box.minmax(new AABB(worldPosition.offset(offset)));
            }
            plan = steps;
            bounds = box;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return syncTag(true);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        boolean withPlan = !planSynced;
        planSynced = true;
        return ClientboundBlockEntityDataPacket.create(this, (blockEntity, registries) -> syncTag(withPlan));
    }

    private CompoundTag syncTag(boolean withPlan) {
        CompoundTag tag = new CompoundTag();
        if (blueprint != null) {
            tag.putString("blueprint", blueprint.toString());
        }
        tag.put("stored", writeCounts(stored));
        tag.put("needed", writeCounts(needed));
        tag.putByte("phase", (byte) phase.ordinal());
        tag.putInt("blocked", blocked);
        tag.putBoolean("building", building);
        if (withPlan && plan != null) {
            int[] offsets = new int[plan.size()];
            int[] states = new int[plan.size()];
            for (int i = 0; i < plan.size(); i++) {
                offsets[i] = pack(plan.get(i).offset());
                states[i] = Block.getId(plan.get(i).state());
            }
            tag.putIntArray("plan_offsets", offsets);
            tag.putIntArray("plan_states", states);
        }
        return tag;
    }

    private static int pack(BlockPos offset) {
        return ((offset.getX() + 512) & 1023) << 20 | ((offset.getY() + 512) & 1023) << 10 | ((offset.getZ() + 512) & 1023);
    }

    private static BlockPos unpack(int packed) {
        return new BlockPos((packed >> 20 & 1023) - 512, (packed >> 10 & 1023) - 512, (packed & 1023) - 512);
    }

    private static ListTag writeCounts(Map<Item, Integer> counts) {
        ListTag list = new ListTag();
        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            CompoundTag one = new CompoundTag();
            one.putString("id", BuiltInRegistries.ITEM.getKey(entry.getKey()).toString());
            one.putInt("count", entry.getValue());
            list.add(one);
        }
        return list;
    }

    private static void readCounts(ListTag list, Map<Item, Integer> into) {
        into.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(one.getString("id"));
            if (id != null && one.getInt("count") > 0) {
                BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> into.put(item, one.getInt("count")));
            }
        }
    }

    // The blueprint rides on the item, so a kit picked up still knows what it builds.
    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        blueprint = components.get(RedPlanetDataComponents.BLUEPRINT.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (blueprint != null) {
            components.set(RedPlanetDataComponents.BLUEPRINT.get(), blueprint);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("blueprint");
    }
}
