package com.senne.imttech.resources;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerConnectable;
import com.senne.imttech.energy.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * De Pomp (hoofdstuk 142, stap 1 van de keten): staat op een waterblok, heeft stroom nodig en duwt water in het zeefblok
 * waar zijn voorkant naartoe kijkt. Zijn voorkant wijst van jou af (de kant waarop je kijkt als je hem neerzet).
 */
public class PumpBlock extends HorizontalDirectionalBlock implements PowerConnectable {
    public static final MapCodec<PumpBlock> CODEC = simpleCodec(PumpBlock::new);
    /** Draait de schroef? (voor het model: een bewegende schroef als hij echt pompt) */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty RUNNING =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("running");

    /** Wat er aan een kant van de pomp zit: niets, een vloeistofaansluiting (pijp of zeef) of een stroompunt. */
    public enum Port implements net.minecraft.util.StringRepresentable {
        NONE, PIPE, POWER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** De aansluitstukjes, per kant in de wereld (onderaan zit de inlaat). Ze staan er alleen als er iets aan hangt. */
    public static final java.util.Map<Direction, net.minecraft.world.level.block.state.properties.EnumProperty<Port>> PORTS;
    static {
        var ports = new java.util.EnumMap<Direction, net.minecraft.world.level.block.state.properties.EnumProperty<Port>>(Direction.class);
        for (Direction dir : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP}) {
            ports.put(dir, net.minecraft.world.level.block.state.properties.EnumProperty.create(dir.getSerializedName(), Port.class));
        }
        PORTS = java.util.Collections.unmodifiableMap(ports);
    }
    /** Staat hij op een bron-blok? Dan steekt de inlaat erin. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty INTAKE =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("intake");

    public PumpBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false).setValue(INTAKE, false);
        for (var port : PORTS.values()) {
            state = state.setValue(port, Port.NONE);
        }
        registerDefaultState(state);
    }

    /** De toestand met de aansluitingen zoals de buren nu zijn (getekende kabels zijn geen blokken: daarom ook elke tick). */
    public static BlockState connected(net.minecraft.world.level.Level level, BlockPos pos, BlockState state) {
        for (var entry : PORTS.entrySet()) {
            Direction dir = entry.getKey();
            BlockPos next = pos.relative(dir);
            net.minecraft.world.level.block.Block block = level.getBlockState(next).getBlock();
            Port port = Port.NONE;
            if (block instanceof PipeBlock || (block instanceof SieveBlock && dir == state.getValue(FACING))) {
                port = Port.PIPE;
            } else if (com.senne.imttech.energy.Cables.has(com.senne.imttech.energy.CableKind.POWER, level, next)
                    || block instanceof com.senne.imttech.energy.PowerCableBlock
                    || level.getBlockEntity(next) instanceof com.senne.imttech.energy.EnergySource) {
                port = Port.POWER;
            }
            state = state.setValue(entry.getValue(), port);
        }
        var below = level.getFluidState(pos.below());
        return state.setValue(INTAKE, !below.isEmpty() && below.isSource());
    }

