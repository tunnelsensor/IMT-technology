package com.senne.imttech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.senne.imttech.client.ImtVolume;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import org.apache.commons.lang3.ArrayUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * De volumebalk "I.M.T Technology" (hoofdstuk 140, zie {@link ImtVolume}) tussen de schuiven van Minecraft, in Opties >
 * Muziek & geluid.
 *
 * Dat scherm vraagt zijn schuiven (alle soorten geluid behalve "Hoofdvolume") op als één rijtje en zet ze twee aan twee
 * neer. Het zijn er negen, dus naast de laatste ("Stem/Spraak") is een plek vrij: wij hangen onze schuif achteraan dat
 * rijtje, en hij komt precies daar.
 *
 * {@code require = 0}: lukt dit niet (een andere mod heeft dit scherm veranderd), dan start het spel gewoon, en zet
 * ImtVolume.onScreenInit de schuif onderaan in hetzelfde scherm.
 */
@Mixin(SoundOptionsScreen.class)
public abstract class SoundOptionsScreenMixin {
    @ModifyReturnValue(method = "getAllSoundOptionsExceptMaster", at = @At("RETURN"), require = 0)
    private OptionInstance<?>[] imttech$addVolumeSlider(OptionInstance<?>[] original) {
        return ArrayUtils.add(original, ImtVolume.option());
    }
}
