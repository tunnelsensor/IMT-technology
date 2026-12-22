package com.senne.imttech.bouwwereld;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.structures.Connectors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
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
 * Het connectorblok (/bw connector): in een kamerbestand zegt het welke kamers eraan moeten hangen en met welke offset (zie
 * {@link Connectors}). In de bouwwereld zie je het en open je het met een rechtsklik (met cheats, in creative); in een gebouw in
 * de wereld is het onzichtbaar en haalt het zichzelf bij de eerste tick weg, na het plaatsen van het gebouw.
 */
public class ConnectorBlock extends BaseEntityBlock {
    public static final MapCodec<ConnectorBlock> CODEC = simpleCodec(ConnectorBlock::new);

    public ConnectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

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
            if (!(serverPlayer.hasPermissions(2) && serverPlayer.isCreative())) {
                serverPlayer.displayClientMessage(Component.literal("Only in creative, with cheats (the build world)."), true);
            } else if (level.getBlockEntity(pos) instanceof ConnectorBlockEntity block) {
                com.senne.imttech.network.ModNetwork.sendTo(serverPlayer,
                        new com.senne.imttech.network.ConnectorOpenPayload(pos.immutable(), Connectors.format(block.links()),
                                roomsNextTo(serverPlayer.serverLevel(), pos)));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Wat je in het vakje "Room" kunt kiezen: "next" en de kamers van hetzelfde gebouw als de kavel waar dit blok staat. */
    private static java.util.List<String> roomsNextTo(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        java.util.List<String> rooms = new java.util.ArrayList<>();
        rooms.add(Connectors.NEXT);
        Kavels kavels = Kavels.get(level);
        Kavels.Kavel here = kavels.at(pos);
        for (Kavels.Kavel kavel : kavels.all()) {
            if (here == null || kavel.building().equals(here.building())) {
                String name = kavel.name().contains("/") ? kavel.name().substring(kavel.name().indexOf('/') + 1) : kavel.name();
                if (name.matches("[a-z0-9_]{1,40}") && !rooms.contains(name) && rooms.size() < 64) {
                    rooms.add(name);
                }
            }
        }
        java.util.Collections.sort(rooms); // alfabetisch (next staat er gewoon tussen)
        return rooms;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConnectorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.CONNECTOR_BLOCK.get(), ConnectorBlockEntity::serverTick);
    }
}
