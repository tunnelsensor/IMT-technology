package com.senne.imttech.client;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.client.hud.PowerReadout;
import com.mojang.blaze3d.platform.InputConstants;
import com.senne.imttech.client.voice.VoiceCommandsScreen;
import com.senne.imttech.client.voice.VoiceControl;
import com.senne.imttech.client.voice.VoiceFeature;
import com.senne.imttech.client.voice.VoiceInstaller;
import com.senne.imttech.config.Numbers;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtAction;
import com.senne.imttech.imt.ImtCooldown;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtFeature;
import com.senne.imttech.imt.ImtOwner;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.satellite.SatelliteMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.Util;
import net.minecraft.world.item.ItemStack;

/**
 * Het ronde I.M.T-menu (toets G), in het midden van je scherm.
 *
 * Het menu is opgedeeld in tabbladen (zie MenuTab: Combat, Satellite & Arsenal, Drones, ...). Met het
 * scrollwiel draai je naar het volgende tabblad; in het midden van de cirkel zie je op welk
 * tabblad je zit. Zolang het menu open is, verdwijnt de HUD links (en het kompas en de
 * meldingen), zodat niets de cirkel in de weg zit (zie ImtHud).
 *
 * Bediening:
 * - G ingedrukt houden, scrollen naar het juiste tabblad, muis naar een optie, G loslaten
 * - of: kort op G tikken (het menu blijft open), scrollen en op een optie klikken
 * - pijltjes links/rechts of de cijfers 1-9 en 0 wisselen ook van tabblad
 * - sluiten: Esc, nog eens G, of in het midden klikken
 */
public class ImtMenuScreen extends Screen {
    private static final int BOX_W = 88;
    private static final int BOX_H = 26;
    /** Binnen deze afstand van het midden is niets geselecteerd. */
    private static final int DEAD_ZONE = 18;
    /** Zo lang (ms) moet je G vasthouden voordat loslaten meteen kiest. Korter = tikken = menu blijft open. */
    private static final long HOLD_MILLIS = 250;
    /** Hoe lang (ms) het draai-effect duurt als je van tabblad wisselt. */
    private static final long TURN_MILLIS = 180;
    private static final int GREY = 0x8A9BA0;

    /**
     * Eén optie in de cirkel.
     *
     * @param function welke functie van de bril dit is: een ImtAction, of een MenuOption voor wat alleen in je eigen spel
     *                 gebeurt. Het menu doet er zelf niets mee; het dwingt je bij een nieuwe optie te zeggen wat ze is,
     *                 en VoiceCoverage moet voor elke functie een stemcommando noemen (hoofdstuk 140: "elke brilfunctie
     *                 heeft een stemcommando")
     * @param label    de naam
     * @param status   wat eronder staat (AAN/UIT, kosten, wachttijd...)
     * @param choose   wat er gebeurt als je hem kiest (nadat het menu gesloten is)
     */
    private record Option(Enum<?> function, Component label, Function<ItemStack, Status> status, Runnable choose) {}

    private record Status(Component text, int color) {}

    // ---------------------------------------------------------------- De opties per tabblad (met de klok mee vanaf boven)

    /** Tabblad Combat: wat je zelf doet, met het harnas en het schild. */
    private static final List<Option> COMBAT = List.of(
            // Aan/uit: vuren doe je daarna met de aanvalsknop.
            new Option(MenuOption.LASER_CANNON, Component.translatable(ImtAction.LASER_CANNON.translationKey()),
                    glasses -> LaserCannonControl.isArmed()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.cost", Numbers.amount(ImtConfig.Suit.LASER_CANNON_COST)), GREY),
                    LaserCannonControl::toggle),
            action(ImtAction.ROCKETS),
            action(ImtAction.TOGGLE_SHIELD));
    // De skilltree van je vuurwapens staat sinds hoofdstuk 54 (jouw notitie) niet meer hier, maar in het wiel (linker Alt).

    /** Tabblad Satellite & Arsenal: de drie aanvallen apart, en de schermen van satelliet en arsenaal. */
    private static final List<Option> SATELLITE = List.of(
            action(ImtAction.STRIKE_PRECISION),
            action(ImtAction.STRIKE_BOMBARDMENT),
            action(ImtAction.STRIKE_SWEEP),
            // Het satellietscherm: upgraden en zien wat hij kan.
            open(MenuOption.SATELLITE_SCREEN, "screen.imttech.menu.satellite", HudStyle.ORANGE, SatelliteScreen::new),
            open(MenuOption.ARSENAL_SCREEN, "screen.imttech.menu.arsenal", HudStyle.CYAN, ArsenalScreen::new));

