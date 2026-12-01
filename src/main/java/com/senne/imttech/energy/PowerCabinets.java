package com.senne.imttech.energy;

import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.network.CabinetActionPayload;
import com.senne.imttech.network.CabinetOpenPayload;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.redstone.ImtRedstone;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wat je met een stroomkast doet (zie PowerCabinetBlock): het deurtje openen, een schakelaar
 * omzetten, en de schakelaars aanmelden bij I.M.T zodat je ze in het redstone-tabblad ziet.
 */
public final class PowerCabinets {
    private PowerCabinets() {}

    /** Zo dichtbij moet je staan om het deurtje te openen en te schakelen (blokken). */
    private static final double REACH = 6.0;

    /** De naam van een kant, gezien vanaf het deurtje: voor, achter, links, rechts, boven, onder. */
    public static String sideKey(BlockState state, Direction side) {
        Direction front = state.getValue(PowerCabinetBlock.FACING);
        String relative;
        if (side == front) {
            relative = "front";
        } else if (side == front.getOpposite()) {
            relative = "back";
        } else if (side == front.getClockWise()) {
            relative = "left";
        } else if (side == front.getCounterClockWise()) {
            relative = "right";
        } else {
            relative = side == Direction.UP ? "top" : "bottom";
        }
        return "screen.imttech.cabinet.side." + relative;
    }

    /** Rechtsklik op de kast: staat de speler dichtbij genoeg, dan opent zijn spel het scherm. */
    public static void open(ServerPlayer player, BlockPos pos) {
        if (!(player.serverLevel().getBlockEntity(pos) instanceof PowerCabinetBlockEntity cabinet)
                || player.distanceToSqr(pos.getCenter()) > REACH * REACH) {
            return;
        }
        UUID owner = cabinet.ownerId(player.serverLevel());
        ModNetwork.sendTo(player, new CabinetOpenPayload(pos, com.senne.imttech.crystal.SoulLink.is(player, owner)));
        player.serverLevel().playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 1.2f);
    }

    /** Een bericht van het scherm: een schakelaar omzetten, of de kast bij I.M.T aanmelden. */
    public static void handleAction(ServerPlayer player, CabinetActionPayload payload) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.pos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PowerCabinetBlock) || player.distanceToSqr(pos.getCenter()) > REACH * REACH) {
            return;
        }
        switch (payload.op()) {
            case TOGGLE -> {
                Direction side = Direction.from3DDataValue(payload.side());
                setSwitch(level, pos, side, !PowerCabinetBlock.isOn(state, side));
            }
            case LINK -> link(player, level, pos, state);
        }
    }

    /** Zet de schakelaar van één kant om (ook I.M.T doet het zo, zie ImtRedstone). */
    public static void setSwitch(ServerLevel level, BlockPos pos, Direction side, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PowerCabinetBlock) || PowerCabinetBlock.isOn(state, side) == on) {
            return;
        }
        level.setBlock(pos, state.setValue(PowerCabinetBlock.SWITCHES.get(side), on), Block.UPDATE_ALL);
        PowerGrid.changed();
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, on ? 0.8f : 0.6f);
        if (on) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + side.getStepX() * 0.55,
                    pos.getY() + 0.5 + side.getStepY() * 0.55, pos.getZ() + 0.5 + side.getStepZ() * 0.55,
                    6, 0.1, 0.1, 0.1, 0.1);
        }
    }

    /**
     * Meld de zes schakelaars aan bij I.M.T (in het redstone-tabblad, in een eigen groep). Alleen de eigenaar mag dat: op
     * afstand schakelen is voor hem. Sinds hoofdstuk 158 komen ze in het netwerk van de kern in wiens gebied de kast staat (de
     * namen staan op de kern); zonder kern kan het niet (zonder netwerk schakel je niets van op afstand).
     */
    private static void link(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (!(level.getBlockEntity(pos) instanceof PowerCabinetBlockEntity cabinet)
                || !com.senne.imttech.crystal.SoulLink.is(player, cabinet.ownerId(level))) {
            ImtServer.send(player, Component.translatable("screen.imttech.cabinet.not_owner"), ImtMessagePayload.Level.WARNING);
            return;
        }
        if (ImtServer.authorizedGlasses(player) == null) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.relay_needs_imt"), ImtMessagePayload.Level.WARNING);
            return;
        }
        com.senne.imttech.security.SecurityCoreBlockEntity core = com.senne.imttech.security.net.Networks.coreOf(level, pos);
        if (core == null) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.device_no_core", state.getBlock().getName()),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        // Hoofdstuk 158 (nalezing): alleen wie namen in dat netwerk mag schrijven, zet er een kast in.
        if (!com.senne.imttech.security.net.Networks.mayName(player, core)) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.device_not_your_network", state.getBlock().getName(),
                    core.hostname()), ImtMessagePayload.Level.WARNING);
            return;
        }
        // Staan zijn kanten er al in, dan zegt LINK dat (en maakt hij geen nieuwe groep).
        String already = com.senne.imttech.security.net.Networks.cabinetGroup(level, pos);
        if (!already.isEmpty()) {
            ImtServer.send(player, Component.translatable("screen.imttech.cabinet.already_linked", already),
                    ImtMessagePayload.Level.INFO);
            return;
        }
        String group = com.senne.imttech.security.net.Networks.nextCabinetGroup(level, pos);
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Direction side : Direction.values()) {
            names.add(group + " " + Component.translatable(sideKey(state, side)).getString().toLowerCase(java.util.Locale.ROOT));
        }
        if (!com.senne.imttech.security.net.Networks.registerChannels(level, pos, names, group)) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.network_full", core.hostname(),
                    com.senne.imttech.security.net.NetworkBooks.maxDevices()), ImtMessagePayload.Level.WARNING);
            return;
        }
        ImtServer.send(player, Component.translatable("screen.imttech.cabinet.linked", group), ImtMessagePayload.Level.INFO);
    }
}
