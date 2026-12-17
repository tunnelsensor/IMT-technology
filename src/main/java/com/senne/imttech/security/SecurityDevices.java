package com.senne.imttech.security;

import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.shield.LaserBridgeBlock;
import com.senne.imttech.shield.LaserBridgeBlockEntity;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.turret.TurretBlock;
import com.senne.imttech.turret.TurretBlockEntity;
import com.senne.imttech.turret.TurretKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * De apparaten van een beveiligingsnetwerk: wat er in het gebied van een kern staat en bij hem
 * hoort (de Devices-app op de desktop, jouw wens van 28 september: status, aan/uit en wie ze
 * aanvallen).
 * <ul>
 *   <li><b>Torentjes:</b> de beveiligingstorentjes in het gebied, en de Biebia's Industries-torentjes van de
 *       eigenaar van de kern. Elk torentje kun je los aan- en uitzetten (dezelfde schakelaar als
 *       I.M.T gebruikt).</li>
 *   <li><b>Laserpoorten:</b> zenders die aan elkaar vastzitten, met hun naam uit de I.M.T-lijst van de eigenaar
 *       (hoofdstuk 39). Elke poort heeft een eigen aan/uit-knop; de kern kan ze ook allemaal tegelijk uitzetten (de
 *       schakelaar "Lasers").</li>
 *   <li><b>Drones:</b> de beveiligingsdrones van deze kern. De schakelaar "Drones" laat ze landen.</li>
 *   <li><b>Camera's:</b> de bewakingscamera's in het gebied. De schakelaar "Cameras" zet ze uit
 *       (dan geven ze "NO SIGNAL").</li>
 *   <li><b>Keycardlezers, codepanelen en (hoofdstuk 38) netwerkknoppen en -hendels:</b> met hun naam (die kun je
 *       daar ook veranderen), of de server ze hoort, en in hoeveel diagrammen ze staan.</li>
 *   <li><b>Network Switches</b> (hoofdstuk 38): of ze stroom hebben, en hun zes poorten.</li>
 *   <li><b>Laserbruggen</b> (hoofdstuk 38): van de eigenaar van de kern, één regel per brug: ligt hij er of niet, met
 *       zijn naam en een aan/uit-knop (hoofdstuk 39).</li>
 * </ul>
 *
 * Er is geen lijst die bijhoudt wat er gebouwd wordt: we kijken gewoon in het gebied, en
 * onthouden dat een paar seconden. Zoeken naar laserzenders gaat snel, want elk stukje wereld
 * (16x16x16) weet welke soorten blokken erin zitten: zit er geen zender in, dan slaan we het over.
 */
public final class SecurityDevices {
    private SecurityDevices() {}

    /** Zo lang (ticks) onthouden we wat er in het gebied staat, voor we opnieuw kijken. */
    private static final int RESCAN = 40;

    /**
     * Wat er bij een kern hoort: torentjes, alle laserzenders, van elke laserpoort één zender, de
     * camera's, de serverracks (zie LogicServer), de keycardlezers en codepanelen (inputs) en (hoofdstuk 38) de
     * Network Switches en van elke laserbrug één zender (bridges), (hoofdstuk 40) de Computers, (19 oktober) alle Camera
     * Monitors, en (hoofdstuk 126) de Alarm Speakers.
     */
    public record Found(List<BlockPos> turrets, List<BlockPos> emitters, List<BlockPos> gates, List<BlockPos> bridges,
                        List<BlockPos> cameras, List<BlockPos> racks, List<BlockPos> inputs, List<BlockPos> switches,
                        List<BlockPos> computers, List<BlockPos> monitors, List<BlockPos> alarms, long time) {}

    private static final Map<GlobalPos, Found> CACHE = new HashMap<>();

    // ================================================================ Zoeken

    /**
     * Wat er nu bij deze kern hoort (hooguit RESCAN ticks oud). Sinds hoofdstuk 38: wat via netwerkkabels aan zijn desktop
     * hangt (zie LanGrid); alleen met {@code [network] required = false} nog alles in zijn gebied, zoals vroeger.
     */
    public static Found scan(ServerLevel level, SecurityCoreBlockEntity core) {
        GlobalPos key = GlobalPos.of(level.dimension(), core.getBlockPos());
        Found cached = CACHE.get(key);
        long now = level.getGameTime();
        if (cached != null && now - cached.time() < RESCAN && now >= cached.time()) {
            return cached;
        }
        Found found = com.senne.imttech.lan.LanGrid.required() ? scanNetwork(level, core, now) : scanArea(level, core, now);
        CACHE.put(key, found);
        return found;
    }

