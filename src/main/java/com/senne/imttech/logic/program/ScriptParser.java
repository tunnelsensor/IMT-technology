package com.senne.imttech.logic.program;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Leest de code van een diagram (jouw keuze: "zoals Python") en maakt er een {@link Script} van.
 * <pre>
 * when keycard("Lab door"):
 *     if card.in_group("lab"):
 *         accept()
 *         pulse("Vault door", 3)
 *     elif card.valid:
 *         say("Someone with a low card tried the lab")
 *     else:
 *         deny()
 *         alarm("Wrong card at the lab")
 * </pre>
 * Net als in Python bepaalt het INSPRINGEN wat waarbij hoort: alles wat verder naar rechts staat dan
 * een regel met een dubbele punt, hoort bij die regel. Een tab telt als 4 spaties. Een lege regel en
 * commentaar (vanaf #) tellen niet mee.
 *
 * Je eigen blokken (functies) maak je met {@code def naam():} aan de linkerkant, met de stappen
 * eronder, en je gebruikt ze in een when (of een andere def) met {@code naam()}. Een def mag ook
 * onder de when staan die hem gebruikt: we zoeken eerst alle namen op.
 *
 * Bij de eerste fout stopt hij met een {@link LogicException}: het regelnummer en uitleg in
 * begrijpelijk Engels ("Line 3: on needs the name of a device between quotes...").
 */
public final class ScriptParser {
    /** Eén regel code: zijn nummer (vanaf 1), hoever hij inspringt, en zijn stukjes. */
    private record Line(int number, int indent, List<Lexer.Token> tokens) {
        Lexer.Token first() {
            return tokens.getFirst();
        }
    }

    private final List<Line> lines = new ArrayList<>();
    private int index;
    /** De namen van alle defs in deze code (eerst opgezocht, zodat je ze overal kunt gebruiken). */
    private final java.util.Set<String> functionNames = new java.util.LinkedHashSet<>();
    /** Wat voor programma (hoofdstuk 23): een woord dat hier niet bestaat, zeggen we meteen. */
    private final ProgramKind kind;
    /** De defs en gedeelde namen van de global scripts (hoofdstuk 43): die mag je hier ook gebruiken. */
    private final Library library;
    /** Begint de code met de regel {@code global}? Dan is dit een global script (hoofdstuk 43). */
    private boolean global;
    /**
     * De beginwaarden van de namen bovenaan die er tot nu toe waren: daarmee rekenen we een f-tekst in een when-regel uit
     * (hoofdstuk 135). Een naam zonder vaste beginwaarde staat er niet in. Alleen de namen van dit programma zelf (uit de
     * nalezing): een gedeelde naam van een global script kan later veranderen of ontbreken (op een andere server, na een
     * SD-kaart), en dan zou de when stilletjes op de oude naam blijven wachten.
     */
    private final java.util.Map<String, Object> topValues = new java.util.HashMap<>();
    /** De namen bovenaan die tot nu toe gezien zijn (ook die zonder vaste beginwaarde), voor de foutmeldingen. */
    private final java.util.Set<String> declaredAbove = new java.util.HashSet<>();
    /** Alle namen bovenaan in deze code, ook die verder naar onder staan (eerst opgezocht), voor de foutmeldingen. */
    private final java.util.Set<String> topNames = new java.util.HashSet<>();

    private ScriptParser(String source, ProgramKind kind, Library library) {
        this.kind = kind;
        this.library = library;
        String[] raw = source.replace("\r", "").split("\n", -1);
        for (int i = 0; i < raw.length; i++) {
            String text = raw[i].replace("\t", "    ");
            int indent = 0;
            while (indent < text.length() && text.charAt(indent) == ' ') {
                indent++;
            }
            List<Lexer.Token> tokens;
            try {
                tokens = Lexer.tokens(text);
            } catch (LogicException e) {
                throw e.atLine(i + 1);
            }
            if (tokens.getFirst().type() != Lexer.Type.END) {
                // "global" als eerste regel code (hoofdstuk 43): een global script. Verderop is het een fout (zie script()).
                if (lines.isEmpty() && !global && indent == 0 && tokens.getFirst().is("global")
                        && tokens.get(1).type() == Lexer.Type.END) {
                    global = true;
                    continue;
                }
                lines.add(new Line(i + 1, indent, tokens));
                // count = 0 helemaal links, of met het soort-woord ervoor (hoofdstuk 140): int count = 0.
                if (indent == 0 && tokens.getFirst().type() == Lexer.Type.NAME) {
                    if (tokens.get(1).is("=")) {
                        topNames.add(tokens.getFirst().text());
                    } else if (VarType.byWord(tokens.getFirst().text()) != null && tokens.get(1).type() == Lexer.Type.NAME) {
                        topNames.add(tokens.get(1).text());
                    }
                }
                if (indent == 0 && tokens.getFirst().is("def") && tokens.get(1).type() == Lexer.Type.NAME) {
                    functionNames.add(tokens.get(1).text());
                }
            }
        }
    }

    /** Leest de code van een diagram op de server. Gooit een LogicException (met regelnummer) bij de eerste fout. */
    public static Script parse(String source) {
        return parse(source, ProgramKind.SERVER);
    }

    /** Leest de code van deze soort programma (hoofdstuk 23: een robotprogramma kent andere woorden). */
    public static Script parse(String source, ProgramKind kind) {
        return parse(source, kind, Library.EMPTY);
    }

    /**
     * Leest de code met de defs en gedeelde namen van de global scripts erbij ({@code library}, hoofdstuk 43): die mag
     * de code gebruiken alsof ze van hemzelf zijn.
     */
    public static Script parse(String source, ProgramKind kind, Library library) {
        Script script = new ScriptParser(source, kind, library).script();
        // Dan wat over meerdere regels gaat (defs): zelfde controles als bij de blokjes.
        List<ScriptChecker.Problem> problems = ScriptChecker.check(script, kind, library);
        if (!problems.isEmpty()) {
            throw new LogicException(problems.getFirst().ref(), problems.getFirst().message());
        }
        return script;
    }

    /**
     * Leest de code zonder de controles over meerdere regels (ScriptChecker). Alleen om te kijken of bewaarde code nog bij
     * de blokjes past (LogicApp.codeFor, LogicProgram.convertLoops): een diagram dat een latere regel niet meer haalt
     * (hoofdstuk 115: player.trusted na een keycard), past daar nog wel bij, en dan blijft je commentaar staan. Een fout
     * in een regel zelf (een tikfout) geeft nog altijd een LogicException.
     */
    public static Script parseUnchecked(String source, ProgramKind kind) {
        return parseUnchecked(source, kind, Library.EMPTY);
    }

    /**
     * Zoals hierboven, met de defs en gedeelde namen van je global scripts erbij (hoofdstuk 131): zonder die las een
     * programma dat er een gebruikt niet, en dan toonde de app Logic de code uit de blokjes (zonder je commentaar).
     */
    public static Script parseUnchecked(String source, ProgramKind kind, Library library) {
        return new ScriptParser(source, kind, library).script();
    }

    /** Is dit de naam van een def: een eigen def, of een uit een global script? */
    private boolean isDef(String name) {
        return functionNames.contains(name) || library.def(name) != null;
    }

    // ================================================================ when ...:

    private Script script() {
        List<Script.Top> items = new ArrayList<>();
        while (index < lines.size()) {
            Line line = lines.get(index);
            if (line.indent() != 0) {
                throw new LogicException(line.number(), "This line is indented, but there is no when or def above it");
            }
            Lexer.Token first = line.first();
            if (first.is("def")) {
                items.add(function(line));
                continue;
            }
            if (first.is("global")) {
                throw new LogicException(line.number(), line.tokens().get(1).type() == Lexer.Type.END
                        ? "global only works as the very first line of the diagram (above everything else)"
                        : "global stands alone on the first line: it makes this a global script with only defs and shared names");
            }
            if (isAssignment(line)) {
                // count = 0 helemaal links: een naam voor het hele programma. Met een soort-woord ervoor (hoofdstuk 140;
                // van hoofdstuk 43 tot dan stond het erachter): int count = 0.
                if (isCompound(line.tokens().get(1))) {
                    // count += 1 helemaal links: daar krijgt een naam zijn eerste waarde, rekenen kan pas in een when.
                    throw new LogicException(line.number(), first.text() + " " + line.tokens().get(1).text() + " ... must be inside a"
                            + " when: at the left edge a name gets its first value, like " + first.text() + " = 0");
                }
                String[] parts = assignment(line);
                Script.Global declaration = new Script.Global(parts[0], parts[1], parts[2], line.number());
                items.add(declaration);
                rememberTop(topValues, declaration);
                declaredAbove.add(declaration.name());
                continue;
            }
            if (!first.is("when")) {
                Op op = first.type() == Lexer.Type.NAME ? Op.byCode(first.text()) : null;
                boolean own = first.type() == Lexer.Type.NAME && isDef(first.text());
                if (own || op != null && !op.isTrigger() && op != Op.IF) {
                    boolean keyword = op != null && (op.kind() == Op.Kind.LOOP || op == Op.BREAK);
                    throw new LogicException(line.number(), first.text() + (keyword ? "" : "()")
                            + " must be inside a when: indent it with 4 spaces under a line like " + exampleWhen());
                }
                String declaration = declarationHint(line);
                if (declaration != null) {
                    throw new LogicException(line.number(), declaration);
                }
                throw new LogicException(line.number(), "Every " + kind.noun() + " starts with when (or def), like: " + exampleWhen()
                        + " (a name with a value, like count = 0, may also stand at the left edge)");
            }
            if (global) {
                throw new LogicException(line.number(), "A global script holds only defs and shared names (like bool lockdown = false):"
                        + " put this when in another diagram");
            }
            // when started: (hoofdstuk 23) heeft geen haakjes: er hoort niets bij.
            Call call = line.tokens().get(1).type() == Lexer.Type.NAME && !line.tokens().get(2).is("(")
                    ? new Call(line.tokens().get(1).text(), List.of(), 2) : call(line, 1);
            Op trigger = Op.byCode(call.name());
            if (trigger == null && call.name().equals("spotted")) {
                // Hoofdstuk 137 (jouw antwoord: "de dingen when spotted moeten weg"): wat je in de plaats schrijft.
                throw new LogicException(line.number(), "when spotted: is gone: a robot or drone only sees players with a Scan "
                        + "its code reads. Put scanPin = pin(1) at the top and use if read(scanPin): in a when");
            }
            if (trigger == null || !trigger.isTrigger()) {
                String hint = functionNames.contains(call.name())
                        ? call.name() + " is your own block, not a trigger. A when starts with one of: " + triggers()
                        : trigger == null ? unknown(call.name())
                        : call.name() + " is not a trigger. A when starts with one of: " + triggers();
                throw new LogicException(line.number(), hint);
            }
            if (!trigger.allowedIn(kind)) {
                throw new LogicException(line.number(), ScriptChecker.wrongKind(ScriptChecker.triggerWord(trigger), kind, trigger::allowedIn));
            }
            expectColon(line, call.end());
            // Een berekende naam (hoofdstuk 135): de code ervan gaat mee in de blokjes, zodat hij na de blokjes terugkomt en
            // bij elke Save opnieuw uitgerekend wordt.
            String triggerExpr = trigger.textArg() != Op.Arg.NONE && !call.args().isEmpty()
                    && !(call.args().getFirst() instanceof Expr.Str) ? Expr.print(call.args().getFirst()) : "";
            call = fixedTriggerName(line, trigger, call);
            Values values = values(line, trigger, call);
            check(line, trigger, values);
            if (trigger == Op.ORDERED && kind == ProgramKind.CAR && !"fetch".equals(values.text()) && !"store".equals(values.text())) {
                // Hoofdstuk 113: de opdrachten van een auto komen van zijn Storage Interface, en dat zijn er twee.
                throw new LogicException(line.number(), "An RC car gets its orders from a Storage Interface: write when ordered(\"fetch\"): "
                        + "(someone ordered an item) or when ordered(\"store\"): (someone put items in to store)");
            }
            index++;
            List<Script.Stmt> body = block(line, trigger);
            items.add(new Script.Handler(trigger, values.text() == null ? "" : values.text(),
                    values.number() == null ? 0 : values.number(), body, line.number(), triggerExpr));
        }
        return new Script(items, global);
    }

    /**
     * Onthoudt de beginwaarde van een naam bovenaan (als die vast is), voor een when-regel. Met zijn soort-woord net zoals
     * bij het draaien (uit de nalezing): {@code n: int = 7 / 2} is 3, niet 3.5 (zie Interpreter.initGlobals).
     */
    static void rememberTop(java.util.Map<String, Object> top, Script.Global declaration) {
        try {
            Expr value = Expr.parseLenient(declaration.value(), false);
            if (Expr.notFixed(value, top.keySet()) == null) {
                Object first = Expr.fixedValue(value, top);
                VarType type = VarType.byWord(declaration.type());
                top.put(declaration.name(), type == null ? first : type.coerce(first));
                return;
            }
        } catch (LogicException e) {
            // Een fout in die regel zegt de rest van de controle al.
        }
        top.remove(declaration.name());
    }

    /**
     * Een f-tekst, + of naam in een when-regel (hoofdstuk 135, jouw wens: "zorg dat een f string bij alles werkt niet
     * enkel bij for loop"): {@code room = "Lab"} bovenaan en dan {@code when keycard(f"{room} door"):}. Een when moet al
     * weten op welk apparaat (of welke opdracht of training) hij wacht voor er iets draait, dus rekenen we de naam nu uit,
     * met de beginwaarden van de namen erboven. Daarna is het een gewone vaste naam: krijgt {@code room} tijdens het draaien
     * een andere waarde, dan blijft de when op "Lab door" wachten. Een naam die pas in de when bestaat ({@code i} van een
     * lus, {@code card.name}) kan hier dus niet, en dat zeggen we.
     */
    private Call fixedTriggerName(Line line, Op trigger, Call call) {
        if (trigger.textArg() == Op.Arg.NONE || call.args().isEmpty() || call.args().getFirst() instanceof Expr.Str) {
            return call;
        }
        String name;
        try {
            name = triggerName(trigger, call.args().getFirst(), topValues, declaredAbove, topNames, library.shared().keySet(), kind);
        } catch (LogicException e) {
            throw e.atLine(line.number());
        }
        List<Expr> args = new ArrayList<>(call.args());
        args.set(0, new Expr.Str(name));
        return new Call(call.name(), List.copyOf(args), call.end());
    }

    /**
     * Rekent de berekende naam van een when-regel uit (zie {@link #fixedTriggerName}), of zegt waarom het niet kan.
     * {@code top}: de beginwaarden van de namen erboven; {@code declaredAbove}: de namen erboven (ook zonder vaste
     * waarde); {@code topNames}: alle namen bovenaan, ook verder naar onder; {@code sharedNames}: de gedeelde namen van de
     * global scripts (die mogen hier niet, maar dan zeggen we dat ook).
     */
    static String triggerName(Op trigger, Expr arg, java.util.Map<String, Object> top, java.util.Set<String> declaredAbove,
                              java.util.Set<String> topNames, java.util.Set<String> sharedNames, @Nullable ProgramKind kind) {
        String problem = Expr.notFixed(arg, top.keySet());
        if (problem != null) {
            throw new LogicException(triggerProblem(trigger, arg, problem, declaredAbove, topNames, sharedNames));
        }
        // Dezelfde soorten als overal (uit de nalezing): nr = "3" en dan f"Gate {nr - 1}" zegt hier ook "You can only
        // subtract numbers", in plaats van stilletjes "Gate -1".
        java.util.Map<String, Expr.Type> scope = new java.util.HashMap<>();
        top.forEach((name, value) -> scope.put(name, value instanceof Double ? Expr.Type.NUMBER
                : value instanceof Boolean ? Expr.Type.BOOL : Expr.Type.TEXT));
        Expr strict = Expr.parseValue(Expr.print(arg), trigger, scope, kind);
        if (!(Expr.fixedValue(strict, top) instanceof String name)) {
            throw new LogicException(trigger.code() + " needs a name (text), like " + trigger.code() + "(\"Lab door\")");
        }
        return name;
    }

    /** Waarom een when-regel deze naam (of dit gegeven) niet kan gebruiken, met wat je wel kunt doen. */
    private static String triggerProblem(Op trigger, Expr arg, String problem, java.util.Set<String> declaredAbove,
                                         java.util.Set<String> topNames, java.util.Set<String> sharedNames) {
        boolean name = problem.matches("[A-Za-z_][A-Za-z0-9_]*") && Expr.Variable.byName(problem) == null;
        if (!name) {
            // card.name, code, trainee, is_night, is_on(...): die bestaan pas als de when begonnen is.
            return problem + " cannot be in a when line: it only has a value once the when has started. Use names from the"
                    + " top of your program, like room = \"Lab\" and then " + trigger.code() + "(f\"{room} door\")";
        }
        if (declaredAbove.contains(problem)) {
            return "The starting value of " + problem + " is only known when the program runs, so a when line cannot use it:"
                    + " give " + problem + " a fixed value at the top, like " + problem + " = \"Lab\"";
        }
        if (topNames.contains(problem)) {
            return problem + " only gets its value further down: put " + problem + " = ... above this when line";
        }
        if (sharedNames.contains(problem)) {
            return problem + " is a shared name of a global script: a when line can only use names from the top of this"
                    + " program (they travel with it), like " + problem + " = \"Lab\" above it";
        }
        if (arg instanceof Expr.Ref) {
            return "Put names between quotes: " + trigger.code() + "(\"" + problem + "\")";
        }
        return problem + " has no value at the top of your program. A when line can only use names from the top (with their"
                + " starting value), like " + problem + " = 1 above it";
    }

    /**
     * Rekent de namen van when-regels met een berekende naam opnieuw uit, met de namen bovenaan in deze blokjes (hoofdstuk
     * 135, uit de nalezing). Veranderde je {@code room = "Vault"} in de blokjes, dan wacht {@code when keycard(f"{room}
     * door"):} na Save op "Vault door", net als in de code. Geeft per blokje dat niet uit te rekenen is de fout (dan blijft
     * zijn naam zoals hij was); {@code apply}: de nieuwe namen ook echt in de blokjes zetten.
     */
    public static java.util.Map<Integer, String> refreshTriggerNames(LogicGraph graph, @Nullable ProgramKind kind, boolean apply) {
        java.util.Map<Integer, String> problems = new java.util.LinkedHashMap<>();
        Script script = GraphConverter.toScript(graph);
        java.util.Set<String> names = new java.util.HashSet<>();
        for (Script.Top item : script.items()) {
            if (item instanceof Script.Global global) {
                names.add(global.name());
            }
        }
        java.util.Map<String, Object> top = new java.util.HashMap<>();
        java.util.Set<String> above = new java.util.HashSet<>();
        for (Script.Top item : script.items()) {
            if (item instanceof Script.Global global) {
                rememberTop(top, global);
                above.add(global.name());
            } else if (item instanceof Script.Handler handler && !handler.textExpr().isBlank()) {
                try {
                    String name = triggerName(handler.trigger(), Expr.parseLenient(handler.textExpr(), false), top, above,
                            names, java.util.Set.of(), kind);
                    LogicGraph.Node node = graph.node(handler.ref());
                    if (apply && node != null) {
                        node.text = name;
                    }
                } catch (LogicException e) {
                    problems.put(handler.ref(), e.getMessage());
                }
            }
        }
        return problems;
    }

    // ================================================================ def naam(parameters):

    /**
     * Een eigen blok: {@code def naam():} met de stappen eronder. Sinds hoofdstuk 43 met parameters tussen de haakjes:
     * {@code def open_door(string door, int times):} (het soort-woord mag weg: dan past elke waarde). Tot hoofdstuk 114
     * stond het soort-woord erachter, met een dubbele punt ({@code door: string}); zulke oude code zet
     * {@link CodeUpgrade} bij het laden om.
     */
    private Script.Function function(Line line) {
        List<Lexer.Token> tokens = line.tokens();
        Lexer.Token name = tokens.get(1);
        if (name.type() != Lexer.Type.NAME) {
            throw new LogicException(line.number(), "def needs a name, like: def open_door():");
        }
        String problem = Checks.nameProblem(name.text(), kind);
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
        if (!tokens.get(2).is("(")) {
            throw new LogicException(line.number(), "A def needs brackets after its name, like: def " + name.text() + "():");
        }
        // De parameters: tot de ) die erbij hoort.
        int close = 3;
        while (tokens.get(close).type() != Lexer.Type.END && !tokens.get(close).is(")")) {
            close++;
        }
        if (tokens.get(close).type() == Lexer.Type.END) {
            throw new LogicException(line.number(), "def " + name.text() + "( is missing its closing )");
        }
        // Sinds hoofdstuk 114 zoals in C#: def open_door(string door, int times): (zelfde lezer als het DEF-blokje).
        List<Script.Param> params;
        try {
            params = Checks.parseParams(tokens, 3, close, name.text());
        } catch (LogicException e) {
            throw e.atLine(line.number());
        }
        problem = Checks.paramsProblem(params, functionNames, kind);
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
        expectColon(line, close + 1);
        index++;
        // In een def weten we nog niet welke when hem gebruikt (null): dat controleert ScriptChecker.
        List<Script.Stmt> body = block(line, null);
        return new Script.Function(name.text(), params, body, line.number());
    }

    // ================================================================ Een ingesprongen blok

    /**
     * De regels onder {@code owner} (een regel met een dubbele punt): ze springen allemaal even ver
     * in, verder dan {@code owner}.
     */
    private List<Script.Stmt> block(Line owner, @Nullable Op trigger) {
        if (index >= lines.size() || lines.get(index).indent() <= owner.indent()) {
            throw new LogicException(owner.number(), "After a line with : there must be lines that are indented"
                    + " (4 spaces more). Write pass if nothing should happen.");
        }
        int indent = lines.get(index).indent();
        List<Script.Stmt> statements = new ArrayList<>();
        while (index < lines.size() && lines.get(index).indent() > owner.indent()) {
            Line line = lines.get(index);
            if (line.indent() != indent) {
                throw new LogicException(line.number(), line.indent() > indent
                        ? "This line is indented more than the line above it"
                        : "This line is indented less than the lines above it, but more than the line with the :");
            }
            Script.Stmt statement = statement(line, trigger);
            if (statement != null) {
                statements.add(statement);
            }
        }
        return statements;
    }

    /** Eén regel in een blok: een if (met zijn eigen blokken), pass, een actie, of een eigen blok. */
    private @Nullable Script.Stmt statement(Line line, @Nullable Op trigger) {
        Lexer.Token first = line.first();
        if (first.is("if")) {
            return ifStatement(line, trigger);
        }
        if (first.is("elif")) {
            throw new LogicException(line.number(), "This elif has no if above it (at the same indent)");
        }
        if (first.is("else")) {
            throw new LogicException(line.number(), "This else has no if above it (at the same indent)");
        }
        if (first.is("when")) {
            throw new LogicException(line.number(), "A when must not be indented: start it at the left edge");
        }
        if (first.is("def")) {
            throw new LogicException(line.number(), "A def must not be indented: start it at the left edge, not inside a when");
        }
        if (first.is("global")) {
            throw new LogicException(line.number(), "global only works as the very first line of the diagram: it makes the whole"
                    + " diagram a global script (shared names are written there, like bool lockdown = false)");
        }
        if (first.is("pass")) {
            if (line.tokens().get(1).type() != Lexer.Type.END) {
                throw new LogicException(line.number(), "Nothing may come after pass");
            }
            index++;
            return null;
        }
        if (first.is("for") || first.is("while")) {
            return loop(line, trigger);
        }
        // Sinds 16 oktober weg (jouw notitie: "een for en while is voldoende"): zeg hoe het nu heet.
        if (first.is("repeat") && !functionNames.contains("repeat")) {
            throw new LogicException(line.number(), "repeat is now a for loop: write for i in range(3): (i counts 0, 1, 2)");
        }
        if (first.is("forever") && !functionNames.contains("forever")) {
            throw new LogicException(line.number(), "forever is now written while true: (it goes on until break)");
        }
        if (first.is("break")) {
            // Of hij in een lus staat, kijkt ScriptChecker na (die ziet ook de blokjes).
            if (line.tokens().get(1).type() != Lexer.Type.END) {
                throw new LogicException(line.number(), "Nothing may come after break");
            }
            index++;
            return new Script.Action(Op.BREAK, "", 0, line.number());
        }
        if (isAssignment(line)) {
            String[] parts = assignment(line);
            return new Script.Assign(parts[0], parts[1], parts[2], line.number());
        }
        String declaration = declarationHint(line);
        if (declaration != null) {
            throw new LogicException(line.number(), declaration);
        }
        Call call = call(line, 0);
        if (line.tokens().get(call.end()).type() != Lexer.Type.END) {
            Lexer.Token extra = line.tokens().get(call.end());
            throw new LogicException(line.number(), extra.is(":")
                    ? call.name() + "() is an action: it does not end with a :" : "I did not expect " + extra + " after " + call.name() + "()");
        }
        if (isDef(call.name())) {
            // Een van je eigen blokken (of een def uit een global script, hoofdstuk 43), met de waarden voor zijn
            // parameters als code: open_door("Lab door", 3). Of het er genoeg zijn, kijkt ScriptChecker na.
            index++;
            return new Script.Action(Op.CALL, call.name(), 0, Expr.printList(call.args()), line.number());
        }
        Op op = Op.byCode(call.name());
        if (op == Op.CALL || op == Op.DEF) {
            throw new LogicException(line.number(), "Write the name of your def with brackets, like open_door()");
        }
        if (op != null && op.kind() == Op.Kind.SET) {
            throw new LogicException(line.number(), "Give a name a value with =, like count = 0");
        }
        if (op == null && Expr.Function.byName(call.name()) != null) {
            throw new LogicException(line.number(), call.name() + "(...) gives a value: use it in an if or after =, like "
                    + Expr.Function.byName(call.name()).example());
        }
        if (op == null) {
            throw new LogicException(line.number(), unknown(call.name()));
        }
        if (op.isTrigger()) {
            throw new LogicException(line.number(), call.name() + "(...) starts a diagram: write it at the left edge as when "
                    + call.name() + "(...):");
        }
        if (!op.allowedIn(kind)) {
            throw new LogicException(line.number(), ScriptChecker.wrongKind(op.code() + "()", kind, op::allowedIn));
        }
        if ((op == Op.MINE || op == Op.MINE_UP || op == Op.MINE_DOWN) && !call.args().isEmpty()) {
            // Tot hoofdstuk 113 bestonden mine(2), mine_up(2) en mine_down(2): nu reikt de boor hoger met de arm. Naar
            // beneden kan de arm niet: daar herhaal je mine_down() (na elke keer zakt de auto in het gat).
            throw new LogicException(line.number(), op == Op.MINE_DOWN
                    ? "mine_down() breaks one block now, without a number. To dig deeper, repeat it: for i in range(2): mine_down()"
                    : op.code() + "() breaks one block now, without a number. To break higher, raise the arm: arm_up() and then mine()");
        }
        if (op.textArg() == Op.Arg.VALUES) {
            // goto(x, y, z), write(pin, true), order("Guard 1", "attack"): een rijtje waarden, als code bewaard.
            String problem = Checks.valuesProblem(op, call.args());
            if (problem != null) {
                throw new LogicException(line.number(), problem);
            }
            index++;
            return new Script.Action(op, "", 0, Expr.printList(call.args()), line.number());
        }
        Values values = values(line, op, call);
        check(line, op, values);
        String problem = Checks.contextProblem(op, trigger);
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
        index++;
        double number = values.number() != null ? values.number()
                : op.numberArg() == Op.Arg.OPTIONAL_NUMBER ? op.defaultNumber() : 0;
        return new Script.Action(op, values.text() == null ? "" : values.text(), number, values.expr(), values.textExpr(),
                line.number());
    }

    /** if (of elif) voorwaarde: blok, en dan eventueel elif/else met hun blok. */
    private Script.If ifStatement(Line line, @Nullable Op trigger) {
        int[] end = new int[1];
        Expr condition;
        try {
            condition = Expr.parse(line.tokens(), 1, trigger, end);
        } catch (LogicException e) {
            throw e.atLine(line.number());
        }
        expectColon(line, end[0]);
        index++;
        List<Script.Stmt> yes = block(line, trigger);
        List<Script.Stmt> no = new ArrayList<>();
        if (index < lines.size() && lines.get(index).indent() == line.indent()) {
            Line next = lines.get(index);
            if (next.first().is("elif")) {
                no.add(ifStatement(next, trigger));
            } else if (next.first().is("else")) {
                expectColon(next, 1);
                index++;
                no = block(next, trigger);
            }
        }
        return new Script.If(Expr.print(condition), yes, no, line.number());
    }

    // ================================================================ Lussen

    /**
     * Een lus (hoofdstuk 20) met de stappen eronder: {@code for i in range(3):} (16 oktober, zoals in Python; het bereik
     * mag een naam of een som zijn, en {@code range(1, 4)} telt 1, 2, 3) of {@code while count < 3:} (ook
     * {@code while true:}, tot een break).
     */
    private Script.Loop loop(Line line, @Nullable Op trigger) {
        List<Lexer.Token> tokens = line.tokens();
        if (line.first().is("for")) {
            return forLoop(line, trigger);
        }
        if (tokens.get(1).type() == Lexer.Type.END || tokens.get(1).is(":")) {
            throw new LogicException(line.number(), "while needs a check, like: while count < 3: (or while true:)");
        }
        int[] end = new int[1];
        String expr;
        try {
            expr = Expr.print(Expr.parse(tokens, 1, trigger, end));
        } catch (LogicException e) {
            throw e.atLine(line.number());
        }
        expectColon(line, end[0]);
        index++;
        return new Script.Loop(Op.WHILE, "", expr, block(line, trigger), line.number());
    }

    /**
     * {@code for i in range(3):} of {@code for i in range(1, 4):}. De naam telt mee: hij is eerst het begin, en elke
     * ronde één meer, tot vlak voor het einde (zoals in Python). Of de naam al een andere soort waarde had, kijkt
     * ScriptChecker na.
     */
    private Script.Loop forLoop(Line line, @Nullable Op trigger) {
        List<Lexer.Token> tokens = line.tokens();
        String example = "like for i in range(3):";
        if (tokens.get(1).type() != Lexer.Type.NAME || tokens.get(1).is("in")) {
            throw new LogicException(line.number(), "for needs a name that counts, " + example);
        }
        String name = tokens.get(1).text();
        String problem = Checks.variableProblem(name, functionNames, kind);
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
        if (!tokens.get(2).is("in")) {
            throw new LogicException(line.number(), "After the name comes in, like for " + name + " in range(3):");
        }
        if (!tokens.get(3).is("range")) {
            throw new LogicException(line.number(), "A for loop counts with range, like for " + name + " in range(3):");
        }
        if (!tokens.get(4).is("(") || tokens.get(5).is(")")) {
            throw new LogicException(line.number(), "range needs a number between brackets, like for " + name + " in range(3):");
        }
        List<Expr> bounds = new ArrayList<>();
        int i = 5;
        while (true) {
            int[] end = new int[1];
            try {
                bounds.add(Expr.parseValue(tokens, i, end));
            } catch (LogicException e) {
                throw e.atLine(line.number());
            }
            i = end[0];
            if (tokens.get(i).is(",")) {
                i++;
                if (tokens.get(i).is(")")) {
                    throw new LogicException(line.number(), Checks.emptyAfterComma("range")); // range(1, ) (16 november)
                }
                continue;
            }
            if (!tokens.get(i).is(")")) {
                throw new LogicException(line.number(), tokens.get(i).type() == Lexer.Type.END ? "range( is missing its closing )"
                        : "Separate the numbers of range with a comma, like range(1, 4)");
            }
            break;
        }
        problem = Checks.rangeProblem(bounds);
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
        expectColon(line, i + 1);
        index++;
        return new Script.Loop(Op.FOR, name, Expr.printList(bounds), block(line, trigger), line.number());
    }

    // ================================================================ naam = waarde

    /** Hoofdstuk 140: de vier tekens waarmee je bij een naam rekent zonder hem twee keer te schrijven ({@code count += 1}). */
    private static final List<String> COMPOUND = List.of("+=", "-=", "*=", "/=");

    private static boolean isCompound(Lexer.Token token) {
        return token.type() == Lexer.Type.SYMBOL && COMPOUND.contains(token.text());
    }

    /**
     * Is dit een regel die een naam een waarde geeft? {@code count = count + 1} (een naam, dan één =), {@code count += 1}
     * (hoofdstuk 140), of met een soort-woord ervoor: {@code int count = 0} (hoofdstuk 140, jouw wens: "bool alarmArmed =
     * false", zoals bij een parameter; van hoofdstuk 43 tot dan stond het soort-woord erachter: {@code count: int = 0}).
     * Alles wat met een soort-woord begint, is zo'n regel: geen actie, def of naam kan int, float, string of bool heten.
     */
    private static boolean isAssignment(Line line) {
        if (line.first().type() != Lexer.Type.NAME) {
            return false;
        }
        Lexer.Token second = line.tokens().get(1);
        return second.is("=") || isCompound(second) || VarType.byWord(line.first().text()) != null;
    }

    /**
     * Leest {@code naam = waarde} (hoofdstuk 20), {@code soort naam = waarde} of {@code naam += waarde} (hoofdstuk 140).
     * Geeft {naam, soort-woord (of leeg), waarde als nette code}. Of de naam al een waarde had en of de soort klopt,
     * controleert ScriptChecker (die kent het hele diagram).
     * <p>
     * {@code count += 1} wordt hier meteen {@code count = count + 1}: de rest van de taal (de blokjes, de controle, het
     * draaien) kent alleen die lange vorm, en hoeft dus niets nieuws te leren. Je eigen korte regel blijft in je code
     * staan (die wordt als tekst bewaard); alleen als je daarna in de blokjes iets verandert, zie je de lange vorm.
     */
    private String[] assignment(Line line) {
        List<Lexer.Token> tokens = line.tokens();
        VarType declared = VarType.byWord(line.first().text());
        String type = declared == null ? "" : declared.word();
        int nameAt = declared == null ? 0 : 1;
        if (declared != null && tokens.get(1).type() != Lexer.Type.NAME) {
            throw new LogicException(line.number(), "After " + type + " comes a name, like " + type + " "
                    + Checks.exampleName(declared) + " = " + declared.emptyCode());
        }
        String name = tokens.get(nameAt).text();
        String problem = Checks.variableProblem(name, functionNames, kind);
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
        Lexer.Token operator = tokens.get(nameAt + 1);
        if (declared != null) {
            // int count = 0: na de naam komt een = en een waarde, en niets anders.
            String example = type + " " + name + " = " + declared.emptyCode();
            if (operator.type() == Lexer.Type.END) {
                throw new LogicException(line.number(), "Give " + name + " a value after the type, like " + example);
            }
            if (operator.is(",")) {
                throw new LogicException(line.number(), "One name per line, like " + example);
            }
            if (isCompound(operator)) {
                throw new LogicException(line.number(), "A new name gets its first value with =, like " + example);
            }
            if (!operator.is("=")) {
                throw new LogicException(line.number(), "After the name comes =, like " + example);
            }
        }
        boolean compound = isCompound(operator);
        int at = nameAt + 2;
        if (tokens.get(at).type() == Lexer.Type.END) {
            throw new LogicException(line.number(), compound
                    ? "Give " + name + " a value after the " + operator.text() + ", like " + name + " " + operator.text() + " 1"
                    : "Give " + name + " a value after the =, like " + name + " = 0");
        }
        int[] end = new int[1];
        Expr value;
        try {
            value = Expr.parseValue(tokens, at, end);
        } catch (LogicException e) {
            throw e.atLine(line.number());
        }
        Lexer.Token extra = tokens.get(end[0]);
        if (extra.type() != Lexer.Type.END) {
            throw new LogicException(line.number(), extra.is(":") ? "A name with a value does not end with a :"
                    : "I did not expect " + extra + " here");
        }
        if (compound) {
            // count -= a - b wordt count - (a - b): Expr.print zet de haakjes waar ze nodig zijn.
            value = new Expr.Arith(new Expr.Ref(name, Expr.Type.ANY), operator.text().charAt(0), value);
        }
        index++;
        return new String[] {name, type, Expr.print(value)};
    }

    /**
     * Een regel die op een naam met een soort lijkt, maar verkeerd geschreven is: zegt hoe het moet, of null als dit iets
     * anders is. Twee gevallen:
     * <ul>
     *   <li>{@code count: int = 0}: zo was het van hoofdstuk 43 tot hoofdstuk 140 (en zo is het in Python). Bewaarde code
     *       draait CodeUpgrade bij het laden zelf om; wie het nog zo typt, leest hier hoe het nu moet.</li>
     *   <li>{@code strng count = 0}: twee woorden en een =, maar het eerste is geen soort.</li>
     * </ul>
     */
    private @Nullable String declarationHint(Line line) {
        List<Lexer.Token> tokens = line.tokens();
        Lexer.Token first = line.first();
        if (first.type() != Lexer.Type.NAME || Op.byCode(first.text()) != null || isDef(first.text())) {
            return null;
        }
        if (tokens.get(1).is(":") && tokens.get(2).type() == Lexer.Type.NAME) {
            VarType old = VarType.byWord(tokens.get(2).text());
            // Kort gehouden: de regel onder de editor is één regel breed (op 1280 x 720 past er zo'n 65 tekens).
            return old != null
                    ? "Write the type first, like in C#: " + old.word() + " " + first.text() + " = " + old.emptyCode()
                    : "Write the type first, without a colon: int " + first.text() + " = 0 (" + VarType.words() + ")";
        }
        if (tokens.get(1).type() == Lexer.Type.NAME && tokens.get(2).is("=")) {
            return "I don't know the type \"" + first.text() + "\": use " + VarType.words() + ", like int " + tokens.get(1).text()
                    + " = 0";
        }
        return null;
    }

    // ================================================================ naam(...)

    /**
     * Een aanroep zoals {@code pulse("Vault door", 3)}: de naam, de waarden tussen de haakjes (elk een
     * uitdrukking, sinds hoofdstuk 20), en waar hij ophoudt.
     */
    private record Call(String name, List<Expr> args, int end) {}

    /**
     * De waarden van een aanroep, verdeeld over de vakjes van het blokje: de tekst (een apparaat of
     * bericht), het getal (seconden), en een berekening ({@code expr}) als het bericht of het getal geen
     * gewone tekst of gewoon getal is.
     */
    private record Values(@Nullable String text, @Nullable Double number, String expr, String textExpr) {}

    /**
     * Verdeelt de waarden van een aanroep over de vakjes van {@code op}. Een apparaat is meestal gewone tekst
     * tussen aanhalingstekens (zo kan de editor de namen voorstellen en controleren); sinds hoofdstuk 43 mag het
     * ook een naam of berekening zijn ({@code pulse(door, 3)} met {@code door} een parameter: dat komt in
     * {@code textExpr}). Een bericht (say, log, alarm) en het aantal seconden (wait, pulse) mogen een berekening
     * zijn. Een trigger neemt alleen gewone tekst en gewone getallen.
     */
    private static Values values(Line line, Op op, Call call) {
        List<Expr> args = call.args();
        boolean hasText = op.textArg() != Op.Arg.NONE;
        boolean hasNumber = op.numberArg() != Op.Arg.NONE;
        if (args.size() > (hasText ? 1 : 0) + (hasNumber ? 1 : 0)) {
            if (!hasText && !hasNumber) {
                throw new LogicException(line.number(), op.code() + " does not take "
                        + (args.getFirst() instanceof Expr.Str ? "a name" : "a number"));
            }
            throw new LogicException(line.number(), op.code() + "(...) has too much between the brackets, like "
                    + op.example().replace("|", "..."));
        }
        String text = null;
        Double number = null;
        String expr = "";
        String textExpr = "";
        int index = 0;
        if (hasText && index < args.size()) {
            Expr arg = args.get(index++);
            if (arg instanceof Expr.Str str) {
                text = str.value();
            } else if (Checks.exprIsText(op) && !op.isTrigger()) {
                expr = Expr.print(arg); // een berekend bericht: say("Count: " + count)
            } else if (op.isTrigger()) {
                throw new LogicException(line.number(), arg instanceof Expr.Ref ref
                        ? "Put names between quotes: " + op.code() + "(\"" + ref.name() + "\")"
                        : op.code() + " needs a name between quotes, like " + op.code() + "(\"Lab door\")");
            } else if ((op.textArg() == Op.Arg.DEVICE || op.textArg() == Op.Arg.ROBOT)
                    && (Expr.typeOf(arg) == Expr.Type.TEXT || Expr.typeOf(arg) == Expr.Type.ANY)) {
                // Een naam of berekening als apparaat (hoofdstuk 43): pulse(door, 3). Of die naam een waarde heeft,
                // kijkt ScriptChecker na (met een tip over aanhalingstekens als het een typfout lijkt).
                textExpr = Expr.print(arg);
            } else if (arg instanceof Expr.Ref ref) {
                throw new LogicException(line.number(), "Put names between quotes: " + op.code() + "(\"" + ref.name() + "\")");
            } else {
                String problem = Checks.argsProblem(op, null, null);
                throw new LogicException(line.number(), problem != null ? problem
                        : op.code() + " needs a name between quotes, like " + op.code() + "(\"Lab door\")");
            }
        }
        if (hasNumber && index < args.size()) {
            Expr arg = args.get(index);
            if (arg instanceof Expr.Num num) {
                number = num.value();
            } else if (op.isTrigger()) {
                throw new LogicException(line.number(), op.code() + " needs a plain number of " + op.unit() + ", like "
                        + op.code() + "(" + op.exampleNumber() + ")");
            } else {
                Expr.Type type = Expr.typeOf(arg);
                if (type == Expr.Type.TEXT || type == Expr.Type.BOOL) {
                    throw new LogicException(line.number(), op.code() + " needs a number of " + op.unit() + ", like "
                            + op.code() + "(" + (hasText ? "\"Lab door\", " : "") + op.exampleNumber() + ")");
                }
                expr = Expr.print(arg); // berekende seconden: wait(delay * 2)
            }
        }
        return new Values(text, number, expr, textExpr);
    }

    private Call call(Line line, int start) {
        List<Lexer.Token> tokens = line.tokens();
        Lexer.Token name = tokens.get(start);
        if (name.type() != Lexer.Type.NAME) {
            throw new LogicException(line.number(), "I expected the name of an action here, not " + name);
        }
        if (!tokens.get(start + 1).is("(")) {
            if (functionNames.contains(name.text())) {
                throw new LogicException(line.number(), name.text() + " needs brackets: " + name.text() + "()");
            }
            Op op = Op.byCode(name.text());
            throw new LogicException(line.number(), op != null
                    ? name.text() + " needs brackets, like " + op.example().replace("|", "...")
                    : unknown(name.text()));
        }
        int i = start + 2;
        List<Expr> args = new ArrayList<>();
        if (!tokens.get(i).is(")")) {
            while (true) {
                if (tokens.get(i).type() == Lexer.Type.END) {
                    throw new LogicException(line.number(), name.text() + "( is missing its closing )");
                }
                // Elke waarde is een uitdrukking: "Lab door", 3, delay * 2, "Count: " + count.
                int[] end = new int[1];
                try {
                    args.add(Expr.parseValue(tokens, i, end));
                } catch (LogicException e) {
                    throw e.atLine(line.number());
                }
                i = end[0];
                if (tokens.get(i).is(",")) {
                    i++;
                    if (tokens.get(i).is(")")) {
                        // Een leeg vakje na de komma (16 november: Tab vult pulse("", ) in, zonder voorbeeldgetal).
                        throw new LogicException(line.number(), Checks.emptyAfterComma(name.text()));
                    }
                    continue;
                }
                if (!tokens.get(i).is(")")) {
                    throw new LogicException(line.number(), tokens.get(i).type() == Lexer.Type.END
                            ? name.text() + "( is missing its closing )" : "Separate the things between brackets with a comma");
                }
                break;
            }
        }
        return new Call(name.text(), args, i + 1);
    }

    /** Kloppen de naam en het getal voor dit blokje? */
    private static void check(Line line, Op op, Values values) {
        String problem = Checks.argsProblem(op, values.text(), values.number(), values.expr(), values.textExpr());
        if (problem != null) {
            throw new LogicException(line.number(), problem);
        }
    }

    /** Na een when of if moet een dubbele punt komen, en dan niets meer. */
    private static void expectColon(Line line, int at) {
        Lexer.Token token = line.tokens().get(at);
        if (!token.is(":")) {
            throw new LogicException(line.number(), token.type() == Lexer.Type.END
                    ? "This line must end with a :" : "I did not expect " + token + " here");
        }
        if (line.tokens().get(at + 1).type() != Lexer.Type.END) {
            throw new LogicException(line.number(), "Nothing may come after the : (put it on the next line, indented)");
        }
    }

    /** Hoe een when in deze soort programma begint, voor de foutmeldingen. */
    private String exampleWhen() {
        return kind.onBot() || kind == ProgramKind.CAR ? "when started:"
                : "when keycard(\"Lab door\"):";
    }

    /** De triggers die in deze soort programma bestaan: "keycard, codepanel, turned_on, turned_off, every, message". */
    private String triggers() {
        List<String> names = new ArrayList<>();
        for (Op op : Op.values()) {
            if (op.isTrigger() && op.allowedIn(kind)) {
                names.add(op.code());
            }
        }
        return String.join(", ", names);
    }

    private String unknown(String name) {
        String guess = Checks.suggest(name, functionNames);
        return "I don't know \"" + name + "\"" + (guess != null ? ". Did you mean " + guess + "?" : "");
    }
}
