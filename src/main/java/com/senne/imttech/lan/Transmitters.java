package com.senne.imttech.lan;

import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.net.CoreNetworkData;
import com.senne.imttech.security.net.Networks;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Hoofdstuk 158: de Interdimensional Transmitters (zie TransmitterBlock).
 *
 * Wat hier gebeurt:
 * <ul>
 *   <li>We onthouden welke transmitters er geladen zijn ({@link #LOADED}), zodat een kern om de twee seconden kan nakijken of
 *       er een met stroom op zijn netwerk staat ({@link #hasOnline}). Dat zet de kern dan in CoreNetworkData, waar een kern in
 *       een andere dimensie (of een bril) het kan lezen zonder iets te laden.</li>
 *   <li>Een transmitter met stroom houdt zijn eigen stuk wereld en dat van zijn kern draaiend, en het net van die kern geladen
 *       ({@link #onServerTick}): anders stond je basis stil zodra je naar een andere dimensie ging (en dan kon de transmitter
 *       zelf zijn stroom ook niet meer betalen). Welke transmitters stroom hadden, staat in CoreNetworkData: na een herstart
 *       weten we het nog, en halen we ze weer op. Zonder stroom houdt hij niets geladen.</li>
 * </ul>
 * Niet tijdens de automatische tests: daar zou een transmitter van een oude test anders stukken wereld van latere tests
 * geladen houden (zoals bij NetworkKeeper en ZoneChunks); de tests kijken {@link #hasOnline} zelf na.
 */
public final class Transmitters {
    private Transmitters() {}

    /** Per dimensie de transmitters waarvan het stuk wereld geladen is. */
    private static final Map<ResourceKey<Level>, Set<BlockPos>> LOADED = new HashMap<>();

    /**
     * Hoe vaak we de kern van een transmitter al ophaalden op de plek waar hij de vorige keer stond, zonder dat de kabel hem
     * daarna vond. Na {@link #WAKE_TRIES} keer vergeten we die plek (nalezing: een transmitter die niet meer aan zijn kern hangt,
     * hield die plek en het hele net van die kern anders voor altijd geladen).
     */
    private static final Map<GlobalPos, Integer> WAKES = new HashMap<>();
    private static final int WAKE_TRIES = 5;

    /** Zo vaak (ticks) vernieuwen we de tickets van de transmitters met stroom. */
    private static final int EVERY = 20;

    /**
     * Het ticket dat een stuk wereld laat draaien (verloopt vanzelf na 5 seconden; elke seconde vernieuwd). Op afstand 1:
     * blokken in dat stuk tikken (de transmitter betaalt zijn stroom, de kern doet zijn werk).
     */
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("imttech_transmitter", Comparator.comparingLong(ChunkPos::toLong), 100);

    static void loaded(ServerLevel level, BlockPos pos) {
        LOADED.computeIfAbsent(level.dimension(), dim -> new HashSet<>()).add(pos.immutable());
    }

    static void unloaded(ServerLevel level, BlockPos pos) {
        Set<BlockPos> set = LOADED.get(level.dimension());
        if (set != null) {
            set.remove(pos);
        }
    }

    /** Afgebroken: hij houdt niets meer geladen. */
    static void removed(ServerLevel level, BlockPos pos) {
        unloaded(level, pos);
        CoreNetworkData.get(level).rememberTransmitterBlock(GlobalPos.of(level.dimension(), pos), false);
    }

    /** Hij betaalde (of niet) zijn stroom: onthouden, voor de tickets en voor na een herstart. */
    static void remember(ServerLevel level, BlockPos pos, boolean online) {
        SecurityCoreBlockEntity core = online ? SecurityCores.deviceCore(level, pos) : null;
        CoreNetworkData.get(level).rememberTransmitterBlock(GlobalPos.of(level.dimension(), pos), online,
                core == null ? null : core.getBlockPos());
    }

    /**
     * Staat er op het netwerk van deze kern een Interdimensional Transmitter met stroom (in een stuk wereld dat geladen is)?
     * Op het netwerk: aan het andere eind van zijn netwerkkabel, of (met {@code [network] required = false}) in het gebied
     * van de kern.
     */
    public static boolean hasOnline(ServerLevel level, SecurityCoreBlockEntity core) {
        for (BlockPos pos : List.copyOf(LOADED.getOrDefault(level.dimension(), Set.of()))) {
            if (!Networks.ready(level, pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TransmitterBlock && state.getValue(TransmitterBlock.ONLINE)
                    && SecurityCores.deviceCore(level, pos) == core) {
                return true;
            }
        }
        return false;
    }

    /**
     * Elke seconde: de transmitters die stroom hadden, houden hun stuk wereld en dat van hun kern draaiend (en het net van die
     * kern geladen). Een transmitter in een stuk wereld dat nog niet geladen is (na een herstart), halen we op; staat er daar
     * geen transmitter meer, dan vergeten we hem.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 0 || server instanceof net.minecraft.gametest.framework.GameTestServer) {
            return;
        }
        CoreNetworkData network = CoreNetworkData.get(server);
        for (GlobalPos where : List.copyOf(network.transmitterBlocks())) {
            ServerLevel level = server.getLevel(where.dimension());
            if (level == null) {
                network.rememberTransmitterBlock(where, false);
                continue;
            }
            BlockPos pos = where.pos();
            ChunkPos chunk = new ChunkPos(pos);
            level.getChunkSource().addRegionTicket(TICKET, chunk, 1, chunk);
            if (!Networks.ready(level, pos)) {
                continue; // laadt nog; de volgende ronde kijken we
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TransmitterBlock) || !state.getValue(TransmitterBlock.ONLINE)) {
                network.rememberTransmitterBlock(where, false);
                continue;
            }
            SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, pos);
            if (core == null) {
                // Na een herstart is het net naar de kern nog niet geladen, en dan vindt de kabel hem niet: haal de kern op waar
                // hij de vorige keer stond (nalezing). Is hij geladen, dan laadt NetworkKeeper zijn net, en de volgende ronde
                // vindt de transmitter hem weer langs de kabel.
                BlockPos stored = network.transmitterCore(where);
                if (stored != null) {
                    int tries = WAKES.merge(where, 1, Integer::sum);
                    boolean gone = Networks.ready(level, stored) && !(level.getBlockEntity(stored) instanceof SecurityCoreBlockEntity);
                    if (gone || tries > WAKE_TRIES) {
                        network.forgetTransmitterCore(where); // er staat daar geen kern meer, of de kabel vindt hem niet meer
                        WAKES.remove(where);
                    } else {
                        ChunkPos coreChunk = new ChunkPos(stored);
                        level.getChunkSource().addRegionTicket(TICKET, coreChunk, 1, coreChunk);
                        if (Networks.ready(level, stored) && level.getBlockEntity(stored) instanceof SecurityCoreBlockEntity found) {
                            NetworkKeeper.keepLoaded(level, found);
                        }
                    }
                }
            } else {
                WAKES.remove(where);
                ChunkPos coreChunk = new ChunkPos(core.getBlockPos());
                level.getChunkSource().addRegionTicket(TICKET, coreChunk, 1, coreChunk);
                NetworkKeeper.keepLoaded(level, core);
            }
        }
    }

    /** Bij het afsluiten van de server: alles vergeten (de lijst in CoreNetworkData blijft bewaard). */
    public static void clear() {
        LOADED.clear();
        WAKES.clear();
    }
}
