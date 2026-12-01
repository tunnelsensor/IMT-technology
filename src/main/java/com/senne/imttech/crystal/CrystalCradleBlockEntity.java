package com.senne.imttech.crystal;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerGrid;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * De binnenkant van de Crystal Cradle (hoofdstuk 164): het kristal, of de machine aan staat, en hoe ver hij is.
 *
 * <b>De machine</b>: de cradle met vier Focus Lasers eromheen, aan elke kant één (noord, oost, zuid, west), op dezelfde hoogte,
 * hooguit LASER_RANGE blokken lucht ertussen, elk met zijn lens naar de cradle en elk op het stroomnet. De cradle zelf heeft
 * geen stroom nodig: de lasers betalen ({@code [power] focusLaser} per laser per tick, zolang de machine aan staat).
 *
 * <b>Hoe het loopt</b> (jouw woorden staan erbij):
 * <ol>
 *   <li><b>Laden</b> (CHARGING): de lasers schijnen op het kristal. Is het niet vol (jouw antwoord van 1 december: na een
 *       overname "is zijn kracht weg, je moet het rechargen met 1MFE"), dan gaat de stroom die de lasers betalen erin, tot het
 *       vol is ({@code crystalPower}). Een vol kristal: de lasers richten zich nog CHARGE_SECONDS. Valt een laser of de stroom
 *       weg, dan moeten ze zich opnieuw richten; wat er al in het kristal zit, blijft erin.</li>
 *   <li><b>Geladen</b> (READY): het kristal wacht op bloed. "Als je dan een bloed druppel in het crystal gooit": klik met de
 *       druppel, of gooi hem erin.</li>
 *   <li><b>Het bloed zit erin</b> (BUILDING, BUILD_SECONDS): hier valt het lot. Met EXPLODE_CHANCE (jouw antwoord: 70 %) wordt
 *       het kristal ergens in deze tijd <b>onstabiel</b> (UNSTABLE): het wordt rood, piept steeds sneller en ontploft na
 *       UNSTABLE_SECONDS. "Dit zijn wel dingen die je zelf in de hand hebt, als er iets fout gaat kun je annuleren door de
 *       machine uit te zetten en dan gebeurt er niets maar is het crystal wel kapot": zet je hem op tijd uit (een rechtsklik,
 *       of de stroom eraf), dan ontploft er niets, maar het kristal is kapot.</li>
 *   <li><b>De overname</b> (LINKED): blijft het kristal stabiel, dan begint de Soul Link voor wie het bloed erin deed (zie
 *       SoulLink): LINK_SECONDS lang (jouw woorden: 10 seconden). Zet je de machine uit, dan stopt hij eerder.</li>
 * </ol>
 * Na een overname gaat de machine uit; het kristal is heel maar leeg, en moet weer opladen (jouw antwoord van 1 december).
 * Wie in de buurt staat, leest boven zijn werkbalk hoe ver de machine is; de cradle zelf laat het ook zien (zie
 * client/crystal/CrystalCradleRenderer).
 */
public class CrystalCradleBlockEntity extends BlockEntity {
    /** Hoe ver de machine is. De volgorde niet veranderen: het nummer wordt opgeslagen. */
    public enum Phase {
        /** Uit, of geen kristal. */
        IDLE,
        CHARGING,
        READY,
        /** Het bloed zit erin; de overname bouwt op (en het lot is geworpen). */
        BUILDING,
        /** Het gaat mis: ontploft straks, tenzij de machine uitgaat. */
        UNSTABLE,
        /** De overname loopt. */
        LINKED
    }

    /** De vier kanten, in de volgorde van {@link #laserDistance}. */
    public static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    /** Zo ver (blokken) leest wie in de buurt staat hoe ver de machine is. */
    private static final double STATUS_RANGE = 8.0;

