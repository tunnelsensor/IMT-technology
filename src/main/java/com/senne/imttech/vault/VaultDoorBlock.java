package com.senne.imttech.vault;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerConnectable;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.BaseTrust;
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
 * De security door (hoofdstuk 167, sinds hoofdstuk 179 met dunne bladen die van beide kanten naar het midden schuiven): een sterke deur van 1x1 tot 4x4 blokken, zonder redstone-gedoe van een zuigerdeur.
 *
 * Zo bouw je hem: zet de deurmotor naast het gat, met zijn voorkant naar jou toe. De deur vult het gat vanaf het blok
 * rechts van de motor (vanuit jouw kijkrichting), zo breed en zo hoog als je instelt. Sneak + rechtsklik met een lege hand
 * (voor wie hem neerzette of in deze basis vertrouwd is) loopt langs de maten: 1x1, 2x1 ... 4x4.
 *
 * Open en dicht zet je hem zoals alles van I.M.T ("Vault door 1" in je lijst): met je bril, je stem, een diagram (een
 * keycardlezer, een knop of een relais-groep), de desktop of een script. Gewoon rechtsklikken doet niets.
 *
 * Het is een beveiligingsdeur (jouw wens): een OPEN deur verbruikt stroom (VAULT_DOOR_UPKEEP per tick). Valt de stroom uit,
 * dan gaat hij zelf dicht. Zonder stroom gaat hij ook niet open. Dicht = gratis. Staat er iemand in de deur, dan wacht
 * de deur met sluiten tot die weg is.
 *
 * Een kapot paneel (in creative gebroken, opgeblazen) zet de motor er vanzelf weer neer; wat er anders staat, laat hij staan.
 */
public class VaultDoorBlock extends Block implements PowerConnectable, EntityBlock, ImtSwitchable {
    public static final MapCodec<VaultDoorBlock> CODEC = simpleCodec(VaultDoorBlock::new);

