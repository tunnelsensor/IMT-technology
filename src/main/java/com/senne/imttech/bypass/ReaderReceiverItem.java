package com.senne.imttech.bypass;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * De Reader Receiver (hoofdstuk 171): heb je hem bij je terwijl je een keycardlezer kraakt, dan staat er in het circuit een
 * extra aansluitpunt RECEIVER, dat je dan ook moet verbinden (jouw woorden: "dat is nog net iets moeilijker want dan moet je
 * een receiver aan de kabels bijhangen"). Lukt het, dan blijft hij in de lezer zitten, en kan een Reader Remote de lezer van
 * ver weg openen. Repareert de eigenaar de lezer, dan valt hij eruit.
 */
public class ReaderReceiverItem extends Item {
    public ReaderReceiverItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.reader_receiver.carry").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.imttech.reader_receiver.wire").withStyle(ChatFormatting.GRAY));
    }
}
