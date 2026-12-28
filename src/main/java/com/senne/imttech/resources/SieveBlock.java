package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Het zeefblok (hoofdstuk 142): rechtsklik opent zijn vakjes, zie {@link SieveBlockEntity}. */
public class SieveBlock extends BaseEntityBlock {
    public static final MapCodec<SieveBlock> CODEC = simpleCodec(SieveBlock::new);

    /** Aansluitstukjes, alleen aan de kant van een pijp of van een pomp die hierheen kijkt. */
    public static final java.util.Map<net.minecraft.core.Direction, net.minecraft.world.level.block.state.properties.BooleanProperty> PORTS =
            java.util.Map.of(net.minecraft.core.Direction.NORTH, net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH,
                    net.minecraft.core.Direction.EAST, net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST,
                    net.minecraft.core.Direction.SOUTH, net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH,
                    net.minecraft.core.Direction.WEST, net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST);

    public SieveBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (var port : PORTS.values()) {
            state = state.setValue(port, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        PORTS.values().forEach(builder::add);
    }

    public static BlockState connected(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        for (var entry : PORTS.entrySet()) {
            BlockState there = level.getBlockState(pos.relative(entry.getKey()));
            state = state.setValue(entry.getValue(), there.getBlock() instanceof PipeBlock
                    || there.getBlock() instanceof PumpBlock && there.getValue(PumpBlock.FACING) == entry.getKey().getOpposite());
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return connected(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.core.Direction direction, BlockState neighbor,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return connected(level, pos, state);
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        var box = net.minecraft.world.level.block.Block.box(2, 0, 2, 14, 12, 14);
        for (var entry : PORTS.entrySet()) {
            if (state.getValue(entry.getValue())) {
                int x = entry.getKey().getStepX(), z = entry.getKey().getStepZ();
                box = net.minecraft.world.phys.shapes.Shapes.or(box, net.minecraft.world.level.block.Block.box(
                        6 + x * 6, 6, 6 + z * 6, 10 + x * 6, 10, 10 + z * 6));
            }
        }
        return box;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * Showcase 155 (jouw notitie: "je kunt geen filter rechtsklikken"): een mesh in je hand gaat met rechtsklik in het
     * meshvakje (een mesh die er al in zit, krijg je terug); zand of grind gaat in het invoervakje. Zonder iets
     * bruikbaars in je hand opent het scherm gewoon.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof SieveBlockEntity sieve)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (SieveMeshes.level(stack) > 0) {
            if (!level.isClientSide) {
                ItemStack old = sieve.getItem(SieveBlockEntity.SLOT_MESH);
                sieve.setItem(SieveBlockEntity.SLOT_MESH, stack.copyWithCount(1));
                stack.shrink(player.getAbilities().instabuild ? 0 : 1);
                if (!old.isEmpty() && !player.getInventory().add(old)) {
                    player.drop(old, false);
                }
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM,
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.0f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (SieveBlockEntity.isSievable(stack)) {
            if (!level.isClientSide) {
                ItemStack in = sieve.getItem(SieveBlockEntity.SLOT_IN);
                if (in.isEmpty()) {
                    sieve.setItem(SieveBlockEntity.SLOT_IN, stack.copyWithCount(stack.getCount()));
                    stack.shrink(stack.getCount());
                } else if (ItemStack.isSameItemSameComponents(in, stack)) {
                    int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                    in.grow(move);
                    stack.shrink(move);
                    sieve.setChanged();
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof SieveBlockEntity sieve) {
            serverPlayer.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> MachineMenu.sieve(id, inventory, sieve),
                    net.minecraft.network.chat.Component.translatable("block.imttech.sieve")), buf -> {
                buf.writeInt(MachineMenu.SIEVE);
                buf.writeBlockPos(pos);
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SieveBlockEntity sieve) {
            Containers.dropContents(level, pos, sieve);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SieveBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof SieveBlockEntity sieve && tickLevel instanceof ServerLevel serverLevel) {
                sieve.serverTick(serverLevel, pos, tickState);
            }
        };
    }
}
