package com.senne.imttech.raven;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Eén stuk van de bunker: vroeger het hele bestand biebia_bunker.nbt, sinds hoofdstuk 51 een zaal uit
 * data/imttech/structure/bunker/ (zie tools/generate_bunker_rooms.py), gedraaid zodat de ingang de berg uit kijkt.
 *
 * In de bestanden staan de soldaten als "data-markeringen": een structuurblok met de tekst
 * raven_soldier. Als Minecraft zo'n blok neerzet, roept het handleDataMarker aan; daar halen
 * we het blok weg en zetten we er een Raven-soldaat neer, met geweer, die nooit verdwijnt.
 */
public class BiebiaBunkerPiece extends TemplateStructurePiece {
    /** De klassieke bunker in één stuk (voor de showcase en wie hem zo wil). */
    public static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "biebia_bunker");
    /** De tekst in de data-markeringen voor een soldaat (zie generate_bunker.py). */
    public static final String SOLDIER = "raven_soldier";

    public BiebiaBunkerPiece(StructureTemplateManager manager, BlockPos origin, Rotation rotation) {
        this(manager, TEMPLATE, origin, rotation);
    }

    /** Een zaal van de bunker (hoofdstuk 51): {@code template} is bv. imttech:bunker/reactor. */
    public BiebiaBunkerPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos origin, Rotation rotation) {
        super(ModStructures.BIEBIA_BUNKER_PIECE.get(), 0, manager, template, template.toString(), settings(rotation), origin);
    }

    /** Terug inladen uit een opgeslagen wereld. */
    public BiebiaBunkerPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructures.BIEBIA_BUNKER_PIECE.get(), tag, manager,
                id -> settings(Rotation.valueOf(tag.getString("Rot"))));
    }

    /** Het bestand van een zaal uit BunkerLayout. */
    public static ResourceLocation template(String hall) {
        return ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "bunker/" + hall);
    }

    // ================================================================ Bunkers van vóór 1 december (hoofdstuk 162)

    /** De structuur van de bunker (zie data/imttech/worldgen/structure). */
    private static final ResourceLocation STRUCTURE = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "biebia_bunker");
    /** Het reactorstuk (hoofdstuk 51): daar komt de stroom van de bunker vandaan, en daar staat de kern. */
    public static final ResourceLocation REACTOR = template(com.senne.imttech.structures.BunkerLayout.REACTOR);
    /**
     * De stukken kabel die tot 1 december in het reactorstuk ontbraken, in de maat van het bestand (zie
     * tools/generate_bunker_rooms.py, build_reactor_piece): het knooppunt boven de twee generatoren, en de kabel van de vloer
     * de zuil op naar het torentje in de hal. Zonder die stukken had in een bunker uit zalen niets stroom.
     */
    private static final java.util.List<BlockPos> REACTOR_CABLES = java.util.List.of(
            new BlockPos(30, 5, 6), new BlockPos(11, 1, 12), new BlockPos(11, 2, 12));

    /**
     * Hoofdstuk 162 (vervolg, 1 december): legt in het reactorstuk van de bunker waar deze kern in staat de stukken kabel die
     * er vóór 1 december niet in kwamen (een bunker die al in je wereld stond). Stroom en netwerk, zoals de rest van de
     * bunker; van niemand, zoals de andere kabels van een gebouw. Een stuk dat er al ligt, blijft zoals het is. Geeft hoeveel
     * stukken er bij kwamen (0 voor een kern die niet in een bunker staat, of een bunker die al klopt).
     */
    public static int addMissingCables(ServerLevel level, BlockPos corePos) {
        StructureStart start = level.structureManager().getStructureWithPieceAt(corePos,
                holder -> holder.unwrapKey().map(id -> id.location().equals(STRUCTURE)).orElse(false));
        if (!start.isValid()) {
            return 0;
        }
        int added = 0;
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof BiebiaBunkerPiece bunker && bunker.getBoundingBox().isInside(corePos)) {
                added += bunker.addMissingCables(level);
            }
        }
        return added;
    }

    /** Hetzelfde voor dit stuk (alleen als het het reactorstuk is). Ook voor de test, die geen echte bunker in de wereld heeft. */
    public int addMissingCables(ServerLevel level) {
        if (!REACTOR.toString().equals(templateName)) {
            return 0;
        }
        int added = 0;
        for (BlockPos local : REACTOR_CABLES) {
            // Zoals de markers van het bestand hun plek in de wereld kregen (zie TemplateStructurePiece.postProcess).
            BlockPos at = StructureTemplate.calculateRelativePosition(placeSettings, local).offset(templatePosition);
            for (com.senne.imttech.energy.CableKind kind : new com.senne.imttech.energy.CableKind[] {
                    com.senne.imttech.energy.CableKind.POWER, com.senne.imttech.energy.CableKind.NETWORK}) {
                if (com.senne.imttech.energy.Cables.add(kind, level, at)) {
                    added++;
                }
            }
        }
        return added;
    }

    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random,
                                    BoundingBox box) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (RavenRoutes.isSoldier(name)) {
            // Hoofdstuk 60: achter het woord kan zijn route staan, gedraaid zoals dit stuk.
            spawnSoldier(level, pos, random, RavenRoutes.route(name, pos, placeSettings.getRotation()));
        } else if (RavenRoutes.isEntry(name)) {
            RavenSites.placeEntry(level, pos); // de ingang: hier komt de versterking binnen
        }
    }

    /** Een soldaat die hier op wacht staat: met geweer, en hij verdwijnt niet als je weggaat. */
    public static void spawnSoldier(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        spawnSoldier(level, pos, random, java.util.List.of());
    }

    /** Hetzelfde, met zijn route (hoofdstuk 60): leeg = hij staat op zijn post. */
    public static void spawnSoldier(ServerLevelAccessor level, BlockPos pos, RandomSource random, java.util.List<BlockPos> route) {
        ServerLevel serverLevel = level.getLevel();
        RavenSoldierEntity soldier = ModEntities.RAVEN_SOLDIER.get().create(serverLevel);
        if (soldier == null) {
            return;
        }
        soldier.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        soldier.setPersistenceRequired();
        soldier.setRoute(route);
        level.addFreshEntityWithPassengers(soldier);
    }
}
