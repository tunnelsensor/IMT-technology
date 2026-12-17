package com.senne.imttech.logic;

import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.security.BaseTrust;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * De "binnenkant" van een keycardlezer of codepaneel: zijn naam ("Lab door"), en wie hem neerzette. Met die
 * naam noem je hem in je diagram: {@code when keycard("Lab door"):}.
 *
 * De naam komt uit een aambeeld, of krijgt hij bij het neerzetten ("Reader 2"); je verandert hem in
 * de app Logic of Devices op de desktop, of met sneak + rechtsklik (13 oktober, zie InputDevices). Breek je
 * hem af, dan houdt het item de naam (zoals een camera).
 *
 * Wie hem neerzette (13 oktober) bepaalt mee wie hem zo mag hernoemen (zie security/BaseTrust). Een lezer of
 * paneel van vóór die dag heeft nog geen eigenaar.
 */
public class InputDeviceBlockEntity extends BlockEntity implements BaseTrust.Placed, com.senne.imttech.lan.NamedDevice {
    /** Zo lang mag de naam hooguit zijn. */
    public static final int MAX_NAME = 24;

    private String name = "";
    private @Nullable UUID owner;
    private String ownerName = "";
    /** Hoofdstuk 144: wie een vinger- of oogscanner kent (namen, kleine letters); een gewone lezer gebruikt dit niet. */
    private final java.util.List<String> scanNames = new java.util.ArrayList<>();

    public java.util.List<String> scanNames() {
        return scanNames;
    }

    // Hoofdstuk 163: de code die nu op een codepaneel ingetikt wordt (zie CodePanelBlock). Alleen in het geheugen, nooit
    // bewaard, en de cijfers zelf alleen op de server.
    /** Op de server: de cijfers tot nu toe. In het spel van een speler altijd leeg. */
    private String typed = "";
    /** Hoeveel cijfers er staan (op de server en, via een blokbericht, in het spel van wie in de buurt is). */
    private int typedCount;
    /** De toets die het laatst ingedrukt werd (alleen in het spel van een speler: hij licht even op), of -1. */
    private int lastKey = -1;
    /** Wanneer de laatste toets ingedrukt werd (speltijd van deze kant); -1 = nog nooit. */
    private long lastKeyTime = -1;

    // Hoofdstuk 170: stof op de toetsen van een codepaneel (de Bypass Kit, op het paneel in de wereld). Iedereen in de buurt
    // ziet het (jouw keuze: "iedereen ziet het"), tot het na DUST_TICKS weg is. Niet bewaard: na een herstart is het stof weg.
    /** Zo lang (ticks) blijft het stof zichtbaar na de laatste veeg: vijf minuten (mijn invulling). */
    public static final int DUST_TICKS = 6000;
    /** De laatste zoveel ticks vervaagt het. */
    private static final int DUST_FADE = 400;
    /** Per toets hoeveel stof erop ligt, 0 tot 1 (op de server en, via syncDust, in het spel van wie in de buurt is). */
    private final float[] dust = new float[CodePanelBlock.KEY_COUNT];
    /**
     * Per toets de afdrukken die het stof laat zien: hoe vaak dat cijfer in de code zit (0 = geen afdrukken; hoe vaker, hoe
     * dikker). Alleen ingevuld voor een toets die helemaal gestoft is: daarvoor zie je ze nog niet.
     */
    private final byte[] prints = new byte[CodePanelBlock.KEY_COUNT];
    /** Tot wanneer (speltijd van deze kant) het stof zichtbaar is; -1 = er ligt geen stof. */
    private long dustUntil = -1;

