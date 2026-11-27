package com.senne.imttech.client.voice;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Zoekt welk commando uit het woordenboek past bij wat je zei.
 *
 * Zo werkt het:
 * 1. Alles naar kleine letters, zonder leestekens en accenten ("Geïnstalleerd!" → "geinstalleerd").
 * 2. Synoniemen worden hetzelfde woord: "zwerm", "swarm" en "robots" worden allemaal "drones".
 * 3. Onbelangrijke woorden (de, het, alsjeblieft...) vallen weg.
 * 4. Voor elke zin in het woordenboek tellen we hoeveel woorden terugkomen in wat je zei (de
 *    volgorde maakt niet uit: "radar aan" = "activeer de radar"). Kleine verschillen tellen ook
 *    (het oor verstaat soms "marker" voor "markeer").
 * 5. De zin die het best past wint, als hij goed genoeg past.
 *
 * Zeg je twee dingen tegelijk ("scan naar erts en zet de radar aan"), dan krijg je twee commando's.
 *
 * Deze klasse gebruikt niets van Minecraft, zodat je ze los kunt testen.
 */
public final class VoiceMatcher {
    /**
     * Een gevonden commando.
     *
     * @param captured wat je zei op de plek van {..} in de zin (bv. de naam van een plek), of ""
     * @param score    hoe goed het past, van 0 tot 1
     * @param phrase   de zin uit het woordenboek die paste
     * @param anchors  hoeveel vaste woorden die zin heeft (zonder vulwoorden en zonder de invulplek): bij een gelijke
     *                 score wint de zin met de meeste (zie best)
     */
    public record Match(VoiceDictionary.Command command, String captured, double score, String phrase, int anchors) {}

    /** Onder deze score telt een zin niet als herkend. */
    private static final double MIN_SCORE = 0.6;
    /** Bij twee commando's in één zin moet elk deel minstens zo goed passen. */
    private static final double MIN_PART_SCORE = 0.7;
    /** Woorden waarmee je twee commando's aan elkaar plakt. */
    private static final Pattern SPLIT = Pattern.compile("\\s*,\\s*|\\s+(?:en dan|and then|en daarna|daarna|en|and|then|dan)\\s+");

    /** Een woord zoals de matcher het ziet, met de plek van het oorspronkelijke woord (om iets te kunnen invullen). */
    private record Token(String word, int rawFirst, int rawLast) {}

    /**
     * Een zin uit het woordenboek, klaar om te vergelijken.
     *
     * @param fixed de vaste woorden VOOR de invulplek
     * @param slot  de invulplek (bv. "{plek}"), of null
     * @param after de vaste woorden NA de invulplek ("zet {ding} AAN")
     */
    private record Phrase(VoiceDictionary.Command command, String text, List<String> fixed, String slot,
                          List<String> after) {}

    /** Invulplekken voor vrije tekst (berichten): daar halen we niets vooraan weg. */
    private static final Set<String> TEXT_SLOTS = Set.of("{tekst}", "{text}", "{bericht}", "{message}");
    /** Woordjes die we vooraan een naam of plek weghalen: "noem het basis" → "basis". */
    private static final Set<String> NAME_FILLERS = Set.of("de", "het", "een", "the", "a", "an", "it", "hem", "him",
            "this", "dat", "that", "deze", "die", "naar", "to");

    private final Map<String, String> synonyms = new HashMap<>();
    private int longestSynonym = 1;
    private final Set<String> ignore = new HashSet<>();
    private final List<Phrase> phrases = new ArrayList<>();
    /**
     * Onthouden hoe sterk twee woorden op elkaar lijken (of null: elke keer uitrekenen). Alleen voor de controle op dubbele
     * zinnen (VoiceCheck): die vergelijkt elke zin met elke zin, dus dezelfde paren woorden honderdduizenden keren. Voor
     * wat je zegt, onthouden we niets: daar komt elk woord maar één keer langs, en het geheugen zou blijven groeien.
     */
    private final Map<String, Map<String, Double>> remembered;
    /**
     * Ook alleen voor VoiceCheck: in welke zinnen (hun nummer in {@link #phrases}) elk vast woord staat, en per gehoord
     * woord de zinnen met een woord dat erop lijkt. Een zin zonder één woord dat lijkt op iets wat je zei, kan nooit
     * passen: die slaat de controle over, en dat scheelt het meeste werk (van elke zin tegen alle 560 naar een paar
     * tientallen).
     */
    private final Map<String, List<Integer>> phrasesWith = new HashMap<>();
    private final Map<String, int[]> phrasesLike = new HashMap<>();

