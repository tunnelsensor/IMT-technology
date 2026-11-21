package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.gas.GasFilterItem;
import com.senne.imttech.gas.GasMaskItem;
import com.senne.imttech.gas.GasMasks;
import com.senne.imttech.gas.GasRegistry;
import com.senne.imttech.gas.PoisonGas;
import com.senne.imttech.guns.Gear;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.robot.GuardRobotEntity;
import com.senne.imttech.robot.RobotParts;
import com.senne.imttech.suit.TechSuitItem;
import com.senne.imttech.weapons.Emp;
import com.senne.imttech.weapons.GrenadeEntity;
import com.senne.imttech.weapons.RollingGrenade;
import com.senne.imttech.weapons.StickyGrenade;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor hoofdstuk 160: granaten uit een dispenser (jouw wens: "zorgen dat je de bommen kunt activeren met een dispenser",
 * zodat een EMP iemand die over je laserbrug vliegt uit de lucht haalt), de Poison Grenade (een kamer vullen met gifgas dat
 * kan doden) en het gasmasker (een eigen vakje, een filter die alleen in het gas opraakt). Ze staan in de bestaande batches
 * "weapons" en "guns", zodat de volgorde van de batches niet verandert.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class GasGameTests {
    private GasGameTests() {}

    private static final String ARENA = "empty";
    /** Een testspeler is de eerste 60 ticks onkwetsbaar (zoals elke speler die net in de wereld komt). */
    private static final int SPAWN_INVULNERABLE_TICKS = 70;

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een dispenser die naar {@code facing} kijkt, met dit item erin. */
    private static DispenserBlockEntity dispenser(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack stack) {
        helper.setBlock(pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing));
        DispenserBlockEntity dispenser = (DispenserBlockEntity) helper.getBlockEntity(pos);
        dispenser.setItem(0, stack);
        return dispenser;
    }

    /**
     * De granaten (van deze soort wezen) in de arena van deze test. Alleen in de eigen arena: de testwereld is een groot raster,
     * en een granaat van een buurtest (die ook in de batch "weapons" granaten gooit) mag niet meetellen.
     */
    private static List<GrenadeEntity> grenades(GameTestHelper helper, EntityType<?> type) {
        AABB arena = helper.getBounds();
        return helper.getLevel().getEntitiesOfClass(GrenadeEntity.class, arena, grenade -> grenade.getType() == type);
    }

    /** Een dichte kamer van steen: binnen van (x0, 2, z0) tot (x1, y1, z1), met een dak erop (de vloer is die van de arena). */
    private static void room(GameTestHelper helper, int x0, int z0, int x1, int z1, int y1) {
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                for (int y = 2; y <= y1 + 1; y++) {
                    if (x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1 || y == y1 + 1) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                    }
                }
            }
        }
    }

    /** Een Poison Grenade op deze plek (relatief), die over {@code fuse} ticks gas begint te maken. */
    private static RollingGrenade poison(GameTestHelper helper, Vec3 relative, int fuse) {
        RollingGrenade grenade = new RollingGrenade(GasRegistry.POISON_GRENADE_ENTITY.get(), helper.getLevel());
        Vec3 at = helper.absoluteVec(relative);
        grenade.setPos(at.x, at.y, at.z);
        grenade.arm(fuse);
        helper.getLevel().addFreshEntity(grenade);
        return grenade;
    }

    // ================================================================ Uit een dispenser

    /**
     * Een redstonesignaal laat elke dispenser één granaat afvuren, op scherp met dezelfde lont als met de hand (jouw keuze): de
     * EMP-bal 3 seconden, de Poison Grenade 2, en een sticky pas als hij vastplakt. Hij vliegt voor de opening de goede kant
     * op; een dispenser die naar beneden kijkt, laat hem vallen. Een granaat uit een dispenser heeft geen gooier.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "weapons")
    public static void dispenser_fires_grenades_like_by_hand(GameTestHelper helper) {
        BlockPos empAt = new BlockPos(3, 2, 3);
        BlockPos stickyAt = new BlockPos(3, 2, 7);
        BlockPos poisonAt = new BlockPos(3, 2, 11);
        BlockPos smokeAt = new BlockPos(12, 6, 6);
        DispenserBlockEntity emp = dispenser(helper, empAt, Direction.EAST, new ItemStack(ModItems.EMP_GRENADE.get()));
        DispenserBlockEntity sticky = dispenser(helper, stickyAt, Direction.EAST, new ItemStack(ModItems.STICKY_FRAG_GRENADE.get()));
        DispenserBlockEntity poison = dispenser(helper, poisonAt, Direction.EAST, new ItemStack(GasRegistry.POISON_GRENADE.get(), 2));
        DispenserBlockEntity smoke = dispenser(helper, smokeAt, Direction.DOWN, new ItemStack(ModItems.SMOKE_GRENADE.get()));
        // Het signaal: een redstoneblok erachter (een I.M.T-relais geeft ook redstone 15).
        helper.setBlock(empAt.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(stickyAt.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(poisonAt.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(smokeAt.above(), Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenWaitUntil(() -> check(grenades(helper, ModEntities.ROLLING_EMP_GRENADE.get()).size() == 1
                                && grenades(helper, ModEntities.STICKY_FRAG_GRENADE.get()).size() == 1
                                && grenades(helper, GasRegistry.POISON_GRENADE_ENTITY.get()).size() == 1
                                && grenades(helper, ModEntities.SMOKE_GRENADE.get()).size() == 1,
                        "Niet elke dispenser vuurde precies één granaat af"))
                .thenExecute(() -> {
                    RollingGrenade ball = (RollingGrenade) grenades(helper, ModEntities.ROLLING_EMP_GRENADE.get()).getFirst();
                    int fuse = Math.round(ImtConfig.Weapons.ROLLING_FUSE_SECONDS * 20);
                    check(ball.isArmed() && ball.ticksLeft() + ball.tickCount == fuse,
                            "De EMP uit de dispenser heeft niet de lont van met de hand: " + (ball.ticksLeft() + ball.tickCount));
                    check(ball.getOwner() == null, "Een granaat uit een dispenser heeft een gooier");
                    Vec3 front = helper.absoluteVec(Vec3.atCenterOf(empAt));
                    check(ball.getX() > front.x + 0.5, "De EMP kwam niet voor de opening van de dispenser uit");
                    StickyGrenade frag = (StickyGrenade) grenades(helper, ModEntities.STICKY_FRAG_GRENADE.get()).getFirst();
                    check(frag.isStuck() || !frag.isArmed(), "Een sticky uit de dispenser staat al op scherp voor hij plakt");
                    RollingGrenade gas = (RollingGrenade) grenades(helper, GasRegistry.POISON_GRENADE_ENTITY.get()).getFirst();
                    check(gas.kind() == RollingGrenade.Kind.POISON && !gas.beeps(), "De Poison Grenade is geen Poison Grenade, of piept");
                    check(gas.ticksLeft() + gas.tickCount == Math.round(ImtConfig.Weapons.POISON_FUSE_SECONDS * 20),
                            "De Poison Grenade uit de dispenser heeft niet de lont van met de hand");
                    check(poison.getItem(0).getCount() == 1, "De dispenser vuurde er meer dan één af");
                    RollingGrenade drop = (RollingGrenade) grenades(helper, ModEntities.SMOKE_GRENADE.get()).getFirst();
                    Vec3 bottom = helper.absoluteVec(Vec3.atCenterOf(smokeAt));
                    check(drop.getBoundingBox().maxY < bottom.y - 0.5 + 1.0E-3, "De smokebom zit nog in de dispenser die naar beneden kijkt");
                    check(Math.abs(drop.getDeltaMovement().x) < 0.1 && Math.abs(drop.getDeltaMovement().z) < 0.1,
                            "Naar beneden laat de dispenser hem niet gewoon vallen");
                    check(emp.isEmpty() && sticky.isEmpty() && smoke.isEmpty(), "Een dispenser is na het afvuren niet leeg");
                    // Opruimen: zonder klap en zonder EMP in de arena.
                    for (EntityType<?> type : List.of(ModEntities.ROLLING_EMP_GRENADE.get(), ModEntities.STICKY_FRAG_GRENADE.get(),
                            GasRegistry.POISON_GRENADE_ENTITY.get(), ModEntities.SMOKE_GRENADE.get())) {
                        grenades(helper, type).forEach(GrenadeEntity::discard);
                    }
                })
                .thenSucceed();
    }

    /**
     * Jouw voorbeeld: iemand vliegt boven je laserbrug. Een dispenser in het plafond laat een EMP Grenade vallen; na de lont
     * valt zijn harnas uit (niet meer vliegen) en zijn bril ook. Hier staat hij onder de dispenser.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "weapons")
    public static void dispenser_emp_grounds_a_flying_suit(GameTestHelper helper) {
        ServerPlayer flier = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 8), "dispenser-flier");
        flier.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.TECH_CHESTPLATE.get()));
        flier.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.TECH_LEGGINGS.get()));
        flier.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.TECH_BOOTS.get()));
        check(TechSuitItem.fullSet(flier) && TechSuitItem.isPowered(flier), "Het harnas werkt niet (dan kan hij ook niet vliegen)");
        BlockPos ceiling = new BlockPos(8, 7, 9);
        dispenser(helper, ceiling, Direction.DOWN, new ItemStack(ModItems.EMP_GRENADE.get()));
        helper.setBlock(ceiling.above(), Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenWaitUntil(() -> check(grenades(helper, ModEntities.ROLLING_EMP_GRENADE.get()).size() == 1,
                        "De dispenser liet geen EMP Grenade vallen"))
                .thenWaitUntil(() -> check(grenades(helper, ModEntities.ROLLING_EMP_GRENADE.get()).isEmpty(),
                        "De EMP Grenade ging niet af"))
                .thenExecute(() -> {
                    check(Emp.isJammed(flier), "De EMP uit de dispenser raakte de vlieger niet");
                    check(!TechSuitItem.isPowered(flier), "Het harnas werkt nog: hij zou blijven vliegen");
                })
                .thenSucceed();
    }

    // ================================================================ Het gifgas

    /**
     * Een Poison Grenade in een dichte kamer: het gas vult de hele kamer (die is kleiner dan GAS_CELLS) en komt niet door de
     * muren. Een speler binnen krijgt gif (groene hartjes, elke seconde schade), een koe ook (en met weinig levens gaat ze dood:
     * het gas kan doden); een speler buiten de kamer niets, en een zombie (immuun voor gif) en een guard robot (een machine)
     * ook niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "weapons")
    public static void poison_gas_fills_a_closed_room_and_hurts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper, 3, 3, 7, 6, 3);
        ServerPlayer inside = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 4), "gas-inside");
        ServerPlayer outside = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(11, 2, 4), "gas-outside");
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 5));
        cow.setHealth(3.0f);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(7, 2, 3));
        GuardRobotEntity robot = RobotGameTests.robot(helper, new BlockPos(3, 2, 6), RobotParts.DEFAULT);
        float robotHealth = robot.getHealth();
        helper.runAfterDelay(SPAWN_INVULNERABLE_TICKS, () -> {
            inside.setHealth(20.0f);
            poison(helper, new Vec3(5.5, 2.0, 4.5), 4);
        });
        int grown = SPAWN_INVULNERABLE_TICKS + 4 + 45;
        helper.runAfterDelay(grown + 40, () -> {
            for (int x = 3; x <= 7; x++) {
                for (int z = 3; z <= 6; z++) {
                    for (int y = 2; y <= 3; y++) {
                        check(PoisonGas.inGas(level, helper.absoluteVec(Vec3.atCenterOf(new BlockPos(x, y, z)))),
                                "Het gas vulde de dichte kamer niet helemaal: geen gas op " + x + " " + y + " " + z);
                    }
                }
            }
            check(!PoisonGas.inGas(level, helper.absoluteVec(new Vec3(11.5, 2.5, 4.5))), "Het gas kwam door de muur naar buiten");
            check(!PoisonGas.inGas(level, helper.absoluteVec(new Vec3(5.5, 4.5, 4.5))), "Het gas kwam door het dak");
            check(inside.getHealth() <= 20.0f - ImtConfig.Weapons.GAS_DAMAGE, "De speler in het gas kreeg geen schade: " + inside.getHealth());
            check(inside.hasEffect(MobEffects.POISON), "De speler in het gas heeft geen groene hartjes (het gif-effect)");
            check(outside.getHealth() >= 20.0f && !outside.hasEffect(MobEffects.POISON), "De speler buiten de kamer kreeg ook gif");
            check(cow.isDeadOrDying() || cow.isRemoved(), "De koe met weinig levens leeft nog: het gas kan niet doden");
            check(zombie.getHealth() >= zombie.getMaxHealth(), "Een zombie (immuun voor gif) kreeg schade van het gas");
            check(robot.getHealth() >= robotHealth, "Een guard robot (een machine) kreeg schade van het gas");
            grenades(helper, GasRegistry.POISON_GRENADE_ENTITY.get()).forEach(GrenadeEntity::discard);
            helper.succeed();
        });
    }

    /**
     * Met een gasmasker merk je niets van het gas, zolang de filter niet op is; die loopt alleen in het gas leeg. Is hij op,
     * dan krijg je toch gif (jouw keuze: "daarna beschermt het masker niet meer tot je er een nieuwe filter in steekt").
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "weapons")
    public static void gas_mask_keeps_the_gas_out_until_the_filter_is_used_up(GameTestHelper helper) {
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 6), "gas-mask");
        ItemStack mask = new ItemStack(GasRegistry.GAS_MASK.get());
        // Nog 1,5 seconde gas over.
        float left = 30.0f / (ImtConfig.Weapons.GAS_FILTER_SECONDS * 20);
        GasMasks.setFilter(mask, left);
        check(Gear.setMask(player, mask), "Het masker past niet in het maskervakje");
        check(GasMasks.protects(player), "Een masker met filter beschermt niet");
        helper.runAfterDelay(SPAWN_INVULNERABLE_TICKS, () -> {
            player.setHealth(20.0f);
            poison(helper, new Vec3(6.5, 2.0, 7.5), 2);
        });
        // Het gas staat er een paar tellen, maar de filter hield het nog tegen.
        helper.runAfterDelay(SPAWN_INVULNERABLE_TICKS + 2 + 22, () -> {
            check(PoisonGas.inGas(helper.getLevel(), player.getEyePosition()), "De speler staat niet in het gas");
            check(player.getHealth() >= 20.0f && !player.hasEffect(MobEffects.POISON), "Met een werkend masker kreeg hij toch gif");
            check(GasMasks.filter(Gear.mask(player)) < left, "De filter liep niet leeg in het gas");
        });
        helper.runAfterDelay(SPAWN_INVULNERABLE_TICKS + 2 + 100, () -> {
            check(GasMasks.filter(Gear.mask(player)) <= 0, "De filter is na zijn tijd in het gas niet op");
            check(!GasMasks.protects(player), "Een masker met een lege filter beschermt nog");
            check(player.getHealth() < 20.0f && player.hasEffect(MobEffects.POISON), "Met een lege filter kreeg hij geen gif");
            grenades(helper, GasRegistry.POISON_GRENADE_ENTITY.get()).forEach(GrenadeEntity::discard);
            helper.succeed();
        });
    }

    /**
     * Een Poison Grenade die opgeslagen wordt terwijl hij al een tijdje gas maakt (zijn chunk gaat uit beeld), gaat na het laden
     * verder met dezelfde wolk (niet een tweede, en even oud als hij was); ook als hij geladen en meteen weer opgeslagen wordt
     * zonder te tikken (aan de rand van de zichtafstand) onthoudt hij zijn wolk. Was de server intussen herstart (geen wolk
     * meer van hem), dan zet hij zijn wolk terug; en is de tijd van zijn wolk al voorbij, dan is hij weg (geen dode granaat die
     * blijft liggen). Zijn wolk herkent hij aan zijn UUID, niet aan de plek.
     */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "weapons")
    public static void a_gassing_grenade_resumes_after_loading(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RollingGrenade grenade = poison(helper, new Vec3(4.5, 2.0, 4.5), 1);
        helper.startSequence()
                .thenWaitUntil(() -> check(grenade.isSmoking(), "De Poison Grenade begon geen gas te maken"))
                // Een tijdje in zijn wolk: zijn leeftijd moet het laden overleven (na het laden telt een wezen opnieuw vanaf 0).
                .thenIdle(12)
                .thenExecute(() -> {
                    int age = grenade.smokingFor();
                    java.util.UUID id = grenade.getUUID();
                    CompoundTag saved = new CompoundTag();
                    grenade.saveWithoutId(saved);
                    check(saved.contains("CloudStart"), "Een granaat die gas maakt, onthoudt niet wanneer zijn wolk begon");
                    grenade.discard();
                    // 0. Geladen maar nog niet getikt, en zo weer opgeslagen: hij onthoudt zijn wolk nog.
                    RollingGrenade idle = new RollingGrenade(GasRegistry.POISON_GRENADE_ENTITY.get(), level);
                    idle.load(saved);
                    CompoundTag again = new CompoundTag();
                    idle.saveWithoutId(again);
                    check(again.contains("CloudStart") && again.getLong("CloudStart") == saved.getLong("CloudStart"),
                            "Een granaat die geladen maar nog niet getikt werd, vergat zijn wolk bij het opnieuw opslaan");
                    // 1. Zijn chunk was even weg: dezelfde wolk hangt er nog.
                    RollingGrenade back = new RollingGrenade(GasRegistry.POISON_GRENADE_ENTITY.get(), level);
                    back.load(saved);
                    level.addFreshEntity(back);
                    // 2. Na een herstart (hier: een andere granaat op een andere plek, zonder wolk) zet hij zijn wolk terug.
                    Vec3 elsewhere = helper.absoluteVec(new Vec3(12.5, 2.0, 12.5));
                    CompoundTag moved = saved.copy();
                    moved.remove("UUID");
                    ListTag pos = new ListTag();
                    pos.add(net.minecraft.nbt.DoubleTag.valueOf(elsewhere.x));
                    pos.add(net.minecraft.nbt.DoubleTag.valueOf(elsewhere.y));
                    pos.add(net.minecraft.nbt.DoubleTag.valueOf(elsewhere.z));
                    moved.put("Pos", pos);
                    moved.putDouble("CloudX", elsewhere.x);
                    moved.putDouble("CloudY", elsewhere.y + 0.5);
                    moved.putDouble("CloudZ", elsewhere.z);
                    RollingGrenade restarted = new RollingGrenade(GasRegistry.POISON_GRENADE_ENTITY.get(), level);
                    restarted.load(moved);
                    level.addFreshEntity(restarted);
                    // 3. Zijn wolk is al lang op: dan is hij weg.
                    CompoundTag old = saved.copy();
                    old.remove("UUID");
                    old.putLong("CloudStart", level.getGameTime() - PoisonGas.ticks() - 5);
                    RollingGrenade stale = new RollingGrenade(GasRegistry.POISON_GRENADE_ENTITY.get(), level);
                    stale.load(old);
                    level.addFreshEntity(stale);
                    helper.runAfterDelay(3, () -> {
                        check(back.isSmoking() && back.smokingFor() >= age,
                                "Na het laden maakt de granaat geen gas meer, of is hij jonger: " + back.smokingFor() + " (was " + age + ")");
                        long mine = PoisonGas.clouds(level).stream().filter(cloud -> id.equals(cloud.source())).count();
                        check(mine == 1, "Na het laden heeft de granaat " + mine + " wolken (moet er één zijn)");
                        check(restarted.isSmoking() && PoisonGas.inGas(level, elsewhere.add(0, 0.5, 0)),
                                "Na een herstart zette de granaat zijn wolk niet terug");
                        check(stale.isRemoved(), "Een granaat waarvan de wolk al op is, bleef liggen");
                        back.discard();
                        restarted.discard();
                        helper.succeed();
                    });
                });
    }

    // ================================================================ Het lichaam van een speler

    /**
     * Het lichaam van een speler heeft een vakje voor zijn gasmasker: "Everything back" zet het terug in het maskervakje (met
     * zijn halve filter). En wat maar half in je inventaris past, blijft voor de rest in het lichaam: vroeger kreeg je dat deel
     * dubbel (Minecraft's Inventory.add zegt false als maar een deel paste, en de hele stapel bleef in het lichaam).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "bodies")
    public static void body_gives_back_the_gas_mask_and_keeps_what_does_not_fit(GameTestHelper helper) {
        check(!Gear.curios(), "Deze test is voor zonder Curios");
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 2, 3), "gas-body-owner");
        // Een testspeler heeft de rechten van creative: dan slikt zijn inventaris alles (en is er niets te tellen).
        owner.getAbilities().instabuild = false;
        com.senne.imttech.body.PlayerBodyEntity body = com.senne.imttech.backpack.BackpackRegistry.PLAYER_BODY.get()
                .create(helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.0, 4.5));
        body.moveTo(at.x, at.y, at.z, 0, 0);
        body.setOwner(owner.getUUID(), owner.getGameProfile().getName());
        ItemStack mask = new ItemStack(GasRegistry.GAS_MASK.get());
        GasMasks.setFilter(mask, 0.5f);
        body.loot().setItem(com.senne.imttech.body.PlayerBodyEntity.MASK, mask);
        body.loot().setItem(com.senne.imttech.body.PlayerBodyEntity.EXTRA, new ItemStack(net.minecraft.world.item.Items.ARROW, 16));
        helper.getLevel().addFreshEntity(body);
        // Een volle inventaris, op één stapel van 60 pijlen na: daar passen er nog 4 bij.
        for (int i = 0; i < 36; i++) {
            owner.getInventory().setItem(i, new ItemStack(net.minecraft.world.item.Items.STONE, 64));
        }
        owner.getInventory().setItem(5, new ItemStack(net.minecraft.world.item.Items.ARROW, 60));
        com.senne.imttech.body.PlayerBodies.restore(owner, body);
        check(GasMasks.isMask(Gear.mask(owner)) && Math.abs(GasMasks.filter(Gear.mask(owner)) - 0.5f) < 1.0e-4,
                "Het gasmasker ging niet terug in het maskervakje (met zijn halve filter)");
        check(body.loot().getItem(com.senne.imttech.body.PlayerBodyEntity.MASK).isEmpty(), "Het gasmasker bleef ook in het lichaam");
        int carried = owner.getInventory().countItem(net.minecraft.world.item.Items.ARROW);
        ItemStack left = body.loot().getItem(com.senne.imttech.body.PlayerBodyEntity.EXTRA);
        check(carried == 64 && left.is(net.minecraft.world.item.Items.ARROW) && left.getCount() == 12,
                "Van de 16 pijlen pasten er 4: in je inventaris " + carried + ", in het lichaam " + left.getCount() + " (moet 64 en 12)");
        helper.succeed();
    }

    // ================================================================ Het maskervakje en de filter

    /**
     * Het maskervakje (jouw keuze: een eigen vakje naast je helm): klikken met een masker zet het erin, met een filter draai je
     * die in het masker (alleen als zijn filter niet vol is), met een lege muis pak je het. Rechtsklik met een masker zet het op,
     * rechtsklik met een filter vervangt die van je masker, en een filter op een masker in je inventaris klikken ook.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "guns")
    public static void gas_mask_slot_and_filters(GameTestHelper helper) {
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 4), "gas-mask-slot");
        // Een testspeler komt in de wereld met de spelmodus van de testserver (creative): dan raakt een item nooit op.
        player.getAbilities().instabuild = false;
        var menu = player.inventoryMenu;
        player.containerMenu = menu;
        // Een masker in het vakje zetten.
        menu.setCarried(new ItemStack(GasRegistry.GAS_MASK.get()));
        Gear.click(player, Gear.MASK);
        check(GasMasks.isMask(Gear.mask(player)) && menu.getCarried().isEmpty(), "Het masker ging niet in het maskervakje");
        check(player.getData(com.senne.imttech.registry.ModAttachments.GEAR).size() == Gear.SLOTS, "Het rijtje uitrusting groeide niet mee");
        // Een halve filter: een nieuwe erin klikken.
        ItemStack worn = Gear.mask(player);
        GasMasks.setFilter(worn, 0.3f);
        Gear.setMask(player, worn);
        menu.setCarried(new ItemStack(GasRegistry.GAS_FILTER.get(), 2));
        Gear.click(player, Gear.MASK);
        check(GasMasks.filter(Gear.mask(player)) >= 1.0f, "De nieuwe filter ging niet in het masker");
        check(menu.getCarried().getCount() == 1, "De filter werd niet gebruikt");
        // Nog eens: de filter is vol, er gebeurt niets.
        Gear.click(player, Gear.MASK);
        check(menu.getCarried().getCount() == 1 && GasMasks.isMask(Gear.mask(player)), "Een volle filter werd toch vervangen");
        // Met een lege muis pak je het masker.
        menu.setCarried(ItemStack.EMPTY);
        Gear.click(player, Gear.MASK);
        check(Gear.mask(player).isEmpty() && GasMasks.isMask(menu.getCarried()), "Met een lege muis pakte je het masker niet");
        // Rechtsklik met het masker: het gaat op.
        menu.setCarried(ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GasRegistry.GAS_MASK.get()));
        Item maskItem = GasRegistry.GAS_MASK.get();
        InteractionResultHolder<ItemStack> on = maskItem.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, on.getObject());
        check(GasMasks.isMask(Gear.mask(player)) && player.getMainHandItem().isEmpty(), "Rechtsklik met het masker zette het niet op");
        // Rechtsklik met een filter vervangt de filter van je masker (als die niet vol is).
        worn = Gear.mask(player);
        GasMasks.setFilter(worn, 0.0f);
        Gear.setMask(player, worn);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GasRegistry.GAS_FILTER.get(), 3));
        ((GasFilterItem) GasRegistry.GAS_FILTER.get()).use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        check(GasMasks.filter(Gear.mask(player)) >= 1.0f && player.getMainHandItem().getCount() == 2,
                "Rechtsklik met een filter vervangt de lege filter niet");
        // Een filter op een masker in je inventaris klikken.
        ItemStack loose = new ItemStack(GasRegistry.GAS_MASK.get());
        GasMasks.setFilter(loose, 0.5f);
        player.getInventory().setItem(9, loose);
        menu.setCarried(new ItemStack(GasRegistry.GAS_FILTER.get()));
        menu.clicked(9, 0, ClickType.PICKUP, player);
        check(GasMasks.filter(player.getInventory().getItem(9)) >= 1.0f && menu.getCarried().isEmpty(),
                "Een filter op een masker in je inventaris klikken werkt niet");
        check(player.getInventory().getItem(9).getItem() instanceof GasMaskItem, "Het masker en de filter ruilden van plek");
        helper.succeed();
    }
}
