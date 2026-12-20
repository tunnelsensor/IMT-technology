package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.Map;

/**
 * De pijp (hoofdstuk 142, ronde 2): sluit op andere pijpen, de smelter, gietvormen en pompen aan. Hij heeft zelf geen
 * stroom; het vloeibare ijzer stroomt alleen als er een Pomp met stroom tegen het pijpennet staat (zie
 * {@link SmelterBlockEntity}).
 */
public class PipeBlock extends Block {
    public static final MapCodec<PipeBlock> CODEC = simpleCodec(PipeBlock::new);
    public static final Map<Direction, BooleanProperty> SIDES = Map.of(
            Direction.NORTH, BooleanProperty.create("north"), Direction.EAST, BooleanProperty.create("east"),
            Direction.SOUTH, BooleanProperty.create("south"), Direction.WEST, BooleanProperty.create("west"),
            Direction.UP, BooleanProperty.create("up"), Direction.DOWN, BooleanProperty.create("down"));
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);

    public PipeBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty side : SIDES.values()) {
            state = state.setValue(side, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
    }

    private static boolean connects(BlockGetter level, BlockPos pos, Direction dir) {
        BlockState other = level.getBlockState(pos.relative(dir));
        return other.getBlock() instanceof PipeBlock || other.getBlock() instanceof CastBlock
                || other.getBlock() instanceof SmelterBlock || other.getBlock() instanceof PumpBlock || other.getBlock() instanceof SieveBlock;
    }

    private BlockState withSides(BlockGetter level, BlockPos pos) {
        BlockState state = defaultBlockState();
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            state = state.setValue(side.getValue(), connects(level, pos, side.getKey()));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withSides(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                     BlockPos neighborPos) {
        return state.setValue(SIDES.get(dir), connects(level, pos, dir));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE;
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            if (state.getValue(side.getValue())) {
                Direction d = side.getKey();
                shape = Shapes.or(shape, Block.box(d.getStepX() == 1 ? 11 : d.getStepX() == -1 ? 0 : 5,
                        d.getStepY() == 1 ? 11 : d.getStepY() == -1 ? 0 : 5, d.getStepZ() == 1 ? 11 : d.getStepZ() == -1 ? 0 : 5,
                        d.getStepX() == 1 ? 16 : d.getStepX() == -1 ? 5 : 11, d.getStepY() == 1 ? 16 : d.getStepY() == -1 ? 5 : 11,
                        d.getStepZ() == 1 ? 16 : d.getStepZ() == -1 ? 5 : 11));
            }
        }
        return shape;
    }
}
