package com.senne.imttech.bouwwereld;

import com.senne.imttech.network.ConnectorSavePayload;
import com.senne.imttech.structures.Connectors;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Het scherm van een connectorblok bewaren: alles opnieuw nakijken (wie het mag, de regels). */
public final class ConnectorBlocks {
    private ConnectorBlocks() {}

    public static void save(ServerPlayer player, ConnectorSavePayload payload) {
        if (!(player.hasPermissions(2) && player.isCreative()) || player.distanceToSqr(payload.pos().getCenter()) > 12 * 12
                || !(player.serverLevel().getBlockEntity(payload.pos()) instanceof ConnectorBlockEntity block)) {
            return;
        }
        List<Connectors.Link> links;
        try {
            links = Connectors.parse(payload.text());
        } catch (IllegalArgumentException e) {
            player.displayClientMessage(Component.literal("Not saved. " + e.getMessage()).withStyle(ChatFormatting.RED), false);
            return;
        }
        block.setLinks(links);
        player.displayClientMessage(Component.literal("Connector saved (" + links.size() + " room" + (links.size() == 1 ? "" : "s")
                + "). Use /bw save to keep it in the room file.").withStyle(ChatFormatting.GREEN), true);
    }
}
