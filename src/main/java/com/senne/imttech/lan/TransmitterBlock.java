package com.senne.imttech.lan;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerConnectable;
import com.senne.imttech.energy.PowerGrid;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: de Interdimensional Transmitter (jouw wens van 21 november: "ik wil ook nog een nieuwe block die power
 * gebruikt (veel) een interdimentietrasmitter of zo iets. Deze block heb je nodig om te kunnen forwarden tussen dimensies").
 *
 * Zo werkt hij:
 * <ul>
 *   <li>Je zet hem op het netwerk van een kern (een netwerkkabel naar de kern, of in zijn gebied als het netwerk geen kabels
 *       nodig heeft) en geeft hem stroom (een stroomkabel of generator ertegen). Hij gebruikt veel: {@code [power]
 *       transmitterUpkeep} elke twee seconden (standaard 2000; een kern gebruikt er 200).</li>
 *   <li>Met stroom brandt hij (ONLINE), en dan heeft zijn kern een verbinding met de andere dimensies. Een forward tussen twee
 *       dimensies werkt alleen als BEIDE kernen er een hebben (jouw antwoord), en een bril in een andere dimensie dan zijn kern
 *       werkt alleen met die kern als die er een heeft ("Ook de bril heeft hem nodig").</li>
 *   <li>Zolang hij stroom heeft, houdt hij zijn eigen stuk wereld en dat van zijn kern draaiend, en het net van die kern
 *       geladen (zie Transmitters): anders stond je basis stil zodra je naar een andere dimensie ging, en kon niets er nog
 *       iets doorgeven.</li>
 * </ul>
 */
public class TransmitterBlock extends BaseEntityBlock implements PowerConnectable, NetworkConnectable {
    public static final MapCodec<TransmitterBlock> CODEC = simpleCodec(TransmitterBlock::new);

    /** Heeft hij stroom (en dus een verbinding met de andere dimensies)? Dan brandt hij. */
    public static final BooleanProperty ONLINE = BooleanProperty.create("online");

    public TransmitterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ONLINE, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ONLINE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransmitterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof TransmitterBlockEntity entity && tickLevel instanceof ServerLevel serverLevel) {
                entity.serverTick(serverLevel, pos);
            }
        };
    }

    /** Zoveel stroom gebruikt hij elke twee seconden ([power] transmitterUpkeep). */
    public static float upkeep() {
        return ImtConfig.Power.TRANSMITTER_UPKEEP;
    }

    /** Neergezet: van wie hem neerzette, en meteen kijken of hij stroom heeft. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof TransmitterBlockEntity entity) {
            if (placer instanceof ServerPlayer player) {
                entity.setOwner(player);
            }
            entity.updateOnline(serverLevel);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            PowerGrid.changed();
            LanGrid.changed();
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            PowerGrid.changed();
            LanGrid.changed();
            if (level instanceof ServerLevel serverLevel) {
                Transmitters.removed(serverLevel, pos);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("block.imttech.interdimensional_transmitter.tip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("block.imttech.interdimensional_transmitter.tip2",
                Math.round(upkeep())).withStyle(ChatFormatting.DARK_GRAY));
    }
}