    /** De apparaten die via netwerkkabels aan de desktop van deze kern hangen (hoofdstuk 38). */
    private static Found scanNetwork(ServerLevel level, SecurityCoreBlockEntity core, long now) {
        List<BlockPos> turrets = new ArrayList<>();
        List<BlockPos> emitters = new ArrayList<>();
        List<BlockPos> cameras = new ArrayList<>();
        List<BlockPos> racks = new ArrayList<>();
        List<BlockPos> inputs = new ArrayList<>();
        List<BlockPos> switches = new ArrayList<>();
        List<BlockPos> bridges = new ArrayList<>();
        List<BlockPos> computers = new ArrayList<>();
        List<BlockPos> monitors = new ArrayList<>();
        List<BlockPos> alarms = new ArrayList<>();
        for (BlockPos pos : com.senne.imttech.lan.LanGrid.devicesOf(level, core.getBlockPos())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof TurretBlockEntity turret) {
                if (belongs(core, turret)) {
                    turrets.add(pos);
                }
            } else if (blockEntity instanceof CameraBlockEntity) {
                cameras.add(pos);
            } else if (blockEntity instanceof com.senne.imttech.logic.ServerRackBlockEntity) {
                racks.add(pos);
            } else if (blockEntity instanceof com.senne.imttech.logic.InputDeviceBlockEntity) {
                inputs.add(pos);
            } else if (blockEntity instanceof com.senne.imttech.lan.NetworkSwitchBlockEntity) {
                switches.add(pos);
            } else if (blockEntity instanceof com.senne.imttech.computer.ComputerBlockEntity) {
                computers.add(pos);
            } else if (blockEntity instanceof com.senne.imttech.security.wall.CameraMonitorBlockEntity) {
                monitors.add(pos);
            } else if (blockEntity instanceof LaserBridgeBlockEntity bridge) {
                if (belongs(core, bridge)) {
                    bridges.add(pos);
                }
            } else if (blockEntity instanceof com.senne.imttech.alarm.AlarmSpeakerBlockEntity) {
                alarms.add(pos);
            } else if (level.getBlockState(pos).is(ModBlocks.LASER_EMITTER.get())) {
                emitters.add(pos);
            }
        }
        // Het netwerk geeft ze in willekeurige volgorde: altijd dezelfde volgorde, zodat er in Devices niets verspringt
        // (en elke laserpoort steeds dezelfde zender als "zijn" plek houdt).
        turrets.sort(null);
        emitters.sort(null);
        racks.sort(null);
        switches.sort(null);
        return found(level, turrets, emitters, bridges, cameras, racks, inputs, switches, computers, monitors, alarms, now);
    }

    /** Zoals vroeger: alles wat in het gebied van deze kern staat (en geen andere kern dichterbij heeft). */
    private static Found scanArea(ServerLevel level, SecurityCoreBlockEntity core, long now) {
        List<BlockPos> turrets = new ArrayList<>();
        List<BlockPos> emitters = new ArrayList<>();
        List<BlockPos> cameras = new ArrayList<>();
        List<BlockPos> racks = new ArrayList<>();
        List<BlockPos> inputs = new ArrayList<>();
        List<BlockPos> switches = new ArrayList<>();
        List<BlockPos> bridges = new ArrayList<>();
        List<BlockPos> computers = new ArrayList<>();
        List<BlockPos> monitors = new ArrayList<>();
        List<BlockPos> alarms = new ArrayList<>();
        AABB area = core.area();
        int minCx = SectionPos.blockToSectionCoord((int) Math.floor(area.minX));
        int maxCx = SectionPos.blockToSectionCoord((int) Math.floor(area.maxX));
        int minCz = SectionPos.blockToSectionCoord((int) Math.floor(area.minZ));
        int maxCz = SectionPos.blockToSectionCoord((int) Math.floor(area.maxZ));
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                // Alleen stukken wereld die al geladen zijn: zoeken mag niets laden.
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof TurretBlockEntity turret && SecurityCores.ownedBy(level, core, turret.getBlockPos())
                            && belongs(core, turret)) {
                        turrets.add(turret.getBlockPos().immutable());
                    } else if (blockEntity instanceof CameraBlockEntity camera && SecurityCores.ownedBy(level, core, camera.getBlockPos())) {
                        cameras.add(camera.getBlockPos().immutable());
                    } else if (blockEntity instanceof com.senne.imttech.logic.ServerRackBlockEntity rack
                            && SecurityCores.ownedBy(level, core, rack.getBlockPos())) {
                        racks.add(rack.getBlockPos().immutable());
                    } else if (blockEntity instanceof com.senne.imttech.logic.InputDeviceBlockEntity input
                            && SecurityCores.ownedBy(level, core, input.getBlockPos())) {
                        inputs.add(input.getBlockPos().immutable());
                    } else if (blockEntity instanceof com.senne.imttech.lan.NetworkSwitchBlockEntity networkSwitch
                            && SecurityCores.ownedBy(level, core, networkSwitch.getBlockPos())) {
                        switches.add(networkSwitch.getBlockPos().immutable());
                    } else if (blockEntity instanceof LaserBridgeBlockEntity bridge
                            && SecurityCores.ownedBy(level, core, bridge.getBlockPos()) && belongs(core, bridge)) {
                        bridges.add(bridge.getBlockPos().immutable());
                    } else if (blockEntity instanceof com.senne.imttech.computer.ComputerBlockEntity computer
                            && SecurityCores.ownedBy(level, core, computer.getBlockPos())) {
                        computers.add(computer.getBlockPos().immutable());
                    } else if (blockEntity instanceof com.senne.imttech.security.wall.CameraMonitorBlockEntity monitor
                            && SecurityCores.ownedBy(level, core, monitor.getBlockPos())) {
                        monitors.add(monitor.getBlockPos().immutable());
                    } else if (blockEntity instanceof com.senne.imttech.alarm.AlarmSpeakerBlockEntity speaker
                            && SecurityCores.ownedBy(level, core, speaker.getBlockPos())) {
                        alarms.add(speaker.getBlockPos().immutable());
                    }
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(ModBlocks.LASER_EMITTER.get()))) {
                        continue;
                    }
                    int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                if (section.getBlockState(x, y, z).is(ModBlocks.LASER_EMITTER.get())) {
                                    BlockPos pos = new BlockPos(SectionPos.sectionToBlockCoord(cx) + x, baseY + y,
                                            SectionPos.sectionToBlockCoord(cz) + z);
                                    if (SecurityCores.ownedBy(level, core, pos)) {
                                        emitters.add(pos);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return found(level, turrets, emitters, bridges, cameras, racks, inputs, switches, computers, monitors, alarms, now);
    }

    /**
     * Maakt de lijst af: zenders die aan elkaar vastzitten worden poorten (en brugzenders bruggen), en camera's, lezers en
     * panelen op volgorde.
     */
    private static Found found(ServerLevel level, List<BlockPos> turrets, List<BlockPos> emitters, List<BlockPos> bridgeEmitters,
                               List<BlockPos> cameras, List<BlockPos> racks, List<BlockPos> inputs, List<BlockPos> switches,
                               List<BlockPos> computers, List<BlockPos> monitors, List<BlockPos> alarms, long now) {
        // Zenders die aan elkaar vastzitten zijn samen één poort.
        List<BlockPos> gates = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos emitter : emitters) {
            if (seen.add(emitter)) {
                seen.addAll(LaserEmitterBlock.group(level, emitter));
                gates.add(emitter);
            }
        }
        // Hetzelfde voor de bruggen: de laagste plek (na sorteren de eerste) staat voor de hele brug.
        List<BlockPos> bridges = new ArrayList<>();
        bridgeEmitters.sort(null);
        for (BlockPos emitter : bridgeEmitters) {
            if (seen.add(emitter)) {
                seen.addAll(LaserBridgeBlock.group(level, emitter));
                bridges.add(emitter);
            }
        }
        // De camera's in een vaste volgorde (van boven naar beneden, dan noord naar zuid, west naar
        // oost), zodat "Camera 1" niet steeds een andere is.
        cameras.sort(java.util.Comparator.comparingInt((BlockPos pos) -> -pos.getY())
                .thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        // De lezers en panelen ook: zo springt er niets heen en weer als je er een andere naam geeft.
        inputs.sort(java.util.Comparator.comparingInt((BlockPos pos) -> -pos.getY())
                .thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        // De computers ook (hoofdstuk 40): zo staan ze in de app Computers altijd in dezelfde volgorde.
        computers.sort(null);
        monitors.sort(null);
        // De Alarm Speakers (hoofdstuk 126) net als de camera's: zo staan ze in Devices altijd in dezelfde volgorde.
        alarms.sort(java.util.Comparator.comparingInt((BlockPos pos) -> -pos.getY())
                .thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        return new Found(List.copyOf(turrets), List.copyOf(emitters), List.copyOf(gates), List.copyOf(bridges),
                List.copyOf(cameras), List.copyOf(racks), List.copyOf(inputs), List.copyOf(switches), List.copyOf(computers),
                List.copyOf(monitors), List.copyOf(alarms), now);
    }

    /** Hoort dit torentje bij de kern? Een beveiligingstorentje altijd, een Biebia's Industries-torentje als het van de eigenaar is. */
    public static boolean belongs(SecurityCoreBlockEntity core, TurretBlockEntity turret) {
        return turret.kind() == TurretKind.SECURITY
                || turret.kind() == TurretKind.ROCKET && core.ownerId() != null && core.ownerId().equals(turret.ownerId());
    }

    /**
     * Hoort deze laserbrug bij de kern (hoofdstuk 38)? Als hij van de eigenaar van de kern is, of van niemand (neergezet
     * met een commando of door een gebouw). Een brug van iemand anders niet, ook niet als er een kabel naar deze kern
     * loopt: anders kon je met een kabel de brug van een ander bedienen.
     */
    public static boolean belongs(SecurityCoreBlockEntity core, LaserBridgeBlockEntity bridge) {
        return bridge.owner() == null || bridge.owner().equals(core.ownerId());
    }

    /** De oude beveiligingsdrones van deze kern (van voor hoofdstuk 25: de kern maakt er geen meer). */
    public static List<SecurityDroneEntity> drones(ServerLevel level, SecurityCoreBlockEntity core) {
        return level.getEntitiesOfClass(SecurityDroneEntity.class, core.area(),
                drone -> core.getBlockPos().equals(drone.home()));
    }

    /**
     * De schakelaar "Drones" (hoofdstuk 25): zet al je security drones in het gebied van deze kern aan of uit (uit =
     * ze vliegen naar hun dock en landen erop). Alleen drones met verbinding horen het; een drone die nu niet geladen
     * is, krijgt het als hij terug is. Geeft hoeveel drones het hoorden (of zullen horen).
     */
    public static int switchDrones(ServerLevel level, SecurityCoreBlockEntity core, boolean on) {
        int count = 0;
        for (com.senne.imttech.bot.BotNetwork.Entry entry : com.senne.imttech.bot.BotNetwork.get(level)
                .atCore(net.minecraft.core.GlobalPos.of(level.dimension(), core.getBlockPos()))) {
            if (entry.drone()) {
                com.senne.imttech.bot.BotLink.Result result = com.senne.imttech.bot.BotLink.switchOn(level, core, entry, on);
                if (result == com.senne.imttech.bot.BotLink.Result.DONE || result == com.senne.imttech.bot.BotLink.Result.WAITING) {
                    count++;
                }
            }
        }
        return count;
    }

    /** Vergeet wat we zagen (na een schakelaar: dan meteen opnieuw kijken). */
    public static void forget(ServerLevel level, SecurityCoreBlockEntity core) {
        CACHE.remove(GlobalPos.of(level.dimension(), core.getBlockPos()));
    }

    /**
     * De Camera Monitors van deze kern zoals de laatste zoektocht ze vond (hoe oud ook), zonder opnieuw te zoeken; leeg als
     * er nog nooit gezocht is. Voor lan/NetworkKeeper (hoofdstuk 94): een schermmuur zoekt zelf om de twee seconden.
     */
    public static List<BlockPos> knownMonitors(ServerLevel level, SecurityCoreBlockEntity core) {
        Found cached = CACHE.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        return cached == null ? List.of() : cached.monitors();
    }

    public static void clear() {
        CACHE.clear();
    }

    // ================================================================ Schakelen

    /**
     * Eén torentje aan of uit (vanaf de desktop). Alleen als het echt bij deze kern hoort. Geeft
     * een foutmelding terug, of null als het lukte.
     */
    public static @Nullable String switchTurret(ServerLevel level, SecurityCoreBlockEntity core, BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TurretBlock turretBlock)
                || !(level.getBlockEntity(pos) instanceof TurretBlockEntity turret)
                || !SecurityCores.linkedTo(level, core, pos) || !belongs(core, turret)) {
            return "that turret is not part of this network";
        }
        turretBlock.setSwitched(level, pos, state, on);
        com.senne.imttech.lan.CableTraffic.signal(level, pos, false); // de opdracht loopt van de kern naar het torentje
        return null;
    }

    /**
     * De lasers van het hele gebied aan of uit. De zenders kijken zelf of de kern ze toestaat (zie
     * LaserEmitterBlock); we geven ze alleen een duwtje, zodat ze dat meteen doen.
     */
    public static void setLasers(ServerLevel level, SecurityCoreBlockEntity core, boolean on) {
        core.setLasersEnabled(on);
        forget(level, core);
        for (BlockPos emitter : scan(level, core).emitters()) {
            level.scheduleTick(emitter, ModBlocks.LASER_EMITTER.get(), 1);
        }
    }

    /**
     * De camera's van het hele gebied aan of uit. Ze kijken zelf om de twee seconden; hier laten we
     * ze dat meteen doen, zodat het beeld meteen verdwijnt of terugkomt.
     */
    public static void setCameras(ServerLevel level, SecurityCoreBlockEntity core, boolean on) {
        core.setCamerasEnabled(on);
        for (BlockPos pos : scan(level, core).cameras()) {
            if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
                camera.updateOnline(level, pos, level.getBlockState(pos));
            }
        }
    }

    /** Een camera een stukje draaien en/of kantelen (de pijltjes op de desktop). Foutmelding, of null. */
    public static @Nullable String aimCamera(ServerLevel level, SecurityCoreBlockEntity core, BlockPos pos, float dPan, float dTilt) {
        if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity camera) || !SecurityCores.linkedTo(level, core, pos)) {
            return "that camera is not part of this network";
        }
        camera.aim(Math.max(-20f, Math.min(20f, dPan)), Math.max(-20f, Math.min(20f, dTilt)));
        return null;
    }

    /**
     * Een camera een andere naam geven (de knop Rename bij het grote beeld). Een lege naam haalt
     * zijn eigen naam weg (dan heet hij weer "Camera 3"). Foutmelding, of null.
     */
    public static @Nullable String renameCamera(ServerLevel level, SecurityCoreBlockEntity core, BlockPos pos, String name) {
        if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity camera) || !SecurityCores.linkedTo(level, core, pos)) {
            return "that camera is not part of this network";
        }
        camera.setName(name);
        return null;
    }

    /** De naam van een camera op de desktop: zijn eigen naam, of anders "Camera 3". */
    public static String cameraName(CameraBlockEntity camera, int number) {
        return camera.name().isEmpty() ? "Camera " + number : camera.name();
    }

    /**
     * De camera's voor de bewakingsmuur (de app Cameras): waar ze hangen, waar hun lens zit, waar
     * ze heen kijken en of ze beeld hebben.
     */
    public static ListTag cameras(ServerLevel level, SecurityCoreBlockEntity core) {
        ListTag list = new ListTag();
        int number = 1;
        for (BlockPos pos : scan(level, core).cameras()) {
            if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity camera)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            CompoundTag tag = position("camera", pos);
            tag.putString("name", cameraName(camera, number++));
            tag.putBoolean("on", state.getValue(CameraBlock.ONLINE));
            net.minecraft.world.phys.Vec3 eye = CameraBlockEntity.eye(pos, state);
            tag.putDouble("ex", eye.x);
            tag.putDouble("ey", eye.y);
            tag.putDouble("ez", eye.z);
            tag.putFloat("yaw", camera.yaw());
            tag.putFloat("pitch", camera.pitch());
            tag.putFloat("pan", camera.pan());
            tag.putFloat("tilt", camera.tilt());
            list.add(tag);
        }
        addForwardedCameras(level, core, list);
        return list;
    }

    /**
     * Hoofdstuk 158: camera's die een andere kern hierheen forwardt (met een forward die werkt), in deze dimensie: die staan
     * ook op de bewakingsmuur, met hun naam hier. (Het beeld van een camera in een andere dimensie kan je spel niet tekenen:
     * die staat alleen in Devices.)
     */
    private static void addForwardedCameras(ServerLevel level, SecurityCoreBlockEntity core, ListTag list) {
        if (core.systemId() == null) {
            return;
        }
        var server = level.getServer();
        var books = com.senne.imttech.security.net.NetworkBooks.get(server);
        var book = books.book(core.systemId());
        for (var incoming : books.incoming(core.ip())) {
            var key = incoming.key();
            if (key.dimension() != level.dimension() || incoming.source().equals(core.systemId()) || !level.isLoaded(key.pos())
                    || !(level.getBlockEntity(key.pos()) instanceof CameraBlockEntity camera)
                    || com.senne.imttech.security.net.Networks.forwardState(server, incoming.source(), key, incoming.forward())
                            != com.senne.imttech.security.net.Networks.ForwardState.LIVE) {
                continue;
            }
            BlockState state = level.getBlockState(key.pos());
            String alias = book == null ? "" : book.foreignName(key);
            CompoundTag tag = position("camera", key.pos());
            // Zonder bijnaam en zonder eigen naam: de naam in het netwerk van zijn kern, of anders "Camera" (nalezing).
            var source = books.book(incoming.source());
            var entry = source == null ? null : source.entry(key);
            String name = !alias.isEmpty() ? alias : !camera.name().isEmpty() ? camera.name()
                    : entry != null ? entry.name() : "Camera";
            tag.putString("name", name);
            tag.putBoolean("on", state.getValue(CameraBlock.ONLINE));
            net.minecraft.world.phys.Vec3 eye = CameraBlockEntity.eye(key.pos(), state);
            tag.putDouble("ex", eye.x);
            tag.putDouble("ey", eye.y);
            tag.putDouble("ez", eye.z);
            tag.putFloat("yaw", camera.yaw());
            tag.putFloat("pitch", camera.pitch());
            tag.putFloat("pan", camera.pan());
            tag.putFloat("tilt", camera.tilt());
            tag.putBoolean("fwd", true);
            list.add(tag);
        }
    }

    // ================================================================ Voor de desktop

    /** Alle apparaten met hun status, voor de Devices-app. */
    public static ListTag snapshot(ServerLevel level, SecurityCoreBlockEntity core) {
        Found found = scan(level, core);
        ListTag list = new ListTag();
        for (BlockPos pos : found.turrets()) {
            if (!(level.getBlockEntity(pos) instanceof TurretBlockEntity turret)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TurretBlock)) {
                continue;
            }
            CompoundTag device = position("turret", pos);
            // Hoofdstuk 39: de naam uit de I.M.T-lijst van de eigenaar (als hij hem een naam gaf).
            device.putString("name", nameOf(core, List.of(pos),
                    turret.kind() == TurretKind.SECURITY ? "Security turret" : "rocket turret"));
            device.putBoolean("on", state.getValue(TurretBlock.ENABLED));
            device.putString("st", !state.getValue(TurretBlock.ENABLED) ? "switched off"
                    : !state.getValue(TurretBlock.ONLINE) ? "no power" : "online");
            if (turret.kind().usesAmmo()) {
                device.putInt("ammo", turret.ammoCount());
            }
            Entity target = turret.target(level);
            if (target != null) {
                device.putString("tgt", target.getName().getString());
            }
            list.add(device);
        }
        // Je security drones (hoofdstuk 25), zoals ze zich het laatst bij BotNetwork meldden.
        for (com.senne.imttech.bot.BotNetwork.Entry entry : com.senne.imttech.bot.BotNetwork.get(level)
                .atCore(net.minecraft.core.GlobalPos.of(level.dimension(), core.getBlockPos()))) {
            if (!entry.drone()) {
                continue;
            }
            CompoundTag device = position("drone", entry.pos().pos());
            device.putString("name", entry.name());
            if (level.getEntity(entry.id()) instanceof com.senne.imttech.robot.GuardDroneEntity drone && drone.isAlive()) {
                device.putInt("hp", (int) Math.ceil(drone.getHealth()));
                device.putInt("max", (int) Math.ceil(drone.getMaxHealth()));
            }
            device.putString("st", entry.state().title().toLowerCase(java.util.Locale.ROOT));
            device.putInt("bat", Math.round(entry.battery() * 100));
            list.add(device);
        }
        // De oude drones (die maakte de kern vroeger zelf).
        int number = 1;
        for (SecurityDroneEntity drone : drones(level, core)) {
            CompoundTag device = position("drone", drone.blockPosition());
            device.putString("name", "Patrol drone " + number++);
            device.putInt("hp", (int) Math.ceil(drone.getHealth()));
            device.putInt("max", (int) Math.ceil(drone.getMaxHealth()));
            device.putString("st", drone.statusText());
            if (drone.getTarget() != null) {
                device.putString("tgt", drone.getTarget().getName().getString());
            }
            list.add(device);
        }
        for (BlockPos gate : found.gates()) {
            if (!level.getBlockState(gate).is(ModBlocks.LASER_EMITTER.get())) {
                continue;
            }
            List<BlockPos> members = LaserEmitterBlock.group(level, gate);
            boolean active = members.stream().anyMatch(member -> {
                BlockState state = level.getBlockState(member);
                return state.is(ModBlocks.LASER_EMITTER.get()) && state.getValue(LaserEmitterBlock.POWERED);
            });
            boolean switched = level.getBlockState(gate).getValue(LaserEmitterBlock.SWITCHED_ON);
            CompoundTag device = position("laser", gate);
            device.putString("name", nameOf(core, members,
                    "Laser gate (" + members.size() + (members.size() == 1 ? " emitter)" : " emitters)")));
            // "on" is de knop (hoofdstuk 39): staat de poort aan? Of de wand er nu staat, zegt "st".
            device.putBoolean("on", switched);
            // Doorgeknipt met de Bypass Kit (hoofdstuk 33): zo ziet de eigenaar welke poort hij moet herstellen.
            device.putString("st", LaserEmitterBlock.isCut(level, members) ? "cut wires" : !switched ? "open"
                    : active ? "active" : core.lasersEnabled() ? "no power" : "off (network)");
            list.add(device);
        }
        // Hoofdstuk 38: de laserbruggen, één regel per brug. "no power": hij wil er liggen, maar er is te weinig stroom.
        for (BlockPos bridge : found.bridges()) {
            if (!level.getBlockState(bridge).is(ModBlocks.LASER_BRIDGE.get())) {
                continue;
            }
            List<BlockPos> members = LaserBridgeBlock.group(level, bridge);
            boolean on = members.stream().anyMatch(member -> {
                BlockState state = level.getBlockState(member);
                return state.is(ModBlocks.LASER_BRIDGE.get()) && state.getValue(LaserBridgeBlock.POWERED);
            });
            CompoundTag device = position("bridge", bridge);
            device.putString("name", nameOf(core, members,
                    "Laser bridge (" + members.size() + (members.size() == 1 ? " emitter)" : " emitters)")));
            device.putBoolean("on", LaserBridgeBlock.wantsOn(level, bridge));
            device.putString("st", on ? "active" : LaserBridgeBlock.wantsOn(level, bridge) ? "no power" : "retracted");
            list.add(device);
        }
        int cameraNumber = 1;
        for (BlockPos pos : found.cameras()) {
            if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity camera)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            boolean online = state.getValue(CameraBlock.ONLINE);
            CompoundTag device = position("camera", pos);
            device.putString("name", cameraName(camera, cameraNumber++));
            // "on" is de knop (hoofdstuk 39): staat de camera aan? Of hij beeld heeft, zegt "st".
            device.putBoolean("on", state.getValue(CameraBlock.ENABLED));
            device.putString("st", !state.getValue(CameraBlock.ENABLED) ? "switched off" : online ? "online"
                    : core.camerasEnabled() ? "no power" : "off (network)");
            list.add(device);
        }
        // Hoofdstuk 126: de Speakers (sinds hoofdstuk 136 zonder Turn on/off: hij speelt wat een diagram zegt).
        for (BlockPos pos : found.alarms()) {
            if (!(level.getBlockEntity(pos) instanceof com.senne.imttech.alarm.AlarmSpeakerBlockEntity speaker)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            boolean sounding = state.getValue(com.senne.imttech.alarm.AlarmSpeakerBlock.SOUNDING);
            CompoundTag device = position("alarm", pos);
            device.putString("name", speaker.name().isEmpty() ? "Speaker" : speaker.name());
            device.putBoolean("on", sounding);
            device.putString("st", sounding ? "playing"
                    : state.getValue(com.senne.imttech.alarm.AlarmSpeakerBlock.ONLINE) ? "ready" : "no power");
            list.add(device);
        }
        // 19 oktober: de schermmuren, één regel per scherm (monitoren die samen een scherm zijn, staan op de plek linksboven).
        Set<BlockPos> screens = new HashSet<>();
        for (BlockPos pos : found.monitors()) {
            com.senne.imttech.security.wall.CameraWall.Shape shape = com.senne.imttech.security.wall.CameraWall.of(level, pos);
            if (!screens.add(shape.valid() ? shape.anchor() : pos)) {
                continue;
            }
            CompoundTag device = position("monitor", shape.valid() ? shape.anchor() : pos);
            device.putString("name", "Camera wall" + (shape.valid() ? " (" + shape.width() + " x " + shape.height() + ")" : ""));
            BlockState state = level.getBlockState(shape.valid() ? shape.anchor() : pos);
            device.putString("st", !shape.valid() ? (shape.tooBig() ? "too big" : "not a rectangle")
                    : state.getBlock() instanceof com.senne.imttech.security.wall.CameraMonitorBlock
                            && state.getValue(com.senne.imttech.security.wall.CameraMonitorBlock.ON) ? "online" : "no power");
            list.add(device);
        }
        boolean server = com.senne.imttech.logic.LogicServer.stats(level, core).online();
        for (BlockPos pos : found.inputs()) {
            BlockState state = level.getBlockState(pos);
            if (!(level.getBlockEntity(pos) instanceof com.senne.imttech.logic.InputDeviceBlockEntity input)
                    || !(state.getBlock() instanceof com.senne.imttech.logic.InputDeviceBlock block)) {
                continue;
            }
            CompoundTag device = position(inputKind(block.trigger()), pos);
            device.putString("name", input.name());
            // Hoofdstuk 171: een gekraakte keycardlezer zegt "tampered" (zoals "cut wires" bij een laserpoort).
            device.putString("st", input.tampered() && block instanceof com.senne.imttech.logic.KeycardReaderBlock ? "tampered"
                    : !com.senne.imttech.lan.DevicePower.hasPower(level, pos) ? "no power" : server ? "ready" : "no server");
            if (block instanceof com.senne.imttech.logic.NetworkLeverBlock) {
                device.putBoolean("on", com.senne.imttech.logic.NetworkLeverBlock.isOn(state)); // hoe de hendel staat
            }
            device.putInt("uses", uses(core, block.trigger(), input.name()));
            list.add(device);
        }
        // Hoofdstuk 38: de Network Switches, met hun zes poorten in de volgorde van het deurtje (voor, achter, links,
        // rechts, boven, onder): de vertaalsleutel van de naam, aan of uit, en of er iets aan zit.
        for (BlockPos pos : found.switches()) {
            BlockState state = level.getBlockState(pos);
            if (!(level.getBlockEntity(pos) instanceof com.senne.imttech.lan.NetworkSwitchBlockEntity entity)
                    || !(state.getBlock() instanceof com.senne.imttech.lan.NetworkSwitchBlock)) {
                continue;
            }
            CompoundTag device = position("switch", pos);
            device.putString("name", entity.name());
            device.putString("st", com.senne.imttech.lan.NetworkSwitchBlock.passes(level, pos, state) ? "online" : "no power");
            net.minecraft.core.Direction front = state.getValue(com.senne.imttech.lan.NetworkSwitchBlock.FACING);
            ListTag ports = new ListTag();
            for (net.minecraft.core.Direction side : new net.minecraft.core.Direction[] {front, front.getOpposite(),
                    front.getClockWise(), front.getCounterClockWise(), net.minecraft.core.Direction.UP,
                    net.minecraft.core.Direction.DOWN}) {
                BlockPos next = pos.relative(side);
                CompoundTag port = new CompoundTag();
                port.putInt("s", side.get3DDataValue());
                port.putString("n", com.senne.imttech.energy.PowerCabinets.sideKey(state, side));
                port.putBoolean("on", com.senne.imttech.lan.NetworkSwitchBlock.isOn(state, side));
                port.putBoolean("w", com.senne.imttech.energy.Cables.carriesNetwork(level, next)
                        || level.getBlockState(next).getBlock() instanceof com.senne.imttech.lan.NetworkConnectable);
                ports.add(port);
            }
            device.put("ports", ports);
            list.add(device);
        }
        // Hoofdstuk 147: elk apparaat met een plek in de wereld heeft een privaat IP en een uniek MAC-adres (de device-tab toont ze).
        for (net.minecraft.nbt.Tag entry : list) {
            CompoundTag device = (CompoundTag) entry;
            if (device.getBoolean("fwd") || device.getString("k").equals("drone") || !device.contains("x")) {
                continue;
            }
            BlockPos at = new BlockPos(device.getInt("x"), device.getInt("y"), device.getInt("z"));
            device.putString("mac", com.senne.imttech.security.net.DeviceAddresses.mac(level.dimension(), at));
            device.putString("pip", com.senne.imttech.security.net.DeviceAddresses.privateIp(level.dimension(), at));
            // Hoofdstuk 148: een apparaat dat het MAC-filter tegenhoudt, zegt dat (en doet verder niets op dit netwerk).
            if (com.senne.imttech.lan.LanGrid.blockedByFilter(level, core, at)) {
                device.putString("st", "blocked (MAC)");
                device.putBoolean("on", false);
            }
        }
        return list;
    }

    /**
     * Hoofdstuk 148: een poort van de switch met deze naam aan of uit, vanuit een diagram ({@code port("Switch 1", 3, false)}).
     * De poorten tel je zoals in Devices: 1 voor, 2 achter, 3 rechts, 4 links, 5 boven, 6 onder. Geeft een foutmelding terug,
     * of null als het lukte.
     */
    public static @Nullable String switchPortByName(ServerLevel level, SecurityCoreBlockEntity core, String name, int number, boolean on) {
        if (number < 1 || number > 6) {
            return "a switch has ports 1 to 6, not " + number;
        }
        for (BlockPos pos : scan(level, core).switches()) {
            if (level.getBlockEntity(pos) instanceof com.senne.imttech.lan.NetworkSwitchBlockEntity entity
                    && entity.name().equalsIgnoreCase(name.strip())) {
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof com.senne.imttech.lan.NetworkSwitchBlock)) {
                    break;
                }
                net.minecraft.core.Direction front = state.getValue(com.senne.imttech.lan.NetworkSwitchBlock.FACING);
                net.minecraft.core.Direction side = new net.minecraft.core.Direction[] {front, front.getOpposite(), front.getClockWise(),
                        front.getCounterClockWise(), net.minecraft.core.Direction.UP, net.minecraft.core.Direction.DOWN}[number - 1];
                return switchPort(level, core, pos, side, on);
            }
        }
        return "there is no switch called \"" + name + "\" on this network";
    }

    /**
     * Een poort van een Network Switch aan of uit zetten vanaf de desktop (hoofdstuk 38). Alleen als de switch op het
     * netwerk van deze kern hangt. Geeft een foutmelding terug, of null als het lukte.
     */
    public static @Nullable String switchPort(ServerLevel level, SecurityCoreBlockEntity core, BlockPos pos,
                                              net.minecraft.core.Direction side, boolean on) {
        if (!(level.getBlockState(pos).getBlock() instanceof com.senne.imttech.lan.NetworkSwitchBlock)
                || !SecurityCores.linkedTo(level, core, pos)) {
            return "that switch is not part of this network";
        }
        com.senne.imttech.lan.CableTraffic.signal(level, pos, false); // eerst: met de poort uit is de weg er misschien niet meer
        com.senne.imttech.lan.NetworkSwitches.setPort(level, pos, side, on);
        forget(level, core);
        return null;
    }

    /**
     * In hoeveel diagrammen staat "when keycard(naam)" (of "when codepanel(naam)")? Zo zie je na een
     * andere naam meteen of een diagram nog de oude naam gebruikt (dan reageert het niet meer).
     */
    private static int uses(SecurityCoreBlockEntity core, com.senne.imttech.logic.program.Op trigger, String name) {
        int count = 0;
        for (var program : core.logic().programs()) {
            if (program.graph().nodes().stream().anyMatch(node -> node.op == trigger && node.text.equalsIgnoreCase(name))) {
                count++;
            }
        }
        return count;
    }

    /**
     * De naam van een torentje, laserpoort of laserbrug (hoofdstuk 39): sinds hoofdstuk 158 zijn naam in het netwerkboek
     * van de kern (de naam van het apparaat zelf, nooit die van een groep waar het in zit; gevonden door de nalezing), of
     * anders {@code fallback}.
     */
    private static String nameOf(SecurityCoreBlockEntity core, List<BlockPos> members, String fallback) {
        if (core.getLevel() instanceof ServerLevel level) {
            String name = com.senne.imttech.security.net.Networks.nameOf(level, members);
            if (!name.isEmpty()) {
                return name;
            }
        }
        return fallback;
    }

    /**
     * Een apparaat aan of uit vanaf de desktop (de knop in Devices): een torentje, of (hoofdstuk 39) een laserpoort,
     * laserbrug of camera. Alleen als het echt bij deze kern hoort. Een poort, brug of camera schakelt zoals I.M.T hem op
     * zijn naam schakelt (dus "when turned_on(...)" hoort het ook). Geeft een foutmelding terug, of null als het lukte.
     */
    public static @Nullable String switchDevice(ServerLevel level, SecurityCoreBlockEntity core, BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TurretBlock) {
            return switchTurret(level, core, pos, on);
        }
        boolean gate = state.is(ModBlocks.LASER_EMITTER.get());
        boolean bridge = level.getBlockEntity(pos) instanceof LaserBridgeBlockEntity entity && belongs(core, entity);
        boolean camera = state.getBlock() instanceof CameraBlock;
        // Een Speaker (hoofdstuk 136) zet je niet aan of uit: hij speelt wat een diagram zegt (playsound, playtext).
        if (state.getBlock() instanceof com.senne.imttech.alarm.AlarmSpeakerBlock) {
            return "a speaker plays what a diagram says: playsound(...) or playtext(...)";
        }
        if (!(gate || bridge || camera) || !SecurityCores.linkedTo(level, core, pos)) {
            return "that device is not part of this network";
        }
        com.senne.imttech.redstone.ImtRedstone.switchAt(level, pos, -1,
                on ? com.senne.imttech.redstone.ImtRedstone.Op.ON : com.senne.imttech.redstone.ImtRedstone.Op.OFF, 0);
        com.senne.imttech.lan.CableTraffic.signal(level, pos, false);
        return null;
    }

    /**
     * Een andere naam vanaf de desktop (Rename in Devices, hoofdstuk 39) voor een torentje, laserpoort, laserbrug, camera of
     * speaker. Sinds hoofdstuk 158 komt de naam in het netwerkboek van DEZE kern (gevonden door de nalezing: eerst kwam hij in
     * de lijst van wie aan de desktop zat, en die kon het daarna van overal met zijn bril schakelen), en een camera of speaker
     * heet zelf ook zo. Alleen als het bij deze kern hoort. Geeft een foutmelding terug, of null als het lukte.
     */
    public static @Nullable String renameDevice(ServerPlayer player, SecurityCoreBlockEntity core, BlockPos pos, String name) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        List<BlockPos> members;
        String key;
        if (state.getBlock() instanceof TurretBlock && level.getBlockEntity(pos) instanceof TurretBlockEntity turret
                && belongs(core, turret)) {
            members = List.of(pos);
            key = "imt.imttech.turret.default_name";
        } else if (state.is(ModBlocks.LASER_EMITTER.get())) {
            members = LaserEmitterBlock.group(level, pos);
            key = "imt.imttech.laser_gate.default_name";
        } else if (level.getBlockEntity(pos) instanceof LaserBridgeBlockEntity bridge && belongs(core, bridge)) {
            members = LaserBridgeBlock.group(level, pos);
            key = "imt.imttech.laser_bridge.default_name";
        } else if (state.getBlock() instanceof CameraBlock) {
            members = List.of(pos);
            key = CameraBlock.DEFAULT_NAME;
        } else if (state.getBlock() instanceof com.senne.imttech.alarm.AlarmSpeakerBlock) {
            members = List.of(pos); // hoofdstuk 126
            key = com.senne.imttech.alarm.AlarmSpeakerBlock.DEFAULT_NAME;
        } else {
            return "that device is not part of this network";
        }
        if (!SecurityCores.linkedTo(level, core, pos)) {
            return "that device is not part of this network";
        }
        if (!com.senne.imttech.redstone.DeviceNames.renameOnDesktop(level, core, members, pos, name)) {
            return "that name did not work (empty, or the network of this core is full)";
        }
        // De diagrammen kennen de naam meteen.
        com.senne.imttech.logic.LogicDevices.refresh(level, core);
        forget(level, core);
        return null;
    }

    /** De soort in Devices van een apparaat dat deze trigger start: reader, panel, (hoofdstuk 38) button of lever. */
    private static String inputKind(com.senne.imttech.logic.program.Op trigger) {
        return switch (trigger) {
            case CODEPANEL -> "panel";
            case REQUEST -> "console";
            case BUTTON -> "button";
            case LEVER -> "lever";
            default -> "reader";
        };
    }

    private static CompoundTag position(String kind, BlockPos pos) {
        CompoundTag device = new CompoundTag();
        device.putString("k", kind);
        device.putInt("x", pos.getX());
        device.putInt("y", pos.getY());
        device.putInt("z", pos.getZ());
        return device;
    }
}
