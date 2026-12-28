package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.station.ChargingStationBlockEntity;
import com.senne.imttech.weapons.PowerBankItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests voor de powerbank (hoofdstuk 150): drie maten, bril bijvullen vanuit je inventaris, opladen in het station. */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class PowerBankGameTests {
    private PowerBankGameTests() {}

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "powerbank")
    public static void power_bank_sizes(GameTestHelper helper) {
        check(ModItems.POWER_BANK_SMALL.get().capacity() == 100_000, "Klein moet 100k zijn");
        check(ModItems.POWER_BANK_MEDIUM.get().capacity() == 250_000, "Middel moet 250k zijn");
        check(ModItems.POWER_BANK_LARGE.get().capacity() == 400_000, "Groot moet 400k zijn");
        ItemStack full = ModItems.POWER_BANK_LARGE.get().full();
        check(PowerBankItem.energy(full) == 400_000 && PowerBankItem.missing(full) == 0, "Een volle powerbank is vol");
        helper.succeed();
    }

    /** Een ingestoken powerbank vult de gedragen bril bij, en loopt daarbij leeg; zonder draad doet hij niets. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "powerbank")
    public static void power_bank_tops_up_glasses(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack glasses = new ItemStack(ModItems.IMT_GLASSES.get());
        ImtData.setEnergy(glasses, 1000);
        player.getInventory().add(ModItems.POWER_BANK_SMALL.get().full());
        ItemStack bank = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).getItem() instanceof PowerBankItem) {
                bank = player.getInventory().getItem(slot);
            }
        }
        check(!bank.isEmpty(), "De powerbank zit niet in de inventaris");
        // Hoofdstuk 177: zolang de draad er niet in zit, laadt hij niets.
        check(PowerBankItem.topUp(player, glasses) == 0, "Een powerbank zonder draad in de bril gaf toch stroom");
        PowerBankItem.setPlugged(bank, true);
        int moved = PowerBankItem.topUp(player, glasses);
        check(moved > 0, "De powerbank gaf niets");
        check(ImtData.getEnergy(glasses) == 1000 + moved, "De bril kreeg " + moved + " maar staat op " + ImtData.getEnergy(glasses));
        check(PowerBankItem.energy(bank) == 100_000 - moved, "De powerbank is niet leger geworden");
        // Een lege powerbank geeft niets.
        PowerBankItem.setEnergy(bank, 0);
        check(PowerBankItem.topUp(player, glasses) == 0, "Een lege powerbank gaf toch stroom");
        check(!PowerBankItem.plugged(bank), "Een lege powerbank trok zijn draad er niet uit");
        helper.succeed();
    }

    /** Een powerbank vult 10k in ongeveer 3 minuten (dus een bril van 100k in een half uur) (topUp loopt één keer per seconde). */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "powerbank")
    public static void power_bank_takes_three_minutes(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack glasses = new ItemStack(ModItems.IMT_GLASSES.get());
        ImtData.setEnergy(glasses, 0);
        ItemStack bank = ModItems.POWER_BANK_LARGE.get().full();
        PowerBankItem.setPlugged(bank, true);
        player.getInventory().add(bank);
        int seconds = 0;
        while (seconds < 5000 && PowerBankItem.topUp(player, glasses) > 0) {
            seconds++;
        }
        int full = ImtData.getMaxEnergy(glasses);
        check(ImtData.getEnergy(glasses) == full, "De bril werd niet vol: " + ImtData.getEnergy(glasses));
        check(seconds >= full / 60 && seconds <= full / 52, "Vol in " + seconds + " seconden voor " + full);
        helper.succeed();
    }

    /** Een powerbank in het vak van het Charging Station wordt opgeladen met de stroom van het station. */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "powerbank")
    public static void power_bank_charges_in_station(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.CHARGING_STATION.get());
        ChargingStationBlockEntity station = (ChargingStationBlockEntity) helper.getBlockEntity(pos);
        ItemStack bank = new ItemStack(ModItems.POWER_BANK_SMALL.get());
        check(station.canPlaceItem(ChargingStationBlockEntity.SLOT_GLASSES, bank), "Een powerbank hoort in het station te passen");
        station.setItem(ChargingStationBlockEntity.SLOT_GLASSES, bank);
        station.fill(5_000);
        helper.runAfterDelay(5, () -> {
            check(PowerBankItem.energy(bank) > 0, "De powerbank is niet opgeladen");
            helper.succeed();
        });
    }
}
