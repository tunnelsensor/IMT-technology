package com.senne.imttech.client;

import com.senne.imttech.ImtTech;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

/**
 * De ene volumebalk voor alle geluiden van I.M.T Technology (hoofdstuk 140). Jouw wens: "al de IMT technology sounds zijn
 * vaak heel luid, kun je zorgen dat je dit in instelling kunt aanpassen met een eigen balk en dat standaard alles wat
 * stiller is", en je antwoord waar hij moet staan: in de Minecraft-instellingen, bij Opties > Muziek & geluid.
 *
 * Hoe het werkt, in drie stukjes:
 * <ul>
 *   <li><b>De schuif</b> staat tussen de andere schuiven van Minecraft (naast "Stem/Spraak"). Dat doet
 *       {@code mixin/SoundOptionsScreenMixin}; lukt dat niet (een andere mod heeft dat scherm veranderd), dan zet
 *       {@link #onScreenInit} hem onderaan in hetzelfde scherm.</li>
 *   <li><b>Het getal</b> (0 tot 1, standaard {@link #DEFAULT}) staat in config/imttech-client.toml als {@code imtVolume}.
 *       Het wordt bewaard als je het geluidsscherm sluit, niet bij elk stapje van het slepen. Heb je de schuif aangeraakt,
 *       dan geldt tot je het spel afsluit de schuif, ook als je intussen het bestand met de hand aanpast.</li>
 *   <li><b>Het effect</b>: {@code mixin/SoundEngineMixin} vermenigvuldigt de sterkte van elk geluid van de mod met dat
 *       getal, helemaal aan het eind (na de schuiven van Minecraft zelf). Daardoor hoeven de honderden plekken die een
 *       geluid afspelen niet te veranderen, en wordt ook een geluid dat extra ver draagt (volume 4 bij de satelliet)
 *       gewoon zachter, zonder dat het minder ver draagt.</li>
 * </ul>
 *
 * Wat is "een geluid van de mod"? Alles waarvan de naam met {@code imttech:} begint (elk geluid uit ModSounds), plus wat
 * zichzelf zo noemt met {@link Scaled} (de geluidjes in de animaties van How it works, ook als dat een blokgeluid van
 * Minecraft is). Een geluid dat de mod van Minecraft leent (de klik van een hendel, de bel van een alarm) is voor je spel
 * niet te onderscheiden van datzelfde geluid uit Minecraft, en volgt dus alleen de schuiven van Minecraft.
 *
 * 100% is precies zo hard als vroeger. De stem van I.M.T (client/voice/ImtSpeech) speelt buiten de geluidsmotor van
 * Minecraft om en vermenigvuldigt daarom zelf met {@link #get()}.
 */
public final class ImtVolume {
    private ImtVolume() {}

    /** Waar de schuif begint: de helft, "standaard alles wat stiller". */
    public static final double DEFAULT = 0.5;

    /**
     * Een eigen geluid van de mod dat een geluid van Minecraft afspeelt (How it works): telt ook mee met de balk. Een
     * verpakking om een ander geluid (de demping na een flashbang) geeft hier door wat het geluid erin zegt.
     */
    public interface Scaled {
        default boolean imtScaled() {
            return true;
        }
    }

    /**
     * De stand van de schuif zolang dit spel draait; NaN zolang hij niet aangeraakt is (dan geldt het bestand). Waarom niet
     * altijd het bestand: NeoForge leest een configbestand opnieuw in tot een seconde nadat het bewaard is, en zet dan
     * terug wat er in het geheugen stond. Wie het scherm sluit (bewaren), het meteen weer opent en sleept, zou zijn nieuwe
     * stand zo kwijtraken. Daarom is dit getal de baas, en is het bestand alleen de plek waar het bewaard wordt.
     */
    private static double current = Double.NaN;
    /** Is er gesleept sinds het bestand voor het laatst bewaard is? */
    private static boolean dirty;
    /** De schuif die nu in het geluidsscherm staat (elk scherm krijgt een nieuwe). */
    private static @Nullable OptionInstance<Double> shown;

