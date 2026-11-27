package com.senne.imttech.client.voice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Brengt een opgeslagen woordenboek naar een nieuwe standaardlijst, zonder je eigen werk weg te gooien (hoofdstuk 140).
 *
 * Je bestand (config/imttech-voice.json) bevat altijd het HELE woordenboek, niet alleen wat jij veranderde. Wie ooit op
 * Opslaan klikte (of wiens brein één zin bijleerde), kreeg daarom nooit meer een nieuw standaardcommando. En het bestand
 * gewoon vervangen zou je eigen zinnen weggooien. Daarom vergelijken we drie woordenboeken:
 * <ul>
 *   <li>{@code saved}: wat in je bestand staat;</li>
 *   <li>{@code old}: de standaardlijst waar je bestand van vertrok (die zit nog in de mod, als voice_dictionary_v4.json);</li>
 *   <li>{@code fresh}: de nieuwe standaardlijst.</li>
 * </ul>
 * Het verschil tussen {@code saved} en {@code old} is jouw werk, en dat blijft: een eigen commando, een zin die je bij een
 * standaardcommando zette, een zin of commando dat je weghaalde, een eigen synoniem. Al het andere wordt de nieuwe
 * standaard. Botst een eigen zin daarna met een nieuwe standaardzin, dan blijft jouw zin en gaat de standaardzin weg: je
 * spel blijft doen wat het deed.
 *
 * Gebruikt niets van Minecraft (zie VoiceCheck), zodat een test het kan draaien.
 */
public final class VoiceUpgrade {
    private VoiceUpgrade() {}

    /**
     * De uitkomst.
     *
     * @param notes wat er onderweg gebeurde dat je moet weten (voor het logboek), één regel per ding
     */
    public record Result(VoiceDictionary dictionary, List<String> notes) {}

