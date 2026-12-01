package com.senne.imttech.client;

import com.senne.imttech.bypass.BypassKitItem;
import com.senne.imttech.logic.CodePanelBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Eén klik = één toets op een codepaneel (hoofdstuk 163, jouw wens: "de code ingeven door visueel er op de klikken").
 *
 * Minecraft herhaalt een rechtsklik om de vier ticks zolang je de knop inhoudt (zo eet je, of zet je blokken naast elkaar).
 * Op een codepaneel zou één iets te lange klik dan "44" worden. Daarom telt hier alleen de eerste: tot je de knop loslaat,
 * houden we de volgende tegen (ze gaan niet eens naar de server). Twee keer hetzelfde cijfer tik je dus met twee klikken.
 *
 * Met de Bypass Kit in je hand doen we niets: die klik is voor de kit (zie InputDeviceBlock.useItemOn).
 */
public final class CodePanelKeys {
    private CodePanelKeys() {}

    /** Deze klik drukte al een toets in (tot je de knop loslaat). */
    private static boolean held;

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK
                || !(mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof CodePanelBlock)
                || player.getMainHandItem().getItem() instanceof BypassKitItem) {
            return;
        }
        if (held) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        held = true;
    }

    /** Knop los: de volgende klik telt weer. */
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!Minecraft.getInstance().options.keyUse.isDown()) {
            held = false;
        }
    }
}