    /**
     * Tabblad Drones: aanvallen en beschermen. Sinds 2026-11-10 ook markeren (dat had alleen een toets, R, en die staat nu
     * standaard op geen toets): het wezen in je vizier, want het menu laat je gewoon blijven kijken waar je keek.
     */
    private static final List<Option> DRONES = List.of(
            new Option(MenuOption.MARK_TARGET, Component.translatable("screen.imttech.menu.mark"),
                    glasses -> ImtClientState.lookTarget != null
                            ? new Status(ImtClientState.lookTarget.getName(), HudStyle.ORANGE)
                            : new Status(Component.translatable("screen.imttech.hack.look"), GREY),
                    ImtClientEvents::markLookTarget),
            action(ImtAction.LAUNCH_DRONES),
            action(ImtAction.DRONE_STRIKE),
            action(ImtAction.TOGGLE_GUARD_DRONES),
            action(ImtAction.DRONE_FORMATION),
            action(ImtAction.STAND_DOWN),
            action(ImtAction.CLEAR_MARKS));

    /** Tabblad Recon drones: kijken zonder dat iemand het merkt. */
    private static final List<Option> RECON = List.of(
            action(ImtAction.DRONE_CAMERA),
            action(ImtAction.SPY_DRONE),
            action(ImtAction.SPY_VIEW),
            action(ImtAction.SPY_REPORT));

    /** Tabblad Illusie: wat de cloakingdrones projecteren. */
    private static final List<Option> ILLUSION = List.of(
            action(ImtAction.ILLUSION_WALL),
            action(ImtAction.ILLUSION_ARMY),
            action(ImtAction.ILLUSION_CLOAK),
            action(ImtAction.ILLUSION_STOP));

    /**
     * Tabblad Tech: dingen in je wereld aansturen. Sinds hoofdstuk 123 ook nachtzicht (jouw keuze: "nightvision mag dan naar
     * tech"), zodat de optie Datacenter op Systems past.
     */
    private static final List<Option> TECH = List.of(
            open(MenuOption.REDSTONE_SCREEN, "screen.imttech.menu.redstone", HudStyle.ORANGE, RelayListScreen::new),
            open(MenuOption.MUSIC_SCREEN, "screen.imttech.menu.music", HudStyle.GREEN, MusicScreen::new),
            action(ImtAction.HACK_PLAYER),
            action(ImtAction.HACK_STOP),
            action(ImtAction.TOGGLE_NIGHT_VISION));

    /** Tabblad Transport: laat je vervoeren of stuur spullen weg. */
    private static final List<Option> TRANSPORT = List.of(
            action(ImtAction.TRANSPORT_RIDE),
            action(ImtAction.TRANSPORT_AUTOPILOT),
            action(ImtAction.CARGO_DRONE),
            action(ImtAction.CARRY_ENTITY));

    /** Tabblad Information: wat de bril je laat zien. */
    private static final List<Option> INFORMATION = List.of(
            action(ImtAction.ORE_SCAN),
            action(ImtAction.TOGGLE_THREAT_SCAN),
            action(ImtAction.TOGGLE_TARGET_ANALYSIS),
            // Verborgen kabels door muren heen zien. Dit is een instelling van jouw eigen spel
            // (net als "Voice text"), dus er gaat niets naar de server.
            new Option(MenuOption.CABLE_XRAY, Component.translatable("screen.imttech.menu.cable_xray"),
                    glasses -> ImtClientConfig.cableXray()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.off"), GREY),
                    ImtClientEvents::toggleCableXray),
            // Hoofdstuk 38: wat er over de kabels loopt (een signaal, stroom). Ook instellingen van je eigen spel.
            new Option(MenuOption.CABLE_SIGNALS, Component.translatable("screen.imttech.menu.cable_signals"),
                    glasses -> ImtClientConfig.cableSignals()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.off"), GREY),
                    ImtClientEvents::toggleCableSignals),
            new Option(MenuOption.POWER_FLOW, Component.translatable("screen.imttech.menu.power_flow"),
                    glasses -> ImtClientConfig.powerFlow()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.off"), GREY),
                    ImtClientEvents::togglePowerFlow),
            // De rand van je zones (en die van wie jou vertrouwt). Ook een instelling van je eigen spel.
            new Option(MenuOption.ZONE_BORDER, Component.translatable("screen.imttech.menu.zone_border"),
                    glasses -> ImtClientConfig.zoneBorder()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.off"), GREY),
                    ImtClientEvents::toggleZoneBorder),
            // Hoofdstuk 66: hoe grote getallen eruitzien (5000, 5 000, 5.000, 5,000, 5k). Een instelling van je eigen spel;
            // de server hoort het wel, voor zijn meldingen. Hier en niet op Systems: daar staat onder het midden de info
            // over de bril, en met een achtste optie lagen de vakjes linksonder en rechtsonder over de hint.
            new Option(MenuOption.NUMBERS, Component.translatable("screen.imttech.menu.numbers"),
                    glasses -> new Status(Component.literal(com.senne.imttech.config.NumberStyle.local().example()), HudStyle.CYAN),
                    ImtClientEvents::nextNumberStyle));