    public VoiceMatcher(VoiceDictionary dictionary) {
        this(dictionary, false);
    }

    /** @param remember onthoud hoe sterk woorden op elkaar lijken (alleen voor VoiceCheck, zie {@link #remembered}) */
    public VoiceMatcher(VoiceDictionary dictionary, boolean remember) {
        remembered = remember ? new HashMap<>() : null;
        for (VoiceDictionary.Synonym synonym : dictionary.synonyms) {
            List<String> main = normalize(synonym.word());
            if (main.isEmpty()) {
                continue;
            }
            String canonical = String.join("_", main);
            addSynonym(main, canonical);
            for (String other : synonym.synonyms()) {
                addSynonym(normalize(other), canonical);
            }
        }
        for (String word : dictionary.ignore) {
            List<String> normalized = normalize(word);
            if (normalized.size() == 1) {
                ignore.add(normalized.getFirst());
                ignore.add(synonyms.getOrDefault(normalized.getFirst(), normalized.getFirst()));
            }
        }
        for (VoiceDictionary.Command command : dictionary.commands) {
            for (String text : command.phrases) {
                List<String> words = normalize(text);
                // Waar staat de invulplek? ("breng me naar {plek}" achteraan, "zet {ding} aan" in het midden)
                int slotIndex = -1;
                for (int i = 0; i < words.size(); i++) {
                    if (words.get(i).startsWith("{") && words.get(i).endsWith("}")) {
                        slotIndex = i;
                        break;
                    }
                }
                String slot = slotIndex >= 0 ? words.get(slotIndex) : null;
                List<String> beforeWords = slot == null ? words : words.subList(0, slotIndex);
                List<String> afterWords = slot == null ? List.of() : words.subList(slotIndex + 1, words.size());
                List<String> fixed = new ArrayList<>();
                for (Token token : canonical(beforeWords)) {
                    if (!ignore.contains(token.word())) {
                        fixed.add(token.word());
                    }
                }
                List<String> after = new ArrayList<>();
                for (Token token : canonical(afterWords)) {
                    if (!ignore.contains(token.word())) {
                        after.add(token.word());
                    }
                }
                // Minstens één vast woord. Bij een zin met invulplek en maar één vast woord
                // (bv. "zet {ding} aan": "zet" is een vulwoord, dus alleen "aan" blijft over)
                // geven we later een kleine aftrek, zodat een zin die helemaal past altijd wint.
                if (fixed.size() + after.size() >= 1) {
                    if (remembered != null) {
                        int number = phrases.size();
                        for (String word : fixed) {
                            phrasesWith.computeIfAbsent(word, key -> new ArrayList<>()).add(number);
                        }
                        for (String word : after) {
                            phrasesWith.computeIfAbsent(word, key -> new ArrayList<>()).add(number);
                        }
                    }
                    phrases.add(new Phrase(command, text, fixed, slot, after));
                }
            }
        }
    }

    private void addSynonym(List<String> words, String canonical) {
        if (!words.isEmpty()) {
            synonyms.put(String.join(" ", words), canonical);
            longestSynonym = Math.max(longestSynonym, words.size());
        }
    }

    // ---------------------------------------------------------------- Zoeken

    /** Alle commando's in wat je zei (meestal één, soms meer; leeg als niets past). */
    public List<Match> match(String heard) {
        Match whole = best(heard);
        if (whole != null && !whole.captured().isEmpty()) {
            return List.of(whole); // met een ingevulde waarde (bericht, naam...) nooit opsplitsen
        }
        String[] parts = SPLIT.split(heard.toLowerCase(Locale.ROOT).trim());
        if (parts.length >= 2) {
            List<Match> matches = new ArrayList<>();
            Set<VoiceDictionary.Command> seen = new HashSet<>();
            boolean allGood = true;
            for (String part : parts) {
                Match match = best(part);
                if (match == null || match.score() < MIN_PART_SCORE) {
                    allGood = false;
                    break;
                }
                if (seen.add(match.command())) {
                    matches.add(match);
                }
            }
            if (allGood && matches.size() >= 2) {
                return matches;
            }
        }
        return whole == null ? List.of() : List.of(whole);
    }

