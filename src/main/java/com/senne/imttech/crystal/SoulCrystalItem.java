package com.senne.imttech.crystal;

import com.senne.imttech.config.ImtConfig;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Het Soul Crystal (hoofdstuk 164, jouw wens: "magie gecombineerd met technologie, je moet naar de end om een crystal te
 * halen"). Het ligt in de machine in de kluis van het End Lab van Biebia's; er is geen recept. Leg het in een Crystal Cradle
 * met vier Focus Lasers eromheen, zet de machine aan, en gooi er een Blood Drop in.
 *
 * <b>Zijn kracht</b> (jouw antwoord van 1 december: "het moet niet kapot gaan maar zijn kracht is weg, je moet het rechargen
 * met 1MFE"): er zit {@code [crystal] crystalPower} stroom in (1 000 000 FE). Na een overname is het leeg; de machine laadt
 * het weer op met de stroom van zijn lasers. De lading zit in het kristal zelf: haal je het halfvol uit de cradle, dan blijft
 * het halfvol. Een kristal uit het End Lab of het creative-menu is vol. Kapot gaat het alleen als het misloopt: ontploft, of
 * de machine uitgezet terwijl het bloed erin zit ("dan is het crystal wel kapot en heb je een nieuwe nodig").
 */
public class SoulCrystalItem extends Item {
    public SoulCrystalItem(Properties properties) {
        super(properties);
    }

    /** Zoveel stroom past er in een kristal (uit de config). */
    public static int capacity() {
        return Math.max(1, Math.round(ImtConfig.Crystal.CRYSTAL_POWER));
    }

    /** Hoeveel stroom er in dit kristal zit (een kristal zonder lading-gegeven is vol). */
    public static int energy(ItemStack stack) {
        Integer stored = stack.get(CrystalRegistry.CRYSTAL_ENERGY.get());
        return stored == null ? capacity() : Mth.clamp(stored, 0, capacity());
    }

    public static void setEnergy(ItemStack stack, int energy) {
        int value = Mth.clamp(energy, 0, capacity());
        if (value >= capacity()) {
            stack.remove(CrystalRegistry.CRYSTAL_ENERGY.get()); // vol = zonder gegeven, dan stapelt het met elk ander vol kristal
        } else {
            stack.set(CrystalRegistry.CRYSTAL_ENERGY.get(), value);
        }
    }

    public static boolean isFull(ItemStack stack) {
        return energy(stack) >= capacity();
    }

    /** Hoe vol, van 0 tot 1. */
    public static float fraction(ItemStack stack) {
        return energy(stack) / (float) capacity();
    }

    /** Het glanst, zoals een betoverd ding: het is geen gewoon stuk glas. Een leeg kristal glanst niet. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return isFull(stack);
    }

    /** Een balkje onder het kristal zolang het niet vol is (zoals bij een gebruikt gereedschap). */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !isFull(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13 * fraction(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xBE5AF5;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int energy = energy(stack);
        tooltip.add(Component.translatable("item.imttech.soul_crystal.power", Math.round(fraction(stack) * 100),
                String.format(java.util.Locale.ROOT, "%,d", energy), String.format(java.util.Locale.ROOT, "%,d", capacity()))
                .withStyle(energy >= capacity() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
        if (energy < capacity()) {
            tooltip.add(Component.translatable("item.imttech.soul_crystal.recharge").withStyle(ChatFormatting.DARK_PURPLE));
        }
        tooltip.add(Component.translatable("item.imttech.soul_crystal.hint1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.imttech.soul_crystal.hint2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