    /** Hoe hard de geluiden van de mod zijn: 0 (uit) tot 1 (zoals vroeger). */
    public static float get() {
        if (!Double.isNaN(current)) {
            return (float) current;
        }
        return ImtClientConfig.SPEC.isLoaded() ? ImtClientConfig.IMT_VOLUME.get().floatValue() : (float) DEFAULT;
    }

    /** Hoort dit geluid bij de mod (en volgt het dus de balk)? */
    public static boolean applies(SoundInstance sound) {
        if (sound instanceof Scaled scaled) {
            return scaled.imtScaled();
        }
        return ImtTech.MODID.equals(sound.getLocation().getNamespace());
    }

    /** Waarmee de geluidsmotor de sterkte van dit geluid vermenigvuldigt: de stand van de balk, of 1 voor een ander geluid. */
    public static float factor(SoundInstance sound) {
        return applies(sound) ? get() : 1.0f;
    }

    /**
     * De schuif is versleept. Het getal geldt meteen (het bestand volgt bij het sluiten van het scherm), en alles wat nu al
     * speelt, wordt opnieuw uitgerekend. Dat laatste doet Minecraft zelf als we zeggen dat een van zijn eigen schuiven
     * "veranderd" is (naar de waarde die hij al had): daarbij loopt hij elk spelend geluid na, en komt hij dus ook langs
     * onze vermenigvuldiging. Een geluid dat daardoor op 0 uitkomt, stopt, net als bij Minecrafts schuiven.
     */
    public static void set(double value) {
        current = Mth.clamp(value, 0.0, 1.0);
        dirty = true;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().updateSourceVolume(SoundSource.AMBIENT, mc.options.getSoundSourceVolume(SoundSource.AMBIENT));
    }

    /**
     * Een nieuwe schuif voor het geluidsscherm, op de stand van nu. Hij ziet eruit als die van Minecraft ("I.M.T
     * Technology: 50%", en "OFF" op 0), met een uitleg als je erboven hangt.
     */
    public static OptionInstance<Double> option() {
        OptionInstance<Double> option = new OptionInstance<>("soundCategory.imttech",
                OptionInstance.cachedConstantTooltip(Component.translatable("options.imttech.volume.tooltip")),
                (caption, value) -> value == 0.0 ? Options.genericValueLabel(caption, CommonComponents.OPTION_OFF)
                        : Component.translatable("options.percent_value", caption, (int) (value * 100.0)),
                OptionInstance.UnitDouble.INSTANCE, Mth.clamp((double) get(), 0.0, 1.0), ImtVolume::set);
        shown = option;
        return option;
    }

    /** De schuif die nu in het geluidsscherm staat (voor de fotoronde), of null. */
    public static @Nullable OptionInstance<Double> shown() {
        return shown;
    }

    /**
     * Het vangnet: staat onze schuif na het opbouwen van het geluidsscherm niet in de lijst (de mixin is door een andere
     * mod niet toegepast), dan zetten we hem onderaan, over de hele breedte.
     */
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof SoundOptionsScreen)) {
            return;
        }
        for (GuiEventListener child : event.getScreen().children()) {
            if (child instanceof OptionsList list) {
                if (shown == null || list.findOption(shown) == null) {
                    list.addBig(option());
                }
                return;
            }
        }
    }

    /** Het geluidsscherm gaat dicht: nu pas het bestand schrijven (niet bij elk stapje van het slepen). */
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (!(event.getScreen() instanceof SoundOptionsScreen)) {
            return;
        }
        shown = null;
        if (dirty && !Double.isNaN(current) && ImtClientConfig.SPEC.isLoaded()) {
            ImtClientConfig.IMT_VOLUME.set(current);
            ImtClientConfig.SPEC.save();
            dirty = false;
        }
    }
}
