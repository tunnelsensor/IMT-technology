package com.senne.imttech.suit;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtCooldown;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.imt.ImtAdvancements;
import com.senne.imttech.imt.ImtTargeting;
import com.senne.imttech.network.BeamEffectPayload;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.network.SuitFlightPayload;
import com.senne.imttech.network.ThrusterPayload;
import com.senne.imttech.registry.ModDamageTypes;
import com.senne.imttech.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Wat het tech-harnas doet zolang je de bril op hebt.
 *
 * Alles staat hier bij elkaar, want het harnas werkt als één geheel: hoeveel stukken je
 * draagt bepaalt hoeveel schade eraf gaat, en pas met alle drie kun je vliegen.
 *
 * Alles kost energie uit de bril. Raakt die leeg, dan val je gewoon uit de lucht - dus hou
 * je batterij in de gaten.
 */
public final class ImtSuit {
    private ImtSuit() {}

    /**
     * Wie wij hebben laten vliegen.
     *
     * We onthouden dat, want we mogen het vliegen alleen weer afnemen van mensen aan wie wij
     * het gegeven hebben. Zou een andere mod (of creative) iemand laten vliegen, dan blijft
     * dat zo.
     */
    private static final Set<UUID> FLYING_BY_SUIT = new HashSet<>();

    /**
     * Wie zijn stuwraketten aan heeft staan. Het vliegen zelf (stuwkracht, vaart, zwaartekracht)
     * rekent het spel van de speler uit, zie client/SuitFlight; de server betaalt de energie,
     * vangt de val op en laat iedereen de straalvlammen zien.
     */
    private static final Set<UUID> ENGAGED = new HashSet<>();

    // ================================================================ Elke tick

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // Een salvo mini-raketten dat nog bezig is (ook in creative).
        SuitRockets.tick(player);
        if (player.isCreative() || player.isSpectator()) {
            // Daar bemoeien we ons niet mee; wel onthouden dat het vliegen niet van ons is.
            FLYING_BY_SUIT.remove(player.getUUID());
            return;
        }
        breathe(player);
        boolean mayFly = mayFly(player);
        Abilities abilities = player.getAbilities();

