package com.senne.imttech.security.os;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Het logboek van een beveiligingssysteem: wie binnenkwam, wie beschoten werd, wie probeerde te
 * hacken, foute wachtwoorden, valstrikken, een nieuwe eigenaar. Je leest het in het Logs-venster
 * van de desktop.
 *
 * Alleen de laatste MAX_ENTRIES regels blijven bewaard (de oudste valt eraf).
 * <p>
 * Hoofdstuk 138: een regel kan <b>gemarkeerd</b> zijn ({@code flag}: waarom), door een serverdiagram met
 * {@code when logged:} en {@code flag("...")}. In Logs is hij dan rood, met de reden ervoor.
 * <p>
 * Hoofdstuk 140 (jouw wens: "logs verander aantal sec geleden naar datum + tijd ... er moet ook filter zijn voor sorteer
 * op datum, plaats... ook moet je kunnen zoeken op 1 specifiek device"): een regel onthoudt ook de <b>echte tijd</b> (de
 * klok van de server), bij welk <b>apparaat</b> het gebeurde, en de <b>groepen</b> van de keycard. Daarmee toont, sorteert
 * en zoekt de app Logs. Een regel van voor dat hoofdstuk heeft die drie niet (0, "" en een lege lijst).
 */
public final class EventLog {
    public static final int MAX_ENTRIES = 64;

    /** Alleen voor tests (hoofdstuk 151): true/false dwingt automatische logs af, null = de config. */
    public static volatile @org.jetbrains.annotations.Nullable Boolean automaticOverride;

    /** Soort regel: bepaalt het icoontje en de kleur in het Logs-venster. */
    public enum Type { ENTRY, SHOT, HACK, LOGIN_FAIL, LOGIN, TRAP, OWNER, DEVICE, SYSTEM, LOGIC, ALARM, HEAT, ZONE, TRAINING,
        /** Hoofdstuk 133: een verbinding naar buiten (wat malware stuurt, een achterdeur). */
        NET }

    /**
     * Eén regel: wanneer (speltijd in ticks), wat voor soort, de tekst (Engels), en (hoofdstuk 138) waarom gemarkeerd ("" =
     * niet). Sinds hoofdstuk 140 ook: {@code wall} = de echte tijd (milliseconden sinds 1970, van de klok van de server; 0 =
     * onbekend), {@code device} = de naam van het apparaat waar het gebeurde ("" = geen), en {@code groups} = de groepen
     * van de keycard (leeg = geen kaart).
     * <p>
     * De speltijd blijft erbij: daarmee vindt {@link #flag} een regel terug, en de echte klok kan verspringen (zomertijd,
     * of iemand die de klok van de server verzet).
     */
    public record Entry(long time, Type type, String text, String flag, long wall, String device, List<String> groups) {
        public Entry {
            groups = List.copyOf(groups);
        }

        public Entry(long time, Type type, String text) {
            this(time, type, text, "", 0L, "", List.of());
        }

        public Entry(long time, Type type, String text, String flag) {
            this(time, type, text, flag, 0L, "", List.of());
        }

        /** Dezelfde regel, maar gemarkeerd: al het andere (ook de tijd, het apparaat en de groepen) blijft. */
        Entry withFlag(String reason) {
            return new Entry(time, type, text, reason, wall, device, groups);
        }
    }

    /** Zo staat de tijd in de app Logs (jouw voorbeeld: "19/11/26 - 22:18"). */
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("dd/MM/yy - HH:mm");
    /** Wat er staat bij een regel zonder echte tijd (van voor hoofdstuk 140): even breed, zodat de tabel recht blijft. */
    public static final String NO_CLOCK = "--/--/-- - --:--";

    /**
     * De echte tijd van een regel als tekst, in deze tijdzone. De server schrijft de tijd op, je eigen spel toont hem in
     * de tijdzone van je pc: een gehuurde server loopt vaak op een andere klok (UTC), en dan stond er een uur of twee
     * verschil tussen je logboek en je horloge.
     */
    public static String clock(long wall, ZoneId zone) {
        return wall <= 0 ? NO_CLOCK : CLOCK.format(Instant.ofEpochMilli(wall).atZone(zone));
    }

