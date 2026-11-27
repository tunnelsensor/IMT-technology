package com.senne.imttech.client.dev;

import com.senne.imttech.ImtTech;
import com.senne.imttech.client.ImtVolume;
import com.senne.imttech.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Hoofdstuk 140 in de rondleiding met screenshots ({@code gradlew runVisualCheck -Ponly=volume}): de balk "I.M.T
 * Technology" in Opties > Muziek & geluid (vol01: op 50% naast Stem/Spraak; vol02: de uitleg als je erboven hangt; vol03:
 * op uit).
 *
 * Een screenshot laat geen geluid horen, dus de ronde rekent ook na of de geluidsmotor echt met de stand van de balk
 * vermenigvuldigt, en schrijft dat in het logboek (zoek op "volumebalk"): op 50% is een geluid van de mod half zo sterk en
 * een geluid van Minecraft even sterk als altijd; op uit begint een geluid van de mod niet eens, een geluid van Minecraft
 * wel.
 */
final class VolumeTour {
    private VolumeTour() {}

    /** Wat de ronde bij 50% zag, om het samen met de uitkomst bij "uit" in één regel te schrijven. */
    private static String atHalf = "";

    static void tour(DevScript t) {
        t.step(0, () -> ImtVolume.set(ImtVolume.DEFAULT));
        t.step(5, () -> atHalf = measure());
        t.step(5, () -> ImtVolume.set(0.0));
        t.step(5, () -> ImtTech.LOGGER.info("[visual check] volumebalk op 50%: {} | op uit: {}", atHalf, measure()));
        t.step(5, () -> ImtVolume.set(ImtVolume.DEFAULT));
        t.open(10, () -> new SoundOptionsScreen(null, Minecraft.getInstance().options));
        t.step(5, () -> HowToTour.mouseTo(1, 1));
        t.shot(8, "vol01_sound_options");
        t.step(0, VolumeTour::hover);
        t.shot(6, "vol02_tooltip");
        t.step(0, () -> HowToTour.mouseTo(1, 1));
        t.close(5);
        t.step(5, () -> ImtVolume.set(0.0));
        t.open(10, () -> new SoundOptionsScreen(null, Minecraft.getInstance().options));
        t.shot(8, "vol03_off");
        // Terug naar de standaardstand voor het scherm dichtgaat: bij het sluiten wordt het bestand bewaard.
        t.step(0, () -> ImtVolume.set(ImtVolume.DEFAULT));
        t.close(5);
    }

    /** De muis op onze schuif (voor de uitleg). */
    private static void hover() {
        if (!(Minecraft.getInstance().screen instanceof SoundOptionsScreen screen) || ImtVolume.shown() == null) {
            ImtTech.LOGGER.warn("[visual check] volumebalk: de schuif staat niet in het geluidsscherm");
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof OptionsList list) {
                AbstractWidget slider = list.findOption(ImtVolume.shown());
                if (slider == null) {
                    ImtTech.LOGGER.warn("[visual check] volumebalk: de schuif staat niet in de lijst");
                    return;
                }
                HowToTour.mouseTo(slider.getX() + slider.getWidth() * 0.75, slider.getY() + slider.getHeight() / 2.0);
            }
        }
    }

    /** Een geluid van Minecraft dat zich als geluid van de mod meldt (zoals de geluidjes van How it works). */
    private static final class Marked extends SimpleSoundInstance implements ImtVolume.Scaled {
        Marked(SoundEvent sound) {
            super(sound.getLocation(), SoundSource.MASTER, 1.0f, 1.0f, SoundInstance.createUnseededRandom(), false, 0,
                    SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true);
        }
    }

    /**
     * Speelt drie korte geluiden (een van de mod, een van Minecraft, en een van Minecraft dat zich als geluid van de mod
     * meldt) en zegt van elk: begon het, en hoe sterk rekent de geluidsmotor het uit? De fotoronde staat op stil
     * (Hoofdvolume 0), en dan begint er niets: daarom staat het hoofdvolume hier heel even op 1%.
     */
    private static String measure() {
        Minecraft mc = Minecraft.getInstance();
        SoundManager sounds = mc.getSoundManager();
        float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
        sounds.updateSourceVolume(SoundSource.MASTER, 0.01f);
        try {
            java.lang.reflect.Field field = SoundManager.class.getDeclaredField("soundEngine");
            field.setAccessible(true);
            SoundEngine engine = (SoundEngine) field.get(sounds);
            java.lang.reflect.Method strength = SoundEngine.class.getDeclaredMethod("calculateVolume", SoundInstance.class);
            strength.setAccessible(true);
            SoundInstance[] played = {SimpleSoundInstance.forUI(ModSounds.IMT_NOTIFY.get(), 1.0f, 1.0f),
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 1.0f),
                    new Marked(SoundEvents.UI_BUTTON_CLICK.value())};
            String[] names = {"mod", "minecraft", "how-to"};
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < played.length; i++) {
                sounds.play(played[i]);
                boolean started = sounds.isActive(played[i]);
                played[i].resolve(sounds);
                out.append(names[i]).append(started ? " begint" : " begint niet").append(", sterkte ")
                        .append(strength.invoke(engine, played[i])).append(i < played.length - 1 ? "; " : "");
                sounds.stop(played[i]);
            }
            return out.toString();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "kon het niet meten: " + e;
        } finally {
            sounds.updateSourceVolume(SoundSource.MASTER, master);
        }
    }
}
