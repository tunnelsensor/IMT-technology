package com.senne.imttech.scanner;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.KeycardReaderBlock;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.security.BaseTrust;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * De Fingerprint Scanner en de Eye Scanner (hoofdstuk 144): een lezer die een bepaalde speler herkent in plaats van een
 * kaart. Rechtsklik met een lege hand scant je. Kent de scanner je naam, dan is het een geldige "kaart" voor je diagram
 * ({@code when keycard("Lab scanner"): if card.valid: accept()}); anders is het een ongeldige.
 *
 * Wie hij kent: de eerste die hem scant en hem mag instellen, wordt ingeschreven. Daarna schrijf je iemand in (of uit) met
 * een Name Tag met zijn naam erop in je hand, rechtsklikken op de scanner (alleen wie hem neerzette of in de basis
 * vertrouwd is). Een nagemaakte vingerafdruk of oog (zie ScanCopyItem) laat de scanner denken dat jij iemand anders bent.
 */
public class ScannerBlock extends KeycardReaderBlock {
    public static final MapCodec<ScannerBlock> CODEC = simpleCodec(properties -> new ScannerBlock(properties, false));
    private final boolean eye;

    public ScannerBlock(Properties properties, boolean eye) {
        super(properties);
        this.eye = eye;
    }

    public boolean isEye() {
        return eye;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected String defaultNamePrefix() {
        return eye ? "Eye scanner" : "Fingerprint scanner";
    }

    /** Wat de scanner doet met een scan: dit is wat er in het logboek staat. */
    private String verb() {
        return eye ? "looked into the eye scanner" : "touched the fingerprint scanner";
    }

    /** Scan {@code asName} (de naam van wie er echt staat, of van een nagemaakte afdruk). Geeft terug of de scanner iets deed. */
    public boolean scanAs(ServerLevel level, BlockPos pos, ServerPlayer player, String asName) {
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)) {
            return false;
        }
        boolean real = asName.equalsIgnoreCase(player.getGameProfile().getName());
        // De eerste echte scan van iemand die hem mag instellen schrijft hem in (anders kent een nieuwe scanner niemand).
        if (real && device.scanNames().isEmpty() && BaseTrust.mayEdit(player, device)) {
            device.scanNames().add(asName.toLowerCase());
            device.setChanged();
            player.displayClientMessage(Component.translatable("message.imttech.scanner.enrolled", asName)
                    .withStyle(ChatFormatting.GREEN), true);
        }
        boolean matched = device.scanNames().contains(asName.toLowerCase());
        return LogicEvents.scan(level, pos, player, asName, matched, verb());
    }

    /** Een Name Tag schrijft iemand in of uit; een nagemaakte afdruk scant als iemand anders; de rest gaat naar de lezer. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME)
                && serverLevel.getBlockEntity(pos) instanceof InputDeviceBlockEntity device) {
            if (!BaseTrust.mayEdit(serverPlayer, device)) {
                serverPlayer.displayClientMessage(Component.translatable("message.imttech.scanner.not_yours")
                        .withStyle(ChatFormatting.RED), true);
                return ItemInteractionResult.SUCCESS;
            }
            String who = stack.getHoverName().getString().trim();
            boolean removed = device.scanNames().remove(who.toLowerCase());
            if (!removed) {
                device.scanNames().add(who.toLowerCase());
            }
            device.setChanged();
            serverPlayer.displayClientMessage(Component.translatable(removed ? "message.imttech.scanner.removed"
                    : "message.imttech.scanner.added", who).withStyle(ChatFormatting.GREEN), true);
            return ItemInteractionResult.SUCCESS;
        }
        if (stack.getItem() instanceof ScanCopyItem copy) {
            String as = copy.copiedName(stack);
            if (as.isEmpty() || copy.eye() != eye) {
                serverPlayer.displayClientMessage(Component.translatable("message.imttech.scanner.wrong_copy")
                        .withStyle(ChatFormatting.GOLD), true);
                return ItemInteractionResult.SUCCESS;
            }
            if (scanAs(serverLevel, pos, serverPlayer, as)) {
                stack.hurtAndBreak(1, serverPlayer, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            }
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Lege hand: scan jezelf. Sneak + lege hand blijft het naamscherm van elke lezer. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive() || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        scanAs(serverLevel, pos, serverPlayer, serverPlayer.getGameProfile().getName());
        return InteractionResult.sidedSuccess(false);
    }
}
