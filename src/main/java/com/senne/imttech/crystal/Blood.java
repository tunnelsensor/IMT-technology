package com.senne.imttech.crystal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Van wie een Blood Drop is (hoofdstuk 164): het nummer van de speler (daarmee vindt de machine hem, ook als hij van naam
 * verandert of offline is) en zijn naam (voor de tooltip en de balk tijdens de overname).
 */
public record Blood(UUID id, String name) {
    public static final Codec<Blood> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Blood::id),
            Codec.STRING.fieldOf("name").forGetter(Blood::name)).apply(instance, Blood::new));

    public static final StreamCodec<ByteBuf, Blood> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Blood::id,
            ByteBufCodecs.STRING_UTF8, Blood::name,
            Blood::new);

    /** Een Blood Drop van deze speler. */
    public static ItemStack drop(UUID id, String name) {
        ItemStack stack = new ItemStack(CrystalRegistry.BLOOD_DROP.get());
        stack.set(CrystalRegistry.BLOOD.get(), new Blood(id, name));
        return stack;
    }

    /** Van wie deze druppel is, of null (geen Blood Drop, of een lege uit het creative-menu). */
    public static @Nullable Blood of(ItemStack stack) {
        return stack.is(CrystalRegistry.BLOOD_DROP.get()) ? stack.get(CrystalRegistry.BLOOD.get()) : null;
    }

    public static boolean isDrop(ItemStack stack) {
        return stack.is(CrystalRegistry.BLOOD_DROP.get());
    }
}
