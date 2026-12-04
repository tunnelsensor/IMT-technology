package com.senne.imttech.structures;

import com.senne.imttech.ImtTech;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Hoofdstuk 165b: de nieuwe bunker van Biebia's blijft helemaal "lopen" zolang er een speler in is. De bunker is ongeveer
 * 150 blokken lang; sta je bij het luik, dan ligt de kern (met de programma's die het luik en de poorten openen), de
 * stroomkamer en de serverruimte vaak buiten het stuk wereld dat Minecraft rond jou laat draaien. Dan deed een lezer bij de
 * ingang niets.
 *
 * <p>Elke seconde kijken we of een speler in een kamer van zo'n bunker staat; zo ja, dan draaien alle stukken wereld van die
 * bunker nog 5 seconden mee (een ticket dat vanzelf verloopt, zoals bij een desktop op afstand). Ga je weg, dan stopt het.
 */
public final class BuildingKeeper {
    private BuildingKeeper() {}

    /** De gebouwen die als één geheel draaien zolang er iemand in is. */
    private static final Set<ResourceLocation> KEPT = Set.of(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "raven_bunker"));

    /** Zo vaak (ticks) kijken we. */
    private static final int EVERY = 20;

    /** Het ticket: niveau 31 (alles draait, ook wezens), verloopt na 5 seconden. */
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("imttech_building", Comparator.comparingLong(ChunkPos::toLong), 100);

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 0) {
            return;
        }
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null || level.players().isEmpty()) {
            return;
        }
        Set<Long> done = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            StructureStart start = level.structureManager().getStructureWithPieceAt(player.blockPosition(),
                    holder -> holder.unwrapKey().map(id -> KEPT.contains(id.location())).orElse(false));
            if (start.isValid() && done.add(start.getChunkPos().toLong())) {
                keep(level, start);
            }
        }
    }

    /** Alle stukken wereld van dit gebouw de volgende 5 seconden laten draaien. */
    public static void keep(ServerLevel level, StructureStart start) {
        Set<Long> chunks = new HashSet<>();
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox box = piece.getBoundingBox();
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    if (chunks.add(ChunkPos.asLong(x, z))) {
                        ChunkPos pos = new ChunkPos(x, z);
                        level.getChunkSource().addRegionTicket(TICKET, pos, 2, pos);
                    }
                }
            }
        }
    }
}