    /**
     * Het ene commando dat het best past, of null. De hoogste score wint; bij een gelijke score de zin met de meeste vaste
     * woorden; is ook dat gelijk, dan de zin die het eerst in het bestand staat. Dat laatste is een dubbele zin: VoiceCheck
     * zoekt ze op, zodat er geen in het woordenboek komen.
     */
    public Match best(String heard) {
        Match best = null;
        for (Match match : all(heard)) {
            boolean better = best == null
                    || match.score() > best.score() + 1e-9
                    || (Math.abs(match.score() - best.score()) < 1e-9 && match.anchors() > best.anchors());
            if (better) {
                best = match;
            }
        }
        return best;
    }

    /**
     * Elke zin uit het woordenboek die past bij wat je zei (goed genoeg om te tellen), in de volgorde van het bestand.
     * Voor de controle op dubbele zinnen (VoiceCheck): die wil niet alleen de winnaar kennen, maar ook wie er nog meer past.
     */
    public List<Match> all(String heard) {
        List<Token> tokens = new ArrayList<>();
        for (Token token : canonical(normalize(heard))) {
            if (!ignore.contains(token.word())) {
                tokens.add(token);
            }
        }
        List<Match> matches = new ArrayList<>();
        if (tokens.isEmpty()) {
            return matches;
        }
        if (remembered != null) {
            // De controle: alleen de zinnen met een woord dat lijkt op iets wat er gezegd is, in de volgorde van het bestand.
            java.util.BitSet candidates = new java.util.BitSet(phrases.size());
            for (Token token : tokens) {
                for (int number : phrasesLike(token.word())) {
                    candidates.set(number);
                }
            }
            for (int number = candidates.nextSetBit(0); number >= 0; number = candidates.nextSetBit(number + 1)) {
                Phrase phrase = phrases.get(number);
                Match match = phrase.slot() != null ? scoreSlot(phrase, tokens, heard) : score(phrase, tokens);
                if (match != null && match.score() >= MIN_SCORE) {
                    matches.add(match);
                }
            }
            return matches;
        }
        for (Phrase phrase : phrases) {
            Match match = phrase.slot() != null ? scoreSlot(phrase, tokens, heard) : score(phrase, tokens);
            if (match != null && match.score() >= MIN_SCORE) {
                matches.add(match);
            }
        }
        return matches;
    }

    /** De nummers van de zinnen met een vast woord dat op dit woord lijkt (onthouden; alleen voor de controle). */
    private int[] phrasesLike(String heardWord) {
        int[] known = phrasesLike.get(heardWord);
        if (known == null) {
            java.util.BitSet set = new java.util.BitSet(phrases.size());
            for (Map.Entry<String, List<Integer>> entry : phrasesWith.entrySet()) {
                if (similar(entry.getKey(), heardWord) > 0) {
                    entry.getValue().forEach(set::set);
                }
            }
            known = set.stream().toArray();
            phrasesLike.put(heardWord, known);
        }
        return known;
    }

    /**
     * Kent de matcher deze zin van dit commando? Nee als er geen enkel vast woord in overblijft: alleen vulwoorden
     * ("please"), of alleen een invulplek ("{thing}"). Zo'n zin wordt nooit herkend.
     */
    public boolean knows(VoiceDictionary.Command command, String text) {
        for (Phrase phrase : phrases) {
            if (phrase.command() == command && phrase.text().equals(text)) {
                return true;
            }
        }
        return false;
    }

    /** Een gewone zin: hoeveel van zijn woorden komen terug in wat je zei (in welke volgorde ook)? */
    private Match score(Phrase phrase, List<Token> heard) {
        List<String> fixed = phrase.fixed();
        if (fixed.size() == 1 && heard.size() > 3) {
            return null; // één los sleutelwoord telt alleen in een korte zin
        }
        double matched = overlap(fixed, heard);
        double coverage = matched / fixed.size();
        if (coverage < requiredCoverage(fixed.size())) {
            return null;
        }
        double precision = matched / heard.size();
        return new Match(phrase.command(), "", 0.75 * coverage + 0.25 * precision, phrase.text(), fixed.size());
    }