    private ItemStack crystal = ItemStack.EMPTY;
    private boolean on;
    private Phase phase = Phase.IDLE;
    /** Ticks in deze fase (bij CHARGING: hoeveel lading er al is). */
    private int progress;
    /** Van wie het bloed in het kristal is (vanaf BUILDING). */
    private @Nullable Blood blood;
    /** Wie het bloed erin deed: die krijgt de overname. */
    private @Nullable UUID hacker;
    /** Het lot: wordt dit kristal onstabiel? En zo ja, na hoeveel ticks van BUILDING. */
    private boolean doomed;
    private int unstableAt;
    /** Per kant: hoe ver de Focus Laser staat (1 = ernaast), of 0 als daar geen (goede) laser staat. Ook in jouw spel. */
    private final int[] laserDistance = new int[4];
    /** Hebben de lasers nu allemaal stroom (en staan ze er alle vier)? Ook in jouw spel: dan zie je de stralen. */
    private boolean beams;
    /** Waarom hij niet laadt (een vertaalsleutel), of leeg. */
    private String problem = "";

    public CrystalCradleBlockEntity(BlockPos pos, BlockState state) {
        super(CrystalRegistry.CRADLE_ENTITY.get(), pos, state);
    }

    // ================================================================ Vragen

    public ItemStack crystal() {
        return crystal;
    }

    public boolean hasCrystal() {
        return !crystal.isEmpty();
    }

    public boolean isOn() {
        return on;
    }

    public Phase phase() {
        return phase;
    }

    public int progress() {
        return progress;
    }

    /** Schijnen de vier lasers nu (ze staan er en hebben stroom)? */
    public boolean beams() {
        return beams;
    }

    /** Hoe ver de laser aan kant {@code side} (0-3, zie SIDES) staat, of 0. */
    public int laserDistance(int side) {
        return laserDistance[side];
    }

    /** Van wie het bloed in het kristal is, of null. */
    public @Nullable Blood blood() {
        return blood;
    }

    /** Zit het bloed erin (het lot is geworpen, of de overname loopt)? Dan is elke klik de noodstop. */
    public boolean critical() {
        return phase == Phase.BUILDING || phase == Phase.UNSTABLE || phase == Phase.LINKED;
    }

    /** Hoe vol het kristal is, van 0 tot 1 (voor de gloed en de comparator). Uit: 0. */
    public float charge() {
        if (phase == Phase.IDLE || !hasCrystal()) {
            return 0;
        }
        return SoulCrystalItem.fraction(crystal);
    }

    /** Is het kristal vol (dan richten de lasers zich nog even, en daarna neemt het bloed aan)? */
    public boolean crystalFull() {
        return hasCrystal() && SoulCrystalItem.isFull(crystal);
    }

    /** Zoveel stroom gaat er per tick in een kristal dat niet vol is: wat de vier lasers samen betalen. */
    public static int fillPerTick() {
        return Math.max(1, Math.round(4 * ImtConfig.Power.FOCUS_LASER));
    }

    public static int chargeTicks() {
        return Math.max(1, Math.round(ImtConfig.Crystal.CHARGE_SECONDS * 20));
    }

    public static int buildTicks() {
        return Math.max(1, Math.round(ImtConfig.Crystal.BUILD_SECONDS * 20));
    }

    public static int unstableTicks() {
        return Math.max(1, Math.round(ImtConfig.Crystal.UNSTABLE_SECONDS * 20));
    }

    /** Voor een comparator: 0 uit, 1-12 het kristal laadt op, 13 de lasers richten zich, 14 geladen, 15 het bloed zit erin. */
    public int comparator() {
        return switch (phase) {
            case IDLE -> 0;
            case CHARGING -> crystalFull() ? 13 : 1 + Math.round(11 * charge());
            case READY -> 14;
            default -> 15;
        };
    }

    // ================================================================ Wat een speler doet

