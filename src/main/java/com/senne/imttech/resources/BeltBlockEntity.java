package com.senne.imttech.resources;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * De binnenkant van de Belt (hoofdstuk 142): één vak met voorwerpen. Elke {@code BELT_TICKS} ticks probeert hij het vak
 * te legen in wat vóór hem staat; is het leeg, dan haalt hij tot {@code BELT_BATCH} voorwerpen uit wat achter hem staat.
 * Elke keer dat hij iets verplaatst, kost dat stroom (jouw antwoord: belts hebben stroom nodig). Zonder stroom staat hij
 * stil. Belts kun je achter elkaar zetten: elke belt is voor de volgende een gewone kist.
 */
public class BeltBlockEntity extends BlockEntity {
    private ItemStack buffer = ItemStack.EMPTY;
    private int timer;

    /** Voor trechters en andere belts: één vak dat je vult en leegt. */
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
            if (stack.isEmpty()) {
                return stack;
            }
            int room = batch() - buffer.getCount();
            if (!buffer.isEmpty() && !ItemStack.isSameItemSameComponents(buffer, stack)) {
                return stack;
            }
            int moved = Math.min(room, stack.getCount());
            if (moved <= 0) {
                return stack;
            }
            if (!simulate) {
                if (buffer.isEmpty()) {
                    buffer = stack.copyWithCount(moved);
                } else {
                    buffer.grow(moved);
                }
                changed();
            }
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (buffer.isEmpty() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            int moved = Math.min(amount, buffer.getCount());
            ItemStack out = buffer.copyWithCount(moved);
            if (!simulate) {
                buffer.shrink(moved);
                if (buffer.isEmpty()) {
                    buffer = ItemStack.EMPTY;
                }
                changed();
            }
            return out;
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

    /** Bewaren, en de client laten weten wat er op de band ligt (zodat het voorwerp er zichtbaar overheen schuift). */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Hoeveel ticks de band over één stap doet (voor het plaatje: het voorwerp schuift in zoveel ticks over het blok). */
    public static int stepTicks() {
        return interval();
    }

    /** Wat de band nu draagt, in woorden (voor de melding bij rechtsklik). */
    public String statusLine(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) == null) {
            return "Belt";
        }
        if (PowerGrid.available(level, pos) < ImtConfig.Power.BELT) {
            return "Belt: no power (connect a power cable)";
        }
        return buffer.isEmpty() ? "Belt: empty - it picks up items from the block behind it and puts them in the block in front"
                : "Belt: carrying " + buffer.getCount() + " x " + buffer.getHoverName().getString();
    }

    public IItemHandler handler() {
        return handler;
    }

    public ItemStack buffer() {
        return buffer;
    }

    private static int batch() {
        return Math.max(1, Math.min(64, Math.round(ImtConfig.Resources.BELT_BATCH)));
    }

    private static int interval() {
        return Math.max(1, Math.round(ImtConfig.Resources.BELT_TICKS));
    }

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (++timer < interval()) {
            return;
        }
        timer = 0;
        boolean powered = PowerGrid.available(level, pos) >= ImtConfig.Power.BELT;
        if (state.getValue(BeltBlock.RUNNING) != powered) {
            state = state.setValue(BeltBlock.RUNNING, powered);
            level.setBlock(pos, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        Direction facing = state.getValue(BeltBlock.FACING);
        BeltBlock.Course course = state.getValue(BeltBlock.COURSE);
        BlockPos outPos = BeltBlock.outPos(pos, facing, course);
        BlockPos inPos = BeltBlock.inPos(pos, facing, course);
        Direction inFace = BeltBlock.inSide(facing, course).getOpposite();
        if (!buffer.isEmpty()) {
            IItemHandler front = level.getCapability(Capabilities.ItemHandler.BLOCK, outPos, facing.getOpposite());
            if (front == null) {
                return;
            }
            ItemStack rest = insertAll(front, buffer.copy(), true);
            if (rest.getCount() == buffer.getCount()) {
                return; // er past niets
            }
            if (!PowerGrid.pay(level, pos, ImtConfig.Power.BELT)) {
                return;
            }
            buffer = insertAll(front, buffer.copy(), false);
            if (buffer.isEmpty()) {
                buffer = ItemStack.EMPTY;
            }
            changed();
            return;
        }
        IItemHandler back = level.getCapability(Capabilities.ItemHandler.BLOCK, inPos, inFace);
        if (back == null) {
            return;
        }
        IItemHandler front = level.getCapability(Capabilities.ItemHandler.BLOCK, outPos, facing.getOpposite());
        for (int slot = 0; slot < back.getSlots(); slot++) {
            ItemStack probe = back.extractItem(slot, batch(), true);
            // Alleen pakken wat voor hem past, anders blijft de band vastzitten op iets wat niemand wil (zoals vuursteen
            // voor een smelter).
            if (probe.isEmpty() || front != null && insertAll(front, probe.copy(), true).getCount() == probe.getCount()) {
                continue;
            }
            if (!PowerGrid.pay(level, pos, ImtConfig.Power.BELT)) {
                return;
            }
            buffer = back.extractItem(slot, batch(), false);
            changed();
            return;
        }
    }

    private static ItemStack insertAll(IItemHandler target, ItemStack stack, boolean simulate) {
        for (int slot = 0; slot < target.getSlots() && !stack.isEmpty(); slot++) {
            stack = target.insertItem(slot, stack, simulate);
        }
        return stack;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        buffer = tag.contains("Buffer") ? ItemStack.parseOptional(registries, tag.getCompound("Buffer")) : ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!buffer.isEmpty()) {
            tag.put("Buffer", buffer.save(registries));
        }
    }
}
