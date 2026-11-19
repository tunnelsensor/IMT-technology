package com.senne.imttech.bot;

import com.senne.imttech.logic.program.Expr;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.LogicGraph;
import com.senne.imttech.logic.program.Op;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Welke pinnen een robot- of droneprogramma leest (hoofdstuk 137). Jouw wens: "zorg dat drones of robots je nooit spotten
 * tenzij in hun code een scan pin wordt gebruikt", met je antwoord: de code moet de Scan echt lezen, ergens staat
 * {@code read(scanPin)}; alleen {@code scanPin = pin(1)} bovenaan is niet genoeg.
 *
 * Hier zoeken we in de blokjes van het programma naar elke {@code read(...)} en kijken op welke pin hij leest:
 * <ul>
 *   <li>een gewoon nummer: {@code read(1)}, of {@code read(pin(1))};</li>
 *   <li>een naam die bovenaan of in een when een vaste pin krijgt: {@code scanPin = pin(1)} (of {@code scanPin = 1}) en
 *       dan {@code read(scanPin)}. Krijgt die naam op verschillende plekken een andere pin, dan tellen ze allemaal.</li>
 * </ul>
 * Ook een read in een def die nooit gebruikt wordt, of in een naam bovenaan ({@code seen = read(scanPin)}), telt: hij staat
 * in de code. Blokjes die los liggen (niet in de code) tellen niet. Een pin die pas tijdens het draaien uitgerekend wordt
 * ({@code read(p)} met p uit een lus, een def-parameter of {@code read(pin(1) + 0)}), zien we hier niet; die telt vanaf de
 * eerste keer dat zo'n read echt gebeurt (BotPins.noteRead).
 */
public final class ScanReads {
    private ScanReads() {}

    /** Zo diep volgen we een naam die een andere naam is ({@code a = b}, {@code b = pin(1)}); een rondje stopt zo ook. */
    private static final int MAX_DEPTH = 8;

    /** De pinnen die dit programma leest, een bitje per pin ({@code 1 << pin}, pin 1 tot 8). */
    public static int pins(LogicGraph graph) {
        Set<Integer> reachable = graph.reachable();
        // Alle vaste waarden die een naam ergens krijgt (bovenaan of in een when).
        Map<String, List<Expr>> values = new HashMap<>();
        List<Expr> reads = new ArrayList<>();
        for (LogicGraph.Node node : graph.nodes()) {
            if (!reachable.contains(node.id)) {
                continue;
            }
            List<Expr> found = expressions(node);
            if ((node.op == Op.GLOBAL || node.op == Op.SET) && found.size() == 1 && !node.text.isBlank()) {
                values.computeIfAbsent(node.text.strip(), name -> new ArrayList<>()).add(found.getFirst());
            }
            for (Expr expr : found) {
                collectReads(expr, reads);
            }
        }
        int pins = 0;
        for (Expr argument : reads) {
            pins |= resolve(argument, values, 0);
        }
        return pins;
    }

    /** De uitdrukkingen in één blokje: de voorwaarde van een if of while, de waarden tussen de haakjes, een berekende naam. */
    private static List<Expr> expressions(LogicGraph.Node node) {
        List<Expr> found = new ArrayList<>();
        if (node.op.isTrigger() || node.op == Op.DEF) {
            return found; // een trigger heeft alleen vaste tekst; de parameters van een def zijn geen uitdrukking
        }
        if ((node.op == Op.IF || node.op == Op.WHILE) && !node.text.isBlank()) {
            add(found, node.text, true);
        }
        if (!node.expr.isBlank()) {
            try {
                found.addAll(Expr.parseLenientList(node.expr));
            } catch (LogicException e) {
                add(found, node.expr, false);
            }
        }
        if (!node.textExpr.isBlank()) {
            add(found, node.textExpr, false);
        }
        return found;
    }

    private static void add(List<Expr> found, String text, boolean condition) {
        try {
            found.add(Expr.parseLenient(text, condition));
        } catch (LogicException e) {
            // Code die niet klopt, leest ook niets.
        }
    }

    /** Elke {@code read(...)} in deze uitdrukking: wat er tussen zijn haakjes staat. */
    private static void collectReads(Expr expr, List<Expr> reads) {
        switch (expr) {
            case Expr.Or o -> {
                collectReads(o.left(), reads);
                collectReads(o.right(), reads);
            }
            case Expr.And a -> {
                collectReads(a.left(), reads);
                collectReads(a.right(), reads);
            }
            case Expr.Not n -> collectReads(n.inner(), reads);
            case Expr.Compare c -> {
                collectReads(c.left(), reads);
                collectReads(c.right(), reads);
            }
            case Expr.Neg n -> collectReads(n.inner(), reads);
            case Expr.Arith a -> {
                collectReads(a.left(), reads);
                collectReads(a.right(), reads);
            }
            case Expr.Call c -> {
                if (c.function() == Expr.Function.READ && c.args().size() == 1) {
                    reads.add(c.args().getFirst());
                }
                c.args().forEach(arg -> collectReads(arg, reads));
            }
            case Expr.Template t -> t.parts().forEach(part -> collectReads(part, reads));
            case Expr.In i -> collectReads(i.item(), reads);
            case Expr.IsOn i -> collectReads(i.device(), reads);
            default -> { }
        }
    }

    /** Op welke pin(nen) dit leest, als we dat aan de code kunnen zien (een bitje per pin; 0 = niet te zien). */
    private static int resolve(Expr pin, Map<String, List<Expr>> values, int depth) {
        if (depth > MAX_DEPTH) {
            return 0;
        }
        return switch (pin) {
            case Expr.Num n -> bit(n.value());
            case Expr.Call c when c.function() == Expr.Function.PIN && c.args().size() == 1 -> resolve(c.args().getFirst(), values, depth + 1);
            case Expr.Ref r -> {
                int pins = 0;
                for (Expr value : values.getOrDefault(r.name(), List.of())) {
                    pins |= resolve(value, values, depth + 1);
                }
                yield pins;
            }
            default -> 0;
        };
    }

    private static int bit(double number) {
        int pin = (int) Math.rint(number);
        return number == pin && pin >= 1 && pin <= BotBoard.PINS ? 1 << pin : 0;
    }
}
