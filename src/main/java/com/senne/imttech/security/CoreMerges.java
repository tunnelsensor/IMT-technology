package com.senne.imttech.security;

import com.senne.imttech.security.net.CoreNetworkData;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.SecurityOs;
import com.senne.imttech.security.os.VirtualFs;
import com.senne.imttech.security.zone.ZoneBox;
import com.senne.imttech.security.zone.ZoneData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 149 (jouw wens: "mergable securitycores for bigger bases/range"): twee security cores samenvoegen.
 *
 * <h2>Wat je doet</h2>
 * Je zit aan de desktop van de ene kern (de HOST) en typt in Settings, bij Merge, het IP en het wachtwoord van de andere
 * kern (de PARTNER). Dan wordt alles één, zoals je antwoordde: één IP, één wachtwoord, één zone en de gegevens bij elkaar.
 * De zones moeten tegen elkaar liggen: een zone die er een eind vandaan ligt, kun je niet samenvoegen.
 *
 * <h2>Wat er gebeurt</h2>
 * <ul>
 *   <li><b>IP en wachtwoord</b>: die van de host. Het IP van de partner is weer vrij, en de partner laat niemand meer in
 *       (op afstand of bij de kern): hij verwijst naar de host.</li>
 *   <li><b>Zone</b>: de kubussen van de partner gaan naar de zone van de host, en het bereik van de host wordt de
 *       kleinste kubus om het bereik van beide kernen heen (daarom "bigger range"). Geen aparte zones meer die elkaar in de weg
 *       zitten.</li>
 *   <li><b>Gegevens</b>: de vertrouwde spelers van de partner worden ook door de host vertrouwd, en zijn bestanden staan in de
 *       map {@code /merged-naam} op de host.</li>
 *   <li><b>Apparaten, keycards, diagrammen</b>: blijven bij de partner werken zoals ze deden (ze hangen aan zijn kabels en
 *       zijn vaste nummer, dat verandert niet).</li>
 * </ul>
 *
 * <h2>Mijn invulling (zeg het als je iets anders wil)</h2>
 * <ul>
 *   <li>De kern waar je op zit blijft; de andere gaat erin op.</li>
 *   <li>Beide kernen moeten van dezelfde eigenaar zijn, en je moet het wachtwoord van de partner kennen: samenvoegen is dus
 *       geen manier om iemands basis over te nemen.</li>
 *   <li>Zodra een van de twee wegvalt (afgebroken, ingepakt), zijn ze weer los: de partner krijgt weer een IP (bij zijn
 *       volgende tick), de zone blijft bij de host.</li>
 * </ul>
 *
 * Alles wat samenhangt staat in {@link ZoneData} (host en partners per kern); dit hoofdstuk heeft geen eigen opslag.
 */
public final class CoreMerges {
    private CoreMerges() {}

    /** Het antwoord voor op de desktop: een zin, en of het een fout is. */
    public record Result(String text, boolean error) {
        static Result ok(String text) {
            return new Result(text, false);
        }

        static Result fail(String text) {
            return new Result(text, true);
        }
    }

    /** Is de kern op deze plek in een andere kern opgegaan? Dan staat zijn IP bij die host. */
    public static boolean isPartner(ServerLevel level, BlockPos corePos) {
        ZoneData.Zone zone = ZoneData.get(level).zone(GlobalPos.of(level.dimension(), corePos));
        return zone != null && zone.host() != null;
    }

    /** De host van een samengevoegde kern, of null. */
    public static @Nullable BlockPos hostOf(ServerLevel level, BlockPos corePos) {
        ZoneData.Zone zone = ZoneData.get(level).zone(GlobalPos.of(level.dimension(), corePos));
        return zone == null ? null : zone.host();
    }

    /** De kernen die in deze kern zijn opgegaan (leeg als er geen zijn). */
    public static List<BlockPos> partnersOf(ServerLevel level, BlockPos corePos) {
        ZoneData.Zone zone = ZoneData.get(level).zone(GlobalPos.of(level.dimension(), corePos));
        return zone == null ? List.of() : zone.partners();
    }

