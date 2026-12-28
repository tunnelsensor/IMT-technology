package com.senne.imttech.vault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Eén stuk van een gesloten security door (hoofdstuk 167, sinds hoofdstuk 179 dun): een stalen plaat van twee pixels dik,
 * dwars op de deur. Het hoort bij de deurmotor ({@link VaultDoorBlock}) die het neerzet en weghaalt; het heeft zelf geen buit
 * en geen eigen gedrag. {@code AXIS} is de kant waar de plaat dun in is (de kijkrichting van de motor).
 */
public class VaultDoorPanelBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** In de wereld tekent VaultDoorRenderer de hele deur als één geheel; het paneel zelf tekent dan niets. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty HIDDEN =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("hidden");
    private static final VoxelShape SHAPE_Z = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape SHAPE_X = Block.box(7, 0, 0, 9, 16, 16);

    public VaultDoorPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(HIDDEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, HIDDEN);
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return state.getValue(HIDDEN) ? net.minecraft.world.level.block.RenderShape.INVISIBLE
                : net.minecraft.world.level.block.RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? SHAPE_X : SHAPE_Z;
    }

    /** Hulp voor tests en de motor: is dit een paneel van een security door? */
    public static boolean is(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof VaultDoorPanelBlock;
    }
}
