package com.senne.imttech.mine;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * De Proximity Mine (hoofdstuk 144): een platte schijf op de grond die als een frag afgaat als iemand te dichtbij komt.
 * Voor wie, stel je in: sluipen + rechtsklikken met een lege hand wisselt het (alleen wie hem neerzette of in de basis
 * vertrouwd is). Een half seconde na het neerzetten is hij nog onschuldig; je loopt er gewoon overheen als hij uit
 * staat voor jou.
 */
public class ProximityMineBlock extends BaseEntityBlock {
    public static final MapCodec<ProximityMineBlock> CODEC = simpleCodec(ProximityMineBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 2, 13);

    public ProximityMineBlock(Properties properties) {
        super(properties);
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

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** Hij ligt alleen op een blok met een stevige bovenkant. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                     net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProximityMineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, MineRegistry.PROXIMITY_MINE_ENTITY.get(), ProximityMineBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof ProximityMineBlockEntity mine) {
            mine.setOwner(player);
        }
    }

    /** Sluipen + lege hand: wissel voor wie hij afgaat. Zonder sluipen zeg je alleen wat er nu staat. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)
                || !(level.getBlockEntity(pos) instanceof ProximityMineBlockEntity mine)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!player.isShiftKeyDown()) {
            serverPlayer.displayClientMessage(Component.translatable("message.imttech.proximity_mine.who",
                    Component.translatable("message.imttech.proximity_mine.who." + mine.who().name().toLowerCase()))
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        if (!com.senne.imttech.security.BaseTrust.mayEdit(serverPlayer, mine)) {
            serverPlayer.displayClientMessage(Component.translatable("message.imttech.proximity_mine.not_yours")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.SUCCESS;
        }
        mine.setWho(mine.who().next());
        serverPlayer.displayClientMessage(Component.translatable("message.imttech.proximity_mine.who",
                Component.translatable("message.imttech.proximity_mine.who." + mine.who().name().toLowerCase()))
                .withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.SUCCESS;
    }
}
