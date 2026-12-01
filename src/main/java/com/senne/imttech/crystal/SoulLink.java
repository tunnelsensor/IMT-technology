package com.senne.imttech.crystal;

import com.senne.imttech.config.ImtConfig;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * De overname zelf (hoofdstuk 164, jouw woorden: "krijg je access naar die speler voor 10 sec, als je dan een e-chest opent
 * is dat niet meer de jouwe maar die van die speler"). Zolang een Soul Link loopt, ben je voor de server OOK die andere
 * speler: jouw antwoord van 27 november was "alles dat aan die speler hangt (de e-chest, de security core, en de rest)".
 *
 * <b>Hoe de rest van de mod het merkt</b>: overal waar de mod vraagt "is deze speler de eigenaar?", vraagt hij het via
 * {@link #is(Player, UUID)}. Dat zegt ja als je het zelf bent, en ook als je nu de eigenaar hebt overgenomen. Je blijft dus
 * ook jezelf: je eigen deuren gaan nog open. Zo geldt de overname voor de beveiligingskern en zijn desktop, de zone, de
 * laserwanden, torentjes en robots van die speler, zijn Computers, relais, kasten, RC Cars en zijn bril. De ender chest loopt
 * via {@link StolenChest}.
 *
 * <b>Wat het je kost</b> ("jij kan dood gaan bij de overname van de speler"): elke seconde LINK_DAMAGE schade, dwars door je
 * harnas. Je hebt het zelf in de hand: zet de machine uit en de overname stopt. Hij stopt ook als de tijd om is, als je
 * doodgaat of weggaat, en als de machine uitvalt.
 *
 * De speler die je overneemt, merkt er niets van (jouw antwoord): geen melding, geen geluid bij hem.
 *
 * Boven in je scherm staat een paarse balk met zijn naam en de seconden die je nog hebt (een gewone bossbalk van Minecraft:
 * daar is geen eigen bericht voor nodig).
 */
public final class SoulLink {
    private SoulLink() {}

    /** Eén overname die nu loopt. */
    public static final class Link {
        private final UUID hacker;
        private final UUID target;
        private final String targetName;
        private final ResourceKey<Level> dimension;
        private final BlockPos cradle;
        private final int total;
        private int left;
        private final ServerBossEvent bar;

        private Link(UUID hacker, Blood blood, ResourceKey<Level> dimension, BlockPos cradle, int total) {
            this.hacker = hacker;
            this.target = blood.id();
            this.targetName = blood.name();
            this.dimension = dimension;
            this.cradle = cradle.immutable();
            this.total = total;
            this.left = total;
            this.bar = new ServerBossEvent(title(blood.name(), total), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        }

        /** Wie je nu bent. */
        public UUID target() {
            return target;
        }

        public String targetName() {
            return targetName;
        }

        /** De cradle waar deze overname begon. */
        public BlockPos cradle() {
            return cradle;
        }

        public ResourceKey<Level> dimension() {
            return dimension;
        }

        /** Hoeveel ticks je nog hebt. */
        public int ticksLeft() {
            return left;
        }
    }

    /**
     * Wie nu wie overneemt. Een ConcurrentHashMap: in singleplayer vraagt ook jouw eigen spel (een andere draad) hier soms
     * naar, via dezelfde eigenaar-controles.
     */
    private static final Map<UUID, Link> LINKS = new ConcurrentHashMap<>();

    private static Component title(String name, int ticksLeft) {
        return Component.translatable("crystal.imttech.link.bar", name, String.format(java.util.Locale.ROOT, "%.1f", ticksLeft / 20.0f));
    }

    // ================================================================ Vragen

    /** De overname van deze speler, of null. */
    public static @Nullable Link of(@Nullable Player player) {
        return player == null ? null : LINKS.get(player.getUUID());
    }

    public static @Nullable Link of(UUID hacker) {
        return LINKS.get(hacker);
    }

    /** Wie deze speler nu overneemt, of null. */
    public static @Nullable UUID target(@Nullable Player player) {
        Link link = of(player);
        return link == null ? null : link.target;
    }

    /**
     * Is deze speler {@code owner}: hijzelf, of de speler die hij nu overneemt? Dit is de vraag die de rest van de mod stelt
     * in plaats van {@code player.getUUID().equals(owner)}.
     */
    public static boolean is(@Nullable Player player, @Nullable UUID owner) {
        if (player == null || owner == null) {
            return false;
        }
        if (owner.equals(player.getUUID())) {
            return true;
        }
        Link link = LINKS.get(player.getUUID());
        return link != null && owner.equals(link.target);
    }

    /** Hetzelfde voor een lijst (de vertrouwde spelers van een kern of zone): staat hij erin, of wie hij overneemt? */
    public static boolean in(@Nullable Player player, java.util.function.Predicate<UUID> list) {
        if (player == null) {
            return false;
        }
        if (list.test(player.getUUID())) {
            return true;
        }
        Link link = LINKS.get(player.getUUID());
        return link != null && list.test(link.target);
    }

    /** Hoeveel overnames er nu lopen (voor de tests). */
    public static int count() {
        return LINKS.size();
    }

    // ================================================================ Beginnen en stoppen

    /**
     * Begint de overname: {@code hacker} is nu ook de speler van dit bloed, LINK_SECONDS lang. Geeft de overname terug. Een
     * overname die al liep, stopt eerst.
     */
    public static Link start(ServerPlayer hacker, Blood blood, ServerLevel level, BlockPos cradle) {
        end(hacker.server, hacker.getUUID());
        int ticks = Math.max(20, Math.round(ImtConfig.Crystal.LINK_SECONDS * 20));
        Link link = new Link(hacker.getUUID(), blood, level.dimension(), cradle, ticks);
        link.bar.addPlayer(hacker);
        LINKS.put(hacker.getUUID(), link);
        hacker.displayClientMessage(Component.translatable("crystal.imttech.link.start", blood.name())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        // Alleen de hacker hoort dit (de speler die hij overneemt, merkt niets).
        hacker.playNotifySound(SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.35f, 1.6f);
        return link;
    }

    /** Stopt de overname van deze speler (als er een loopt). Geeft true als er een liep. */
    public static boolean end(MinecraftServer server, UUID hackerId) {
        Link link = LINKS.remove(hackerId);
        if (link == null) {
            return false;
        }
        link.bar.removeAllPlayers();
        ServerPlayer hacker = server.getPlayerList().getPlayer(hackerId);
        if (hacker != null) {
            // Wat open stond dankzij de overname gaat dicht: de ender chest van de ander en de desktop van zijn kern. (Een
            // instelscherm van een apparaat mag openblijven: opslaan kan daarna niet meer, dat kijkt de server na.)
            StolenChest.closeFor(hacker);
            com.senne.imttech.security.os.SecurityOs.closeAfterLink(hacker);
            hacker.displayClientMessage(Component.translatable("crystal.imttech.link.end", link.targetName)
                    .withStyle(ChatFormatting.GRAY), true);
            hacker.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6f, 1.4f);
        }
        return true;
    }

    // ================================================================ Elke tick

    /** Elke tick (alleen de server): de tijd loopt af, de schade tikt, en wie weg is of dood, is zijn overname kwijt. */
    public static void tick(MinecraftServer server) {
        if (LINKS.isEmpty()) {
            return;
        }
        for (Link link : List.copyOf(LINKS.values())) {
            ServerPlayer hacker = server.getPlayerList().getPlayer(link.hacker);
            if (hacker == null || !hacker.isAlive() || hacker.isRemoved() || tooFar(hacker, link)) {
                end(server, link.hacker);
                continue;
            }
            link.left--;
            if (link.left <= 0) {
                end(server, link.hacker);
                continue;
            }
            int elapsed = link.total - link.left;
            link.bar.setProgress(link.left / (float) link.total);
            if (elapsed % 2 == 0) {
                link.bar.setName(title(link.targetName, link.left));
            }
            // Elke volle seconde: de prijs. Gaat hij eraan dood, dan stopt de overname de volgende tick vanzelf.
            if (elapsed % 20 == 0 && ImtConfig.Crystal.LINK_DAMAGE > 0) {
                hacker.invulnerableTime = 0;
                hacker.hurt(CrystalRegistry.linkDamage(hacker.level()), ImtConfig.Crystal.LINK_DAMAGE);
            }
        }
    }

    /** Is de hacker verder van de cradle dan LINK_RANGE (0 = geen grens)? */
    private static boolean tooFar(ServerPlayer hacker, Link link) {
        float range = ImtConfig.Crystal.LINK_RANGE;
        if (range <= 0) {
            return false;
        }
        return hacker.level().dimension() != link.dimension
                || hacker.distanceToSqr(link.cradle.getX() + 0.5, link.cradle.getY() + 0.5, link.cradle.getZ() + 0.5) > range * range;
    }

    /** Alles vergeten (de server stopt). */
    public static void clear() {
        for (Link link : LINKS.values()) {
            link.bar.removeAllPlayers();
        }
        LINKS.clear();
    }
}
