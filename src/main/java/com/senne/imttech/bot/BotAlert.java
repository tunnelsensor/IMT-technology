package com.senne.imttech.bot;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.program.Op;
import com.senne.imttech.dla.Bodies;
import com.senne.imttech.dla.Noises;
import com.senne.imttech.dla.DlaAlert;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * De meter van een robot of drone (hoofdstuk 60, stap 6, jouw antwoord 7: dezelfde nieuwe woorden voor je eigen robots).
 * Net als bij een DLA-soldaat (DlaSenses) loopt een meter (0-100, {@code robot.alert} / {@code drone.alert}) vol
 * zolang zijn Scan iemand ziet die door het filter van zijn Face Recognition komt: sneller dichtbij of rennend, trager
 * ver weg of sluipend (dezelfde getallen uit {@code [guards]}, met zijn eigen Scan-bereik als afstand).
 *
 * Hoofdstuk 137 (jouw wens: "zorg dat drones of robots je nooit spotten tenzij in hun code een scan pin wordt gebruikt";
 * en je antwoord: "de dingen when spotted moeten weg, het oogje komt er enkel bij een scanpin"):
 * <ul>
 *   <li>de meter loopt alleen met een Scan die zijn programma leest ({@code read(scanPin)}, zie BotPins.scanWorks).
 *       Zonder (geen Scan-module, uit, of nergens gelezen) blijft hij op 0: geen oogje en geen "?" of "!" boven hem;</li>
 *   <li>{@code when spotted:} bestaat niet meer. Een programma kijkt zelf met {@code read(scanPin)} (meteen waar als hij
 *       iemand ziet), en {@code robot.alert} zegt hoe ver de meter is;</li>
 *   <li>{@code when body_seen:} één keer per lichaam dat hij ziet (Bodies; body.x/y/z), ook alleen met die Scan, en net
 *       als een speler alleen aan de voorkant (BotSense.FRONT_HALF) tot zijn Scan-bereik;</li>
 *   <li>{@code when heard:} bij elk geluid binnen zijn bereik (Noises; sound.x/y/z en sound.kind): dat zijn oren, geen
 *       Scan, dus dat blijft zoals het was.</li>
 * </ul>
 * Boven zijn hoofd staat op je scherm hetzelfde "?" of "!" als bij een soldaat, en ook een robot staat in het oogje (zie
 * Watcher in BotEntity en hud/DetectionWidget).
 */
public final class BotAlert {
    private final BotEntity bot;
    private float level;
    private @Nullable Player suspect;
    /** De lichamen die hij al meldde. */
    private final Set<UUID> seenBodies = new HashSet<>();

    BotAlert(BotEntity bot) {
        this.bot = bot;
    }

    /** Zijn meter (0-100). */
    public double level() {
        return level;
    }

    public DlaAlert state() {
        return level >= 100.0f ? DlaAlert.COMBAT : level >= ImtConfig.Guards.SUSPICIOUS_AT ? DlaAlert.SUSPICIOUS : DlaAlert.CALM;
    }

    /** Elke tick terwijl hij aan staat, stroom heeft en zijn programma draait. */
    void tick(ServerLevel level) {
        // Zonder Scan die zijn programma leest, is dit leeg (BotPins.targets): dan zakt de meter.
        List<Player> targets = bot.brain().pins().targets();
        if (targets.isEmpty()) {
            decay();
        } else {
            Player player = targets.getFirst();
            suspect = player;
            this.level = Math.min(100.0f, this.level + (float) rate(player));
        }
        if (bot.tickCount % 10 == 0 && bot.brain().hasTrigger(Op.BODY_SEEN) && bot.brain().pins().scanWorks()) {
            Entity body = Bodies.visible(bot, bot.scanRange(), BotSense.FRONT_HALF, b -> seenBodies.contains(b.getUUID()));
            if (body != null && seenBodies.add(body.getUUID())) {
                BlockPos at = body.blockPosition();
                bot.brain().event(Op.BODY_SEEN, at, Map.of("body.x", (double) at.getX(), "body.y", (double) at.getY(), "body.z", (double) at.getZ()));
            }
        }
        sync();
    }

    /** Uit, leeg, gevloerd of geboeid: de meter zakt. */
    void idle() {
        decay();
        sync();
    }

    private void decay() {
        if (level <= 0) {
            return;
        }
        level = Math.max(0.0f, level - 100.0f / (Math.max(0.5f, ImtConfig.Guards.DECAY_SECONDS) * 20.0f));
        if (level <= 0) {
            suspect = null;
        }
    }

    /** Hoeveel de meter per tick stijgt voor deze speler (zoals DlaSenses.rate, met zijn Scan-bereik als afstand). */
    private double rate(Player player) {
        double range = Math.max(1.0, bot.scanRange());
        double seconds = Mth.lerp(Mth.clamp(bot.distanceTo(player) / range, 0.0, 1.0),
                ImtConfig.Guards.SPOT_SECONDS_NEAR, ImtConfig.Guards.SPOT_SECONDS_FAR);
        double rate = 100.0 / (Math.max(0.1, seconds) * 20.0);
        if (player.isSprinting()) {
            rate *= ImtConfig.Guards.SPRINT_FACTOR;
        } else if (player.isShiftKeyDown() || player.isCrouching()) {
            rate *= ImtConfig.Guards.SNEAK_FACTOR;
        }
        return rate;
    }

    /** Lawaai (Noises): {@code when heard:} met de plek (als blok, zoals robot.x) en de soort. */
    public void hear(Vec3 at, Noises.Kind kind) {
        BlockPos block = BlockPos.containing(at);
        bot.brain().event(Op.HEARD, block, Map.of("sound.x", (double) block.getX(), "sound.y", (double) block.getY(),
                "sound.z", (double) block.getZ(), "sound.kind", kind.word()));
    }

    /**
     * Een nieuw programma (BotBrain.setProgram): alles vergeten, ook de lichamen die hij al meldde. Zo blijft er geen oogje
     * hangen van een programma dat zijn Scan las, als het nieuwe dat niet doet.
     */
    void reset() {
        level = 0;
        suspect = null;
        seenBodies.clear();
        sync();
    }

    private void sync() {
        bot.syncAlert(state(), Math.round(level), suspect == null || level <= 0 ? -1 : suspect.getId());
    }
}
