package com.senne.imttech.bypass;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Wat een Reader Remote onthoudt (hoofdstuk 171): zijn eigen nummer, en de gekraakte keycardlezers waar hij aan hangt (via
 * de Reader Receiver in die lezer). De lezer onthoudt het nummer van zijn Remote ook; pas als die twee kloppen, gaat de
 * lezer open. Zo werkt een Remote niet meer zodra de eigenaar de lezer gerepareerd heeft.
 */
public record ReaderLinks(UUID id, List<GlobalPos> readers) {
    /** Zoveel lezers kan een Remote hooguit onthouden. */
    public static final int MAX = 8;

    public static final Codec<ReaderLinks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(ReaderLinks::id),
            GlobalPos.CODEC.listOf().fieldOf("readers").forGetter(ReaderLinks::readers)
    ).apply(instance, ReaderLinks::new));

    public static final StreamCodec<ByteBuf, ReaderLinks> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ReaderLinks::id,
            GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), ReaderLinks::readers,
            ReaderLinks::new);

    /** Dezelfde Remote met deze lezer erbij (vooraan; de oudste valt eraf als hij vol is). */
    public ReaderLinks with(GlobalPos reader) {
        List<GlobalPos> list = new ArrayList<>(readers);
        list.remove(reader);
        list.addFirst(reader);
        while (list.size() > MAX) {
            list.removeLast();
        }
        return new ReaderLinks(id, List.copyOf(list));
    }
}
