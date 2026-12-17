package com.senne.imttech.weapons;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.registry.ModDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * De powerbank (hoofdstuk 150): een item dat je meeneemt om de bril onderweg op te laden. Drie maten (100k, 250k en 400k FE,
 * in de config). Zit er een powerbank met stroom in je inventaris, dan vult hij je gedragen bril elke seconde bij
 * (POWERBANK_RATE). Opladen doe je in het Charging Station, in het vak van de bril. Stapelt niet: elke powerbank heeft zijn
 * eigen lading (data component POWERBANK_ENERGY).
 */
public class PowerBankItem extends Item {
    public enum Size {
        SMALL, MEDIUM, LARGE;

        public int capacity() {
            float value = switch (this) {
                case SMALL -> ImtConfig.Power.POWERBANK_SMALL;
                case MEDIUM -> ImtConfig.Power.POWERBANK_MEDIUM;
                case LARGE -> ImtConfig.Power.POWERBANK_LARGE;
            };
            return Math.max(1, Math.round(value));
        }
    }

    private final Size size;

    public PowerBankItem(Properties properties, Size size) {
        super(properties.stacksTo(1));
        this.size = size;
    }

    public int capacity() {
        return size.capacity();
    }

    /** Hoeveel FE er in deze powerbank zit. */
    public static int energy(ItemStack stack) {
        Integer energy = stack.get(ModDataComponents.POWERBANK_ENERGY.get());
        return energy == null ? 0 : energy;
    }

    public static void setEnergy(ItemStack stack, int energy) {
        int max = stack.getItem() instanceof PowerBankItem bank ? bank.capacity() : 0;
        stack.set(ModDataComponents.POWERBANK_ENERGY.get(), Math.max(0, Math.min(max, energy)));
    }

    /** Hoeveel FE er nog bij past. */
    public static int missing(ItemStack stack) {
        return stack.getItem() instanceof PowerBankItem bank ? bank.capacity() - energy(stack) : 0;
    }

    /** Laadt de powerbank op met hooguit {@code amount} FE; geeft terug hoeveel erbij kwam. */
    public static int add(ItemStack stack, int amount) {
        int added = Math.max(0, Math.min(amount, missing(stack)));
        if (added > 0) {
            setEnergy(stack, energy(stack) + added);
        }
        return added;
    }

    /** Een volle powerbank (voor de creatieve tab en de tests). */
    public ItemStack full() {
        ItemStack stack = new ItemStack(this);
        setEnergy(stack, capacity());
        return stack;
    }

    /**
     * Elke seconde: haalt stroom uit de powerbanks in de inventaris van de speler (de volste eerst) en stopt die in de
     * gedragen bril, hooguit POWERBANK_RATE per seconde. Geeft terug hoeveel de bril erbij kreeg.
     */
    public static int topUp(ServerPlayer player, ItemStack glasses) {
        int room = (int) Math.min(ImtData.getMaxEnergy(glasses) - Math.floor(ImtData.getExactEnergy(glasses)),
                Math.max(0, ImtConfig.Power.POWERBANK_RATE));
        if (room <= 0) {
            return 0;
        }
        int moved = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && room > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof PowerBankItem && energy(stack) > 0) {
                int take = Math.min(room, energy(stack));
                int given = ImtData.addEnergy(glasses, take);
                if (given > 0) {
                    setEnergy(stack, energy(stack) - given);
                    room -= given;
                    moved += given;
                }
            }
        }
        return moved;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * energy(stack) / capacity());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x3FD8FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.imttech.power_bank.charge", energy(stack), capacity())
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.imttech.power_bank").withStyle(ChatFormatting.GRAY));
    }
}
