package com.senne.imttech.resources;

import com.senne.imttech.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * De binnenkant van de gietvorm (hoofdstuk 142, ronde 2): hij neemt vloeibaar ijzer aan tot er één ingot in past, laat het
 * {@link Molten#castTicks()} ticks afkoelen en legt dan een ijzeren ingot klaar. Pas als die eruit is, vult hij weer.
 */
public class CastBlockEntity extends BlockEntity {
    private int molten;
    private int cooling;
    private ItemStack ingot = ItemStack.EMPTY;

    private final IItemHandler handler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ingot;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (ingot.isEmpty() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack out = ingot.copy();
            if (!simulate) {
                takeIngot();
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };

    /** Voor buizen van andere mods: er kan vloeibaar ijzer in (niet uit). */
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
            return Molten.perIngot();
        }

        @Override
        public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack stack) {
            return stack.getFluid() == MoltenIron.SOURCE.get();
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (resource.getFluid() != MoltenIron.SOURCE.get() || !ingot.isEmpty() || cooling > 0) {
                return 0;
            }
            int moved = Math.max(0, Math.min(resource.getAmount(), Molten.perIngot() - molten));
            if (moved > 0 && action.execute()) {
                molten += moved;
                setChanged();
                refresh();
            }
            return moved;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }
    };

    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluids() {
        return fluids;
    }

    public CastBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAST.get(), pos, state);
    }

    public IItemHandler handler() {
        return handler;
    }

    public ItemStack ingot() {
        return ingot;
    }

    public int cooling() {
        return cooling;
    }

    public int molten() {
        return molten;
    }

    public ItemStack takeIngot() {
        ItemStack out = ingot;
        ingot = ItemStack.EMPTY;
        setChanged();
        refresh();
        return out;
    }

    /** Zet het uiterlijk van het blok goed: leeg, gevuld of een ingot klaar. */
    private void refresh() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState now = getBlockState();
        if (!now.hasProperty(CastBlock.FILL)) {
            return;
        }
        int fill = !ingot.isEmpty() ? 2 : molten > 0 ? 1 : 0;
        if (now.getValue(CastBlock.FILL) != fill) {
            level.setBlock(worldPosition, now.setValue(CastBlock.FILL, fill), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /** Neemt tot {@code amount} mB aan (geeft terug hoeveel er echt in ging). Vol of nog een ingot erin: niets. */
    public int fill(int amount) {
        if (!ingot.isEmpty() || cooling > 0) {
            return 0;
        }
        int moved = Math.max(0, Math.min(amount, Molten.perIngot() - molten));
        if (moved > 0) {
            molten += moved;
            setChanged();
            refresh();
        }
        return moved;
    }

    public void serverTick() {
        if (ingot.isEmpty() && molten >= Molten.perIngot()) {
            if (cooling == 0) {
                cooling = Molten.castTicks();
            }
            if (--cooling <= 0) {
                cooling = 0;
                molten = 0;
                ingot = new ItemStack(Items.IRON_INGOT);
            }
            setChanged();
            refresh();
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        molten = tag.getInt("Molten");
        cooling = tag.getInt("Cooling");
        ingot = tag.contains("Ingot") ? ItemStack.parseOptional(registries, tag.getCompound("Ingot")) : ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Molten", molten);
        tag.putInt("Cooling", cooling);
        if (!ingot.isEmpty()) {
            tag.put("Ingot", ingot.save(registries));
        }
    }
}
