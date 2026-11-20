package com.senne.imttech.client.hud;

import com.senne.imttech.client.DroneCamera;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtFeature;
import java.util.Arrays;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Wat de bril nu kost en hoe lang hij het nog volhoudt.
 *
 * Er zijn twee getallen:
 * <ul>
 *   <li>{@link #drainPerSecond}: wat de HUD en de functies die aan staan <b>horen</b> te kosten. Dat is dezelfde
 *       berekening als op de server (zie ImtServer).</li>
 *   <li>{@link #usagePerSecond}: wat er de laatste seconden <b>echt</b> uit de batterij ging. Dat gebruiken het tabblad
 *       Systemen en het antwoord van I.M.T op "hoe lang nog?".</li>
 * </ul>
 * Waarom twee (hoofdstuk 139, jouw melding: "de time remaining klopt niet, die gaat van 10 min 30 naar 10 min 10 in 1
 * sec")? Vliegen met het harnas kost ook stroom uit je bril, en veel: dat rekent de server apart af, en het zat niet in
 * het eerste getal. Tijdens het vliegen ging je batterij dus twintig keer sneller leeg dan het scherm dacht, en liep de
 * tijd twintig seconden per seconde terug. Nu meten we het echte verbruik, dan klopt het met alles wat stroom kost
 * (vliegen, een rit onder een drone, meekijken met een spionagedrone, en wat er later nog bij komt).
 *
 * <b>Rustig.</b> We tellen per seconde op wat er uit de batterij ging en nemen van de laatste {@link #SECONDS} seconden
 * de middelste waarde (de mediaan), niet het gemiddelde. Zo telt één grote hap (een schot met de laser cannon, een klap
 * op je schild) niet mee als "verbruik per seconde" en schiet de tijd niet heen en weer. Begin of stop je met vliegen,
 * dan volgt de schatting binnen een paar seconden.
 */
public final class PowerReadout {
    private PowerReadout() {}

    /** Over zoveel seconden kijken we terug. */
    private static final int SECONDS = 9;
    /** Vanaf zoveel gemeten seconden vertrouwen we de meting; daarvoor rekenen we met wat het hoort te kosten. */
    private static final int ENOUGH = 3;

    /** Wat er per seconde uit de batterij ging, de laatste seconden (een rondje: de oudste wordt overschreven). */
    private static final double[] USED = new double[SECONDS];
    private static int measured;
    private static int next;
    /** De lopende seconde: hoeveel ticks al, en hoeveel er in die tijd uit ging. */
    private static int ticks;
    private static double usedNow;
    /** De stand van de batterij de vorige tick, of een negatief getal als we die nog niet kennen. */
    private static double lastEnergy = -1;

    /** Hoeveel energie (FE) de bril per seconde hoort te verbruiken: de HUD en de functies die aan staan. */
    public static double drainPerSecond(ItemStack glasses) {
        double drain = ImtConfig.Glasses.DRAIN_HUD;
        for (ImtFeature feature : ImtFeature.values()) {
            if (ImtData.isEnabled(glasses, feature)) {
                drain += feature.drainPerSecond();
            }
        }
        if (DroneCamera.isActive()) {
            drain += ImtConfig.Recon.SCOUT_DRAIN;
        }
        return drain;
    }

    /**
     * Elke tick van je spel, met de bril die je op hebt (of een lege stack): bijhouden hoeveel er uit de batterij gaat.
     * {@code paused}: het spel staat op pauze, dan loopt er niets en meten we niet.
     */
    public static void tick(ItemStack glasses, boolean paused) {
        if (glasses.isEmpty()) {
            forget();
            return;
        }
        if (paused) {
            return;
        }
        double energy = ImtData.getExactEnergy(glasses);
        if (lastEnergy < 0) {
            lastEnergy = energy;
            return;
        }
        if (energy > lastEnergy + 1.0e-6) {
            // Hij laadt op (of je zette een andere, vollere bril op): wat we maten zegt niets meer.
            forget();
            lastEnergy = energy;
            return;
        }
        usedNow += lastEnergy - energy;
        lastEnergy = energy;
        if (++ticks >= 20) {
            USED[next] = usedNow;
            next = (next + 1) % SECONDS;
            measured = Math.min(SECONDS, measured + 1);
            ticks = 0;
            usedNow = 0;
        }
    }

    /** Alles vergeten wat we maten (de bril af, een andere bril, opladen, een andere wereld). */
    public static void forget() {
        measured = 0;
        next = 0;
        ticks = 0;
        usedNow = 0;
        lastEnergy = -1;
    }

    /**
     * Hoeveel energie (FE) er nu per seconde echt uit de bril gaat: de middelste van de laatste seconden. Hebben we nog
     * te weinig gemeten (je zette hem net op), of gaat er niets uit, dan wat hij hoort te kosten ({@link #drainPerSecond}).
     */
    public static double usagePerSecond(ItemStack glasses) {
        double expected = drainPerSecond(glasses);
        if (measured < ENOUGH) {
            return expected;
        }
        double median = median(USED, measured);
        return median > 1.0e-6 ? median : expected;
    }

    /** De middelste waarde van de eerste {@code count} getallen (bij een even aantal: het gemiddelde van de twee middelste). */
    static double median(double[] values, int count) {
        double[] sorted = Arrays.copyOf(values, count);
        Arrays.sort(sorted);
        return count % 2 == 1 ? sorted[count / 2] : (sorted[count / 2 - 1] + sorted[count / 2]) / 2;
    }

    /** Hoe lang de batterij nog meegaat bij dit verbruik, bv. "1u 20m" of "4m 10s". */
    public static Component timeLeft(int energy, double drainPerSecond) {
        int seconds = (int) Math.min(Integer.MAX_VALUE, energy / Math.max(0.01, drainPerSecond));
        return seconds >= 3600
                ? Component.translatable("hud.imttech.sys.time_hours", seconds / 3600, seconds % 3600 / 60)
                : Component.translatable("hud.imttech.sys.time_minutes", seconds / 60, seconds % 60);
    }
}