    private static final List<Option> NAVIGATION = List.of(
            open(MenuOption.NAVIGATION_SCREEN, "screen.imttech.menu.navigation", HudStyle.CYAN, NavigationScreen::new),
            new Option(MenuOption.PING, Component.translatable("screen.imttech.menu.ping"),
                    glasses -> new Status(Component.translatable("screen.imttech.menu.here"), HudStyle.GREEN), ImtClientEvents::placePing),
            open(MenuOption.COMMS_SCREEN, "screen.imttech.menu.comms", HudStyle.GREEN, CommsScreen::new),
            // Hoofdstuk 82: je coördinaten rechtsboven in de bril. Een instelling van je eigen spel (er gaat niets naar
            // de server), net als de kabel-xray.
            new Option(MenuOption.COORDINATES, Component.translatable("screen.imttech.menu.coordinates"),
                    glasses -> ImtClientConfig.coordinates()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.off"), GREY),
                    ImtClientEvents::toggleCoordinates));

    private static final List<Option> SYSTEMS = List.of(
            action(ImtAction.AUTHORIZE_TRANSFER),
            voice(MenuOption.VOICE, VoiceFeature.SPEECH),
            voice(MenuOption.VOICE_CONTROL, VoiceFeature.COMMANDS),
            new Option(MenuOption.BRAIN_SCREEN, Component.translatable("screen.imttech.menu.brain"), glasses -> brainStatus(),
                    () -> Minecraft.getInstance().setScreen(new BrainScreen())),
            new Option(MenuOption.COMMANDS_SCREEN, Component.translatable("screen.imttech.menu.voice_edit"),
                    glasses -> new Status(Component.translatable("screen.imttech.menu.edit"), HudStyle.CYAN),
                    () -> Minecraft.getInstance().setScreen(new VoiceCommandsScreen(null))),
            // Staat de tekst van wat jij vraagt en wat I.M.T antwoordt in de HUD?
            new Option(MenuOption.VOICE_TEXT, Component.translatable("screen.imttech.menu.voice_text"),
                    glasses -> ImtClientConfig.voiceTextInHud()
                            ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                            : new Status(Component.translatable("screen.imttech.off"), GREY),
                    ImtClientConfig::toggleVoiceTextInHud),
            // Hoofdstuk 122 en 123: met welke kern je bril verbonden is (het scherm vraagt het IP en het wachtwoord van die
            // kern). Jouw keuze: hier op Systems, en nachtzicht naar Tech (zo blijven het er zeven: met een achtste lagen de
            // vakjes over de hint, zie Information).
            new Option(MenuOption.DATACENTER_SCREEN, Component.translatable("screen.imttech.menu.datacenter"), glasses -> datacenterStatus(),
                    () -> ImtClientEvents.openIfAuthorized(Minecraft.getInstance(), new com.senne.imttech.client.os.OsLoginScreen(
                            com.senne.imttech.client.os.OsLoginScreen.Mode.GLASSES, ImtClientState.uplinkIp))));

    private static List<Option> optionsOf(MenuTab tab) {
        return switch (tab) {
            case COMBAT -> COMBAT;
            case SATELLITE -> SATELLITE;
            case DRONES -> DRONES;
            case RECON -> RECON;
            case TRANSPORT -> TRANSPORT;
            case TECH -> TECH;
            case ILLUSION -> ILLUSION;
            case INFORMATION -> INFORMATION;
            case NAVIGATION -> NAVIGATION;
            case SYSTEMS -> SYSTEMS;
        };
    }

    /** Een optie die een I.M.T-actie naar de server stuurt. */
    private static Option action(ImtAction action) {
        return new Option(action, Component.translatable(action.translationKey()), glasses -> statusOf(action, glasses),
                () -> ImtClientEvents.sendAction(action));
    }

    /** Een optie die een ander I.M.T-scherm opent (navigatie, comms). */
    private static Option open(MenuOption function, String key, int color, Supplier<Screen> screen) {
        Status status = new Status(Component.translatable("screen.imttech.menu.open"), color);
        return new Option(function, Component.translatable(key), glasses -> status,
                () -> ImtClientEvents.openIfAuthorized(Minecraft.getInstance(), screen.get()));
    }

    /** Stem of spraakbesturing: eerst installeren (downloaden), daarna aan/uit zetten. */
    private static Option voice(MenuOption function, VoiceFeature feature) {
        return new Option(function, feature.menuLabel(), glasses -> voiceStatus(feature), () -> VoiceControl.choose(feature));
    }

    /**
     * Hoofdstuk 122: wat er onder de optie Datacenter staat: de naam van de kern waar je bril aan hangt (groen als het
     * draait), of waarom het niet werkt (rood; RECONNECT als het wachtwoord van de kern veranderde), of CONNECT als hij
     * nergens aan hangt.
     */
    private static Status datacenterStatus() {
        String host = ImtClientState.uplinkHost;
        // De toestand van de verbinding zelf (ook in creative en als de regel uit staat: dan zie je toch RECONNECT als het
        // wachtwoord van de kern veranderde, en het brein daardoor niet meer werkt).
        return switch (ImtClientState.uplinkState) {
            case 1 -> new Status(Component.literal(host), HudStyle.GREEN);
            case 2 -> new Status(Component.translatable("screen.imttech.no_datacenter"), HudStyle.RED);
            case 3 -> new Status(Component.translatable("screen.imttech.datacenter_offline"), HudStyle.RED);
            case 4 -> new Status(Component.translatable("screen.imttech.menu.connect"), HudStyle.CYAN);
            case 5 -> new Status(Component.translatable("screen.imttech.reconnect"), HudStyle.RED);
            // Hoofdstuk 158: de kern staat in een andere dimensie zonder Interdimensional Transmitter.
            case 6 -> new Status(Component.translatable("screen.imttech.no_signal"), HudStyle.RED);
            // Creative, of de regel staat uit: je bril heeft er geen nodig (maar kan wel verbonden zijn, voor het brein).
            default -> host.isEmpty() ? new Status(Component.translatable("screen.imttech.menu.connect"), GREY)
                    : new Status(Component.literal(host), HudStyle.CYAN);
        };
    }

