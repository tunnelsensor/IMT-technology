package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.station.ChargerBlockEntity;
import com.senne.imttech.vault.VaultDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de security door (hoofdstuk 167, opnieuw in 179): deurblokken links en rechts van het gat, de panelen, open en
 * dicht op zijn naam, geen stroom = dicht, en niemand dood drukken.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class VaultDoorGameTests {
    private VaultDoorGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /**
     * Een deur van {@code gap} blokken breed en {@code rows} hoog: links een kolom deurblokken (kijkt naar het oosten) bij x = 1,
     * rechts een kolom (kijkt naar het westen) aan de overkant van het gat. Met of zonder een warmtegenerator onder elke kolom.
     */
    private static void door(GameTestHelper helper, int gap, int rows, boolean power) {
        for (int row = 0; row < rows; row++) {
            helper.setBlock(new BlockPos(1, 2 + row, 2), ModBlocks.VAULT_DOOR.get().defaultBlockState()
                    .setValue(VaultDoorBlock.FACING, Direction.EAST));
            helper.setBlock(new BlockPos(2 + gap, 2 + row, 2), ModBlocks.VAULT_DOOR.get().defaultBlockState()
                    .setValue(VaultDoorBlock.FACING, Direction.WEST));
        }
        if (power) {
            for (int x : new int[] {1, 2 + gap}) {
                helper.setBlock(new BlockPos(x, 1, 2), ModBlocks.HEAT_GENERATOR.get());
                ((ChargerBlockEntity) helper.getBlockEntity(new BlockPos(x, 1, 2))).fill(5_000);
            }
        }
        // De deurblokken vullen hun gat zodra ze staan; met setBlock gebeurt dat niet vanzelf, dus laat ze dichtgaan.
        for (int row = 0; row < rows; row++) {
            for (int x : new int[] {1, 2 + gap}) {
                BlockPos at = helper.absolutePos(new BlockPos(x, 2 + row, 2));
                helper.getLevel().scheduleTick(at, ModBlocks.VAULT_DOOR.get(), 1);
            }
        }
    }

    private static boolean panel(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).is(ModBlocks.VAULT_DOOR_PANEL.get());
    }

    private static boolean gapFilled(GameTestHelper helper, int gap, int rows) {
        for (int row = 0; row < rows; row++) {
            for (int x = 2; x < 2 + gap; x++) {
                if (!panel(helper, new BlockPos(x, 2 + row, 2))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void switchDoor(GameTestHelper helper, boolean open) {
        check(ImtRedstone.switchAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 2)), -1,
                open ? ImtRedstone.Op.ON : ImtRedstone.Op.OFF, 0), "Er staat geen deur om te schakelen");
    }

    /** Een deur van 3 breed en 2 hoog: de panelen vullen het hele gat, en niets erbuiten. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "vault_door")
    public static void vault_door_fills_the_gap_between_its_blocks(GameTestHelper helper) {
        door(helper, 3, 2, false);
        helper.startSequence()
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 2), "Er ontbreekt een paneel in het gat"))
                .thenExecute(() -> check(!panel(helper, new BlockPos(2, 4, 2)) && !panel(helper, new BlockPos(1, 2, 2))
                        && !panel(helper, new BlockPos(2, 1, 2)), "Er staat een paneel buiten het gat"))
                .thenSucceed();
    }

    /** Een deurblok zonder overkant heeft geen gat: er komt niets neer. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "vault_door")
    public static void vault_door_without_a_partner_has_no_gap(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 2, 2), ModBlocks.VAULT_DOOR.get().defaultBlockState().setValue(VaultDoorBlock.FACING, Direction.EAST));
        BlockPos abs = helper.absolutePos(new BlockPos(1, 2, 2));
        check(VaultDoorBlock.gap(helper.getLevel(), abs, helper.getLevel().getBlockState(abs)) == 0, "Een deurblok alleen heeft toch een gat");
        helper.succeed();
    }

    /** De breedte van het gat is de afstand tot de overkant min 1, tot 20. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "vault_door")
    public static void vault_door_measures_its_gap(GameTestHelper helper) {
        door(helper, 4, 1, false);
        BlockPos abs = helper.absolutePos(new BlockPos(1, 2, 2));
        check(VaultDoorBlock.gap(helper.getLevel(), abs, helper.getLevel().getBlockState(abs)) == 4, "Het gat is niet 4 breed");
        check(VaultDoorBlock.group(helper.getLevel(), abs).size() == 2, "Het paar is niet één deur");
        helper.succeed();
    }

    /** Open op zijn naam haalt de panelen weg, dicht zet ze terug (na het schuiven); een deur zonder stroom gaat niet open. */
    @GameTest(template = ARENA, timeoutTicks = 160, batch = "vault_door")
    public static void vault_door_opens_and_closes_by_name(GameTestHelper helper) {
        door(helper, 3, 2, true);
        helper.startSequence()
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 2), "De deur staat niet dicht"))
                .thenExecute(() -> {
                    switchDoor(helper, true);
                    check(helper.getBlockState(new BlockPos(1, 2, 2)).getValue(VaultDoorBlock.OPEN)
                            && helper.getBlockState(new BlockPos(5, 3, 2)).getValue(VaultDoorBlock.OPEN), "De hele deur staat niet open");
                    check(!panel(helper, new BlockPos(3, 2, 2)) && !panel(helper, new BlockPos(2, 3, 2)), "Open deur heeft nog panelen");
                    switchDoor(helper, false);
                    // De bladen schuiven eerst (VAULT_DOOR_SLIDE_TICKS), pas dan staan de panelen er.
                    check(!panel(helper, new BlockPos(3, 2, 2)), "De panelen stonden er al voordat de bladen klaar waren");
                })
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 2), "Dichte deur mist panelen"))
                .thenSucceed();
    }

    /** De deur hoort aan het netwerk (net als een laserzender), anders bereiken de diagrammen hem niet. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "vault_door")
    public static void vault_door_is_a_network_device(GameTestHelper helper) {
        check(ModBlocks.VAULT_DOOR.get() instanceof com.senne.imttech.lan.NetworkConnectable, "De deur sluit niet aan op het netwerk");
        helper.succeed();
    }

    /** "on" (niet puls) laat de deur open staan zolang er stroom is, ook na meerdere onderhoudsrondes. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "vault_door")
    public static void vault_door_stays_open_after_on(GameTestHelper helper) {
        door(helper, 3, 2, true);
        helper.startSequence()
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 2), "De deur staat niet dicht"))
                .thenExecute(() -> switchDoor(helper, true))
                .thenIdle(100)
                .thenExecute(() -> check(helper.getBlockState(new BlockPos(1, 2, 2)).getValue(VaultDoorBlock.OPEN)
                        && helper.getBlockState(new BlockPos(5, 3, 2)).getValue(VaultDoorBlock.OPEN)
                        && !panel(helper, new BlockPos(3, 2, 2)), "De deur ging weer dicht na 'on'"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 60, batch = "vault_door")
    public static void vault_door_needs_power_to_open(GameTestHelper helper) {
        door(helper, 2, 1, false);
        ImtRedstone.switchAt(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 2)), -1, ImtRedstone.Op.ON, 0);
        check(!helper.getBlockState(new BlockPos(1, 2, 2)).getValue(VaultDoorBlock.OPEN), "Een deur zonder stroom ging open");
        helper.succeed();
    }

    /** Valt de stroom weg terwijl hij open staat, dan sluit hij zichzelf (jouw wens: een beveiligingsdeur). */
    @GameTest(template = ARENA, timeoutTicks = 160, batch = "vault_door")
    public static void vault_door_closes_without_power(GameTestHelper helper) {
        door(helper, 2, 1, true);
        helper.startSequence()
                .thenWaitUntil(() -> check(gapFilled(helper, 2, 1), "De deur staat niet dicht"))
                .thenExecute(() -> {
                    switchDoor(helper, true);
                    helper.setBlock(new BlockPos(1, 1, 2), Blocks.STONE);
                    helper.setBlock(new BlockPos(4, 1, 2), Blocks.STONE);
                })
                .thenWaitUntil(() -> check(!helper.getBlockState(new BlockPos(1, 2, 2)).getValue(VaultDoorBlock.OPEN)
                        && gapFilled(helper, 2, 1), "De deur bleef open zonder stroom"))
                .thenSucceed();
    }

    /** Staat er iemand in het gat, dan sluit hij niet over diegene heen; is die weg, dan sluit hij alsnog. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "vault_door")
    public static void vault_door_waits_for_whoever_stands_in_it(GameTestHelper helper) {
        door(helper, 3, 1, true);
        helper.startSequence()
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 1), "De deur staat niet dicht"))
                .thenExecute(() -> switchDoor(helper, true))
                .thenExecute(() -> {
                    var stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 2, 2));
                    switchDoor(helper, false);
                    helper.runAfterDelay(60, () -> stand.discard());
                })
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 1), "De deur sloot niet toen de weg vrij was"))
                .thenSucceed();
    }

    /** Wordt een deurblok weggehaald, dan gaan de panelen van het gat mee. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "vault_door")
    public static void vault_door_takes_its_panels_with_it(GameTestHelper helper) {
        door(helper, 3, 1, false);
        helper.startSequence()
                .thenWaitUntil(() -> check(gapFilled(helper, 3, 1), "De deur staat niet dicht"))
                .thenExecute(() -> helper.setBlock(new BlockPos(1, 2, 2), Blocks.AIR))
                .thenExecute(() -> check(!panel(helper, new BlockPos(2, 2, 2)) && !panel(helper, new BlockPos(3, 2, 2))
                        && !panel(helper, new BlockPos(4, 2, 2)), "Panelen bleven staan zonder deurblok"))
                .thenSucceed();
    }

    /**
     * Hoofdstuk 182: de deur heeft een eigen sleepgeluid (open en dicht), geregistreerd, met een bestand en een ondertitel,
     * en het is zo lang als de schuifbeweging (VAULT_DOOR_SLIDE_TICKS = 30 ticks = 1,5 s).
     */
    @GameTest(template = ARENA)
    public static void vault_door_has_own_slide_sound(GameTestHelper helper) {
        for (String name : new String[] {"door_open", "door_close"}) {
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "vault." + name);
            check(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(id), "Geluid niet geregistreerd: " + id);
            net.minecraft.resources.ResourceLocation file = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID,
                    "sounds/vault_" + name + ".ogg");
            check(helper.getLevel().getServer().getResourceManager().getResource(file).isPresent(), "Geen geluidsbestand: " + file);
        }
        check(com.senne.imttech.registry.ModSounds.VAULT_DOOR_OPEN.get() != com.senne.imttech.registry.ModSounds.VAULT_DOOR_CLOSE.get(),
                "Open en dicht klinken hetzelfde");
        helper.succeed();
    }
}
