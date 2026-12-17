package com.senne.imttech.security.net;

import com.senne.imttech.alarm.AlarmSpeakerBlock;
import com.senne.imttech.energy.PowerCabinetBlock;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.light.LightSwitchBlock;
import com.senne.imttech.logic.InputDeviceBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.redstone.RelayBlock;
import com.senne.imttech.security.CameraBlock;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.SecurityDevices;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.shield.DomeGeneratorBlock;
import com.senne.imttech.shield.LaserBridgeBlock;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.turret.TurretBlock;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: de app Forward op de desktop van een kern (jouw wens van 21 november: "je moet in je core kunnen instellen per
 * relay, lasergate... dat die moet geforward worden naar een ander ip, dit is een nieuwe app op de seccore namelijk forward.
 * Hier geef je dan per device een IP en PASSWORD in om het te forwarden naar een andere core").
 *
 * <h2>Wat het doet</h2>
 * Je zit aan de desktop van de kern waar het apparaat bij hoort. Per apparaat van dit netwerk (relais, lichtschakelaars,
 * koepels, laserpoorten en -bruggen, torentjes, camera's, speakers, kanten van een stroomkast, en de ingangen: keycardlezers,
 * codepanelen, knoppen, hendels, Auth Consoles) typ je het IP van een ANDERE kern en een wachtwoord. Daarna hoort het apparaat
 * ook bij het netwerk van die kern: wie zijn bril met die kern verbond, ziet en schakelt het, de diagrammen van die kern
 * schakelen het en horen het (when turned_on, when keycard...), en het staat in zijn Devices. Een kern in een andere dimensie
 * kan ook, als beide kernen een Interdimensional Transmitter met stroom hebben (jouw antwoord).
 *
 * <h2>Het wachtwoord (hoofdstuk 163)</h2>
 * Eerst typte je hier het wachtwoord van de andere kern. Jouw melding van 27 november: "je ip forward moet een ander password
 * zijn omdat als je een ip forward instelt heb je meteen ip en pasword van de core en kun je zo makkelijk inbreken, je wil met
 * een forward mis toegang geven tot je voordeur maar niet je hele base". Jouw antwoord: "je kiest voor elke forward een eigen
 * wachtwoord". Nu:
 * <ol>
 *   <li>wie de forward instelt, KIEST een wachtwoord voor deze ene forward (4 tot 8 tekens, a-z en 0-9, en niet het
 *       wachtwoord van zijn eigen kern). De forward staat dan klaar, maar werkt nog niet;</li>
 *   <li>op de andere kern typt iemand dat wachtwoord in Forward > Incoming > Accept... Dan werkt hij.</li>
 * </ol>
 * Zo wisselt niemand het wachtwoord van een kern uit: je geeft toegang tot je voordeur, niet tot je hele basis. Wie de forward
 * instelt, kan niets in het netwerk van de andere kern zetten zonder dat die het aanneemt; en wat nog wacht, laat de andere
 * kern niet zien (alleen hoeveel er wachten), zodat een verkeerd getypt IP niet verklapt waar je deur staat.
 *
 * <h2>Hoe lang het werkt</h2>
 * Zolang het IP klopt en de andere kern het wachtwoord houdt waarmee hij de forward aannam (jouw antwoord bij hoofdstuk 158:
 * "Het blijft werken zolang het IP en wachtwoord juist blijven, dus als je iets hackt is het slim om IP en wachtwoord te
 * veranderen"). Een nieuw wachtwoord of een nieuwe eigenaar op die kern: de forward wacht weer, en zijn eigen wachtwoord moet
 * daar opnieuw getypt worden. Een ander IP: hij stopt. Op de andere kern zie je in Forward wat er binnenkomt, en daar kun je
 * een forward weigeren (Refuse). Een nieuw wachtwoord voor de forward zelf: Change... op de kern van het apparaat.
 *
 * Een fout wachtwoord bij het aannemen telt zoals bij de laptop (na te veel even wachten) en komt in het logboek van die
 * kern. Alleen op de kern zelf en met de laptop (niet op een Computer of telefoon).
 */
public final class Forwards {
    private Forwards() {}

    /** Het antwoord voor op de desktop: een zin, en of het een fout is. */
    public record Result(String text, boolean error) {
        static Result ok(String text) {
            return new Result(text, false);
        }

        static Result fail(String text) {
            return new Result(text, true);
        }
    }

    public static Result handle(ServerPlayer player, SecurityCoreBlockEntity core, String op, CompoundTag args) {
        UUID system = core.systemId();
        if (system == null) {
            return Result.fail("This system is still starting");
        }
        return switch (op) {
            case "fwd_set" -> set(player, core, system, args);
            case "fwd_stop" -> stop(player, core, system, args);
            case "fwd_accept" -> accept(player, core, system, args);
            case "fwd_refuse" -> refuse(player, core, args);
            case "fwd_toggle" -> toggle(player, core, args);
            default -> Result.fail("");
        };
    }

    /** Hoofdstuk 163: hoeveel foute forward-wachtwoorden na elkaar deze speler al typte (tot [security] passwordAttempts). */
    private static final java.util.Map<UUID, Integer> WRONG = new java.util.HashMap<>();
    /** Na te veel foute wachtwoorden: tot wanneer (speltijd) deze speler moet wachten. */
    private static final java.util.Map<UUID, Long> WAIT_UNTIL = new java.util.HashMap<>();

    /** Bij het afsluiten van de wereld: de foute wachtwoorden vergeten. */
    public static void clear() {
        WRONG.clear();
        WAIT_UNTIL.clear();
    }

    // ================================================================ Wat hoort bij dit netwerk

    /** De naam van dit apparaat van dit netwerk (uit het boek, of de naam in een lezer, paneel, knop of hendel), of null. */
    private static @Nullable String labelOf(ServerLevel level, SecurityCoreBlockEntity core, UUID system, DeviceKey key) {
        NetworkBooks books = NetworkBooks.get(level.getServer());
        NetworkBook book = books.book(system);
        Relay entry = book == null ? null : book.entry(key);
        if (entry != null) {
            return entry.name();
        }
        if (key.dimension() == level.dimension() && level.isLoaded(key.pos())
                && level.getBlockEntity(key.pos()) instanceof InputDeviceBlockEntity input
                && SecurityCores.linkedTo(level, core, key.pos())) {
            return input.name();
        }
        return null;
    }

    /** Wat voor apparaat het is (voor de lijst), of "device" als we het niet kunnen zien. */
    public static String kindOf(MinecraftServer server, DeviceKey key) {
        ServerLevel level = server.getLevel(key.dimension());
        if (level == null || !level.isLoaded(key.pos())) {
            return "device";
        }
        Block block = level.getBlockState(key.pos()).getBlock();
        if (key.channel() >= 0 && block instanceof PowerCabinetBlock) {
            return "cabinet side";
        }
        if (block instanceof RelayBlock) {
            return "relay";
        }
        if (block instanceof LightSwitchBlock) {
            return "light switch";
        }
        if (block instanceof com.senne.imttech.redstone.RelayPistonBlock) {
            return "relay piston";
        }
        if (block instanceof DomeGeneratorBlock) {
            return "dome";
        }
        if (block instanceof LaserEmitterBlock) {
            return "laser gate";
        }
        if (block instanceof LaserBridgeBlock) {
            return "laser bridge";
        }
        if (block instanceof TurretBlock) {
            return "turret";
        }
        if (block instanceof CameraBlock) {
            return "camera";
        }
        if (block instanceof AlarmSpeakerBlock) {
            return "speaker";
        }
        if (block instanceof InputDeviceBlock input) {
            return switch (input.trigger()) {
                case KEYCARD -> "reader";
                case CODEPANEL -> "code panel";
                case BUTTON -> "button";
                case LEVER -> "lever";
                default -> "console";
            };
        }
        return "device";
    }

    // ================================================================ Instellen, stoppen, weigeren

    /**
     * {@code fwd_set}: dit apparaat naar de kern met dit IP, met een wachtwoord dat je voor deze forward kiest (hoofdstuk 163).
     * Het wachtwoord van de andere kern heb je niet nodig, en we kijken ook niet in die kern (zijn stuk wereld hoeft niet
     * geladen te zijn): de forward staat klaar tot iemand hem daar aanneemt (zie {@link #accept}).
     */
    private static Result set(ServerPlayer player, SecurityCoreBlockEntity core, UUID system, CompoundTag args) {
        ServerLevel level = player.serverLevel();
        DeviceKey key = DeviceKey.load(args);
        String ip = args.getString("ip").strip();
        String password = args.getString("pw");
        if (key == null) {
            return Result.fail("");
        }
        String label = labelOf(level, core, system, key);
        if (label == null) {
            return Result.fail("That device is not on this network (anymore)");
        }
        if (ip.isEmpty()) {
            return Result.fail("Type the IP of the other system");
        }
        if (ip.equals(core.ip())) {
            return Result.fail("That is the IP of this system itself");
        }
        String problem = com.senne.imttech.security.os.SystemPassword.problem(password);
        if (problem != null) {
            return Result.fail("Pick a password for this forward: " + problem);
        }
        if (core.checkPassword(password)) {
            // Dit wachtwoord geef je aan iemand anders: dan mag het niet dat van je eigen kern zijn (daar ging het om).
            return Result.fail("Pick another password than the one of this system: you give this one to someone else");
        }
        MinecraftServer server = level.getServer();
        GlobalPos targetPos = CoreNetworkData.get(server).find(ip);
        Networks.CoreInfo target = Networks.info(server, targetPos);
        if (target == null) {
            return Result.fail("No system answers at " + ip);
        }
        if (target.system().equals(system)) {
            return Result.fail("That is this system itself");
        }
        String name = player.getGameProfile().getName();
        String host = target.host().isEmpty() ? ip : target.host();
        NetworkBooks.get(server).setForward(system, key, new NetworkBook.Forward(target.ip(), host, "", name,
                level.getGameTime(), label, target.system(),
                com.senne.imttech.security.os.SystemPassword.create(password, level.random)));
        core.logEvent(EventLog.Type.SYSTEM, name + " set up a forward of " + label + " to " + host + " (" + target.ip() + ")");
        boolean otherDimension = !targetPos.dimension().equals(level.dimension());
        String needs = otherDimension && !(CoreNetworkData.get(server).hasTransmitter(server, GlobalPos.of(level.dimension(),
                core.getBlockPos())) && CoreNetworkData.get(server).hasTransmitter(server, targetPos))
                ? " It is in another dimension: both systems need a powered Interdimensional Transmitter." : "";
        return Result.ok(label + " waits for " + host + ": there, type this password in Forward > Incoming > Accept." + needs);
    }

    /**
     * {@code fwd_accept}, op de kern die het apparaat krijgt (hoofdstuk 163): het wachtwoord van een forward typen. Elke
     * forward die voor deze kern klaarstaat en dat wachtwoord heeft, werkt vanaf nu (gaf iemand al zijn deuren hetzelfde
     * wachtwoord, dan neem je ze in één keer aan). Welke forwards er wachten, zegt de kern niet: alleen het goede wachtwoord
     * laat ze zien.
     *
     * De kern moet zelf een eigenaar en een wachtwoord hebben: de forward blijft zolang de kern dat wachtwoord houdt (zie
     * NetworkBook.Forward). Een fout wachtwoord telt zoals bij de laptop: het komt in het logboek, en na [security]
     * passwordAttempts keer moet je even wachten.
     */
    private static Result accept(ServerPlayer player, SecurityCoreBlockEntity core, UUID system, CompoundTag args) {
        ServerLevel level = player.serverLevel();
        MinecraftServer server = level.getServer();
        String password = args.getString("pw");
        long now = level.getGameTime();
        Long waitUntil = WAIT_UNTIL.get(player.getUUID());
        if (waitUntil != null && now < waitUntil) {
            return Result.fail("Too many wrong passwords: wait " + (int) Math.ceil((waitUntil - now) / 20.0) + " s.");
        }
        if (core.ownerId() == null || !core.hasPassword()) {
            return Result.fail("Set a password on this system first (Settings): a forward stays as long as this system keeps it");
        }
        if (!com.senne.imttech.security.os.SystemPassword.isValid(password)) {
            return Result.fail("Type the password of the forward");
        }
        NetworkBooks books = NetworkBooks.get(server);
        java.util.List<NetworkBooks.Incoming> hits = new java.util.ArrayList<>();
        for (NetworkBooks.Incoming incoming : books.incoming(core.ip())) {
            NetworkBook.Forward forward = incoming.forward();
            if (!incoming.source().equals(system) && forward.waitsFor(core) && forward.key().matches(password)) {
                hits.add(incoming);
            }
        }
        String name = player.getGameProfile().getName();
        if (hits.isEmpty()) {
            int wrong = WRONG.merge(player.getUUID(), 1, Integer::sum);
            core.logEvent(EventLog.Type.LOGIN_FAIL, "Wrong forward password from " + name);
            if (wrong >= Math.max(1, Math.round(com.senne.imttech.config.ImtConfig.Security.PASSWORD_ATTEMPTS))) {
                WRONG.remove(player.getUUID());
                long ticks = Math.max(20, Math.round(com.senne.imttech.config.ImtConfig.Security.PASSWORD_LOCKOUT_MILLIS / 50.0));
                WAIT_UNTIL.put(player.getUUID(), now + ticks);
                return Result.fail("No forward to this system has that password. Too many tries: wait "
                        + (int) Math.ceil(ticks / 20.0) + " s.");
            }
            return Result.fail("No forward to this system has that password");
        }
        WRONG.remove(player.getUUID());
        WAIT_UNTIL.remove(player.getUUID());
        String stamp = core.passwordStamp();
        // Ook als het stuk wereld van deze kern straks niet geladen is, moet de forward weten welk wachtwoord hij nu heeft.
        com.senne.imttech.logic.Datacenters.get(server).updateStamp(GlobalPos.of(core.getLevel().dimension(), core.getBlockPos()),
                stamp);
        String first = "";
        for (NetworkBooks.Incoming hit : hits) {
            NetworkBook.Forward forward = hit.forward();
            books.setForward(hit.source(), hit.key(), forward.acceptedWith(stamp));
            String host = Networks.hostOf(server, hit.source());
            if (first.isEmpty()) {
                first = forward.label() + " from " + host;
            }
            core.logEvent(EventLog.Type.SYSTEM, forward.label() + " of " + host + " is forwarded here by " + forward.by()
                    + " (accepted by " + name + ")");
            GlobalPos from = CoreNetworkData.get(server).findSystem(hit.source());
            ServerLevel there = from == null ? null : server.getLevel(from.dimension());
            if (there != null && there.isLoaded(from.pos()) && there.getBlockEntity(from.pos()) instanceof SecurityCoreBlockEntity origin) {
                origin.logEvent(EventLog.Type.SYSTEM, core.hostname() + " accepted the forward of " + forward.label());
                origin.addMessage(core.hostname() + " accepted the forward of " + forward.label(), false);
            }
            if (!com.senne.imttech.crystal.SoulLink.is(player, core.ownerId())) {
                // Iemand anders dan de eigenaar zette iets in dit netwerk: dat moet de eigenaar weten.
                core.addMessage(name + " accepted the forward of " + forward.label() + " from " + host, true);
                ServerPlayer owner = server.getPlayerList().getPlayer(core.ownerId());
                if (owner != null && owner != player) {
                    ImtServer.send(owner, Component.translatable("imt.imttech.msg.forward_alert", name, forward.label(), core.hostname()),
                            ImtMessagePayload.Level.ALERT);
                }
            }
        }
        return Result.ok(hits.size() == 1 ? "Accepted " + first : "Accepted " + hits.size() + " devices");
    }

    /** {@code fwd_stop}: dit apparaat wordt niet meer geforward. */
    private static Result stop(ServerPlayer player, SecurityCoreBlockEntity core, UUID system, CompoundTag args) {
        DeviceKey key = DeviceKey.load(args);
        NetworkBooks books = NetworkBooks.get(player.server);
        NetworkBook book = books.book(system);
        NetworkBook.Forward forward = key == null || book == null ? null : book.forward(key);
        if (forward == null) {
            return Result.fail("That device is not forwarded");
        }
        books.setForward(system, key, null);
        core.logEvent(EventLog.Type.SYSTEM, player.getGameProfile().getName() + " stopped forwarding " + forward.label()
                + " to " + forward.host());
        return Result.ok(forward.label() + " is not forwarded anymore");
    }

    /**
     * {@code fwd_refuse}, op de kern die het apparaat krijgt: deze forward niet meer. Hij is van de andere kern (die stelde hem
     * in), maar het gaat om jouw netwerk: je mag hem altijd weigeren.
     */
    private static Result refuse(ServerPlayer player, SecurityCoreBlockEntity core, CompoundTag args) {
        DeviceKey key = DeviceKey.load(args);
        NetworkBooks books = NetworkBooks.get(player.server);
        UUID source = key == null ? null : books.forwarderOf(key);
        NetworkBook.Forward forward = key == null ? null : books.forwardOf(key);
        if (source == null || forward == null || !forward.ip().equals(core.ip()) || !forward.meantFor(core)) {
            return Result.fail("That device is not forwarded to this system");
        }
        books.setForward(source, key, null);
        String host = Networks.hostOf(player.server, source);
        String name = player.getGameProfile().getName();
        core.logEvent(EventLog.Type.SYSTEM, name + " refused " + forward.label() + " from " + host);
        GlobalPos from = CoreNetworkData.get(player.server).findSystem(source);
        ServerLevel there = from == null ? null : player.server.getLevel(from.dimension());
        if (there != null && there.isLoaded(from.pos()) && there.getBlockEntity(from.pos()) instanceof SecurityCoreBlockEntity origin) {
            origin.logEvent(EventLog.Type.SYSTEM, core.hostname() + " refused the forward of " + forward.label());
            origin.addMessage(core.hostname() + " refused the forward of " + forward.label(), false);
        }
        return Result.ok("Refused " + forward.label() + " from " + host);
    }

    /**
     * {@code fwd_toggle}, op de kern die het apparaat krijgt (Devices of Forward): een geforward apparaat aan of uit, in zijn
     * eigen wereld, alleen als zijn forward naar deze kern nu werkt.
     */
    private static Result toggle(ServerPlayer player, SecurityCoreBlockEntity core, CompoundTag args) {
        DeviceKey key = DeviceKey.load(args);
        MinecraftServer server = player.server;
        GlobalPos here = GlobalPos.of(core.getLevel().dimension(), core.getBlockPos());
        if (key == null || !here.equals(Networks.forwardTarget(server, key))) {
            return Result.fail("That device is not forwarded to this system (anymore)");
        }
        ServerLevel level = server.getLevel(key.dimension());
        // Tijdens een oefening (hoofdstuk 27) luistert je basis niet naar jou, ook niet via een andere kern (nalezing).
        if (level != null && com.senne.imttech.training.Training.isDrillTraineeAt(level, key.pos(), player.getUUID())) {
            return Result.fail("Your base does not obey you during the drill");
        }
        boolean on = args.getBoolean("on");
        if (level == null || !ImtRedstone.switchAt(level, key.pos(), key.channel(),
                on ? ImtRedstone.Op.ON : ImtRedstone.Op.OFF, 0)) {
            return Result.fail("That device does not answer");
        }
        return Result.ok("Turned " + (on ? "on" : "off"));
    }

    // ================================================================ Wat het scherm laat zien

    /**
     * Voor het scherm van de app Forward: "out" = de apparaten van dit netwerk (eigen apparaten uit het boek en de ingangen)
     * met waar ze naartoe gaan en hoe dat ervoor staat; "in" = wat andere kernen hierheen forwarden en hier aangenomen is;
     * "wait" = hoeveel forwards hier nog op hun wachtwoord wachten (hoofdstuk 163: alleen het aantal, niet welke); "tx" =
     * heeft deze kern een Interdimensional Transmitter met stroom. Alleen wat in het geheugen staat (dit gebeurt elke halve
     * seconde).
     */
    public static CompoundTag snapshot(ServerLevel level, SecurityCoreBlockEntity core) {
        CompoundTag tag = new CompoundTag();
        UUID system = core.systemId();
        if (system == null) {
            return tag;
        }
        MinecraftServer server = level.getServer();
        NetworkBooks books = NetworkBooks.get(server);
        NetworkBook book = books.book(system);
        ListTag out = new ListTag();
        if (book != null) {
            for (Relay relay : book.devices().relays()) {
                DeviceKey key = DeviceKey.of(relay);
                out.add(row(server, system, key, relay.name(), book.forward(key)));
            }
        }
        for (BlockPos pos : SecurityDevices.scan(level, core).inputs()) {
            if (level.getBlockEntity(pos) instanceof InputDeviceBlockEntity input) {
                DeviceKey key = new DeviceKey(level.dimension(), pos, -1);
                out.add(row(server, system, key, input.name(), book == null ? null : book.forward(key)));
            }
        }
        tag.put("out", out);
        ListTag in = new ListTag();
        int waiting = 0;
        for (NetworkBooks.Incoming incoming : books.incoming(core.ip())) {
            if (!incoming.source().equals(system) && incoming.forward().waitsFor(core)) {
                waiting++; // hoofdstuk 163: hij wacht op zijn wachtwoord (Accept...); wat het is, laten we niet zien
            }
            if (incoming.source().equals(system) || !incoming.forward().meantFor(core)) {
                continue; // niet voor deze kern bedoeld (een andere kern had dit IP), zie Forward.meantFor
            }
            CompoundTag item = incoming.key().save();
            NetworkBook from = books.book(incoming.source());
            Relay entry = from == null ? null : from.entry(incoming.key());
            String alias = book == null ? "" : book.foreignName(incoming.key());
            item.putString("name", !alias.isEmpty() ? alias : entry != null ? entry.name() : incoming.forward().label());
            item.putString("from", Networks.hostOf(server, incoming.source()));
            item.putString("kind", kindOf(server, incoming.key()));
            item.putString("src", incoming.source().toString());
            item.putString("st", Networks.forwardState(server, incoming.source(), incoming.key(), incoming.forward()).name());
            item.putBoolean("sw", entry != null && entry.channel() >= -1 && switchable(server, incoming.key()));
            item.putBoolean("on", isOn(server, incoming.key()));
            in.add(item);
        }
        tag.put("in", in);
        tag.putInt("wait", waiting);
        tag.putBoolean("tx", CoreNetworkData.get(server).hasTransmitter(server, GlobalPos.of(level.dimension(), core.getBlockPos())));
        return tag;
    }

    /** Eén regel van "out": het apparaat, en (als het geforward wordt) naar welke kern en of dat werkt. */
    private static CompoundTag row(MinecraftServer server, UUID system, DeviceKey key, String name,
                                   NetworkBook.@Nullable Forward forward) {
        CompoundTag item = key.save();
        item.putString("name", name);
        item.putString("kind", kindOf(server, key));
        if (forward != null) {
            item.putString("ip", forward.ip());
            item.putString("host", forward.host());
            item.putString("st", Networks.forwardState(server, system, key, forward).name());
        }
        return item;
    }

    /** Staat dit geforwarde apparaat aan (als zijn stuk wereld geladen is)? */
    private static boolean isOn(MinecraftServer server, DeviceKey key) {
        ServerLevel level = server.getLevel(key.dimension());
        return level != null && level.isLoaded(key.pos())
                && Boolean.TRUE.equals(ImtRedstone.isOnAt(level, key.pos(), key.channel()));
    }

    /** Is dit geforwarde apparaat iets om aan en uit te zetten (geen speaker, ingang of camera zonder stroom)? */
    private static boolean switchable(MinecraftServer server, DeviceKey key) {
        ServerLevel level = server.getLevel(key.dimension());
        return level != null && level.isLoaded(key.pos())
                && ImtRedstone.isOnAt(level, key.pos(), key.channel()) != null;
    }
}
