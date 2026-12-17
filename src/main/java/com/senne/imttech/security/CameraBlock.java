package com.senne.imttech.security;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.energy.PowerConnectable;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * De bewakingscamera (jouw wens, 28 september): een kleine camera aan de muur, aan het plafond of
 * op de vloer. Zijn beeld zie je op de bewakingsmuur van de Security OS-desktop (de app Cameras).
 * <ul>
 *   <li>Hij hoort bij de beveiligingskern in wiens gebied hij hangt.</li>
 *   <li>Hij heeft een beetje stroom nodig (een kabel of iets dat stroom geeft, ernaast). Zonder
 *       stroom, of als de eigenaar de camera's op de desktop uitzette, is zijn beeld "NO SIGNAL"
 *       en is zijn lampje uit (ONLINE = false).</li>
 *   <li>Hij kijkt van de muur af (of, aan het plafond, de kant op waar jij keek toen je hem
 *       ophing), een beetje omlaag. Precies waarheen stel je in op de desktop (zie
 *       CameraBlockEntity: pan en tilt).</li>
 *   <li>Geef je hem in een aambeeld, op de desktop (Rename, bij het grote beeld) of met sneak + rechtsklik
 *       (hoofdstuk 93) een naam ("Lobby"), dan staat die naam bij zijn beeld. Breek je hem af, dan houdt het item die
 *       naam.</li>
 *   <li>Hoofdstuk 39: wie hem neerzet, heeft hem in zijn I.M.T-lijst ("Camera 1", of de naam uit het aambeeld), en
 *       zet hem op die naam aan en uit, net als een relais: met je bril, je stem, een diagram ({@code off("Lobby")}) of
 *       de knop in Devices. Uit = geen beeld.</li>
 * </ul>
 */
