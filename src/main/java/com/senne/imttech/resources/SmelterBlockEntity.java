package com.senne.imttech.resources;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * De binnenkant van de smelter (hoofdstuk 142, ronde 2): een vak met ijzerklompjes, een tank vloeibaar ijzer, en het
 * werk. Smelten kost stroom per tick ({@code SMELTER}); zonder hele kubus of zonder stroom staat hij stil. Het vloeibare
 * ijzer gaat naar gietvormen die tegen hem aan staan, of door pijpen: pijpen hebben zelf geen stroom, maar wel een Pomp
 * nodig die tegen het pijpennet staat (die krijgt dan stroom van het net, zie {@link #flow}).
 */
public class SmelterBlockEntity extends BlockEntity {
    private static final int MAX_PIPES = 256;

    private ItemStack buffer = ItemStack.EMPTY;
    private int molten;
    private int progress;
    private boolean formed;
    /** Had hij iets te smelten maar geen stroom? (voor de melding) */
    private boolean starved;

    /** Alleen ijzerklompjes erin, niets eruit. */
    private final IItemHandler handler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return buffer;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!stack.is(Items.IRON_NUGGET)) {
                return stack;
            }
            int moved = Math.min(64 - buffer.getCount(), stack.getCount());
            if (moved <= 0) {
                return stack;
            }
            if (!simulate) {
                if (buffer.isEmpty()) {
                    buffer = stack.copyWithCount(moved);
                } else {
                    buffer.grow(moved);
                }
                setChanged();
            }
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(Items.IRON_NUGGET);
        }
    };

    /** Voor buizen van andere mods: het vloeibare ijzer kan eruit (niet erin). */
    private final net.neoforged.neoforge.fluids.capability.IFluidHandler fluids = new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int tank) {
            return molten <= 0 ? net.neoforged.neoforge.fluids.FluidStack.EMPTY
                    : new net.neoforged.neoforge.fluids.FluidStack(MoltenIron.SOURCE.get(), molten);
        }

        @Override
        public int getTankCapacity(int tank) {
            return Molten.smelterTank();
        }

        @Override
        public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack stack) {
            return false;
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            return resource.getFluid() == MoltenIron.SOURCE.get() ? drain(resource.getAmount(), action)
                    : net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            int moved = Math.min(maxDrain, molten);
            if (moved <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (action.execute()) {
                molten -= moved;
                setChanged();
            }
            return new net.neoforged.neoforge.fluids.FluidStack(MoltenIron.SOURCE.get(), moved);
        }
    };

    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluids() {
        return fluids;
    }

    public SmelterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SMELTER.get(), pos, state);
    }

    public IItemHandler handler() {
        return handler;
    }

    public ItemStack buffer() {
        return buffer;
    }

    public int molten() {
        return molten;
    }

    public int progress() {
        return progress;
    }

    public void setBuffer(ItemStack stack) {
        buffer = stack;
        setChanged();
    }

    /** 0 = geen volledige kubus, 1 = wacht op klompjes, 2 = vol, 3 = geen stroom, 4 = smelt (voor het scherm). */
    public int statusCode() {
        return !formed ? 0 : buffer.isEmpty() ? 1 : molten + Molten.perNugget() > Molten.smelterTank() ? 2 : starved ? 3 : 4;
    }

    public boolean isFormed() {
        return formed;
    }

    public void setMolten(int amount) {
        molten = Math.max(0, Math.min(Molten.smelterTank(), amount));
        setChanged();
    }

    public String statusLine(Level level, BlockPos pos, BlockState state) {
        String shape = SmelterBlock.formed(level, pos, state) ? "" : " - not a full 3x3x3 of Smelter Casing";
        String why = !formed ? "" : buffer.isEmpty() ? " - waiting for iron nuggets (a Belt or hopper can feed it)"
                : molten + Molten.perNugget() > Molten.smelterTank() ? " - full: pipe the molten iron to a Cast (it flows forward and down; going up needs a Pump)"
                : starved ? " - no power (connect a cable to the casing or the Smelter)" : " - melting";
        return "Smelter: " + molten + " / " + Molten.smelterTank() + " mB molten iron, " + buffer.getCount() + " nuggets" + shape + why;
    }

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % 20 == 0 || !formed && progress == 0) {
            formed = SmelterBlock.formed(level, pos, state);
        }
        boolean working = false;
        boolean canMelt = formed && !buffer.isEmpty() && molten + Molten.perNugget() <= Molten.smelterTank();
        starved = false;
        if (canMelt && !(working = payFromCasing(level, pos, state, ImtConfig.Power.SMELTER))) {
            starved = true;
        }
        if (working) {
            if (++progress >= Molten.meltTicks()) {
                progress = 0;
                buffer.shrink(1);
                if (buffer.isEmpty()) {
                    buffer = ItemStack.EMPTY;
                }
                molten += Molten.perNugget();
                setChanged();
            }
        }
        if (molten > 0) {
            flow(level, pos, state);
        }
        if (state.getValue(SmelterBlock.WORKING) != working) {
            level.setBlock(pos, state.setValue(SmelterBlock.WORKING, working), Block.UPDATE_CLIENTS);
        }
    }

    /** De plek in de muur waar de laatste keer stroom vandaan kwam. */
    private BlockPos powerSpot;

    /**
     * Stroom betalen: de smelter zit tussen zijn casings, dus een kabel of generator staat tegen een casing (of tegen de
     * smelter zelf). Hij probeert eerst de plek van de vorige keer, en zoekt dan langs de hele muur.
     */
    private boolean payFromCasing(ServerLevel level, BlockPos pos, BlockState state, double amount) {
        if (powerSpot != null && PowerGrid.pay(level, powerSpot, amount)) {
            return true;
        }
        if (PowerGrid.pay(level, pos, amount)) {
            powerSpot = pos;
            return true;
        }
        BlockPos center = SmelterBlock.center(pos, state);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos at = center.offset(dx, dy, dz);
                    if ((dx != 0 || dy != 0 || dz != 0) && !at.equals(pos) && PowerGrid.pay(level, at, amount)) {
                        powerSpot = at;
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Vloeibaar ijzer wegsturen: naar gietvormen die tegen de kubus aan staan (zonder pomp), en door pijpen die tegen de kubus
     * aansluiten naar gietvormen aan die pijpen: vooruit en omlaag gaat vanzelf, omhoog alleen met een Pomp met stroom tegen het pijpennet. Je sluit dus
     * aan op elke kant van de kubus; de voorkant van de smelter blijft vrij voor een Belt met klompjes.
     */
    private void flow(ServerLevel level, BlockPos pos, BlockState state) {
        int budget = Math.min(molten, Molten.flowPerTick());
        BlockPos center = SmelterBlock.center(pos, state);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        java.util.List<CastBlockEntity> direct = new java.util.ArrayList<>();
        java.util.List<CastBlockEntity> casts = new java.util.ArrayList<>();
        java.util.List<BlockPos> pumps = new java.util.ArrayList<>();
        java.util.List<BlockPos> starts = new java.util.ArrayList<>();
        boolean anyPipe = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (Direction dir : Direction.values()) {
                        BlockPos next = center.offset(dx, dy, dz).relative(dir);
                        if (Math.abs(next.getX() - center.getX()) <= 1 && Math.abs(next.getY() - center.getY()) <= 1
                                && Math.abs(next.getZ() - center.getZ()) <= 1 || !seen.add(next)) {
                            continue;
                        }
                        if (level.getBlockEntity(next) instanceof CastBlockEntity cast) {
                            direct.add(cast);
                        } else if (level.getBlockState(next).is(ModBlocks.PIPE.get())) {
                            queue.add(next);
                            starts.add(next);
                            anyPipe = true;
                        }
                    }
                }
            }
        }
        while (!queue.isEmpty() && seen.size() <= MAX_PIPES * 4) {
            BlockPos at = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = at.relative(dir);
                if (!seen.add(next)) {
                    continue;
                }
                BlockState nextState = level.getBlockState(next);
                if (nextState.is(ModBlocks.PIPE.get())) {
                    queue.add(next);
                } else if (nextState.is(ModBlocks.PUMP.get())) {
                    pumps.add(next);
                } else if (level.getBlockEntity(next) instanceof CastBlockEntity cast) {
                    casts.add(cast);
                }
            }
        }
        if (anyPipe) {
            // Zonder pomp stroomt het ijzer alleen vooruit en omlaag (zwaartekracht), nooit omhoog: dat kost een pomp.
            Set<BlockPos> flowSeen = new HashSet<>(starts);
            ArrayDeque<BlockPos> flowQueue = new ArrayDeque<>(starts);
            while (!flowQueue.isEmpty() && flowSeen.size() <= MAX_PIPES * 4) {
                BlockPos at = flowQueue.poll();
                for (Direction dir : Direction.values()) {
                    if (dir == Direction.UP) {
                        continue;
                    }
                    BlockPos next = at.relative(dir);
                    if (!flowSeen.add(next)) {
                        continue;
                    }
                    if (level.getBlockState(next).is(ModBlocks.PIPE.get())) {
                        flowQueue.add(next);
                    } else if (level.getBlockEntity(next) instanceof CastBlockEntity cast && !direct.contains(cast)) {
                        direct.add(cast);
                    }
                }
            }
            for (BlockPos pump : pumps) {
                if (PowerGrid.pay(level, pump, ImtConfig.Power.PIPE_PUMP)) {
                    for (CastBlockEntity cast : casts) {
                        if (!direct.contains(cast)) {
                            direct.add(cast);
                        }
                    }
                    break;
                }
            }
        }
        for (CastBlockEntity cast : direct) {
            if (budget <= 0) {
                break;
            }
            int moved = cast.fill(budget);
            budget -= moved;
            molten -= moved;
        }
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        buffer = tag.contains("Buffer") ? ItemStack.parseOptional(registries, tag.getCompound("Buffer")) : ItemStack.EMPTY;
        molten = tag.getInt("Molten");
        progress = tag.getInt("Progress");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!buffer.isEmpty()) {
            tag.put("Buffer", buffer.save(registries));
        }
        tag.putInt("Molten", molten);
        tag.putInt("Progress", progress);
    }
}
