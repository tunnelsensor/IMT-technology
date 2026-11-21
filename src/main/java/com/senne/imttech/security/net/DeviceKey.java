package com.senne.imttech.security.net;

import com.senne.imttech.redstone.Relay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: welk apparaat precies. Een plek in een wereld, en (bij een stroomkast) welke kant: -1 = het hele blok.
 *
 * Een laserpoort of laserbrug van meer zenders is één apparaat; zijn sleutel is de zender waarmee hij in het netwerkboek
 * staat (zie NetworkBook.indexOfAny). Een keycardlezer, codepaneel, knop of hendel heeft kanaal -1.
 */
public record DeviceKey(ResourceKey<Level> dimension, BlockPos pos, int channel) {
    public DeviceKey {
        pos = pos.immutable();
    }

    /** De sleutel van een regel uit een lijst van apparaten. */
    public static DeviceKey of(Relay relay) {
        return new DeviceKey(relay.dimension(), relay.pos(), relay.channel());
    }

    /** Wijst deze regel naar dit apparaat? */
    public boolean matches(Relay relay) {
        return relay.dimension() == dimension && relay.pos().equals(pos) && relay.channel() == channel;
    }

    /** Opslaan: D = de wereld, P = de plek (als getal), C = het kanaal. */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("D", dimension.location().toString());
        tag.putLong("P", pos.asLong());
        tag.putInt("C", channel);
        return tag;
    }

    /** Terug uit {@link #save} (of uit de argumenten van een opdracht op de desktop); null als de wereld niet klopt. */
    public static @Nullable DeviceKey load(CompoundTag tag) {
        ResourceLocation dim = ResourceLocation.tryParse(tag.getString("D"));
        if (dim == null) {
            return null;
        }
        return new DeviceKey(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(tag.getLong("P")),
                tag.contains("C") ? tag.getInt("C") : -1);
    }
}
