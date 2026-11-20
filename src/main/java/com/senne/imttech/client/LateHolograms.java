package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.util.LinkedHashMap;
import java.util.SequencedMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Doorschijnende hologrammen pas tekenen als de kisten er staan (hoofdstuk 139, jouw melding: "when looking at satellite
 * on holotable and behind it are chests, then the satellite image is behind them").
 *
 * <b>Wat ging er mis?</b> Een hologram (de satelliet en de drones boven de holotafel, het blauwe harnas boven de
 * werkbank) is doorschijnend licht. Zulk licht schrijft niet in de "dieptebuffer" (het geheugen waarin je videokaart
 * bijhoudt wat vooraan staat), anders zag je er niets meer doorheen. Minecraft tekent het meteen, terwijl het de blokken
 * met een eigen tekenaar afloopt. Maar kisten (en borden, bedden, shulker boxes en banners) spaart Minecraft op en tekent
 * het pas ná die ronde, in één keer. Een kist die achter het hologram staat, wist dus niet dat er al een hologram voor
 * hing, en werd er gewoon overheen getekend: het hologram leek achter de kist te zitten.
 *
 * <b>Wat doen we nu?</b> De hologrammen sparen we ook op, in onze eigen buffer, en we tekenen ze net ná de kisten
 * (NeoForge zegt wanneer: {@code AFTER_BLOCK_ENTITIES}). Dan klopt de volgorde weer: eerst wat erachter staat, dan het
 * licht ervoor. Een muur of kist die echt vóór het hologram staat, houdt het nog steeds tegen (dat regelt de
 * dieptebuffer), en glas wordt pas daarna getekend, dus door een raam zie je een hologram zoals voorheen.
 *
 * <b>Alleen in de wereld.</b> Dezelfde tekenaars worden ook op andere plekken gebruikt (de animaties van How it works,
 * een scherm), en daar tekent niemand onze buffer op het goede moment. Daarom sparen we alleen op tijdens de ronde
 * langs de blokken ({@link #inBlockPass}); overal elders tekent alles meteen, zoals altijd.
 */
public final class LateHolograms {
    private LateHolograms() {
    }

    /** Per soort tekening een eigen buffer (anders tekende Minecraft de vorige soort meteen als er een nieuwe begon). */
    private static final SequencedMap<RenderType, ByteBufferBuilder> BUFFERS = new LinkedHashMap<>();
    private static final MultiBufferSource.BufferSource SOURCE =
            MultiBufferSource.immediateWithBuffers(BUFFERS, new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE));
    /** De buffer die opspaart: hij maakt voor elke nieuwe soort eerst een eigen buffer aan. */
    private static final MultiBufferSource LATE = type -> {
        BUFFERS.computeIfAbsent(type, t -> new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE));
        return SOURCE.getBuffer(type);
    };

    /** Loopt Minecraft nu de blokken met een eigen tekenaar af (tussen AFTER_ENTITIES en AFTER_BLOCK_ENTITIES)? */
    private static boolean inBlockPass;

    /**
     * De buffer voor het doorschijnende deel van een hologram: tijdens de ronde langs de blokken onze eigen (die later
     * getekend wordt), anders gewoon {@code normal}.
     */
    public static MultiBufferSource buffers(MultiBufferSource normal) {
        return inBlockPass ? LATE : normal;
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            inBlockPass = true; // meteen hierna komen de blokken met een eigen tekenaar
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            inBlockPass = false;
            // De kisten, borden en bedden staan er al. Banners en schilden tekent Minecraft nog iets later: die nu eerst,
            // zodat ook zij onder het hologram komen (ze zijn ondoorzichtig, dus eerder tekenen verandert niets).
            MultiBufferSource.BufferSource main = Minecraft.getInstance().renderBuffers().bufferSource();
            main.endBatch(Sheets.bannerSheet());
            main.endBatch(Sheets.shieldSheet());
            SOURCE.endBatch();
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            // Vangnet: sloeg een andere mod de stap hierboven over, dan tekenen we alsnog (en sparen we niet eeuwig op).
            inBlockPass = false;
            SOURCE.endBatch();
        }
    }
}
