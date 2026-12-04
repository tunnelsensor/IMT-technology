package com.senne.imttech.structures;

import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.logic.KeycardItem;
import com.senne.imttech.logic.LogicStore;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.raven.RavenSoldierEntity;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.SecurityDevices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * De bewakers van een Biebia's Industries Tower en wat ze op zak hebben (hoofdstuk 54, jouw notitie: "al
 * geconfigureerde keycards die je kunt krijgen van de guards die je toevoegt, makkelijker door de security").
 *
 * - Een <b>guard</b> (de markering "raven_guard" in de lobby en voor de generatorkamer, zie tools/bouwwereld.py)
 *   is een Raven-soldaat die bij zijn dood een keycard van de toren laat vallen: geschreven op de kern van de toren, in de
 *   groep "staff". De kern krijgt die groep en de kaart pas op dat moment (de kern weet pas in de wereld wat zijn IP is).
 * - Biebia's kern (een kern van niemand) krijgt bij zijn eerste tick het diagram <b>"Generator room"</b>: een staff-kaart
 *   op de lezer "Power door" zet de poort van rayshields "Power gate" acht seconden uit; een andere kaart geeft alarm.
 *   Dat is meteen een voorbeeld van hoe lezers, groepen en diagrammen samenwerken: hack de toren en kijk in de app
 *   Logic. De lezer heet al zo (zijn naam staat in het bouwbestand); de zenders krijgen hun naam hier, want een kern
 *   van niemand heeft geen eigenaar met een apparatenlijst (zie {@link #refreshBiebiaDevices}).
 */
public final class TowerGuards {
    private TowerGuards() {}

    public static final String GUARD = "raven_guard";
    public static final String STAFF = "staff";
    public static final String PROGRAM = "Generator room";
    public static final String POWER_DOOR = "Power door";
    public static final String POWER_GATE = "Power gate";
    /** Zo ver van de lezer "Power door" staan de zenders van de poort (hooguit). */
    private static final double GATE_REACH = 6.5;

    /** Hoofdstuk 164: de voordeur van het End Lab: een staff-kaart op de lezer "Lab door" zet de poort "Lab gate" uit. */
    public static final String LAB_DOOR = "Lab door";
    public static final String LAB_GATE = "Lab gate";
    public static final String LAB_SOURCE = """
            when keycard("Lab door"):
                if card.in_group("staff"):
                    accept()
                    log("Staff card at the lab door")
                    off("Lab gate")
                    wait(8)
                    on("Lab gate")
                else:
                    deny()
                    alarm("Unknown card at the lab door")
            """;

    /**
     * Een lezer en de poort die hij opent: de zenders binnen GATE_REACH van een lezer met deze naam komen in deze groep, en
     * het diagram dat de poort opent (null = al geïnstalleerd door {@link #installBiebiaLogic}).
     */
    private record Gate(String door, String group, @org.jetbrains.annotations.Nullable String program,
                        @org.jetbrains.annotations.Nullable String source) {}

    private static final List<Gate> GATES = List.of(
            new Gate(POWER_DOOR, POWER_GATE, null, null),
            new Gate(LAB_DOOR, LAB_GATE, LAB_DOOR, LAB_SOURCE));

    /** Hoofdstuk 60: Biebia's tweede diagram: een robot of drone meldt "contact" of "man down", en iedereen komt. */
    public static final String SECURITY = "Security";
    public static final String SECURITY_SOURCE = """
            # Biebia's security: a guard robot or drone that has someone (or finds a body)
            # sends a message; every guard and drone of the tower comes to its spot.
            when message("contact"):
                log("Contact reported by " + sender.name)
                order("Tower guards", "alarm", sender.x, sender.y, sender.z)
                order("Tower drones", "alarm", sender.x, sender.y, sender.z)

            when message("man down"):
                log("Man down reported by " + sender.name)
                order("Tower guards", "alarm", sender.x, sender.y, sender.z)
                order("Tower drones", "alarm", sender.x, sender.y, sender.z)
            """;

    public static final String SOURCE = """
            when keycard("Power door"):
                if card.in_group("staff"):
                    accept()
                    log("Staff card at the generator room")
                    off("Power gate")
                    wait(8)
                    on("Power gate")
                else:
                    deny()
                    alarm("Unknown card at the generator room")
            """;

    /** Een bewaker met een keycard op zak, op deze plek (zoals BiebiaBunkerPiece.spawnSoldier, plus de kaart). */
    public static void spawnGuard(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        spawnGuard(level, pos, random, List.of());
    }

    /** Hetzelfde, met zijn route (hoofdstuk 60; de bewakers van de toren staan op een post: leeg). */
    public static void spawnGuard(ServerLevelAccessor level, BlockPos pos, RandomSource random, List<BlockPos> route) {
        spawnGuard(level, pos, random.nextFloat() * 360, route, "", "", 0);
    }

    /** Hoofdstuk 165a stap 5: een bewaker uit een spawnblok: zijn kijkrichting, route en de kaart die hij draagt. */
    public static @org.jetbrains.annotations.Nullable RavenSoldierEntity spawnGuard(ServerLevelAccessor level, BlockPos pos, float yaw,
            List<BlockPos> route, String groups, String label, int colour) {
        ServerLevel serverLevel = level.getLevel();
        RavenSoldierEntity soldier = ModEntities.RAVEN_SOLDIER.get().create(serverLevel);
        if (soldier == null) {
            return null;
        }
        soldier.setCard(groups, label, colour);
        soldier.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        soldier.setPersistenceRequired();
        soldier.setKeycardGuard(true);
        soldier.setRoute(route);
        level.addFreshEntityWithPassengers(soldier);
        return soldier;
    }

    /**
     * De keycard van een bewaker die hier sterft: geschreven op de kern die deze plek beschermt, in de groep "staff".
     * Leeg als er geen kern is (de bewaker liep ver weg) of de kern vol zit.
     */
    public static ItemStack staffCard(ServerLevel level, BlockPos at) {
        return staffCard(level, at, "", "", 0);
    }

    /**
     * Hoofdstuk 165a stap 5: de kaart van een bewaker uit een spawnblok, in de keycardgroepen die daar staan (komma's ertussen;
     * leeg = "staff"), met dat etiket en die kleur (leeg en 0 = "Staff pass", groen). Een groep die de kern nog niet kent,
     * komt erbij (bovenaan).
     */
    public static ItemStack staffCard(ServerLevel level, BlockPos at, String groups, String label, int colour) {
        SecurityCoreBlockEntity core = SecurityCores.coreAt(level, at);
        if (core == null) {
            return ItemStack.EMPTY;
        }
        core.ensureSystem(level);
        LogicStore store = core.logic();
        List<String> wanted = new java.util.ArrayList<>();
        for (String group : (groups == null ? "" : groups).split(",")) {
            if (!group.isBlank()) {
                wanted.add(group.strip());
            }
        }
        if (wanted.isEmpty()) {
            wanted.add(STAFF);
        }
        for (String group : wanted) {
            if (!store.hasGroup(group)) {
                store.addGroup(group, "");
            }
        }
        LogicStore.Card card = store.issue(label == null || label.isBlank() ? "Staff pass" : label.strip(),
                colour >= 1 && colour <= 8 ? colour : 2, "Biebia", wanted.getFirst());
        if (card == null) {
            return ItemStack.EMPTY;
        }
        for (String group : wanted.subList(1, wanted.size())) {
            store.addToGroup(card.number(), group);
        }
        ItemStack stack = new ItemStack(ModItems.KEYCARD.get());
        KeycardItem.write(stack, KeycardData.forCore(core, card.number(), card.colour(), card.label()));
        core.setChanged();
        return stack;
    }

    /** Het diagram en de groep van Biebia's kern (bij zijn eerste tick, zie SecurityCoreBlockEntity.ensureSystem). */
    public static void installBiebiaLogic(LogicStore store) {
        if (!store.hasGroup(STAFF)) {
            store.addGroup(STAFF, "");
        }
        if (store.program(PROGRAM) == null) {
            var graph = GraphConverter.toGraph(ScriptParser.parse(SOURCE), null);
            store.put(null, new LogicProgram(PROGRAM, true, graph, SOURCE, ProgramKind.SERVER));
        }
        if (store.program(SECURITY) == null) {
            var graph = GraphConverter.toGraph(ScriptParser.parse(SECURITY_SOURCE), null);
            store.put(null, new LogicProgram(SECURITY, true, graph, SECURITY_SOURCE, ProgramKind.SERVER));
        }
    }

    /**
     * Het netwerk van een kern van niemand: de laserpoorten bij een lezer "Power door" zitten in de groep "Power gate" (zo
     * schakelt Biebia's diagram ze). Sinds hoofdstuk 158 staat dat in het netwerkboek van de kern (zie NetworkBooks), dus wie
     * de kern hackt, houdt die groep. Hoofdstuk 164: net zo de lezer "Lab door" en de poort "Lab gate" van het End Lab; staat
     * zo'n lezer bij de kern, dan krijgt de kern ook het diagram dat die poort opent (een toren heeft er geen, en krijgt het
     * dus ook niet).
     */
    public static void refreshBiebiaDevices(ServerLevel level, SecurityCoreBlockEntity core) {
        if (core.ownerId() != null || core.systemId() == null) {
            return;
        }
        SecurityDevices.Found found = SecurityDevices.scan(level, core);
        for (Gate gate : GATES) {
            List<BlockPos> readers = new ArrayList<>();
            for (BlockPos pos : found.inputs()) {
                if (level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device && gate.door().equalsIgnoreCase(device.name())) {
                    readers.add(pos);
                }
            }
            if (readers.isEmpty()) {
                continue;
            }
            if (gate.program() != null && core.logic().program(gate.program()) == null) {
                var graph = GraphConverter.toGraph(ScriptParser.parse(gate.source()), null);
                core.logic().put(null, new LogicProgram(gate.program(), true, graph, gate.source(), ProgramKind.SERVER));
                core.setChanged();
            }
            groupGate(level, core, found, readers, gate.group());
        }
    }

    /** De zenders binnen GATE_REACH van deze lezers komen in de groep {@code group} van het netwerkboek van de kern. */
    private static void groupGate(ServerLevel level, SecurityCoreBlockEntity core, SecurityDevices.Found found, List<BlockPos> readers,
                                  String group) {
        var books = com.senne.imttech.security.net.NetworkBooks.get(level.getServer());
        java.util.UUID system = core.systemId();
        for (BlockPos emitter : found.emitters()) {
            boolean near = false;
            for (BlockPos reader : readers) {
                near |= emitter.distSqr(reader) <= GATE_REACH * GATE_REACH;
            }
            if (!near) {
                continue;
            }
            List<BlockPos> members = com.senne.imttech.security.net.Networks.members(level, emitter);
            if (com.senne.imttech.security.net.Networks.entryOf(level, members) == null) {
                com.senne.imttech.security.net.Networks.register(level, emitter, members, null);
            }
            com.senne.imttech.redstone.Relay entry = com.senne.imttech.security.net.Networks.entryOf(level, members);
            if (entry == null || !system.equals(books.ownerOf(com.senne.imttech.security.net.DeviceKey.of(entry)))
                    || entry.hasGroup()) {
                continue;
            }
            var tree = books.bookOf(system).devices();
            if (!tree.hasGroup(group)) {
                books.setTree(system, tree.withGroup(group, ""));
            }
            books.setGroup(system, com.senne.imttech.security.net.DeviceKey.of(entry), group);
        }
    }
}
