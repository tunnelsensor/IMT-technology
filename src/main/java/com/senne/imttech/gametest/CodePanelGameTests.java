package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.CodePanelBlock;
import com.senne.imttech.logic.InputDeviceBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor hoofdstuk 163: de code op een codepaneel tik je op de toetsen van het blok zelf (jouw wens van 27 november: "je
 * moet ipv een code GUI openen de code ingeven door visueel er op de klikken"; jouw antwoord: alleen klikken).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class CodePanelGameTests {
    private CodePanelGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een echte rechtsklik (met een lege hand) op deze toets van het paneel, zoals het spel van de speler hem stuurt. */
    private static void click(ServerPlayer player, BlockPos panel, int key) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(panel);
        state.useWithoutItem(level, player, CodePanelBlock.keyHit(state, panel, key));
    }

    private static void type(ServerPlayer player, BlockPos panel, String digits) {
        for (char digit : digits.toCharArray()) {
            click(player, panel, CodePanelBlock.keyOf(digit));
        }
    }

    /**
     * Klikken op de toetsen in de wereld:
     * <ul>
     *   <li>elke toets ligt waar het plaatje hem toont: het midden van een toets geeft die toets terug, voor alle twaalf en
     *       voor een paneel in elke richting; op het schermpje of op een zijkant van het kastje ligt geen toets;</li>
     *   <li>een klik op een cijfer zet het erbij (hooguit acht), C wist alles, een klik naast de toetsen doet niets;</li>
     *   <li>OK zonder cijfers stuurt niets; 4321 en OK stuurt de code naar de kern (het lampje wordt oranje, het logboek zegt
     *       dat er een code ingetikt is, niet welke en niet door wie), en het paneel is weer leeg;</li>
     *   <li>een half ingetikte code is na [security] codePanelTimeout vergeten;</li>
     *   <li>de server stuurt elke toets door naar wie in de buurt is (het blokbericht komt aan), zodat hij daar oplicht.</li>
     * </ul>
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "code_panel")
    public static void code_panel_keys_are_clicked_in_the_world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer typist = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 6), "panel-typist");
        var core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), typist);
        BlockPos panel = new BlockPos(8, 3, 8);
        helper.setBlock(panel, ModBlocks.CODE_PANEL.get());
        InputDeviceBlockEntity device = (InputDeviceBlockEntity) helper.getBlockEntity(panel);
        device.setName("Front door");
        BlockPos abs = helper.absolutePos(panel);
        BlockState state = level.getBlockState(abs);
        BlockPos rack = new BlockPos(12, 3, 12);
        ImtTechGameTests.placeServer(helper, rack, core);

        // Waar de toetsen liggen, voor een paneel in elke richting.
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState turned = state.setValue(InputDeviceBlock.FACING, facing);
            for (int key = 0; key < CodePanelBlock.KEY_COUNT; key++) {
                int found = CodePanelBlock.keyAt(turned, abs, CodePanelBlock.keyHit(turned, abs, key));
                check(found == key, "Een paneel dat naar " + facing + " kijkt: het midden van toets " + CodePanelBlock.keyText(key)
                        + " geeft toets " + found);
            }
            // Het schermpje (2,5 pixels boven de toets 2) en een zijkant van het kastje: geen toets.
            var two = CodePanelBlock.keyCentre(turned, abs, 1);
            check(CodePanelBlock.keyAt(turned, abs, new BlockHitResult(two.add(0, 2.5 / 16, 0), facing, abs, false)) < 0,
                    "Op het schermpje van het paneel ligt een toets");
            check(CodePanelBlock.keyAt(turned, abs, new BlockHitResult(two, facing.getClockWise(), abs, false)) < 0,
                    "Op de zijkant van het kastje ligt een toets");
        }
        check(CodePanelBlock.keyText(0).equals("1") && CodePanelBlock.keyText(CodePanelBlock.KEY_CLEAR).equals("C")
                        && CodePanelBlock.keyText(10).equals("0") && CodePanelBlock.keyText(CodePanelBlock.KEY_OK).equals("OK")
                        && CodePanelBlock.keyOf('0') == 10 && CodePanelBlock.keyOf('7') == 6 && CodePanelBlock.keyOf('C') < 0,
                "De toetsen staan niet op hun plek (1 linksboven, C, 0 en OK onderaan)");

        helper.runAfterDelay(2, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            long now = level.getGameTime();
            // Cijfers erbij, en C wist ze.
            type(typist, abs, "43");
            check(device.typedCode(now).equals("43") && device.shownDigits(now) == 2, "Na 4 en 3 staat er '" + device.typedCode(now) + "'");
            click(typist, abs, CodePanelBlock.KEY_CLEAR);
            check(device.typedCode(now).isEmpty() && device.shownDigits(now) == 0, "C wiste de cijfers niet");
            // Hooguit acht cijfers.
            type(typist, abs, "123456789");
            check(device.typedCode(now).equals("12345678"), "Het negende cijfer telde mee: '" + device.typedCode(now) + "'");
            click(typist, abs, CodePanelBlock.KEY_CLEAR);
            // Naast de toetsen (op het schermpje) klikken doet niets.
            var two = CodePanelBlock.keyCentre(state, abs, 1);
            state.useWithoutItem(level, typist, new BlockHitResult(two.add(0, 2.5 / 16, 0), state.getValue(InputDeviceBlock.FACING), abs, false));
            check(device.typedCode(now).isEmpty(), "Een klik op het schermpje tikte een cijfer");
            // OK zonder cijfers: er gaat niets naar de kern.
            int before = core.log().entries().size();
            LogicEvents.clear();
            click(typist, abs, CodePanelBlock.KEY_OK);
            check(core.log().entries().size() == before, "OK zonder cijfers stuurde iets naar de kern");
            helper.assertBlockProperty(panel, InputDeviceBlock.LIGHT, InputLight.OFF);
            // 4321 en OK: de code gaat naar de kern, en het paneel is weer leeg.
            LogicEvents.clear();
            type(typist, abs, "4321");
            check(device.shownDigits(now) == 4, "Het schermpje toont geen vier cijfers maar " + device.shownDigits(now));
            click(typist, abs, CodePanelBlock.KEY_OK);
            helper.assertBlockProperty(panel, InputDeviceBlock.LIGHT, InputLight.BUSY);
            String last = core.log().entries().getLast().text();
            check(last.equals("Someone entered a code at Front door"),
                    "Het logboek klopt niet (of verraadt de code of wie hem intikte): " + last);
            check(device.typedCode(now).isEmpty() && device.shownDigits(now) == 0, "Na OK staan de cijfers er nog");
            // Een half ingetikte code is na een tijdje vergeten.
            type(typist, abs, "12");
            long later = now + CodePanelBlock.timeoutTicks() + 1;
            check(device.shownDigits(later) == 0 && device.typedCode(later).isEmpty(), "Een half ingetikte code bleef staan na de wachttijd");
            // De server stuurt de toets door (het blok geeft het bericht aan zijn binnenkant, en zegt "doorsturen").
            check(state.triggerEvent(level, abs, CodePanelBlock.EVENT_KEY, 4 | 1 << 4), "Het blokbericht van een toets wordt niet doorgestuurd");
            helper.succeed();
        });
    }
}