    /** Welk brein ze gebruikt (of hoe ver de download van het lokale brein is). */
    private static Status brainStatus() {
        if (VoiceInstaller.state(VoiceFeature.BRAIN) == VoiceInstaller.State.INSTALLING) {
            return new Status(Component.literal(VoiceInstaller.percent(VoiceFeature.BRAIN) + "%"), HudStyle.ORANGE);
        }
        com.senne.imttech.client.voice.BrainMode mode = com.senne.imttech.client.voice.ImtBrain.mode();
        return new Status(Component.translatable(mode.translationKey()),
                mode == com.senne.imttech.client.voice.BrainMode.DICTIONARY ? GREY : HudStyle.CYAN);
    }

    private static Status voiceStatus(VoiceFeature feature) {
        return switch (VoiceInstaller.state(feature)) {
            case UNSUPPORTED -> new Status(Component.translatable("screen.imttech.voice.unsupported"), GREY);
            case NOT_INSTALLED -> new Status(Component.translatable("screen.imttech.voice.download", feature.missingSize()), HudStyle.CYAN);
            case INSTALLING -> new Status(Component.literal(VoiceInstaller.percent(feature) + "%"), HudStyle.ORANGE);
            case FAILED -> new Status(Component.translatable("screen.imttech.voice.retry"), HudStyle.RED);
            case INSTALLED -> feature.isEnabled()
                    ? new Status(Component.translatable("screen.imttech.on"), HudStyle.GREEN)
                    : new Status(Component.translatable("screen.imttech.off"), GREY);
        };
    }

    // ---------------------------------------------------------------- Toestand van het menu

    private final long openedMillis = Util.getMillis();
    /** Is G sinds het openen al eens losgelaten? Pas daarna sluit een nieuwe druk op G het menu. */
    private boolean menuKeyReleased;
    /** De optie waar de muis naar wijst, of -1. */
    private int hovered = -1;
    /** Moment (ms) van de laatste tabbladwissel en de richting (+1 of -1), voor het draai-effect. */
    private long tabChangedMillis;
    private int tabDirection;
    /** Touchpads scrollen in kleine stapjes; die tellen we op tot een hele stap. */
    private double scrollBuffer;

