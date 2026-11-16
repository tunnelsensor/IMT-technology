package com.senne.imttech.logic;

import com.senne.imttech.logic.program.LogicProgram;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * Malware die op een kern staat (hoofdstuk 133): een "infectie". Hij zit verstopt in een programma van die kern (de
 * {@code carrier}: het nuttige programma waarin hij meekwam, of een programma met een onschuldige naam). In de app Logic
 * zie je alleen dat programma, nooit de malware zelf. Gooi je dat programma weg, dan is de malware ook weg.
 * <p>
 * Alles wat hij doet, gaat langzaam (zie logic/Malware) en laat sporen na in het logboek, met de naam van dat programma
 * en zijn procesnummer ({@code pid}): zo kun je hem vinden. Wat hij steelt, gaat naar wie hem maakte ({@code author},
 * en Messages op de kern met IP {@code home}).
 */
public final class Infection {
    /**
     * Wat malware (een tijdje) uitzette, en hoe het daarvoor stond. Staat in de kern zelf (LogicStore), niet in de malware:
     * gooi je de malware weg, dan gaat het na zijn tijd toch weer aan.
     */
    public record Sabotage(String kind, long until, boolean previous) {}

    /** De malware zelf: op slot (zijn code is van de maker), met als naam "#" + het procesnummer. */
    LogicProgram program;
    /** De naam van de malware zoals de maker hem noemde ("Spy"): staat in wat hij naar de maker stuurt. */
    final String malwareName;
    /** Het programma waarin hij zit (hoofdletters maken niet uit). */
    String carrier;
    final @Nullable UUID author;
    final String authorName;
    /** Het IP van de kern waar de maker hem schreef: daar komen in Messages de berichten. */
    final String home;
    final int pid;
    /** Wanneer hij geïnstalleerd werd (speltijd), en of hij al begon (na de wachttijd: malware is traag). */
    final long installedAt;
    boolean started;
    /** Liep zijn when installed: helemaal af? Zo niet, dan begint die na een herstart opnieuw. */
    boolean installDone;
    /** Staat de achterdeur open (backdoor())? */
    boolean backdoor;
    /** Is hij een worm (spread())? En welke kaart (nummer:versie) besmette hij het laatst. */
    boolean spreading;
    String spreadKey = "";

    Infection(LogicProgram program, String malwareName, String carrier, @Nullable UUID author, String authorName, String home,
              int pid, long installedAt) {
        this.program = program;
        this.malwareName = malwareName;
        this.carrier = carrier;
        this.author = author;
        this.authorName = authorName;
        this.home = home;
        this.pid = pid;
        this.installedAt = installedAt;
    }

    public LogicProgram program() {
        return program;
    }

    public String carrier() {
        return carrier;
    }

    public @Nullable UUID author() {
        return author;
    }

    public String authorName() {
        return authorName;
    }

    public String home() {
        return home;
    }

    public int pid() {
        return pid;
    }

    public boolean started() {
        return started;
    }

    public boolean backdoor() {
        return backdoor;
    }

    public boolean spreading() {
        return spreading;
    }

    public String malwareName() {
        return malwareName;
    }

    /** Hoe hij in het logboek heet: het programma waarin hij zit, met zijn procesnummer ("Mine car (#4711)"). */
    public String process() {
        return carrier + " (#" + pid + ")";
    }

    /** De poort van zijn achterdeur (een spoor in het logboek: "opened port 44711"). */
    public int port() {
        return 40000 + pid;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Program", program.save());
        tag.putString("Name", malwareName);
        tag.putString("Carrier", carrier);
        if (author != null) {
            tag.putUUID("Author", author);
        }
        tag.putString("AuthorName", authorName);
        tag.putString("Home", home);
        tag.putInt("Pid", pid);
        tag.putLong("Installed", installedAt);
        tag.putBoolean("Started", started);
        tag.putBoolean("InstallDone", installDone);
        tag.putBoolean("Backdoor", backdoor);
        tag.putBoolean("Spreading", spreading);
        tag.putString("SpreadKey", spreadKey);
        return tag;
    }

    static @Nullable Infection load(CompoundTag tag) {
        LogicProgram program = LogicProgram.load(tag.getCompound("Program"));
        if (program.kind() != com.senne.imttech.logic.program.ProgramKind.MALWARE || tag.getString("Carrier").isBlank()) {
            return null;
        }
        Infection infection = new Infection(program, tag.getString("Name"), tag.getString("Carrier"),
                tag.hasUUID("Author") ? tag.getUUID("Author") : null, tag.getString("AuthorName"), tag.getString("Home"),
                tag.getInt("Pid"), tag.getLong("Installed"));
        infection.started = tag.getBoolean("Started");
        infection.installDone = tag.getBoolean("InstallDone");
        infection.backdoor = tag.getBoolean("Backdoor");
        infection.spreading = tag.getBoolean("Spreading");
        infection.spreadKey = tag.getString("SpreadKey");
        return infection;
    }
}
