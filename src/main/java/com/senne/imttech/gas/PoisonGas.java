package com.senne.imttech.gas;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.weapons.EmpTarget;
import com.senne.imttech.weapons.Smoke;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Het gifgas van de Poison Grenade (hoofdstuk 160, jouw wens: "poison, dat kun je dan ook gebruiken om een kamer te vullen als
 * beveiliging, een counter hiervoor is een gasmask").
 *
 * <b>Waar het gas komt</b>: net als de rook van de smokebom stroomt het niet door blokken (een muur, een dichte deur, een ruit
 * of een luik houdt het tegen; door een open deur stroomt het mee), zie Smoke.Volume. Maar waar de rook een vaste afstand
 * haalt, vult het gas een vaste hoeveelheid lucht (GAS_CELLS blokken): een dichte kamer die kleiner is loopt helemaal vol, in
 * de open lucht wordt het een bol. Hoogstens GAS_REACH blokken ver, ook door een lange gang. Het groeit in 2 seconden, blijft
 * GAS_SECONDS hangen en trekt de laatste 3 seconden weg (zoals de rook). Je ziet het als een groene waas waar je doorheen kunt
 * kijken (zie client/weapons/SmokeView); robots, turrets en camera's zien er ook doorheen (alleen rook houdt hun zicht tegen).
 *
 * <b>Wat het doet</b> (jouw keuze: "kan doden"): wie met zijn hoofd in het gas zit en geen werkend gasmasker draagt, krijgt
 * elke seconde GAS_DAMAGE schade (2 = één hart), ook tot hij dood is. Je harnas, een schild en betoveringen helpen niet; je
 * hartjes worden groen (het gewone gif-effect, maar zo kort dat het zelf geen schade doet, zie {@link #POISON_LOOK_TICKS}).
 * Een speler met een masker waarvan de filter nog niet op is, merkt niets; zijn filter loopt dan leeg (zie GasMasks).
 *
 * <b>Wie het merkt</b> (mijn invulling): spelers (niet in creative of spectator) en levende wezens zoals de Raven-soldaten,
 * bewakers, dieren en dorpelingen. Machines niet (robots, drones, de RC Car: alles wat een EMP uitschakelt), en ook wezens die
 * Minecraft immuun maakt voor gif niet (zombies, skeletten, spinnen...). Het gas kiest geen kant: het raakt ook jou en je
 * vrienden (zoals een flashbang).
 */
public final class PoisonGas {
    private PoisonGas() {}

    /** Om de zoveel ticks kijken we wie er in het gas staat (de filter van een masker loopt dan zoveel ticks leeg). */
    public static final int CHECK_TICKS = 10;
    /**
     * Zo lang (ticks) krijgt wie in het gas staat het gewone gif-effect, voor de groene hartjes en het icoontje. Minecraft laat
     * gif (zonder versterking) alleen schade doen als de tijd die nog over is een veelvoud van 25 is; onder de 25 gebeurt dat
     * nooit. Zo doet het effect zelf niets, en komt alle schade van het gas (GAS_DAMAGE per seconde). Wie al echt vergiftigd
     * was (een drankje met een langere tijd), houdt dat gewoon.
     */
    public static final int POISON_LOOK_TICKS = 24;
    /** De kleur van het gas (0xRRGGBB) en hoe dik het is (0-255, in de bovenste byte; de rook heeft daar 0 = heel dik). */
    public static final int RGB = 0x9CC94A;
    public static final int OPACITY = 105;

    /**
     * Eén wolk: waar, van wanneer tot wanneer (speltijd), welke plekken het gas vult, hoe groot hij op zijn grootst is, en van
     * welke granaat hij is (of null), zodat een granaat die opnieuw geladen wordt zijn eigen wolk terugvindt.
     */
    public record Cloud(Vec3 center, long start, long end, Smoke.Volume volume, double full, @Nullable UUID source) {
        /** Hoe groot hij nu is (blokken, langs de weg die het gas aflegt). */
        public double radius(long now) {
            return PoisonGas.radius(now - start, end - start, full);
        }
    }

    private static final Map<ResourceKey<Level>, List<Cloud>> CLOUDS = new HashMap<>();

    // ================================================================ Bij het opstarten

    /** Alles van het gas aanmelden (ImtTech): de lijsten, elke tick, het afsluiten en de dispensers. */
    public static void register(IEventBus modEventBus) {
        GasRegistry.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(PoisonGas::onServerTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> clear());
        // Jouw wens: elke granaat (ook de Poison Grenade) kan uit een dispenser komen.
        modEventBus.addListener((FMLCommonSetupEvent event) ->
                event.enqueueWork(com.senne.imttech.weapons.GrenadeDispensing::register));
    }

    // ================================================================ Een wolk

    /** Hoe groot een wolk is die {@code age} ticks oud is, {@code duration} ticks duurt en op zijn grootst {@code full} is. */
    public static double radius(long age, long duration, double full) {
        if (age < 0 || age >= duration || full <= 0) {
            return 0;
        }
        double grow = Math.min(1, age / (double) Smoke.GROW_TICKS);
        double fade = Math.min(1, (duration - age) / (double) Smoke.FADE_TICKS);
        // Een klein beetje meer dan de weg naar de verste cel, zodat die cel op zijn grootst zeker meedoet.
        return (full + 0.01) * Math.sqrt(grow) * fade;
    }

    /** Waar het gas van een wolk rond {@code center} kan komen (de server en je spel rekenen het allebei zo uit). */
    public static Smoke.Volume volume(BlockGetter level, Vec3 center) {
        return Smoke.Volume.fill(level, center, ImtConfig.Weapons.GAS_REACH, Math.max(1, Math.round(ImtConfig.Weapons.GAS_CELLS)));
    }

    /** Hoe lang (ticks) het gas van één granaat blijft hangen. */
    public static int ticks() {
        return Math.max(1, Math.round(ImtConfig.Weapons.GAS_SECONDS * 20));
    }

    /** Een nieuwe wolk gas rond {@code center}, die {@code ticks} lang blijft, van deze granaat ({@code source}, of null). */
    public static Cloud add(ServerLevel level, Vec3 center, int ticks, @Nullable UUID source) {
        long now = level.getGameTime();
        Smoke.Volume volume = volume(level, center);
        Cloud cloud = new Cloud(center, now, now + ticks, volume, volume.fullRadius(), source);
        CLOUDS.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(cloud);
        return cloud;
    }

    /**
     * Een Poison Grenade die geladen werd terwijl hij gas maakte (zie RollingGrenade): zijn wolk (rond {@code center}, van
     * {@code start} tot {@code end} in speltijd) weer neerzetten, als hij er niet meer is (de server startte opnieuw). Hing hij
     * er nog (alleen zijn chunk was even uit beeld), dan verandert er niets. Zijn wolk herkennen we aan de granaat
     * ({@code source}), niet aan de plek: twee granaten kunnen op dezelfde plek liggen.
     */
    public static void resume(ServerLevel level, Vec3 center, long start, long end, UUID source) {
        List<Cloud> clouds = CLOUDS.computeIfAbsent(level.dimension(), key -> new ArrayList<>());
        for (Cloud cloud : clouds) {
            if (source.equals(cloud.source())) {
                return;
            }
        }
        Smoke.Volume volume = volume(level, center);
        clouds.add(new Cloud(center, start, end, volume, volume.fullRadius(), source));
    }

    /** Is er op deze plek nu gas (op de server; in je spel altijd false)? */
    public static boolean inGas(Level level, Vec3 at) {
        List<Cloud> clouds = CLOUDS.get(level.dimension());
        if (clouds == null || level.isClientSide) {
            return false;
        }
        long now = level.getGameTime();
        BlockPos cell = BlockPos.containing(at);
        for (Cloud cloud : clouds) {
            if (cloud.volume().has(cell, cloud.radius(now))) {
                return true;
            }
        }
        return false;
    }

    /** De wolken die nu in deze wereld hangen (voor de tests). */
    public static List<Cloud> clouds(Level level) {
        return Collections.unmodifiableList(CLOUDS.getOrDefault(level.dimension(), List.of()));
    }

    // ================================================================ Elke tick

    public static void onServerTick(ServerTickEvent.Post event) {
        if (CLOUDS.isEmpty()) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            List<Cloud> clouds = CLOUDS.get(level.dimension());
            if (clouds == null) {
                continue;
            }
            long now = level.getGameTime();
            for (Iterator<Cloud> it = clouds.iterator(); it.hasNext(); ) {
                if (it.next().end() <= now) {
                    it.remove();
                }
            }
            if (clouds.isEmpty()) {
                CLOUDS.remove(level.dimension());
            } else if (now % CHECK_TICKS == 0) {
                breathe(level, clouds, now);
            }
        }
    }

    /** Wie er nu met zijn hoofd in het gas zit (in één van de wolken; wie in twee wolken staat, telt één keer). */
    private static void breathe(ServerLevel level, List<Cloud> clouds, long now) {
        Set<LivingEntity> inside = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Cloud cloud : clouds) {
            double radius = cloud.radius(now);
            if (radius <= 0) {
                continue;
            }
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, cloud.volume().bounds().inflate(1),
                    LivingEntity::isAlive)) {
                if (!inside.contains(entity) && cloud.volume().has(BlockPos.containing(entity.getEyePosition()), radius)) {
                    inside.add(entity);
                }
            }
        }
        // Eén keer per seconde schade (op een hele seconde van de speltijd), de andere keren alleen het masker en de hartjes.
        boolean hurt = now % 20 == 0;
        for (LivingEntity entity : inside) {
            breathe(level, entity, hurt);
        }
    }

    /** Dit wezen zit in het gas: zijn masker houdt het tegen (en loopt leeg), of het krijgt gif. */
    private static void breathe(ServerLevel level, LivingEntity entity, boolean hurt) {
        if (!breathes(entity)) {
            return;
        }
        if (entity instanceof ServerPlayer player && GasMasks.protects(player)) {
            // Ook als de filter precies nu opraakt, hield hij het deze keer nog tegen.
            float left = GasMasks.drain(player, CHECK_TICKS);
            if (hurt && left > 0) {
                player.displayClientMessage(Component.translatable("gas.imttech.mask_working", Math.round(left * 100))
                        .withStyle(left < 0.25f ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
            }
            return;
        }
        entity.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_LOOK_TICKS, 0, false, true, true));
        if (hurt) {
            entity.hurt(GasRegistry.gasDamage(level), ImtConfig.Weapons.GAS_DAMAGE);
            if (entity instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable(GasMasks.isMask(GasMasks.worn(player))
                        ? "gas.imttech.in_gas_filter_empty" : "gas.imttech.in_gas").withStyle(ChatFormatting.RED), true);
            }
        }
    }

    /**
     * Ademt dit wezen het gas in? Spelers (niet in creative of spectator), en levende wezens die Minecraft niet immuun maakt
     * voor gif. Machines (robots, drones, de RC Car) en dingen als een lichaam of een harnasstandaard niet.
     */
    public static boolean breathes(LivingEntity entity) {
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        if (!(entity instanceof Mob) || entity instanceof EmpTarget) {
            return false;
        }
        return entity.canBeAffected(new MobEffectInstance(MobEffects.POISON));
    }

    /** Bij het afsluiten van de wereld: alles vergeten. */
    public static void clear() {
        CLOUDS.clear();
    }
}