public class CameraBlock extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock, PowerConnectable,
        com.senne.imttech.lan.NetworkConnectable, com.senne.imttech.shield.ImtSwitchable {
    public static final MapCodec<CameraBlock> CODEC = simpleCodec(CameraBlock::new);

    /** Werkt hij (stroom, en de camera's van het netwerk staan aan)? Dan brandt zijn lampje. */
    public static final BooleanProperty ONLINE = BooleanProperty.create("online");
    /** Staat hij aan (hoofdstuk 39: op zijn naam aan en uit te zetten)? Uit = geen beeld. */
    public static final BooleanProperty ENABLED = net.minecraft.world.level.block.state.properties.BlockStateProperties.ENABLED;

    /** De vorm (voor het aanklikken) per bevestiging en richting. */
    private static final Map<AttachFace, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(AttachFace.class);

    static {
        // Voor een camera die naar het noorden kijkt; de andere richtingen draaien we.
        SHAPES.put(AttachFace.WALL, turned(5, 7, 3, 11, 15, 16));
        SHAPES.put(AttachFace.CEILING, turned(5, 6, 3, 11, 16, 13));
        SHAPES.put(AttachFace.FLOOR, turned(5, 0, 3, 11, 9, 13));
    }

    public CameraBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACE, AttachFace.WALL)
                .setValue(FACING, Direction.NORTH).setValue(ONLINE, false).setValue(ENABLED, true));
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, ONLINE, ENABLED);
    }

    // ================================================================ Vorm

    /** Een doosje voor een camera die naar het noorden kijkt, en dezelfde doos gedraaid naar elke richting. */
    private static Map<Direction, VoxelShape> turned(double x0, double y0, double z0, double x1, double y1, double z1) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.NORTH, Block.box(x0, y0, z0, x1, y1, z1));
        shapes.put(Direction.SOUTH, Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0));
        shapes.put(Direction.EAST, Block.box(16 - z1, y0, x0, 16 - z0, y1, x1));
        shapes.put(Direction.WEST, Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0));
        return shapes;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACE)).get(state.getValue(FACING));
    }

    // ================================================================ Neerzetten en bekijken

    /**
     * Had het item een naam (uit een aambeeld)? Dan heet de camera zo. Wie hem neerzet, krijgt hem in zijn I.M.T-lijst
     * (hoofdstuk 39), met die naam of anders "Camera 1".
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity camera)) {
            return;
        }
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            camera.setName(stack.getHoverName().getString());
        }
        if (placer instanceof net.minecraft.server.level.ServerPlayer player) {
            // Hoofdstuk 93: wie hem neerzet, is zijn eigenaar (die hernoemt hem met sneak + rechtsklik, zie CameraNames).
            camera.setOwner(player);
            if (camera.name().isEmpty()) {
                // Eén naam overal: de camera heet zoals hij in je lijst staat ("Camera 3"), ook op de desktop.
                com.senne.imttech.redstone.DeviceNames.register(player, java.util.List.of(pos), pos, DEFAULT_NAME);
                camera.setName(com.senne.imttech.redstone.DeviceNames.nameOf(player, java.util.List.of(pos)));
            } else {
                com.senne.imttech.redstone.DeviceNames.rename(player, java.util.List.of(pos), pos, camera.name(), DEFAULT_NAME);
            }
        }
    }

    /** De standaardnaam in de I.M.T-lijst: "Camera 1". */
    public static final String DEFAULT_NAME = "imt.imttech.camera.default_name";

    /** Neergezet (ook zonder speler): het netwerk van de kern is anders, dus Devices kijkt meteen opnieuw (hoofdstuk 38). */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            com.senne.imttech.lan.LanGrid.changed();
        }
    }

    /** Weggehaald: ook uit de I.M.T-lijst (zie ImtRedstone.forget), en het netwerk van de kern is anders. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            com.senne.imttech.redstone.ImtRedstone.forget(serverLevel, pos);
            com.senne.imttech.lan.LanGrid.changed();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ================================================================ Aan en uit op zijn naam (hoofdstuk 39)

    @Override
    public void setSwitched(ServerLevel level, BlockPos pos, BlockState state, boolean on) {
        BlockState changed = state.setValue(ENABLED, on);
        level.setBlock(pos, changed, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
            camera.updateOnline(level, pos, changed);
        }
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.LEVER_CLICK, net.minecraft.sounds.SoundSource.BLOCKS,
                0.3f, on ? 0.9f : 0.75f);
    }

    @Override
    public boolean isSwitchedOn(BlockState state) {
        return state.getValue(ENABLED);
    }

    /**
     * Rechtsklik: hoe staat hij ervoor (stroom, en bij welk netwerk hij hoort)? Sneak + rechtsklik met een lege hand
     * (hoofdstuk 93, jouw wens: "zorgen dat je cam kunt renamen door shift klik zoals bij een keycardreader"): het
     * naamscherm, als je mag (zie CameraNames). Met iets in je hand en sneak slaat Minecraft dit zelf over.
     */
    /**
     * Hoofdstuk 146: zoeken in de opnames. Rechtsklik met de foto van een speler: je ziet hoe vaak en wanneer die speler
     * voor deze camera stond. Alleen als je de camera mag aanpassen (zie BaseTrust).
     */
    private static net.minecraft.world.ItemInteractionResult searchWithPhoto(net.minecraft.world.item.ItemStack stack,
            Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof CameraBlockEntity camera)) {
            return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            if (!BaseTrust.mayEdit(serverPlayer, camera)) {
                return net.minecraft.world.ItemInteractionResult.FAIL;
            }
            net.minecraft.world.item.component.CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String subject = data == null ? "" : data.copyTag().getString("Subject");
            if (subject.isEmpty()) {
                serverPlayer.displayClientMessage(Component.translatable("security.imttech.camera.photo_blank"), true);
                return net.minecraft.world.ItemInteractionResult.FAIL;
            }
            java.util.List<CameraBlockEntity.Recording> found = camera.search(subject);
            if (found.isEmpty()) {
                serverPlayer.displayClientMessage(Component.translatable("security.imttech.camera.search_none", subject), false);
            } else {
                long now = level.getGameTime();
                long ago = (now - found.get(0).time()) / 20;
                serverPlayer.displayClientMessage(Component.translatable("security.imttech.camera.search_found",
                        subject, found.size(), ago), false);
            }
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Hoofdstuk 146: een face chip in de camera (rechtsklik met de chip), als je hem mag aanpassen (zie BaseTrust). */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (stack.is(com.senne.imttech.registry.ModItems.PHOTO.get())) {
            return searchWithPhoto(stack, level, pos, player);
        }
        boolean ai = stack.is(com.senne.imttech.registry.ModItems.AI_CHIP.get());
        if (!ai && !stack.is(com.senne.imttech.registry.ModItems.FACE_CHIP.get())) {
            return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
            if (level instanceof ServerLevel && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                if (!BaseTrust.mayEdit(serverPlayer, camera)) {
                    return net.minecraft.world.ItemInteractionResult.FAIL;
                }
                if (ai ? camera.hasAiChip() : camera.hasFaceChip()) {
                    serverPlayer.displayClientMessage(Component.translatable("security.imttech.camera.chip_full"), true);
                    return net.minecraft.world.ItemInteractionResult.FAIL;
                }
                if (ai) {
                    camera.setAiChip(true);
                } else {
                    camera.setFaceChip(true);
                }
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                serverPlayer.displayClientMessage(Component.translatable("security.imttech.camera.chip_in"), true);
            }
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                CameraNames.open(serverPlayer, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
            SecurityCoreBlockEntity core = SecurityCores.deviceCore(serverLevel, pos);
            boolean cable = com.senne.imttech.lan.LanGrid.required();
            Component status = state.getValue(ONLINE)
                    ? Component.translatable("security.imttech.camera.online").withStyle(ChatFormatting.GREEN)
                    : Component.translatable(!state.getValue(ENABLED) ? "security.imttech.camera.switched_off"
                            : core == null && cable ? "security.imttech.camera.offline"
                            : core != null && !core.camerasEnabled() ? "security.imttech.camera.off"
                            : "security.imttech.camera.no_power").withStyle(ChatFormatting.RED);
            Component network = core == null
                    ? Component.translatable(cable ? "security.imttech.camera.no_cable" : "security.imttech.camera.no_network")
                            .withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("security.imttech.camera.network", core.hostname()).withStyle(ChatFormatting.AQUA);
            String name = camera.name().isEmpty() ? "Security Camera" : camera.name();
            player.displayClientMessage(Component.translatable("security.imttech.camera.status", name, status, network), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ================================================================ Binnenkant

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CameraBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof CameraBlockEntity camera && tickLevel instanceof ServerLevel serverLevel) {
                camera.serverTick(serverLevel, pos, tickState);
            }
        };
    }
}
