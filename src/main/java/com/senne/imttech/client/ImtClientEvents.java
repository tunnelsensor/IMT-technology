package com.senne.imttech.client;

import com.senne.imttech.client.voice.VoiceControl;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.drone.DroneEntity;
import com.senne.imttech.imt.ImtAction;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtFeature;
import com.senne.imttech.network.ImtActionPayload;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.network.MarkTargetPayload;
import com.senne.imttech.network.PingPayload;
import com.senne.imttech.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Alles wat elke tick of elke frame aan de speler-kant gebeurt: toetsen afhandelen,
 * het doelwit zoeken, vijanden in de buurt verzamelen en inzoomen.
 */
public final class ImtClientEvents {
    private ImtClientEvents() {}

    // ---------------------------------------------------------------- Elke tick

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        ItemStack glasses = ImtData.getWornGlasses(player);
        boolean wasWearing = ImtClientState.wearing;
        ImtClientState.wearing = !glasses.isEmpty();
        ImtClientState.authorized = ImtClientState.wearing && ImtData.isAuthorized(glasses, player);
        boolean charging = ImtClientState.authorized && com.senne.imttech.weapons.PowerBankItem.charging(player); // hoofdstuk 177
        ImtClientState.operational = ImtClientState.authorized && ImtData.getEnergy(glasses) > 0 && !charging
                && !com.senne.imttech.weapons.Emp.isJammed(player);
        trackBattery(ImtClientState.authorized && ImtData.getEnergy(glasses) <= 0, charging, wasWearing);
        // Hoofdstuk 139: meten wat er echt uit de batterij gaat (ook het vliegen), voor de tijd op het tabblad Systemen.
        com.senne.imttech.client.hud.PowerReadout.tick(glasses, mc.isPaused());

        if (ImtClientState.wearing && !wasWearing) {
            ImtClientState.bootPending = true;
        } else if (!ImtClientState.wearing && wasWearing) {
            ImtClientState.bootPending = false;
            ImtClientState.bootGreeting = null;
        }
        // De opstart-animatie pas laten beginnen als je de wereld ziet. Bij het inloggen staat er
        // eerst nog een laadscherm; begon hij toen al, dan zag je hem niet en zei I.M.T haar
        // welkomstzin nog voor je in de wereld was (en daarna nog een keer).
        if (ImtClientState.bootPending && !(mc.screen instanceof ReceivingLevelScreen)) {
            ImtClientState.bootPending = false;
            ImtClientState.bootStartMillis = Util.getMillis();
            ImtClientState.bootGreetingSaid = false;
        }

        ImtClientState.loadMenuTab();
        // Hang je onder een transportdrone? (Dan tonen we de vliegtips in de HUD.)
        ImtClientState.flying = player.getVehicle() instanceof DroneEntity drone && drone.isTransport();
        DroneCamera.tick(mc);
        // Zelf vliegen: de server weet pas welke kant je op wil als jouw spel het doorstuurt.
        // (Kijk je door een drone-camera, dan doet DroneCamera.tick dat al.)
        if (ImtClientState.flying && !DroneCamera.isActive()) {
            DroneCamera.sendControls(mc, player);
        }
        handleKeys(mc);
        LaserCannonControl.tick(mc);
        VoiceControl.tick(mc);
        ImtClientState.pings.removeIf(ping -> Util.getMillis() > ping.endMillis());

        boolean inGame = mc.screen == null;
        ImtClientState.zooming = ImtClientState.operational && inGame && ImtKeys.ZOOM.isDown();

        // Waar kijk je naar? (voor markeren en de doelwit-analyse)
        ImtClientState.lookTarget = ImtClientState.operational ? findTarget(player) : null;
        // Hoofdstuk 106: de doelwit-analyse en de dreigingsscan rekenen op je datacenter. Heb je er geen (of draait het
        // niet), dan tonen ze niets, ook al staan ze aan.
        ImtClientState.target = ImtData.isEnabled(glasses, ImtFeature.TARGET_ANALYSIS) && ImtClientState.datacenterWorks()
                ? ImtClientState.lookTarget : null;

