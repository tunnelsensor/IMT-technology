package com.senne.imttech.security.net;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Hoofdstuk 158: de lijsten van vroeger verhuizen naar de netwerkboeken.
 *
 * Tot hoofdstuk 158 had elke speler zijn eigen lijst met relais en apparaten, met hun namen en groepen (ModAttachments.RELAYS,
 * bewaard bij de speler). Nu staan ze op de kern (jouw antwoord van 21 november). Die oude lijst kunnen we alleen lezen als
 * de speler online is; daarom verhuist ze bij het inloggen, en daarna om de minuut wat er nog in staat:
 * <ul>
 *   <li>Een apparaat dat er niet meer staat, valt weg.</li>
 *   <li>Een apparaat in een stuk wereld dat nu niet geladen is, of dat nog aan geen kern hangt, blijft in de oude lijst tot
 *       het wel kan (het werkt intussen niet van op afstand: het hoort bij geen netwerk).</li>
 *   <li>Anders komt het in het boek van zijn kern, met de naam en de groep die de speler het gaf (met de groepen erboven). Had
 *       het daar al een eigen naam (van iemand anders), dan blijft die; had het daar alleen nog een standaardnaam ("Relay
 *       3"), dan krijgt het de naam uit de oude lijst.</li>
 * </ul>
 * Tot het verhuisd is, vinden je diagrammen het nog onder zijn oude naam (zie LogicDevices: het oude telefoonboek van de kern).
 */
public final class NetworkMigration {
    private NetworkMigration() {}

    /** Zo vaak (ticks) proberen we het opnieuw zolang er nog iets in de oude lijst staat: één minuut. */
    public static final int RETRY_TICKS = 1200;

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            migrate(player);
        }
    }

    /** Verhuist wat nu kan uit de oude lijst van deze speler. Geeft terug hoeveel regels er nog in staan. */
    public static int migrate(ServerPlayer player) {
        ImtRelays legacy = player.getData(ModAttachments.RELAYS);
        if (legacy.relays().isEmpty()) {
            return 0;
        }
        MinecraftServer server = player.server;
        NetworkBooks books = NetworkBooks.get(server);
        List<Relay> keep = new ArrayList<>();
        for (Relay relay : legacy.relays()) {
            ServerLevel level = server.getLevel(relay.dimension());
            if (level == null) {
                continue; // een wereld die er niet meer is
            }
            if (!level.isLoaded(relay.pos())) {
                keep.add(relay);
                continue;
            }
            BlockState state = level.getBlockState(relay.pos());
            if (!Networks.isBookDevice(state)) {
                continue; // weg
            }
            SecurityCoreBlockEntity core = Networks.coreOf(level, relay.pos());
            if (core == null) {
                keep.add(relay); // nog geen netwerk: later opnieuw
                continue;
            }
            if (!place(level, books, core, player, legacy, relay)) {
                keep.add(relay); // het boek is vol, of het staat nog bij een andere kern waar het misschien bij hoort: later
            }
        }
        if (keep.size() != legacy.relays().size()) {
            player.setData(ModAttachments.RELAYS, new ImtRelays(keep, keep.isEmpty() ? java.util.Map.of() : legacy.groupParents()));
        }
        return keep.size();
    }

    /**
     * Eén regel uit de oude lijst van deze speler in het boek van deze kern zetten (of zijn naam en groep daar geven). Geeft
     * false als dat nu niet kan (de regel blijft dan in de oude lijst): het boek is vol, of het apparaat staat in het boek van
     * een andere kern en hoort daar misschien nog bij (alleen een zeker nee verhuist het, gevonden door de nalezing).
     *
     * De naam van de eigenaar van de kern gaat voor (gevonden door de nalezing): een naam uit de lijst van een ander is
     * "geleend", en die vervangt de eigenaar met de zijne als hij verhuist. Een ander zet ook geen nieuwe groepen in het netwerk
     * van de eigenaar (alleen een groep die er al is).
     */
    private static boolean place(ServerLevel level, NetworkBooks books, SecurityCoreBlockEntity core, ServerPlayer player,
                                 ImtRelays legacy, Relay relay) {
        UUID system = core.systemId();
        boolean owner = player.getUUID().equals(core.ownerId());
        NetworkBook book = books.bookOf(system);
        DeviceKey key;
        Relay existing;
        if (relay.channel() >= 0) {
            key = DeviceKey.of(relay);
            existing = book.entry(key);
            UUID other = existing == null ? books.ownerOf(key) : null;
            if (other != null && !other.equals(system)
                    && Networks.membership(level, relay.pos(), other) != Networks.Membership.NO) {
                return false; // een kant van een stroomkast in het boek van een andere kern, waar hij misschien nog bij hoort
            }
        } else {
            List<BlockPos> members = Networks.members(level, relay.pos());
            if (!Networks.wholeDevice(level, relay.pos(), members)) {
                return false; // een poort over de rand van een stuk wereld dat niet geladen is: later, als we hem helemaal zien
            }
            int index = book.indexOfAny(level.dimension(), members);
            existing = index < 0 ? null : book.devices().get(index);
            key = existing == null ? DeviceKey.of(relay) : DeviceKey.of(existing);
            if (existing == null && Networks.entryOf(level, members) != null) {
                // Hij staat (met een ander blok van de poort) in een ander boek: alleen register verhuist hem, bij een zeker nee.
                Networks.register(level, relay.pos(), members, null);
                book = books.bookOf(system);
                index = book.indexOfAny(level.dimension(), members);
                existing = index < 0 ? null : book.devices().get(index);
                if (existing == null) {
                    return false;
                }
                key = DeviceKey.of(existing);
            }
        }
        String group = owner ? ensureGroups(books, system, legacy, relay.group())
                : books.bookOf(system).devices().hasGroup(relay.group()) ? books.bookOf(system).devices().spelling(relay.group()) : "";
        if (existing == null) {
            if (!books.add(system, new Relay(relay.name(), group, relay.dimension(), relay.pos(), relay.channel()), false)) {
                return false; // het boek is vol
            }
            books.setBorrowed(system, key, !owner);
            Networks.syncBlockName(level, relay.pos(), relay.name());
            return true;
        }
        if (book.isAutoNamed(key) || owner && book.isBorrowed(key)) {
            books.rename(system, key, relay.name());
            books.setBorrowed(system, key, !owner);
            Networks.syncBlockName(level, existing.pos(), relay.name());
        }
        if (!group.isEmpty() && existing.group().isEmpty()) {
            books.setGroup(system, key, group);
        }
        return true;
    }

    /**
     * Zorgt dat deze groep (met de groepen erboven, zoals in de oude lijst) in het boek staat. Geeft de groep terug, of ""
     * als het boek al zoveel groepen heeft als mag.
     */
    private static String ensureGroups(NetworkBooks books, UUID system, ImtRelays legacy, String group) {
        if (group.isEmpty()) {
            return "";
        }
        int max = Math.round(ImtConfig.Relays.MAX_GROUPS);
        String parent = "";
        for (String step : legacy.pathOf(group)) {
            ImtRelays tree = books.bookOf(system).devices();
            if (!tree.hasGroup(step)) {
                if (tree.groups().size() >= max) {
                    return parent;
                }
                books.setTree(system, tree.withGroup(step, parent));
            }
            parent = books.bookOf(system).devices().spelling(step);
        }
        return parent;
    }
}
