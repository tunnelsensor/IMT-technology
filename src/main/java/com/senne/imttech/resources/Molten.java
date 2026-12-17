package com.senne.imttech.resources;

import com.senne.imttech.config.ImtConfig;

/** De getallen van het vloeibare ijzer (hoofdstuk 142, ronde 2): alles in mB, afgerond uit de config. */
public final class Molten {
    private Molten() {}

    /** Zoveel mB vloeibaar ijzer geeft één ijzerklompje. */
    public static int perNugget() {
        return Math.max(1, Math.round(ImtConfig.Resources.MOLTEN_PER_NUGGET));
    }

    /** Zoveel mB gaat er in een gietvorm voor één ingot (negen klompjes, zoals in een oven). */
    public static int perIngot() {
        return perNugget() * 9;
    }

    public static int smelterTank() {
        return Math.max(perIngot(), Math.round(ImtConfig.Resources.SMELTER_TANK));
    }

    public static int meltTicks() {
        return Math.max(1, Math.round(ImtConfig.Resources.MELT_TICKS));
    }

    public static int castTicks() {
        return Math.max(1, Math.round(ImtConfig.Resources.CAST_TICKS));
    }

    public static int flowPerTick() {
        return Math.max(1, Math.round(ImtConfig.Resources.PIPE_FLOW_PER_TICK));
    }
}