    public ImtMenuScreen() {
        super(Component.translatable("screen.imttech.menu"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- Tekenen

    /** Geen wazige achtergrond: alleen een lichte verduistering, zodat je de wereld blijft zien. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float a) {
        HudStyle.dim(g, width, height);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float a) {
        super.render(g, mouseX, mouseY, a);
        int cx = width / 2;
        int cy = height / 2;
        MenuTab tab = ImtClientState.menuTab;
        List<Option> options = optionsOf(tab);
        hovered = optionAt(mouseX, mouseY);
        ItemStack glasses = glasses();

        // Draai-effect bij het wisselen: de opties draaien vanuit de scrollrichting op hun plek en worden zichtbaar.
        float t = Math.min(1.0f, (Util.getMillis() - tabChangedMillis) / (float) TURN_MILLIS);
        float turn = (1.0f - t) * (1.0f - t) * -0.6f * tabDirection;
        int fade = (int) (60 + 195 * t);

        renderCenter(g, cx, cy, tab, t);

        int rx = radiusX();
        int ry = radiusY();
        for (int i = 0; i < options.size(); i++) {
            Option option = options.get(i);
            double angle = angleOf(i, options.size()) + turn;
            int bx = cx + (int) (Math.cos(angle) * rx);
            int by = cy + (int) (Math.sin(angle) * ry);
            boolean isHovered = i == hovered;

            // Stippellijn van het midden naar de optie
            for (double d = 0.35; d < 0.75; d += 0.05) {
                int px = cx + (int) (Math.cos(angle) * rx * d);
                int py = cy + (int) (Math.sin(angle) * ry * d);
                g.fill(px, py, px + 1, py + 1, HudStyle.argb(isHovered ? fade : fade * 110 / 255, HudStyle.CYAN));
            }

            int x0 = bx - BOX_W / 2;
            int y0 = by - BOX_H / 2;
            g.fill(x0, y0, x0 + BOX_W, y0 + BOX_H, HudStyle.argb((isHovered ? 150 : 90) * fade / 255, isHovered ? 0x0B4A5E : 0x001018));
            HudStyle.brackets(g, x0, y0, x0 + BOX_W, y0 + BOX_H, 5, HudStyle.argb((isHovered ? 255 : 150) * fade / 255, HudStyle.CYAN));

            g.drawCenteredString(font, option.label(), bx, y0 + 4, HudStyle.argb(fade, HudStyle.WHITE));
            Status status = option.status().apply(glasses);
            g.drawCenteredString(font, status.text(), bx, y0 + 15, HudStyle.argb(fade * 230 / 255, status.color()));
        }
    }

    /**
     * Het midden van de cirkel: op welk tabblad je zit, met een puntje per tabblad eronder.
     * Op het tabblad Systemen staat hier ook de info over de bril.
     */
    private void renderCenter(GuiGraphics g, int cx, int cy, MenuTab tab, float t) {
        // Het kader groeit mee met een lange naam zoals "SATELLITE & ARSENAL".
        int half = Math.max(48, font.width(tab.label()) / 2 + 16);
        HudStyle.brackets(g, cx - half, cy - 20, cx + half, cy + 20, 6, HudStyle.argb(220, HudStyle.CYAN));
        g.drawCenteredString(font, "I.M.T", cx, cy - 15, HudStyle.argb(200, HudStyle.CYAN));

        // Naam van het tabblad, schuift even mee in de scrollrichting.
        int slide = (int) ((1.0f - t) * 10 * tabDirection);
        g.drawCenteredString(font, tab.label(), cx + slide, cy - 4, HudStyle.argb(255, HudStyle.WHITE));
        g.drawString(font, "‹", cx - half + 4, cy - 4, HudStyle.argb(150, HudStyle.CYAN), false);
        g.drawString(font, "›", cx + half - 8, cy - 4, HudStyle.argb(150, HudStyle.CYAN), false);

        // Een puntje per tabblad; het huidige is gevuld.
        MenuTab[] tabs = MenuTab.values();
        int dotsX = cx - (tabs.length * 7 - 2) / 2;
        for (int i = 0; i < tabs.length; i++) {
            int dx = dotsX + i * 7;
            g.fill(dx, cy + 9, dx + 5, cy + 14, HudStyle.argb(tabs[i] == tab ? 255 : 70, HudStyle.CYAN));
        }

        int y = cy + 26;
        if (tab == MenuTab.SYSTEMS) {
            for (Component line : systemInfo(glasses())) {
                g.drawCenteredString(font, line, cx, y, HudStyle.argb(220, HudStyle.WHITE));
                y += 11;
            }
            y += 4;
        }
        g.drawCenteredString(font, Component.translatable("screen.imttech.menu.hint"), cx, y, HudStyle.argb(140, HudStyle.WHITE));
    }

    /** Info over de bril voor het tabblad Systemen: energie, verbruik en eigenaar. */
    private static List<Component> systemInfo(ItemStack glasses) {
        List<Component> lines = new ArrayList<>();
        if (glasses.isEmpty()) {
            return lines;
        }
        int energy = ImtData.getEnergy(glasses);
        // Hoofdstuk 139: wat er echt uit de batterij gaat (ook het vliegen met je harnas), rustig gemeten: eerst telde
        // alleen wat de functies horen te kosten, en liep de tijd tijdens het vliegen twintig seconden per seconde terug.
        double drain = PowerReadout.usagePerSecond(glasses);
        lines.add(Component.translatable("hud.imttech.sys.energy", Numbers.amount(energy), Numbers.amount(ImtData.getMaxEnergy(glasses))));
        lines.add(Component.translatable("hud.imttech.sys.drain", PowerUnit.current().rate(drain / 20.0),
                PowerReadout.timeLeft(energy, drain)));
        ImtOwner owner = ImtData.getOwner(glasses);
        if (owner != null) {
            lines.add(Component.translatable("hud.imttech.sys.owner", owner.name()));
        }
        return lines;
    }

    /** Wat er onder een actie staat: AAN/UIT, de kosten, een wachttijd of de overdracht-status. */
    private static Status statusOf(ImtAction action, ItemStack glasses) {
        // Hoofdstuk 106: wat op je datacenter rekent, kan niet zonder: dat staat er dan in het rood onder. En in de Nether
        // en het End (geen baan) kan een drone-actie alleen met een drone die met je meekwam.
        // Hoofdstuk 107: je satelliet hangt in dezelfde baan als je drones. In de Nether en het End kan hij niet inslaan;
        // dat gaat voor alles (ook voor "geen datacenter"), want daar helpt een datacenter ook niet.
        if (action.isSatelliteStrike() && noOrbitHere()) {
            return new Status(Component.translatable("screen.imttech.out_of_reach"), HudStyle.RED);
        }
        if (!ImtClientState.datacenterWorks() && needsDatacenter(action, glasses)) {
            // Hoofdstuk 122 en 123: ook "niet verbonden" en "opnieuw verbinden" (het wachtwoord van die kern veranderde).
            return new Status(Component.translatable(switch (ImtClientState.datacenterLink) {
                case 3 -> "screen.imttech.datacenter_offline";
                case 4 -> "screen.imttech.not_connected";
                case 5 -> "screen.imttech.reconnect";
                default -> "screen.imttech.no_datacenter";
            }), HudStyle.RED);
        }
        if (takesDrone(action) && noDroneHere()) {
            return new Status(Component.translatable("screen.imttech.no_drones_here"), HudStyle.RED);
        }
        ImtFeature feature = action.toggles();
        if (feature != null) {
            boolean on = !glasses.isEmpty() && ImtData.isEnabled(glasses, feature);
            return new Status(Component.translatable(on ? "screen.imttech.on" : "screen.imttech.off"), on ? HudStyle.GREEN : GREY);
        }
        return switch (action) {
            case ORE_SCAN -> costOrCooldown(ImtConfig.Scanner.ORE_SCAN_COST, ImtClientState.cooldown(ImtCooldown.ORE_SCAN));
            case LAUNCH_DRONES -> costOrCooldown(ImtConfig.Drones.SWARM_COST, ImtClientState.cooldown(ImtCooldown.SWARM));
            case DRONE_STRIKE -> costOrCooldown(ImtConfig.Drones.STRIKE_COST, ImtClientState.cooldown(ImtCooldown.STRIKE));
            case ROCKETS -> costOrCooldown(ImtConfig.Suit.ROCKET_COST, ImtClientState.cooldown(ImtCooldown.ROCKETS));
            case SATELLITE_STRIKE -> satelliteStatus(SatelliteMode.PRECISION);
            case STRIKE_PRECISION -> satelliteStatus(SatelliteMode.PRECISION);
            case STRIKE_BOMBARDMENT -> satelliteStatus(SatelliteMode.BOMBARDMENT);
            case STRIKE_SWEEP -> satelliteStatus(SatelliteMode.SWEEP);
            case DRONE_FORMATION -> new Status(Component.translatable(
                    ImtData.getFormation(glasses).translationKey()), HudStyle.CYAN);
            case CLEAR_MARKS -> new Status(Component.translatable("screen.imttech.marked_count", ImtClientState.markedIds.size()),
                    ImtClientState.markedIds.isEmpty() ? GREY : HudStyle.ORANGE);
            case TRANSPORT_RIDE, TRANSPORT_AUTOPILOT -> ImtClientState.flying
                    ? new Status(Component.translatable("screen.imttech.transport.land"), HudStyle.ORANGE)
                    : costOrCooldown(ImtConfig.Transport.COST, ImtClientState.cooldown(ImtCooldown.TRANSPORT));
            case CARGO_DRONE, CARRY_ENTITY ->
                    costOrCooldown(ImtConfig.Transport.COST, ImtClientState.cooldown(ImtCooldown.TRANSPORT));
            case ILLUSION_WALL, ILLUSION_ARMY, ILLUSION_CLOAK ->
                    new Status(Component.translatable("screen.imttech.cost", Numbers.amount(ImtConfig.Illusions.COST)), HudStyle.CYAN);
            case ILLUSION_STOP -> com.senne.imttech.client.illusion.IllusionRenderer.count() > 0
                    ? new Status(Component.translatable("screen.imttech.illusion.count",
                            com.senne.imttech.client.illusion.IllusionRenderer.count()), HudStyle.ORANGE)
                    : new Status(Component.translatable("screen.imttech.none"), GREY);
            case HACK_PLAYER -> ImtClientState.hackedCount > 0
                    ? new Status(Component.translatable("screen.imttech.hack.count", ImtClientState.hackedCount), HudStyle.RED)
                    : new Status(Component.translatable("screen.imttech.hack.look"), HudStyle.CYAN);
            case HACK_STOP -> ImtClientState.hackedCount > 0
                    ? new Status(Component.translatable("screen.imttech.hack.stop"), HudStyle.ORANGE)
                    : new Status(Component.translatable("screen.imttech.none"), GREY);
            case SPY_DRONE -> ImtClientState.spyActive
                    ? new Status(Component.translatable("screen.imttech.spy.recall"), HudStyle.PURPLE)
                    : costOrCooldown(ImtConfig.Recon.SPY_COST, ImtClientState.cooldown(ImtCooldown.SPY));
            case SPY_VIEW -> {
                if (DroneCamera.isWatchingOnly()) {
                    yield new Status(Component.translatable("screen.imttech.menu.return"), HudStyle.ORANGE);
                }
                yield ImtClientState.spyActive
                        ? new Status(Component.translatable("screen.imttech.menu.watch"), HudStyle.PURPLE)
                        : new Status(Component.translatable("screen.imttech.none"), GREY);
            }
            case SPY_REPORT -> ImtClientState.spyLogLines > 0 || !ImtClientState.spyReport.isEmpty()
                    ? new Status(Component.translatable("screen.imttech.spy.lines",
                            Math.max(ImtClientState.spyLogLines, ImtClientState.spyReport.size())), HudStyle.PURPLE)
                    : new Status(Component.translatable("screen.imttech.none"), GREY);
            case STAND_DOWN -> {
                int drones = ImtClientState.swarmDrones + ImtClientState.guardDrones;
                yield drones > 0 || ImtClientState.strikeTarget != null
                        ? new Status(Component.translatable("screen.imttech.stand_down.count", drones), HudStyle.ORANGE)
                        : new Status(Component.translatable("screen.imttech.stand_down.calm"), GREY);
            }
            case DRONE_CAMERA -> DroneCamera.isActive()
                    ? new Status(Component.translatable("screen.imttech.menu.return"), HudStyle.ORANGE)
                    : new Status(Component.translatable("screen.imttech.cost", Numbers.amount(ImtConfig.Recon.SCOUT_COST)), HudStyle.CYAN);
            case AUTHORIZE_TRANSFER -> {
                ImtOwner owner = glasses.isEmpty() ? null : ImtData.getOwner(glasses);
                boolean pending = owner != null && owner.transferPending();
                yield new Status(Component.translatable(pending ? "screen.imttech.transfer.pending" : "screen.imttech.transfer.locked"),
                        pending ? HudStyle.ORANGE : HudStyle.GREEN);
            }
            default -> new Status(Component.empty(), HudStyle.WHITE);
        };
    }

    /**
     * Onder een van de drie satellietaanvallen: LOCKED als je die aanval nog niet vrijspeelde;
     * bij de schuivende laser met een beginpunt: dat je nu het eind moet kiezen; anders de
     * kosten of de wachttijd.
     */
    private static Status satelliteStatus(SatelliteMode mode) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !mc.player.getData(com.senne.imttech.registry.ModAttachments.SATELLITE).unlocked(mode)) {
            return new Status(Component.translatable("screen.imttech.locked"), GREY);
        }
        if (mode == SatelliteMode.SWEEP && ImtClientState.pings.stream()
                .anyMatch(ping -> ping.sender().equals(com.senne.imttech.network.PingMarkerPayload.SWEEP_START))) {
            return new Status(Component.translatable("screen.imttech.sweep.pick_end"), HudStyle.ORANGE);
        }
        return costOrCooldown(mode.cost(), ImtClientState.cooldown(ImtCooldown.SATELLITE));
    }

    /**
     * Hoofdstuk 106: heeft deze actie je datacenter nodig? Dezelfde lijst als op de server (ImtServer.datacenterNeed):
     * alles wat nadenkt; niet wat iets stopt (landen, terugroepen, uitzetten).
     */
    private static boolean needsDatacenter(ImtAction action, ItemStack glasses) {
        return switch (action) {
            case ORE_SCAN, SATELLITE_STRIKE, STRIKE_PRECISION, STRIKE_BOMBARDMENT, STRIKE_SWEEP, LAUNCH_DRONES, DRONE_STRIKE,
                 CARGO_DRONE, CARRY_ENTITY, ILLUSION_WALL, ILLUSION_ARMY, ILLUSION_CLOAK -> true;
            case DRONE_CAMERA -> !DroneCamera.isActive();
            case SPY_DRONE -> !ImtClientState.spyActive;
            case TRANSPORT_RIDE, TRANSPORT_AUTOPILOT -> !ImtClientState.flying;
            case HACK_PLAYER -> ImtClientState.hackedCount == 0;
            case TOGGLE_THREAT_SCAN -> glasses.isEmpty() || !ImtData.isEnabled(glasses, ImtFeature.THREAT_SCAN);
            case TOGGLE_TARGET_ANALYSIS -> glasses.isEmpty() || !ImtData.isEnabled(glasses, ImtFeature.TARGET_ANALYSIS);
            case TOGGLE_GUARD_DRONES -> glasses.isEmpty() || !ImtData.isEnabled(glasses, ImtFeature.GUARD_DRONES);
            default -> false;
        };
    }

    /** Hoofdstuk 106: haalt deze actie een drone uit je arsenaal (als ze iets start)? */
    private static boolean takesDrone(ImtAction action) {
        return switch (action) {
            case LAUNCH_DRONES, DRONE_STRIKE, CARGO_DRONE, CARRY_ENTITY, ILLUSION_WALL, ILLUSION_ARMY, ILLUSION_CLOAK -> true;
            case DRONE_CAMERA -> !DroneCamera.isActive();
            case SPY_DRONE -> !ImtClientState.spyActive;
            case TRANSPORT_RIDE, TRANSPORT_AUTOPILOT -> !ImtClientState.flying;
            default -> false;
        };
    }

    /**
     * Hoofdstuk 106: ben je in een wereld zonder baan (de Nether of het End, zie arsenal/Orbit) en wacht er geen enkele
     * drone bij je? Dan kan daar geen drone-actie.
     */
    private static boolean noDroneHere() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && noOrbitHere()
                && mc.player.getData(com.senne.imttech.registry.ModAttachments.ARSENAL).readyCount(false) == 0;
    }

