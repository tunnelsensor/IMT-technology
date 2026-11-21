package com.senne.imttech.gas;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.guns.Gear;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Een nieuwe filter voor het gasmasker (hoofdstuk 160, jouw keuze: "daarna beschermt het masker niet meer tot je er een nieuwe
 * filter in steekt, een klein item om te maken"). Eén filter houdt GAS_FILTER_SECONDS seconden gas tegen.
 *
 * Erin draaien: rechtsklik met de filter terwijl je het masker draagt, of klik de filter op een masker (in je inventaris of op
 * het maskervakje). De oude filter gooi je weg. Is de filter in het masker nog vol, dan gebeurt er niets.
 */
public class GasFilterItem extends Item {
    public GasFilterItem(Properties properties) {
        super(properties);
    }

    /** Rechtsklik: de filter in het masker dat je draagt draaien. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(held, true);
        }
        ItemStack mask = Gear.mask(player);
        if (!GasMasks.isMask(mask)) {
            player.displayClientMessage(Component.translatable("gas.imttech.no_mask").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(held);
        }
        if (!GasMasks.insertFilter(mask)) {
            player.displayClientMessage(Component.translatable("gas.imttech.filter_full").withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(held);
        }
        Gear.setMask(player, mask);
        held.consume(1, player);
        GasMasks.filterSound(player);
        player.displayClientMessage(Component.translatable("gas.imttech.filter_in").withStyle(ChatFormatting.GREEN), true);
        return InteractionResultHolder.sidedSuccess(held, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.gas_filter", Math.round(ImtConfig.Weapons.GAS_FILTER_SECONDS))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.imttech.gas_filter.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
