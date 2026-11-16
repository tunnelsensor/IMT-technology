package com.senne.imttech.sdcard;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * De kaartlezer van je Hacking Laptop (hoofdstuk 133): ben je van ver ingelogd, dan leest de desktop de SD-kaart die je
 * zelf bij je hebt (in je hand, dan je andere hand, dan de eerste in je inventaris). Zo kun je een programma van je eigen
 * kaart installeren op een systeem waar je binnen bent (jouw wens: "rechtstreeks als je ingehackt bent"), of iets van dat
 * systeem op je kaart zetten. Heb je geen kaart bij je, dan geldt de kaart in de kern (zoals in hoofdstuk 130).
 * <p>
 * Erin steken of eruit halen kan hier niet: de kaart zit al in je inventaris.
 */
public final class InventoryCardHolder implements SdCardHolder {
    private final ServerPlayer player;
    private final ItemStack card;

    private InventoryCardHolder(ServerPlayer player, ItemStack card) {
        this.player = player;
        this.card = card;
    }

    /** De kaart die deze speler bij zich heeft, of null als hij er geen heeft. */
    public static @Nullable InventoryCardHolder of(@Nullable ServerPlayer player) {
        if (player == null) {
            return null;
        }
        if (player.getMainHandItem().getItem() instanceof SdCardItem) {
            return new InventoryCardHolder(player, player.getMainHandItem());
        }
        if (player.getOffhandItem().getItem() instanceof SdCardItem) {
            return new InventoryCardHolder(player, player.getOffhandItem());
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof SdCardItem) {
                return new InventoryCardHolder(player, stack);
            }
        }
        return null;
    }

    @Override
    public ItemStack sdCard() {
        return card;
    }

    @Override
    public @Nullable UUID sdCardBy() {
        return player.getUUID();
    }

    @Override
    public void putSdCard(ItemStack card, @Nullable UUID by) {
        // Kan niet: de kaart zit in je inventaris.
    }

    @Override
    public ItemStack takeSdCard() {
        return ItemStack.EMPTY;
    }

    @Override
    public void sdCardChanged() {
        player.getInventory().setChanged();
    }
}
