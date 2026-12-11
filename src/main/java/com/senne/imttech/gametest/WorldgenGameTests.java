package com.senne.imttech.gametest;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.structures.ConfigSpreadPlacement;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Waar en hoe vaak Biebia's gebouwen in een wereld komen (12 december). */
@GameTestHolder("imttech")
@PrefixGameTestTemplate(false)
public final class WorldgenGameTests {
    private WorldgenGameTests() {}

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Het getal uit de config bepaalt de afstand: 10 per 5000 x 5000 blokken is ongeveer 99 chunks per vak. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security")
    public static void spread_follows_the_config(GameTestHelper helper) {
        float before = ImtConfig.Worldgen.TOWERS_PER_5000;
        try {
            var placement = new ConfigSpreadPlacement("tower", 1);
            ImtConfig.Worldgen.TOWERS_PER_5000 = 10.0f;
            int ten = placement.spacing();
            check(ten >= 95 && ten <= 103, "10 per 5000 x 5000 geeft een vak van " + ten + " chunks");
            ImtConfig.Worldgen.TOWERS_PER_5000 = 40.0f;
            check(placement.spacing() < ten, "Meer gebouwen moet kleinere vakken geven");
        } finally {
            ImtConfig.Worldgen.TOWERS_PER_5000 = before;
        }
        helper.succeed();
    }
}
