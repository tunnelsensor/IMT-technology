package com.senne.imttech.scanner;

import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.logic.KeycardItem;
import com.senne.imttech.logic.KeycardReaderBlock;
import com.senne.imttech.registry.ModDataComponents;
import com.senne.imttech.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** De Card Skimmer (hoofdstuk 144): zie {@link Skim}. Rechtsklik op een lezer = luisteren; rechtsklik in de lucht met een kaart erin = kopie maken. */
public class CardSkimmerItem extends Item {
    public CardSkimmerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof KeycardReaderBlock
                && !(context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof ScannerBlock)) {
            if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player
                    && context.getItemInHand().get(ModDataComponents.KEYCARD.get()) == null) {
                Skim.listen(level, context.getClickedPos(), player);
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        KeycardData data = stack.get(ModDataComponents.KEYCARD.get());
        if (data == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            ItemStack card = new ItemStack(ModItems.KEYCARD.get());
            KeycardItem.write(card, data);
            stack.shrink(1);
            if (!player.getInventory().add(card)) {
                player.drop(card, false);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        KeycardData data = stack.get(ModDataComponents.KEYCARD.get());
        tooltip.add(data == null
                ? Component.translatable("tooltip.imttech.card_skimmer").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.imttech.card_skimmer.full", data.number()).withStyle(ChatFormatting.AQUA));
    }
}
