package com.senne.imttech.lan;

import com.senne.imttech.energy.CableKind;
import com.senne.imttech.energy.CableSpoolItem;
import com.senne.imttech.energy.Cables;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.registry.ModDataComponents;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.DeviceAddresses;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Hoofdstuk 148 (jouw wens: "zorg dat een open netwerk of poe kabel ook een zwakke plek is, je kunt je laptop daar aanhangen"):
 * rechtsklik met de Hacking Laptop op een netwerk- of PoE-kabel (kijk er naar, in de lucht) en je hangt hem aan dat netwerk.
 *
 * <ul>
 *   <li>De laptop heeft zijn eigen MAC-adres (van jou afgeleid). Heeft de kern geen MAC-filter, of staat dat adres op de lijst,
 *       dan krijg je toegang: je ziet het publieke IP van de kern (dat staat dan ook in je laptop, voor het inlogscherm) en je
 *       hoort welke MAC-adressen er op het netwerk zitten. Het wachtwoord heb je daarmee nog niet.</li>
 *   <li>Staat je MAC niet op de lijst, dan is de poort dicht: je krijgt geen IP te zien. De MAC-adressen van het netwerk lees je
 *       wel mee (verkeer op een kabel is te zien), en dat is de weg naar spoofing.</li>
 *   <li>Spoofing: shift + rechtsklik op de kabel zet je laptop op het volgende MAC-adres dat je meelas; de volgende keer dat je
 *       je aanhangt, doe je je voor als dat apparaat. Mijn invulling: het lukt altijd, maar de eigenaar leest in zijn logboek
 *       dat er een onbekend apparaat probeerde binnen te komen, en bij een gelukte poging staat er ook dat het MAC-adres van
 *       een apparaat van hem gebruikt werd.</li>
 * </ul>
 * Elke poging staat in het logboek van de kern (zonder naam: net als een keycardlezer weet het netwerk niet wie het was) en de
 * eigenaar krijgt een bericht.
 */
public final class CableTaps {
    private CableTaps() {}

    private static final String ROOT = "Tap";
    private static final int MAX_SNIFFED = 12;

    /** Het MAC-adres van deze laptop: dat van de speler, of het adres dat hij nabootst (spoofing). */
    public static String laptopMac(ServerPlayer player, ItemStack laptop) {
        String spoofed = data(laptop).getString("Spoof");
        if (DeviceAddresses.validMac(spoofed)) {
            return DeviceAddresses.normalize(spoofed);
        }
        long h = player.getUUID().getLeastSignificantBits() * 31 + player.getUUID().getMostSignificantBits();
        return String.format(java.util.Locale.ROOT, "02:%02X:%02X:%02X:%02X:%02X",
                (h >>> 40) & 0xFF, (h >>> 32) & 0xFF, (h >>> 24) & 0xFF, (h >>> 16) & 0xFF, (h >>> 8) & 0xFF);
    }

    /** Het MAC-adres dat de laptop nu nabootst, of "" als hij zijn eigen adres gebruikt. */
    public static String spoofedMac(ItemStack laptop) {
        return data(laptop).getString("Spoof");
    }

