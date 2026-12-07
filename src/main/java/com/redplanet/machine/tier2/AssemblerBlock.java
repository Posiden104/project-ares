package com.redplanet.machine.tier2;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.fabricator.FabricatorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jetbrains.annotations.Nullable;

/** The precision assembler: a two-block fabricator for pressurized workshops. See {@link AssemblerBlockEntity}. */
public class AssemblerBlock extends LongMachineBlock {
    public static final MapCodec<AssemblerBlock> CODEC = simpleCodec(AssemblerBlock::new);
    /** The fabricator's own property, since the fabricator's tick sets it. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty ACTIVE = FabricatorBlock.ACTIVE;

    public AssemblerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH).setValue(PART, Part.HEAD).setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isHead(state) ? new AssemblerBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !isHead(state)
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.ASSEMBLER.get(), AssemblerBlockEntity::tick);
    }

    /** Sparks off the print head while it works. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!isHead(state) || !state.getValue(ACTIVE) || random.nextInt(3) != 0) {
            return;
        }
        Direction along = tailDirection(state.getValue(FACING));
        Direction front = state.getValue(FACING);
        double t = random.nextDouble() * 1.4 - 0.2; // along the bed, from the head end into the tail
        double x = pos.getX() + 0.5 + along.getStepX() * t + front.getStepX() * 0.12;
        double z = pos.getZ() + 0.5 + along.getStepZ() * t + front.getStepZ() * 0.12;
        level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, x, pos.getY() + 0.6, z,
                (random.nextDouble() - 0.5) * 0.1, 0.05, (random.nextDouble() - 0.5) * 0.1);
    }

    @Override
    protected void spill(Level level, BlockPos head) {
        if (level.getBlockEntity(head) instanceof AssemblerBlockEntity assembler) {
            for (ItemStack stack : assembler.contents()) {
                Containers.dropItemStack(level, head.getX(), head.getY(), head.getZ(), stack);
            }
        }
    }

    @Override
    protected void open(Level level, BlockPos head, Player player) {
        if (level.getBlockEntity(head) instanceof AssemblerBlockEntity assembler) {
            // The head's position goes to the client so its menu finds the same machine.
            player.openMenu(assembler, head);
        }
    }
}
