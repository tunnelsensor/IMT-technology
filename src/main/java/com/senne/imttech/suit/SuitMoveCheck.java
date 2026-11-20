package com.senne.imttech.suit;

import com.senne.imttech.config.ImtConfig;
import net.minecraft.server.level.ServerPlayer;

/**
 * Vliegen met het harnas en de snelheidscontrole van de server (hoofdstuk 139, jouw melding: "vliegen geeft 'moved too
 * quickly' in de serverlog").
 *
 * <b>Wat is die controle?</b> Jouw spel rekent zelf uit waar je bent en stuurt dat twintig keer per seconde naar de server.
 * De server kijkt elke keer hoe ver je sinds zijn laatste tick bent opgeschoven. Is dat meer dan 10 blokken, dan gelooft
 * hij het niet: hij schrijft "moved too quickly!" in zijn log en zet je terug waar je was (je schiet dan een stuk
 * achteruit). Zo houdt hij valsspelers tegen die zich wegteleporteren.
 *
 * <b>Waarom ging het mis?</b> Met het harnas vlieg je tot 2,6 blokken per tick (met stuwraket-upgrades nog harder). Dat is
 * op zich onder de 10. Maar loopt de server even achter (hij maakt nieuwe wereld aan terwijl jij erover vliegt), dan
 * komen er zes of meer van jouw berichten in één keer binnen, en telt hij ze samen als één sprong van 15 blokken of meer.
 * Voor de elytra heeft Minecraft daarom zelf een ruimere grens; het harnas kende de server niet.
 *
 * <b>Wat doen we?</b> Zolang je stuwraketten aan staan (de server weet dat, zie {@link ImtSuit#isEngaged}), geldt een
 * ruimere grens: zo ver als je op volle vaart in {@link #TICKS} ticks kunt komen. Verder verandert er niets: wie niet met
 * het harnas vliegt, houdt de gewone grens van Minecraft. De grens zelf zit in Minecraft; mixin/ServerMoveCheckMixin
 * vraagt hem hier op.
 */
public final class SuitMoveCheck {
    private SuitMoveCheck() {}

    /** Zoveel ticks mag de server achterlopen (3 seconden) zonder dat hij je vlucht "te snel" vindt. */
    private static final int TICKS = 60;

    /** Hoe vaak de server de grens al opvroeg (alleen voor de test: zo weten we dat de mixin echt meedoet). */
    private static int asked;

    /**
     * De grens voor deze speler: het kwadraat van de afstand (blokken) die hij per bericht hooguit opgeschoven mag zijn.
     * {@code vanilla} is wat Minecraft zelf wilde gebruiken (100, dus 10 blokken).
     */
    public static float allowance(ServerPlayer player, float vanilla) {
        asked++;
        if (player == null || !ImtSuit.isEngaged(player)) {
            return vanilla;
        }
        double fastest = ImtConfig.Suit.MAX_BOOST_SPEED
                * (1 + ImtConfig.Workbench.THRUSTER_SPEED * ImtConfig.Workbench.MAX_THRUSTERS);
        double far = fastest * TICKS;
        return (float) Math.max(vanilla, far * far);
    }

    /** Hoe vaak de server de grens opvroeg sinds het opstarten. */
    public static int asked() {
        return asked;
    }
}