    /** Het huis, en per kant alleen een stukje als er iets aan hangt. */
    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        var shape = Block.box(3, 0, 3, 13, 12, 13);
        for (var entry : PORTS.entrySet()) {
            if (state.getValue(entry.getValue()) != Port.NONE) {
                if (state.getValue(entry.getValue()) == Port.POWER && entry.getKey() != Direction.UP) {
                    int x = entry.getKey().getStepX(), z = entry.getKey().getStepZ(); // laag, op kabelhoogte
                    shape = net.minecraft.world.phys.shapes.Shapes.or(shape,
                            Block.box(6 + x * 6, 1, 6 + z * 6, 10 + x * 6, 4, 10 + z * 6));
                    continue;
                }
                shape = net.minecraft.world.phys.shapes.Shapes.or(shape, switch (entry.getKey()) {
                    case NORTH -> Block.box(5, 4, 0, 11, 10, 4);
                    case SOUTH -> Block.box(5, 4, 12, 11, 10, 16);
                    case WEST -> Block.box(0, 4, 5, 4, 10, 11);
                    case EAST -> Block.box(12, 4, 5, 16, 10, 11);
                    default -> Block.box(5, 12, 5, 11, 16, 11);
                });
            }
        }
        return shape;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING, INTAKE);
        PORTS.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connected(context.getLevel(), context.getClickedPos(),
                defaultBlockState().setValue(FACING, context.getHorizontalDirection()));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && !oldState.is(this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    /** Elke tick: kan er water naar het zeefblok? Dan stroom betalen en pompen. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 1);
        boolean pumped = pump(level, pos, state);
        BlockState now = connected(level, pos, state.setValue(RUNNING, pumped));
        if (now != state) {
            level.setBlock(pos, now, 3);
        }
    }

    /** Rechtsklik: zegt wat de pomp doet, of wat hij mist (hoofdstuk 178). */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(status(serverLevel, pos, state)), true);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Wat mist de pomp? De eerste reden die klopt, anders "pumping". */
    private static String status(ServerLevel level, BlockPos pos, BlockState state) {
        net.minecraft.world.level.material.FluidState below = level.getFluidState(pos.below());
        if (below.isEmpty() || !below.isSource()) {
            return "Pump: put it on a water (or lava) source block";
        }
        if (PowerGrid.available(level, pos) < ImtConfig.Power.PUMP) {
            return "Pump: no power (connect a power cable)";
        }
        net.minecraft.world.level.block.entity.BlockEntity front = level.getBlockEntity(pos.relative(state.getValue(FACING)));
        if (below.is(FluidTags.WATER) && front instanceof SieveBlockEntity sieve) {
            return sieve.wantsWater() ? "Pump: pumping water into the Sieve" : "Pump: the Sieve is full of water";
        }
        for (Direction dir : Direction.values()) {
            if (level.getBlockState(pos.relative(dir)).getBlock() instanceof PipeBlock) {
                return "Pump: pushing through the pipes (nothing to fill yet if the pipes end nowhere)";
            }
        }
        return "Pump: face it at a Sieve (water) or put a pipe against it";
    }

    /** Eén tik pompen; geeft terug of er vloeistof is gegaan (voor de tests). */
    public static boolean pump(ServerLevel level, BlockPos pos, BlockState state) {
        net.minecraft.world.level.material.FluidState below = level.getFluidState(pos.below());
        if (below.isEmpty() || !below.isSource()) {
            return false;
        }
        boolean water = below.is(FluidTags.WATER);
        if (water && level.getBlockEntity(pos.relative(state.getValue(FACING))) instanceof SieveBlockEntity sieve) {
            if (!sieve.wantsWater() || !PowerGrid.pay(level, pos, ImtConfig.Power.PUMP)) {
                return false;
            }
            return sieve.addWater(Math.max(1, Math.round(ImtConfig.Resources.PUMP_WATER_PER_TICK))) > 0;
        }
        return pumpIntoPipes(level, pos, below.getType());
    }

    /**
     * Water of lava uit het bron-blok eronder door het pijpennet tegen deze Pomp naar tanks (alles met een vloeistof-capability,
     * zoals de Polymerizer). De bron raakt niet op. Het kost stroom, maar alleen als er echt iets verplaatst wordt.
     */
    private static boolean pumpIntoPipes(ServerLevel level, BlockPos pos, net.minecraft.world.level.material.Fluid fluid) {
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (level.getBlockState(next).getBlock() instanceof PipeBlock && seen.add(next)) {
                queue.add(next);
            }
        }
        int amount = Math.max(1, Math.round(ImtConfig.Resources.PUMP_WATER_PER_TICK));
        java.util.List<net.neoforged.neoforge.fluids.capability.IFluidHandler> targets = new java.util.ArrayList<>();
        while (!queue.isEmpty() && seen.size() <= 256) {
            BlockPos at = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = at.relative(dir);
                if (next.equals(pos) || !seen.add(next)) {
                    continue;
                }
                if (level.getBlockState(next).getBlock() instanceof PipeBlock) {
                    queue.add(next);
                } else {
                    var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, next, dir.getOpposite());
                    if (handler != null) {
                        targets.add(handler);
                    }
                }
            }
        }
        for (var handler : targets) {
            var stack = new net.neoforged.neoforge.fluids.FluidStack(fluid, amount);
            if (handler.fill(stack, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE) > 0) {
                if (!PowerGrid.pay(level, pos, ImtConfig.Power.PUMP)) {
                    return false;
                }
                return handler.fill(stack, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) > 0;
            }
        }
        return false;
    }
}
