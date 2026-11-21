package com.senne.imttech.client.repair;

import com.senne.imttech.breach.ReinforcedMoves;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Hoofdstuk 159: een blok dat je verstevigd weghakte, onthoudt zijn Reinforcement Plate (zie breach/ReinforcedMoves). In de
 * tooltip staat dat, in het staalblauw van het randje om verstevigde blokken (ReinforcedRenderer), meteen onder de naam.
 */
public final class ReinforcedTooltip {
    private ReinforcedTooltip() {}

    /** Hetzelfde staalblauw als het randje om verstevigde blokken. */
    private static final int RGB = 0x9FD3FF;

    public static void onTooltip(ItemTooltipEvent event) {
        if (!ReinforcedMoves.isReinforced(event.getItemStack())) {
            return;
        }
        List<Component> lines = event.getToolTip();
        lines.add(Math.min(1, lines.size()),
                Component.translatable("tooltip.imttech.reinforced").withStyle(style -> style.withColor(RGB)));
    }
}
