package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** De gietvorm (hoofdstuk 142, ronde 2): vult met vloeibaar ijzer en geeft na het afkoelen een ijzeren ingot. */
public class CastBlock extends BaseEntityBlock {
    public static final MapCodec<CastBlock> CODEC = simpleCodec(CastBlock::new);
    /** 0 = leeg, 1 = vloeibaar ijzer erin, 2 = een ingot klaar. */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty FILL =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("fill", 0, 2);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 6, 15);

    public CastBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILL, 0));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILL);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Rechtsklik: de ingot eruit pakken. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CastBlockEntity cast && !cast.ingot().isEmpty()) {
            player.getInventory().placeItemBackInInventory(cast.takeIngot());
        } else if (!level.isClientSide) {
            int fill = state.getValue(FILL);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(fill == 1 ? "Cast: cooling - the ingot is almost ready"
                    : "Cast: empty - it fills with molten iron through a pipe from the Smelter (a Pump must push it)"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CastBlockEntity cast) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), cast.ingot());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CastBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof CastBlockEntity cast && tickLevel instanceof ServerLevel) {
                cast.serverTick();
            }
        };
    }
}
