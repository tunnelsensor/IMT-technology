package com.senne.imttech.resources;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.registry.ModItems;
import net.minecraft.world.item.ItemStack;

/**
 * De zeefmeshes (hoofdstuk 142): level 1 (touw), 2 (ijzer) en 3 (diamant). Hoe hoger het level, hoe meer kans op een
 * ijzerklompje per stuk grind: standaard 1%, 5% en 10% (jouw getallen).
 */
public final class SieveMeshes {
    private SieveMeshes() {}

    /** Het level van dit voorwerp als zeefmesh (1 tot 3), of 0 als het geen mesh is. */
    public static int level(ItemStack stack) {
        if (stack.is(ModItems.MESH_STRING.get())) {
            return 1;
        }
        if (stack.is(ModItems.MESH_IRON.get())) {
            return 2;
        }
        if (stack.is(ModItems.MESH_DIAMOND.get())) {
            return 3;
        }
        return 0;
    }

    /** De kans (0 tot 1) op een ijzerklompje per grind bij dit level. */
    public static double nuggetChance(int level) {
        float percent = switch (level) {
            case 1 -> ImtConfig.Resources.NUGGET_PERCENT_1;
            case 2 -> ImtConfig.Resources.NUGGET_PERCENT_2;
            case 3 -> ImtConfig.Resources.NUGGET_PERCENT_3;
            default -> 0.0f;
        };
        return Math.max(0.0, Math.min(100.0, percent)) / 100.0;
    }
}
