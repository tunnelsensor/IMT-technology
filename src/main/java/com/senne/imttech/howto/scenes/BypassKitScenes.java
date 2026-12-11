package com.senne.imttech.howto.scenes;

import com.senne.imttech.bypass.Bypass;
import com.senne.imttech.bypass.CircuitPuzzle;
import com.senne.imttech.bypass.PanelOrders;
import com.senne.imttech.bypass.ReaderTamper;
import com.senne.imttech.bypass.WireTangle;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.howto.HowToCue;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.logic.CodePanelBlock;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.shield.ShieldColor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How it works van de Bypass Kit, categorie "Breach" (hoofdstuk 168, jouw wens: "hoe je met een kit binnen komt bij zowel
 * de keycard als code als lasergate"). Vier animaties:
 * <ol>
 *   <li>een keycardlezer kraken, in de wereld en ingezoomd (hoofdstuk 171): het echte circuit op het blok, stukje voor
 *       stukje gedraaid uit dezelfde puzzel als het spel, met één keer een ALARM dat goed afloopt;</li>
 *   <li>de verborgen knop, de Remote, wat de eigenaar ziet en hoe hij het repareert;</li>
 *   <li>een codepaneel kraken, in de wereld en ingezoomd (hoofdstuk 170): het stof, twee pogingen die niet goed zijn, en
 *       de goede (de getallen rekent PanelOrders uit, zoals het spel);</li>
 *   <li>een laserpoort kraken met het echte scherm dat zichzelf speelt (de cue Live).</li>
 * </ol>
 * Alles zonder server: de puzzels komen uit een vast getal, zoals in het spel.
 */
public final class BypassKitScenes {
    private BypassKitScenes() {}

    /** Hoe ver de camera inzoomt op een lezer of paneel (zoals je eigen camera als je het kraakt). */
    private static final float ZOOM = 6.0f;
    /** Het voorbeeld van een code: twee keer dezelfde 1, zo zie je dikkere afdrukken. */
    private static final String CODE = "3141";

    public static List<HowToScene> bypassKit() {
        return List.of(reader(), trigger(), panel(), wires());
    }

    // ================================================================ Hulpjes voor de lezer

    /** Eén klik op een stukje van het circuit: welk vakje, welke kant op (1 = rechtsom), en hoe alles daarna staat. */
    private record Turn(int cell, int dir, int[] rotations, boolean alarm) {}

    /**
     * Het voorbeeld van de lezer: de eerste puzzel vanaf een vast getal met een kort pad, waarin een verkeerde draai van een
     * stukje op het pad een ALARM raakt (zo laat de animatie dat één keer zien). Elke keer dezelfde.
     */
    static long readerSeed() {
        for (long seed = 1680; seed < 2180; seed++) {
            CircuitPuzzle puzzle = CircuitPuzzle.generate(seed, false);
            if (puzzle.pathOrder().size() <= 12 && solve(puzzle, true).stream().anyMatch(Turn::alarm)) {
                return seed;
            }
        }
        return 1680;
    }

    /**
     * Zoals de showcase van ReaderZoomScreen: vanaf CARD elk stukje van het pad de kortste kant op tot het aansluit. Met
     * {@code showAlarm} draait het voorbeeld één keer een stukje zo dat het signaal een ALARM raakt, en dan meteen verder.
     */
    private static List<Turn> solve(CircuitPuzzle puzzle, boolean showAlarm) {
        List<Turn> turns = new ArrayList<>();
        int[] rotations = puzzle.start();
        int[] goal = puzzle.solution();
        boolean alarmDone = !showAlarm;
        List<Integer> order = new ArrayList<>(puzzle.pathOrder());
        for (int cell = 0; cell < puzzle.cells(); cell++) {
            if (puzzle.isOnPath(cell) && !order.contains(cell)) {
                order.add(cell);
            }
        }
        for (int cell : order) {
            if (!alarmDone) {
                for (int extra = 1; extra < 4 && !alarmDone; extra++) {
                    int[] trial = rotations.clone();
                    trial[cell] = Math.floorMod(trial[cell] + extra, 4);
                    CircuitPuzzle.Signal signal = puzzle.signal(trial);
                    if (!signal.alarms().isEmpty() && !signal.accepted()
                            && puzzle.connections(cell, trial) != puzzle.connections(cell, goal)) {
                        for (int i = 0; i < extra; i++) {
                            rotations = rotations.clone();
                            rotations[cell] = Math.floorMod(rotations[cell] + 1, 4);
                            turns.add(new Turn(cell, 1, rotations, !puzzle.signal(rotations).alarms().isEmpty()));
                        }
                        alarmDone = true;
                    }
                }
            }
            int guard = 0;
            while (puzzle.connections(cell, rotations) != puzzle.connections(cell, goal) && guard++ < 4) {
                int dir = Math.floorMod(goal[cell] - rotations[cell], 4) == 3 ? -1 : 1;
                rotations = rotations.clone();
                rotations[cell] = Math.floorMod(rotations[cell] + dir, 4);
                turns.add(new Turn(cell, dir, rotations, !puzzle.signal(rotations).alarms().isEmpty()));
            }
        }
        return turns;
    }

    /** De gegevens van een lezer met dit circuit open (zoals InputDeviceBlockEntity ze naar je spel stuurt). */
    private static CompoundTag circuit(int mode, long seed, int[] rotations) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("CircuitMode", mode);
        tag.putLong("CircuitSeed", seed);
        byte[] bytes = new byte[rotations.length];
        for (int i = 0; i < rotations.length; i++) {
            bytes[i] = (byte) rotations[i];
        }
        tag.putByteArray("CircuitRot", bytes);
        return tag;
    }

    /** Een lezer met het deksel dicht: gekraakt (een spleet en een geel draadje) of gewoon. */
    private static CompoundTag closed(boolean tampered) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Tampered", tampered);
        return tag;
    }

    /**
     * Waar dit vakje op de voorkant van een lezer zit die naar het zuiden kijkt (zoals ReaderCircuitRenderer het tekent: het
     * raster rechtop, CARD onderaan, in de 6 bij 8 pixels van de printplaat, op 2 pixels van de muur).
     */
    private static Vec3 cellOnReader(CircuitPuzzle puzzle, BlockPos reader, int cell) {
        float size = Math.min(6.0f / puzzle.rows(), 8.0f / puzzle.columns());
        float left = 8.0f - puzzle.rows() * size / 2.0f;
        float bottom = 8.0f - puzzle.columns() * size / 2.0f;
        int column = cell % puzzle.columns();
        int row = cell / puzzle.columns();
        double x = left + (row + 0.5) * size;
        double y = bottom + (column + 0.5) * size;
        return new Vec3(reader.getX() + x / 16.0, reader.getY() + y / 16.0, reader.getZ() + 2.1 / 16.0);
    }

    /** Het midden van de voorkant van een lezer of paneel dat naar het zuiden kijkt (2 pixels van de muur). */
    private static Vec3 front(BlockPos device) {
        return new Vec3(device.getX() + 0.5, device.getY() + 0.5, device.getZ() + 2.1 / 16.0);
    }

    /**
     * Speelt deze draaien af op de lezer: per draai een klik op dat stukje en het circuit zoals het dan staat. Raakt een
     * draai een ALARM, dan even een rood randje en de uitleg (zolang {@code alarmText} niet leeg is).
     */
    private static void play(HowToSceneBuilder s, CircuitPuzzle puzzle, BlockPos reader, int mode, long seed, List<Turn> turns,
                             ItemStack hand, String alarmText) {
        boolean explained = alarmText.isEmpty();
        for (Turn turn : turns) {
            Vec3 at = cellOnReader(puzzle, reader, turn.cell());
            s.click(6, List.of(at), turn.dir() > 0 ? HowToCue.Button.LEFT : HowToCue.Button.RIGHT, false, false, hand);
            s.idle(3);
            s.blockData(reader, circuit(mode, seed, turn.rotations()));
            s.sound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.2f, 1.8f);
            if (turn.alarm()) {
                s.sound(ModSounds.IMT_ALERT.get(), 0.3f, 1.4f);
                s.outline(12, reader, reader, HowToSceneBuilder.RED);
                if (!explained) {
                    explained = true;
                    s.text(110, at, Side.RIGHT, alarmText, HowToSceneBuilder.number(ImtConfig.Bypass.ALARM_GRACE_TICKS / 20.0));
                    s.idle(12);
                    continue;
                }
            }
            s.idle(5);
        }
    }

    // ================================================================ 1. Een keycardlezer kraken

    /** Openmaken en inzoomen, het circuit, een ALARM, de klok, gelukt en mislukt (hoofdstuk 171). */
    private static HowToScene reader() {
        HowToSceneBuilder s = new HowToSceneBuilder("bypass_reader", "Cracking a keycard reader").plate(7, 5).height(3);
        int z = 1;
        BlockPos reader = new BlockPos(4, 2, z + 1);
        Vec3 you = new Vec3(4.5, 1.0, 3.7);
        ItemStack kit = new ItemStack(ModItems.BYPASS_KIT.get());
        long seed = readerSeed();
        CircuitPuzzle puzzle = CircuitPuzzle.generate(seed, false);
        List<Turn> turns = solve(puzzle, true);
        s.idle(6);
        SecurityItemScenes.doorWall(s, z);
        s.idle(6);
        s.place(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        s.idle(8);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), you);

        s.chapter("No card?");
        s.text(110, SecurityItemScenes.wallCorner(), Side.RIGHT,
                "No card for this door? With a *Bypass Kit* (%s uses) you crack someone else's keycard reader, right there on"
                        + " the wall. The game keeps running meanwhile: turrets still shoot at you.", ImtConfig.Bypass.KIT_USES);
        s.idle(115);

        // --- Openmaken: het deksel open, de camera zoomt in, een kaart kiezen.
        s.chapter("Open it up");
        s.rightClick(HowToSceneBuilder.face(reader, Direction.SOUTH), kit);
        s.idle(12);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.BUSY));
        s.blockData(reader, circuit(1, seed, puzzle.start()));
        s.sound(SoundEvents.IRON_TRAPDOOR_OPEN, 0.4f, 1.4f);
        int zoomed = 110 + 125 + turns.size() * 9 + 140 + 120;
        s.focus(zoomed, front(reader), ZOOM, 0.0f, 0.0f);
        // Opzij stappen: anders staat je eigen poppetje ingezoomd vlak voor het toestel.
        s.player("you", HowToSceneBuilder.UNTIL_END, 6, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), you, you.add(2.0, 0, 0.2));
        s.idle(12);
        s.text(105, front(reader).add(0.25, 0.2, 0), Side.RIGHT,
                "Right-click the reader with the kit: its cover opens and you zoom in. First you pick which card you fake: one"
                        + " of the groups of its network.");
        s.idle(110);

        // --- Het circuit.
        s.chapter("The circuit");
        s.text(120, front(reader).add(0.25, 0.25, 0), Side.RIGHT,
                "Inside: a circuit board with wires in four colours. The card's signal comes in at *CARD* (bottom) and must"
                        + " reach *ACCEPT* (top); where it runs, little lights glow. Left-click turns a piece clockwise,"
                        + " right-click anticlockwise.");
        s.idle(125);
        play(s, puzzle, reader, 1, seed, turns, kit,
                "The signal touched a red *ALARM* point: you have %s second to turn that piece away, or it fails.");
        s.idle(10);

        // --- De klok.
        s.chapter("The clock");
        s.text(135, front(reader).add(0.25, 0.25, 0), Side.RIGHT,
                "All of this against the clock: %s seconds once you picked a card. Work from CARD onward, one piece at a time;"
                        + " each board is different.", HowToSceneBuilder.number(CircuitPuzzle.circuitSeconds()));
        s.idle(140);

        // --- Gelukt.
        s.chapter("Access");
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OK));
        s.sound(ModSounds.IMT_CONFIRM.get(), 0.5f, 1.0f);
        s.text(115, front(reader).add(0.25, 0.25, 0), Side.RIGHT,
                "The signal reaches ACCEPT: the reader reads a valid card of the group you picked, and the owner's diagram"
                        + " decides, as with a real card.");
        s.idle(120);
        s.blockData(reader, closed(true));
        s.idle(12);
        SecurityItemScenes.openDoor(s, z, 3);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        s.idle(12);

        // --- Mislukt.
        s.chapter("Failed");
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.DENIED));
        s.sound(ModSounds.IMT_ALERT.get(), 0.5f, 1.0f);
        s.flash(10, you, 0.9, 2.0, HowToSceneBuilder.RED);
        s.text(125, HowToSceneBuilder.face(reader, Direction.SOUTH), Side.LEFT,
                "Failed (an ALARM point, or out of time): the light turns red, the alarm goes off with your name, the owner is"
                        + " warned, and that reader won't let you try again for %s seconds.",
                HowToSceneBuilder.number(ImtConfig.Bypass.LOCKOUT_SECONDS));
        s.idle(130);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        return s.build();
    }

    // ================================================================ 2. De knop, de Remote en het repareren

    /** De verborgen knop, de Remote met een Receiver, wat de eigenaar ziet, en het repareren (hoofdstuk 171). */
    private static HowToScene trigger() {
        HowToSceneBuilder s = new HowToSceneBuilder("bypass_trigger", "The trigger and the repair").plate(8, 6).height(3);
        int z = 1;
        BlockPos reader = new BlockPos(4, 2, z + 1);
        Vec3 you = new Vec3(4.5, 1.0, 3.6);
        long seed = readerSeed();
        int corner = Bypass.cornerOf(seed);
        s.idle(6);
        SecurityItemScenes.doorWall(s, z);
        s.idle(6);
        s.place(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        s.blockData(reader, closed(true));
        s.idle(8);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(), you);

        // --- De verborgen knop.
        s.chapter("The hidden button");
        Vec3 button = ReaderTamper.cornerHit(SecurityScenes.reader(Direction.SOUTH, InputLight.OFF), reader, corner).getLocation();
        s.focus(40, button, 3.0f, 0.0f, 0.0f);
        s.text(130, button, Side.RIGHT,
                "A cracked reader keeps a *hidden button* in one corner of its front (the kit tells you which: here %s). Its"
                        + " cover sits a little crooked, with a yellow wire sticking out.", ReaderTamper.cornerName(corner));
        s.idle(135);
        s.sneakRightClick(button, ItemStack.EMPTY);
        s.idle(12);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OK));
        s.sound(ModSounds.IMT_CONFIRM.get(), 0.4f, 1.2f);
        s.text(130, HowToSceneBuilder.face(reader, Direction.SOUTH), Side.RIGHT,
                "Sneak + right-click on it: the reader reads a valid card of the group you faked, as often as you like (at most"
                        + " once a second). Anyone who finds it can use it, and the owner's diagram decides each time.");
        SecurityItemScenes.openDoor(s, z, 3);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        s.idle(80);

        // --- De Remote.
        s.chapter("The Remote");
        ItemStack remote = new ItemStack(ModItems.READER_REMOTE.get());
        ItemStack receiver = new ItemStack(ModItems.READER_RECEIVER.get());
        s.item(120, you.add(-0.9, 1.8, 0), receiver, 0.5f);
        s.text(120, you.add(-0.9, 2.2, 0), Side.LEFT,
                "Had a *Reader Receiver* on you while cracking? Then the signal also had to reach *RECEIVER*, and that receiver"
                        + " now sits inside the reader.");
        s.idle(125);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, remote), you);
        s.idle(6);
        s.rightClick(HowToSceneBuilder.face(reader, Direction.SOUTH), remote);
        s.idle(14);
        Vec3 far = new Vec3(7.2, 1.0, 5.4);
        s.player("you", HowToSceneBuilder.UNTIL_END, 34, RobotScenes.yawTo(far, Vec3.atCenterOf(reader)),
                Map.of(EquipmentSlot.MAINHAND, remote), you, far);
        s.idle(36);
        s.rightClick(far.add(-0.3, 1.4, -0.3), remote);
        s.idle(12);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OK));
        s.text(130, HowToSceneBuilder.face(reader, Direction.SOUTH), Side.RIGHT,
                "Click the reader with a *Reader Remote* to link it. From then on the Remote opens it from far away (up to %s"
                        + " blocks), like a Frag Trigger.", HowToSceneBuilder.number(ImtConfig.Weapons.TRIGGER_RANGE));
        SecurityItemScenes.openDoor(s, z, 3);
        s.change(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        s.idle(80);

        // --- Wat de eigenaar ziet.
        s.chapter("The owner notices");
        Vec3 owner = new Vec3(3.4, 1.0, 3.6);
        CompoundTag alex = SecurityItemScenes.who("Alex", false, false);
        ItemStack kit = new ItemStack(ModItems.BYPASS_KIT.get());
        s.person("owner", alex, HowToSceneBuilder.UNTIL_END, 40, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), List.of(),
                new Vec3(0.6, 1.0, 5.2), owner);
        for (int i = 0; i < 4; i++) {
            s.pulse(5, HowToSceneBuilder.face(reader, Direction.SOUTH).add(0.15, -0.1, 0.02), 0.25f, 0xFFD27A);
            s.idle(10);
        }
        s.text(130, HowToSceneBuilder.face(reader, Direction.SOUTH), Side.RIGHT,
                "The owner can notice: a card number in his log that isn't in his Keycards app, *tampered* in Devices, and a"
                        + " crooked cover that sparks.");
        s.idle(95);

        // --- Repareren: het circuit terug, zonder de oranje TRIGGER te raken.
        s.chapter("The repair");
        CircuitPuzzle repair = CircuitPuzzle.repair(seed);
        List<Turn> fix = solve(repair, false);
        s.rightClick(HowToSceneBuilder.face(reader, Direction.SOUTH), kit);
        s.idle(12);
        s.blockData(reader, circuit(3, seed, repair.start()));
        s.focus(fix.size() * 9 + 150, front(reader), ZOOM, 0.0f, 0.0f);
        s.person("owner", alex, HowToSceneBuilder.UNTIL_END, 6, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), List.of(), owner,
                new Vec3(1.2, 1.0, 4.0));
        s.idle(12);
        s.text(140, front(reader).add(0.25, 0.25, 0), Side.RIGHT,
                "With a Bypass Kit he plays the circuit again, without a clock or an alarm: from CARD to ACCEPT, without"
                        + " touching the orange *TRIGGER*.");
        s.idle(30);
        play(s, repair, reader, 3, seed, fix, kit, "");
        s.idle(20);
        s.blockData(reader, closed(false));
        s.sound(ModSounds.IMT_CONFIRM.get(), 0.5f, 1.0f);
        s.text(120, HowToSceneBuilder.face(reader, Direction.SOUTH), Side.RIGHT,
                "Repaired: the hidden button does nothing anymore, the receiver falls out, and the Remote opens nothing.");
        s.idle(125);
        return s.build();
    }

    // ================================================================ 3. Een codepaneel kraken

    /** De gegevens van een paneel met stof op deze toetsen (en de afdrukken van de code op de gestofte cijfers). */
    private static CompoundTag dust(int dustedKeys) {
        int[] percent = new int[CodePanelBlock.KEY_COUNT];
        byte[] prints = new byte[CodePanelBlock.KEY_COUNT];
        int[] counts = PanelOrders.prints(CODE);
        for (int key = 0; key < Math.min(dustedKeys, CodePanelBlock.KEY_COUNT); key++) {
            percent[key] = 100;
            String text = CodePanelBlock.keyText(key);
            if (text.length() == 1 && Character.isDigit(text.charAt(0)) && key != CodePanelBlock.KEY_CLEAR) {
                prints[key] = (byte) counts[text.charAt(0) - '0'];
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Dust", percent);
        tag.putByteArray("Prints", prints);
        tag.putLong("DustLeft", 100_000L);
        return tag;
    }

    /** De klikken van een volgorde op de toetsen, en dan OK. */
    private static void type(HowToSceneBuilder s, BlockPos panel, String order, ItemStack hand) {
        for (char digit : order.toCharArray()) {
            s.click(6, List.of(CodePanelBlock.keyCentre(Direction.SOUTH, panel, CodePanelBlock.keyOf(digit))),
                    HowToCue.Button.LEFT, false, false, hand);
            s.idle(3);
            s.sound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.25f, 1.6f);
            s.idle(4);
        }
        s.click(6, List.of(CodePanelBlock.keyCentre(Direction.SOUTH, panel, CodePanelBlock.KEY_OK)), HowToCue.Button.LEFT, false,
                false, hand);
        s.idle(8);
    }

    /** Stoffen, de volgorde (twee pogingen die niet goed zijn, dan de goede), gekraakt en mislukt (hoofdstuk 170). */
    private static HowToScene panel() {
        HowToSceneBuilder s = new HowToSceneBuilder("bypass_panel", "Cracking a code panel").plate(7, 5).height(3);
        int z = 1;
        BlockPos panel = new BlockPos(4, 2, z + 1);
        Vec3 you = new Vec3(4.5, 1.0, 3.7);
        ItemStack kit = new ItemStack(ModItems.BYPASS_KIT.get());
        int[] prints = PanelOrders.prints(CODE);
        int tries = CODE.length() + Math.round(ImtConfig.Bypass.ORDER_EXTRA_TRIES);
        s.idle(6);
        SecurityItemScenes.doorWall(s, z);
        s.idle(6);
        s.place(panel, SecurityScenes.panel(Direction.SOUTH, InputLight.OFF));
        s.idle(8);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), you);

        // --- Stoffen.
        s.chapter("Dust the keys");
        s.rightClick(HowToSceneBuilder.face(panel, Direction.SOUTH), kit);
        s.idle(12);
        s.change(panel, SecurityScenes.panel(Direction.SOUTH, InputLight.BUSY));
        Vec3 middle = CodePanelBlock.keyCentre(Direction.SOUTH, panel, 4);
        // De pogingen hieronder: de eerste een vaste volgorde die niet goed is, de tweede de eerste die dan nog kan.
        List<PanelOrders.Try> done = new ArrayList<>();
        String first = "1134".equals(CODE) ? "1314" : "1134";
        done.add(new PanelOrders.Try(first, PanelOrders.rightPlaces(first, CODE)));
        long leftAfterFirst = PanelOrders.count(prints, CODE.length(), done);
        String second = PanelOrders.firstPossible(prints, CODE.length(), done);
        if (second == null || second.equals(CODE)) {
            second = first;
        }
        List<PanelOrders.Try> both = new ArrayList<>(done);
        both.add(new PanelOrders.Try(second, PanelOrders.rightPlaces(second, CODE)));
        long leftAfterSecond = PanelOrders.count(prints, CODE.length(), both);
        int focusTicks = 40 + 125 + 3 * 60 + 2 * 125 + 60 + 125;
        s.focus(focusTicks, middle, ZOOM - 1.0f, 0.0f, 0.0f);
        // Opzij stappen: anders staat je eigen poppetje ingezoomd vlak voor het toestel.
        s.player("you", HowToSceneBuilder.UNTIL_END, 6, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), you, you.add(2.0, 0, 0.2));
        s.idle(12);
        List<Vec3> wipe = new ArrayList<>();
        for (int row = 0; row < CodePanelBlock.ROWS; row++) {
            for (int col = 0; col < CodePanelBlock.COLUMNS; col++) {
                int key = row * CodePanelBlock.COLUMNS + (row % 2 == 0 ? col : CodePanelBlock.COLUMNS - 1 - col);
                wipe.add(CodePanelBlock.keyCentre(Direction.SOUTH, panel, key));
            }
        }
        s.click(60, wipe, HowToCue.Button.LEFT, true, false, kit);
        for (int keys = 3; keys <= CodePanelBlock.KEY_COUNT; keys += 3) {
            s.idle(15);
            s.blockData(panel, dust(keys));
            s.sound(SoundEvents.SAND_STEP, 0.25f, 1.4f);
        }
        s.idle(8);
        s.text(125, middle.add(0.2, 0.2, 0), Side.RIGHT,
                "Right-click a *code panel* with the kit and you zoom in on its keys. Hold the mouse button and wipe over them:"
                        + " prints show on the digits of the code, thicker where a digit is in it twice.");
        s.idle(130);

        // --- De volgorde: twee pogingen die niet goed zijn, en dan de goede.
        s.chapter("The order");
        s.text(120, middle.add(0.2, 0.2, 0), Side.RIGHT,
                "Then click an order on the keys, and OK. The kit hears one click per digit in the right place, and you see how"
                        + " many orders are still possible and how many tries are left (the code's length + %s).",
                HowToSceneBuilder.number(ImtConfig.Bypass.ORDER_EXTRA_TRIES));
        s.idle(125);
        type(s, panel, first, kit);
        for (int i = 0; i < done.getFirst().right(); i++) {
            s.sound(SoundEvents.STONE_BUTTON_CLICK_OFF, 0.4f, 2.0f);
            s.idle(4);
        }
        s.text(120, middle.add(0.2, 0.2, 0), Side.RIGHT, "%s: %s in the right place. %s orders still possible, %s tries left.",
                first, done.getFirst().right(), leftAfterFirst, tries - 1);
        s.idle(125);
        type(s, panel, second, kit);
        for (int i = 0; i < both.get(1).right(); i++) {
            s.sound(SoundEvents.STONE_BUTTON_CLICK_OFF, 0.4f, 2.0f);
            s.idle(4);
        }
        s.text(120, middle.add(0.2, 0.2, 0), Side.RIGHT,
                "%s: %s in the right place. Every try crosses out the orders that can't be it: %s left, %s tries left.",
                second, both.get(1).right(), leftAfterSecond, tries - 2);
        s.idle(125);

        // --- Gekraakt.
        s.chapter("Cracked");
        type(s, panel, CODE, kit);
        s.change(panel, SecurityScenes.panel(Direction.SOUTH, InputLight.OK));
        s.sound(ModSounds.IMT_CONFIRM.get(), 0.5f, 1.0f);
        s.text(120, HowToSceneBuilder.face(panel, Direction.SOUTH), Side.RIGHT,
                "All digits in the right place: *CODE CRACKED*. The kit types the code on the keys, the door opens, and you know"
                        + " the code from now on.");
        s.idle(40);
        SecurityItemScenes.openDoor(s, z, 3);
        s.change(panel, SecurityScenes.panel(Direction.SOUTH, InputLight.OFF));
        s.idle(30);

        // --- Mislukt.
        s.chapter("Failed");
        s.change(panel, SecurityScenes.panel(Direction.SOUTH, InputLight.DENIED));
        s.sound(ModSounds.IMT_ALERT.get(), 0.5f, 1.0f);
        s.flash(10, you, 0.9, 2.0, HowToSceneBuilder.RED);
        s.text(120, HowToSceneBuilder.face(panel, Direction.SOUTH), Side.LEFT,
                "Out of tries: the alarm goes off with your name, the owner is warned, and the panel won't let you try again"
                        + " for %s seconds.", HowToSceneBuilder.number(ImtConfig.Bypass.LOCKOUT_SECONDS));
        s.idle(125);
        s.change(panel, SecurityScenes.panel(Direction.SOUTH, InputLight.OFF));
        return s.build();
    }

    // ================================================================ 4. Een laserpoort kraken (het echte scherm)

    /** Een laserpoort: openmaken, het echte scherm dat de goede draad volgt en knipt, Repair wires, en een verkeerde draad. */
    private static HowToScene wires() {
        HowToSceneBuilder s = new HowToSceneBuilder("bypass_wires", "Cutting laser wires").plate(5, 6).height(3);
        BlockPos low = new BlockPos(2, 1, 0);
        BlockPos high = new BlockPos(2, 2, 0);
        BlockPos gen = new BlockPos(1, 1, 0);
        Vec3 you = new Vec3(3.6, 1.0, 1.6);
        ItemStack kit = new ItemStack(ModItems.BYPASS_KIT.get());
        s.idle(6);
        Map<BlockPos, BlockState> gate = new LinkedHashMap<>();
        gate.put(low, SecurityScenes.emitter(true, ShieldColor.BLUE));
        gate.put(high, SecurityScenes.emitter(true, ShieldColor.BLUE));
        gate.put(gen, SecurityScenes.heat(Direction.WEST));
        gate.putAll(HowToSceneBuilder.box(new BlockPos(2, 1, 4), new BlockPos(2, 2, 4), pos -> Blocks.STONE_BRICKS.defaultBlockState()));
        gate.putAll(HowToSceneBuilder.box(new BlockPos(2, 1, 1), new BlockPos(2, 2, 3), pos -> SecurityScenes.wall(ShieldColor.BLUE)));
        s.place(gate, HowToSceneBuilder.DROP);
        s.idle(10);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 90.0f, Map.of(EquipmentSlot.MAINHAND, kit), you);

        s.chapter("Open it up");
        s.rightClick(HowToSceneBuilder.face(high, Direction.EAST), kit);
        s.idle(12);
        s.text(80, HowToSceneBuilder.face(high, Direction.EAST), Side.RIGHT,
                "Right-click someone's *Laser Emitter* with the Bypass Kit (any emitter, also one without a core): you open it"
                        + " up. Inside it's dark.");
        s.idle(85);

        // Het echte scherm speelt zichzelf: de muis volgt de draad van de LENS terug naar zijn stekker en knipt hem.
        s.chapter("Follow the wire");
        s.live(175, "wires", 4211L, 426, 240,
                s.note(0, 0.905f, 0.32f, "Each wire ends somewhere on the right: find the *LENS*"),
                s.note(30, 0.43f, 0.32f, "Only where your mouse is, the wire lights up: follow it back to its plug"),
                s.note(100, 0.06f, 0.47f, "The wires cross: stay on the same one, back to its *plug*"),
                s.note(118, 0.5f, 0.8f, "Pick that plug and *CUT*: only once"));
        s.idle(180);

        s.chapter("The right wire");
        s.sound(ModSounds.RAYSHIELD_OFF.get(), 0.4f, 1.0f);
        for (int zz = 3; zz >= 1; zz--) {
            s.clear(new BlockPos(2, 1, zz), new BlockPos(2, 2, zz));
            s.idle(3);
        }
        s.change(low, SecurityScenes.emitter(false, ShieldColor.BLUE));
        s.change(high, SecurityScenes.emitter(false, ShieldColor.BLUE));
        s.pulse(8, HowToSceneBuilder.center(high), 0.6f, 0xFFD27A);
        s.sound(SoundEvents.FIRE_EXTINGUISH, 0.3f, 1.8f);
        s.text(110, HowToSceneBuilder.face(high, Direction.EAST), Side.RIGHT,
                "The right wire: the whole gate (all emitters against it) goes off and stays off, also with redstone. Quietly,"
                        + " no alarm; the emitter sparks, and Devices says *cut wires*.");
        s.idle(115);

        s.chapter("Repair wires");
        s.text(100, HowToSceneBuilder.face(low, Direction.EAST), Side.RIGHT,
                "Only *Repair wires* in its screen fixes it, by someone who may set it up: %s Computer Chip. Mined, a cut"
                        + " emitter stays cut.", HowToSceneBuilder.number(ImtConfig.Bypass.LASER_REPAIR_CHIPS));
        s.idle(105);

        s.chapter("The wrong wire");
        s.change(low, SecurityScenes.emitter(true, ShieldColor.BLUE));
        s.change(high, SecurityScenes.emitter(true, ShieldColor.BLUE));
        s.sound(ModSounds.RAYSHIELD_ON.get(), 0.4f, 1.0f);
        for (int zz = 1; zz <= 3; zz++) {
            s.change(new BlockPos(2, 1, zz), SecurityScenes.wall(ShieldColor.BLUE));
            s.change(new BlockPos(2, 2, zz), SecurityScenes.wall(ShieldColor.BLUE));
            s.idle(3);
        }
        s.idle(10);
        s.rightClick(HowToSceneBuilder.face(high, Direction.EAST), kit);
        s.idle(14);
        s.live(90, "wires_guess", 4211L, 426, 240,
                s.note(0, -1.0f, 0.0f, "Guessing instead of following..."),
                s.note(40, 0.5f, 0.8f, "The wrong plug"));
        s.idle(92);
        s.flash(10, you, 0.9, 2.0, HowToSceneBuilder.RED);
        s.sound(SoundEvents.PLAYER_HURT_ON_FIRE, 0.5f, 1.0f);
        s.sound(ModSounds.IMT_ALERT.get(), 0.4f, 1.0f);
        int fewest = WireTangle.wiresFor(1);
        int most = WireTangle.wiresFor(64);
        String size = fewest == most ? String.format("Every gate has %d wires.", fewest)
                : String.format("Bigger gates have more wires (%d to %d).", fewest, most);
        s.text(120, HowToSceneBuilder.face(high, Direction.EAST), Side.RIGHT,
                "A wrong wire: a shock (%s hearts), the gate locks for %s minutes for everyone, and if it belongs to a core the"
                        + " alarm goes off. %s",
                HowToSceneBuilder.number(ImtConfig.Bypass.LASER_SHOCK_DAMAGE / 2), HowToSceneBuilder.number(ImtConfig.Bypass.LASER_LOCK_SECONDS / 60),
                size);
        s.idle(125);
        return s.build();
    }
}
