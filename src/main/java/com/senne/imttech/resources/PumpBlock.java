package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerConnectable;
import com.senne.imttech.energy.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * De Pomp (hoofdstuk 142, stap 1 van de keten): staat op een waterblok, heeft stroom nodig en duwt water in het zeefblok
 * waar zijn voorkant naartoe kijkt. Zijn voorkant wijst van jou af (de kant waarop je kijkt als je hem neerzet).
 */
public class PumpBlock extends HorizontalDirectionalBlock implements PowerConnectable {
    public static final MapCodec<PumpBlock> CODEC = simpleCodec(PumpBlock::new);

    public PumpBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, 1);
        }
    }

    /** Elke tick: kan er water naar het zeefblok? Dan stroom betalen en pompen. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 1);
        pump(level, pos, state);
    }

    /** Eén tik pompen; geeft terug of er water is gegaan (voor de tests). */
    public static boolean pump(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        if (!(level.getBlockEntity(pos.relative(state.getValue(FACING))) instanceof SieveBlockEntity sieve) || !sieve.wantsWater()) {
            return false;
        }
        if (!PowerGrid.pay(level, pos, ImtConfig.Power.PUMP)) {
            return false;
        }
        return sieve.addWater(Math.max(1, Math.round(ImtConfig.Resources.PUMP_WATER_PER_TICK))) > 0;
    }
}