    /** Ben je in een wereld zonder baan boven je (de Nether of het End, zie arsenal/Orbit)? */
    private static boolean noOrbitHere() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && !com.senne.imttech.arsenal.Orbit.reachable(mc.level);
    }

    /** Kosten als de functie klaar is, anders de resterende wachttijd. */
    private static Status costOrCooldown(double cost, int cooldownTicks) {
        int seconds = ImtClientState.secondsLeft(cooldownTicks);
        return seconds > 0
                ? new Status(Component.literal(seconds + "s"), HudStyle.ORANGE)
                : new Status(Component.translatable("screen.imttech.cost", Numbers.amount(cost)), HudStyle.CYAN);
    }

    // ---------------------------------------------------------------- Waar wijst de muis?

    /** De opties liggen op een ovaal; die past zich aan de schermgrootte aan. */
    private int radiusX() {
        return Math.min(170, width / 2 - BOX_W / 2 - 4);
    }

    private int radiusY() {
        return Math.min(105, height / 2 - BOX_H / 2 - 4);
    }

    /** De hoek van optie i (van count): optie 0 staat bovenaan, de rest met de klok mee. */
    private static double angleOf(int index, int count) {
        return -Math.PI / 2 + index * (2 * Math.PI / count);
    }

    /** Welke optie ligt in de richting van de muis? -1 als de muis in het midden staat. */
    private int optionAt(double mouseX, double mouseY) {
        int count = optionsOf(ImtClientState.menuTab).size();
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) {
            return -1;
        }
        double sector = 2 * Math.PI / count;
        // Hoek van de muis op het ovaal, gedraaid zodat optie 0 (boven) rond 0 ligt.
        double angle = Math.atan2(dy / radiusY(), dx / radiusX()) + Math.PI / 2 + sector / 2;
        angle = Mth.positiveModulo(angle, 2 * Math.PI);
        return (int) (angle / sector) % count;
    }

    // ---------------------------------------------------------------- Kiezen

    /** Naar het volgende (+1) of vorige (-1) tabblad. */
    private void turn(int direction) {
        selectTab(ImtClientState.menuTab.step(direction), direction);
    }

    private void selectTab(MenuTab tab, int direction) {
        if (tab == ImtClientState.menuTab) {
            return;
        }
        ImtClientState.setMenuTab(tab);
        tabChangedMillis = Util.getMillis();
        tabDirection = direction;
        ImtClientEvents.playUi(ModSounds.IMT_SELECT.get(), 1.8f);
    }

    /** Sluit het menu en voert optie index uit (bij -1 alleen sluiten). */
    private void choose(int index) {
        onClose();
        List<Option> options = optionsOf(ImtClientState.menuTab);
        if (index >= 0 && index < options.size()) {
            ImtClientEvents.playUi(ModSounds.IMT_SELECT.get(), 1.4f);
            options.get(index).choose().run();
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scrollBuffer += scrollY;
        while (scrollBuffer >= 1) {
            scrollBuffer -= 1;
            turn(-1); // omhoog scrollen = vorig tabblad
        }
        while (scrollBuffer <= -1) {
            scrollBuffer += 1;
            turn(1); // omlaag scrollen = volgend tabblad
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ImtKeys.MENU.matches(keyCode, scanCode)) {
            // Zolang je G nog vasthoudt van het openen, komen er "herhaal"-drukken binnen; die negeren we.
            if (menuKeyReleased) {
                onClose();
            }
            return true;
        }
        int key = keyCode;
        MenuTab[] tabs = MenuTab.values();
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT) {
            turn(key == InputConstants.KEY_RIGHT ? 1 : -1);
            return true;
        }
        // 1 tot 9 zijn de eerste negen tabbladen, 0 het tiende.
        int index = key == InputConstants.KEY_0 ? 9 : key - InputConstants.KEY_1;
        if (key >= InputConstants.KEY_0 && key <= InputConstants.KEY_9 && index < tabs.length) {
            MenuTab tab = tabs[index];
            selectTab(tab, tab.ordinal() > ImtClientState.menuTab.ordinal() ? 1 : -1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers); // Esc sluit het menu
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (ImtKeys.MENU.matches(keyCode, scanCode)) {
            boolean firstRelease = !menuKeyReleased;
            menuKeyReleased = true;
            // G vastgehouden en losgelaten: kies wat onder de muis staat (of sluit als de muis in het midden staat).
            // Alleen kort getikt? Dan blijft het menu open en kun je klikken.
            if (firstRelease && Util.getMillis() - openedMillis >= HOLD_MILLIS) {
                choose(hovered);
            }
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        choose(optionAt(mouseX, mouseY));
        return true;
    }

    @Override
    public void tick() {
        // Bril afgezet terwijl het menu open is? Dan sluiten.
        if (!ImtClientState.authorized) {
            onClose();
            return;
        }
        // Heel kort op G getikt (al los voordat het menu open was)? Dan telt dat ook als losgelaten.
        if (!menuKeyReleased && !isMenuKeyDown()) {
            menuKeyReleased = true;
        }
    }

    /** Wordt de G-toets (of waar je hem op gezet hebt) nu echt ingedrukt? */
    private static boolean isMenuKeyDown() {
        InputConstants.Key key = ImtKeys.MENU.getKey();
        // In 1.21.1 moet je erbij zeggen welk venster je bedoelt.
        return key.getType() == InputConstants.Type.KEYSYM
                && InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key.getValue());
    }

    private static ItemStack glasses() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? ItemStack.EMPTY : ImtData.getWornGlasses(mc.player);
    }
}
