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
        chestNbt.putString("LootTable", "imttech:chests/dla_tower");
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
                helper.assertTrue("imttech:chests/dla_tower".equals(nbt.getString("LootTable")), "De kist verloor zijn loottabel: " + nbt);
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
     * Stap 3: een kern uit een kamerbestand houdt de programma's, groepen en bestanden uit de bouwwereld (DLA's standaard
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

    /** De zone van een kern uit de bouwwereld komt mee naar het nieuwe gebouw, ook als dat gedraaid staat. */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "rooms")
    public static void a_core_from_a_room_file_brings_its_zone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(9, 2, 1);
        helper.setBlock(first, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity source = (SecurityCoreBlockEntity) helper.getBlockEntity(first);
        source.ensureSystem(level);
        BlockPos at = helper.absolutePos(first);
        source.setZoneBoxes(java.util.List.of(new com.senne.imttech.security.zone.ZoneBox(at.offset(-1, 0, -3), at.offset(2, 3, 0))));
        helper.assertTrue(source.zoneBoxes().size() == 1, "De bronzone kwam er niet");
        CompoundTag blueprint = source.saveBlueprint(level);

        // Het nieuwe gebouw staat een kwartslag gedraaid: de kern kijkt dan een andere kant op.
        helper.setBlock(second, ModBlocks.SECURITY_CORE.get().defaultBlockState()
                .setValue(com.senne.imttech.security.SecurityCoreBlock.FACING, net.minecraft.core.Direction.EAST));
        SecurityCoreBlockEntity copy = (SecurityCoreBlockEntity) helper.getBlockEntity(second);
        copy.loadWithComponents(blueprint, level.registryAccess());
        copy.ensureSystem(level);
        BlockPos to = helper.absolutePos(second);
        com.senne.imttech.security.zone.ZoneBox expected = new com.senne.imttech.security.zone.ZoneBox(
                to.offset(new BlockPos(-1, 0, -3).rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90)),
                to.offset(new BlockPos(2, 3, 0).rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90)));
        helper.assertTrue(copy.zoneBoxes().equals(java.util.List.of(expected)),
                "De zone van de kopie klopt niet: " + copy.zoneBoxes() + " in plaats van " + expected);

        helper.setBlock(first, Blocks.AIR);
        helper.setBlock(second, Blocks.AIR);
        helper.succeed();
    }

    /** Stap 5: de route van een spawnblok draait mee met het gebouw (het blok onthoudt naar waar het keek toen je hem schreef). */
    /** /bw core: bij het sluiten van de desktop verandert in het kamerbestand alleen de kern. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void saving_a_building_core_changes_only_the_core(GameTestHelper helper) {
        net.minecraft.nbt.CompoundTag core = new net.minecraft.nbt.CompoundTag();
        core.putString("Name", "imttech:security_core");
        net.minecraft.nbt.CompoundTag air = new net.minecraft.nbt.CompoundTag();
        air.putString("Name", "minecraft:air");
        net.minecraft.nbt.ListTag palette = new net.minecraft.nbt.ListTag();
        palette.add(air);
        palette.add(core);
        net.minecraft.nbt.ListTag blocks = new net.minecraft.nbt.ListTag();
        for (int x = 0; x < 2; x++) {
            net.minecraft.nbt.CompoundTag block = new net.minecraft.nbt.CompoundTag();
            net.minecraft.nbt.ListTag pos = new net.minecraft.nbt.ListTag();
            for (int value : new int[] {x, 0, 0}) {
                pos.add(net.minecraft.nbt.IntTag.valueOf(value));
            }
            block.put("pos", pos);
            block.putInt("state", x);
            blocks.add(block);
        }
        net.minecraft.nbt.CompoundTag file = new net.minecraft.nbt.CompoundTag();
        file.put("palette", palette);
        file.put("blocks", blocks);
        net.minecraft.nbt.CompoundTag before = file.copy();
        net.minecraft.nbt.CompoundTag blueprint = new net.minecraft.nbt.CompoundTag();
        blueprint.putBoolean("Blueprint", true);
        if (com.senne.imttech.bouwwereld.GebouwKern.patch(file, net.minecraft.core.BlockPos.ZERO, blueprint) || !file.equals(before)) {
            helper.fail("Een plek zonder kern werd veranderd");
        }
        if (!com.senne.imttech.bouwwereld.GebouwKern.patch(file, new net.minecraft.core.BlockPos(1, 0, 0), blueprint)) {
            helper.fail("De kern werd niet gevonden");
        }
        net.minecraft.nbt.CompoundTag patched = file.getList("blocks", 10).getCompound(1);
        if (!patched.getCompound("nbt").equals(blueprint)) {
            helper.fail("De kern kreeg zijn nieuwe gegevens niet");
        }
        patched.remove("nbt");
        if (!file.equals(before)) {
            helper.fail("Er veranderde meer dan de kern");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void a_spawn_block_route_turns_with_the_building(GameTestHelper helper) {
        BlockPos pos = new BlockPos(100, 64, 100);
        // Geschreven toen het blok naar het noorden keek: 3 blokken naar het zuiden (z+3) en 2 naar het oosten (x+2).
        java.util.Map<net.minecraft.core.Direction, BlockPos> expected = java.util.Map.of(
                net.minecraft.core.Direction.NORTH, new BlockPos(102, 64, 103),
                net.minecraft.core.Direction.EAST, new BlockPos(97, 64, 102), // een kwartslag met de klok mee: (x,z) -> (-z, x)
                net.minecraft.core.Direction.SOUTH, new BlockPos(98, 64, 97),
                net.minecraft.core.Direction.WEST, new BlockPos(103, 64, 98));
        for (var entry : expected.entrySet()) {
            var state = ModBlocks.SPAWN_BLOCK.get().defaultBlockState()
                    .setValue(com.senne.imttech.bouwwereld.SpawnBlock.FACING, entry.getKey());
            var block = new com.senne.imttech.bouwwereld.SpawnBlockEntity(pos, state);
            CompoundTag data = new CompoundTag();
            data.putString("Kind", "DLA_SOLDIER");
            ListTag route = new ListTag();
            route.add(new net.minecraft.nbt.IntArrayTag(new int[] {2, 0, 3}));
            data.put("Route", route);
            block.loadWithComponents(data, helper.getLevel().registryAccess());
            List<BlockPos> world = com.senne.imttech.bouwwereld.SpawnBlocks.worldRoute(pos, entry.getKey(), block);
            helper.assertTrue(world.equals(List.of(entry.getValue())),
                    "Kijkt het blok naar " + entry.getKey() + ", dan ligt de stap op " + world + " in plaats van " + entry.getValue());
        }
        helper.succeed();
    }

    /** Stap 5: een spawnblok met een bewakersrobot: van niemand, aan, met zijn programma, squad en naam, op zijn dock. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "rooms")
    public static void a_spawn_block_puts_down_its_robot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, ModBlocks.SPAWN_BLOCK.get());
        var block = (com.senne.imttech.bouwwereld.SpawnBlockEntity) helper.getBlockEntity(at);
        CompoundTag data = new CompoundTag();
        data.putString("Kind", "GUARD_ROBOT");
        data.putString("Label", "Test bot");
        data.putString("Squad", "Test squad");
        data.putString("ProgName", "Stand still");
        data.putString("Code", "when started:\n    wait(1)\n");
        data.putBoolean("Dock", true);
        block.loadWithComponents(data, level.registryAccess());
        BlockPos world = helper.absolutePos(at);
        helper.runAfterDelay(25, () -> {
            var robots = level.getEntitiesOfClass(com.senne.imttech.robot.GuardRobotEntity.class,
                    new net.minecraft.world.phys.AABB(world).inflate(3));
            helper.assertTrue(robots.size() == 1, "Er staan " + robots.size() + " robots in plaats van 1");
            var robot = robots.getFirst();
            helper.assertTrue("Test squad".equals(robot.squad()), "De robot zit in squad " + robot.squad());
            helper.assertTrue(robot.program() != null && "Stand still".equals(robot.program().name()), "De robot heeft zijn programma niet");
            helper.assertTrue(robot.owner() == null && robot.isActive(), "De robot is van iemand, of staat uit");
            helper.assertTrue(robot.getName().getString().startsWith("Test bot"), "De robot heet " + robot.getName().getString());
            helper.assertTrue(level.getBlockState(world).is(ModBlocks.ROBOT_DOCK.get()), "Er staat geen dock op de plek van het spawnblok");
            robot.discard();
            level.setBlock(world, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** Stap 5: een bewaker uit een spawnblok draagt de kaart die er staat: zijn groepen (nieuw op de kern), etiket en kleur. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "rooms")
    public static void a_spawn_block_guard_carries_his_card(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corePos = new BlockPos(1, 2, 1);
        helper.setBlock(corePos, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(corePos);
        core.ensureSystem(level);
        BlockPos at = new BlockPos(4, 2, 4);
        helper.setBlock(at, ModBlocks.SPAWN_BLOCK.get());
        var block = (com.senne.imttech.bouwwereld.SpawnBlockEntity) helper.getBlockEntity(at);
        CompoundTag data = new CompoundTag();
        data.putString("Kind", "DLA_GUARD");
        data.putString("Label", "Armory pass");
        data.putString("CardGroups", "Armory,Storage");
        data.putInt("CardColour", 4);
        block.loadWithComponents(data, level.registryAccess());
        BlockPos world = helper.absolutePos(at);
        helper.runAfterDelay(25, () -> {
            var guards = level.getEntitiesOfClass(com.senne.imttech.dla.DlaSoldierEntity.class,
                    new net.minecraft.world.phys.AABB(world).inflate(3));
            helper.assertTrue(guards.size() == 1 && guards.getFirst().isKeycardGuard(), "Er staat geen bewaker");
            var guard = guards.getFirst();
            helper.assertTrue("Armory,Storage".equals(guard.cardGroups()), "De bewaker draagt de groepen " + guard.cardGroups());
            // De kaart die hij laat vallen (zoals bij zijn dood): op deze kern, in beide groepen.
            var card = com.senne.imttech.structures.TowerGuards.staffCard(level, guard.blockPosition(), guard.cardGroups(),
                    "Armory pass", 4);
            var written = card.isEmpty() ? null : com.senne.imttech.logic.KeycardItem.data(card);
            helper.assertTrue(written != null && "Armory pass".equals(written.label()) && written.colour() == 4,
                    "De kaart is niet goed: " + written);
            var issued = core.logic().card(written.number());
            helper.assertTrue(issued != null && issued.groups().contains("Armory") && issued.groups().contains("Storage"),
                    "De kaart zit niet in beide groepen: " + (issued == null ? "-" : issued.groups()));
            guard.discard();
            helper.setBlock(corePos, Blocks.AIR);
            helper.succeed();
        });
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
