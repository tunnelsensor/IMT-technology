package com.senne.imttech.crystal;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * De Crystal Cradle (hoofdstuk 164): het hart van de machine van de e-chest hack. Jouw woorden: "een setup met langs elke
 * kant een laser in de crystal gericht, als je dan een bloed druppel in het crystal gooit krijg je access naar die speler".
 * <ul>
 *   <li><b>Rechtsklik met een Soul Crystal</b>: het kristal erin leggen (het zweeft boven de schaal).</li>
 *   <li><b>Rechtsklik</b> (met een lege hand, of met iets anders dan een kristal of bloed): de machine aan of uit. Aan: de
 *       vier Focus Lasers eromheen (aan elke kant één, met zijn lens naar de cradle, op stroom) laden het kristal op.</li>
 *   <li><b>Rechtsklik met een Blood Drop</b> (of gooi hem erin) als het kristal geladen is: de overname begint.</li>
 *   <li><b>Sneak + rechtsklik met een lege hand</b> (machine uit): het kristal eruit halen.</li>
 * </ul>
 * Zit het bloed erin, dan zet elke rechtsklik (wat je ook vasthoudt) de machine uit: dat is de noodstop ("als er iets fout
 * gaat kun je annuleren door de machine uit te zetten"). Wat er dan en daarna gebeurt, staat bij
 * {@link CrystalCradleBlockEntity}.
 */
public class CrystalCradleBlock extends BaseEntityBlock {
    public static final MapCodec<CrystalCradleBlock> CODEC = simpleCodec(CrystalCradleBlock::new);

    /** Staat de machine aan (dan geeft de cradle licht)? */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    /** Een voet, een zuil en een schaal: het kristal zweeft erboven. */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(5, 3, 5, 11, 9, 11),
            Block.box(3, 9, 3, 13, 12, 13));

    public CrystalCradleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // ================================================================ Gebruiken

    /** Met iets in je hand: een kristal erin, bloed erin, of (als het bloed er al in zit) de noodstop. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof CrystalCradleBlockEntity cradle)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        boolean crystal = stack.is(CrystalRegistry.SOUL_CRYSTAL.get());
        boolean blood = Blood.isDrop(stack);
        // In jouw spel weten we niet hoe ver de machine is; de server beslist. Een kristal of bloed in je hand is altijd voor de
        // cradle; met iets anders is het gewoon de aan/uit-klik hieronder.
        if (level.isClientSide) {
            return crystal || blood ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (cradle.critical()) {
            cradle.toggle(serverPlayer); // de noodstop, wat je ook vasthoudt
            return ItemInteractionResult.CONSUME;
        }
        if (crystal) {
            cradle.insertCrystal(serverPlayer, stack);
            return ItemInteractionResult.CONSUME;
        }
        if (blood) {
            cradle.insertBlood(serverPlayer, stack);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Zonder kristal of bloed in je hand: aan of uit; met sneak en een lege hand het kristal eruit. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof CrystalCradleBlockEntity cradle) {
            if (player.isSecondaryUseActive() && !cradle.critical()) {
                cradle.takeCrystal(serverPlayer);
            } else {
                cradle.toggle(serverPlayer);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Afgebroken: de machine stopt (zit het bloed erin, dan is het kristal kapot); een heel kristal valt eruit. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof CrystalCradleBlockEntity cradle) {
            cradle.broken(serverLevel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Een comparator ernaast leest hoe ver de machine is: 0 uit, 1-13 laden, 14 geladen, 15 het bloed zit erin. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CrystalCradleBlockEntity cradle ? cradle.comparator() : 0;
    }

    // ================================================================ Binnenkant

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrystalCradleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof CrystalCradleBlockEntity cradle && tickLevel instanceof ServerLevel serverLevel) {
                cradle.serverTick(serverLevel, pos, tickState);
            }
        };
    }
}
