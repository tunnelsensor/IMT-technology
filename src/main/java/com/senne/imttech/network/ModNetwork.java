package com.senne.imttech.network;

import com.senne.imttech.client.ClientPayloadHandlers;
import com.senne.imttech.comms.ImtComms;
import com.senne.imttech.arsenal.ArsenalServer;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.illusion.ImtIllusions;
import com.senne.imttech.holo.HoloTables;
import com.senne.imttech.nav.ImtNavigation;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.satellite.SatelliteWorkshop;
import com.senne.imttech.shield.ImtDomes;
import com.senne.imttech.suit.ImtSuit;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.DirectionalPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registreert alle netwerkberichten. Berichten naar de speler (playToClient) worden aan de
 * client-kant afgehandeld in client/ClientPayloadHandlers.
 */
public final class ModNetwork {
    private ModNetwork() {}

    /**
     * Verhoog dit getal als je de berichten verandert, zodat oude en nieuwe versies niet door elkaar lopen.
     *
     * 53 (hoofdstuk 139): het scherm van het laadstation krijgt vier getallen van de server in plaats van één (zie
     * ChargingStationBlockEntity.DATA_COUNT). Een oudere versie van de mod zou op zo'n server vastlopen zodra je een
     * laadstation opent; nu krijgt die speler bij het inloggen de melding dat zijn versie niet past.
     *
     * 54 (hoofdstuk 139, deel 2): een bericht van I.M.T kan van de nieuwe soort SETTING zijn (wel in beeld, niet
     * voorgelezen; zie ImtMessagePayload.Level). Een oudere versie kent die soort niet en zou hem als een opstartbericht
     * lezen.
     *
     * 55 (hoofdstuk 159): een item kan nu een Reinforcement Plate dragen (ModDataComponents.REINFORCED, een verstevigd blok
     * dat je weghakte). Een oudere versie kent dat stukje niet en zou van de server gegooid worden zodra zo'n item in
     * beeld komt; nu krijgt die speler bij het inloggen de melding dat zijn versie niet past.
     *
     * 56 (hoofdstuk 158): de namen en groepen staan op de kern (één netwerk per kern). Wat je bril van zijn netwerk ziet
     * (ModAttachments.NETWORK_VIEW), de knoppen van een relais (RelayActionPayload: een apparaat met zijn wereld, plek en
     * kanaal in plaats van een nummer in je lijst) en zijn scherm (RelayEditPayload) zijn anders, en een relais kan van een
     * andere kern komen (Relay.via). Een oudere versie zou die berichten verkeerd lezen; nu krijgt die speler bij het
     * inloggen de melding dat zijn versie niet past.
     *
     * 57 (hoofdstuk 140): geen maximum van 16 programma's meer. De programma's gaan in stukken naar de app Logic (de
     * momentopname van de desktop heeft "order", "full" en "more" bij zijn diagrammen; zie SecurityOs.logicSnapshot), en
     * een RC program in de lijst van een RC Car heeft een veld erbij (RcCarProgramsPayload.Program.preview). Een oudere
     * versie zou een stuk van de lijst voor de hele lijst aanzien.
     *
     * 58 (hoofdstuk 163): het bericht van het codepaneel (CodePanelPayload) bestaat niet meer: je tikt de code op de toetsen
     * van het blok zelf, en een forward heeft een eigen wachtwoord (de app Forward stuurt fwd_accept). Het inloggen met de
     * laptop (OsLoginPayload) heeft een veld erbij: het private IP van een Computer. Een oudere versie zou op een codescherm
     * wachten dat de server nooit meer opent, bij een forward nog het wachtwoord van de andere kern vragen, en het inloggen
     * verkeerd lezen.
     *
     * 59 (hoofdstuk 170): een codepaneel kraak je op het paneel zelf (ingezoomd). Het scherm van de Bypass Kit stuurt nu
     * vegen (dust) en toetsen (key) in plaats van een hele volgorde, en het openingsbericht heeft geen afdrukken meer (die
     * komen met het stof in de blokupdate van het paneel). Een oudere versie zou het oude scherm openen zonder afdrukken.
     *
     * 60 (hoofdstuk 171): een keycardlezer kraak je ook op het blok zelf. Het scherm stuurt elke draai (rot), de server
     * stuurt het circuit en of de lezer gekraakt is mee in de blokupdate van de lezer, en er zijn twee nieuwe items (de
     * Reader Remote en de Reader Receiver, met hun gegevens).
     *
     * 64 (hoofdstuk 177): een powerbank steek je in je bril via een scherm (PowerBankOpenPayload, PowerBankPlugPayload).
     * Een oudere versie zou de powerbank niet kunnen insteken en dus niet kunnen laden.
     */
    private static final String PROTOCOL_VERSION = "66";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        // Speler -> server
        registrar.playToServer(ImtActionPayload.TYPE, ImtActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtServer.handleAction(player, payload.action());
            }
        });
        registrar.playToServer(MarkTargetPayload.TYPE, MarkTargetPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtServer.handleMark(player, payload.entityId());
            }
        });
        // Fase 3
        registrar.playToServer(WaypointActionPayload.TYPE, WaypointActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtNavigation.handleWaypointAction(player, payload);
            }
        });
        registrar.playToServer(SatelliteUpgradePayload.TYPE, SatelliteUpgradePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                if (payload.maxAll()) {
                    SatelliteWorkshop.maxAll(player);
                } else {
                    SatelliteWorkshop.upgrade(player, payload.upgrade());
                }
            }
        });
        // Illusie richten: "zet hem hier neer" of "laat maar".
        registrar.playToServer(IllusionPlacePayload.TYPE, IllusionPlacePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                if (payload.place()) {
                    ImtIllusions.place(player);
                } else {
                    ImtIllusions.cancelAim(player, "imt.imttech.msg.illusion_aim_cancelled");
                }
            }
        });
        registrar.playToServer(DroneControlPayload.TYPE, DroneControlPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtServer.handleDroneControl(player, payload);
            }
        });
        registrar.playToServer(CommsPayload.TYPE, CommsPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtComms.handleMessage(player, payload);
            }
        });
        registrar.playToServer(PingPayload.TYPE, PingPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtComms.handlePing(player, payload);
            }
        });
        // Fase 9: redstone-relais
        registrar.playToServer(RelayActionPayload.TYPE, RelayActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtRedstone.handleAction(player, payload);
            }
        });
        // De relay emitter: "Save" in zijn scherm.
        registrar.playToServer(EmitterSavePayload.TYPE, EmitterSavePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.redstone.RelayEmitters.handleSave(player, payload);
            }
        });
        // Fase 15: het drone-arsenaal
        registrar.playToServer(ArsenalActionPayload.TYPE, ArsenalActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ArsenalServer.handleAction(player, payload);
            }
        });
        // Fase 15: de holotafel
        // De stroomkast: een schakelaar op zijn deurtje.
        // 19 oktober: een nieuwe indeling van een schermmuur.
        registrar.playToServer(CameraWallSavePayload.TYPE, CameraWallSavePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.wall.CameraWall.handleSave(player, payload);
            }
        });
        // Hoofdstuk 38: een poort van een Network Switch omzetten.
        registrar.playToServer(SwitchActionPayload.TYPE, SwitchActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.lan.NetworkSwitches.handleAction(player, payload);
            }
        });
        // Hoofdstuk 112: een knop in het scherm van een Router (verbinden, losmaken, aanwijzen, verversen).
        registrar.playToServer(RouterActionPayload.TYPE, RouterActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.lan.Routers.handleAction(player, payload);
            }
        });
        registrar.playToServer(CabinetActionPayload.TYPE, CabinetActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                com.senne.imttech.energy.PowerCabinets.handleAction(player, payload);
            }
        });
        // De harnas-werkbank: een klik op een stuk van het hologram.
        // Hoofdstuk 10: linksklik met de Zone Marker (hoek 1, of met sluipen een kubus weghalen).
        registrar.playToServer(ZoneMarkerClickPayload.TYPE, ZoneMarkerClickPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.zone.ZoneMarkerItem.leftClick(player, payload.pos());
            }
        });
        registrar.playToServer(WorkbenchClickPayload.TYPE, WorkbenchClickPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                WorkbenchClickPayload.handle(player, payload);
            }
        });
        // De schildkoepel: een knop in zijn scherm.
        registrar.playToServer(DomeActionPayload.TYPE, DomeActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ImtDomes.handleAction(player, payload);
            }
        });
        // De laptop-hack: een commando getypt in de terminal van de laptop.
        registrar.playToServer(HackCommandPayload.TYPE, HackCommandPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.TowerHack.handleCommand(player, payload);
            }
        });
        // De Security OS-desktop: een opdracht van het scherm (wachtwoord zetten, apparaat aan/uit...).
        registrar.playToServer(OsActionPayload.TYPE, OsActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.os.SecurityOs.handleAction(player, payload);
            }
        });
        // Hoofdstuk 40: inloggen met de Hacking Laptop (IP + wachtwoord, zoals SSH).
        registrar.playToServer(OsLoginPayload.TYPE, OsLoginPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.os.SecurityOs.login(player, payload.ip(), payload.privateIp(), payload.password());
            }
        });
        // Hoofdstuk 122: de I.M.T-bril verbinden met het datacenter van een kern (IP + wachtwoord), of loskoppelen.
        registrar.playToServer(UplinkPayload.TYPE, UplinkPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.logic.GlassesUplink.handle(player, payload.ip(), payload.password());
            }
        });
        // Hoofdstuk 50: de I.M.T Phone verbinden, en zijn PIN.
        registrar.playToServer(PhoneLoginPayload.TYPE, PhoneLoginPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.os.Phones.login(player, payload.ip(), payload.password());
            }
        });
        registrar.playToServer(PhonePinPayload.TYPE, PhonePinPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.os.Phones.pin(player, payload.pin());
            }
        });
        // Hoofdstuk 40: de code van een Computer (achter zijn monitor).
        registrar.playToServer(ComputerCodePayload.TYPE, ComputerCodePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.computer.Computers.enterCode(player, payload.monitor(), payload.code());
            }
        });
        registrar.playToServer(HoloActionPayload.TYPE, HoloActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                HoloTables.handleAction(player, payload);
            }
        });
        // De Arc Lamp: het schuifje uit zijn instelscherm (helderheid).
        registrar.playToServer(LampActionPayload.TYPE, LampActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.light.ArcLamps.handleAction(player, payload);
            }
        });
        // De laserzender: kleur, omkeren en liggend/staand uit zijn instelscherm (13 oktober). Hetzelfde scherm stelt
        // ook de laserbrug in (hoofdstuk 34): staat er op die plek een brugzender, dan gaat het naar LaserBridges.
        registrar.playToServer(LaserActionPayload.TYPE, LaserActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                if (com.senne.imttech.shield.LaserBridges.isBridge(player, payload.pos())) {
                    com.senne.imttech.shield.LaserBridges.handleAction(player, payload);
                } else {
                    com.senne.imttech.shield.LaserEmitters.handleAction(player, payload);
                }
            }
        });
        // Hoofdstuk 39: een laserpoort of laserbrug een naam geven (in je I.M.T-lijst), vanuit zijn instelscherm.
        registrar.playToServer(LaserRenamePayload.TYPE, LaserRenamePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                if (com.senne.imttech.shield.LaserBridges.isBridge(player, payload.pos())) {
                    com.senne.imttech.shield.LaserBridges.handleRename(player, payload);
                } else {
                    com.senne.imttech.shield.LaserEmitters.handleRename(player, payload);
                }
            }
        });
        // Hoofdstuk 165a stap 5: het scherm van een spawnblok bewaren.
        registrar.playToServer(SpawnBlockSavePayload.TYPE, SpawnBlockSavePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.bouwwereld.SpawnBlocks.save(player, payload);
            }
        });
        // Het connectorblok: de lijst bewaren.
        registrar.playToServer(ConnectorSavePayload.TYPE, ConnectorSavePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.bouwwereld.ConnectorBlocks.save(player, payload);
            }
        });
        // De trainingsblokken (hoofdstuk 26): de instellingen van een Training Start-blok bewaren.
        registrar.playToServer(TrainingActionPayload.TYPE, TrainingActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.training.TrainingBlocks.handleAction(player, payload);
            }
        });
        // Het robotscherm (hoofdstuk 21): aan/uit, hernoemen en oppakken.
        registrar.playToServer(RobotActionPayload.TYPE, RobotActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.robot.Robots.handleAction(player, payload);
            }
        });
        // Het scherm van een RC Car en de RC Controller (hoofdstuk 108): starten, stoppen, zijn programma, oppakken.
        registrar.playToServer(RcCarActionPayload.TYPE, RcCarActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.car.RcCars.handleAction(player, payload);
            }
        });
        // Solderen op het bord van een robot (hoofdstuk 22).
        registrar.playToServer(SolderPayload.TYPE, SolderPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.robot.Robots.handleSolder(player, payload);
            }
        });
        // De keycardlezer: Save in zijn naamscherm (13 oktober).
        registrar.playToServer(InputRenamePayload.TYPE, InputRenamePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.logic.InputDevices.handleRename(player, payload);
            }
        });
        // Een serverrack: Save in zijn naamscherm (hoofdstuk 64).
        registrar.playToServer(RackRenamePayload.TYPE, RackRenamePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.logic.ServerRacks.handleRename(player, payload);
            }
        });
        // Een bewakingscamera: Save in zijn naamscherm (hoofdstuk 93).
        registrar.playToServer(CameraRenamePayload.TYPE, CameraRenamePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.CameraNames.handleRename(player, payload);
            }
        });
        // Welke camerabeelden er op je scherm staan (hoofdstuk 94): de server stuurt dan de wereld eromheen.
        registrar.playToServer(CameraWatchPayload.TYPE, CameraWatchPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.security.feed.FeedServer.handleWatch(player, payload);
            }
        });

        // Server -> speler. In 1.21.1 geef je de afhandeling hier meteen mee. We doen dat met
        // lambda's die pas op het moment van uitvoeren naar de client-code kijken; zo laadt een
        // server (die geen schermen heeft) die code nooit.
        registrar.playToClient(ImtMessagePayload.TYPE, ImtMessagePayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onMessage(payload, context));
        registrar.playToClient(OreScanPayload.TYPE, OreScanPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onOreScan(payload, context));
        registrar.playToClient(ImtStatusPayload.TYPE, ImtStatusPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onStatus(payload, context));
        registrar.playToClient(BeamEffectPayload.TYPE, BeamEffectPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onBeam(payload, context));
        registrar.playToClient(DroneCameraPayload.TYPE, DroneCameraPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onDroneCamera(payload, context));
        registrar.playToClient(PingMarkerPayload.TYPE, PingMarkerPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onPing(payload, context));
        registrar.playToClient(HackScreenPayload.TYPE, HackScreenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onHackScreen(payload, context));
        // De Security OS-desktop: openen/sluiten, en de momentopname van zijn toestand.
        registrar.playToClient(OsOpenPayload.TYPE, OsOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onOsOpen(payload, context));
        registrar.playToClient(OsSnapshotPayload.TYPE, OsSnapshotPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onOsSnapshot(payload, context));
        registrar.playToClient(OsLoginPromptPayload.TYPE, OsLoginPromptPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onOsLoginPrompt(payload, context));
        registrar.playToClient(PhonePromptPayload.TYPE, PhonePromptPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onPhonePrompt(payload, context));
        registrar.playToClient(UplinkReplyPayload.TYPE, UplinkReplyPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onUplinkReply(payload, context));
        registrar.playToClient(ComputerCodePromptPayload.TYPE, ComputerCodePromptPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onComputerCodePrompt(payload, context));
        registrar.playToClient(DomeOpenPayload.TYPE, DomeOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onDomeOpen(payload, context));
        registrar.playToClient(CabinetOpenPayload.TYPE, CabinetOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onCabinetOpen(payload, context));
        registrar.playToClient(CameraWallOpenPayload.TYPE, CameraWallOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onCameraWallOpen(payload, context));
        registrar.playToClient(SwitchOpenPayload.TYPE, SwitchOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onSwitchOpen(payload, context));
        registrar.playToClient(RouterOpenPayload.TYPE, RouterOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onRouterOpen(payload, context));
        registrar.playToClient(CableTrafficPayload.TYPE, CableTrafficPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onCableTraffic(payload, context));
        registrar.playToClient(HoloOpenPayload.TYPE, HoloOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onHoloOpen(payload, context));
        registrar.playToClient(LampOpenPayload.TYPE, LampOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onLampOpen(payload, context));
        registrar.playToClient(LaserOpenPayload.TYPE, LaserOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onLaserOpen(payload, context));
        registrar.playToClient(RobotOpenPayload.TYPE, RobotOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onRobotOpen(payload, context));
        registrar.playToClient(ConnectorOpenPayload.TYPE, ConnectorOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onConnectorOpen(payload, context));
        registrar.playToClient(SpawnBlockOpenPayload.TYPE, SpawnBlockOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onSpawnBlockOpen(payload, context));
        registrar.playToClient(TrainingOpenPayload.TYPE, TrainingOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onTrainingOpen(payload, context));
        registrar.playToClient(RcCarOpenPayload.TYPE, RcCarOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onRcCarOpen(payload, context));
        // Hoofdstuk 119: de RC programs op de server, voor de knop Program op het scherm van een RC Car.
        registrar.playToClient(RcCarProgramsPayload.TYPE, RcCarProgramsPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onRcCarPrograms(payload, context));
        // Hoofdstuk 141: de eigen code van een RC Car, om op de auto zelf te schrijven.
        registrar.playToClient(RcCarCodePayload.TYPE, RcCarCodePayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onRcCarCode(payload, context));
        registrar.playToClient(InputNameOpenPayload.TYPE, InputNameOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onInputNameOpen(payload, context));
        // Camerabeelden van overal (hoofdstuk 94): de wereld rond de camera's die je bekijkt, en wie daar rondloopt.
        registrar.playToClient(CameraWorldPayload.TYPE, CameraWorldPayload.STREAM_CODEC,
                (payload, context) -> com.senne.imttech.client.os.camera.FeedWorld.onWorld(payload));
        registrar.playToClient(CameraFeedPayload.TYPE, CameraFeedPayload.STREAM_CODEC,
                (payload, context) -> com.senne.imttech.client.os.camera.FeedWorld.onFeed(payload));
        // Het harnas: stuwraketten aan/uit. Beide kanten op: jouw spel zet ze aan, de server
        // zet ze uit (bijvoorbeeld als je energie op is).
        registrar.playBidirectional(SuitFlightPayload.TYPE, SuitFlightPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(
                        (payload, context) -> ClientPayloadHandlers.onSuitFlight(payload, context),
                        (payload, context) -> {
                            if (context.player() instanceof ServerPlayer player) {
                                ImtSuit.setEngaged(player, payload.engaged());
                            }
                        }));
        // De skills (hoofdstuk 52, stap 3): een punt uitgeven.
        registrar.playToServer(SkillLearnPayload.TYPE, SkillLearnPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.guns.GunSkillsServer.learn(player, payload.scope(), com.senne.imttech.guns.GunSkill.byId(payload.skill()));
            }
        });
        // De holster en de pouches (hoofdstuk 52, stap 2): een keuze uit het wiel, en een klik op een eigen vakje.
        registrar.playToServer(GearActionPayload.TYPE, GearActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                switch (payload.action()) {
                    case com.senne.imttech.guns.Gear.ACTION_DRAW_GUN -> com.senne.imttech.guns.Gear.drawGun(player);
                    case com.senne.imttech.guns.Gear.ACTION_DRAW_GRENADE -> com.senne.imttech.guns.Gear.drawGrenade(player, payload.arg());
                    case com.senne.imttech.guns.Gear.ACTION_HOLSTER -> com.senne.imttech.guns.Gear.holsterHand(player);
                    case com.senne.imttech.guns.Gear.ACTION_OPEN -> com.senne.imttech.guns.Gear.openPouch(player, payload.arg());
                    case com.senne.imttech.guns.Gear.ACTION_DRAW_SLING -> com.senne.imttech.guns.Gear.drawSling(player, payload.arg());
                    case com.senne.imttech.guns.Gear.ACTION_OPEN_BACKPACK -> com.senne.imttech.backpack.Backpacks.openWorn(player);
                    case com.senne.imttech.guns.Gear.ACTION_OPEN_MOLLE -> com.senne.imttech.backpack.Molle.openWornPouch(player, payload.arg());
                    case com.senne.imttech.guns.Gear.ACTION_USE_IFAK -> com.senne.imttech.backpack.Molle.useIfak(player, payload.arg() / 16, payload.arg() % 16);
                    // Hoofdstuk 100: de keycard aan je nek trekken (nog eens = terug aan je nek).
                    case com.senne.imttech.guns.Gear.ACTION_DRAW_KEYCARD -> com.senne.imttech.guns.NeckCard.draw(player);
                    // Hoofdstuk 109: het scherm van je vest (de plates, de magazijnen, de tekst op je rug).
                    case com.senne.imttech.guns.Gear.ACTION_OPEN_VEST -> com.senne.imttech.armor.Vests.openWorn(player);
                    default -> { }
                }
            }
        });
        registrar.playToServer(GearClickPayload.TYPE, GearClickPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.guns.Gear.click(player, payload.slot());
            }
        });
        // Hoofdstuk 70: sneak + linksklik op een Pegboard zet vast of los (of veegt een schaduw weg).
        registrar.playToServer(PegboardLockPayload.TYPE, PegboardLockPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.armory.PegboardBlock.handleLock(player, payload.pos(), payload.wall(), payload.u(), payload.v());
            }
        });
        // De vuurwapens (hoofdstuk 52): de trekker, en de handelingen (herladen, tap-rack...) met hun duur terug.
        registrar.playToServer(FirearmFirePayload.TYPE, FirearmFirePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.guns.Firearms.fire(player, payload.yaw(), payload.pitch(), payload.aiming());
            }
        });
        registrar.playBidirectional(FirearmActionPayload.TYPE, FirearmActionPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(
                        (payload, context) -> ClientPayloadHandlers.onFirearmAction(payload, context),
                        (payload, context) -> {
                            if (context.player() instanceof ServerPlayer player) {
                                com.senne.imttech.guns.Firearms.ActionKind[] kinds = com.senne.imttech.guns.Firearms.ActionKind.values();
                                if (payload.kind() >= 0 && payload.kind() < kinds.length) {
                                    com.senne.imttech.guns.Firearms.request(player, kinds[payload.kind()], payload.arg());
                                }
                            }
                        }));
        // De lasergeweren (hoofdstuk 35): jouw spel schiet en herlaadt; de server zegt als herladen niet kan.
        registrar.playToServer(GunFirePayload.TYPE, GunFirePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.weapons.LaserGuns.fire(player, payload.yaw(), payload.pitch(), payload.aiming());
            }
        });
        registrar.playBidirectional(GunReloadPayload.TYPE, GunReloadPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(
                        (payload, context) -> ClientPayloadHandlers.onGunReload(payload, context),
                        (payload, context) -> {
                            if (context.player() instanceof ServerPlayer player && payload.start()) {
                                com.senne.imttech.weapons.LaserGuns.startReload(player, payload.value());
                            }
                        }));
        // Het codepaneel heeft sinds hoofdstuk 163 geen eigen bericht meer: je klikt op de toetsen van het blok zelf (een
        // gewone rechtsklik op een blok), en welke toets het is, rekent de server uit (zie logic/CodePanelBlock).
        // Hoofdstuk 12: een hack met de Bypass Kit. De server opent het scherm en zegt hoe het afliep;
        // jouw spel stuurt het gekozen niveau, de stand van de stukjes, of dat het mislukte.
        registrar.playBidirectional(BypassPayload.TYPE, BypassPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(
                        (payload, context) -> ClientPayloadHandlers.onBypass(payload, context),
                        (payload, context) -> {
                            if (context.player() instanceof ServerPlayer player) {
                                com.senne.imttech.bypass.Bypass.handle(player, payload);
                            }
                        }));
        // Hoofdstuk 12: zakkenrollen. De server opent de zak en zegt hoe het afliep; jouw spel zegt
        // welke kaart je eruit trok, of dat de meter vol is.
        registrar.playBidirectional(PocketPayload.TYPE, PocketPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(
                        (payload, context) -> ClientPayloadHandlers.onPocket(payload, context),
                        (payload, context) -> {
                            if (context.player() instanceof ServerPlayer player) {
                                com.senne.imttech.pickpocket.Pickpocket.handle(player, payload);
                            }
                        }));
        // Fase 6: spionagedrone
        registrar.playToClient(SpyStatusPayload.TYPE, SpyStatusPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onSpyStatus(payload, context));
        registrar.playToClient(SpyReportPayload.TYPE, SpyReportPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onSpyReport(payload, context));
        // Fase 9: het scherm om een relais een naam te geven
        registrar.playToClient(RelayEditPayload.TYPE, RelayEditPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onRelayEdit(payload, context));
        // Het scherm van de relay emitter (13 oktober)
        registrar.playToClient(EmitterOpenPayload.TYPE, EmitterOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onEmitterOpen(payload, context));
        // Fase 12: illusies van cloakingdrones
        registrar.playToClient(IllusionScenePayload.TYPE, IllusionScenePayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onIllusionScene(payload, context));
        registrar.playToClient(IllusionAimPayload.TYPE, IllusionAimPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onIllusionAim(payload, context));
        // Fase 10: onderschept privébericht
        registrar.playToClient(HackMessagePayload.TYPE, HackMessagePayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onHackMessage(payload, context));
        // Harnas: straalvlammen onder de laarzen van wie vliegt
        registrar.playToClient(ThrusterPayload.TYPE, ThrusterPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onThruster(payload, context));
        // Hoofdstuk 10 en 35: een Remote Frag op je zone (de rode markering aan of uit)
        registrar.playToClient(ChargeAlertPayload.TYPE, ChargeAlertPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onChargeAlert(payload, context));
        // Hoofdstuk 10: de zones die jij mag zien (jouw eigen zones en die van je vrienden)
        registrar.playToClient(ZoneSyncPayload.TYPE, ZoneSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onZoneSync(payload, context));
        // Hoofdstuk 116: de pings van de Autoscan (waar je kamers openliggen)
        registrar.playToClient(ZoneScanMarksPayload.TYPE, ZoneScanMarksPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onZoneScanMarks(payload, context));
        // Hoofdstuk 99: van wie je de naam niet ziet (ze staan in een zone waar jij niet mag bouwen).
        registrar.playToClient(HiddenNamesPayload.TYPE, HiddenNamesPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onHiddenNames(payload, context));
        // Hoofdstuk 44: de verstevigde blokken in je buurt (met de Block Reinforcer in je hand)
        registrar.playToClient(ReinforcedBlocksPayload.TYPE, ReinforcedBlocksPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onReinforcedBlocks(payload, context));
        // Hoofdstuk 47: het scherm van de Power Battery (openen, en elke seconde nieuwe cijfers).
        registrar.playToClient(BatteryStatsPayload.TYPE, BatteryStatsPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onBatteryStats(payload, context));
        registrar.playToServer(BatteryRequestPayload.TYPE, BatteryRequestPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.battery.Batteries.refresh(player, payload.pos());
            }
        });
        // Hoofdstuk 177: de powerbank in je bril steken (het scherm openen, en de draad insteken of eruit halen).
        registrar.playToClient(PowerBankOpenPayload.TYPE, PowerBankOpenPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onPowerBankOpen(payload, context));
        registrar.playToServer(PowerBankPlugPayload.TYPE, PowerBankPlugPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.weapons.PowerBankItem.plug(player, payload.slot(), payload.plugged());
            }
        });
        // Hoofdstuk 66: zo wil deze speler grote getallen zien (5 000, 5.000, 5k...), ook in meldingen van de server.
        registrar.playToServer(NumberStylePayload.TYPE, NumberStylePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.senne.imttech.config.NumberStyle.remember(player, payload.style());
            }
        });
        // Een EMP-granaat ging af (hoofdstuk 35): de bol van licht.
        registrar.playToClient(EmpBlastPayload.TYPE, EmpBlastPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onEmpBlast(payload, context));
        // De lasergeweren (hoofdstuk 35): de laserbouten van een schot.
        registrar.playToClient(GunShotPayload.TYPE, GunShotPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onGunShot(payload, context));
        // Een flashbang verblindt je (hoofdstuk 35): het witte scherm en de piep.
        registrar.playToClient(FlashPayload.TYPE, FlashPayload.STREAM_CODEC,
                (payload, context) -> ClientPayloadHandlers.onFlash(payload, context));
    }

    /**
     * Stuurt een bericht naar één speler, maar alleen als die het kan ontvangen.
     * (Nep-spelers van andere mods of van tests hebben onze kanalen niet; zonder deze
     * controle zou de server crashen.)
     */
    public static void sendTo(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload) && encodes(player, payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    /** Berichten waarvan we al eens in het logboek schreven dat ze niet in te pakken waren (één keer per soort is genoeg). */
    private static final java.util.Set<net.minecraft.resources.ResourceLocation> UNSENDABLE =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Hoofdstuk 134: kan dit bericht ingepakt worden? We proberen het hier eerst. Het echte inpakken gebeurt pas later, op de
     * netwerkdraad, en daar gooit een fout (een lijst langer dan in het bericht past, een te lange tekst) de speler meteen van de
     * server. Zonder reden in zijn spel: hij ziet alleen "Connection reset". Nu slaan we zo'n bericht over en schrijven we in het
     * logboek welk bericht het was; de speler blijft gewoon in het spel. Public voor de tests.
     */
    @SuppressWarnings("unchecked")
    public static boolean encodes(ServerPlayer player, CustomPacketPayload payload) {
        net.minecraft.network.codec.StreamCodec<? super net.minecraft.network.FriendlyByteBuf, ? extends CustomPacketPayload> codec;
        try {
            codec = net.neoforged.neoforge.network.registration.NetworkRegistry.getCodec(payload.type().id(),
                    net.minecraft.network.ConnectionProtocol.PLAY, net.minecraft.network.protocol.PacketFlow.CLIENTBOUND);
        } catch (RuntimeException e) {
            return true; // niet na te kijken: gewoon versturen, zoals vroeger
        }
        if (codec == null) {
            return true;
        }
        net.minecraft.network.RegistryFriendlyByteBuf buffer = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), player.registryAccess(),
                player.connection != null ? player.connection.getConnectionType()
                        : net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try {
            ((net.minecraft.network.codec.StreamCodec<net.minecraft.network.FriendlyByteBuf, CustomPacketPayload>) codec)
                    .encode(buffer, payload);
            return true;
        } catch (RuntimeException e) {
            if (UNSENDABLE.add(payload.type().id())) {
                com.senne.imttech.ImtTech.LOGGER.error("Did not send {} to {}: it cannot be encoded (it would have kicked the player)",
                        payload.type().id(), player.getGameProfile().getName(), e);
            } else {
                com.senne.imttech.ImtTech.LOGGER.debug("Did not send {} to {}: {}", payload.type().id(),
                        player.getGameProfile().getName(), e.toString());
            }
            return false;
        } finally {
            buffer.release();
        }
    }

    /** Stuurt een bericht naar alle spelers binnen een straal rond een punt. */
    public static void sendNear(ServerLevel level, Vec3 pos, double radius, CustomPacketPayload payload) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos) <= radius * radius) {
                sendTo(player, payload);
            }
        }
    }
}
