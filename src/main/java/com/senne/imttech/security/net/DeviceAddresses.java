package com.senne.imttech.security.net;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Hoofdstuk 147 + 148: het private IP en het MAC-adres van een apparaat (een lezer, camera, switch, torentje...).
 *
 * Jouw antwoorden: het publieke IP is van de kern (CoreNetworkData); elk apparaat heeft een privaat IP, "louter informatief,
 * omdat het kan", en een uniek MAC-adres. Beide zijn van de plek afgeleid: ze hoeven nergens bewaard te worden, ze veranderen
 * nooit zolang het apparaat blijft staan, en twee apparaten hebben nooit hetzelfde MAC (de wereld en de plek zitten erin).
 * Een Computer houdt zijn eigen 192.168-IP uit het register (hoofdstuk 163); de andere apparaten krijgen 172.16.x.y, zodat
 * je ze niet door elkaar haalt.
 */
public final class DeviceAddresses {
    private DeviceAddresses() {}

    /** Het MAC-adres van het apparaat op deze plek, zoals "02:4F:A1:09:7C:E2" (altijd een "lokaal beheerd" adres, dus 02). */
    public static String mac(ResourceKey<Level> dimension, BlockPos pos) {
        long h = mix(pos.asLong() * 0x9E3779B97F4A7C15L + dimension.location().toString().hashCode());
        return String.format(Locale.ROOT, "02:%02X:%02X:%02X:%02X:%02X",
                (h >>> 40) & 0xFF, (h >>> 32) & 0xFF, (h >>> 24) & 0xFF, (h >>> 16) & 0xFF, (h >>> 8) & 0xFF);
    }

    /** Het private IP van het apparaat op deze plek (172.16.x.y). Alleen om te laten zien; je hebt het nergens voor nodig. */
    public static String privateIp(ResourceKey<Level> dimension, BlockPos pos) {
        long h = mix(pos.asLong() + 0x632BE59BD9B4E019L * dimension.location().toString().hashCode());
        return "172.16." + ((h >>> 8) & 0xFF) + "." + (1 + Math.floorMod(h >>> 20, 254));
    }

    /** Is dit een goed geschreven MAC-adres (zes paren hex, met dubbele punten)? */
    public static boolean validMac(String text) {
        return text != null && text.matches("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}");
    }

    /** Een MAC in hoofdletters, om ze te kunnen vergelijken. */
    public static String normalize(String mac) {
        return mac.strip().toUpperCase(Locale.ROOT);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
