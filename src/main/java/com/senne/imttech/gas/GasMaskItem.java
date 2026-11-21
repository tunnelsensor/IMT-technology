package com.senne.imttech.gas;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.guns.Gear;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Het gasmasker (hoofdstuk 160, jouw wens: "een counter hiervoor is een gasmask"): een half masker over je neus en mond met
 * een filterbus vooraan. Zolang je het draagt en de filter niet op is, doet het gas van een Poison Grenade je niets.
 * <ul>
 *   <li><b>Dragen</b> (jouw keuze): in een eigen vakje, links naast je helm (in je inventaris, net buiten het scherm, boven
 *       het vest-vakje); met Curios in het slot "head". Zo kun je je I.M.T-bril, een helm en het masker tegelijk dragen.
 *       Rechtsklik met het masker in je hand zet het meteen op (en wisselt met het masker dat je al droeg).</li>
 *   <li><b>De filter</b> (jouw keuze): hij raakt alleen op terwijl je in het gas staat (GAS_FILTER_SECONDS lang). Het balkje
 *       onder het masker toont hoeveel er nog over is. Een nieuwe filter (GasFilterItem) draai je erin door hem op het masker te
 *       klikken (in je inventaris of op het maskervakje), of door rechts te klikken met de filter als je het masker draagt.</li>
 * </ul>
 */
public class GasMaskItem extends Item {
    public GasMaskItem(Properties properties) {
        super(properties);
    }

    /** Rechtsklik: het masker opzetten (droeg je er al een, dan komt dat in je hand). */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ItemStack before = Gear.mask(player);
            if (!Gear.setMask(player, held.copyWithCount(1))) {
                return InteractionResultHolder.fail(held);
            }
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                    SoundSource.PLAYERS, 1.0f, 0.9f);
            player.displayClientMessage(Component.translatable("gas.imttech.mask_on").withStyle(ChatFormatting.GREEN), true);
            return InteractionResultHolder.sidedSuccess(before, false);
        }
        return InteractionResultHolder.sidedSuccess(held, true);
    }

    /**
     * Een filter op dit masker klikken (in een vakje van je inventaris, een kist, Curios...): de nieuwe filter gaat erin. Is
     * de filter nog vol, dan gebeurt er niets (en ruilen ze ook niet van plek).
     */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack mask, ItemStack other, Slot slot, ClickAction action, Player player,
                                            SlotAccess carried) {
        if (action != ClickAction.PRIMARY || !(other.getItem() instanceof GasFilterItem) || !slot.allowModification(player)) {
            return false;
        }
        if (GasMasks.insertFilter(mask)) {
            other.shrink(1);
            GasMasks.filterSound(player);
        }
        return true;
    }

    // ================================================================ Het balkje: hoeveel filter er nog is

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return GasMasks.filter(stack) < 1.0f;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * GasMasks.filter(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        // Groen als hij vol is, via geel naar rood als hij bijna op is (zoals de duurzaamheid van gereedschap).
        return Mth.hsvToRgb(GasMasks.filter(stack) / 3.0f, 1.0f, 1.0f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        float left = GasMasks.filter(stack);
        if (left <= 0) {
            tooltip.add(Component.translatable("tooltip.imttech.gas_mask.empty").withStyle(ChatFormatting.RED));
        } else {
            int seconds = GasMasks.secondsLeft(stack);
            tooltip.add(Component.translatable("tooltip.imttech.gas_mask.filter", Math.round(left * 100),
                    String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60))
                    .withStyle(left < 0.25f ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        }
        tooltip.add(Component.translatable("tooltip.imttech.gas_mask").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.imttech.gas_mask.wear").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.imttech.gas_mask.refill",
                Math.round(ImtConfig.Weapons.GAS_FILTER_SECONDS)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
