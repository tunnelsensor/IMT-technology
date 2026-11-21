package com.senne.imttech.client.dev;

import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtUplink;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.NetworkBooks;
import com.senne.imttech.security.net.NetworkMigration;
import com.senne.imttech.security.net.Networks;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Hoofdstuk 158, voor de rondleidingen (showcase en visuele check): de namen en groepen van relais en andere apparaten staan
 * sinds dit hoofdstuk op de kern, en de bril ziet alleen het netwerk van de kern waarmee hij verbonden is. De rondleidingen
 * zetten hun relais nog in de oude lijst van de speler (zoals een wereld van vroeger); {@link #adopt} verhuist die naar het boek
 * van de kern, zoals NetworkMigration bij het inloggen doet, met ook de lege groepen erbij.
 */
final class DevNetworks {
    private DevNetworks() {}

    /** Het wachtwoord dat een kern van een rondleiding krijgt als hij er nog geen heeft (a-z0-9, hooguit 8). */
    static final String PASSWORD = "showcase";

    /**
     * Deze kern is van de speler (met een systeem en een wachtwoord), wat er in zijn oude lijst staat en bij deze kern hoort,
     * staat in het boek van de kern (met alle groepen van die lijst), en met {@code glasses} is zijn bril met die kern verbonden.
     */
    static void adopt(ServerPlayer player, SecurityCoreBlockEntity core, boolean glasses) {
        ServerLevel level = player.serverLevel();
        if (core.ownerId() == null) {
            core.setOwner(player);
        }
        core.ensureSystem(level);
        if (!core.hasPassword()) {
            core.setPassword(PASSWORD, level.random);
        }
        UUID system = core.systemId();
        ImtRelays legacy = player.getData(ModAttachments.RELAYS);
        NetworkMigration.migrate(player);
        if (system != null) {
            // Ook de groepen zonder relais erin (zoals "visitors" in jouw voorbeeld van 14 oktober).
            NetworkBooks books = NetworkBooks.get(level.getServer());
            for (String group : legacy.groups()) {
                for (String step : legacy.pathOf(group)) {
                    ImtRelays tree = books.bookOf(system).devices();
                    if (!tree.hasGroup(step)) {
                        books.setTree(system, tree.withGroup(step, legacy.parentOf(step)));
                    }
                }
            }
            com.senne.imttech.logic.LogicDevices.refresh(level, core);
        }
        if (glasses) {
            connect(player, core);
        }
    }

    /** Verbindt de bril van deze speler met deze kern (zoals G > Systems > Datacenter), zonder het wachtwoord te typen. */
    static void connect(ServerPlayer player, SecurityCoreBlockEntity core) {
        ItemStack worn = ImtData.getWornGlasses(player);
        if (worn.isEmpty()) {
            return;
        }
        ServerLevel level = (ServerLevel) core.getLevel();
        core.ensureSystem(level);
        if (!core.hasPassword()) {
            core.setPassword(PASSWORD, level.random);
        }
        ImtData.setUplink(worn, new ImtUplink(core.ip(), core.hostname(), core.passwordStamp()));
        Networks.tickPlayer(player);
    }

    /** De bril met de kern van het relais van de showcase verbinden (zie ShowcaseScene.RELAY_CORE). */
    static void connectRelayCore(ServerPlayer player) {
        if (player.serverLevel().getBlockEntity(ShowcaseScene.RELAY_CORE) instanceof SecurityCoreBlockEntity core) {
            connect(player, core);
        }
    }

    /** De bril weer los, zoals in de rest van de rondleiding (die verwacht geen verbinding). */
    static void disconnect(ServerPlayer player) {
        ItemStack worn = ImtData.getWornGlasses(player);
        if (!worn.isEmpty() && ImtData.getUplink(worn) != null) {
            ImtData.setUplink(worn, null);
            Networks.tickPlayer(player);
        }
    }
}
