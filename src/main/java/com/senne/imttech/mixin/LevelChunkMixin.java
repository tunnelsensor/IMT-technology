package com.senne.imttech.mixin;

import com.senne.imttech.breach.Cracks;
import com.senne.imttech.light.ArcLampLight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Barsten horen bij één blok (hoofdstuk 11). Komt er op die plek een ander blok te staan, hoe dan ook
 * (gehakt, opgeblazen, vervangen met /setblock...), dan heeft dat nieuwe blok geen barsten en is het nooit
 * geplamuurd. Een blok dat een zuiger verschuift, neemt zijn barsten en versteviging mee (hoofdstuk 159, zie
 * Cracks.blockChanged en PistonBaseBlockMixin).
 *
 * Elk blok dat in een geladen stuk wereld verandert, komt langs {@code LevelChunk.setBlockState}. Die
 * geeft het oude blok terug (of null als er niets veranderde); wij kijken vlak daarna of het een ander
 * soort blok werd. NeoForge heeft daar geen event voor dat altijd komt, vandaar deze mixin (net als
 * FireBlockMixin).
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void imttech$forgetCracks(BlockPos pos, BlockState state, boolean isMoving,
                                        CallbackInfoReturnable<BlockState> info) {
        BlockState old = info.getReturnValue();
        if (old != null && !old.is(state.getBlock())
                && ((LevelChunk) (Object) this).getLevel() instanceof ServerLevel level) {
            Cracks.blockChanged(level, pos, old, state);
        }
    }

    /**
     * Hetzelfde moment, voor de Arc Lamp (9 oktober): houdt het nieuwe blok licht anders tegen dan het oude
     * (je bouwt een muur in het licht, of breekt er een gat in), dan meten de lampen in de buurt hun licht
     * opnieuw, zodat er achter de muur schaduw komt (zie light/ArcLampLight.blockChanged).
     */
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void imttech$arcLampShadows(BlockPos pos, BlockState state, boolean isMoving,
                                          CallbackInfoReturnable<BlockState> info) {
        BlockState old = info.getReturnValue();
        if (old != null) {
            ArcLampLight.blockChanged(((LevelChunk) (Object) this).getLevel(), pos, old, state);
        }
    }

    /**
     * Hetzelfde moment, voor de camerabeelden van overal (hoofdstuk 94): kijkt er iemand met een camera naar dit stukje
     * wereld, dan stuurt de server het opnieuw (een deur ging open, iemand bouwt). Zie security/feed/FeedServer.
     */
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void imttech$cameraFeeds(BlockPos pos, BlockState state, boolean isMoving,
                                       CallbackInfoReturnable<BlockState> info) {
        if (info.getReturnValue() != null && ((LevelChunk) (Object) this).getLevel() instanceof ServerLevel level) {
            com.senne.imttech.security.feed.FeedServer.blockChanged(level, pos);
        }
    }
}
