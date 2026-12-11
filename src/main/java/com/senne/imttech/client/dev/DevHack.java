package com.senne.imttech.client.dev;

import com.senne.imttech.security.HackTerminal;
import com.senne.imttech.security.HackingLaptopBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Voor de showcase en de screenshots (alleen in je eigen wereld): de terminal op de server, met de antwoorden. In een echt
 * spel weet je scherm die niet (hoofdstuk 169).
 */
public final class DevHack {
    private DevHack() {}

    public static HackTerminal terminal(BlockPos laptop) {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.level == null) {
            return null;
        }
        var level = server.getLevel(mc.level.dimension());
        return level != null && level.getBlockEntity(laptop) instanceof HackingLaptopBlockEntity found ? found.terminal() : null;
    }
}
