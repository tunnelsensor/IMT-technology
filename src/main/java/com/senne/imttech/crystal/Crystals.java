package com.senne.imttech.crystal;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * De e-chest hack (hoofdstuk 164), jouw wens: "e-chest hack, dit wordt magie gecombineerd met technologie, je moet naar de end
 * om een crystal te halen, dit vind je in een kamer in een nieuwe structure die heel goed beveiligd is, in die kamer staat er
 * een setup met langs elke kant een laser in de crystal gericht, als je dan een bloed druppel (dit krijg je door een speler te
 * killen en het uit de body te halen) in het crystal gooit krijg je access naar die speler voor 10 sec, als je dan een e-chest
 * opent is dat niet meer de jouwe maar die van die speler".
 *
 * Waar alles staat:
 * <ul>
 *   <li>{@link CrystalRegistry}: het Soul Crystal, de Blood Drop, de Crystal Cradle en de Focus Laser.</li>
 *   <li>{@link CrystalCradleBlockEntity}: de machine (laden, bloed erin, onstabiel, ontploffen of overnemen).</li>
 *   <li>{@link SoulLink}: de overname zelf, en de vraag "is deze speler de eigenaar?" voor de rest van de mod.</li>
 *   <li>{@link StolenChest}: de ender chest van de ander.</li>
 *   <li>body/PlayerBodies.takeBlood: het bloed uit het lichaam van een speler die door een speler gedood is.</li>
 *   <li>structures/EndLabStructure: het End Lab van Biebia's, waar het kristal ligt.</li>
 * </ul>
 * Deze klasse meldt alleen alles aan bij het opstarten.
 */
public final class Crystals {
    private Crystals() {}

    public static void register(IEventBus modEventBus) {
        CrystalRegistry.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> SoulLink.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> StolenChest.onRightClick(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> StolenChest.onLogout(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.LoadFromFile event) -> StolenChest.onLoad(event));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            SoulLink.clear();
            StolenChest.clear();
        });
    }
}
