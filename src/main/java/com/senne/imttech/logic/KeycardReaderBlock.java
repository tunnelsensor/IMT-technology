package com.senne.imttech.logic;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * De keycardlezer (jouw wens, 7 oktober): een kastje aan de muur. Rechtsklik met een keycard en de
 * server van je beveiligingskern krijgt "kaart gelezen" (met het nummer, of de kaart geldig is, en
 * in welke groepen hij zit). Wat er dan gebeurt (een deur open, een alarm), staat in je diagram:
 * <pre>
 * when keycard("Lab door"):
 *     if card.in_group("lab"):
 *         accept()
 * </pre>
 * Ook een lege kaart of een kaart van een ander netwerk lees je: dan is {@code card.valid} false, en
 * kan je diagram bijvoorbeeld alarm slaan.
 *
 * Wie de kaart vasthoudt, weet de lezer niet (hoofdstuk 115, jouw wens): in het logboek staat "Someone used card #1001
 * (lab) at Lab door", en {@code player.name} bestaat na {@code when keycard} niet ({@code player.trusted} en
 * {@code player.owner} bestaan sinds hoofdstuk 139 nergens meer). Zo heeft het zin om een kaart te stelen (zakkenrollen, een lichaam doorzoeken); een
 * gestolen kaart blokkeer je in de app Keycards. Zie LogicEvents.read.
 *
 * Een andere naam geven: sneak + rechtsklik met een lege hand (13 oktober), voor wie hem neerzette of wie
 * vertrouwd is in de basis (zie InputDevices). Of op de desktop, in de app Devices of Logic.
 */
public class KeycardReaderBlock extends InputDeviceBlock {
    public static final MapCodec<KeycardReaderBlock> CODEC = simpleCodec(KeycardReaderBlock::new);

    public KeycardReaderBlock(Properties properties) {
        // 6 breed, 10 hoog, 2 diep, tegen de muur.
        super(properties, 5, 3, 14, 11, 13, 16);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected String defaultNamePrefix() {
        return "Reader";
    }

    @Override
    public com.senne.imttech.logic.program.Op trigger() {
        return com.senne.imttech.logic.program.Op.KEYCARD;
    }

    /** Hoofdstuk 38: stroom die de lezer elke twee seconden gebruikt (zonder stroom leest hij geen kaarten). */
    @Override
    public float upkeep() {
        return com.senne.imttech.config.ImtConfig.Power.READER_UPKEEP;
    }

    /**
     * Hoofdstuk 171: een gekraakte lezer met een dicht deksel geeft af en toe een vonkje, langs de rand van het deksel: wie
     * goed kijkt, ziet dat er iets mis is.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (random.nextInt(25) != 0 || !(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)
                || !device.tampered() || device.circuitMode() != 0) {
            return;
        }
        net.minecraft.core.Direction facing = state.getValue(FACING);
        net.minecraft.core.Direction right = facing.getCounterClockWise();
        double depth = -6.0 / 16.0 + 0.02;
        double across = (10.8 - 8.0) / 16.0;
        double x = pos.getX() + 0.5 + facing.getStepX() * depth + right.getStepX() * across;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * depth + right.getStepZ() * across;
        double y = pos.getY() + (4.0 + random.nextDouble() * 8.0) / 16.0;
        level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, x, y, z,
                facing.getStepX() * 0.02, 0.01, facing.getStepZ() * 0.02);
    }

    /** Een kaart tegen de lezer houden. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof KeycardItem)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit); // bijvoorbeeld de Bypass Kit
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            LogicEvents.keycard(serverLevel, pos, serverPlayer, KeycardItem.data(stack));
            // Hoofdstuk 100: was dit je getrokken nekkaart, dan hangt hij zo weer aan je nek (en heb je je eigen ding terug).
            com.senne.imttech.guns.NeckCard.used(serverPlayer, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Zonder kaart: zeg wat je moet doen. Sneak + rechtsklik met een lege hand (13 oktober): het naamscherm, als
     * je mag (zie InputDevices). Met iets in je hand en sneak slaat Minecraft dit zelf over: dan gebruik je dat
     * ding (de Bypass Kit begint dan gewoon zijn hack).
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            // Hoofdstuk 171: de verborgen knop van een gekraakte lezer (sneak + rechtsklik op de goede hoek).
            if (player.isSecondaryUseActive()
                    && com.senne.imttech.bypass.ReaderTamper.press(serverPlayer.serverLevel(), pos, serverPlayer, hit)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (player.isSecondaryUseActive()) {
                InputDevices.open(serverPlayer, pos);
            } else {
                player.displayClientMessage(Component.translatable("logic.imttech.reader.hint").withStyle(ChatFormatting.GRAY), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
