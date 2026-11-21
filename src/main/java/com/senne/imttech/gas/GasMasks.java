package com.senne.imttech.gas;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.guns.Gear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Het gasmasker in gebruik (hoofdstuk 160): wie er een draagt, hoeveel filter er nog in zit, de filter leeg laten lopen in het
 * gas, en een nieuwe filter erin draaien.
 *
 * Jouw keuzes: het masker zit in een eigen vakje naast je helm (zie Gear.MASK; met Curios het slot "head"), en de filter raakt
 * alleen op terwijl je in het gas staat (GAS_FILTER_SECONDS lang). Is hij op, dan beschermt het masker niet meer tot je er een
 * nieuwe filter in steekt (GasFilterItem).
 */
public final class GasMasks {
    private GasMasks() {}

    /** Is dit een gasmasker? */
    public static boolean isMask(ItemStack stack) {
        return stack.getItem() instanceof GasMaskItem;
    }

    /** Hoeveel filter er in dit masker zit: 1 = vol, 0 = op (een masker zonder het component heeft een volle filter). */
    public static float filter(ItemStack mask) {
        Float left = mask.get(GasRegistry.FILTER.get());
        return left == null ? 1.0f : Mth.clamp(left, 0, 1);
    }

    /** Zet de filter van dit masker op {@code left} (1 = vol: dan zonder component, zoals een nieuw masker). */
    public static void setFilter(ItemStack mask, float left) {
        if (left >= 1.0f) {
            mask.remove(GasRegistry.FILTER.get());
        } else {
            mask.set(GasRegistry.FILTER.get(), Math.max(0, left));
        }
    }

    /** Hoeveel seconden gas dit masker nog tegenhoudt. */
    public static int secondsLeft(ItemStack mask) {
        return Mth.ceil(filter(mask) * ImtConfig.Weapons.GAS_FILTER_SECONDS);
    }

    /** Het masker dat dit wezen draagt (een kopie), of leeg. Alleen spelers dragen er een (in hun maskervakje). */
    public static ItemStack worn(LivingEntity entity) {
        return entity instanceof Player player ? Gear.mask(player) : ItemStack.EMPTY;
    }

    /** Beschermt het masker van dit wezen nu tegen het gas (het draagt er een, en de filter is nog niet op)? */
    public static boolean protects(LivingEntity entity) {
        ItemStack mask = worn(entity);
        return isMask(mask) && filter(mask) > 0;
    }

    /**
     * Deze speler stond {@code ticks} ticks in het gas met zijn masker op: zoveel filter gaat eraf. Is hij nu op, dan zegt het
     * spel het (en hoor je het). Geeft hoeveel er nog over is.
     */
    public static float drain(ServerPlayer player, int ticks) {
        ItemStack mask = Gear.mask(player);
        if (!isMask(mask)) {
            return 0;
        }
        float before = filter(mask);
        float used = ticks / Math.max(1.0f, ImtConfig.Weapons.GAS_FILTER_SECONDS * 20);
        float after = Math.max(0, before - used);
        setFilter(mask, after);
        Gear.setMask(player, mask);
        if (before > 0 && after <= 0) {
            player.displayClientMessage(Component.translatable("gas.imttech.filter_empty").withStyle(ChatFormatting.RED), false);
            player.serverLevel().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ITEM_BREAK,
                    SoundSource.PLAYERS, 0.7f, 0.8f);
        }
        return after;
    }

    /**
     * Een nieuwe filter in dit masker draaien (de oude, die op of half op is, gooi je weg). Geeft false als de filter nog vol
     * is: dan verandert er niets (zo verspil je geen filter).
     */
    public static boolean insertFilter(ItemStack mask) {
        if (!isMask(mask) || filter(mask) >= 1.0f) {
            return false;
        }
        setFilter(mask, 1.0f);
        return true;
    }

    /** Het geluid van een filter die je erin draait. */
    public static void filterSound(Player player) {
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                SoundSource.PLAYERS, 0.8f, 1.3f);
    }
}
