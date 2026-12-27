package com.senne.imttech.logic.program;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zet bewaarde code van vóór een verandering in de taal om, zodat een oude wereld blijft werken.
 *
 * Hoofdstuk 114 (15 november, jouw wens: "zoals in C#"): de parameters van een def schrijf je nu met het soort-woord
 * vóór de naam en zonder dubbele punt: {@code def open_door(string door, float secs):}. Tot dan was het zoals in Python:
 * {@code def open_door(door: string, secs: float):}. Code die nog zo bewaard is (in een diagram, een robot, een RC Car,
 * een Training End), draaien we bij het laden om. Al de rest blijft staan zoals jij hem schreef: je commentaar en je lege
 * regels.
 *
 * Hoofdstuk 140 (27 november, jouw wens: "bool alarmArmed = false", "zoals dat het bij een functie werkt"): ook een naam
 * krijgt zijn soort-woord ervoor. {@code count: int = 0} wordt bij het laden {@code int count = 0}.
 *
 * Hoofdstuk 137 (jouw antwoord: "de dingen when spotted moeten weg"): {@code when spotted:} bestaat niet meer. Een oud
 * robot- of droneprogramma met zo'n when krijgt die hele when als commentaar ({@code # } ervoor), met twee regels uitleg
 * erboven. Zo laadt het programma gewoon, de rest doet wat het deed, en je ziet in de app Logic wat er stond en wat je nu
 * schrijft. De blokjes van zo'n when laat LogicGraph.load vallen, dus code en blokjes passen nog bij elkaar.
 */
public final class CodeUpgrade {
    private CodeUpgrade() {}

    /**
     * Een regel {@code when spotted:} (ook {@code when spotted():}, met commentaar erachter), helemaal links, zoals elke
     * when. Zonder de {@code \r} van Windows (die halen we er eerst af).
     */
    private static final Pattern SPOTTED_LINE = Pattern.compile("^when[ \\t]+spotted[ \\t]*(\\([ \\t]*\\))?[ \\t]*:[ \\t]*(#.*)?$");
    /** De uitleg boven een when spotted: die commentaar werd. */
    private static final String[] SPOTTED_NOTE = {
            "# \"when spotted:\" no longer exists: a robot only sees you with a Scan its code reads.",
            "# Instead: scanPin = pin(1) at the top, and if read(scanPin): in a when."};

    /** {@code door: string} (een oude parameter): de naam, dan een dubbele punt, dan een soort-woord. */
    private static final Pattern OLD_PARAM = Pattern.compile(
            "(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_]*)\\s*:\\s*(int|float|string|bool)(?![A-Za-z0-9_])");
    /**
     * Een regel met een def: alles tot en met de {@code (}, wat tussen de haakjes staat, en de rest (de {@code ):} en
     * eventueel commentaar). DOTALL zodat een {@code \r} aan het einde (Windows) bij de rest hoort.
     */
    private static final Pattern DEF_LINE = Pattern.compile(
            "^(\\s*def\\s+[A-Za-z_][A-Za-z0-9_]*\\s*\\()([^)]*)(\\).*)$", Pattern.DOTALL);

    /**
     * {@code count: int = 0} (een naam met een soort, zoals van hoofdstuk 43 tot hoofdstuk 140): het inspringen, de naam,
     * een dubbele punt, een soort-woord, en de rest. Alleen aan het begin van een regel, met hooguit spaties tussen de
     * naam en de dubbele punt: zo raakt het nooit iets in een tekst ({@code say("count: int")}), in een f-tekst of in
     * commentaar. De woorden van de taal zelf kunnen geen naam zijn. DOTALL zodat een {@code \r} aan het einde (Windows) bij
     * de rest hoort.
     */
    private static final Pattern OLD_NAME = Pattern.compile(
            "^(\\s*)(?!(?:if|elif|else|while|for|when|def|pass|break|global)\\b)([A-Za-z_][A-Za-z0-9_]*)[ \\t]*:[ \\t]*"
                    + "(int|float|string|bool)(?![A-Za-z0-9_])(.*)$", Pattern.DOTALL);

