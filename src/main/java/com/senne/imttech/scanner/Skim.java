package com.senne.imttech.scanner;

import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.registry.ModDataComponents;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Het signaal van een keycard kopiëren (hoofdstuk 144): de Card Skimmer luistert op een lezer (rechtsklik erop) en onthoudt
 * de eerstvolgende echte kaart die daar gelezen wordt. Daarna maakt hij (rechtsklik in de lucht) een kaart met dezelfde
 * gegevens; die werkt zolang de echte kaart niet geblokkeerd is. Het geheugen staat alleen in het werkgeheugen van de server:
 * na een herstart luistert hij niet meer.
 */
public final class Skim {
    private Skim() {}

    private record Spot(ResourceKey<Level> dim, BlockPos pos) {}

    private static final Map<Spot, UUID> LISTENING = new HashMap<>();

    /** De skimmer begint te luisteren op deze lezer. */
    public static void listen(ServerLevel level, BlockPos reader, ServerPlayer player) {
        LISTENING.put(new Spot(level.dimension(), reader.immutable()), player.getUUID());
        player.displayClientMessage(Component.translatable("message.imttech.skimmer.listening").withStyle(ChatFormatting.GREEN), true);
    }

    /** Een lezer las een kaart (aangeroepen door LogicEvents.keycard): onthoud hem als er een skimmer luistert. */
    public static void capture(ServerLevel level, BlockPos reader, @Nullable KeycardData card) {
        if (card == null) {
            return;
        }
        UUID id = LISTENING.remove(new Spot(level.dimension(), reader.immutable()));
        if (id == null || !(level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer owner)) {
            return;
        }
        for (ItemStack stack : owner.getInventory().items) {
            if (stack.getItem() instanceof CardSkimmerItem && stack.get(ModDataComponents.KEYCARD.get()) == null) {
                stack.set(ModDataComponents.KEYCARD.get(), card);
                owner.displayClientMessage(Component.translatable("message.imttech.skimmer.captured", card.number())
                        .withStyle(ChatFormatting.GREEN), true);
                return;
            }
        }
    }
}
