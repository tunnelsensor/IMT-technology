package com.senne.imttech.security;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * De "binnenkant" van een bewakingscamera: zijn naam, en hoever hij van zijn gewone richting is
 * gedraaid (pan: links/rechts) en gekanteld (tilt: omhoog/omlaag). Dat stel je in op de desktop,
 * hooguit {@link #MAX_TURN} graden elke kant op. De naam geef je in een aambeeld of op de desktop
 * (de knop Rename bij het grote beeld); breek je hem af, dan houdt het item die naam.
 *
 * Op de server kijkt hij elke twee seconden of hij stroom heeft en of de camera's van zijn netwerk
 * aan staan, en betaalt hij een beetje stroom (ImtConfig.Power.CAMERA_UPKEEP). Dat zet hij in het
 * blok (CameraBlock.ONLINE), zodat jouw spel weet of er beeld is.
 *
 * Naam, pan en tilt gaan ook naar je spel: daar tekent de bewakingsmuur het beeld vanaf de lens
 * (zie {@link #eye}) in de richting {@link #yaw()}/{@link #pitch()}.
 *
 * Sinds hoofdstuk 93 onthoudt hij ook wie hem neerzette ({@link BaseTrust.Placed}): wie dat is, of wie vertrouwd is in de
 * basis, geeft hem met sneak + rechtsklik een andere naam (zie CameraNames), net als bij een keycardlezer.
 */
public class CameraBlockEntity extends BlockEntity implements BaseTrust.Placed, com.senne.imttech.lan.DevicePower.Idle {
    /** Zoveel graden mag je hem hooguit draaien of kantelen (elke kant op). */
    public static final float MAX_TURN = 60f;
    /** Zo lang mag zijn naam hooguit zijn (tekens). */
    public static final int MAX_NAME = 32;

    private String name = "";
    /** Wie hem neerzette (hoofdstuk 93), of null: van vóór 12 november, of uit een gebouw (de toren). */
    private @Nullable java.util.UUID owner;
    private String ownerName = "";
    /** Graden naar rechts (+) of links (-) van waar hij gewoon heen kijkt. */
    private float pan;
    /** Graden omlaag (+) of omhoog (-) van zijn gewone kanteling. */
    private float tilt;
    /** Hoofdstuk 146: zit er een face chip in? Dan meldt hij wie hij ziet aan when seen:. */
    private boolean faceChip;
    /** Hoofdstuk 146: zit er een AI chip in? Dan herkent hij zelf en start when recognized:. */
    private boolean aiChip;
    /** Hoofdstuk 146: de opnames, oudste eerst: wanneer (spelwereldtijd) en wie. Bewaard in het blok. */
    public record Recording(long time, String player) {}
    private final java.util.ArrayList<Recording> recordings = new java.util.ArrayList<>();

    /** Zoveel opnames mag deze camera houden volgens [logic] cameraRecordingGb en recordingMb (altijd minstens 0). */
    public static int maxRecordings() {
        double gb = ImtConfig.Logic.CAMERA_RECORDING_GB;
        double mb = Math.max(1, ImtConfig.Logic.RECORDING_MB);
        return (int) Math.min(500, Math.max(0, Math.floor(gb * 1024 / mb)));
    }

    public java.util.List<Recording> recordings() {
        return java.util.Collections.unmodifiableList(recordings);
    }

    /** Een opname erbij; de oudste vallen eraf als het maximum bereikt is. */
    public void record(long time, String player) {
        int max = maxRecordings();
        if (max == 0) {
            return;
        }
        recordings.add(new Recording(time, player));
        while (recordings.size() > max) {
            recordings.remove(0);
        }
        setChanged();
    }

    /** Zoeken in de opnames (hoofdstuk 146): alle opnames van deze speler, nieuwste eerst. */
    public java.util.List<Recording> search(String player) {
        java.util.List<Recording> found = new java.util.ArrayList<>();
        for (int i = recordings.size() - 1; i >= 0; i--) {
            if (recordings.get(i).player().equalsIgnoreCase(player)) {
                found.add(recordings.get(i));
            }
        }
        return found;
    }

    /** Zoveel MB aan opnames staat er nu. */
    public double recordedMb() {
        return recordings.size() * (double) Math.max(1, ImtConfig.Logic.RECORDING_MB);
    }

    /** Wanneer elke speler het laatst gemeld werd (alleen op de server, niet bewaard). */
    private final java.util.Map<java.util.UUID, Long> lastSeen = new java.util.HashMap<>();

    public CameraBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SECURITY_CAMERA.get(), pos, state);
    }

    public String name() {
        return name;
    }

    /** Een nieuwe naam (netjes gemaakt, zie {@link #cleanName}). Leeg = weer "Camera 3" op de desktop. */
    public void setName(String name) {
        this.name = cleanName(name);
        changed();
    }

    /**
     * Een naam zoals we hem bewaren: zonder onzichtbare tekens en zonder het teken waarmee
     * Minecraft tekst kleurt, zonder spaties voor en achter, en hooguit {@link #MAX_NAME} tekens.
     */
    public static String cleanName(String name) {
        StringBuilder clean = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (c >= ' ' && c != 127 && c != '§') {
                clean.append(c);
            }
        }
        String result = clean.toString().strip();
        return result.length() > MAX_NAME ? result.substring(0, MAX_NAME).strip() : result;
    }

    // ================================================================ Wie hem neerzette (hoofdstuk 93)

    @Override
    public @Nullable java.util.UUID owner() {
        return owner;
    }

    @Override
    public String ownerName() {
        return ownerName;
    }

    @Override
    public void setOwner(net.minecraft.server.level.ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    public boolean hasFaceChip() {
        return faceChip;
    }

    public boolean hasAiChip() {
        return aiChip;
    }

    public void setAiChip(boolean aiChip) {
        this.aiChip = aiChip;
        changed();
    }

    /** Een face chip erin (true) of eruit (false). */
    public void setFaceChip(boolean faceChip) {
        this.faceChip = faceChip;
        changed();
    }

    public float pan() {
        return pan;
    }

    public float tilt() {
        return tilt;
    }

    /** Een stukje draaien en/of kantelen (vanaf de desktop), binnen de grenzen. */
    public void aim(float dPan, float dTilt) {
        pan = Mth.clamp(pan + dPan, -MAX_TURN, MAX_TURN);
        tilt = Mth.clamp(tilt + dTilt, -MAX_TURN, MAX_TURN);
        changed();
    }

    /** Bewaren, en de nieuwe stand naar de spelers in de buurt sturen. */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ================================================================ Waar hij heen kijkt

    /** De richting waar hij zonder draaien heen kijkt (graden, zoals de draaiing van een speler). */
    public static float baseYaw(BlockState state) {
        return state.getValue(CameraBlock.FACING).toYRot();
    }

    /**
     * Hoeveel hij zonder kantelen omlaag kijkt: aan de muur net zoveel als het model gekanteld is
     * (22,5 graden), aan het plafond iets meer, op de vloer recht vooruit.
     */
    public static float basePitch(BlockState state) {
        return switch (state.getValue(CameraBlock.FACE)) {
            case WALL -> 22.5f;
            case CEILING -> 30f;
            case FLOOR -> 0f;
        };
    }

    public float yaw() {
        return baseYaw(getBlockState()) + pan;
    }

    public float pitch() {
        return Mth.clamp(basePitch(getBlockState()) + tilt, -80f, 85f);
    }

    /**
     * Waar de lens zit (het "oog" van de camera) in de wereld: net voor de lens, in de richting waar
     * hij kijkt. Uitgerekend uit het model (tools/generate_block_models.py, security_camera): de
     * voorkant van de gekantelde lens ligt zo'n 0,28 blok voor het midden van het blok.
     */
    public static Vec3 eye(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(CameraBlock.FACING);
        AttachFace face = state.getValue(CameraBlock.FACE);
        double up = switch (face) {
            case WALL -> -0.03;
            case CEILING -> -0.04;
            case FLOOR -> -0.06;
        };
        return Vec3.atCenterOf(pos).add(facing.getStepX() * 0.34, up, facing.getStepZ() * 0.34);
    }

    // ================================================================ Stroom (op de server)

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if ((level.getGameTime() + pos.hashCode()) % 40 == 0) {
            updateOnline(level, pos, state);
        }
        if ((faceChip || aiChip) && state.getValue(CameraBlock.ONLINE) && (level.getGameTime() + pos.hashCode()) % SEE_INTERVAL == 0) {
            lookForPlayers(level, pos, state);
        }
    }

    /** Zo vaak (ticks) kijkt een camera met een face chip om zich heen. */
    public static final int SEE_INTERVAL = 10;
    /** Zo ver (blokken) ziet hij een gezicht, en zo breed (graden, elke kant) is zijn blikveld. */
    public static final double SEE_RANGE = 16;
    public static final double SEE_HALF_ANGLE = 50;
    /** Dezelfde speler meldt hij hooguit zo vaak (ticks). */
    public static final int SEE_AGAIN = 100;

    /**
     * Hoofdstuk 146: ziet hij een speler (in zijn blikveld, op afstand, zonder muur ertussen)? Dan start when seen: bij de
     * kern van zijn netwerk. Dezelfde speler meldt hij pas na {@link #SEE_AGAIN} ticks weer. Een speler die zich verbergt
     * (onzichtbaar) of in creative/spectator zit, ziet hij niet.
     */
    private void lookForPlayers(ServerLevel level, BlockPos pos, BlockState state) {
        SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, pos);
        if (core == null) {
            return;
        }
        boolean seenWanted = faceChip && com.senne.imttech.logic.LogicRunner.listensToSeen(core, com.senne.imttech.logic.program.Op.SEEN);
        boolean recognizedWanted = aiChip && com.senne.imttech.logic.LogicRunner.listensToSeen(core, com.senne.imttech.logic.program.Op.RECOGNIZED);
        // Een camera met een chip neemt altijd op, ook als er geen diagram luistert.
        Vec3 eye = eye(pos, state);
        Vec3 look = Vec3.directionFromRotation(pitch(), yaw());
        long now = level.getGameTime();
        lastSeen.values().removeIf(t -> now - t > SEE_AGAIN * 4L);
        for (net.minecraft.server.level.ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isInvisible() || player.distanceToSqr(eye) > SEE_RANGE * SEE_RANGE) {
                continue;
            }
            Vec3 face = player.getEyePosition();
            Vec3 toward = face.subtract(eye);
            if (toward.lengthSqr() < 1.0e-4 || Math.toDegrees(Math.acos(Mth.clamp(look.dot(toward.normalize()), -1, 1))) > SEE_HALF_ANGLE) {
                continue;
            }
            net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(eye, face,
                    net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                continue;
            }
            Long last = lastSeen.get(player.getUUID());
            if (last != null && now - last < SEE_AGAIN) {
                continue;
            }
            lastSeen.put(player.getUUID(), now);
            record(now, player.getGameProfile().getName());
            String cameraName = name.isEmpty() ? "Camera" : name;
            boolean trusted = BaseTrust.trustedHere(level, pos, player);
            if (seenWanted) {
                com.senne.imttech.logic.LogicRunner.seen(level, core, cameraName, player.getGameProfile().getName(), trusted);
            }
            if (recognizedWanted && !player.getInventory().contains(s -> s.is(com.senne.imttech.registry.ModItems.PHOTO.get()))) {
                com.senne.imttech.logic.LogicRunner.recognized(level, core, cameraName, player.getGameProfile().getName(), trusted);
            }
        }
    }

    /**
     * Heeft hij stroom, staan de camera's van zijn netwerk aan, en is hij niet uitgeschakeld door een EMP-granaat
     * (hoofdstuk 35)? Zet dat in het blok (en betaal de stroom). Sinds hoofdstuk 38 moet hij ook met een netwerkkabel
     * aan de desktop van een kern hangen (behalve met {@code [network] required = false}): zonder kabel geen beeld.
     */
    public void updateOnline(ServerLevel level, BlockPos pos, BlockState state) {
        SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, pos);
        boolean allowed = core == null ? !com.senne.imttech.lan.LanGrid.required() : core.camerasEnabled();
        boolean online = state.getValue(CameraBlock.ENABLED) && allowed && !com.senne.imttech.weapons.Emp.isOut(level, pos)
                && PowerGrid.pay(level, pos, ImtConfig.Power.CAMERA_UPKEEP);
        if (online != state.getValue(CameraBlock.ONLINE)) {
            // Hoofdstuk 124: zonder vormupdates naar de buren (UPDATE_KNOWN_SHAPE). ONLINE verandert geen enkele buur, en aan
            // de rand van een stuk wereld dat niet draait, zou de server het stuk ernaast daarvoor meteen moeten laden.
            level.setBlock(pos, state.setValue(CameraBlock.ONLINE, online), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /**
     * Hoofdstuk 124: draait zijn stuk wereld niet (aan het eind van een lange kabel, dat NetworkKeeper alleen geladen
     * houdt), dan kijkt zijn kern om de twee seconden of hij aan kan (zie DevicePower.refreshIdle). Alleen aan, nooit uit:
     * daar ziet de kern zijn eigen stroom niet altijd (zie DevicePower.Idle). Uit gaat hij in zijn eigen tick, of als je
     * hem uitzet.
     */
    @Override
    public void refreshIdle(ServerLevel level) {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof CameraBlock && !state.getValue(CameraBlock.ONLINE)) {
            updateOnline(level, worldPosition, state);
        }
    }

    // ================================================================ Opslaan en naar je spel

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Name", name);
        tag.putFloat("Pan", pan);
        tag.putFloat("Tilt", tilt);
        tag.putBoolean("FaceChip", faceChip);
        tag.putBoolean("AiChip", aiChip);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (Recording r : recordings) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("T", r.time());
            entry.putString("P", r.player());
            list.add(entry);
        }
        tag.put("Recordings", list);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        name = tag.getString("Name");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        faceChip = tag.getBoolean("FaceChip");
        aiChip = tag.getBoolean("AiChip");
        recordings.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("Recordings", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            recordings.add(new Recording(entry.getLong("T"), entry.getString("P")));
        }
        pan = Mth.clamp(tag.getFloat("Pan"), -MAX_TURN, MAX_TURN);
        tilt = Mth.clamp(tag.getFloat("Tilt"), -MAX_TURN, MAX_TURN);
    }

    /**
     * Breek je hem af, dan krijgt het item zijn naam mee (zie de loot table: copy_components). Zet
     * je het item weer neer, dan geeft CameraBlock.setPlacedBy de naam terug.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!name.isEmpty()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
    }

    /** De naam zit al in het item (als CUSTOM_NAME), dus niet nog eens in zijn blokgegevens. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Name");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.remove("Recordings"); // de opnames zijn voor de server, niet voor je spel
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
