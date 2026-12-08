package com.redplanet.machine.hangar;

import com.mojang.serialization.Dynamic;
import com.redplanet.Tuning;
import com.redplanet.item.RedPlanetDataComponents;
import com.redplanet.rover.BuiltRoverEntity;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the Hangar Remote and the Hangar Remote Panel share: linking to a hangar controller, and pressing
 * the button. A press reaches the controller through {@link HangarBlockEntity#remote}: a bay holding air
 * is pumped into its tanks and the door opens; otherwise the door shuts and the bay fills.
 *
 * <p>Linking is done on the hangar controller, or on its door (the controller whose bay it closes is
 * found). The link is a place in a dimension ({@link RedPlanetDataComponents#HANGAR_LINK}); it works
 * within {@link Tuning#HANGAR_REMOTE_RANGE} blocks, in the same dimension, while the hangar is loaded.
 *
 * <p>The hangar key (H by default) presses a remote held in either hand, or, riding a rover built from
 * blocks, a panel built into it.
 */
public final class HangarRemote {
    private HangarRemote() {}

    /** How far round a door, in chunks, to look for the controller whose bay it closes. */
    private static final int DOOR_SEARCH_CHUNKS = 2;

    /** The controller at {@code pos}, or the one whose bay the door at {@code pos} closes off. */
    public static @Nullable HangarBlockEntity controllerAt(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof HangarBlockEntity hangar) {
            return hangar;
        }
        if (!(level.getBlockState(pos).getBlock() instanceof HangarDoorBlock)) {
            return null;
        }
        Set<BlockPos> door = new HashSet<>(HangarDoorBlock.door(level, pos));
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        for (int dx = -DOOR_SEARCH_CHUNKS; dx <= DOOR_SEARCH_CHUNKS; dx++) {
            for (int dz = -DOOR_SEARCH_CHUNKS; dz <= DOOR_SEARCH_CHUNKS; dz++) {
                if (!level.hasChunk(cx + dx, cz + dz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx + dx, cz + dz);
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof HangarBlockEntity hangar && hangar.door() != null
                            && door.contains(hangar.door())) {
                        return hangar;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Links the stack to the hangar at, or closed off by, the clicked block. Returns whether the block
     * was one to link to (said to the player either way).
     */
    public static boolean link(Level level, BlockPos clicked, ItemStack stack, @Nullable Player player) {
        boolean hangarBlock = level.getBlockEntity(clicked) instanceof HangarBlockEntity
                || level.getBlockState(clicked).getBlock() instanceof HangarDoorBlock;
        if (!hangarBlock) {
            return false;
        }
        if (level.isClientSide) {
            return true;
        }
        HangarBlockEntity hangar = controllerAt(level, clicked);
        if (hangar == null) {
            tell(player, Component.translatable("message.redplanet.hangar_remote.no_controller"), ChatFormatting.RED);
            return true;
        }
        BlockPos at = hangar.getBlockPos();
        stack.set(RedPlanetDataComponents.HANGAR_LINK.get(), GlobalPos.of(level.dimension(), at));
        tell(player, Component.translatable("message.redplanet.hangar_remote.linked", at.getX(), at.getY(), at.getZ()),
                ChatFormatting.GREEN);
        level.playSound(null, clicked, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 1.4F);
        return true;
    }

    /** Presses a remote linked to {@code link}, from {@code from} in {@code level}. */
    public static void press(ServerLevel level, @Nullable GlobalPos link, Vec3 from, @Nullable Player player) {
        if (link == null) {
            tell(player, Component.translatable("message.redplanet.hangar_remote.unlinked"), ChatFormatting.GOLD);
            return;
        }
        level.playSound(null, BlockPos.containing(from), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
        BlockPos at = link.pos();
        if (!link.dimension().equals(level.dimension()) || !level.isLoaded(at)
                || at.getCenter().distanceTo(from) > Tuning.HANGAR_REMOTE_RANGE) {
            tell(player, Component.translatable("message.redplanet.hangar_remote.out_of_range"), ChatFormatting.RED);
            return;
        }
        if (!(level.getBlockEntity(at) instanceof HangarBlockEntity hangar)) {
            tell(player, Component.translatable("message.redplanet.hangar_remote.lost"), ChatFormatting.RED);
            return;
        }
        hangar.remote(player);
    }

    /** The hangar key: a remote in hand, or a panel in the built rover being ridden. */
    public static void key(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof HangarRemoteItem) {
                press(player.serverLevel(), held.get(RedPlanetDataComponents.HANGAR_LINK.get()), player.position(), player);
                return;
            }
        }
        if (player.getVehicle() instanceof BuiltRoverEntity rover) {
            GlobalPos link = rover.hangarLink();
            if (link != null || rover.hasHangarPanel()) {
                press(player.serverLevel(), link, rover.position(), player);
                return;
            }
        }
        tell(player, Component.translatable("message.redplanet.hangar_remote.none"), ChatFormatting.GRAY);
    }

    /** The link saved in a panel's block entity data, or null. */
    public static @Nullable GlobalPos linkIn(@Nullable CompoundTag data) {
        if (data == null || !data.contains("link")) {
            return null;
        }
        Tag tag = data.get("link");
        return GlobalPos.CODEC.parse(new Dynamic<>(NbtOps.INSTANCE, tag)).result().orElse(null);
    }

    /** Writes a link into block entity data. */
    public static void writeLink(CompoundTag data, @Nullable GlobalPos link) {
        if (link != null) {
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, link).result().ifPresent(tag -> data.put("link", tag));
        }
    }

    /** A tooltip line saying where the link goes. */
    public static void tooltip(@Nullable GlobalPos link, List<Component> lines) {
        if (link == null) {
            lines.add(Component.translatable("tooltip.redplanet.hangar_remote.unlinked").withStyle(ChatFormatting.GRAY));
        } else {
            BlockPos at = link.pos();
            lines.add(Component.translatable("tooltip.redplanet.hangar_remote.linked", at.getX(), at.getY(), at.getZ())
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private static void tell(@Nullable Player player, Component message, ChatFormatting colour) {
        if (player != null) {
            player.displayClientMessage(message.copy().withStyle(colour), true);
        }
    }
}
