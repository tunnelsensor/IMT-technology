package com.senne.imttech.bouwwereld;

import com.senne.imttech.network.ConnectorSavePayload;
import com.senne.imttech.structures.Connectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Het scherm van een connectorblok bewaren: alles opnieuw nakijken (wie het mag, de grenzen). */
public final class ConnectorBlocks {
    private ConnectorBlocks() {}

    public static void save(ServerPlayer player, ConnectorSavePayload payload) {
        if (!(player.hasPermissions(2) && player.isCreative()) || player.distanceToSqr(payload.pos().getCenter()) > 12 * 12
                || !(player.serverLevel().getBlockEntity(payload.pos()) instanceof ConnectorBlockEntity block)) {
            return;
        }
        BlockPos offset = payload.offset();
        if (!Connectors.allowed(offset)) {
            player.displayClientMessage(Component.literal("Not saved. At most " + Connectors.MAX_OFFSET + " blocks each way.")
                    .withStyle(ChatFormatting.RED), false);
            return;
        }
        block.setOffset(offset);
        player.displayClientMessage(Component.literal("Connector saved (" + offset.getX() + " " + offset.getY() + " " + offset.getZ()
                + "). Use /bw save to keep it in the room file.").withStyle(ChatFormatting.GREEN), true);
    }
}
