package com.senne.imttech.scanner;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/**
 * Een nagemaakte vingerafdruk (folie) of een nagemaakt oog (contactlens), hoofdstuk 144: rechtsklik op een speler om hem
 * te kopiëren, rechtsklik daarna op een scanner van dezelfde soort en die denkt dat jij die speler bent. Drie keer te
 * gebruiken. Een oog kopieer je alleen als de ander je aankijkt (hij ziet je dus ook); een afdruk neem je zo van elke speler
 * binnen handbereik.
 */
public class ScanCopyItem extends Item {
    public static final int USES = 3;
    private final boolean eye;

    public ScanCopyItem(Properties properties, boolean eye) {
        super(properties.durability(USES));
        this.eye = eye;
    }

    public boolean eye() {
        return eye;
    }

    /** Wie er op staat ("" = nog leeg). */
    public String copiedName(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString("CopyOf");
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof ServerPlayer victim) || !(player instanceof ServerPlayer thief)) {
            return InteractionResult.PASS;
        }
        if (eye) {
            Vec3 toThief = thief.getEyePosition().subtract(victim.getEyePosition()).normalize();
            if (victim.getLookAngle().dot(toThief) < 0.6) {
                thief.displayClientMessage(Component.translatable("message.imttech.scanner.not_looking").withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.SUCCESS;
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("CopyOf", victim.getGameProfile().getName());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        thief.displayClientMessage(Component.translatable("message.imttech.scanner.copied", victim.getGameProfile().getName())
                .withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        String name = copiedName(stack);
        tooltip.add(name.isEmpty()
                ? Component.translatable("tooltip.imttech.scan_copy.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.imttech.scan_copy.of", name).withStyle(ChatFormatting.AQUA));
    }
}
