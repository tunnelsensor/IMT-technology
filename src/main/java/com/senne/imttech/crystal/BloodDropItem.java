package com.senne.imttech.crystal;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * De Blood Drop (hoofdstuk 164): een druppel bloed van één speler. Je haalt hem uit het lichaam van een speler die door een
 * andere speler gedood is (het rode vakje rechtsboven in het scherm van het lichaam, zie body/PlayerBodies.takeBlood). Gooi
 * hem in een geladen Soul Crystal en je bent tien seconden lang die speler.
 *
 * Een druppel uit het creative-menu is van niemand. In creative maak je hem met een rechtsklik van jezelf: zo kun je de
 * machine alleen uitproberen (je neemt dan jezelf over).
 */
public class BloodDropItem extends Item {
    public BloodDropItem(Properties properties) {
        super(properties);
    }

    /** "Blood Drop (tunnelsensor)": zo zie je in je werkbalk van wie hij is. */
    @Override
    public Component getName(ItemStack stack) {
        Blood blood = Blood.of(stack);
        return blood == null ? super.getName(stack) : Component.translatable("item.imttech.blood_drop.of", blood.name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Blood blood = Blood.of(stack);
        if (blood == null) {
            tooltip.add(Component.translatable("item.imttech.blood_drop.nobody").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("item.imttech.blood_drop.creative").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("item.imttech.blood_drop.use").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Alleen in creative: een druppel van niemand wordt van jezelf (om de machine alleen te kunnen proberen). */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isCreative() || Blood.of(stack) != null) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            stack.set(CrystalRegistry.BLOOD.get(), new Blood(serverPlayer.getUUID(), serverPlayer.getGameProfile().getName()));
            serverPlayer.displayClientMessage(Component.translatable("item.imttech.blood_drop.bound",
                    serverPlayer.getGameProfile().getName()).withStyle(ChatFormatting.RED), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
