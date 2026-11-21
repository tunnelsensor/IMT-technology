package com.senne.imttech.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.senne.imttech.breach.CrackData;
import com.senne.imttech.breach.ReinforcedMoves;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Een vallend blok (zand, grind, een aambeeld) neemt zijn Reinforcement Plate en barsten mee (hoofdstuk 159, de uitleg
 * staat in {@link ReinforcedMoves}).
 *
 * <ul>
 *   <li>{@code fall}: aan het begin staat het blok er nog, en halen we van die plek wat het had; aan het eind bestaat het
 *       vallende blok, en dat draagt het mee ({@code @Share} geeft het door, binnen dezelfde keer {@code fall}).</li>
 *   <li>Het enige {@code setBlock} in {@code tick} is het landen: lukt dat, dan hoort het meegedragene bij die plek.</li>
 *   <li>{@code spawnAtLocation}: het kon niet blijven staan (het viel op een fakkel, of te lang) en valt eruit als item.</li>
 * </ul>
 * {@code require = 0}: vindt Mixin een plek niet (een andere mod veranderde hem), dan crasht het spel niet; de plaat is
 * dan weg als het blok valt, zoals vroeger.
 */
@Mixin(FallingBlockEntity.class)
public abstract class FallingBlockEntityMixin {
    @Inject(method = "fall", at = @At("HEAD"), require = 0)
    private static void imttech$liftPlate(Level level, BlockPos pos, BlockState state,
                                          CallbackInfoReturnable<FallingBlockEntity> info,
                                          @Share("crack") LocalRef<CrackData.Crack> crack) {
        if (level instanceof ServerLevel server) {
            crack.set(ReinforcedMoves.liftForFall(server, pos));
        }
    }

    @Inject(method = "fall", at = @At("RETURN"), require = 0)
    private static void imttech$takePlateAlong(Level level, BlockPos pos, BlockState state,
                                               CallbackInfoReturnable<FallingBlockEntity> info,
                                               @Share("crack") LocalRef<CrackData.Crack> crack) {
        if (crack.get() != null) {
            ReinforcedMoves.startFalling(info.getReturnValue(), crack.get());
        }
    }

    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean imttech$landWithPlate(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        boolean placed = original.call(level, pos, state, flags);
        if (placed && level instanceof ServerLevel server) {
            ReinforcedMoves.landed(server, pos, (FallingBlockEntity) (Object) this);
        }
        return placed;
    }

    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity imttech$dropWithPlate(FallingBlockEntity self, ItemLike item, Operation<ItemEntity> original) {
        ItemEntity dropped = original.call(self, item);
        ReinforcedMoves.fellApart(self, dropped);
        return dropped;
    }
}
