package com.senne.imttech.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Een "accessor": hiermee lezen we drie afgeschermde (private) velden van Minecraft, zonder er iets aan te veranderen
 * (hoofdstuk 139). Het gaat om de melding in de actiebalk, de ene regel tekst net boven je werkbalk: welke tekst er
 * staat, hoe lang hij nog blijft, en of hij van kleur verandert (zoals bij een jukebox).
 *
 * Wie dat nodig heeft: {@code client/hud/WrappedActionBar}, die een te lange melding over meer regels tekent.
 * Staat in de lijst "client" van imttech.mixins.json: op een server zonder scherm bestaat {@link Gui} niet.
 */
@Mixin(Gui.class)
public interface GuiOverlayAccessor {
    /** De melding die nu in de actiebalk staat, of null. */
    @Accessor("overlayMessageString")
    @Nullable Component imttech$overlayMessage();

    /** Hoeveel ticks de melding nog blijft staan (60 als hij net kwam; de laatste 20 vervaagt hij). */
    @Accessor("overlayMessageTime")
    int imttech$overlayTime();

    /** Verandert hij van kleur (de regenboog van "Now playing")? */
    @Accessor("animateOverlayMessageColor")
    boolean imttech$overlayAnimated();
}
