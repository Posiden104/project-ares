package com.redplanet.machine.tier2;

import com.mojang.serialization.MapCodec;
import com.redplanet.block.RedPlanetBlockEntities;
import com.redplanet.machine.recycler.RecyclerBlock;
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

/** The reclamation mill: a two-block recycler for pressurized workshops. See {@link MillBlockEntity}. */
public class MillBlock extends LongMachineBlock {
    public static final MapCodec<MillBlock> CODEC = simpleCodec(MillBlock::new);
    /** The recycler's own property, since the recycler's tick sets it. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty ACTIVE = RecyclerBlock.ACTIVE;

    public MillBlock(BlockBehaviour.Properties properties) {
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
        return isHead(state) ? new MillBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !isHead(state)
                ? null
                : createTickerHelper(type, RedPlanetBlockEntities.RECLAMATION_MILL.get(), MillBlockEntity::tick);
    }

    /** Grit thrown up out of the hopper while it grinds. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!isHead(state) || !state.getValue(ACTIVE)) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            double x = pos.getX() + 0.25 + random.nextDouble() * 0.5;
            double z = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, x, pos.getY() + 0.95, z,
                    0.0, 0.03, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.9,
                    pos.getZ() + 0.5, (random.nextDouble() - 0.5) * 0.4, 0.3, (random.nextDouble() - 0.5) * 0.4);
        }
    }

    @Override
    protected void spill(Level level, BlockPos head) {
        if (level.getBlockEntity(head) instanceof MillBlockEntity mill) {
            for (ItemStack stack : mill.contents()) {
                Containers.dropItemStack(level, head.getX(), head.getY(), head.getZ(), stack);
            }
        }
    }

    @Override
    protected void open(Level level, BlockPos head, Player player) {
        if (level.getBlockEntity(head) instanceof MillBlockEntity mill) {
            player.openMenu(mill, head);
        }
    }
}
