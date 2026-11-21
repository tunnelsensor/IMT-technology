package com.senne.imttech.breach;

import com.senne.imttech.config.ImtConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * De barsten in blokken (hoofdstuk 10 en 11).
 *
 * Een klap die een blok niet breekt (een frag, of TNT en de satelliet in een zone: zie Blast), geeft het
 * barsten; de volgende klap telt erbij op. Sinds hoofdstuk 11 genezen ze niet meer vanzelf (jouw keuze):
 * ze blijven, ook na een herstart (ze staan in {@link CrackData}), tot je
 * <ul>
 *   <li>ze <b>opvult</b> met Repair Paste: de barsten zijn weg, maar het blok is elke keer
 *       {@link ImtConfig.Repair#PATCH_WEAKER} zwakker (nooit zwakker dan {@link ImtConfig.Repair#PATCH_WEAKEST}); of</li>
 *   <li>het blok <b>vervangt</b>: een nieuw blok is weer helemaal sterk.</li>
 * </ul>
 * Je ziet de barsten zoals wanneer iemand aan een blok hakt.
 */
public final class Cracks {
    private Cracks() {}

    /** Om de zoveel ticks sturen we de barsten opnieuw (je spel laat ze na 400 ticks zelf vallen). */
    private static final int RESEND = 200;

    /** Hoeveel breekpunten dit blok al heeft (0 = geen barsten). */
    public static float damage(ServerLevel level, BlockPos pos) {
        CrackData.Crack crack = CrackData.get(level).at(level, pos);
        return crack == null ? 0 : crack.damage();
    }

    /** Hoe vaak dit blok al geplamuurd is (0 = nooit). */
    public static int patches(ServerLevel level, BlockPos pos) {
        CrackData.Crack crack = CrackData.get(level).at(level, pos);
        return crack == null ? 0 : crack.patches();
    }

    /** Hoe sterk een blok nog is na zoveel keer plamuren: 1 (nooit), 0,85, 0,70... nooit minder dan 0,40. */
    public static float factor(int patches) {
        return Math.max(ImtConfig.Repair.PATCH_WEAKEST, 1.0f - ImtConfig.Repair.PATCH_WEAKER * patches);
    }

    /**
     * Een klap die dit blok niet brak: het heeft nu {@code damage} breekpunten, van de {@code hp} die het
     * kan hebben (zie Blast.strength). Hoe vaak het geplamuurd is, blijft.
     */
    static void crack(ServerLevel level, BlockPos pos, Block block, float damage, float hp) {
        CrackData data = CrackData.get(level);
        CrackData.Crack old = data.at(level, pos);
        data.put(level, pos, new CrackData.Crack(damage, block, old == null ? 0 : old.patches(), old != null && old.reinforced()));
        show(level, pos, damage / hp);
    }

    /**
     * De barsten opvullen (Repair Paste): ze zijn weg, maar het blok is een keer vaker geplamuurd, en dus
     * zwakker. Geeft false als er geen barsten zijn (dan verandert er niets).
     */
    public static boolean patch(ServerLevel level, BlockPos pos) {
        CrackData data = CrackData.get(level);
        CrackData.Crack crack = data.at(level, pos);
        if (crack == null || crack.damage() <= 0) {
            return false;
        }
        data.put(level, pos, new CrackData.Crack(0, crack.block(), crack.patches() + 1, crack.reinforced()));
        hide(level, pos);
        return true;
    }

    // ================================================================ Verstevigen (hoofdstuk 44)

    /**
     * Is dit blok verstevigd met een Reinforcement Plate (zo sterk als obsidiaan, zie Blast.baseStrength)? De kop van een
     * uitgeschoven zuiger hoort bij zijn zuiger (hoofdstuk 159): is de zuiger verstevigd, dan zijn kop ook, ook als de kop
     * zelf al barsten heeft (die staan op de plek van de kop, zonder plaat).
     */
    public static boolean isReinforced(ServerLevel level, BlockPos pos) {
        CrackData data = CrackData.get(level);
        CrackData.Crack crack = data.at(level, pos);
        if (crack != null && crack.reinforced()) {
            return true;
        }
        BlockPos base = pistonBaseOf(level, pos);
        CrackData.Crack baseCrack = base == null ? null : data.at(level, base);
        return baseCrack != null && baseCrack.reinforced();
    }

    /** Staat hier de kop van een zuiger, dan de plek van die zuiger; anders null. */
    public static @org.jetbrains.annotations.Nullable BlockPos pistonBaseOf(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PistonHeadBlock)) {
            return null;
        }
        BlockPos base = pos.relative(state.getValue(PistonHeadBlock.FACING).getOpposite());
        BlockState baseState = level.getBlockState(base);
        return baseState.getBlock() instanceof PistonBaseBlock && baseState.getValue(PistonBaseBlock.EXTENDED)
                && baseState.getValue(PistonBaseBlock.FACING) == state.getValue(PistonHeadBlock.FACING) ? base : null;
    }

    /**
     * Verstevigt dit blok (de Block Reinforcer, of een verstevigd blok-item dat je neerzet): vanaf nu telt het als een
     * sterk blok. Barsten en plamuurbeurten die het al had, blijven. Komt er een ander blok te staan, dan is de
     * versteviging weg (net als barsten); verschuift een zuiger het blok, valt het, of hak je het weg, dan gaat de plaat
     * mee (hoofdstuk 159, zie {@link ReinforcedMoves}).
     */
    public static void reinforce(ServerLevel level, BlockPos pos) {
        CrackData data = CrackData.get(level);
        CrackData.Crack old = data.at(level, pos);
        data.put(level, pos, old != null ? old.reinforce()
                : new CrackData.Crack(0, level.getBlockState(pos).getBlock(), 0, true));
    }

    /** Alle verstevigde blokken binnen {@code radius} blokken van {@code centre} (hooguit {@code max}), voor de bril. */
    public static java.util.List<BlockPos> reinforcedNear(ServerLevel level, BlockPos centre, int radius, int max) {
        java.util.List<BlockPos> found = new java.util.ArrayList<>();
        CrackData data = CrackData.get(level);
        for (Long2ObjectMap.Entry<CrackData.Crack> entry : data.in(level.dimension()).long2ObjectEntrySet()) {
            if (!entry.getValue().reinforced()) {
                continue;
            }
            BlockPos pos = BlockPos.of(entry.getLongKey());
            if (pos.distManhattan(centre) <= radius * 2 && pos.distSqr(centre) <= (double) radius * radius
                    && level.isLoaded(pos) && level.getBlockState(pos).getBlock() == entry.getValue().block()) {
                found.add(pos);
                if (found.size() >= max) {
                    break;
                }
            }
        }
        return found;
    }

    /**
     * Het blok op deze plek is net een ander soort blok geworden ({@code old} werd {@code now}): gebroken, vervangen,
     * opgeblazen... Dat nieuwe blok heeft geen barsten, is nooit geplamuurd en is niet verstevigd. Komt uit
     * mixin/LevelChunkMixin, dus bij élk blok dat ergens verandert: daarom eerst snel kijken of er in deze wereld wel iets
     * bijgehouden wordt.
     *
     * Hoofdstuk 159 (jouw wens: "zorg dat reinforcement plates blijven op blokken die verplaatsen"): twee uitzonderingen,
     * allebei van een zuiger. Wordt het blok een "bewegend blok" (een zuiger die inschuift doet dat ook met zichzelf), dan
     * blijft wat er bewaard staat. En landt er uit zo'n bewegend blok precies het blok dat bewaard staat (een verschoven
     * blok komt aan, de zuiger is terug), dan hoort het erbij. Alleen dan: een gewoon blok dat je neerzet waar ooit een
     * verstevigd blok van dezelfde soort stond, krijgt die oude plaat niet. Wat een zuiger wegduwt, verhuist zelf mee:
     * zie {@link ReinforcedMoves}.
     */
    public static void blockChanged(ServerLevel level, BlockPos pos, BlockState old, BlockState now) {
        CrackData data = CrackData.get(level);
        if (!data.any(level.dimension()) || now.is(Blocks.MOVING_PISTON)) {
            return;
        }
        CrackData.Crack crack = data.stored(level, pos);
        if (crack == null) {
            return;
        }
        if (old.is(Blocks.MOVING_PISTON) && crack.block() == now.getBlock()) {
            showCracks(level, pos, crack); // aangekomen: de barsten zie je nu hier
            return;
        }
        data.remove(level, pos);
        // Hakte een speler het met verkeerd gereedschap, dan krijgt hij de plaat terug (zie ReinforcedMoves.removed).
        ReinforcedMoves.removed(level, pos, crack);
        if (crack.damage() > 0) {
            hide(level, pos);
        }
    }

    /**
     * Vergeet alles over deze plek, zonder dat er iets meegaat met wat eruit valt: een frag of TNT blaast het blok weg
     * (zie Blast), en dan is de plaat ook kapot (hoofdstuk 159, mijn invulling).
     */
    public static void forget(ServerLevel level, BlockPos pos) {
        CrackData.Crack removed = CrackData.get(level).remove(level, pos);
        if (removed != null && removed.damage() > 0) {
            hide(level, pos);
        }
    }

    /** Laat de barsten van dit blok zien (als het er heeft), op de plek waar het nu staat. */
    static void showCracks(ServerLevel level, BlockPos pos, CrackData.Crack crack) {
        if (crack.damage() <= 0) {
            return;
        }
        float hp = Blast.strength(level, pos, level.getBlockState(pos));
        if (hp > 0) {
            show(level, pos, crack.damage() / hp);
        }
    }

    /** De barsten op deze plek weghalen (het blok is er even niet: een zuiger verschuift het). */
    static void hideCracks(ServerLevel level, BlockPos pos) {
        hide(level, pos);
    }

    // ================================================================ Wat je ziet

    /**
     * Een eigen nummer per blok voor de barsten (Minecraft onthoudt per nummer maar één blok). Negatief,
     * zodat het nooit het nummer van een speler of wezen is.
     */
    private static int id(BlockPos pos) {
        return -1 - (Long.hashCode(pos.asLong()) & 0x3FFFFFFF);
    }

    /** Barsten laten zien, van 0 (net een beetje) tot 9 (bijna kapot). */
    private static void show(ServerLevel level, BlockPos pos, float fraction) {
        level.destroyBlockProgress(id(pos), pos, Mth.clamp((int) (fraction * 10), 0, 9));
    }

    private static void hide(ServerLevel level, BlockPos pos) {
        level.destroyBlockProgress(id(pos), pos, -1);
    }

    /**
     * Om de tien seconden alle barsten opnieuw sturen naar wie in de buurt is: anders laat je spel ze na
     * twintig seconden vallen, en zo zie je ook barsten die er al waren voor je kwam.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        // Hoofdstuk 44: wie de Block Reinforcer vasthoudt, krijgt elke seconde de verstevigde blokken in de buurt (zijn
        // bril tekent er een randje om).
        if (event.getServer().getTickCount() % 20 == 0) {
            for (net.minecraft.server.level.ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (BlockReinforcerItem.holds(player)) {
                    // Via ModNetwork.sendTo: een testspeler zonder echte verbinding krijgt niets (anders crasht de server).
                    com.senne.imttech.network.ModNetwork.sendTo(player,
                            new com.senne.imttech.network.ReinforcedBlocksPayload(reinforcedNear(player.serverLevel(),
                                    player.blockPosition(), BlockReinforcerItem.SHOW_RADIUS, BlockReinforcerItem.SHOW_MAX)));
                }
            }
        }
        if (event.getServer().getTickCount() % RESEND != 0) {
            return;
        }
        CrackData data = CrackData.get(event.getServer());
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (Long2ObjectMap.Entry<CrackData.Crack> entry : data.in(level.dimension()).long2ObjectEntrySet()) {
                CrackData.Crack crack = entry.getValue();
                BlockPos pos = BlockPos.of(entry.getLongKey());
                if (crack.damage() <= 0 || !level.isLoaded(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                float hp = Blast.strength(level, pos, state);
                if (hp > 0 && state.getBlock() == crack.block()) {
                    show(level, pos, crack.damage() / hp);
                }
            }
        }
    }
}
