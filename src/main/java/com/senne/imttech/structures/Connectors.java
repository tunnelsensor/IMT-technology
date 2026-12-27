package com.senne.imttech.structures;

import com.senne.imttech.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Het connectorblok (/bw connector): in een kamerbestand zegt het "aan mij hangen deze kamers, met deze offset". Een regel is
 * {@code kamer dx dy dz [in]}:
 * <ul>
 *   <li>{@code kamer}: de kamer die eraan komt (een andere kamer van hetzelfde gebouw, bv. "stairs"), of {@code next}: een
 *       correctie op de volgende kamer van de ruggengraat. Die komt gewoon op de plek van de standaardregel (in/out van
 *       building.json); {@code next} schuift haar daar alleen een stukje vandaan, voor als de aansluiting niet precies
 *       klopt. Het connectorblok vervangt de standaardregel dus niet.</li>
 *   <li>{@code dx dy dz}: bij {@code next} de verschuiving ten opzichte van de standaardplek (x, y, z in de maten van dit
 *       bestand); bij een andere kamer van het connectorblok tot de ingang van die kamer (het midden van haar noordkant, op hoogte
 *       {@code in}), in de maten van dit bestand. Negatief mag: de kamers steken dan in elkaar.</li>
 *   <li>{@code in}: op welke hoogte je die kamer binnenkomt (standaard 1, zoals in building.json).</li>
 * </ul>
 * De offsets draaien mee met de kamer (en dus met het gebouw). Alles na een # is commentaar.
 */
public final class Connectors {
    private Connectors() {}

    /** De naam voor "de volgende kamer van de ruggengraat". */
    public static final String NEXT = "next";
    public static final int MAX_LINKS = 16;
    public static final int MAX_OFFSET = 256;

    public record Link(String room, BlockPos offset, int in) {
        public boolean isNext() {
            return NEXT.equals(room);
        }

        public String text() {
            return room + " " + offset.getX() + " " + offset.getY() + " " + offset.getZ() + (in != 1 ? " " + in : "");
        }
    }

    /** Eén connectorblok in een kamer: waar het staat (in het bestand) en wat eraan hangt. */
    public record Connector(BlockPos at, List<Link> links) {}

    // ---------------------------------------------------------------- tekst

    /** De regels uit het scherm; gooit een IllegalArgumentException met "regel N: wat er mis is". */
    public static List<Link> parse(String text) {
        List<Link> links = new ArrayList<>();
        String[] lines = text.split("\\R", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] part = line.split("\\s+");
            String where = "Line " + (i + 1) + ": ";
            if (part.length < 4 || part.length > 5) {
                throw new IllegalArgumentException(where + "write 'room dx dy dz' (and optionally the entry height).");
            }
            if (!part[0].matches("[a-z0-9_]{1,40}")) {
                throw new IllegalArgumentException(where + "'" + part[0] + "' is not a room name (a-z, 0-9, _).");
            }
            try {
                int dx = number(part[1]);
                int dy = number(part[2]);
                int dz = number(part[3]);
                int in = part.length == 5 ? number(part[4]) : 1;
                links.add(new Link(part[0], new BlockPos(dx, dy, dz), in));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(where + "the numbers must be whole numbers, at most " + MAX_OFFSET + " away.");
            }
            if (links.size() > MAX_LINKS) {
                throw new IllegalArgumentException(where + "at most " + MAX_LINKS + " rooms per connector.");
            }
        }
        return links;
    }

    private static int number(String text) {
        int value = Integer.parseInt(text);
        if (Math.abs(value) > MAX_OFFSET) {
            throw new NumberFormatException(text);
        }
        return value;
    }

    public static String format(List<Link> links) {
        StringBuilder text = new StringBuilder();
        for (Link link : links) {
            text.append(link.text()).append('\n');
        }
        return text.toString();
    }

    // ---------------------------------------------------------------- opslaan

    public static ListTag write(List<Link> links) {
        ListTag list = new ListTag();
        for (Link link : links) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Room", link.room());
            tag.putInt("X", link.offset().getX());
            tag.putInt("Y", link.offset().getY());
            tag.putInt("Z", link.offset().getZ());
            if (link.in() != 1) {
                tag.putInt("In", link.in());
            }
            list.add(tag);
        }
        return list;
    }

    public static List<Link> read(CompoundTag tag) {
        List<Link> links = new ArrayList<>();
        for (Tag element : tag.getList("Links", Tag.TAG_COMPOUND)) {
            CompoundTag link = (CompoundTag) element;
            if (links.size() < MAX_LINKS && !link.getString("Room").isEmpty()) {
                links.add(new Link(link.getString("Room"), new BlockPos(link.getInt("X"), link.getInt("Y"), link.getInt("Z")),
                        link.contains("In") ? link.getInt("In") : 1));
            }
        }
        return links;
    }

    /** Alle connectorblokken in een kamer (uit haar bestand of uit wat er nu op haar kavel staat). */
    public static List<Connector> of(StructureTemplate template) {
        List<Connector> result = new ArrayList<>();
        for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(),
                ModBlocks.CONNECTOR_BLOCK.get(), false)) {
            if (info.nbt() != null) {
                List<Link> links = read(info.nbt());
                if (!links.isEmpty()) {
                    result.add(new Connector(info.pos(), links));
                }
            }
        }
        return result;
    }
}