    // Hoofdstuk 171: een gekraakte keycardlezer. Bewaard (ook in het item als je hem weghakt): de groep van de kaart die hij
    // namaakt, in welke hoek de verborgen knop zit (0 linksboven, 1 rechtsboven, 2 linksonder, 3 rechtsonder), of er een
    // Reader Receiver in zit, en welke Remote eraan hangt. Naar de spelers gaat alleen DAT hij gekraakt is (voor het scheve
    // deksel en de vonkjes), niet de groep of de hoek.
    private @Nullable String tamperGroup;
    private int tamperButton;
    private boolean tamperReceiver;
    private @Nullable UUID tamperRemote;
    /** In het spel van een speler: is deze lezer gekraakt? (Op de server: {@code tamperGroup != null}.) */
    private boolean tamperedClient;
    /** Wanneer de knop of de Remote hem het laatst opende (niet bewaard): hooguit eens per seconde. */
    private long lastTrigger = -1;
    /**
     * Het circuit dat nu open ligt (een hack of een reparatie, niet bewaard): 0 = dicht, 1 = een hack, 2 = een hack met een
     * Receiver, 3 = een reparatie; het getal waar het raster uit komt, en hoe elk stukje nu gedraaid is. Gaat naar de
     * spelers in de buurt, die het live op het blok zien.
     */
    private int circuitMode;
    private long circuitSeed;
    private byte[] circuitRot = new byte[0];