        // Wie valt je aan? Dat weet alleen de server (welk doelwit een wezen heeft, ziet jouw
        // spel niet), dus die stuurt de nummers door; wij zoeken ze hier op.
        if (ImtClientState.operational && ImtData.isEnabled(glasses, ImtFeature.THREAT_SCAN)
                && ImtClientState.datacenterWorks()) {
            ImtClientState.threatRadius = ImtData.getThreatRadius(glasses);
            List<Entity> threats = new ArrayList<>();
            for (int id : ImtClientState.threatIds) {
                Entity entity = mc.level.getEntity(id);
                if (entity != null && entity.isAlive()) {
                    threats.add(entity);
                }
            }
            threats.sort((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player)));
            ImtClientState.threats = threats;
        } else {
            ImtClientState.threats = List.of();
        }
    }

    /** Hoor je haar niet (stem uit of niet geïnstalleerd), dan staat haar laatste zin zo lang (ms) in beeld. */
    private static final long LAST_WORDS_READ_MILLIS = 2500;
    /** Langer dan dit (ms) wachten we nooit op haar laatste zin (bv. als haar stem vastloopt). */
    private static final long LAST_WORDS_MAX_MILLIS = 10000;

    /**
     * Hoofdstuk 96 (jouw wens: "zorg dat als power van de bril op is echt de hele HUD weg is en er niets meer gezegd word, G
     * werkt dan ook niet meer"): houdt bij of je bril leeg is.
     * <ul>
     *   <li><b>Loopt hij leeg terwijl je hem draagt</b>: eerst haar laatste zin, "Battery depleted. Recharge me at a Charging
     *       Station." (wat ze nog aan het zeggen was, breekt ze af). Zolang staat de HUD nog, met de rode rand van een lege bril
     *       en de zin als melding. Pas als die zin gedaan is, het uitvalbeeld (ShutdownOverlay) met een zacht
     *       uitschakelgeluid (hoofdstuk 102, jouw wens: "als die zin gedaan is mag het uitgaan animatie maar gebeuren").
     *       Daarna niets meer. De toetsen van de bril doen al vanaf het begin van de zin niets meer.</li>
     *   <li><b>Zet je een lege bril op</b>: niets, ook geen opstart-animatie (mijn invulling: hij is gewoon uit).</li>
     *   <li><b>Krijgt hij weer stroom terwijl je hem draagt</b>: hij start opnieuw op, zoals na een EMP (zonder welkomstzin).</li>
     * </ul>
     *
     * @param dead       je eigen bril, met een lege batterij
     * @param wasWearing droeg je hem de tick hiervoor al?
     */
    private static void trackBattery(boolean dead, boolean charging, boolean wasWearing) {
        long now = Util.getMillis();
        // Hoofdstuk 177: aan een powerbank laden = de bril is uit, zonder laatste zin of uitvalbeeld.
        if (charging && !dead) {
            if (!ImtClientState.batteryDead) {
                ImtClientState.NOTIFICATIONS.clear();
                Minecraft mc = Minecraft.getInstance();
                if (wasWearing && isGlassesScreen(mc.screen)) {
                    mc.setScreen(null);
                }
            }
            ImtClientState.lastWordsStartMillis = 0;
            ImtClientState.shutdownStartMillis = 0;
            ImtClientState.batteryDead = true;
            return;
        }
        if (dead && !ImtClientState.batteryDead) {
            ImtClientState.NOTIFICATIONS.clear();
            ImtClientState.shutdownStartMillis = 0;
            if (wasWearing) {
                // Stond het G-menu of een scherm van de bril open? Dat gaat dicht: de bril is uit.
                Minecraft mc = Minecraft.getInstance();
                if (isGlassesScreen(mc.screen)) {
                    mc.setScreen(null);
                }
                // De laatste zin, NET voordat de bril "dood" telt: daarna zegt ImtSpeech niets meer. Ook als melding in
                // beeld (zoals elke melding: met "Voice text" uit alleen als je haar niet hoort).
                Component lastWords = Component.translatable("imt.imttech.msg.battery_empty");
                com.senne.imttech.client.voice.ImtSpeech.stopSpeaking();
                ImtClientState.lastWordsNumber = com.senne.imttech.client.voice.ImtSpeech.say(lastWords,
                        ImtMessagePayload.Level.ALERT);
                if (ImtClientConfig.voiceTextInHud() || ImtClientState.lastWordsNumber == 0) {
                    ImtClientState.NOTIFICATIONS.add(new ImtClientState.Notification(lastWords,
                            ImtMessagePayload.Level.ALERT, now));
                }
                ImtClientState.lastWordsStartMillis = now;
            }
        } else if (!dead && ImtClientState.batteryDead && ImtClientState.wearing && wasWearing) {
            ImtClientState.bootStartMillis = now;
            ImtClientState.bootGreetingSaid = true;
        }
        if (!dead) {
            ImtClientState.lastWordsStartMillis = 0; // afgezet of weer stroom: geen uitvalbeeld meer
        }
        ImtClientState.batteryDead = dead;

        // Haar laatste zin is gedaan: nu pas valt de bril uit.
        if (ImtClientState.lastWordsStartMillis > 0) {
            long waited = now - ImtClientState.lastWordsStartMillis;
            boolean done = ImtClientState.lastWordsNumber == 0
                    ? waited >= LAST_WORDS_READ_MILLIS
                    : com.senne.imttech.client.voice.ImtSpeech.isFinished(ImtClientState.lastWordsNumber)
                            || waited >= LAST_WORDS_MAX_MILLIS;
            if (done) {
                ImtClientState.lastWordsStartMillis = 0;
                ImtClientState.NOTIFICATIONS.clear();
                ImtClientState.shutdownStartMillis = now;
                playUi(ModSounds.IMT_SHUTDOWN.get(), 1.0f);
            }
        }
    }

    /** Het G-menu, of een scherm dat je uit het G-menu (of met een toets van de bril) opent. */
    private static boolean isGlassesScreen(@org.jetbrains.annotations.Nullable net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof ImtMenuScreen || screen instanceof NavigationScreen || screen instanceof CommsScreen
                || screen instanceof RelayListScreen || screen instanceof RelayEditScreen || screen instanceof ArsenalScreen
                || screen instanceof SatelliteScreen || screen instanceof MusicScreen || screen instanceof BrainScreen
                || screen instanceof SpyReportScreen || screen instanceof WaypointEditScreen
                || screen instanceof com.senne.imttech.client.voice.VoiceCommandsScreen;
    }

    /**
     * P is in gewoon Minecraft "sociale interacties" (op een server opent dat een scherm). Draag
     * je een werkende bril en zit het bombardement op dezelfde toets, dan is P van I.M.T:
     * dan slikken we de klik van Minecraft in, vóór Minecraft hem zelf verwerkt (deze "Pre"-tick
     * komt eerder dan de toetsen van Minecraft).
     *
     * Hetzelfde voor L: in gewoon Minecraft de Advancements, bij ons (als je hem daar zelf op zet; tot 2026-11-10 de
     * standaard) één drone sturen. Zonder dit opende L allebei tegelijk (NeoForge laat elke binding op een toets afgaan).
     */
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        // Eén keer: de toetsen van vóór 2026-11-10 omzetten (snelacties zonder toets, rugzak op B).
        ImtKeys.migrateOnce();
        Minecraft mc = Minecraft.getInstance();
        if (ImtClientState.operational && mc.screen == null) {
            swallowVanilla(ImtKeys.SATELLITE_BOMBARDMENT, mc.options.keySocialInteractions);
            swallowVanilla(ImtKeys.DRONE_STRIKE, mc.options.keyAdvancements);
        }
    }

    /** Zit onze toets op dezelfde toets als die van Minecraft, dan gooien we de klik van Minecraft weg. */
    private static void swallowVanilla(net.minecraft.client.KeyMapping ours, net.minecraft.client.KeyMapping vanilla) {
        // Sinds 2026-11-10 staan deze standaard op geen toets: dan is er niets om in te slikken.
        if (!ours.isUnbound() && ours.getKey().equals(vanilla.getKey())) {
            while (vanilla.consumeClick()) {
                // de klik weggooien
            }
        }
    }

    /** De toetsen van de bril (hoofdstuk 96: met een lege batterij doen ze allemaal niets). */
    private static final net.minecraft.client.KeyMapping[] GLASSES_KEYS = {
            ImtKeys.MENU, ImtKeys.NIGHT_VISION, ImtKeys.ORE_SCAN, ImtKeys.THREAT_SCAN, ImtKeys.MARK_TARGET,
            ImtKeys.LAUNCH_DRONES, ImtKeys.DRONE_STRIKE, ImtKeys.SPY_DRONE, ImtKeys.STAND_DOWN, ImtKeys.SATELLITE,
            ImtKeys.SATELLITE_BOMBARDMENT, ImtKeys.SATELLITE_SWEEP, ImtKeys.DRONE_CAMERA, ImtKeys.PING, ImtKeys.NAVIGATION,
            ImtKeys.COMMS, ImtKeys.REDSTONE, ImtKeys.HACK, ImtKeys.LASER_CANNON, ImtKeys.ROCKETS, ImtKeys.CABLE_XRAY,
            ImtKeys.ZONE_BORDER, ImtKeys.COORDINATES};

    private static void handleKeys(Minecraft mc) {
        // Hoofdstuk 96: een lege bril is uit. Geen enkele toets van de bril doet nog iets (G ook niet), zonder geluid; we
        // gooien de klikken weg, anders gingen ze allemaal tegelijk af zodra de bril weer stroom heeft. De skilltree (F6)
        // hoort bij je wapens, niet bij de bril: die werkt gewoon.
        if (ImtClientState.batteryDead) {
            for (net.minecraft.client.KeyMapping key : GLASSES_KEYS) {
                while (key.consumeClick()) {
                    // weggooien
                }
            }
            while (ImtKeys.SKILL_TREE.consumeClick()) {
                mc.setScreen(new com.senne.imttech.client.guns.SkillTreeScreen());
            }
            return;
        }
        // consumeClick() geeft true voor elke keer dat de toets is ingedrukt.
        while (ImtKeys.MENU.consumeClick()) {
            // Het ronde menu in het midden; de HUD links verdwijnt zolang het open is (zie ImtMenuScreen).
            openIfAuthorized(mc, new ImtMenuScreen());
        }
        while (ImtKeys.NIGHT_VISION.consumeClick()) {
            sendAction(ImtAction.TOGGLE_NIGHT_VISION);
        }
        while (ImtKeys.ORE_SCAN.consumeClick()) {
            sendAction(ImtAction.ORE_SCAN);
        }
        // Met een lasergeweer in je hand (hoofdstuk 35) zijn R en H van het geweer (herladen en bekijken): dan niet ook
        // nog de dreigingsscan of een markering.
        boolean gun = com.senne.imttech.client.weapons.GunControl.held() != null
                || com.senne.imttech.client.guns.FirearmControl.held() != null
                || com.senne.imttech.client.guns.FirearmControl.heldMagazine();
        while (ImtKeys.THREAT_SCAN.consumeClick()) {
            if (!gun || !ImtKeys.THREAT_SCAN.same(ImtKeys.GUN_INSPECT)) {
                sendAction(ImtAction.TOGGLE_THREAT_SCAN);
            }
        }
        while (ImtKeys.MARK_TARGET.consumeClick()) {
            if (!gun || !ImtKeys.MARK_TARGET.same(ImtKeys.GUN_RELOAD)) {
                markLookTarget();
            }
        }
        while (ImtKeys.LAUNCH_DRONES.consumeClick()) {
            sendAction(ImtAction.LAUNCH_DRONES);
        }
        while (ImtKeys.DRONE_STRIKE.consumeClick()) {
            sendAction(ImtAction.DRONE_STRIKE);
        }
        while (ImtKeys.SPY_DRONE.consumeClick()) {
            sendAction(ImtAction.SPY_DRONE);
        }
        while (ImtKeys.STAND_DOWN.consumeClick()) {
            sendAction(ImtAction.STAND_DOWN);
        }
        while (ImtKeys.SATELLITE.consumeClick()) {
            sendAction(ImtAction.STRIKE_PRECISION);
        }
        while (ImtKeys.SATELLITE_BOMBARDMENT.consumeClick()) {
            sendAction(ImtAction.STRIKE_BOMBARDMENT);
        }
        while (ImtKeys.SATELLITE_SWEEP.consumeClick()) {
            sendAction(ImtAction.STRIKE_SWEEP);
        }
        while (ImtKeys.DRONE_CAMERA.consumeClick()) {
            sendAction(ImtAction.DRONE_CAMERA);
        }
        while (ImtKeys.PING.consumeClick()) {
            // Met een pistool, magazijn of lasergeweer (hoofdstuk 57) in je hand is U de unload (hoofdstuk 54), niet de ping.
            boolean firearm = com.senne.imttech.client.guns.FirearmControl.held() != null
                    || com.senne.imttech.client.guns.FirearmControl.heldMagazine()
                    || com.senne.imttech.client.weapons.GunControl.held() != null;
            if (!firearm || !ImtKeys.PING.same(ImtKeys.GUN_UNLOAD)) {
                placePing();
            }
        }
        while (ImtKeys.NAVIGATION.consumeClick()) {
            openIfAuthorized(mc, new NavigationScreen());
        }
        while (ImtKeys.COMMS.consumeClick()) {
            openIfAuthorized(mc, new CommsScreen());
        }
        while (ImtKeys.REDSTONE.consumeClick()) {
            openIfAuthorized(mc, new RelayListScreen());
        }
        while (ImtKeys.SKILL_TREE.consumeClick()) {
            mc.setScreen(new com.senne.imttech.client.guns.SkillTreeScreen());
        }
        while (ImtKeys.HACK.consumeClick()) {
            sendAction(ImtAction.HACK_PLAYER);
        }
        while (ImtKeys.LASER_CANNON.consumeClick()) {
            // Aan of uit; vuren doe je daarna met de aanvalsknop (zie LaserCannonControl).
            LaserCannonControl.toggle();
        }
        while (ImtKeys.ROCKETS.consumeClick()) {
            sendAction(ImtAction.ROCKETS);
        }
        while (ImtKeys.CABLE_XRAY.consumeClick()) {
            toggleCableXray();
        }
        while (ImtKeys.ZONE_BORDER.consumeClick()) {
            toggleZoneBorder();
        }
        while (ImtKeys.COORDINATES.consumeClick()) {
            toggleCoordinates();
        }
    }

    /** Je coördinaten rechtsboven in de bril aan of uit (G > Navigation > Coordinates of de eigen toets, hoofdstuk 82). */
    public static void toggleCoordinates() {
        toggleSetting(ImtClientConfig.COORDINATES, "screen.imttech.menu.coordinates");
    }

    /**
     * De rand van zones aan of uit (G > Information of de eigen toets). Je ziet de rand alleen door je
     * bril, dus zoals de kabel-xray alleen met jouw eigen bril op; I.M.T meldt het.
     */
    public static void toggleZoneBorder() {
        if (!ImtClientState.authorized) {
            return;
        }
        boolean on = ImtClientConfig.toggleZoneBorder();
        String key = on ? "imt.imttech.msg.feature_on" : "imt.imttech.msg.feature_off";
        ImtClientState.addNotification(Component.translatable(key, Component.translatable("screen.imttech.menu.zone_border")),
                ImtMessagePayload.Level.INFO);
    }

    /**
     * Kabel-xray aan of uit (via G > Information of de eigen toets). Alleen met jouw eigen bril op;
     * I.M.T meldt het net zoals bij de andere functies ("Cable X-ray enabled.").
     */
    public static void toggleCableXray() {
        if (!ImtClientState.authorized) {
            return;
        }
        boolean on = ImtClientConfig.toggleCableXray();
        String key = on ? "imt.imttech.msg.feature_on" : "imt.imttech.msg.feature_off";
        ImtClientState.addNotification(Component.translatable(key, Component.translatable("screen.imttech.menu.cable_xray")),
                ImtMessagePayload.Level.INFO);
    }

    /** De signalen over de kabels aan of uit (G > Information > Cable signals, hoofdstuk 38). */
    public static void toggleCableSignals() {
        toggleSetting(ImtClientConfig.CABLE_SIGNALS, "screen.imttech.menu.cable_signals");
    }

    /** De stroom die je over de kabels ziet lopen aan of uit (G > Information > Power flow, hoofdstuk 38). */
    public static void togglePowerFlow() {
        toggleSetting(ImtClientConfig.POWER_FLOW, "screen.imttech.menu.power_flow");
    }

    /**
     * De volgende stijl voor grote getallen (G > Information > Numbers, hoofdstuk 66): 5000, 5 000, 5.000, 5,000, 5k. Het menu
     * gaat dicht als je kiest, dus I.M.T zegt hoe ze er nu uitzien.
     */
    public static void nextNumberStyle() {
        ImtClientConfig.setNumberStyle(com.senne.imttech.config.NumberStyle.local().next());
        ImtClientState.addNotification(Component.translatable("imt.imttech.msg.numbers",
                com.senne.imttech.config.NumberStyle.local().example()), ImtMessagePayload.Level.INFO);
    }

    /** Zet een instelling van je eigen spel om; I.M.T meldt het, net als bij de kabel-xray. */
    private static void toggleSetting(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue value, String name) {
        if (!ImtClientState.authorized) {
            return;
        }
        boolean on = ImtClientConfig.toggle(value);
        ImtClientState.addNotification(Component.translatable(on ? "imt.imttech.msg.feature_on" : "imt.imttech.msg.feature_off",
                Component.translatable(name)), ImtMessagePayload.Level.INFO);
    }

    /** Opent een I.M.T-scherm, maar alleen als je de bril draagt en de eigenaar bent. */
    public static void openIfAuthorized(Minecraft mc, net.minecraft.client.gui.screens.Screen screen) {
        // Hoofdstuk 96: een lege bril opent niets (en maakt geen geluid).
        if (!ImtClientState.wearing || mc.screen != null || ImtClientState.batteryDead) {
            return;
        }
        if (ImtClientState.authorized) {
            playUi(ModSounds.IMT_MENU_OPEN.get(), 1.6f);
            mc.setScreen(screen);
        } else {
            playUi(ModSounds.IMT_DENIED.get(), 1.0f);
        }
    }

    /** Plaatst een ping op de plek (of het wezen) waar je naar kijkt. */
    public static void placePing() {
        if (!ImtClientState.operational) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Entity viewer = viewer(mc);
        Vec3 eye = viewer.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0f);
        double range = ImtConfig.Comms.PING_PLACE_RANGE;
        Vec3 end = eye.add(look.scale(range));
        HitResult blockHit = viewer.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, viewer));

        Vec3 target = null;
        LivingEntity entity = ImtClientState.lookTarget;
        if (entity != null) {
            target = new Vec3(entity.getX(), entity.getBoundingBox().maxY, entity.getZ());
        } else if (blockHit.getType() != HitResult.Type.MISS) {
            target = blockHit.getLocation();
        }
        if (target == null) {
            ImtClientState.addNotification(Component.translatable("imt.imttech.msg.no_ping_target"), ImtMessagePayload.Level.WARNING);
            playUi(ModSounds.IMT_ALERT.get(), 1.2f);
            return;
        }
        PacketDistributor.sendToServer(new PingPayload(target));
    }

    /** Waar "kijk" je vandaan: je eigen ogen, of de camera van je verkenningsdrone. */
    private static Entity viewer(Minecraft mc) {
        Entity drone = DroneCamera.drone();
        return drone != null ? drone : mc.player;
    }

    /** Markeert het wezen waar je naar kijkt (of haalt de markering weg). */
    public static void markLookTarget() {
        if (!ImtClientState.operational) {
            return;
        }
        LivingEntity target = ImtClientState.lookTarget;
        if (target == null) {
            ImtClientState.addNotification(Component.translatable("imt.imttech.msg.no_target_in_sight"), ImtMessagePayload.Level.WARNING);
            playUi(ModSounds.IMT_ALERT.get(), 1.2f);
            return;
        }
        PacketDistributor.sendToServer(new MarkTargetPayload(target.getId()));
    }

    /** Vraagt de server om een actie uit te voeren (alleen als je de bril draagt). */
    public static void sendAction(ImtAction action) {
        // Hoofdstuk 96: een lege bril doet niets. Alleen "het brein is klaar met nadenken" gaat nog naar de server, zodat je
        // datacenter niet blijft rekenen.
        if (ImtClientState.wearing && (!ImtClientState.batteryDead || action == ImtAction.BRAIN_DONE)) {
            PacketDistributor.sendToServer(new ImtActionPayload(action.ordinal()));
        }
    }

    public static void playUi(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.6f));
    }

    /**
     * Zoekt het levende wezen waar je naar kijkt, tot TARGET_RANGE blokken ver (niet door muren).
     * Kijk je door de drone-camera, dan zoeken we vanaf de drone.
     */
    private static LivingEntity findTarget(LocalPlayer player) {
        Entity viewer = viewer(Minecraft.getInstance());
        double range = ImtConfig.Glasses.TARGET_RANGE;
        Vec3 eye = viewer.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        Vec3 end = eye.add(look.scale(range));

        // Eerst kijken of er een blok in de weg zit.
        HitResult blockHit = viewer.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        if (blockHit.getType() != HitResult.Type.MISS) {
            range = blockHit.getLocation().distanceTo(eye);
            end = eye.add(look.scale(range));
        }

        AABB searchBox = viewer.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(viewer, eye, end, searchBox,
                e -> e instanceof LivingEntity && e != player && !(e instanceof DroneEntity) && !e.isSpectator() && e.isPickable(),
                range * range);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    // ---------------------------------------------------------------- Zoom

    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        // Snel vliegen met het harnas maakt het beeld iets breder: zo voel je de snelheid.
        event.setFOV(event.getFOV() * SuitFlight.fovFactor((float) event.getPartialTick()));
        // Onthouden voor de HUD-markeringen (zie WorldProjection).
        ImtClientState.fieldOfView = event.getFOV();
        if (ImtClientState.zooming) {
            // Terwijl de satelliet oplaadt zoom je twee keer zo ver in: zo kun je van heel
            // ver precies zien waar hij inslaat.
            float factor = ImtClientState.strikeTarget != null ? ImtConfig.Glasses.ZOOM_FACTOR * 2 : ImtConfig.Glasses.ZOOM_FACTOR;
            event.setFOV(event.getFOV() / factor);
            ImtClientState.fieldOfView = event.getFOV();
        }
    }

    /** Muis minder gevoelig maken tijdens inzoomen, anders schiet je alle kanten op. */
    public static void onPlayerTurn(CalculatePlayerTurnEvent event) {
        if (ImtClientState.zooming) {
            event.setMouseSensitivity(event.getMouseSensitivity() / 2.5);
        }
    }

    // In Minecraft 1.21.1 kunnen we wezens niet zelf een gekleurde omlijning geven zoals in
    // nieuwere versies. In plaats daarvan tekent de HUD markeringen op je scherm (ook door
    // muren heen): zie hud/ThreatMarkerWidget en hud/MarkedTargetsWidget.

    // ---------------------------------------------------------------- Wereld verlaten

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        DroneCamera.exit();
        com.senne.imttech.client.hud.PowerReadout.forget();
        LaserCannonControl.reset();
        SuitFlight.reset();
        com.senne.imttech.client.suit.SuitEffects.clear();
        com.senne.imttech.client.weapons.EmpEffects.clear();
        com.senne.imttech.client.weapons.SmokeView.clear();
        com.senne.imttech.client.weapons.FlashOverlay.clear();
        com.senne.imttech.client.weapons.GunControl.reset();
        com.senne.imttech.client.guns.FirearmControl.reset();
        com.senne.imttech.client.weapons.GunEffects.clear();
        com.senne.imttech.client.suit.LaserCannonHand.reset();
        com.senne.imttech.client.illusion.IllusionRenderer.clear();
        com.senne.imttech.client.shield.RayshieldHum.clear();
        com.senne.imttech.client.robot.RobotChargeHum.clear();
        com.senne.imttech.client.robot.DroneRotorSound.clear();
        ImtClientState.reset();
    }
}
