package com.senne.imttech.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.senne.imttech.breach.ReinforcedMoves;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import com.senne.imttech.redstone.RelayPistonBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Een zuiger neemt de Reinforcement Plates (en barsten) mee van wat hij duwt of trekt (hoofdstuk 159, de uitleg staat in
 * {@link ReinforcedMoves}). Een piston door van verstevigde blokken blijft zo verstevigd, hoe vaak hij ook opengaat.
 *
 * In {@code moveBlocks} rekent de zuiger eerst uit welke blokken meegaan ({@code getToPush}). Precies dan, nog vóór er één
 * blok verschuift, halen we weg wat die blokken hadden; als hij klaar is ({@code RETURN}), staat het op hun nieuwe plek.
 * NeoForge heeft een event voor zuigers, maar dat komt vóór dit uitrekenen (en voor een inschuivende zuiger zonder kleefkop
 * ook als er niets meegaat), vandaar een mixin. {@code @Share} geeft de lijst door van het ene stuk naar het andere,
 * binnen dezelfde keer {@code moveBlocks}.
 *
 * {@code require = 0}: heeft een andere mod deze plek al zo veranderd dat Mixin hem niet vindt, dan crasht het spel niet;
 * de platen blijven dan gewoon liggen als vroeger.
 */
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {
    @ModifyExpressionValue(method = "moveBlocks", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToPush()Ljava/util/List;"))
    private List<BlockPos> imttech$liftPlates(List<BlockPos> toPush, Level level, BlockPos pistonPos, Direction facing,
                                                boolean extending, @Share("moves") LocalRef<List<ReinforcedMoves.Move>> moves) {
        if (level instanceof ServerLevel server) {
            moves.set(ReinforcedMoves.beforePush(server, toPush, extending ? facing : facing.getOpposite()));
        }
        return toPush;
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private void imttech$putPlatesDown(Level level, BlockPos pistonPos, Direction facing, boolean extending,
                                       CallbackInfoReturnable<Boolean> info,
                                       @Share("moves") LocalRef<List<ReinforcedMoves.Move>> moves) {
        List<ReinforcedMoves.Move> planned = moves.get();
        if (planned != null && !planned.isEmpty() && level instanceof ServerLevel server) {
            ReinforcedMoves.afterPush(server, planned);
        }
    }

    /**
     * Hoofdstuk 166: een relay piston vraagt niet "staat er redstone op?" maar "heeft I.M.T hem aan gezet?". De rest van de
     * zuiger (duwen, trekken, geluid) blijft die van het spel zelf. Is het hier geen relay piston, dan gebeurt er niets.
     */
    @Inject(method = "getNeighborSignal", at = @At("HEAD"), cancellable = true)
    private void imttech$relayPistonSignal(SignalGetter level, BlockPos pos, Direction facing,
                                           CallbackInfoReturnable<Boolean> info) {
        if ((Object) this instanceof RelayPistonBlock && level instanceof net.minecraft.world.level.BlockGetter getter) {
            BlockState state = getter.getBlockState(pos);
            info.setReturnValue(state.getBlock() instanceof RelayPistonBlock && state.getValue(RelayPistonBlock.ON));
        }
    }
}
