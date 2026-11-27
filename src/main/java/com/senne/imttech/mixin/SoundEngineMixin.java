package com.senne.imttech.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.senne.imttech.client.ImtVolume;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * De volumebalk "I.M.T Technology" (hoofdstuk 140, zie {@link ImtVolume}): de geluidsmotor van Minecraft vermenigvuldigt
 * de sterkte van elk geluid van de mod met de stand van die balk.
 *
 * Minecraft rekent de sterkte van een geluid uit als: het volume waarmee het gespeeld wordt, maal de schuif van zijn
 * soort (Blokken, Spelers...), afgekapt tussen 0 en 1. Wij vermenigvuldigen DAARNA. Dat moet zo: een geluid dat met
 * volume 4 gespeeld wordt (de inslag van de satelliet: zo draagt het ver) zou anders na "maal een half" nog altijd op 1
 * uitkomen, en dus niets zachter zijn.
 *
 * Minecraft rekent die sterkte op twee plekken uit, dus er zijn twee stukjes:
 * <ul>
 *   <li>als een geluid begint ({@code play});</li>
 *   <li>voor wat al speelt: elke tick voor een lus (het zoemen van een rayshield, een sirene), en voor alles zodra iemand
 *       een schuif versleept (ook de onze, zie ImtVolume.set).</li>
 * </ul>
 *
 * Staat in de lijst "client" van imttech.mixins.json: op een server zonder scherm bestaat de geluidsmotor niet.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    /** Voor wat al speelt: de uitkomst van calculateVolume(geluid), maal de balk. */
    @ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
    private float imttech$scalePlaying(float original, SoundInstance sound) {
        return original * ImtVolume.factor(sound);
    }

    /**
     * Voor een geluid dat begint. play gebruikt de andere calculateVolume (die met een volume en een soort, zonder het
     * geluid zelf), dus hier pakken we het geluid uit de argumenten van play: dat is het geluid NA de PlaySoundEvent van
     * NeoForge, dus ook een geluid dat na een flashbang in een demper verpakt is.
     */
    @ModifyExpressionValue(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    private float imttech$scaleStarting(float original, @Local(argsOnly = true) SoundInstance sound) {
        return original * ImtVolume.factor(sound);
    }
}
