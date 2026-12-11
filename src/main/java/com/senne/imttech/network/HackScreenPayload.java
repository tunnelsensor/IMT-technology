package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import com.senne.imttech.security.HackTerminal;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server naar speler: de terminal van de hack openen, er regels bij zetten, een met Tab aangevuld commando teruggeven, of
 * het scherm sluiten. Sinds hoofdstuk 169 rekent alleen de server: je spel krijgt precies de regels die je mag zien.
 *
 * @param stage   de stap (HackTerminal.Stage) en {@code prompt} wat er voor je invoer staat
 * @param lines   de regels die er nu bij komen
 * @param later   de regels die pas na {@code delay} milliseconden verschijnen (een scan, of een nieuwe dump)
 * @param history bij openen: wat je al typte (pijl omhoog)
 * @param input   bij Tab: je aangevulde invoer
 */
public record HackScreenPayload(BlockPos pos, int mode, int stage, String prompt, List<HackTerminal.Line> lines,
                                List<HackTerminal.Line> later, int delay, boolean scan, List<String> history, String input)
        implements CustomPacketPayload {
    public static final int CLOSE = 0;
    public static final int OPEN = 1;
    public static final int STEP = 2;
    /** Zoals STEP, maar eerst het scherm leeg ({@code clear}). */
    public static final int CLEAR = 3;
    public static final int COMPLETION = 4;
    /** Meer regels sturen we niet bij het openen (de oudste vallen weg). */
    private static final int MAX_LINES = 400;

    public static final Type<HackScreenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "hack_screen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HackScreenPayload> STREAM_CODEC =
            StreamCodec.of(HackScreenPayload::write, HackScreenPayload::read);

    public static HackScreenPayload close(BlockPos pos) {
        return new HackScreenPayload(pos, CLOSE, 0, "", List.of(), List.of(), 0, false, List.of(), "");
    }

    public static HackScreenPayload open(BlockPos pos, HackTerminal terminal, List<HackTerminal.Line> lines, List<String> history) {
        return new HackScreenPayload(pos, OPEN, terminal.stage().ordinal(), terminal.prompt(), last(lines), List.of(), 0, false,
                List.copyOf(history), "");
    }

    public static HackScreenPayload step(BlockPos pos, HackTerminal terminal, HackTerminal.Step step) {
        return new HackScreenPayload(pos, step.cleared() ? CLEAR : STEP, terminal.stage().ordinal(), terminal.prompt(),
                last(step.now()), last(step.later()), (int) step.delayMillis(), step.scan(), List.of(), "");
    }

    public static HackScreenPayload completion(BlockPos pos, HackTerminal terminal, String input) {
        return new HackScreenPayload(pos, COMPLETION, terminal.stage().ordinal(), terminal.prompt(), List.of(), List.of(), 0,
                false, List.of(), input);
    }

    private static List<HackTerminal.Line> last(List<HackTerminal.Line> lines) {
        return List.copyOf(lines.subList(Math.max(0, lines.size() - MAX_LINES), lines.size()));
    }

    private static void write(RegistryFriendlyByteBuf buf, HackScreenPayload p) {
        buf.writeBlockPos(p.pos);
        buf.writeVarInt(p.mode);
        buf.writeVarInt(p.stage);
        buf.writeUtf(p.prompt);
        writeLines(buf, p.lines);
        writeLines(buf, p.later);
        buf.writeVarInt(p.delay);
        buf.writeBoolean(p.scan);
        buf.writeCollection(p.history, (b, text) -> b.writeUtf(text));
        buf.writeUtf(p.input);
    }

    private static HackScreenPayload read(RegistryFriendlyByteBuf buf) {
        return new HackScreenPayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(), readLines(buf),
                readLines(buf), buf.readVarInt(), buf.readBoolean(), buf.readList(b -> b.readUtf()), buf.readUtf());
    }

    private static void writeLines(RegistryFriendlyByteBuf buf, List<HackTerminal.Line> lines) {
        buf.writeCollection(lines, (b, line) -> {
            b.writeUtf(line.text(), 8192);
            b.writeEnum(line.kind());
        });
    }

    private static List<HackTerminal.Line> readLines(RegistryFriendlyByteBuf buf) {
        return buf.readList(b -> new HackTerminal.Line(b.readUtf(8192), b.readEnum(HackTerminal.Kind.class)));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
