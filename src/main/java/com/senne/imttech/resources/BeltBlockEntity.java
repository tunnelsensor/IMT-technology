package com.senne.imttech.resources;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.registry.ModBlockEntities;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * De binnenkant van de Belt (hoofdstuk 142, bijgesteld 20 december): voorwerpen liggen echt op de band, als gewone
 * voorwerp-entiteiten, zoals bij de Create-mod. De band schuift ze langs zijn route (recht, bocht, helling); alles wat je
 * erop gooit of laat vallen, rijdt mee, welk voorwerp ook. Aan het eind valt het eraf als er geen blok staat, ligt het
 * stil tegen een muur, of gaat het in wat er voor staat (zeefblok, kist, oven). Haalt de band iets uit een kist erachter,
 * dan legt hij dat op zijn begin. Stroom: één band met een kabel voedt alle banden die eraan vastzitten. De pijlen lopen
 * alleen (RUNNING) als er stroom is én er iets op ligt.
 */
public class BeltBlockEntity extends BlockEntity {
    /** Blokken per tick dat een voorwerp opschuift (2 blokken per seconde). */
    private static final double SPEED = 0.1;
    /** Zo vaak (in ticks) kijkt de band of er iets op ligt en of er stroom is. */
    private static final int CHECK = 4;
    private static final int MAX_CHAIN = 128;
    /** Meer dan dit aantal voorwerpen tegelijk neemt een band niet aan van trechters en kisten. */
    private static final int MAX_ON_BELT = 6;

    private int timer;
    private int payTimer;
    private boolean running;

