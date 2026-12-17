package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.scanner.ScanCopyItem;
import com.senne.imttech.scanner.ScannerBlock;
import com.senne.imttech.scanner.ScannerRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests voor de vinger- en oogscanner (hoofdstuk 144). */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class ScannerGameTests {
    private ScannerGameTests() {}

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** De eerste scan van wie hem mag instellen schrijft hem in; een tweede persoon wordt niet vanzelf ingeschreven. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "scanner")
    public static void first_scan_enrols_only_the_first_player(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        BlockPos at = new BlockPos(4, 2, 4);
        helper.setBlock(at, ScannerRegistry.FINGERPRINT_SCANNER.get());
        var device = (InputDeviceBlockEntity) helper.getBlockEntity(at);
        device.setOwner(owner);
        ScannerBlock block = ScannerRegistry.FINGERPRINT_SCANNER.get();
        BlockPos abs = helper.absolutePos(at);
        block.scanAs(helper.getLevel(), abs, owner, owner.getGameProfile().getName());
        check(device.scanNames().contains(owner.getGameProfile().getName().toLowerCase()), "de eigenaar moet ingeschreven zijn");
        block.scanAs(helper.getLevel(), abs, stranger, stranger.getGameProfile().getName());
        check(device.scanNames().size() == 1, "de vreemde mag zichzelf niet inschrijven");
        helper.succeed();
    }

    /** Een kopie onthoudt wie erop staat en is drie keer te gebruiken. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "scanner")
    public static void copy_remembers_a_name(GameTestHelper helper) {
        ItemStack copy = new ItemStack(ScannerRegistry.EYE_COPY.get());
        check(((ScanCopyItem) copy.getItem()).copiedName(copy).isEmpty(), "een nieuwe kopie is leeg");
        CompoundTag tag = new CompoundTag();
        tag.putString("CopyOf", "Alex");
        copy.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        check(((ScanCopyItem) copy.getItem()).copiedName(copy).equals("Alex"), "de naam moet bewaard zijn");
        check(copy.getMaxDamage() == ScanCopyItem.USES, "drie keer te gebruiken");
        helper.succeed();
    }
}