    /**
     * Voegt de kern met dit IP samen met {@code host}. De speler zit aan de desktop van de host en is daar de eigenaar
     * (dat heeft de aanroeper al nagekeken). Het wachtwoord van de partner telt zoals bij de laptop (fout: tellen, de eigenaar
     * waarschuwen, even wachten).
     */
    public static Result merge(ServerPlayer player, SecurityCoreBlockEntity host, String ip, String password) {
        ServerLevel level = player.serverLevel();
        if (host.systemId() == null || !(host.getLevel() instanceof ServerLevel)) {
            return Result.fail("This system is still starting");
        }
        BlockPos hostPos = host.getBlockPos();
        if (isPartner(level, hostPos)) {
            return Result.fail("This core is already part of another core. Merge from that core.");
        }
        if (ip.isBlank() || password.isEmpty()) {
            return Result.fail("Type the IP and the password of the other core");
        }
        List<String> said = new ArrayList<>();
        SecurityCoreBlockEntity partner = SecurityOs.connect(player, ip, password, said::add);
        if (partner == null) {
            return Result.fail(said.isEmpty() ? "No core answers at " + ip.strip() : said.getLast());
        }
        if (partner == host) {
            return Result.fail("That is this core. Type the IP of another core");
        }
        if (partner.getLevel() != host.getLevel() || partner.systemId() == null) {
            return Result.fail("That core is in another dimension");
        }
        if (!partnersOf(level, partner.getBlockPos()).isEmpty()) {
            return Result.fail("That core has merged cores of its own. Merge from that core instead.");
        }
        if (host.ownerId() == null || !host.ownerId().equals(partner.ownerId())) {
            return Result.fail("Both cores must have the same owner");
        }
        if (!zonesTouch(level, host, partner)) {
            return Result.fail("The zones of the two cores must touch. Draw them against each other first.");
        }
        return doMerge(level, host, partner, player.getGameProfile().getName());
    }

    /** Hoofdstuk 149: is deze kaart geldig bij een kern die in {@code host} is opgegaan? Dan werkt hij ook bij de host. */
    public static boolean partnerAccepts(SecurityCoreBlockEntity host, com.senne.imttech.logic.KeycardData data) {
        if (!(host.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        for (BlockPos pos : partnersOf(level, host.getBlockPos())) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SecurityCoreBlockEntity partner
                    && partner.logic().isValid(partner, data)) {
                return true;
            }
        }
        return false;
    }

    /** Het eigenlijke samenvoegen, na alle controles (ook voor de tests). */
    static Result doMerge(ServerLevel level, SecurityCoreBlockEntity host, SecurityCoreBlockEntity partner, String who) {
        GlobalPos hostAt = GlobalPos.of(level.dimension(), host.getBlockPos());
        GlobalPos partnerAt = GlobalPos.of(level.dimension(), partner.getBlockPos());
        ZoneData zones = ZoneData.get(level);
        String partnerName = partner.hostname();
        String partnerIp = partner.ip();

        // Eerst het bereik (dan passen de kubussen van de partner in de zone van de host), dan de kubussen zelf.
        List<ZoneBox> boxes = new ArrayList<>(host.zoneBoxes());
        boxes.addAll(partner.zoneBoxes());
        zones.merge(hostAt, partnerAt);
        host.setZoneBoxes(boxes);
        partner.setZoneBoxes(List.of());

        // Het IP van de partner is vrij: één IP en één wachtwoord, dat van de host.
        CoreNetworkData.get(level).dropIp(partnerAt);

        // De gegevens: vertrouwde spelers erbij, en de bestanden in een eigen map.
        partner.trustedEntries().forEach(host::addTrusted);
        int skipped = copyFiles(partner.fs(), host.fs(), "/merged-" + safeName(partnerName));
        host.setChanged();

        host.logEvent(EventLog.Type.SYSTEM, who + " merged " + partnerName + " (" + partnerIp + ") into this system");
        partner.logEvent(EventLog.Type.SYSTEM, who + " merged this core into " + host.hostname() + " (" + host.ip() + ")");
        partner.setChanged();
        return Result.ok("Merged " + partnerName + " into this system. Everything now uses " + host.ip()
                + (skipped > 0 ? " (" + skipped + " files did not fit)" : ""));
    }

