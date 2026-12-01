package com.senne.imttech.crystal;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Het Soul Crystal (hoofdstuk 164, jouw wens: "magie gecombineerd met technologie, je moet naar de end om een crystal te
 * halen"). Het ligt in de machine in de kluis van het End Lab van Biebia's; er is geen recept. Leg het in een Crystal Cradle
 * met vier Focus Lasers eromheen, zet de machine aan, en gooi er een Blood Drop in.
 *
 * Het kristal gaat kapot als het ontploft, en ook als je de machine uitzet terwijl het bloed erin zit ("dan is het crystal wel
 * kapot en heb je een nieuwe nodig"). Na een overname die goed afliep, is het nog heel (mijn invulling, zie
 * {@code [crystal] crystalSurvivesLink} in de config).
 */
public class SoulCrystalItem extends Item {
    public SoulCrystalItem(Properties properties) {
        super(properties);
    }

    /** Het glanst, zoals een betoverd ding: het is geen gewoon stuk glas. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.imttech.soul_crystal.hint1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.imttech.soul_crystal.hint2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
