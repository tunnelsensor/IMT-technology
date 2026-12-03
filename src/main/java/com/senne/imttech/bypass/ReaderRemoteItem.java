package com.senne.imttech.bypass;

import com.senne.imttech.logic.KeycardReaderBlock;
import com.senne.imttech.registry.ModDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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

/**
 * De Reader Remote (hoofdstuk 171): klik ermee op een gekraakte keycardlezer met een Reader Receiver erin om hem te
 * koppelen; daarna laat een rechtsklik in de lucht al zijn lezers binnen bereik een kaart lezen (zoals de Frag Trigger zijn
 * ladingen laat afgaan). Sneak + rechtsklik zegt aan hoeveel lezers hij hangt. Zie ReaderTamper.
 *
 * De lezer doet zelf niets met de Remote (zie InputDeviceBlock.useItemOn): zo komt de klik hier aan.
 */
public class ReaderRemoteItem extends Item {
    public ReaderRemoteItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof KeycardReaderBlock)) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            player.displayClientMessage(ReaderTamper.link(player, context.getItemInHand(), context.getClickedPos()), true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (player.isSecondaryUseActive()) {
                ReaderLinks links = stack.get(ModDataComponents.READER_LINKS.get());
                int count = links == null ? 0 : links.readers().size();
                player.displayClientMessage(Component.translatable("bypass.imttech.remote.count", count)
                        .withStyle(ChatFormatting.AQUA), true);
            } else {
                int fired = ReaderTamper.use(serverPlayer, stack);
                player.displayClientMessage(fired > 0
                        ? Component.translatable("bypass.imttech.remote.fired", fired).withStyle(ChatFormatting.GREEN)
                        : Component.translatable("bypass.imttech.remote.none").withStyle(ChatFormatting.GRAY), true);
                player.getCooldowns().addCooldown(this, ReaderTamper.TRIGGER_GAP);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.reader_remote.link").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.imttech.reader_remote.use").withStyle(ChatFormatting.GRAY));
        ReaderLinks links = stack.get(ModDataComponents.READER_LINKS.get());
        tooltip.add(Component.translatable("bypass.imttech.remote.count", links == null ? 0 : links.readers().size())
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
