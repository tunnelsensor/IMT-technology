package com.senne.imttech.bouwwereld;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.InputDeviceBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.LogicDevices;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.Networks;
import com.senne.imttech.security.os.SecurityOs;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * De kern van een heel gebouw, van overal ({@code /bw core <building>}, de knop "Program" in {@link com.senne.imttech.client.dev.BouwScreen}):
 * de gewone desktop van de kern gaat open, de apparaten uit alle kamers van het gebouw staan erbij, en sluit je hem, dan
 * gaan de gegevens van de kern (en alleen die) terug in zijn kamerbestand.
 */
public final class GebouwKern {
    private GebouwKern() {}

    /** Een apparaat met een naam in een kamer van het gebouw. {@code trigger} is null voor iets dat je schakelt. */
    public record Named(String name, String group, BlockPos pos, @Nullable com.senne.imttech.logic.program.Op trigger) {}

    /** Een open desktop: de kamer van de kern, de kern zoals hij was bij het openen, en de apparaten van de andere kamers. */
    private record Open(String room, CompoundTag before, List<Named> devices) {}

    private static final Map<GlobalPos, Open> OPEN = new HashMap<>();

    /** De apparaten van de andere kamers van het gebouw van deze kern (leeg buiten de bouwwereld of zonder open desktop). */
    public static List<Named> devices(ServerLevel level, SecurityCoreBlockEntity core) {
        Open open = OPEN.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        return open == null ? List.of() : open.devices();
    }

    /** Opent de desktop van de kern van dit gebouw. */
    public static boolean open(ServerPlayer player, String building) {
        ServerLevel level = player.server.overworld();
        List<Kavels.Kavel> plots = Kavels.get(level).all().stream().filter(k -> k.building().equals(building)).toList();
        Kavels.Kavel room = null;
        SecurityCoreBlockEntity core = null;
        int cores = 0;
        for (Kavels.Kavel plot : plots) {
            for (BlockEntity entity : blockEntities(level, plot.box())) {
                if (entity instanceof SecurityCoreBlockEntity found) {
                    cores++;
                    if (core == null) {
                        core = found;
                        room = plot;
                    }
                }
            }
        }
        if (core == null) {
            player.sendSystemMessage(Component.literal("No security core in " + building + ". Place one in a room first.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        core.ensureSystem(level);
        core.refreshOnline(level);
        List<Named> devices = others(level, plots, room);
        ImtTech.LOGGER.info("[bouwwereld] kern van {}: {} apparaten uit andere kamers: {}", building, devices.size(),
                devices.stream().map(d -> d.name() + (d.trigger() == null ? "" : " (" + d.trigger().code() + ")")).toList());
        GlobalPos at = GlobalPos.of(level.dimension(), core.getBlockPos().immutable());
        Open before = OPEN.get(at);
        OPEN.put(at, new Open(room.name(), before != null ? before.before() : core.saveBlueprint(level), devices));
        LogicDevices.refresh(level, core);
        Bouwwereld.openLogic = true;
        if (!SecurityOs.openFor(player, core, true)) {
            Bouwwereld.openLogic = false;
            OPEN.remove(at);
            return false;
        }
        player.sendSystemMessage(Component.literal("Core of " + building + " (in " + room.name() + ")"
                + (cores > 1 ? ", the first of " + cores + " cores" : "") + ". Close the desktop to save it to the building"
                + " (a program with an error in it is not saved).")
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** De desktop van deze kern gaat dicht: is er iets veranderd, dan gaat de kern terug in zijn kamerbestand. */
    public static void closed(MinecraftServer server, GlobalPos at) {
        Open open = OPEN.remove(at);
        ServerLevel level = open == null ? null : server.getLevel(at.dimension());
        if (level == null || !(level.getBlockEntity(at.pos()) instanceof SecurityCoreBlockEntity core)) {
            return;
        }
        CompoundTag now = core.saveBlueprint(level);
        Kavels.Kavel plot = Kavels.get(level).get(open.room());
        if (now.equals(open.before()) || plot == null) {
            return;
        }
        CompoundTag file = KamerBestand.read(open.room());
        String problem = null;
        if (file == null || !patch(file, at.pos().subtract(plot.origin()), now)) {
            problem = "its file has no core on that spot. Use Save on the room " + open.room() + ".";
        } else {
            try {
                KamerBestand.write(open.room(), file);
                ImtTech.LOGGER.info("[bouwwereld] kern van {} opgeslagen", open.room());
            } catch (IOException e) {
                ImtTech.LOGGER.error("[bouwwereld] kern van {} opslaan mislukt", open.room(), e);
                problem = e.getMessage();
            }
        }
        Component message = problem == null
                ? Component.literal("Core saved to " + open.room()).withStyle(ChatFormatting.GREEN)
                : Component.literal("The core is NOT saved: " + problem).withStyle(ChatFormatting.RED);
        server.getPlayerList().getPlayers().forEach(player -> player.sendSystemMessage(message));
    }

    /**
     * Vervangt in een kamerbestand alleen de gegevens van de kern op plek {@code local}; de rest van de kamer blijft zoals
     * in het bestand. Geeft false als daar in het bestand geen kern staat.
     */
    public static boolean patch(CompoundTag file, BlockPos local, CompoundTag blueprint) {
        ListTag palette = file.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = file.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            if (pos.getInt(0) == local.getX() && pos.getInt(1) == local.getY() && pos.getInt(2) == local.getZ()
                    && palette.getCompound(block.getInt("state")).getString("Name").equals("imttech:security_core")) {
                block.put("nbt", blueprint.copy());
                return true;
            }
        }
        return false;
    }

    private static List<BlockEntity> blockEntities(ServerLevel level, BoundingBox box) {
        List<BlockEntity> found = new ArrayList<>();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                for (BlockEntity entity : level.getChunk(x, z).getBlockEntities().values()) {
                    if (box.isInside(entity.getBlockPos())) {
                        found.add(entity);
                    }
                }
            }
        }
        return found;
    }

    /** De apparaten met een naam in de andere kamers: die ziet de kern zelf niet, want elke kamer staat op zijn eigen kavel. */
    private static List<Named> others(ServerLevel level, List<Kavels.Kavel> plots, Kavels.Kavel own) {
        List<Named> named = new ArrayList<>();
        for (Kavels.Kavel plot : plots) {
            if (plot.name().equals(own.name())) {
                continue;
            }
            for (BlockEntity entity : blockEntities(level, plot.box())) {
                BlockPos pos = entity.getBlockPos().immutable();
                if (entity instanceof InputDeviceBlockEntity input && entity.getBlockState().getBlock() instanceof InputDeviceBlock block) {
                    named.add(new Named(input.name(), "", pos, block.trigger()));
                } else if (Networks.isBookDevice(entity.getBlockState())) {
                    String[] carried = Networks.carried(level, List.of(pos));
                    if (carried != null) {
                        named.add(new Named(carried[0], carried[1], pos, null));
                    }
                }
            }
        }
        return named;
    }
}
