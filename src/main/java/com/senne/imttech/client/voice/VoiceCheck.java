package com.senne.imttech.client.voice;

import com.senne.imttech.client.MenuOption;
import com.senne.imttech.imt.ImtAction;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * De controle van het woordenboek (hoofdstuk 140). Jouw wens: "zorg dat geen enkele voicecommande het zelfde kan zijn, add
 * voicecommand GUI beter maken, een warning geven als je zelf de zelfde voicecommands in geeft", en je antwoord van 20
 * november: elke brilfunctie heeft een stemcommando, zonder dubbele, ook niet tussen de standaard.
 *
 * Eén routine voor alles: de test op de standaardlijst, de controle terwijl je in het scherm een zin typt, en de controle
 * voor het opslaan. Zo betekent "dubbel" overal hetzelfde.
 *
 * <b>Wat is dubbel?</b> Niet "dezelfde letters": I.M.T vergelijkt zinnen zonder vulwoorden en met synoniemen ("shields up"
 * en "raise the shield" kunnen voor haar hetzelfde zijn). Daarom vragen we het aan de matcher zelf: we doen alsof je de zin
 * letterlijk zegt, en kijken welk commando hij dan kiest. Een zin is dubbel als een zin van een ANDER commando dan beter
 * past, of even goed met minstens evenveel vaste woorden (dan beslist alleen nog de volgorde in het bestand, en is een van
 * de twee dus dood). Een invulplek ({thing}) vullen we daarbij met een woord dat nergens op lijkt.
 *
 * Deze klasse gebruikt niets van Minecraft (zoals VoiceMatcher), zodat de tests op de testserver haar kunnen draaien.
 */
public final class VoiceCheck {
    private VoiceCheck() {}

    /** Wat er mis is met een zin. */
    public enum Kind {
        /** Een zin van een ander commando betekent voor I.M.T hetzelfde. */
        DUPLICATE,
        /** Er blijft geen enkel woord over: alleen woorden die I.M.T negeert ("please", "the"). */
        NO_ANCHOR,
        /** Alleen een invulplek ({thing}), zonder vast woord ernaast: dat zou op alles passen. */
        ONLY_SLOT
    }

    /**
     * Eén probleem.
     *
     * @param command     het commando van de zin
     * @param phrase      de zin
     * @param other       bij DUPLICATE: het andere commando; anders null
     * @param otherPhrase bij DUPLICATE: de zin van dat andere commando; anders null
     */
    public record Problem(Kind kind, VoiceDictionary.Command command, String phrase,
                          @Nullable VoiceDictionary.Command other, @Nullable String otherPhrase) {}

    /** Wat we op de plek van een invulplek "zeggen": een woord dat op geen enkel echt woord lijkt. */
    private static final String FILLED = "zzqx";

    /** Elk probleem in een woordenboek (leeg = alles in orde). */
    public static List<Problem> check(VoiceDictionary dictionary) {
        VoiceMatcher matcher = new VoiceMatcher(dictionary, true);
        List<Problem> problems = new ArrayList<>();
        for (VoiceDictionary.Command command : dictionary.commands) {
            for (String phrase : command.phrases) {
                Problem problem = problem(matcher, command, phrase);
                if (problem != null) {
                    problems.add(problem);
                }
            }
        }
        return problems;
    }

    /**
     * Mag deze zin bij dit commando? Voor de zin die je in het scherm typt: {@code command} is een commando van
     * {@code dictionary}, en de zin staat er nog niet in. Null = vrij. Het antwoord wijst naar de commando's van
     * {@code dictionary} zelf (niet naar kopieën).
     */
    public static @Nullable Problem checkPhrase(VoiceDictionary dictionary, VoiceDictionary.Command command, String phrase) {
        int index = dictionary.commands.indexOf(command);
        if (index < 0) {
            return null;
        }
        VoiceDictionary copy = dictionary.copy();
        VoiceDictionary.Command target = copy.commands.get(index);
        target.phrases.add(phrase);
        Problem found = problem(new VoiceMatcher(copy, true), target, phrase);
        if (found == null) {
            return null;
        }
        int other = found.other() == null ? -1 : copy.commands.indexOf(found.other());
        return new Problem(found.kind(), command, phrase, other < 0 ? null : dictionary.commands.get(other), found.otherPhrase());
    }