    /**
     * Een zin met een invulplek, bv. "breng me naar {plek}" of "zet {ding} aan". Eerst moeten de
     * vaste woorden in volgorde terugkomen; wat daarna komt (tot aan de woorden NA de invulplek)
     * wordt de ingevulde waarde.
     */
    private Match scoreSlot(Phrase phrase, List<Token> heard, String original) {
        List<String> fixed = phrase.fixed();
        int position = 0;
        double matched = 0;
        int lastRaw = -1;
        int missed = 0;
        for (String word : fixed) {
            int found = -1;
            double similarity = 0;
            for (int i = position; i < heard.size(); i++) {
                similarity = similar(word, heard.get(i).word());
                if (similarity > 0) {
                    found = i;
                    break;
                }
            }
            if (found < 0) {
                missed++;
                continue;
            }
            matched += similarity;
            lastRaw = heard.get(found).rawLast();
            position = found + 1;
        }
        if (missed > (fixed.size() >= 4 ? 1 : 0) || (lastRaw < 0 && !fixed.isEmpty())) {
            return null;
        }
        if (fixed.isEmpty() && phrase.after().isEmpty()) {
            return null; // een zin die alleen uit een invulplek bestaat past op alles
        }
        // Woorden NA de invulplek, bv. het "aan" in "zet {ding} aan". Die moeten er ook zijn;
        // alles tussen de vaste woorden en dat woord is de waarde.
        int captureEnd = Integer.MAX_VALUE;
        if (!phrase.after().isEmpty()) {
            int searchFrom = Math.max(position, 0);
            for (String word : phrase.after()) {
                int found = -1;
                double similarity = 0;
                for (int i = searchFrom; i < heard.size(); i++) {
                    similarity = similar(word, heard.get(i).word());
                    if (similarity > 0) {
                        found = i;
                        break;
                    }
                }
                if (found < 0) {
                    return null; // "aan" niet gezegd: dan is dit niet het juiste commando
                }
                matched += similarity;
                if (captureEnd == Integer.MAX_VALUE) {
                    captureEnd = heard.get(found).rawFirst();
                }
                searchFrom = found + 1;
            }
        }
        String captured = capture(original, lastRaw + 1, captureEnd, !TEXT_SLOTS.contains(phrase.slot()));
        if (captured.isEmpty()) {
            return null;
        }
        int words = fixed.size() + phrase.after().size();
        double coverage = matched / words;
        if (coverage < requiredCoverage(words)) {
            return null;
        }
        // Eén vast woord + een invulplek past op veel zinnen; daarom iets minder punten.
        double anchorPenalty = words <= 1 ? 0.9 : 1.0;
        int captureStart = lastRaw;
        int captureLimit = captureEnd;
        long capturedWords = heard.stream()
                .filter(token -> token.rawFirst() > captureStart && token.rawFirst() < captureLimit).count();
        double precision = Math.min(1.0, (matched + capturedWords) / heard.size());
        return new Match(phrase.command(), captured, (0.75 * coverage + 0.25 * precision) * anchorPenalty, phrase.text(), words);
    }

    /** Hoe goed moeten de woorden van een zin terugkomen? Korte zinnen moeten helemaal passen. */
    private static double requiredCoverage(int words) {
        return words == 1 ? 0.8 : words == 2 ? 0.85 : words == 3 ? 0.66 : 0.7;
    }

    /**
     * Hoeveel woorden van de zin terugkomen in wat je zei: elk woord van de zin mag één gehoord
     * woord "gebruiken", en telt voor hoe goed het lijkt (1 = precies, 0,7-0,9 = bijna).
     */
    private double overlap(List<String> phrase, List<Token> heard) {
        boolean[] used = new boolean[heard.size()];
        double total = 0;
        for (String word : phrase) {
            int bestIndex = -1;
            double bestSimilarity = 0;
            for (int j = 0; j < heard.size(); j++) {
                double similarity = used[j] ? 0 : similar(word, heard.get(j).word());
                if (similarity > bestSimilarity) {
                    bestSimilarity = similarity;
                    bestIndex = j;
                }
            }
            if (bestIndex >= 0) {
                used[bestIndex] = true;
                total += bestSimilarity;
            }
        }
        return total;
    }

    /** similarity(a, b), maar onthouden als deze matcher dat doet (zie {@link #remembered}). */
    private double similar(String a, String b) {
        if (remembered == null || a.equals(b)) {
            return similarity(a, b);
        }
        return remembered.computeIfAbsent(a, key -> new HashMap<>()).computeIfAbsent(b, key -> similarity(a, b));
    }

