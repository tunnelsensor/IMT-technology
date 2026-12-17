package com.senne.imttech.client;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import com.senne.imttech.ImtTech;
import com.senne.imttech.resources.MoltenIron;

/** De uitstraling van het vloeibare ijzer (hoofdstuk 142): zijn twee texturen. */
public final class MoltenIronClient {
    private MoltenIronClient() {}

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "block/molten_iron_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "block/molten_iron_flow");
            }
        }, MoltenIron.TYPE.get());
    }
}
