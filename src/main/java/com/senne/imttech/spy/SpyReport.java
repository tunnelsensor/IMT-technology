package com.senne.imttech.spy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Het eindrapport van één spydrone-opdracht, zoals de kern het bewaart (hoofdstuk 155, jouw wens: "Kun je ook zorgen dat het
 * spydrone raport op de core komt en je dat kunt herbekijken"). Zoveel als je wilt, net als de logs: ze nemen gewoon meer
 * opslag in.
 *
 * @param target de naam van het doelwit
 * @param wall   de echte tijd waarop de opdracht eindigde (milliseconden sinds 1970; voor de lijst met datum en tijd)
 * @param lines  het logboek van de opdracht, regel voor regel (Engelse tekst, zoals de speler hem zag)
 */
public record SpyReport(String target, long wall, List<String> lines) {
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Target", target);
        tag.putLong("Wall", wall);
        ListTag list = new ListTag();
        for (String line : lines) {
            list.add(StringTag.valueOf(line));
        }
        tag.put("Lines", list);
        return tag;
    }

    public static SpyReport load(CompoundTag tag) {
        List<String> lines = new ArrayList<>();
        for (Tag element : tag.getList("Lines", Tag.TAG_STRING)) {
            lines.add(element.getAsString());
        }
        return new SpyReport(tag.getString("Target"), tag.getLong("Wall"), List.copyOf(lines));
    }
}