    /** De voorkant van de motor: de kant waar jij stond toen je hem neerzette. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Staat de deur open? (Dat is ook zijn "aan": open = aan, voor je bril en je diagrammen.) */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final int MAX_SIZE = 4;
    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, MAX_SIZE);
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 1, MAX_SIZE);

    /** Zo vaak (ticks) betaalt een open deur zijn stroom. */
    private static final int UPKEEP_INTERVAL = 20;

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

    /** De voorkant kijkt naar jou; de deur loopt dus naar jouw rechterhand. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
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

    // ---------------------------------------------------------------- De plekken van de deur

    /** De richting waarin de deur van de motor af loopt: naar de rechterhand van wie ervoor staat. */
    public static Direction along(BlockState state) {
        return state.getValue(FACING).getCounterClockWise();
    }

    /** Alle plekken waar een paneel staat als de deur dicht is: vanaf het blok naast de motor, breed en hoog. */
    public static List<BlockPos> cells(BlockPos motor, BlockState state) {
        List<BlockPos> cells = new ArrayList<>();
        Direction along = along(state);
        for (int x = 1; x <= state.getValue(WIDTH); x++) {
            for (int y = 0; y < state.getValue(HEIGHT); y++) {
                cells.add(motor.relative(along, x).above(y));
            }
        }
        return cells;
    }

    /** Staat de deur dicht, met alle panelen? (Voor tests en je bril.) */
    public static boolean complete(Level level, BlockPos motor, BlockState state) {
        for (BlockPos cell : cells(motor, state)) {
            if (!(level.getBlockState(cell).getBlock() instanceof VaultDoorPanelBlock)) {
                return false;
            }
        }
        return true;
    }

    /** Zet panelen op alle vrije plekken. Geeft terug of de deur nu helemaal dicht is (anders staat er iets in de weg). */
    private static boolean fill(ServerLevel level, BlockPos motor, BlockState state) {
        boolean all = true;
        BlockState panel = ModBlocks.VAULT_DOOR_PANEL.get().defaultBlockState()
                .setValue(VaultDoorPanelBlock.AXIS, state.getValue(FACING).getAxis());
        for (BlockPos cell : cells(motor, state)) {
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

    /** Haalt de panelen weg (alleen onze eigen; wat een speler in het gat zette, blijft). */
    private static void clear(ServerLevel level, BlockPos motor, BlockState state) {
        for (BlockPos cell : cells(motor, state)) {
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
            ImtRedstone.register(player, pos, "imt.imttech.vault_door.default_name");
        }
        if (level instanceof ServerLevel serverLevel) {
            fill(serverLevel, pos, state);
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

    /** Weggehaald: de deur gaat mee, en zijn regel in de I.M.T-lijst schuift mee. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            PowerGrid.changed();
            if (level instanceof ServerLevel serverLevel) {
                clear(serverLevel, pos, state);
                ImtRedstone.forget(serverLevel, pos);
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
     * Open of dicht zetten. Open gaat alleen met stroom voor de eerste seconde; lukt dat niet, dan klikt de motor droog en
     * blijft de deur dicht. Geeft terug of de stand nu zo is.
     */
    public static boolean set(ServerLevel level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof VaultDoorBlock block)) {
            return false;
        }
        if (state.getValue(OPEN) == open) {
            return true;
        }
        if (open) {
            if (!pay(level, pos)) {
                PowerGrid.missed(level, pos, upkeep() * 2.0);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.4f, 1.4f);
                return false;
            }
            state = state.setValue(OPEN, true);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            clear(level, pos, state);
            slide(level, pos, false); // hoofdstuk 179: de bladen schuiven terug naar de zijkanten
            level.scheduleTick(pos, block, UPKEEP_INTERVAL);
        } else {
            state = state.setValue(OPEN, false);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            // Hoofdstuk 179: de bladen schuiven van beide kanten naar het midden; pas als ze er zijn, staan de panelen er.
            slide(level, pos, true);
            level.scheduleTick(pos, block, Math.max(1, Math.round(ImtConfig.Power.VAULT_DOOR_SLIDE_TICKS)));
        }
        sound(level, pos, state, open);
        return true;
    }

    /** Laat de bladen schuiven (de motor onthoudt wanneer, de client tekent ze in VaultDoorRenderer). */
    private static void slide(ServerLevel level, BlockPos pos, boolean closing) {
        if (level.getBlockEntity(pos) instanceof VaultDoorBlockEntity door) {
            door.startSlide(closing, Math.round(ImtConfig.Power.VAULT_DOOR_SLIDE_TICKS));
        }
    }

    private static void sound(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0f,
                0.5f);
        level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, open ? 0.6f : 0.5f);
        BlockPos middle = cells(pos, state).get(0);
        level.sendParticles(ParticleTypes.SMOKE, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 8, 0.4, 0.4,
                0.4, 0.01);
    }

    private static double upkeep() {
        return (double) ImtConfig.Power.VAULT_DOOR_UPKEEP * UPKEEP_INTERVAL;
    }

    private static boolean pay(ServerLevel level, BlockPos pos) {
        return PowerGrid.pay(level, pos, upkeep());
    }

    /**
     * Elke seconde: staat de deur open, dan betaalt hij zijn stroom; kan dat niet, dan gaat hij dicht. Staat hij dicht,
     * dan zet hij verdwenen panelen terug (en wat in de weg stond).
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
            level.scheduleTick(pos, this, Math.max(1, door.slideTicksLeft())); // de bladen schuiven nog: wachten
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

    // ---------------------------------------------------------------- De maat instellen

    /** Sneak + lege hand: de volgende maat (breed eerst: 1x1, 2x1, 3x1, 4x1, 1x2, ...). Alleen voor wie hem mag instellen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof VaultDoorBlockEntity door) {
            if (!BaseTrust.mayEdit(serverPlayer, door)) {
                serverPlayer.displayClientMessage(Component.translatable("imt.imttech.msg.vault_door_not_yours",
                        BaseTrust.belongsTo(serverLevel, door)), true);
                return InteractionResult.SUCCESS;
            }
            int index = (state.getValue(HEIGHT) - 1) * MAX_SIZE + (state.getValue(WIDTH) - 1);
            index = (index + 1) % (MAX_SIZE * MAX_SIZE);
            resize(serverLevel, pos, state, index % MAX_SIZE + 1, index / MAX_SIZE + 1);
            BlockState now = serverLevel.getBlockState(pos);
            serverPlayer.displayClientMessage(Component.translatable("imt.imttech.msg.vault_door_size",
                    now.getValue(WIDTH), now.getValue(HEIGHT)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Maakt de deur zo groot (de oude panelen weg, de nieuwe erin als hij dicht is). */
    public static void resize(ServerLevel level, BlockPos pos, BlockState state, int width, int height) {
        clear(level, pos, state);
        BlockState next = state.setValue(WIDTH, width).setValue(HEIGHT, height);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        if (!next.getValue(OPEN) && !fill(level, pos, next)) {
            level.scheduleTick(pos, next.getBlock(), 10);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip,
            net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.vault_door").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
