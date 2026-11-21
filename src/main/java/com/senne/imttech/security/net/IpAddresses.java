package com.senne.imttech.security.net;

import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158 (jouw melding van 21 november: "ip kun je nog niet veranderen kun je dat fixen"): welk IP mag een kern
 * krijgen als je het zelf intikt in Settings?
 *
 * Een IP is vier getallen van 0 tot 255 met een punt ertussen (zoals 10.42.0.7). Een paar soorten zijn in het echt
 * voorbehouden, en die weigeren we ook hier, zodat het er echt uitziet:
 * <ul>
 *   <li>het eerste getal is 1 tot en met 223 (0 is "geen netwerk", 224 en hoger is voor groepsberichten);</li>
 *   <li>niet 127.x.x.x: dat is altijd "deze computer zelf" (localhost);</li>
 *   <li>het laatste getal is 1 tot en met 254 (0 is het netwerk zelf, 255 "iedereen in het netwerk").</li>
 * </ul>
 * Of het IP nog vrij is, kijkt CoreNetworkData na.
 */
public final class IpAddresses {
    private IpAddresses() {}

    /** Zo lang is een IP hooguit: "255.255.255.255". */
    public static final int MAX_LENGTH = 15;

    /** Waarom dit geen IP is dat een kern mag krijgen (een Engelse zin voor op de desktop), of null als het goed is. */
    public static @Nullable String problem(String ip) {
        String text = ip == null ? "" : ip.strip();
        if (text.isEmpty()) {
            return "Type an IP address, like 10.42.0.7";
        }
        if (text.length() > MAX_LENGTH) {
            return "An IP address is four numbers with dots between them, like 10.42.0.7";
        }
        String[] parts = text.split("\\.", -1);
        if (parts.length != 4) {
            return "An IP address is four numbers with dots between them, like 10.42.0.7";
        }
        int[] numbers = new int[4];
        for (int i = 0; i < 4; i++) {
            String part = parts[i];
            // Alleen de gewone cijfers 0-9 (nalezing: Character.isDigit telt ook bv. een breed "１", en zo'n IP kan niemand typen).
            if (part.isEmpty() || part.length() > 3 || !part.chars().allMatch(c -> c >= '0' && c <= '9')) {
                return "An IP address is four numbers with dots between them, like 10.42.0.7";
            }
            if (part.length() > 1 && part.charAt(0) == '0') {
                return "Write the numbers without a leading 0 (10.42.0.7, not 10.042.00.7)";
            }
            numbers[i] = Integer.parseInt(part);
            if (numbers[i] > 255) {
                return "Each number of an IP address is 0 to 255";
            }
        }
        if (numbers[0] == 127) {
            return "127.x.x.x always means \"this computer\": pick another first number";
        }
        if (numbers[0] < 1 || numbers[0] > 223) {
            return "The first number must be 1 to 223";
        }
        if (numbers[3] < 1 || numbers[3] > 254) {
            return "The last number must be 1 to 254 (0 and 255 are reserved)";
        }
        return null;
    }
}
