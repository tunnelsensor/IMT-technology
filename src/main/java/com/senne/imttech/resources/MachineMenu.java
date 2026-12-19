package com.senne.imttech.resources;

import com.senne.imttech.registry.ModMenus;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Het scherm van de grondstoffenketen (hoofdstuk 178, "zoals Mekanism"): één menu voor het zeefblok, de smelter en de
 * gietvorm. Wat erin kan en wat hij doet staat in vakjes en meters; de getallen voor de meters komen als "gegevens" van de
 * server mee (zie {@link #data()}).
 */
public class MachineMenu extends AbstractContainerMenu {
    public static final int SIEVE = 0, SMELTER = 1, CAST = 2;
    /** Aantal getallen dat de server meestuurt. */
    public static final int DATA_COUNT = 6;

    // Posities van de vakjes (zelfde raster als de andere machines).
    public static final int SIEVE_IN_X = 36, SIEVE_IN_Y = 24, SIEVE_MESH_X = 36, SIEVE_MESH_Y = 50;
    public static final int SIEVE_OUT_X = 96, SIEVE_OUT_Y = 24;
    public static final int SMELTER_IN_X = 44, SMELTER_IN_Y = 35;
    public static final int CAST_OUT_X = 116, CAST_OUT_Y = 35;

    private final int kind;
    private final ContainerData data;
    private final BlockPos pos;
    private final Player player;
    private final Class<? extends BlockEntity> entityType;
    private int machineSlots;

    /** Op de client: de echte inhoud komt van de server. */
    public MachineMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf extra) {
        this(containerId, inventory, extra.readInt(), extra.readBlockPos(), new SimpleContainer(SieveBlockEntity.SLOT_COUNT),
                new SimpleContainerData(DATA_COUNT), null, null);
    }

    private MachineMenu(int containerId, Inventory inventory, int kind, BlockPos pos, Container sieve, ContainerData data,
                        Supplier<ItemStack> get, Consumer<ItemStack> set) {
        super(ModMenus.MACHINE.get(), containerId);
        this.kind = kind;
        this.pos = pos;
        this.data = data;
        this.player = inventory.player;
        this.entityType = switch (kind) {
            case SIEVE -> SieveBlockEntity.class;
            case SMELTER -> SmelterBlockEntity.class;
            default -> CastBlockEntity.class;
        };
        checkContainerDataCount(data, DATA_COUNT);
        if (kind == SIEVE) {
            addSlot(new Slot(sieve, SieveBlockEntity.SLOT_IN, SIEVE_IN_X, SIEVE_IN_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return SieveBlockEntity.isSievable(stack);
                }
            });
            addSlot(new Slot(sieve, SieveBlockEntity.SLOT_MESH, SIEVE_MESH_X, SIEVE_MESH_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return SieveMeshes.level(stack) > 0;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
            for (int i = 0; i < SieveBlockEntity.SLOT_COUNT - SieveBlockEntity.FIRST_OUT; i++) {
                int x = SIEVE_OUT_X + (i % 4) * 18;
                int y = SIEVE_OUT_Y + (i / 4) * 18;
                addSlot(new Slot(sieve, SieveBlockEntity.FIRST_OUT + i, x, y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
            machineSlots = SieveBlockEntity.SLOT_COUNT;
        } else {
            // Smelter: het klompjesvak (erin en eruit); gietvorm: de ingot (alleen eruit). Op de client houdt het vak zelf bij
            // wat de server zegt.
            ItemStack[] local = {ItemStack.EMPTY};
            Supplier<ItemStack> getter = get != null ? get : () -> local[0];
            Consumer<ItemStack> setter = set != null ? set : stack -> local[0] = stack;
            boolean smelter = kind == SMELTER;
            addSlot(new BufferSlot(smelter ? SMELTER_IN_X : CAST_OUT_X, smelter ? SMELTER_IN_Y : CAST_OUT_Y, getter, setter, smelter));
            machineSlots = 1;
        }
        int invY = 84;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, invY + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, invY + 58));
        }
        addDataSlots(data);
    }

    /** Een vak dat een voorwerp van een blok laat zien: erin leggen (smelter: klompjes) of eruit pakken. */
    private static class BufferSlot extends Slot {
        private final Supplier<ItemStack> get;
        private final Consumer<ItemStack> set;
        private final boolean accepts;

        BufferSlot(int x, int y, Supplier<ItemStack> get, Consumer<ItemStack> set, boolean accepts) {
            super(new SimpleContainer(1), 0, x, y);
            this.get = get;
            this.set = set;
            this.accepts = accepts;
        }

        @Override
        public ItemStack getItem() {
            return get.get();
        }

        @Override
        public void set(ItemStack stack) {
            set.accept(stack);
            setChanged();
        }

        @Override
        public ItemStack remove(int amount) {
            ItemStack stack = get.get();
            ItemStack out = stack.split(amount);
            if (stack.isEmpty()) {
                set.accept(ItemStack.EMPTY);
            }
            setChanged();
            return out;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return accepts && stack.is(Items.IRON_NUGGET);
        }

        @Override
        public int getMaxStackSize() {
            return 64;
        }
    }

    // ---------------------------------------------------------------- Server

    public static MachineMenu sieve(int id, Inventory inventory, SieveBlockEntity sieve) {
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> sieve.water();
                    case 1 -> SieveBlockEntity.tank();
                    case 2 -> sieve.progress();
                    case 3 -> SieveBlockEntity.sieveTicksNow();
                    case 4 -> sieve.getItem(SieveBlockEntity.SLOT_MESH).isEmpty() ? 0 : 1;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        return new MachineMenu(id, inventory, SIEVE, sieve.getBlockPos(), sieve, data, null, null);
    }

    public static MachineMenu smelter(int id, Inventory inventory, SmelterBlockEntity smelter) {
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> smelter.molten();
                    case 1 -> Molten.smelterTank();
                    case 2 -> smelter.progress();
                    case 3 -> Molten.meltTicks();
                    case 4 -> smelter.statusCode();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        return new MachineMenu(id, inventory, SMELTER, smelter.getBlockPos(), new SimpleContainer(1), data,
                smelter::buffer, smelter::setBuffer);
    }

    public static MachineMenu cast(int id, Inventory inventory, CastBlockEntity cast) {
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> cast.molten();
                    case 1 -> Molten.perIngot();
                    case 2 -> cast.cooling();
                    case 3 -> Molten.castTicks();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        return new MachineMenu(id, inventory, CAST, cast.getBlockPos(), new SimpleContainer(1), data, cast::ingot,
                stack -> {
                    if (stack.isEmpty()) {
                        cast.takeIngot();
                    }
                });
    }

    // ---------------------------------------------------------------- Gegevens voor het scherm

    public int kind() {
        return kind;
    }

    public int value(int index) {
        return data.get(index);
    }

    /** Hoe vol, van 0 tot 1 (getal {@code index} van {@code index + 1}). */
    public float fraction(int index) {
        int max = data.get(index + 1);
        return max <= 0 ? 0 : Math.max(0f, Math.min(1f, (float) data.get(index) / max));
    }

    public ItemStack stackInSlot(int index) {
        return slots.get(index).getItem();
    }

    @Override
    public ItemStack quickMoveStack(Player taker, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (kind == SIEVE && SieveBlockEntity.isSievable(stack)) {
            if (!moveItemStackTo(stack, SieveBlockEntity.SLOT_IN, SieveBlockEntity.SLOT_IN + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (kind == SIEVE && SieveMeshes.level(stack) > 0) {
            if (!moveItemStackTo(stack, SieveBlockEntity.SLOT_MESH, SieveBlockEntity.SLOT_MESH + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (kind == SMELTER && stack.is(Items.IRON_NUGGET)) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player taker) {
        BlockEntity entity = taker.level().getBlockEntity(pos);
        return entityType.isInstance(entity) && taker.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}
