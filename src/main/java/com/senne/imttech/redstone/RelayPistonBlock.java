package com.senne.imttech.redstone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.senne.imttech.shield.ImtSwitchable;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

/**
 * De relay piston (hoofdstuk 166, jouw wens: "pistons die je kunt pulsen via code zoals je redstone pistons pulst met
 * redstone"). Een gewone zuiger, maar hij luistert niet naar redstone: hij hoort bij je netwerk, net als een relais, en
 * gaat uit of in als een script, een knop in je bril of een relay emitter hem aan of uit zet. Er is ook een plakkerige
 * variant die zijn blok weer meetrekt.
 *
 * <h2>Hoe</h2>
 * Hij is een echte {@link PistonBaseBlock}: de zuiger zelf (duwen, trekken, geluid, de twaalf-blokken-grens) is het spel
 * zelf, dus hij beweegt precies als een gewone. Alleen de vraag "staat er redstone op?" wordt anders beantwoord: de
 * {@code PistonBaseBlockMixin} laat hem {@link #ON} teruggeven (de stand die I.M.T hem gaf). Een kop van zo'n zuiger blijft
 * staan dankzij de {@code PistonHeadBlockMixin}.
 *
 * <h2>Hoe lang hij uit blijft</h2>
 * Zolang het signaal aan staat. Met een puls: zolang de puls-tijd duurt ({@code ImtConfig.Relays.PULSE_TICKS}, net als
 * bij elk apparaat), daarna gaat hij weer in. Redstone doet niets met hem; wie een zuiger met redstone wil, pakt een gewone.
 *
 * <h2>Kan er niet uit</h2>
 * Staat er iets in de weg dat niet duwbaar is, of zijn er te veel blokken, dan blijft hij gewoon staan en zegt hij "nee"
 * (de stand verandert niet, een script ziet dat aan zijn {@code is_on}).
 */
public class RelayPistonBlock extends PistonBaseBlock implements ImtSwitchable, com.senne.imttech.lan.NetworkConnectable {
    public static final MapCodec<RelayPistonBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
            .group(Codec.BOOL.fieldOf("sticky").forGetter(block -> block.sticky), propertiesCodec())
            .apply(instance, RelayPistonBlock::new));

    /** Heeft I.M.T hem aan gezet? (De zuiger zelf komt daarna, een paar ticks later: zie EXTENDED.) */
    public static final BooleanProperty ON = BooleanProperty.create("on");

    private final boolean sticky;

    public RelayPistonBlock(boolean sticky, Properties properties) {
        super(sticky, properties);
        this.sticky = sticky;
        registerDefaultState(defaultBlockState().setValue(ON, false));
    }

    @Override
    public MapCodec<PistonBaseBlock> codec() {
        // De basisklasse vraagt een MapCodec<PistonBaseBlock>; de onze past erin.
        @SuppressWarnings("unchecked")
        MapCodec<PistonBaseBlock> own = (MapCodec<PistonBaseBlock>) (MapCodec<?>) CODEC;
        return own;
    }

    public boolean isSticky() {
        return sticky;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON);
    }

    // ================================================================ Geen redstone

    /** Redstone doet niets met hem: hij kijkt alleen of een aangrenzend stuk zuiger weg is (zie {@link #heal}). */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        if (level instanceof ServerLevel serverLevel) {
            heal(serverLevel, pos, state);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        // Niet kijken of er redstone op staat (de basis doet dat wel).
        // Is hij zelf verschoven door een andere zuiger? Op zijn oude plek is hij uit het netwerkboek gehaald (onRemove);
        // op de nieuwe zet hij zich er weer in, anders verdwijnt hij uit je netwerk (en je bril) zodra hij bewoog.
        if (movedByPiston && level instanceof ServerLevel serverLevel && !state.is(oldState.getBlock())) {
            // Eerst weer aan een Access Point in de buurt (de oude verbinding hoorde bij de oude plek), dan in het boek.
            com.senne.imttech.lan.Routers.autoJoin(serverLevel, pos, null);
            com.senne.imttech.security.net.Networks.register(serverLevel, pos, List.of(pos.immutable()), null);
        }
    }

    /**
     * Is zijn kop weg (met een pikhouweel gebroken, of opgeblazen) terwijl hij nog "uitgeschoven" staat? Dan staat hij weer
     * ingeschoven en uit, anders bleef hij voor altijd half open staan.
     */
    private void heal(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getValue(EXTENDED)) {
            return;
        }
        BlockState front = level.getBlockState(pos.relative(state.getValue(FACING)));
        if (!front.is(Blocks.PISTON_HEAD) && !front.is(Blocks.MOVING_PISTON)) {
            level.setBlock(pos, state.setValue(EXTENDED, false).setValue(ON, false), Block.UPDATE_CLIENTS);
        }
    }

    /** Een uitgeschoven relay piston duw je niet weg (zoals een gewone). */
    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return state.getValue(EXTENDED) ? PushReaction.BLOCK : PushReaction.NORMAL;
    }

    // ================================================================ Neerzetten en weghalen

    /** Neergezet: I.M.T kan hem schakelen, net als een relais. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof ServerPlayer player) {
            ImtRedstone.register(player, pos, "imt.imttech.relay_piston.default_name");
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            ImtRedstone.forget(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ================================================================ I.M.T

    @Override
    public void setSwitched(ServerLevel level, BlockPos pos, BlockState state, boolean on) {
        if (state.getValue(ON) == on) {
            return;
        }
        Direction direction = state.getValue(FACING);
        if (on) {
            // Kan hij uit? Anders (te veel blokken, of iets dat niet duwt) blijft alles zoals het was.
            if (state.getValue(EXTENDED) || !new PistonStructureResolver(level, pos, direction, true).resolve()) {
                return;
            }
            level.setBlock(pos, state.setValue(ON, true), Block.UPDATE_CLIENTS);
            level.blockEvent(pos, this, TRIGGER_EXTEND, direction.get3DDataValue());
        } else {
            level.setBlock(pos, state.setValue(ON, false), Block.UPDATE_CLIENTS);
            if (state.getValue(EXTENDED)) {
                level.blockEvent(pos, this, TRIGGER_CONTRACT, direction.get3DDataValue());
            }
        }
    }

    @Override
    public boolean isSwitchedOn(BlockState state) {
        return state.getValue(ON);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(sticky ? "tooltip.imttech.relay_sticky_piston" : "tooltip.imttech.relay_piston")
                .withStyle(ChatFormatting.GRAY));
    }
}
