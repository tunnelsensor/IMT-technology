package com.senne.imttech.client.crystal;

import com.senne.imttech.crystal.CrystalRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** De e-chest hack in jouw spel (hoofdstuk 164): het zwevende kristal en de stralen van de machine (CrystalCradleRenderer). */
public final class CrystalClient {
    private CrystalClient() {}

    /** Bij het opstarten (ImtTechClient). */
    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(CrystalRegistry.CRADLE_ENTITY.get(), CrystalCradleRenderer::new));
        // De balk van de Soul Link (een bossbalk) en elke andere bossbalk schuiven onder het kompas van je bril. LOWEST: als
        // laatste, zodat we niets verschuiven wat een andere mod al geschrapt heeft.
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                com.senne.imttech.client.hud.CompassWidget::onBossPre);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.senne.imttech.client.hud.CompassWidget::onBossPost);
    }
}
