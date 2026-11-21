package com.senne.imttech.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.senne.imttech.breach.ReinforcedMoves;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Een verstevigd blok neerzetten (hoofdstuk 159): een blok dat je verstevigd weghakte, onthoudt zijn Reinforcement Plate
 * (zie {@link ReinforcedMoves}), en zet je het weer neer, dan is het verstevigd.
 *
 * In {@code BlockItem.place} zet {@code placeBlock} het blok in de wereld. Vlak ervoor kijken we of het bij een blok van
 * dezelfde soort komt dat al een plaat heeft (een plaat op een plaat); vlak erna (het item is dan nog niet opgebruikt, dus
 * we zien nog of het een plaat draagt) krijgt de plek de plaat, of als NeoForge nog moet zeggen of het neerzetten mag, zodra
 * het dat zegt. Dat werkt voor elk blok-item, ook van Minecraft zelf, vandaar een mixin. {@code require = 0}: vindt Mixin
 * de plek niet (een andere mod veranderde hem), dan crasht het spel niet; het blok staat er dan alleen onverstevigd.
 */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    @WrapOperation(method = "place", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/BlockItem;placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean imttech$placeWithPlate(BlockItem self, BlockPlaceContext context, BlockState state, Operation<Boolean> original) {
        boolean merge = ReinforcedMoves.mergesIntoReinforced(context, state);
        boolean placed = original.call(self, context, state);
        if (placed) {
            ReinforcedMoves.placed(context, state, merge);
        }
        return placed;
    }
}
