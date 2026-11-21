package com.senne.imttech.client.gas;

import com.senne.imttech.client.weapons.GrenadeRenderer;
import com.senne.imttech.gas.GasRegistry;
import com.senne.imttech.guns.Gear;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Het gifgas in jouw spel (hoofdstuk 160): de Poison Grenade als bol (dezelfde tekenaar als de andere granaten), het gasmasker
 * op elk gezicht, en het losse model van het gedragen masker. De groene wolk zelf tekent client/weapons/SmokeView.
 */
public final class GasClient {
    private GasClient() {}

    /** Bij het opstarten (ImtTechClient). */
    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(GasRegistry.POISON_GRENADE_ENTITY.get(), GrenadeRenderer::new));
        modEventBus.addListener(GasClient::addLayers);
        modEventBus.addListener((ModelEvent.RegisterAdditional event) -> event.register(MaskLayer.WORN));
    }

    /** Het gasmasker op elke speler (brede en smalle huid). */
    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new MaskLayer<>(renderer, (AbstractClientPlayer player) -> Gear.mask(player)));
            }
        }
    }
}