    private static @Nullable Problem problem(VoiceMatcher matcher, VoiceDictionary.Command command, String phrase) {
        List<String> words = VoiceMatcher.normalize(phrase);
        if (words.isEmpty()) {
            return null; // een lege regel is geen zin
        }
        if (!matcher.knows(command, phrase)) {
            boolean slot = words.stream().anyMatch(word -> word.startsWith("{") && word.endsWith("}"));
            return new Problem(slot ? Kind.ONLY_SLOT : Kind.NO_ANCHOR, command, phrase, null, null);
        }
        List<VoiceMatcher.Match> all = matcher.all(phrase.replaceAll("\\{[^}]*}", FILLED));
        // Hoe goed past de zin bij zijn eigen commando (een andere zin van hetzelfde commando mag ook winnen)?
        double own = 0;
        int ownAnchors = 0;
        for (VoiceMatcher.Match match : all) {
            if (same(match.command(), command) && beats(match, own, ownAnchors, false)) {
                own = match.score();
                ownAnchors = match.anchors();
            }
        }
        VoiceMatcher.Match winner = null;
        for (VoiceMatcher.Match match : all) {
            if (same(match.command(), command) || !beats(match, own, ownAnchors, true)) {
                continue;
            }
            if (winner == null || beats(match, winner.score(), winner.anchors(), false)) {
                winner = match;
            }
        }
        return winner == null ? null : new Problem(Kind.DUPLICATE, command, phrase, winner.command(), winner.phrase());
    }

    /** Wint deze zin van een zin met die score en zoveel vaste woorden? Met {@code tie}: ook bij helemaal gelijk. */
    private static boolean beats(VoiceMatcher.Match match, double score, int anchors, boolean tie) {
        if (match.score() > score + 1e-9) {
            return true;
        }
        return Math.abs(match.score() - score) < 1e-9 && (tie ? match.anchors() >= anchors : match.anchors() > anchors);
    }

    /**
     * Hetzelfde commando? Ook twee commando's met dezelfde naam en dezelfde acties tellen als één (het brein kan twee keer
     * "Learned: night_vision_on" hebben aangemaakt): hun zinnen zitten elkaar niet in de weg.
     */
    private static boolean same(VoiceDictionary.Command a, VoiceDictionary.Command b) {
        return a == b || (a.name.equals(b.name) && a.actions.equals(b.actions));
    }

    /**
     * Pakt een vast commando deze naam af? Een apparaat, groep of plek noem je zelf, en je schakelt het met een zin met een
     * invulplek ("turn on {thing}"). Heet je relais "shield", dan wint het vaste commando "shield on" van je bril. Geeft dat
     * commando terug, of null als de naam vrij is (dan komt elke zin van {@code slotAction} met deze naam bij die actie uit).
     */
    public static @Nullable VoiceDictionary.Command nameTakenBy(VoiceDictionary dictionary, VoiceAction slotAction, String name) {
        return nameTakenBy(dictionary, new VoiceMatcher(dictionary, true), slotAction, name);
    }

    /** Zoals hierboven, met een matcher die je al had (voor wie veel namen na elkaar nakijkt). */
    public static @Nullable VoiceDictionary.Command nameTakenBy(VoiceDictionary dictionary, VoiceMatcher matcher,
                                                                VoiceAction slotAction, String name) {
        if (name.isBlank()) {
            return null;
        }
        for (VoiceDictionary.Command command : dictionary.commands) {
            if (command.actions.stream().noneMatch(ref -> ref.action() == slotAction && ref.value().isBlank())) {
                continue;
            }
            for (String phrase : command.phrases) {
                if (!phrase.contains("{") || !matcher.knows(command, phrase)) {
                    continue;
                }
                VoiceMatcher.Match best = matcher.best(phrase.replaceAll("\\{[^}]*}", name));
                if (best != null && !same(best.command(), command)) {
                    return best.command();
                }
            }
        }
        return null;
    }

    /**
     * Welke functies van de bril hebben geen stemcommando (leeg = elke functie heeft er een)? Drie dingen:
     * elke functie in VoiceCoverage (de acties en de opties van het G-menu) wijst naar acties die een commando met een
     * werkende zin hebben; en elke VoiceAction wordt door minstens één commando gebruikt (anders is hij er voor niets).
     */
    public static List<String> uncovered(VoiceDictionary dictionary) {
        VoiceMatcher matcher = new VoiceMatcher(dictionary, true);
        Set<VoiceAction> alive = EnumSet.noneOf(VoiceAction.class);
        for (VoiceDictionary.Command command : dictionary.commands) {
            boolean works = command.phrases.stream().anyMatch(phrase -> !VoiceMatcher.normalize(phrase).isEmpty()
                    && problem(matcher, command, phrase) == null);
            if (works) {
                command.actions.forEach(ref -> alive.add(ref.action()));
            }
        }
        List<String> missing = new ArrayList<>();
        for (ImtAction action : ImtAction.values()) {
            for (VoiceAction needed : VoiceCoverage.of(action)) {
                if (!alive.contains(needed)) {
                    missing.add("ImtAction." + action.name() + " -> " + needed.id());
                }
            }
        }
        for (MenuOption option : MenuOption.values()) {
            for (VoiceAction needed : VoiceCoverage.of(option)) {
                if (!alive.contains(needed)) {
                    missing.add("MenuOption." + option.name() + " -> " + needed.id());
                }
            }
        }
        for (VoiceAction action : VoiceAction.values()) {
            if (!alive.contains(action)) {
                missing.add("VoiceAction." + action.name() + " (no command uses it)");
            }
        }
        return missing;
    }
}
