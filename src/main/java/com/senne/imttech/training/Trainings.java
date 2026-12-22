package com.senne.imttech.training;

import com.senne.imttech.security.SecurityCoreBlockEntity;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * De app Training op de desktop (hoofdstuk 26), aan de kant van de server: wat hij laat zien (de training die nu bezig
 * is, en de rapporten), en de knop Stop.
 *
 * Sinds hoofdstuk 154 (en de open bug van hoofdstuk 139: "het inbreekblok start alleen in je eigen basis, je kunt niet
 * buiten starten") start je hier ook een training: met de instellingen van de kern, en jij bent de trainee. De desktop
 * open je ook op afstand met je Hacking Laptop, dus zo begin je een inbraakoefening van buiten je basis. Jouw antwoord
 * van 20 november: "Vanaf buiten, remote via de laptop". De Training Start-blokken werken nog (ze verdwijnen met de rest
 * van hoofdstuk 154).
 */
public final class Trainings {
    private Trainings() {}

    /** Voor de desktop: "now" (de training bij deze kern, of leeg) en "reports" (de nieuwste eerst). */
    public static CompoundTag snapshot(ServerLevel level, SecurityCoreBlockEntity core) {
        CompoundTag data = new CompoundTag();
        Training.Session session = Training.at(level, core.getBlockPos());
        if (session != null) {
            CompoundTag now = new CompoundTag();
            now.putString("name", session.settings().name());
            now.putString("kind", session.settings().kind().title()); // hoofdstuk 27: "Break-in drill"
            now.putString("trainee", session.traineeName());
            now.putString("mode", session.settings().mode().title());
            now.putBoolean("running", session.running());
            now.putInt("lives", session.lives());
            now.putInt("max", session.settings().lives());
            // Lethal (19 oktober) heeft geen levens: dan toont de app de gezondheid van de trainee.
            net.minecraft.server.level.ServerPlayer trainee = level.getServer().getPlayerList().getPlayer(session.trainee());
            if (!session.settings().mode().usesLives() && trainee != null) {
                now.putInt("health", (int) Math.ceil(trainee.getHealth()));
                now.putInt("maxHealth", (int) Math.ceil(trainee.getMaxHealth()));
            }
            now.putInt("hits", session.hits());
            now.putLong("ticks", session.ticks(level.getGameTime()));
            now.putInt("limit", session.settings().seconds());
            data.put("now", now);
        }
        ListTag reports = new ListTag();
        List<TrainingReport> list = core.trainingReports();
        for (int i = list.size() - 1; i >= 0; i--) {
            TrainingReport report = list.get(i);
            CompoundTag tag = report.save();
            tag.putBoolean("passed", report.result().passed());
            tag.putString("text", report.result().text());
            reports.add(tag);
        }
        data.put("reports", reports);
        // Hoofdstuk 155: de spydrone-rapporten op deze kern, de nieuwste eerst (zoveel als je wilt).
        ListTag spies = new ListTag();
        List<com.senne.imttech.spy.SpyReport> spyList = core.spyReports();
        for (int i = spyList.size() - 1; i >= 0; i--) {
            spies.add(spyList.get(i).save());
        }
        data.put("spy", spies);
        // Hoofdstuk 154: waarmee de knop Start een training begint.
        data.put("start", core.trainingSettings().save());
        return data;
    }

    /**
     * Mag deze speler hier een training starten of de instellingen veranderen? Dezelfde regel als het Training Start-blok:
     * de eigenaar van de basis, zijn team en vertrouwde spelers. Een desktop open hebben is niet genoeg: wie met een
     * gestolen wachtwoord op afstand inlogt, zou zich anders zelf "trainee" kunnen maken, en dan schiet de basis met
     * trainingsschoten op hem in plaats van echt.
     */
    private static boolean trusted(ServerPlayer player, SecurityCoreBlockEntity core) {
        // De wereld van de KERN: met een Interdimensional Transmitter kan de speler in een andere dimensie zitten.
        return com.senne.imttech.crystal.SoulLink.is(player, core.ownerId()) || core.getLevel() instanceof ServerLevel level
                && com.senne.imttech.security.BaseTrust.trustedHere(level, core.getBlockPos(), player);
    }

    private static final String NOT_TRUSTED = "Only the owner of this base, their team and trusted players can start a training";

    /**
     * De knoppen naast Start: andere instellingen (welke soort, trainingsschoten of echt, levens, tijd). Geeft een
     * foutmelding (Engels) of null.
     */
    public static @org.jetbrains.annotations.Nullable String set(ServerPlayer player, SecurityCoreBlockEntity core, CompoundTag wanted) {
        if (!trusted(player, core)) {
            return NOT_TRUSTED;
        }
        if (core.getLevel() instanceof ServerLevel level && Training.at(level, core.getBlockPos()) != null) {
            return "A training is running: stop it first";
        }
        core.setTrainingSettings(Training.Settings.load(wanted));
        return null;
    }

    /** De knop Start: een training bij deze kern met zijn instellingen; wie klikt, is de trainee. Geeft de melding. */
    public static Reply start(ServerPlayer player, SecurityCoreBlockEntity core) {
        ServerLevel level = player.serverLevel();
        if (core.getLevel() != level) {
            return new Reply("You must be in the same dimension as the base to train there", true);
        }
        if (!trusted(player, core)) {
            return new Reply(NOT_TRUSTED, true);
        }
        Training.Settings settings = core.trainingSettings();
        String error = Training.start(level, core, player, settings, null);
        if (error != null) {
            return new Reply(error, true);
        }
        Training.Kind kind = settings.kind();
        return new Reply(kind.drill()
                ? kind.title() + " " + settings.name() + ": get ready, soon your base treats you as an intruder"
                : "Training " + settings.name() + ": get ready, you are the trainee"
                + (player.isCreative() ? " (in creative nobody shoots at you)" : ""), false);
    }

    /** Een melding voor de taakbalk, en of het een weigering is (dan rood). */
    public record Reply(String text, boolean refused) {}

    /** De knop Stop: de training bij deze kern stopt. Geeft de melding voor de taakbalk. */
    public static String stop(ServerPlayer player, SecurityCoreBlockEntity core) {
        Training.Session session = Training.at(player.serverLevel(), core.getBlockPos());
        if (session == null) {
            return "No training is running";
        }
        Training.end(player.serverLevel(), session, Training.Result.STOPPED);
        return "Training " + session.settings().name() + " stopped";
    }
}