    /** Hoeveel twee woorden op elkaar lijken: 1 = hetzelfde, 0 = anders. */
    static double similarity(String a, String b) {
        if (a.equals(b)) {
            return 1.0;
        }
        if (a.contains("_") || b.contains("_")) {
            return 0; // synoniemen van meerdere woorden moeten precies kloppen
        }
        int shortest = Math.min(a.length(), b.length());
        int longest = Math.max(a.length(), b.length());
        if (shortest < 4) {
            return 0; // korte woorden zoals "aan" en "uit" moeten precies kloppen
        }
        // Samengestelde woorden: "verkenningsdrone" begint met "verkenning".
        if (shortest >= 5 && (a.startsWith(b) || b.startsWith(a))) {
            return 0.8;
        }
        double needed = longest >= 8 ? 0.7 : 0.75;
        // Je moet minstens zoveel letters veranderen als de woorden in lengte verschillen: is dat al te veel, dan hoeven
        // we het niet uit te rekenen (dezelfde uitkomst, 0, maar veel sneller).
        if (1.0 - (double) (longest - shortest) / longest < needed) {
            return 0;
        }
        double ratio = 1.0 - (double) distance(a, b) / longest;
        return ratio >= needed ? ratio : 0;
    }

    /** Het aantal letters dat je moet veranderen om van a naar b te gaan (Levenshtein-afstand). */
    private static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    // ---------------------------------------------------------------- Woorden klaarmaken

    /** Kleine letters, geen accenten of leestekens: "Geïnstalleerd, oké!" → [geinstalleerd, oke]. */
    static List<String> normalize(String text) {
        String plain = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")      // accenten weg
                .replace("'", "")               // "it's" → "its"
                .replaceAll("[^\\p{L}\\p{N}{}]+", " ")
                .trim();
        return plain.isEmpty() ? List.of() : List.of(plain.split(" "));
    }

    /** Vervangt synoniemen door hun hoofdwoord; de langste synoniemen (meerdere woorden) eerst. */
    private List<Token> canonical(List<String> words) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < words.size()) {
            boolean replaced = false;
            for (int length = Math.min(longestSynonym, words.size() - i); length >= 1 && !replaced; length--) {
                String key = String.join(" ", words.subList(i, i + length));
                String canonical = synonyms.get(key);
                if (canonical != null) {
                    tokens.add(new Token(canonical, i, i + length - 1));
                    i += length;
                    replaced = true;
                }
            }
            if (!replaced) {
                tokens.add(new Token(words.get(i), i, i));
                i++;
            }
        }
        return tokens;
    }

    /**
     * Wat je zei van woord "from" tot woord "to" (de invulplek), zoals je het zei (met
     * hoofdletters), zonder leesteken achteraan. Bij een naam of plek (isName) ook zonder
     * "de/het/it" vooraan.
     */
    /** Is dit een vulwoord (de, het, een, zet...) dat niet bij een naam hoort? */
    private boolean isFiller(String raw) {
        String word = normalize(raw).stream().findFirst().orElse("");
        String canonical = synonyms.getOrDefault(word, word);
        return NAME_FILLERS.contains(word) || ignore.contains(word) || ignore.contains(canonical);
    }

    private String capture(String original, int from, int to, boolean isName) {
        List<String> pieces = new ArrayList<>();
        int index = 0;
        for (String raw : original.trim().split("\\s+")) {
            // Eén oorspronkelijk woord kan meerdere genormaliseerde woorden zijn (bv. "zuid-west").
            int count = normalize(raw).size();
            if (count == 0) {
                continue;
            }
            if (index >= from && index < to) {
                pieces.add(raw);
            }
            index += count;
        }
        // Vulwoorden vooraan weghalen: "zet de lichten" -> "lichten".
        while (isName && !pieces.isEmpty() && isFiller(pieces.getFirst())) {
            pieces.removeFirst();
        }
        // En achteraan: "de val een" (uit "geef de val een puls") -> "val".
        while (isName && !pieces.isEmpty() && isFiller(pieces.getLast())) {
            pieces.removeLast();
        }
        String captured = String.join(" ", pieces).trim();
        return captured.replaceAll("^[\\p{Punct}\\s]+|[\\p{Punct}\\s]+$", "");
    }
}
