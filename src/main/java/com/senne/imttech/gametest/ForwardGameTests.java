package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.network.OsActionPayload;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.CoreNetworkData;
import com.senne.imttech.security.net.IpAddresses;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.SecurityOs;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor hoofdstuk 158 (jouw wensen van 21 november): elk apparaat hoort bij één netwerk (één kern), IP forwarding met de
 * app Forward, de Interdimensional Transmitter, een IP dat je kunt veranderen, en keycards die het vaste nummer van hun kern
 * kennen in plaats van zijn IP.
 *
 * Alle tests staan in batches die al bestaan (er zijn er precies 192; een nieuwe naam gooit de volgorde van alle tests om).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class ForwardGameTests {
    private ForwardGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een kern met stroom en een systeem (IP en vast nummer), van deze eigenaar, die weet dat hij stroom heeft. */
    static SecurityCoreBlockEntity poweredCore(GameTestHelper helper, BlockPos pos, ServerPlayer owner) {
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, pos, owner);
        core.ensureSystem(helper.getLevel());
        core.powerTick(helper.getLevel());
        return core;
    }

    /** Het wachtwoord dat de tests van dit hoofdstuk hun kernen geven. */
    static final String PASSWORD = "abcd12";

    /**
     * Verbindt de bril van deze speler met deze kern (G-menu, Systems, Datacenter), zoals in het spel: de kern krijgt eerst een
     * systeem en (als hij er nog geen heeft) het wachtwoord {@link #PASSWORD}. Daarna is dat het netwerk van zijn bril.
     */
    static void connectGlasses(ServerPlayer player, SecurityCoreBlockEntity core) {
        connectGlasses(player, core, PASSWORD);
    }

    /** Hetzelfde, met het wachtwoord dat deze kern heeft (of krijgt, als hij er nog geen heeft). */
    static void connectGlasses(ServerPlayer player, SecurityCoreBlockEntity core, String password) {
        ServerLevel level = (ServerLevel) core.getLevel();
        core.ensureSystem(level);
        if (!core.hasPassword()) {
            core.setPassword(password, level.random);
        }
        com.senne.imttech.logic.GlassesUplink.connect(player, core.ip(), password);
        com.senne.imttech.security.net.Networks.tickPlayer(player);
        check(com.senne.imttech.security.net.Networks.glassesNetwork(player).connected(),
                "De bril van " + player.getGameProfile().getName() + " kwam niet op het netwerk van " + core.hostname()
                        + ": " + com.senne.imttech.security.net.Networks.glassesNetwork(player).state());
    }

    /**
     * Zet het apparaat op deze plek (dat er al staat) met deze naam in het netwerk van deze kern, zoals in het spel na het
     * neerzetten en hernoemen. De kern moet het apparaat besturen (in zijn gebied, of aan zijn kabel). Een oude regel op die plek
     * (van een vorige ronde in dezelfde testwereld) gaat eerst weg.
     */
    static void nameInNetwork(ServerLevel level, SecurityCoreBlockEntity core, BlockPos abs, String name) {
        core.ensureSystem(level);
        com.senne.imttech.security.net.Networks.forget(level, abs);
        java.util.UUID system = com.senne.imttech.security.net.Networks.register(level, abs,
                com.senne.imttech.security.net.Networks.members(level, abs), name);
        check(system != null && system.equals(core.systemId()), "Het apparaat " + name + " kwam niet in het netwerk van "
                + core.hostname() + diagnose(level, abs, core));
        com.senne.imttech.redstone.Relay entry = com.senne.imttech.security.net.Networks.entryOf(level, List.of(abs));
        if (entry != null && !entry.name().equals(name)) {
            com.senne.imttech.security.net.Networks.rename(level, List.of(abs), abs, name);
        }
    }

    /** De apparaten en groepen in het netwerk van deze kern (zijn netwerkboek; leeg als hij er nog geen heeft). */
    static com.senne.imttech.redstone.ImtRelays book(SecurityCoreBlockEntity core) {
        var data = com.senne.imttech.security.net.NetworkBooks.get(core.getLevel().getServer()).book(core.systemId());
        return data == null ? com.senne.imttech.redstone.ImtRelays.EMPTY : data.devices();
    }

    /** Voor een foutmelding: bij welk boek en welke kern het apparaat op deze plek nu hoort, en waarom misschien niet bij de onze. */
    static String diagnose(ServerLevel level, BlockPos pos, @org.jetbrains.annotations.Nullable SecurityCoreBlockEntity core) {
        var server = level.getServer();
        var books = com.senne.imttech.security.net.NetworkBooks.get(server);
        var key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), pos, -1);
        java.util.UUID owner = books.ownerOf(key);
        SecurityCoreBlockEntity controller = com.senne.imttech.security.net.Networks.coreOf(level, pos);
        StringBuilder out = new StringBuilder(" [boek: ");
        out.append(owner == null ? "geen" : com.senne.imttech.security.net.Networks.hostOf(server, owner)
                + (books.book(owner) == null ? " (zonder boek)" : "")
                + (CoreNetworkData.get(server).findSystem(owner) == null ? " (kern nergens)" : ""));
        out.append(", bestuurd door: ").append(controller == null ? "geen kern"
                : controller.hostname() + " op " + controller.getBlockPos().toShortString());
        out.append(", zone hier: ").append(com.senne.imttech.security.zone.ZoneData.get(level).at(level.dimension(), pos) != null);
        out.append(", wacht: ").append(books.pendingIn(level.dimension()).contains(key));
        if (core != null) {
            out.append(", onze kern: ").append(core.hostname()).append(" op ").append(core.getBlockPos().toShortString())
                    .append(core.systemId() == null ? " zonder systeem" : "")
                    .append(com.senne.imttech.security.SecurityCores.hasZone(level, core.getBlockPos()) ? " met zone" : "")
                    .append(core.isOnline() ? "" : " zonder stroom");
        }
        return out.append("]").toString();
    }

    private static boolean hasLog(SecurityCoreBlockEntity core, EventLog.Type type, String text) {
        return core.log().entries().stream().anyMatch(entry -> entry.type() == type && entry.text().contains(text));
    }

    /** Een opdracht op de desktop van deze speler (zijn sessie moet op deze kern open staan). */
    private static void action(ServerPlayer player, SecurityCoreBlockEntity core, String op, CompoundTag args) {
        SecurityOs.handleAction(player, new OsActionPayload(core.getBlockPos(), op, args));
    }

    private static CompoundTag ip(String ip) {
        CompoundTag args = new CompoundTag();
        args.putString("ip", ip);
        return args;
    }

    /**
     * Een ander IP (jouw melding: "ip kun je nog niet veranderen kun je dat fixen"; jouw wens: "een keycard gewoon een unique
     * id ... het ip adres hoeft hij dus niet te weten en kan dus ook veranderen"):
     * <ul>
     *   <li>een kern van vóór hoofdstuk 158 krijgt een vast nummer en onthoudt zijn oude IP; zijn oude kaart (met alleen dat
     *       IP) en een nieuwe kaart (met het vaste nummer) zijn allebei geldig;</li>
     *   <li>geen IP, een getal boven 255, 127.x, een laatste getal 0, een 0 vooraan, het IP dat hij al heeft en het IP van een
     *       andere kern worden geweigerd;</li>
     *   <li>een goed IP: de kern staat in het netwerk onder het nieuwe IP en niet meer onder het oude; een laptop die over het
     *       oude IP binnenkwam, ligt eruit, de desktop op de kern zelf niet; beide kaarten werken nog; het staat in het
     *       logboek;</li>
     *   <li>Random geeft een ander, goed IP.</li>
     * </ul>
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "computers")
    public static void a_new_ip_keeps_the_keycards_working(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 2), "ip-owner");
        SecurityCoreBlockEntity core = poweredCore(helper, new BlockPos(5, 3, 5), owner);
        SecurityCoreBlockEntity other = poweredCore(helper, new BlockPos(12, 3, 12), owner);
        core.setPassword("abcd12", level.random);
        GlobalPos here = GlobalPos.of(level.dimension(), core.getBlockPos());

        // Een kern van vóór hoofdstuk 158: zijn IP van nu wordt zijn oude IP, en hij krijgt een vast nummer.
        String oldIp = core.ip();
        core.pretendBeforeSystemIdsForTests(level);
        check(oldIp.equals(core.legacyIp()) && !core.systemKey().isEmpty() && core.ip().equals(oldIp),
                "Een oude kern onthield zijn IP niet als oud IP (" + core.legacyIp() + ") of kreeg geen vast nummer");
        check(!other.systemKey().isEmpty() && !other.systemKey().equals(core.systemKey()) && other.legacyIp().isEmpty(),
                "Een nieuwe kern kreeg geen eigen vast nummer, of toch een oud IP");
        var issued = core.logic().issue("Lab", 1, "test", "");
        KeycardData oldCard = new KeycardData(oldIp, core.hostname(), issued.number(), 1, "Lab");
        KeycardData newCard = KeycardData.forCore(core, issued.number(), 1, "Lab");
        check(core.logic().isValid(core, oldCard) && core.logic().isValid(core, newCard),
                "Een oude of nieuwe kaart van deze kern is niet geldig");
        check(!other.logic().isValid(other, KeycardData.forCore(core, issued.number(), 1, "Lab")),
                "Een kaart van de ene kern is geldig bij de andere");

        // Een vreemde die het wachtwoord kent, komt met zijn laptop binnen over het (oude) IP.
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 2), "ip-stranger");
        stranger.getInventory().add(new ItemStack(ModItems.HACKING_LAPTOP.get()));
        SecurityOs.login(stranger, oldIp, "abcd12");
        check(SecurityOs.hasDesktop(stranger), "De vreemde met het wachtwoord kwam niet binnen met zijn laptop");

        // De eigenaar opent de desktop op de kern zelf. Foute IP's: niets verandert.
        SecurityOs.open(owner, core.getBlockPos());
        check(SecurityOs.hasDesktop(owner), "De eigenaar kon de desktop op de kern niet openen");
        for (String bad : List.of("", "10.0.0", "10.0.0.256", "127.0.0.5", "10.0.0.0", "010.1.2.3", "a.b.c.d", oldIp, other.ip())) {
            action(owner, core, "ip_set", ip(bad));
            check(core.ip().equals(oldIp), "Het foute IP \"" + bad + "\" werd toch het IP van de kern (" + core.ip() + ")");
        }

        // Een goed, vrij IP.
        String fresh = CoreNetworkData.get(level).taken("10.77.0.5") ? "10.77.0.6" : "10.77.0.5";
        action(owner, core, "ip_set", ip(fresh));
        check(core.ip().equals(fresh), "Het nieuwe IP werd niet bewaard: " + core.ip());
        CoreNetworkData network = CoreNetworkData.get(level);
        check(here.equals(network.find(fresh)) && network.find(oldIp) == null,
                "Het netwerk vindt de kern niet onder zijn nieuwe IP, of nog onder het oude");
        check(!SecurityOs.hasDesktop(stranger), "De laptop die over het oude IP binnenkwam, bleef verbonden");
        check(SecurityOs.hasDesktop(owner), "De desktop op de kern zelf ging dicht bij een nieuw IP");
        check(core.logic().isValid(core, oldCard) && core.logic().isValid(core, newCard),
                "Na een nieuw IP werkt een kaart niet meer");
        check(hasLog(core, EventLog.Type.SYSTEM, "changed the IP from " + oldIp + " to " + fresh),
                "Het nieuwe IP staat niet in het logboek");
        // Over het oude IP komt niemand meer binnen, over het nieuwe wel.
        SecurityOs.login(stranger, oldIp, "abcd12");
        check(!SecurityOs.hasDesktop(stranger), "Over het oude IP kwam de laptop nog binnen");
        SecurityOs.login(stranger, fresh, "abcd12");
        check(SecurityOs.hasDesktop(stranger), "Over het nieuwe IP kwam de laptop niet binnen");

        // Random: een ander IP dat klopt.
        CompoundTag random = new CompoundTag();
        random.putBoolean("random", true);
        action(owner, core, "ip_set", random);
        check(!core.ip().equals(fresh) && IpAddresses.problem(core.ip()) == null && here.equals(network.find(core.ip())),
                "Random gaf geen ander goed IP: " + core.ip());
        SecurityOs.close(owner);
        SecurityOs.close(stranger);
        helper.succeed();
    }

    // ================================================================ Forwarden

    /** Een relais op deze plek, neergezet door deze speler, met deze naam in het netwerk van deze kern. */
    private static BlockPos relayOf(GameTestHelper helper, ServerPlayer owner, SecurityCoreBlockEntity core, BlockPos pos,
                                    String name) {
        helper.setBlock(pos, com.senne.imttech.registry.ModBlocks.RELAY.get());
        BlockPos abs = helper.absolutePos(pos);
        ((com.senne.imttech.redstone.RelayBlockEntity) helper.getBlockEntity(pos)).setOwner(owner);
        nameInNetwork(helper.getLevel(), core, abs, name);
        return abs;
    }

    private static boolean on(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(com.senne.imttech.redstone.RelayBlock.POWERED);
    }

    /** Voor een foutmelding: wat I.M.T het laatst zei. */
    private static String said() {
        return " (I.M.T zei: '" + com.senne.imttech.redstone.ImtRedstone.lastToldText() + "')";
    }

    /** De argumenten van de app Forward: dit apparaat, naar dit IP, met dit wachtwoord (dat je voor de forward kiest). */
    private static CompoundTag forwardArgs(com.senne.imttech.security.net.DeviceKey key, String ip, String password) {
        CompoundTag args = key.save();
        args.putString("ip", ip);
        args.putString("pw", password);
        return args;
    }

    /** Hoofdstuk 163: het eigen wachtwoord van een forward in deze tests (niet het wachtwoord van een kern). */
    static final String FORWARD_PASSWORD = "door42";

    /** Hoofdstuk 163: op de kern die het apparaat krijgt het wachtwoord van een forward typen (Forward > Incoming > Accept...). */
    private static com.senne.imttech.security.net.Forwards.Result accept(ServerPlayer player, SecurityCoreBlockEntity core, String password) {
        CompoundTag args = new CompoundTag();
        args.putString("pw", password);
        return com.senne.imttech.security.net.Forwards.handle(player, core, "fwd_accept", args);
    }

    /** Hoeveel forwards op deze kern op hun wachtwoord wachten, volgens het scherm van de app Forward. */
    private static int waiting(SecurityCoreBlockEntity core) {
        return com.senne.imttech.security.net.Forwards.snapshot((ServerLevel) core.getLevel(), core).getInt("wait");
    }

    /** Staat dit apparaat (van welke kern ook) in de volledige lijst van het netwerk van deze kern? */
    private static boolean inNetwork(SecurityCoreBlockEntity core, com.senne.imttech.security.net.DeviceKey key, String name) {
        return com.senne.imttech.security.net.Networks.effective(core.getLevel().getServer(), core.systemId(), core.ip())
                .relays().stream().anyMatch(relay -> key.matches(relay) && (name.isEmpty() || relay.name().equals(name)));
    }

    /**
     * IP forwarding (jouw wens: "per device een IP en PASSWORD ingeven om het te forwarden naar een andere core"), met een
     * eigen wachtwoord per forward (hoofdstuk 163, jouw melding: "als je een ip forward instelt heb je meteen ip en pasword van
     * de core en kun je zo makkelijk inbreken"; jouw antwoord: "je kiest voor elke forward een eigen wachtwoord"):
     * <ul>
     *   <li>Alice forwardt haar relais in de app Forward naar het IP van Bob's kern, met een wachtwoord dat zij kiest. Het
     *       wachtwoord van Bob's kern heeft ze niet nodig (ze kent het niet), en dat van haar eigen kern mag ze niet nemen.
     *       De forward wacht: Bob's netwerk heeft het relais nog niet, en zijn kern laat niet zien wat er wacht (alleen dat);</li>
     *   <li>Bob typt het wachtwoord van de forward op zijn kern: met een fout wachtwoord niet (in het logboek), met het goede
     *       werkt de forward (in het logboek van Bob's kern);</li>
     *   <li>Bob schakelt het met zijn bril (verbonden met zijn eigen kern), één apparaat en op naam, en de diagrammen van zijn
     *       kern ook; in Groups geeft hij het een bijnaam (op Alice's kern heet het nog zo), en in Devices zet hij het aan en uit;</li>
     *   <li>Alice heeft het zelf ook nog (het blijft van haar netwerk);</li>
     *   <li>Bob verandert het wachtwoord van zijn kern: de forward stopt (jouw antwoord: "Het blijft werken zolang het IP en
     *       wachtwoord juist blijven") en wacht weer op zijn eigen wachtwoord;</li>
     *   <li>Bob typt het wachtwoord van de forward opnieuw: hij werkt weer, met de bijnaam van toen. Daarna kan Bob hem
     *       weigeren (Refuse), en dat ziet Alice in haar logboek.</li>
     * </ul>
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "relays")
    public static void a_forwarded_relay_works_on_the_other_network(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        ServerPlayer alice = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1), "fwd-alice");
        ServerPlayer bob = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(13, 2, 13), "fwd-bob");
        SecurityCoreBlockEntity home = poweredCore(helper, new BlockPos(1, 2, 4), alice);
        SecurityCoreBlockEntity away = poweredCore(helper, new BlockPos(13, 2, 10), bob);
        home.setPassword("alice1", level.random);
        away.setPassword(PASSWORD, level.random);
        BlockPos door = new BlockPos(3, 2, 3);
        BlockPos abs = relayOf(helper, alice, home, door, "Vault door");
        var key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), abs, -1);
        var books = com.senne.imttech.security.net.NetworkBooks.get(server);

        // Alice aan de desktop van haar kern. Een wachtwoord dat geen wachtwoord mag zijn, of dat van haar eigen kern: niets.
        SecurityOs.open(alice, home.getBlockPos());
        check(SecurityOs.hasDesktop(alice), "Alice kon de desktop van haar kern niet openen");
        action(alice, home, "fwd_set", forwardArgs(key, away.ip(), "ab"));
        check(books.book(home.systemId()).forward(key) == null, "Met een te kort wachtwoord werd het relais toch geforward");
        action(alice, home, "fwd_set", forwardArgs(key, away.ip(), "alice1"));
        check(books.book(home.systemId()).forward(key) == null,
                "Alice mocht het wachtwoord van haar eigen kern aan een forward geven (dat geeft ze dan aan Bob)");
        // Een eigen wachtwoord voor deze forward. Het wachtwoord van Bob's kern kent ze niet, en dat hoeft ook niet.
        action(alice, home, "fwd_set", forwardArgs(key, away.ip(), FORWARD_PASSWORD));
        var forward = books.book(home.systemId()).forward(key);
        check(forward != null, "Met een eigen wachtwoord werd het relais niet geforward");
        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                == com.senne.imttech.security.net.Networks.ForwardState.PASSWORD, "De forward werkt al voor Bob hem aannam: "
                + com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward));
        check(!inNetwork(away, key, ""), "Het relais staat al in Bob's netwerk voor hij de forward aannam");
        check(com.senne.imttech.security.net.Forwards.snapshot(level, away).getList("in", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty()
                && waiting(away) == 1, "Bob's kern hoort alleen te zeggen dat er 1 forward wacht, niet welke");
        check(!away.checkPassword(FORWARD_PASSWORD) && !home.checkPassword(FORWARD_PASSWORD),
                "Het wachtwoord van de forward is dat van een kern");

        // Bob, aan zijn eigen kern: het wachtwoord van een kern is het niet, een gok ook niet. Het goede wel.
        check(accept(bob, away, PASSWORD).error() && accept(bob, away, "guess1").error(),
                "Bob kon de forward aannemen met een fout wachtwoord");
        check(hasLog(away, EventLog.Type.LOGIN_FAIL, "Wrong forward password from fwd-bob"),
                "Het foute wachtwoord staat niet in het logboek van Bob's kern");
        check(!inNetwork(away, key, ""), "Na een fout wachtwoord staat het relais toch in Bob's netwerk");
        var accepted = accept(bob, away, FORWARD_PASSWORD);
        check(!accepted.error(), "Bob kon de forward niet aannemen met het goede wachtwoord: " + accepted.text());
        forward = books.book(home.systemId()).forward(key);
        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                == com.senne.imttech.security.net.Networks.ForwardState.LIVE, "De forward werkt niet: "
                + com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward));
        check(hasLog(away, EventLog.Type.SYSTEM, "Vault door of " + home.hostname() + " is forwarded here by fwd-alice"),
                "Het logboek van Bob's kern zegt niet dat er iets hierheen geforward wordt");
        check(hasLog(home, EventLog.Type.SYSTEM, away.hostname() + " accepted the forward of Vault door"),
                "Alice ziet in haar logboek niet dat Bob de forward aannam");
        check(inNetwork(away, key, "Vault door"), "Het geforwarde relais staat niet in het netwerk van Bob's kern");
        check(waiting(away) == 0, "Na het aannemen wacht er nog een forward op Bob's kern");
        check(accept(bob, away, FORWARD_PASSWORD).error(), "Dezelfde forward kon twee keer aangenomen worden");

        // Bob, met zijn bril op zijn eigen kern: één apparaat, en op naam.
        connectGlasses(bob, away);
        com.senne.imttech.redstone.ImtRedstone.handleAction(bob, com.senne.imttech.network.RelayActionPayload.switchOne(key,
                home.hostname(), com.senne.imttech.redstone.ImtRedstone.Op.ON));
        check(on(helper, door), "Bob zette het geforwarde relais niet aan met zijn bril" + said());
        com.senne.imttech.redstone.ImtRedstone.handleAction(bob, com.senne.imttech.network.RelayActionPayload.switchNamed(
                "Vault door", com.senne.imttech.redstone.ImtRedstone.Op.OFF));
        check(!on(helper, door), "Bob zette het geforwarde relais niet uit op zijn naam" + said());

        // De diagrammen van Bob's kern.
        com.senne.imttech.logic.LogicDevices.refresh(level, away);
        check(com.senne.imttech.logic.LogicDevices.switchByName(level, away, "Vault door",
                com.senne.imttech.redstone.ImtRedstone.Op.ON, 20) == 1 && on(helper, door),
                "Een diagram van Bob's kern schakelde het geforwarde relais niet");
        com.senne.imttech.logic.LogicDevices.switchByName(level, away, "Vault door", com.senne.imttech.redstone.ImtRedstone.Op.OFF, 20);

        // Een bijnaam op Bob's kern (Groups): op Alice's kern heet het nog zo.
        CompoundTag alias = key.save();
        alias.putString("via", home.hostname());
        alias.putString("name", "Alice door");
        var renamed = com.senne.imttech.security.net.GroupsDesktop.handle(bob, away, "grp_dev", alias);
        check(!renamed.error(), "Een bijnaam geven lukte niet: " + renamed.text());
        check(inNetwork(away, key, "Alice door"), "Bob's netwerk kent de bijnaam niet");
        check(books.book(home.systemId()).entry(key).name().equals("Vault door"), "Op Alice's kern veranderde de naam mee");
        com.senne.imttech.logic.LogicDevices.refresh(level, away);
        check(!away.logic().devices("Alice door").isEmpty(), "De diagrammen van Bob's kern kennen de bijnaam niet");

        // Aan en uit in Devices op Bob's kern.
        CompoundTag toggle = key.save();
        toggle.putBoolean("on", true);
        check(!com.senne.imttech.security.net.Forwards.handle(bob, away, "fwd_toggle", toggle).error() && on(helper, door),
                "Devices op Bob's kern zette het geforwarde relais niet aan");
        toggle.putBoolean("on", false);
        com.senne.imttech.security.net.Forwards.handle(bob, away, "fwd_toggle", toggle);
        check(!on(helper, door), "Devices op Bob's kern zette het geforwarde relais niet uit");

        // Alice heeft het zelf ook nog.
        connectGlasses(alice, home, "alice1");
        com.senne.imttech.redstone.ImtRedstone.handleAction(alice, com.senne.imttech.network.RelayActionPayload.switchOne(key, "",
                com.senne.imttech.redstone.ImtRedstone.Op.ON));
        check(on(helper, door), "Alice kon haar eigen relais niet meer schakelen nu het geforward is" + said());
        com.senne.imttech.redstone.ImtRedstone.handleAction(alice, com.senne.imttech.network.RelayActionPayload.switchOne(key, "",
                com.senne.imttech.redstone.ImtRedstone.Op.OFF));

        // Bob verandert het wachtwoord van zijn kern: de forward stopt, en wacht weer op zijn eigen wachtwoord.
        away.setPassword("newpw9", level.random);
        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                == com.senne.imttech.security.net.Networks.ForwardState.PASSWORD, "Na een nieuw wachtwoord werkt de forward nog");
        check(waiting(away) == 1, "Na een nieuw wachtwoord op Bob's kern wacht de forward niet opnieuw op zijn wachtwoord");
        check(!inNetwork(away, key, ""), "Na een nieuw wachtwoord staat het relais nog in Bob's netwerk");
        com.senne.imttech.logic.LogicDevices.refresh(level, away);
        check(com.senne.imttech.logic.LogicDevices.switchByName(level, away, "Alice door",
                com.senne.imttech.redstone.ImtRedstone.Op.ON, 20) == 0 && !on(helper, door),
                "Na een nieuw wachtwoord schakelde een diagram van Bob's kern het relais nog");
        check(!com.senne.imttech.logic.LogicDevices.mayReach(server, away.systemId(), key),
                "Na een nieuw wachtwoord mag Bob's netwerk het relais nog bereiken");

        // Bob typt het wachtwoord van de forward opnieuw (Alice hoeft niets te doen): hij werkt weer, met zijn bijnaam. Dan
        // weigert Bob hem.
        check(accept(bob, away, "newpw9").error(), "Het nieuwe wachtwoord van Bob's kern nam de forward aan");
        check(!accept(bob, away, FORWARD_PASSWORD).error(), "Bob kon de forward niet opnieuw aannemen");
        check(com.senne.imttech.security.net.Networks.forwardTarget(server, key) != null,
                "Opnieuw aangenomen werkt de forward niet");
        check(inNetwork(away, key, "Alice door"), "Na het opnieuw aannemen is de bijnaam van Bob's kern weg");
        check(!com.senne.imttech.security.net.Forwards.handle(bob, away, "fwd_refuse", key.save()).error()
                && books.book(home.systemId()).forward(key) == null, "Bob kon de forward niet weigeren");
        check(hasLog(home, EventLog.Type.SYSTEM, away.hostname() + " refused the forward of Vault door"),
                "Alice ziet in haar logboek niet dat Bob de forward weigerde");
        check(com.senne.imttech.security.net.Forwards.handle(alice, home, "fwd_stop", key.save()).error(),
                "Een forward die er niet meer is, kon je nog stoppen");
        SecurityOs.close(alice);
        helper.succeed();
    }

    /**
     * Een ingang forwarden (jouw antwoord: alles wat in een netwerk kan): Alice forwardt haar netwerkknop "Bell" naar de kern
     * van Bob. Drukt iemand erop, dan draait het diagram van Bob's kern ({@code when button("Bell")}), en gaat zijn lamp aan.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "logic_runner")
    public static void a_forwarded_button_runs_the_diagrams_of_the_other_core(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer alice = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 3, 1), "fwd-bell-alice");
        ServerPlayer bob = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(12, 3, 8), "fwd-bell-bob");
        SecurityCoreBlockEntity home = poweredCore(helper, new BlockPos(1, 3, 3), alice);
        SecurityCoreBlockEntity away = poweredCore(helper, new BlockPos(12, 3, 12), bob);
        away.setPassword(PASSWORD, level.random);
        BlockPos rack = new BlockPos(14, 3, 14);
        ImtTechGameTests.placeServer(helper, rack, away);
        BlockPos bell = new BlockPos(3, 3, 2);
        helper.setBlock(bell, com.senne.imttech.registry.ModBlocks.NETWORK_BUTTON.get());
        ((com.senne.imttech.logic.InputDeviceBlockEntity) helper.getBlockEntity(bell)).setName("Bell");
        BlockPos bellAbs = helper.absolutePos(bell);
        BlockPos lamp = new BlockPos(12, 3, 10);
        helper.setBlock(lamp, com.senne.imttech.registry.ModBlocks.RELAY.get());
        nameInNetwork(level, away, helper.absolutePos(lamp), "Lamp");

        SecurityOs.open(alice, home.getBlockPos());
        var key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), bellAbs, -1);
        action(alice, home, "fwd_set", forwardArgs(key, away.ip(), FORWARD_PASSWORD));
        SecurityOs.close(alice);
        check(com.senne.imttech.logic.LogicDevices.forwardedInputs(level, away).stream()
                .noneMatch(input -> input.name().equals("Bell")), "Bob's kern kent de knop al voor hij de forward aannam");
        check(!accept(bob, away, FORWARD_PASSWORD).error(), "Bob kon de forward van de knop niet aannemen");
        check(com.senne.imttech.logic.LogicDevices.forwardedInputs(level, away).stream()
                .anyMatch(input -> input.name().equals("Bell")), "Bob's kern kent de geforwarde knop Bell niet");
        helper.runAfterDelay(2, () -> {
            ImtTechGameTests.startServer(helper, rack, away);
            String code = """
                    when button("Bell"):
                        on("Lamp")
                    """;
            away.logic().put(null, new com.senne.imttech.logic.program.LogicProgram("Doorbell", true,
                    com.senne.imttech.logic.program.GraphConverter.toGraph(com.senne.imttech.logic.program.ScriptParser.parse(code), null),
                    code));
            com.senne.imttech.logic.LogicDevices.refresh(level, away);
            com.senne.imttech.logic.LogicEvents.clear();
            com.senne.imttech.logic.LogicEvents.button(level, bellAbs, alice);
        });
        helper.runAfterDelay(25, () -> {
            var entries = away.log().entries();
            check(on(helper, lamp), "De geforwarde knop startte het diagram van Bob's kern niet. Logboek: "
                    + (entries.isEmpty() ? "" : entries.getLast().text()));
            helper.succeed();
        });
    }

    /**
     * Naar een andere dimensie (jouw antwoord: "Ik wil ook nog een nieuwe block die power gebruikt (veel) ... Deze block heb je
     * nodig om te kunnen forwarden tussen dimensies", aan beide kanten; "Ook de bril heeft hem nodig"):
     * <ul>
     *   <li>Alice (gewone wereld) forwardt haar relais naar Bob's kern in de Nether: dat kan, maar het werkt pas als beide kernen
     *       een Interdimensional Transmitter met stroom hebben (eerst geen, dan alleen thuis: nog niet);</li>
     *   <li>met beide: de diagrammen van Bob's kern in de Nether schakelen het relais in de gewone wereld, en Bob's bril (in de
     *       gewone wereld, verbonden met zijn kern in de Nether) ook;</li>
     *   <li>zonder stroom op de transmitter in de Nether: de forward en Bob's bril hebben geen verbinding meer.</li>
     * </ul>
     * Het stuk Nether boven de test houden we zelf geladen (er is daar geen speler) en ruimen we na afloop op.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "arsenal_status")
    public static void a_forward_to_another_dimension_needs_two_transmitters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        ServerLevel nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
        check(nether != null, "Deze testserver heeft geen Nether");
        BlockPos spot = helper.absolutePos(new BlockPos(8, 0, 8)).atY(100);
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(spot);
        nether.setChunkForced(chunk.x, chunk.z, true);
        ServerPlayer alice = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1), "dim-alice");
        ServerPlayer bob = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 1), "dim-bob");
        SecurityCoreBlockEntity home = poweredCore(helper, new BlockPos(1, 2, 4), alice);
        BlockPos door = new BlockPos(3, 2, 3);
        BlockPos abs = relayOf(helper, alice, home, door, "Portal door");
        var key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), abs, -1);
        BlockPos homeTx = new BlockPos(1, 2, 6);
        helper.setBlock(homeTx.below(), com.senne.imttech.registry.ModBlocks.HEAT_GENERATOR.get());
        ((com.senne.imttech.station.ChargerBlockEntity) helper.getBlockEntity(homeTx.below())).fill(5_000);
        helper.setBlock(homeTx, com.senne.imttech.registry.ModBlocks.INTERDIMENSIONAL_TRANSMITTER.get());
        var network = CoreNetworkData.get(server);
        var books = com.senne.imttech.security.net.NetworkBooks.get(server);
        helper.startSequence()
                .thenWaitUntil(() -> check(com.senne.imttech.security.net.Networks.ready(nether, spot), "Het stuk Nether laadde niet"))
                .thenExecute(() -> {
                    // Bob's kern in de Nether, met stroom, en een transmitter ernaast (nog zonder stroom).
                    nether.setBlockAndUpdate(spot.below(), com.senne.imttech.registry.ModBlocks.HEAT_GENERATOR.get().defaultBlockState());
                    ((com.senne.imttech.station.ChargerBlockEntity) nether.getBlockEntity(spot.below())).fill(5_000);
                    nether.setBlockAndUpdate(spot, com.senne.imttech.registry.ModBlocks.SECURITY_CORE.get().defaultBlockState());
                    SecurityCoreBlockEntity away = (SecurityCoreBlockEntity) nether.getBlockEntity(spot);
                    away.setOwner(bob);
                    away.ensureSystem(nether);
                    away.setPassword(PASSWORD, nether.random);
                    away.powerTick(nether);
                    BlockPos awayTx = spot.east(2);
                    nether.setBlockAndUpdate(awayTx, com.senne.imttech.registry.ModBlocks.INTERDIMENSIONAL_TRANSMITTER.get().defaultBlockState());
                    try {
                        // Forwarden kan, maar zonder transmitters werkt het niet.
                        SecurityOs.open(alice, home.getBlockPos());
                        action(alice, home, "fwd_set", forwardArgs(key, away.ip(), FORWARD_PASSWORD));
                        check(books.book(home.systemId()).forward(key) != null, "Naar een kern in een andere dimensie kon je niet forwarden");
                        check(!accept(bob, away, FORWARD_PASSWORD).error(), "Bob's kern in de Nether kon de forward niet aannemen");
                        var forward = books.book(home.systemId()).forward(key);
                        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                                == com.senne.imttech.security.net.Networks.ForwardState.NO_TRANSMITTER, "Zonder transmitters werkt de forward toch");
                        check(!inNetwork(away, key, ""), "Zonder transmitters staat het relais toch in Bob's netwerk");
                        // Alleen de transmitter thuis met stroom: nog niet.
                        ((com.senne.imttech.lan.TransmitterBlockEntity) helper.getBlockEntity(homeTx)).updateOnline(level);
                        home.powerTick(level);
                        check(network.hasTransmitter(server, net.minecraft.core.GlobalPos.of(level.dimension(), home.getBlockPos())),
                                "De transmitter met stroom telt niet voor de kern thuis");
                        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                                == com.senne.imttech.security.net.Networks.ForwardState.NO_TRANSMITTER,
                                "Met alleen een transmitter thuis werkt de forward toch");
                        // Ook die in de Nether met stroom: nu werkt hij.
                        nether.setBlockAndUpdate(awayTx.below(), com.senne.imttech.registry.ModBlocks.HEAT_GENERATOR.get().defaultBlockState());
                        ((com.senne.imttech.station.ChargerBlockEntity) nether.getBlockEntity(awayTx.below())).fill(5_000);
                        ((com.senne.imttech.lan.TransmitterBlockEntity) nether.getBlockEntity(awayTx)).updateOnline(nether);
                        away.powerTick(nether);
                        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                                == com.senne.imttech.security.net.Networks.ForwardState.LIVE, "Met twee transmitters werkt de forward niet: "
                                + com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward));
                        com.senne.imttech.logic.LogicDevices.refresh(nether, away);
                        check(com.senne.imttech.logic.LogicDevices.switchByName(nether, away, "Portal door",
                                com.senne.imttech.redstone.ImtRedstone.Op.ON, 20) == 1 && on(helper, door),
                                "Een diagram van de kern in de Nether schakelde het relais in de gewone wereld niet");
                        com.senne.imttech.logic.LogicDevices.switchByName(nether, away, "Portal door",
                                com.senne.imttech.redstone.ImtRedstone.Op.OFF, 20);
                        // Bob's bril, in de gewone wereld, verbonden met zijn kern in de Nether (die een transmitter heeft).
                        connectGlasses(bob, away);
                        com.senne.imttech.redstone.ImtRedstone.handleAction(bob, com.senne.imttech.network.RelayActionPayload.switchNamed(
                                "Portal door", com.senne.imttech.redstone.ImtRedstone.Op.ON));
                        check(on(helper, door), "Bob's bril schakelde het relais niet via zijn kern in de Nether" + said());
                        // Hoofdstuk 143: de laptop en de telefoon bereiken die kern in de Nether ook (verbinden, wachtwoord, en klaar).
                        check(SecurityOs.connect(bob, away.ip(), PASSWORD, message -> { }) == away,
                                "Bob's laptop kwam niet bij zijn kern in de Nether, terwijl die een transmitter met stroom heeft");
                        // Geen stroom meer op de transmitter in de Nether.
                        nether.setBlockAndUpdate(awayTx.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        ((com.senne.imttech.lan.TransmitterBlockEntity) nether.getBlockEntity(awayTx)).updateOnline(nether);
                        away.powerTick(nether);
                        check(com.senne.imttech.security.net.Networks.glassesNetwork(bob).state()
                                == com.senne.imttech.security.net.NetworkView.NO_TRANSMITTER,
                                "Zonder stroom op de transmitter in de Nether heeft Bob's bril nog verbinding");
                        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                                == com.senne.imttech.security.net.Networks.ForwardState.NO_TRANSMITTER,
                                "Zonder stroom op de transmitter in de Nether werkt de forward nog");
                        String[] answer = {""};
                        check(SecurityOs.connect(bob, away.ip(), PASSWORD, message -> answer[0] = message) == null
                                        && answer[0].contains("Transmitter"),
                                "Zonder stroom op de transmitter in de Nether komt Bob's laptop er toch bij: " + answer[0]);
                    } finally {
                        SecurityOs.close(alice);
                        for (BlockPos pos : List.of(awayTx.below(), awayTx, spot, spot.below())) {
                            nether.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        }
                        nether.setChunkForced(chunk.x, chunk.z, false);
                    }
                })
                .thenSucceed();
    }

    /**
     * Een forward is voor de kern waarvoor hij ingesteld werd (gevonden door de nalezing): Bob geeft zijn kern een ander IP, en
     * Carol neemt het oude IP. Carol ziet de forward van Alice niet bij wat er binnenkomt, kan hem niet weigeren, en de forward
     * zegt dat er een ander systeem op dat IP zit.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "relays")
    public static void a_forward_is_only_for_the_core_it_was_set_for(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        ServerPlayer alice = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1), "only-alice");
        ServerPlayer bob = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(13, 2, 13), "only-bob");
        ServerPlayer carol = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(13, 2, 1), "only-carol");
        SecurityCoreBlockEntity home = poweredCore(helper, new BlockPos(1, 2, 4), alice);
        SecurityCoreBlockEntity away = poweredCore(helper, new BlockPos(13, 2, 10), bob);
        SecurityCoreBlockEntity other = poweredCore(helper, new BlockPos(13, 2, 5), carol);
        away.setPassword(PASSWORD, level.random);
        other.setPassword(PASSWORD, level.random);
        BlockPos abs = relayOf(helper, alice, home, new BlockPos(3, 2, 3), "Vault door");
        var key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), abs, -1);
        var books = com.senne.imttech.security.net.NetworkBooks.get(server);
        SecurityOs.open(alice, home.getBlockPos());
        action(alice, home, "fwd_set", forwardArgs(key, away.ip(), FORWARD_PASSWORD));
        SecurityOs.close(alice);
        check(!accept(bob, away, FORWARD_PASSWORD).error(), "Bob kon de forward niet aannemen");
        var forward = books.book(home.systemId()).forward(key);
        check(forward != null && away.systemId().equals(forward.target()), "De forward onthoudt niet voor welke kern hij is");
        check(!com.senne.imttech.security.net.Forwards.snapshot(level, away).getList("in", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(),
                "Bob ziet de forward niet bij wat er binnenkomt");

        // Een nieuw wachtwoord op Bob's kern (zoals na een overname met de laptop): de forward werkt niet meer, en Bob's kern
        // ziet hem niet meer en kan hem niet weigeren (wie hem hackte, ziet zo niet waar de apparaten van anderen staan).
        away.setPassword("other9", level.random);
        check(com.senne.imttech.security.net.Forwards.snapshot(level, away).getList("in", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(),
                "Na een nieuw wachtwoord ziet Bob's kern de forward die niet meer werkt nog");
        check(com.senne.imttech.security.net.Forwards.handle(bob, away, "fwd_refuse", key.save()).error()
                && books.book(home.systemId()).forward(key) != null, "Na een nieuw wachtwoord kon Bob's kern de forward nog weigeren");

        // Bob neemt een ander IP; Carol neemt het oude.
        String oldIp = away.ip();
        String bobsNew = CoreNetworkData.get(level).taken("10.81.0.9") ? "10.81.0.10" : "10.81.0.9";
        away.changeIp(level, bobsNew);
        other.changeIp(level, oldIp);
        check(com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward)
                == com.senne.imttech.security.net.Networks.ForwardState.NO_SYSTEM,
                "Op het oude IP zit een ander systeem, maar de forward zegt "
                        + com.senne.imttech.security.net.Networks.forwardState(server, home.systemId(), key, forward));
        check(com.senne.imttech.security.net.Forwards.snapshot(level, other).getList("in", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(),
                "Carol ziet bij wat er binnenkomt de forward die voor Bob bedoeld was");
        // Hoofdstuk 163: ook met het wachtwoord van de forward krijgt Carol hem niet (hij is voor Bob's kern), en bij haar
        // wacht er niets.
        check(waiting(other) == 0, "Bij Carol wacht een forward die voor Bob bedoeld was");
        check(accept(carol, other, FORWARD_PASSWORD).error() && !inNetwork(other, key, ""),
                "Carol nam met het wachtwoord van de forward een forward aan die voor Bob's kern bedoeld was");
        check(com.senne.imttech.security.net.Forwards.handle(carol, other, "fwd_refuse", key.save()).error()
                && books.book(home.systemId()).forward(key) != null, "Carol kon de forward voor Bob weigeren");
        helper.succeed();
    }

    /**
     * Wie namen in een netwerk mag schrijven, zet er ook apparaten in (gevonden door de nalezing: een vreemde vulde anders het
     * boek van een kern zonder zone met goedkope apparaten). Een camera met een naam die het netwerk al kent (hier de groep
     * "turrets"), krijgt een standaardnaam: anders verborg hij die groep voor je stem. Twee keer LINK op een stroomkast maakt
     * geen tweede groep.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "relays")
    public static void strangers_and_block_names_stay_out_of_your_network(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1), "keep-owner");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 2, 1), "keep-stranger");
        SecurityCoreBlockEntity core = poweredCore(helper, new BlockPos(1, 2, 8), owner);
        // Een relais van een vreemde in het gebied van de kern: niet in het netwerk. Van de eigenaar: wel.
        BlockPos theirs = new BlockPos(3, 2, 3);
        helper.setBlock(theirs, com.senne.imttech.registry.ModBlocks.RELAY.get());
        com.senne.imttech.security.net.Networks.forget(level, helper.absolutePos(theirs));
        com.senne.imttech.registry.ModBlocks.RELAY.get().setPlacedBy(level, helper.absolutePos(theirs), helper.getBlockState(theirs),
                stranger, ItemStack.EMPTY);
        check(com.senne.imttech.security.net.Networks.entryOf(level, List.of(helper.absolutePos(theirs))) == null,
                "Een vreemde zette een relais in het netwerk van een ander");
        BlockPos mine = new BlockPos(5, 2, 3);
        helper.setBlock(mine, com.senne.imttech.registry.ModBlocks.RELAY.get());
        com.senne.imttech.registry.ModBlocks.RELAY.get().setPlacedBy(level, helper.absolutePos(mine), helper.getBlockState(mine),
                owner, ItemStack.EMPTY);
        check(com.senne.imttech.security.net.Networks.entryOf(level, List.of(helper.absolutePos(mine))) != null,
                "Het relais van de eigenaar kwam niet in zijn netwerk" + diagnose(level, helper.absolutePos(mine), core));

        // Een camera die zelf "turrets" heet, terwijl het netwerk een groep "turrets" heeft.
        check(!com.senne.imttech.security.net.GroupsDesktop.handle(owner, core, "grp_new", groupArgs("turrets")).error(),
                "De groep turrets maken lukte niet");
        BlockPos camera = new BlockPos(7, 2, 3);
        helper.setBlock(camera, com.senne.imttech.registry.ModBlocks.SECURITY_CAMERA.get());
        BlockPos cameraAbs = helper.absolutePos(camera);
        com.senne.imttech.security.net.Networks.forget(level, cameraAbs);
        ((com.senne.imttech.security.CameraBlockEntity) helper.getBlockEntity(camera)).setName("turrets");
        com.senne.imttech.security.net.Networks.register(level, cameraAbs, List.of(cameraAbs), null);
        var entry = com.senne.imttech.security.net.Networks.entryOf(level, List.of(cameraAbs));
        check(entry != null && !entry.name().equalsIgnoreCase("turrets"),
                "Een camera nam de naam van de groep turrets over: " + (entry == null ? "geen regel" : entry.name()));
        check(((com.senne.imttech.security.CameraBlockEntity) helper.getBlockEntity(camera)).name().equals(entry.name()),
                "De camera heet zelf anders dan in het netwerk");

        // Twee keer LINK (twee keer de kanten van dezelfde kast): geen tweede groep.
        BlockPos cabinet = new BlockPos(9, 2, 3);
        helper.setBlock(cabinet, com.senne.imttech.registry.ModBlocks.POWER_CABINET.get());
        BlockPos cabinetAbs = helper.absolutePos(cabinet);
        List<String> first = List.of("c1 down", "c1 up", "c1 north", "c1 south", "c1 west", "c1 east");
        List<String> second = List.of("c2 down", "c2 up", "c2 north", "c2 south", "c2 west", "c2 east");
        check(com.senne.imttech.security.net.Networks.registerChannels(level, cabinetAbs, first, "Cabinet 1"),
                "De kanten van de kast kwamen niet in het netwerk");
        int groupsBefore = book(core).groups().size();
        com.senne.imttech.security.net.Networks.registerChannels(level, cabinetAbs, second, "Cabinet 2");
        check(book(core).groups().size() == groupsBefore && !book(core).hasGroup("Cabinet 2"),
                "Nog een keer LINK maakte een nieuwe (lege) groep");
        check(com.senne.imttech.security.net.Networks.cabinetGroup(level, cabinetAbs).equals("Cabinet 1"),
                "De kast weet niet in welke groep zijn kanten staan");
        helper.succeed();
    }

    private static CompoundTag groupArgs(String name) {
        CompoundTag args = new CompoundTag();
        args.putString("name", name);
        args.putString("parent", "");
        return args;
    }

    /**
     * Oude werelden: de lijst die elke speler vroeger zelf had (namen en groepen), verhuist bij het inloggen naar het boek van de
     * kern waar het apparaat bij hoort. Een apparaat dat er niet meer staat, valt weg. Een apparaat met alleen een standaardnaam
     * krijgt de oude naam; een apparaat dat in het netwerk al een eigen naam heeft, houdt die.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "relays")
    public static void old_relay_lists_move_to_the_core(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1), "migrate-owner");
        SecurityCoreBlockEntity core = poweredCore(helper, new BlockPos(1, 2, 8), owner);
        BlockPos front = new BlockPos(3, 2, 3);
        BlockPos garage = new BlockPos(5, 2, 3);
        BlockPos lamp = new BlockPos(7, 2, 3);
        BlockPos kept = new BlockPos(9, 2, 3);
        for (BlockPos pos : List.of(front, garage, lamp, kept)) {
            helper.setBlock(pos, com.senne.imttech.registry.ModBlocks.RELAY.get());
            com.senne.imttech.security.net.Networks.forget(level, helper.absolutePos(pos));
        }
        // Al in het netwerk: de lamp met een standaardnaam, de vierde met een eigen naam.
        com.senne.imttech.security.net.Networks.register(level, helper.absolutePos(lamp), List.of(helper.absolutePos(lamp)), null);
        nameInNetwork(level, core, helper.absolutePos(kept), "Kept");
        var dim = level.dimension();
        owner.setData(com.senne.imttech.registry.ModAttachments.RELAYS, new com.senne.imttech.redstone.ImtRelays(List.of(
                new com.senne.imttech.redstone.Relay("Front door", "doors", dim, helper.absolutePos(front)),
                new com.senne.imttech.redstone.Relay("Garage", "", dim, helper.absolutePos(garage)),
                new com.senne.imttech.redstone.Relay("Lamp", "", dim, helper.absolutePos(lamp)),
                new com.senne.imttech.redstone.Relay("Other", "", dim, helper.absolutePos(kept)),
                new com.senne.imttech.redstone.Relay("Ghost", "", dim, helper.absolutePos(new BlockPos(11, 2, 3)))),
                java.util.Map.of("doors", "house", "house", "")));
        int left = com.senne.imttech.security.net.NetworkMigration.migrate(owner);
        check(left == 0 && owner.getData(com.senne.imttech.registry.ModAttachments.RELAYS).relays().isEmpty(),
                "Na het verhuizen staat er nog " + left + " in de oude lijst");
        var book = book(core);
        var frontEntry = book.at(dim, helper.absolutePos(front));
        check(frontEntry != null && frontEntry.name().equals("Front door") && frontEntry.group().equals("doors"),
                "Front door verhuisde niet met zijn naam en groep: " + frontEntry);
        check(book.pathOf("doors").equals(List.of("house", "doors")), "De groep erboven verhuisde niet mee: " + book.pathOf("doors"));
        check(book.at(dim, helper.absolutePos(garage)) != null && book.at(dim, helper.absolutePos(garage)).name().equals("Garage"),
                "Garage verhuisde niet");
        check(book.at(dim, helper.absolutePos(lamp)).name().equals("Lamp"), "Een standaardnaam kreeg de oude naam niet: "
                + book.at(dim, helper.absolutePos(lamp)).name());
        check(book.at(dim, helper.absolutePos(kept)).name().equals("Kept"), "Een eigen naam in het netwerk werd overschreven");
        check(book.at(dim, helper.absolutePos(new BlockPos(11, 2, 3))) == null, "Een relais dat er niet meer staat, verhuisde toch");
        helper.succeed();
    }
}
