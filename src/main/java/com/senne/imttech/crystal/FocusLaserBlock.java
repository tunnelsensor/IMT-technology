package com.senne.imttech.crystal;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.energy.PowerConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * De Focus Laser (hoofdstuk 164): een laser op een voet, met zijn lens naar één kant. Vier ervan staan rond een Crystal
 * Cradle, elk aan een eigen kant en met zijn lens naar het kristal ("een setup met langs elke kant een laser in de crystal
 * gericht"). Hij doet zelf niets: de cradle zoekt zijn vier lasers, laat ze betalen uit het stroomnet en zet ze aan en uit
 * (de stand {@link #LIT}, voor het lichtje en de gloed).
 *
 * De lens wijst van je af als je hem neerzet: ga dus buiten de kring staan en kijk naar de cradle.
 */
public class FocusLaserBlock extends HorizontalDirectionalBlock implements PowerConnectable {
    public static final MapCodec<FocusLaserBlock> CODEC = simpleCodec(FocusLaserBlock::new);

    /** Schijnt hij nu (de machine staat aan en hij heeft stroom)? */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    /** Een voet met een laserkop erop: iets smaller dan een heel blok. */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 3, 14),
            Block.box(5, 3, 5, 11, 6, 11),
            Block.box(3, 6, 3, 13, 14, 13));

    public FocusLaserBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** De lens wijst de kant op waar je naar kijkt (van je af). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