    /** Een Soul Crystal erin leggen. */
    public void insertCrystal(ServerPlayer player, ItemStack stack) {
        if (hasCrystal()) {
            tell(player, "crystal.imttech.msg.has_crystal", ChatFormatting.YELLOW);
            return;
        }
        crystal = stack.copyWithCount(1);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0.8f);
        tell(player, "crystal.imttech.msg.crystal_in", ChatFormatting.LIGHT_PURPLE);
        changed();
    }

    /** Het kristal eruit halen (sneak + lege hand): alleen als de machine uit staat. */
    public void takeCrystal(ServerPlayer player) {
        if (!hasCrystal()) {
            tell(player, "crystal.imttech.msg.no_crystal", ChatFormatting.YELLOW);
            return;
        }
        if (on) {
            tell(player, "crystal.imttech.msg.off_first", ChatFormatting.YELLOW);
            return;
        }
        ItemStack out = crystal;
        crystal = ItemStack.EMPTY;
        if (!player.getInventory().add(out)) {
            player.drop(out, false);
        }
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        changed();
    }

    /** Aan of uit. Zit het bloed erin, dan is uit de noodstop: er ontploft niets, maar het kristal is kapot. */
    public void toggle(ServerPlayer player) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!hasCrystal()) {
            tell(player, "crystal.imttech.msg.no_crystal", ChatFormatting.YELLOW);
            return;
        }
        if (!on) {
            on = true;
            setPhase(Phase.CHARGING);
            sound(SoundEvents.BEACON_ACTIVATE, 0.9f, 1.3f);
            tell(player, "crystal.imttech.msg.on", ChatFormatting.AQUA);
            changed();
            return;
        }
        switch (phase) {
            case BUILDING, UNSTABLE -> {
                shatter(server);
                tell(player, "crystal.imttech.msg.cancelled", ChatFormatting.GOLD);
            }
            case LINKED -> {
                // De overname stopt; finishLink ziet dat de volgende tick (of meteen hieronder).
                if (hacker != null) {
                    SoulLink.end(server.getServer(), hacker);
                }
                finishLink(server);
            }
            default -> {
                switchOff(server);
                tell(player, "crystal.imttech.msg.off", ChatFormatting.GRAY);
            }
        }
    }

    /** Een Blood Drop erin (met de hand): alleen als het kristal geladen is. */
    public void insertBlood(ServerPlayer player, ItemStack stack) {
        Blood drop = Blood.of(stack);
        if (drop == null) {
            tell(player, "crystal.imttech.msg.blank_blood", ChatFormatting.YELLOW);
            return;
        }
        if (phase != Phase.READY) {
            tell(player, switch (phase) {
                case IDLE -> hasCrystal() ? "crystal.imttech.msg.blood_off" : "crystal.imttech.msg.no_crystal";
                case CHARGING -> "crystal.imttech.msg.blood_charging";
                default -> "crystal.imttech.msg.blood_busy";
            }, ChatFormatting.YELLOW);
            return;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        begin(drop, player);
    }

    /** Het bloed gaat het kristal in: het lot wordt geworpen en de overname bouwt op. */
    private void begin(Blood drop, ServerPlayer by) {
        blood = drop;
        hacker = by.getUUID();
        doomed = level != null && level.random.nextFloat() < ImtConfig.Crystal.EXPLODE_CHANCE;
        // Niet meteen en niet op het laatste moment: ergens tussen een kwart en 85 % van de opbouw.
        unstableAt = Math.round(buildTicks() * (0.25f + 0.6f * (level == null ? 0.5f : level.random.nextFloat())));
        setPhase(Phase.BUILDING);
        sound(SoundEvents.CONDUIT_ACTIVATE, 1.0f, 0.7f);
        tell(by, Component.translatable("crystal.imttech.msg.blood_in", drop.name()).withStyle(ChatFormatting.RED));
        changed();
    }

    /** Alleen voor de tests: het lot van dit kristal zelf kiezen (true = het wordt onstabiel), meteen na het bloed. */
    public void forceFate(boolean unstable, int atTick) {
        doomed = unstable;
        unstableAt = atTick;
    }

    // ================================================================ Elke tick (alleen de server)

    public void serverTick(ServerLevel server, BlockPos pos, BlockState state) {
        if (!on || !hasCrystal()) {
            if (on || phase != Phase.IDLE) {
                switchOff(server);
            }
            return;
        }
        boolean running = findLasers(server) && payLasers(server);
        lightLasers(server, running);
        if (running != beams) {
            beams = running;
            changed();
        }
        if (!running) {
            stalled(server);
        } else {
            problem = "";
            advance(server);
        }
        if (on && server.getGameTime() % 10 == 0) {
            status(server);
            sync();
        }
    }

    /** De lasers staan er niet alle vier, of er is geen stroom. */
    private void stalled(ServerLevel server) {
        switch (phase) {
            // Zit het bloed erin, dan is geen stroom hetzelfde als uitzetten: er ontploft niets, maar het kristal is kapot.
            case BUILDING, UNSTABLE -> shatter(server);
            case LINKED -> {
                if (hacker != null) {
                    SoulLink.end(server.getServer(), hacker);
                }
                finishLink(server);
            }
            default -> {
                // De lasers moeten zich opnieuw richten; wat er al in het kristal zit, blijft erin.
                if (phase == Phase.READY) {
                    setPhase(Phase.CHARGING);
                    changed();
                } else if (progress > 0) {
                    progress = 0;
                    setChanged();
                }
            }
        }
    }

    /** De lasers schijnen: een tick verder. */
    private void advance(ServerLevel server) {
        progress++;
        switch (phase) {
            case IDLE -> setPhase(Phase.CHARGING);
            case CHARGING -> {
                if (!crystalFull()) {
                    // Opladen: de stroom die de lasers betaalden, gaat het kristal in. Pas als het vol is, richten ze zich.
                    SoulCrystalItem.setEnergy(crystal, SoulCrystalItem.energy(crystal) + fillPerTick());
                    progress = 0;
                    setChanged();
                    if (server.getGameTime() % 20 == 0) {
                        sound(SoundEvents.BEACON_AMBIENT, 0.8f, 0.8f + 0.8f * charge());
                    }
                    if (crystalFull()) {
                        sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.8f, 1.0f);
                        changed();
                    }
                } else {
                    if (progress % 20 == 0) {
                        sound(SoundEvents.BEACON_AMBIENT, 0.8f, 1.6f);
                    }
                    if (progress >= chargeTicks()) {
                        setPhase(Phase.READY);
                        sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.0f, 1.3f);
                        changed();
                    }
                }
            }
            case READY -> {
                if (progress % 40 == 0) {
                    sound(SoundEvents.BEACON_AMBIENT, 0.8f, 1.6f);
                }
                takeThrownBlood(server);
            }
            case BUILDING -> {
                if (progress % 12 == 0) {
                    sound(SoundEvents.WARDEN_HEARTBEAT, 1.2f, 1.0f + 0.5f * progress / buildTicks());
                }
                if (doomed && progress >= unstableAt) {
                    setPhase(Phase.UNSTABLE);
                    sound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.2f, 0.6f);
                    changed();
                } else if (progress >= buildTicks()) {
                    startLink(server);
                }
            }
            case UNSTABLE -> {
                int left = unstableTicks() - progress;
                // Steeds sneller piepen: om de 8 ticks aan het begin, om de 2 op het eind.
                int every = Mth.clamp(2 + 6 * left / unstableTicks(), 2, 8);
                if (progress % every == 0) {
                    sound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.4f, 1.9f);
                    server.sendParticles(ParticleTypes.LAVA, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5,
                            2, 0.15, 0.15, 0.15, 0.0);
                }
                if (left <= 0) {
                    explode(server);
                }
            }
            case LINKED -> {
                SoulLink.Link link = hacker == null ? null : SoulLink.of(hacker);
                if (link == null || !link.cradle().equals(worldPosition)) {
                    finishLink(server);
                } else if (progress % 20 == 0) {
                    sound(SoundEvents.CONDUIT_AMBIENT_SHORT, 0.9f, 1.4f);
                }
            }
        }
    }

    /** Een Blood Drop die een speler in het kristal gooide (Q): die telt net als een klik. */
    private void takeThrownBlood(ServerLevel server) {
        AABB box = new AABB(worldPosition).inflate(0.25, 0.75, 0.25);
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive)) {
            Blood drop = Blood.of(item.getItem());
            if (drop != null && item.getOwner() instanceof ServerPlayer thrower && thrower.isAlive()) {
                item.getItem().shrink(1);
                if (item.getItem().isEmpty()) {
                    item.discard();
                }
                begin(drop, thrower);
                return;
            }
        }
    }

    /** De opbouw is klaar en het kristal bleef stabiel: de overname begint voor wie het bloed erin deed. */
    private void startLink(ServerLevel server) {
        ServerPlayer player = hacker == null ? null : server.getServer().getPlayerList().getPlayer(hacker);
        if (player == null || !player.isAlive() || blood == null) {
            // Hij is weg of dood: het bloed is verbruikt, het kristal blijft geladen.
            blood = null;
            hacker = null;
            setPhase(Phase.READY);
            changed();
            return;
        }
        SoulLink.start(player, blood, server, worldPosition);
        setPhase(Phase.LINKED);
        sound(SoundEvents.END_PORTAL_FRAME_FILL, 1.0f, 0.6f);
        changed();
    }

    /**
     * De overname is voorbij (de tijd is om, de hacker is dood of weg, of de machine ging uit). Jouw antwoord van 1 december:
     * het kristal gaat niet kapot, maar zijn kracht is weg: leeg, en de machine gaat uit.
     */
    private void finishLink(ServerLevel server) {
        if (hasCrystal()) {
            SoulCrystalItem.setEnergy(crystal, 0);
        }
        switchOff(server);
    }

    // ================================================================ Uit, kapot, ontploft

    /** De machine gaat uit; het kristal blijft heel (en verliest zijn lading). */
    private void switchOff(ServerLevel server) {
        boolean was = on;
        on = false;
        blood = null;
        hacker = null;
        doomed = false;
        problem = "";
        setPhase(Phase.IDLE);
        lightLasers(server, false);
        beams = false;
        if (was) {
            sound(SoundEvents.BEACON_DEACTIVATE, 0.9f, 1.2f);
        }
        changed();
    }

    /**
     * De noodstop met het bloed erin: "dan gebeurt er niets maar is het crystal wel kapot en heb je een nieuwe nodig". Het
     * kristal springt in scherven (alleen te zien en te horen), de machine gaat uit.
     */
    private void shatter(ServerLevel server) {
        crystal = ItemStack.EMPTY;
        sound(SoundEvents.GLASS_BREAK, 1.2f, 0.7f);
        sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 0.6f);
        server.sendParticles(ParticleTypes.END_ROD, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5,
                30, 0.2, 0.2, 0.2, 0.08);
        switchOff(server);
    }

    /** Het kristal ontploft. De cradle en de lasers zijn zo sterk als obsidiaan en blijven staan; de rest niet. */
    private void explode(ServerLevel server) {
        crystal = ItemStack.EMPTY;
        switchOff(server);
        float power = ImtConfig.Crystal.EXPLOSION_POWER;
        if (power > 0) {
            server.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, power,
                    ImtConfig.Crystal.EXPLOSION_BREAKS_BLOCKS ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        }
    }

    /**
     * De cradle wordt afgebroken. Zit het bloed erin, dan is dat de noodstop (het kristal is kapot); loopt de overname, dan
     * stopt die. Een heel kristal valt eruit.
     */
    public void broken(ServerLevel server) {
        if (phase == Phase.LINKED && hacker != null) {
            SoulLink.end(server.getServer(), hacker);
        }
        boolean lost = phase == Phase.BUILDING || phase == Phase.UNSTABLE;
        if (phase == Phase.LINKED && hasCrystal()) {
            SoulCrystalItem.setEnergy(crystal, 0); // de overname liep: zijn kracht is weg
        }
        lightLasers(server, false);
        if (hasCrystal() && !lost) {
            Block.popResource(server, worldPosition, crystal);
        } else if (hasCrystal()) {
            server.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.2f, 0.7f);
        }
        crystal = ItemStack.EMPTY;
        on = false;
        phase = Phase.IDLE;
    }

    // ================================================================ De vier lasers

    /**
     * Zoekt aan elke kant de Focus Laser: op dezelfde hoogte, hooguit LASER_RANGE blokken lucht ertussen, met zijn lens naar de
     * cradle. Geeft true als ze er alle vier staan; zo niet, dan zegt {@link #problem} waarom.
     */
    private boolean findLasers(ServerLevel server) {
        int range = Math.max(1, Math.round(ImtConfig.Crystal.LASER_RANGE));
        boolean all = true;
        boolean changed = false;
        for (int side = 0; side < SIDES.length; side++) {
            Direction direction = SIDES[side];
            int found = 0;
            for (int distance = 1; distance <= range + 1; distance++) {
                BlockPos at = worldPosition.relative(direction, distance);
                BlockState there = server.getBlockState(at);
                if (there.is(CrystalRegistry.FOCUS_LASER.get())) {
                    if (there.getValue(FocusLaserBlock.FACING) == direction.getOpposite()) {
                        found = distance;
                    }
                    break;
                }
                if (!there.getCollisionShape(server, at).isEmpty()) {
                    break; // iets in de weg
                }
            }
            if (laserDistance[side] != found) {
                laserDistance[side] = found;
                changed = true;
            }
            all &= found > 0;
        }
        if (changed) {
            changed();
        }
        if (!all) {
            problem = "crystal.imttech.status.lasers";
        }
        return all;
    }

    /** Elke laser betaalt uit het net waar hij aan hangt. Geeft false als er een geen stroom heeft. */
    private boolean payLasers(ServerLevel server) {
        boolean all = true;
        for (int side = 0; side < SIDES.length; side++) {
            BlockPos at = worldPosition.relative(SIDES[side], laserDistance[side]);
            all &= PowerGrid.pay(server, at, ImtConfig.Power.FOCUS_LASER);
        }
        if (!all) {
            problem = "crystal.imttech.status.power";
        }
        return all;
    }

    /** De lichtjes van de lasers aan of uit (de stand LIT van elk blok), alleen als het verandert. */
    private void lightLasers(ServerLevel server, boolean lit) {
        for (int side = 0; side < SIDES.length; side++) {
            if (laserDistance[side] <= 0) {
                continue;
            }
            BlockPos at = worldPosition.relative(SIDES[side], laserDistance[side]);
            BlockState there = server.getBlockState(at);
            if (there.is(CrystalRegistry.FOCUS_LASER.get()) && there.getValue(FocusLaserBlock.LIT) != lit) {
                server.setBlock(at, there.setValue(FocusLaserBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
    }

    // ================================================================ Wat je leest en hoort

    /** Wie in de buurt staat, leest boven zijn werkbalk hoe ver de machine is (twee keer per seconde). */
    private void status(ServerLevel server) {
        Component line;
        if (!problem.isEmpty()) {
            line = Component.translatable(problem).withStyle(ChatFormatting.YELLOW);
        } else {
            line = switch (phase) {
                case CHARGING -> crystalFull()
                        ? Component.translatable("crystal.imttech.status.focusing",
                                Math.round(100f * Math.min(progress, chargeTicks()) / chargeTicks())).withStyle(ChatFormatting.AQUA)
                        : Component.translatable("crystal.imttech.status.charging", Math.round(charge() * 100),
                                String.format(java.util.Locale.ROOT, "%,d", SoulCrystalItem.energy(crystal)),
                                String.format(java.util.Locale.ROOT, "%,d", SoulCrystalItem.capacity())).withStyle(ChatFormatting.AQUA);
                case READY -> Component.translatable("crystal.imttech.status.ready").withStyle(ChatFormatting.LIGHT_PURPLE);
                case BUILDING -> Component.translatable("crystal.imttech.status.building", blood == null ? "?" : blood.name())
                        .withStyle(ChatFormatting.RED);
                case UNSTABLE -> Component.translatable("crystal.imttech.status.unstable",
                                String.format(java.util.Locale.ROOT, "%.1f", Math.max(0, unstableTicks() - progress) / 20.0f))
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
                default -> null;
            };
        }
        if (line == null) {
            return;
        }
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.5;
        double z = worldPosition.getZ() + 0.5;
        for (ServerPlayer player : server.players()) {
            if (player.distanceToSqr(x, y, z) <= STATUS_RANGE * STATUS_RANGE) {
                player.displayClientMessage(line, true);
            }
        }
    }

    private void tell(ServerPlayer player, String key, ChatFormatting colour) {
        tell(player, Component.translatable(key).withStyle(colour));
    }

    private void tell(ServerPlayer player, Component line) {
        player.displayClientMessage(line, true);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        if (level != null) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    private void setPhase(Phase next) {
        if (phase != next) {
            phase = next;
            progress = 0;
        }
    }

    // ================================================================ Opslaan en naar jouw spel

    /** Er veranderde iets dat je ziet: opslaan, het licht van de cradle bijwerken, en naar de spelers in de buurt. */
    private void changed() {
        setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(CrystalCradleBlock.LIT) && state.getValue(CrystalCradleBlock.LIT) != on) {
            level.setBlock(worldPosition, state.setValue(CrystalCradleBlock.LIT, on), Block.UPDATE_CLIENTS);
        }
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!crystal.isEmpty()) {
            tag.put("Crystal", crystal.save(registries));
        }
        tag.putBoolean("On", on);
        tag.putInt("Phase", phase.ordinal());
        tag.putInt("Progress", progress);
        tag.putIntArray("Lasers", laserDistance);
        tag.putBoolean("Beams", beams);
        if (blood != null) {
            tag.putUUID("BloodId", blood.id());
            tag.putString("BloodName", blood.name());
        }
        if (hacker != null) {
            tag.putUUID("Hacker", hacker);
        }
        tag.putBoolean("Doomed", doomed);
        tag.putInt("UnstableAt", unstableAt);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        crystal = tag.contains("Crystal") ? ItemStack.parseOptional(registries, tag.getCompound("Crystal")) : ItemStack.EMPTY;
        on = tag.getBoolean("On");
        int ordinal = tag.getInt("Phase");
        phase = ordinal >= 0 && ordinal < Phase.values().length ? Phase.values()[ordinal] : Phase.IDLE;
        progress = tag.getInt("Progress");
        int[] lasers = tag.getIntArray("Lasers");
        for (int side = 0; side < laserDistance.length; side++) {
            laserDistance[side] = side < lasers.length ? lasers[side] : 0;
        }
        beams = tag.getBoolean("Beams");
        blood = tag.hasUUID("BloodId") ? new Blood(tag.getUUID("BloodId"), tag.getString("BloodName")) : null;
        hacker = tag.hasUUID("Hacker") ? tag.getUUID("Hacker") : null;
        doomed = tag.getBoolean("Doomed");
        unstableAt = tag.getInt("UnstableAt");
    }

    /**
     * Wat jouw spel krijgt om de cradle te tekenen: het kristal, de fase, de lading en de lasers. Niet wie het bloed erin deed
     * en niet het lot: dat het kristal onstabiel gaat worden, mag je spel niet vooraf weten.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!crystal.isEmpty()) {
            tag.put("Crystal", crystal.save(registries));
        }
        tag.putBoolean("On", on);
        tag.putInt("Phase", phase.ordinal());
        tag.putInt("Progress", progress);
        tag.putIntArray("Lasers", laserDistance);
        tag.putBoolean("Beams", beams);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** De spelers in de buurt (voor de tests: wie zou de status lezen). */
    public List<ServerPlayer> nearby(ServerLevel server) {
        return server.getPlayers(player -> player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5) <= STATUS_RANGE * STATUS_RANGE);
    }
}
