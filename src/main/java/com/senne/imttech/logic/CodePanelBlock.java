package com.senne.imttech.logic;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Het codepaneel (jouw wens, 7 oktober): een toetsenbordje aan de muur met twaalf toetsen (1 tot 9, C, 0 en OK) en een
 * schermpje. De code die je intikt gaat naar de server van je beveiligingskern.
 *
 * <h2>Intikken op het paneel zelf (hoofdstuk 163)</h2>
 * Tot hoofdstuk 163 opende een rechtsklik een scherm met de toetsen. Jouw wens van 27 november: "je moet ipv een code GUI
 * openen de code ingeven door visueel er op de klikken", en jouw antwoord: alleen klikken, geen scherm meer. Nu klik je met
 * rechts op de toetsen van het blok in de wereld:
 * <ul>
 *   <li>een cijfer komt erbij (hooguit {@link #MAX_CODE}); op het schermpje van het paneel staat voor elk cijfer een sterretje;</li>
 *   <li><b>C</b> wist alles, <b>OK</b> stuurt de code naar de kern (en het paneel is weer leeg);</li>
 *   <li>tik je een tijdje niets ([security] codePanelTimeout, 10 seconden), dan vergeet het paneel wat er stond.</li>
 * </ul>
 * Welke toets het is, rekent de server uit de plek op het blok waar je klikte ({@link #keyAt}); je eigen spel rekent
 * hetzelfde uit om de toets waar je naar kijkt te laten oplichten (zie client/CodePanelRenderer). De cijfers zelf blijven
 * op de server: naar de spelers in de buurt gaat alleen welke toets er net ingedrukt werd (die licht even op) en hoeveel
 * cijfers er staan. Wie naast je staat, kan dus meekijken welke toetsen je indrukt, zoals bij een echt paneel.
 *
 * Het paneel heeft één rij cijfers, van wie er ook op drukt (zoals een echt paneel); wie op OK drukt, gaf de code in.
 *
 * <h2>De code zelf</h2>
 * Welke code goed is, staat NIET in het paneel maar in je diagram:
 * <pre>
 * when codepanel("Front door"):
 *     if code == "4321":
 *         accept()
 *         pulse("Front door lock", 3)
 *     else:
 *         deny()
 * </pre>
 * Zo kan een hacker die het paneel openbreekt de code er niet uit halen.
 *
 * Wie de code intikt, weet het paneel niet (hoofdstuk 139, jouw wens: "als je een code ingeeft mag je niet kunnen cheken wie die ingeeft
 * want dit haald het hele nut van een code weg als je gewoon weet wie het deed"): in het logboek staat "Someone entered a code at
 * Front door", en {@code player.name} bestaat na {@code when codepanel} niet (net als na een keycard, hoofdstuk 115). Zo
 * heeft het zin om een code af te kijken of te kraken. Zie LogicEvents.enter.
 *
 * Een andere naam geven: sneak + rechtsklik met een lege hand (13 oktober), voor wie het neerzette of wie
 * vertrouwd is in de basis (zie InputDevices). Of op de desktop, in de app Devices of Logic.
 */
public class CodePanelBlock extends InputDeviceBlock {
    public static final MapCodec<CodePanelBlock> CODEC = simpleCodec(CodePanelBlock::new);
    /** Zo lang mag een code hooguit zijn (cijfers). */
    public static final int MAX_CODE = 8;
    /** Zo dicht moet je erbij staan om een code in te typen. */
    public static final double REACH = 6.0;

    /** De toetsen, van linksboven naar rechtsonder (drie naast elkaar, vier rijen). */
    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK"};
    public static final int KEY_COUNT = 12;
    public static final int KEY_CLEAR = 9;
    public static final int KEY_OK = 11;
    public static final int COLUMNS = 3;
    public static final int ROWS = 4;
    /**
     * Waar de toetsen op de voorkant zitten, in pixels van het blok (16 per blok) en gezien door wie ervoor staat: de linkerrand
     * van de eerste kolom, de bovenrand van de eerste rij (van de bovenkant van het blok af geteld), en hoe groot één toets
     * is. Het kastje is sinds 3 december even groot als een keycardlezer (jouw wens: "zorg dat de codepanel en keycard reader
     * even groot zijn"): 6 breed (5 tot 11) en 10 hoog (3 tot 13); bovenin zit het schermpje.
     */
    public static final float KEYS_LEFT = 5.75f;
    public static final float KEYS_TOP = 6.0f;
    public static final float KEY_SIZE = 1.5f;

    /** Het nummer van het "blokbericht" waarmee de server zegt welke toets er ingedrukt werd (zie {@link #press}). */
    public static final int EVENT_KEY = 1;

    public CodePanelBlock(Properties properties) {
        // 8 breed, 12 hoog, 2 diep, tegen de muur.
        super(properties, 5, 3, 14, 11, 13, 16); // even groot als een keycardlezer
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected String defaultNamePrefix() {
        return "Panel";
    }

    @Override
    public com.senne.imttech.logic.program.Op trigger() {
        return com.senne.imttech.logic.program.Op.CODEPANEL;
    }

    /** Hoofdstuk 38: stroom die het paneel elke twee seconden gebruikt (zonder stroom doen de toetsen niets). */
    @Override
    public float upkeep() {
        return ImtConfig.Power.CODE_PANEL_UPKEEP;
    }

    /** Wat er op deze toets staat ("1" ... "9", "C", "0", "OK"). */
    public static String keyText(int key) {
        return KEYS[key];
    }

    /** Het nummer van de toets met dit cijfer ('0' tot '9'), of -1. */
    public static int keyOf(char digit) {
        for (int key = 0; key < KEY_COUNT; key++) {
            if (KEYS[key].length() == 1 && KEYS[key].charAt(0) == digit && key != KEY_CLEAR) {
                return key;
            }
        }
        return -1;
    }

    // ================================================================ Welke toets

    /**
     * Welke toets ligt er op de plek waar je het blok raakte? Het nummer (0 = linksboven de "1", {@link #KEY_OK} =
     * rechtsonder), of -1 als je naast de toetsen klikte (op het schermpje, de rand, of een zijkant van het kastje).
     *
     * We rekenen de plek om naar de voorkant van het kastje zoals je die van voren ziet: {@code u} loopt van links naar
     * rechts, {@code v} van boven naar beneden, allebei in pixels van het blok. "Rechts" is voor wie ervoor staat de kant
     * tegen de klok in van de kijkrichting van het paneel (een paneel dat naar het noorden kijkt: jij kijkt naar het zuiden,
     * en rechts van je is het westen).
     */
    public static int keyAt(BlockState state, BlockPos pos, BlockHitResult hit) {
        Direction facing = state.getValue(FACING);
        if (hit.getDirection() != facing) {
            return -1;
        }
        Vec3 at = hit.getLocation();
        Direction right = facing.getCounterClockWise();
        double across = (at.x - (pos.getX() + 0.5)) * right.getStepX() + (at.z - (pos.getZ() + 0.5)) * right.getStepZ();
        double u = 8.0 + across * 16.0;
        double v = 16.0 - (at.y - pos.getY()) * 16.0;
        return keyAtPixels(u, v);
    }

    /**
     * Welke toets ligt er op deze plek van de voorkant ({@code u} van links naar rechts, {@code v} van boven naar beneden, in
     * pixels van het blok, zoals je hem van voren ziet)? -1 = naast de toetsen. Ook voor het ingezoomde paneel van de Bypass
     * Kit (hoofdstuk 170).
     */
    public static int keyAtPixels(double u, double v) {
        if (u < KEYS_LEFT || v < KEYS_TOP) {
            return -1;
        }
        int column = (int) ((u - KEYS_LEFT) / KEY_SIZE);
        int row = (int) ((v - KEYS_TOP) / KEY_SIZE);
        return column < COLUMNS && row < ROWS ? row * COLUMNS + column : -1;
    }

    /** Het midden van deze toets in de wereld, op de voorkant van het kastje (voor de tests en de rondleidingen). */
    public static Vec3 keyCentre(BlockState state, BlockPos pos, int key) {
        return keyCentre(state.getValue(FACING), pos, key);
    }

    /**
     * Hetzelfde voor een paneel dat naar {@code facing} kijkt. (Een rondleiding wordt gebouwd terwijl de mod nog laadt; dan
     * bestaat het blok nog niet, de richting wel.)
     */
    public static Vec3 keyCentre(Direction facing, BlockPos pos, int key) {
        Direction right = facing.getCounterClockWise();
        double u = KEYS_LEFT + (key % COLUMNS + 0.5) * KEY_SIZE;
        double v = KEYS_TOP + (key / COLUMNS + 0.5) * KEY_SIZE;
        double across = (u - 8.0) / 16.0;
        // Het kastje hangt tegen de muur achter zich en is 2 pixels dik: zijn voorkant ligt 6 pixels uit het midden van het
        // blok, aan de kant van die muur (dus tegen de kijkrichting van het paneel in).
        double depth = -6.0 / 16.0;
        return new Vec3(pos.getX() + 0.5 + right.getStepX() * across + facing.getStepX() * depth,
                pos.getY() + (16.0 - v) / 16.0,
                pos.getZ() + 0.5 + right.getStepZ() * across + facing.getStepZ() * depth);
    }

    /** Een klik op deze toets, zoals je spel hem stuurt (voor de tests en de rondleidingen). */
    public static BlockHitResult keyHit(BlockState state, BlockPos pos, int key) {
        return new BlockHitResult(keyCentre(state, pos, key), state.getValue(FACING), pos, false);
    }

    // ================================================================ Klikken

    /**
     * Rechtsklik: de toets waar je op klikte. Sneak + rechtsklik met een lege hand (13 oktober): het naamscherm, als jij het
     * paneel neerzette of vertrouwd bent in de basis (zie InputDevices). Mag je dat niet, dan telt je klik gewoon als toets:
     * iedereen moet een code kunnen intikken, ook als hij sluipt.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device) {
            // Hernoemen kan altijd (ook zonder stroom).
            if (player.isSecondaryUseActive() && InputDevices.tryOpen(serverPlayer, pos)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // Uitgeschakeld door een EMP-granaat (hoofdstuk 35), of zonder stroom (hoofdstuk 38): de toetsen doen niets.
            if (com.senne.imttech.weapons.Emp.deadDevice(serverPlayer.serverLevel(), pos, player)
                    || com.senne.imttech.lan.DevicePower.dead(serverPlayer.serverLevel(), pos, player)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            int key = keyAt(state, pos, hit);
            if (key < 0) {
                player.displayClientMessage(Component.translatable("block.imttech.code_panel.aim").withStyle(ChatFormatting.GRAY), true);
            } else {
                press(serverPlayer.serverLevel(), pos, device, serverPlayer, key);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Deze speler drukt op deze toets (alleen op de server). Een cijfer komt bij wat er al staat, C wist het, OK stuurt het
     * naar de kern (LogicEvents.codePanel, die alles nog eens nakijkt: de afstand, de stroom, en niet te snel na elkaar).
     * Stond er te lang niets bij, dan begint het paneel opnieuw. Iedereen in de buurt hoort de piep en krijgt te horen
     * welke toets het was en hoeveel cijfers er nu staan (een blokbericht, zie {@link #triggerEvent}); de cijfers zelf niet.
     */
    public static void press(ServerLevel level, BlockPos pos, InputDeviceBlockEntity device, ServerPlayer player, int key) {
        if (key < 0 || key >= KEY_COUNT || !(level.getBlockState(pos).getBlock() instanceof CodePanelBlock block)) {
            return;
        }
        long now = level.getGameTime();
        String typed = device.typedCode(now);
        float pitch;
        if (key == KEY_CLEAR) {
            typed = "";
            pitch = 0.9f;
        } else if (key == KEY_OK) {
            if (!typed.isEmpty()) {
                LogicEvents.codePanel(level, pos, player, typed);
            }
            typed = "";
            pitch = 1.9f;
        } else if (typed.length() < MAX_CODE) {
            typed += KEYS[key];
            pitch = 1.5f;
        } else {
            pitch = 0.7f; // vol: dit cijfer telt niet
        }
        device.setTypedCode(typed, now);
        // Voor elk cijfer dezelfde toon: aan het geluid hoor je niet welke toets het was.
        level.playSound(null, pos, ModSounds.IMT_SELECT.get(), SoundSource.BLOCKS, 0.35f, pitch);
        level.blockEvent(pos, block, EVENT_KEY, key | typed.length() << 4);
    }

    /** Voor de tests en de rondleidingen: deze speler drukt deze toets in op het paneel op deze plek. */
    public static void press(ServerLevel level, BlockPos pos, ServerPlayer player, int key) {
        if (level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device) {
            press(level, pos, device, player, key);
        }
    }

    /**
     * Een blokbericht (zie {@link #press}) doorgeven aan de binnenkant van het paneel, op de server en in het spel van wie in
     * de buurt is. (Een kist doet dit zo voor zijn deksel; een gewoon blok geeft zulke berichten niet door.)
     */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        super.triggerEvent(state, level, pos, id, param);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity != null && blockEntity.triggerEvent(id, param);
    }

    /** Zo lang (ticks) onthoudt een paneel een half ingetikte code ([security] codePanelTimeout, in seconden). */
    public static long timeoutTicks() {
        return Math.max(20L, Math.round(ImtConfig.Security.CODE_PANEL_TIMEOUT * 20.0));
    }

    /** Is dit een code die je kunt intypen (alleen cijfers, 1 tot MAX_CODE lang)? */
    public static boolean isValidCode(String code) {
        return !code.isEmpty() && code.length() <= MAX_CODE && code.chars().allMatch(c -> c >= '0' && c <= '9');
    }
}
