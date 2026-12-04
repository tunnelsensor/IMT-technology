package com.senne.imttech.bouwwereld;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Het spawnblok (hoofdstuk 165a, stap 5): een blok dat in een kamerbestand zegt "hier verschijnt een robot, drone, soldaat
 * of bewaker, met deze code en deze route". Jouw wens: "Ook wil ik de robotspawns met welke code ze hebben kunnen zetten."
 *
 * <ul>
 *   <li>In de bouwwereld zie je het (het beeld van een structure block met data) en open je het met een rechtsklik (met
 *       cheats, in creative). Op een kavel zet het niets neer: daar bewerk je de kamer.</li>
 *   <li>Overal anders (een gebouw in de wereld, de testplek van /bw test) zet het bij zijn eerste tick zijn wezen neer en is
 *       het daarna weg (of het wordt het dock van die robot of drone).</li>
 *   <li>In een gewone wereld is het onzichtbaar, je loopt erdoor, en het breekt niet (het is er hooguit een tel).</li>
 * </ul>
 * Het blok kijkt een kant op (FACING). Een gebouw dat gedraaid in de wereld komt, draait die mee; het spawnblok draait zijn
 * route even ver mee (zie SpawnBlocks.spawn).
 */
public class SpawnBlock extends BaseEntityBlock {
    public static final MapCodec<SpawnBlock> CODEC = simpleCodec(SpawnBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public SpawnBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Het kijkt dezelfde kant op als wie het neerzet (zo loopt een robot de kamer in). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Alleen in de bouwwereld zichtbaar. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return Bouwwereld.ENABLED ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Bouwwereld.ENABLED ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            SpawnBlocks.open(serverPlayer, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpawnBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.SPAWN_BLOCK.get(), SpawnBlockEntity::serverTick);
    }
}
