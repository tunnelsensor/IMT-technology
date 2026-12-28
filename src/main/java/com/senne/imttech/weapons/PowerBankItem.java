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
 * (POWERBANK_CHARGE_PER_SECOND). Opladen doe je in het Charging Station, in het vak van de bril. Stapelt niet: elke powerbank heeft zijn
 * eigen lading (data component POWERBANK_ENERGY).
 *
 * Hoofdstuk 177 (jouw notitie van 19 december): een powerbank laadt niet meer altijd. Rechtsklik met hem in je hand opent
 * een scherm waar je de draad van de powerbank naar je bril sleept; pas als hij erin zit (data component
 * POWERBANK_PLUGGED) laadt de bril, en zolang hij laadt is de bril uit (geen HUD, geen stem). Is de powerbank leeg of de
 * bril vol, dan trekt hij de draad er zelf uit.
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

    /** Zit de draad van deze powerbank in je bril? */
    public static boolean plugged(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(ModDataComponents.POWERBANK_PLUGGED.get()));
    }

    public static void setPlugged(ItemStack stack, boolean plugged) {
        if (plugged) {
            stack.set(ModDataComponents.POWERBANK_PLUGGED.get(), true);
        } else {
            stack.remove(ModDataComponents.POWERBANK_PLUGGED.get());
        }
    }

    /** Laadt de bril van deze speler op dit moment via een powerbank? Dan is de bril uit (ook op de client te weten). */
    public static boolean charging(net.minecraft.world.entity.player.Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof PowerBankItem && plugged(stack) && energy(stack) > 0) {
                return !com.senne.imttech.imt.ImtData.getWornGlasses(player).isEmpty();
            }
        }
        return false;
    }

    /** Het scherm vraagt: steek de powerbank op deze plek in of haal hem eruit (de server controleert alles). */
    public static void plug(ServerPlayer player, int slot, boolean plugged) {
        Inventory inventory = player.getInventory();
        if (slot < 0 || slot >= inventory.getContainerSize() || !(inventory.getItem(slot).getItem() instanceof PowerBankItem)) {
            return;
        }
        ItemStack stack = inventory.getItem(slot);
        if (plugged) {
            ItemStack glasses = ImtData.getWornGlasses(player);
            if (glasses.isEmpty() || energy(stack) <= 0
                    || ImtData.getMaxEnergy(glasses) - Math.floor(ImtData.getExactEnergy(glasses)) < 1) {
                return; // geen bril op, een lege powerbank of een volle bril: er valt niets te laden
            }
            // Eén draad tegelijk: de andere powerbanks gaan eruit.
            for (int other = 0; other < inventory.getContainerSize(); other++) {
                if (other != slot && inventory.getItem(other).getItem() instanceof PowerBankItem) {
                    setPlugged(inventory.getItem(other), false);
                }
            }
        }
        setPlugged(stack, plugged);
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            int slot = hand == net.minecraft.world.InteractionHand.MAIN_HAND ? serverPlayer.getInventory().selected : 40;
            com.senne.imttech.network.ModNetwork.sendTo(serverPlayer, new com.senne.imttech.network.PowerBankOpenPayload(slot));
        }
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Een volle powerbank (voor de creatieve tab en de tests). */
    public ItemStack full() {
        ItemStack stack = new ItemStack(this);
        setEnergy(stack, capacity());
        return stack;
    }

    /**
     * Elke seconde: haalt stroom uit de powerbanks in de inventaris van de speler (de volste eerst) en stopt die in de
     * gedragen bril, hooguit POWERBANK_CHARGE_PER_SECOND. Geeft terug hoeveel de bril erbij kreeg.
     */
    public static int topUp(ServerPlayer player, ItemStack glasses) {
        int room = (int) Math.min(ImtData.getMaxEnergy(glasses) - Math.floor(ImtData.getExactEnergy(glasses)),
                Math.max(0, ImtConfig.Power.POWERBANK_CHARGE_PER_SECOND));
        if (room <= 0) {
            // De bril is vol: elke ingestoken powerbank trekt zijn draad eruit.
            for (ItemStack stack : player.getInventory().items) {
                if (stack.getItem() instanceof PowerBankItem && plugged(stack)) {
                    setPlugged(stack, false);
                }
            }
            return 0;
        }
        int moved = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && room > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof PowerBankItem && plugged(stack)) {
                int take = Math.min(room, energy(stack));
                int given = take <= 0 ? 0 : ImtData.addEnergy(glasses, take);
                if (given > 0) {
                    setEnergy(stack, energy(stack) - given);
                    room -= given;
                    moved += given;
                }
                // Leeg, of de bril is vol: de powerbank trekt zijn draad er zelf uit.
                if (energy(stack) <= 0 || ImtData.getMaxEnergy(glasses) - Math.floor(ImtData.getExactEnergy(glasses)) < 1) {
                    setPlugged(stack, false);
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
        tooltip.add(Component.translatable(plugged(stack) ? "tooltip.imttech.power_bank.plugged" : "tooltip.imttech.power_bank")
                .withStyle(plugged(stack) ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }
}