    private final Deque<Entry> entries = new ArrayDeque<>();

    public void add(long time, Type type, String text) {
        append(new Entry(time, type, text));
    }

    /** Staat precies deze regel in het logboek? */
    public boolean contains(Entry entry) {
        for (Entry other : entries) {
            if (other == entry) {
                return true;
            }
        }
        return false;
    }

    /** Voegt een regel toe en geeft hem terug (hoofdstuk 138: zo kan when logged: precies deze regel markeren). */
    public Entry append(Entry entry) {
        entries.addLast(entry);
        while (entries.size() > MAX_ENTRIES) {
            entries.removeFirst();
        }
        return entry;
    }

    /**
     * Markeert deze regel (dezelfde, niet een die er alleen op lijkt). Geeft false als hij er niet meer is (intussen van het
     * logboek gevallen) of al gemarkeerd was.
     */
    public boolean flag(Entry entry, String reason) {
        List<Entry> all = new ArrayList<>(entries);
        int at = -1;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i) == entry) {
                at = i;
            }
        }
        // Werd het logboek intussen opnieuw geladen (de wereld rond de kern ging even uit), dan is het dezelfde regel als
        // hij er nog precies zo staat (tijd, soort en tekst), en nog niet gemarkeerd (de nalezing).
        for (int i = all.size() - 1; at < 0 && i >= 0; i--) {
            Entry other = all.get(i);
            if (other.time() == entry.time() && other.type() == entry.type() && other.text().equals(entry.text())
                    && other.flag().isEmpty()) {
                at = i;
            }
        }
        for (int i = 0; i < all.size(); i++) {
            if (i == at) {
                entry = all.get(i);
                if (!entry.flag().isEmpty()) {
                    return false;
                }
                all.set(i, entry.withFlag(reason.isBlank() ? "suspicious" : reason));
                entries.clear();
                entries.addAll(all);
                return true;
            }
        }
        return false;
    }

    /** Alle regels, de oudste eerst. */
    public List<Entry> entries() {
        return new ArrayList<>(entries);
    }

    public void clear() {
        entries.clear();
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (Entry entry : entries) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("T", entry.time());
            tag.putString("K", entry.type().name());
            tag.putString("X", entry.text());
            if (!entry.flag().isEmpty()) {
                tag.putString("F", entry.flag());
            }
            // Hoofdstuk 140: alleen als ze er zijn, zodat een logboek van vroeger precies zo bewaard blijft.
            if (entry.wall() > 0) {
                tag.putLong("W", entry.wall());
            }
            if (!entry.device().isEmpty()) {
                tag.putString("D", entry.device());
            }
            if (!entry.groups().isEmpty()) {
                ListTag groups = new ListTag();
                for (String group : entry.groups()) {
                    groups.add(StringTag.valueOf(group));
                }
                tag.put("G", groups);
            }
            list.add(tag);
        }
        return list;
    }

    public static EventLog load(ListTag list) {
        EventLog log = new EventLog();
        for (Tag element : list) {
            CompoundTag tag = (CompoundTag) element;
            Type type;
            try {
                type = Type.valueOf(tag.getString("K"));
            } catch (IllegalArgumentException e) {
                type = Type.SYSTEM;
            }
            // Een regel van voor hoofdstuk 140 heeft geen W, D of G: dat leest als 0, "" en een lege lijst.
            List<String> groups = new ArrayList<>();
            for (Tag group : tag.getList("G", Tag.TAG_STRING)) {
                groups.add(group.getAsString());
            }
            log.append(new Entry(tag.getLong("T"), type, tag.getString("X"), tag.getString("F"),
                    tag.getLong("W"), tag.getString("D"), groups));
        }
        return log;
    }
}
