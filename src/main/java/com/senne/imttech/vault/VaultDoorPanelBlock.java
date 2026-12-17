package com.senne.imttech.vault;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;

/**
 * Eén blok van een gesloten vault door (hoofdstuk 167): een stuk staalplaat. Het hoort bij de deurmotor
 * ({@link VaultDoorBlock}) die het neerzet en weghaalt; het heeft zelf geen buit en geen eigen gedrag.
 */
public class VaultDoorPanelBlock extends Block {
    public VaultDoorPanelBlock(Properties properties) {
        super(properties);
    }

    /** Hulp voor tests en de motor: is dit een paneel van een vault door? */
    public static boolean is(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof VaultDoorPanelBlock;
    }
}
