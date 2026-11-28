package com.senne.imttech.guns;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.network.FirearmActionPayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.registry.ModSounds;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * De server-kant van de vuurwapens (hoofdstuk 52): de trekker, de kamer en het magazijn, slijtage en storingen, en
 * alle handelingen die even duren (herladen, een tap-rack, een patroon in de kamer, een magazijn vullen). Jouw spel
 * stuurt alleen "ik haal de trekker over" en "ik wil dit doen"; hier beslissen we of dat kan, en we zeggen terug hoe
 * lang het duurt (zie FirearmActionPayload), zodat de animatie even lang loopt.
 *
 * <b>Een schot</b>: zit er een patroon in de kamer, dan gaat hij af (soms niet: een ketser, dan staat de slagpin op
 * een slechte patroon en moet je een tap-rack doen). De huls springt er rechts uit ({@link CasingEntity}), het
 * magazijn duwt de volgende patroon in de kamer. Soms blijft de huls klem zitten (een "stovepipe"): ook een tap-rack.
 * Elk schot heeft per onderdeel een kans om een punt te slijten (van zijn materiaal); versleten onderdelen geven meer
 * storingen, en een kapot onderdeel legt het wapen stil tot je het vervangt op de Gunsmith Table.
 *
 * <b>Herladen</b> (jouw keuze): met een magazijnpouch kies je een magazijn uit de pouch (hoofdstuk 52, stap 2). Zonder
 * pouch: R gooit het magazijn eruit (het komt in je inventaris), je scrolt naar een magazijn, rechtsklik duwt het in
 * het wapen, en als je het wapen weer pakt, laat je de slede los. Dat duurt langer, en zo hoort het.
 *
 * <b>Unload</b> (hoofdstuk 54, jouw wens): <b>U</b> met het wapen gooit het magazijn eruit (ook met een pouch: het gaat
 * erin als er plek is, anders in je inventaris); zonder magazijn trekt U de patroon uit de kamer. <b>U met een magazijn in
 * je hand</b> haalt er één patroon uit (inhouden = doorgaan), in je inventaris.
 *
 * <b>Hoofdstuk 103</b> (de grote update): meer wapens ({@link FirearmType}), elk met zijn kaliber en zijn werking.
 * <ul>
 *   <li><b>De keuzeschakelaar</b> (X): safe, één schot, drie schoten of automatisch. Op "safe" schiet het wapen niet.
 *       Automatisch en drie schoten doet jouw spel (het haalt de trekker telkens opnieuw over); hier telt alleen dat er
 *       genoeg tijd tussen twee schoten zit.</li>
 *   <li><b>Zelf doorladen</b> (jouw keuze: "je moet na elk schot op R drukken ... bij wapens die niet semi-auto zijn"):
 *       bij een grendel (de AWP) of een pomp (de Remington 870) blijft de lege huls na het schot in de kamer. R laadt
 *       door: de huls eruit, de volgende patroon erin ({@link ActionKind#CYCLE}). Een storing gebeurt daar bij het
 *       doorladen: de huls zit vast, nog eens R.</li>
 *   <li><b>De buis</b> van de 870: geen magazijn; R duwt er een patroon in ({@link ActionKind#LOAD_TUBE}), U haalt er
 *       een uit.</li>
 *   <li><b>Hagel</b>: een shotgun schiet meer korrels per schot, die uit elkaar waaieren.</li>
 * </ul>
 */
public final class Firearms {
    private Firearms() {}

    /** Hoe ver (graden) je eigen kijkrichting mag afwijken van wat de server denkt. */
    private static final double MAX_AIM_DIFFERENCE = 25;

    /** Wat er gebeurde toen je de trekker overhaalde (voor de tests). SAFE (hoofdstuk 103): de schakelaar staat op safe. */
    public enum Result { FIRED, NO_GUN, INCOMPLETE, BROKEN, JAMMED, TOO_SOON, EMPTY, BUSY, MISFIRE, SAFE }

    /**
     * De handelingen die even duren. Dezelfde volgorde als in jouw spel (client/guns/FirearmControl). Nieuwe komen
     * ONDERAAN: het nummer gaat over het netwerk.
     */
    public enum ActionKind {
        /** R zonder pouch: het magazijn eruit, in je inventaris. */
        EJECT_MAG,
        /** Rechtsklik met een magazijn: in het wapen in je werkbalk dat er geen heeft. */
        INSERT_MAG,
        /** De slede loslaten: de eerste patroon uit het magazijn gaat in de kamer (vanzelf, als dat nodig is). */
        SLIDE_RELEASE,
        /** R bij een storing: op het magazijn tikken en de slede rakken. */
        TAP_RACK,
        /** Sneak + R: met de hand één patroon in de kamer steken (ook zonder magazijn). */
        CHAMBER_ROUND,
        /** R met een magazijn in je hand: één patroon erin duwen. */
        LOAD_ROUND,
        /** R met een magazijnpouch: dit magazijn uit de pouch erin (stap 2). */
        RELOAD_POUCH,
        /** Trekken uit de holster (stap 2). */
        DRAW,
        /** U met een magazijn in je hand: één patroon eruit (hoofdstuk 54). */
        UNLOAD_ROUND,
        /** U met een wapen zonder magazijn: de slede naar achteren, de patroon uit de kamer (hoofdstuk 54). */
        UNLOAD_CHAMBER,
        /** Hoofdstuk 103: R met een grendel of een pomp: doorladen (de lege huls eruit, de volgende patroon erin). */
        CYCLE,
        /** Hoofdstuk 103: R met de Remington 870: één patroon in de buis duwen. */
        LOAD_TUBE,
        /** Hoofdstuk 103: U met de Remington 870: één patroon uit de buis. */
        UNLOAD_TUBE,
        /** Hoofdstuk 103: X: de keuzeschakelaar één stand verder. Duurt niet: het gebeurt meteen. */
        SELECT_FIRE
    }

    /** Het extra getal bij DRAW (hoofdstuk 55): uit de holster, of van je sling (dat duurt langer). */
    public static final int DRAW_FROM_HOLSTER = 0;
    public static final int DRAW_FROM_SLING = 1;
    /**
     * Het extra getal bij LOAD_ROUND en UNLOAD_ROUND (hoofdstuk 67): de patroon komt uit een Ammo Box (of gaat erin),
     * niet uit je inventaris. Welke doos onthoudt armory/AmmoBoxes.
     */
    public static final int FROM_BOX = 1;
    /** Het extra getal bij RELOAD_POUCH (hoofdstuk 67): het magazijn komt uit een Ammo Box, niet uit een vakje van je pouch. */
    public static final int BOX_SLOT = -2;
    /**
     * Het extra getal bij EJECT_MAG (hoofdstuk 162, jouw melding: "een mag die je unload uit je gun moet niet naar je mag
     * pouch gaan, een reload via de magpouch wel want dan wissel je die mags"): dit is de unload (U). Het magazijn gaat dan
     * in je inventaris (op de grond als die vol is), nooit in je pouch. Zonder dit getal (R) gaat het zoals altijd.
     */
    public static final int TO_INVENTORY = 1;

    /** Een handeling die bezig is: wat, in welk vakje het item zit waarmee je bezig bent, iets extra, en wanneer klaar. */
    private record Action(ActionKind kind, int slot, int arg, long done) {}

    /** Wanneer (speltijd) elke speler weer mag schieten. */
    private static final Map<UUID, Long> NEXT_SHOT = new HashMap<>();
    private static final Map<UUID, Action> ACTIONS = new HashMap<>();
    /** In welk vakje elke speler het laatst een vuurwapen vasthield (daar gaat een magazijn bij voorkeur in). */
    private static final Map<UUID, Integer> LAST_GUN_SLOT = new HashMap<>();

    // ================================================================ De trekker

    /** De trekker overhalen van het wapen in je hand, kijkend naar ({@code yaw}, {@code pitch}). */
    public static Result fire(ServerPlayer player, float yaw, float pitch, boolean aiming) {
        ItemStack gun = player.getMainHandItem();
        FirearmType type = FirearmItem.typeOf(gun);
        if (type == null || player.isSpectator()) {
            return Result.NO_GUN;
        }
        if (ACTIONS.containsKey(player.getUUID())) {
            return Result.BUSY;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        GunParts parts = FirearmItem.parts(gun);
        if (!parts.complete()) {
            tell(player, Component.translatable("gun.imttech.incomplete", parts.missing().size()));
            return Result.INCOMPLETE;
        }
        List<GunPart> broken = parts.broken();
        if (!broken.isEmpty()) {
            tell(player, Component.translatable("gun.imttech.broken", broken.getFirst().text(type)));
            click(player);
            return Result.BROKEN;
        }
        // Hoofdstuk 103: de schakelaar op safe: de trekker doet niets.
        if (FirearmItem.fireMode(gun) == FirearmType.FireMode.SAFE) {
            tell(player, Component.translatable("gun.imttech.safe"));
            return Result.SAFE;
        }
        if (FirearmItem.jam(gun) != FirearmItem.JAM_NONE) {
            tell(player, Component.translatable("gun.imttech.jammed"));
            click(player);
            return Result.JAMMED;
        }
        Long next = NEXT_SHOT.get(player.getUUID());
        if (next != null && now < next - 1) {
            return Result.TOO_SOON; // één tick speling: je spel en de server lopen niet precies gelijk
        }
        NEXT_SHOT.put(player.getUUID(), now + type.interval());
        if (!FirearmItem.chambered(gun)) {
            if (type.manual() && FirearmItem.spent(gun)) {
                tell(player, Component.translatable("gun.imttech.cycle_first"));
            }
            click(player);
            return Result.EMPTY;
        }
        RandomSource random = player.getRandom();
        // Een ketser: de slagpin slaat, de patroon gaat niet af. Hij blijft in de kamer tot je een tap-rack doet.
        if (random.nextFloat() * 100 < misfireChance(parts)) {
            FirearmItem.setJam(gun, FirearmItem.JAM_MISFIRE);
            click(player);
            tell(player, Component.translatable("gun.imttech.misfire"));
            return Result.MISFIRE;
        }

        // Het schot.
        FirearmItem.setChambered(gun, false);
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        Vec3 server = player.getViewVector(1.0f);
        if (Math.toDegrees(Math.acos(Mth.clamp(look.dot(server), -1, 1))) > MAX_AIM_DIFFERENCE) {
            look = server;
        }
        // Hoofdstuk 103, stap 5: een kijker maakt een gericht schot preciezer (vanuit de heup helpt hij niet).
        double spread = Math.toRadians(type.spread(aiming) * (1 + 0.5f * parts.wornFactor(GunPart.BARREL))
                * GunSkillHooks.spreadFactor(player, type) * (aiming ? FirearmItem.aimSpreadFactor(gun) : 1));
        // Stap 6: een demper remt de kogel een tikje af.
        float damage = type.damage() * parts.materialOf(GunPart.BARREL).damageFactor() * FirearmItem.damageFactor(gun);
        damage *= 1 - 0.2f * Math.min(1, parts.wornFactor(GunPart.BARREL) / Math.max(0.01f, ImtConfig.Guns.WORN_JAM_FACTOR));
        // Hoofdstuk 103: hagel is een bundel korrels: één richting voor het schot, en elke korrel waaiert er nog wat af.
        Vec3 aim = scatter(look, spread, random);
        int pellets = type.pellets();
        double fan = Math.toRadians(Math.max(0, ImtConfig.Guns.PELLET_SPREAD));
        for (int i = 0; i < pellets; i++) {
            BulletEntity.shoot(level, player, type, damage, pellets == 1 ? aim : scatter(aim, fan, random));
        }
        shotSound(level, player, type, FirearmItem.suppressed(gun), player.getX(), player.getEyeY(), player.getZ(),
                SoundSource.PLAYERS, 0.95f + random.nextFloat() * 0.1f);
        // Hoofdstuk 60: de bewakers horen het (door de hele bunker); met een demper veel minder ver (stap 6).
        com.senne.imttech.raven.Noises.make(level, player.position(), type.noise() * FirearmItem.noiseFactor(gun),
                com.senne.imttech.raven.Noises.Kind.SHOT, player);
        if (player.isSprinting()) {
            player.setSprinting(false);
        }
        GunSkillHooks.fired(player);

        // Slijtage: elk onderdeel een kans (van zijn materiaal) op een punt minder.
        GunParts worn = parts;
        for (GunPart part : GunPart.values()) {
            PartState state = worn.get(part);
            if (state != null && random.nextFloat() * 100 < state.material().wearChance()) {
                worn = worn.with(part, state.worn1());
            }
        }
        if (worn != parts) {
            FirearmItem.setParts(gun, worn);
            List<GunPart> nowBroken = worn.broken();
            if (!nowBroken.isEmpty()) {
                tell(player, Component.translatable("gun.imttech.just_broke", nowBroken.getFirst().text(type)));
            }
        }
        if (type.manual()) {
            // Een grendel of een pomp (jouw keuze): de lege huls blijft in de kamer tot je R drukt.
            FirearmItem.setSpent(gun, true);
            return Result.FIRED;
        }
        // De huls eruit en de volgende patroon erin; of een storing: de huls blijft klem zitten.
        if (random.nextFloat() * 100 < jamChance(worn)) {
            FirearmItem.setJam(gun, FirearmItem.JAM_STOVEPIPE);
            tell(player, Component.translatable("gun.imttech.stovepipe"));
        } else {
            CasingEntity.eject(level, player, type.caliber);
            if (FirearmItem.takeRoundFromMagazine(gun)) {
                FirearmItem.setChambered(gun, true);
            }
        }
        return Result.FIRED;
    }

    /** Zoveel procent kans per schot op een ketser: de slagpin en de trekker. */
    public static float misfireChance(GunParts parts) {
        return ImtConfig.Guns.MISFIRE_CHANCE * parts.materialOf(GunPart.STRIKER).reliability()
                * (1 + parts.wornFactor(GunPart.STRIKER) + parts.wornFactor(GunPart.TRIGGER));
    }

    /** Zoveel procent kans per schot dat de huls klem blijft zitten: de veren en de slede. */
    public static float jamChance(GunParts parts) {
        return ImtConfig.Guns.JAM_CHANCE * parts.materialOf(GunPart.SPRINGS).reliability()
                * (1 + parts.wornFactor(GunPart.SPRINGS) + parts.wornFactor(GunPart.SLIDE));
    }

    /** Een richting een stukje willekeurig opzij (hooguit {@code spread} radialen). */
    private static Vec3 scatter(Vec3 look, double spread, RandomSource random) {
        if (spread <= 0) {
            return look;
        }
        Vec3 up = Math.abs(look.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(up).normalize();
        Vec3 down = look.cross(right).normalize();
        double angle = random.nextDouble() * Math.PI * 2;
        double off = spread * Math.sqrt(random.nextDouble());
        Vec3 side = right.scale(Math.cos(angle)).add(down.scale(Math.sin(angle)));
        return look.scale(Math.cos(off)).add(side.scale(Math.sin(off))).normalize();
    }

    private static void click(ServerPlayer player) {
        player.serverLevel().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GLOCK_DRY.get(),
                SoundSource.PLAYERS, 0.6f, 1.0f);
    }

    private static void tell(ServerPlayer player, Component text) {
        player.displayClientMessage(text.copy().withStyle(ChatFormatting.RED), true);
    }

    // ================================================================ De handelingen

    /** Is deze speler met iets bezig (dan kan hij niet schieten)? */
    public static boolean isBusy(ServerPlayer player) {
        return ACTIONS.containsKey(player.getUUID());
    }

    public static @Nullable ActionKind currentAction(ServerPlayer player) {
        Action action = ACTIONS.get(player.getUUID());
        return action == null ? null : action.kind();
    }

    /** Zo lang (ticks) duurt deze handeling voor deze speler met dit wapen (het materiaal van het frame telt mee). */
    public static int ticksFor(ServerPlayer player, ActionKind kind, @Nullable ItemStack gun) {
        return ticksFor(player, kind, 0, gun);
    }

    /**
     * Hetzelfde, met het extra getal van de handeling ({@code arg}: bij DRAW of je uit de holster of van je sling trekt).
     * Sinds hoofdstuk 55 kan het "wapen" ook een lasergeweer zijn (trekken): dan telt zijn frame mee.
     */
    public static int ticksFor(ServerPlayer player, ActionKind kind, int arg, @Nullable ItemStack gun) {
        FirearmType type = gun == null ? null : FirearmItem.typeOf(gun);
        float base = switch (kind) {
            case EJECT_MAG -> ImtConfig.Guns.EJECT_TICKS;
            case INSERT_MAG -> ImtConfig.Guns.INSERT_TICKS;
            // Hoofdstuk 103: elk wapen laadt op zijn eigen tempo door (de slede, de spanhendel, de grendel, de pomp).
            case SLIDE_RELEASE, CYCLE -> type == null ? ImtConfig.Guns.SLIDE_TICKS : type.cycleTicks();
            case TAP_RACK -> ImtConfig.Guns.TAP_RACK_TICKS;
            case CHAMBER_ROUND -> ImtConfig.Guns.CHAMBER_TICKS;
            case LOAD_ROUND -> ImtConfig.Guns.LOAD_ROUND_TICKS;
            case RELOAD_POUCH -> ImtConfig.Guns.POUCH_RELOAD_TICKS;
            case DRAW -> arg == DRAW_FROM_SLING ? ImtConfig.Guns.SLING_DRAW_TICKS : ImtConfig.Guns.DRAW_TICKS;
            case UNLOAD_ROUND -> ImtConfig.Guns.UNLOAD_ROUND_TICKS;
            case UNLOAD_CHAMBER -> ImtConfig.Guns.UNLOAD_CHAMBER_TICKS;
            case LOAD_TUBE -> ImtConfig.Guns.LOAD_SHELL_TICKS;
            case UNLOAD_TUBE -> ImtConfig.Guns.UNLOAD_SHELL_TICKS;
            case SELECT_FIRE -> 1;
        };
        float factor = 1;
        if (type != null && kind != ActionKind.LOAD_ROUND && kind != ActionKind.UNLOAD_ROUND) {
            factor *= FirearmItem.parts(gun).materialOf(GunPart.FRAME).handlingFactor();
        }
        if (gun != null && kind == ActionKind.DRAW) {
            // Hoofdstuk 103, stap 6: met een schuine greep trek je het wapen sneller (stap 7: ook een lasergeweer).
            factor /= Math.max(0.1f, FirearmItem.drawSpeedFactor(gun));
        }
        if (gun != null && com.senne.imttech.weapons.LaserGunItem.typeOf(gun) != null) {
            factor *= com.senne.imttech.weapons.LaserGuns.handlingFactor(gun);
        }
        factor *= GunSkillHooks.timeFactor(player, kind, gun);
        return Math.max(1, Math.round(base * factor));
    }

    /**
     * Jouw spel vraagt een handeling (R, sneak + R, of een keuze uit de pouch). Geeft true als hij begint; dan krijgt
     * jouw spel ook een bericht met hoe lang hij duurt. Anders een bericht met 0 ticks (en meestal een reden onderaan
     * je scherm).
     */
    public static boolean request(ServerPlayer player, ActionKind kind, int arg) {
        boolean started = switch (kind) {
            case EJECT_MAG -> ejectMagazine(player, arg == TO_INVENTORY);
            case TAP_RACK -> tapRack(player);
            case CHAMBER_ROUND -> chamberRound(player);
            case LOAD_ROUND -> loadRound(player);
            case RELOAD_POUCH -> GunGearHooks.reloadFromPouch(player, arg);
            case UNLOAD_ROUND -> unloadRound(player);
            case UNLOAD_CHAMBER -> unloadChamber(player);
            case CYCLE -> cycle(player);
            case LOAD_TUBE -> loadTube(player);
            case UNLOAD_TUBE -> unloadTube(player);
            case SELECT_FIRE -> {
                selectFire(player);
                yield false; // duurt niet: je spel hoeft op niets te wachten
            }
            case INSERT_MAG, SLIDE_RELEASE, DRAW -> false; // die beginnen niet op verzoek
        };
        if (!started) {
            ModNetwork.sendTo(player, new FirearmActionPayload(kind.ordinal(), arg, 0));
        }
        return started;
    }

    /**
     * Een handeling beginnen met het item in het gekozen vakje; jouw spel hoort hoe lang het duurt. Sinds hoofdstuk 67
     * ook vanuit een Ammo Box (armory/AmmoBoxes), met {@link #FROM_BOX} of {@link #BOX_SLOT} als extra getal.
     */
    public static boolean start(ServerPlayer player, ActionKind kind, int slot, int arg, @Nullable ItemStack gun) {
        if (ACTIONS.containsKey(player.getUUID())) {
            return false;
        }
        int ticks = ticksFor(player, kind, arg, gun);
        ACTIONS.put(player.getUUID(), new Action(kind, slot, arg, player.serverLevel().getGameTime() + ticks));
        ModNetwork.sendTo(player, new FirearmActionPayload(kind.ordinal(), arg, ticks));
        return true;
    }

    /** Het vuurwapen in je hand, of null. */
    private static @Nullable ItemStack heldGun(ServerPlayer player) {
        ItemStack gun = player.getMainHandItem();
        return FirearmItem.typeOf(gun) == null ? null : gun;
    }

    /** R zonder pouch, of U (dan {@code toInventory}, zie {@link #TO_INVENTORY}): het magazijn eruit. */
    private static boolean ejectMagazine(ServerPlayer player, boolean toInventory) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player)) {
            return false;
        }
        FirearmType type = FirearmItem.typeOf(gun);
        if (type.tube()) {
            return false; // een buis haal je er niet uit (hoofdstuk 103): U haalt er een patroon uit
        }
        if (!FirearmItem.hasMagazine(gun)) {
            tell(player, Component.translatable("gun.imttech.no_magazine_hint"));
            return false;
        }
        sound(player, type.magOutSound(), 0.8f);
        return start(player, ActionKind.EJECT_MAG, player.getInventory().selected, toInventory ? TO_INVENTORY : 0, gun);
    }

    /** Rechtsklik met een magazijn in je hand: in het wapen in je werkbalk dat er geen heeft. */
    public static boolean insertMagazine(ServerPlayer player, InteractionHand hand) {
        ItemStack magazine = player.getItemInHand(hand);
        FirearmType type = MagazineItem.typeOf(magazine);
        if (type == null || isBusy(player) || hand != InteractionHand.MAIN_HAND) {
            return false;
        }
        int gunSlot = gunWithoutMagazine(player, type);
        if (gunSlot < 0) {
            tell(player, Component.translatable("gun.imttech.no_gun_for_magazine"));
            return false;
        }
        ItemStack gun = player.getInventory().getItem(gunSlot);
        sound(player, type.magInSound(), 0.8f);
        return start(player, ActionKind.INSERT_MAG, player.getInventory().selected, gunSlot, gun);
    }

    /** Het vakje met een wapen van dit soort zonder magazijn: eerst waar je het laatst een wapen vasthield, dan de werkbalk, dan de rest. */
    private static int gunWithoutMagazine(ServerPlayer player, FirearmType type) {
        Inventory inventory = player.getInventory();
        Integer last = LAST_GUN_SLOT.get(player.getUUID());
        if (last != null && fitsMagazine(inventory.getItem(last), type)) {
            return last;
        }
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            if (fitsMagazine(inventory.getItem(slot), type)) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean fitsMagazine(ItemStack gun, FirearmType type) {
        return FirearmItem.typeOf(gun) == type && !FirearmItem.hasMagazine(gun);
    }

    /** R bij een storing: een tap-rack. */
    private static boolean tapRack(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player) || FirearmItem.jam(gun) == FirearmItem.JAM_NONE) {
            return false;
        }
        sound(player, ModSounds.TAP_RACK.get(), 0.9f);
        return start(player, ActionKind.TAP_RACK, player.getInventory().selected, 0, gun);
    }

    /** Sneak + R: met de hand een patroon in de kamer. */
    private static boolean chamberRound(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player)) {
            return false;
        }
        if (FirearmItem.chambered(gun) || FirearmItem.jam(gun) != FirearmItem.JAM_NONE) {
            return false;
        }
        if (!FirearmItem.parts(gun).complete()) {
            tell(player, Component.translatable("gun.imttech.incomplete", FirearmItem.parts(gun).missing().size()));
            return false;
        }
        FirearmType type = FirearmItem.typeOf(gun);
        if (findRound(player, type.caliber) < 0) {
            tell(player, Component.translatable("gun.imttech.no_rounds_of", type.caliber.text()));
            return false;
        }
        sound(player, type.rackSound(), 0.7f);
        return start(player, ActionKind.CHAMBER_ROUND, player.getInventory().selected, 0, gun);
    }

    /** R met een magazijn in je hand: één patroon erin. */
    private static boolean loadRound(ServerPlayer player) {
        ItemStack magazine = player.getMainHandItem();
        FirearmType type = MagazineItem.typeOf(magazine);
        if (type == null || isBusy(player)) {
            return false;
        }
        if (MagazineItem.isFull(magazine)) {
            tell(player, Component.translatable("gun.imttech.magazine_full"));
            return false;
        }
        if (findRound(player, type.caliber) < 0) {
            tell(player, Component.translatable("gun.imttech.no_rounds_of", type.caliber.text()));
            return false;
        }
        return start(player, ActionKind.LOAD_ROUND, player.getInventory().selected, 0, null);
    }

    /** U met een magazijn in je hand: één patroon eruit (hoofdstuk 54). */
    private static boolean unloadRound(ServerPlayer player) {
        ItemStack magazine = player.getMainHandItem();
        if (MagazineItem.typeOf(magazine) == null || isBusy(player)) {
            return false;
        }
        if (MagazineItem.rounds(magazine) <= 0) {
            tell(player, Component.translatable("gun.imttech.magazine_empty"));
            return false;
        }
        return start(player, ActionKind.UNLOAD_ROUND, player.getInventory().selected, 0, null);
    }

    /** U met een wapen zonder magazijn: de patroon uit de kamer (hoofdstuk 54). Met een vol magazijn erin: eerst dat eruit. */
    private static boolean unloadChamber(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player)) {
            return false;
        }
        if (FirearmItem.jam(gun) != FirearmItem.JAM_NONE) {
            tell(player, Component.translatable("gun.imttech.jammed_unload"));
            return false;
        }
        if (FirearmItem.roundsInMagazine(gun) > 0) {
            tell(player, Component.translatable("gun.imttech.eject_first"));
            return false;
        }
        if (!FirearmItem.chambered(gun) && !FirearmItem.spent(gun)) {
            tell(player, Component.translatable("gun.imttech.nothing_to_unload"));
            return false;
        }
        sound(player, FirearmItem.typeOf(gun).rackSound(), 0.7f);
        return start(player, ActionKind.UNLOAD_CHAMBER, player.getInventory().selected, 0, gun);
    }

    // ================================================================ Hoofdstuk 103: doorladen, de buis, de schakelaar

    /** Moet (en kan) dit wapen met R doorgeladen worden: een grendel of pomp zonder scherpe patroon in de kamer, met patronen klaar? */
    public static boolean needsCycle(ItemStack gun) {
        FirearmType type = FirearmItem.typeOf(gun);
        return type != null && type.manual() && !FirearmItem.chambered(gun) && FirearmItem.jam(gun) == FirearmItem.JAM_NONE
                && (FirearmItem.roundsInMagazine(gun) > 0 || FirearmItem.spent(gun));
    }

    /** R met een grendel of een pomp: doorladen. */
    private static boolean cycle(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player) || !needsCycle(gun)) {
            return false;
        }
        if (!FirearmItem.works(gun)) {
            tell(player, Component.translatable("gun.imttech.incomplete", FirearmItem.parts(gun).missing().size()));
            return false;
        }
        sound(player, FirearmItem.typeOf(gun).rackSound(), 0.85f);
        return start(player, ActionKind.CYCLE, player.getInventory().selected, 0, gun);
    }

    /** R met de Remington 870: één patroon uit je inventaris in de buis. */
    private static boolean loadTube(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player)) {
            return false;
        }
        FirearmType type = FirearmItem.typeOf(gun);
        if (!type.tube() || FirearmItem.jam(gun) != FirearmItem.JAM_NONE) {
            return false;
        }
        if (FirearmItem.roundsInMagazine(gun) >= FirearmItem.capacity(gun)) {
            tell(player, Component.translatable("gun.imttech.tube_full"));
            return false;
        }
        if (findRound(player, type.caliber) < 0) {
            tell(player, Component.translatable("gun.imttech.no_rounds_of", type.caliber.text()));
            return false;
        }
        return start(player, ActionKind.LOAD_TUBE, player.getInventory().selected, 0, gun);
    }

    /** U met de Remington 870: één patroon uit de buis, in je inventaris. */
    private static boolean unloadTube(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player)) {
            return false;
        }
        FirearmType type = FirearmItem.typeOf(gun);
        if (!type.tube() || FirearmItem.roundsInMagazine(gun) <= 0) {
            return false;
        }
        return start(player, ActionKind.UNLOAD_TUBE, player.getInventory().selected, 0, gun);
    }

    /** X: de keuzeschakelaar één stand verder. Geeft de nieuwe stand, of null als dit wapen geen schakelaar heeft. */
    public static @Nullable FirearmType.FireMode selectFire(ServerPlayer player) {
        ItemStack gun = heldGun(player);
        if (gun == null || isBusy(player)) {
            return null;
        }
        FirearmType type = FirearmItem.typeOf(gun);
        if (!type.selectable()) {
            tell(player, Component.translatable("gun.imttech.no_selector", type.text()));
            return null;
        }
        FirearmType.FireMode mode = FirearmItem.nextFireMode(gun);
        sound(player, ModSounds.GUN_SELECTOR.get(), 0.6f);
        player.displayClientMessage(Component.translatable("gun.imttech.fire_mode", mode.text())
                .withStyle(mode == FirearmType.FireMode.SAFE ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
        return mode;
    }

    /** Het vakje met patronen van dit kaliber (niet je hand), of -1. */
    private static int findRound(ServerPlayer player, Caliber caliber) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            if (slot != inventory.selected && inventory.getItem(slot).is(caliber.round())) {
                return slot;
            }
        }
        return -1;
    }

    /** Eén patroon van dit kaliber uit je inventaris halen (geeft false als je er geen hebt). */
    private static boolean takeRound(ServerPlayer player, Caliber caliber) {
        int slot = findRound(player, caliber);
        if (slot < 0) {
            return false;
        }
        player.getInventory().getItem(slot).shrink(1);
        return true;
    }

    /** Zoveel 9mm-patronen heb je bij je (los). */
    public static int roundsCarried(ServerPlayer player) {
        return roundsCarried(player, Caliber.MM9);
    }

    /** Zoveel patronen van dit kaliber heb je bij je (los). */
    public static int roundsCarried(ServerPlayer player, Caliber caliber) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(caliber.round())) {
                count += stack.getCount();
            }
        }
        return count;
    }

    // ================================================================ Elke tick

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ItemStack held = player.getMainHandItem();
            if (FirearmItem.typeOf(held) != null) {
                LAST_GUN_SLOT.put(player.getUUID(), player.getInventory().selected);
            }
            Action action = ACTIONS.get(player.getUUID());
            if (action != null) {
                tickAction(player, action);
            } else if (FirearmItem.typeOf(held) != null && needsSlideRelease(held)) {
                // De slede staat open en er zit een vol magazijn in: loslaten (de eerste patroon gaat in de kamer).
                // Hoofdstuk 74: het eigen geluid van de slide stop (alleen de klap naar voren, niet heen en weer).
                sound(player, FirearmItem.typeOf(held).releaseSound(), 0.85f);
                start(player, ActionKind.SLIDE_RELEASE, player.getInventory().selected, 0, held);
            }
        }
        // Spelers die weg zijn vergeten.
        for (Iterator<UUID> it = ACTIONS.keySet().iterator(); it.hasNext(); ) {
            if (event.getServer().getPlayerList().getPlayer(it.next()) == null) {
                it.remove();
            }
        }
    }

    /**
     * Moet de slede nog losgelaten worden: kamer leeg, patronen in het magazijn, geen storing, alles heel? Alleen een
     * zelfladend wapen doet dat vanzelf; een grendel of een pomp laad je zelf door met R (hoofdstuk 103, jouw keuze).
     */
    private static boolean needsSlideRelease(ItemStack gun) {
        FirearmType type = FirearmItem.typeOf(gun);
        return type != null && !type.manual() && !FirearmItem.chambered(gun) && FirearmItem.roundsInMagazine(gun) > 0
                && FirearmItem.jam(gun) == FirearmItem.JAM_NONE && FirearmItem.works(gun);
    }

    private static void tickAction(ServerPlayer player, Action action) {
        Inventory inventory = player.getInventory();
        ItemStack held = player.getMainHandItem();
        boolean sameSlot = inventory.selected == action.slot();
        boolean stillValid = sameSlot && switch (action.kind()) {
            case LOAD_ROUND, UNLOAD_ROUND -> MagazineItem.typeOf(held) != null;
            case INSERT_MAG -> MagazineItem.typeOf(held) != null && FirearmItem.typeOf(inventory.getItem(action.arg())) != null;
            // Trekken (DRAW) kan sinds hoofdstuk 55 ook met een lasergeweer zijn.
            default -> FirearmItem.typeOf(held) != null
                    || (action.kind() == ActionKind.DRAW && com.senne.imttech.weapons.LaserGunItem.typeOf(held) != null);
        };
        if (!stillValid) {
            ACTIONS.remove(player.getUUID());
            ModNetwork.sendTo(player, new FirearmActionPayload(action.kind().ordinal(), action.arg(), 0));
            return;
        }
        if (player.serverLevel().getGameTime() < action.done()) {
            return;
        }
        ACTIONS.remove(player.getUUID());
        finish(player, action, held);
    }

    /** De handeling is klaar: nu gebeurt het echt. */
    private static void finish(ServerPlayer player, Action action, ItemStack held) {
        ServerLevel level = player.serverLevel();
        switch (action.kind()) {
            case EJECT_MAG -> {
                ItemStack magazine = FirearmItem.magazine(held);
                FirearmItem.setMagazine(held, ItemStack.EMPTY);
                // Hoofdstuk 162: de unload (U) legt het magazijn in je inventaris. Met R gaat het in je pouch als daar plek is.
                if (!magazine.isEmpty() && (action.arg() == TO_INVENTORY || !GunGearHooks.storeMagazine(player, magazine))) {
                    give(player, magazine);
                }
            }
            case INSERT_MAG -> {
                ItemStack gun = player.getInventory().getItem(action.arg());
                if (FirearmItem.typeOf(gun) == MagazineItem.typeOf(held) && !FirearmItem.hasMagazine(gun)) {
                    FirearmItem.setMagazine(gun, held);
                    player.getInventory().setItem(action.slot(), ItemStack.EMPTY);
                    GunSkillHooks.reloaded(player, gun);
                }
            }
            case SLIDE_RELEASE -> {
                if (needsSlideRelease(held) && FirearmItem.takeRoundFromMagazine(held)) {
                    FirearmItem.setChambered(held, true);
                }
            }
            case TAP_RACK -> {
                FirearmType type = FirearmItem.typeOf(held);
                int jam = FirearmItem.jam(held);
                FirearmItem.setJam(held, FirearmItem.JAM_NONE);
                if (jam == FirearmItem.JAM_STOVEPIPE) {
                    CasingEntity.eject(level, player, type.caliber);
                }
                // Een ketser gaat verloren (de slechte patroon valt eruit); de volgende komt uit het magazijn.
                FirearmItem.setChambered(held, false);
                FirearmItem.setSpent(held, false);
                if (FirearmItem.takeRoundFromMagazine(held)) {
                    FirearmItem.setChambered(held, true);
                }
                GunSkillHooks.cleared(player, held);
            }
            case CHAMBER_ROUND -> {
                FirearmType type = FirearmItem.typeOf(held);
                if (!FirearmItem.chambered(held) && takeRound(player, type.caliber)) {
                    // Zat er nog een lege huls in (een grendel of pomp): die valt er eerst uit.
                    if (FirearmItem.spent(held)) {
                        FirearmItem.setSpent(held, false);
                        CasingEntity.eject(level, player, type.caliber);
                    }
                    FirearmItem.setChambered(held, true);
                    sound(player, type.rackSound(), 0.8f);
                }
            }
            case LOAD_ROUND -> {
                // Hoofdstuk 67: uit een Ammo Box (rechtsklik inhouden met een magazijn), of uit je inventaris (R).
                boolean fromBox = action.arg() == FROM_BOX;
                FirearmType type = MagazineItem.typeOf(held);
                if (type != null && !MagazineItem.isFull(held)
                        && (fromBox ? com.senne.imttech.armory.AmmoBoxes.takeRound(player, type.caliber) : takeRound(player, type.caliber))) {
                    MagazineItem.setRounds(held, MagazineItem.rounds(held) + 1);
                    sound(player, ModSounds.GLOCK_ROUND_LOAD.get(), 0.7f);
                    GunSkillHooks.roundLoaded(player);
                }
            }
            case RELOAD_POUCH -> {
                if (action.arg() == BOX_SLOT) {
                    com.senne.imttech.armory.AmmoBoxes.finishMagSwap(player, held); // hoofdstuk 67: uit een Ammo Box
                } else {
                    GunGearHooks.finishPouchReload(player, held, action.arg());
                }
            }
            case DRAW -> GunSkillHooks.drawn(player, held);
            case UNLOAD_ROUND -> {
                int rounds = MagazineItem.rounds(held);
                FirearmType type = MagazineItem.typeOf(held);
                if (rounds > 0 && type != null) {
                    MagazineItem.setRounds(held, rounds - 1);
                    // Hoofdstuk 67: met sneak op een Ammo Box gaat de patroon terug in de doos (is die vol, dan in je inventaris).
                    if (action.arg() != FROM_BOX || !com.senne.imttech.armory.AmmoBoxes.putRound(player, type.caliber)) {
                        give(player, new ItemStack(type.caliber.round()));
                    }
                    sound(player, ModSounds.GLOCK_ROUND_LOAD.get(), 0.6f);
                }
            }
            case UNLOAD_CHAMBER -> {
                FirearmType type = FirearmItem.typeOf(held);
                if (FirearmItem.roundsInMagazine(held) == 0) {
                    if (FirearmItem.chambered(held)) {
                        FirearmItem.setChambered(held, false);
                        give(player, new ItemStack(type.caliber.round()));
                        sound(player, ModSounds.CASING_TINK.get(), 0.5f);
                    } else if (FirearmItem.spent(held)) {
                        // Hoofdstuk 103: een lege huls uit de kamer van een grendel of pomp.
                        FirearmItem.setSpent(held, false);
                        CasingEntity.eject(level, player, type.caliber);
                    }
                }
            }
            case CYCLE -> {
                FirearmType type = FirearmItem.typeOf(held);
                if (!needsCycle(held)) {
                    return;
                }
                // Een storing gebeurt bij een grendel of pomp hier: de lege huls blijft vastzitten.
                if (FirearmItem.spent(held) && player.getRandom().nextFloat() * 100 < jamChance(FirearmItem.parts(held))) {
                    FirearmItem.setJam(held, FirearmItem.JAM_STOVEPIPE);
                    tell(player, Component.translatable("gun.imttech.stovepipe"));
                    return;
                }
                if (FirearmItem.spent(held)) {
                    FirearmItem.setSpent(held, false);
                    CasingEntity.eject(level, player, type.caliber);
                }
                if (FirearmItem.takeRoundFromMagazine(held)) {
                    FirearmItem.setChambered(held, true);
                }
            }
            case LOAD_TUBE -> {
                FirearmType type = FirearmItem.typeOf(held);
                if (type.tube() && FirearmItem.roundsInMagazine(held) < FirearmItem.capacity(held)
                        && takeRound(player, type.caliber)) {
                    FirearmItem.setRoundsInMagazine(held, FirearmItem.roundsInMagazine(held) + 1);
                    sound(player, type.roundLoadSound(), 0.8f);
                    GunSkillHooks.roundLoaded(player);
                }
            }
            case UNLOAD_TUBE -> {
                FirearmType type = FirearmItem.typeOf(held);
                if (type.tube() && FirearmItem.takeRoundFromMagazine(held)) {
                    give(player, new ItemStack(type.caliber.round()));
                    sound(player, ModSounds.GLOCK_ROUND_LOAD.get(), 0.6f);
                }
            }
            case SELECT_FIRE -> {
                // Duurt niet: zie request.
            }
        }
    }

    /** Iets in je inventaris stoppen, of laten vallen als die vol is. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /** Tot zo ver hoor je het schot van dichtbij (blokken; daarna sterft het weg, zie attenuation_distance in sounds.json). */
    public static final double SHOT_NEAR = 32;
    /** Vanaf zo ver hoor je ook het schot van ver weg (dof, met galm), tot {@link #SHOT_FAR} blokken. */
    public static final double SHOT_FAR_FROM = 12;
    public static final double SHOT_FAR = 128;

    /** Het schot van een Glock (voor wie het wapen niet weet). */
    public static void shotSound(net.minecraft.world.level.Level level, @Nullable Entity shooter, double x, double y, double z,
                                 SoundSource source, float pitch) {
        shotSound(level, shooter, FirearmType.GLOCK_19, x, y, z, source, pitch);
    }

    /**
     * Het geluid van een schot voor iedereen behalve de schutter (die hoort het al in zijn eigen spel), zoals de "3p"-
     * geluiden van TACZ (hoofdstuk 74). Vroeger hoorde je een Glock maar tot 16 blokken ver. Nu: tot 32 blokken het
     * schot van dichtbij, en vanaf 12 tot 128 blokken het schot van ver weg (tussen 12 en 32 lopen ze in elkaar over).
     * Minecraft laat elk geluid zelf zachter worden met de afstand. Sinds hoofdstuk 103 elk wapen zijn eigen schot.
     */
    public static void shotSound(net.minecraft.world.level.Level level, @Nullable Entity shooter, FirearmType type, double x,
                                 double y, double z, SoundSource source, float pitch) {
        shotSound(level, shooter, type, false, x, y, z, source, pitch);
    }

    /**
     * Hetzelfde, met of zonder demper (hoofdstuk 103, stap 6). Een gedempt schot is een doffe plof die je maar tot een
     * paar blokken ver hoort ({@code [guns] suppressorHearing}), zonder het schot van ver weg.
     */
    public static void shotSound(net.minecraft.world.level.Level level, @Nullable Entity shooter, FirearmType type,
                                 boolean suppressed, double x, double y, double z, SoundSource source, float pitch) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        long seed = server.getRandom().nextLong();
        if (suppressed) {
            // Minecraft laat een geluid uitsterven over 16 blokken maal zijn volume: zo hoor je het precies zo ver.
            float hearing = Math.max(1, ImtConfig.Guns.SUPPRESSOR_HEARING);
            var plop = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(type.suppressedSound());
            for (ServerPlayer listener : server.players()) {
                if (listener != shooter && listener.distanceToSqr(x, y, z) < hearing * hearing) {
                    listener.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(plop,
                            source, x, y, z, Math.max(1.0f, hearing / 16.0f), pitch, seed));
                }
            }
            return;
        }
        var near = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(type.fireSound());
        var far = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(type.fireFarSound());
        for (ServerPlayer listener : server.players()) {
            if (listener == shooter) {
                continue;
            }
            int layers = shotLayers(Math.sqrt(listener.distanceToSqr(x, y, z)));
            if ((layers & SHOT_LAYER_NEAR) != 0) {
                listener.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(near,
                        source, x, y, z, 1.0f, pitch, seed));
            }
            if ((layers & SHOT_LAYER_FAR) != 0) {
                listener.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(far,
                        source, x, y, z, 1.0f, pitch, seed));
            }
        }
    }

    public static final int SHOT_LAYER_NEAR = 1;
    public static final int SHOT_LAYER_FAR = 2;

    /** Welke schotgeluiden je op deze afstand (blokken) hoort: dichtbij, van ver, allebei (12 tot 32 blokken) of geen. */
    public static int shotLayers(double distance) {
        int layers = 0;
        if (distance < SHOT_NEAR) {
            layers |= SHOT_LAYER_NEAR;
        }
        if (distance >= SHOT_FAR_FROM && distance < SHOT_FAR) {
            layers |= SHOT_LAYER_FAR;
        }
        return layers;
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume) {
        player.serverLevel().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume,
                0.95f + player.getRandom().nextFloat() * 0.1f);
    }

    // ================================================================ Hulzen oprapen

    /** Rechtsklik op de grond vlak bij een huls (met een lege hand, of met hulzen in je hand): oprapen. */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (!held.isEmpty() && Caliber.ofCasing(held) == null) {
            return;
        }
        // Hoofdstuk 67: een klik op een Ammo Box of Pegboard is voor dat blok (hulzen erin, iets pakken), niet om op te rapen.
        if (player.level().getBlockEntity(event.getPos()) instanceof com.senne.imttech.armory.AmmoBoxBlockEntity
                || player.level().getBlockEntity(event.getPos()) instanceof com.senne.imttech.armory.PegboardBlockEntity) {
            return;
        }
        int picked = pickUpCasings(player, event.getHitVec().getLocation());
        if (picked > 0) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Alle hulzen binnen {@code [guns] casingPickupRadius} van dit punt oprapen (elk kaliber zijn eigen huls); geeft hoeveel. */
    public static int pickUpCasings(ServerPlayer player, Vec3 at) {
        double radius = ImtConfig.Guns.CASING_PICKUP_RADIUS;
        List<CasingEntity> casings = player.serverLevel().getEntitiesOfClass(CasingEntity.class,
                new AABB(at, at).inflate(radius), casing -> casing.position().distanceTo(at) <= radius + 0.3);
        if (casings.isEmpty()) {
            return 0;
        }
        Map<Caliber, Integer> counts = new EnumMap<>(Caliber.class);
        for (CasingEntity casing : casings) {
            counts.merge(casing.caliber(), 1, Integer::sum);
            casing.discard();
        }
        for (Map.Entry<Caliber, Integer> entry : counts.entrySet()) {
            give(player, new ItemStack(entry.getKey().casing(), entry.getValue()));
        }
        sound(player, ModSounds.CASING_TINK.get(), 0.6f);
        player.displayClientMessage(Component.translatable("gun.imttech.casings_picked", casings.size())
                .withStyle(ChatFormatting.GOLD), true);
        return casings.size();
    }

    // ================================================================ Opruimen

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        NEXT_SHOT.remove(event.getEntity().getUUID());
        ACTIONS.remove(event.getEntity().getUUID());
        LAST_GUN_SLOT.remove(event.getEntity().getUUID());
    }

    public static void clear() {
        NEXT_SHOT.clear();
        ACTIONS.clear();
        LAST_GUN_SLOT.clear();
    }

    /** Voor de tests: alsof er al lang niet geschoten is. */
    public static void forgetCooldown(Entity player) {
        NEXT_SHOT.remove(player.getUUID());
    }

    /** Voor de tests: een handeling meteen afmaken. */
    public static void finishNow(ServerPlayer player) {
        Action action = ACTIONS.remove(player.getUUID());
        if (action != null) {
            finish(player, action, player.getMainHandItem());
        }
    }
}
