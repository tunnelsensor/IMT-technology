package com.senne.imttech.armory;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * De omtrek van een wapen op een Pegboard, als lijnen (hoofdstuk 156, jouw melding: "in mijn base is er veel lag").
 *
 * Een vastgezet wapen heeft een geverfde omtrek op het bord (hoofdstuk 71 en 95). Die werd elk beeld gemaakt door het hele
 * wapen negen keer plat te tekenen: één keer als masker en acht keer een randje opgeschoven. Een wapen uit onderdelen heeft
 * honderden tot duizenden vlakjes, dus in een armory met tien vastgezette wapens werden dat elk beeld tienduizenden vlakjes,
 * ook in elk camerabeeld dat het bord zag. Dat was bijna twee derde van al het tekenwerk van je spel in je basis.
 *
 * Nu rekenen we de vorm van het wapen (van voren gezien) één keer uit, als een paar lussen langs zijn rand. Elk beeld
 * tekenen we dan alleen nog een dun lintje langs die lussen, naar buiten toe. Zo ziet de omtrek er hetzelfde uit (een lijn
 * die om het wapen loopt, ook om een gat zoals de trekkerbeugel), voor een fractie van het werk.
 *
 * Deze klasse is alleen rekenwerk (geen Minecraft), zodat een automatische test hem kan nakijken. Het opvangen van de
 * vlakjes en het tekenen zelf doet client/armory/PegboardRenderer.
 *
 * <b>Hoe.</b>
 * <ol>
 *   <li>De vlakjes van het wapen (van voren gezien, dus alleen x en y) kleuren we in op een fijn raster (zie
 *       {@link #trace}): een vakje hoort bij het wapen als zijn midden in een vlakje ligt.</li>
 *   <li>We lopen de rand van het ingekleurde gebied af: elke lus heeft het wapen links van de looprichting. De buitenrand
 *       gaat zo tegen de klok in, de rand van een gat met de klok mee.</li>
 *   <li>De trapjes van het raster op een schuine rand (een greep die schuin staat, een magazijn) strijken we glad
 *       (Douglas-Peucker): een rand die minder dan {@code tolerance} vakjes afwijkt, wordt één rechte lijn.</li>
 * </ol>
 */
public final class PegboardOutline {
    /** Zoveel vakjes langs de langste kant van het wapen (een Glock van 30 pixels: een vakje van een twintigste pixel). */
    public static final int RESOLUTION = 640;
    /**
     * Zoveel vakjes mag een rechte lijn van de getrapte rand afwijken. Een schuine rand op het raster is een trapje waarvan
     * de hoeken tot ongeveer een vakje naast de echte rand liggen (bij een magazijn van 22,5 graden net iets meer); met 1,5
     * wordt dat weer (bijna) één rechte lijn. Een echt hoekje van een wapen is veel groter dan 1,5 vakje (een twintigste
     * pixel van het bord), dus dat blijft.
     */
    public static final float TOLERANCE = 1.5f;
    /**
     * Waar we in elk vakje kijken of het bij het wapen hoort: net naast het midden. Loopt een rand precies door de middens
     * van een rij vakjes (een schuine rand van 45 graden met ronde getallen), dan beslisten afrondingen per vakje of het erbij
     * hoorde, en werd het trapje onregelmatig (gevonden door de test: 148 hoeken voor een schuin vierkant).
     */
    private static final float SAMPLE_X = 0.5137f, SAMPLE_Y = 0.5071f;

    /** Per lus de punten: x0, y0, x1, y1, ... (de lus is gesloten: na het laatste punt komt weer het eerste). */
    private final float[][] loops;
    /** Per lus, per rand i (van punt i naar punt i + 1): de normaal van lengte 1 naar buiten (weg van het wapen). */
    private final float[][] normals;
    /** Per lus, per punt i: de richting halverwege de normalen van de twee randen erlangs (voor een bolle hoek). */
    private final float[][] middles;
    /** Per lus, per punt i: is de hoek daar bol (dan valt er tussen de twee lintjes een gat dat we opvullen)? */
    private final boolean[][] convex;

    private PegboardOutline(float[][] loops) {
        this.loops = loops;
        this.normals = new float[loops.length][];
        this.middles = new float[loops.length][];
        this.convex = new boolean[loops.length][];
        for (int l = 0; l < loops.length; l++) {
            float[] p = loops[l];
            int n = p.length / 2;
            float[] edge = new float[n * 2];
            float[] dir = new float[n * 2];
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float dx = p[2 * j] - p[2 * i];
                float dy = p[2 * j + 1] - p[2 * i + 1];
                float length = (float) Math.sqrt(dx * dx + dy * dy);
                dir[2 * i] = length > 0 ? dx / length : 0;
                dir[2 * i + 1] = length > 0 ? dy / length : 0;
                // Rechts van de looprichting ligt buiten (het wapen ligt links).
                edge[2 * i] = dir[2 * i + 1];
                edge[2 * i + 1] = -dir[2 * i];
            }
            float[] middle = new float[n * 2];
            boolean[] bulge = new boolean[n];
            for (int i = 0; i < n; i++) {
                int before = (i + n - 1) % n;
                // Draait de rand hier naar links (tegen de klok in), dan is de hoek bol: de twee lintjes wijken uiteen.
                float cross = dir[2 * before] * dir[2 * i + 1] - dir[2 * before + 1] * dir[2 * i];
                bulge[i] = cross > 1.0e-6f;
                float mx = edge[2 * before] + edge[2 * i];
                float my = edge[2 * before + 1] + edge[2 * i + 1];
                float length = (float) Math.sqrt(mx * mx + my * my);
                if (length < 1.0e-3f) {
                    // Een hoek van bijna 180 graden (een punt): dan wijst het midden gewoon vooruit, langs de vorige rand.
                    middle[2 * i] = dir[2 * before];
                    middle[2 * i + 1] = dir[2 * before + 1];
                } else {
                    middle[2 * i] = mx / length;
                    middle[2 * i + 1] = my / length;
                }
            }
            normals[l] = edge;
            middles[l] = middle;
            convex[l] = bulge;
        }
    }

    /** De lussen (voor de tests): per lus x0, y0, x1, y1, ... */
    public float[][] loops() {
        return loops;
    }

    /** Wat {@link #emit} met elk stukje lintje doet: een vierhoek met deze vier hoeken (in deze volgorde rond). */
    @FunctionalInterface
    public interface QuadSink {
        void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3);
    }

    /**
     * Het lintje langs de rand, {@code width} breed (in dezelfde eenheid als de punten), naar buiten toe: per rand één
     * vierhoek, en in elke bolle hoek een hoekstukje (zo loopt de lijn ook om een hoek heen dicht, zoals bij acht keer
     * een randje opschuiven). Geeft het aantal vierhoeken.
     */
    public int emit(float width, QuadSink sink) {
        int quads = 0;
        for (int l = 0; l < loops.length; l++) {
            float[] p = loops[l];
            float[] e = normals[l];
            float[] m = middles[l];
            boolean[] bulge = convex[l];
            int n = p.length / 2;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float ax = p[2 * i], ay = p[2 * i + 1];
                float bx = p[2 * j], by = p[2 * j + 1];
                float ox = e[2 * i] * width, oy = e[2 * i + 1] * width;
                sink.quad(ax, ay, ax + ox, ay + oy, bx + ox, by + oy, bx, by);
                quads++;
                if (bulge[i]) {
                    int before = (i + n - 1) % n;
                    sink.quad(ax, ay, ax + e[2 * before] * width, ay + e[2 * before + 1] * width,
                            ax + m[2 * i] * width, ay + m[2 * i + 1] * width, ax + ox, ay + oy);
                    quads++;
                }
            }
        }
        return quads;
    }

    /** Hoeveel vierhoeken {@link #emit} tekent. */
    public int quads() {
        int quads = 0;
        for (boolean[] bulge : convex) {
            quads += bulge.length;
            for (boolean b : bulge) {
                quads += b ? 1 : 0;
            }
        }
        return quads;
    }

    // ================================================================ Uitrekenen

    /**
     * De omtrek van deze vlakjes, van voren gezien: {@code quads} heeft per vlakje 8 getallen (x en y van zijn vier hoeken,
     * rond), {@code count} vlakjes. {@code resolution}: zoveel vakjes langs de langste kant van het raster. {@code tolerance}:
     * hoeveel vakjes een rechte lijn van de getrapte rand mag afwijken. Null als er niets te zien is (geen vlakjes, of alleen
     * vlakjes die je van voren niet ziet).
     */
    public static @Nullable PegboardOutline trace(float[] quads, int count, int resolution, float tolerance) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < count * 4; i++) {
            float x = quads[2 * i], y = quads[2 * i + 1];
            if (!Float.isFinite(x) || !Float.isFinite(y)) {
                continue;
            }
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        float size = Math.max(maxX - minX, maxY - minY);
        if (!(size > 1.0e-6f) || resolution < 4) {
            return null;
        }
        float cell = size / resolution;
        int pad = 2;
        int gw = (int) Math.ceil((maxX - minX) / cell) + 2 * pad + 1;
        int gh = (int) Math.ceil((maxY - minY) / cell) + 2 * pad + 1;
        float ox = minX - pad * cell;
        float oy = minY - pad * cell;
        boolean[] in = new boolean[gw * gh];
        boolean any = false;
        float[] p = new float[8];
        for (int k = 0; k < count; k++) {
            System.arraycopy(quads, 8 * k, p, 0, 8);
            double area = 0;
            float qx0 = Float.POSITIVE_INFINITY, qy0 = Float.POSITIVE_INFINITY;
            float qx1 = Float.NEGATIVE_INFINITY, qy1 = Float.NEGATIVE_INFINITY;
            boolean finite = true;
            for (int c = 0; c < 4; c++) {
                int d = (c + 1) % 4;
                area += (double) p[2 * c] * p[2 * d + 1] - (double) p[2 * d] * p[2 * c + 1];
                finite &= Float.isFinite(p[2 * c]) && Float.isFinite(p[2 * c + 1]);
                qx0 = Math.min(qx0, p[2 * c]);
                qy0 = Math.min(qy0, p[2 * c + 1]);
                qx1 = Math.max(qx1, p[2 * c]);
                qy1 = Math.max(qy1, p[2 * c + 1]);
            }
            // Een vlakje dat je van voren niet ziet (een zijkant), heeft geen oppervlak: overslaan.
            if (!finite || Math.abs(area) < 1.0e-4 * cell * cell) {
                continue;
            }
            double sign = Math.signum(area);
            int i0 = Math.max(0, (int) Math.ceil((qx0 - ox) / cell - SAMPLE_X));
            int i1 = Math.min(gw - 1, (int) Math.floor((qx1 - ox) / cell - SAMPLE_X));
            int j0 = Math.max(0, (int) Math.ceil((qy0 - oy) / cell - SAMPLE_Y));
            int j1 = Math.min(gh - 1, (int) Math.floor((qy1 - oy) / cell - SAMPLE_Y));
            for (int j = j0; j <= j1; j++) {
                float y = oy + (j + SAMPLE_Y) * cell;
                int row = j * gw;
                for (int i = i0; i <= i1; i++) {
                    if (in[row + i]) {
                        continue;
                    }
                    float x = ox + (i + SAMPLE_X) * cell;
                    if (inside(p, sign, x, y)) {
                        in[row + i] = true;
                        any = true;
                    }
                }
            }
        }
        if (!any) {
            return null;
        }
        List<float[]> loops = new ArrayList<>();
        for (int[] loop : walk(in, gw, gh)) {
            int[] simple = simplify(loop, tolerance);
            if (simple.length < 6 || Math.abs(area(simple)) < 2.0) {
                continue; // een spikkeltje van één of twee vakjes: ruis van het raster
            }
            float[] points = new float[simple.length];
            for (int i = 0; i < simple.length; i += 2) {
                points[i] = ox + simple[i] * cell;
                points[i + 1] = oy + simple[i + 1] * cell;
            }
            loops.add(points);
        }
        return loops.isEmpty() ? null : new PegboardOutline(loops.toArray(new float[0][]));
    }

    /** Ligt (x, y) in deze bolle vierhoek (de hoeken rond in de richting {@code sign})? Op de rand telt als erin. */
    private static boolean inside(float[] p, double sign, float x, float y) {
        for (int c = 0; c < 4; c++) {
            int d = (c + 1) % 4;
            double ax = p[2 * c], ay = p[2 * c + 1];
            double cross = (p[2 * d] - ax) * (y - ay) - (p[2 * d + 1] - ay) * (x - ax);
            if (cross * sign < 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * Loopt de randen van het ingekleurde gebied af. Een rand ligt tussen een vakje van het wapen en een leeg vakje, en we
     * lopen hem zo dat het wapen links ligt. Geeft per lus de hoekpunten van het raster (x, y, x, y, ...), alleen waar de
     * richting verandert.
     */
    private static List<int[]> walk(boolean[] in, int gw, int gh) {
        int vw = gw + 1;
        int[] first = new int[vw * (gh + 1)];
        int[] second = new int[vw * (gh + 1)];
        java.util.Arrays.fill(first, -1);
        java.util.Arrays.fill(second, -1);
        // Richtingen: 0 = +x, 1 = +y, 2 = -x, 3 = -y.
        for (int j = 0; j <= gh; j++) {
            for (int i = 0; i < gw; i++) {
                boolean below = j > 0 && in[(j - 1) * gw + i];
                boolean above = j < gh && in[j * gw + i];
                if (above && !below) {
                    add(first, second, j * vw + i, 0);
                } else if (below && !above) {
                    add(first, second, j * vw + i + 1, 2);
                }
            }
        }
        for (int j = 0; j < gh; j++) {
            for (int i = 0; i <= gw; i++) {
                boolean left = i > 0 && in[j * gw + i - 1];
                boolean right = i < gw && in[j * gw + i];
                if (left && !right) {
                    add(first, second, j * vw + i, 1);
                } else if (right && !left) {
                    add(first, second, (j + 1) * vw + i, 3);
                }
            }
        }
        int[] stepX = {1, 0, -1, 0};
        int[] stepY = {0, 1, 0, -1};
        List<int[]> loops = new ArrayList<>();
        for (int start = 0; start < first.length; start++) {
            while (first[start] >= 0 || second[start] >= 0) {
                IntArrayList points = new IntArrayList();
                int vertex = start;
                int direction = take(first, second, vertex, -1);
                int previous = -1;
                int guard = first.length * 2;
                while (direction >= 0 && guard-- > 0) {
                    if (direction != previous) {
                        points.add(vertex % vw);
                        points.add(vertex / vw);
                    }
                    previous = direction;
                    vertex += stepX[direction] + stepY[direction] * vw;
                    if (vertex == start) {
                        break;
                    }
                    direction = take(first, second, vertex, direction);
                }
                // Liep de lus over het beginpunt rechtdoor (geen hoek daar), dan is dat eerste punt geen hoek.
                if (points.size() >= 6 && previous >= 0) {
                    int sx = points.getInt(0), sy = points.getInt(1);
                    int nx = points.getInt(2), ny = points.getInt(3);
                    int dirIn = previous;
                    boolean straight = (dirIn == 0 && ny == sy && nx > sx) || (dirIn == 2 && ny == sy && nx < sx)
                            || (dirIn == 1 && nx == sx && ny > sy) || (dirIn == 3 && nx == sx && ny < sy);
                    if (straight) {
                        points.removeElements(0, 2);
                    }
                }
                if (points.size() >= 6) {
                    loops.add(points.toIntArray());
                }
            }
        }
        return loops;
    }

    private static void add(int[] first, int[] second, int vertex, int direction) {
        if (first[vertex] < 0) {
            first[vertex] = direction;
        } else {
            second[vertex] = direction;
        }
    }

    /**
     * Neemt een rand die bij dit punt begint (en haalt hem weg). Zijn er twee (twee vakjes die elkaar alleen met een
     * hoekje raken), dan de bocht naar links: zo wordt elk vakje een eigen lus, zonder dat een lus zichzelf raakt.
     */
    private static int take(int[] first, int[] second, int vertex, int arriving) {
        int a = first[vertex];
        int b = second[vertex];
        int chosen;
        if (a >= 0 && b >= 0) {
            int left = arriving < 0 ? a : (arriving + 1) % 4;
            chosen = b == left ? b : a;
        } else {
            chosen = a >= 0 ? a : b;
        }
        if (chosen < 0) {
            return -1;
        }
        if (first[vertex] == chosen) {
            first[vertex] = second[vertex];
            second[vertex] = -1;
        } else {
            second[vertex] = -1;
        }
        return chosen;
    }

    /**
     * Strijkt de trapjes glad (Douglas-Peucker op een gesloten lus): punten die minder dan {@code tolerance} van de lijn
     * tussen hun buren afliggen, vallen weg. We beginnen bij het eerste punt en het punt dat daar het verst vandaan ligt
     * (die blijven altijd), en doen elke helft apart.
     */
    static int[] simplify(int[] loop, float tolerance) {
        int n = loop.length / 2;
        if (n < 4) {
            return loop;
        }
        int far = 0;
        long best = -1;
        for (int i = 1; i < n; i++) {
            long dx = loop[2 * i] - loop[0];
            long dy = loop[2 * i + 1] - loop[1];
            long d = dx * dx + dy * dy;
            if (d > best) {
                best = d;
                far = i;
            }
        }
        boolean[] keep = new boolean[n];
        keep[0] = true;
        keep[far] = true;
        double tol2 = (double) tolerance * tolerance;
        keepBetween(loop, n, 0, far, tol2, keep);
        keepBetween(loop, n, far, n, tol2, keep);
        IntArrayList out = new IntArrayList();
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                out.add(loop[2 * i]);
                out.add(loop[2 * i + 1]);
            }
        }
        return out.toIntArray();
    }

    /** Douglas-Peucker tussen punt {@code from} en {@code to} (to mag n zijn: dan is dat weer punt 0), zonder recursie. */
    private static void keepBetween(int[] loop, int n, int from, int to, double tol2, boolean[] keep) {
        IntArrayList stack = new IntArrayList();
        stack.add(from);
        stack.add(to);
        while (!stack.isEmpty()) {
            int b = stack.popInt();
            int a = stack.popInt();
            if (b - a < 2) {
                continue;
            }
            double ax = loop[2 * (a % n)], ay = loop[2 * (a % n) + 1];
            double bx = loop[2 * (b % n)], by = loop[2 * (b % n) + 1];
            double dx = bx - ax, dy = by - ay;
            double length2 = dx * dx + dy * dy;
            int worst = -1;
            double worstDistance = tol2;
            for (int i = a + 1; i < b; i++) {
                double px = loop[2 * (i % n)] - ax, py = loop[2 * (i % n) + 1] - ay;
                double distance2;
                if (length2 < 1.0e-12) {
                    distance2 = px * px + py * py;
                } else {
                    double cross = px * dy - py * dx;
                    distance2 = cross * cross / length2;
                }
                if (distance2 > worstDistance) {
                    worstDistance = distance2;
                    worst = i;
                }
            }
            if (worst >= 0) {
                keep[worst % n] = true;
                stack.add(a);
                stack.add(worst);
                stack.add(worst);
                stack.add(b);
            }
        }
    }

    /** De oppervlakte van een lus (in vakjes in het kwadraat): positief tegen de klok in, negatief met de klok mee. */
    static double area(int[] loop) {
        int n = loop.length / 2;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            sum += (double) loop[2 * i] * loop[2 * j + 1] - (double) loop[2 * j] * loop[2 * i + 1];
        }
        return sum / 2;
    }

    /** De oppervlakte van een lus in de eenheid van de punten (voor de tests): positief tegen de klok in. */
    public static double area(float[] loop) {
        int n = loop.length / 2;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            sum += (double) loop[2 * i] * loop[2 * j + 1] - (double) loop[2 * j] * loop[2 * i + 1];
        }
        return sum / 2;
    }
}
