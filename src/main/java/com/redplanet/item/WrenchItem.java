package com.redplanet.item;

import com.redplanet.RedPlanetTags;
import com.redplanet.habitat.DuctBlock;
import com.redplanet.habitat.DuctNetworks;
import com.redplanet.power.PowerNetworks;
import com.redplanet.power.MachineSides;
import com.redplanet.power.SealedCableBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * A wrench. Tagged {@code c:tools/wrench}, like the wrenches of other tech mods, so theirs work on our
 * machines and ours on theirs wherever they check the tag.
 *
 * <p>It has a mode, kept on the stack: <b>items</b>, <b>power</b> (the default) or <b>gas</b>. It sets
 * only that kind of connection, so one face can take power, give items and pass gas.
 *
 * <ul>
 *   <li><b>Use</b> on a machine's face: steps that face's setting for the current mode through what the
 *       machine allows: in, out, both, or disconnected ({@link MachineSides}). On a sealed cable (power)
 *       or a duct (gas) it connects or disconnects the face. A disconnected face joins nothing.
 *   <li><b>Sneak-use in the air</b>: the next mode, items, power, gas, and round again.
 *   <li><b>Sneak-use</b> on any Red Planet machine ({@link RedPlanetTags#WRENCH_PICKUP}): picks it up
 *       at once, into your inventory, with whatever it carries as an item (a battery's charge).
 * </ul>
 */
public class WrenchItem extends Item {
    public WrenchItem(Item.Properties properties) {
        super(properties);
    }

    /**
     * Runs before the block's own use, so a wrench sets a fabricator's face instead of opening it.
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (player != null && !player.isSecondaryUseActive() && config(stack)) {
            // Config mode: what the machine does, not how it connects.
            if (!level.isClientSide) {
                configure(level, pos, state, player, context.getClickedFace(), stack);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player != null && !player.isSecondaryUseActive()
                && state.getBlock() instanceof com.redplanet.block.Wrenchable wrenchable) {
            // A block with settings of its own: the trim panel's band, the emergency light's mode.
            if (!level.isClientSide) {
                wrenchable.wrench(level, pos, state, player, context.getClickedFace());
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player != null && !player.isSecondaryUseActive()
                && state.getBlock() instanceof com.redplanet.block.SupplyLockerBlock) {
            // A locker: step what it does for the machines beside it.
            if (!level.isClientSide) {
                com.redplanet.block.SupplyLockerBlock.Link link =
                        state.getValue(com.redplanet.block.SupplyLockerBlock.LINK).next();
                level.setBlock(pos, state.setValue(com.redplanet.block.SupplyLockerBlock.LINK, link), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1.4F);
                player.displayClientMessage(Component.translatable("message.redplanet.locker.link",
                        Component.translatable("locker.redplanet.link." + link.getSerializedName())), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean pipe = com.redplanet.fluid.FluidNetworks.isPipe(state);
        boolean duct = DuctNetworks.isDuct(state) || pipe;
        if (player == null || !(duct || state.is(RedPlanetTags.WRENCH_PICKUP))) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            if (duct) {
                return InteractionResult.PASS; // not a machine: sneaking changes the wrench's mode instead
            }
            if (!level.isClientSide && level instanceof ServerLevel server) {
                pickUp(server, pos, state, (ServerPlayer) player, stack);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        Direction face = context.getClickedFace();
        MachineSides.Resource resource = mode(stack);
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (state.getBlock() instanceof SealedCableBlock) {
            if (resource != MachineSides.Resource.POWER) {
                hasNone(player, state, resource);
            } else {
                boolean open = SealedCableBlock.toggle(level, pos, state, face);
                feedback(level, pos, player, face, resource, open
                        ? MachineSides.Mode.INPUT_OUTPUT.label() : MachineSides.Mode.DISABLED.label(), open);
            }
            return InteractionResult.SUCCESS;
        }
        if (pipe) {
            if (resource != MachineSides.Resource.FLUIDS) {
                hasNone(player, state, resource);
            } else {
                if (state.getBlock() instanceof com.redplanet.fluid.FluidPipeBlock) {
                    face = DuctBlock.armAt(context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()), face, 5.0 / 16.0);
                }
                boolean open = com.redplanet.fluid.FluidPipeBlock.toggle(level, pos, state, face);
                feedback(level, pos, player, face, resource, open
                        ? Component.translatable("wrench.redplanet.joined") : MachineSides.Mode.DISABLED.label(), open);
            }
            return InteractionResult.SUCCESS;
        }
        if (duct) {
            if (resource != MachineSides.Resource.GAS) {
                hasNone(player, state, resource);
            } else {
                // On a pipe duct, a click on an arm means that arm, whichever of its sides was hit.
                if (state.getBlock() instanceof DuctBlock) {
                    face = DuctBlock.armAt(context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()), face);
                }
                boolean open = DuctBlock.toggle(level, pos, state, face);
                feedback(level, pos, player, face, resource, open
                        ? Component.translatable("wrench.redplanet.joined") : MachineSides.Mode.DISABLED.label(), open);
            }
            return InteractionResult.SUCCESS;
        }
        BlockPos owner = owner(pos, state);
        if (level.getBlockEntity(owner) instanceof MachineSides.Holder holder) {
            if (!holder.sides().has(resource)) {
                hasNone(player, state, resource);
            } else {
                MachineSides.Mode mode = holder.sides().cycle(resource, face);
                refreshFace(level, owner, face);
                if (!owner.equals(pos)) {
                    refreshFace(level, pos, face);
                }
                feedback(level, pos, player, face, resource, mode.label(), mode != MachineSides.Mode.DISABLED);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** Sneak-use in the air (or at something it does nothing to): the next mode, items, power, gas. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            // Items, power, gas, fluids, config, and round again.
            Component label;
            if (config(stack)) {
                stack.remove(RedPlanetDataComponents.WRENCH_CONFIG.get());
                stack.set(RedPlanetDataComponents.WRENCH_MODE.get(), MachineSides.Resource.ITEMS);
                label = MachineSides.Resource.ITEMS.label().copy().withStyle(colour(MachineSides.Resource.ITEMS));
            } else if (mode(stack) == MachineSides.Resource.FLUIDS) {
                stack.set(RedPlanetDataComponents.WRENCH_CONFIG.get(), true);
                label = configLabel();
            } else {
                MachineSides.Resource next = mode(stack).next();
                stack.set(RedPlanetDataComponents.WRENCH_MODE.get(), next);
                label = next.label().copy().withStyle(colour(next));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
            player.displayClientMessage(Component.translatable("message.redplanet.wrench.mode", label), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Whether the wrench is in config mode. */
    public static boolean config(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.WRENCH_CONFIG.get(), false);
    }

    public static Component configLabel() {
        return Component.translatable("wrench.redplanet.mode.config").withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    /**
     * Config mode on a block: an electrolyzer's face steps through oxygen, hydrogen and nothing; an
     * airlock controller, then doors, tanks or a block top inside the airlock, link them
     * ({@link com.redplanet.habitat.AirlockLinks}).
     */
    private static void configure(Level level, BlockPos pos, BlockState state, Player player, Direction face, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof com.redplanet.machine.water.ElectrolyzerBlockEntity electrolyzer) {
            com.redplanet.gas.Gas gas = electrolyzer.cycleFace(face);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1.4F);
            player.displayClientMessage(configLine(face, gasLabel(gas)), true);
            return;
        }
        if (com.redplanet.habitat.AirlockLinks.wrench(level, pos, state, player, face, stack)) {
            return;
        }
        if (com.redplanet.display.DisplayLinks.wrench(level, pos, state, player)) {
            return;
        }
        player.displayClientMessage(Component.translatable("message.redplanet.wrench.config_none",
                state.getBlock().getName()), true);
    }

    /** "Oxygen", "Hydrogen" or "Nothing": what an electrolyzer face gives out. */
    public static Component gasLabel(@org.jetbrains.annotations.Nullable com.redplanet.gas.Gas gas) {
        return Component.translatable(gas == null ? "wrench.redplanet.gas_out.none"
                : gas == com.redplanet.gas.Gas.H2 ? "wrench.redplanet.gas_out.h2" : "wrench.redplanet.gas_out.o2");
    }

    /** What a wrench in config mode would show for this face, or null where it does nothing. */
    public static @org.jetbrains.annotations.Nullable Component configSetting(
            net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state, Direction face) {
        if (level.getBlockEntity(pos) instanceof com.redplanet.machine.water.ElectrolyzerBlockEntity electrolyzer) {
            return gasLabel(electrolyzer.gasOut(face));
        }
        return null;
    }

    /** "North face · Gas out: Hydrogen". */
    public static Component configLine(Direction face, Component setting) {
        return Component.translatable("message.redplanet.wrench.face",
                Component.translatable("power.redplanet.face." + face.getSerializedName()),
                Component.translatable("wrench.redplanet.gas_out").withStyle(ChatFormatting.LIGHT_PURPLE), setting);
    }

    /** What this wrench sets: power unless it has been changed. */
    public static MachineSides.Resource mode(ItemStack stack) {
        return stack.getOrDefault(RedPlanetDataComponents.WRENCH_MODE.get(), MachineSides.Resource.POWER);
    }

    /** The mode's colour, as on the wrench's band: blue items, yellow power, green gas. */
    public static ChatFormatting colour(MachineSides.Resource resource) {
        return switch (resource) {
            case ITEMS -> ChatFormatting.BLUE;
            case POWER -> ChatFormatting.YELLOW;
            case GAS -> ChatFormatting.GREEN;
            case FLUIDS -> ChatFormatting.AQUA;
        };
    }

    /**
     * What a wrench in {@code resource} mode would show for this face, read from what the level has
     * (so it works on the client too, where machines are sent their face settings). Null if the wrench
     * does nothing there in that mode. Used by the aimed-face readout and the look-at tooltips.
     */
    public static @org.jetbrains.annotations.Nullable Component faceSetting(
            net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state, Direction face,
            MachineSides.Resource resource) {
        if (state.getBlock() instanceof SealedCableBlock) {
            return resource != MachineSides.Resource.POWER ? null
                    : SealedCableBlock.isOpen(state, face) ? MachineSides.Mode.INPUT_OUTPUT.label() : MachineSides.Mode.DISABLED.label();
        }
        if (com.redplanet.fluid.FluidNetworks.isPipe(state)) {
            return resource != MachineSides.Resource.FLUIDS ? null
                    : DuctBlock.isCut(state, face) ? MachineSides.Mode.DISABLED.label() : Component.translatable("wrench.redplanet.joined");
        }
        if (DuctNetworks.isDuct(state)) {
            return resource != MachineSides.Resource.GAS ? null
                    : DuctBlock.isCut(state, face) ? MachineSides.Mode.DISABLED.label() : Component.translatable("wrench.redplanet.joined");
        }
        BlockPos owner = owner(pos, state);
        if (level.getBlockEntity(owner) instanceof MachineSides.Holder holder && holder.sides().has(resource)) {
            return holder.sides().get(resource, face).label();
        }
        return null;
    }

    /** The block holding a machine's settings: a tank's or drill rig's lower half, a charging pad's heart, a tier 2 machine's head, or the block itself. */
    private static BlockPos owner(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof com.redplanet.habitat.StorageTankBlock) {
            return com.redplanet.habitat.StorageTankBlock.lowerPos(pos, state);
        }
        if (state.getBlock() instanceof com.redplanet.machine.drill.DrillRigBlock) {
            return com.redplanet.machine.drill.DrillRigBlock.lowerPos(pos, state);
        }
        if (state.getBlock() instanceof com.redplanet.rover.ChargingPadBlock) {
            return com.redplanet.rover.ChargingPadBlock.heart(pos, state);
        }
        if (state.getBlock() instanceof com.redplanet.machine.tier2.LongMachineBlock) {
            return com.redplanet.machine.tier2.LongMachineBlock.head(pos, state);
        }
        return pos;
    }

    /** "North face · Gas: Input", as the click feedback and the aimed-face readout say it. */
    public static Component faceLine(Direction face, MachineSides.Resource resource, Component setting) {
        return Component.translatable("message.redplanet.wrench.face",
                Component.translatable("power.redplanet.face." + face.getSerializedName()),
                resource.label().copy().withStyle(colour(resource)), setting);
    }

    /** "Recycler has no gas connection", and nothing changes. */
    private static void hasNone(Player player, BlockState state, MachineSides.Resource resource) {
        player.displayClientMessage(Component.translatable("message.redplanet.wrench.none",
                state.getBlock().getName(), Component.translatable("wrench.redplanet.kind." + resource.getSerializedName())), true);
    }

    /**
     * After a face changes: other mods' capability caches, our network cache, and the cable on that
     * face (whose arm depends on whether this face answers) all need to look again.
     */
    private static void refreshFace(Level level, BlockPos pos, Direction face) {
        level.invalidateCapabilities(pos);
        PowerNetworks.invalidate(level, pos);
        DuctNetworks.invalidate(level, pos);
        BlockPos neighbour = pos.relative(face);
        BlockState there = level.getBlockState(neighbour);
        BlockState updated = Block.updateFromNeighbourShapes(there, level, neighbour);
        if (updated != there) {
            level.setBlock(neighbour, updated, Block.UPDATE_ALL);
        }
        level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
    }

    /** "North face - Items: Input/Output", and a click. */
    private static void feedback(Level level, BlockPos pos, Player player, Direction face,
            MachineSides.Resource resource, Component mode, boolean on) {
        level.playSound(null, pos, on ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, 0.5F, 1.4F);
        player.displayClientMessage(faceLine(face, resource, mode), true);
    }

    /**
     * Picks a machine up whole: its own drops (with their components, so a battery keeps its charge)
     * go straight into the inventory, or at the player's feet if it is full. A machine's stored items
     * spill as they would if it were mined.
     */
    private static void pickUp(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, ItemStack wrench) {
        BlockPos owner = owner(pos, state);
        if (!owner.equals(pos)) {
            // A tank's lower half, a charging pad's heart: that block is the machine, the rest go with it.
            pos = owner;
            BlockState there = level.getBlockState(pos);
            if (there.getBlock() != state.getBlock()) {
                return;
            }
            state = there;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, wrench);
        // Removing the block runs its onRemove, which empties any inventory into the world.
        if (!level.removeBlock(pos, false)) {
            return;
        }
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        level.levelEvent(2001, pos, Block.getId(state)); // the break particles and sound
        if (!player.isCreative()) {
            for (ItemStack drop : drops) {
                if (!player.getInventory().add(drop)) {
                    player.drop(drop, false);
                }
            }
        }
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MachineSides.Resource mode = mode(stack);
        tooltip.add(Component.translatable("tooltip.redplanet.wrench.mode",
                config(stack) ? configLabel() : mode.label().copy().withStyle(colour(mode)))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.wrench").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.wrench.change").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.redplanet.wrench.pickup").withStyle(ChatFormatting.GRAY));
    }
}
