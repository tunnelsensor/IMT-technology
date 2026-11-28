package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.TowerHack;
import com.senne.imttech.security.os.SecurityOs;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de bugs van hoofdstuk 162 (jouw lijst van 27 november) die geen eigen plek hebben. De unload staat bij de
 * pouch (GearGameTests.unload_goes_to_the_inventory_not_the_pouch), de klap tijdens het vliegen bij het harnas
 * (ImtTechGameTests.suit_flight_survives_a_hit).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class Bugs162GameTests {
    private Bugs162GameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /**
     * Jouw melding: "zonder stroom mag de seccore niet opengaan of iets kunnen doen".
     *
     * Een kern zonder stroom gaat niet open, ook niet voor zijn eigenaar, en je kunt hem niet hacken (de laptop gaat er
     * niet eens op). Hij onthoudt dat hij uit staat als de wereld opnieuw geladen wordt. Met stroom gaat hij open; valt de
     * stroom weg terwijl het scherm openstaat, dan doet een actie niets meer en gaat het scherm dicht.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void security_core_without_power_stays_shut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 3), "nopower-owner");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 4), "nopower-hacker");
        BlockPos pos = new BlockPos(2, 3, 2);
        BlockPos abs = helper.absolutePos(pos);
        // Een kern zonder generator: na zijn stroomronde weet hij dat hij uit staat.
        helper.setBlock(pos, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(pos);
        core.setOwner(owner);
        core.ensureSystem(level);
        core.powerTick(level);
        check(!core.isOnline(), "Een kern zonder generator denkt dat hij stroom heeft");
        SecurityOs.open(owner, abs);
        check(!SecurityOs.hasDesktop(owner), "Een kern zonder stroom ging open voor zijn eigenaar");
        ItemStack laptop = new ItemStack(ModItems.HACKING_LAPTOP.get());
        check(!TowerHack.placeLaptop(hacker, abs, laptop), "Een kern zonder stroom liet een hack beginnen");
        check(!level.getBlockState(abs.above()).is(ModBlocks.HACKING_LAPTOP.get()) && laptop.getCount() == 1,
                "De laptop ging op een kern zonder stroom staan");
        // Opnieuw geladen: hij staat nog uit (zonder dit ging hij tot zijn eerste stroomronde toch open).
        CompoundTag saved = core.saveWithFullMetadata(level.registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(loaded instanceof SecurityCoreBlockEntity again && !again.isOnline(), "Na het laden denkt een kern zonder stroom dat hij aan staat");
        // Een nieuwe kern kijkt meteen of hij stroom heeft (ook zonder stroomronde).
        BlockPos fresh = new BlockPos(5, 3, 5);
        helper.setBlock(fresh, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity placed = (SecurityCoreBlockEntity) helper.getBlockEntity(fresh);
        check(placed.isOnline(), "Een kern begint niet meer als 'aan' (dan flikkert alles bij het laden)");
        placed.refreshOnline(level);
        check(!placed.isOnline(), "Een net neergezette kern zonder stroom merkt dat niet meteen");

        // Met stroom (een volle generator eronder) gaat hij open.
        ImtTechGameTests.powerTurret(helper, pos.below());
        core.powerTick(level);
        check(core.isOnline(), "Met een generator eronder heeft de kern geen stroom");
        SecurityOs.open(owner, abs);
        check(SecurityOs.hasDesktop(owner), "Met stroom ging de kern niet open");
        ImtTechGameTests.osAction(owner, abs, "fs_mkdir", "path", "/home/withpower");
        check(core.fs().get("/home/withpower") != null, "Met stroom maakte het scherm geen map aan (de test klopt niet meer)");
        check(SecurityCoreBlockEntity.class.cast(BlockEntity.loadStatic(abs, level.getBlockState(abs),
                core.saveWithFullMetadata(level.registryAccess()), level.registryAccess())).isOnline(), "Na het laden staat een kern met stroom uit");
        // De stroom valt weg terwijl het scherm openstaat.
        helper.setBlock(pos.below(), Blocks.STONE);
        core.powerTick(level);
        check(!core.isOnline(), "Zonder generator heeft de kern nog stroom");
        ImtTechGameTests.osAction(owner, abs, "fs_mkdir", "path", "/home/nopower");
        check(core.fs().get("/home/nopower") == null, "Een kern zonder stroom voerde nog een actie van het scherm uit");
        SecurityOs.onPlayerTick(new PlayerTickEvent.Post(owner));
        check(!SecurityOs.hasDesktop(owner), "De desktop bleef open toen de stroom wegviel");
        helper.succeed();
    }
}
