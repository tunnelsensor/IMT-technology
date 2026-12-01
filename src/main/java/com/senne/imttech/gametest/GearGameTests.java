package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.guns.FirearmItem;
import com.senne.imttech.guns.FirearmType;
import com.senne.imttech.guns.Firearms;
import com.senne.imttech.guns.Gear;
import com.senne.imttech.guns.GearItem;
import com.senne.imttech.guns.GunMaterial;
import com.senne.imttech.guns.MagazineItem;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.weapons.EnergyCellItem;
import com.senne.imttech.weapons.GrenadeItem;
import com.senne.imttech.weapons.GunType;
import com.senne.imttech.weapons.LaserGunItem;
import com.senne.imttech.weapons.LaserGuns;
import com.senne.imttech.weapons.LaserPart;
import com.senne.imttech.weapons.LaserParts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de holster, de pouches en het wiel (hoofdstuk 52, stap 2). Jouw keuzes: trekken laat vallen wat je
 * vasthield; de granaatpouch voert de volgende aan; R met een magazijnpouch laat je een magazijn kiezen; zonder Curios
 * draag je alles in de eigen vakjes naast je harnas.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class GearGameTests {
    private GearGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 4), name);
        player.getAbilities().instabuild = false;
        player.getInventory().selected = 0;
        return player;
    }

    private static ItemStack gear(GearItem.Kind kind, ItemStack... inside) {
        ItemStack stack = new ItemStack(switch (kind) {
            case HOLSTER -> ModItems.HOLSTER.get();
            case GRENADE_POUCH -> ModItems.GRENADE_POUCH.get();
            case MAG_POUCH -> ModItems.MAG_POUCH.get();
        });
        GearItem.setContents(stack, List.of(inside));
        return stack;
    }

    /**
     * Trekken uit de holster: het pistool komt in je hand, wat je vasthield valt op de grond, en trekken duurt even
     * (schieten kan nog niet). Wegsteken zet het terug. De granaatpouch: trekken, gooien, en de volgende komt vanzelf.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void holster_quickdraw_drops_held_item_and_grenade_pouch_feeds(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "gear-drawer");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 3));
        ItemStack gun = FirearmItem.loaded(FirearmType.GLOCK_19, GunMaterial.STEEL);
        check(Gear.set(player, GearItem.Kind.HOLSTER, gear(GearItem.Kind.HOLSTER, gun)), "De holster ging niet om");
        check(Gear.set(player, GearItem.Kind.GRENADE_POUCH, gear(GearItem.Kind.GRENADE_POUCH,
                new ItemStack(ModItems.EMP_GRENADE.get()), new ItemStack(ModItems.EMP_GRENADE.get()))), "De pouch ging niet om");
        check(Gear.drawGun(player), "Trekken lukte niet");
        check(FirearmItem.typeOf(player.getMainHandItem()) == FirearmType.GLOCK_19, "Het pistool kwam niet in je hand");
        check(Gear.contents(player, GearItem.Kind.HOLSTER).getFirst().isEmpty(), "Het pistool zit nog in de holster");
        check(!helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3),
                item -> item.getItem().is(Items.STONE)).isEmpty(), "De steen viel niet op de grond");
        check(Firearms.isBusy(player) && Firearms.currentAction(player) == Firearms.ActionKind.DRAW, "Trekken duurt niet even");
        check(Firearms.fire(player, player.getYRot(), player.getXRot(), false) == Firearms.Result.BUSY, "Tijdens het trekken kon je schieten");
        Firearms.finishNow(player);
        check(!Firearms.isBusy(player), "Het trekken werd niet klaar");
        check(Gear.holsterHand(player), "Wegsteken lukte niet");
        check(player.getMainHandItem().isEmpty(), "Het pistool bleef in je hand");
        check(FirearmItem.typeOf(Gear.contents(player, GearItem.Kind.HOLSTER).getFirst()) == FirearmType.GLOCK_19,
                "Het pistool kwam niet terug in de holster");
        check(!Gear.drawGrenade(player, GrenadeItem.Kind.FLASH.ordinal()), "Een flashbang kwam uit een pouch zonder flashbangs");
        check(Gear.drawGrenade(player, GrenadeItem.Kind.EMP.ordinal()), "De EMP-granaat kwam niet uit de pouch");
        check(player.getMainHandItem().is(ModItems.EMP_GRENADE.get()) && player.getMainHandItem().getCount() == 1, "Er hoort 1 EMP-granaat in je hand te zitten");
        // Gooien: de laatste van die stapel; de volgende komt uit de pouch.
        ModItems.EMP_GRENADE.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(player.getMainHandItem().is(ModItems.EMP_GRENADE.get()), "De volgende granaat kwam niet uit de pouch");
        check(GearItem.filled(Gear.get(player, GearItem.Kind.GRENADE_POUCH)) == 0, "De pouch hoort nu leeg te zijn");
        check(Gear.roomFor(player, new ItemStack(Items.STONE)) == null, "Een steen past in een holster of pouch");
        check(Gear.roomFor(player, new ItemStack(ModItems.FLASHBANG.get())) == GearItem.Kind.GRENADE_POUCH, "Een flashbang past niet in de lege pouch");
        helper.succeed();
    }

    /**
     * De magazijnpouch (jouw wens): R laat je een magazijn kiezen; het gekozen magazijn gaat in het pistool en het oude
     * komt op zijn plek in de pouch. En een magazijn dat je eruit gooit (zonder te kiezen) gaat in de pouch als daar
     * plek is, anders in je inventaris.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void mag_pouch_reload_swaps_the_chosen_magazine(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ImtConfig.Guns.JAM_CHANCE = 0;
        ImtConfig.Guns.MISFIRE_CHANCE = 0;
        ServerPlayer player = player(helper, "gear-reloader");
        ItemStack gun = FirearmItem.loaded(FirearmType.GLOCK_19, GunMaterial.STEEL);
        FirearmItem.setMagazine(gun, MagazineItem.of(FirearmType.GLOCK_19, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        check(Gear.set(player, GearItem.Kind.MAG_POUCH, gear(GearItem.Kind.MAG_POUCH,
                MagazineItem.of(FirearmType.GLOCK_19, 15), ItemStack.EMPTY, MagazineItem.of(FirearmType.GLOCK_19, 7))), "De pouch ging niet om");
        check(!Gear.reloadFromPouch(player, 1), "Een leeg vakje gaf een magazijn");
        check(Gear.reloadFromPouch(player, 2), "Herladen uit vakje 3 begon niet");
        check(Firearms.currentAction(player) == Firearms.ActionKind.RELOAD_POUCH, "De handeling is niet RELOAD_POUCH");
        Firearms.finishNow(player);
        ItemStack held = player.getMainHandItem();
        check(FirearmItem.roundsInMagazine(held) == 7 && FirearmItem.chambered(held), "Het pistool hoort 7 + 1 te hebben");
        List<ItemStack> pouch = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(MagazineItem.rounds(pouch.get(2)) == 2, "Het oude magazijn (2) kwam niet in vakje 3");
        check(MagazineItem.rounds(pouch.get(0)) == 15 && pouch.get(1).isEmpty(), "De andere vakjes veranderden");
        // R zonder kiezen (uitwerpen): het magazijn gaat in het lege vakje van de pouch.
        check(Firearms.request(player, Firearms.ActionKind.EJECT_MAG, 0), "Uitwerpen begon niet");
        Firearms.finishNow(player);
        pouch = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(!FirearmItem.hasMagazine(player.getMainHandItem()), "Het magazijn zit er nog in");
        check(MagazineItem.rounds(pouch.get(1)) == 7, "Het uitgeworpen magazijn kwam niet in het lege vakje");
        check(player.getInventory().countItem(ModItems.GLOCK_19_MAGAZINE.get()) == 0, "Het magazijn kwam in je inventaris in plaats van de pouch");
        ImtConfig.Guns.JAM_CHANCE = 0.4f;
        ImtConfig.Guns.MISFIRE_CHANCE = 0.15f;
        helper.succeed();
    }

    /** De eigen vakjes naast je harnas: wat je aan je muis hebt gaat erin, wat erin zat komt aan je muis. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "guns")
    public static void gear_slots_take_and_give_back(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "gear-wearer");
        player.containerMenu = player.inventoryMenu;
        ItemStack holster = new ItemStack(ModItems.HOLSTER.get());
        player.inventoryMenu.setCarried(holster.copy());
        Gear.click(player, GearItem.Kind.HOLSTER.ordinal());
        check(player.inventoryMenu.getCarried().isEmpty(), "De holster bleef aan je muis");
        check(Gear.get(player, GearItem.Kind.HOLSTER).is(ModItems.HOLSTER.get()), "De holster zit niet om");
        // Een pouch past niet in het holstervakje.
        player.inventoryMenu.setCarried(new ItemStack(ModItems.MAG_POUCH.get()));
        Gear.click(player, GearItem.Kind.HOLSTER.ordinal());
        check(player.inventoryMenu.getCarried().is(ModItems.MAG_POUCH.get()), "Een pouch ging in het holstervakje");
        player.inventoryMenu.setCarried(ItemStack.EMPTY);
        Gear.click(player, GearItem.Kind.HOLSTER.ordinal());
        check(player.inventoryMenu.getCarried().is(ModItems.HOLSTER.get()), "De holster kwam niet terug aan je muis");
        check(Gear.get(player, GearItem.Kind.HOLSTER).isEmpty(), "De holster zit nog om");
        player.inventoryMenu.setCarried(ItemStack.EMPTY);
        helper.succeed();
    }

    /**
     * Hoofdstuk 100: de keycard aan je nek. Een klik op het nekvakje met drie kaarten aan je muis hangt er één aan je nek.
     * Trekken: de kaart komt in je hand "over" je zwaard (dat valt niet en verschuift niet); tegen een keycardlezer houden
     * en een halve seconde later hangt hij weer aan je nek, met je zwaard terug in je hand. Ook terug als je naar een ander
     * vakje gaat; en raakt de kaart uit je hand (je gooit hem weg), dan krijg je je zwaard terug en blijft je nek leeg.
     */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "neck")
    public static void neck_keycard_held_over_your_item_and_back_after_use(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "neck-wearer");
        player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        player.containerMenu = player.inventoryMenu;
        player.inventoryMenu.setCarried(new ItemStack(ModItems.KEYCARD.get(), 3));
        Gear.click(player, Gear.NECK);
        check(Gear.neck(player).is(ModItems.KEYCARD.get()) && Gear.neck(player).getCount() == 1, "Er hangt geen (enkele) kaart aan je nek");
        check(player.inventoryMenu.getCarried().getCount() == 2, "Van de stapel aan je muis ging er niet precies één af");
        player.inventoryMenu.setCarried(ItemStack.EMPTY);

        BlockPos reader = new BlockPos(4, 2, 6);
        helper.setBlock(reader, com.senne.imttech.registry.ModBlocks.KEYCARD_READER.get());
        check(com.senne.imttech.guns.NeckCard.draw(player), "Trekken lukte niet");
        check(player.getMainHandItem().is(ModItems.KEYCARD.get()), "De kaart zit niet in je hand");
        check(Gear.neck(player).isEmpty() && com.senne.imttech.guns.NeckCard.isDrawn(player), "De kaart hangt nog aan je nek");
        check(player.getInventory().countItem(Items.IRON_SWORD) == 0
                && helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3)).isEmpty(),
                "Je zwaard viel of schoof ergens heen in plaats van onder de kaart te blijven");
        net.minecraft.core.BlockPos abs = helper.absolutePos(reader);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs),
                        net.minecraft.core.Direction.UP, abs, false));
        helper.runAfterDelay(com.senne.imttech.guns.NeckCard.USED_DELAY + 3, () -> {
            check(!com.senne.imttech.guns.NeckCard.isDrawn(player), "Na de lezer heb je de kaart nog vast");
            check(player.getMainHandItem().is(Items.IRON_SWORD), "Je zwaard is niet terug in je hand");
            check(Gear.neck(player).is(ModItems.KEYCARD.get()), "De kaart hangt niet weer aan je nek");
            // Een ander vakje kiezen: ook terug.
            com.senne.imttech.guns.NeckCard.draw(player);
            player.getInventory().selected = 1;
        });
        helper.runAfterDelay(com.senne.imttech.guns.NeckCard.USED_DELAY + 6, () -> {
            check(!com.senne.imttech.guns.NeckCard.isDrawn(player) && Gear.neck(player).is(ModItems.KEYCARD.get())
                    && player.getInventory().getItem(0).is(Items.IRON_SWORD), "Naar een ander vakje: de kaart ging niet terug");
            // De kaart weggooien: je zwaard komt terug, je nek blijft leeg.
            player.getInventory().selected = 0;
            com.senne.imttech.guns.NeckCard.draw(player);
            player.getInventory().setItem(0, ItemStack.EMPTY);
        });
        helper.runAfterDelay(com.senne.imttech.guns.NeckCard.USED_DELAY + 9, () -> {
            check(!com.senne.imttech.guns.NeckCard.isDrawn(player), "Zonder kaart in je hand bleef hij 'getrokken'");
            check(player.getInventory().getItem(0).is(Items.IRON_SWORD), "Je zwaard kwam niet terug toen de kaart weg was");
            check(Gear.neck(player).isEmpty(), "Een weggegooide kaart hangt weer aan je nek");
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 100: wegsteken met het wiel ("put away"): een keycard in je hand hangt aan je nek (van een stapel één); hangt
     * er al een, dan niet. Met een getrokken kaart steekt "put away" hem weer weg.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "neck")
    public static void neck_keycard_put_away(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "neck-stower");
        player.getInventory().setItem(0, new ItemStack(ModItems.KEYCARD.get(), 2));
        check(Gear.holsterHand(player), "Wegsteken lukte niet");
        check(Gear.neck(player).getCount() == 1 && player.getMainHandItem().getCount() == 1, "Niet precies één kaart aan je nek");
        check(!Gear.holsterHand(player), "Er ging een tweede kaart aan je nek");
        player.getInventory().setItem(0, new ItemStack(Items.APPLE));
        com.senne.imttech.guns.NeckCard.draw(player);
        check(Gear.holsterHand(player), "Een getrokken kaart wegsteken lukte niet");
        check(Gear.neck(player).is(ModItems.KEYCARD.get()) && player.getMainHandItem().is(Items.APPLE),
                "Na wegsteken: geen kaart aan je nek of geen appel in je hand");
        helper.succeed();
    }

    /**
     * Het scherm van een pouch (hoofdstuk 54, jouw notitie: volle magazijnen erin, lege eruit): een gedragen pouch openen
     * geeft een menu met zijn vakjes; shift-klik zet een magazijn uit je inventaris erin en de pouch om je heup weet het
     * meteen. Een diamant past er niet in. Een pouch in je hand gaat ook open; dan zit dat vakje van je werkbalk op slot.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "guns")
    public static void pouch_screen_moves_magazines_in_and_out(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "pouch-filler");
        check(Gear.set(player, GearItem.Kind.MAG_POUCH, gear(GearItem.Kind.MAG_POUCH, MagazineItem.of(FirearmType.GLOCK_19, 15))),
                "De pouch ging niet om");
        player.getInventory().setItem(1, MagazineItem.of(FirearmType.GLOCK_19, 7));
        player.getInventory().setItem(2, new ItemStack(Items.DIAMOND));
        check(!Gear.openPouch(player, GearItem.Kind.GRENADE_POUCH.ordinal()), "Een pouch die je niet draagt ging open");
        // Het menu zelf (het openen stuurt een pakketje, en een nep-speler heeft geen verbinding).
        com.senne.imttech.guns.GearPouchMenu menu = new com.senne.imttech.guns.GearPouchMenu(7, player.getInventory(),
                GearItem.Kind.MAG_POUCH, com.senne.imttech.guns.GearPouchMenu.WORN);
        player.containerMenu = menu;
        check(menu.stillValid(player), "Het pouchscherm van een gedragen pouch is niet geldig");
        int pouchSlots = GearItem.Kind.MAG_POUCH.size();
        check(!menu.getSlot(1).mayPlace(new ItemStack(Items.DIAMOND)), "Een diamant past in de pouch");
        // Shift-klik op het magazijn van 7 in werkbalkvakje 1: het gaat in het eerste lege vakje van de pouch.
        menu.quickMoveStack(player, pouchSlots + 27 + 1);
        List<ItemStack> contents = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(MagazineItem.rounds(contents.get(1)) == 7, "Het magazijn van 7 kwam niet in vakje 2 van de pouch");
        check(player.getInventory().getItem(1).isEmpty(), "Het magazijn zit nog in je werkbalk");
        // Shift-klik op het volle magazijn in de pouch: terug in je inventaris.
        menu.quickMoveStack(player, 0);
        contents = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(contents.get(0).isEmpty(), "Het magazijn van 15 zit nog in de pouch");
        check(player.getInventory().countItem(ModItems.GLOCK_19_MAGAZINE.get()) == 1, "Het magazijn van 15 kwam niet in je inventaris");
        player.closeContainer();
        // Een pouch in je hand: open, en het vakje van je hand op slot.
        player.setItemInHand(InteractionHand.MAIN_HAND, gear(GearItem.Kind.GRENADE_POUCH));
        player.getInventory().setItem(3, new ItemStack(ModItems.FRAG_GRENADE.get(), 2));
        com.senne.imttech.guns.GearPouchMenu held = new com.senne.imttech.guns.GearPouchMenu(8, player.getInventory(),
                GearItem.Kind.GRENADE_POUCH, com.senne.imttech.guns.GearPouchMenu.MAIN_HAND);
        player.containerMenu = held;
        check(held.stillValid(player), "Het pouchscherm van een pouch in je hand is niet geldig");
        int grenadeSlots = GearItem.Kind.GRENADE_POUCH.size();
        check(!held.getSlot(grenadeSlots + 27).mayPickup(player), "Het vakje met de open pouch zit niet op slot");
        held.quickMoveStack(player, grenadeSlots + 27 + 3);
        check(GearItem.contents(player.getMainHandItem()).get(0).getCount() == 2, "De granaten kwamen niet in de pouch in je hand");
        player.closeContainer();
        helper.succeed();
    }

    /**
     * Hoofdstuk 55: het laserpistool past in de holster; een geweer met sling past in een sling-vakje (zonder sling niet,
     * en een pistool nooit); trekken wisselt (jouw keuze: wat je vasthield gaat in zijn eigen plek in plaats van op de
     * grond, "heb je de glock vast en pak je je laserrifle, dan holster je de glock"); van je sling trekken duurt langer
     * dan uit de holster; en "Put away" hangt een geweer met sling op je rug.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void laser_pistol_holsters_and_slung_guns_swap_on_quickdraw(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "sling-drawer");
        ItemStack pistol = LaserGunItem.loaded(GunType.PISTOL);
        check(GearItem.Kind.HOLSTER.accepts(pistol), "Het laserpistool past niet in de holster");
        check(Gear.set(player, GearItem.Kind.HOLSTER, gear(GearItem.Kind.HOLSTER, pistol)), "De holster ging niet om");
        ItemStack rifle = LaserGunItem.loaded(GunType.RIFLE);
        check(!Gear.slingAccepts(rifle), "Een rifle zonder sling past in een sling-vakje");
        LaserGunItem.setParts(rifle, LaserGunItem.parts(rifle).with(LaserPart.SLING, LaserParts.extra()));
        check(Gear.slingAccepts(rifle), "Een rifle met sling past niet in een sling-vakje");
        check(!Gear.slingAccepts(pistol), "Een pistool past in een sling-vakje");
        check(Gear.setSling(player, 0, rifle), "De rifle ging niet op je rug");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 3));
        // Van je rug trekken: de steen valt op de grond, en het duurt langer dan uit de holster.
        check(Gear.drawSling(player, 0), "Van je sling trekken lukte niet");
        check(LaserGunItem.typeOf(player.getMainHandItem()) == GunType.RIFLE, "De rifle kwam niet in je hand");
        check(Gear.sling(player, 0).isEmpty(), "De rifle hangt nog op je rug");
        check(!helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3),
                item -> item.getItem().is(Items.STONE)).isEmpty(), "De steen viel niet op de grond");
        check(Firearms.currentAction(player) == Firearms.ActionKind.DRAW, "Trekken duurt niet even");
        int fromSling = Firearms.ticksFor(player, Firearms.ActionKind.DRAW, Firearms.DRAW_FROM_SLING, rifle);
        int fromHolster = Firearms.ticksFor(player, Firearms.ActionKind.DRAW, Firearms.DRAW_FROM_HOLSTER, pistol);
        check(fromSling > fromHolster, "Van je sling trekken duurt niet langer dan uit de holster: " + fromSling + " / " + fromHolster);
        check(LaserGuns.fire(player, player.getYRot(), player.getXRot(), false) == LaserGuns.Result.BUSY, "Tijdens het trekken kon je schieten");
        Firearms.finishNow(player);
        // Het pistool trekken: de rifle gaat terug op je rug (niet op de grond).
        check(Gear.drawGun(player), "Het pistool trekken lukte niet");
        check(LaserGunItem.typeOf(player.getMainHandItem()) == GunType.PISTOL, "Het pistool kwam niet in je hand");
        check(LaserGunItem.typeOf(Gear.sling(player, 0)) == GunType.RIFLE, "De rifle ging niet terug op je rug");
        Firearms.finishNow(player);
        // En andersom: de rifle trekken, het pistool gaat in de holster.
        check(Gear.drawSling(player, 0), "De rifle trekken lukte niet (2)");
        check(LaserGunItem.typeOf(Gear.contents(player, GearItem.Kind.HOLSTER).getFirst()) == GunType.PISTOL,
                "Het pistool ging niet terug in de holster");
        Firearms.finishNow(player);
        // Wegsteken: de rifle hangt weer op je rug.
        check(Gear.holsterHand(player), "Wegsteken lukte niet");
        check(player.getMainHandItem().isEmpty() && LaserGunItem.typeOf(Gear.sling(player, 0)) == GunType.RIFLE,
                "De rifle ging niet in het sling-vakje");
        // De eigen vakjes in je inventaris: een sniper zonder sling past niet, met sling wel (voor je borst).
        player.containerMenu = player.inventoryMenu;
        player.inventoryMenu.setCarried(LaserGunItem.loaded(GunType.SNIPER));
        Gear.click(player, GearItem.Kind.values().length + 1);
        check(LaserGunItem.typeOf(player.inventoryMenu.getCarried()) == GunType.SNIPER, "Een sniper zonder sling ging in een sling-vakje");
        ItemStack sniper = player.inventoryMenu.getCarried();
        LaserGunItem.setParts(sniper, LaserGunItem.parts(sniper).with(LaserPart.SLING, LaserParts.extra()));
        Gear.click(player, GearItem.Kind.values().length + 1);
        check(player.inventoryMenu.getCarried().isEmpty() && LaserGunItem.typeOf(Gear.sling(player, 1)) == GunType.SNIPER,
                "De sniper met sling ging niet voor je borst");
        player.inventoryMenu.setCarried(ItemStack.EMPTY);
        helper.succeed();
    }

    /**
     * Hoofdstuk 55: energiecellen passen in de magazijnpouch, en R met een lasergeweer kiest er een (zoals de magazijnen
     * van de Glock); de oude cel komt op de plek van de nieuwe. Een leeg vakje of een legere cel: niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void energy_cells_fit_the_magazine_pouch_and_reload_from_it(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "cell-reloader");
        ItemStack gun = LaserGunItem.complete(GunType.RIFLE, GunMaterial.TITANIUM);
        LaserGunItem.setCell(gun, 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        check(GearItem.Kind.MAG_POUCH.accepts(EnergyCellItem.withCharge(50)), "Een cel past niet in de magazijnpouch");
        check(Gear.set(player, GearItem.Kind.MAG_POUCH, gear(GearItem.Kind.MAG_POUCH,
                EnergyCellItem.withCharge(60), ItemStack.EMPTY, EnergyCellItem.withCharge(90))), "De pouch ging niet om");
        check(!LaserGuns.startReload(player, 1), "Een leeg vakje gaf een cel");
        check(LaserGuns.startReload(player, 2), "Herladen uit vakje 3 begon niet");
        check(LaserGuns.isReloading(player), "Het herladen loopt niet");
        LaserGuns.finishReloadNow(player);
        check(Math.abs(LaserGunItem.cell(player.getMainHandItem()) - 90) < 1e-3,
                "Het geweer kreeg niet de cel van 90: " + LaserGunItem.cell(player.getMainHandItem()));
        List<ItemStack> pouch = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(Math.abs(EnergyCellItem.charge(pouch.get(2)) - 20) < 1e-3, "De oude cel (20) kwam niet in vakje 3");
        check(Math.abs(EnergyCellItem.charge(pouch.get(0)) - 60) < 1e-3 && pouch.get(1).isEmpty(), "De andere vakjes veranderden");
        check(!LaserGuns.startReload(player, 0), "Een legere cel (60) ging in een geweer met 90");
        helper.succeed();
    }

    /**
     * Hoofdstuk 162, jouw melding: "een mag die je unload uit je gun moet niet naar je mag pouch gaan, een reload via de
     * magpouch wel want dan wissel je die mags".
     *
     * De unload (U) legt het magazijn in je inventaris, ook als je pouch een leeg vakje heeft; is je inventaris vol, dan
     * valt het op de grond. R zonder kiezen (uitwerpen) gaat nog altijd in de pouch (dat bewaakt de test hierboven), en
     * wisselen via de pouch ook. Hetzelfde voor de cel van een lasergeweer.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void unload_goes_to_the_inventory_not_the_pouch(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        // Geen schot in deze test, dus de storingskansen blijven staan: andere tests van deze batch zetten ze op 0 en
        // wachten dan; ze hier terugzetten zou hun schoten laten haperen.
        ServerPlayer player = player(helper, "gear-unloader");
        ItemStack gun = FirearmItem.loaded(FirearmType.GLOCK_19, GunMaterial.STEEL);
        FirearmItem.setMagazine(gun, MagazineItem.of(FirearmType.GLOCK_19, 9));
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        // Een pouch met een leeg vakje in het midden: daar ging het magazijn tot nu toe heen.
        check(Gear.set(player, GearItem.Kind.MAG_POUCH, gear(GearItem.Kind.MAG_POUCH,
                MagazineItem.of(FirearmType.GLOCK_19, 15), ItemStack.EMPTY, MagazineItem.of(FirearmType.GLOCK_19, 7))), "De pouch ging niet om");
        check(Firearms.request(player, Firearms.ActionKind.EJECT_MAG, Firearms.TO_INVENTORY), "De unload begon niet");
        Firearms.finishNow(player);
        check(!FirearmItem.hasMagazine(player.getMainHandItem()), "Het magazijn zit er nog in");
        List<ItemStack> pouch = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(pouch.get(1).isEmpty(), "De unload zette het magazijn in de pouch");
        check(MagazineItem.rounds(pouch.get(0)) == 15 && MagazineItem.rounds(pouch.get(2)) == 7, "De pouch veranderde door de unload");
        boolean found = false;
        for (ItemStack stack : player.getInventory().items) {
            if (MagazineItem.typeOf(stack) == FirearmType.GLOCK_19 && MagazineItem.rounds(stack) == 9) {
                found = true;
            }
        }
        check(found, "Het magazijn (9) kwam niet in je inventaris");
        // Een lasergeweer: de cel ook.
        ItemStack laser = LaserGunItem.complete(GunType.RIFLE, GunMaterial.TITANIUM);
        LaserGunItem.setCell(laser, 33);
        player.setItemInHand(InteractionHand.MAIN_HAND, laser);
        check(LaserGuns.startReload(player, LaserGuns.UNLOAD), "De unload van de cel begon niet");
        LaserGuns.finishReloadNow(player);
        check(LaserGunItem.cell(player.getMainHandItem()) < 0, "De cel bleef in het geweer");
        check(Gear.contents(player, GearItem.Kind.MAG_POUCH).get(1).isEmpty(), "De unload zette de cel in de pouch");
        boolean cell = false;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.ENERGY_CELL.get()) && Math.abs(EnergyCellItem.charge(stack) - 33) < 1e-3) {
                cell = true;
            }
        }
        check(cell, "De cel (33) kwam niet in je inventaris");
        helper.succeed();
    }

    /**
     * Hoofdstuk 57: R zonder vollere cel in je pouch haalt de cel uit een lasergeweer: in je magazijnpouch als daar
     * plek is, anders in je inventaris. Zoals het magazijn van de Glock. (De unload met U gaat sinds hoofdstuk 162 altijd
     * naar je inventaris: zie de test hierboven.)
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void laser_gun_unloads_its_cell_into_the_pouch(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "cell-unloader");
        ItemStack gun = LaserGunItem.complete(GunType.RIFLE, GunMaterial.TITANIUM);
        LaserGunItem.setCell(gun, 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        // De pouch vol (hoeveel vakjes hij ook heeft: zes sinds hoofdstuk 58), op het tweede vakje na.
        int size = GearItem.Kind.MAG_POUCH.size();
        check(size >= 3, "De magazijnpouch heeft minder dan drie vakjes");
        ItemStack[] cells = new ItemStack[size];
        for (int i = 0; i < size; i++) {
            cells[i] = i == 1 ? ItemStack.EMPTY : EnergyCellItem.withCharge(60 + i);
        }
        check(Gear.set(player, GearItem.Kind.MAG_POUCH, gear(GearItem.Kind.MAG_POUCH, cells)), "De pouch ging niet om");
        check(LaserGuns.startReload(player, LaserGuns.EJECT), "Lossen begon niet");
        check(LaserGuns.isReloading(player), "Het lossen loopt niet");
        LaserGuns.finishReloadNow(player);
        check(LaserGunItem.cell(player.getMainHandItem()) < 0, "De cel bleef in het geweer");
        List<ItemStack> pouch = Gear.contents(player, GearItem.Kind.MAG_POUCH);
        check(Math.abs(EnergyCellItem.charge(pouch.get(1)) - 20) < 1e-3, "De cel (20) kwam niet in het lege vakje van de pouch");
        check(Math.abs(EnergyCellItem.charge(pouch.get(0)) - 60) < 1e-3 && Math.abs(EnergyCellItem.charge(pouch.get(2)) - 62) < 1e-3,
                "De andere vakjes veranderden");
        // Zonder cel valt er niets te lossen.
        check(!LaserGuns.startReload(player, LaserGuns.EJECT), "Lossen zonder cel begon");
        // De pouch is vol: de volgende cel komt in je inventaris.
        LaserGunItem.setCell(player.getMainHandItem(), 50);
        check(LaserGuns.startReload(player, LaserGuns.EJECT), "Lossen met een volle pouch begon niet");
        LaserGuns.finishReloadNow(player);
        boolean inInventory = false;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(com.senne.imttech.registry.ModItems.ENERGY_CELL.get()) && Math.abs(EnergyCellItem.charge(stack) - 50) < 1e-3) {
                inInventory = true;
            }
        }
        check(inInventory, "De cel (50) kwam niet in je inventaris toen de pouch vol was");
        check(Gear.contents(player, GearItem.Kind.MAG_POUCH).stream().noneMatch(ItemStack::isEmpty), "De pouch veranderde");
        helper.succeed();
    }

    /**
     * Hoofdstuk 163 (jouw wens: "je moet remote bommen ook in je pouch kunnen steken"): de Remote EMP en de Remote Frag passen
     * in de granaatpouch en in de MOLLE-granaatpouch; een lading die nog scherp van een muur kwam niet (zoals een scherpe
     * granaat). Het wiel trekt ze met hun eigen nummer (na de granaten), wegsteken zet ze terug in de pouch, en plak je de
     * laatste uit je hand, dan komt de volgende van die soort uit de pouch.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "guns")
    public static void remote_charges_go_in_the_grenade_pouch(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer player = player(helper, "charge-pouch");
        ItemStack emp = new ItemStack(ModItems.REMOTE_EMP.get());
        ItemStack frag = new ItemStack(ModItems.REMOTE_FRAG.get());
        check(GearItem.Kind.GRENADE_POUCH.accepts(emp) && GearItem.Kind.GRENADE_POUCH.accepts(frag),
                "Een Remote EMP of Remote Frag past niet in de granaatpouch");
        check(com.senne.imttech.backpack.MolleItem.Kind.GRENADE.accepts(emp) && com.senne.imttech.backpack.MolleItem.Kind.GRENADE.accepts(frag),
                "Een Remote EMP of Remote Frag past niet in de MOLLE-granaatpouch");
        check(!GearItem.Kind.MAG_POUCH.accepts(frag) && !GearItem.Kind.HOLSTER.accepts(frag), "Een Remote Frag past in de holster of magazijnpouch");
        ItemStack live = frag.copy();
        live.set(com.senne.imttech.registry.ModDataComponents.LIVE_CHARGE.get(), new com.senne.imttech.weapons.LiveCharge(
                java.util.UUID.randomUUID(), java.util.Optional.empty(), "someone", java.util.Optional.empty()));
        check(!GearItem.Kind.GRENADE_POUCH.accepts(live), "Een lading die nog scherp is, past in de pouch");

        // De nummers voor het wiel: na de granaten, en de twee soorten apart.
        int empNumber = Gear.grenadeNumber(emp);
        int fragNumber = Gear.grenadeNumber(frag);
        check(empNumber >= GrenadeItem.Kind.values().length && fragNumber >= GrenadeItem.Kind.values().length && empNumber != fragNumber,
                "De remote ladingen hebben geen eigen nummer na de granaten: " + empNumber + " en " + fragNumber);
        check(Gear.grenadeNumber(new ItemStack(ModItems.FRAG_GRENADE.get())) == GrenadeItem.Kind.FRAG.ordinal(),
                "Het nummer van een gewone granaat veranderde");
        check(Gear.grenadeNumber(new ItemStack(Items.STONE)) < 0, "Een steen heeft een granaatnummer");

        check(Gear.set(player, GearItem.Kind.GRENADE_POUCH, gear(GearItem.Kind.GRENADE_POUCH, frag.copy(),
                new ItemStack(ModItems.FRAG_GRENADE.get()), frag.copy(), emp.copy())), "De pouch ging niet om");
        check(Gear.drawGrenade(player, fragNumber), "De Remote Frag kwam niet uit de pouch");
        check(player.getMainHandItem().is(ModItems.REMOTE_FRAG.get()) && player.getMainHandItem().getCount() == 1,
                "Er hoort 1 Remote Frag in je hand te zitten");
        check(GearItem.filled(Gear.get(player, GearItem.Kind.GRENADE_POUCH)) == 3, "De pouch hoort nu 3 vakjes vol te hebben");
        // Wegsteken: terug in de pouch (bij de andere Remote Frag, of in het lege vakje).
        check(Gear.holsterHand(player), "Wegsteken lukte niet");
        check(player.getMainHandItem().isEmpty(), "De Remote Frag bleef in je hand");
        int fragsInPouch = 0;
        for (ItemStack stack : Gear.contents(player, GearItem.Kind.GRENADE_POUCH)) {
            if (stack.is(ModItems.REMOTE_FRAG.get())) {
                fragsInPouch += stack.getCount();
            }
        }
        check(fragsInPouch == 2, "Na het wegsteken zitten er " + fragsInPouch + " Remote Frags in de pouch (2 verwacht)");

        // Trekken en plakken: de volgende Remote Frag komt uit de pouch (een tel later, zie RemoteChargeItem.place). Daarvoor
        // zitten ze weer in twee vakjes (bij het wegsteken kwamen ze op één stapel).
        Gear.setContents(player, GearItem.Kind.GRENADE_POUCH, List.of(frag.copy(), new ItemStack(ModItems.FRAG_GRENADE.get()),
                frag.copy(), emp.copy()));
        check(Gear.drawGrenade(player, fragNumber), "De Remote Frag kwam de tweede keer niet uit de pouch");
        check(player.getMainHandItem().getCount() == 1, "Er hoort 1 Remote Frag in je hand te zitten voor het plakken");
        BlockPos wall = new BlockPos(6, 2, 6);
        helper.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE);
        BlockPos abs = helper.absolutePos(wall);
        // Rechtstreeks via het item, zoals het spel in survival doet. (Via player.gameMode niet: de testserver zet een
        // testspeler daar op creative, en dan zet Minecraft de stapel na het plakken terug.)
        player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs).add(0, 0.5, 0),
                        net.minecraft.core.Direction.UP, abs, false)));
        check(player.getMainHandItem().isEmpty(), "Na het plakken van de laatste Remote Frag heb je er nog een vast");
        check(helper.getLevel().getBlockState(abs.above()).is(com.senne.imttech.registry.ModBlocks.REMOTE_FRAG.get()),
                "De Remote Frag kwam niet op de steen");
        helper.runAfterDelay(6, () -> {
            check(player.getMainHandItem().is(ModItems.REMOTE_FRAG.get()) && player.getMainHandItem().getCount() == 1,
                    "De volgende Remote Frag kwam niet uit de pouch in je hand: " + player.getMainHandItem());
            check(Gear.contents(player, GearItem.Kind.GRENADE_POUCH).stream().noneMatch(stack -> stack.is(ModItems.REMOTE_FRAG.get())),
                    "De Remote Frag die in je hand kwam, zit ook nog in de pouch");
            // De granaat en de Remote EMP zitten er nog.
            check(Gear.drawGrenade(player, empNumber) && player.getMainHandItem().is(ModItems.REMOTE_EMP.get()),
                    "De Remote EMP kwam niet uit de pouch");
            check(Gear.drawGrenade(player, GrenadeItem.Kind.FRAG.ordinal()) && player.getMainHandItem().is(ModItems.FRAG_GRENADE.get()),
                    "De gewone granaat kwam niet meer uit de pouch");
            helper.succeed();
        });
    }
}
