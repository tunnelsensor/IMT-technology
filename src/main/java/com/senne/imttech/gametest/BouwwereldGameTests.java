package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.bouwwereld.KamerBestand;
import com.senne.imttech.energy.CableKind;
import com.senne.imttech.energy.Cables;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.SecurityCoreBlock;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * Hoofdstuk 165a, de bouwwereld: een kamer uit de wereld halen en weer neerzetten (KamerBestand). Wat jij in de
 * bouwwereld neerzet, mag in het bestand niet van jou zijn; kabels worden markers en weer kabels; een lootkist die je
 * opende, houdt zijn loottabel; een kern gaat terug naar "van niemand".
 *
 * <p><b>Staat uit</b> (geen @GameTestHolder, niet geregistreerd in ImtTech): met deze test erbij faalde
 * GuardGameTests.biebia_tower_has_guard_robots elke ronde (3 of 2 robots in plaats van 4), ook als deze test alles
 * opruimt, en zonder dit bestand slagen alle 734 tests. Mijn verdenking: elke extra test schuift de testarena's op; de
 * Robot Docks in de lobby van de toren liggen ver onder zijn kern, en in de testserver (geen echt gebouw) hoort een dock
 * bij de dichtstbijzijnde kern (SecurityCores.coreAt), soms die van een buurtest. Eerst die torentest robuust maken
 * (PLAN 165a), dan deze weer aanzetten: @GameTestHolder(ImtTech.MODID) en @PrefixGameTestTemplate(false) terug.
 */
public final class BouwwereldGameTests {
    private BouwwereldGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = "bouwwereld")
    public static void a_saved_room_has_no_owners_and_keeps_its_cables(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer builder = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        // Een lezer van de bouwer, een kern die "geclaimd" staat, een geopende lootkist en twee kabelplekken.
        helper.setBlock(new BlockPos(0, 2, 0), ModBlocks.KEYCARD_READER.get());
        if (helper.getBlockEntity(new BlockPos(0, 2, 0)) instanceof InputDeviceBlockEntity reader) {
            reader.setOwner(builder);
        }
        helper.setBlock(new BlockPos(2, 2, 0), ModBlocks.SECURITY_CORE.get().defaultBlockState().setValue(SecurityCoreBlock.CLAIMED, true));
        helper.setBlock(new BlockPos(3, 2, 0), Blocks.CHEST);
        Cables.add(CableKind.POWER, level, origin.offset(0, 0, 1));
        Cables.add(CableKind.NETWORK, level, origin.offset(0, 0, 1));
        Cables.add(CableKind.POE, level, origin.offset(1, 0, 1));

        // Het "oude bestand" had op de plek van de kist een loottabel.
        CompoundTag original = new CompoundTag();
        ListTag blocks = new ListTag();
        CompoundTag chest = new CompoundTag();
        ListTag pos = new ListTag();
        pos.add(IntTag.valueOf(3));
        pos.add(IntTag.valueOf(1));
        pos.add(IntTag.valueOf(0));
        chest.put("pos", pos);
        CompoundTag chestNbt = new CompoundTag();
        chestNbt.putString("id", "minecraft:chest");
        chestNbt.putString("LootTable", "imttech:chests/biebia_tower");
        chest.put("nbt", chestNbt);
        blocks.add(chest);
        original.put("blocks", blocks);

        CompoundTag tag = KamerBestand.capture(level, origin, new Vec3i(4, 2, 2), original);

        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        ListTag saved = tag.getList("blocks", Tag.TAG_COMPOUND);
        boolean sawReader = false;
        boolean sawCore = false;
        boolean sawChest = false;
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag block = saved.getCompound(i);
            CompoundTag state = palette.getCompound(block.getInt("state"));
            String name = state.getString("Name");
            CompoundTag nbt = block.getCompound("nbt");
            if (name.equals("imttech:keycard_reader")) {
                sawReader = true;
                helper.assertTrue(!nbt.contains("Owner") && !nbt.contains("OwnerName"), "De lezer is in het bestand nog van de bouwer: " + nbt);
            } else if (name.equals("imttech:security_core")) {
                sawCore = true;
                helper.assertTrue(!block.contains("nbt"), "De kern neemt gegevens mee: " + nbt);
                helper.assertTrue("false".equals(state.getCompound("Properties").getString("claimed")), "De kern staat nog geclaimd");
            } else if (name.equals("minecraft:chest")) {
                sawChest = true;
                helper.assertTrue("imttech:chests/biebia_tower".equals(nbt.getString("LootTable")), "De kist verloor zijn loottabel: " + nbt);
                helper.assertTrue(!nbt.contains("LootTableSeed"), "De kist heeft een vast zaadje: elke kist zou dezelfde buit krijgen");
            }
        }
        helper.assertTrue(sawReader && sawCore && sawChest, "Niet alle blokken zitten in het bestand");
        // De kern meteen weer weg: een kern van niemand claimt de blokken rond zich (SecurityCores.coreAt), en bleef hij
        // staan, dan hoorde een Robot Dock van de toren in een naburige test ineens bij deze kern.
        helper.setBlock(new BlockPos(2, 2, 0), Blocks.AIR);

        Map<BlockPos, Set<CableKind>> cables = KamerBestand.cablesIn(tag);
        helper.assertTrue(cables.getOrDefault(new BlockPos(0, 0, 1), Set.of()).equals(Set.of(CableKind.POWER, CableKind.NETWORK)),
                "Stroom en netwerk op dezelfde plek: " + cables);
        helper.assertTrue(cables.getOrDefault(new BlockPos(1, 0, 1), Set.of()).equals(Set.of(CableKind.POE)), "De PoE-kabel: " + cables);

        // Weer neerzetten, drie blokken verder: de kabels liggen er weer, de lezer staat er.
        BlockPos copy = origin.offset(0, 0, 3);
        KamerBestand.place(level, tag, copy);
        helper.assertTrue(Cables.has(CableKind.POWER, level, copy.offset(0, 0, 1)) && Cables.has(CableKind.NETWORK, level, copy.offset(0, 0, 1))
                && Cables.has(CableKind.POE, level, copy.offset(1, 0, 1)), "De kabels kwamen niet terug");
        helper.assertTrue(level.getBlockState(copy.offset(0, 1, 0)).is(ModBlocks.KEYCARD_READER.get()), "De lezer kwam niet terug");
        helper.assertTrue(level.getBlockState(copy.offset(2, 1, 0)).is(ModBlocks.SECURITY_CORE.get()), "De kern kwam niet terug");
        // Alles weer weg, ook de nep-speler: wat deze test liet staan (een kern van niemand, de bouwer), stoorde
        // biebia_tower_has_guard_robots later in de ronde (3 robots in plaats van 4).
        KamerBestand.clear(level, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(origin, copy.offset(3, 1, 1)));
        level.getServer().getPlayerList().remove(builder);
        helper.succeed();
    }
}
