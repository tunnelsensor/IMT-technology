package com.senne.imttech.resources;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * De binnenkant van het zeefblok (hoofdstuk 142). Eén rij vakjes: vakje 0 voor zand of grind, vakje 1 voor het mesh en
 * vakje 2 tot 8 voor wat eruit komt. Het scherm is dat van een kistje.
 *
 * Wat hij doet (de keten van jouw wens, stap 2, 4 en 6):
 * <ul>
 *   <li>geen zand of grind erin, maar wel water (van een Pomp) en een mesh: van water komt zand;</li>
 *   <li>zand erin: er komt grind, vuursteen of klei uit;</li>
 *   <li>grind erin: meestal niets, maar met een kans die bij het level van het mesh hoort een ijzerklompje.</li>
 * </ul>
 * Een zeefblok heeft zelf geen stroom nodig, alleen de Pomp en de Belt. Trechters en Belts leggen zand of grind in
 * vakje 0 en halen alles uit vakje 2 tot 8.
 */
public class SieveBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int SLOT_IN = 0;
    public static final int SLOT_MESH = 1;
    public static final int FIRST_OUT = 2;
    public static final int SLOT_COUNT = 9;
    private static final int[] AUTOMATION = {SLOT_IN, 2, 3, 4, 5, 6, 7, 8};

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    /** Water in het zeefblok (mB). */
    private int water;
    /** Hoe ver hij is met het huidige stuk (ticks). */
    private int progress;

    public SieveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIEVE.get(), pos, state);
    }

    public int progress() {
        return progress;
    }

    public static int sieveTicksNow() {
        return sieveTicks();
    }

    public int water() {
        return water;
    }

    public static int tank() {
        return Math.max(1, Math.round(ImtConfig.Resources.SIEVE_WATER_TANK));
    }

    private static int waterPerSand() {
        return Math.max(1, Math.round(ImtConfig.Resources.WATER_PER_SAND));
    }

    private static int sieveTicks() {
        return Math.max(1, Math.round(ImtConfig.Resources.SIEVE_TICKS));
    }

    /** Kan het zeefblok nog water gebruiken? (voor de Pomp) */
    public boolean wantsWater() {
        return water < tank();
    }

    /** Water erbij (mB); geeft terug hoeveel er echt in ging. */
    public int addWater(int amount) {
        int added = Math.max(0, Math.min(amount, tank() - water));
        if (added > 0) {
            water += added;
            setChanged();
        }
        return added;
    }

    /** Water uit een pijp (van een Pomp): het zeefblok neemt alleen water aan, tot zijn tank vol is. */
    private final net.neoforged.neoforge.fluids.capability.IFluidHandler fluids = new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int tank) {
            return water <= 0 ? net.neoforged.neoforge.fluids.FluidStack.EMPTY
                    : new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, water);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank();
        }

        @Override
        public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack stack) {
            return stack.getFluid() == net.minecraft.world.level.material.Fluids.WATER;
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (resource.getFluid() != net.minecraft.world.level.material.Fluids.WATER) {
                return 0;
            }
            int moved = Math.max(0, Math.min(resource.getAmount(), tank() - water));
            if (moved > 0 && action.execute()) {
                addWater(moved);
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

    public static boolean isSievable(ItemStack stack) {
        return stack.is(Items.SAND) || stack.is(Items.GRAVEL);
    }

    // ================================================================ Elke tick (alleen server)

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % 20 == 0) {
            BlockState now = SieveBlock.connected(level, pos, state);
            if (now != state) {
                level.setBlock(pos, now, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                state = now;
            }
        }
        int mesh = SieveMeshes.level(items.get(SLOT_MESH));
        ItemStack input = items.get(SLOT_IN);
        boolean sieveItem = isSievable(input);
        if (mesh == 0 || !sieveItem && water < waterPerSand()) {
            progress = 0;
            return;
        }
        progress++;
        if (progress < sieveTicks()) {
            return;
        }
        ItemStack result = sieveItem ? roll(input, mesh, level.random) : new ItemStack(Items.SAND);
        if (!result.isEmpty() && !insertOutput(result, true)) {
            progress = sieveTicks();
            return;
        }
        progress = 0;
        if (sieveItem) {
            input.shrink(1);
        } else {
            water -= waterPerSand();
        }
        if (!result.isEmpty()) {
            insertOutput(result, false);
        }
        setChanged();
    }

    /**
     * Wat één stuk zand of grind oplevert (leeg = niets). Zand: grind, vuursteen of klei; grind: een ijzerklompje met de
     * kans van het mesh.
     */
    public static ItemStack roll(ItemStack input, int meshLevel, RandomSource random) {
        if (input.is(Items.SAND)) {
            double r = random.nextDouble() * 100.0;
            if (r < ImtConfig.Resources.SAND_GRAVEL_PERCENT) {
                return new ItemStack(Items.GRAVEL);
            }
            if (r < ImtConfig.Resources.SAND_GRAVEL_PERCENT + ImtConfig.Resources.SAND_FLINT_PERCENT) {
                return new ItemStack(Items.FLINT);
            }
            return new ItemStack(Items.CLAY_BALL);
        }
        if (input.is(Items.GRAVEL) && random.nextDouble() < SieveMeshes.nuggetChance(meshLevel)) {
            return new ItemStack(Items.IRON_NUGGET);
        }
        return ItemStack.EMPTY;
    }

    /** Legt {@code stack} in de uitvakjes; met {@code simulate} kijkt hij alleen of het past. */
    private boolean insertOutput(ItemStack stack, boolean simulate) {
        for (int slot = FIRST_OUT; slot < SLOT_COUNT; slot++) {
            ItemStack out = items.get(slot);
            if (!out.isEmpty() && ItemStack.isSameItemSameComponents(out, stack) && out.getCount() < out.getMaxStackSize()) {
                if (!simulate) {
                    out.grow(stack.getCount());
                }
                return true;
            }
        }
        for (int slot = FIRST_OUT; slot < SLOT_COUNT; slot++) {
            if (items.get(slot).isEmpty()) {
                if (!simulate) {
                    items.set(slot, stack.copy());
                }
                return true;
            }
        }
        return false;
    }

    // ================================================================ Vakjes en trechters

    @Override
    public void setItem(int slot, ItemStack stack) {
        ItemStack old = items.get(slot);
        super.setItem(slot, stack);
        if ((slot == SLOT_IN || slot == SLOT_MESH) && !ItemStack.isSameItemSameComponents(old, stack)) {
            progress = 0;
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_IN && isSievable(stack) || slot == SLOT_MESH && SieveMeshes.level(stack) > 0;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return AUTOMATION;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_IN && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= FIRST_OUT;
    }

    // ================================================================ Opslag

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> newItems) {
        items = newItems;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        water = tag.getInt("Water");
        progress = tag.getInt("Progress");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Water", water);
        tag.putInt("Progress", progress);
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x1, containerId, inventory, this, 1);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.imttech.sieve");
    }
}