    public InputDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INPUT_DEVICE.get(), pos, state);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void setName(String name) {
        this.name = cleanName(name);
        setChanged();
    }

    @Override
    public @Nullable UUID owner() {
        return owner;
    }

    @Override
    public String ownerName() {
        return ownerName;
    }

    @Override
    public void setOwner(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    // ================================================================ Het codepaneel (hoofdstuk 163)

    /** Op de server: de cijfers die nu op dit paneel staan ("" als er te lang niets bijkwam, zie CodePanelBlock.timeoutTicks). */
    public String typedCode(long now) {
        if (lastKeyTime < 0 || now - lastKeyTime > CodePanelBlock.timeoutTicks()) {
            typed = "";
            typedCount = 0;
        }
        return typed;
    }

    /** Op de server: dit staat er nu, en er werd net een toets ingedrukt. */
    public void setTypedCode(String code, long now) {
        typed = code;
        typedCount = code.length();
        lastKeyTime = now;
    }

    /** Hoeveel sterretjes het schermpje van het paneel nu toont (0 als er te lang niets bijkwam). */
    public int shownDigits(long now) {
        return lastKeyTime < 0 || now - lastKeyTime > CodePanelBlock.timeoutTicks() ? 0 : typedCount;
    }

    /** De toets die nu nog oplicht (in het spel van een speler: {@code ticks} lang na het indrukken), of -1. */
    public int litKey(long now, int ticks) {
        return lastKey >= 0 && lastKeyTime >= 0 && now - lastKeyTime < ticks ? lastKey : -1;
    }

    /**
     * Het blokbericht van CodePanelBlock.press: welke toets, en hoeveel cijfers er nu staan. Op de server zeggen we alleen
     * "ja, stuur het door"; in het spel van een speler onthouden we het voor de tekenaar (client/CodePanelRenderer).
     */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != CodePanelBlock.EVENT_KEY) {
            return super.triggerEvent(id, param);
        }
        if (level != null && level.isClientSide) {
            lastKey = param & 15;
            typedCount = param >> 4;
            lastKeyTime = level.getGameTime();
        }
        return true;
    }

    // ================================================================ Stof op het codepaneel (hoofdstuk 170)

    /** Hoeveel stof er op deze toets ligt (0 tot 1), met het vervagen op het eind erbij. */
    public float dust(int key, long now) {
        if (key < 0 || key >= dust.length || dustUntil < 0 || now >= dustUntil) {
            return 0.0f;
        }
        float fade = Math.min(1.0f, (dustUntil - now) / (float) DUST_FADE);
        return dust[key] * fade;
    }

    /** De afdrukken die het stof op deze toets laat zien (hoe vaak het cijfer in de code zit), of 0 als hij nog niet gestoft is. */
    public int prints(int key, long now) {
        return key < 0 || key >= prints.length || dust(key, now) <= 0.0f ? 0 : prints[key];
    }

    /** Is deze toets helemaal gestoft (en ligt het stof er nog)? */
    public boolean dusted(int key, long now) {
        return key >= 0 && key < dust.length && dustUntil >= 0 && now < dustUntil && dust[key] >= 1.0f;
    }

    /**
     * Op de server: wat stof op deze toets (een veeg van de Bypass Kit). Is hij nu helemaal gestoft, dan komen de afdrukken
     * tevoorschijn ({@code printsWhenDone}). Het stof blijft vanaf nu weer {@link #DUST_TICKS} liggen. Geeft true als wat de
     * spelers in de buurt zien, veranderde (een kwart erbij, of de afdrukken): dan moet {@link #syncDust} het doorsturen.
     */
    public boolean addDust(int key, float amount, int printsWhenDone, long now) {
        if (key < 0 || key >= dust.length) {
            return false;
        }
        if (dustUntil < 0 || now >= dustUntil) {
            java.util.Arrays.fill(dust, 0.0f);
            java.util.Arrays.fill(prints, (byte) 0);
        }
        int stepBefore = (int) (dust[key] * 4);
        dust[key] = Math.min(1.0f, dust[key] + amount);
        boolean changed = (int) (dust[key] * 4) != stepBefore;
        if (dust[key] >= 1.0f && prints[key] != (byte) printsWhenDone) {
            prints[key] = (byte) Math.max(0, Math.min(CodePanelBlock.MAX_CODE, printsWhenDone));
            changed = true;
        }
        boolean wasClean = dustUntil < 0 || now >= dustUntil;
        dustUntil = now + DUST_TICKS;
        return changed || wasClean;
    }

    /** Op de server: stuur het stof naar de spelers in de buurt (een blokupdate met {@link #getUpdateTag}). */
    public void syncDust() {
        if (level != null && !level.isClientSide) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Wat de spelers in de buurt van dit apparaat moeten weten: alleen het stof (de naam en de eigenaar blijven op de
     * server). Gaat mee als de chunk geladen wordt, en na {@link #syncDust}.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeDust(tag);
        writeLive(tag);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** In het spel van een speler: alleen het stof overnemen (niet de naam: die stuurt de server niet). */
    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readDust(tag);
        readLive(tag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection,
                             net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        readDust(packet.getTag());
        readLive(packet.getTag());
    }

    /** Het stof als gegevens: per toets het stof in procenten, de afdrukken, en hoeveel ticks het nog blijft. */
    private void writeDust(CompoundTag tag) {
        long now = level == null ? 0 : level.getGameTime();
        if (dustUntil < 0 || now >= dustUntil) {
            return;
        }
        int[] percent = new int[dust.length];
        for (int i = 0; i < dust.length; i++) {
            percent[i] = Math.round(dust[i] * 100);
        }
        tag.putIntArray("Dust", percent);
        tag.putByteArray("Prints", prints.clone());
        tag.putLong("DustLeft", dustUntil - now);
    }

    /** Het stof uit gegevens (zie {@link #writeDust}); zonder "Dust" ligt er geen stof. */
    private void readDust(CompoundTag tag) {
        long now = level == null ? 0 : level.getGameTime();
        if (!tag.contains("Dust")) {
            dustUntil = -1;
            java.util.Arrays.fill(dust, 0.0f);
            java.util.Arrays.fill(prints, (byte) 0);
            return;
        }
        int[] percent = tag.getIntArray("Dust");
        byte[] shown = tag.getByteArray("Prints");
        for (int i = 0; i < dust.length; i++) {
            dust[i] = i < percent.length ? Math.max(0, Math.min(100, percent[i])) / 100.0f : 0.0f;
            prints[i] = i < shown.length ? shown[i] : 0;
        }
        dustUntil = now + Math.max(1L, tag.getLong("DustLeft"));
    }

    // ================================================================ Een gekraakte lezer (hoofdstuk 171)

    /** Is deze lezer gekraakt (op de server en in het spel van een speler)? */
    public boolean tampered() {
        return level != null && level.isClientSide ? tamperedClient : tamperGroup != null;
    }

    /** Op de server: de groep van de kaart die de gekraakte lezer namaakt ("" = een kaart zonder groep), of null. */
    public @Nullable String tamperGroup() {
        return tamperGroup;
    }

    /** Op de server: in welke hoek de verborgen knop zit (0 tot 3). */
    public int tamperButton() {
        return tamperButton;
    }

    /** Op de server: zit er een Reader Receiver in? */
    public boolean hasReceiver() {
        return tamperGroup != null && tamperReceiver;
    }

    /** Op de server: de Remote die eraan hangt, of null. */
    public @Nullable UUID tamperRemote() {
        return tamperRemote;
    }

    /** Op de server: gekraakt, met deze groep, deze knop, en misschien een Receiver. */
    public void setTamper(String group, int button, boolean receiver) {
        tamperGroup = group;
        tamperButton = Math.floorMod(button, 4);
        tamperReceiver = receiver;
        tamperRemote = null;
        syncLive();
    }

    /** Op de server: deze Remote hangt eraan. */
    public void setTamperRemote(@Nullable UUID remote) {
        tamperRemote = remote;
        setChanged();
    }

    /** Op de server: weer heel (gerepareerd). */
    public void clearTamper() {
        tamperGroup = null;
        tamperReceiver = false;
        tamperRemote = null;
        syncLive();
    }

    /** Op de server: mag de knop of de Remote hem nu openen (hooguit eens per {@code gap} ticks)? Zo ja, dan telt het. */
    public boolean mayTrigger(long now, int gap) {
        if (lastTrigger >= 0 && now - lastTrigger < gap && now >= lastTrigger) {
            return false;
        }
        lastTrigger = now;
        return true;
    }

    /** Het circuit dat nu open ligt: 0 = dicht, 1 = een hack, 2 = een hack met een Receiver, 3 = een reparatie. */
    public int circuitMode() {
        return circuitMode;
    }

    public long circuitSeed() {
        return circuitSeed;
    }

    /** Hoe elk stukje nu gedraaid is (een kopie). */
    public int[] circuitRotations() {
        int[] rotations = new int[circuitRot.length];
        for (int i = 0; i < rotations.length; i++) {
            rotations[i] = circuitRot[i];
        }
        return rotations;
    }

    /** Op de server: dit circuit ligt nu open, zo gedraaid. */
    public void setCircuit(int mode, long seed, int[] rotations) {
        circuitMode = mode;
        circuitSeed = seed;
        circuitRot = new byte[rotations.length];
        for (int i = 0; i < rotations.length; i++) {
            circuitRot[i] = (byte) rotations[i];
        }
        syncLive();
    }

    /** Op de server: het deksel gaat weer dicht. */
    public void clearCircuit() {
        if (circuitMode != 0) {
            circuitMode = 0;
            circuitRot = new byte[0];
            syncLive();
        }
    }

    /** Op de server: stuur het naar de spelers in de buurt (dezelfde blokupdate als het stof). */
    private void syncLive() {
        if (level != null && !level.isClientSide) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /** Wat de spelers in de buurt van een lezer moeten weten: of hij gekraakt is, en het circuit dat open ligt. */
    private void writeLive(CompoundTag tag) {
        if (tamperGroup != null) {
            tag.putBoolean("Tampered", true);
        }
        if (circuitMode != 0) {
            tag.putInt("CircuitMode", circuitMode);
            tag.putLong("CircuitSeed", circuitSeed);
            tag.putByteArray("CircuitRot", circuitRot.clone());
        }
    }

    private void readLive(CompoundTag tag) {
        tamperedClient = tag.getBoolean("Tampered");
        circuitMode = tag.getInt("CircuitMode");
        circuitSeed = tag.getLong("CircuitSeed");
        circuitRot = tag.getByteArray("CircuitRot").clone();
    }

    /** De gekraakte staat als gegevens (voor de save en voor het item als je hem weghakt), of null als hij heel is. */
    private @Nullable CompoundTag tamperTag() {
        if (tamperGroup == null) {
            return null;
        }
        CompoundTag tamper = new CompoundTag();
        tamper.putString("Group", tamperGroup);
        tamper.putInt("Button", tamperButton);
        tamper.putBoolean("Receiver", tamperReceiver);
        if (tamperRemote != null) {
            tamper.putUUID("Remote", tamperRemote);
        }
        return tamper;
    }

    private void readTamper(@Nullable CompoundTag tamper) {
        if (tamper == null || !tamper.contains("Group")) {
            tamperGroup = null;
            tamperReceiver = false;
            tamperRemote = null;
            return;
        }
        tamperGroup = tamper.getString("Group");
        tamperButton = Math.floorMod(tamper.getInt("Button"), 4);
        tamperReceiver = tamper.getBoolean("Receiver");
        tamperRemote = tamper.hasUUID("Remote") ? tamper.getUUID("Remote") : null;
    }

    /** Een naam zonder rare tekens of kleurcodes, zonder spaties eromheen, en niet te lang. */
    public static String cleanName(String name) {
        StringBuilder clean = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (c >= ' ' && c != 127 && c != '§' && c != '"' && c != '\\') {
                clean.append(c);
            }
        }
        String result = clean.toString().strip();
        return result.length() > MAX_NAME ? result.substring(0, MAX_NAME).strip() : result;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Name", name);
        if (!scanNames.isEmpty()) {
            tag.putString("ScanNames", String.join("\n", scanNames));
        }
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        CompoundTag tamper = tamperTag();
        if (tamper != null) {
            tag.put("Tamper", tamper);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        scanNames.clear();
        if (tag.contains("ScanNames")) {
            for (String known : tag.getString("ScanNames").split("\n")) {
                if (!known.isBlank()) {
                    scanNames.add(known);
                }
            }
        }
        name = tag.getString("Name");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        readTamper(tag.contains("Tamper") ? tag.getCompound("Tamper") : null);
        // Alleen voor de animaties van How it works (die vullen een block entity met gegevens in plaats van blokberichten):
        // zoveel cijfers staan er nu op het codepaneel, en deze toets werd net ingedrukt. Een echt paneel bewaart dit nooit.
        if (tag.contains("ShownDigits")) {
            typedCount = tag.getInt("ShownDigits");
            lastKey = tag.contains("LitKey") ? tag.getInt("LitKey") : -1;
            lastKeyTime = level == null ? 0 : level.getGameTime();
        }
        // Hoofdstuk 170, ook alleen voor How it works: het stof op de toetsen (zoals de server het naar de spelers stuurt).
        if (tag.contains("Dust")) {
            readDust(tag);
        }
        // Hoofdstuk 171, ook alleen voor How it works: een gekraakte lezer en een circuit dat open ligt.
        if (tag.contains("Tampered") || tag.contains("CircuitMode")) {
            readLive(tag);
        }
    }

    /** Breek je hem af, dan krijgt het item zijn naam mee (zie de loot table: copy_components). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!name.isEmpty()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        CompoundTag tamper = tamperTag();
        if (tamper != null) {
            components.set(com.senne.imttech.registry.ModDataComponents.READER_TAMPER.get(), tamper);
        }
    }

    /** Een weggehakte gekraakte lezer die je weer neerzet, is nog altijd gekraakt (hoofdstuk 171). */
    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        CompoundTag tamper = components.get(com.senne.imttech.registry.ModDataComponents.READER_TAMPER.get());
        if (tamper != null) {
            readTamper(tamper);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Name");
        tag.remove("Tamper");
    }
}
