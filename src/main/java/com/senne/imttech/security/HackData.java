package com.senne.imttech.security;

import com.senne.imttech.security.os.VirtualFs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** Hoofdstuk 169: wat de hack van een kern gebruikt (zie HackTerminal.Data). Alleen op de server. */
public final class HackData {
    private HackData() {}

    public static HackTerminal.Data of(ServerLevel level, SecurityCoreBlockEntity core) {
        Map<String, String> files = new LinkedHashMap<>();
        List<String> dirs = new ArrayList<>();
        Set<String> traps = new HashSet<>();
        for (Map.Entry<String, VirtualFs.Node> entry : core.fs().walk().entrySet()) {
            VirtualFs.Node node = entry.getValue();
            if (node.isDir()) {
                dirs.add(entry.getKey());
                continue;
            }
            files.put(entry.getKey(), node.content());
            if (node.isTrap()) {
                traps.add(entry.getKey());
            }
        }
        List<String> devices = new ArrayList<>();
        ListTag found = SecurityDevices.snapshot(level, core);
        for (Tag tag : found) {
            String name = ((CompoundTag) tag).getString("name");
            if (!name.isEmpty()) {
                devices.add(name);
            }
        }
        // De apparaten komen in een vaste volgorde: anders verspringen de procesnummers.
        devices.sort(null);
        return new HackTerminal.Data(core.hostname(), core.ip(), core.sshPort(), core.ownerName(), core.daemon(),
                core.plainPassword(), files, dirs, traps, devices);
    }
}