    public static Result merge(VoiceDictionary saved, VoiceDictionary old, VoiceDictionary fresh) {
        List<String> notes = new ArrayList<>();
        Map<String, VoiceDictionary.Command> oldByName = byName(old);
        Map<String, VoiceDictionary.Command> freshByName = byName(fresh);
        Map<String, VoiceDictionary.Command> savedByName = byName(saved);
        VoiceDictionary result = new VoiceDictionary();
        result.version = VoiceDictionary.VERSION;

        // --- 1. Wat in je bestand staat, in jouw volgorde.
        for (VoiceDictionary.Command mine : saved.commands) {
            VoiceDictionary.Command was = oldByName.get(mine.name);
            if (was == null) {
                result.commands.add(mine.copy()); // een eigen commando, of iets wat het brein leerde
                continue;
            }
            VoiceDictionary.Command now = freshByName.get(mine.name);
            boolean ownActions = !mine.actions.equals(was.actions) || !mine.reply.equals(was.reply);
            if (now == null || ownActions) {
                // Je gaf dit standaardcommando eigen acties of een eigen antwoord (of de nieuwe standaard heeft het niet
                // meer): dan is het van jou, met jouw zinnen.
                if (now != null || ownActions || !mine.phrases.equals(was.phrases)) {
                    result.commands.add(mine.copy());
                }
                continue;
            }
            VoiceDictionary.Command merged = now.copy();
            for (String gone : was.phrases) {
                if (!mine.phrases.contains(gone)) {
                    merged.phrases.remove(gone); // die haalde je weg: blijft weg
                }
            }
            for (String own : mine.phrases) {
                if (!was.phrases.contains(own) && !merged.phrases.contains(own)) {
                    merged.phrases.add(own); // die zette je erbij: blijft
                }
            }
            result.commands.add(merged);
        }

        // --- 2. Standaardcommando's die nieuw zijn: erbij, op hun plek uit de nieuwe lijst (na het commando dat er daar
        // voor staat). Een oud standaardcommando dat jij verwijderde, komt niet terug.
        int after = -1;
        for (VoiceDictionary.Command now : fresh.commands) {
            int at = indexOf(result, now.name);
            if (at >= 0) {
                after = at;
            } else if (!oldByName.containsKey(now.name) && !savedByName.containsKey(now.name)) {
                after = Math.min(after + 1, result.commands.size());
                result.commands.add(after, now.copy());
            }
        }

        // --- 3. Synoniemen, per hoofdwoord: de nieuwe standaard, plus wat jij erbij zette. Een hoofdwoord dat jij zelf
        // maakte, blijft; een standaardgroep die jij weghaalde, komt niet terug.
        Map<String, VoiceDictionary.Synonym> oldWords = new HashMap<>();
        old.synonyms.forEach(synonym -> oldWords.putIfAbsent(synonym.word(), synonym));
        Map<String, VoiceDictionary.Synonym> savedWords = new HashMap<>();
        saved.synonyms.forEach(synonym -> savedWords.putIfAbsent(synonym.word(), synonym));
        for (VoiceDictionary.Synonym now : fresh.synonyms) {
            VoiceDictionary.Synonym was = oldWords.get(now.word());
            VoiceDictionary.Synonym mine = savedWords.get(now.word());
            if (was != null && mine == null) {
                continue; // deze groep haalde je weg
            }
            Set<String> words = new LinkedHashSet<>(now.synonyms());
            if (mine != null) {
                for (String word : mine.synonyms()) {
                    if (was == null || !was.synonyms().contains(word)) {
                        words.add(word);
                    }
                }
                if (was != null) {
                    for (String word : was.synonyms()) {
                        if (!mine.synonyms().contains(word)) {
                            words.remove(word); // dat woord haalde je uit de groep
                        }
                    }
                }
            }
            result.synonyms.add(new VoiceDictionary.Synonym(now.word(), new ArrayList<>(words)));
        }
        for (VoiceDictionary.Synonym mine : saved.synonyms) {
            if (!oldWords.containsKey(mine.word()) && result.synonyms.stream().noneMatch(synonym -> synonym.word().equals(mine.word()))) {
                result.synonyms.add(mine);
            }
        }

        // --- 4. De woorden die ze negeert: net zo.
        Set<String> ignore = new LinkedHashSet<>(fresh.ignore);
        for (String word : saved.ignore) {
            if (!old.ignore.contains(word)) {
                ignore.add(word);
            }
        }
        for (String word : old.ignore) {
            if (!saved.ignore.contains(word)) {
                ignore.remove(word);
            }
        }
        result.ignore.addAll(ignore);

        // --- 5. Geen dubbele: botst een eigen zin met een standaardzin, dan wint de jouwe.
        for (int pass = 0; pass < 8; pass++) {
            boolean changed = false;
            for (VoiceCheck.Problem problem : VoiceCheck.check(result)) {
                if (problem.kind() != VoiceCheck.Kind.DUPLICATE || problem.other() == null) {
                    continue;
                }
                boolean mineIsDefault = isDefault(freshByName, problem.command(), problem.phrase());
                boolean otherIsDefault = isDefault(freshByName, problem.other(), problem.otherPhrase());
                if (mineIsDefault == otherIsDefault) {
                    continue; // twee eigen zinnen (die had je al), of twee standaardzinnen: het scherm wijst ze aan
                }
                VoiceDictionary.Command loser = mineIsDefault ? problem.command() : problem.other();
                String phrase = mineIsDefault ? problem.phrase() : problem.otherPhrase();
                if (loser.phrases.remove(phrase)) {
                    VoiceDictionary.Command winner = mineIsDefault ? problem.other() : problem.command();
                    notes.add("the default phrase \"" + phrase + "\" of " + loser.name + " was dropped: your own phrase \""
                            + (mineIsDefault ? problem.otherPhrase() : problem.phrase()) + "\" of " + winner.name + " means the same");
                    changed = true;
                    break; // de lijst van problemen klopt niet meer: opnieuw kijken
                }
            }
            if (!changed) {
                break;
            }
        }
        return new Result(result, notes);
    }

    /** Is dit een zin uit de nieuwe standaardlijst (van het standaardcommando met deze naam)? */
    private static boolean isDefault(Map<String, VoiceDictionary.Command> freshByName, VoiceDictionary.Command command,
                                     String phrase) {
        VoiceDictionary.Command standard = freshByName.get(command.name);
        return standard != null && standard.actions.equals(command.actions) && standard.phrases.contains(phrase);
    }

    private static Map<String, VoiceDictionary.Command> byName(VoiceDictionary dictionary) {
        Map<String, VoiceDictionary.Command> map = new HashMap<>();
        dictionary.commands.forEach(command -> map.putIfAbsent(command.name, command));
        return map;
    }

    private static int indexOf(VoiceDictionary dictionary, String name) {
        for (int i = 0; i < dictionary.commands.size(); i++) {
            if (dictionary.commands.get(i).name.equals(name)) {
                return i;
            }
        }
        return -1;
    }
}
