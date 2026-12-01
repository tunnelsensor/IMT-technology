package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.body.BodyMenu;
import com.senne.imttech.body.PlayerBodies;
import com.senne.imttech.body.PlayerBodyEntity;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.crystal.Blood;
import com.senne.imttech.crystal.CrystalCradleBlockEntity;
import com.senne.imttech.crystal.CrystalCradleBlockEntity.Phase;
import com.senne.imttech.crystal.CrystalRegistry;
import com.senne.imttech.crystal.FocusLaserBlock;
import com.senne.imttech.crystal.SoulCrystalItem;
import com.senne.imttech.crystal.SoulLink;
import com.senne.imttech.crystal.StolenChest;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.BaseTrust;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.os.SecurityOs;
import com.senne.imttech.shield.LaserEmitterBlockEntity;
import com.senne.imttech.station.ChargerBlockEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor hoofdstuk 164, de e-chest hack (jouw wens: "je moet naar de end om een crystal te halen ... een setup met langs
 * elke kant een laser in de crystal gericht, als je dan een bloed druppel (dit krijg je door een speler te killen en het uit
 * de body te halen) in het crystal gooit krijg je access naar die speler voor 10 sec, als je dan een e-chest opent is dat
 * niet meer de jouwe maar die van die speler").
 *
 * Ze staan in de bestaande batches "bodies" en "security", zodat de volgorde van de batches niet verandert.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class CrystalGameTests {
    private CrystalGameTests() {}

    private static final String ARENA = "empty";
    /** Een testspeler is de eerste 60 ticks onkwetsbaar (zoals elke speler die net in de wereld komt). */
    private static final int SPAWN_INVULNERABLE_TICKS = 70;
    /** De cradle van elke test staat midden in de arena, op de vloer. */
    private static final BlockPos CENTER = new BlockPos(12, 2, 12);
    /** Zoveel kost één Focus Laser per tick in deze tests (een volle generator van 50 000 gaat dan de hele test mee). */
    private static final float TEST_LASER_COST = 20.0f;
    /** Een blok glas schuin boven de cradle: daar ziet de ontploffing het zeker (de cradle zelf houdt hem niet tegen). */
    private static final BlockPos GLASS = CENTER.offset(1, 1, 0);

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static ServerPlayer player(GameTestHelper helper, String name, BlockPos at) {
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, at, name);
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        return player;
    }

    /**
     * De machine: een cradle op {@link #CENTER} met {@code lasers} Focus Lasers eromheen (twee blokken ver, lens naar de
     * cradle), elk met een volle warmtegenerator erachter. In de tests kost een laser bijna niets, zodat één generator de hele
     * test meegaat; wat hij echt kost, meet crystal_machine_needs_four_powered_lasers zelf na.
     */
    private static CrystalCradleBlockEntity machine(GameTestHelper helper, int lasers) {
        // Alleen deze tests lezen dit getal; het blijft zo tot de testserver stopt (in het spel is het 100 per laser).
        ImtConfig.Power.FOCUS_LASER = TEST_LASER_COST;
        helper.setBlock(CENTER, CrystalRegistry.CRYSTAL_CRADLE.get());
        for (int side = 0; side < lasers; side++) {
            laser(helper, side, true);
        }
        return (CrystalCradleBlockEntity) helper.getBlockEntity(CENTER);
    }

    private static BlockPos laserPos(int side) {
        return CENTER.relative(CrystalCradleBlockEntity.SIDES[side], 2);
    }

    private static BlockPos generatorPos(int side) {
        return CENTER.relative(CrystalCradleBlockEntity.SIDES[side], 3);
    }

    private static void laser(GameTestHelper helper, int side, boolean power) {
        Direction direction = CrystalCradleBlockEntity.SIDES[side];
        helper.setBlock(laserPos(side), CrystalRegistry.FOCUS_LASER.get().defaultBlockState()
                .setValue(FocusLaserBlock.FACING, direction.getOpposite()));
        if (power) {
            helper.setBlock(generatorPos(side), ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(generatorPos(side))).fill(50_000);
        }
    }

    private static int generatorEnergy(GameTestHelper helper, int side) {
        return ((ChargerBlockEntity) helper.getBlockEntity(generatorPos(side))).energy();
    }

    /** De machine met een kristal erin, aan, en meteen helemaal geladen (alsof de laadtijd om is). */
    private static CrystalCradleBlockEntity readyMachine(GameTestHelper helper, ServerPlayer by) {
        CrystalCradleBlockEntity cradle = machine(helper, 4);
        cradle.insertCrystal(by, new ItemStack(CrystalRegistry.SOUL_CRYSTAL.get()));
        cradle.toggle(by);
        return cradle;
    }

    // ================================================================ Het bloed

    /**
     * Jouw woorden: "een bloed druppel (dit krijg je door een speler te killen en het uit de body te halen)". Wie door een
     * andere speler gedood wordt, laat een lichaam met een bloeddruppel achter; wie op een andere manier doodgaat niet. Het
     * bloedvakje in het scherm van het lichaam toont de druppel; hem eruit halen duurt BLOOD_SECONDS, en daarna heb je één
     * Blood Drop met het nummer en de naam van die speler. Een tweede keer zit er niets meer in.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "bodies")
    public static void killed_player_leaves_a_blood_drop(GameTestHelper helper) {
        var keep = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        ServerPlayer victim = player(helper, "blood-victim", new BlockPos(4, 2, 4));
        ServerPlayer killer = player(helper, "blood-killer", new BlockPos(5, 2, 4));
        ServerPlayer clumsy = player(helper, "blood-clumsy", new BlockPos(16, 2, 16));
        victim.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        clumsy.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        helper.runAfterDelay(SPAWN_INVULNERABLE_TICKS, () -> {
            boolean kept = keep.get();
            keep.set(false, helper.getLevel().getServer());
            try {
                killedBy(victim, killer);
                clumsy.hurt(clumsy.damageSources().fellOutOfWorld(), 1000);
            } finally {
                keep.set(kept, helper.getLevel().getServer());
            }
            check(!victim.isAlive() && !clumsy.isAlive(), "De spelers gingen niet dood");
            PlayerBodyEntity body = body(helper, victim);
            PlayerBodyEntity other = body(helper, clumsy);
            check(body != null && other != null, "Er ligt geen lichaam");
            check(body.hasBlood(), "In het lichaam van een speler die door een speler gedood is, zit geen bloed");
            check(!other.hasBlood(), "In het lichaam van een speler die zelf doodviel, zit toch bloed");
            check(!PlayerBodies.takeBlood(killer, other), "Je kon bloed halen uit een lichaam zonder bloed");
            // Het scherm: het bloedvakje toont de druppel van het slachtoffer, en je pakt hem er niet zomaar uit.
            BodyMenu.open(killer, body);
            check(killer.containerMenu instanceof BodyMenu, "Het lichaam ging niet open");
            BodyMenu menu = (BodyMenu) killer.containerMenu;
            Blood shown = Blood.of(menu.bloodSlot().getItem());
            check(shown != null && shown.id().equals(victim.getUUID()), "Het bloedvakje toont de druppel van het slachtoffer niet");
            check(!menu.bloodSlot().mayPickup(killer), "Je kon de druppel zomaar uit het vakje pakken (zonder 3 s)");
            check(PlayerBodies.takeBloodFromScreen(killer), "Een klik op het bloedvakje deed niets");
            check(!(killer.containerMenu instanceof BodyMenu), "Het scherm bleef open tijdens het bloed afnemen");
            check(killer.getInventory().countItem(CrystalRegistry.BLOOD_DROP.get()) == 0, "Je had het bloed meteen (zonder 3 s)");
            int ticks = Math.round(ImtConfig.Crystal.BLOOD_SECONDS * 20);
            helper.runAfterDelay(ticks + 5, () -> {
                ItemStack drop = ItemStack.EMPTY;
                for (ItemStack stack : killer.getInventory().items) {
                    if (Blood.isDrop(stack)) {
                        drop = stack;
                    }
                }
                Blood blood = Blood.of(drop);
                check(blood != null, "Na " + ticks + " ticks stilstaan heb je geen Blood Drop");
                check(blood.id().equals(victim.getUUID()) && blood.name().equals("blood-victim"),
                        "De Blood Drop is niet van het slachtoffer: " + blood);
                check(drop.getCount() == 1, "Je kreeg " + drop.getCount() + " druppels in plaats van één");
                check(!body.hasBlood(), "Het bloed zit nog in het lichaam");
                check(!PlayerBodies.takeBlood(killer, body), "Je kon een tweede druppel uit hetzelfde lichaam halen");
                body.discard();
                other.discard();
                helper.getLevel().getServer().getPlayerList().remove(victim);
                helper.getLevel().getServer().getPlayerList().remove(clumsy);
                helper.succeed();
            });
        });
    }

    /**
     * Met keepInventory ligt er normaal geen lichaam. Wie door een speler gedood wordt, laat er toch een achter, met alleen het
     * bloed erin (hij houdt zijn spullen). Dat lege lichaam blijft liggen zolang het bloed erin zit; is het bloed eruit, dan
     * verdwijnt het.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "bodies")
    public static void blood_only_body_with_keep_inventory(GameTestHelper helper) {
        var keep = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        ServerPlayer victim = player(helper, "keep-victim", new BlockPos(4, 2, 4));
        ServerPlayer killer = player(helper, "keep-killer", new BlockPos(5, 2, 4));
        victim.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        helper.runAfterDelay(SPAWN_INVULNERABLE_TICKS, () -> {
            boolean kept = keep.get();
            keep.set(true, helper.getLevel().getServer());
            try {
                killedBy(victim, killer);
            } finally {
                keep.set(kept, helper.getLevel().getServer());
            }
            check(!victim.isAlive(), "De speler ging niet dood");
            PlayerBodyEntity body = body(helper, victim);
            check(body != null && body.hasBlood(), "Met keepInventory liet een gedode speler geen lichaam met bloed achter");
            check(body.isEmpty(), "Met keepInventory zitten zijn spullen toch in het lichaam");
            check(victim.getInventory().getItem(0).is(Items.IRON_SWORD), "Met keepInventory is hij zijn zwaard kwijt");
            helper.runAfterDelay(40, () -> {
                check(!body.isRemoved(), "Het lichaam met alleen bloed verdween meteen (het is leeg, maar het bloed zit er nog in)");
                body.setBlood(false);
                helper.runAfterDelay(5, () -> {
                    check(body.isRemoved(), "Het lege lichaam bleef liggen nadat het bloed eruit was");
                    helper.getLevel().getServer().getPlayerList().remove(victim);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * {@code killer} doodt {@code victim}. De testserver heeft PvP uit, dus een klap van de ene testspeler op de andere doet
     * niets; daarom zoals in het spel na een klap of een schot: Minecraft onthoudt wie je het laatst raakte (zo staat er
     * "was slain by" in de chat), en de laatste schade komt van iets anders. Dat is ook de weg van een laserschot, een
     * torentje van een speler of iemand die in lava geduwd werd. (Het algemene PvP-getal omzetten zou de tests ernaast raken.)
     */
    private static void killedBy(ServerPlayer victim, ServerPlayer killer) {
        victim.setLastHurtByPlayer(killer);
        victim.invulnerableTime = 0;
        victim.hurt(victim.damageSources().generic(), 1000);
    }

    private static PlayerBodyEntity body(GameTestHelper helper, ServerPlayer of) {
        for (PlayerBodyEntity body : helper.getLevel().getEntitiesOfClass(PlayerBodyEntity.class, of.getBoundingBox().inflate(4))) {
            if (of.getUUID().equals(body.owner())) {
                return body;
            }
        }
        return null;
    }

    // ================================================================ De machine

    /**
     * "Een setup met langs elke kant een laser in de crystal gericht": met drie lasers laadt het kristal niet. Met de vierde
     * (lens naar de cradle, op stroom) laadt het in CHARGE_SECONDS; de lasers branden en betalen elk FOCUS_LASER per tick. Een
     * laser die de verkeerde kant op kijkt, telt niet. Uit: de lasers gaan uit, en je haalt het kristal er weer uit.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "security")
    public static void crystal_machine_needs_four_powered_lasers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "crystal-builder", new BlockPos(10, 2, 10));
        CrystalCradleBlockEntity cradle = machine(helper, 3);
        // De vierde laser staat er, maar kijkt van de cradle weg.
        helper.setBlock(laserPos(3), CrystalRegistry.FOCUS_LASER.get().defaultBlockState()
                .setValue(FocusLaserBlock.FACING, CrystalCradleBlockEntity.SIDES[3]));
        cradle.toggle(player);
        check(!cradle.isOn(), "De machine ging aan zonder kristal");
        ItemStack crystal = new ItemStack(CrystalRegistry.SOUL_CRYSTAL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, crystal);
        cradle.insertCrystal(player, crystal);
        check(cradle.hasCrystal() && player.getMainHandItem().isEmpty(), "Het kristal ging niet uit je hand in de cradle");
        cradle.toggle(player);
        check(cradle.isOn() && cradle.phase() == Phase.CHARGING, "De machine ging niet aan");
        int before = generatorEnergy(helper, 0);
        helper.runAfterDelay(20, () -> {
            check(cradle.progress() == 0 && !cradle.beams(), "Met drie goede lasers laadt het kristal toch");
            check(generatorEnergy(helper, 0) == before, "De lasers betaalden terwijl de machine niet kon werken");
            check(!level.getBlockState(helper.absolutePos(laserPos(0))).getValue(FocusLaserBlock.LIT), "Een laser brandt terwijl de machine niet werkt");
            // Nu de vierde goed.
            laser(helper, 3, true);
            int start = generatorEnergy(helper, 0);
            helper.runAfterDelay(20, () -> {
                check(cradle.beams() && cradle.progress() >= 15, "Met vier lasers laadt het kristal niet: " + cradle.progress());
                check(level.getBlockState(helper.absolutePos(laserPos(2))).getValue(FocusLaserBlock.LIT), "De lasers branden niet");
                int used = start - generatorEnergy(helper, 0);
                int expected = Math.round(ImtConfig.Power.FOCUS_LASER) * 20;
                check(Math.abs(used - expected) <= Math.round(ImtConfig.Power.FOCUS_LASER) * 2,
                        "Eén laser gebruikte " + used + " stroom in 20 ticks, niet " + expected);
                check(cradle.comparator() >= 1 && cradle.comparator() <= 13, "De comparator leest " + cradle.comparator() + " tijdens het laden");
                // Bloed erin terwijl hij nog laadt: dat gaat niet.
                ItemStack drop = Blood.drop(UUID.randomUUID(), "someone");
                cradle.insertBlood(player, drop);
                check(drop.getCount() == 1 && cradle.phase() == Phase.CHARGING, "Het kristal nam bloed aan terwijl het nog laadde");
                helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks(), () -> {
                    check(cradle.phase() == Phase.READY && cradle.comparator() == 14, "Na de laadtijd is het kristal niet geladen: " + cradle.phase());
                    // Een druppel van niemand (uit het creative-menu) doet niets.
                    ItemStack blank = new ItemStack(CrystalRegistry.BLOOD_DROP.get());
                    cradle.insertBlood(player, blank);
                    check(blank.getCount() == 1 && cradle.phase() == Phase.READY, "Het kristal nam een druppel van niemand aan");
                    // Eén laser weg: de lading loopt terug.
                    helper.setBlock(laserPos(1), Blocks.AIR);
                    helper.runAfterDelay(10, () -> {
                        check(cradle.phase() == Phase.CHARGING && cradle.progress() == 0 && !cradle.beams(),
                                "Zonder de vierde laser bleef het kristal geladen");
                        check(cradle.crystalFull(), "Een laser weg en het kristal verloor zijn stroom (die blijft erin)");
                        cradle.takeCrystal(player);
                        check(cradle.hasCrystal(), "Je kon het kristal eruit halen terwijl de machine aan stond");
                        cradle.toggle(player);
                        check(!cradle.isOn() && cradle.phase() == Phase.IDLE && cradle.hasCrystal(),
                                "Uitzetten tijdens het laden hoort niets te kosten");
                        check(!level.getBlockState(helper.absolutePos(laserPos(0))).getValue(FocusLaserBlock.LIT), "De lasers bleven branden na het uitzetten");
                        cradle.takeCrystal(player);
                        check(!cradle.hasCrystal() && player.getInventory().countItem(CrystalRegistry.SOUL_CRYSTAL.get()) == 1,
                                "Het kristal kwam niet terug in je inventaris");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Jouw antwoord van 1 december: na een overname "is zijn kracht weg, je moet het rechargen met 1MFE". Een kristal dat niet
     * vol is, laadt op met de stroom die de vier lasers betalen; pas als het vol is, richten de lasers zich en is het geladen.
     * De stroom zit in het kristal zelf: uit de cradle gehaald, blijft hij erin.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "security")
    public static void empty_crystal_recharges_on_the_lasers(GameTestHelper helper) {
        ServerPlayer player = player(helper, "recharge-player", new BlockPos(10, 2, 10));
        CrystalCradleBlockEntity cradle = machine(helper, 4);
        int fill = CrystalCradleBlockEntity.fillPerTick();
        int ticks = 30;
        ItemStack crystal = new ItemStack(CrystalRegistry.SOUL_CRYSTAL.get());
        check(SoulCrystalItem.isFull(crystal) && SoulCrystalItem.capacity() == Math.round(ImtConfig.Crystal.CRYSTAL_POWER),
                "Een nieuw kristal is niet vol");
        SoulCrystalItem.setEnergy(crystal, SoulCrystalItem.capacity() - fill * ticks);
        cradle.insertCrystal(player, crystal);
        cradle.toggle(player);
        int before = generatorEnergy(helper, 0);
        helper.runAfterDelay(ticks / 2, () -> {
            check(cradle.phase() == Phase.CHARGING && !cradle.crystalFull() && cradle.progress() == 0,
                    "Een kristal dat niet vol is, richtte de lasers al: " + cradle.phase() + " " + cradle.progress());
            check(SoulCrystalItem.energy(cradle.crystal()) > SoulCrystalItem.capacity() - fill * ticks,
                    "Het kristal laadde niet op");
            check(generatorEnergy(helper, 0) < before, "Het opladen kostte de lasers geen stroom");
            helper.runAfterDelay(ticks / 2 + 5, () -> {
                check(cradle.crystalFull(), "Na " + ticks + " ticks is het kristal niet vol: " + SoulCrystalItem.energy(cradle.crystal()));
                // Uit en eruit: de stroom blijft in het kristal.
                cradle.toggle(player);
                cradle.takeCrystal(player);
                ItemStack out = ItemStack.EMPTY;
                for (ItemStack stack : player.getInventory().items) {
                    if (stack.is(CrystalRegistry.SOUL_CRYSTAL.get())) {
                        out = stack;
                    }
                }
                check(SoulCrystalItem.isFull(out), "Het kristal verloor zijn stroom toen het uit de cradle kwam");
                cradle.insertCrystal(player, out);
                cradle.toggle(player);
                helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks() + 3, () -> {
                    check(cradle.phase() == Phase.READY, "Een vol kristal is na het richten niet geladen: " + cradle.phase());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Een stabiel kristal: het bloed erin (gegooid, zoals jij schreef: "in het crystal gooit"), en na BUILD_SECONDS ben je
     * die speler. Een ender chest die je dan aanklikt is de zijne: wat je eruit haalt is bij hem weg, en hij merkt niets.
     * Elke seconde kost het je LINK_DAMAGE. Na LINK_SECONDS is het voorbij: de kist gaat dicht, de machine gaat uit, en het
     * kristal is nog heel.
     */
    @GameTest(template = ARENA, timeoutTicks = 600, batch = "security")
    public static void stable_crystal_links_and_opens_their_ender_chest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer hacker = player(helper, "link-hacker", new BlockPos(11, 2, 10));
        ServerPlayer target = player(helper, "link-target", new BlockPos(20, 2, 20));
        target.getEnderChestInventory().setItem(0, new ItemStack(Items.DIAMOND, 12));
        hacker.getEnderChestInventory().setItem(0, new ItemStack(Items.DIRT, 3));
        BlockPos chestPos = new BlockPos(10, 2, 10);
        helper.setBlock(chestPos, Blocks.ENDER_CHEST);
        CrystalCradleBlockEntity cradle = readyMachine(helper, hacker);
        helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks() + 5, () -> {
            check(cradle.phase() == Phase.READY, "Het kristal is niet geladen: " + cradle.phase());
            // Gooien: een Blood Drop van de speler, vlak boven de schaal.
            Vec3 above = Vec3.atCenterOf(helper.absolutePos(CENTER)).add(0, 0.4, 0);
            ItemEntity thrown = new ItemEntity(level, above.x, above.y, above.z, Blood.drop(target.getUUID(), "link-target"));
            thrown.setThrower(hacker);
            thrown.setPickUpDelay(200);
            level.addFreshEntity(thrown);
            helper.runAfterDelay(3, () -> {
                check(cradle.phase() == Phase.BUILDING && thrown.isRemoved(), "Het kristal nam de gegooide druppel niet aan: " + cradle.phase());
                cradle.forceFate(false, 0);
                check(SoulLink.of(hacker) == null, "De overname begon al voor de opbouw klaar was");
                helper.runAfterDelay(CrystalCradleBlockEntity.buildTicks() + 2, () -> {
                    SoulLink.Link link = SoulLink.of(hacker);
                    check(cradle.phase() == Phase.LINKED && link != null && link.target().equals(target.getUUID()),
                            "Na de opbouw loopt er geen overname: " + cradle.phase());
                    check(SoulLink.is(hacker, target.getUUID()) && SoulLink.is(hacker, hacker.getUUID())
                            && !SoulLink.is(target, hacker.getUUID()), "SoulLink.is klopt niet");
                    // De ender chest, met een echte klik (zoals in het spel).
                    BlockPos chest = helper.absolutePos(chestPos);
                    hacker.gameMode.useItemOn(hacker, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false));
                    check(hacker.containerMenu instanceof ChestMenu && StolenChest.isViewing(hacker), "De ender chest ging niet open als de kist van de ander");
                    ChestMenu menu = (ChestMenu) hacker.containerMenu;
                    check(menu.getSlot(0).getItem().is(Items.DIAMOND) && menu.getSlot(0).getItem().getCount() == 12,
                            "In de kist liggen niet de diamanten van de ander maar: " + menu.getSlot(0).getItem());
                    menu.clicked(0, 0, ClickType.QUICK_MOVE, hacker);
                    check(hacker.getInventory().countItem(Items.DIAMOND) == 12, "De diamanten kwamen niet in je inventaris");
                    check(target.getEnderChestInventory().getItem(0).isEmpty(), "De diamanten liggen nog in de kist van de ander");
                    check(hacker.getEnderChestInventory().getItem(0).is(Items.DIRT), "Je eigen kist veranderde");
                    float health = hacker.getHealth();
                    helper.runAfterDelay(25, () -> {
                        // Een hartje marge: met een volle maag geneest een speler al na een halve seconde weer een beetje.
                        check(hacker.getHealth() <= health - ImtConfig.Crystal.LINK_DAMAGE + 1.01f,
                                "De overname kostte geen levens: " + health + " -> " + hacker.getHealth());
                        check(hacker.isAlive(), "De hacker ging na één seconde al dood");
                        hacker.setHealth(hacker.getMaxHealth());
                        int rest = Math.round(ImtConfig.Crystal.LINK_SECONDS * 20);
                        helper.runAfterDelay(rest, () -> {
                            check(SoulLink.of(hacker) == null, "Na LINK_SECONDS loopt de overname nog");
                            check(!(hacker.containerMenu instanceof ChestMenu) && !StolenChest.isViewing(hacker), "De kist van de ander bleef open na de overname");
                            check(!cradle.isOn() && cradle.phase() == Phase.IDLE, "De machine ging niet uit na de overname");
                            check(cradle.hasCrystal(), "Het kristal is kapot na een overname die goed afliep");
                            check(SoulCrystalItem.energy(cradle.crystal()) == 0,
                                    "Na de overname zit er nog stroom in het kristal (jouw antwoord: zijn kracht is weg)");
                            check(hacker.isAlive(), "Met volle levens overleef je de hele overname niet");
                            cradle.toggle(hacker);
                            check(cradle.isOn() && cradle.phase() == Phase.CHARGING && !cradle.crystalFull(),
                                    "Een leeg kristal moet eerst opladen");
                            // Zonder overname is een ender chest weer gewoon je eigen kist.
                            hacker.gameMode.useItemOn(hacker, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                                    new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false));
                            check(hacker.containerMenu instanceof ChestMenu own && own.getSlot(0).getItem().is(Items.DIRT),
                                    "Na de overname opent een ender chest niet je eigen kist");
                            hacker.closeContainer();
                            helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks() + 5, () -> {
                                check(cradle.phase() == Phase.CHARGING && !cradle.crystalFull()
                                                && SoulCrystalItem.energy(cradle.crystal()) > 0,
                                        "Een leeg kristal was meteen weer geladen, of laadde niet op: " + cradle.phase() + " "
                                                + SoulCrystalItem.energy(cradle.crystal()));
                                helper.getLevel().getServer().getPlayerList().remove(target);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * Jouw antwoord: "het kristal ontploft met 70% kans", en jouw woorden: "als er iets fout gaat kun je annuleren door de
     * machine uit te zetten en dan gebeurt er niets maar is het crystal wel kapot en heb je een nieuwe nodig". Een kristal
     * dat onstabiel wordt en met rust gelaten wordt, ontploft na UNSTABLE_SECONDS: het kristal is weg, het glas ernaast ook,
     * maar de cradle en de lasers staan er nog. Er begint geen overname.
     */
    @GameTest(template = ARENA, timeoutTicks = 500, batch = "security")
    public static void unstable_crystal_explodes(GameTestHelper helper) {
        ServerPlayer hacker = player(helper, "boom-hacker", new BlockPos(20, 2, 20));
        CrystalCradleBlockEntity cradle = readyMachine(helper, hacker);
        BlockPos glass = GLASS;
        helper.setBlock(glass, Blocks.GLASS);
        float power = ImtConfig.Crystal.EXPLOSION_POWER;
        helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks() + 5, () -> {
            check(cradle.phase() == Phase.READY, "Het kristal is niet geladen: " + cradle.phase());
            cradle.insertBlood(hacker, Blood.drop(UUID.randomUUID(), "boom-target"));
            check(cradle.phase() == Phase.BUILDING && cradle.critical(), "Het kristal nam het bloed niet aan");
            cradle.forceFate(true, 5);
            helper.runAfterDelay(10, () -> {
                check(cradle.phase() == Phase.UNSTABLE, "Het kristal werd niet onstabiel: " + cradle.phase());
                // Een kleine ontploffing voor de test (de buurtests staan dichtbij); alleen deze tests lezen dit getal.
                ImtConfig.Crystal.EXPLOSION_POWER = 2.0f;
                helper.runAfterDelay(CrystalCradleBlockEntity.unstableTicks() + 2, () -> {
                    ImtConfig.Crystal.EXPLOSION_POWER = power;
                    check(!cradle.hasCrystal() && !cradle.isOn(), "Na de ontploffing ligt het kristal er nog");
                    check(helper.getLevel().getBlockState(helper.absolutePos(glass)).isAir(), "De ontploffing liet het glas ernaast heel");
                    check(helper.getLevel().getBlockState(helper.absolutePos(CENTER)).is(CrystalRegistry.CRYSTAL_CRADLE.get()),
                            "De cradle overleefde zijn eigen ontploffing niet");
                    for (int side = 0; side < 4; side++) {
                        check(helper.getLevel().getBlockState(helper.absolutePos(laserPos(side))).is(CrystalRegistry.FOCUS_LASER.get()),
                                "Een Focus Laser overleefde de ontploffing niet");
                    }
                    check(SoulLink.of(hacker) == null, "Er begon toch een overname");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * De noodstop: zet je de machine uit terwijl het kristal onstabiel is, dan ontploft er niets (het glas ernaast blijft
     * heel), maar het kristal is kapot. Hetzelfde als de stroom wegvalt.
     */
    @GameTest(template = ARENA, timeoutTicks = 500, batch = "security")
    public static void switching_off_saves_you_but_breaks_the_crystal(GameTestHelper helper) {
        ServerPlayer hacker = player(helper, "abort-hacker", new BlockPos(10, 2, 10));
        CrystalCradleBlockEntity cradle = readyMachine(helper, hacker);
        BlockPos glass = GLASS;
        helper.setBlock(glass, Blocks.GLASS);
        helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks() + 5, () -> {
            cradle.insertBlood(hacker, Blood.drop(UUID.randomUUID(), "abort-target"));
            cradle.forceFate(true, 5);
            helper.runAfterDelay(10, () -> {
                check(cradle.phase() == Phase.UNSTABLE, "Het kristal werd niet onstabiel: " + cradle.phase());
                cradle.toggle(hacker);
                check(!cradle.hasCrystal() && !cradle.isOn() && cradle.phase() == Phase.IDLE, "De noodstop liet het kristal heel of de machine aan");
                helper.runAfterDelay(CrystalCradleBlockEntity.unstableTicks() + 5, () -> {
                    check(helper.getLevel().getBlockState(helper.absolutePos(glass)).is(Blocks.GLASS), "Na de noodstop ontplofte het toch");
                    check(SoulLink.of(hacker) == null, "Na de noodstop begon er toch een overname");
                    // Een nieuw kristal, en nu valt de stroom weg met het bloed erin: ook dan is het kristal kapot, zonder knal.
                    cradle.insertCrystal(hacker, new ItemStack(CrystalRegistry.SOUL_CRYSTAL.get()));
                    cradle.toggle(hacker);
                    helper.runAfterDelay(CrystalCradleBlockEntity.chargeTicks() + 5, () -> {
                        cradle.insertBlood(hacker, Blood.drop(UUID.randomUUID(), "abort-target"));
                        cradle.forceFate(false, 0);
                        check(cradle.phase() == Phase.BUILDING, "Het tweede kristal nam het bloed niet aan: " + cradle.phase());
                        helper.setBlock(generatorPos(2), Blocks.AIR);
                        helper.runAfterDelay(5, () -> {
                            check(!cradle.hasCrystal() && cradle.phase() == Phase.IDLE, "Zonder stroom met het bloed erin bleef het kristal heel");
                            check(helper.getLevel().getBlockState(helper.absolutePos(glass)).is(Blocks.GLASS), "Zonder stroom ontplofte het toch");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    // ================================================================ Het End Lab

    /**
     * Het End Lab zoals het in de wereld komt (het bestand end_lab.nbt als arena). Tip van de sessie die hoofdstuk 162 nakeek:
     * de bunker uit zalen had sinds hoofdstuk 51 geen stroom, en geen test zag het, want de tests zetten alleen de bunker in één
     * stuk neer. Daarom hier het echte bestand: de kern heeft stroom (zonder stroom kun je hem sinds hoofdstuk 162 niet
     * hacken), elk torentje kan schieten, de lezer "Lab door" heeft stroom, en in de kluis staat de machine met het kristal
     * erin, met vier lasers die op de stroom van het lab het kristal echt opladen.
     */
    @SuppressWarnings("removal")
    @GameTest(template = "end_lab", timeoutTicks = 600, batch = "tower_power")
    public static void end_lab_has_power_and_a_crystal(GameTestHelper helper) {
        helper.runAfterDelay(80, () -> {
            ServerLevel level = helper.getLevel();
            java.util.List<BlockPos> cores = new java.util.ArrayList<>();
            java.util.List<BlockPos> turrets = new java.util.ArrayList<>();
            java.util.List<BlockPos> lasers = new java.util.ArrayList<>();
            java.util.List<BlockPos> readers = new java.util.ArrayList<>();
            java.util.List<BlockPos> cradles = new java.util.ArrayList<>();
            int emitters = 0;
            int chests = 0;
            int generators = 0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = 0; x < 34; x++) {
                for (int z = 0; z < 46; z++) {
                    for (int y = 0; y < 12; y++) {
                        var state = helper.getBlockState(pos.set(x, y, z));
                        if (state.is(ModBlocks.SECURITY_CORE.get())) {
                            cores.add(pos.immutable());
                        } else if (state.is(ModBlocks.SECURITY_TURRET.get())) {
                            turrets.add(pos.immutable());
                        } else if (state.is(CrystalRegistry.FOCUS_LASER.get())) {
                            lasers.add(pos.immutable());
                        } else if (state.is(ModBlocks.KEYCARD_READER.get())) {
                            readers.add(pos.immutable());
                        } else if (state.is(CrystalRegistry.CRYSTAL_CRADLE.get())) {
                            cradles.add(pos.immutable());
                        } else if (state.is(ModBlocks.LASER_EMITTER.get())) {
                            emitters++;
                        } else if (state.is(Blocks.ENDER_CHEST)) {
                            chests++;
                        } else if (state.is(ModBlocks.HEAT_GENERATOR.get())) {
                            generators++;
                        }
                    }
                }
            }
            check(cores.size() == 1 && cradles.size() == 1 && lasers.size() == 4 && readers.size() == 1,
                    "Het lab is niet compleet: " + cores.size() + " kern(en), " + cradles.size() + " cradle(s), " + lasers.size()
                            + " Focus Lasers, " + readers.size() + " lezer(s)");
            check(turrets.size() == 9 && emitters == 42 && chests == 2 && generators == 4, "Het lab heeft " + turrets.size()
                    + " torentjes, " + emitters + " zenders, " + chests + " ender chests en " + generators + " generatoren");
            SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(cores.getFirst());
            check(core.isOnline(), "De kern van het lab heeft geen stroom: zo kan niemand hem hacken");
            java.util.List<BlockPos> dark = turrets.stream().filter(p -> com.senne.imttech.energy.PowerGrid.available(level,
                    helper.absolutePos(p)) < ImtConfig.Power.TURRET_LASER_SHOT).toList();
            check(dark.isEmpty(), "Deze torentjes van het lab hebben geen stroom: " + dark);
            check(com.senne.imttech.energy.PowerGrid.available(level, helper.absolutePos(readers.getFirst())) > 0,
                    "De lezer \"Lab door\" heeft geen stroom");
            check(helper.getBlockEntity(readers.getFirst()) instanceof com.senne.imttech.logic.InputDeviceBlockEntity reader
                    && "Lab door".equals(reader.name()), "De lezer van het lab heet niet \"Lab door\"");
            for (BlockPos laser : lasers) {
                check(com.senne.imttech.energy.PowerGrid.available(level, helper.absolutePos(laser)) > 0,
                        "Een Focus Laser in de kluis heeft geen stroom: " + laser);
            }
            CrystalCradleBlockEntity cradle = (CrystalCradleBlockEntity) helper.getBlockEntity(cradles.getFirst());
            check(cradle.hasCrystal() && cradle.crystal().is(CrystalRegistry.SOUL_CRYSTAL.get()), "In de machine van het lab ligt geen Soul Crystal");
            // De machine aan, op de stroom van het lab: het kristal laadt op.
            cradle.toggle(helper.makeMockServerPlayerInLevel());
            check(cradle.isOn(), "De machine van het lab ging niet aan");
            helper.succeedWhen(() -> check(cradle.phase() == Phase.READY,
                    "Het kristal in het lab laadt niet op (stroom voor de lasers?): " + cradle.phase() + " " + cradle.progress()));
        });
    }

    // ================================================================ De overname en de rest van de mod

    /**
     * Jouw antwoord: "de overname geldt voor alles dat aan die speler hangt (de e-chest, de security core, en de rest)". Een
     * vreemde is voor de kern van een ander een indringer; met een Soul Link is hij een vriend, gaat de desktop voor hem open
     * als voor de eigenaar, en mag hij de apparaten van de ander instellen. Stopt de overname, dan gaat de desktop dicht en
     * is hij weer een vreemde.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void soul_link_counts_as_the_owner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = player(helper, "linked-owner", new BlockPos(3, 3, 3));
        ServerPlayer hacker = player(helper, "linked-hacker", new BlockPos(3, 3, 5));
        BlockPos pos = new BlockPos(2, 3, 2);
        BlockPos abs = helper.absolutePos(pos);
        helper.setBlock(pos, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(pos);
        core.setOwner(owner);
        core.ensureSystem(level);
        ImtTechGameTests.powerTurret(helper, pos.below());
        core.powerTick(level);
        check(core.isOnline(), "De kern heeft geen stroom (de test klopt niet meer)");
        // Een laserzender van de eigenaar.
        BlockPos emitterPos = new BlockPos(5, 3, 2);
        helper.setBlock(emitterPos, ModBlocks.LASER_EMITTER.get());
        LaserEmitterBlockEntity emitter = (LaserEmitterBlockEntity) helper.getBlockEntity(emitterPos);
        emitter.setOwner(owner);

        check(!SecurityCores.isFriend(level, core, hacker), "Een vreemde is zonder overname al een vriend van de kern");
        SecurityOs.open(hacker, abs);
        check(!SecurityOs.hasDesktop(hacker), "De desktop ging open voor een vreemde");
        check(!BaseTrust.wouldAllow(hacker, emitter), "Een vreemde mag de laserzender van een ander instellen");

        SoulLink.start(hacker, new Blood(owner.getUUID(), "linked-owner"), level, abs);
        check(SecurityCores.isFriend(level, core, hacker), "Met een Soul Link is de hacker geen vriend van de kern");
        check(!SecurityCores.isIntruder(level, core, hacker), "Met een Soul Link schiet de beveiliging nog op de hacker");
        check(BaseTrust.wouldAllow(hacker, emitter), "Met een Soul Link mag de hacker de laserzender niet instellen");
        SecurityOs.open(hacker, abs);
        check(SecurityOs.hasDesktop(hacker), "Met een Soul Link ging de desktop niet open");
        ImtTechGameTests.osAction(hacker, abs, "fs_mkdir", "path", "/home/linked");
        check(core.fs().get("/home/linked") != null, "Met een Soul Link deed de desktop niet wat de eigenaar mag");
        // Jouw antwoord van 1 december: je mag echt alles wat hij mag, ook jezelf in Access zetten (en weer weghalen).
        ImtTechGameTests.osAction(hacker, abs, "trust_add", "name", "linked-hacker");
        check(core.isTrusted(hacker.getUUID()), "Met een Soul Link mocht de hacker niet alles wat de eigenaar mag");
        ImtTechGameTests.osAction(hacker, abs, "trust_remove", "name", "linked-hacker");
        check(!core.isTrusted(hacker.getUUID()), "De hacker kon zichzelf niet uit Access halen (de test klopt niet meer)");
        // Maar alleen op ZIJN kern: de kern van een derde blijft dicht.
        ServerPlayer third = player(helper, "linked-third", new BlockPos(8, 3, 5));
        BlockPos otherPos = new BlockPos(8, 3, 2);
        helper.setBlock(otherPos, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity other = (SecurityCoreBlockEntity) helper.getBlockEntity(otherPos);
        other.setOwner(third);
        other.ensureSystem(level);
        ImtTechGameTests.powerTurret(helper, otherPos.below());
        other.powerTick(level);
        SecurityOs.close(hacker);
        SecurityOs.open(hacker, helper.absolutePos(otherPos));
        check(!SecurityOs.hasDesktop(hacker), "Met een Soul Link ging de kern van een ander (niet die van de eigenaar) open");
        SecurityOs.open(hacker, abs);
        check(SecurityOs.hasDesktop(hacker), "De kern van de eigenaar ging niet meer open");

        check(SoulLink.end(level.getServer(), hacker.getUUID()), "De overname liep niet");
        check(!SecurityOs.hasDesktop(hacker), "De desktop bleef open na de overname");
        check(!SecurityCores.isFriend(level, core, hacker) && !BaseTrust.wouldAllow(hacker, emitter),
                "Na de overname is de hacker nog steeds de eigenaar");
        // De eigenaar zelf merkte er niets van: zijn eigen desktop gaat gewoon open en blijft open.
        SecurityOs.open(owner, abs);
        check(SecurityOs.hasDesktop(owner), "De eigenaar kan zijn eigen desktop niet meer openen");
        SecurityOs.closeAfterLink(owner);
        check(SecurityOs.hasDesktop(owner), "closeAfterLink sloot de desktop van de echte eigenaar");
        SecurityOs.close(owner);
        helper.succeed();
    }

    /**
     * De ender chest van een speler die offline is: uit zijn spelersbestand (world/playerdata/nummer.dat). Wat je eruit
     * haalt, staat meteen niet meer in het bestand; de rest van zijn bestand blijft zoals het was.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security")
    public static void offline_players_ender_chest_comes_from_their_file(GameTestHelper helper) {
        try {
            offlineChest(helper);
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Het spelersbestand van de test lezen of schrijven lukte niet: " + e);
        }
    }

    private static void offlineChest(GameTestHelper helper) throws java.io.IOException {
        ServerLevel level = helper.getLevel();
        ServerPlayer hacker = player(helper, "offline-hacker", new BlockPos(10, 2, 10));
        UUID gone = UUID.randomUUID();
        Path dir = level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR);
        Files.createDirectories(dir);
        Path file = dir.resolve(gone + ".dat");
        // Een spelersbestand zoals Minecraft het schrijft: de kist (met een vakje), en iets anders dat moet blijven staan.
        CompoundTag root = new CompoundTag();
        ListTag ender = new ListTag();
        CompoundTag slot = new CompoundTag();
        slot.putByte("Slot", (byte) 4);
        ender.add(new ItemStack(Items.EMERALD, 9).save(level.registryAccess(), slot));
        root.put("EnderItems", ender);
        root.putInt("XpLevel", 30);
        NbtUtils.addCurrentDataVersion(root);
        NbtIo.writeCompressed(root, file);

        BlockPos chestPos = new BlockPos(10, 2, 11);
        helper.setBlock(chestPos, Blocks.ENDER_CHEST);
        EnderChestBlockEntity chest = (EnderChestBlockEntity) helper.getBlockEntity(chestPos);
        SoulLink.Link link = SoulLink.start(hacker, new Blood(gone, "offline-target"), level, helper.absolutePos(CENTER));
        check(StolenChest.open(hacker, link, chest), "De kist van een speler die offline is ging niet open");
        ChestMenu menu = (ChestMenu) hacker.containerMenu;
        check(menu.getSlot(4).getItem().is(Items.EMERALD) && menu.getSlot(4).getItem().getCount() == 9,
                "In de kist liggen niet de smaragden uit het bestand: " + menu.getSlot(4).getItem());
        menu.clicked(4, 0, ClickType.QUICK_MOVE, hacker);
        check(hacker.getInventory().countItem(Items.EMERALD) == 9, "De smaragden kwamen niet in je inventaris");
        CompoundTag after = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        check(after.getList("EnderItems", 10).isEmpty(), "De smaragden staan nog in het bestand: ze zouden dubbel bestaan");
        check(after.getInt("XpLevel") == 30, "De rest van het spelersbestand ging verloren");
        // Iets erin leggen komt ook in het bestand.
        hacker.getInventory().setItem(8, new ItemStack(Items.COAL, 2));
        menu.clicked(menu.slots.size() - 1, 0, ClickType.QUICK_MOVE, hacker);
        after = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        check(after.getList("EnderItems", 10).size() == 1, "Wat je erin legde, staat niet in het bestand");
        // Wie nooit op de server was, heeft geen bestand: geen kist.
        hacker.closeContainer();
        SoulLink.Link nobody = SoulLink.start(hacker, new Blood(UUID.randomUUID(), "never-here"), level, helper.absolutePos(CENTER));
        check(!StolenChest.open(hacker, nobody, chest), "Er ging een kist open van een speler zonder bestand");
        SoulLink.end(level.getServer(), hacker.getUUID());
        Files.deleteIfExists(file);
        Files.deleteIfExists(dir.resolve(gone + ".dat_old"));
        helper.succeed();
    }
}
