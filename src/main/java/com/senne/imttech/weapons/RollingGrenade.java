package com.senne.imttech.weapons;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * De granaten die je als bal gooit (hoofdstuk 35): ze stuiteren tegen muren, de vloer en wezens, en rollen op de grond
 * verder tot ze stil liggen. Zo kun je ze om een hoek gooien, of met sneak over de vloer laten rollen. Er zijn drie
 * soorten (welke, zegt het soort wezen, zie {@link #kind}):
 * <ul>
 *   <li>de <b>EMP Grenade</b> (jouw wens: "de bol die rolt zoals bij Star Wars detonators"): gaat 3 seconden na het
 *       gooien af met een EMP-puls (geen schade aan de map);</li>
 *   <li>de <b>Frag Grenade</b>, zijn kopie als explosief (jouw wens): dezelfde bol, maar een klap met breekpunten
 *       (zie breach/Blast), en geen EMP;</li>
 *   <li>de <b>Smoke Grenade</b> (jouw wens: "maak voor de bal ook smokebom en flashbang"): sist en maakt een wolk rook
 *       (zie {@link Smoke}) waar robots, turrets en drones niet doorheen kijken. Grijs, of in de kleur van de kleurstof
 *       waarmee je hem maakte. Hij blijft liggen tot de rook op is;</li>
 *   <li>de <b>Flashbang</b>: een felle flits en een knal (zie {@link Flashbang}). Alleen spelers merken iets, zoals in
 *       CS.</li>
 *   <li>de <b>Poison Grenade</b> (hoofdstuk 160): sist zoals de smokebom, maar maakt een wolk gifgas die een kamer vult (zie
 *       gas/PoisonGas). Wie erin staat zonder gasmasker, krijgt gif.</li>
 * </ul>
 *
 * Een granaat die rookt of gas maakt, onthoudt bij het opslaan (ook als zijn chunk uit beeld gaat) wanneer zijn wolk op is.
 * Komt hij terug terwijl de wolk nog bezig is, dan gaat hij verder (en zet hij zijn wolk terug als de server intussen
 * herstartte); is de wolk al op, dan is hij weg. Zo blijft er nooit een dode granaat liggen.
 */
public class RollingGrenade extends GrenadeEntity {
    /**
     * De soorten. Hoofdstuk 160: de <b>Poison Grenade</b> (jouw wens: "nog 1 bom toevoegen namelijk poison"): rolt en sist
     * zoals de smokebom, maar maakt een wolk gifgas (zie gas/PoisonGas). Hij blijft liggen tot het gas op is.
     */
    public enum Kind { EMP, FRAG, SMOKE, FLASH, POISON }

    /** De kleur van de rook (een DyeColor), of -1 = gewoon grijs. */
    private static final EntityDataAccessor<Integer> SMOKE_COLOR =
            SynchedEntityData.defineId(RollingGrenade.class, EntityDataSerializers.INT);
    /**
     * Sinds welke speltijd hij rookt (of gas maakt), -1 = nog niet. Hoofdstuk 160: een speltijd, geen tick van het wezen zelf:
     * die telt na het laden opnieuw vanaf 0 (en in je spel vanaf het moment dat je hem zag), de speltijd is overal dezelfde.
     */
    private static final EntityDataAccessor<Long> SMOKING_START =
            SynchedEntityData.defineId(RollingGrenade.class, EntityDataSerializers.LONG);

    /** Zo hard trekt de zwaartekracht (blokken per tick per tick), zoals bij een sneeuwbal. */
    private static final double GRAVITY = 0.04;
    /** Hoeveel vaart hij per tick houdt als hij over de grond rolt, en in de lucht. */
    private static final double ROLLING = 0.94;
    private static final double AIR = 0.99;
    /** Langzamer dan dit stuitert hij niet meer op de vloer, maar blijft hij liggen (en rolt hij). */
    private static final double MIN_BOUNCE = 0.12;
    /** De straal van de bol (blokken), om te weten hoe ver hij draait als hij rolt. */
    public static final float RADIUS = 3 / 16f;

    // Alleen in je spel: hoe de bol nu gedraaid is (door het rollen), en hoe de vorige tick.
    public final Quaternionf spin = new Quaternionf();
    public final Quaternionf spinO = new Quaternionf();

    public RollingGrenade(EntityType<? extends RollingGrenade> type, Level level) {
        super(type, level);
    }

    /** Een nieuwe granaat van deze soort in de hand van {@code thrower}, die meteen op scherp staat. */
    public static RollingGrenade thrown(Kind kind, Level level, LivingEntity thrower) {
        RollingGrenade grenade = new RollingGrenade(type(kind), level);
        grenade.setOwner(thrower);
        grenade.setPos(thrower.getX(), thrower.getEyeY() - 0.2, thrower.getZ());
        grenade.arm(Math.round(fuseSeconds(kind) * 20));
        return grenade;
    }

    /**
     * Hoofdstuk 160: een nieuwe granaat van deze soort zonder gooier (uit een dispenser), op scherp met dezelfde lont als met
     * de hand. Waar hij staat en hoe hij vliegt, zet de dispenser (zie GrenadeItem.asProjectile).
     */
    public static RollingGrenade armed(Kind kind, Level level) {
        RollingGrenade grenade = new RollingGrenade(type(kind), level);
        grenade.arm(Math.round(fuseSeconds(kind) * 20));
        return grenade;
    }

    public static EntityType<RollingGrenade> type(Kind kind) {
        return switch (kind) {
            case EMP -> ModEntities.ROLLING_EMP_GRENADE.get();
            case FRAG -> ModEntities.FRAG_GRENADE.get();
            case SMOKE -> ModEntities.SMOKE_GRENADE.get();
            case FLASH -> ModEntities.FLASHBANG.get();
            case POISON -> com.senne.imttech.gas.GasRegistry.POISON_GRENADE_ENTITY.get();
        };
    }

    /** Hoe lang (seconden) de lont van deze soort is, vanaf het gooien (ook uit een dispenser). */
    public static float fuseSeconds(Kind kind) {
        return switch (kind) {
            case EMP, FRAG -> ImtConfig.Weapons.ROLLING_FUSE_SECONDS;
            case SMOKE -> ImtConfig.Weapons.SMOKE_FUSE_SECONDS;
            case FLASH -> ImtConfig.Weapons.FLASH_FUSE_SECONDS;
            case POISON -> ImtConfig.Weapons.POISON_FUSE_SECONDS;
        };
    }

    /** Welke soort dit is (dat hangt af van het soort wezen). */
    public Kind kind() {
        EntityType<?> type = getType();
        return type == ModEntities.SMOKE_GRENADE.get() ? Kind.SMOKE : type == ModEntities.FLASHBANG.get() ? Kind.FLASH
                : type == ModEntities.FRAG_GRENADE.get() ? Kind.FRAG
                : type == com.senne.imttech.gas.GasRegistry.POISON_GRENADE_ENTITY.get() ? Kind.POISON : Kind.EMP;
    }

    /** Maakt deze soort een wolk (rook of gas) als hij afgaat, in plaats van een knal? */
    public boolean makesCloud() {
        return kind() == Kind.SMOKE || kind() == Kind.POISON;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SMOKE_COLOR, -1);
        builder.define(SMOKING_START, -1L);
    }

    @Override
    public boolean beeps() {
        return kind() == Kind.EMP || kind() == Kind.FRAG;
    }

    // ================================================================ Oppakken (hoofdstuk 69)

    /** Een smokebom die al rookt, raap je niet meer op (de rook blijft waar hij begon). */
    @Override
    public boolean canBePickedUp() {
        return super.canBePickedUp() && !isSmoking();
    }

    /** Hij als item: dezelfde soort granaat, een smokebom met zijn kleur. */
    @Override
    public net.minecraft.world.item.ItemStack asItem() {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(switch (kind()) {
            case EMP -> com.senne.imttech.registry.ModItems.EMP_GRENADE.get();
            case FRAG -> com.senne.imttech.registry.ModItems.FRAG_GRENADE.get();
            case SMOKE -> com.senne.imttech.registry.ModItems.SMOKE_GRENADE.get();
            case FLASH -> com.senne.imttech.registry.ModItems.FLASHBANG.get();
            case POISON -> com.senne.imttech.gas.GasRegistry.POISON_GRENADE.get();
        });
        if (smokeColor() != null) {
            stack.set(com.senne.imttech.registry.ModDataComponents.SMOKE_COLOR.get(), smokeColor());
        }
        return stack;
    }

    // ================================================================ De rook

    /** De kleur van de rook, of null = grijs. */
    public @Nullable DyeColor smokeColor() {
        int id = entityData.get(SMOKE_COLOR);
        return id < 0 ? null : DyeColor.byId(id);
    }

    public void setSmokeColor(@Nullable DyeColor color) {
        entityData.set(SMOKE_COLOR, color == null ? -1 : color.getId());
    }

    /** Rookt hij nu (of maakt hij gas)? */
    public boolean isSmoking() {
        return entityData.get(SMOKING_START) >= 0;
    }

    /** Hoe lang hij al rookt (ticks), of -1. */
    public int smokingFor() {
        long start = entityData.get(SMOKING_START);
        return start < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, Math.max(0, level().getGameTime() - start));
    }

    /** Begint te roken (of gas te maken): nu, met zijn wolk rond {@code center}. */
    private void startCloud(ServerLevel level, Vec3 center) {
        disarm();
        entityData.set(SMOKING_START, level.getGameTime());
        cloudCenter = center;
    }

    /** Hoe lang (ticks) de rook duurt. */
    public static int smokeTicks() {
        return Math.max(1, Math.round(ImtConfig.Weapons.SMOKE_SECONDS * 20));
    }

    /** Hoe lang (ticks) de wolk van deze granaat duurt: rook, of (hoofdstuk 160) gifgas. */
    public int cloudTicks() {
        return kind() == Kind.POISON ? com.senne.imttech.gas.PoisonGas.ticks() : smokeTicks();
    }

    // ================================================================ Afgaan

    @Override
    protected void explode(ServerLevel level) {
        switch (kind()) {
            case EMP -> {
                // Hoofdstuk 60: een EMP is zacht te horen (de frag gaat via de ontploffing zelf, zie Noises.onExplosion).
                com.senne.imttech.raven.Noises.make(level, blastCenter(), ImtConfig.Guards.NOISE_EMP,
                        com.senne.imttech.raven.Noises.Kind.EXPLOSION, getOwner());
                empPulse(level);
            }
            case FRAG -> fragBlast(level);
            case FLASH -> {
                Vec3 at = blastCenter();
                discard();
                Flashbang.bang(level, at, getOwner());
                com.senne.imttech.raven.Noises.make(level, at, ImtConfig.Guards.NOISE_FLASHBANG,
                        com.senne.imttech.raven.Noises.Kind.EXPLOSION, getOwner());
            }
            case SMOKE -> {
                // Hij blijft liggen en rookt; als de rook op is, verdwijnt hij (zie tick).
                startCloud(level, position().add(0, 0.5, 0));
                Smoke.add(level, cloudCenter, smokeTicks(), getUUID());
                level.playSound(null, getX(), getY(), getZ(), ModSounds.SMOKE_GRENADE_HISS.get(), SoundSource.PLAYERS,
                        1.0f, 1.0f);
            }
            case POISON -> {
                // Hoofdstuk 160: net als de smokebom blijft hij liggen en sist hij (iets lager), maar dan met gifgas.
                startCloud(level, position().add(0, 0.5, 0));
                com.senne.imttech.gas.PoisonGas.add(level, cloudCenter, cloudTicks(), getUUID());
                level.playSound(null, getX(), getY(), getZ(), ModSounds.SMOKE_GRENADE_HISS.get(), SoundSource.PLAYERS,
                        1.0f, POISON_HISS_PITCH);
            }
        }
    }

    /** Het sissen van een Poison Grenade klinkt iets lager dan dat van een smokebom. */
    private static final float POISON_HISS_PITCH = 0.75f;

    /**
     * Hoofdstuk 160: waar zijn wolk hangt (waar hij begon te roken: hij kan daarna nog wat doorrollen), of null als hij niet
     * rookt. Alleen op de server.
     */
    private @Nullable Vec3 cloudCenter;
    /**
     * Hoofdstuk 160: hij werd net geladen terwijl hij rookte of gas maakte (zie {@link #readAdditionalSaveData}); de eerste tick
     * op de server zet zijn wolk terug als die er niet meer is (zie {@link #resumeCloud}).
     */
    private boolean resumePending;

    @Override
    public void tick() {
        super.tick();
        if (resumePending && level() instanceof ServerLevel server) {
            resumeCloud(server);
        }
        int smoking = smokingFor();
        if (smoking < 0 || !isAlive()) {
            return;
        }
        int ticks = cloudTicks();
        if (level().isClientSide) {
            com.senne.imttech.client.weapons.SmokeView.puff(this, smoking);
        } else if (smoking >= ticks) {
            discard();
        } else if (smoking % 60 == 0 && smoking < ticks / 2) {
            // Het sissen herhalen, steeds zachter.
            level().playSound(null, getX(), getY(), getZ(), ModSounds.SMOKE_GRENADE_HISS.get(), SoundSource.PLAYERS,
                    1.0f - smoking / (float) ticks, kind() == Kind.POISON ? POISON_HISS_PITCH : 0.95f);
        }
    }

    // ================================================================ Vliegen en rollen

    @Override
    protected void fly() {
        Vec3 wanted = getDeltaMovement().add(0, -GRAVITY, 0);
        Vec3 before = position();
        // Eerst kijken of hij een wezen raakt (niet zijn gooier, die hij net loslaat).
        EntityHitResult hitEntity = ProjectileUtil.getEntityHitResult(level(), this, before, before.add(wanted),
                getBoundingBox().expandTowards(wanted).inflate(0.1), this::canHitEntity);
        if (hitEntity != null && wanted.length() > 0.15) {
            // Tegen iemand aan: hij kaatst terug, een stuk trager.
            wanted = wanted.scale(-0.3);
            bounceSound(wanted.length());
        }
        move(MoverType.SELF, wanted);
        Vec3 moved = position().subtract(before);
        double bounce = ImtConfig.Weapons.BOUNCE;
        double vx = wanted.x;
        double vy = wanted.y;
        double vz = wanted.z;
        boolean hit = false;
        // Is hij in een richting minder ver gekomen dan hij wilde? Dan zat daar een blok: kaats terug.
        if (Math.abs(moved.x - wanted.x) > 1.0E-4) {
            hit |= Math.abs(vx) > MIN_BOUNCE;
            vx = -vx * bounce;
        }
        if (Math.abs(moved.z - wanted.z) > 1.0E-4) {
            hit |= Math.abs(vz) > MIN_BOUNCE;
            vz = -vz * bounce;
        }
        if (Math.abs(moved.y - wanted.y) > 1.0E-4) {
            if (Math.abs(vy) > MIN_BOUNCE + GRAVITY) {
                hit = true;
                vy = -vy * bounce;
            } else {
                vy = 0; // te traag om te stuiteren: hij ligt (en rolt)
            }
        }
        if (hit) {
            bounceSound(Math.sqrt(vx * vx + vy * vy + vz * vz));
        }
        double keep = onGround() ? ROLLING : AIR;
        setDeltaMovement(vx * keep, vy * AIR, vz * keep);
        if (level().isClientSide) {
            roll(moved);
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && target instanceof LivingEntity && !target.isSpectator();
    }

    private void bounceSound(double speed) {
        if (!level().isClientSide && speed > 0.05) {
            level().playSound(null, getX(), getY(), getZ(), ModSounds.EMP_GRENADE_BOUNCE.get(), SoundSource.PLAYERS,
                    (float) Mth.clamp(speed * 2, 0.2, 0.8), 0.9f + random.nextFloat() * 0.2f);
        }
    }

    /** In je spel: de bol draait mee met hoe ver hij over de grond ging (om de as dwars op zijn richting). */
    private void roll(Vec3 moved) {
        spinO.set(spin);
        double distance = Math.sqrt(moved.x * moved.x + moved.z * moved.z);
        if (distance < 1.0E-4) {
            return;
        }
        Vector3f axis = new Vector3f((float) moved.z, 0, (float) -moved.x).normalize();
        float angle = (float) (distance / RADIUS);
        spin.premul(new Quaternionf().rotationAxis(angle, axis));
    }

    // ================================================================ Opslaan

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SmokeColor", entityData.get(SMOKE_COLOR));
        // Hoofdstuk 160: rookt hij of maakt hij gas, dan onthouden we wanneer zijn wolk begon (in speltijd) en waar hij hangt.
        long start = entityData.get(SMOKING_START);
        if (start >= 0) {
            tag.putLong("CloudStart", start);
            Vec3 center = cloudCenter != null ? cloudCenter : position().add(0, 0.5, 0);
            tag.putDouble("CloudX", center.x);
            tag.putDouble("CloudY", center.y);
            tag.putDouble("CloudZ", center.z);
        }
    }

    /**
     * Hoofdstuk 160: de eerste tick op de server van een granaat die geladen werd terwijl hij rookte of gas maakte (zijn chunk
     * kwam terug in beeld, of de server startte opnieuw). Is zijn wolk al op, dan is hij weg (dat doet tick ook: hij rookt dan
     * al langer dan zijn wolk duurt); anders staat zijn wolk weer op de server, als die er niet meer was. Zijn eigen wolk
     * herkent hij aan zijn UUID.
     */
    private void resumeCloud(ServerLevel level) {
        resumePending = false;
        long start = entityData.get(SMOKING_START);
        if (start < 0) {
            return;
        }
        long end = start + cloudTicks();
        if (end <= level.getGameTime()) {
            discard();
            return;
        }
        Vec3 center = cloudCenter != null ? cloudCenter : position().add(0, 0.5, 0);
        if (kind() == Kind.POISON) {
            com.senne.imttech.gas.PoisonGas.resume(level, center, start, end, getUUID());
        } else {
            Smoke.resume(level, center, start, end, getUUID());
        }
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SmokeColor")) {
            entityData.set(SMOKE_COLOR, tag.getInt("SmokeColor"));
        }
        // Hoofdstuk 160: hij rookte of maakte gas. Dat weet hij meteen weer (ook als hij nog niet tikt, zoals aan de rand van de
        // zichtafstand, en dan opnieuw opgeslagen wordt); zijn wolk op de server zet de eerste tick terug.
        if (tag.contains("CloudStart")) {
            entityData.set(SMOKING_START, tag.getLong("CloudStart"));
            cloudCenter = tag.contains("CloudX")
                    ? new Vec3(tag.getDouble("CloudX"), tag.getDouble("CloudY"), tag.getDouble("CloudZ")) : null;
            resumePending = true;
        }
    }
}
