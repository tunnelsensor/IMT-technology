package com.senne.imttech.bouwwereld;

import com.senne.imttech.bot.BotBoard;
import com.senne.imttech.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wat een spawnblok onthoudt (hoofdstuk 165a, stap 5). De sleutels botsen bewust niet met wat de bouwwereld bij het opslaan
 * weghaalt (KamerBestand: "Robot", "Bot", "Owner", "Status", ...), en een nieuw spawnblok heeft dezelfde gegevens als
 * "geen gegevens" (dan laat het kamerbestand ze weg).
 *
 * <ul>
 *   <li>Kind: wat er verschijnt (SpawnKind).</li>
 *   <li>Label: de naam (een robot of drone krijgt er een nummer bij: "Bunker guard 2"; bij een bewaker: het etiket van zijn kaart).</li>
 *   <li>Squad, ProgName, Code, Pins (de modules van zijn printplaat, pin 1 tot 8), Dock (op een dock zetten): robot of drone.</li>
 *   <li>CardGroups, CardColour: de kaart van een bewaker.</li>
 *   <li>Route: de punten die een soldaat of bewaker afloopt, als stap vanaf het blok; Facing0: de kant waar het blok op keek
 *       toen je de route schreef (zo weet het hoeveel het gebouw daarna gedraaid is).</li>
 * </ul>
 */
public class SpawnBlockEntity extends BlockEntity {
    public static final int MAX_ROUTE = 16;

    private SpawnKind kind = SpawnKind.RAVEN_SOLDIER;
    private String label = "";
    private String squad = "";
    private String programName = "";
    private String code = "";
    private List<String> pins = new ArrayList<>(BotBoard.EMPTY.pins());
    private boolean dock;
    private String cardGroups = "";
    private int cardColour;
    private List<BlockPos> route = new ArrayList<>();
    private Direction facing0 = Direction.NORTH;
    /** Al neergezet (niet bewaard: een blok dat er na het neerzetten nog is, bestaat niet). */
    private boolean spawned;

    public SpawnBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPAWN_BLOCK.get(), pos, state);
    }

    /** Elke halve seconde: buiten een kavel van de bouwwereld zet het zijn wezen neer (één keer). */
    public static void serverTick(Level level, BlockPos pos, BlockState state, SpawnBlockEntity block) {
        if (block.spawned || !(level instanceof ServerLevel server) || (level.getGameTime() + pos.hashCode()) % 10 != 0) {
            return;
        }
        if (Bouwwereld.isRoomPlot(level, pos)) {
            return; // op een kavel bewerk je de kamer
        }
        block.spawned = true;
        SpawnBlocks.spawn(server, pos, state, block);
    }

    // ---------------------------------------------------------------- lezen

    public SpawnKind kind() {
        return kind;
    }

    public String label() {
        return label;
    }

    public String squad() {
        return squad;
    }

    public String programName() {
        return programName;
    }

    public String code() {
        return code;
    }

    public BotBoard board() {
        return new BotBoard(List.copyOf(pins), 0);
    }

    public boolean dock() {
        return dock;
    }

    public String cardGroups() {
        return cardGroups;
    }

    public int cardColour() {
        return cardColour;
    }

    public List<BlockPos> route() {
        return List.copyOf(route);
    }

    public Direction facing0() {
        return facing0;
    }

    // ---------------------------------------------------------------- veranderen (alleen via SpawnBlocks.save)

    void apply(SpawnKind kind, String label, String squad, String programName, String code, List<String> pins, boolean dock,
               String cardGroups, int cardColour, List<BlockPos> route, Direction facing) {
        this.kind = kind;
        this.label = label;
        this.squad = squad;
        this.programName = programName;
        this.code = code;
        this.pins = new ArrayList<>(pins);
        this.dock = dock;
        this.cardGroups = cardGroups;
        this.cardColour = cardColour;
        this.route = new ArrayList<>(route);
        this.facing0 = facing;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // ---------------------------------------------------------------- bewaren

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
    }

    /** Alles behalve de standaard (zodat een nieuw blok "geen gegevens" heeft). */
    void write(CompoundTag tag) {
        if (kind != SpawnKind.RAVEN_SOLDIER) {
            tag.putString("Kind", kind.name());
        }
        putIfSet(tag, "Label", label);
        putIfSet(tag, "Squad", squad);
        putIfSet(tag, "ProgName", programName);
        putIfSet(tag, "Code", code);
        if (pins.stream().anyMatch(pin -> !pin.isEmpty())) {
            ListTag list = new ListTag();
            for (String pin : pins) {
                list.add(StringTag.valueOf(pin));
            }
            tag.put("Pins", list);
        }
        if (dock) {
            tag.putBoolean("Dock", true);
        }
        putIfSet(tag, "CardGroups", cardGroups);
        if (cardColour != 0) {
            tag.putInt("CardColour", cardColour);
        }
        if (!route.isEmpty()) {
            ListTag list = new ListTag();
            for (BlockPos step : route) {
                list.add(new IntArrayTag(new int[] {step.getX(), step.getY(), step.getZ()}));
            }
            tag.put("Route", list);
        }
        if (facing0 != Direction.NORTH) {
            tag.putString("Facing0", facing0.getSerializedName());
        }
    }

    private static void putIfSet(CompoundTag tag, String key, String value) {
        if (!value.isEmpty()) {
            tag.putString(key, value);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kind = tag.contains("Kind") ? SpawnKind.of(tag.getString("Kind")) : SpawnKind.RAVEN_SOLDIER;
        label = tag.getString("Label");
        squad = tag.getString("Squad");
        programName = tag.getString("ProgName");
        code = tag.getString("Code");
        pins = new ArrayList<>(BotBoard.EMPTY.pins());
        ListTag pinList = tag.getList("Pins", Tag.TAG_STRING);
        for (int i = 0; i < pinList.size() && i < pins.size(); i++) {
            pins.set(i, pinList.getString(i));
        }
        dock = tag.getBoolean("Dock");
        cardGroups = tag.getString("CardGroups");
        cardColour = tag.getInt("CardColour");
        route = new ArrayList<>();
        for (Tag element : tag.getList("Route", Tag.TAG_INT_ARRAY)) {
            int[] step = ((IntArrayTag) element).getAsIntArray();
            if (step.length == 3 && route.size() < MAX_ROUTE) {
                route.add(new BlockPos(step[0], step[1], step[2]));
            }
        }
        Direction saved = Direction.byName(tag.getString("Facing0"));
        facing0 = saved != null && saved.getAxis().isHorizontal() ? saved : Direction.NORTH;
    }

    /** Naar de speler (in de bouwwereld tekent die wat er verschijnt boven het blok). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
