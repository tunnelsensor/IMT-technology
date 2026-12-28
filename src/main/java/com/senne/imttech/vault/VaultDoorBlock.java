package com.senne.imttech.vault;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerConnectable;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.shield.ImtSwitchable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * De security door (hoofdstuk 167, opnieuw gebouwd in hoofdstuk 179, jouw wens van 19 december: "zoals bij een rayshield
 * emitter: per rij bouw je het, het kan van 1 tot 20 blokken ver gaan en moet aan beide kanten staan"). Elke deurblok kijkt
 * naar het gat (net als een laserzender) en heeft recht tegenover zich, tot 20 blokken verder, een deurblok dat terugkijkt.
 * Tussen die twee ligt het gat van die rij. Elke deurblok schuift een dun blad van zijn kant naar het midden (ieder tot de
 * helft van het gat, dus hooguit 10 blokken); zo bouw je een deur van elk formaat: een kolom van drie deurblokken links en
 * drie rechts maakt een gat van drie hoog.
 *
 * Deurblokken die elkaar raken (en elk paar dat naar elkaar kijkt) vormen samen één deur: één naam ("Security door 1"), die je
 * met je bril, je stem, een diagram, de desktop of een script open en dicht zet. Gewoon rechtsklikken doet niets.
 *
 * Het is een beveiligingsdeur: een OPEN deurblok verbruikt stroom (VAULT_DOOR_UPKEEP per tick). Valt de stroom uit, dan gaat de
 * deur zelf dicht. Zonder stroom gaat hij ook niet open. Dicht = gratis. Staat er iemand in het gat, dan wacht de deur met
 * sluiten tot die weg is. Een kapot paneel zet de deurblok er vanzelf weer neer.
 */
public class VaultDoorBlock extends Block implements PowerConnectable, EntityBlock, ImtSwitchable, com.senne.imttech.lan.NetworkConnectable {
    public static final MapCodec<VaultDoorBlock> CODEC = simpleCodec(VaultDoorBlock::new);

    /** De kant waarop dit deurblok kijkt: naar het gat en het deurblok aan de overkant. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Staat de deur open? (Dat is ook zijn "aan": open = aan, voor je bril en je diagrammen.) */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Het gat is hooguit zo veel blokken breed (elk deurblok schuift dan 10 blokken). */
    public static final int MAX_GAP = 20;
    /** Oude eigenschappen van de deurmotor van voor hoofdstuk 179: ze doen niets meer (oude werelden en scènes lezen ze nog). */
    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 4);
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 1, 4);

    /** Zo vaak (ticks) betaalt een open deur zijn stroom. */
    private static final int UPKEEP_INTERVAL = 20;
    /** Zoveel deurblokken tellen we hooguit mee in één deur (tegen eindeloos zoeken). */
    private static final int MAX_GROUP = 512;

    public VaultDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(OPEN, false)
                .setValue(WIDTH, 1)
                .setValue(HEIGHT, 1));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, WIDTH, HEIGHT);
    }

    /** De deurblok kijkt dezelfde kant op als jij: naar het gat; de overkant zet je neer terwijl je terugkijkt. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        // Zoals bij een laserzender: hij kijkt de kant op die van je af-wijst van de plek waar je hem tegenaan zet. Sta je in de
        // gang en zet je hem links tegen de muur, dan kijkt hij dus de gang in, naar het gat.
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VaultDoorBlockEntity(pos, state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ---------------------------------------------------------------- Het gat van deze rij

    /**
     * Hoe ver staat het deurblok dat terugkijkt (in blokken, 2 of meer), of -1 als er geen is binnen bereik of er iets in de weg
     * staat. Het gat is dan die afstand min 1. Lucht, ons eigen paneel en wat je zo kunt vervangen (gras, water) zijn geen
     * obstakel.
     */
    public static int partnerDistance(BlockGetter level, BlockPos pos, BlockState state) {
        Direction direction = state.getValue(FACING);
        for (int i = 1; i <= MAX_GAP + 1; i++) {
            BlockState there = level.getBlockState(pos.relative(direction, i));
            if (there.getBlock() instanceof VaultDoorBlock && there.getValue(FACING) == direction.getOpposite()) {
                return i;
            }
            if (!(there.getBlock() instanceof VaultDoorPanelBlock) && !there.isAir() && !there.canBeReplaced()) {
                return -1;
            }
        }
        return -1;
    }

    /** Het deurblok aan de overkant van het gat, of null. */
    public static @Nullable BlockPos partner(BlockGetter level, BlockPos pos, BlockState state) {
        int distance = partnerDistance(level, pos, state);
        return distance < 0 ? null : pos.relative(state.getValue(FACING), distance);
    }

    /** Hoe breed is het gat van deze rij (0 = het deurblok heeft geen partner)? */
    public static int gap(BlockGetter level, BlockPos pos, BlockState state) {
        int distance = partnerDistance(level, pos, state);
        return distance < 0 ? 0 : distance - 1;
    }

    /** De plekken van het gat die bij dit deurblok horen: zijn helft (bij een oneven gat deelt hij het middelste blok met de overkant). */
    public static List<BlockPos> halfCells(BlockGetter level, BlockPos pos, BlockState state) {
        List<BlockPos> cells = new ArrayList<>();
        int gap = gap(level, pos, state);
        for (int i = 1; i <= (gap + 1) / 2; i++) {
            cells.add(pos.relative(state.getValue(FACING), i));
        }
        return cells;
    }

    /** Alle plekken van het gat van deze rij. */
    public static List<BlockPos> gapCells(BlockGetter level, BlockPos pos, BlockState state) {
        List<BlockPos> cells = new ArrayList<>();
        int gap = gap(level, pos, state);
        for (int i = 1; i <= gap; i++) {
            cells.add(pos.relative(state.getValue(FACING), i));
        }
        return cells;
    }

    /**
     * Alle deurblokken van deze deur: wie elkaar raakt (in welke richting ook), en wie recht tegenover elkaar staat. Zo is een
     * kolom van drie deurblokken met de drie aan de overkant één deur.
     */
    public static List<BlockPos> group(Level level, BlockPos start) {
        List<BlockPos> members = new ArrayList<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        todo.add(start.immutable());
        seen.add(start.immutable());
        while (!todo.isEmpty() && members.size() < MAX_GROUP) {
            BlockPos pos = todo.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof VaultDoorBlock)) {
                continue;
            }
            members.add(pos);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (seen.add(next) && level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof VaultDoorBlock) {
                    todo.add(next);
                }
            }
            BlockPos partner = partner(level, pos, state);
            if (partner != null && seen.add(partner)) {
                todo.add(partner);
            }
        }
        return members;
    }

    /** Staat de deur dicht, met alle panelen in zijn gat? (Voor tests en je bril.) */
    public static boolean complete(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> cells = gapCells(level, pos, state);
        for (BlockPos cell : cells) {
            if (!(level.getBlockState(cell).getBlock() instanceof VaultDoorPanelBlock)) {
                return false;
            }
        }
        return !cells.isEmpty();
    }

    /** Zet panelen op alle vrije plekken van zijn helft. Geeft terug of de helft nu helemaal dicht is (anders staat er iets in de weg). */
    private static boolean fill(ServerLevel level, BlockPos pos, BlockState state) {
        boolean all = true;
        BlockState panel = ModBlocks.VAULT_DOOR_PANEL.get().defaultBlockState()
                .setValue(VaultDoorPanelBlock.HIDDEN, true)
                .setValue(VaultDoorPanelBlock.AXIS, state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.X ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.X);
        for (BlockPos cell : halfCells(level, pos, state)) {
            BlockState there = level.getBlockState(cell);
            if (there.getBlock() instanceof VaultDoorPanelBlock) {
                if (there != panel) {
                    level.setBlock(cell, panel, Block.UPDATE_ALL); // een paneel uit een oudere versie: nu dun, de goede kant op
                }
                continue;
            }
            // Een speler of dier in de deur: wachten tot die weg is, we drukken niemand dood.
            boolean occupied = !level.getEntitiesOfClass(LivingEntity.class, new AABB(cell)).isEmpty();
            if (!occupied && (there.isAir() || there.canBeReplaced())) {
                level.setBlock(cell, panel, Block.UPDATE_ALL);
            } else {
                all = false;
            }
        }
        return all;
    }

    /** Haalt de panelen van zijn helft weg (alleen onze eigen; wat een speler in het gat zette, blijft). */
    private static void clear(ServerLevel level, BlockPos pos, BlockState state) {
        for (BlockPos cell : halfCells(level, pos, state)) {
            if (level.getBlockState(cell).getBlock() instanceof VaultDoorPanelBlock) {
                level.setBlock(cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    // ---------------------------------------------------------------- Neerzetten en weghalen

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player) {
            if (level.getBlockEntity(pos) instanceof VaultDoorBlockEntity door) {
                door.setOwner(player);
            }
            com.senne.imttech.redstone.DeviceNames.register(player, group(level, pos), pos, "imt.imttech.vault_door.default_name");
            // Een deurblok dat je in een aambeeld een naam gaf, geeft die naam aan de hele deur (zoals bij een speaker).
            if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
                com.senne.imttech.redstone.DeviceNames.rename(player, group(level, pos), pos, stack.getHoverName().getString(),
                        "imt.imttech.vault_door.default_name");
            }
        }
        if (level instanceof ServerLevel serverLevel) {
            // Zet je de tweede kant neer, dan sluit de hele rij meteen (ook het deurblok aan de overkant).
            for (BlockPos member : group(serverLevel, pos)) {
                BlockState memberState = serverLevel.getBlockState(member);
                if (memberState.getBlock() instanceof VaultDoorBlock && !memberState.getValue(OPEN)) {
                    fill(serverLevel, member, memberState);
                }
            }
            serverLevel.scheduleTick(pos, this, UPKEEP_INTERVAL);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            level.scheduleTick(pos, this, UPKEEP_INTERVAL);
            PowerGrid.changed();
        }
    }

    /** Weggehaald: de panelen van het hele gat van deze rij gaan mee, en zijn regel in de I.M.T-lijst schuift mee. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            PowerGrid.changed();
            if (level instanceof ServerLevel serverLevel) {
                for (BlockPos cell : gapCells(serverLevel, pos, state)) {
                    if (serverLevel.getBlockState(cell).getBlock() instanceof VaultDoorPanelBlock) {
                        serverLevel.setBlock(cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                com.senne.imttech.redstone.DeviceNames.removed(serverLevel, pos, this);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ---------------------------------------------------------------- Open en dicht

    @Override
    public void setSwitched(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        set(level, pos, open);
    }

    @Override
    public boolean isSwitchedOn(BlockState state) {
        return state.getValue(OPEN);
    }

    /**
     * De hele deur open of dicht zetten. Open gaat alleen met stroom voor de eerste seconde; lukt dat niet, dan klikt de motor
     * droog en blijft de deur dicht. Geeft terug of de stand nu zo is.
     */
    public static boolean set(ServerLevel level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof VaultDoorBlock block)) {
            return false;
        }
        if (state.getValue(OPEN) == open) {
            return true;
        }
        if (open && !pay(level, pos)) {
            PowerGrid.missed(level, pos, upkeep() * 2.0);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.4f, 1.4f);
            return false;
        }
        for (BlockPos member : group(level, pos)) {
            BlockState memberState = level.getBlockState(member);
            if (!(memberState.getBlock() instanceof VaultDoorBlock) || memberState.getValue(OPEN) == open) {
                continue;
            }
            memberState = memberState.setValue(OPEN, open);
            level.setBlock(member, memberState, Block.UPDATE_ALL);
            if (open) {
                clear(level, member, memberState);
                slide(level, member, false); // de bladen schuiven terug naar de zijkanten
                level.scheduleTick(member, block, UPKEEP_INTERVAL);
            } else {
                // De bladen schuiven van beide kanten naar het midden; pas als ze er zijn, staan de panelen er.
                slide(level, member, true);
                level.scheduleTick(member, block, Math.max(1, Math.round(ImtConfig.Power.VAULT_DOOR_SLIDE_TICKS)));
            }
        }
        sound(level, pos, open);
        return true;
    }

    /** Laat het blad schuiven (het deurblok onthoudt wanneer, de client tekent het in VaultDoorRenderer). */
    private static void slide(ServerLevel level, BlockPos pos, boolean closing) {
        if (level.getBlockEntity(pos) instanceof VaultDoorBlockEntity door) {
            door.startSlide(closing, Math.round(ImtConfig.Power.VAULT_DOOR_SLIDE_TICKS));
        }
    }

    /** Hoofdstuk 182: een eigen sleepgeluid (motor, schuren en een klonk aan het eind), zo lang als de beweging. */
    private static void sound(ServerLevel level, BlockPos pos, boolean open) {
        level.playSound(null, pos, open ? ModSounds.VAULT_DOOR_OPEN.get() : ModSounds.VAULT_DOOR_CLOSE.get(), SoundSource.BLOCKS,
                1.2f, 1.0f);
    }

    private static double upkeep() {
        return (double) ImtConfig.Power.VAULT_DOOR_UPKEEP * UPKEEP_INTERVAL;
    }

    private static boolean pay(ServerLevel level, BlockPos pos) {
        // Elk deurblok van de deur mag de stroom leveren: een kolom van twee hoog heeft maar één generator onder zich, en het
        // bovenste blok mag daar niet door dichtvallen.
        for (BlockPos member : group(level, pos)) {
            if (level.getBlockState(member).getBlock() instanceof VaultDoorBlock && PowerGrid.pay(level, member, upkeep())) {
                return true;
            }
        }
        return PowerGrid.pay(level, pos, upkeep());
    }

    /**
     * Elke seconde: staat de deur open, dan betaalt dit deurblok zijn stroom; kan dat niet, dan gaat de hele deur dicht. Staat
     * hij dicht, dan zet hij verdwenen panelen terug (en wat in de weg stond).
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN)) {
            if (pay(level, pos)) {
                level.scheduleTick(pos, this, UPKEEP_INTERVAL);
            } else {
                PowerGrid.missed(level, pos, upkeep() * 2.0);
                set(level, pos, false);
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
            }
        } else if (level.getBlockEntity(pos) instanceof VaultDoorBlockEntity door && door.sliding()) {
            level.scheduleTick(pos, this, Math.max(1, door.slideTicksLeft())); // het blad schuift nog: wachten
        } else if (!fill(level, pos, state)) {
            level.scheduleTick(pos, this, 10);
        }
    }

    /** Vangnet: een dichte deur kijkt af en toe of al zijn panelen er nog zijn. */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            tick(state, level, pos, random);
        }
    }

    /** Sneak + lege hand: zegt wat er met deze rij is (hoe breed het gat is, of er een overkant is). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            int gap = gap(serverLevel, pos, state);
            serverPlayer.displayClientMessage(gap == 0
                    ? Component.translatable("imt.imttech.msg.vault_door_no_partner", MAX_GAP)
                    : Component.translatable("imt.imttech.msg.vault_door_gap", gap), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip,
            net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.vault_door").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