        if (mayFly) {
            // "mayfly" zetten we aan om twee redenen: een server gooit je er anders uit omdat je
            // "te lang zweeft", en dubbel op spatie tikken wordt zo het teken om de stuwraketten
            // aan te zetten. Het gewone creative-vliegen zelf zetten we meteen weer uit.
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                FLYING_BY_SUIT.add(player.getUUID());
                player.onUpdateAbilities();
                ImtServer.send(player, Component.translatable("suit.imttech.msg.flight_ready"),
                        ImtMessagePayload.Level.INFO);
                ImtAdvancements.award(player, ImtAdvancements.SUIT);
            }
            if (abilities.flying) {
                abilities.flying = false;
                player.onUpdateAbilities();
            }
            if (ENGAGED.contains(player.getUUID())) {
                keepRealVelocity(player);
                thrusters(player);
            }
            return;
        }
        // Geen (volledig) harnas meer, bril af of batterij leeg: het vliegen stopt.
        boolean wasEngaged = ENGAGED.remove(player.getUUID());
        if (wasEngaged) {
            ModNetwork.sendTo(player, new SuitFlightPayload(false));
        }
        if (FLYING_BY_SUIT.remove(player.getUUID())) {
            abilities.mayfly = false;
            abilities.flying = false;
            player.onUpdateAbilities();
            if (wasEngaged && !player.onGround()) {
                ImtServer.send(player, Component.translatable("suit.imttech.msg.flight_lost"),
                        ImtMessagePayload.Level.ALERT);
            }
        }
    }

    /** Wie nu door het harnas van lucht wordt voorzien (voor het afrekenen per seconde). */
    private static final Set<UUID> BREATHING = new HashSet<>();

    /**
     * Hoofdstuk 181: met het hele harnas aan, stroom in je bril en je ogen onder water ademt het harnas voor je: je
     * luchtbalk loopt niet leeg. Het kost elke seconde {@code [suit] BREATH_COST_PER_SECOND}; is de batterij leeg, dan
     * verdrink je gewoon weer.
     */
    private static void breathe(ServerPlayer player) {
        if (!player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || !TechSuitItem.fullSet(player)) {
            BREATHING.remove(player.getUUID());
            return;
        }
        if (player.tickCount % 20 == 0 || !BREATHING.contains(player.getUUID())) {
            ItemStack glasses = ImtData.getWornGlasses(player);
            boolean paid = !glasses.isEmpty() && TechSuitItem.isPowered(player)
                    && (ImtConfig.Suit.BREATH_COST_PER_SECOND <= 0 || ImtData.tryUseEnergy(glasses, ImtConfig.Suit.BREATH_COST_PER_SECOND));
            if (paid) {
                BREATHING.add(player.getUUID());
            } else {
                BREATHING.remove(player.getUUID());
            }
        }
        if (BREATHING.contains(player.getUUID())) {
            player.setAirSupply(player.getMaxAirSupply());
        }
    }

    /** Mag deze speler nu met het harnas vliegen? Hele harnas, eigen bril, energie. */
    private static boolean mayFly(ServerPlayer player) {
        return TechSuitItem.fullSet(player) && TechSuitItem.isPowered(player);
    }

    /**
     * Jouw spel zet de stuwraketten aan (dubbel spatie) of uit (geland, of nog eens dubbel spatie).
     * Mag het niet, dan zeggen we terug dat ze uit blijven.
     */
    public static void setEngaged(ServerPlayer player, boolean engaged) {
        if (engaged && !player.isCreative() && !player.isSpectator() && mayFly(player)) {
            ENGAGED.add(player.getUUID());
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.5f, 1.6f);
            return;
        }
        ENGAGED.remove(player.getUUID());
        if (engaged) {
            ModNetwork.sendTo(player, new SuitFlightPayload(false));
        }
    }

    public static boolean isEngaged(ServerPlayer player) {
        return ENGAGED.contains(player.getUUID());
    }

    /**
     * Hoofdstuk 162 (jouw melding: "door damage tijdens vliegen val je naar beneden, de recoil is ook zo dat je hard naar
     * beneden vliegt").
     *
     * Het vliegen rekent je eigen spel uit (client/SuitFlight). De server weet daar niets van: in zijn eigen boekhouding
     * hang je in de lucht zonder iets wat je draagt, dus daar "val" je, en loopt je valsnelheid op tot bijna vier blokken
     * per tick. Zolang niemand ernaar vraagt, merk je daar niets van: waar je bent, zegt je eigen spel. Maar bij elke klap
     * (de terugslag van schade), bij de terugslag van het laserkanon en bij de duw van een koepel stuurt de server "jouw
     * snelheid" naar je spel, en dat was die valsnelheid. Gemeten in het spel: na vier seconden hangen hield de server
     * -3,7 bij, en één punt schade liet je 5,6 blokken zakken in een halve seconde.
     *
     * Daarom houdt de server, zolang je stuwraketten aan staan en je in de lucht bent, je echte snelheid bij: wat je spel
     * de laatste tick bewoog. Een klap duwt je dan opzij zoals het hoort, en je blijft hangen. Staat er net een duw klaar
     * om verstuurd te worden (hurtMarked), dan blijven we eraf: anders ging de duw zelf verloren.
     */
    private static void keepRealVelocity(ServerPlayer player) {
        if (!player.onGround() && !player.hurtMarked) {
            player.setDeltaMovement(player.getKnownMovement());
        }
    }

    /**
     * Zolang de stuwraketten aan staan: geen valschade (je remt zelf af), energie betalen en
     * straalvlammen onder je laarzen die iedereen ziet.
     */
    private static void thrusters(ServerPlayer player) {
        player.resetFallDistance();
        if (player.onGround()) {
            // Net geland op je eigen landingsplatform? Dan zegt I.M.T "welkom thuis".
            LandingPadBlockEntity.touchdown(player);
            return; // op de grond kosten ze niets; je spel zet ze zo meteen zelf uit
        }
        ServerLevel level = player.serverLevel();
        // Hoe snel je gaat weet de server uit wat jouw spel doorstuurt (getKnownMovement), niet uit zijn eigen
        // "deltaMovement": daarin rekent hij voor een speler alleen zijn eigen zwaartekracht (zie keepRealVelocity).
        double speed = player.getKnownMovement().length();
        if (player.tickCount % 2 == 0) {
            jets(level, player, speed);
        }
        // Eén keer per seconde afrekenen, niet elke tick.
        if (player.tickCount % 20 != 0) {
            return;
        }
        LandingPads.forgetMissing(player);
        double drain = speed > ImtConfig.Suit.BOOST_SPEED ? ImtConfig.Suit.DRAIN_BOOST
                : speed > ImtConfig.Suit.CRUISE_SPEED ? ImtConfig.Suit.DRAIN_FLY : ImtConfig.Suit.DRAIN_HOVER;
        // Stuwraket-upgrades in de laarzen: zuiniger vliegen.
        double cost = drain * Math.max(0.1, 1 - ImtConfig.Workbench.THRUSTER_SAVING
                * com.senne.imttech.workbench.SuitUpgrades.thrustersOf(player));
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (glasses.isEmpty() || !ImtData.tryUseEnergy(glasses, cost)) {
            return; // de volgende tick merkt dat de batterij leeg is en zet het vliegen uit
        }
        ImtAdvancements.award(player, ImtAdvancements.FLY);
    }

    /**
     * Vertel de spelers in de buurt dat hier iemand vliegt, en hoe hard: hun spel tekent dan de
     * straalvlammen onder zijn laarzen (client/suit/SuitEffects). Die zitten vast aan de laarzen,
     * dus je ziet geen spoor. Komt er even geen bericht, dan gaan de vlammen vanzelf uit.
     */
    private static void jets(ServerLevel level, ServerPlayer player, double speed) {
        float power = (float) Math.min(1.0, speed / ImtConfig.Suit.BOOST_SPEED);
        ModNetwork.sendNear(level, player.position(), 96, new ThrusterPayload(player.getId(), power));
    }

    // ================================================================ Schade opvangen

    /**
     * Het harnas neemt een deel van elke klap weg zolang het stroom heeft: 20% per gedragen
     * stuk, dus 60% met het hele pak. Dat deel betaalt de bril.
     */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        int pieces = TechSuitItem.wornPieces(player);
        if (pieces == 0 || !TechSuitItem.isPowered(player)) {
            return;
        }
        DamageSource source = event.getSource();
        // Wat door alles heen gaat (de leegte, /kill) houdt een harnas ook niet tegen.
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        // Hoofdstuk 160: gifgas gaat door elk harnas heen, ook door het harnas met stroom (jouw ontwerp: alleen een gasmasker
        // helpt tegen het gas).
        if (source.is(com.senne.imttech.gas.GasRegistry.POISON_GAS)) {
            return;
        }
        // Elke gedragen stuk houdt een deel tegen, en de bepantsering (werkbank) er nog wat bij.
        double share = Math.min(0.9, ImtConfig.Suit.POWERED_REDUCTION_PER_PIECE * pieces
                + ImtConfig.Workbench.PLATING_REDUCTION
                * com.senne.imttech.workbench.SuitUpgrades.platingOf(player));
        float absorbed = (float) (event.getAmount() * share);
        double cost = absorbed * ImtConfig.Suit.REDUCTION_COST_PER_DAMAGE;
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (glasses.isEmpty() || !ImtData.tryUseEnergy(glasses, cost)) {
            return; // geen energie: de klap komt gewoon aan
        }
        event.setAmount(event.getAmount() - absorbed);
        player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 6, 0.4, 0.5, 0.4, 0.05);
    }

    /** De laarzen vangen de landing op: tot 40 blokken val je zonder schade. */
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!hasBoots(player) || !TechSuitItem.isPowered(player)) {
            return;
        }
        if (event.getDistance() > ImtConfig.Suit.SAFE_FALL) {
            return; // van zo hoog helpt zelfs een laser cannon niet meer
        }
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (glasses.isEmpty() || !ImtData.tryUseEnergy(glasses, ImtConfig.Suit.LANDING_COST)) {
            return;
        }
        event.setCanceled(true);
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 12, 0.4, 0.1, 0.4, 0.02);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, 0.4f, 1.8f);
    }

    private static boolean hasBoots(ServerPlayer player) {
        return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).getItem() instanceof TechSuitItem;
    }

    // ================================================================ Laser cannon

    /**
     * Een laserkanonschot uit je handpalm: een rechte straal die alles op zijn weg raakt en
     * wegduwt.
     *
     * Je hebt de borstplaat nodig (daar zit de reactor) en energie in je bril. Je eigen
     * drones en huisdieren raakt hij niet; daarvoor kijken we net als de drones naar
     * ImtTargeting.
     */
    public static void laserCannon(ServerPlayer player) {
        if (!(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
                .getItem() instanceof TechSuitItem)) {
            ImtServer.send(player, Component.translatable("suit.imttech.msg.no_chest"),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (glasses.isEmpty() || !ImtData.isAuthorized(glasses, player)) {
            return;
        }
        // Je houdt de aanvalsknop ingedrukt, dus dit komt vaak binnen: stil negeren tot de
        // laser cannon weer geladen is. (Je eigen spel wacht ook al, maar de server beslist.)
        if (!ImtServer.isReady(player, ImtCooldown.LASER_CANNON)) {
            return;
        }
        if (!ImtData.tryUseEnergy(glasses, ImtConfig.Suit.LASER_CANNON_COST)) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.not_enough_energy",
                    com.senne.imttech.config.Numbers.amount(player, ImtConfig.Suit.LASER_CANNON_COST)), ImtMessagePayload.Level.WARNING);
            return;
        }

        ServerLevel level = player.serverLevel();
        Vec3 from = player.getEyePosition().subtract(0, 0.2, 0);
        Vec3 to = from.add(player.getViewVector(1.0f).scale(ImtConfig.Suit.LASER_CANNON_RANGE));

        int hits = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(from, to).inflate(ImtConfig.Suit.LASER_CANNON_WIDTH),
                entity -> entity != player && entity.isAlive() && ImtTargeting.canTarget(player, entity))) {
            // Alleen wat echt dicht bij de straal staat, niet alles in het blok eromheen.
            if (target.getBoundingBox().inflate(ImtConfig.Suit.LASER_CANNON_WIDTH).clip(from, to).isEmpty()) {
                continue;
            }
            target.hurt(ModDamageTypes.droneLaser(level, player, player), laserCannonDamage(player));
            Vec3 push = target.position().subtract(player.position()).normalize()
                    .scale(ImtConfig.Suit.LASER_CANNON_KNOCKBACK);
            target.push(push.x, 0.15, push.z);
            target.hurtMarked = true;
            hits++;
        }

        ImtServer.startCooldown(player, ImtCooldown.LASER_CANNON, Math.round(ImtConfig.Suit.LASER_CANNON_COOLDOWN));
        ModNetwork.sendNear(level, player.position(), 64,
                new BeamEffectPayload(from, to, BeamEffectPayload.Kind.LASER_CANNON));
        // Iedereen in de buurt hoort het schot, een beetje anders van toon elke keer.
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.LASER_CANNON_FIRE.get(),
                SoundSource.PLAYERS, 1.0f, 0.95f + level.random.nextFloat() * 0.1f);
        // Een klein zetje naar achteren: een laser cannon duwt jou ook een beetje.
        Vec3 back = player.getViewVector(1.0f).scale(-ImtConfig.Suit.LASER_CANNON_RECOIL);
        player.push(back.x, 0.0, back.z);
        player.hurtMarked = true;
        // Geen melding of stem bij een treffer: het schot zelf (geluid en straal) zegt genoeg.
        if (hits > 0) {
            ImtAdvancements.award(player, ImtAdvancements.LASER_CANNON);
        }
    }

    /** De schade van een laserkanonschot: meer met condensatoren in de borstplaat (werkbank). */
    public static float laserCannonDamage(ServerPlayer player) {
        return (float) (ImtConfig.Suit.LASER_CANNON_DAMAGE * (1 + ImtConfig.Workbench.CAPACITOR_DAMAGE
                * com.senne.imttech.workbench.SuitUpgrades.capacitorsOf(player)));
    }

    // ================================================================ Opruimen

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        FLYING_BY_SUIT.remove(event.getEntity().getUUID());
        ENGAGED.remove(event.getEntity().getUUID());
        BREATHING.remove(event.getEntity().getUUID());
        LandingPadBlockEntity.forget(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        FLYING_BY_SUIT.clear();
        ENGAGED.clear();
        LandingPadBlockEntity.clear();
    }
}
