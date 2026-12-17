package com.senne.imttech.mixin;

import com.senne.imttech.redstone.RelayPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * De kop van een zuiger blijft alleen staan als er een gewone zuiger achter zit (zo kijkt het spel dat na). Een relay piston
 * (hoofdstuk 166) is er ook zo een: zonder dit verdween zijn kop meteen weer.
 *
 * {@code require = 0}: vindt Mixin de plek niet (een andere mod veranderde hem), dan crasht het spel niet; de kop van een
 * relay piston verdwijnt dan, en hij werkt niet meer.
 */
@Mixin(PistonHeadBlock.class)
public abstract class PistonHeadBlockMixin {
    @Inject(method = "isFittingBase", at = @At("HEAD"), cancellable = true, require = 0)
    private void imttech$relayPistonBase(BlockState head, BlockState base, CallbackInfoReturnable<Boolean> info) {
        if (base.getBlock() instanceof RelayPistonBlock && base.getValue(PistonBaseBlock.EXTENDED)
                && base.getValue(PistonBaseBlock.FACING) == head.getValue(PistonHeadBlock.FACING)) {
            info.setReturnValue(true);
        }
    }
}
