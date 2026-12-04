package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.bouwwereld.KamerBestand;
import com.senne.imttech.energy.CableKind;
import com.senne.imttech.energy.Cables;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.SecurityCoreBlock;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.NetworkBook;
import com.senne.imttech.security.net.NetworkBooks;
import com.senne.imttech.security.net.Networks;
import com.senne.imttech.security.os.VirtualFs;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hoofdstuk 165a, de bouwwereld: een kamer uit de wereld halen en weer neerzetten (KamerBestand). Wat jij in de
 * bouwwereld neerzet, mag in het bestand niet van jou zijn; kabels worden markers en weer kabels; een lootkist die je
 * opende, houdt zijn loottabel. Stap 3: een kern geeft zijn programma's, groepen en bestanden mee (een blauwdruk), maar
 * niets wat bij die ene kern hoort; een poort draagt zijn naam en groep in zijn blok.
 *
 * <p>In batch "rooms" (die bestond al): een nieuwe batchnaam schuift alle testarena's op. Elke test haalt zijn kernen weer
 * weg: een kern van niemand claimt de blokken rond zich (SecurityCores.coreAt).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class BouwwereldGameTests {
    private BouwwereldGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = "rooms")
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
                // Stap 3: een blauwdruk, zonder wat bij deze ene kern of deze wereld hoort.
                helper.assertTrue(nbt.getBoolean("Blueprint"), "De kern geeft geen blauwdruk mee: " + nbt.getAllKeys());
                for (String key : List.of("Owner", "OwnerName", "SystemId", "Ip", "Daemon", "Password", "Log", "Phones",
                        "Trusted", "Messages", "AuthCode", "NetworkChunks")) {
                    helper.assertTrue(!nbt.contains(key), "De blauwdruk van de kern bevat " + key);
                }
                helper.assertTrue(!nbt.getCompound("Logic").contains("Cards"), "De blauwdruk bevat uitgegeven keycards");
                helper.assertTrue("false".equals(state.getCompound("Properties").getString("claimed")), "De kern staat nog geclaimd");
            } else if (name.equals("minecraft:chest")) {
                sawChest = true;
                helper.assertTrue("imttech:chests/biebia_tower".equals(nbt.getString("LootTable")), "De kist verloor zijn loottabel: " + nbt);
                helper.assertTrue(!nbt.contains("LootTableSeed"), "De kist heeft een vast zaadje: elke kist zou dezelfde buit krijgen");
            }
        }
        helper.assertTrue(sawReader && sawCore && sawChest, "Niet alle blokken zitten in het bestand");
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
        KamerBestand.clear(level, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(origin, copy.offset(3, 1, 1)));
        level.getServer().getPlayerList().remove(builder);
        helper.succeed();
    }

    /**
     * Stap 3: een kern uit een kamerbestand houdt de programma's, groepen en bestanden uit de bouwwereld (Biebia's standaard
     * komt er niet bij), krijgt zijn eigen vaste nummer en daemon, en geen kaarten van de kern waar de blauwdruk van kwam.
     */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "rooms")
    public static void a_core_from_a_room_file_keeps_its_programs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(5, 2, 1);
        helper.setBlock(first, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity source = (SecurityCoreBlockEntity) helper.getBlockEntity(first);
        source.ensureSystem(level);
        String code = "when keycard(\"Gate IN\"):\n    accept()\n";
        source.logic().put(null, new LogicProgram("Front gate", true,
                GraphConverter.toGraph(ScriptParser.parse(code, ProgramKind.SERVER), null), code, ProgramKind.SERVER));
        source.logic().addGroup("Frontgate", "");
        source.logic().issue("Test card", 1, "builder", "Frontgate");
        source.fs().mkdirs("/notes");
        source.fs().write("/notes/plan.txt", "hello");
        NetworkBooks books = NetworkBooks.get(level.getServer());
        books.setTree(source.systemId(), books.bookOf(source.systemId()).devices().withGroup("Doors", ""));

        CompoundTag blueprint = source.saveBlueprint(level);
        helper.assertTrue(blueprint.getCompound("NetGroups").contains("Doors"), "De groep Doors zit niet in de blauwdruk");

        helper.setBlock(second, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity copy = (SecurityCoreBlockEntity) helper.getBlockEntity(second);
        copy.loadWithComponents(blueprint, level.registryAccess());
        copy.ensureSystem(level);

        helper.assertTrue(copy.systemId() != null && !copy.systemId().equals(source.systemId()), "De kopie heeft hetzelfde vaste nummer");
        helper.assertTrue(copy.logic().program("Front gate") != null, "Het programma Front gate kwam niet mee");
        helper.assertTrue(copy.logic().programs().size() == source.logic().programs().size(),
                "Er kwamen programma's bij: " + copy.logic().programs().size() + " in plaats van " + source.logic().programs().size());
        helper.assertTrue(copy.logic().hasGroup("Frontgate"), "De keycardgroep kwam niet mee");
        helper.assertTrue(copy.logic().cards().isEmpty(), "De kopie kreeg de kaarten van de bouwwereld mee");
        VirtualFs.Node note = copy.fs().get("/notes/plan.txt");
        helper.assertTrue(note != null && note.content().equals("hello"), "Het bestand kwam niet mee");
        VirtualFs.Node conf = copy.fs().get("/etc/security.conf");
        helper.assertTrue(conf != null && conf.content().contains(copy.daemon()), "security.conf heeft niet de daemon van de kopie");
        NetworkBook copyBook = books.book(copy.systemId());
        helper.assertTrue(copyBook != null && copyBook.devices().hasGroup("Doors"), "De groep Doors staat niet in het boek van de kopie");

        helper.setBlock(first, Blocks.AIR);
        helper.setBlock(second, Blocks.AIR);
        helper.succeed();
    }

    /** Stap 3: een poort uit een kamerbestand krijgt in het netwerkboek de naam en groep die hij in zijn blok droeg (één keer). */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "rooms")
    public static void a_gate_from_a_room_file_keeps_its_name_and_group(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corePos = new BlockPos(1, 2, 1);
        BlockPos gatePos = new BlockPos(3, 2, 1);
        helper.setBlock(corePos, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(corePos);
        core.ensureSystem(level);
        Cables.add(CableKind.NETWORK, level, helper.absolutePos(new BlockPos(2, 2, 1)));
        helper.setBlock(gatePos, ModBlocks.LASER_EMITTER.get());
        BlockPos gate = helper.absolutePos(gatePos);
        List<BlockPos> members = Networks.members(level, gate);
        Networks.carry(level, members, "Front gate", "Doors");

        UUID system = Networks.register(level, gate, members, null);
        helper.assertTrue(system != null && system.equals(core.systemId()), "De poort kwam niet in het boek van de kern");
        Relay entry = Networks.entryOf(level, members);
        helper.assertTrue(entry != null && entry.name().equals("Front gate"), "De poort heet " + (entry == null ? "-" : entry.name()));
        helper.assertTrue(entry.group().equals("Doors"), "De poort zit in groep '" + entry.group() + "'");
        helper.assertTrue(Networks.carried(level, members) == null, "De poort draagt zijn naam nog in zijn blok");

        helper.setBlock(corePos, Blocks.AIR);
        helper.succeed();
    }
}
