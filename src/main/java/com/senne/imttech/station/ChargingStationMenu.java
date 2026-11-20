package com.senne.imttech.station;

import com.senne.imttech.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Het menu van het laadstation: welke slots er zijn en hoe shift-klikken werkt.
 * Dit bestaat zowel op de server als op de client; ChargingStationScreen tekent het.
 */
public class ChargingStationMenu extends AbstractContainerMenu {
    // Posities van de slots op het scherm (in pixels, vanaf de linkerbovenhoek van de GUI).
    public static final int GLASSES_X = 80, GLASSES_Y = 35;

    private final Container container;
    private final ContainerData data;

    /** Wordt op de client gebruikt: de echte inhoud komt later van de server. */
    public ChargingStationMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(ChargingStationBlockEntity.SLOT_COUNT),
                new SimpleContainerData(ChargingStationBlockEntity.DATA_COUNT));
    }

    public ChargingStationMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.CHARGING_STATION.get(), containerId);
        checkContainerSize(container, ChargingStationBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, ChargingStationBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);

        addSlot(new FilteredSlot(container, ChargingStationBlockEntity.SLOT_GLASSES, GLASSES_X, GLASSES_Y, 1));
        // De inventaris van de speler: drie rijen van negen, en daaronder de hotbar.
        // (In 1.21.1 moet je die zelf toevoegen.)
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
        addDataSlots(data);
    }

    /** Een slot dat alleen de juiste items accepteert (volgens canPlaceItem van het station). */
    private static class FilteredSlot extends Slot {
        private final int maxStackSize;

        FilteredSlot(Container container, int slot, int x, int y, int maxStackSize) {
            super(container, slot, x, y);
            this.maxStackSize = maxStackSize;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return container.canPlaceItem(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return maxStackSize;
        }
    }

    // ---------------------------------------------------------------- Gegevens voor het scherm

    /** Een getal dat in twee helften kwam (zie ChargingStationBlockEntity.DATA_ENERGY). */
    private int pair(int low) {
        return (data.get(low) & 0xFFFF) | ((data.get(low + 1) & 0xFFFF) << 16);
    }

    public int getStationEnergy() {
        return pair(ChargingStationBlockEntity.DATA_ENERGY);
    }

    /** Hoeveel er in het station past. Komt van de server; zolang die nog niets stuurde, wat jouw eigen config zegt. */
    public int getStationCapacity() {
        int capacity = pair(ChargingStationBlockEntity.DATA_CAPACITY);
        return capacity > 0 ? capacity : ChargingStationBlockEntity.capacity();
    }

    public float getStationEnergyFraction() {
        return Math.min(1.0f, (float) getStationEnergy() / getStationCapacity());
    }

    public ItemStack getGlasses() {
        return container.getItem(ChargingStationBlockEntity.SLOT_GLASSES);
    }

    // ---------------------------------------------------------------- Shift-klikken

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int stationSlots = ChargingStationBlockEntity.SLOT_COUNT;

        if (slotIndex < stationSlots) {
            // Van het station naar de speler.
            if (!moveItemStackTo(stack, stationSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Van de speler naar het juiste slot in het station.
            int target = container.canPlaceItem(ChargingStationBlockEntity.SLOT_GLASSES, stack)
                    ? ChargingStationBlockEntity.SLOT_GLASSES : -1;
            if (target < 0 || !moveItemStackTo(stack, target, target + 1, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }
}