    /**
     * De laptop wordt aan deze kabel gehangen. Geeft false als dit geen netwerkkabel is (dan doet de laptop zijn gewone ding).
     */
    public static boolean use(ServerPlayer player, ItemStack laptop) {
        ServerLevel level = player.serverLevel();
        CableSpoolItem.Hit hit = CableSpoolItem.lookedAtCable(level, player, null);
        if (hit == null || hit.kind() == CableKind.POWER || !Cables.carriesNetwork(level, hit.pos())) {
            return false;
        }
        SecurityCoreBlockEntity core = LanGrid.coreIgnoringFilter(level, hit.pos());
        if (core == null) {
            say(player, "This cable is not connected to a security core.");
            return true;
        }
        List<String> sniffed = sniff(level, core);
        remember(laptop, sniffed);
        if (player.isShiftKeyDown()) {
            spoof(player, laptop, sniffed);
            return true;
        }
        String mac = laptopMac(player, laptop);
        String spoofed = spoofedMac(laptop);
        boolean realDevice = !spoofed.isEmpty() && sniffed.contains(DeviceAddresses.normalize(spoofed));
        if (!core.allowsMac(mac)) {
            core.logEvent(EventLog.Type.SYSTEM, "Unknown device " + mac + " tried to join the network at a cable near "
                    + hit.pos().getX() + " " + hit.pos().getY() + " " + hit.pos().getZ() + ": port closed (MAC filter)", "", java.util.List.of(), com.senne.imttech.logic.program.Op.WEIRD_CONNECTION);
            alertOwner(level, core, "An unknown device (" + mac + ") was refused by the MAC filter");
            com.senne.imttech.logic.LogicRunner.networkIntrusion(level, core, mac, "refused", hit.pos()); // jouw lockdown (when network_intrusion:)
            say(player, "Port closed: your MAC " + mac + " is not on the list. You read " + sniffed.size()
                    + " MAC address" + (sniffed.size() == 1 ? "" : "es") + " from the cable; shift + right-click to copy one.");
            return true;
        }
        core.logEvent(EventLog.Type.SYSTEM, "A laptop (" + mac + ") joined the network at a cable near " + hit.pos().getX() + " "
                + hit.pos().getY() + " " + hit.pos().getZ() + (realDevice ? " using the MAC of another device" : ""), "", java.util.List.of(), com.senne.imttech.logic.program.Op.WEIRD_CONNECTION);
        alertOwner(level, core, "A laptop joined your network through a cable"
                + (realDevice ? " using a copied MAC address" : ""));
        com.senne.imttech.logic.LogicRunner.networkIntrusion(level, core, mac, realDevice ? "copied" : "joined", hit.pos());
        laptop.set(ModDataComponents.LAST_IP.get(), core.ip());
        say(player, "Connected to " + core.hostname() + " (public IP " + core.ip() + "). Right-click in the air to log in: you still"
                + " need the password.");
        return true;
    }

    /** De MAC-adressen van de apparaten op dit netwerk (hooguit een paar), voor wie op de kabel meeluistert. */
    private static List<String> sniff(ServerLevel level, SecurityCoreBlockEntity core) {
        List<String> macs = new ArrayList<>();
        for (BlockPos pos : LanGrid.devicesOf(level, core.getBlockPos())) {
            if (macs.size() < MAX_SNIFFED) {
                macs.add(DeviceAddresses.mac(level.dimension(), pos));
            }
        }
        macs.sort(null);
        return macs;
    }

    private static void spoof(ServerPlayer player, ItemStack laptop, List<String> sniffed) {
        if (sniffed.isEmpty()) {
            say(player, "No other device on this cable to copy.");
            return;
        }
        String current = spoofedMac(laptop);
        int next = sniffed.indexOf(current) + 1; // -1 + 1 = 0 als hij nog niets nabootst
        if (next >= sniffed.size()) {
            CompoundTag tag = data(laptop);
            tag.remove("Spoof");
            store(laptop, tag);
            say(player, "Back to your own MAC address " + laptopMac(player, laptop));
            return;
        }
        CompoundTag tag = data(laptop);
        tag.putString("Spoof", sniffed.get(next));
        store(laptop, tag);
        say(player, "Your laptop now pretends to be " + sniffed.get(next) + ". Right-click the cable to join the network with it.");
    }

    private static void alertOwner(ServerLevel level, SecurityCoreBlockEntity core, String text) {
        core.addMessage(text, true);
        ServerPlayer owner = core.ownerId() == null ? null : level.getServer().getPlayerList().getPlayer(core.ownerId());
        if (owner != null) {
            com.senne.imttech.imt.ImtServer.send(owner, Component.literal(core.hostname() + ": " + text),
                    com.senne.imttech.network.ImtMessagePayload.Level.ALERT);
        }
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private static CompoundTag data(ItemStack stack) {
        CompoundTag all = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return all.getCompound(ROOT);
    }

    private static void store(ItemStack stack, CompoundTag tap) {
        CompoundTag all = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        all.put(ROOT, tap);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(all));
    }

    private static void remember(ItemStack laptop, List<String> sniffed) {
        CompoundTag tag = data(laptop);
        ListTag list = new ListTag();
        for (String mac : sniffed) {
            list.add(StringTag.valueOf(mac));
        }
        tag.put("Sniffed", list);
        store(laptop, tag);
    }

    /** Wat de laptop meelas (voor een test of een tooltip). */
    public static List<String> sniffedBy(ItemStack laptop) {
        List<String> out = new ArrayList<>();
        for (Tag tag : data(laptop).getList("Sniffed", Tag.TAG_STRING)) {
            out.add(tag.getAsString());
        }
        return out;
    }
}