    /** Voor trechters en andere bronnen: een voorwerp dat je erin stopt, komt op de band te liggen. Er valt niets uit te halen. */
    private final IItemHandler handler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !(level instanceof ServerLevel serverLevel) || itemsOn(serverLevel, worldPosition).size() >= MAX_ON_BELT) {
                return stack;
            }
            int moved = Math.min(batch(), stack.getCount());
            if (!simulate) {
                spawn(serverLevel, stack.copyWithCount(moved));
            }
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return batch();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    };

    public BeltBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BELT.get(), pos, state);
    }

    public IItemHandler handler() {
        return handler;
    }

    /** Wat de band nu doet, in woorden (voor de melding bij rechtsklik). */
    public String statusLine(ServerLevel level, BlockPos pos) {
        if (chainSource(level) == null) {
            return "Belt: no power (connect a power cable to this belt or to a belt it is connected to)";
        }
        int count = itemsOn(level, pos).size();
        return count == 0 ? "Belt: powered - drop items on it, or it picks them up from the block behind it"
                : "Belt: carrying " + count + " item" + (count == 1 ? "" : "s");
    }

    private static int batch() {
        return Math.max(1, Math.min(64, Math.round(ImtConfig.Resources.BELT_BATCH)));
    }

    private static int interval() {
        return Math.max(1, Math.round(ImtConfig.Resources.BELT_TICKS));
    }

    /** Is deze band met een volgende of vorige verbonden (de uitgang van de een is de ingang van de ander)? */
    private static boolean linked(ServerLevel level, BlockPos pos, BlockState state, BlockPos other) {
        BlockState there = level.getBlockState(other);
        if (!(there.getBlock() instanceof BeltBlock)) {
            return false;
        }
        BlockPos out = BeltBlock.outPos(pos, state.getValue(BeltBlock.FACING), state.getValue(BeltBlock.COURSE));
        BlockPos in = BeltBlock.inPos(pos, state.getValue(BeltBlock.FACING), state.getValue(BeltBlock.COURSE));
        BlockPos theirOut = BeltBlock.outPos(other, there.getValue(BeltBlock.FACING), there.getValue(BeltBlock.COURSE));
        BlockPos theirIn = BeltBlock.inPos(other, there.getValue(BeltBlock.FACING), there.getValue(BeltBlock.COURSE));
        return out.equals(other) || in.equals(other) || theirOut.equals(pos) || theirIn.equals(pos);
    }

    /** De keten banden waar deze bij hoort: de eerste band die echt stroom van een kabel krijgt (of null), en alle leden. */
    private record Chain(BlockPos source, Set<BlockPos> members) {}

    private Chain chain(ServerLevel level) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos source = null;
        queue.add(worldPosition);
        seen.add(worldPosition);
        while (!queue.isEmpty() && seen.size() <= MAX_CHAIN) {
            BlockPos at = queue.poll();
            if (source == null && PowerGrid.available(level, at) >= ImtConfig.Power.BELT) {
                source = at;
            }
            BlockState state = level.getBlockState(at);
            for (int dy = -1; dy <= 1; dy++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockPos next = at.relative(dir).above(dy);
                    if (seen.contains(next) || !linked(level, at, state, next)) {
                        continue;
                    }
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return new Chain(source, seen);
    }

    private BlockPos chainSource(ServerLevel level) {
        return chain(level).source();
    }

    static List<ItemEntity> itemsOn(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).expandTowards(0, 0.4, 0), item ->
                item.isAlive() && item.blockPosition().getX() == pos.getX() && item.blockPosition().getZ() == pos.getZ());
    }

    /** Krijgt de keten van deze band stroom? (Voor de Funnel: alleen dan haalt hij iets uit een kist.) */
    boolean powered(ServerLevel level) {
        return chainSource(level) != null;
    }

    /** Een voorwerp op het begin van de band leggen. */
    private void spawn(ServerLevel level, ItemStack stack) {
        BlockState state = getBlockState();
        Direction side = BeltBlock.inSide(state.getValue(BeltBlock.FACING), state.getValue(BeltBlock.COURSE));
        double y = worldPosition.getY() + (state.getValue(BeltBlock.COURSE) == BeltBlock.Course.DOWN ? 0.65 : 0.35);
        ItemEntity item = new ItemEntity(level, worldPosition.getX() + 0.5 + side.getStepX() * 0.3, y,
                worldPosition.getZ() + 0.5 + side.getStepZ() * 0.3, stack, 0, 0, 0);
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(10);
        level.addFreshEntity(item);
    }

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (running) {
            carry(level, pos, state);
        }
        if (++timer < CHECK) {
            return;
        }
        timer = 0;
        Chain chain = chain(level);
        BlockPos source = chain.source();
        List<ItemEntity> items = itemsOn(level, pos);
        boolean powered = source != null;
        boolean busy = powered && !items.isEmpty();
        if (busy && ++payTimer >= Math.max(1, interval() / CHECK)) {
            payTimer = 0;
            busy = PowerGrid.pay(level, source, ImtConfig.Power.BELT);
        }
        if (powered && items.isEmpty()) {
            pickUp(level, pos, state);
        }
        // Eén band met een voorwerp erop laat de hele keten lopen (pijlen en al): zo ziet het er als één band uit.
        boolean any = busy;
        if (powered && !any) {
            for (BlockPos member : chain.members()) {
                if (!member.equals(pos) && !itemsOn(level, member).isEmpty()) {
                    any = true;
                    break;
                }
            }
        }
        busy = powered && (any || !itemsOn(level, pos).isEmpty());
        running = busy;
        if (state.getValue(BeltBlock.RUNNING) != busy) {
            level.setBlock(pos, state.setValue(BeltBlock.RUNNING, busy), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /** Alles wat op de band ligt een stukje opschuiven langs de route, en wat aan het eind is aangekomen overdragen. */
    private void carry(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(BeltBlock.FACING);
        BeltBlock.Course course = state.getValue(BeltBlock.COURSE);
        Direction in = BeltBlock.inSide(facing, course).getOpposite(); // de kant waarop het voorwerp binnenkomt
        BlockPos outPos = BeltBlock.outPos(pos, facing, course);
        boolean beltAhead = level.getBlockState(outPos).getBlock() instanceof BeltBlock;
        IItemHandler front = beltAhead ? null : level.getCapability(Capabilities.ItemHandler.BLOCK, outPos, facing.getOpposite());
        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;
        for (ItemEntity item : itemsOn(level, pos)) {
            double rx = item.getX() - cx;
            double rz = item.getZ() - cz;
            double along = rx * in.getStepX() + rz * in.getStepZ(); // vooruit langs de binnenkomende kant
            double d = rx * facing.getStepX() + rz * facing.getStepZ(); // vooruit langs de uitgaande kant
            Vec3 move;
            if (along < -0.02 && in != facing) {
                // Nog voor het midden van een bocht: naar het midden, en op het spoor blijven.
                move = new Vec3(in.getStepX() * SPEED - facing.getStepX() * d * 0.5, 0, in.getStepZ() * SPEED - facing.getStepZ() * d * 0.5);
            } else {
                // Daarna naar voren, midden op de band houden (dwars op de looprichting).
                double perpX = rx - facing.getStepX() * d;
                double perpZ = rz - facing.getStepZ() * d;
                move = new Vec3(facing.getStepX() * SPEED - perpX * 0.4, 0, facing.getStepZ() * SPEED - perpZ * 0.4);
            }
            double vy = item.getDeltaMovement().y;
            if (course == BeltBlock.Course.UP || course == BeltBlock.Course.DOWN) {
                // Op een helling volgt het voorwerp het schuine vlak: van hoogte 4 naar 20 (omhoog) of andersom (omlaag).
                double target = pos.getY() + (course == BeltBlock.Course.UP ? 0.3 + 1.3 * (d + 0.5) : 1.3 - (d + 0.5));
                vy = Math.max(-0.4, Math.min(0.4, target - item.getY()));
            }
            item.setDeltaMovement(move.x, vy, move.z);
            item.hasImpulse = true;
            item.setPickUpDelay(6); // op de band kun je het niet per ongeluk oppakken; eraf gevallen kan het na een halve seconde weer
            // Aan het eind: in wat er voor staat (geen band), anders valt hij eraf of ligt hij tegen een muur.
            double ahead = (item.getX() - cx) * facing.getStepX() + (item.getZ() - cz) * facing.getStepZ();
            if (front != null && ahead > 0.3 && along >= -0.02) {
                ItemStack stack = item.getItem();
                ItemStack rest = stack;
                for (int slot = 0; slot < front.getSlots() && !rest.isEmpty(); slot++) {
                    rest = front.insertItem(slot, rest, false);
                }
                if (rest.isEmpty()) {
                    item.discard();
                } else if (rest.getCount() != stack.getCount()) {
                    item.setItem(rest);
                }
            }
        }
    }

    /** Is er niets op de band, dan haalt hij een handvol uit wat erachter staat (kist, machine) en legt het op zijn begin. */
    private void pickUp(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(BeltBlock.FACING);
        BeltBlock.Course course = state.getValue(BeltBlock.COURSE);
        BlockPos inPos = BeltBlock.inPos(pos, facing, course);
        if (level.getBlockState(inPos).getBlock() instanceof BeltBlock) {
            return;
        }
        Direction inFace = BeltBlock.inSide(facing, course).getOpposite();
        IItemHandler back = level.getCapability(Capabilities.ItemHandler.BLOCK, inPos, inFace);
        if (back == null) {
            return;
        }
        BlockPos outPos = BeltBlock.outPos(pos, facing, course);
        IItemHandler front = level.getBlockState(outPos).getBlock() instanceof BeltBlock ? null
                : level.getCapability(Capabilities.ItemHandler.BLOCK, outPos, facing.getOpposite());
        boolean frontIsBlock = !level.getBlockState(outPos).isAir();
        for (int slot = 0; slot < back.getSlots(); slot++) {
            ItemStack probe = back.extractItem(slot, batch(), true);
            // Alleen pakken wat voor hem past als er een machine voor staat, anders blijft de band vastzitten op iets wat
            // niemand wil (zoals vuursteen voor een smelter).
            if (probe.isEmpty() || front != null && frontIsBlock && insertAll(front, probe.copy()).getCount() == probe.getCount()) {
                continue;
            }
            if (!PowerGrid.pay(level, chainSource(level) == null ? pos : chainSource(level), ImtConfig.Power.BELT)) {
                return;
            }
            spawn(level, back.extractItem(slot, batch(), false));
            return;
        }
    }

    private static ItemStack insertAll(IItemHandler target, ItemStack stack) {
        for (int slot = 0; slot < target.getSlots() && !stack.isEmpty(); slot++) {
            stack = target.insertItem(slot, stack, true);
        }
        return stack;
    }
}