    /**
     * Maakt alle samengevoegde kernen van {@code host} weer los. Elke partner krijgt zijn IP terug (het oude als dat nog vrij
     * is, anders een nieuw) en de kubussen van de zone die dichter bij hem liggen dan bij de host. Vertrouwde spelers en
     * bestanden die bij het samenvoegen naar de host gingen, blijven daar.
     */
    public static Result unmerge(SecurityCoreBlockEntity host) {
        if (!(host.getLevel() instanceof ServerLevel level)) {
            return Result.fail("This system is still starting");
        }
        List<BlockPos> partnerPositions = List.copyOf(partnersOf(level, host.getBlockPos()));
        if (partnerPositions.isEmpty()) {
            return Result.fail("No cores are merged into this one");
        }
        ZoneData zones = ZoneData.get(level);
        List<SecurityCoreBlockEntity> partners = new ArrayList<>();
        for (BlockPos pos : partnerPositions) {
            zones.unmerge(GlobalPos.of(level.dimension(), pos));
            level.getChunk(pos);
            if (level.getBlockEntity(pos) instanceof SecurityCoreBlockEntity partner) {
                partners.add(partner);
            }
        }
        // De kubussen verdelen: elke kubus gaat naar de kern die het dichtst bij zijn midden staat.
        List<ZoneBox> mine = new ArrayList<>();
        java.util.Map<SecurityCoreBlockEntity, List<ZoneBox>> theirs = new java.util.HashMap<>();
        for (ZoneBox box : host.zoneBoxes()) {
            SecurityCoreBlockEntity best = host;
            double bestDistance = distance(box, host.getBlockPos());
            for (SecurityCoreBlockEntity partner : partners) {
                double d = distance(box, partner.getBlockPos());
                if (d < bestDistance) {
                    best = partner;
                    bestDistance = d;
                }
            }
            (best == host ? mine : theirs.computeIfAbsent(best, key -> new ArrayList<>())).add(box);
        }
        host.setZoneBoxes(mine);
        for (SecurityCoreBlockEntity partner : partners) {
            partner.ensureSystem(level);
            partner.setZoneBoxes(theirs.getOrDefault(partner, List.of()));
            partner.logEvent(EventLog.Type.SYSTEM, "Split off from " + host.hostname() + " again");
            partner.setChanged();
        }
        host.logEvent(EventLog.Type.SYSTEM, "Unmerged " + partnerPositions.size() + " core(s)");
        host.setChanged();
        return Result.ok("Unmerged " + partnerPositions.size() + " core(s). Each has its own IP and zone again.");
    }

    private static double distance(ZoneBox box, BlockPos core) {
        double cx = (box.min().getX() + box.max().getX()) / 2.0;
        double cy = (box.min().getY() + box.max().getY()) / 2.0;
        double cz = (box.min().getZ() + box.max().getZ()) / 2.0;
        return Math.pow(cx - core.getX(), 2) + Math.pow(cy - core.getY(), 2) + Math.pow(cz - core.getZ(), 2);
    }

    /** Liggen de zones van deze twee kernen tegen elkaar (of over elkaar)? Beide moeten een zone hebben. */
    static boolean zonesTouch(ServerLevel level, SecurityCoreBlockEntity a, SecurityCoreBlockEntity b) {
        for (ZoneBox first : a.zoneBoxes()) {
            ZoneBox grown = ZoneBox.of(first.min().offset(-1, -1, -1), first.max().offset(1, 1, 1));
            for (ZoneBox second : b.zoneBoxes()) {
                if (grown.overlap(second) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** De naam van de map: alleen tekens die in een bestandsnaam mogen. */
    private static String safeName(String name) {
        String clean = name.replaceAll("[^A-Za-z0-9_-]", "-");
        return clean.isEmpty() ? "core" : clean.substring(0, Math.min(clean.length(), 20));
    }

    /** Kopieert de bestanden en mappen van de partner naar {@code folder} op de host. Geeft terug hoeveel er niet pasten. */
    private static int copyFiles(VirtualFs from, VirtualFs to, String folder) {
        int skipped = 0;
        if (to.count() >= VirtualFs.MAX_NODES) {
            return from.allFiles().size();
        }
        to.mkdirs(folder);
        for (Map.Entry<String, VirtualFs.Node> entry : from.walk().entrySet()) {
            VirtualFs.Node node = entry.getValue();
            String target = folder + entry.getKey();
            if (node.isDir()) {
                if (to.mkdir(target) != null) {
                    skipped++;
                }
            } else if (!node.isSystem() && !node.isSound()) {
                if (to.write(target, node.content()) != null) {
                    skipped++;
                }
            }
        }
        return skipped;
    }
}
