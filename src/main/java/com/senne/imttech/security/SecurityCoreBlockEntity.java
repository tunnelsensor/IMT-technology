package com.senne.imttech.security;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.security.net.CoreNetworkData;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.SystemDefaults;
import com.senne.imttech.security.os.SystemPassword;
import com.senne.imttech.security.os.VirtualFs;
import com.senne.imttech.security.zone.ZoneBox;
import com.senne.imttech.security.zone.ZoneData;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * De "binnenkant" van een beveiligingskern: van wie de toren is (niemand, tot iemand hem hackt).
 *
 * Tot hoofdstuk 25 hield de kern zelf vier beveiligingsdrones in de lucht (en verving hij ze gratis). Dat doet hij
 * niet meer (jouw antwoord van 14 oktober: "de core maakt geen gratis drones meer"): je bouwt zelf security drones
 * (GuardDroneEntity), en de schakelaar "Drones" op de desktop zet ze allemaal aan of uit. Oude drones uit een
 * bestaande wereld (SecurityDroneEntity) blijven werken tot ze neergeschoten worden.
 *
 * De kern heeft STROOM nodig (van de krachtcentrale van de toren): elke twee seconden betaalt
 * hij CORE_UPKEEP. Is er geen stroom, dan doen de oude drones niets meer: ze zakken naar de grond
 * en hun lampjes gaan uit (zie SecurityDroneEntity).
 *
 * Sinds 28 september is de kern ook een kleine COMPUTER (het "systeem"): hij heeft een IP-adres,
 * een SSH-poort, een naam (hostname), een wachtwoord, mappen en bestanden (VirtualFs) en een
 * logboek (EventLog). Dat wordt allemaal gemaakt bij de eerste tick ({@link #ensureSystem}), dus
 * ook een kern uit een oude wereld krijgt het vanzelf.
 *
 * Sinds 8 oktober (hoofdstuk 10) kan de kern ook een ZONE hebben: kubussen waarin alleen de eigenaar
 * en zijn vrienden mogen bouwen en breken (zie security/zone). De kubussen staan in het overzicht van
 * de wereld (ZoneData), zodat de zone ook werkt als deze chunk niet geladen is; de kern vertelt daar
 * van wie hij is, wie hij vertrouwt, en of er stroom genoeg is.
 */
public class SecurityCoreBlockEntity extends BlockEntity implements com.senne.imttech.sdcard.SdCardHolder {
    private @Nullable UUID ownerId;
    private String ownerName = "";

    // ---------------------------------------------------------------- Het systeem
    /** Het IP-adres (10.x.y.z), leeg tot de eerste tick. Sinds hoofdstuk 158 kun je het veranderen (Settings). */
    private String ip = "";
    /**
     * Hoofdstuk 158: het vaste, verborgen nummer van deze kern (jouw wens van 21 november: "een keycard gewoon een unique
     * id ... deze unique id is verbonden aan een core ... het ip adres hoeft hij dus niet te weten en kan dus ook
     * veranderen"). Keycards, RC Cars, backups en het netwerkboek (de namen en groepen van je apparaten, zie
     * security/net/NetworkBooks) onthouden dit nummer, niet het IP. Null tot de eerste tick ({@link #ensureSystem}); het
     * gaat mee als je de kern weghakt.
     */
    private @Nullable UUID systemId;
    /**
     * Hoofdstuk 158: het IP dat deze kern had toen hij zijn vaste nummer kreeg, voor een kern van vóór hoofdstuk 158 (""
     * voor een nieuwe kern). Keycards, RC Cars en backups van toen kennen alleen dat IP: zo blijven ze bij deze kern werken,
     * ook als hij later een ander IP krijgt.
     */
    private String legacyIp = "";
    private int sshPort;
    private String hostname = "";
    /** De echte naam van het beveiligingsprogramma (staat in security.conf). Leeg = nog geen systeem. */
    private String daemon = "";
    /** Het getal waar de rest uit komt (procesnummers, het logboek van de statuspagina). */
    private long systemSeed;
    /** Null = geen wachtwoord: dan heeft het systeem nog het oude geheugenlek van DLA's firmware. */
    private @Nullable SystemPassword password;
    /**
     * Hoofdstuk 169: het wachtwoord ook leesbaar (jouw keuze: het echte wachtwoord staat in de geheugendump van wie de kern
     * hackt). Blijft op de server. Leeg bij een oude kern, tot iemand ermee inlogt.
     */
    private String plainPassword = "";
    private VirtualFs fs = new VirtualFs();
    private EventLog log = new EventLog();
    /** De server: keycards en (straks) de redstone-diagrammen (zie LogicStore). */
    private com.senne.imttech.logic.LogicStore logic = new com.senne.imttech.logic.LogicStore();
    /** Het datacenter: de temperatuur van de racks (zie Datacenter). */
    private com.senne.imttech.logic.Datacenter datacenter = new com.senne.imttech.logic.Datacenter();
    /** Had de kern bij de laatste telling stroom? */
    private boolean online = true;
    /**
     * Hoofdstuk 130: de SD-kaart die erin zit (of leeg), en wie hem erin stak. Bewust NIET in saveConfig: een weggehakte
     * kern laat de kaart vallen (SecurityCoreBlock.onRemove) en neemt hem niet mee in zijn ingepakte instellingen
     * (anders had je hem twee keer), en een ingepakte kern die je neerzet, wist geen kaart.
     */
    private net.minecraft.world.item.ItemStack sdCard = net.minecraft.world.item.ItemStack.EMPTY;
    private @Nullable UUID sdCardBy;
    /** Zette deze kern (van een DLA Tower) DLA's drones al op zijn docks (hoofdstuk 25)? Dat doet hij maar één keer. */
    private boolean towerDrones;
    /** Hoofdstuk 60: idem voor DLA's bewakersrobots (TowerRobots); zolang er geen dock geladen is, proberen we het nog even. */
    private boolean towerRobots;
    private int towerRobotTries;
    /**
     * Hoofdstuk 162 (vervolg): keek deze kern al of zijn bunker de stukken kabel mist die er vóór 1 december niet in kwamen? Dat
     * doet hij maar één keer: wie daarna een kabel doorknipt, ziet hem niet terugkomen.
     */
    private boolean bunkerCablesChecked;
    /** Is de zone van deze bunker al gescand (de autoscan bij het genereren)? Bewaard. */
    private boolean bunkerZoned;
    /** De rapporten van de laatste trainingen (hoofdstuk 26), de oudste eerst. */
    private final java.util.List<com.senne.imttech.training.TrainingReport> trainingReports = new java.util.ArrayList<>();
    /** Hoofdstuk 155: de rapporten van spydrone-opdrachten die op deze kern bewaard zijn (geen limiet), de oudste eerst. */
    private final java.util.List<com.senne.imttech.spy.SpyReport> spyReports = new java.util.ArrayList<>();
    /**
     * Welke vensters er op de desktop open stonden toen hij dichtging (19 oktober, jouw notitie: "je slaat op wat er
     * vorige keer opstond, tenzij de pc wordt uitgezet met de powerknop"): per venster de app en waar het stond, het
     * onderste eerst. Leeg = hij start met alleen Status. Eén desktop voor iedereen, zoals een echte pc.
     */
    private net.minecraft.nbt.ListTag desktop = new net.minecraft.nbt.ListTag();

    // ---------------------------------------------------------------- Toegang (de desktop regelt dit)
    /**
     * Vertrouwde spelers (naast de eigenaar en zijn team): de beveiliging schiet niet op hen. Ze
     * mogen niet aan de desktop komen. UUID -> naam, zodat de lijst leesbaar blijft.
     */
    private final java.util.LinkedHashMap<UUID, String> trusted = new java.util.LinkedHashMap<>();
    /** Schiet de beveiliging op monsters? (Standaard ja.) */
    private boolean attackMobs = true;
    /** Schiet de beveiliging op andere spelers? (Standaard nee; ook dan alleen met PvP aan.) */
    private boolean attackPlayers;
    /** Staan de drones aan? Uit = je security drones gaan naar hun dock, en oude drones landen bij de kern. */
    private boolean dronesEnabled = true;
    /** Staan de laserwanden in dit gebied aan? */
    private boolean lasersEnabled = true;
    /** Staan de camera's in dit gebied aan? */
    private boolean camerasEnabled = true;
    /**
     * Hoofdstuk 148: staat het MAC-filter aan, dan hoort alleen een apparaat waarvan het MAC-adres in {@link #allowedMacs} staat
     * nog bij dit netwerk (de rest krijgt geen toegang: het telt als "geen netwerk"). Uit = elk apparaat aan de kabel mag.
     */
    private boolean macFilter;
    private final java.util.Set<String> allowedMacs = new java.util.TreeSet<>();
    /** Hoofdstuk 54 (jouw notitie): de apps die de eigenaar van het bureaublad haalde (Settings > Apps on this desktop). */
    private final java.util.LinkedHashSet<String> hiddenApps = new java.util.LinkedHashSet<>();

    // ---------------------------------------------------------------- Autorisatiecodes (hoofdstuk 49)
    /** Hoeveel cijfers (0 = de config), om de hoeveel minuten (0 = de config), en of de vorige code nog mag. */
    private int authLength;
    private int authMinutes;
    private boolean authOldAllowed = ImtConfig.Security.AUTH_OLD_CODES;
    private String authCode = "";
    private String authPrevious = "";
    private long authSince;

    // ---------------------------------------------------------------- Telefoons en berichten (hoofdstuk 50)
    /** Een I.M.T Phone die aan deze kern hangt: zijn nummer, van wie, zijn PIN en of de eigenaar hem blokkeerde. */
    public record Phone(UUID id, String name, String pin, boolean blocked) {}
    /** Wat I.M.T de eigenaar zei (say, alarmen, verzoeken, logins): de app Messages. */
    public record Message(long time, String text, boolean alarm) {}
    public static final int MAX_MESSAGES = 60;
    private final java.util.LinkedHashMap<UUID, Phone> phones = new java.util.LinkedHashMap<>();
    private final java.util.ArrayDeque<Message> messages = new java.util.ArrayDeque<>();

    /** Heeft de kern stroom (en werken zijn drones dus)? Zonder stroom gaat ook zijn desktop niet open (hoofdstuk 162). */
    public boolean isOnline() {
        return online;
    }

    /**
     * Hoofdstuk 162: meteen nakijken of de kern stroom heeft, zonder iets te betalen of te melden. Voor een kern die net is
     * neergezet: anders telde hij tot de eerste powerTick (tot twee seconden) als "aan", en ging zijn desktop zonder stroom
     * toch even open.
     */
    public void refreshOnline(ServerLevel level) {
        online = com.senne.imttech.bouwwereld.Bouwwereld.isRoomPlot(level, worldPosition)
                || com.senne.imttech.energy.PowerGrid.available(level, worldPosition) >= ImtConfig.Power.SECURITY_CORE_UPKEEP;
    }

    // ---------------------------------------------------------------- Uit een kamerbestand (hoofdstuk 165a, stap 3)

    /**
     * Komt deze kern uit een kamerbestand dat in de bouwwereld gemaakt is ({@code /bw save})? Dan bracht hij zijn programma's,
     * keycardgroepen, bestanden en instellingen mee ({@link #saveBlueprint}), en maakt {@link #ensureSystem} bij de eerste tick
     * alleen wat bij deze ene kern hoort (vast nummer, IP, daemon, poort). Daarna staat dit weer uit.
     */
    private boolean blueprint;
    /** De groepen van zijn apparaten uit het kamerbestand (groep -> de groep waar hij in zit, "" = bovenaan), of null. */
    private @Nullable CompoundTag blueprintGroups;
    /** De kubussen van de zone uit het kamerbestand, als afstand tot deze kern (6 getallen per kubus), of null. */
    private @Nullable net.minecraft.nbt.ListTag blueprintZone;
    /** Waar de kern naar keek toen de zone werd opgeslagen (het gebouw kan later gedraaid staan). */
    private String blueprintFacing = "north";

    /**
     * Wat deze kern meegeeft aan een kamerbestand (de bouwwereld, {@code /bw save}): zijn programma's en keycardgroepen, zijn
     * bestanden, zijn instellingen en de groepen van zijn apparaten. Bewust NIET wat bij deze ene kern of deze ene wereld hoort:
     * eigenaar, IP, vast nummer, daemon, wachtwoord, logboek, berichten, telefoons, vertrouwde spelers, uitgegeven keycards (die
     * horen bij het vaste nummer van deze kern), de waarden van gedeelde variabelen (die beginnen in elk gebouw opnieuw) en
     * het oude telefoonboek met vaste plekken.
     */
    public CompoundTag saveBlueprint(ServerLevel level) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "imttech:security_core");
        tag.put("Files", fs.save());
        CompoundTag store = logic.save();
        for (String key : java.util.List.of("Cards", "NextCard", "Devices", "Shared")) {
            store.remove(key);
        }
        tag.put("Logic", store);
        tag.putBoolean("AttackMobs", attackMobs);
        tag.putBoolean("AttackPlayers", attackPlayers);
        tag.putBoolean("DronesOn", dronesEnabled);
        tag.putBoolean("LasersOn", lasersEnabled);
        tag.putBoolean("CamerasOn", camerasEnabled);
        net.minecraft.nbt.ListTag hidden = new net.minecraft.nbt.ListTag();
        for (String app : hiddenApps) {
            hidden.add(net.minecraft.nbt.StringTag.valueOf(app));
        }
        tag.put("HiddenApps", hidden);
        tag.putInt("AuthLength", authLength);
        tag.putInt("AuthMinutes", authMinutes);
        tag.putBoolean("AuthOld", authOldAllowed);
        tag.put("TrainingSettings", trainingSettings.save());
        tag.putBoolean("Blueprint", true);
        // De kabels die hoofdstuk 162 bij oude bunkers bijlegde, horen niet bij een nieuw gebouw.
        tag.putBoolean("BunkerCables", true);
        CompoundTag groups = new CompoundTag();
        com.senne.imttech.security.net.NetworkBook book = systemId == null ? null
                : com.senne.imttech.security.net.NetworkBooks.get(level.getServer()).book(systemId);
        if (book != null) {
            for (java.util.Map.Entry<String, String> group : book.devices().groupParents().entrySet()) {
                groups.putString(group.getKey(), group.getValue());
            }
        } else if (blueprintGroups != null) {
            groups = blueprintGroups.copy(); // nog niet aangezet: wat hij zelf meebracht
        }
        tag.put("NetGroups", groups);
        // De zone gaat mee als afstand tot de kern, zodat hij op elke plek weer om het gebouw ligt.
        net.minecraft.nbt.ListTag zoneRel = new net.minecraft.nbt.ListTag();
        if (systemId == null && blueprintZone != null) {
            zoneRel = blueprintZone.copy();
        } else {
            for (ZoneBox box : zoneBoxes()) {
                zoneRel.add(new net.minecraft.nbt.IntArrayTag(new int[] {
                        box.min().getX() - worldPosition.getX(), box.min().getY() - worldPosition.getY(),
                        box.min().getZ() - worldPosition.getZ(), box.max().getX() - worldPosition.getX(),
                        box.max().getY() - worldPosition.getY(), box.max().getZ() - worldPosition.getZ()}));
            }
        }
        tag.put("ZoneRel", zoneRel);
        tag.putString("ZoneFacing", systemId == null && blueprintZone != null ? blueprintFacing
                : getBlockState().getValue(SecurityCoreBlock.FACING).getName());
        return tag;
    }

    /** De groepen van de apparaten uit het kamerbestand in het netwerkboek van deze kern zetten (eerst bovenaan, dan elk op zijn plek). */
    private void installBlueprintGroups(ServerLevel level) {
        if (blueprintGroups == null || systemId == null || blueprintGroups.isEmpty()) {
            return;
        }
        com.senne.imttech.security.net.NetworkBooks books = com.senne.imttech.security.net.NetworkBooks.get(level.getServer());
        com.senne.imttech.redstone.ImtRelays tree = books.bookOf(systemId).devices();
        for (String group : blueprintGroups.getAllKeys()) {
            tree = tree.withGroup(group, "");
        }
        for (String group : blueprintGroups.getAllKeys()) {
            String parent = blueprintGroups.getString(group);
            if (!parent.isEmpty()) {
                tree = tree.withParent(group, parent);
            }
        }
        books.setTree(systemId, tree);
    }

    /** De zone uit het kamerbestand om deze kern heen zetten (een kubus die een ander in de weg zit, valt weg). */
    private void installBlueprintZone(ServerLevel level) {
        if (blueprintZone == null || blueprintZone.isEmpty()) {
            return;
        }
        // Een gebouw dat in de wereld gedraaid neerkomt, draait de kern mee: de zone draait met dezelfde kwartslagen.
        net.minecraft.core.Direction from = net.minecraft.core.Direction.byName(blueprintFacing);
        net.minecraft.world.level.block.Rotation turn = net.minecraft.world.level.block.Rotation.NONE;
        for (net.minecraft.world.level.block.Rotation r : net.minecraft.world.level.block.Rotation.values()) {
            if (from != null && r.rotate(from) == getBlockState().getValue(SecurityCoreBlock.FACING)) {
                turn = r;
            }
        }
        List<ZoneBox> boxes = new java.util.ArrayList<>();
        for (Tag element : blueprintZone) {
            int[] n = ((net.minecraft.nbt.IntArrayTag) element).getAsIntArray();
            if (n.length != 6) {
                continue;
            }
            ZoneBox box = new ZoneBox(worldPosition.offset(new BlockPos(n[0], n[1], n[2]).rotate(turn)),
                    worldPosition.offset(new BlockPos(n[3], n[4], n[5]).rotate(turn)));
            ZoneBox fitted = box.clamp(zoneLow(), zoneHigh());
            if (fitted != null && !zoneBoxBlocked(fitted)) {
                boxes.add(fitted);
            }
        }
        if (!boxes.isEmpty()) {
            setZoneBoxes(boxes);
        }
    }

    public SecurityCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SECURITY_CORE.get(), pos, state);
    }

    public @Nullable UUID ownerId() {
        return ownerId;
    }

    public String ownerName() {
        return ownerName;
    }

    /** De toren is van deze speler (na het hacken met de laptop). */
    public void setOwner(ServerPlayer player) {
        setOwner(player.getUUID(), player.getGameProfile().getName());
    }

    /** Van deze speler, ook als hij nu niet online is (de showcase geeft zo een basis aan "Lotte"). */
    public void setOwner(UUID id, String name) {
        ownerId = id;
        ownerName = name;
        setChanged();
        if (level != null) {
            level.setBlock(worldPosition, getBlockState().setValue(SecurityCoreBlock.CLAIMED, true), Block.UPDATE_ALL);
        }
        syncZone();
    }

    /** Weer van niemand (voor de showcase, die de hack elke keer opnieuw wil laten zien). */
    public void clearOwner() {
        ownerId = null;
        ownerName = "";
        setChanged();
        if (level != null) {
            level.setBlock(worldPosition, getBlockState().setValue(SecurityCoreBlock.CLAIMED, false), Block.UPDATE_ALL);
        }
        syncZone();
    }

    // ================================================================ Aanmelden

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            SecurityCores.loaded(level, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) {
            SecurityCores.unloaded(level, worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide) {
            SecurityCores.unloaded(level, worldPosition);
        }
    }

    // ================================================================ Het systeem

    /**
     * Zorgt dat de kern een systeem heeft: een IP (uniek in de wereld, zie CoreNetworkData), een
     * SSH-poort, een naam en de eerste bestanden. Heeft hij dat al, dan gebeurt er niets (behalve
     * dat zijn IP weer in het netwerk staat, voor als dat verloren ging).
     */
    public void ensureSystem(ServerLevel level) {
        GlobalPos here = GlobalPos.of(level.dimension(), worldPosition);
        CoreNetworkData network = CoreNetworkData.get(level);
        // Hoofdstuk 158: meteen bij de geladen kernen. NeoForge roept onLoad pas de tick na het neerzetten aan, en een apparaat
        // dat in dezelfde tick naast een nieuwe kern kwam, zag die kern dan nog niet (en kwam in het netwerk van een andere).
        if (!isRemoved() && level.getBlockEntity(worldPosition) == this) {
            SecurityCores.loaded(level, worldPosition);
        }
        // Hoofdstuk 158: het vaste nummer. Een kern van vóór dit hoofdstuk heeft al een IP: dat onthouden we eerst (zijn oude
        // keycards, RC Cars en backups dragen dat IP), want allocate hieronder kan hem een ander IP geven. Maar alleen als dat
        // IP van deze plek is (of van niemand): een kopie in creative van een oude kern draagt het IP van het origineel, en
        // dan horen de oude kaarten niet bij de kopie (gevonden door de nalezing).
        if (systemId == null) {
            GlobalPos holder = ip.isEmpty() ? null : network.find(ip);
            legacyIp = holder == null || holder.equals(here) ? ip : "";
            systemId = UUID.randomUUID();
            setChanged();
        }
        if (!network.claimSystem(systemId, here)) {
            // Een andere kern heeft dit nummer al: dit is een kopie (creative, middelklik met Ctrl). Die krijgt een eigen
            // nummer, en de oude kaarten van het origineel werken hier niet.
            systemId = UUID.randomUUID();
            legacyIp = "";
            network.claimSystem(systemId, here);
            setChanged();
        }
        if (CoreMerges.isPartner(level, worldPosition)) {
            return; // hoofdstuk 149: opgegaan in een andere kern, dus geen eigen IP
        }
        String allocated = network.allocate(here, ip);
        if (!allocated.equals(ip)) {
            ip = allocated;
            setChanged();
        }
        if (!daemon.isEmpty()) {
            return;
        }
        systemSeed = level.random.nextLong();
        daemon = SystemDefaults.DAEMONS[level.random.nextInt(SystemDefaults.DAEMONS.length)];
        sshPort = 1024 + level.random.nextInt(8976);
        if (blueprint) {
            // Hoofdstuk 165a stap 3: uit een kamerbestand. Zijn bestanden, programma's en groepen blijven zoals in de bouwwereld;
            // alleen de systeembestanden krijgen de daemon van deze kern (die is per gebouw anders, voor de hack).
            fs.restampSystemFiles(SystemDefaults.securityConf(daemon));
            // Jouw wens (5 december): de kern van een gebouw uit kamerbestanden (de bunker van DLA) heeft altijd een eigenaar,
            // een willekeurige naam als "DLA-4821" (zie SystemDefaults.dlaName). Alleen de naam: ownerId blijft leeg, dus het
            // gebouw is van niemand en je neemt het nog steeds over met een Hacking Laptop. De hostnaam hoort bij die naam.
            if (ownerId == null && ownerName.isEmpty()) {
                ownerName = SystemDefaults.dlaName(level.random);
            }
            hostname = ownerName.isEmpty() ? SystemDefaults.DLA_HOST : SystemDefaults.hostFor(ownerName);
            if (fs.get("/etc/hostname") != null) {
                fs.write("/etc/hostname", hostname);
            }
            installBlueprintGroups(level);
            installBlueprintZone(level);
            blueprint = false;
            blueprintGroups = null;
            blueprintZone = null;
            log.add(level.getGameTime(), EventLog.Type.SYSTEM, hostname + " online at " + ip);
            setChanged();
            return;
        }
        fs = new VirtualFs();
        if (ownerId == null) {
            // Van niemand: dit is de kern van een DLA Tower (het systeem van DLA).
            hostname = SystemDefaults.DLA_HOST;
            SystemDefaults.dlaFiles(fs, daemon);
            // Hoofdstuk 54: het diagram "Generator room" en de groep "staff" (zie structures/TowerGuards).
            com.senne.imttech.structures.TowerGuards.installDlaLogic(logic);
        } else {
            hostname = SystemDefaults.hostFor(ownerName);
            SystemDefaults.playerFiles(fs, ownerName, daemon);
        }
        log.add(level.getGameTime(), EventLog.Type.SYSTEM, hostname + " online at " + ip);
        setChanged();
    }

    /** Is het systeem al gemaakt? (Pas na de eerste tick.) */
    public boolean hasSystem() {
        return !daemon.isEmpty() && !ip.isEmpty();
    }

    public String ip() {
        return ip;
    }

    /** Hoofdstuk 158: het vaste, verborgen nummer van deze kern (null tot de eerste tick). */
    public @Nullable UUID systemId() {
        return systemId;
    }

    /** Hoofdstuk 158: het vaste nummer als tekst ("" tot de eerste tick). Dit staat op keycards, RC Cars en backups. */
    public String systemKey() {
        return systemId == null ? "" : systemId.toString();
    }

    /** Hoofdstuk 158: het IP van vóór hoofdstuk 158 (zie {@link #legacyIp}), of "" voor een nieuwe kern. */
    public String legacyIp() {
        return legacyIp;
    }

    /**
     * Hoofdstuk 158: wijst deze verwijzing (van een keycard, een RC Car of een backup) naar deze kern? Sinds hoofdstuk 158 is
     * dat zijn vaste nummer; iets van daarvoor kent alleen zijn IP van toen ({@link #legacyIp}). Zijn IP van NU telt niet:
     * dat kan intussen van een andere kern geweest zijn.
     */
    public boolean isSystem(@Nullable String ref) {
        if (ref == null || ref.isEmpty()) {
            return false;
        }
        return systemId != null && ref.equals(systemId.toString()) || !legacyIp.isEmpty() && ref.equals(legacyIp);
    }

    /**
     * Voor de tests: doe alsof deze kern van vóór hoofdstuk 158 is. Hij vergeet zijn vaste nummer en krijgt meteen een nieuw,
     * net als een oude kern bij zijn eerste tick: zijn IP van nu wordt zijn {@link #legacyIp}.
     */
    public void pretendBeforeSystemIdsForTests(ServerLevel level) {
        CoreNetworkData.get(level).forgetSystem(GlobalPos.of(level.dimension(), worldPosition));
        systemId = null;
        legacyIp = "";
        ensureSystem(level);
    }

    /** Hoofdstuk 158: is deze keycard door deze kern geschreven? (Of hij nog geldig is, zegt LogicStore.isValid.) */
    public boolean wroteCard(com.senne.imttech.logic.KeycardData card) {
        return isSystem(card.system().isEmpty() ? card.ip() : card.system());
    }

    /**
     * Hoofdstuk 158 (jouw melding: "ip kun je nog niet veranderen kun je dat fixen"): de kern krijgt een ander IP. Het is al
     * nagekeken (IpAddresses) en vrij (zie SecurityOs.setIp). Wie het oude IP nog gebruikt (een bril, een telefoon, een forward
     * van een andere kern), vindt deze kern daar niet meer; keycards, RC Cars en backups werken gewoon door (vast nummer).
     */
    public void changeIp(ServerLevel level, String newIp) {
        CoreNetworkData.get(level).reassign(GlobalPos.of(level.dimension(), worldPosition), newIp);
        ip = newIp;
        setChanged();
    }

    public int sshPort() {
        return sshPort;
    }

    public String hostname() {
        return hostname;
    }

    public String daemon() {
        return daemon;
    }

    public long systemSeed() {
        return systemSeed;
    }

    public VirtualFs fs() {
        return fs;
    }

    public EventLog log() {
        return log;
    }

    /** Wat de server onthoudt: de keycards en de redstone-diagrammen. */
    public com.senne.imttech.logic.Datacenter datacenter() {
        return datacenter;
    }

    public com.senne.imttech.logic.LogicStore logic() {
        return logic;
    }

    /** Heeft het systeem een wachtwoord? Zonder heeft het het oude geheugenlek. */
    public boolean hasPassword() {
        return password != null;
    }

    public @Nullable SystemPassword password() {
        return password;
    }

    /** Een nieuw wachtwoord (het moet SystemPassword.isValid zijn), of null om het te wissen. */
    public void setPassword(@Nullable String newPassword, RandomSource random) {
        password = newPassword == null ? null : SystemPassword.create(newPassword, random);
        plainPassword = newPassword == null ? "" : newPassword;
        setChanged();
        passwordChanged();
    }

    /**
     * Hoofdstuk 123: welk wachtwoord de kern nu heeft (zie SystemPassword.stamp), of "" zonder wachtwoord. Een I.M.T-bril
     * onthoudt dit als hij verbindt; zet je een nieuw wachtwoord, dan moet elke bril opnieuw verbinden.
     */
    public String passwordStamp() {
        return password == null ? "" : password.stamp();
    }

    /** Het wachtwoord veranderde: de brillen die met het oude verbonden waren, merken het meteen (zie Datacenters). */
    private void passwordChanged() {
        if (level instanceof ServerLevel server) {
            com.senne.imttech.logic.Datacenters.get(server).updateStamp(GlobalPos.of(server.dimension(), worldPosition),
                    passwordStamp());
        }
    }

    /** Klopt dit wachtwoord? (Zonder wachtwoord klopt niets: dan moet je eerst een instellen.) */
    public boolean checkPassword(String attempt) {
        boolean right = password != null && password.matches(attempt);
        if (right && plainPassword.isEmpty()) {
            plainPassword = attempt; // een oude kern leert zijn wachtwoord bij de eerste goede login
            setChanged();
        }
        return right;
    }

    /** Hoofdstuk 169: het wachtwoord voor de geheugendump, of null (geen, of nog niet leesbaar). */
    public @Nullable String plainPassword() {
        return password == null || plainPassword.isEmpty() ? null : plainPassword;
    }

    public void setHostname(String hostname) {
        this.hostname = hostname;
        setChanged();
    }

    public void setSshPort(int port) {
        this.sshPort = port;
        setChanged();
    }

    // ---------------------------------------------------------------- Toegang
    public boolean attackMobs() {
        return attackMobs;
    }

    public boolean attackPlayers() {
        return attackPlayers;
    }

    public boolean dronesEnabled() {
        return dronesEnabled;
    }

    public boolean lasersEnabled() {
        return lasersEnabled;
    }

    public boolean camerasEnabled() {
        return camerasEnabled;
    }

    public void setAttackMobs(boolean on) {
        attackMobs = on;
        setChanged();
    }

    /** Hoofdstuk 54: de apps (hun namen, zoals KEYCARDS) die niet op het bureaublad van deze kern staan. */
    public java.util.Set<String> hiddenApps() {
        return java.util.Collections.unmodifiableSet(hiddenApps);
    }

    /** Een app van het bureaublad halen ({@code hidden}) of terugzetten. */
    public void setAppHidden(String app, boolean hidden) {
        if (hidden) {
            hiddenApps.add(app);
        } else {
            hiddenApps.remove(app);
        }
        setChanged();
    }

    public void setAttackPlayers(boolean on) {
        attackPlayers = on;
        setChanged();
    }

    public void setDronesEnabled(boolean on) {
        dronesEnabled = on;
        setChanged();
    }

    public void setLasersEnabled(boolean on) {
        lasersEnabled = on;
        setChanged();
    }

    public void setCamerasEnabled(boolean on) {
        camerasEnabled = on;
        setChanged();
    }

    public boolean macFilter() {
        return macFilter;
    }

    public void setMacFilter(boolean on) {
        macFilter = on;
        com.senne.imttech.lan.LanGrid.changed();
        setChanged();
    }

    /** Mag het apparaat met dit MAC-adres op dit netwerk? Zonder filter altijd. */
    public boolean allowsMac(String mac) {
        return !macFilter || allowedMacs.contains(com.senne.imttech.security.net.DeviceAddresses.normalize(mac));
    }

    public java.util.Set<String> allowedMacs() {
        return java.util.Collections.unmodifiableSet(allowedMacs);
    }

    /** Zet dit MAC-adres op de lijst (of haal het eraf). Geeft false als het geen goed MAC-adres is. */
    public boolean allowMac(String mac, boolean allow) {
        if (!com.senne.imttech.security.net.DeviceAddresses.validMac(mac)) {
            return false;
        }
        String clean = com.senne.imttech.security.net.DeviceAddresses.normalize(mac);
        if (allow ? allowedMacs.add(clean) : allowedMacs.remove(clean)) {
            com.senne.imttech.lan.LanGrid.changed();
            setChanged();
        }
        return true;
    }

    /**
     * Spelers die de beveiliging een tijdje opjaagt, ook als "attack players" uit staat: wie een
     * valstrik-bestand opende. UUID -> tot wanneer (speltijd). Niet bewaard: na herladen vergeten.
     */
    private final java.util.Map<UUID, Long> hunted = new java.util.HashMap<>();

    /** Laat de beveiliging deze speler opjagen tot speltijd {@code until}. */
    public void hunt(UUID player, long until) {
        hunted.put(player, until);
    }

    /** Wordt deze speler nu opgejaagd? */
    public boolean isHunted(UUID player) {
        Long until = hunted.get(player);
        if (until == null) {
            return false;
        }
        if (level == null || level.getGameTime() >= until) {
            hunted.remove(player);
            return false;
        }
        return true;
    }

    /** Is deze speler vertrouwd (door de eigenaar toegevoegd)? */
    public boolean isTrusted(UUID player) {
        return trusted.containsKey(player);
    }

    /** Hoofdstuk 149: wie deze kern vertrouwt, met naam (een kopie), voor het samenvoegen van kernen. */
    public java.util.Map<UUID, String> trustedEntries() {
        return new java.util.LinkedHashMap<>(trusted);
    }

    /** De namen van de vertrouwde spelers, in de volgorde waarin ze erbij kwamen. */
    public java.util.List<String> trustedNames() {
        return java.util.List.copyOf(trusted.values());
    }

    public void addTrusted(UUID id, String name) {
        trusted.put(id, name);
        setChanged();
        syncZone();
    }

    /** Haalt een vertrouwde speler weg op zijn naam (hoofdletters maken niet uit). */
    public boolean removeTrusted(String name) {
        boolean removed = trusted.values().removeIf(trustedName -> trustedName.equalsIgnoreCase(name));
        if (removed) {
            setChanged();
            syncZone();
        }
        return removed;
    }

    /**
     * Wist de toegang voor een nieuwe eigenaar (bij een overname): de vertrouwde lijst leeg, het
     * wachtwoord weg (de nieuwe eigenaar zet zelf een nieuw), en de apparaten weer aan. De mappen en
     * notities blijven staan (jouw wens, 28 september).
     */
    public void resetAccessForNewOwner() {
        trusted.clear();
        password = null;
        plainPassword = "";
        attackMobs = true;
        attackPlayers = false;
        dronesEnabled = true;
        lasersEnabled = true;
        camerasEnabled = true;
        macFilter = false; // hoofdstuk 148: een nieuwe eigenaar begint zonder filter
        allowedMacs.clear();
        setChanged();
        syncZone();
        passwordChanged(); // hoofdstuk 123: geen wachtwoord meer, dus geen enkele bril hangt hier nog aan
    }

    /** Een regel in het logboek (met de speltijd van nu). */
    /** De rapporten van de laatste trainingen (hoofdstuk 26), de oudste eerst. */
    public java.util.List<com.senne.imttech.training.TrainingReport> trainingReports() {
        return java.util.Collections.unmodifiableList(trainingReports);
    }

    /**
     * Hoofdstuk 139 en 154: de instellingen waarmee je een training start vanaf de desktop (de app Training), dus ook via
     * je laptop van buiten je basis. Het zijn de instellingen van de laatste training die hier begon (ook een die met een
     * Training Start-blok begon), tot je ze in de app verandert.
     */
    private com.senne.imttech.training.Training.Settings trainingSettings = com.senne.imttech.training.Training.Settings.DEFAULT;

    public com.senne.imttech.training.Training.Settings trainingSettings() {
        return trainingSettings;
    }

    public void setTrainingSettings(com.senne.imttech.training.Training.Settings settings) {
        com.senne.imttech.training.Training.Settings clean = settings.clean();
        if (!clean.equals(trainingSettings)) {
            trainingSettings = clean;
            setChanged();
        }
    }

    /**
     * Een training is voorbij: zijn rapport erbij. Hoofdstuk 155: zoveel als je wilt ({@code maxReports} 0, de standaard);
     * staat er een getal, dan gaat de oudste eruit.
     */
    public void addTrainingReport(com.senne.imttech.training.TrainingReport report) {
        trainingReports.add(report);
        int max = Math.round(ImtConfig.Training.MAX_REPORTS);
        while (max > 0 && trainingReports.size() > max) {
            trainingReports.removeFirst();
        }
        setChanged();
    }

    /** Hoofdstuk 155: de bewaarde spydrone-rapporten, de oudste eerst. */
    public java.util.List<com.senne.imttech.spy.SpyReport> spyReports() {
        return java.util.Collections.unmodifiableList(spyReports);
    }

    /** Hoofdstuk 155: een spydrone-opdracht is voorbij en het rapport komt op deze kern. */
    public void addSpyReport(com.senne.imttech.spy.SpyReport report) {
        spyReports.add(report);
        setChanged();
    }

    /**
     * De vensters die op de desktop open stonden (een kopie; leeg = hij start met alleen Status). Stond er niets open toen
     * de desktop dichtging, dan staat er één regel "NONE" in (hoofdstuk 139, zie SecurityOsScreen.desktopToSave): dan
     * blijft het bureaublad de volgende keer leeg.
     */
    public net.minecraft.nbt.ListTag desktop() {
        return desktop.copy();
    }

    /** Onthoudt welke vensters er open staan (de desktop ging dicht), of vergeet ze (leeg: hij werd uitgezet). */
    public void setDesktop(net.minecraft.nbt.ListTag windows) {
        desktop = windows.copy();
        setChanged();
    }

    public void logEvent(EventLog.Type type, String text) {
        logEvent(type, text, "", java.util.List.of());
    }

    public void logEvent(EventLog.Type type, String text, String device, java.util.List<String> groups) {
        logEvent(type, text, device, groups, com.senne.imttech.logic.LogicRunner.eventOf(type));
    }

    /**
     * Er gebeurde iets. Dat komt niet vanzelf in het logboek (jouw wens van 27 december: "no log can go automatically"):
     * een serverdiagram hoort het via {@code when logged:} of de gebeurtenis zelf ({@code event}, null = geen) en schrijft
     * zelf met {@code log(...)} of {@code flag(...)}. Alleen de gametests houden elke regel bij, want zij kijken ernaar.
     * <p>
     * Geef hier nooit een speler of de naam van een kaart mee: een lezer weet niet wie de kaart vasthoudt (hoofdstuk 115).
     */
    public void logEvent(EventLog.Type type, String text, String device, java.util.List<String> groups,
                         com.senne.imttech.logic.program.@org.jetbrains.annotations.Nullable Op event) {
        EventLog.Entry entry = entry(type, text, device, groups);
        if (keepsEverything()) {
            log.append(entry);
        }
        setChanged();
        if (event != null && level instanceof ServerLevel server && !isRemoved()) {
            com.senne.imttech.logic.LogicRunner.logged(server, this, entry, event);
        }
        // Een alarm laat de Alarm Speakers NIET afgaan (hoofdstuk 128): die gaan alleen af als een script
        // ze op hun naam aanzet.
    }

    /** {@code log(...)} van een diagram of robot: de enige gewone manier waarop een regel in het logboek komt. */
    public void writeLog(String text, String device, java.util.List<String> groups) {
        log.append(entry(EventLog.Type.LOGIC, text, device, groups));
        setChanged();
    }

    private EventLog.Entry entry(EventLog.Type type, String text, String device, java.util.List<String> groups) {
        return new EventLog.Entry(level == null ? 0 : level.getGameTime(), type, text, "",
                System.currentTimeMillis(), device == null ? "" : device, groups);
    }

    private boolean keepsEverything() {
        if (EventLog.automaticOverride != null) {
            return EventLog.automaticOverride;
        }
        return level != null && level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer;
    }

    /** De kern is afgebroken: zijn IP is weer vrij. */
    public void releaseSystem(ServerLevel level) {
        // Eerst onthouden wat er in de wereld bij deze kern hoorde: valt hij hierna nog als item, dan
        // gaat dat mee (zie pack). Bij hakken komt de kern namelijk eerst weg, en valt het item pas daarna.
        worldSnapshot = worldData(level);
        CoreNetworkData.get(level).release(GlobalPos.of(level.dimension(), worldPosition));
        // Het datacenter is weg, en de backups die erop stonden ook.
        com.senne.imttech.logic.Datacenters.get(level).forget(GlobalPos.of(level.dimension(), worldPosition));
        // En de zone: zonder kern beschermt niets hem meer.
        ZoneData.get(level).forget(GlobalPos.of(level.dimension(), worldPosition));
    }

    // ================================================================ Weghakken en weer neerzetten (9 oktober)

    /**
     * Wat er buiten de kern in de wereld bij hem hoorde (de zone en de backups op dit datacenter),
     * vlak voordat de wereld het vergat (zie releaseSystem). Niet bewaard.
     */
    private @Nullable CompoundTag worldSnapshot;

    /**
     * Valt er iets in te pakken? Een kern van niemand (de DLA Tower van DLA, nog niet gehackt) niet:
     * die valt als een nieuwe kern, zoals altijd.
     */
    public boolean canPack() {
        return ownerId != null && hasSystem();
    }

    /**
     * Pakt alles van deze kern in, voor het item dat uitvalt (jouw wens, 9 oktober: "zorg dat al de
     * config bewaard wordt in de security block, zodat als je die hakt niet alles weg is"). De
     * instellingen bewaart de server (PackedCores); het item krijgt het etiket dat we teruggeven.
     * Null als er niets in te pakken is.
     */
    public @Nullable PackedCore pack(ServerLevel level) {
        if (!canPack()) {
            return null;
        }
        CompoundTag own = new CompoundTag();
        saveConfig(own);
        // Hoofdstuk 145: een kern die je meeneemt houdt alleen wat op de kern zelf past (zijn eigen opslag); de rest stond op de
        // SSD's van het datacenter en blijft daar.
        com.senne.imttech.logic.LogicStore carried = com.senne.imttech.logic.LogicStore.load(logic.save());
        // Hoofdstuk 151: de regels van het logboek (dat gaat mee) nemen ook van die 20 MB in.
        int room = Math.max(0, com.senne.imttech.logic.LogicStats.blockCapacity(0)
                - com.senne.imttech.logic.LogicStats.logBlocks(log().entries().size()));
        var kept = new java.util.ArrayList<com.senne.imttech.logic.program.LogicProgram>();
        int used = 0;
        for (var program : carried.programs()) {
            if (used + program.graph().size() <= room) {
                used += program.graph().size();
                kept.add(program);
            }
        }
        for (var program : java.util.List.copyOf(carried.programs())) {
            if (!kept.contains(program)) {
                carried.remove(program.name());
            }
        }
        own.put("Logic", carried.save());
        CompoundTag config = new CompoundTag();
        config.put("Core", own);
        config.put("World", worldSnapshot != null ? worldSnapshot : worldData(level));
        return new PackedCore(PackedCores.get(level).store(config), ownerName, hostname, ip);
    }

    /** De zone en de backups op dit datacenter: die staan niet in de kern zelf, maar in de wereld (ZoneData, Datacenters). */
    private CompoundTag worldData(ServerLevel level) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Dim", level.dimension().location().toString());
        net.minecraft.nbt.ListTag boxes = new net.minecraft.nbt.ListTag();
        for (ZoneBox box : zoneBoxes()) {
            boxes.add(box.save());
        }
        tag.put("Zone", boxes);
        tag.put("Backups", com.senne.imttech.logic.Datacenters.get(level)
                .saveStoredAt(GlobalPos.of(level.dimension(), worldPosition)));
        return tag;
    }

    /**
     * Een ingepakte kern staat weer: alles komt terug zoals het was (zie {@link #pack}).
     *
     * <ul>
     *   <li>De eigenaar blijft de eigenaar, ook als iemand anders hem neerzet: met de kern gaan ook
     *       zijn wachtwoord en bestanden mee, dus een gestolen kern moet je nog steeds hacken.</li>
     *   <li>Het IP krijgt hij terug als het nog vrij is (keycards horen bij het IP).</li>
     *   <li>De zone krijgt hij terug voor zover die binnen ZONE_RANGE van de nieuwe plek past (staat
     *       hij weer op dezelfde plek, dan is het dezelfde zone). Een kubus die nu een ander in de weg
     *       zit (de zone van een andere kern, een andere kern zelf, een toren), valt weg.</li>
     *   <li>De backups die op dit datacenter stonden, staan er weer op.</li>
     * </ul>
     */
    public void unpack(ServerLevel level, CompoundTag config, String placedBy) {
        loadConfig(config.getCompound("Core"));
        level.setBlock(worldPosition, getBlockState().setValue(SecurityCoreBlock.CLAIMED, ownerId != null), Block.UPDATE_ALL);
        ensureSystem(level);
        syncZone();
        CompoundTag world = config.getCompound("World");
        if (world.getString("Dim").equals(level.dimension().location().toString())) {
            List<ZoneBox> boxes = new java.util.ArrayList<>();
            for (Tag element : world.getList("Zone", Tag.TAG_INT_ARRAY)) {
                ZoneBox box = ZoneBox.load(((net.minecraft.nbt.IntArrayTag) element).getAsIntArray());
                ZoneBox fitted = box == null ? null : box.clamp(zoneLow(), zoneHigh());
                if (fitted != null && !zoneBoxBlocked(fitted)) {
                    boxes.add(fitted);
                }
            }
            if (!boxes.isEmpty()) {
                setZoneBoxes(boxes);
            }
        }
        com.senne.imttech.logic.Datacenters.get(level).adopt(GlobalPos.of(level.dimension(), worldPosition),
                world.getList("Backups", Tag.TAG_COMPOUND));
        logEvent(EventLog.Type.OWNER, "Core re-installed by " + placedBy + " at "
                + worldPosition.getX() + " " + worldPosition.getY() + " " + worldPosition.getZ() + ", all settings kept");
    }

    // ================================================================ De zone (hoofdstuk 10)

    /** De zone van deze kern (uit het overzicht van de wereld, zie ZoneData), of null zonder zone. */
    public @Nullable ZoneData.Zone zone() {
        return level instanceof ServerLevel server
                ? ZoneData.get(server).zone(GlobalPos.of(server.dimension(), worldPosition)) : null;
    }

    /** De kubussen van de zone (leeg zonder zone). */
    public List<ZoneBox> zoneBoxes() {
        ZoneData.Zone zone = zone();
        return zone == null ? List.of() : zone.boxes();
    }

    /**
     * De kleinste hoek waar de zone van deze kern mag komen: ZONE_RANGE blokken (hoofdstuk 117: 500, was 200) naar het
     * westen, naar beneden en naar het noorden (maar niet onder de wereld). Ook de Autoscan zoekt niet verder.
     */
    public BlockPos zoneLow() {
        int bottom = level == null ? Integer.MIN_VALUE : level.getMinBuildHeight();
        ZoneBox reach = reach();
        return new BlockPos(reach.min().getX(), Math.max(bottom, reach.min().getY()), reach.min().getZ());
    }

    /** De grootste hoek waar de zone mag komen (maar niet boven de wereld). */
    public BlockPos zoneHigh() {
        int top = level == null ? Integer.MAX_VALUE : level.getMaxBuildHeight() - 1;
        ZoneBox reach = reach();
        return new BlockPos(reach.max().getX(), Math.min(top, reach.max().getY()), reach.max().getZ());
    }

    /** Hoofdstuk 149: waar de zone hooguit mag komen: ZONE_RANGE rond de kern, en bij samengevoegde kernen rond hen allemaal. */
    private ZoneBox reach() {
        ZoneData.Zone zone = zone();
        return zone == null ? SecurityCores.zoneRangeOf(worldPosition) : zone.reach();
    }

    /**
     * Zit deze kubus een ander in de weg (de zone van een andere kern, een andere kern zelf, of het stuk rond een DLA's
     * Industries Tower: zie SecurityCores.zoneBlocked)? Dan mag hij niet in de zone.
     */
    public boolean zoneBoxBlocked(ZoneBox box) {
        return level instanceof ServerLevel server && SecurityCores.zoneBlocked(server, worldPosition, box);
    }

    /**
     * Nieuwe kubussen voor de zone. Wat verder dan ZONE_RANGE van de kern steekt, valt eraf, en meer
     * dan ZONE_MAX_BOXES kubussen kan niet. Geeft terug wat er echt in staat. (Of een kubus een ander
     * in de weg zit, kijkt wie hem toevoegt of groter maakt: zie {@link #zoneBoxBlocked}.)
     */
    public List<ZoneBox> setZoneBoxes(List<ZoneBox> wanted) {
        if (!(level instanceof ServerLevel server)) {
            return List.of();
        }
        List<ZoneBox> fitted = new java.util.ArrayList<>();
        for (ZoneBox box : wanted) {
            if (fitted.size() >= ImtConfig.Security.ZONE_MAX_BOXES) {
                break;
            }
            ZoneBox clamped = box.clamp(zoneLow(), zoneHigh());
            if (clamped != null) {
                fitted.add(clamped);
            }
        }
        syncZone();
        ZoneData.get(server).setBoxes(GlobalPos.of(server.dimension(), worldPosition), fitted);
        return fitted;
    }

    /** Zoveel stroom kost de zone om de twee seconden, bovenop de kern zelf (0 zonder kubussen). */
    public int zoneUpkeep() {
        ZoneData.Zone zone = zone();
        if (zone == null || !zone.hasBoxes()) {
            return 0;
        }
        return (int) Math.ceil(zone.volume() / Math.max(0.001, ImtConfig.Power.ZONE_BLOCKS_PER_POWER));
    }

    /** Vertelt het overzicht van de wereld (ZoneData) van wie de kern is en wie er mag bouwen. */
    public void syncZone() {
        if (level instanceof ServerLevel server) {
            ZoneData.get(server).report(GlobalPos.of(server.dimension(), worldPosition), ownerId, ownerName, trusted.keySet());
        }
    }

    /**
     * Heeft de zone stroom? Verandert dat, dan staat het in het logboek en zegt I.M.T het tegen
     * de eigenaar (één keer: bij uitvallen, en weer als het terug is).
     */
    private void updateZonePower(ServerLevel level, boolean powered, int cost) {
        syncZone();
        ZoneData data = ZoneData.get(level);
        GlobalPos here = GlobalPos.of(level.dimension(), worldPosition);
        ZoneData.Zone zone = data.zone(here);
        if (zone == null || zone.powered() == powered) {
            return;
        }
        data.setPowered(here, powered);
        if (!zone.hasBoxes() || ownerId == null) {
            return; // nog niets getekend: niemand hoeft het te weten
        }
        logEvent(EventLog.Type.ZONE, powered ? "Zone online: protected again"
                : "Zone offline: not enough power (needs "
                        + com.senne.imttech.config.Numbers.text(ImtConfig.Power.SECURITY_CORE_UPKEEP + cost) + " every 2 s)");
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            com.senne.imttech.imt.ImtServer.send(owner, net.minecraft.network.chat.Component.translatable(
                            powered ? "zone.imttech.msg.online" : "zone.imttech.msg.offline", hostname),
                    powered ? com.senne.imttech.network.ImtMessagePayload.Level.INFO
                            : com.senne.imttech.network.ImtMessagePayload.Level.WARNING);
        }
    }

    /**
     * Om de twee seconden: heeft de kern stroom, en de zone? De kern kost CORE_UPKEEP, de zone
     * daarbovenop {@link #zoneUpkeep()}. Is er genoeg voor de kern maar niet voor de zone, dan werkt
     * alleen de zone niet. (De tests roepen dit ook zelf aan.)
     */
    public void powerTick(ServerLevel level) {
        int available = com.senne.imttech.energy.PowerGrid.available(level, worldPosition);
        boolean was = online;
        online = available >= ImtConfig.Power.SECURITY_CORE_UPKEEP;
        // Hoofdstuk 165a stap 3: een kern op een kavel van de bouwwereld staat altijd aan (de generatorkamer is een ander
        // kavel), zodat je hem kunt programmeren. Hij betaalt niets en zet geen zone aan.
        if (com.senne.imttech.bouwwereld.Bouwwereld.isRoomPlot(level, worldPosition)) {
            online = true;
            if (!was) {
                setChanged();
            }
            return;
        }
        if (was != online) {
            setChanged(); // hoofdstuk 162: de kern bewaart of hij stroom had (zie saveAdditional)
        }
        int zoneCost = zoneUpkeep();
        boolean zonePowered = online && available >= ImtConfig.Power.SECURITY_CORE_UPKEEP + zoneCost;
        updateZonePower(level, zonePowered, zoneCost);
        // Wat er niet betaald kon worden, telt als tekort op het net (voor het scherm van een generator).
        if (!online) {
            com.senne.imttech.energy.PowerGrid.missed(level, worldPosition, ImtConfig.Power.SECURITY_CORE_UPKEEP + zoneCost);
        } else if (!zonePowered) {
            com.senne.imttech.energy.PowerGrid.missed(level, worldPosition, zoneCost);
        }
        if (online) {
            com.senne.imttech.energy.PowerGrid.pay(level, worldPosition,
                    ImtConfig.Power.SECURITY_CORE_UPKEEP + (zonePowered ? zoneCost : 0));
        }
        // Hoofdstuk 38: de stroom van de lezers en panelen op zijn netwerk (ieder van zijn eigen stroomnet).
        com.senne.imttech.lan.DevicePower.payUpkeep(level, SecurityDevices.scan(level, this).inputs());
        // Hoofdstuk 124: camera's, torentjes, switches en routers op zijn net in een stuk wereld dat niet draait (vaak aan het
        // eind van een lange kabel) werken hun stand niet zelf bij: dat doet de kern dan.
        com.senne.imttech.lan.DevicePower.refreshIdle(level, worldPosition);
        // Hoofdstuk 158: heeft hij een Interdimensional Transmitter met stroom op zijn netwerk? Dat staat dan in het netwerk van
        // de wereld, waar een kern in een andere dimensie (of een bril) het kan nakijken.
        CoreNetworkData.get(level).setTransmitter(GlobalPos.of(level.dimension(), worldPosition),
                com.senne.imttech.lan.Transmitters.hasOnline(level, this), level.getServer().overworld().getGameTime());
    }

    // ================================================================ Elke tick

    /** Staat deze kern (sinds hij geladen is) al in het netwerk? Niet bewaard: na laden opnieuw. */
    private boolean registered;

    /**
     * Een bunker die net gegenereerd is: de autoscan zet er zelf een zone omheen (de hele bunker, door deuren en laserpoorten, met
     * altijd 10 blokken eromheen). Wacht tot alle stukken van de bunker geladen zijn (om de 5 seconden opnieuw); lukt het om een
     * andere reden niet, dan één keer in het log en niet nog eens.
     */
    private void autoZoneBunker(ServerLevel level, BlockPos pos) {
        // Ook een bunker die met /bw test op de testplek van de bouwwereld staat (die is geen echte structuur).
        boolean testSite = com.senne.imttech.bouwwereld.Bouwwereld.ENABLED && com.senne.imttech.bouwwereld.Bouwwereld.isBuildWorld(level)
                && !com.senne.imttech.bouwwereld.Bouwwereld.isRoomPlot(level, pos);
        if (!(SecurityCores.inBunker(level, pos) || testSite) || ownerId != null) {
            bunkerZoned = true; // geen gegenereerde bunker (of al van iemand): nooit
            setChanged();
            return;
        }
        BlockPos from = null;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 2, 1))) {
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(near);
            if (!near.equals(pos) && (com.senne.imttech.security.zone.ZoneScan.isPassable(level, near, state))) {
                from = near.immutable();
                break;
            }
        }
        if (from == null) {
            bunkerZoned = true;
            setChanged();
            return;
        }
        com.senne.imttech.security.zone.ZoneScan.Result found = com.senne.imttech.security.zone.ZoneScan.scanBunker(level, from,
                SecurityCores.zoneRangeOf(pos), com.senne.imttech.config.ImtConfig.Security.ZONE_MAX_BOXES);
        if (!found.ok()) {
            String why = found.problem() == null ? "" : found.problem();
            if (why.contains("not loaded")) {
                return; // nog niet alles geladen: over 5 seconden opnieuw
            }
            com.senne.imttech.ImtTech.LOGGER.warn("[bunker] autoscan at {} failed: {}", pos.toShortString(), why);
            bunkerZoned = true;
            setChanged();
            return;
        }
        com.senne.imttech.security.zone.ZoneScan.Applied applied = com.senne.imttech.security.zone.ZoneScan.apply(this, found,
                com.senne.imttech.config.ImtConfig.Security.ZONE_MAX_BOXES, 10, false);
        com.senne.imttech.ImtTech.LOGGER.info("[bunker] autoscan at {}: {}", pos.toShortString(), applied.text());
        syncZone(); // de zone van een kern van niemand (met een DLA-naam) beschermt meteen
        bunkerZoned = true;
        setChanged();
    }

    public void serverTick(ServerLevel level, BlockPos pos) {
        if (!registered) {
            ensureSystem(level);
            // Hoofdstuk 165b: ook meteen de apparaten op de kabels in het netwerkboek (anders pas na tot vijf seconden). Een kern
            // die net met een gebouw in de wereld kwam, kende zijn poorten anders nog niet: een kaart vlak daarna gaf "there is
            // no device called ...".
            com.senne.imttech.security.net.Networks.reconcile(level, this);
            // Hoofdstuk 158 (nalezing): het telefoonboek van de diagrammen wordt niet meer bewaard (de namen staan in het
            // netwerkboek); meteen opbouwen, anders vond een kaart of drukplaat vlak na het laden tot vijf seconden niets.
            com.senne.imttech.logic.LogicDevices.refresh(level, this);
            syncZone();
            showSdCard(); // hoofdstuk 130: na laden klopt het kaartje vooraan weer met wat erin zit
            // Hoofdstuk 117: een toren of bunker van DLA's die nu pas opduikt in de zone van een ander, maakt zich vrij.
            SecurityCores.freeBuilding(level, pos);
            // Hoofdstuk 162: een bunker van vóór 1 december miste twee stukken kabel (daar had niets stroom); één keer bijleggen.
            if (!bunkerCablesChecked) {
                bunkerCablesChecked = true;
                setChanged();
                int added = com.senne.imttech.dla.DlaClassicBunkerPiece.addMissingCables(level, pos);
                if (added > 0) {
                    com.senne.imttech.ImtTech.LOGGER.info("[bunker] {} missing cable pieces added to the reactor of the bunker at {}",
                            added, pos.toShortString());
                }
            }
            registered = true;
        }
        if (!bunkerZoned && (level.getGameTime() + pos.hashCode()) % 100 == 0) {
            autoZoneBunker(level, pos);
        }
        // Hoofdstuk 158: om de vijf seconden het netwerkboek bijhouden (nieuwe apparaten op de kabels, wat weg is of verhuisde),
        // vlak voor de diagrammen hun telefoonboek eruit opbouwen (zie LogicRunner.tick).
        if ((level.getGameTime() + pos.hashCode()) % com.senne.imttech.logic.LogicRunner.REFRESH_DEVICES == 0) {
            com.senne.imttech.security.net.Networks.reconcile(level, this);
        }
        // De server: diagrammen die bezig zijn, timers, de rij (zie LogicRunner).
        com.senne.imttech.logic.LogicRunner.tick(level, this);
        // Het datacenter: hoe warm de racks zijn (om de twee seconden).
        datacenter.tick(level, this);
        // De autorisatiecode (hoofdstuk 49) draait elke paar minuten; de toegangsverzoeken lopen af.
        authTick(level, level.getGameTime());
        com.senne.imttech.logic.AuthRequests.tick(level, this);
        long now = level.getGameTime();
        if ((now + pos.hashCode()) % 40 != 0) {
            return;
        }
        // Hoofdstuk 165a: een kern op een kavel van de bouwwereld zet geen robots of drones neer (je bewerkt daar de kamer);
        // op de testplek van /bw test wel. Buiten de bouwwereld is dit altijd false.
        if (com.senne.imttech.bouwwereld.Bouwwereld.isRoomPlot(level, pos)) {
            powerTick(level);
            return;
        }
        // Een DLA Tower van niemand (DLA's systeem): één keer DLA's drones op de docks in de hangar (zie TowerDrones).
        if (ownerId == null && !towerDrones && SystemDefaults.DLA_HOST.equals(hostname)) {
            towerDrones = true;
            setChanged();
            com.senne.imttech.robot.TowerDrones.fill(level, this);
        }
        // En één keer DLA's bewakersrobots op de Robot Docks van de lobby en de beveiligingsverdieping (hoofdstuk 60).
        if (ownerId == null && !towerRobots && SystemDefaults.DLA_HOST.equals(hostname)) {
            int placed = com.senne.imttech.robot.TowerRobots.fill(level, this);
            if (placed > 0 || ++towerRobotTries >= 10) {
                towerRobots = true;
                setChanged();
            }
        }
        // Stroom voor de kern en zijn zone (zie powerTick).
        powerTick(level);
    }

    // ================================================================ Autorisatiecodes (hoofdstuk 49)

    /** Een getypte code vergeleken met de codes van de kern: geldig, en was het de vorige code? */
    public record AuthCheck(boolean valid, boolean old) {}

    /** Hoeveel cijfers de code heeft (Settings op de desktop; anders [security] authCodeLength). */
    public int authLength() {
        return authLength > 0 ? authLength : Math.max(4, Math.min(8, Math.round(ImtConfig.Security.AUTH_CODE_LENGTH)));
    }

    /** Om de hoeveel minuten er een nieuwe code komt (Settings; anders [security] authCodeMinutes). */
    public int authMinutes() {
        return authMinutes > 0 ? authMinutes : Math.max(1, Math.min(60, Math.round(ImtConfig.Security.AUTH_CODE_MINUTES)));
    }

    /** Mag de vorige code ook nog (hij komt dan wel in het logboek)? */
    public boolean authOldAllowed() {
        return authOldAllowed;
    }

    /** De code van dit moment (leeg tot de eerste tick). */
    public String authCode() {
        return authCode;
    }

    /** De code van daarvoor (leeg als er nog maar één was). */
    public String authPrevious() {
        return authPrevious;
    }

    /** Wanneer (speltijd) de code van nu begon. */
    public long authSince() {
        return authSince;
    }

    /** Zoveel seconden tot de volgende code. */
    public int authSecondsLeft(long now) {
        return (int) Math.max(0, ((long) authMinutes() * 1200 - (now - authSince) + 19) / 20);
    }

    /**
     * Instellen (Settings op de desktop): 4 tot 8 cijfers, elke 1 tot 60 minuten, en of de vorige code nog mag. Een andere
     * lengte geeft meteen een nieuwe code.
     */
    public void setAuthSettings(int length, int minutes, boolean oldAllowed) {
        int newLength = Math.max(4, Math.min(8, length));
        boolean changed = newLength != authLength();
        authLength = newLength;
        authMinutes = Math.max(1, Math.min(60, minutes));
        authOldAllowed = oldAllowed;
        if (changed || authCode.isEmpty()) {
            rotateAuthCode(level == null ? 0 : level.getGameTime());
        }
        setChanged();
    }

    /** Elke tick: de eerste code maken, en na authMinutes een nieuwe. */
    public void authTick(ServerLevel level, long now) {
        if (authCode.isEmpty() || now - authSince >= (long) authMinutes() * 1200) {
            rotateAuthCode(now);
        }
    }

    /** Een nieuwe code; de code van nu wordt de vorige. */
    public void rotateAuthCode(long now) {
        RandomSource random = level == null ? RandomSource.create() : level.random;
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < authLength(); i++) {
            code.append(random.nextInt(10));
        }
        authPrevious = authCode;
        authCode = code.toString();
        authSince = now;
        setChanged();
    }

    /** Is deze getypte code de code van nu (geldig), of de vorige (alleen geldig als dat aan staat)? */
    public AuthCheck checkAuthCode(String typed) {
        if (!authCode.isEmpty() && typed.equals(authCode)) {
            return new AuthCheck(true, false);
        }
        if (!authPrevious.isEmpty() && typed.equals(authPrevious)) {
            return new AuthCheck(authOldAllowed, true);
        }
        return new AuthCheck(false, false);
    }

    // ================================================================ Telefoons en berichten (hoofdstuk 50)

    /** De telefoons die aan deze kern hangen, in de volgorde waarin ze verbonden werden. */
    public List<Phone> phones() {
        return List.copyOf(phones.values());
    }

    public @Nullable Phone phone(UUID id) {
        return phones.get(id);
    }

    /** Een nieuwe telefoon van deze speler (nog zonder PIN). */
    public void linkPhone(UUID id, String name) {
        phones.put(id, new Phone(id, name, "", false));
        setChanged();
    }

    public void setPhonePin(UUID id, String pin) {
        Phone phone = phones.get(id);
        if (phone != null) {
            phones.put(id, new Phone(id, phone.name(), pin, phone.blocked()));
            setChanged();
        }
    }

    /** De eigenaar blokkeert (of deblokkeert) een telefoon in de app Access. */
    public void blockPhone(UUID id, boolean blocked) {
        Phone phone = phones.get(id);
        if (phone != null) {
            phones.put(id, new Phone(id, phone.name(), phone.pin(), blocked));
            setChanged();
        }
    }

    public boolean phoneBlocked(UUID id) {
        Phone phone = phones.get(id);
        return phone == null || phone.blocked();
    }

    /** Een telefoon vergeten (hij kan dan niet meer verbinden tot hij opnieuw verbonden wordt). */
    public void forgetPhone(UUID id) {
        phones.remove(id);
        setChanged();
    }

    /** Een bericht van I.M.T aan de eigenaar (de app Messages); een alarm is rood. Hooguit MAX_MESSAGES. */
    public void addMessage(String text, boolean alarm) {
        messages.addLast(new Message(level == null ? 0 : level.getGameTime(), text, alarm));
        while (messages.size() > MAX_MESSAGES) {
            messages.removeFirst();
        }
        setChanged();
    }

    /** De berichten, de oudste eerst. */
    public List<Message> messages() {
        return List.copyOf(messages);
    }

    /**
     * Het gebied van deze kern als één doos, om naar wezens of apparaten te zoeken (zie SecurityCores.inArea voor de echte
     * regel). Hoofdstuk 117: met een zone de doos om zijn kubussen (tot ZONE_RANGE ver) en de kern heen; zonder zone
     * REACH_WITHOUT_ZONE blokken in elke richting. Staat hij in een toren of bunker van DLA's, dan ook dat gebouw.
     */
    public AABB area() {
        ZoneData.Zone zone = zone();
        ZoneBox bounds = zone == null ? null : zone.bounds();
        AABB area;
        if (bounds == null) {
            area = new AABB(worldPosition).inflate(Math.round(ImtConfig.Security.REACH_WITHOUT_ZONE));
        } else {
            area = new AABB(worldPosition);
            ZoneBox fitted = bounds.overlap(reach());
            if (fitted != null) {
                area = area.minmax(aabbOf(fitted));
            }
        }
        java.util.List<ZoneBox> building = level instanceof ServerLevel server ? SecurityCores.buildingOf(server, worldPosition) : null;
        if (building != null) {
            for (ZoneBox piece : building) {
                area = area.minmax(aabbOf(piece));
            }
        }
        return area;
    }

    /** De doos om deze kubus, zoals Minecraft hem wil (tot en met het laatste blok). */
    private static AABB aabbOf(ZoneBox box) {
        return new AABB(box.min().getX(), box.min().getY(), box.min().getZ(), box.max().getX() + 1, box.max().getY() + 1,
                box.max().getZ() + 1);
    }

    // ================================================================ Opslaan

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveConfig(tag);
        tag.putBoolean("TowerDrones", towerDrones);
        tag.putBoolean("TowerRobots", towerRobots);
        tag.putBoolean("BunkerZoned", bunkerZoned);
        tag.putBoolean("BunkerCables", bunkerCablesChecked); // hoofdstuk 162 (bewust niet in saveConfig: hoort bij deze plek)
        tag.putLongArray("NetworkChunks", networkChunks);
        // Hoofdstuk 162: een kern zonder stroom blijft uit als de wereld opnieuw geladen wordt. Zonder dit begon hij na het
        // laden als "aan" en ging zijn desktop tot de eerste powerTick toch open. Bewust niet in saveConfig: een weggehakte
        // kern neemt dit niet mee naar zijn nieuwe plek.
        if (!online) {
            tag.putBoolean("NoPower", true);
        }
        if (!sdCard.isEmpty()) {
            tag.put("SdCard", sdCard.save(registries));
            if (sdCardBy != null) {
                tag.putUUID("SdCardBy", sdCardBy);
            }
        }
        // Hoofdstuk 165a stap 3: een kern uit een kamerbestand die nog niet getikt heeft, houdt dat bij (bewust niet in saveConfig).
        if (blueprint) {
            tag.putBoolean("Blueprint", true);
            if (blueprintGroups != null) {
                tag.put("NetGroups", blueprintGroups.copy());
            }
            if (blueprintZone != null) {
                tag.put("ZoneRel", blueprintZone.copy());
                tag.putString("ZoneFacing", blueprintFacing);
            }
        }
    }

    // ================================================================ Waar zijn netwerk ligt (hoofdstuk 94)

    /**
     * In welke stukken wereld (chunks, {@code ChunkPos.asLong}) het netwerk van deze kern ligt, en waar het verder gaat
     * (stukken die nog niet geladen waren). Zolang iemand het netwerk gebruikt, houdt de server ze geladen (zie
     * lan/NetworkKeeper): zo hangt een camera aan een lange kabel er ook aan als niemand bij hem in de buurt is. Niet in
     * {@link #saveConfig}: weghakken en ergens anders neerzetten geeft een ander netwerk.
     */
    private long[] networkChunks = new long[0];

    public long[] networkChunks() {
        return networkChunks;
    }

    /**
     * Na een zoektocht langs de kabels (lan/LanGrid): onthouden waar het netwerk ligt (alleen bewaren als het veranderde).
     *
     * Hoofdstuk 124: {@code partial} = de zoektocht zag niet alles (hij kwam langs een stuk wereld dat niet geladen was, of
     * het net was te groot). Dan vergeten we de stukken die we al kenden niet: we houden ze erbij (tot
     * LanGrid.MAX_NETWORK_CHUNKS). Zo zocht een kern die zijn net een tijd niet gebruikte (of net opnieuw opgestart was), de
     * kabel daarna niet opnieuw stuk voor stuk af (twee seconden per stuk: minuten voor een lange kabel), maar laadt
     * NetworkKeeper meteen alles wat hij nog weet. Zag de zoektocht wel alles, dan klopt de nieuwe lijst precies: een
     * weggehaalde kabel valt er dan uit.
     */
    public void rememberNetwork(long[] chunks, boolean partial) {
        long[] kept = chunks;
        if (partial && networkChunks.length > 0) {
            it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet merged = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet(chunks);
            for (long known : networkChunks) {
                if (merged.size() >= com.senne.imttech.lan.LanGrid.MAX_NETWORK_CHUNKS) {
                    break;
                }
                merged.add(known);
            }
            kept = merged.toLongArray();
        }
        long[] sorted = kept.clone();
        java.util.Arrays.sort(sorted);
        if (!java.util.Arrays.equals(sorted, networkChunks)) {
            networkChunks = sorted;
            setChanged();
        }
    }

    /** Alles wat de kern onthoudt: dit gaat ook mee als je hem weghakt (zie pack). */
    private void saveConfig(CompoundTag tag) {
        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
        }
        tag.putString("OwnerName", ownerName);
        // Het systeem
        tag.putString("Ip", ip);
        // Hoofdstuk 158: het vaste nummer (en het IP van vóór dit hoofdstuk), zodat ze meegaan als je de kern weghakt.
        if (systemId != null) {
            tag.putUUID("SystemId", systemId);
        }
        if (!legacyIp.isEmpty()) {
            tag.putString("LegacyIp", legacyIp);
        }
        tag.putInt("SshPort", sshPort);
        tag.putString("Hostname", hostname);
        tag.putString("Daemon", daemon);
        tag.putLong("SystemSeed", systemSeed);
        if (!plainPassword.isEmpty()) {
            tag.putString("PlainPassword", plainPassword);
        }
        if (password != null) {
            tag.put("Password", password.save());
        }
        tag.put("Files", fs.save());
        tag.put("Log", log.save());
        net.minecraft.nbt.ListTag reports = new net.minecraft.nbt.ListTag();
        for (com.senne.imttech.training.TrainingReport report : trainingReports) {
            reports.add(report.save());
        }
        tag.put("TrainingReports", reports);
        net.minecraft.nbt.ListTag spies = new net.minecraft.nbt.ListTag();
        for (com.senne.imttech.spy.SpyReport report : spyReports) {
            spies.add(report.save());
        }
        tag.put("SpyReports", spies);
        tag.put("TrainingSettings", trainingSettings.save());
        tag.put("Desktop", desktop.copy());
        tag.put("Logic", logic.save());
        tag.put("Datacenter", datacenter.save());
        // Toegang
        tag.putBoolean("AttackMobs", attackMobs);
        tag.putBoolean("AttackPlayers", attackPlayers);
        tag.putBoolean("DronesOn", dronesEnabled);
        tag.putBoolean("LasersOn", lasersEnabled);
        tag.putBoolean("CamerasOn", camerasEnabled);
        tag.putBoolean("MacFilter", macFilter);
        net.minecraft.nbt.ListTag macs = new net.minecraft.nbt.ListTag();
        for (String mac : allowedMacs) {
            macs.add(net.minecraft.nbt.StringTag.valueOf(mac));
        }
        tag.put("AllowedMacs", macs);
        net.minecraft.nbt.ListTag hidden = new net.minecraft.nbt.ListTag();
        for (String app : hiddenApps) {
            hidden.add(net.minecraft.nbt.StringTag.valueOf(app));
        }
        tag.put("HiddenApps", hidden);
        // Autorisatiecodes (hoofdstuk 49)
        tag.putInt("AuthLength", authLength);
        tag.putInt("AuthMinutes", authMinutes);
        tag.putBoolean("AuthOld", authOldAllowed);
        tag.putString("AuthCode", authCode);
        tag.putString("AuthPrevious", authPrevious);
        tag.putLong("AuthSince", authSince);
        // Telefoons en berichten (hoofdstuk 50)
        net.minecraft.nbt.ListTag phoneList = new net.minecraft.nbt.ListTag();
        for (Phone phone : phones.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", phone.id());
            entry.putString("Name", phone.name());
            entry.putString("Pin", phone.pin());
            entry.putBoolean("Blocked", phone.blocked());
            phoneList.add(entry);
        }
        tag.put("Phones", phoneList);
        net.minecraft.nbt.ListTag messageList = new net.minecraft.nbt.ListTag();
        for (Message message : messages) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("T", message.time());
            entry.putString("X", message.text());
            entry.putBoolean("A", message.alarm());
            messageList.add(entry);
        }
        tag.put("Messages", messageList);
        net.minecraft.nbt.ListTag trustedList = new net.minecraft.nbt.ListTag();
        for (java.util.Map.Entry<UUID, String> entry : trusted.entrySet()) {
            CompoundTag person = new CompoundTag();
            person.putUUID("Id", entry.getKey());
            person.putString("Name", entry.getValue());
            trustedList.add(person);
        }
        tag.put("Trusted", trustedList);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loadConfig(tag);
        towerDrones = tag.getBoolean("TowerDrones");
        towerRobots = tag.getBoolean("TowerRobots");
        bunkerCablesChecked = tag.getBoolean("BunkerCables");
        bunkerZoned = tag.getBoolean("BunkerZoned");
        networkChunks = tag.getLongArray("NetworkChunks");
        online = !tag.getBoolean("NoPower");
        sdCard = tag.contains("SdCard")
                ? net.minecraft.world.item.ItemStack.parseOptional(registries, tag.getCompound("SdCard"))
                : net.minecraft.world.item.ItemStack.EMPTY;
        sdCardBy = tag.hasUUID("SdCardBy") ? tag.getUUID("SdCardBy") : null;
        blueprint = tag.getBoolean("Blueprint");
        blueprintGroups = tag.contains("NetGroups", Tag.TAG_COMPOUND) ? tag.getCompound("NetGroups").copy() : null;
        blueprintZone = tag.contains("ZoneRel", Tag.TAG_LIST) ? tag.getList("ZoneRel", Tag.TAG_INT_ARRAY).copy() : null;
        blueprintFacing = tag.contains("ZoneFacing") ? tag.getString("ZoneFacing") : "north";
    }

    // ================================================================ De SD-kaart (hoofdstuk 130)

    @Override
    public net.minecraft.world.item.ItemStack sdCard() {
        return sdCard;
    }

    @Override
    public @Nullable UUID sdCardBy() {
        return sdCard.isEmpty() ? null : sdCardBy;
    }

    @Override
    public void putSdCard(net.minecraft.world.item.ItemStack card, @Nullable UUID by) {
        sdCard = card;
        sdCardBy = card.isEmpty() ? null : by;
        setChanged();
        showSdCard();
    }

    @Override
    public net.minecraft.world.item.ItemStack takeSdCard() {
        net.minecraft.world.item.ItemStack card = sdCard;
        sdCard = net.minecraft.world.item.ItemStack.EMPTY;
        sdCardBy = null;
        setChanged();
        showSdCard();
        return card;
    }

    @Override
    public void sdCardChanged() {
        setChanged();
    }

    /** Een kopie van de kern (creative: middelklik met Ctrl) krijgt de SD-kaart nooit mee (anders had je hem twee keer). */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("SdCard");
        tag.remove("SdCardBy");
    }

    /**
     * Zet de blokstand {@code card} zoals het is (het kaartje vooraan). We lezen de stand die NU in de wereld staat (niet
     * de bewaarde): als het blok net weggehaald wordt, staat daar al lucht, en dan zetten we de kern niet terug.
     */
    private void showSdCard() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState live = level.getBlockState(worldPosition);
        boolean has = !sdCard.isEmpty();
        if (live.getBlock() instanceof SecurityCoreBlock && live.getValue(SecurityCoreBlock.CARD) != has) {
            level.setBlock(worldPosition, live.setValue(SecurityCoreBlock.CARD, has), Block.UPDATE_CLIENTS);
        }
    }

    /** Terug uit {@link #saveConfig}. */
    private void loadConfig(CompoundTag tag) {
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        // Een kern uit een oude wereld heeft dit allemaal nog niet: dan blijft het leeg, en maakt
        // ensureSystem het bij de eerste tick.
        ip = tag.getString("Ip");
        // Hoofdstuk 158. Een kern van daarvoor heeft geen vast nummer: dat krijgt hij bij de eerste tick (ensureSystem), en
        // dan wordt zijn IP van nu zijn legacyIp.
        systemId = tag.hasUUID("SystemId") ? tag.getUUID("SystemId") : null;
        legacyIp = tag.getString("LegacyIp");
        sshPort = tag.getInt("SshPort");
        hostname = tag.getString("Hostname");
        daemon = tag.getString("Daemon");
        systemSeed = tag.getLong("SystemSeed");
        password = SystemPassword.load(tag.getCompound("Password"));
        plainPassword = tag.getString("PlainPassword");
        fs = VirtualFs.load(tag.getCompound("Files"));
        log = EventLog.load(tag.getList("Log", Tag.TAG_COMPOUND));
        logic = com.senne.imttech.logic.LogicStore.load(tag.getCompound("Logic"));
        datacenter = com.senne.imttech.logic.Datacenter.load(tag.getCompound("Datacenter"));
        // Toegang. Een oude kern (zonder deze sleutels) valt terug op de standaardwaarden: de
        // beveiliging op monsters aan, op spelers uit, alle apparaten aan.
        attackMobs = !tag.contains("AttackMobs") || tag.getBoolean("AttackMobs");
        attackPlayers = tag.getBoolean("AttackPlayers");
        hiddenApps.clear();
        for (Tag app : tag.getList("HiddenApps", Tag.TAG_STRING)) {
            hiddenApps.add(app.getAsString());
        }
        // Autorisatiecodes (hoofdstuk 49); een oude kern krijgt zijn eerste code bij de volgende tick.
        authLength = tag.getInt("AuthLength");
        authMinutes = tag.getInt("AuthMinutes");
        authOldAllowed = tag.contains("AuthOld") ? tag.getBoolean("AuthOld") : ImtConfig.Security.AUTH_OLD_CODES;
        authCode = tag.getString("AuthCode");
        authPrevious = tag.getString("AuthPrevious");
        authSince = tag.getLong("AuthSince");
        // Telefoons en berichten (hoofdstuk 50)
        phones.clear();
        for (Tag element : tag.getList("Phones", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            if (entry.hasUUID("Id")) {
                phones.put(entry.getUUID("Id"), new Phone(entry.getUUID("Id"), entry.getString("Name"), entry.getString("Pin"),
                        entry.getBoolean("Blocked")));
            }
        }
        messages.clear();
        for (Tag element : tag.getList("Messages", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            messages.addLast(new Message(entry.getLong("T"), entry.getString("X"), entry.getBoolean("A")));
        }
        dronesEnabled = !tag.contains("DronesOn") || tag.getBoolean("DronesOn");
        lasersEnabled = !tag.contains("LasersOn") || tag.getBoolean("LasersOn");
        camerasEnabled = !tag.contains("CamerasOn") || tag.getBoolean("CamerasOn");
        macFilter = tag.getBoolean("MacFilter");
        allowedMacs.clear();
        for (net.minecraft.nbt.Tag mac : tag.getList("AllowedMacs", net.minecraft.nbt.Tag.TAG_STRING)) {
            allowedMacs.add(mac.getAsString());
        }
        trusted.clear();
        for (Tag element : tag.getList("Trusted", Tag.TAG_COMPOUND)) {
            CompoundTag person = (CompoundTag) element;
            if (person.hasUUID("Id")) {
                trusted.put(person.getUUID("Id"), person.getString("Name"));
            }
        }
        trainingReports.clear();
        for (net.minecraft.nbt.Tag element : tag.getList("TrainingReports", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            trainingReports.add(com.senne.imttech.training.TrainingReport.load((CompoundTag) element));
        }
        spyReports.clear();
        for (net.minecraft.nbt.Tag element : tag.getList("SpyReports", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            spyReports.add(com.senne.imttech.spy.SpyReport.load((CompoundTag) element));
        }
        // Een kern van vóór hoofdstuk 154 heeft dit niet: dan de standaard (Settings.load geeft die zelf).
        trainingSettings = com.senne.imttech.training.Training.Settings.load(tag.getCompound("TrainingSettings"));
        desktop = tag.getList("Desktop", Tag.TAG_COMPOUND);
    }
}