    /**
     * Eén regel code: {@code count: int = 0} wordt {@code int count = 0}. Alleen als er na het soort-woord niets, een =
     * (geen ==) of commentaar komt: dan was het echt een naam met een soort. Anders dezelfde regel terug.
     */
    static String name(String line) {
        if (line.indexOf(':') < 0) {
            return line;
        }
        Matcher old = OLD_NAME.matcher(line);
        if (!old.matches()) {
            return line;
        }
        String rest = old.group(4).stripLeading();
        boolean declaration = rest.isEmpty() || rest.startsWith("#") || rest.startsWith("=") && !rest.startsWith("==");
        return declaration ? old.group(1) + old.group(3) + " " + old.group(2) + old.group(4) : line;
    }

    /**
     * De parameters van één def, zoals ze tussen de haakjes staan (of in het vak Parameters van een DEF-blokje):
     * {@code door: string, times} wordt {@code string door, times}. Wat al goed staat, blijft hetzelfde.
     */
    public static String params(String text) {
        if (text.indexOf(':') < 0) {
            return text; // de snelle weg: zonder dubbele punt staat er niets ouds
        }
        return OLD_PARAM.matcher(text).replaceAll("$2 $1");
    }

    /**
     * Bewaarde code zoals de taal hem nu wil: de soort-woorden ({@link #types}) en elke {@code when spotted:} als
     * commentaar ({@link #spotted}, hoofdstuk 137). Twee keer omzetten geeft niets nieuws.
     */
    public static String source(String source) {
        return spotted(types(source));
    }

    /**
     * Hoofdstuk 137: elke {@code when spotted:} in deze code wordt commentaar, met alles wat eronder hoort (de regels die
     * inspringen). Lege regels en regels die al commentaar waren, blijven zoals ze zijn; de eerste regel die niet inspringt,
     * hoort er niet meer bij. Erboven komen twee regels uitleg. Elke regel houdt zijn eigen einde (ook {@code \r\n}).
     */
    public static String spotted(String source) {
        if (!source.contains("spotted")) {
            return source; // de snelle weg
        }
        String[] lines = source.split("\n", -1);
        java.util.List<String> out = new java.util.ArrayList<>(lines.length + 4);
        boolean changed = false;
        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            String cr = line.endsWith("\r") ? "\r" : "";
            if (!SPOTTED_LINE.matcher(line.substring(0, line.length() - cr.length())).matches()) {
                out.add(line);
                i++;
                continue;
            }
            changed = true;
            for (String note : SPOTTED_NOTE) {
                out.add(note + cr);
            }
            out.add("# " + line);
            i++;
            while (i < lines.length) {
                String body = lines[i];
                String bare = body.endsWith("\r") ? body.substring(0, body.length() - 1) : body;
                if (bare.isBlank() || bare.stripLeading().startsWith("#")) {
                    out.add(body); // leeg of al commentaar: de when gaat erna misschien nog door
                } else if (bare.charAt(0) == ' ' || bare.charAt(0) == '\t') {
                    out.add("# " + body);
                } else {
                    break; // de volgende when, def of naam helemaal links
                }
                i++;
            }
        }
        return changed ? String.join("\n", out) : source;
    }

    /**
     * Elke def-regel in deze code met zijn parameters omgedraaid ({@link #params}), en elke naam met een soort
     * ({@link #name}). Geeft dezelfde tekst terug als er niets te veranderen was; twee keer draaien verandert niets meer.
     */
    private static String types(String source) {
        if (source.indexOf(':') < 0) {
            return source; // de snelle weg: zonder dubbele punt staat er niets ouds
        }
        String[] lines = source.split("\n", -1);
        boolean changed = false;
        for (int i = 0; i < lines.length; i++) {
            Matcher def = DEF_LINE.matcher(lines[i]);
            if (def.matches()) {
                String params = params(def.group(2));
                if (!params.equals(def.group(2))) {
                    lines[i] = def.group(1) + params + def.group(3);
                    changed = true;
                }
                continue;
            }
            String named = name(lines[i]);
            if (!named.equals(lines[i])) {
                lines[i] = named;
                changed = true;
            }
        }
        return changed ? String.join("\n", lines) : source;
    }
}
