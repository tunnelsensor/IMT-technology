package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.network.EmitterSavePayload;
import com.senne.imttech.network.RelayActionPayload;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.redstone.RelayBlock;
import com.senne.imttech.redstone.RelayBlockEntity;
import com.senne.imttech.redstone.RelayEmitterBlockEntity;
import com.senne.imttech.redstone.RelayEmitters;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.DeviceKey;
import com.senne.imttech.security.net.GroupsDesktop;
import com.senne.imttech.security.net.NetworkBooks;
import com.senne.imttech.security.net.Networks;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de relais van 13 en 14 oktober. Jouw wensen: "maak een block die relay emitter is zodat je ook
 * relays kunt triggeren door redstone", "relays renamen zonder bril, en een button om het off signaal te
 * inverten", en (14 oktober, in plaats van de tags van de 13e) "groepen in groepen: base > restricted >
 * security room; tags zijn volledig weg, je kunt enkel relays in groepen steken en groepen in groepen, en base
 * kan niet in temp als temp in base zit".
 *
 * Sinds hoofdstuk 158 staan de namen en groepen in het netwerkboek van de kern waar het relais bij hoort (jouw antwoord van
 * 21 november: "Op de kern"), niet meer in de lijst van de speler. Daarom zet elke test hier eerst een kern neer, en verbindt
 * hij de bril van wie van op afstand schakelt met die kern.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class RelayGameTests {
    private RelayGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een desktop-opdracht van de app Groups (zie GroupsDesktop), met tekst-argumenten (naam, waarde, naam, waarde...). */
    private static GroupsDesktop.Result groups(ServerPlayer player, SecurityCoreBlockEntity core, String op, String... keyValues) {
        CompoundTag args = new CompoundTag();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            args.putString(keyValues[i], keyValues[i + 1]);
        }
        return GroupsDesktop.handle(player, core, op, args);
    }

    /**
     * Zet een relais van deze eigenaar neer, in het netwerk van de kern (het staat in zijn gebied), en geeft het in de app
     * Groups een naam en een groep ("" = geen groep; een groep die er nog niet is, wordt eerst gemaakt).
     */
    private static BlockPos relay(GameTestHelper helper, ServerPlayer owner, SecurityCoreBlockEntity core, BlockPos pos,
                                  String name, String group) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(pos, ModBlocks.RELAY.get());
        BlockPos abs = helper.absolutePos(pos);
        ((RelayBlockEntity) helper.getBlockEntity(pos)).setOwner(owner);
        ImtRedstone.register(owner, abs);
        Relay entry = Networks.entryOf(level, List.of(abs));
        check(entry != null, "Het relais " + name + " kwam niet in het netwerk van de kern");
        if (!group.isEmpty() && !book(core).hasGroup(group)) {
            check(!groups(owner, core, "grp_new", "name", group, "parent", "").error(), "De groep " + group + " maken lukte niet");
        }
        CompoundTag args = DeviceKey.of(entry).save();
        args.putString("via", "");
        args.putString("name", name);
        args.putString("group", group);
        GroupsDesktop.Result result = GroupsDesktop.handle(owner, core, "grp_dev", args);
        check(!result.error(), "Het relais " + name + " een naam en groep geven lukte niet: " + result.text());
        return pos;
    }

    /** De namen en groepen in het netwerk van deze kern. */
    private static ImtRelays book(SecurityCoreBlockEntity core) {
        var data = NetworkBooks.get(core.getLevel().getServer()).book(core.systemId());
        return data == null ? ImtRelays.EMPTY : data.devices();
    }

    /** De regel van het relais op deze plek in het netwerk van de kern. */
    private static Relay entry(GameTestHelper helper, BlockPos pos) {
        Relay relay = Networks.entryOf(helper.getLevel(), List.of(helper.absolutePos(pos)));
        check(relay != null, "Het relais op " + pos + " staat in geen netwerk");
        return relay;
    }

    private static boolean on(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(RelayBlock.POWERED);
    }

    private static RelayActionPayload local(GameTestHelper helper, RelayActionPayload.Op op, BlockPos pos, String name) {
        return RelayActionPayload.local(op, helper.getLevel().dimension(), helper.absolutePos(pos), name);
    }

    /**
     * Groepen in groepen (jouw voorbeeld): deur1 en deur2 zitten in "security room", die in "restricted", die in
     * "base". "base" schakelen (met je bril, verbonden met de kern) zet de deuren om, de tuinlamp niet. Een groep zit in
     * hooguit één groep (verhuizen vervangt de oude plek), een relais ook. Rondjes worden geweigerd: "temp" in "base", en dan
     * "base" in "temp" kan niet. Een relais dat zelf "Base" heet, verstopt de groep niet voor de groepsknoppen. Sinds
     * hoofdstuk 158 staat dat allemaal op de kern (de app Groups).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "relays")
    public static void relay_groups_nest_and_switch(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1));
        SecurityCoreBlockEntity core = ForwardGameTests.poweredCore(helper, new BlockPos(1, 2, 8), owner);
        ForwardGameTests.connectGlasses(owner, core);
        BlockPos door1 = relay(helper, owner, core, new BlockPos(3, 2, 3), "deur1", "security room");
        // Hoofdstuk 139 (jouw wens: "'relay saved in group' dat moet je niet zeggen"): de bevestiging van een naam is van de soort
        // SETTING, en die leest I.M.T niet voor. Hij komt heel over de lijn (als de laatste soort).
        ImtRedstone.handleAction(owner, local(helper, RelayActionPayload.Op.LOCAL_RENAME, door1, "deur1"));
        check(ImtRedstone.lastTold() == com.senne.imttech.network.ImtMessagePayload.Level.SETTING
                        && !com.senne.imttech.network.ImtMessagePayload.Level.SETTING.spoken(),
                "'Renamed to ...' wordt nog voorgelezen: soort " + ImtRedstone.lastTold());
        for (com.senne.imttech.network.ImtMessagePayload.Level kind : com.senne.imttech.network.ImtMessagePayload.Level.values()) {
            net.minecraft.network.RegistryFriendlyByteBuf buffer = new net.minecraft.network.RegistryFriendlyByteBuf(
                    io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                com.senne.imttech.network.ImtMessagePayload.STREAM_CODEC.encode(buffer,
                        new com.senne.imttech.network.ImtMessagePayload(net.minecraft.network.chat.Component.literal("test"), kind));
                check(com.senne.imttech.network.ImtMessagePayload.STREAM_CODEC.decode(buffer).level() == kind,
                        "De soort " + kind + " komt niet heel over de lijn");
            } finally {
                buffer.release();
            }
            check(kind.spoken() == (kind != com.senne.imttech.network.ImtMessagePayload.Level.SETTING),
                    "Alleen SETTING wordt niet voorgelezen, maar " + kind + " zegt " + kind.spoken());
        }
        BlockPos door2 = relay(helper, owner, core, new BlockPos(5, 2, 3), "deur2", "Security Room");
        BlockPos lamp = relay(helper, owner, core, new BlockPos(7, 2, 3), "Base", "garden");
        check(entry(helper, door2).group().equals("security room"),
                "deur2 kwam niet in de bestaande groep 'security room': " + entry(helper, door2).group());

        // base > restricted (nieuw, meteen in base) > security room (verhuist erin).
        check(!groups(owner, core, "grp_new", "name", "base", "parent", "").error(), "De groep 'base' maken lukte niet");
        groups(owner, core, "grp_new", "name", "restricted", "parent", "base");
        groups(owner, core, "grp_parent", "group", "security room", "parent", "restricted");
        ImtRelays data = book(core);
        check(data.parentOf("restricted").equals("base"), "'restricted' kwam niet in 'base'");
        check(data.pathOf("security room").equals(List.of("base", "restricted", "security room")),
                "De weg naar 'security room' klopt niet: " + data.pathOf("security room"));
        check(data.inGroup("base").size() == 2, "In 'base' zitten " + data.inGroup("base").size() + " relais in plaats van 2");

        // Rondjes kunnen niet (jouw voorbeeld: temp in base, dan base in temp), ook niet in zichzelf of via een omweg.
        groups(owner, core, "grp_new", "name", "temp", "parent", "base");
        check(groups(owner, core, "grp_parent", "group", "base", "parent", "temp").error(),
                "Een rondje van groepen gaf geen foutmelding");
        groups(owner, core, "grp_parent", "group", "base", "parent", "base");
        groups(owner, core, "grp_parent", "group", "base", "parent", "security room");
        data = book(core);
        check(data.parentOf("base").isEmpty(), "Een rondje van groepen werd toch aangenomen: 'base' zit in '" + data.parentOf("base") + "'");
        check(data.parentOf("temp").equals("base"), "'temp' zit niet meer in 'base'");

        // Eén plek: 'temp' verhuist naar 'restricted' en zit dan niet meer (direct) in 'base'.
        groups(owner, core, "grp_parent", "group", "temp", "parent", "restricted");
        data = book(core);
        check(data.parentOf("temp").equals("restricted") && !data.childrenOf("base").contains("temp"),
                "'temp' zit nu in '" + data.parentOf("temp") + "', of nog steeds direct in 'base'");
        groups(owner, core, "grp_parent", "group", "temp", "parent", "");
        check(book(core).parentOf("temp").isEmpty(), "'temp' kwam niet bovenaan");

        // De groepsknop (met je bril) schakelt de groep, ook al heet de lamp zelf "Base".
        ImtRedstone.handleAction(owner, RelayActionPayload.switchGroup("base", ImtRedstone.Op.ON));
        check(on(helper, door1) && on(helper, door2), "'base' zette de deuren in 'security room' niet aan");
        check(!on(helper, lamp), "De groep 'base' zette ook het relais aan dat zo heet");
        // Op naam (zoals je stem) wint de naam: dan gaat juist de lamp aan.
        ImtRedstone.handleAction(owner, RelayActionPayload.switchNamed("base", ImtRedstone.Op.ON));
        check(on(helper, lamp), "Het relais dat 'Base' heet, ging niet aan op zijn naam");

        // Een relais zit in één groep: deur2 naar 'garden' is weg uit 'base'.
        CompoundTag move = DeviceKey.of(entry(helper, door2)).save();
        move.putString("via", "");
        move.putString("group", "garden");
        GroupsDesktop.handle(owner, core, "grp_dev", move);
        data = book(core);
        check(data.inGroup("base").size() == 1 && data.inGroup("garden").size() == 2, "deur2 zit nog in 'base', of niet in 'garden'");
        // En zonder groep.
        move.putString("group", "");
        GroupsDesktop.handle(owner, core, "grp_dev", move);
        check(!entry(helper, door2).hasGroup(), "deur2 zit nog in een groep");

        // Een andere naam: wat erin zit gaat mee. Een naam die al bestaat, mag niet.
        check(groups(owner, core, "grp_rename", "group", "restricted", "name", "garden").error(), "Een bestaande naam gaf geen fout");
        check(book(core).hasGroup("restricted"), "'restricted' kreeg een naam die al bestond");
        groups(owner, core, "grp_rename", "group", "restricted", "name", "secure");
        data = book(core);
        check(!data.hasGroup("restricted") && data.parentOf("secure").equals("base") && data.parentOf("security room").equals("secure"),
                "Na het hernoemen klopt de boom niet: security room in '" + data.parentOf("security room") + "'");
        check(data.inGroup("base").size() == 1, "Na het hernoemen zit deur1 niet meer in 'base'");

        // Weggooien: wat erin zat, schuift een laag omhoog; de relais blijven.
        groups(owner, core, "grp_delete", "group", "secure");
        data = book(core);
        check(!data.hasGroup("secure") && data.parentOf("security room").equals("base"), "'security room' schoof niet omhoog naar 'base'");
        groups(owner, core, "grp_delete", "group", "security room");
        data = book(core);
        check(data.relays().size() == 3, "Bij het weggooien van een groep verdwenen relais");
        check(entry(helper, door1).group().equals("base"), "deur1 schoof niet omhoog naar 'base'");
        groups(owner, core, "grp_delete", "group", "base");
        check(!entry(helper, door1).hasGroup(), "Na het weggooien van 'base' zit deur1 nog in een groep");

        // Niet meer groepen dan de config toestaat.
        float max = ImtConfig.Relays.MAX_GROUPS;
        try {
            ImtConfig.Relays.MAX_GROUPS = book(core).groups().size();
            check(groups(owner, core, "grp_new", "name", "one too many", "parent", "").error(), "Boven het maximum gaf geen fout");
            check(!book(core).hasGroup("one too many"), "Er kwam een groep bij boven het maximum");
        } finally {
            ImtConfig.Relays.MAX_GROUPS = max;
        }
        helper.succeed();
    }

    /**
     * Oude werelden: een relais met "group" (vóór 13 oktober) of met "tags" (13 oktober) krijgt één groep (de
     * oude standaardgroep of geen tags = geen groep), en "tag_parents" wordt "zit in" (de eerste tag erboven;
     * een rondje wordt gebroken). Opslaan en doorsturen naar je eigen spel geeft hetzelfde terug.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "relays")
    public static void relay_old_tags_become_groups(GameTestHelper helper) {
        Relay fresh = new Relay("Door", "x", Level.OVERWORLD, new BlockPos(1, 2, 3));
        CompoundTag old = (CompoundTag) Relay.CODEC.encodeStart(NbtOps.INSTANCE, fresh).getOrThrow();
        check(old.getString("in_group").equals("x"), "Een relais bewaart zijn groep niet als 'in_group'");
        old.remove("in_group");
        old.putString("group", "house");
        check(Relay.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().group().equals("house"), "De oude groep 'house' bleef geen groep");
        for (String standard : List.of("general", "algemeen")) {
            old.putString("group", standard);
            check(!Relay.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().hasGroup(),
                    "De oude standaardgroep '" + standard + "' werd een groep");
        }
        old.remove("group");
        ListTag tags = new ListTag();
        tags.add(net.minecraft.nbt.StringTag.valueOf("security room"));
        tags.add(net.minecraft.nbt.StringTag.valueOf("doors"));
        old.put("tags", tags);
        check(Relay.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().group().equals("security room"),
                "De eerste tag werd niet de groep");
        old.put("tags", new ListTag());
        check(!Relay.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().hasGroup(), "Een relais zonder tags kreeg een groep");

        // tag_parents van 13 oktober: de eerste tag erboven wordt de groep erboven; een rondje wordt gebroken.
        CompoundTag oldList = new CompoundTag();
        oldList.put("relays", new ListTag());
        CompoundTag parents = new CompoundTag();
        ListTag above = new ListTag();
        above.add(net.minecraft.nbt.StringTag.valueOf("base"));
        above.add(net.minecraft.nbt.StringTag.valueOf("world"));
        parents.put("security room", above);
        ListTag loopA = new ListTag();
        loopA.add(net.minecraft.nbt.StringTag.valueOf("b"));
        parents.put("a", loopA);
        ListTag loopB = new ListTag();
        loopB.add(net.minecraft.nbt.StringTag.valueOf("a"));
        parents.put("b", loopB);
        oldList.put("tag_parents", parents);
        ImtRelays loaded = ImtRelays.CODEC.codec().parse(NbtOps.INSTANCE, oldList).getOrThrow();
        check(loaded.parentOf("security room").equals("base"), "'security room' kwam niet in 'base' maar in '" + loaded.parentOf("security room") + "'");
        check(!loaded.isInside("a", "b") || !loaded.isInside("b", "a"), "Het oude rondje a in b in a werd niet gebroken");

        ImtRelays data = new ImtRelays(List.of(new Relay("deur1", "security room", Level.OVERWORLD,
                new BlockPos(4, 5, 6))), Map.of("security room", "restricted", "restricted", "base", "base", ""));
        var saved = ImtRelays.CODEC.codec().encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        check(ImtRelays.CODEC.codec().parse(NbtOps.INSTANCE, saved).getOrThrow().equals(data), "Opslaan en weer inladen gaf iets anders");
        ByteBuf buffer = Unpooled.buffer();
        ImtRelays.STREAM_CODEC.encode(buffer, data);
        check(ImtRelays.STREAM_CODEC.decode(buffer).equals(data), "Doorsturen naar je eigen spel gaf iets anders");
        // Hoofdstuk 158: een geforward apparaat ("via") komt ook heel over de lijn.
        Relay forwarded = new Relay("End door", "", Level.END, new BlockPos(1, 2, 3), -1, "end-base");
        ByteBuf more = Unpooled.buffer();
        Relay.STREAM_CODEC.encode(more, forwarded);
        check(Relay.STREAM_CODEC.decode(more).equals(forwarded), "Een geforward apparaat kwam niet heel over de lijn");
        helper.succeed();
    }

    /**
     * Zonder bril, naast het relais (zijn eigen scherm): hernoemen (in het netwerk van zijn kern), omkeren en testen mag.
     * Omgekeerd geeft het relais redstone als het UIT staat. Van ver weg mag omkeren niet, ook niet met bril (hoofdstuk 158,
     * gevonden door de nalezing: eerst kon het met je bril van overal). Een vreemde die ernaast staat, kan het niet omkeren,
     * testen of hernoemen.
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "relays")
    public static void relay_rename_and_invert_without_glasses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1));
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 1), "relay-intruder");
        SecurityCoreBlockEntity core = ForwardGameTests.poweredCore(helper, new BlockPos(1, 2, 8), owner);
        stranger.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        ItemStack glasses = owner.getItemBySlot(EquipmentSlot.HEAD).copy();
        owner.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        check(ImtServer.authorizedGlasses(owner) == null, "De testspeler heeft nog een bril op");
        BlockPos pos = relay(helper, owner, core, new BlockPos(3, 2, 3), "Front door", "house");
        BlockPos abs = helper.absolutePos(pos);

        helper.startSequence().thenIdle(2).thenExecute(() -> {
            // Zonder bril, ernaast: een andere naam (in het netwerk van de kern).
            ImtRedstone.handleAction(owner, local(helper, RelayActionPayload.Op.LOCAL_RENAME, pos, "Main door"));
            Relay relay = entry(helper, pos);
            check(relay.name().equals("Main door") && relay.group().equals("house"),
                    "Zonder bril kreeg het relais geen nieuwe naam (of verloor het zijn groep): " + relay);

            // Een vreemde ernaast: niet omkeren, niet testen, niet hernoemen.
            ImtRedstone.handleAction(stranger, local(helper, RelayActionPayload.Op.LOCAL_INVERT, pos, ""));
            check(!helper.getBlockState(pos).getValue(RelayBlock.INVERTED), "Een vreemde kon het relais in jouw basis omkeren");
            ImtRedstone.handleAction(stranger, local(helper, RelayActionPayload.Op.LOCAL_PULSE, pos, ""));
            check(!on(helper, pos), "Een vreemde kon het relais testen");
            ImtRedstone.handleAction(stranger, local(helper, RelayActionPayload.Op.LOCAL_RENAME, pos, "Mine"));
            check(entry(helper, pos).name().equals("Main door"), "Een vreemde kon het relais hernoemen");

            // Omkeren: uit = redstone.
            check(!level.hasNeighborSignal(abs.east()), "Een nieuw relais geeft al redstone");
            ImtRedstone.handleAction(owner, local(helper, RelayActionPayload.Op.LOCAL_INVERT, pos, ""));
            check(helper.getBlockState(pos).getValue(RelayBlock.INVERTED), "Het relais werd niet omgekeerd");
            check(level.hasNeighborSignal(abs.east()), "Omgekeerd en uit, maar het geeft geen redstone");
            // Testen zonder bril (je staat ernaast): aan = geen redstone meer.
            ImtRedstone.handleAction(owner, local(helper, RelayActionPayload.Op.LOCAL_PULSE, pos, ""));
            check(on(helper, pos), "Zonder bril, naast het relais, ging het niet aan");
            check(!level.hasNeighborSignal(abs.east()), "Omgekeerd en aan, maar het geeft nog redstone");

            // Ver weg: niet omkeren, ook niet met bril.
            owner.moveTo(abs.getX() + 30.5, abs.getY(), abs.getZ() + 0.5);
            ImtRedstone.handleAction(owner, local(helper, RelayActionPayload.Op.LOCAL_INVERT, pos, ""));
            check(helper.getBlockState(pos).getValue(RelayBlock.INVERTED), "Van ver weg, zonder bril, kon je het omkeren");
            owner.setItemSlot(EquipmentSlot.HEAD, glasses);
            ImtRedstone.handleAction(owner, local(helper, RelayActionPayload.Op.LOCAL_INVERT, pos, ""));
            check(helper.getBlockState(pos).getValue(RelayBlock.INVERTED), "Met bril kon je het nog van ver weg omkeren");
        }).thenSucceed();
    }

    /**
     * Alleen wie een relais neerzet, kan zijn scherm gebruiken (13 oktober: "zorg dat de relay die je zelf plaatst, jij de enige
     * bent die die kan bewerken"). Een ander kan het niet openen. Sinds hoofdstuk 158 hoort het relais bij het netwerk van de
     * kern: een vreemde met zijn bril op zijn EIGEN kern schakelt het niet (het hoort bij een ander netwerk); verbindt hij zijn
     * bril met jouw kern (hij kent het wachtwoord), dan wel (jouw antwoord: "ook een vriend"). Een relais zonder eigenaar (van
     * vóór 13 oktober) wordt van wie het als eerste opent. En een emitter van iemand die niets met de kern te maken heeft,
     * schakelt het niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "relays")
    public static void relay_only_owner_can_edit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1));
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 2, 1), "relay-stranger");
        SecurityCoreBlockEntity core = ForwardGameTests.poweredCore(helper, new BlockPos(1, 2, 8), owner);
        // Neergezet door de eigenaar, zoals met de muis.
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.RELAY.get());
        BlockPos abs = helper.absolutePos(pos);
        ModBlocks.RELAY.get().setPlacedBy(level, abs, helper.getBlockState(pos), owner, ItemStack.EMPTY);
        check(owner.getUUID().equals(ImtRedstone.relayOwner(level, abs)), "Wie het neerzette, is niet de eigenaar");
        String name = entry(helper, pos).name();
        check(name.startsWith("Relay"), "Het relais kreeg geen standaardnaam in het netwerk van de kern: " + name);

        // Een ander: rechtsklikken of de knoppen in het scherm doen niets.
        ImtRedstone.openEditor(stranger, abs);
        ImtRedstone.handleAction(stranger, local(helper, RelayActionPayload.Op.LOCAL_PULSE, pos, ""));
        check(!on(helper, pos), "Een ander kon het relais met zijn knop testen");

        // Een vreemde met zijn bril op zijn eigen kern: dit relais hoort niet bij zijn netwerk.
        SecurityCoreBlockEntity otherCore = ForwardGameTests.poweredCore(helper, new BlockPos(13, 2, 13), stranger);
        ForwardGameTests.connectGlasses(stranger, otherCore);
        ImtRedstone.handleAction(stranger, RelayActionPayload.switchNamed(name, ImtRedstone.Op.ON));
        ImtRedstone.handleAction(stranger, RelayActionPayload.switchOne(DeviceKey.of(entry(helper, pos)), "", ImtRedstone.Op.ON));
        check(!on(helper, pos), "Een vreemde schakelde een relais van een ander netwerk met zijn bril");

        // De eigenaar met zijn bril op zijn kern: wel.
        ForwardGameTests.connectGlasses(owner, core);
        ImtRedstone.handleAction(owner, RelayActionPayload.switchNamed(name, ImtRedstone.Op.ON));
        check(on(helper, pos), "De eigenaar kon zijn eigen relais niet schakelen");
        ImtRedstone.handleAction(owner, RelayActionPayload.switchNamed(name, ImtRedstone.Op.OFF));
        // Kent de vreemde het wachtwoord van jouw kern en verbindt hij zijn bril ermee, dan hoort hij bij jouw netwerk.
        ForwardGameTests.connectGlasses(stranger, core);
        ImtRedstone.handleAction(stranger, RelayActionPayload.switchNamed(name, ImtRedstone.Op.ON));
        check(on(helper, pos), "Wie zijn bril met jouw kern verbond (het wachtwoord kent), kon het relais niet schakelen");

        // Een oud relais zonder eigenaar: wie het als eerste opent, is de eigenaar.
        BlockPos old = new BlockPos(7, 2, 3);
        helper.setBlock(old, ModBlocks.RELAY.get());
        BlockPos oldAbs = helper.absolutePos(old);
        check(ImtRedstone.relayOwner(level, oldAbs) == null, "Een relais zonder neerzetter heeft toch een eigenaar");
        ImtRedstone.openEditor(stranger, oldAbs);
        check(stranger.getUUID().equals(ImtRedstone.relayOwner(level, oldAbs)), "Wie het oude relais als eerste opende, werd niet de eigenaar");
        ImtRedstone.openEditor(owner, oldAbs);
        check(stranger.getUUID().equals(ImtRedstone.relayOwner(level, oldAbs)), "Daarna kon een ander het oude relais nog overnemen");

        // Een emitter van iemand die niets met de kern te maken heeft, met een oude kopie die naar dit relais wijst: niets.
        ImtRedstone.handleAction(owner, RelayActionPayload.switchNamed(name, ImtRedstone.Op.OFF));
        BlockPos emitterPos = new BlockPos(3, 2, 6);
        helper.setBlock(emitterPos, ModBlocks.RELAY_EMITTER.get());
        RelayEmitterBlockEntity emitter = (RelayEmitterBlockEntity) helper.getBlockEntity(emitterPos);
        CompoundTag saved = emitter.saveWithoutMetadata(level.registryAccess());
        saved.putUUID("Owner", UUID.randomUUID());
        saved.putString("Target", name);
        saved.putString("Mode", RelayEmitterBlockEntity.Mode.FOLLOW.name());
        ListTag targets = new ListTag();
        CompoundTag target = new CompoundTag();
        target.putString("D", level.dimension().location().toString());
        target.putInt("X", abs.getX());
        target.putInt("Y", abs.getY());
        target.putInt("Z", abs.getZ());
        target.putInt("C", -1);
        targets.add(target);
        saved.put("Targets", targets);
        emitter.loadWithComponents(saved, level.registryAccess());
        emitter.signalChanged(level, true);
        check(!on(helper, pos), "De emitter van een vreemde zette het relais aan");
        helper.succeed();
    }

    /**
     * De emitter in de wereld: hij hoort bij het netwerk van de kern van zijn plek (hoofdstuk 158). Een redstoneblok ernaast
     * zet de relais in "base" aan, weghalen weer uit. Een ander mag hem niet omzetten.
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "relays")
    public static void relay_emitter_follows_redstone(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 2, 1));
        SecurityCoreBlockEntity core = ForwardGameTests.poweredCore(helper, new BlockPos(1, 2, 8), owner);
        BlockPos door = relay(helper, owner, core, new BlockPos(2, 2, 3), "deur1", "security room");
        groups(owner, core, "grp_new", "name", "base", "parent", "");
        groups(owner, core, "grp_parent", "group", "security room", "parent", "base");
        com.senne.imttech.logic.LogicDevices.refresh(helper.getLevel(), core);
        BlockPos emitterPos = new BlockPos(7, 2, 3);
        helper.setBlock(emitterPos, ModBlocks.RELAY_EMITTER.get());
        RelayEmitterBlockEntity emitter = (RelayEmitterBlockEntity) helper.getBlockEntity(emitterPos);
        emitter.setOwner(owner);
        RelayEmitters.handleSave(owner, new EmitterSavePayload(helper.absolutePos(emitterPos), "base",
                RelayEmitterBlockEntity.Mode.FOLLOW.ordinal()));
        check(emitter.target().equals("base") && emitter.targets().size() == 1,
                "De emitter vond niet het ene relais in 'base' (" + emitter.targets().size() + ")");

        // Iemand anders mag hem niet omzetten.
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(7, 2, 5), "relay-stranger");
        RelayEmitters.handleSave(stranger, new EmitterSavePayload(helper.absolutePos(emitterPos), "garden", 0));
        check(emitter.target().equals("base"), "Een andere speler kon de emitter omzetten");

        helper.setBlock(emitterPos.east(), Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenWaitUntil(() -> check(on(helper, door), "Redstone in de emitter, maar het relais ging niet aan"))
                .thenExecute(() -> helper.setBlock(emitterPos.east(), Blocks.AIR))
                .thenWaitUntil(() -> check(!on(helper, door), "Redstone weg, maar het relais bleef aan (Follow)"))
                .thenSucceed();
    }

    /**
     * Toggle en Pulse, en: de emitter werkt ook als zijn eigenaar offline is (hij hoort bij het netwerk van de kern, en
     * onthoudt zelf waar de relais staan).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "relays")
    public static void relay_emitter_toggle_pulse_offline(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 2, 1));
        SecurityCoreBlockEntity core = ForwardGameTests.poweredCore(helper, new BlockPos(1, 2, 8), owner);
        BlockPos door = relay(helper, owner, core, new BlockPos(2, 2, 3), "deur1", "base");
        com.senne.imttech.logic.LogicDevices.refresh(level, core);
        BlockPos emitterPos = new BlockPos(7, 2, 3);
        helper.setBlock(emitterPos, ModBlocks.RELAY_EMITTER.get());
        RelayEmitterBlockEntity emitter = (RelayEmitterBlockEntity) helper.getBlockEntity(emitterPos);
        emitter.setOwner(owner);
        emitter.configure(owner, "deur1", RelayEmitterBlockEntity.Mode.TOGGLE);

        // Toggle: elke keer dat de redstone aangaat, omschakelen; uitgaan doet niets.
        emitter.signalChanged(level, true);
        check(on(helper, door), "Toggle: het relais ging niet aan");
        emitter.signalChanged(level, false);
        check(on(helper, door), "Toggle: redstone uit zette het relais ook uit");
        emitter.signalChanged(level, true);
        check(!on(helper, door), "Toggle: de tweede keer ging het relais niet uit");

        // Offline: de eigenaar verlaat de server, de emitter staat op Pulse. Hij hoort bij het netwerk van de kern.
        CompoundTag saved = emitter.saveWithoutMetadata(level.registryAccess());
        saved.putString("Mode", RelayEmitterBlockEntity.Mode.PULSE.name());
        emitter.loadWithComponents(saved, level.registryAccess());
        level.getServer().getPlayerList().remove(owner);
        check(level.getServer().getPlayerList().getPlayer(owner.getUUID()) == null, "De eigenaar is nog online");
        emitter.signalChanged(level, true);
        check(on(helper, door), "Offline: de emitter gaf geen puls");
        helper.startSequence()
                .thenExecuteAfter(Math.round(ImtConfig.Relays.PULSE_TICKS) + 2,
                        () -> check(!on(helper, door), "De puls ging niet vanzelf weer uit"))
                .thenSucceed();
    }
}
