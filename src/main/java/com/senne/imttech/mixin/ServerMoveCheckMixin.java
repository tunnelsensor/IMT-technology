package com.senne.imttech.mixin;

import com.senne.imttech.suit.SuitMoveCheck;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * De snelheidscontrole van de server, voor wie met het harnas vliegt (hoofdstuk 139; de uitleg staat in
 * {@link SuitMoveCheck}).
 *
 * In {@code handleMovePlayer} (daar komt elk bericht "ik sta nu hier" van je spel binnen) staat de grens als een vast
 * getal: 100 (10 blokken in het kwadraat), en 300 voor de elytra. Dat ene getal 100 laten we hier langs onze eigen
 * regel lopen. NeoForge heeft hier geen event voor, vandaar een mixin.
 *
 * {@code require = 0}: vindt Mixin dat getal niet (een andere mod heeft dezelfde plek al aangepast, of een latere versie
 * van Minecraft ziet er anders uit), dan slaat het deze aanpassing over in plaats van het spel te laten crashen. Je
 * hebt dan weer de gewone grens.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerMoveCheckMixin {
    @Shadow
    public ServerPlayer player;

    @ModifyConstant(method = "handleMovePlayer", constant = @Constant(floatValue = 100.0F), require = 0)
    private float imttech$suitFlightAllowance(float allowance) {
        return SuitMoveCheck.allowance(this.player, allowance);
    }
}
