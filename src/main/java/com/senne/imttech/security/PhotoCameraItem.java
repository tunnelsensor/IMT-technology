package com.senne.imttech.security;

import com.senne.imttech.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Hoofdstuk 146: het fototoestel. Rechtsklik op een speler en je krijgt een foto van die speler. Wie een foto bij zich heeft
 * (van wie dan ook), wordt niet herkend door een camera met een AI chip: dat is het tegenwicht van de AI-camera.
 */
public class PhotoCameraItem extends Item {
    public PhotoCameraItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player subject)) {
            return InteractionResult.PASS;
        }
        if (!user.level().isClientSide) {
            ItemStack photo = new ItemStack(ModItems.PHOTO.get());
            photo.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    Component.translatable("item.imttech.photo.of", subject.getGameProfile().getName()));
            net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
            data.putString("Subject", subject.getGameProfile().getName());
            photo.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(data));
            if (!user.getInventory().add(photo)) {
                user.drop(photo, false);
            }
        }
        return InteractionResult.sidedSuccess(user.level().isClientSide);
    }
}
