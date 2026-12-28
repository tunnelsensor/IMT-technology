package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.energy.PowerConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * De Belt (hoofdstuk 142): een platte band op stroom waar voorwerpen echt overheen rijden (ook wat je erop gooit)
 * (zeefblok, kist, oven, een volgende belt...). De pijl wijst de kant op; hij wijst van jou af als je hem neerzet.
 */
public class BeltBlock extends HorizontalDirectionalBlock implements EntityBlock, PowerConnectable {
    public static final MapCodec<BeltBlock> CODEC = simpleCodec(BeltBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);
    private static final VoxelShape SLOPE_SHAPE = Block.box(0, 0, 0, 16, 4, 16); // even laag als een platte band: voorwerpen (die niet kunnen opstappen) rijden er zo op

    /**
     * Hoe de band loopt (hoofdstuk 178: hellingen en bochten). STRAIGHT haalt van achteren; UP stijgt naar een band
     * een blok hoger ervoor; DOWN daalt vanaf een band een blok hoger erachter; LEFT/RIGHT is een bocht: de band haalt
     * van de linker- of rechterkant. Het wordt vanzelf gekozen op basis van de banden eromheen.
     */
    public enum Course implements net.minecraft.util.StringRepresentable {
        STRAIGHT("straight"), UP("up"), DOWN("down"), LEFT("left"), RIGHT("right");

        private final String name;

        Course(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** Staat de band aan (stroom)? Alleen dan lopen de pijlen en schuiven de voorwerpen. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty RUNNING =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("running");
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Course> COURSE =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("course", Course.class);

    public BeltBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COURSE, Course.STRAIGHT).setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COURSE, RUNNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, facing).setValue(COURSE, course(context.getLevel(), context.getClickedPos(), facing));
    }

    private static boolean beltFacing(net.minecraft.world.level.LevelReader level, BlockPos pos, Direction facing) {
        BlockState there = level.getBlockState(pos);
        return there.getBlock() instanceof BeltBlock && there.getValue(FACING) == facing;
    }

    /** Welke kant op de band loopt, op basis van de banden eromheen. */
    public static Course course(net.minecraft.world.level.LevelReader level, BlockPos pos, Direction facing) {
        Direction left = facing.getCounterClockWise();
        Direction right = facing.getClockWise();
        if (!beltFacing(level, pos.relative(facing.getOpposite()), facing)) {
            boolean fromLeft = beltFacing(level, pos.relative(left), left.getOpposite());
            boolean fromRight = beltFacing(level, pos.relative(right), right.getOpposite());
            if (fromLeft != fromRight) {
                return fromLeft ? Course.LEFT : Course.RIGHT;
            }
            if (beltFacing(level, pos.relative(facing.getOpposite()).above(), facing)) {
                return Course.DOWN;
            }
        }
        if (beltFacing(level, pos.relative(facing).above(), facing)) {
            return Course.UP;
        }
        return Course.STRAIGHT;
    }

    /** De kant (vanaf de band gezien) waar hij zijn voorwerpen vandaan haalt. */
    public static Direction inSide(Direction facing, Course course) {
        return switch (course) {
            case LEFT -> facing.getCounterClockWise();
            case RIGHT -> facing.getClockWise();
            default -> facing.getOpposite();
        };
    }

    public static BlockPos inPos(BlockPos pos, Direction facing, Course course) {
        BlockPos in = pos.relative(inSide(facing, course));
        return course == Course.DOWN ? in.above() : in;
    }

    public static BlockPos outPos(BlockPos pos, Direction facing, Course course) {
        BlockPos out = pos.relative(facing);
        return course == Course.UP ? out.above() : out;
    }

    /**
     * Zet je een band neer die van een rij af loopt (hij wijst weg van het eind van de rij, dwars op die rij), dan draait het
     * laatste blok van de rij mee: het wordt de bocht naar de nieuwe band. Alleen als dat blok nog geen band voor zich heeft.
     */
    private static void turnCornerTowards(Level level, BlockPos pos, Direction facing) {
        BlockPos backPos = pos.relative(facing.getOpposite());
        BlockState back = level.getBlockState(backPos);
        if (!(back.getBlock() instanceof BeltBlock)) {
            return;
        }
        Direction theirs = back.getValue(FACING);
        if (theirs.getAxis() == facing.getAxis() || level.getBlockState(backPos.relative(theirs)).getBlock() instanceof BeltBlock) {
            return;
        }
        level.setBlock(backPos, back.setValue(FACING, facing), 3);
    }

    /** Zet de bocht of helling van deze band en van de banden eromheen goed (bij plaatsen en weghalen). */
    private static void refreshAround(Level level, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos at = pos.offset(dx, dy, dz);
                    BlockState there = level.getBlockState(at);
                    if (there.getBlock() instanceof BeltBlock) {
                        Course wanted = course(level, at, there.getValue(FACING));
                        if (wanted != there.getValue(COURSE)) {
                            level.setBlock(at, there.setValue(COURSE, wanted), 3);
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(this)) {
            turnCornerTowards(level, pos, state.getValue(FACING));
            refreshAround(level, pos);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Course course = state.getValue(COURSE);
        return course == Course.UP || course == Course.DOWN ? SLOPE_SHAPE : SHAPE;
    }

    /** Met een blok in je hand klik je er gewoon iets op (een Funnel bijvoorbeeld); de melding is er voor de lege hand. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem
                ? net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Rechtsklik: zegt wat de band doet (stroom, wat hij draagt). Hoofdstuk 178: elk blok in de keten legt uit wat er mist. */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel && level.getBlockEntity(pos) instanceof BeltBlockEntity belt) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(belt.statusLine(serverLevel, pos)), true);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            refreshAround(level, pos);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BeltBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof BeltBlockEntity belt && tickLevel instanceof ServerLevel serverLevel) {
                belt.serverTick(serverLevel, pos, tickState);
            }
        };
    }
}
