package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * De Funnel: hangt tegen de zijkant van een kist (of iets anders met vakjes), een blok boven een Belt. {@code FACING} is de
 * kant van de mond, weg van de kist. {@code OUT}: haalt uit de kist en legt op de band eronder (de band moet stroom hebben);
 * anders neemt hij wat op de band onder hem ligt en stopt het in de kist. Bij het neerzetten volgt dat de richting van de
 * band; rechtsklik met een lege hand wisselt.
 */
public class FunnelBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<FunnelBlock> CODEC = simpleCodec(FunnelBlock::new);
    public static final BooleanProperty OUT = BooleanProperty.create("out");
    /** Zo vaak (ticks) kijkt hij of er iets op de band onder hem ligt. */
    private static final int CHECK = 2;

    public FunnelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OUT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OUT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        boolean out = below.getBlock() instanceof BeltBlock && below.getValue(BeltBlock.FACING) == facing;
        return defaultBlockState().setValue(FACING, facing).setValue(OUT, out);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> Block.box(1, 0, 8, 15, 12, 16);
            case SOUTH -> Block.box(1, 0, 0, 15, 12, 8);
            case WEST -> Block.box(8, 0, 1, 16, 12, 15);
            default -> Block.box(0, 0, 1, 8, 12, 15);
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty(); // voorwerpen en spelers blijven er niet achter haken
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            boolean out = !state.getValue(OUT);
            level.setBlock(pos, state.setValue(OUT, out), 3);
            player.displayClientMessage(Component.literal(out ? "Funnel: from the chest onto the belt"
                    : "Funnel: from the belt into the chest"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && !oldState.is(this)) {
            level.scheduleTick(pos, this, CHECK);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean out = state.getValue(OUT);
        level.scheduleTick(pos, this, out ? Math.max(1, Math.round(ImtConfig.Resources.BELT_TICKS)) : CHECK);
        BlockPos below = pos.below();
        if (!(level.getBlockEntity(below) instanceof BeltBlockEntity belt)) {
            return;
        }
        Direction back = state.getValue(FACING).getOpposite();
        IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(back), state.getValue(FACING));
        if (chest == null) {
            return;
        }
        List<ItemEntity> items = BeltBlockEntity.itemsOn(level, below);
        if (!out) {
            for (ItemEntity item : items) {
                ItemStack stack = item.getItem();
                ItemStack rest = stack;
                for (int slot = 0; slot < chest.getSlots() && !rest.isEmpty(); slot++) {
                    rest = chest.insertItem(slot, rest, false);
                }
                if (rest.isEmpty()) {
                    item.discard();
                } else if (rest.getCount() != stack.getCount()) {
                    item.setItem(rest);
                }
            }
            return;
        }
        if (!items.isEmpty() || !belt.powered(level)) {
            return; // eerst moet het vorige weg zijn, en zonder stroom staat de band stil
        }
        int batch = Math.max(1, Math.min(64, Math.round(ImtConfig.Resources.BELT_BATCH)));
        for (int slot = 0; slot < chest.getSlots(); slot++) {
            ItemStack taken = chest.extractItem(slot, batch, false);
            if (!taken.isEmpty()) {
                ItemEntity item = new ItemEntity(level, below.getX() + 0.5, below.getY() + 0.35, below.getZ() + 0.5, taken, 0, 0, 0);
                item.setPickUpDelay(10);
                level.addFreshEntity(item);
                return;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip,
            net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.funnel").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
